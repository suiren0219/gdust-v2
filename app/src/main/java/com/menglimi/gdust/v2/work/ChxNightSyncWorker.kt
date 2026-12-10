package com.menglimi.gdust.v2.work

import android.content.Context
import android.content.SharedPreferences
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.menglimi.gdust.v2.App
import com.menglimi.gdust.v2.BuildConfig
import com.menglimi.gdust.v2.data.AppActivityLog
import com.menglimi.gdust.v2.data.ChxNightSyncPolicy
import com.menglimi.gdust.v2.data.Repository
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 只在当地 22:00–06:00 尽力读取一批作业，调度状态与业务缓存分开保存。 */
class ChxNightSyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        logActivity("CHX_NIGHT_SYNC", "STARTED")
        if (BuildConfig.PREVIEW_TARGET) {
            logActivity("PREVIEW_TARGET", "SKIPPED")
            return Result.success()
        }
        val generation = inputData.getString(GENERATION) ?: run {
            logActivity("MISSING_GENERATION", "SKIPPED")
            return Result.success()
        }
        val runId = id.toString()
        runMutex.withLock {
            var ownsRun = false
            try {
                val repo = (applicationContext as App).repo
                val mayRead = synchronized(scheduleLock) {
                    val prefs = preferences(applicationContext)
                    if (isStopped || prefs.getString(GENERATION, null) != generation) {
                        logActivity("STOPPED_OR_STALE", "SKIPPED")
                        false
                    } else if (!eligible(repo)) {
                        logActivity("NOT_ELIGIBLE", "SKIPPED")
                        cancelLocked(applicationContext, prefs)
                        false
                    } else {
                        ownsRun = true
                        running = generation to runId
                        prefs.edit().putString(RUNNING_ID, runId).apply()
                        val now = System.currentTimeMillis()
                        val zone = ZoneId.systemDefault()
                        if (!ChxNightSyncPolicy.isNight(now, zone) ||
                            ChxNightSyncPolicy.nextAt(now, prefs.getLong(LAST_ATTEMPT, 0L), zone) > now) {
                            logActivity("WINDOW_OR_INTERVAL", "SKIPPED")
                            false
                        } else {
                            // 先落盘再进入 Repository；崩溃、失败与成功均遵守同一最小间隔。
                            val saved = prefs.edit().putLong(LAST_ATTEMPT, now).commit()
                            if (!saved) {
                                logActivity("ATTEMPT_NOT_SAVED", "FAILED")
                                cancelLocked(applicationContext, prefs)
                            }
                            saved
                        }
                    }
                }
                if (mayRead) {
                    currentCoroutineContext().ensureActive()
                    val stillCurrent = synchronized(scheduleLock) {
                        !isStopped && preferences(applicationContext).getString(GENERATION, null) == generation &&
                            eligible(repo) && ChxNightSyncPolicy.isNight(System.currentTimeMillis(), ZoneId.systemDefault())
                    }
                    // Repository 再检查会话/账号及每个请求的窗口；仅处理一批最多三课。
                    if (stillCurrent) {
                        repo.chxSyncNightWorkTodos {
                            // 不反向获取 scheduleLock；请求排队及提交前均检查当前代次。
                            if (isStopped || preferences(applicationContext).getString(GENERATION, null) != generation) {
                                throw CancellationException("夜间同步调度已变更")
                            }
                        }
                        logActivity("CHX_NIGHT_SYNC", "SUCCESS")
                    } else {
                        logActivity("STATE_CHANGED", "SKIPPED")
                    }
                }
            } catch (error: CancellationException) {
                logActivity("CHX_NIGHT_SYNC", "CANCELLED")
                if (isStopped) throw error
                currentCoroutineContext().ensureActive()
                // Repository 因窗口/会话变化主动退出时，仍让本次成功结束以保留有效的下一夜链。
            } catch (error: Exception) {
                logFailure(error)
                // Repository 分类并保留已有数据；不叠加 WorkManager 的短期 retry。
            } finally {
                if (ownsRun) synchronized(scheduleLock) {
                    val prefs = preferences(applicationContext)
                    if (running == (generation to runId)) running = null
                    if (prefs.getString(RUNNING_ID, null) == runId) {
                        prefs.edit().remove(RUNNING_ID).apply()
                    }
                    if (!isStopped && prefs.getString(GENERATION, null) == generation) {
                        continueLocked(applicationContext, prefs, generation)
                    }
                }
            }
        }
        return Result.success()
    }

    companion object {
        private const val CHAIN = "gdust_chx_night_sync_chain"
        private const val PREFS = "gdust_chx_night_sync"
        private const val GENERATION = "generation"
        private const val LAST_ATTEMPT = "last_attempt"
        private const val SCHEDULED_AT = "scheduled_at"
        private const val RUNNING_ID = "running_id"
        private val scheduleLock = Any()
        private val runMutex = Mutex()
        private var running: Pair<String, String>? = null
        private val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED).build()

        private fun preferences(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        private fun logActivity(event: String, outcome: String) {
            runCatching { AppActivityLog.record("WORK", event, outcome) }
        }

        private fun logFailure(error: Throwable) {
            runCatching { AppActivityLog.failure("WORK", "CHX_NIGHT_SYNC", error) }
        }

        // 短路顺序保证默认关闭时不读取加密凭据。
        private fun eligible(repo: Repository): Boolean =
            repo.store.chxNightSyncEnabled && repo.chxNightSyncEligible()

        /** App/开关/本机会话变更时补排；同一链 KEEP，运行期间的 prefs 通知不另排。 */
        fun schedule(ctx: Context) {
            if (BuildConfig.PREVIEW_TARGET) return
            synchronized(scheduleLock) {
                val prefs = preferences(ctx)
                val repo = (ctx.applicationContext as App).repo
                if (!eligible(repo)) {
                    cancelLocked(ctx, prefs)
                    return
                }
                val existing = prefs.getString(GENERATION, null)
                if (existing != null && running?.first == existing) return
                val now = System.currentTimeMillis()
                val at = ChxNightSyncPolicy.nextAt(now, prefs.getLong(LAST_ATTEMPT, 0L), ZoneId.systemDefault())
                val generation = existing ?: UUID.randomUUID().toString()
                if (existing == null) {
                    prefs.edit().putString(GENERATION, generation).putLong(SCHEDULED_AT, at)
                        .remove(RUNNING_ID).apply()
                }
                // 即使进程曾在写镜像后退出，显式 schedule 仍可用 KEEP 补回缺失的任务。
                enqueue(ctx, generation, at, now, ExistingWorkPolicy.KEEP)
            }
        }

        /** 失效当前代数，保留尝试间隔；恢复资格后由 App 显式 schedule 补排。 */
        fun cancel(ctx: Context) {
            if (BuildConfig.PREVIEW_TARGET) return
            synchronized(scheduleLock) { cancelLocked(ctx, preferences(ctx)) }
        }

        private fun cancelLocked(ctx: Context, prefs: SharedPreferences) {
            // 默认关闭且从未排过队时不初始化 WorkManager，也不反复提交取消操作。
            if (!prefs.contains(GENERATION) && !prefs.contains(SCHEDULED_AT) && !prefs.contains(RUNNING_ID)) return
            prefs.edit().remove(GENERATION).remove(SCHEDULED_AT).remove(RUNNING_ID).apply()
            WorkManager.getInstance(ctx).cancelUniqueWork(CHAIN)
        }

        private fun continueLocked(ctx: Context, prefs: SharedPreferences, generation: String) {
            val repo = (ctx.applicationContext as App).repo
            if (!eligible(repo)) {
                cancelLocked(ctx, prefs)
                return
            }
            val now = System.currentTimeMillis()
            val at = ChxNightSyncPolicy.nextAt(now, prefs.getLong(LAST_ATTEMPT, 0L), ZoneId.systemDefault())
            prefs.edit().putLong(SCHEDULED_AT, at).apply()
            enqueue(ctx, generation, at, now, ExistingWorkPolicy.APPEND_OR_REPLACE)
        }

        private fun enqueue(ctx: Context, generation: String, at: Long, now: Long, policy: ExistingWorkPolicy) {
            WorkManager.getInstance(ctx).enqueueUniqueWork(CHAIN, policy,
                OneTimeWorkRequestBuilder<ChxNightSyncWorker>()
                    .setInputData(workDataOf(GENERATION to generation))
                    .setInitialDelay((at - now).coerceAtLeast(0L), TimeUnit.MILLISECONDS)
                    .setConstraints(constraints).build())
        }
    }
}
