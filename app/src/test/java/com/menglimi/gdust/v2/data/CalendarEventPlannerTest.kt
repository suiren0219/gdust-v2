package com.menglimi.gdust.v2.data

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CalendarEventPlannerTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val calendar = CalendarInfo(5, 20, "2026-09-07", "2026", "1")
    private val times = listOf("08:30" to "09:15", "09:20" to "10:05")
    private fun block(week: Int = 1, day: Int = 1, date: String = "") =
        CourseBlock(week, day, 1, 2, "数学", "A101", "王老师", date)

    @Test fun datesUseActualPortalDateBeforeWeekAndNeverShiftByOffset() {
        val result = planCalendarEvents(calendar, listOf(block(20, 7, "2026-09-08T00:15:00+14:00")), emptyList(), times, zone)
        val event = result.events.single()
        assertEquals(LocalDate.of(2026, 9, 8), event.start.toLocalDate())
        assertEquals("08:30", event.start.toLocalTime().toString())
        assertEquals("10:05", event.end.toLocalTime().toString())
        assertEquals("A101", event.location)
        assertTrue(event.description.contains("王老师"))
    }

    @Test fun missingDatesUseTermStartWeekAndDayAcrossYearBoundary() {
        val cal = calendar.copy(startDate = "2026-12-28")
        val result = planCalendarEvents(cal, listOf(block(2, 7), block(1, 1)), emptyList(), times, zone)
        assertEquals(listOf(LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 10)), result.events.map { it.start.toLocalDate() })
    }

    @Test fun invalidDatesAndUnknownTimesFailBeforeAnyReplacementPlan() {
        assertThrows(IllegalArgumentException::class.java) {
            planCalendarEvents(calendar, listOf(block(date = "2026-02-30")), emptyList(), times, zone)
        }
        assertThrows(IllegalArgumentException::class.java) {
            planCalendarEvents(null, listOf(block()), emptyList(), times, zone)
        }
        assertThrows(IllegalArgumentException::class.java) {
            planCalendarEvents(calendar, listOf(block().copy(endSection = 12)), emptyList(), times, zone)
        }
        assertThrows(IllegalArgumentException::class.java) {
            planCalendarEvents(calendar, listOf(block(week = 0)), emptyList(), times, zone)
        }
    }

    @Test fun datedCoursesDoNotRequireCalendarAndDuplicatesDoNotDuplicateEvents() {
        val course = block(date = "2026-09-07 00:00:00")
        val result = planCalendarEvents(null, listOf(course, course), emptyList(), times, zone)
        assertEquals(1, result.courseCount)
        assertEquals(1, result.events.size)
    }

    @Test fun todosIncludeOnlyUnfinishedDatedItemsAndLastOneHourAcrossMidnight() {
        val due = LocalDate.of(2026, 12, 31).atTime(23, 30).atZone(zone).toInstant().toEpochMilli()
        val pending = Todo(1, "交作业\n请附附件", false, TodoKind.HOMEWORK, "数学", due)
        val result = planCalendarEvents(null, emptyList(), listOf(pending, pending.copy(id = 2, done = true), pending.copy(id = 3, dueAt = 0)), times, zone)
        val event = result.events.single()
        assertEquals(1, result.todoCount)
        assertEquals(2, result.skippedTodoCount)
        assertEquals("交作业", event.title)
        assertEquals(due, event.start.toInstant().toEpochMilli())
        assertEquals(due + 3_600_000, event.end.toInstant().toEpochMilli())
        assertEquals(LocalDate.of(2027, 1, 1), event.end.toLocalDate())
        assertTrue(event.description.contains("默认持续 1 小时"))
    }

    @Test fun ownershipRequiresExactAccountTypeAccountNameAndInternalName() {
        val owner = "cn.edu.gdust.suiren"
        val identity = calendarIdentity(owner)
        val records = listOf(
            LocalCalendarRecord(9, identity), LocalCalendarRecord(3, identity),
            LocalCalendarRecord(2, identity.copy(accountType = "com.google")),
            LocalCalendarRecord(4, identity.copy(accountName = "personal")),
            LocalCalendarRecord(5, identity.copy(name = "personal")),
            LocalCalendarRecord(6, calendarIdentity("$owner.preview")),
            LocalCalendarRecord(0, identity), LocalCalendarRecord(-1, identity),
            LocalCalendarRecord(9, identity),
        )
        assertEquals(listOf(3L, 9L), ownedCalendarIds(owner, records))
        assertEquals(listOf(3L, 9L), ownedCalendarIds(owner, records.reversed()))
        assertTrue(ownedCalendarIds("$owner.mcptest", records).isEmpty())
    }

    @Test fun resultExplainsReplacementEmptyClearAndTodoDefaultDuration() {
        val cleared = CalendarSyncResult.Success(0, 0, 0, 2).message
        assertTrue(cleared.contains("已清空"))
        assertTrue(cleared.contains("2 条已完成或无日期"))
        val written = CalendarSyncResult.Success(2, 1, 1, 0).message
        assertTrue(written.contains("已替换本应用专用日历"))
        assertTrue(written.contains("默认持续 1 小时"))
    }

    @Test fun emptyInputIsAnExplicitEmptyReplacementRatherThanAnError() {
        val result = planCalendarEvents(null, emptyList(), listOf(Todo(1, "已完成", true)), times, zone)
        assertTrue(result.events.isEmpty())
        assertEquals(0, result.courseCount)
        assertEquals(0, result.todoCount)
        assertEquals(1, result.skippedTodoCount)
    }
}
