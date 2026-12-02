package com.menglimi.gdust.v2.ui

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** 左划下一日、右划上一日；一次完整手势最多移动一日。 */
internal fun dateSwipeDayOffset(distance: Float, threshold: Float): Int = when {
    !distance.isFinite() || !threshold.isFinite() || threshold <= 0f || abs(distance) < threshold -> 0
    distance < 0f -> 1
    else -> -1
}

/** 紧凑周视图只选择可见日期；周边界继续由周选择器/翻周控制。 */
internal fun adjacentVisibleDay(days: List<Int>, selectedDay: Int, offset: Int): Int {
    val index = days.indexOf(selectedDay)
    if (index < 0) return selectedDay
    return days[(index + offset.coerceIn(-1, 1)).coerceIn(days.indices)]
}

/** 没有学期起始日时，以缓存周次对应的固定锚点计算，不随跨午夜后的实时今天漂移。 */
internal fun selectedScheduleWeek(
    termStart: LocalDate?,
    currentWeek: Int?,
    anchorDate: LocalDate,
    selectedDate: LocalDate,
): Int? {
    if (termStart != null) return Math.floorDiv(ChronoUnit.DAYS.between(termStart, selectedDate), 7L).toInt() + 1
    val anchorWeek = currentWeek?.takeIf { it > 0 } ?: return null
    val anchorMonday = anchorDate.minusDays(anchorDate.dayOfWeek.value - 1L)
    val selectedMonday = selectedDate.minusDays(selectedDate.dayOfWeek.value - 1L)
    return anchorWeek + (ChronoUnit.DAYS.between(anchorMonday, selectedMonday) / 7L).toInt()
}

internal enum class DateCourseStatus(val label: String) {
    NotStarted("未开始"), Ongoing("进行中"), Ended("已结束"), Unknown("时间待确认"),
}

/** 日期切换动效的横向距离；下一日向左、上一日向右，且不涉及缩放或模糊。 */
internal fun dateContentSlideOffset(width: Int, direction: Int, entering: Boolean): Int =
    ((width.coerceAtLeast(0) * 0.08f).toInt() * direction.coerceIn(-1, 1)) * if (entering) -1 else 1

/** 按学期与实际日期分别保存今日课程列表折叠状态。 */
internal fun todayCourseExpansionKey(year: String?, semester: String?, startDate: String?, date: LocalDate): String =
    "today_schedule_expanded_${year.orEmpty()}_${semester.orEmpty()}_${startDate.orEmpty()}_${date.toEpochDay()}"

/** 未知时间不能推断课程已结束；空列表也不构成“全部结束”。 */
internal fun allCoursesEnded(statuses: List<DateCourseStatus>): Boolean =
    statuses.isNotEmpty() && statuses.all { it == DateCourseStatus.Ended }

/** 先校验时间，再比较完整日期；其他日期不能被当前钟点误标为进行中。 */
internal fun dateCourseStatus(
    date: LocalDate,
    now: LocalDateTime,
    start: LocalTime?,
    end: LocalTime?,
): DateCourseStatus = when {
    start == null || end == null || !end.isAfter(start) -> DateCourseStatus.Unknown
    date.isBefore(now.toLocalDate()) -> DateCourseStatus.Ended
    date.isAfter(now.toLocalDate()) -> DateCourseStatus.NotStarted
    now.toLocalTime().isBefore(start) -> DateCourseStatus.NotStarted
    !now.toLocalTime().isBefore(end) -> DateCourseStatus.Ended
    else -> DateCourseStatus.Ongoing
}
