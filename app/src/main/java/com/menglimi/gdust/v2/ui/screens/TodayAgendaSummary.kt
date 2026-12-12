package com.menglimi.gdust.v2.ui.screens

import com.menglimi.gdust.v2.data.CalendarInfo
import com.menglimi.gdust.v2.data.CourseBlock
import com.menglimi.gdust.v2.ui.DateCourseGroups
import com.menglimi.gdust.v2.ui.DateCourseStatus
import com.menglimi.gdust.v2.ui.dateCourseStatus
import com.menglimi.gdust.v2.ui.groupDateCourses
import com.menglimi.gdust.v2.ui.schedule.ScheduleTimes
import com.menglimi.gdust.v2.ui.scheduleWeekStart
import com.menglimi.gdust.v2.ui.selectedScheduleWeek
import com.menglimi.gdust.v2.ui.todayAssistantCourseIndex
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** 当日课表的可信程度：只有确认已导入且覆盖所选日期时，空列表才能解释为“无课”。 */
internal enum class TodayAgendaDataState {
    Confirmed,
    NotImported,
    DateUnconfirmed,
    CoverageMissing,
}

internal data class TodayAgendaSummary(
    val title: String,
    val trailing: String,
)

/** 日期切换的进出画面共用同一份解析，课程、摘要和英雄卡始终属于各自的日期。 */
internal class TodaySchedule(
    blocks: List<CourseBlock>,
    private val calendar: CalendarInfo?,
    private val source: String,
    private val imported: Boolean,
    private val anchor: LocalDate,
) {
    private val datedBlocks = blocks.map { it to parseTodayScheduleDate(it.date) }
    private val termStart = parseTodayScheduleDate(calendar?.startDate.orEmpty())

    fun weekAt(date: LocalDate): Int? = selectedScheduleWeek(termStart, calendar?.week, anchor, date)

    fun agendaAt(date: LocalDate, now: LocalDateTime): TodayAgenda {
        val week = weekAt(date)
        val courses = datedBlocks.filter { (block, blockDate) ->
            if (blockDate != null) blockDate == date
            else week != null && block.week == week && block.day == date.dayOfWeek.value
        }.map { it.first }
            .distinctBy { listOf(it.name.trim(), it.room.trim(), it.teacher.trim(), it.startSection, it.endSection) }
            .sortedBy { it.startSection }
            .map(::TodayCourse)
        val dataState = todayAgendaDataState(
            imported = imported,
            scheduleSource = source,
            dateWeek = week,
            hasUndatedBlocks = datedBlocks.any { it.second == null },
            hasBlocksInSelectedWeek = datedBlocks.any { (block, blockDate) ->
                if (blockDate != null) scheduleWeekStart(blockDate) == scheduleWeekStart(date)
                else week != null && block.week == week
            },
        )
        val statuses = courses.map { it.statusAt(now, date) }
        val counts = statuses.groupingBy { it }.eachCount()
        val isToday = date == now.toLocalDate()
        return TodayAgenda(
            courses = courses,
            groups = groupDateCourses(courses) { it.statusAt(now, date) },
            nextCourse = if (isToday) todayAssistantCourseIndex(statuses)?.let(courses::get) else null,
            dataState = dataState,
            summary = todayAgendaSummary(
                isToday, courses.size, counts[DateCourseStatus.NotStarted] ?: 0,
                counts[DateCourseStatus.Ongoing] ?: 0, counts[DateCourseStatus.Ended] ?: 0,
                counts[DateCourseStatus.Unknown] ?: 0, courses.isNotEmpty(), dataState,
            ),
            hint = when {
                dataState == TodayAgendaDataState.DateUnconfirmed || DateCourseStatus.Unknown in statuses ->
                    "部分课程日期或时间待确认，请以完整课表为准"
                (counts[DateCourseStatus.Ongoing] ?: 0) > 1 -> "课程时间重叠，请查看下方安排"
                isToday && courses.isNotEmpty() && statuses.all { it == DateCourseStatus.Ended } -> "今日课程已全部结束"
                else -> null
            },
        )
    }
}

internal data class TodayAgenda(
    val courses: List<TodayCourse>,
    val groups: DateCourseGroups<TodayCourse>,
    val nextCourse: TodayCourse?,
    val dataState: TodayAgendaDataState,
    val summary: TodayAgendaSummary,
    val hint: String?,
)

internal data class TodayCourse(val block: CourseBlock) {
    val start: LocalTime? = runCatching { LocalTime.parse(ScheduleTimes.start(block.startSection)) }.getOrNull()
    val end: LocalTime? = runCatching { LocalTime.parse(ScheduleTimes.end(block.endSection)) }.getOrNull()
    val timeRange: String = if (start != null && end != null && end.isAfter(start)) "$start - $end" else "时间待确认"
    val sectionLabel: String = when {
        block.startSection < 1 || block.endSection < block.startSection -> "节次待确认"
        block.startSection == block.endSection -> "第 ${block.startSection} 节"
        else -> "第 ${block.startSection}-${block.endSection} 节"
    }

    fun metadata(showTeacher: Boolean): String = listOf(
        block.room.ifBlank { "教室待定" }, block.teacher.takeIf { showTeacher }.orEmpty(),
    ).filter { it.isNotBlank() }.joinToString(" · ")

    fun statusAt(now: LocalDateTime, date: LocalDate): DateCourseStatus = dateCourseStatus(date, now, start, end)
}

internal fun parseTodayScheduleDate(value: String): LocalDate? = runCatching {
    LocalDate.parse(value.trim().substringBefore('T').substringBefore(' ').replace('/', '-'))
}.getOrNull()

/** 未导入优先于日期待确认，日期待确认优先于缓存未覆盖，避免把“尚未同步”误写成“暂无课程”。 */
internal fun todayAgendaDataState(
    imported: Boolean,
    scheduleSource: String,
    dateWeek: Int?,
    hasUndatedBlocks: Boolean,
    hasBlocksInSelectedWeek: Boolean,
): TodayAgendaDataState = when {
    !imported -> TodayAgendaDataState.NotImported
    dateWeek == null && hasUndatedBlocks -> TodayAgendaDataState.DateUnconfirmed
    scheduleSource != "zf_term" && scheduleSource != "cloud_import" && !hasBlocksInSelectedWeek -> TodayAgendaDataState.CoverageMissing
    else -> TodayAgendaDataState.Confirmed
}

internal fun todayAgendaSummary(
    isToday: Boolean,
    total: Int,
    notStarted: Int,
    ongoing: Int,
    ended: Int,
    unknown: Int = 0,
    hasCourses: Boolean = true,
    dataState: TodayAgendaDataState = TodayAgendaDataState.Confirmed,
): TodayAgendaSummary = TodayAgendaSummary(
    title = if (dataState == TodayAgendaDataState.Confirmed && hasCourses) {
        "${if (isToday) "今日" else "当日"}安排 · $total 门"
    } else {
        "${if (isToday) "今日" else "当日"}安排"
    },
    trailing = when (dataState) {
        TodayAgendaDataState.NotImported -> "尚未导入课表"
        TodayAgendaDataState.DateUnconfirmed -> "课表日期待确认"
        TodayAgendaDataState.CoverageMissing -> "课表尚未同步"
        TodayAgendaDataState.Confirmed -> when {
            !hasCourses -> "暂无课程"
            !isToday -> "课程预览"
            unknown > 0 -> "待上 $notStarted · 进行 $ongoing · 结束 $ended · 待确认 $unknown"
            else -> "待上 $notStarted · 进行 $ongoing · 结束 $ended"
        }
    },
)
