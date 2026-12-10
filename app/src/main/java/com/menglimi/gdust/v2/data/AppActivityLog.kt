package com.menglimi.gdust.v2.data

import android.content.Context
import android.os.Build
import com.menglimi.gdust.v2.BuildConfig
import java.io.File
import java.io.IOException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * 默认关闭的本地活动日志。普通事件异步写入，未捕获 Java/Kotlin 异常同步尽力写入。
 * 仅记录固定 token、版本号/SDK、异常类型和有界栈/cause；不保证捕获 native crash、ANR 或进程被杀。
 * 所有文件（含开关）都在 noBackupFilesDir；关闭停止记录，历史仍可查看/导出，清空需显式调用 clear。
 */
object AppActivityLog {
    private val installLock = Any()
    @Volatile private var core: ActivityLogCore? = null
    private var handlerInstalled = false
    private val writer by lazy {
        ThreadPoolExecutor(
            1, 1, 0L, TimeUnit.MILLISECONDS, ArrayBlockingQueue<Runnable>(1),
            { task -> Thread(task, "activity-log-writer").apply { isDaemon = true } },
            ThreadPoolExecutor.AbortPolicy(),
        )
    }

    /** 幂等；Android 入口尽早调用。任何诊断初始化失败都不影响应用启动。 */
    fun install(context: Context) {
        try {
            synchronized(installLock) {
                if (core == null) {
                    val app = context.applicationContext ?: context
                    val created = ActivityLogCore(
                        ActivityLogStore(File(app.noBackupFilesDir, "activity-log")),
                        schedule = { writer.execute(it) },
                    )
                    core = created
                    if (created.isEnabled()) created.record(startEntry())
                }
                if (!handlerInstalled) {
                    // Android 默认 handler 负责进程终止。没有前驱时不替换，避免安装一个吞异常的 handler。
                    val previous = Thread.getDefaultUncaughtExceptionHandler()
                    if (previous != null) {
                        Thread.setDefaultUncaughtExceptionHandler(
                            ActivityLogUncaughtHandler(previous) { core?.recordCrash(it) },
                        )
                        handlerInstalled = true
                    }
                }
            }
        } catch (_: Throwable) {
            // 包括低内存与私有目录访问失败；不通过日志递归报告。
        }
    }

    fun isEnabled(context: Context): Boolean {
        install(context)
        return core?.isEnabled() ?: false
    }

    /** 开关以 noBackup 私有文件持久化；普通记录不在主线程等待磁盘。 */
    fun setEnabled(context: Context, enabled: Boolean) {
        install(context)
        val active = core ?: throw IOException("Activity log unavailable")
        if (active.setEnabled(enabled) && enabled) {
            active.record(ActivityLogEntry("APP", "ENABLE", "ENABLED"))
            active.record(startEntry())
        }
    }

    /** 参数仅接受固定白名单（可传 ActivityLog* 枚举 name）；自由正文会被替换成 OTHER。 */
    fun record(category: String, event: String, outcome: String = "") {
        try {
            core?.record(ActivityLogEntry(category, event, outcome))
        } catch (_: Throwable) {
            // best effort
        }
    }

    /** 普通失败异步写；仅未捕获异常处理器使用同步崩溃写路径。 */
    fun failure(category: String, event: String, error: Throwable) {
        try {
            core?.record(ActivityLogEntry(category, event, "FAILED", error))
        } catch (_: Throwable) {
            // 不访问 Throwable.message，也不将 Throwable 本身留在后台队列里。
        }
    }

    /** 显式读取和导出向页面报告 IO 失败，不能把失败当作空历史。 */
    fun snapshot(): String = (core ?: throw IOException("Activity log unavailable")).snapshot()

    /** 显式清空普通日志与最后崩溃；保持当前开关，不让已排队的旧事件恢复文件。 */
    fun clear() {
        (core ?: throw IOException("Activity log unavailable")).clear()
    }

    fun recordFailure(category: String, event: String, error: Throwable) = failure(category, event, error)
    fun readSnapshot(): String = snapshot()
    fun exportText(): String = snapshot()

    private fun startEntry() = ActivityLogEntry(
        "APP", "APP_START", "SUCCESS", versionCode = BuildConfig.VERSION_CODE.toLong(), sdk = Build.VERSION.SDK_INT,
    )
}
