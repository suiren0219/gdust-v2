package com.menglimi.gdust.v2.data

/** 学校会话维护与课表同步共用到期时间，不因重开 App 延后。 */
object ScheduleSyncPolicy {
    const val INTERVAL_MILLIS = 4 * 60 * 60_000L
    const val RETRY_MILLIS = 15 * 60_000L

    /** 旧版本的默认开启或历史开关值不代替本次明确同意。 */
    fun enabled(requested: Boolean, consented: Boolean): Boolean = requested && consented

    fun nextAt(now: Long, lastSuccess: Long, lastAttempt: Long): Long {
        // 调整系统时间后，未来锚点不应阻止当前重试。
        val success = lastSuccess.takeIf { it > 0 && it <= now }
        val attempt = lastAttempt.takeIf { it > 0 && it <= now && it > (success ?: 0L) }
        return maxOf(now, success?.let { it + INTERVAL_MILLIS } ?: now,
            attempt?.let { it + RETRY_MILLIS } ?: now)
    }

    /** 夜间只暂停电量查询；学校到期点仍可复用同一条一次性 chain。 */
    fun nextWakeAt(powerAt: Long?, syncAt: Long?): Long? = when {
        powerAt == null -> syncAt
        syncAt == null -> powerAt
        else -> minOf(powerAt, syncAt)
    }
}

enum class AutomaticSyncBlockReason {
    DISABLED,
    LOGOUT_PENDING,
    AUTHENTICATION_REQUIRED,
    SCHOOL_ACCOUNT_MISSING,
    SCHOOL_SESSION_MISSING,
}

/** Diagnostic-only classification shared with the next-deadline eligibility gate. */
internal fun automaticSyncBlockReason(
    enabled: Boolean,
    webLogoutPending: Boolean,
    authenticationNeedsLogin: Boolean,
    hasSchoolAccount: Boolean,
    hasSchoolSession: Boolean,
): AutomaticSyncBlockReason? = when {
    !enabled -> AutomaticSyncBlockReason.DISABLED
    webLogoutPending -> AutomaticSyncBlockReason.LOGOUT_PENDING
    authenticationNeedsLogin -> AutomaticSyncBlockReason.AUTHENTICATION_REQUIRED
    !hasSchoolAccount -> AutomaticSyncBlockReason.SCHOOL_ACCOUNT_MISSING
    !hasSchoolSession -> AutomaticSyncBlockReason.SCHOOL_SESSION_MISSING
    else -> null
}

enum class AutomaticMaintenanceChain { POWER, SCHEDULE, MULTIPLE }

enum class AutomaticMaintenanceWorkState { ENQUEUED, RUNNING, BLOCKED, SUCCEEDED, FAILED, CANCELLED, UNKNOWN }

internal fun automaticMaintenanceChain(
    powerGeneration: String?,
    scheduleGeneration: String?,
): AutomaticMaintenanceChain? = when {
    powerGeneration != null && scheduleGeneration != null -> AutomaticMaintenanceChain.MULTIPLE
    powerGeneration != null -> AutomaticMaintenanceChain.POWER
    scheduleGeneration != null -> AutomaticMaintenanceChain.SCHEDULE
    else -> null
}

/** Matches WorkManager records to the generation mirrored by the scheduler, ignoring stale requests. */
internal fun automaticMaintenanceWorkState(
    generation: String?,
    work: List<Pair<String, AutomaticMaintenanceWorkState>>,
): AutomaticMaintenanceWorkState? {
    if (generation == null) return null
    val matching = work.filter { it.first == generation }.map { it.second }
    if (matching.isEmpty()) return AutomaticMaintenanceWorkState.UNKNOWN
    return when {
        AutomaticMaintenanceWorkState.RUNNING in matching -> AutomaticMaintenanceWorkState.RUNNING
        AutomaticMaintenanceWorkState.ENQUEUED in matching -> AutomaticMaintenanceWorkState.ENQUEUED
        AutomaticMaintenanceWorkState.BLOCKED in matching -> AutomaticMaintenanceWorkState.BLOCKED
        matching.distinct().size == 1 -> matching.first()
        else -> AutomaticMaintenanceWorkState.UNKNOWN
    }
}
