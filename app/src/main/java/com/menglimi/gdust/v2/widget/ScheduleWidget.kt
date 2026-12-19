package com.menglimi.gdust.v2.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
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
import com.menglimi.gdust.v2.widget.WidgetStyle.Type
import java.time.LocalTime

/** Nexio Android 的整行列表与下一课布局；只渲染缓存选择结果，不推断缺失日期。 */
class ScheduleWidget : GdustGlanceWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideWidget {
            val data = WidgetDataSource.load(LocalContext.current)
            val layout = widgetLayout()
            when (layout.shape) {
                WidgetPresentation.Shape.WIDE -> ScheduleList(data)
                WidgetPresentation.Shape.TALL -> {
                    if (layout.longTall && layout.contentWidth >= 60f * layout.fontScale) ScheduleList(data)
                    else ScheduleMedium(data)
                }
                WidgetPresentation.Shape.ROW -> ScheduleRow(data)
                WidgetPresentation.Shape.MEDIUM -> ScheduleMedium(data)
            }
        }
    }
}

private fun scheduleDay(data: WidgetData): String =
    if (data.scopeDate.isAfter(data.now.toLocalDate())) "明天" else "今天"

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

internal data class ScheduleHeading(val title: String, val week: String, val stacked: Boolean, val height: Float)

internal fun scheduleHeading(data: WidgetData, measure: WidgetMeasure, list: Boolean, showWeek: Boolean = true): ScheduleHeading {
    val weekday = ScheduleTimes.dayNames[data.scopeDate.dayOfWeek.value - 1]
    val fullTitle = if (list || data.scopeDate.isAfter(data.now.toLocalDate())) "${scheduleDay(data)} / $weekday" else weekday
    val title = if (measure.textWidth(fullTitle, Type.title, true) <= measure.width) fullTitle else scheduleDay(data)
    val week = if (showWeek) data.week?.let { "第${it}周" }.orEmpty() else ""
    val stacked = measure.textWidth(title, Type.title, true) + measure.textWidth(week, Type.label, true) + 8f > measure.width
    val height = measure.line(Type.title) * measure.lines(title, Type.title, bold = true) +
        if (stacked && week.isNotEmpty()) measure.line(Type.label) * measure.lines(week, Type.label, bold = true) else 0f
    return ScheduleHeading(title, week, stacked, height)
}

@Composable
private fun ScheduleHeader(heading: ScheduleHeading, measure: WidgetMeasure) {
    val color = subColor(dark())
    if (heading.stacked) {
        Column(GlanceModifier.fillMaxWidth()) {
            WText(measure.wrap(heading.title, Type.title, bold = true), Type.title.sp, true, color,
                maxLines = measure.lines(heading.title, Type.title, bold = true))
            if (heading.week.isNotEmpty()) WText(measure.wrap(heading.week, Type.label, bold = true), Type.label.sp, true, color,
                maxLines = measure.lines(heading.week, Type.label, bold = true))
        }
    } else {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            WText(heading.title, Type.title.sp, true, color, modifier = GlanceModifier.defaultWeight())
            if (heading.week.isNotEmpty()) WText(heading.week, Type.label.sp, true, color, align = TextAlign.End)
        }
    }
}

@Composable
private fun ScheduleEmpty(data: WidgetData, measure: WidgetMeasure, modifier: GlanceModifier, height: Float = measure.height) {
    Box(modifier, contentAlignment = Alignment.Center) {
        val label = WidgetPresentation.scheduleEmpty(data)
        WText(measure.wrap(label, Type.body), Type.body.sp, false, subColor(dark()),
            maxLines = minOf(measure.lines(label, Type.body), (height / measure.line(Type.body)).toInt().coerceAtLeast(1)),
            modifier = GlanceModifier.fillMaxWidth(), align = TextAlign.Center)
    }
}

internal data class ScheduleCourseLayout(
    val stacked: Boolean, val padding: Float, val textWidth: Float, val timeWidth: Float,
    val showTime: Boolean, val timeLines: Int, val nameLines: Int, val minimumHeight: Float,
)

internal fun scheduleCourseLayout(measure: WidgetMeasure, lesson: CourseBlock, times: Pair<String, String>): ScheduleCourseLayout {
    val stacked = measure.width < 190f * measure.scale
    val padding = if (stacked) 4f else 8f
    val width = measure.width - padding * 2f
    val timeWidth = maxOf(measure.textWidth(times.first, Type.label), measure.textWidth(times.second, Type.label)) + 2f
    val showTime = !stacked && width >= timeWidth + 110f * measure.scale
    val textWidth = if (stacked) width else width - 12f - if (showTime) timeWidth + 8f else 0f
    val timeLines = listOf(times.first, times.second).filter { it.isNotEmpty() }
        .sumOf { measure.lines(it, Type.label, textWidth) }
    val nameLines = measure.lines(lesson.name, Type.body, textWidth, true)
    val body = measure.line(Type.body) * nameLines
    val minimum = if (stacked) body + measure.line(Type.label) * timeLines + 7f
        else maxOf(body + if (scheduleInfo(lesson).isNotEmpty()) measure.line(Type.label) else 0f,
            if (showTime) measure.line(Type.label) * 2 else 0f) + 12f
    return ScheduleCourseLayout(stacked, padding, textWidth, timeWidth, showTime, timeLines, nameLines, minimum)
}

internal data class ScheduleListPlan(val count: Int, val rowHeight: Float)

internal fun scheduleListPlan(measure: WidgetMeasure, header: Float, footer: Float, minimumHeights: List<Float>): ScheduleListPlan {
    val available = (measure.height - header - 8f - footer).coerceAtLeast(0f)
    var count = minOf(minimumHeights.size, if (measure.height >= 329f) 5 else if (measure.height >= 202f) 3 else 2)
    while (count > 0 && (available - (count - 1) * 8f) / count < minimumHeights.take(count).max()) count--
    return ScheduleListPlan(count, ((available - (count - 1).coerceAtLeast(0) * 8f) / count.coerceAtLeast(1)).coerceAtLeast(1f))
}

@Composable
private fun ScheduleList(data: WidgetData) {
    val isDark = dark()
    val measure = widgetMeasure()
    val heading = scheduleHeading(data, measure, list = true)
    val status = WidgetPresentation.scheduleStaleLabel(data)
    val statusLines = measure.lines(status, Type.caption)
    val showStatus = (data.scheduleStale || !data.scheduleImported || data.scheduleLastSyncAt <= 0L) &&
        measure.height >= heading.height + 8f + measure.line(Type.body) + 12f + measure.line(Type.caption) * statusLines + 4f
    val footer = if (showStatus) measure.line(Type.caption) * statusLines + 4f else 0f
    val minimums = data.lessons.map { scheduleCourseLayout(measure, it, scheduleTimes(data, it)).minimumHeight }
    val plan = scheduleListPlan(measure, heading.height, footer, minimums)
    if (data.lessons.isNotEmpty() && plan.count == 0) {
        ScheduleMedium(data)
        return
    }
    val slots = plan.count
    SolidCard(openTab = 1, surface = WidgetSurface.LIST) {
        Column(GlanceModifier.fillMaxSize()) {
            ScheduleHeader(heading, measure)
            Spacer(GlanceModifier.height(8.dp))
            if (slots == 0) ScheduleEmpty(data, measure, GlanceModifier.fillMaxWidth().defaultWeight(),
                measure.height - heading.height - 8f - footer)
            else data.lessons.take(slots).forEachIndexed { index, lesson ->
                ScheduleCourseCard(data, lesson, measure, plan.rowHeight)
                if (index < slots - 1) Spacer(GlanceModifier.height(8.dp))
            }
            if (showStatus) {
                Spacer(GlanceModifier.height(4.dp))
                WText(status, Type.caption.sp, false, mutedColor(isDark), maxLines = statusLines,
                    modifier = GlanceModifier.fillMaxWidth(), align = TextAlign.End)
            }
        }
    }
}

@Composable
private fun ScheduleCourseCard(data: WidgetData, lesson: CourseBlock, measure: WidgetMeasure, height: Float) {
    val isDark = dark()
    val active = ScheduleTimes.isOngoing(lesson, data.termStart, data.now)
    val times = scheduleTimes(data, lesson)
    val layout = scheduleCourseLayout(measure, lesson, times)
    val palette = widgetPalette()
    val background = if (active) fixedColor(Color(palette.statusBg)) else itemColor(isDark)
    val modifier = GlanceModifier.fillMaxWidth().height(height.dp).background(background).cornerRadius(WidgetStyle.itemRadius)
    if (layout.stacked) {
        val timeHeight = measure.line(Type.label) * layout.timeLines
        val nameHeight = measure.line(Type.body) * layout.nameLines
        val room = measure.wrap(lesson.room, Type.label, layout.textWidth)
        val showRoom = lesson.room.isNotBlank() && height >= timeHeight + nameHeight + measure.line(Type.label) * room.lines().size + 7f
        val maxName = ((height - timeHeight - 7f - if (showRoom) measure.line(Type.label) * room.lines().size else 0f) /
            measure.line(Type.body)).toInt().coerceAtLeast(1)
        Column(modifier.padding(horizontal = layout.padding.dp, vertical = 2.dp)) {
            Box(GlanceModifier.width(16.dp).height(3.dp).cornerRadius(2.dp).background(informationAccent(CourseColors.tint(lesson.name)))) {}
            WText(measure.wrap(times.first, Type.label, layout.textWidth), Type.label.sp, false, subColor(isDark),
                maxLines = measure.lines(times.first, Type.label, layout.textWidth))
            if (times.second.isNotEmpty()) WText(measure.wrap(times.second, Type.label, layout.textWidth), Type.label.sp, false, subColor(isDark),
                maxLines = measure.lines(times.second, Type.label, layout.textWidth))
            WText(measure.wrap(lesson.name, Type.body, layout.textWidth, true), Type.body.sp, true, textColor(isDark), maxLines = maxName)
            if (showRoom) WText(room, Type.label.sp, false, subColor(isDark), maxLines = room.lines().size)
        }
    } else {
        Row(modifier.padding(horizontal = layout.padding.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            ScheduleLesson(data, lesson, measure, measure.width - layout.padding * 2f, height - 12f, Type.body)
        }
    }
}

/** 列表与横条共用时间列、课程色条与正文预算。 */
@Composable
private fun RowScope.ScheduleLesson(data: WidgetData, lesson: CourseBlock, measure: WidgetMeasure, width: Float, height: Float, titleSize: Float) {
    val isDark = dark()
    val times = scheduleTimes(data, lesson)
    val timeWidth = maxOf(measure.textWidth(times.first, Type.label), measure.textWidth(times.second, Type.label)) + 2f
    val showTime = width >= timeWidth + 110f * measure.scale && height >= measure.line(Type.label) * 2
    if (showTime) {
        Column(GlanceModifier.width(timeWidth.dp)) {
            WText(times.first, Type.label.sp, false, subColor(isDark))
            if (times.second.isNotEmpty()) WText(times.second, Type.label.sp, false, subColor(isDark))
        }
        Spacer(GlanceModifier.width(8.dp))
    }
    Box(GlanceModifier.width(4.dp).height(minOf(height, 32f).coerceAtLeast(1f).dp).cornerRadius(2.dp)
        .background(informationAccent(CourseColors.tint(lesson.name)))) {}
    Spacer(GlanceModifier.width(8.dp))
    val availableText = width - 12f - if (showTime) timeWidth + 8f else 0f
    val countdown = WidgetPresentation.nextCountdown(data.scope, lesson, data.now.toLocalTime())
    val countdownWidth = measure.textWidth(countdown, Type.label, true)
    val showCountdown = ScheduleTimes.isOngoing(lesson, data.termStart, data.now) &&
        availableText >= measure.textWidth(lesson.name, titleSize, true) + countdownWidth + 16f &&
        availableText - countdownWidth - 8f >= 100f * measure.scale
    val textWidth = availableText - if (showCountdown) countdownWidth + 8f else 0f
    val nameLines = measure.lines(lesson.name, titleSize, textWidth, true)
    val info = scheduleInfo(lesson).ifBlank { times.first }
    val infoLines = measure.lines(info, Type.label, textWidth)
    val showInfo = infoLines <= 2 && height >= measure.line(titleSize) * nameLines + measure.line(Type.label) * infoLines
    Column(GlanceModifier.defaultWeight()) {
        WText(measure.wrap(lesson.name, titleSize, textWidth, true), titleSize.sp, true, textColor(isDark), maxLines =
            ((height - if (showInfo) measure.line(Type.label) * infoLines else 0f) / measure.line(titleSize)).toInt().coerceAtLeast(1))
        if (showInfo) WText(measure.wrap(info, Type.label, textWidth), Type.label.sp, false, subColor(isDark), maxLines = infoLines)
    }
    if (showCountdown) {
        Spacer(GlanceModifier.width(8.dp))
        WText(countdown, Type.label.sp, true, accentFg(isDark), modifier = GlanceModifier.width(countdownWidth.dp), align = TextAlign.End)
    }
}

internal data class ScheduleFocusPlan(
    val heading: ScheduleHeading, val showHeader: Boolean, val titleSize: Float, val name: String, val nameLines: Int,
    val time: String, val room: String, val footer: String, val bodyHeight: Float, val usedHeight: Float,
)

internal fun scheduleFocusPlan(data: WidgetData, measure: WidgetMeasure): ScheduleFocusPlan {
    val next = data.lessons.firstOrNull()
    val titleSize = if (measure.width < 90f * measure.scale) Type.body else Type.headline
    val fullHeader = scheduleHeading(data, measure, list = false)
    val heading = scheduleHeading(data, measure, list = false,
        showWeek = measure.height >= fullHeader.height + 8f + measure.line(titleSize) * 2 + measure.line(Type.label))
    val showHeader = measure.height >= heading.height + 8f + measure.line(titleSize) * 2
    val header = if (showHeader) heading.height + 8f else 0f
    val body = measure.height - header
    val name = measure.wrap(next?.name.orEmpty(), titleSize, bold = true)
    val nameHeight = measure.line(titleSize) * name.lines().size
    val reservedName = minOf(nameHeight, measure.line(titleSize) * 2)
    val times = next?.let { scheduleTimes(data, it) } ?: ("" to "")
    val fullTime = listOf(times.first, times.second).filter { it.isNotEmpty() }.joinToString("–")
    val fullTimeHeight = measure.line(Type.label) * measure.lines(fullTime, Type.label) + 2f
    val candidateTime = if (body >= reservedName + fullTimeHeight) fullTime else times.first
    val time = if (next != null && body >= reservedName + measure.line(Type.label) * measure.lines(candidateTime, Type.label) + 2f)
        measure.wrap(candidateTime, Type.label) else ""
    val timeHeight = if (time.isNotEmpty()) measure.line(Type.label) * time.lines().size + 2f else 0f
    val candidateRoom = measure.wrap(next?.room.orEmpty(), Type.label)
    val room = candidateRoom.takeIf { it.isNotBlank() && body >=
        nameHeight + timeHeight + measure.line(Type.label) * it.lines().size + 2f }.orEmpty()
    val roomHeight = if (room.isNotEmpty()) measure.line(Type.label) * room.lines().size + 2f else 0f
    val remaining = if (data.scheduleStale) "较久未同步" else "另有 ${data.lessons.size - 1} 堂课"
    val candidateFooter = measure.wrap(remaining, Type.caption)
    val footer = candidateFooter.takeIf { next != null && (data.scheduleStale || data.lessons.size > 1) &&
        body >= nameHeight + timeHeight + roomHeight + measure.line(Type.caption) * it.lines().size + 8f }.orEmpty()
    val footerHeight = if (footer.isNotEmpty()) measure.line(Type.caption) * footer.lines().size + 8f else 0f
    val nameLines = minOf(name.lines().size,
        ((body - timeHeight - roomHeight - footerHeight) / measure.line(titleSize)).toInt().coerceAtLeast(1))
    return ScheduleFocusPlan(heading, showHeader, titleSize, name, nameLines, time, room, footer, body,
        header + (if (next != null) measure.line(titleSize) * nameLines else 0f) + timeHeight + roomHeight + footerHeight)
}

@Composable
private fun ScheduleMedium(data: WidgetData) {
    val isDark = dark()
    val measure = widgetMeasure()
    val plan = scheduleFocusPlan(data, measure)
    SolidCard(openTab = 1) {
        Column(GlanceModifier.fillMaxSize()) {
            if (plan.showHeader) {
                ScheduleHeader(plan.heading, measure)
                Spacer(GlanceModifier.height(8.dp))
            }
            if (data.lessons.isEmpty()) ScheduleEmpty(data, measure, GlanceModifier.fillMaxWidth().defaultWeight(), plan.bodyHeight)
            else {
                Spacer(GlanceModifier.defaultWeight())
                WText(plan.name, plan.titleSize.sp, true, textColor(isDark), maxLines = plan.nameLines)
                if (plan.time.isNotEmpty()) WText(plan.time, Type.label.sp, false, subColor(isDark), maxLines = plan.time.lines().size,
                    modifier = GlanceModifier.padding(top = 2.dp))
                if (plan.room.isNotEmpty()) WText(plan.room, Type.label.sp, false, subColor(isDark), maxLines = plan.room.lines().size,
                    modifier = GlanceModifier.padding(top = 2.dp))
                if (plan.footer.isNotEmpty()) WText(plan.footer, Type.caption.sp, false, mutedColor(isDark), maxLines = plan.footer.lines().size,
                    modifier = GlanceModifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun ScheduleRow(data: WidgetData) {
    val measure = widgetMeasure()
    val next = data.lessons.firstOrNull()
    SolidCard(openTab = 1) {
        Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            if (next == null) ScheduleEmpty(data, measure, GlanceModifier.fillMaxSize())
            else ScheduleLesson(data, next, measure, measure.width, measure.height, Type.body)
        }
    }
}

class ScheduleWideReceiver : GdustWidgetReceiver() { override val glanceAppWidget = ScheduleWidget() }
class ScheduleMediumReceiver : GdustWidgetReceiver() { override val glanceAppWidget = ScheduleWidget() }
class ScheduleTallReceiver : GdustWidgetReceiver() { override val glanceAppWidget = ScheduleWidget() }
class ScheduleLongReceiver : GdustWidgetReceiver() { override val glanceAppWidget = ScheduleWidget() }
class ScheduleRowReceiver : GdustWidgetReceiver() { override val glanceAppWidget = ScheduleWidget() }
