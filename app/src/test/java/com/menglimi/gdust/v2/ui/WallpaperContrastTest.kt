package com.menglimi.gdust.v2.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperContrastTest {
    @Test
    fun scrimFollowsThemeAndPreservesTheRequestedStrength() {
        assertEquals(Color.Black.copy(alpha = 0.35f), wallpaperScrimColor(true, 0.35f))
        assertEquals(Color.White.copy(alpha = 0.35f), wallpaperScrimColor(false, 0.35f))
        assertEquals(0f, wallpaperScrimColor(false, -1f).alpha, 0.001f)
        assertEquals(0.85f, wallpaperScrimColor(true, 1f).alpha, 0.001f)
    }

    @Test
    fun ordinaryCardsPreserveEveryMaterialRequestWithAndWithoutWallpaper() {
        forEachMaterial { level ->
            listOf(false, true).forEach { dark ->
                val ds = dsFor(dark)
                val requested = NexioMaterial.glassSurfaceAlpha(if (dark) 0.50f else 0.68f, isLight = !dark)
                listOf<Float?>(null, 0f, 0.35f, 0.85f).forEach { dim ->
                    assertEquals("level=$level dark=$dark dim=$dim", requested,
                        appCardSurfaceAlpha(ds.card, ds, requested, dim,
                            protectWallpaperText = false, canSampleGlass = level != NexioMaterialLevel.None), 0f)
                }
            }
        }
    }

    @Test
    fun ordinaryCardsDoNotConsultUnrelatedOrImpossibleTextRoles() {
        val ds = dsFor(false).copy(text = Color.Black, sub = Color.White)
        listOf(0.18f, 0.48f, 0.50f, 0.68f).forEach { requested ->
            assertEquals(requested, appCardSurfaceAlpha(ds.card, ds, requested, 0f,
                protectWallpaperText = false, canSampleGlass = true), 0f)
            assertEquals(1f, appCardSurfaceAlpha(ds.card, ds, requested, 0f,
                protectWallpaperText = true, canSampleGlass = true), 0f)
        }
    }

    @Test
    fun protectedRegionsRetainReadableTextOverWallpaperColors() {
        listOf(false, true).forEach { dark ->
            listOf(null, Color(0xFFFFD600), Color(0xFF00E5FF), Color(0xFFFF4081),
                Color(0xFF1A237E), Color(0xFF6750A4)).forEach { seed ->
                val ds = dsFor(dark, nexioColors(dark, seed))
                listOf(0f, 0.35f, 0.85f).forEach { dim ->
                    listOf(0.18f, 0.48f, 0.50f, 0.68f, 0.84f, 0.98f).forEach { requested ->
                        val alpha = appCardSurfaceAlpha(ds.card, ds, requested, dim,
                            protectWallpaperText = true, canSampleGlass = true)
                        assertTrue(alpha >= requested && alpha <= 1f)
                        assertReadable(ds.card, ds, alpha, dim)
                    }
                }
            }
        }
    }

    @Test
    fun textRegionsStillRaiseInsufficientMaterialRequests() {
        forEachMaterial { level ->
            if (level != NexioMaterialLevel.None) {
                listOf(false, true).forEach { dark ->
                    val ds = dsFor(dark)
                    val requested = NexioMaterial.glassSurfaceAlpha(if (dark) 0.50f else 0.68f, isLight = !dark)
                    val alpha = appCardSurfaceAlpha(ds.card, ds, requested, 0.35f,
                        protectWallpaperText = true, canSampleGlass = true)
                    assertTrue("level=$level dark=$dark", alpha > requested)
                    assertReadable(ds.card, ds, alpha, 0.35f)
                }
            }
        }
    }

    @Test
    fun aiAndSemanticCardsNeverReduceTheirOriginalRequests() {
        forEachMaterial { level ->
            listOf(false, true).forEach { dark ->
                val ds = dsFor(dark)
                val materialAlpha = NexioMaterial.glassSurfaceAlpha(if (dark) 0.50f else 0.68f, isLight = !dark)
                val aiAlpha = aiChatGlassSurfaceAlpha(dark)
                val semanticAlpha = materialAlpha.coerceAtLeast(0.84f)
                val tint = ds.danger.copy(alpha = 0.08f).compositeOver(ds.card)
                assertTrue(aiAlpha >= 0.84f)
                listOf(ds.card to aiAlpha, tint to semanticAlpha).forEach { (base, requested) ->
                    listOf<Float?>(null, 0f, 0.35f, 0.85f).forEach { dim ->
                        val alpha = appCardSurfaceAlpha(base, ds, requested, dim,
                            protectWallpaperText = true, canSampleGlass = level != NexioMaterialLevel.None)
                        assertTrue("level=$level dark=$dark dim=$dim", alpha >= requested)
                        if (dim == null) assertEquals(requested, alpha, 0f)
                    }
                }
            }
        }
    }

    @Test
    fun shortTextBackingKeepsItsStaticFloorAcrossMaterialLevels() {
        forEachMaterial {
            listOf(false, true).forEach { dark ->
                val ds = dsFor(dark)
                val requested = if (dark) 0.78f else 0.84f
                listOf(0f, 0.35f, 0.85f).forEach { dim ->
                    val alpha = wallpaperTextSurfaceAlpha(ds.card, ds, dim)
                    assertTrue(alpha >= requested)
                    assertEquals(readableWallpaperSurfaceAlpha(ds.card, ds, requested, dim), alpha, 0f)
                    assertReadable(ds.card, ds, alpha, dim)
                }
                val translucent = ds.card.copy(alpha = 0.42f)
                assertEquals(translucent.alpha, wallpaperTextSurfaceAlpha(translucent, ds, null), 0f)
            }
        }
    }

    @Test
    fun noneAndUnavailableNativeSamplingStayOpaque() {
        forEachMaterial {
            listOf(false, true).forEach { dark ->
                val ds = dsFor(dark)
                listOf<Float?>(null, 0f, 0.35f, 0.85f).forEach { dim ->
                    listOf(false, true).forEach { protect ->
                        assertEquals(1f, appCardSurfaceAlpha(ds.card, ds, 0.18f, dim,
                            protectWallpaperText = protect, canSampleGlass = false), 0f)
                    }
                }
                assertEquals(1f, appCardSurfaceAlpha(ds.card, ds, 1f, 0f,
                    protectWallpaperText = true, canSampleGlass = true), 0f)
            }
        }
    }

    @Test
    fun sufficientBackingIsNotReducedAndImpossibleBaseBecomesOpaque() {
        val ds = dsFor(false)
        assertEquals(1f, readableWallpaperSurfaceAlpha(ds.card, ds, 1f, 0f), 0f)
        val impossible = ds.copy(text = Color.Black, sub = Color.White)
        assertEquals(1f, readableWallpaperSurfaceAlpha(ds.card, impossible, 0.5f, 0f), 0f)
    }

    private fun assertReadable(base: Color, ds: Ds, alpha: Float, dim: Float) {
        val foregrounds = listOf(ds.text, ds.sub, ds.accentText, ds.successText, ds.danger)
        listOf(Color.Black, Color.White, Color.Gray, Color.Red, Color.Green, Color.Blue).forEach { image ->
            val background = base.copy(alpha = alpha).compositeOver(
                wallpaperScrimColor(ds.isDark, dim).compositeOver(image))
            foregrounds.forEach { foreground ->
                assertTrue("dark=${ds.isDark} dim=$dim alpha=$alpha text=$foreground",
                    textContrast(foreground, background) >= 4.5f)
            }
        }
    }

    private fun forEachMaterial(check: (NexioMaterialLevel) -> Unit) {
        val previous = NexioMaterial.level
        try {
            NexioMaterialLevel.entries.forEach { level ->
                NexioMaterial.level = level
                check(level)
            }
        } finally {
            NexioMaterial.level = previous
        }
    }
}
