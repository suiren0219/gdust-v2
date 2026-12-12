package com.menglimi.gdust.v2.ui

import com.menglimi.gdust.v2.ui.screens.TodayAgendaSummary
import com.menglimi.gdust.v2.ui.screens.todayAgendaSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class DateNavigationTest {
    @Test
    fun todayAgendaSummaryCombinesCourseTotalAndStatusCounts() {
        assertEquals(
            TodayAgendaSummary("今日安排 · 2 门", "待上 0 · 进行 0 · 结束 2"),
            todayAgendaSummary(true, total = 2, notStarted = 0, ongoing = 0, ended = 2),
        )
        assertEquals(
            TodayAgendaSummary("今日安排 · 2 门", "待上 0 · 进行 0 · 结束 1 · 待确认 1"),
            todayAgendaSummary(true, total = 2, notStarted = 0, ongoing = 0, ended = 1, unknown = 1),
        )
        assertEquals(
            TodayAgendaSummary("当日安排 · 3 门", "课程预览"),
            todayAgendaSummary(false, total = 3, notStarted = 1, ongoing = 1, ended = 1),
        )
        assertEquals(
            TodayAgendaSummary("今日安排", "暂无课程"),
            todayAgendaSummary(true, total = 0, notStarted = 0, ongoing = 0, ended = 0, hasCourses = false),
        )
        assertEquals(
            TodayAgendaSummary("当日安排", "暂无课程"),
            todayAgendaSummary(false, total = 0, notStarted = 0, ongoing = 0, ended = 0, hasCourses = false),
        )
    }

    @Test
    fun horizontalSwipeRequiresThresholdAndMovesOnlyOneDay() {
        assertEquals(0, dateSwipeDayOffset(-63f, 64f))
        assertEquals(0, dateSwipeDayOffset(63f, 64f))
        assertEquals(1, dateSwipeDayOffset(-64f, 64f))
        assertEquals(-1, dateSwipeDayOffset(64f, 64f))
        assertEquals(1, dateSwipeDayOffset(-640f, 64f))
        assertEquals(-1, dateSwipeDayOffset(640f, 64f))
    }

    @Test
    fun invalidGestureValuesNeverSwitchDates() {
        assertEquals(0, dateSwipeDayOffset(Float.NaN, 64f))
        assertEquals(0, dateSwipeDayOffset(Float.POSITIVE_INFINITY, 64f))
        assertEquals(0, dateSwipeDayOffset(100f, 0f))
        assertEquals(0, dateSwipeDayOffset(100f, -1f))
        assertEquals(0, dateSwipeDayOffset(100f, Float.NaN))
    }

    @Test
    fun compactAgendaUsesVisibleDaysAndStopsAtWeekBoundary() {
        val days = listOf(1, 2, 3, 4, 5, 7)
        assertEquals(7, adjacentVisibleDay(days, 5, 1))
        assertEquals(5, adjacentVisibleDay(days, 7, -1))
        assertEquals(7, adjacentVisibleDay(days, 7, 1))
        assertEquals(1, adjacentVisibleDay(days, 1, -1))
        assertEquals(3, adjacentVisibleDay(days, 2, 100))
        assertEquals(6, adjacentVisibleDay(days, 6, 1))
        assertEquals(1, adjacentVisibleDay(emptyList(), 1, 1))
    }

    @Test
    fun termStartDeterminesWeekAndKeepsPreTermWeekAtZero() {
        val termStart = LocalDate.of(2026, 8, 31)
        assertEquals(0, selectedScheduleWeek(termStart, 99, termStart, termStart.minusDays(1)))
        assertEquals(1, selectedScheduleWeek(termStart, 99, termStart, termStart.plusDays(6)))
        assertEquals(2, selectedScheduleWeek(termStart, 99, termStart, termStart.plusDays(7)))
    }

    @Test
    fun fallbackWeekUsesFixedAnchorAcrossMondayAndYearBoundary() {
        val anchor = LocalDate.of(2027, 1, 3)
        assertEquals(9, selectedScheduleWeek(null, 9, anchor, LocalDate.of(2026, 12, 28)))
        assertEquals(10, selectedScheduleWeek(null, 9, anchor, LocalDate.of(2027, 1, 4)))
        assertEquals(8, selectedScheduleWeek(null, 9, anchor, LocalDate.of(2026, 12, 27)))
    }

    @Test
    fun missingCalendarAnchorDoesNotInventWeekNumbers() {
        val date = LocalDate.of(2026, 12, 2)
        assertNull(selectedScheduleWeek(null, null, date, date.plusDays(1)))
        assertNull(selectedScheduleWeek(null, 0, date, date.minusDays(1)))
    }

    @Test
    fun sameWallClockTimeOnOtherDatesIsNeverOngoing() {
        val now = LocalDateTime.of(2026, 12, 2, 8, 45)
        val start = LocalTime.of(8, 30)
        val end = LocalTime.of(9, 15)
        assertEquals(DateCourseStatus.Ended, dateCourseStatus(now.toLocalDate().minusDays(1), now, start, end))
        assertEquals(DateCourseStatus.Ongoing, dateCourseStatus(now.toLocalDate(), now, start, end))
        assertEquals(DateCourseStatus.NotStarted, dateCourseStatus(now.toLocalDate().plusDays(1), now, start, end))
    }

    @Test
    fun courseTimeUsesInclusiveStartAndExclusiveEnd() {
        val date = LocalDate.of(2026, 12, 2)
        val start = LocalTime.of(8, 30)
        val end = LocalTime.of(9, 15)
        assertEquals(DateCourseStatus.NotStarted, dateCourseStatus(date, date.atTime(8, 29, 59), start, end))
        assertEquals(DateCourseStatus.Ongoing, dateCourseStatus(date, date.atTime(start), start, end))
        assertEquals(DateCourseStatus.Ongoing, dateCourseStatus(date, date.atTime(9, 14, 59), start, end))
        assertEquals(DateCourseStatus.Ended, dateCourseStatus(date, date.atTime(end), start, end))
    }

    @Test
    fun midnightRolloverKeepsBrowsedDateInThePast() {
        val now = LocalDateTime.of(2027, 1, 1, 0, 0)
        val start = LocalTime.of(8, 30)
        val end = LocalTime.of(9, 15)
        assertEquals(DateCourseStatus.Ended, dateCourseStatus(LocalDate.of(2026, 12, 31), now, start, end))
        assertEquals(DateCourseStatus.NotStarted, dateCourseStatus(now.toLocalDate(), now, start, end))
    }

    @Test
    fun allCoursesEndedRequiresEveryCourseToHaveEnded() {
        assertEquals(false, allCoursesEnded(emptyList()))
        assertEquals(false, allCoursesEnded(listOf(DateCourseStatus.Ended, DateCourseStatus.Unknown)))
        assertEquals(false, allCoursesEnded(listOf(DateCourseStatus.Ended, DateCourseStatus.Ongoing)))
        assertEquals(true, allCoursesEnded(listOf(DateCourseStatus.Ended, DateCourseStatus.Ended)))
    }

    @Test
    fun dateTransitionSlidesOnlyASmallDistanceInSwipeDirection() {
        assertEquals(8, dateContentSlideOffset(100, 1, entering = true))
        assertEquals(-8, dateContentSlideOffset(100, 1, entering = false))
        assertEquals(-8, dateContentSlideOffset(100, -1, entering = true))
        assertEquals(8, dateContentSlideOffset(100, -1, entering = false))
        assertEquals(0, dateContentSlideOffset(-20, 1, entering = true))
    }

    @Test
    fun endedCourseExpansionIsScopedToTermAndSelectedDate() {
        val monday = LocalDate.of(2026, 12, 7)
        val tuesday = monday.plusDays(1)
        val mondayKey = todayEndedCourseExpansionKey("2026", "1", "2026-09-01", monday)
        assertEquals(mondayKey, todayEndedCourseExpansionKey("2026", "1", "2026-09-01", monday))
        assertEquals(false, mondayKey == todayEndedCourseExpansionKey("2026", "1", "2026-09-01", tuesday))
        assertEquals(false, mondayKey == todayEndedCourseExpansionKey("2026", "2", "2026-09-01", monday))
    }

    @Test
    fun courseGroupsKeepUnknownAndUpcomingVisible() {
        val groups = groupDateCourses(listOf("ended", "unknown", "ongoing", "upcoming")) {
            when (it) {
                "ended" -> DateCourseStatus.Ended
                "unknown" -> DateCourseStatus.Unknown
                "ongoing" -> DateCourseStatus.Ongoing
                else -> DateCourseStatus.NotStarted
            }
        }
        assertEquals(listOf("unknown", "ongoing", "upcoming"), groups.notEnded)
        assertEquals(listOf("ended"), groups.ended)
    }

    @Test
    fun assistantPrefersOngoingThenUpcomingAndIgnoresEnded() {
        assertEquals(1, todayAssistantCourseIndex(listOf(DateCourseStatus.Ended, DateCourseStatus.Ongoing, DateCourseStatus.NotStarted)))
        assertEquals(2, todayAssistantCourseIndex(listOf(DateCourseStatus.Ended, DateCourseStatus.Unknown, DateCourseStatus.NotStarted)))
        assertNull(todayAssistantCourseIndex(listOf(DateCourseStatus.Ended, DateCourseStatus.Unknown)))
    }

    @Test
    fun connectedSummaryOnlyUsesExplicitConnectedSuffix() {
        assertEquals(true, isConnectedServiceSummaryPart("教务：已连接"))
        assertEquals(false, isConnectedServiceSummaryPart("教务：连接中"))
        assertEquals(false, isConnectedServiceSummaryPart("教务：待验证"))
    }

    @Test
    fun calendarWeekStartIsSharedAcrossSundayAndNewYear() {
        val monday = LocalDate.of(2026, 12, 28)
        (0L..6L).forEach { assertEquals(monday, scheduleWeekStart(monday.plusDays(it))) }
        assertEquals(monday.plusWeeks(1), scheduleWeekStart(LocalDate.of(2027, 1, 4)))
    }

    @Test
    fun dateTransitionClampsDirectionAndHonorsStationarySelection() {
        assertEquals(0, dateContentSlideOffset(100, 0, entering = true))
        assertEquals(8, dateContentSlideOffset(100, 99, entering = true))
        assertEquals(8, dateContentSlideOffset(100, -99, entering = false))
        assertEquals(0, dateSwipeDayOffset(-0f, 64f))
        assertEquals(0, dateSwipeDayOffset(Float.NEGATIVE_INFINITY, 64f))
        assertEquals(0, dateSwipeDayOffset(100f, Float.POSITIVE_INFINITY))
    }

    @Test
    fun unknownOrReversedTimesStayUnknownOnEveryDate() {
        val now = LocalDateTime.of(2026, 12, 2, 8, 45)
        val start = LocalTime.of(8, 30)
        val end = LocalTime.of(9, 15)
        listOf(-1L, 0L, 1L).forEach { offset ->
            val date = now.toLocalDate().plusDays(offset)
            assertEquals(DateCourseStatus.Unknown, dateCourseStatus(date, now, null, end))
            assertEquals(DateCourseStatus.Unknown, dateCourseStatus(date, now, start, null))
            assertEquals(DateCourseStatus.Unknown, dateCourseStatus(date, now, start, start))
            assertEquals(DateCourseStatus.Unknown, dateCourseStatus(date, now, end, start))
        }
    }
}
