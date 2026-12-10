package com.menglimi.gdust.v2.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** 合成续租回调覆盖服务隔离和取消边界，不创建 WebView 或访问网络。 */
class SchoolSessionRenewalTest {
    private val services = SchoolService.entries.toList()

    @Test fun ordinaryFailureDoesNotStopOtherServicesAndDuplicatesRunOnlyOnce() = runBlocking {
        val calls = mutableListOf<SchoolService>()
        val failure = IOException("合成门户不可达")
        val results = renewSchoolServicesIndependently(services + SchoolService.PORTAL) { service ->
            calls += service
            if (service == SchoolService.PORTAL) throw failure
        }
        assertEquals(services, calls)
        assertOriginalFailure(failure, results.getValue(SchoolService.PORTAL).exceptionOrNull())
        assertTrue(results.getValue(SchoolService.TEACHING).isSuccess)
        assertTrue(results.getValue(SchoolService.CHX).isSuccess)
    }

    @Test fun accountMismatchPropagatesTheSameObjectAndStopsRemainingServices() = runBlocking {
        val mismatch = SchoolAccountMismatchException()
        val calls = mutableListOf<SchoolService>()
        val actual = runCatching {
            renewSchoolServicesIndependently(services) { service ->
                calls += service
                throw mismatch
            }
        }.exceptionOrNull()
        assertOriginalFailure(mismatch, actual)
        assertEquals(listOf(SchoolService.PORTAL), calls)
    }

    @Test fun cancellationPropagatesTheSameObjectAndStopsRemainingServices() = runBlocking {
        val cancelled = CancellationException("离开前台")
        val calls = mutableListOf<SchoolService>()
        val actual = runCatching {
            renewSchoolServicesIndependently(services) { service ->
                calls += service
                throw cancelled
            }
        }.exceptionOrNull()
        assertOriginalFailure(cancelled, actual)
        assertEquals(listOf(SchoolService.PORTAL), calls)
    }

    @Test fun serviceTimeoutIsRecordedBeforeProbeCancellationAndNextServiceContinues() = runBlocking {
        val tracker = tracker()
        val calls = mutableListOf<SchoolService>()
        val results = renewSchoolServicesIndependently(
            listOf(SchoolService.PORTAL, SchoolService.TEACHING),
            timeoutMillis = 25L,
            runService = { service, action ->
                val generation = tracker.beginProbe(service, 1L, null)!!
                try {
                    action().also { result ->
                        if (result.isFailure) {
                            assertTrue(tracker.accepts(service, 1L, null, generation))
                            tracker.patch(service, 1L, null, null, ServiceProblem.READ, 10L, generation)
                        }
                    }
                } finally {
                    tracker.cancelProbe(service, 1L, null, generation)
                }
            },
        ) { service ->
            calls += service
            if (service == SchoolService.PORTAL) awaitCancellation()
        }
        assertTrue(results.getValue(SchoolService.PORTAL).exceptionOrNull() is IOException)
        assertTrue(results.getValue(SchoolService.TEACHING).isSuccess)
        assertEquals(listOf(SchoolService.PORTAL, SchoolService.TEACHING), calls)
        assertEquals(ServiceProblem.READ, tracker.snapshot().portal.problem)
        assertFalse(tracker.snapshot().portal.checking)
    }

    @Test fun outerTimeoutPropagatesWithoutRecordingAServiceFailure() = runBlocking {
        var failures = 0
        val calls = mutableListOf<SchoolService>()
        val actual = runCatching {
            withTimeout(25L) {
                renewSchoolServicesIndependently(services, timeoutMillis = 5_000L,
                    runService = { _, action -> action().also { if (it.isFailure) failures++ } },
                ) { service ->
                    calls += service
                    awaitCancellation()
                }
            }
        }.exceptionOrNull()
        assertTrue(actual is TimeoutCancellationException)
        assertEquals(0, failures)
        assertEquals(listOf(SchoolService.PORTAL), calls)
    }

    @Test fun staleFailureAndCancellationCannotOverwriteANewerSuccessOrProbe() = runBlocking {
        val tracker = tracker()
        var currentGeneration = 0L
        var newerGeneration = 0L
        val failure = IOException("旧网页迟到失败")
        val result = renewSchoolServicesIndependently(listOf(SchoolService.PORTAL),
            runService = { service, action ->
                currentGeneration = tracker.beginProbe(service, 1L, null)!!
                try {
                    action().also {
                        assertNull(tracker.patch(service, 1L, null,
                            ServiceAuthStatus.AUTH_REQUIRED, null, 30L, currentGeneration))
                    }
                } finally {
                    assertFalse(tracker.cancelProbe(service, 1L, null, currentGeneration))
                }
            },
        ) { service ->
            tracker.patch(service, 1L, null, ServiceAuthStatus.VERIFIED, null, 20L)
            newerGeneration = tracker.beginProbe(service, 1L, null)!!
            throw failure
        }
        assertOriginalFailure(failure, result.getValue(SchoolService.PORTAL).exceptionOrNull())
        assertEquals(ServiceAuthStatus.VERIFIED, tracker.snapshot().portal.auth)
        assertNull(tracker.snapshot().portal.problem)
        assertTrue(tracker.snapshot().portal.checking)
        assertTrue(tracker.accepts(SchoolService.PORTAL, 1L, null, newerGeneration))
    }

    private fun assertOriginalFailure(expected: Throwable, actual: Throwable?) {
        assertTrue(actual != null && actual.javaClass == expected.javaClass)
        // 协程调试会复制异常并把原对象保留为 cause；两种运行方式都必须保留原始失败。
        assertTrue(generateSequence(actual) { it.cause }.any { it === expected })
    }

    private fun tracker() = SchoolServicesTracker().apply {
        bindAccount(1L) { SchoolServicesState() }
        bindChx(1L)
    }
}
