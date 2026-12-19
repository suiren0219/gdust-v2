package com.menglimi.gdust.v2.ui.screens

import com.menglimi.gdust.v2.ui.AppMaterialStyle
import com.menglimi.gdust.v2.ui.CardAppearanceConfig
import com.menglimi.gdust.v2.ui.CardTextColorMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CardAppearanceDraftTest {
    @Test
    fun cleanDraftDoesNotRestoreValuesFromPreviousPreset() {
        val current = CardAppearanceConfig().switchingStyle(AppMaterialStyle.PAPER_FLAT)
        assertSame(current, mergeCardAppearanceDraft(current, 17.6f, false, 0.257f, false))
    }

    @Test
    fun blurDraftKeepsLatestPresetAndOtherFields() {
        val current = CardAppearanceConfig.presetDefaults(AppMaterialStyle.LIQUID)
            .copy(courseTextColor = CardTextColorMode.SOLID)
        assertEquals(
            current.copy(cardBlurPx = 18f),
            mergeCardAppearanceDraft(current, 17.6f, true, 0.9f, false),
        )
    }

    @Test
    fun alphaDraftKeepsUnchangedBlurWithoutQuantizingIt() {
        val current = CardAppearanceConfig(cardBlurPx = 8.25f)
        assertEquals(
            current.copy(cardSurfaceAlpha = 0.26f),
            mergeCardAppearanceDraft(current, 22f, false, 0.257f, true),
        )
    }

    @Test
    fun bothUnfinishedSlidersAreMergedTogether() {
        val current = CardAppearanceConfig()
        assertEquals(
            current.copy(cardBlurPx = 18f, cardSurfaceAlpha = 0.26f),
            mergeCardAppearanceDraft(current, 17.6f, true, 0.257f, true),
        )
    }

    @Test
    fun draftsAreClampedToPersistedBounds() {
        val current = CardAppearanceConfig()
        assertEquals(
            current.copy(
                cardBlurPx = CardAppearanceConfig.MAX_CARD_BLUR_PX,
                cardSurfaceAlpha = CardAppearanceConfig.MIN_CARD_SURFACE_ALPHA,
            ),
            mergeCardAppearanceDraft(current, 100f, true, -0.1f, true),
        )
        assertEquals(
            current.copy(
                cardBlurPx = CardAppearanceConfig.MIN_CARD_BLUR_PX,
                cardSurfaceAlpha = CardAppearanceConfig.MAX_CARD_SURFACE_ALPHA,
            ),
            mergeCardAppearanceDraft(current, -100f, true, 1.2f, true),
        )
    }

    @Test
    fun leavingAfterBlurFinishesKeepsItsCommitAndPendingAlpha() {
        val afterBlur = mergeCardAppearanceDraft(CardAppearanceConfig(), 17.6f, true, 0.257f, false)
        assertEquals(
            afterBlur.copy(cardSurfaceAlpha = 0.26f),
            mergeCardAppearanceDraft(afterBlur, 17.6f, false, 0.257f, true),
        )
    }
}
