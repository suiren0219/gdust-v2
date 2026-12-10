package com.menglimi.gdust.v2.data

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** 学习通夜间低频读取的纯时间策略。 */
object ChxNightSyncPolicy {
    const val INTERVAL_MILLIS = 30 * 60_000L

    private val nightStart = LocalTime.of(22, 0)
    private val nightEnd = LocalTime.of(6, 0)

    fun isNight(now: Long, zone: ZoneId): Boolean {
        val time = Instant.ofEpochMilli(now).atZone(zone).toLocalTime()
        return time >= nightStart || time < nightEnd
    }

    /** 30 分钟按实际经过时间计算；夜间窗口按当地时间计算，忽略系统回拨留下的未来尝试时间。 */
    fun nextAt(now: Long, lastAttempt: Long, zone: ZoneId): Long {
        val last = lastAttempt.takeIf { it > 0L && it <= now }
        val earliest = maxOf(now, last?.let { it + INTERVAL_MILLIS } ?: now)
        if (isNight(earliest, zone)) return earliest
        return Instant.ofEpochMilli(earliest).atZone(zone).toLocalDate()
            .atTime(nightStart).atZone(zone).toInstant().toEpochMilli()
    }
}
