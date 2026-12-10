package com.menglimi.gdust.v2.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.util.ArrayDeque
import java.util.IdentityHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** 仅传这些固定值或枚举 name，不传账号、接口地址、通知或课程正文。 */
enum class ActivityLogCategory {
    APP, ACTIVITY, AUTH, SESSION, SCHEDULE, SYNC, NOTICE, SETTINGS, STORAGE, NETWORK, WIDGET, WORK, ERROR, OTHER,
}

enum class ActivityLogEvent {
    APP_START, LOGIN, LOGOUT, REFRESH, LOAD, SYNC, OPEN, CLOSE, SAVE, CLEAR, EXPORT,
    ENABLE, DISABLE, FAILURE, UNCAUGHT, CRASH, RETRY, REQUEST, COMPLETE, SKIP, OTHER,
    CREATED, RESUMED, PAUSED, DESTROYED, MANUAL, AUTOMATIC, SCHOOL_MAINTENANCE,
    FOREGROUND, PORTAL, TEACHING, CHX,
    SCHEDULE_WORKER, SCHEDULE_SYNC, SCHEDULE_AUTH_NOTICE, POWER_WORKER, POWER_HEARTBEAT,
    POWER_QUERY, POWER_WARNING, CHX_NIGHT_SYNC, LESSON_NOTICE, LESSON_EXPIRY, TODO_NOTICE,
    CHX_NOTICE_TODO, NO_BINDING, MANUAL_MODE, OUTSIDE_WINDOW, NOT_DUE, ALREADY_NOTIFIED,
    PREVIEW_TARGET, MISSING_GENERATION, STOPPED_OR_STALE, NOT_ELIGIBLE, WINDOW_OR_INTERVAL,
    ATTEMPT_NOT_SAVED, STATE_CHANGED, INVALID_ID, NO_LEASE, STALE_TOKEN, NOT_EXPIRED,
    NEWER_NOTIFICATION, UNCHANGED_OR_UNSAVED,
}

enum class ActivityLogOutcome {
    SUCCESS, FAILED, STARTED, SKIPPED, CANCELLED, DISABLED, ENABLED, OTHER,
}

internal data class ActivityLogEntry(
    val category: String,
    val event: String,
    val outcome: String = "",
    val error: Throwable? = null,
    val versionCode: Long? = null,
    val sdk: Int? = null,
)

/** 只保留结构化元数据；不调用异常的 message、toString、printStackTrace 或 frame.fileName。 */
internal object ActivityLogFormatter {
    const val MAX_CAUSES = 4
    const val MAX_FRAMES_PER_CAUSE = 4
    private val categories = ActivityLogCategory.entries.mapTo(hashSetOf()) { it.name }
    private val events = ActivityLogEvent.entries.mapTo(hashSetOf()) { it.name }
    private val outcomes = ActivityLogOutcome.entries.mapTo(hashSetOf()) { it.name }
    private val classPattern = Regex("[A-Za-z0-9_.$]{1,160}")
    private val methodPattern = Regex("[A-Za-z0-9_.$<>-]{1,96}")

    fun format(entry: ActivityLogEntry, timestampMillis: Long): String = buildString {
        append(timestampMillis.coerceAtLeast(0))
        append('\t').append(known(entry.category, categories))
        append('\t').append(known(entry.event, events))
        append('\t').append(if (entry.outcome.isEmpty()) "" else known(entry.outcome, outcomes))
        entry.versionCode?.let { append("\tversionCode=").append(it.coerceAtLeast(0)) }
        entry.sdk?.let { append("\tsdk=").append(it.coerceIn(0, 1000)) }
        entry.error?.let { append('\t').append(formatFailure(it)) }
    }

    private fun known(value: String, allowed: Set<String>): String =
        if (value.length <= 24 && value in allowed) value else "OTHER"

    private fun formatFailure(error: Throwable): String = try {
        val seen = IdentityHashMap<Throwable, Boolean>()
        val causes = ArrayList<String>(MAX_CAUSES)
        var current: Throwable? = error
        while (current != null && causes.size < MAX_CAUSES && seen.put(current, true) == null) {
            val throwable = current
            val type = throwable.javaClass.name.takeIf { classPattern.matches(it) } ?: "Throwable"
            val frames = runCatching { throwable.stackTrace }.getOrNull().orEmpty()
                .take(MAX_FRAMES_PER_CAUSE)
                .mapNotNull { frame ->
                    val owner = frame.className.takeIf { classPattern.matches(it) } ?: return@mapNotNull null
                    val method = frame.methodName.takeIf { methodPattern.matches(it) } ?: "method"
                    "$owner#$method@${frame.lineNumber.coerceIn(-1, 10_000_000)}"
                }
            causes += if (frames.isEmpty()) type else "$type[${frames.joinToString(",")}]"
            current = runCatching { throwable.cause }.getOrNull()
        }
        "exception=${causes.joinToString("->") }"
    } catch (_: Throwable) {
        "exception=Throwable"
    }
}

internal interface ActivityLogStorage {
    fun readEnabled(): Boolean
    fun writeEnabled(enabled: Boolean)
    fun append(line: String)
    fun writeCrash(line: String)
    fun snapshot(): String
    fun clear()
}

/** 2×128 KiB 普通日志和独立 8 KiB 最后崩溃记录；1 字节开关同样放在 noBackup 目录。 */
internal class ActivityLogStore(
    private val directory: File,
    private val maxFileBytes: Int = DEFAULT_MAX_FILE_BYTES,
    private val maxLineBytes: Int = DEFAULT_MAX_LINE_BYTES,
) : ActivityLogStorage {
    private val currentFile get() = File(directory, FILE_NAME)
    private val previousFile get() = File(directory, "$FILE_NAME.1")
    private val crashFile get() = File(directory, CRASH_FILE_NAME)
    private val enabledFile get() = File(directory, ENABLED_FILE_NAME)

    init {
        require(maxFileBytes >= 2)
        require(maxLineBytes in 2..maxFileBytes)
    }

    override fun readEnabled(): Boolean = if (!enabledFile.isFile || enabledFile.length() != 1L) false else {
        enabledFile.inputStream().use { it.read() == 1 }
    }

    override fun writeEnabled(enabled: Boolean) {
        ensureDirectory()
        // 先截断：意外中断留下空文件时，下次启动按关闭处理。只保存这个偏好，不进入云备份。
        FileOutputStream(enabledFile, false).use {
            it.write(if (enabled) 1 else 0)
            it.fd.sync()
        }
    }

    override fun append(line: String) {
        ensureDirectory()
        val payload = encodeLine(line)
        val current = currentFile
        if (current.length() + payload.size > maxFileBytes) {
            clearFile(previousFile)
            if (current.exists() && !current.renameTo(previousFile)) {
                FileOutputStream(current, false).use { }
            }
        }
        FileOutputStream(current, true).use { it.write(payload) }
    }

    /** 与普通滚动文件隔离，排队的普通事件不会覆盖最后一次未捕获异常。 */
    override fun writeCrash(line: String) {
        ensureDirectory()
        FileOutputStream(crashFile, false).use {
            it.write(encodeLine(line))
            it.fd.sync()
        }
    }

    override fun snapshot(): String = buildString {
        append(readBounded(previousFile, maxFileBytes))
        append(readBounded(currentFile, maxFileBytes))
        val crash = readBounded(crashFile, maxLineBytes)
        if (crash.isNotEmpty()) {
            append("# latest_uncaught\n")
            append(crash)
        }
    }

    override fun clear() {
        var failure: Throwable? = null
        for (file in listOf(currentFile, previousFile, crashFile)) {
            try {
                clearFile(file)
            } catch (error: Throwable) {
                failure = error
            }
        }
        failure?.let { throw it }
    }

    private fun ensureDirectory() {
        if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
            throw IOException("Activity log directory unavailable")
        }
    }

    private fun encodeLine(line: String): ByteArray {
        val bytes = line.take(maxLineBytes).replace('\n', ' ').replace('\r', ' ').toByteArray(Charsets.UTF_8)
        var length = minOf(bytes.size, maxLineBytes - 1)
        if (length < bytes.size) {
            while (length > 0 && (bytes[length].toInt() and 0xC0) == 0x80) length--
        }
        return bytes.copyOf(length + 1).also { it[length] = '\n'.code.toByte() }
    }

    private fun clearFile(file: File) {
        if (file.exists() && !file.delete()) FileOutputStream(file, false).use { }
    }

    private fun readBounded(file: File, limit: Int): String {
        if (!file.isFile) return ""
        return RandomAccessFile(file, "r").use {
            val length = it.length()
            val bytes = ByteArray(minOf(length, limit.toLong()).toInt())
            it.seek((length - bytes.size).coerceAtLeast(0))
            it.readFully(bytes)
            bytes.toString(Charsets.UTF_8)
        }
    }

    companion object {
        const val FILE_NAME = "activity.log"
        const val CRASH_FILE_NAME = "latest-crash.log"
        const val ENABLED_FILE_NAME = "enabled"
        const val DEFAULT_MAX_FILE_BYTES = 128 * 1024
        const val DEFAULT_MAX_LINE_BYTES = 8 * 1024
    }
}

/** stateLock 只保护内存；所有文件操作受 ioLock 串行化，普通 record 不等待磁盘。 */
internal class ActivityLogCore(
    private val store: ActivityLogStorage,
    private val schedule: (Runnable) -> Unit,
    private val now: () -> Long = System::currentTimeMillis,
    private val maxPendingRecords: Int = 256,
) {
    private data class Pending(val generation: Long, val line: String)

    private val stateLock = Any()
    private val ioLock = ReentrantLock(true)
    private val pending = ArrayDeque<Pending>()
    private var generation = 0L
    private var enabled = runCatching { store.readEnabled() }.getOrDefault(false)
    private var drainScheduled = false

    init {
        require(maxPendingRecords > 0)
    }

    fun isEnabled(): Boolean = synchronized(stateLock) { enabled }

    /** 显式操作透传 IO 失败；关闭先停内存记录，同值重试仍须完成持久化。 */
    fun setEnabled(value: Boolean): Boolean = ioLock.withLock {
        val changed = isEnabled() != value
        if (!value) synchronized(stateLock) { invalidateLocked(false) }
        store.writeEnabled(value)
        if (value && changed) synchronized(stateLock) { invalidateLocked(true) }
        changed
    }

    fun record(entry: ActivityLogEntry) {
        try {
            val token = synchronized(stateLock) { if (enabled) generation else null } ?: return
            // 不在队列里持有原始 String/Throwable，也不在 IO 锁里格式化异常。
            val line = ActivityLogFormatter.format(entry, now())
            val needsSchedule = synchronized(stateLock) {
                if (!enabled || generation != token) return
                if (pending.size >= maxPendingRecords) pending.removeFirst()
                pending.addLast(Pending(token, line))
                if (drainScheduled) false else {
                    drainScheduled = true
                    true
                }
            }
            if (needsSchedule) {
                try {
                    schedule(Runnable { drain() })
                } catch (_: Throwable) {
                    synchronized(stateLock) {
                        pending.clear()
                        drainScheduled = false
                    }
                }
            }
        } catch (_: Throwable) {
            // 包括低内存、格式化失败和调度器拒绝；不影响调用方。
        }
    }

    /** 同步尽力写并 fsync；IO 锁竞争最多等 200 ms，然后继续原异常处理链。 */
    fun recordCrash(error: Throwable) {
        try {
            val token = synchronized(stateLock) { if (enabled) generation else null } ?: return
            val line = ActivityLogFormatter.format(
                ActivityLogEntry("APP", "UNCAUGHT", "FAILED", error), now(),
            )
            if (!ioLock.tryLock(200, TimeUnit.MILLISECONDS)) return
            try {
                if (synchronized(stateLock) { enabled && generation == token }) store.writeCrash(line)
            } finally {
                ioLock.unlock()
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (_: Throwable) {
            // 不尝试通过日志再次报告日志错误。
        }
    }

    /** 显式快照失败必须报告给页面；普通后台写仍为尽力记录。 */
    fun snapshot(): String = ioLock.withLock {
        val count = synchronized(stateLock) { pending.size }
        repeat(count) { appendNextLocked(reportFailure = true) }
        store.snapshot()
    }

    fun clear() = ioLock.withLock {
        synchronized(stateLock) { invalidateLocked(enabled) }
        store.clear()
    }

    private fun invalidateLocked(value: Boolean) {
        generation++
        enabled = value
        pending.clear()
    }

    private fun appendNextLocked(reportFailure: Boolean = false): Boolean {
        val item = synchronized(stateLock) { pending.pollFirst() } ?: return false
        if (synchronized(stateLock) { enabled && generation == item.generation }) {
            try {
                store.append(item.line)
            } catch (error: Throwable) {
                if (reportFailure) throw error
                // 丢弃这条诊断；后续业务与诊断不受影响。
            }
        }
        return true
    }

    private fun drain() {
        try {
            while (true) {
                ioLock.withLock {
                    if (!appendNextLocked()) {
                        synchronized(stateLock) {
                            // record 在 appendNextLocked 返回后可能已入队，需要在同一把 stateLock 下复核。
                            if (pending.isEmpty()) {
                                drainScheduled = false
                                return
                            }
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            synchronized(stateLock) {
                pending.clear()
                drainScheduled = false
            }
        }
    }
}

/** 日志错误不会替换原异常；原 handler 的行为（包括它抛出的异常）保持原样。 */
internal class ActivityLogUncaughtHandler(
    private val previous: Thread.UncaughtExceptionHandler,
    private val writeCrash: (Throwable) -> Unit,
) : Thread.UncaughtExceptionHandler {
    private val writing = AtomicBoolean(false)

    override fun uncaughtException(thread: Thread, error: Throwable) {
        try {
            if (writing.compareAndSet(false, true)) {
                try {
                    writeCrash(error)
                } catch (_: Throwable) {
                    // 同时覆盖 OOM；日志内部不再抛出第二个未捕获异常。
                } finally {
                    writing.set(false)
                }
            }
        } finally {
            previous.uncaughtException(thread, error)
        }
    }
}
