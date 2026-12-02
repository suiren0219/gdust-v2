package com.menglimi.gdust.v2.work

/** 补排不能把更早的期限交给 KEEP；当前 Worker 续接仍沿用原代数。 */
internal object BackgroundSchedulePolicy {
    fun shouldReplace(
        nextAt: Long,
        scheduledAt: Long?,
        continuing: Boolean = false,
        replace: Boolean = false,
    ): Boolean = !continuing && (replace || scheduledAt == null || nextAt < scheduledAt)
}
