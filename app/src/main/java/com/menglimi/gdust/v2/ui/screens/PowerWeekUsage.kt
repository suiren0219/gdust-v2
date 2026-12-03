package com.menglimi.gdust.v2.ui.screens

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.MonthDay

internal data class PowerWeekUsageDay(
    val sourceLabel: String,
    val axisLabel: String,
    val kwh: Double,
) {
    val valueLabel: String
        get() = when {
            kwh == 0.0 -> "0"
            kwh < 0.01 -> "<0.01"
            kwh >= 10_000.0 -> BigDecimal.valueOf(kwh).round(MathContext(3)).toString()
            else -> BigDecimal.valueOf(kwh).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        }

    val contentDescription: String
        get() = "$sourceLabel，用电 ${BigDecimal.valueOf(kwh).stripTrailingZeros().toPlainString()} kWh（千瓦时）"

    // 先以 Double 求比例，避免大但有限的接口值转 Float 后溢出。
    fun heightFraction(maxKwh: Double): Float =
        if (maxKwh > 0.0) (kwh / maxKwh).toFloat().coerceIn(0f, 1f) else 0f
}

internal data class PowerWeekUsage(
    val days: List<PowerWeekUsageDay>,
    val orderedByDate: Boolean,
)

/**
 * 只整理学校 weekUse，不使用余额差、本机采样或补零。
 * 日期齐全时取最新有效返回日期及此前六天；缺年份的月日只借查询日定位排序，原标签不补年份。
 * 星期不能证明具体日期；混合标签或缺少查询日时保留返回顺序，最多取末尾七条有效记录。
 * 同一日期/星期保留最后一条有效返回，不累加；后续损坏项不能覆盖有效值。
 */
internal fun preparePowerWeekUsage(
    weekUse: List<Pair<String, Double>>,
    readingDate: LocalDate? = null,
): PowerWeekUsage {
    val byDay = linkedMapOf<String, PowerWeekUsageCandidate>()
    weekUse.forEach { (rawLabel, rawUse) ->
        if (!rawUse.isFinite() || rawUse < 0.0) return@forEach
        val label = rawLabel.trim()
        val candidate = parsePowerWeekDay(label, if (rawUse == 0.0) 0.0 else rawUse, readingDate)
            ?: return@forEach
        byDay.remove(candidate.key)
        byDay[candidate.key] = candidate
    }
    val candidates = byDay.values.toList()
    val orderedByDate = candidates.isNotEmpty() && candidates.all { it.sortDate != null }
    val selected = if (orderedByDate) {
        val lastDate = candidates.maxOf { requireNotNull(it.sortDate) }
        val firstDate = lastDate.minusDays(6)
        candidates.filter { requireNotNull(it.sortDate) >= firstDate }.sortedBy { it.sortDate }
    } else {
        candidates.takeLast(7)
    }
    return PowerWeekUsage(selected.map { it.day }, orderedByDate)
}

private data class PowerWeekUsageCandidate(
    val key: String,
    val sortDate: LocalDate?,
    val day: PowerWeekUsageDay,
)

private val powerFullDate = Regex("""([0-9]{4})([-/])([0-9]{1,2})\2([0-9]{1,2})""")
private val powerMonthDay = Regex("""([0-9]{1,2})[-/]([0-9]{1,2})""")

private fun parsePowerWeekDay(label: String, kwh: Double, readingDate: LocalDate?): PowerWeekUsageCandidate? {
    powerFullDate.matchEntire(label)?.let { match ->
        val year = match.groupValues[1].toInt()
        if (year == 0) return null
        val date = runCatching {
            LocalDate.of(year, match.groupValues[3].toInt(), match.groupValues[4].toInt())
        }.getOrNull() ?: return null
        if (readingDate != null && date > readingDate) return null
        return PowerWeekUsageCandidate("date:$date", date,
            PowerWeekUsageDay(label, "${date.monthValue}/${date.dayOfMonth}", kwh))
    }
    powerMonthDay.matchEntire(label)?.let { match ->
        val monthDay = runCatching {
            MonthDay.of(match.groupValues[1].toInt(), match.groupValues[2].toInt())
        }.getOrNull() ?: return null
        // 使用查询日而非设备今天，避免离线缓存跨年后被重新解释。
        val date = readingDate?.let { reference ->
            listOf(reference.year, reference.year - 1).firstNotNullOfOrNull { year ->
                runCatching { LocalDate.of(year, monthDay.monthValue, monthDay.dayOfMonth) }.getOrNull()
                    ?.takeUnless { it > reference }
            }
        }
        return PowerWeekUsageCandidate(date?.let { "date:$it" } ?: "monthDay:$monthDay", date,
            PowerWeekUsageDay(label, "${monthDay.monthValue}/${monthDay.dayOfMonth}", kwh))
    }
    val weekday = when (label.removePrefix("星期").removePrefix("周").removePrefix("礼拜")) {
        "一" -> 1
        "二" -> 2
        "三" -> 3
        "四" -> 4
        "五" -> 5
        "六" -> 6
        "日", "天" -> 7
        else -> return null
    }
    val axisLabel = "周" + "一二三四五六日"[weekday - 1]
    return PowerWeekUsageCandidate("weekday:$weekday", null, PowerWeekUsageDay(label, axisLabel, kwh))
}
