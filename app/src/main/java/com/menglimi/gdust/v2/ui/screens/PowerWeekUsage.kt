package com.menglimi.gdust.v2.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.nexioui.theme.NexioTheme
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.MonthDay

/** 仅展示学校有效记录；列宽按文字实测，窄屏和大字号可横向查看。 */
@Composable
internal fun PowerWeekUsageCard(usage: PowerWeekUsage) {
    if (usage.days.isEmpty()) return
    val ds = LocalDs.current
    val maxKwh = usage.days.maxOf { it.kwh }
    val labelStyle = NexioTheme.textStyles.main.copy(fontSize = AppUiTokens.FootnoteSize)
    val textMeasurer = rememberTextMeasurer()
    val labelWidth = usage.days.flatMap { listOf(it.valueLabel, it.axisLabel) }.maxOf {
        textMeasurer.measure(it, labelStyle, maxLines = 1, softWrap = false).size.width
    }
    val columnWidth = maxOf(48.dp, with(LocalDensity.current) { labelWidth.toDp() } + 16.dp)

    AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
        Text("最近一周用电", fontSize = AppUiTokens.CardTitleSize, fontWeight = FontWeight.SemiBold,
            color = ds.text, modifier = Modifier.semantics { heading() })
        Text(
            if (usage.orderedByDate) "最新有效返回日起的 7 日内 · kWh（千瓦时）"
            else "学校近一周返回 · 按返回顺序 · kWh（千瓦时）",
            fontSize = AppUiTokens.CaptionSize, color = ds.sub, modifier = Modifier.padding(top = 8.dp),
        )
        BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            val chartWidth = maxOf(maxWidth, columnWidth * usage.days.size)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                Row(Modifier.width(chartWidth)) {
                    usage.days.forEach { day ->
                        Column(
                            modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = day.contentDescription },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(day.valueLabel, style = labelStyle, color = ds.text, textAlign = TextAlign.Center,
                                maxLines = 1, softWrap = false)
                            Canvas(Modifier.fillMaxWidth().height(84.dp)) {
                                val baseline = size.height - 1.dp.toPx()
                                drawLine(ds.breakBar, Offset(0f, baseline), Offset(size.width, baseline), 1.dp.toPx())
                                val barWidth = minOf(18.dp.toPx(), size.width * 0.7f)
                                if (day.kwh == 0.0) {
                                    // 零值只有基线标记，不绘制有高度的耗电柱。
                                    drawLine(ds.accent, Offset((size.width - barWidth) / 2f, baseline),
                                        Offset((size.width + barWidth) / 2f, baseline), 2.dp.toPx())
                                } else {
                                    val barHeight = baseline * day.heightFraction(maxKwh)
                                    drawRoundRect(ds.accent, Offset((size.width - barWidth) / 2f, baseline - barHeight),
                                        Size(barWidth, barHeight), CornerRadius(3.dp.toPx(), 3.dp.toPx()))
                                }
                            }
                            Text(day.axisLabel, style = labelStyle, color = ds.sub, textAlign = TextAlign.Center,
                                maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
        Text("学校提供 ${usage.days.size} 条有效记录，缺失日期不计为零。",
            fontSize = AppUiTokens.CaptionSize, color = ds.sub)
    }
}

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
