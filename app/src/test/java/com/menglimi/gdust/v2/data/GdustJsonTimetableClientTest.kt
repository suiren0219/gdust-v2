package com.menglimi.gdust.v2.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GdustJsonTimetableClientTest {
    private val calendar = CalendarInfo(
        week = 4,
        allWeek = 16,
        startDate = "2026-09-07",
        year = "2026",
        semester = "3",
    )
    private val pack by lazy { GdustTimetablePack.parse(GdustTimetablePackFixtures.readBundledJson()) }

    @Test
    fun validBusinessResponseReturnsMappedCourses() = runBlocking {
        var sentRequest: okhttp3.Request? = null
        val client = GdustJsonTimetableClient(pack) { request ->
            sentRequest = request
            SessionResponse(200, scheduleBody, null)
        }

        val result = client.sync(TeachingEndpoints.bases.first(), calendar)

        assertEquals(calendar, result.calendar)
        assertEquals("离散数学", result.blocks.first().name)
        assertEquals("李老师", result.blocks.first().teacher)
        assertEquals("POST", sentRequest?.method)
    }

    @Test
    fun loginPageAtHttp200IsTreatedAsExpiredSession() = runBlocking {
        val client = GdustJsonTimetableClient(pack) {
            SessionResponse(200, "<html><title>统一身份认证</title></html>", null)
        }

        val failure = assertThrows(AuthFailed::class.java) {
            runBlocking { client.sync(TeachingEndpoints.bases.first(), calendar) }
        }

        assertEquals(401, failure.code)
    }

    @Test
    fun maintenanceAndEmptyScheduleNeverBecomeSuccessfulImports() = runBlocking {
        val maintenance = GdustJsonTimetableClient(pack) { SessionResponse(503, "暂不可用", null) }
        val maintenanceFailure = assertThrows(IllegalStateException::class.java) {
            runBlocking { maintenance.sync(TeachingEndpoints.bases.first(), calendar) }
        }
        assertTrue(maintenanceFailure.message.orEmpty().contains("503"))

        val empty = GdustJsonTimetableClient(pack) { SessionResponse(200, "{\"kbList\":[]}", null) }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { empty.sync(TeachingEndpoints.bases.first(), calendar) }
        }
        Unit
    }

    @Test
    fun cancellationIsPropagatedWithoutBeingConvertedToFailure() = runBlocking {
        val cancelled = CancellationException("test cancellation")
        val client = GdustJsonTimetableClient(pack) { throw cancelled }

        val failure = assertThrows(CancellationException::class.java) {
            runBlocking { client.sync(TeachingEndpoints.bases.first(), calendar) }
        }

        assertSame(cancelled, failure)
    }

    private companion object {
        const val scheduleBody =
            """{"kbList":[{"kcmc":"离散数学","xm":"李老师","cdmc":"东区 A101","jcs":"3-4节","xqj":"2","zcd":"1-2周"}]}"""
    }
}
