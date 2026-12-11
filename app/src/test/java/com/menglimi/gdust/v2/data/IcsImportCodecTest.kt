package com.menglimi.gdust.v2.data

import org.junit.Assert.*
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class IcsImportCodecTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private fun calendar(vararg events: String) = "BEGIN:VCALENDAR\r\nVERSION:2.0\r\n" + events.joinToString("\r\n") + "\r\nEND:VCALENDAR\r\n"
    private fun event(extra: String = "", start: String = "DTSTART;TZID=Asia/Shanghai:20260907T083000", end: String = "DTEND;TZID=Asia/Shanghai:20260907T100500") =
        "BEGIN:VEVENT\r\nSUMMARY:数学\r\n$start\r\n$end\r\n$extra\r\nEND:VEVENT"
    private fun parse(vararg events: String) = IcsImportCodec.parse(calendar(*events), zone)
    private fun fails(text: String) = assertThrows(IcsImportException::class.java) { IcsImportCodec.parse(text, zone) }

    @Test fun unfoldsLinesAndUnescapesTextWithoutLosingLocationOrDescription() {
        val imported = parse(event("LOCATION:A101\\,二楼\r\nDESCRIPTION:第一行\\n第二行\\;附件\\\\路径\r\nSUMMARY-IGNORED:metadata",
            start = "DTSTART;TZID=\"Asia/Shanghai\":20260907T083000")).single()
        assertEquals("A101,二楼", imported.location)
        assertEquals("第一行\n第二行;附件\\路径", imported.description)
        val folded = calendar(event()).replace("SUMMARY:数学", "SUMMARY:数学与\r\n 分析\r\n\t课")
        assertEquals("数学与分析课", IcsImportCodec.parse(folded, zone).single().title)
    }

    @Test fun utcAndFloatingTimesUseExplicitAndDefaultZonesAcrossDateBoundary() {
        val utc = parse(event(start = "DTSTART:20261231T233000Z", end = "DTEND:20270101T003000Z")).single()
        assertEquals(ZoneOffset.UTC, utc.start.zone)
        assertEquals(LocalDate.of(2027, 1, 1), utc.start.withZoneSameInstant(zone).toLocalDate())
        val floating = parse(event(start = "DTSTART:20260907T083000", end = "DTEND:20260907T100500")).single()
        assertEquals(zone, floating.start.zone)
        assertEquals(LocalTime.of(8, 30), floating.start.toLocalTime())
    }

    @Test fun allDayEndIsExclusiveAndMissingEndDefaultsToNextDate() {
        val imported = parse(event(start = "DTSTART;VALUE=DATE:20261231", end = "DTEND;VALUE=DATE:20270102")).single()
        assertTrue(imported.allDay)
        assertEquals(LocalDate.of(2027, 1, 2), imported.end.toLocalDate())
        val noEnd = calendar(event(start = "DTSTART;VALUE=DATE:20261231")).replace("DTEND;TZID=Asia/Shanghai:20260907T100500\r\n", "")
        assertEquals(LocalDate.of(2027, 1, 1), IcsImportCodec.parse(noEnd, zone).single().end.toLocalDate())
    }

    @Test fun weeklyIntervalByDayCountAndExdateShareCountBeforeExclusion() {
        val events = parse(event("RRULE:FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,WE;COUNT=5\r\nEXDATE;TZID=Asia/Shanghai:20260909T083000"))
        assertEquals(listOf("2026-09-07", "2026-09-21", "2026-09-23", "2026-10-05"), events.map { it.start.toLocalDate().toString() })
        assertTrue(events.all { it.end.toLocalTime() == LocalTime.of(10, 5) })
    }

    @Test fun weeklyUntilIsInclusiveInUtcAndMultipleExdateValuesAreExcluded() {
        val events = parse(event("RRULE:FREQ=WEEKLY;UNTIL=20260921T003000Z\r\nEXDATE;TZID=Asia/Shanghai:20260907T083000,20260914T083000"))
        assertEquals(listOf("2026-09-21"), events.map { it.start.toLocalDate().toString() })
        assertEquals(1, parse(event("RRULE:FREQ=WEEKLY;UNTIL=20260914T002959Z")).size)
    }

    @Test fun weekStartAffectsIntervalWeeksAsSpecified() {
        val rule = "RRULE:FREQ=WEEKLY;INTERVAL=2;BYDAY=SU,MO;WKST=SU;COUNT=4"
        val events = parse(event(rule, "DTSTART:20260906T083000", "DTEND:20260906T100500"))
        assertEquals(listOf("2026-09-06", "2026-09-07", "2026-09-20", "2026-09-21"), events.map { it.start.toLocalDate().toString() })
    }

    @Test fun recurrencePreservesWallClockAndDurationThroughDstChange() {
        val events = parse(event("RRULE:FREQ=WEEKLY;COUNT=2",
            "DTSTART;TZID=America/New_York:20260302T083000", "DTEND;TZID=America/New_York:20260302T093000"))
        assertEquals(listOf(LocalTime.of(8, 30), LocalTime.of(8, 30)), events.map { it.start.toLocalTime() })
        assertEquals(listOf(ZoneOffset.ofHours(-5), ZoneOffset.ofHours(-4)), events.map { it.start.offset })
        assertTrue(events.all { Duration.between(it.start, it.end).toMinutes() == 60L })
    }

    @Test fun dstGapFailsAndOverlapUsesFirstOccurrencePerRfc() {
        fails(calendar(event(start = "DTSTART;TZID=America/New_York:20260308T023000", end = "DTEND;TZID=America/New_York:20260308T033000")))
        val overlap = parse(event(start = "DTSTART;TZID=America/New_York:20261101T013000", end = "DTEND;TZID=America/New_York:20261101T023000")).single()
        assertEquals(ZoneOffset.ofHours(-4), overlap.start.offset)
    }

    @Test fun unknownTimezoneBrokenDatesAndTypeMismatchFailWholeFile() {
        for (broken in listOf(
            event(start = "DTSTART;TZID=Unknown/Zone:20260907T083000"),
            event(start = "DTSTART:20260230T083000"),
            event(start = "DTSTART;TZID=Asia/Shanghai:20260907T083000Z"),
            event(start = "DTSTART;VALUE=DATE:20260907"),
            event(end = "DTEND:20260907T080000"),
        )) fails(calendar(event(), broken))
    }

    @Test fun unsupportedRecurrenceNeverSilentlyDropsOccurrences() {
        for (rule in listOf(
            "RRULE:FREQ=MONTHLY;COUNT=2", "RRULE:FREQ=WEEKLY;BYSETPOS=1;COUNT=2",
            "RRULE:FREQ=WEEKLY;BYDAY=1MO;COUNT=2", "RRULE:FREQ=WEEKLY",
            "RRULE:FREQ=WEEKLY;COUNT=2;UNTIL=20260921T003000Z",
            "RRULE:FREQ=WEEKLY;BYDAY=TU;COUNT=2", "RDATE:20260908T083000Z",
            "RECURRENCE-ID:20260907T083000Z", "EXRULE:FREQ=WEEKLY;COUNT=2",
        )) fails(calendar(event(), event(rule)))
    }

    @Test fun malformedContainersDuplicateFieldsAndCancelledEventsFail() {
        fails(calendar(event()).removeSuffix("END:VCALENDAR\r\n"))
        fails(calendar(event("SUMMARY:重复")))
        fails(calendar(event("STATUS:CANCELLED")))
        fails("BEGIN:VCALENDAR\nBEGIN:VTODO\nEND:VTODO\nEND:VCALENDAR")
        fails(calendar(event()) + calendar(event()))
        fails(calendar(event()).replace("BEGIN:VEVENT", "BEGIN:VEVENT\nBEGIN:VEVENT"))
    }

    @Test fun boundedRecurrenceAndFileSpanOver366DaysFailInsteadOfTruncating() {
        fails(calendar(event("RRULE:FREQ=WEEKLY;COUNT=54")))
        fails(calendar(event("RRULE:FREQ=WEEKLY;UNTIL=20280907T003000Z")))
        fails(calendar(event(), event(start = "DTSTART:20280907T083000Z", end = "DTEND:20280907T100500Z")))
        assertEquals(53, parse(event("RRULE:FREQ=WEEKLY;COUNT=53")).size)
    }

    @Test fun moreThan5000OriginalOrExpandedEventsFailsWithoutPartialReturn() {
        val many = List(5001) { event() }
        fails(calendar(*many.toTypedArray()))
        // 50 次重复 x 101 个原始事件：每条自身合法，但合计展开超限。
        fails(calendar(*List(101) { event("RRULE:FREQ=WEEKLY;COUNT=50") }.toTypedArray()))
        fails(calendar(event("RRULE:FREQ=WEEKLY;COUNT=5001")))
    }

    @Test fun allDayRecurrenceUsesNaturalDaysThroughDst() {
        val events = IcsImportCodec.parse(calendar(event("RRULE:FREQ=WEEKLY;COUNT=2",
            "DTSTART;VALUE=DATE:20260302", "DTEND;VALUE=DATE:20260309")), ZoneId.of("America/New_York"))
        assertEquals(7, java.time.temporal.ChronoUnit.DAYS.between(events[0].start.toLocalDate(), events[0].end.toLocalDate()).toInt())
        assertEquals(167, Duration.between(events[0].start, events[0].end).toHours().toInt())
    }
}
