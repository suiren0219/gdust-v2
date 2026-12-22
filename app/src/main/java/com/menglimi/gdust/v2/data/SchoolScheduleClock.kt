package com.menglimi.gdust.v2.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 广科已验证的 4+4+2 作息时间与不依赖 UI 的周次计算。 */
internal object SchoolScheduleClock {
    val slots = listOf(
        "08:30" to "09:15",
        "09:20" to "10:05",
        "10:25" to "11:10",
        "11:15" to "12:00",
        "14:40" to "15:25",
        "15:30" to "16:15",
        "16:30" to "17:15",
        "17:20" to "18:05",
        "19:30" to "20:15",
        "20:20" to "21:05",
    )

    fun weekAt(termStart: LocalDate, date: LocalDate): Int =
        Math.floorDiv(ChronoUnit.DAYS.between(termStart, date), 7L).toInt() + 1
}
