package com.menglimi.gdust.v2.ui

import androidx.compose.runtime.MonotonicFrameClock
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheetDetentState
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
