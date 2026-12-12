package com.menglimi.gdust.v2.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContinuousPageTransitionPolicyTest {
    @Test fun outgoingAndIncomingNeverOverlapAtAnyBrightness() {
        for (hasSnapshot in listOf(false, true)) {
            for (step in -100..1_100) {
                val alphas = continuousPageTransitionAlphas(step / 1_000f, hasSnapshot)
                assertTrue(alphas.outgoing in 0f..1f)
                assertTrue(alphas.incoming in 0f..1f)
                assertTrue(alphas.outgoing == 0f || alphas.incoming == 0f)
            }
        }
        assertEquals(ContinuousPageTransitionAlphas(1f, 0f), continuousPageTransitionAlphas(1f, true))
        assertEquals(ContinuousPageTransitionAlphas(0f, 0f), continuousPageTransitionAlphas(0f, true))
        assertEquals(ContinuousPageTransitionAlphas(0f, 0f), continuousPageTransitionAlphas(0f, false))
        assertEquals(ContinuousPageTransitionAlphas(0f, 1f), continuousPageTransitionAlphas(1f, false))
    }

    @Test fun rapidRetargetDuringExitKeepsExistingSnapshotAndBrightness() {
        assertEquals(ContinuousPageTransitionSource.ExistingSnapshot, source(hasSnapshot = true, visibility = 0.37f))
        assertEquals(ContinuousPageTransitionAlphas(0.37f, 0f), continuousPageTransitionAlphas(0.37f, true))
    }

    @Test fun rapidRetargetDuringEntryCapturesOnlyCurrentPageAtCurrentBrightness() {
        assertEquals(ContinuousPageTransitionSource.CurrentPage, source(visibility = 0.42f))
        val before = continuousPageTransitionAlphas(0.42f, false)
        val after = continuousPageTransitionAlphas(0.42f, true)
        assertEquals(before.incoming, after.outgoing, 0f)
        assertEquals(0f, before.outgoing, 0f)
        assertEquals(0f, after.incoming, 0f)
    }

    @Test fun rapidRetargetAtHandoffDoesNotCaptureInvisibleIntermediatePage() {
        assertEquals(ContinuousPageTransitionSource.Background, source(visibility = 0f))
        assertEquals(ContinuousPageTransitionSource.ExistingSnapshot, source(hasSnapshot = true, visibility = 0f))
        assertEquals(ContinuousPageTransitionAlphas(0f, 0f), continuousPageTransitionAlphas(0f, false))
    }

    @Test fun deactivationReducedMotionAndMissingBackgroundFinishDirectly() {
        for (hasSnapshot in listOf(false, true)) {
            for (visibility in listOf(0f, 0.4f, 1f)) {
                assertEquals(ContinuousPageTransitionSource.Direct, source(active = false, hasSnapshot = hasSnapshot, visibility = visibility))
                assertEquals(ContinuousPageTransitionSource.Direct, source(motionScale = 0f, hasSnapshot = hasSnapshot, visibility = visibility))
                assertEquals(ContinuousPageTransitionSource.Direct, source(hasBackground = false, hasSnapshot = hasSnapshot, visibility = visibility))
            }
        }
        assertEquals(ContinuousPageTransitionAlphas(0f, 1f), continuousPageTransitionAlphas(1f, false))
    }

    @Test fun invalidAnimationValuesCannotExposeBothPages() {
        for (value in listOf(Float.NaN, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)) {
            assertEquals(ContinuousPageTransitionSource.Direct, source(motionScale = value))
            assertEquals(ContinuousPageTransitionSource.Direct, source(visibility = value))
            assertEquals(ContinuousPageTransitionSource.Direct, source(hasSnapshot = true, visibility = value))
            assertEquals(ContinuousPageTransitionAlphas(0f, 0f), continuousPageTransitionAlphas(value, false))
            assertEquals(ContinuousPageTransitionAlphas(0f, 0f), continuousPageTransitionAlphas(value, true))
        }
    }

    private fun source(
        active: Boolean = true,
        motionScale: Float = 1f,
        hasBackground: Boolean = true,
        hasSnapshot: Boolean = false,
        visibility: Float = 1f,
    ) = continuousPageTransitionSource(active, motionScale, hasBackground, hasSnapshot, visibility)
}
