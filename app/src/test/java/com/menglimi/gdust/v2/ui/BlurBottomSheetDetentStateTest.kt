package com.menglimi.gdust.v2.ui

import androidx.compose.runtime.MonotonicFrameClock
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheetDetentState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BlurBottomSheetDetentStateTest {
    @Test fun beginDragCreatesNewTokenWhilePreviousDragIsStillActive() {
        val state = measuredState()
        val first = state.beginDrag()
        state.dragBy(-150f, first)
        assertPosition(state, 0.25f, 0f)

        val second = state.beginDrag()
        assertNotEquals(first, second)
        assertPosition(state, 0.25f, 0f)
        state.dragBy(-150f, second)
        assertPosition(state, 0.5f, 0f)
    }

    @Test fun oldTokenMoveAndSettleCannotChangeOrEndNewGesture() = runBlocking {
        val state = measuredState()
        var dismissals = 0
        val old = state.beginDrag()
        state.dragBy(40f, old)
        val current = state.beginDrag()
        state.dragBy(20f, current)
        assertPosition(state, 0f, 60f)

        state.dragBy(-300f, old)
        assertPosition(state, 0f, 60f)
        state.settle(
            velocityY = 2_000f,
            velocityThresholdPx = 1_000f,
            dismissThresholdPx = 100f,
            onDismiss = { dismissals++ },
            sessionId = old,
        )
        assertEquals(0, dismissals)
        assertPosition(state, 0f, 60f)

        state.dragBy(-120f, current)
        assertPosition(state, 0.1f, 0f)
    }

    @Test fun cancelRejectsLateEventsAndPreservesExpandedGeometryForNextGesture() = runBlocking {
        val state = measuredState()
        var dismissals = 0
        val old = state.beginDrag()
        state.dragBy(-450f, old)
        state.cancel()
        assertPosition(state, 1f, 0f)
        assertEquals(400, state.collapsedHeightPx.intValue)

        state.dragBy(1_000f, old)
        state.dragBy(1_000f)
        state.settle(
            velocityY = 2_000f,
            velocityThresholdPx = 1_000f,
            dismissThresholdPx = 100f,
            onDismiss = { dismissals++ },
            sessionId = old,
        )
        assertEquals(0, dismissals)
        assertPosition(state, 1f, 0f)

        val current = state.beginDrag()
        assertNotEquals(old, current)
        state.dragBy(150f, current)
        assertPosition(state, 0.75f, 0f)
    }

    @Test fun resetRejectsLateEventsAndRequiresFreshMeasurements() = runBlocking {
        val state = measuredState()
        var dismissals = 0
        val old = state.beginDrag()
        state.dragBy(140f, old)
        state.reset()
        assertPosition(state, 0f, 0f)
        assertEquals(0, state.collapsedHeightPx.intValue)

        state.dragBy(140f, old)
        state.dragBy(140f)
        state.settle(
            velocityY = 2_000f,
            velocityThresholdPx = 1_000f,
            dismissThresholdPx = 100f,
            onDismiss = { dismissals++ },
            sessionId = old,
        )
        assertEquals(0, dismissals)
        assertPosition(state, 0f, 0f)

        val current = state.beginDrag()
        assertNotEquals(old, current)
        state.dragBy(-300f, current)
        assertPosition(state, 0f, 0f)
        state.updateCollapsedHeight(400)
        state.updateExpansionRange(1_000)
        state.dragBy(-300f, current)
        assertPosition(state, 0.5f, 0f)
    }

    @Test fun dragTransfersDistanceBetweenExpansionAndDismissOffset() {
        val state = measuredState()
        val session = state.beginDrag()
        state.dragBy(-300f)
        assertPosition(state, 0.5f, 0f)
        state.dragBy(-600f, session)
        assertPosition(state, 1f, 0f)

        state.dragBy(150f, session)
        assertPosition(state, 0.75f, 0f)
        state.dragBy(550f, session)
        assertPosition(state, 0f, 100f)
        state.dragBy(-160f, session)
        assertPosition(state, 0.1f, 0f)
    }

    @Test fun shortPullSpringsBackAndSettledTokenCannotMoveAgain() = runBlocking(SteppingFrameClock()) {
        val state = measuredState()
        var dismissals = 0
        val session = state.beginDrag()
        state.dragBy(60f, session)
        assertPosition(state, 0f, 60f)

        state.settle(
            velocityY = 0f,
            velocityThresholdPx = 1_000f,
            dismissThresholdPx = 100f,
            onDismiss = { dismissals++ },
            sessionId = session,
        )
        assertEquals(0, dismissals)
        assertPosition(state, 0f, 0f)
        state.dragBy(200f, session)
        assertPosition(state, 0f, 0f)
    }

    @Test fun longPullDismissesOnlyOnceForTheSameToken() = runBlocking {
        val state = measuredState()
        var dismissals = 0
        val session = state.beginDrag()
        state.dragBy(140f, session)
        assertPosition(state, 0f, 140f)

        state.settle(
            velocityY = 0f,
            velocityThresholdPx = 1_000f,
            dismissThresholdPx = 100f,
            onDismiss = { dismissals++ },
            sessionId = session,
        )
        assertEquals(1, dismissals)
        state.settle(
            velocityY = 0f,
            velocityThresholdPx = 1_000f,
            dismissThresholdPx = 100f,
            onDismiss = { dismissals++ },
            sessionId = session,
        )
        assertEquals(1, dismissals)
    }

    @Test fun upwardAndDownwardDragsSettleAtExpandedAndContentDetents() = runBlocking(SteppingFrameClock()) {
        val state = measuredState()
        var dismissals = 0
        val upward = state.beginDrag()
        state.dragBy(-390f, upward)
        assertPosition(state, 0.65f, 0f)
        state.settle(
            velocityY = 0f,
            velocityThresholdPx = 1_000f,
            dismissThresholdPx = 100f,
            onDismiss = { dismissals++ },
            sessionId = upward,
        )
        assertPosition(state, 1f, 0f)

        val downward = state.beginDrag()
        state.dragBy(390f, downward)
        assertPosition(state, 0.35f, 0f)
        state.settle(
            velocityY = 0f,
            velocityThresholdPx = 1_000f,
            dismissThresholdPx = 100f,
            onDismiss = { dismissals++ },
            sessionId = downward,
        )
        assertPosition(state, 0f, 0f)
        assertEquals(0, dismissals)
    }

    @Test fun velocitySelectsDetentsAndOnlyDismissesFromContent() = runBlocking(SteppingFrameClock()) {
        val state = measuredState()
        var dismissals = 0
        suspend fun release(token: Long, velocity: Float) = state.settle(
            velocityY = velocity, velocityThresholdPx = 1_000f, dismissThresholdPx = 100f,
            onDismiss = { dismissals++ }, sessionId = token,
        )
        val upward = state.beginDrag()
        state.dragBy(-60f, upward)
        release(upward, -2_000f)
        assertPosition(state, 1f, 0f)

        val downward = state.beginDrag()
        state.dragBy(60f, downward)
        release(downward, 2_000f)
        assertPosition(state, 0f, 0f)
        assertEquals(0, dismissals)

        val dismiss = state.beginDrag()
        state.dragBy(10f, dismiss)
        release(dismiss, 2_000f)
        assertEquals(1, dismissals)
    }

    @Test fun cancelledReleaseCannotDismissEvenAfterLongFastPull() = runBlocking(SteppingFrameClock()) {
        val state = measuredState()
        var dismissals = 0
        val token = state.beginDrag()
        state.dragBy(200f, token)
        state.settle(
            velocityY = 2_000f, velocityThresholdPx = 1_000f, dismissThresholdPx = 100f,
            onDismiss = { dismissals++ }, sessionId = token, allowDismiss = false,
        )
        assertPosition(state, 0f, 0f)
        assertEquals(0, dismissals)
        state.dragBy(200f, token)
        assertPosition(state, 0f, 0f)
    }

    @Test fun newDragFreezesAnInFlightSnapAndTapResumesItsTarget() = runBlocking {
        val state = measuredState()
        val clock = PausingFrameClock()
        val old = state.beginDrag()
        state.dragBy(-60f, old)
        val snap = launch(clock) {
            state.settle(-2_000f, 1_000f, 100f, { error("Unexpected dismissal") }, old)
        }
        repeat(8) { clock.advance() }
        val frozen = state.expansionFraction
        org.junit.Assert.assertTrue(frozen > 0.1f && frozen < 1f)
        val current = state.beginDrag()
        snap.join()
        assertPosition(state, frozen, 0f)
        state.dragBy(1_000f, old)
        assertPosition(state, frozen, 0f)
        // 正文只收到按下/抬起时，继续原吸附方向，不按中间位置重新猜落点。
        kotlinx.coroutines.withContext(SteppingFrameClock()) {
            state.settle(0f, 1_000f, 100f, { error("Unexpected dismissal") }, current)
        }
        assertPosition(state, 1f, 0f)
    }

    @Test fun movedDragOverridesTheInterruptedSnapTarget() = runBlocking {
        val state = measuredState()
        val clock = PausingFrameClock()
        val old = state.beginDrag()
        state.dragBy(-60f, old)
        val snap = launch(clock) {
            state.settle(-2_000f, 1_000f, 100f, { error("Unexpected dismissal") }, old)
        }
        repeat(4) { clock.advance() }
        val current = state.beginDrag()
        snap.join()
        state.dragBy(state.expansionFraction * 600f, current)
        kotlinx.coroutines.withContext(SteppingFrameClock()) {
            state.settle(0f, 1_000f, 100f, { error("Unexpected dismissal") }, current)
        }
        assertPosition(state, 0f, 0f)
    }

    @Test fun cancelAndResetStopInFlightAnimationsWithoutLateWrites() = runBlocking {
        for (reset in listOf(false, true)) {
            val state = measuredState()
            val clock = PausingFrameClock()
            val token = state.beginDrag()
            state.dragBy(-360f, token)
            val snap = launch(clock) {
                state.settle(0f, 1_000f, 100f, { error("Unexpected dismissal") }, token)
            }
            repeat(4) { clock.advance() }
            if (reset) state.reset() else state.cancel()
            snap.join()
            assertPosition(state, if (reset) 0f else 1f, 0f)
            assertEquals(if (reset) 0 else 400, state.collapsedHeightPx.intValue)
            state.dragBy(900f, token)
            assertPosition(state, if (reset) 0f else 1f, 0f)
        }
    }

    private class PausingFrameClock : MonotonicFrameClock {
        private val frames = Channel<Unit>()
        private val applied = Channel<Unit>(Channel.UNLIMITED)
        private var frameTimeNanos = 0L

        suspend fun advance() {
            frames.send(Unit)
            applied.receive()
            yield()
        }

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            frames.receive()
            frameTimeNanos += 16_000_000L
            return onFrame(frameTimeNanos).also { applied.trySend(Unit) }
        }
    }

    private fun measuredState() = BlurBottomSheetDetentState().apply {
        updateCollapsedHeight(400)
        updateExpansionRange(1_000)
    }

    private fun assertPosition(
        state: BlurBottomSheetDetentState,
        expansionFraction: Float,
        dismissOffsetPx: Float,
    ) {
        assertEquals("expansionFraction", expansionFraction, state.expansionFraction, 0.0001f)
        assertEquals("dismissOffsetPx", dismissOffsetPx, state.dismissOffsetPx, 0.0001f)
    }

    private class SteppingFrameClock : MonotonicFrameClock {
        private var frameTimeNanos = 0L
        private var frameCount = 0

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            yield()
            check(++frameCount <= 1_000) { "Animation exceeded 1,000 synthetic frames" }
            frameTimeNanos += 16_000_000L
            return onFrame(frameTimeNanos)
        }
    }
}
