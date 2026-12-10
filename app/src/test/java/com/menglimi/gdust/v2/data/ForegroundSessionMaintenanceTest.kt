package com.menglimi.gdust.v2.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** 只使用合成回调、可控时钟和协程闸门，不访问 Android 或网络。 */
class ForegroundSessionMaintenanceTest {
    private val services = listOf(SchoolService.PORTAL, SchoolService.TEACHING, SchoolService.CHX)

    @Test fun noContextSkipsCallbacksWithoutConsumingTheFirstAttempt() = runBlocking {
        val fixture = Fixture().apply { hasContext = false }

        assertTrue(fixture.run().isEmpty())
        assertTrue(fixture.probed.isEmpty())
        assertTrue(fixture.renewalChecks.isEmpty())
        assertTrue(fixture.renewed.isEmpty())

        fixture.hasContext = true
        assertEquals(services.toSet(), fixture.run())
        assertEquals(services, fixture.probed)
        assertTrue(fixture.renewed.isEmpty())
    }

    @Test fun firstAttemptReturnsAllThreeVerifiedServicesWithoutRenewal() = runBlocking {
        val fixture = Fixture()

        assertEquals(services.toSet(), fixture.run())
        assertEquals(services, fixture.probed)
        assertTrue(fixture.renewalChecks.isEmpty())
        assertTrue(fixture.renewed.isEmpty())
    }

    @Test fun falseProbeRenewsOnlyThatServiceAndPreservesOtherVerifiedResults() = runBlocking {
        val fixture = Fixture().apply {
            probe = { it != SchoolService.TEACHING }
        }

        assertEquals(services.toSet(), fixture.run())
        assertEquals(services, fixture.probed)
        assertEquals(listOf(SchoolService.TEACHING), fixture.renewalChecks)
        assertEquals(listOf(listOf(SchoolService.TEACHING)), fixture.renewed)
    }

    @Test fun failedRenewalStillReturnsTheOtherVerifiedServices() = runBlocking {
        val fixture = Fixture().apply {
            probe = { it != SchoolService.TEACHING }
            renew = { requested -> requested.associateWith { Result.failure<Unit>(IOException("合成恢复失败")) } }
        }

        assertEquals(setOf(SchoolService.PORTAL, SchoolService.CHX), fixture.run())
        assertEquals(services, fixture.probed)
        assertEquals(listOf(listOf(SchoolService.TEACHING)), fixture.renewed)
    }

    @Test fun probeIOExceptionDoesNotRenewThatServiceAndOtherProbesContinue() = runBlocking {
        val fixture = Fixture().apply {
            probe = { service ->
                when (service) {
                    SchoolService.PORTAL -> throw IOException("合成探测失败")
                    SchoolService.TEACHING -> false
                    SchoolService.CHX -> true
                }
            }
        }

        assertEquals(setOf(SchoolService.TEACHING, SchoolService.CHX), fixture.run())
        assertEquals(services, fixture.probed)
        assertEquals(listOf(SchoolService.TEACHING), fixture.renewalChecks)
        assertEquals(listOf(listOf(SchoolService.TEACHING)), fixture.renewed)
    }

    @Test fun nullProbeDoesNotRenewThatServiceAndOtherProbesContinue() = runBlocking {
        val fixture = Fixture().apply {
            probe = { service ->
                when (service) {
                    SchoolService.PORTAL -> null
                    SchoolService.TEACHING -> false
                    SchoolService.CHX -> true
                }
            }
        }

        assertEquals(setOf(SchoolService.TEACHING, SchoolService.CHX), fixture.run())
        assertEquals(services, fixture.probed)
        assertEquals(listOf(SchoolService.TEACHING), fixture.renewalChecks)
        assertEquals(listOf(listOf(SchoolService.TEACHING)), fixture.renewed)
    }

    @Test fun probeCancellationPropagatesTheSameObjectAndStopsFurtherProbesAndRenewal() = runBlocking {
        val cancelled = CancellationException("合成探测取消")
        val fixture = Fixture().apply {
            probe = { service ->
                if (service == SchoolService.TEACHING) throw cancelled
                false
            }
        }

        val actual = runCatching { fixture.run() }.exceptionOrNull()

        assertSame(cancelled, actual)
        assertEquals(listOf(SchoolService.PORTAL, SchoolService.TEACHING), fixture.probed)
        assertEquals(listOf(SchoolService.PORTAL), fixture.renewalChecks)
        assertTrue(fixture.renewed.isEmpty())
    }

    @Test fun renewalCancellationPropagatesTheSameObject() = runBlocking {
        val cancelled = CancellationException("合成恢复取消")
        val fixture = Fixture().apply {
            probe = { it != SchoolService.TEACHING }
            renew = { throw cancelled }
        }

        assertSame(cancelled, runCatching { fixture.run() }.exceptionOrNull())
        assertEquals(services, fixture.probed)
        assertEquals(listOf(listOf(SchoolService.TEACHING)), fixture.renewed)
    }

    @Test fun sameVersionDoesNotRetryWithinFiveMinutesEvenAfterFailedRenewal() = runBlocking {
        val fixture = Fixture().apply {
            probe = { it != SchoolService.TEACHING }
            renew = { requested -> requested.associateWith { Result.failure<Unit>(IOException("合成恢复失败")) } }
        }
        assertEquals(setOf(SchoolService.PORTAL, SchoolService.CHX), fixture.run())

        assertTrue(fixture.run().isEmpty())
        fixture.time = 299_999L
        assertTrue(fixture.run().isEmpty())

        assertEquals(services, fixture.probed)
        assertEquals(listOf(listOf(SchoolService.TEACHING)), fixture.renewed)
    }

    @Test fun sameVersionRetriesAtTheFiveMinuteBoundary() = runBlocking {
        val fixture = Fixture().apply {
            probe = { it != SchoolService.TEACHING }
        }
        assertEquals(services.toSet(), fixture.run())

        fixture.time = 300_000L
        assertEquals(services.toSet(), fixture.run())

        assertEquals(services + services, fixture.probed)
        assertEquals(List(2) { listOf(SchoolService.TEACHING) }, fixture.renewed)
    }

    @Test fun clockRollbackRetriesImmediatelyAndStartsANewFiveMinuteWindow() = runBlocking {
        val fixture = Fixture().apply { time = 600_000L }
        assertEquals(services.toSet(), fixture.run())

        fixture.time = 599_999L
        assertEquals(services.toSet(), fixture.run())
        assertEquals(services + services, fixture.probed)

        fixture.time = 899_998L
        assertTrue(fixture.run().isEmpty())
        assertEquals(services + services, fixture.probed)

        fixture.time = 899_999L
        assertEquals(services.toSet(), fixture.run())
        assertEquals(services + services + services, fixture.probed)
        assertTrue(fixture.renewed.isEmpty())
    }

    @Test fun versionChangeRetriesImmediatelyWithoutWaitingForTheInterval() = runBlocking {
        val fixture = Fixture().apply {
            probe = { it != SchoolService.TEACHING }
        }

        assertEquals(services.toSet(), fixture.run(version = 1L))
        assertEquals(services.toSet(), fixture.run(version = 2L))

        assertEquals(services + services, fixture.probed)
        assertEquals(List(2) { listOf(SchoolService.TEACHING) }, fixture.renewed)
    }

    @Test fun concurrentSameVersionCallsPerformOnlyOneProbeAndRenewalPass() = runBlocking {
        withTimeout(5_000L) {
            val renewalStarted = CompletableDeferred<Unit>()
            val finishRenewal = CompletableDeferred<Unit>()
            val fixture = Fixture().apply {
                probe = { it != SchoolService.TEACHING }
                renew = { requested ->
                    renewalStarted.complete(Unit)
                    finishRenewal.await()
                    requested.associateWith { Result.success(Unit) }
                }
            }

            val first = async(start = CoroutineStart.UNDISPATCHED) { fixture.run() }
            renewalStarted.await()
            val second = async(start = CoroutineStart.UNDISPATCHED) { fixture.run() }

            assertFalse(first.isCompleted)
            assertFalse(second.isCompleted)
            assertEquals(services, fixture.probed)
            assertEquals(listOf(listOf(SchoolService.TEACHING)), fixture.renewed)

            finishRenewal.complete(Unit)
            assertEquals(services.toSet(), first.await())
            assertTrue(second.await().isEmpty())
            assertEquals(services, fixture.probed)
            assertEquals(listOf(listOf(SchoolService.TEACHING)), fixture.renewed)
        }
    }

    @Test fun versionGuardRejectsStaleSuccessWhenRenewalSwallowsCancellation() = runBlocking {
        withTimeout(5_000L) {
            val cancelled = CancellationException("合成账号版本失效")
            val renewalStarted = CompletableDeferred<Unit>()
            val finishRenewal = CompletableDeferred<Unit>()
            var currentVersion = 1L
            var handledCancellation = false
            var returnedStaleSuccess = false
            val fixture = Fixture().apply {
                checkCurrent = { if (currentVersion != 1L) throw cancelled }
                probe = { it != SchoolService.TEACHING }
                renew = { requested ->
                    renewalStarted.complete(Unit)
                    try {
                        finishRenewal.await()
                    } catch (_: CancellationException) {
                        handledCancellation = true
                    }
                    returnedStaleSuccess = true
                    requested.associateWith { Result.success(Unit) }
                }
            }

            val attempt = async(start = CoroutineStart.UNDISPATCHED) {
                runCatching { fixture.run(version = 1L) }
            }
            renewalStarted.await()
            currentVersion = 2L
            finishRenewal.completeExceptionally(cancelled)

            assertSame(cancelled, attempt.await().exceptionOrNull())
            assertTrue(handledCancellation)
            assertTrue(returnedStaleSuccess)
            assertEquals(services, fixture.probed)
            assertEquals(listOf(listOf(SchoolService.TEACHING)), fixture.renewed)
        }
    }

    @Test fun pausedServiceIsNotRenewedWhileAnotherMissingServiceCanRecover() = runBlocking {
        val fixture = Fixture().apply {
            probe = { it == SchoolService.PORTAL }
            canRenew = { it != SchoolService.CHX }
        }

        assertEquals(setOf(SchoolService.PORTAL, SchoolService.TEACHING), fixture.run())
        assertEquals(services, fixture.probed)
        assertEquals(listOf(SchoolService.TEACHING, SchoolService.CHX), fixture.renewalChecks)
        assertEquals(listOf(listOf(SchoolService.TEACHING)), fixture.renewed)
    }

    @Test fun accountMismatchStopsRemainingProbesAndRenewal() = runBlocking {
        val mismatch = SchoolAccountMismatchException()
        val fixture = Fixture().apply { probe = { throw mismatch } }
        assertSame(mismatch, runCatching { fixture.run() }.exceptionOrNull())
        assertEquals(listOf(SchoolService.PORTAL), fixture.probed)
        assertTrue(fixture.renewed.isEmpty())
    }

    @Test fun cancelledProbeAllowsImmediateRetryWithTheSameVersion() = runBlocking {
        val cancelled = CancellationException("离开前台")
        val fixture = Fixture().apply { probe = { throw cancelled } }
        assertSame(cancelled, runCatching { fixture.run() }.exceptionOrNull())

        fixture.probe = { true }
        assertEquals(services.toSet(), fixture.run())
        assertEquals(listOf(SchoolService.PORTAL) + services, fixture.probed)
    }

    @Test fun cancelledRenewalAllowsImmediateRetryWithTheSameVersion() = runBlocking {
        val cancelled = CancellationException("打开登录页")
        val fixture = Fixture().apply {
            probe = { it != SchoolService.TEACHING }
            renew = { throw cancelled }
        }
        assertSame(cancelled, runCatching { fixture.run() }.exceptionOrNull())

        fixture.renew = { requested -> requested.associateWith { Result.success(Unit) } }
        assertEquals(services.toSet(), fixture.run())
        assertEquals(services + services, fixture.probed)
        assertEquals(List(2) { listOf(SchoolService.TEACHING) }, fixture.renewed)
    }

    @Test fun excludedSchoolServicesAreNeverProbedOrRenewed() = runBlocking {
        val fixture = Fixture().apply { probe = { false } }
        assertEquals(setOf(SchoolService.CHX), fixture.run(allowed = setOf(SchoolService.CHX)))
        assertEquals(listOf(SchoolService.CHX), fixture.probed)
        assertEquals(listOf(listOf(SchoolService.CHX)), fixture.renewed)
    }

    @Test fun enablingSchoolServicesDoesNotWaitForTheLearningOnlyCooldown() = runBlocking {
        val fixture = Fixture()
        fixture.run(allowed = setOf(SchoolService.CHX))
        assertEquals(services.toSet(), fixture.run())
        assertEquals(listOf(SchoolService.CHX) + services, fixture.probed)
    }

    @Test fun emptyAllowedServicesDoNotConsumeTheFirstAttempt() = runBlocking {
        val fixture = Fixture()
        assertTrue(fixture.run(allowed = emptySet()).isEmpty())
        assertTrue(fixture.probed.isEmpty())
        assertEquals(services.toSet(), fixture.run())
    }

    private class Fixture {
        var time = 0L
        var hasContext = true
        var checkCurrent: () -> Unit = {}
        var probe: suspend (SchoolService) -> Boolean? = { true }
        var canRenew: (SchoolService) -> Boolean = { true }
        var renew: suspend (List<SchoolService>) -> Map<SchoolService, Result<Unit>> = { requested ->
            requested.associateWith { Result.success(Unit) }
        }
        val probed = mutableListOf<SchoolService>()
        val renewalChecks = mutableListOf<SchoolService>()
        val renewed = mutableListOf<List<SchoolService>>()
        private val maintenance = ForegroundSessionMaintenance(now = { time })

        suspend fun run(version: Long = 1L,
            allowed: Set<SchoolService> = SchoolService.entries.toSet()): Set<SchoolService> = maintenance.run(
            version = version,
            services = allowed,
            hasContext = { hasContext },
            checkCurrent = { checkCurrent() },
            probe = { service ->
                probed += service
                probe(service)
            },
            canRenew = { service ->
                renewalChecks += service
                canRenew(service)
            },
            renew = { requested ->
                renewed.add(requested.toList())
                renew(requested)
            },
        )
    }
}
