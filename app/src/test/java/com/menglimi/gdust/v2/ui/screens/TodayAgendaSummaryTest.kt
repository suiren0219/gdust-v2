package com.menglimi.gdust.v2.ui.screens

import com.menglimi.gdust.v2.data.CalendarInfo
import com.menglimi.gdust.v2.data.CourseBlock
import com.menglimi.gdust.v2.ui.DateCourseStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class TodayAgendaSummaryTest {
    private val monday = LocalDate.of(2026, 12, 7)
    private val calendar = CalendarInfo(week = 1, allWeek = 18, startDate = monday.toString(), year = "2026", semester = "1")
    private fun course(name: String, start: Int = 1, end: Int = 2, date: String = "", week: Int = 1, day: Int = 1) =
        CourseBlock(week, day, start, end, name, "A101", "教师", date)

    @Test
    fun dateResolutionPrefersExplicitDatesAndDeduplicatesWithoutLosingTeachers() {
        val blocks = listOf(
            course("日期课", date = "2026/12/07 08:30:00", week = 8, day = 4),
            course("按周课", start = 3, end = 4),
            course("按周课", start = 3, end = 4),
            course("按周课", start = 3, end = 4).copy(teacher = "另一教师"),
            course("次日课", date = "2026-12-08T08:30:00"),
        )
        val schedule = TodaySchedule(blocks, calendar, "zf_term", true, monday)
        val agenda = schedule.agendaAt(monday, monday.atTime(8, 45))
        assertEquals(listOf("日期课", "按周课", "按周课"), agenda.courses.map { it.block.name })
        assertEquals("日期课", agenda.nextCourse?.block?.name)
        assertEquals("今日安排 · 3 门", agenda.summary.title)
        val tomorrow = schedule.agendaAt(monday.plusDays(1), monday.atTime(8, 45))
        assertEquals(listOf("次日课"), tomorrow.courses.map { it.block.name })
        assertNull(tomorrow.nextCourse)
        assertEquals("课程预览", tomorrow.summary.trailing)
    }

    @Test
    fun portalCoverageFollowsCalendarWeekAcrossYearBoundary() {
        val sunday = LocalDate.of(2027, 1, 3)
        val schedule = TodaySchedule(listOf(course("缓存课", date = sunday.toString())), null, "portal_week", true, sunday)
        assertEquals(TodayAgendaDataState.Confirmed, schedule.agendaAt(sunday.minusDays(1), sunday.atTime(8, 0)).dataState)
        assertEquals(TodayAgendaDataState.CoverageMissing, schedule.agendaAt(sunday.plusDays(1), sunday.atTime(8, 0)).dataState)
    }

    @Test
    fun unknownTimesRemainVisibleAndCannotBecomeTheHeroCourse() {
        val schedule = TodaySchedule(listOf(course("未知课", start = 11, end = 12), course("正常课")), calendar, "zf_term", true, monday)
        val agenda = schedule.agendaAt(monday, monday.atTime(10, 5))
        assertNull(agenda.nextCourse)
        assertEquals(listOf("未知课"), agenda.groups.notEnded.map { it.block.name })
        assertEquals(listOf("正常课"), agenda.groups.ended.map { it.block.name })
        assertEquals("待上 0 · 进行 0 · 结束 1 · 待确认 1", agenda.summary.trailing)
        assertEquals("部分课程日期或时间待确认，请以完整课表为准", agenda.hint)
    }

    @Test
    fun overlappingCoursesRemainListedAndResumeUsesTheNewDate() {
        val schedule = TodaySchedule(listOf(course("课程一"), course("课程二")), calendar, "zf_term", true, monday)
        val agenda = schedule.agendaAt(monday, monday.atTime(8, 45))
        assertEquals(2, agenda.groups.notEnded.size)
        assertEquals("课程时间重叠，请查看下方安排", agenda.hint)
        val afterMidnight = schedule.agendaAt(monday, monday.plusDays(1).atStartOfDay())
        assertNull(afterMidnight.nextCourse)
        assertEquals(2, afterMidnight.groups.ended.size)
    }

    @Test
    fun teacherPreferenceAndInvalidSectionsKeepMetadataHonest() {
        val valid = TodayCourse(course("课程"))
        assertEquals("A101", valid.metadata(false))
        assertEquals("A101 · 教师", valid.metadata(true))
        assertEquals("08:30 - 10:05", valid.timeRange)
        val invalid = TodayCourse(course("课程", start = 4, end = 1))
        assertEquals("节次待确认", invalid.sectionLabel)
        assertEquals("时间待确认", invalid.timeRange)
        assertEquals(DateCourseStatus.Unknown, invalid.statusAt(monday.atTime(8, 45), monday))
    }

    @Test
    fun emptyScheduleRetainsMissingDataPrecedence() {
        val now = LocalDateTime.of(2026, 12, 7, 8, 45)
        assertEquals(TodayAgendaDataState.NotImported, TodaySchedule(emptyList(), null, "legacy", false, monday).agendaAt(monday, now).dataState)
        val undated = TodaySchedule(listOf(course("无日期课")), null, "cloud_import", true, monday).agendaAt(monday, now)
        assertEquals(TodayAgendaDataState.DateUnconfirmed, undated.dataState)
        assertEquals("课表日期待确认", undated.summary.trailing)
        val emptyTerm = TodaySchedule(emptyList(), calendar, "zf_term", true, monday).agendaAt(monday.plusWeeks(2), now)
        assertEquals(TodayAgendaDataState.Confirmed, emptyTerm.dataState)
        assertEquals("暂无课程", emptyTerm.summary.trailing)
    }

    @Test
    fun dataStateDistinguishesMissingDataFromConfirmedEmptyDay() {
        assertEquals(
            TodayAgendaDataState.NotImported,
            todayAgendaDataState(
                imported = false, scheduleSource = "", dateWeek = null,
                hasUndatedBlocks = false, hasBlocksInSelectedWeek = false,
            ),
        )
        assertEquals(
            TodayAgendaDataState.DateUnconfirmed,
            todayAgendaDataState(
                imported = true, scheduleSource = "zf_term", dateWeek = null,
                hasUndatedBlocks = true, hasBlocksInSelectedWeek = false,
            ),
        )
        assertEquals(
            TodayAgendaDataState.CoverageMissing,
            todayAgendaDataState(
                imported = true, scheduleSource = "portal_week", dateWeek = 5,
                hasUndatedBlocks = false, hasBlocksInSelectedWeek = false,
            ),
        )
        assertEquals(
            TodayAgendaDataState.Confirmed,
            todayAgendaDataState(
                imported = true, scheduleSource = "zf_term", dateWeek = 5,
                hasUndatedBlocks = false, hasBlocksInSelectedWeek = true,
            ),
        )
        // 整学期课表已覆盖：本周没有任何课也是确认后的空结果。
        assertEquals(
            TodayAgendaDataState.Confirmed,
            todayAgendaDataState(
                imported = true, scheduleSource = "zf_term", dateWeek = 5,
                hasUndatedBlocks = false, hasBlocksInSelectedWeek = false,
            ),
        )
    }

    @Test
    fun independentFullTermScheduleConfirmsEmptyWeekUnlessDatesAreUnknown() {
        val emptyWeek = todayAgendaDataState(
            imported = true, scheduleSource = "cloud_import", dateWeek = 6,
            hasUndatedBlocks = false, hasBlocksInSelectedWeek = false,
        )
        assertEquals(TodayAgendaDataState.Confirmed, emptyWeek)
        assertEquals(
            TodayAgendaSummary("当日安排", "暂无课程"),
            todayAgendaSummary(
                isToday = false, total = 0, notStarted = 0, ongoing = 0, ended = 0,
                hasCourses = false, dataState = emptyWeek,
            ),
        )
        assertEquals(
            TodayAgendaDataState.DateUnconfirmed,
            todayAgendaDataState(
                imported = true, scheduleSource = "cloud_import", dateWeek = null,
                hasUndatedBlocks = true, hasBlocksInSelectedWeek = false,
            ),
        )
        assertEquals(
            TodayAgendaDataState.CoverageMissing,
            todayAgendaDataState(
                imported = true, scheduleSource = "portal_week", dateWeek = 6,
                hasUndatedBlocks = false, hasBlocksInSelectedWeek = false,
            ),
        )
    }

    @Test
    fun summaryReportsUnconfirmedScheduleInsteadOfNoCourses() {
        assertEquals(
            TodayAgendaSummary("今日安排", "尚未导入课表"),
            todayAgendaSummary(
                isToday = true, total = 0, notStarted = 0, ongoing = 0, ended = 0,
                hasCourses = false, dataState = TodayAgendaDataState.NotImported,
            ),
        )
        assertEquals(
            TodayAgendaSummary("今日安排", "课表日期待确认"),
            todayAgendaSummary(
                isToday = true, total = 0, notStarted = 0, ongoing = 0, ended = 0,
                hasCourses = false, dataState = TodayAgendaDataState.DateUnconfirmed,
            ),
        )
        assertEquals(
            TodayAgendaSummary("当日安排", "课表尚未同步"),
            todayAgendaSummary(
                isToday = false, total = 0, notStarted = 0, ongoing = 0, ended = 0,
                hasCourses = false, dataState = TodayAgendaDataState.CoverageMissing,
            ),
        )
        // 确认已覆盖的空日期仍显示“暂无课程”。
        assertEquals(
            TodayAgendaSummary("今日安排", "暂无课程"),
            todayAgendaSummary(
                isToday = true, total = 0, notStarted = 0, ongoing = 0, ended = 0,
                hasCourses = false, dataState = TodayAgendaDataState.Confirmed,
            ),
        )
    }

    @Test
    fun unconfirmedStateNeverClaimsCourseCount() {
        assertEquals(
            TodayAgendaSummary("今日安排", "课表尚未同步"),
            todayAgendaSummary(
                isToday = true, total = 3, notStarted = 3, ongoing = 0, ended = 0,
                hasCourses = true, dataState = TodayAgendaDataState.CoverageMissing,
            ),
        )
    }
}
