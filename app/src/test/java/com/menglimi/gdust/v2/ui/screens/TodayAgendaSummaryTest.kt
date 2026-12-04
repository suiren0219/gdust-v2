package com.menglimi.gdust.v2.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class TodayAgendaSummaryTest {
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
