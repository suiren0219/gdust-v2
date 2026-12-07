package com.menglimi.gdust.v2.widget

import android.content.Context
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.TextAlign
import com.menglimi.gdust.v2.data.CourseBlock
import com.menglimi.gdust.v2.ui.schedule.CourseColors
import com.menglimi.gdust.v2.ui.schedule.ScheduleTimes
import java.time.LocalTime
import kotlin.math.ceil

/** Nexio Android 的整行列表与下一课布局；只渲染缓存选择结果，不推断缺失日期。 */
class ScheduleWidget : GdustGlanceWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            GlanceTheme {
                RefreshAware {
                    val data = WidgetDataSource.load(LocalContext.current)
                    when (widgetLayout().shape) {
                        WidgetPresentation.Shape.WIDE -> ScheduleList(data)
                        WidgetPresentation.Shape.TALL -> {
                            if (widgetLayout().longTall) ScheduleList(data) else ScheduleMedium(data)
                        }
                        WidgetPresentation.Shape.ROW -> ScheduleRow(data)
                        WidgetPresentation.Shape.MEDIUM -> ScheduleMedium(data)
                    }
                }
            }
        }
    }
}

private class ScheduleMeasure(context: Context, val width: Float, val height: Float) {
    private val density = context.resources.displayMetrics.density
    private val scaledDensity = context.resources.displayMetrics.scaledDensity
    val scale = context.resources.configuration.fontScale.takeIf { it.isFinite() && it > 0f }?.coerceAtLeast(1f) ?: 1f
    fun line(sp: Float) = sp * scale * 1.3f
    fun textWidth(text: String, sp: Float, bold: Boolean = false): Float = Paint().run {
        textSize = sp * scaledDensity
        isFakeBoldText = bold
        measureText(text) / density
    }
    fun lines(text: String, sp: Float, available: Float, bold: Boolean = false): Int =
        ceil(textWidth(text, sp, bold) / available.coerceAtLeast(1f)).toInt().coerceAtLeast(1)
}

@Composable
private fun scheduleMeasure(horizontal: Float, vertical: Float): ScheduleMeasure {
    val size = LocalSize.current
    return ScheduleMeasure(LocalContext.current, (size.width.value - horizontal).coerceAtLeast(1f),
        (size.height.value - vertical).coerceAtLeast(1f))
}

private fun scheduleDay(data: WidgetData): String =
    if (data.scopeDate.isAfter(data.now.toLocalDate())) "明天" else "今天"

private fun scheduleWeek(data: WidgetData): String = data.week?.let { "第${it}周" }.orEmpty()

private fun scheduleInfo(lesson: CourseBlock): String =
    listOf(lesson.room, lesson.teacher).filter { it.isNotBlank() }.joinToString("｜")

/** 跨午休/晚休只展示当前或下一真实分段；未知节次不编造时刻。 */
private fun scheduleTimes(data: WidgetData, lesson: CourseBlock): Pair<String, String> {
    val segments = ScheduleTimes.segments(lesson.startSection, lesson.endSection)
    val segment = if (data.scopeDate == data.now.toLocalDate()) {
        segments.firstOrNull { range ->
            val end = runCatching { LocalTime.parse(ScheduleTimes.end(range.last)) }.getOrNull()
            end == null || data.now.toLocalTime().isBefore(end)
        } ?: segments.lastOrNull()
    } else segments.firstOrNull()
    val start = segment?.let { ScheduleTimes.start(it.first) }.orEmpty()
    val end = segment?.let { ScheduleTimes.end(it.last) }.orEmpty()
    return if (start.isNotBlank() && end.isNotBlank()) start to end
    else "第${lesson.startSection}节" to if (lesson.endSection > lesson.startSection) "至${lesson.endSection}节" else ""
}

@Composable
private fun ScheduleHeader(data: WidgetData, measure: ScheduleMeasure, list: Boolean, showWeek: Boolean = true) {
    val isDark = dark()
    val weekday = ScheduleTimes.dayNames[data.scopeDate.dayOfWeek.value - 1]
    val title = if (list) "${scheduleDay(data)} / $weekday" else if (data.scopeDate.isAfter(data.now.toLocalDate())) "明天 / $weekday" else weekday
    val week = if (showWeek) scheduleWeek(data) else ""
    val stacked = measure.textWidth(title, 14f, true) + measure.textWidth(week, 14f, true) + 12f > measure.width
    if (stacked) {
        Column(GlanceModifier.fillMaxWidth()) {
            WText(if (measure.width < measure.textWidth(title, 14f, true)) scheduleDay(data) else title,
                14.sp, true, subColor(isDark))
            if (week.isNotEmpty()) WText(week, 14.sp, true, subColor(isDark),
                maxLines = measure.lines(week, 14f, measure.width, true))
        }
    } else {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            WText(title, 14.sp, true, subColor(isDark), modifier = GlanceModifier.defaultWeight())
            if (week.isNotEmpty()) WText(week, 14.sp, true, subColor(isDark), align = TextAlign.End)
        }
    }
}

private fun headerHeight(data: WidgetData, measure: ScheduleMeasure, list: Boolean, showWeek: Boolean = true): Float {
    val weekday = ScheduleTimes.dayNames[data.scopeDate.dayOfWeek.value - 1]
    val title = if (list || data.scopeDate.isAfter(data.now.toLocalDate())) "${scheduleDay(data)} / $weekday" else weekday
    val week = if (showWeek) scheduleWeek(data) else ""
    val stacked = measure.textWidth(title, 14f, true) + measure.textWidth(week, 14f, true) + 12f > measure.width
    return measure.line(14f) * if (stacked && week.isNotEmpty()) 1 + measure.lines(week, 14f, measure.width, true) else 1
}

@Composable
private fun ScheduleEmpty(data: WidgetData, measure: ScheduleMeasure, modifier: GlanceModifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        WText(WidgetPresentation.scheduleEmpty(data), 14.sp, false, subColor(dark()),
            maxLines = measure.lines(WidgetPresentation.scheduleEmpty(data), 14f, measure.width),
            modifier = GlanceModifier.fillMaxWidth(), align = TextAlign.Center)
    }
}

@Composable
private fun ScheduleList(data: WidgetData) {
    val isDark = dark()
    val measure = scheduleMeasure(horizontal = 22f, vertical = 12f)
    val stacked = measure.width < 190f * measure.scale
    val header = headerHeight(data, measure, list = true)
    val needsStatus = data.scheduleStale || !data.scheduleImported || data.scheduleLastSyncAt <= 0L
    val status = WidgetPresentation.scheduleStaleLabel(data)
    val statusLines = measure.lines(status, 11f, measure.width)
    val footerHeight = if (needsStatus) measure.line(11f) * statusLines + 4f else 0f
    val available = (measure.height - header - 6f - footerHeight).coerceAtLeast(1f)
    // Nexio 2/3/5 等高卡位；放大字体或长课名时减少卡位，保留正文尺寸。
    var slots = when {
        LocalSize.current.height.value >= 353f -> 5
        LocalSize.current.height.value >= 226f -> 3
        else -> 2
    }
    fun minimumHeight(count: Int): Float = data.lessons.take(count).maxOfOrNull { lesson ->
        val times = scheduleTimes(data, lesson)
        val timeWidth = maxOf(measure.textWidth(times.first, 12f), measure.textWidth(times.second, 12f)) + 2f
        val nameWidth = if (stacked) measure.width - 28f else measure.width - 36f - timeWidth
        val nameLines = measure.lines(lesson.name, 14f, nameWidth, true)
        val infoLines = measure.lines(scheduleInfo(lesson), 12f, nameWidth).coerceAtMost(2)
        if (stacked) 12f + measure.line(12f) * 2 + measure.line(14f) * nameLines + measure.line(12f) * infoLines
        else 10f + maxOf(measure.line(12f) * 2, measure.line(14f) * nameLines + measure.line(12f) * infoLines)
    } ?: (measure.line(14f) + measure.line(12f) + 10f)
    while (slots > 1 && (available - (slots - 1) * 7f) / slots < minimumHeight(slots)) slots--
    val rowHeight = ((available - (slots - 1) * 7f) / slots).coerceAtLeast(1f)
    val shown = data.lessons.take(slots)
    SolidCard(openTab = 1, padding = 0.dp,
        backgroundColor = if (isDark) WidgetStyle.BACKGROUND_DARK else WidgetStyle.BACKGROUND_LIGHT) {
        Column(GlanceModifier.fillMaxSize().padding(start = 11.dp, end = 11.dp, top = 9.dp, bottom = 3.dp)) {
            ScheduleHeader(data, measure, list = true)
            Spacer(GlanceModifier.height(6.dp))
            if (shown.isEmpty()) {
                ScheduleEmpty(data, measure, GlanceModifier.fillMaxWidth().defaultWeight())
            } else {
                repeat(slots) { index ->
                    ScheduleCourseCard(data, shown.getOrNull(index), measure, rowHeight, stacked)
                    if (index < slots - 1) Spacer(GlanceModifier.height(7.dp))
                }
            }
            if (needsStatus) {
                Spacer(GlanceModifier.height(4.dp))
                WText(status, 11.sp, false, subColor(isDark), maxLines = statusLines,
                    modifier = GlanceModifier.fillMaxWidth(), align = TextAlign.End)
            }
        }
    }
}

@Composable
private fun ScheduleCourseCard(data: WidgetData, lesson: CourseBlock?, measure: ScheduleMeasure, height: Float, stacked: Boolean) {
    val isDark = dark()
    val active = lesson != null && ScheduleTimes.isOngoing(lesson, data.termStart, data.now)
    val color = when {
        active -> 0x1A2196F3
        isDark -> WidgetStyle.ITEM_DARK
        else -> WidgetStyle.CARD_LIGHT
    }
    val density = LocalContext.current.resources.displayMetrics.density
    val background = WidgetStyle.solidCard(color, (measure.width * density).toInt(), (height * density).toInt(), 12f * density)
    Box(GlanceModifier.fillMaxWidth().height(height.dp)
        .background(ImageProvider(background), ContentScale.FillBounds).cornerRadius(12.dp)) {
        if (lesson != null) {
            val times = scheduleTimes(data, lesson)
            val info = scheduleInfo(lesson)
            val timeWidth = maxOf(measure.textWidth(times.first, 12f), measure.textWidth(times.second, 12f)) + 2f
            val countdown = WidgetPresentation.nextCountdown(data.scope, lesson, data.now.toLocalTime())
            val countdownWidth = measure.textWidth(countdown, 12f, true) + 8f
            val baseWidth = measure.width - 36f - timeWidth
            val showCountdown = active && !stacked && baseWidth - countdownWidth >= maxOf(140f * measure.scale,
                measure.textWidth(lesson.name, 14f, true))
            val nameWidth = if (stacked) measure.width - 28f else baseWidth - if (showCountdown) countdownWidth else 0f
            val nameLines = measure.lines(lesson.name, 14f, nameWidth, true)
            val bodyHeight = height - if (stacked) 12f + measure.line(12f) * 2 else 10f
            val showInfo = info.isNotEmpty() && bodyHeight >= measure.line(14f) * nameLines + measure.line(12f)
            val maxNameLines = ((bodyHeight - if (showInfo) measure.line(12f) else 0f) / measure.line(14f))
                .toInt().coerceAtLeast(1)
            Row(GlanceModifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (!stacked) {
                    Column(GlanceModifier.width(timeWidth.dp)) {
                        WText(times.first, 12.sp, false, subColor(isDark))
                        if (times.second.isNotEmpty()) WText(times.second, 12.sp, false, subColor(isDark))
                    }
                    Spacer(GlanceModifier.width(8.dp))
                }
                Box(GlanceModifier.width(4.dp).height((height - 20f).coerceAtLeast(12f).dp)
                    .cornerRadius(2.dp).background(c(CourseColors.tint(lesson.name), CourseColors.tint(lesson.name)))) {}
                Spacer(GlanceModifier.width(8.dp))
                Column(GlanceModifier.defaultWeight()) {
                    if (stacked) {
                        WText(times.first, 12.sp, false, subColor(isDark))
                        if (times.second.isNotEmpty()) WText(times.second, 12.sp, false, subColor(isDark))
                    }
                    WText(lesson.name, 14.sp, true, textColor(isDark), maxLines = maxNameLines)
                    if (showInfo) WText(info, 12.sp, false, subColor(isDark),
                        maxLines = ((bodyHeight - measure.line(14f) * nameLines) / measure.line(12f)).toInt().coerceIn(1, 2))
                }
                if (showCountdown) {
                    Spacer(GlanceModifier.width(8.dp))
                    WText(countdown, 12.sp, true, accentFg(isDark),
                        modifier = GlanceModifier.width((countdownWidth - 8f).dp), align = TextAlign.End)
                }
            }
        }
    }
}

@Composable
private fun ScheduleMedium(data: WidgetData) {
    val isDark = dark()
    val measure = scheduleMeasure(horizontal = 20f, vertical = 24f)
    val next = data.lessons.firstOrNull()
    val fullHeader = headerHeight(data, measure, list = false)
    val showWeek = measure.height >= fullHeader + 6f + measure.line(17f) * 2 + measure.line(14f) + 2f
    val header = headerHeight(data, measure, list = false, showWeek = showWeek)
    val showHeader = measure.height >= header + 6f + measure.line(17f)
    val headerSpace = if (showHeader) header + 6f else 0f
    SolidCard(openTab = 1, padding = 0.dp) {
        Column(GlanceModifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 12.dp)) {
            if (showHeader) {
                ScheduleHeader(data, measure, list = false, showWeek = showWeek)
                Spacer(GlanceModifier.height(6.dp))
            }
            if (next == null) {
                ScheduleEmpty(data, measure, GlanceModifier.fillMaxWidth().defaultWeight())
            } else {
                val times = scheduleTimes(data, next)
                val fullTime = listOf(times.first, times.second).filter { it.isNotEmpty() }.joinToString("–")
                val nameLines = measure.lines(next.name, 17f, measure.width, true)
                val roomLines = measure.lines(next.room, 14f, measure.width)
                val body = (measure.height - headerSpace).coerceAtLeast(measure.line(17f))
                val nameHeight = measure.line(17f) * nameLines
                val reservedName = minOf(nameHeight, measure.line(17f) * 2)
                val fullTimeLines = measure.lines(fullTime, 14f, measure.width)
                val time = if (body >= reservedName + measure.line(14f) * fullTimeLines + 2f) fullTime else times.first
                val timeLines = measure.lines(time, 14f, measure.width)
                val showTime = body >= reservedName + measure.line(14f) * timeLines + 2f
                val timeHeight = if (showTime) measure.line(14f) * timeLines + 2f else 0f
                val showRoom = next.room.isNotBlank() && body >= nameHeight + timeHeight + measure.line(14f) * roomLines + 2f
                val roomHeight = if (showRoom) measure.line(14f) * roomLines + 2f else 0f
                val showFooter = body >= nameHeight + timeHeight + roomHeight + measure.line(12f) + 8f
                val maxNameLines = ((body - timeHeight - roomHeight -
                    (if (showFooter) measure.line(12f) + 8f else 0f)) / measure.line(17f)).toInt().coerceAtLeast(1)
                Spacer(GlanceModifier.defaultWeight())
                WText(next.name, 17.sp, true, textColor(isDark), maxLines = maxNameLines)
                if (showTime) {
                    Spacer(GlanceModifier.height(2.dp))
                    WText(time, 14.sp, false, subColor(isDark), maxLines = timeLines)
                }
                if (showRoom) {
                    Spacer(GlanceModifier.height(2.dp))
                    WText(next.room, 14.sp, false, subColor(isDark), maxLines = roomLines)
                }
                if (showFooter) {
                    Spacer(GlanceModifier.height(8.dp))
                    ScheduleRemaining(data, measure)
                }
            }
        }
    }
}

@Composable
private fun ScheduleRemaining(data: WidgetData, measure: ScheduleMeasure) {
    val isDark = dark()
    val remaining = data.lessons.drop(1)
    val label = when {
        data.scheduleStale -> "较久未同步"
        !data.scheduleImported -> "待补全课表"
        data.scope == WidgetData.Scope.TOMORROW -> "明天另${remaining.size}节"
        remaining.isEmpty() -> "没有其他课程"
        else -> "剩余${remaining.size}节"
    }
    val dotCount = ((measure.width - measure.textWidth(label, 12f) - 4f) / 11f).toInt().coerceIn(0, 8)
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        WText(label, 12.sp, false, subColor(isDark), modifier = GlanceModifier.defaultWeight())
        remaining.take(dotCount).forEach { lesson ->
            Spacer(GlanceModifier.width(4.dp))
            Box(GlanceModifier.width(7.dp).height(7.dp).cornerRadius(4.dp)
                .background(c(CourseColors.tint(lesson.name), CourseColors.tint(lesson.name)))) {}
        }
    }
}

@Composable
private fun ScheduleRow(data: WidgetData) {
    val isDark = dark()
    val measure = scheduleMeasure(horizontal = 20f, vertical = 16f)
    val next = data.lessons.firstOrNull()
    SolidCard(openTab = 1, padding = 0.dp) {
        Row(GlanceModifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (next == null) {
                ScheduleEmpty(data, measure, GlanceModifier.fillMaxSize())
            } else {
                val times = scheduleTimes(data, next)
                val timeWidth = maxOf(measure.textWidth(times.first, 12f), measure.textWidth(times.second, 12f)) + 2f
                val showTime = measure.width >= timeWidth + 110f * measure.scale && measure.height >= measure.line(12f) * 2
                if (showTime) {
                    Column(GlanceModifier.width(timeWidth.dp)) {
                        WText(times.first, 12.sp, false, subColor(isDark))
                        if (times.second.isNotEmpty()) WText(times.second, 12.sp, false, subColor(isDark))
                    }
                    Spacer(GlanceModifier.width(8.dp))
                }
                Box(GlanceModifier.width(4.dp).height(minOf(measure.height, 32f).dp).cornerRadius(2.dp)
                    .background(c(CourseColors.tint(next.name), CourseColors.tint(next.name)))) {}
                Spacer(GlanceModifier.width(8.dp))
                val countdown = WidgetPresentation.nextCountdown(data.scope, next, data.now.toLocalTime())
                val countdownWidth = measure.textWidth(countdown, 12f, true)
                val textWidth = measure.width - 12f - if (showTime) timeWidth + 8f else 0f
                val showCountdown = ScheduleTimes.isOngoing(next, data.termStart, data.now) &&
                    textWidth - countdownWidth - 8f >= maxOf(140f * measure.scale,
                        measure.textWidth(next.name, 14f, true))
                val nameWidth = textWidth - if (showCountdown) countdownWidth + 8f else 0f
                val nameLines = measure.lines(next.name, 14f, nameWidth, true)
                val showInfo = measure.height >= measure.line(14f) * nameLines + measure.line(12f)
                Column(GlanceModifier.defaultWeight()) {
                    WText(next.name, 14.sp, true, textColor(isDark), maxLines =
                        ((measure.height - if (showInfo) measure.line(12f) else 0f) / measure.line(14f)).toInt().coerceAtLeast(1))
                    if (showInfo) WText(scheduleInfo(next).ifBlank { times.first }, 12.sp, false, subColor(isDark))
                }
                if (showCountdown) {
                    Spacer(GlanceModifier.width(8.dp))
                    WText(countdown, 12.sp, true, accentFg(isDark),
                        modifier = GlanceModifier.width(countdownWidth.dp), align = TextAlign.End)
                }
            }
        }
    }
}

class ScheduleWideReceiver : GdustWidgetReceiver() { override val glanceAppWidget = ScheduleWidget() }
class ScheduleMediumReceiver : GdustWidgetReceiver() { override val glanceAppWidget = ScheduleWidget() }
class ScheduleTallReceiver : GdustWidgetReceiver() { override val glanceAppWidget = ScheduleWidget() }
class ScheduleLongReceiver : GdustWidgetReceiver() { override val glanceAppWidget = ScheduleWidget() }
class ScheduleRowReceiver : GdustWidgetReceiver() { override val glanceAppWidget = ScheduleWidget() }
