package com.menglimi.gdust.v2.data

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChxNightSyncPolicyTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val minute = 60_000L

    private fun at(time: String, zone: ZoneId = this.zone): Long =
        LocalDateTime.parse(time).atZone(zone).toInstant().toEpochMilli()

    @Test fun windowIncludesTenPmAndExcludesSixAm() {
        assertFalse(ChxNightSyncPolicy.isNight(at("2026-12-09T21:59:59.999"), zone))
        assertTrue(ChxNightSyncPolicy.isNight(at("2026-12-09T22:00:00"), zone))
        assertTrue(ChxNightSyncPolicy.isNight(at("2026-12-10T00:00:00"), zone))
        assertTrue(ChxNightSyncPolicy.isNight(at("2026-12-10T05:59:59.999"), zone))
        assertFalse(ChxNightSyncPolicy.isNight(at("2026-12-10T06:00:00"), zone))
    }

    @Test fun enablingBeforeTheWindowWaitsUntilTheSameEvening() {
        val night = at("2026-12-09T22:00:00")
        assertEquals(night, ChxNightSyncPolicy.nextAt(at("2026-12-09T21:59:00"), 0L, zone))
        assertEquals(night, ChxNightSyncPolicy.nextAt(at("2026-12-09T06:00:00"), 0L, zone))
        assertEquals(night, ChxNightSyncPolicy.nextAt(at("2026-12-09T12:00:00"), 0L, zone))
    }

    @Test fun enablingDuringTheWindowIsDueImmediatelyWithoutAnAttempt() {
        listOf("2026-12-09T22:00:00", "2026-12-10T05:59:00").forEach { time ->
            val now = at(time)
            assertEquals(now, ChxNightSyncPolicy.nextAt(now, 0L, zone))
        }
    }

    @Test fun attemptsHaveAThirtyMinuteMinimumRegardlessOfTheirOutcome() {
        assertEquals(30 * minute, ChxNightSyncPolicy.INTERVAL_MILLIS)
        val attempt = at("2026-12-09T22:00:00")
        val due = attempt + 30 * minute
        assertEquals(due, ChxNightSyncPolicy.nextAt(attempt, attempt, zone))
        assertEquals(due, ChxNightSyncPolicy.nextAt(due - 1L, attempt, zone))
        assertEquals(due, ChxNightSyncPolicy.nextAt(due, attempt, zone))
        assertEquals(due + minute, ChxNightSyncPolicy.nextAt(due + minute, attempt, zone))
    }

    @Test fun reopeningBeforeTheDeadlineDoesNotPostponeIt() {
        val attempt = at("2026-12-09T22:00:00")
        val due = attempt + 30 * minute
        assertEquals(due, ChxNightSyncPolicy.nextAt(attempt + minute, attempt, zone))
        assertEquals(due, ChxNightSyncPolicy.nextAt(attempt + 20 * minute, attempt, zone))
    }

    @Test fun anIntervalReachingOrCrossingSixAmMovesToTheNextNight() {
        val now = at("2026-12-10T05:59:00")
        val evening = at("2026-12-10T22:00:00")
        assertEquals(evening, ChxNightSyncPolicy.nextAt(now, at("2026-12-10T05:30:00"), zone))
        assertEquals(evening, ChxNightSyncPolicy.nextAt(now, at("2026-12-10T05:45:00"), zone))
        assertEquals(evening, ChxNightSyncPolicy.nextAt(now, now, zone))
        assertEquals(now, ChxNightSyncPolicy.nextAt(now, at("2026-12-10T05:29:00"), zone))
    }

    @Test fun delayedDaytimeWorkCannotUseAnOverdueNightDeadline() {
        val attempt = at("2026-12-09T23:00:00")
        val evening = at("2026-12-10T22:00:00")
        val daytime = at("2026-12-10T09:00:00")
        assertFalse(ChxNightSyncPolicy.isNight(daytime, zone))
        assertEquals(evening, ChxNightSyncPolicy.nextAt(daytime, attempt, zone))
    }

    @Test fun aFutureAttemptAfterClockRollbackDoesNotStarveTheChain() {
        val now = at("2026-12-09T22:15:00")
        assertEquals(now, ChxNightSyncPolicy.nextAt(now, now + 60 * minute, zone))
        assertEquals(now, ChxNightSyncPolicy.nextAt(now, -1L, zone))
    }

    @Test fun theWindowUsesTheProvidedZoneInsteadOfUtcOrTheHostZone() {
        val now = Instant.parse("2026-12-09T14:00:00Z").toEpochMilli()
        val utc = ZoneId.of("UTC")
        assertTrue(ChxNightSyncPolicy.isNight(now, zone))
        assertFalse(ChxNightSyncPolicy.isNight(now, utc))
        assertEquals(now, ChxNightSyncPolicy.nextAt(now, 0L, zone))
        assertEquals(at("2026-12-09T22:00:00", utc), ChxNightSyncPolicy.nextAt(now, 0L, utc))
    }

    @Test fun springForwardKeepsThirtyElapsedMinutesInsideTheLocalNight() {
        val newYork = ZoneId.of("America/New_York")
        val attempt = Instant.parse("2026-03-08T06:50:00Z").toEpochMilli() // 01:50 EST
        val expected = Instant.parse("2026-03-08T07:20:00Z").toEpochMilli() // 03:20 EDT
        assertEquals(expected, ChxNightSyncPolicy.nextAt(attempt + minute, attempt, newYork))
        assertEquals(30 * minute, expected - attempt)
        assertTrue(ChxNightSyncPolicy.isNight(expected, newYork))
    }

    @Test fun fallBackKeepsThirtyElapsedMinutesAcrossTheRepeatedHour() {
        val newYork = ZoneId.of("America/New_York")
        val attempt = Instant.parse("2026-11-01T05:50:00Z").toEpochMilli() // 首个 01:50
        val expected = Instant.parse("2026-11-01T06:20:00Z").toEpochMilli() // 第二个 01:20
        assertEquals(expected, ChxNightSyncPolicy.nextAt(attempt + minute, attempt, newYork))
        assertEquals(30 * minute, expected - attempt)
        assertTrue(ChxNightSyncPolicy.isNight(expected, newYork))
    }

    @Test fun theEveningAfterDstTransitionUsesTheNewOffset() {
        val newYork = ZoneId.of("America/New_York")
        val daytime = Instant.parse("2026-03-08T10:00:00Z").toEpochMilli() // 06:00 EDT
        val evening = Instant.parse("2026-03-09T02:00:00Z").toEpochMilli() // 22:00 EDT
        assertEquals(evening, ChxNightSyncPolicy.nextAt(daytime, 0L, newYork))
    }
}
