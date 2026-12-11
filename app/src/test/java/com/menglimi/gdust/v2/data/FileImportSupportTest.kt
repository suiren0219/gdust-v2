package com.menglimi.gdust.v2.data

import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime

class FileImportSupportTest {
    @Test fun calendarMergePreservesExistingAndSkipsIdenticalEvents() {
        val existing = Todo(10, "保留事项", false)
        val event = IcsImportEvent("考试", ZonedDateTime.parse("2026-12-11T09:00:00+08:00[Asia/Shanghai]"),
            ZonedDateTime.parse("2026-12-11T11:00:00+08:00[Asia/Shanghai]"), "教学楼", "携带证件")
        val first = mergeCalendarTodos(listOf(existing), listOf(event, event), 10)
        assertEquals(2, first.size)
        assertEquals(existing, first.last())
        assertEquals(11L, first.first().id)
        assertEquals(event.start.toInstant().toEpochMilli(), first.first().dueAt)
        assertTrue(first.first().text.contains("11:00"))
        assertTrue(first.first().text.contains("教学楼"))
        assertEquals(first, mergeCalendarTodos(first, listOf(event), 20))
    }

    @Test fun sameTitleAtAnotherTimeIsNotLostAsDuplicate() {
        val start = ZonedDateTime.parse("2026-12-11T09:00:00Z")
        val first = IcsImportEvent("课程", start, start.plusHours(1))
        val next = first.copy(start = start.plusWeeks(1), end = first.end.plusWeeks(1))
        assertEquals(2, mergeCalendarTodos(emptyList(), listOf(first, next), 1).size)
    }

    @Test fun unknownJsonAndTextAreAiOnlyAndDoNotCreateImportPlans() {
        listOf("{}", "普通课程资料", "{invalid").forEach {
            assertNull(inspectImportFile(IncomingFile("说明.json", "application/json", textContent = it, sizeBytes = 10)).plan)
        }
    }

    @Test fun backupRequiresKnownSchemaAndExplicitBackupMarker() {
        fun preview(text: String) = inspectImportFile(IncomingFile("备份.json", "application/json", textContent = text, sizeBytes = 100))
        assertTrue(preview("{\"app\":\"gdust-v2\",\"schema\":1}").plan is FileImportPlan.Backup)
        assertNull(preview("{\"app\":\"gdust-v2\",\"schema\":2}").plan)
    }

    @Test fun unsupportedCalendarRuleNeverProducesPartialImportPlan() {
        val file = IncomingFile("课程.ics", "text/calendar", textContent = """
            BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VEVENT
            DTSTART:20261211T090000Z
            SUMMARY:课程
            RRULE:FREQ=DAILY;COUNT=2
            END:VEVENT
            END:VCALENDAR
        """.trimIndent(), sizeBytes = 100)
        assertNull(inspectImportFile(file).plan)
    }
}
