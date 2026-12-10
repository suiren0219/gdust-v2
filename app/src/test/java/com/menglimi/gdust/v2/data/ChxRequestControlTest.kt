package com.menglimi.gdust.v2.data

import com.menglimi.chaoxing.ChxRequestGate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** 全部使用内存响应；不创建 HTTP 客户端、不访问 CookieManager 或网络。 */
class ChxRequestControlTest {
    private val captcha = SessionResponse(200, """{"code":9010,"msg":"验证码"}""", null)

    @Test fun pauseCallbackRetainsCancelledCurrentIdentityButRejectsOldIdentity() = runBlocking {
        val recorded = mutableListOf<Pair<ChxRequestControl.Identity, com.menglimi.chaoxing.ChxRequestPause>>()
        val control = ChxRequestControl(ChxRequestGate(intervalMillis = 0), onPause = { owner, pause -> recorded += owner to pause })
        val firstIdentity = control.bindIdentity("synthetic-a")
        var oldOwner: Any? = null
        val started = CompletableDeferred<Unit>()
        val request = launch {
            control.read(1, {}, identity = firstIdentity) { owner, _ ->
                oldOwner = owner
                started.complete(Unit)
                awaitCancellation()
            }
        }
        started.await()
        request.cancelAndJoin()
        control.recordResponse(requireNotNull(oldOwner), SessionResponse(429, """{"code":"0910"}""", null, "2"))
        assertEquals(firstIdentity, recorded.single().first)
        assertTrue(recorded.single().second.verificationRequired)
        val count = recorded.size
        control.bindIdentity("synthetic-b")
        control.recordResponse(requireNotNull(oldOwner), captcha)
        assertEquals(count, recorded.size)
    }

    @Test fun webResponseOwnerRetains429AfterCancellationAndRejectsAChangedIdentity() {
        var time = 10_000L
        val control = ChxRequestControl(ChxRequestGate(now = { time }, intervalMillis = 0), { time })
        val first = control.bindIdentity("synthetic-web-a")
        val owner = control.webOwner { control.checkIdentity(first) }
        control.recordResponse(owner, SessionResponse(429, "", null, "30"))
        assertEquals(40_000L, control.pause.value!!.retryAt)
        assertFalse(control.pause.value!!.verificationRequired)
        assertTrue(runCatching { control.check() }.exceptionOrNull() is ChxCourseReadException)

        control.bindIdentity("synthetic-web-b")
        time = 11_000L
        control.recordResponse(owner, SessionResponse(429, "", null, "300"))
        assertEquals(40_000L, control.pause.value!!.retryAt)
    }

    @Test fun webOwnerRechecksPauseBeforeStartingAQueuedNavigation() {
        val control = ChxRequestControl(ChxRequestGate(now = { 10_000L }, intervalMillis = 0), { 10_000L })
        val owner = control.webOwner {}
        var navigations = 0
        val navigate = { control.check(); navigations++ }
        control.recordResponse(owner, SessionResponse(429, "", null, "2"))
        assertTrue(runCatching { navigate() }.exceptionOrNull() is ChxCourseReadException)
        assertEquals(0, navigations)
    }

    @Test fun pauseCallbackRunsOutsideIdentityLockToAvoidStoreLockInversion() = runBlocking {
        lateinit var control: ChxRequestControl
        var callbacks = 0
        control = ChxRequestControl(ChxRequestGate(intervalMillis = 0), onPause = { _, _ ->
            assertCallbackDoesNotHoldIdentityLock(control)
            callbacks++
        })
        control.bindIdentity("synthetic-deadlock")
        val owner = "synthetic-owner"
        control.execute(owner, {}) { SessionResponse(200, "ok", null) }
        control.recordResponse(owner, captcha)
        assertEquals(1, callbacks)
        assertTrue(control.pause.value!!.verificationRequired)
    }

    private fun assertCallbackDoesNotHoldIdentityLock(control: ChxRequestControl) {
        val completed = CountDownLatch(1)
        val reader = Thread {
            control.currentIdentity()
            completed.countDown()
        }.apply { isDaemon = true }
        reader.start()
        assertTrue("回调执行期间其他线程必须能够取得身份锁", completed.await(3, TimeUnit.SECONDS))
        reader.join(1_000)
        assertFalse(reader.isAlive)
    }

    @Test fun sharedTransportWaitsAfterCompletionAndRechecksBeforeSending() = runBlocking {
        var time = 10_000L
        val waits = mutableListOf<Long>()
        val gate = ChxRequestGate({ time }, intervalMillis = 1_500L, wait = { waits += it; time += it })
        val control = ChxRequestControl(gate, { time })
        control.execute("manual", {}) { time += 250; SessionResponse(200, "one", null) }
        control.execute("night", {}) { SessionResponse(200, "two", null) }
        assertEquals(listOf(1_500L), waits)
        assertEquals(11_750L, time)
    }

    @Test fun recoveredCallbackRunsOutsideIdentityLockToAvoidStoreLockInversion() = runBlocking {
        lateinit var control: ChxRequestControl
        var callbacks = 0
        var reads = 0
        control = ChxRequestControl(ChxRequestGate(intervalMillis = 0), onRecovered = {
            assertCallbackDoesNotHoldIdentityLock(control)
            callbacks++
        })
        val identity = control.bindIdentity("synthetic-recovery-deadlock")
        val outcome = runCatching {
            control.read(1, {}, identity = identity) { owner, check ->
                control.execute(owner, check) {
                    if (++reads == 1) captcha else SessionResponse(200, "ok", null)
                }
                true
            }
        }
        assertTrue(outcome.exceptionOrNull() is ChxCourseReadException)
        control.recover(1, {}, afterWebVerification = true, identity = identity)
        assertEquals(1, callbacks)
        assertEquals(2, reads)
        assertNull(control.pause.value)
    }

    @Test fun firstPauseStopsQueuedCoursesAndTheirTransportIsNeverCalled() = runBlocking {
        val control = ChxRequestControl(ChxRequestGate(intervalMillis = 0))
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var sent = 0
        coroutineScope {
            val first = async {
                runCatching {
                    control.read(1, {}) { owner, check ->
                        control.execute(owner, check) {
                            sent++
                            started.complete(Unit)
                            release.await()
                            captcha
                        }
                    }
                }.exceptionOrNull()
            }
            started.await()
            val queued = async {
                runCatching {
                    control.read(1, {}) { owner, check ->
                        control.execute(owner, check) {
                            sent++
                            SessionResponse(200, "不应发送", null)
                        }
                    }
                }.exceptionOrNull()
            }
            release.complete(Unit)
            assertTrue((first.await() as ChxCourseReadException).verificationRequired)
            assertTrue((queued.await() as ChxCourseReadException).verificationRequired)
        }
        assertEquals(1, sent)
        assertTrue(control.pause.value!!.verificationRequired)
    }

    @Test fun cancellationDuringCookieCommitKeepsPauseAndOriginalRecoveryTarget() = runBlocking {
        val control = ChxRequestControl(ChxRequestGate(intervalMillis = 0))
        val received = CompletableDeferred<Unit>()
        var detailReads = 0
        var listReads = 0
        var sent = 0
        var cancelled = false
        val first = launch {
            try {
                control.read(1, {}, validateRecovery = { it > 0L }) { owner, check ->
                    detailReads++
                    control.execute(owner, check) {
                        sent++
                        if (detailReads == 1) {
                            control.recordResponse(owner, captcha)
                            received.complete(Unit)
                            awaitCancellation()
                        }
                        SessionResponse(200, "合成详情", null)
                    }
                    123L
                }
            } catch (_: CancellationException) { cancelled = true }
        }
        received.await()
        val queued = async {
            runCatching {
                control.read(1, {}) { owner, check ->
                    control.execute(owner, check) {
                        listReads++; sent++
                        SessionResponse(200, "不应发送", null)
                    }
                }
            }.exceptionOrNull()
        }
        first.cancelAndJoin()
        assertTrue(cancelled)
        assertTrue(queued.await() is ChxCourseReadException)
        assertTrue(control.pause.value!!.verificationRequired)
        assertEquals(1, sent)
        control.recover(1, {}, afterWebVerification = true)
        assertEquals(2, detailReads)
        assertEquals(0, listReads)
        assertEquals(2, sent)
        assertNull(control.pause.value)
    }

    @Test fun responseArrivingAfterCancelledReadKeepsItsRecoveryTarget() = runBlocking {
        val now = { 1_000L }
        val control = ChxRequestControl(ChxRequestGate(now = now, intervalMillis = 0), now = now)
        control.bindIdentity("A")
        val started = CompletableDeferred<Any>()
        var detailReads = 0
        var listReads = 0
        val first = launch {
            control.read<Long>(1, {}, validateRecovery = { it > 0L }) { owner, check ->
                detailReads++
                control.execute(owner, check) {
                    if (detailReads == 1) {
                        started.complete(owner)
                        awaitCancellation()
                    }
                    SessionResponse(200, "合成详情", null)
                }
                123L
            }
        }
        val owner = started.await()
        first.cancelAndJoin()
        assertTrue(first.isCancelled)
        assertNull(control.pause.value)
        // HTTP 回调在业务 finally 完成后才记录已收到的响应。
        control.recordResponse(owner, captcha)
        assertTrue(control.pause.value!!.verificationRequired)
        assertTrue(runCatching {
            control.read(1, {}) { queuedOwner, check ->
                control.execute(queuedOwner, check) { listReads++; SessionResponse(200, "不应发送", null) }
            }
        }.isFailure)
        assertTrue(runCatching { control.recover(2, {}, true) }.isFailure)
        assertEquals(1, detailReads)
        control.recover(1, {}, afterWebVerification = true)
        assertEquals(2, detailReads)
        assertEquals(0, listReads)
        assertNull(control.pause.value)
    }

    @Test fun queuedListCannotReplaceBlockedDetailAndOnlyValidatedDetailResumes() = runBlocking {
        val control = ChxRequestControl(ChxRequestGate(intervalMillis = 0))
        var detailReads = 0
        var listReads = 0
        var validDetail = false
        runCatching {
            control.read(1, {}, validateRecovery = { it > 0L }) { owner, check ->
                detailReads++
                control.execute(owner, check) {
                    if (detailReads == 1) captcha else SessionResponse(200, "详情", null)
                }
                if (validDetail) 123L else 0L
            }
        }
        runCatching {
            control.read(1, {}) { owner, check ->
                control.execute(owner, check) { listReads++; SessionResponse(200, "列表", null) }
            }
        }
        val failure = runCatching { control.recover(1, {}, afterWebVerification = true) }.exceptionOrNull()
        assertTrue(failure is ChxCourseReadException)
        assertEquals(2, detailReads)
        assertEquals(0, listReads)
        assertNotNull(control.pause.value)
        validDetail = true
        control.recover(1, {}, afterWebVerification = true)
        assertEquals(3, detailReads)
        assertEquals(0, listReads)
        assertNull(control.pause.value)
    }

    @Test fun cancellationAndChangedAccountKeepPauseAndDoNotRunOtherBusiness() = runBlocking {
        val control = ChxRequestControl(ChxRequestGate(intervalMillis = 0))
        val cancelled = CancellationException("合成取消")
        var calls = 0
        runCatching {
            control.read(1, {}) { owner, check ->
                if (++calls > 1) throw cancelled
                control.execute(owner, check) { captcha }
            }
        }
        val accountFailure = runCatching { control.recover(2, {}, true) }.exceptionOrNull()
        assertTrue(accountFailure is ChxCourseReadException)
        assertEquals(1, calls)
        assertNotNull(control.pause.value)
        assertSame(cancelled, runCatching { control.recover(1, {}, true) }.exceptionOrNull())
        assertNotNull(control.pause.value)
        assertTrue(runCatching { control.check() }.exceptionOrNull() is ChxCourseReadException)
    }

    @Test fun missingBusinessContextCannotClearEvenAfterManualWebVerification() = runBlocking {
        val gate = ChxRequestGate(intervalMillis = 0)
        gate.record(ChxCourseReadException("合成暂停", verificationRequired = true))
        val control = ChxRequestControl(gate)
        val failure = runCatching { control.recover(1, {}, true) }.exceptionOrNull()
        assertTrue(failure is ChxCourseReadException)
        assertNotNull(control.pause.value)
    }

    @Test fun cooldownAndCaptchaMustBothBeSatisfiedAndTimeAloneNeverResumes() = runBlocking {
        var now = 1_000L
        val clock = { now }
        val control = ChxRequestControl(ChxRequestGate(now = clock, intervalMillis = 0), now = clock)
        var sent = 0
        runCatching {
            control.read(1, {}) { owner, check ->
                control.execute(owner, check) {
                    if (++sent == 1) captcha.copy(status = 429, retryAfter = "2")
                    else SessionResponse(200, "成功", null)
                }
            }
        }
        assertTrue(control.pause.value!!.verificationRequired)
        assertEquals(3_000L, control.pause.value!!.retryAt)
        assertTrue(runCatching { control.recover(1, {}, true) }.isFailure)
        assertEquals(1, sent)
        now = 3_001L
        assertTrue(runCatching { control.check() }.isFailure)
        assertTrue(runCatching { control.recover(1, {}, false) }.isFailure)
        assertEquals(1, sent)
        control.recover(1, {}, true)
        assertEquals(2, sent)
        assertNull(control.pause.value)
    }

    @Test fun oldIdentityResponseAndReadFinallyCannotReplaceNewIdentityTarget() = runBlocking {
        val now = { 1_000L }
        val control = ChxRequestControl(ChxRequestGate(now = now, intervalMillis = 0), now = now)
        val identityA = control.bindIdentity("A")
        val oldStarted = CompletableDeferred<Any>()
        val finishOld = CompletableDeferred<Unit>()
        val oldRead = async {
            runCatching {
                control.read(1, {}, identity = identityA) { owner, _ ->
                    control.recordResponse(owner, captcha)
                    oldStarted.complete(owner)
                    finishOld.await()
                    true
                }
            }.exceptionOrNull()
        }
        val oldOwner = oldStarted.await()
        assertTrue(control.pause.value!!.verificationRequired)
        val identityB = control.bindIdentity("B")
        var bReads = 0
        runCatching {
            control.read(2, {}, identity = identityB) { owner, check ->
                bReads++
                control.execute(owner, check) {
                    if (bReads == 1) captcha else SessionResponse(200, "B 新请求", null)
                }
            }
        }
        control.recordResponse(oldOwner, captcha.copy(status = 429, retryAfter = "30"))
        assertEquals(0L, control.pause.value!!.retryAt)
        finishOld.complete(Unit)
        assertTrue(oldRead.await() is CancellationException)
        assertTrue(control.pause.value!!.verificationRequired)
        control.recover(2, {}, afterWebVerification = true, identity = identityB)
        assertEquals(2, bReads)
        assertNull(control.pause.value)
    }

    @Test fun identityChangeDuringRecoveryCannotClearNewIdentityPause() = runBlocking {
        val now = { 1_000L }
        val control = ChxRequestControl(ChxRequestGate(now = now, intervalMillis = 0), now = now)
        val identityA = control.bindIdentity("A")
        val recoveryStarted = CompletableDeferred<Unit>()
        val finishRecovery = CompletableDeferred<Unit>()
        var aReads = 0
        runCatching {
            control.read(1, {}, identity = identityA) { owner, check ->
                aReads++
                if (aReads == 1) control.execute(owner, check) { captcha }
                else {
                    recoveryStarted.complete(Unit)
                    finishRecovery.await()
                }
                true
            }
        }
        val oldRecovery = async {
            runCatching {
                control.recover(1, {}, afterWebVerification = true, identity = identityA)
            }.exceptionOrNull()
        }
        recoveryStarted.await()
        val identityB = control.bindIdentity("B")
        var bReads = 0
        runCatching {
            control.read(2, {}, identity = identityB) { owner, check ->
                bReads++
                control.execute(owner, check) {
                    if (bReads == 1) captcha else SessionResponse(200, "B 新请求", null)
                }
            }
        }
        finishRecovery.complete(Unit)
        assertTrue(oldRecovery.await() is CancellationException)
        assertTrue(control.pause.value!!.verificationRequired)
        control.recover(2, {}, afterWebVerification = true, identity = identityB)
        assertEquals(2, bReads)
        assertNull(control.pause.value)
    }

    @Test fun invalidatedIdentityCannotReplayRecoveryAfterSameUidRebind() = runBlocking {
        val now = { 1_000L }
        val control = ChxRequestControl(ChxRequestGate(now = now, intervalMillis = 0), now = now)
        val oldIdentity = control.bindIdentity("A")
        var oldReads = 0
        var newReads = 0
        runCatching {
            control.read(7, {}, identity = oldIdentity) { owner, check ->
                oldReads++
                control.execute(owner, check) { captcha }
            }
        }
        control.invalidateIdentity()
        val reboundIdentity = control.bindIdentity("A")
        assertTrue(oldIdentity != reboundIdentity)
        runCatching {
            control.read(7, {}, identity = reboundIdentity) { owner, check ->
                newReads++
                control.execute(owner, check) {
                    if (newReads == 1) captcha else SessionResponse(200, "重新绑定详情", null)
                }
            }
        }
        control.recover(7, {}, afterWebVerification = true, identity = reboundIdentity)
        assertEquals(1, oldReads)
        assertEquals(2, newReads)
        assertNull(control.pause.value)
    }

    @Test fun identityChangeKeeps429DeadlineAndAllowsNormalReadAfterExpiry() = runBlocking {
        var now = 1_000L
        val clock = { now }
        val control = ChxRequestControl(ChxRequestGate(now = clock, intervalMillis = 0), now = clock)
        control.bindIdentity("A")
        var sends = 0
        runCatching {
            control.read(1, {}) { owner, check ->
                control.execute(owner, check) {
                    sends++
                    SessionResponse(429, "{}", null, retryAfter = "2")
                }
            }
        }
        assertEquals(3_000L, control.pause.value!!.retryAt)
        val identityB = control.bindIdentity("B")
        assertEquals(3_000L, control.pause.value!!.retryAt)
        val beforeDeadline = runCatching {
            control.read(2, {}, identity = identityB) { owner, check ->
                control.execute(owner, check) {
                    sends++
                    SessionResponse(200, "不可发送", null)
                }
            }
        }.exceptionOrNull()
        assertTrue(beforeDeadline is ChxCourseReadException)
        assertEquals(1, sends)
        now = 3_001L
        control.read(2, {}, identity = identityB) { owner, check ->
            control.execute(owner, check) {
                sends++
                SessionResponse(200, "成功", null)
            }
        }
        assertEquals(2, sends)
        assertNull(control.pause.value)
    }

    @Test fun recoveryUsesFreshSessionCheckForSameIdentity() = runBlocking {
        val now = { 1_000L }
        val control = ChxRequestControl(ChxRequestGate(now = now, intervalMillis = 0), now = now)
        val identity = control.bindIdentity("A")
        var requestVersion = 1
        var reads = 0
        runCatching {
            control.read(1, { assertEquals(1, requestVersion) }, identity = identity) { owner, check ->
                reads++
                control.execute(owner, check) {
                    if (reads == 1) captcha else SessionResponse(200, "成功", null)
                }
            }
        }
        requestVersion = 2
        control.recover(1, { assertEquals(2, requestVersion) }, afterWebVerification = true, identity = identity)
        assertEquals(2, reads)
        assertNull(control.pause.value)
    }

    @Test fun identityChangedAfterReadCannotCommitOldOwnerSnapshotOrTodos() = runBlocking {
        val control = ChxRequestControl(ChxRequestGate(intervalMillis = 0))
        val identityA = control.bindIdentity("A")
        val readFinished = CompletableDeferred<Unit>()
        val allowCommit = CompletableDeferred<Unit>()
        var owner = "B"
        var snapshot = "B 的快照"
        var todos = listOf("B 的待办")
        val oldRead = async {
            val result = control.read(1, {}, identity = identityA) { _, _ -> "A 的快照" }
            readFinished.complete(Unit)
            allowCommit.await()
            runCatching {
                control.withIdentity(identityA) {
                    owner = "A"
                    snapshot = result
                    todos = listOf("A 的待办")
                }
            }.exceptionOrNull()
        }
        readFinished.await()
        control.bindIdentity("B")
        allowCommit.complete(Unit)
        assertTrue(oldRead.await() is CancellationException)
        assertEquals("B", owner)
        assertEquals("B 的快照", snapshot)
        assertEquals(listOf("B 的待办"), todos)
    }

    @Test fun pausedIdentityCannotCommitPartialBusinessResults() = runBlocking {
        val control = ChxRequestControl(ChxRequestGate(intervalMillis = 0))
        val identity = control.bindIdentity("A")
        runCatching {
            control.read(1, {}, identity = identity) { owner, check ->
                control.execute(owner, check) { captcha }
            }
        }
        var commits = 0
        val failure = runCatching { control.withIdentity(identity) { commits++ } }.exceptionOrNull()
        assertTrue(failure is ChxCourseReadException)
        assertEquals(0, commits)
        assertNotNull(control.pause.value)
    }

    @Test fun identityChangeCannotInterleaveIdentityCheckAndCommit() {
        val control = ChxRequestControl(ChxRequestGate(intervalMillis = 0))
        val identity = control.bindIdentity("A")
        val switching = CountDownLatch(1)
        val changed = CountDownLatch(1)
        val workerFailure = AtomicReference<Throwable?>()
        val switcher = Thread {
            switching.countDown()
            try {
                control.bindIdentity("B")
            } catch (failure: Throwable) {
                workerFailure.set(failure)
            } finally {
                changed.countDown()
            }
        }
        var committed = false
        try {
            control.withIdentity(identity, {
                switcher.start()
                assertTrue(switching.await(5, TimeUnit.SECONDS))
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
                while (switcher.state != Thread.State.BLOCKED && changed.count != 0L && System.nanoTime() < deadline) {
                    Thread.yield()
                }
                assertEquals(Thread.State.BLOCKED, switcher.state)
                control.checkIdentity(identity)
            }) {
                assertEquals(Thread.State.BLOCKED, switcher.state)
                control.checkIdentity(identity)
                committed = true
            }
        } finally {
            switcher.join(5_000)
        }
        assertFalse(switcher.isAlive)
        assertNull(workerFailure.get())
        assertTrue(committed)
        assertEquals("B", control.currentIdentity().uid)
    }

    @Test fun identityEpochChangedDuringLiveUidCheckCannotCommit() {
        val control = ChxRequestControl(ChxRequestGate(intervalMillis = 0))
        val identity = control.bindIdentity("A")
        var committed = false
        val failure = runCatching {
            control.withIdentity(identity, {
                control.invalidateIdentity()
                control.bindIdentity("A")
            }) { committed = true }
        }.exceptionOrNull()
        assertTrue(failure is CancellationException)
        assertFalse(committed)
    }

    @Test fun gateIntervalRechecksNightWindowDisabledAndGenerationBeforeSecondTransport() = runBlocking {
        listOf("night-window", "sync-disabled", "generation").forEach { scenario ->
            var now = 10_000L
            var nightOpen = true
            var syncEnabled = true
            var generation = 1L
            val requestGeneration = generation
            var transports = 0
            val gate = ChxRequestGate(
                now = { now },
                intervalMillis = 1_000L,
                wait = { waited ->
                    now += waited
                    when (scenario) {
                        "night-window" -> nightOpen = false
                        "sync-disabled" -> syncEnabled = false
                        "generation" -> generation++
                    }
                },
            )
            val control = ChxRequestControl(gate, now = { now })
            fun checkAdditional() {
                when (scenario) {
                    "night-window" -> if (!nightOpen) throw CancellationException("已离开夜间窗口")
                    "sync-disabled" -> if (!syncEnabled) throw CancellationException("夜间同步已关闭")
                    "generation" -> if (generation != requestGeneration) throw CancellationException("夜间同步代次已变更")
                }
            }

            control.read(1, {}, checkAdditional = ::checkAdditional) { owner, check ->
                control.execute(owner, check) {
                    transports++
                    SessionResponse(200, "首次请求", null)
                }
            }
            val failure = runCatching {
                control.read(1, {}, checkAdditional = ::checkAdditional) { owner, check ->
                    control.execute(owner, check) {
                        transports++
                        SessionResponse(200, "不应发送", null)
                    }
                }
            }.exceptionOrNull()
            assertTrue("$scenario 应在闸门等待后取消", failure is CancellationException)
            assertEquals("$scenario 不得发送第二次 transport", 1, transports)
        }
    }

    @Test fun sameIdentityCancellationAcrossWindowStillLocks0910ThroughOnPause() = runBlocking {
        var nightOpen = true
        val pauses = mutableListOf<Pair<ChxRequestControl.Identity, com.menglimi.chaoxing.ChxRequestPause>>()
        val control = ChxRequestControl(
            ChxRequestGate(intervalMillis = 0),
            onPause = { identity, pause -> pauses += identity to pause },
        )
        val identity = control.bindIdentity("synthetic-same")
        val started = CompletableDeferred<Any>()
        val request = launch {
            control.read(1, {}, identity = identity, checkAdditional = {
                if (!nightOpen) throw CancellationException("已跨过夜间窗口")
            }) { owner, check ->
                control.execute(owner, check) {
                    started.complete(owner)
                    awaitCancellation()
                    SessionResponse(200, "不会返回", null)
                }
            }
        }
        val owner = started.await()
        nightOpen = false
        request.cancelAndJoin()
        control.recordResponse(owner, SessionResponse(200, """{"code":"0910"}""", null))

        assertTrue(request.isCancelled)
        assertEquals(1, pauses.size)
        assertEquals(identity, pauses.single().first)
        assertTrue(pauses.single().second.verificationRequired)
        assertTrue(control.pause.value!!.verificationRequired)
    }

    @Test fun nightPauseManualDaytimeRecoveryIgnoresOldAdditionalAndNotifiesOnce() = runBlocking {
        var nightOpen = true
        val recovered = mutableListOf<ChxRequestControl.Identity>()
        val control = ChxRequestControl(
            ChxRequestGate(intervalMillis = 0),
            onRecovered = { recovered += it },
        )
        val identity = control.bindIdentity("synthetic-night")
        var reads = 0
        val initialFailure = runCatching {
            control.read(1, {}, identity = identity, checkAdditional = {
                if (!nightOpen) throw CancellationException("已离开夜间窗口")
            }) { owner, check ->
                control.execute(owner, check) {
                    if (++reads == 1) captcha else SessionResponse(200, "真实业务结果", null)
                }
                true
            }
        }.exceptionOrNull()
        assertTrue(initialFailure is ChxCourseReadException)
        assertNotNull(control.pause.value)

        nightOpen = false
        control.recover(1, {}, afterWebVerification = true, identity = identity)
        control.recover(1, {}, afterWebVerification = true, identity = identity)

        assertEquals(2, reads)
        assertNull(control.pause.value)
        assertEquals(listOf(identity), recovered)
    }

    @Test fun failedRecoveryDoesNotInvokeOnRecovered() = runBlocking {
        val recovered = mutableListOf<ChxRequestControl.Identity>()
        val control = ChxRequestControl(
            ChxRequestGate(intervalMillis = 0),
            onRecovered = { recovered += it },
        )
        val identity = control.bindIdentity("synthetic-failed-recovery")
        val failure = IllegalStateException("详情解析失败")
        var reads = 0
        runCatching {
            control.read(1, {}, identity = identity) { owner, check ->
                control.execute(owner, check) {
                    if (++reads == 1) captcha else SessionResponse(200, "详情响应", null)
                }
                if (reads == 2) throw failure
                true
            }
        }
        val recoveryFailure = runCatching {
            control.recover(1, {}, afterWebVerification = true, identity = identity)
        }.exceptionOrNull()

        assertSame(failure, recoveryFailure)
        assertEquals(2, reads)
        assertNotNull(control.pause.value)
        assertTrue(recovered.isEmpty())
    }

    @Test fun identityChangedDuringRecoveryDoesNotInvokeOnRecovered() = runBlocking {
        val recovered = mutableListOf<ChxRequestControl.Identity>()
        val control = ChxRequestControl(
            ChxRequestGate(intervalMillis = 0),
            onRecovered = { recovered += it },
        )
        val identity = control.bindIdentity("synthetic-old")
        val recoveryStarted = CompletableDeferred<Unit>()
        val releaseRecovery = CompletableDeferred<Unit>()
        var reads = 0
        runCatching {
            control.read(1, {}, identity = identity) { owner, check ->
                control.execute(owner, check) {
                    if (++reads == 1) captcha else {
                        recoveryStarted.complete(Unit)
                        releaseRecovery.await()
                        SessionResponse(200, "详情响应", null)
                    }
                }
                true
            }
        }
        val oldRecovery = async {
            runCatching {
                runBlocking { control.recover(1, {}, afterWebVerification = true, identity = identity) }
            }.exceptionOrNull()
        }
        recoveryStarted.await()
        val newIdentity = control.bindIdentity("synthetic-new")
        val newRead = async {
            runCatching {
                control.read(2, {}, identity = newIdentity) { owner, check ->
                    control.execute(owner, check) { captcha }
                }
            }.exceptionOrNull()
        }
        releaseRecovery.complete(Unit)
        val failure = oldRecovery.await()
        val newFailure = newRead.await()

        assertTrue(failure is CancellationException)
        assertTrue(newFailure is ChxCourseReadException)
        assertEquals(2, reads)
        assertTrue(control.pause.value!!.verificationRequired)
        assertTrue(recovered.isEmpty())
    }

    @Test fun restoredCooldownBlocksManualTransportUntilExpiryWithoutRecoveryCallback() = runBlocking {
        var now = 1_000L
        val recovered = mutableListOf<ChxRequestControl.Identity>()
        val control = ChxRequestControl(
            ChxRequestGate(now = { now }, intervalMillis = 0),
            now = { now },
            onRecovered = { recovered += it },
        )
        val identity = control.bindIdentity("synthetic-restored")
        control.restoreCooldown(3_000L)
        assertEquals(3_000L, control.pause.value!!.retryAt)

        var transports = 0
        val earlyFailure = runCatching {
            control.read(1, {}, identity = identity) { owner, check ->
                control.execute(owner, check) {
                    transports++
                    SessionResponse(200, "过早请求", null)
                }
            }
        }.exceptionOrNull()
        assertTrue(earlyFailure is ChxCourseReadException)
        assertEquals(0, transports)
        assertNotNull(control.pause.value)

        now = 3_001L
        control.read(1, {}, identity = identity) { owner, check ->
            control.execute(owner, check) {
                transports++
                SessionResponse(200, "到期后的真实读取", null)
            }
        }
        assertEquals(1, transports)
        assertNull(control.pause.value)
        assertTrue(recovered.isEmpty())
    }

    @Test fun businessFailureAndCancellationAfterReadBothKeepPause() = runBlocking {
        val control = ChxRequestControl(ChxRequestGate(intervalMillis = 0))
        val failure = ChxCourseReadException("合成结构解析失败")
        var sends = 0
        var failParsing = true
        var readCompleted = false
        runCatching {
            control.read(1, {}) { owner, check ->
                control.execute(owner, check) {
                    if (++sends == 1) captcha else SessionResponse(200, "未知结构", null)
                }
                if (failParsing) throw failure
                readCompleted = true
                true
            }
        }
        assertSame(failure, runCatching { control.recover(1, {}, true) }.exceptionOrNull())
        assertNotNull(control.pause.value)
        failParsing = false
        val cancelled = CancellationException("合成会话变更")
        assertSame(cancelled, runCatching {
            control.recover(1, { if (readCompleted) throw cancelled }, true)
        }.exceptionOrNull())
        assertTrue(readCompleted)
        assertNotNull(control.pause.value)
    }
}
