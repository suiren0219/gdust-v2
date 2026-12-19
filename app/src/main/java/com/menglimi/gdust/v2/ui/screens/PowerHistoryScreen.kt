// 电量历史：本机采样按天聚合的日历视图。数据全部来自本机缓存，不打网络。
package com.menglimi.gdust.v2.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.data.Store
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 当天末值及变化量（末值减首值）；余额增加用正号表示，不推算学校日耗。 */
internal object PowerHistory {
    data class DayStat(
        val date: LocalDate,
        val samples: List<Store.Sample>,
        val lastOdd: Double,
        val dayChange: Double,
    )

    fun group(samples: List<Store.Sample>): Map<LocalDate, DayStat> {
        val zone = ZoneId.systemDefault()
        return samples.filter { it.odd.isFinite() }
            .groupBy { Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() }
            .mapValues { (date, list) ->
                val sorted = list.sortedBy { it.time }
                val rawLast = sorted.last().odd
                val rawChange = rawLast - sorted.first().odd
                DayStat(
                    date = date,
                    samples = sorted,
                    lastOdd = if (rawLast == 0.0) 0.0 else rawLast,
                    dayChange = if (rawChange == 0.0) 0.0 else rawChange,
                )
            }
    }
}

private val monthTitle = DateTimeFormatter.ofPattern("yyyy 年 M 月", Locale.CHINA)
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)

@Composable
fun PowerHistoryScreen(repo: Repository, onBack: () -> Unit, hasBottomBar: Boolean = false) {
    val ds = LocalDs.current
    val zone = remember { ZoneId.systemDefault() }
    val samples = remember(repo) { repo.store.loadSamples() }
    val byDay = remember(samples) { PowerHistory.group(samples) }
    val today = remember { LocalDate.now() }
    var selected by remember(byDay) { mutableStateOf(byDay.keys.maxOrNull() ?: today) }
    var month by remember(byDay) { mutableStateOf(YearMonth.from(selected)) }

    SettingSubPage("电量历史", "本机采样按天汇总 · 最多保留 30 天", onBack, hasBottomBar = hasBottomBar) {
        if (byDay.isEmpty()) {
            NexioStateCard(
                title = "暂无采样记录",
                message = "绑定宿舍并查询电量后，可在这里按日历查看本机采样。",
                actionText = "返回电量页",
                onAction = onBack,
            )
        } else {
            AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    MonthArrow("上个月") { month = month.minusMonths(1) }
                    Text(
                        month.format(monthTitle),
                        fontSize = AppUiTokens.CardTitleSize,
                        fontWeight = FontWeight.SemiBold,
                        color = ds.text,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    MonthArrow("下个月", enabled = month < YearMonth.now()) { month = month.plusMonths(1) }
                }
                CalendarGrid(month, today, selected, byDay, onSelect = { selected = it })
                Text(
                    "日期下方为当日末次电量（度）· 圆点表示有采样",
                    fontSize = AppUiTokens.CaptionSize,
                    lineHeight = 19.sp,
                    color = ds.sub,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Spacer(Modifier.height(AppUiTokens.CardGap))
            AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                val stat = byDay[selected]
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "${selected.monthValue} 月 ${selected.dayOfMonth} 日",
                        fontSize = AppUiTokens.CardTitleSize,
                        fontWeight = FontWeight.SemiBold,
                        color = ds.text,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    if (stat != null) {
                        Text(
                            "${stat.samples.size} 个采样点",
                            fontSize = AppUiTokens.CaptionSize,
                            color = ds.sub,
                        )
                    }
                }
                if (stat == null) {
                    Text(
                        "这一天没有本机采样记录，可选择带圆点的日期。",
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = ds.sub,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                } else {
                    Text("末次剩余电量", fontSize = AppUiTokens.CaptionSize, color = ds.sub, modifier = Modifier.padding(top = 10.dp))
                    PowerReading(
                        "%.1f".format(stat.lastOdd),
                        "度",
                        prominent = true,
                        warning = stat.lastOdd <= 0.0,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                    Text(
                        "当日变化 %+.1f 度 · 余额增加可能是充值，变化量不等同于实际用电。".format(stat.dayChange),
                        fontSize = AppUiTokens.CaptionSize,
                        lineHeight = 19.sp,
                        color = ds.sub,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    val visibleSamples = stat.samples.takeLast(40)
                    visibleSamples.forEachIndexed { index, sample ->
                        val cleanOdd = if (sample.odd == 0.0) 0.0 else sample.odd
                        val delta = visibleSamples.getOrNull(index - 1)?.let {
                            val d = cleanOdd - it.odd
                            if (d == 0.0) 0.0 else d
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = NexioTheme.colorScheme.dividerLine.copy(alpha = 0.65f))
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {},
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    Instant.ofEpochMilli(sample.time).atZone(zone).toLocalTime().format(timeFormat),
                                    fontSize = 14.sp,
                                    color = ds.text,
                                )
                                Text(
                                    delta?.let { "较上次 %+.1f 度".format(it) } ?: "本段首条记录",
                                    fontSize = AppUiTokens.CaptionSize,
                                    color = ds.sub,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            Text(
                                "%.1f 度".format(cleanOdd),
                                fontSize = AppUiTokens.CardTitleSize,
                                fontWeight = FontWeight.Medium,
                                color = if (cleanOdd <= 0.0) ds.danger else ds.text,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.weight(1f).padding(start = 8.dp).horizontalScroll(rememberScrollState()),
                            )
                        }
                    }
                    if (stat.samples.size > visibleSamples.size) {
                        Text(
                            "仅展开当天最近 ${visibleSamples.size} 条记录",
                            fontSize = AppUiTokens.CaptionSize,
                            color = ds.sub,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(AppUiTokens.CardGap))
        FootnoteText("本机采样仅保留最近 30 天；换机、重装或清数据后历史随之清空。学校提供的近 7 日用电在电量页单独展示。")
    }
}

@Composable
private fun CalendarGrid(
    month: YearMonth,
    today: LocalDate,
    selected: LocalDate,
    stats: Map<LocalDate, PowerHistory.DayStat>,
    onSelect: (LocalDate) -> Unit,
) {
    val ds = LocalDs.current
    val density = LocalDensity.current
    val firstOffset = month.atDay(1).dayOfWeek.value - 1
    val days = month.lengthOfMonth()
    val rows = (firstOffset + days + 6) / 7
    val labelStyle = NexioTheme.textStyles.main.copy(fontSize = AppUiTokens.FootnoteSize)
    val textMeasurer = rememberTextMeasurer()
    val labelWidth = remember(month, stats, labelStyle, textMeasurer) {
        (1..days).maxOf { day ->
            val label = stats[month.atDay(day)]?.lastOdd?.let { "%.0f".format(if (it == 0.0) 0.0 else it) } ?: "—"
            textMeasurer.measure(label, labelStyle, maxLines = 1, softWrap = false).size.width
        }
    }
    val cellWidth = maxOf(44.dp * density.fontScale.coerceAtLeast(1f), with(density) { labelWidth.toDp() } + 12.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        val gridWidth = maxOf(maxWidth, cellWidth * 7 + 24.dp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Column(Modifier.width(gridWidth), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                        Text(label, style = labelStyle, color = ds.sub, textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).padding(bottom = 4.dp))
                    }
                }
                repeat(rows) { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(7) { col ->
                            val dayIndex = row * 7 + col - firstOffset + 1
                            if (dayIndex in 1..days) {
                                val date = month.atDay(dayIndex)
                                DayCell(date, date == today, date == selected, stats[date]?.lastOdd,
                                    onClick = { onSelect(date) }, modifier = Modifier.weight(1f))
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    odd: Double?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ds = LocalDs.current
    val cleanOdd = odd?.let { if (it == 0.0) 0.0 else it }
    val shape = remember { ContinuousRoundedRectangle(AppUiTokens.ItemCorner) }
    Column(
        modifier.heightIn(min = 60.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)).clip(shape)
            .background(if (isSelected) ds.accentSoft else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                selected = isSelected
                contentDescription = "${date.monthValue}月${date.dayOfMonth}日" + (if (isToday) "，今天" else "") +
                    (cleanOdd?.let { "，%.1f 度".format(it) } ?: "，无采样")
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Text("${date.dayOfMonth}", fontSize = AppUiTokens.CaptionSize,
            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isToday || isSelected) ds.accentText else ds.text)
        Text(cleanOdd?.let { "%.0f".format(it) } ?: "—", fontSize = AppUiTokens.FootnoteSize,
            color = if (cleanOdd != null && cleanOdd <= 0.0) ds.danger else ds.sub, maxLines = 1, softWrap = false)
        Box(
            Modifier.size(4.dp).background(
                when {
                    cleanOdd == null -> Color.Transparent
                    cleanOdd <= 0.0 -> ds.danger
                    else -> ds.accent
                },
                CircleShape,
            ),
        )
    }
}

@Composable
private fun MonthArrow(description: String, enabled: Boolean = true, onClick: () -> Unit) {
    val ds = LocalDs.current
    Box(
        Modifier.size(48.dp).clip(ContinuousCapsule).background(ds.breakBar)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(if (description == "上个月") "‹" else "›", fontSize = 20.sp, color = if (enabled) ds.text else ds.sub)
    }
}
