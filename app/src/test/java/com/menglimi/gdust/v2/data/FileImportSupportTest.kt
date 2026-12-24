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

    @Test fun nexioScheduleJsonIsRecognizedAsIndependentSchedule() {
        val text = """
            {"schedule_name":"Nexio课表","settings":{"class_start_time":"2026/09/07","total_weeks":16,
            "morning_sections":4,"afternoon_sections":4,"evening_sections":2},
            "times":{"morning":{"1":"08:30-09:15","2":"09:20-10:05","3":"10:25-11:10","4":"11:15-12:00"},
            "afternoon":{"1":"14:40-15:25","2":"15:30-16:15","3":"16:30-17:15","4":"17:20-18:05"},
            "evening":{"1":"19:30-20:15","2":"20:20-21:05"},"section_names":{}},
            "courses":[{"name":"高等数学","classroom":"A101","teacher":"张三","dayOfWeek":2,
            "startSection":1,"endSection":2,"startWeek":1,"endWeek":16,"weekType":0,"selectedWeeks":[1,2,3]}]}
        """.trimIndent()
        val preview = inspectImportFile(IncomingFile("nexio.json", "application/json", textContent = text, sizeBytes = text.length.toLong()))
        val plan = preview.plan as FileImportPlan.Schedule
        assertEquals("Nexio课表", plan.name)
        assertEquals(1, plan.courseCount)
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
