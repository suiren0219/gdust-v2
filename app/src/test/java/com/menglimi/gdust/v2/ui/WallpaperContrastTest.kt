package com.menglimi.gdust.v2.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.haooz.nexioui.material.NexioGlassStyle
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.softglass.glass.CustomizeFill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperContrastTest {
    private val seeds = listOf(null, Color(0xFFFFD600), Color(0xFF00E5FF), Color(0xFFFF4081),
        Color(0xFF1A237E), Color(0xFF6750A4))
    private val dims = listOf(0f, 0.35f, 0.85f)
    private val images = buildList {
        for (r in 0..4) for (g in 0..4) for (b in 0..4) add(Color(r / 4f, g / 4f, b / 4f))
    }

    @Test
    fun scrimFollowsThemeAndContinuouslyRespondsToTheSlider() {
        listOf(false, true).forEach { dark ->
            val floor = if (dark) 0.60f else 0.50f
            assertEquals(floor, wallpaperScrimColor(dark, -1f).alpha, 0.002f)
            assertEquals(0.85f, wallpaperScrimColor(dark, 1f).alpha, 0.002f)
            var previous = floor
            for (step in 0..85) {
                val scrim = wallpaperScrimColor(dark, step / 100f)
                assertTrue(scrim.alpha >= previous - 0.002f && scrim.alpha - previous < 0.01f)
                assertEquals(if (dark) 0f else 1f, scrim.red, 0f)
                previous = scrim.alpha
            }
        }
    }

    @Test
    fun noWallpaperAndUnavailableSamplingUseSolidCardsAtEveryMaterialLevel() {
        forEachMaterial {
            listOf(false, true).forEach { dark ->
                val ds = dsFor(dark)
                val request = appCardMaterialAlpha(dark)
                assertEquals(1f, appCardSurfaceAlpha(ds.card, ds, request, null,
                    canSampleGlass = true), 0f)
                dims.forEach { dim ->
                    assertEquals(1f, appCardSurfaceAlpha(ds.card, ds, request, dim,
                        canSampleGlass = false), 0f)
                }
            }
        }
    }

    @Test
    fun wallpaperHostMakesMainAndSummaryTextReadableWithoutIndividualPatches() {
        listOf(false, true).forEach { dark ->
            seeds.forEach { seed ->
                val original = dsFor(dark, nexioColors(dark, seed))
                dims.forEach { dim ->
                    val ds = wallpaperReadableDs(original, dim)
                    assertEquals(original.card, ds.card)
                    assertEquals(original.accent, ds.accent)
                    assertEquals(ds, wallpaperReadableDs(ds, dim))
                    images.forEach { image ->
                        val background = wallpaperScrimColor(dark, dim).compositeOver(image)
                        listOf(ds.text, ds.sub).forEach { assertContrast(it, background) }
                    }
                }
            }
        }
    }

    @Test
    fun alreadyReadableForegroundsRemainUnchanged() {
        val surfaces = listOf(Color.White, Color(0xFFEEEEEE))
        val foreground = Color(0xFF333333)
        assertEquals(foreground, wallpaperReadableForeground(foreground, surfaces, false))
        val faint = Color.Black.copy(alpha = 0.2f)
        val corrected = wallpaperReadableForeground(faint, surfaces, false)
        assertEquals(faint.red, corrected.red, 0f)
        assertTrue(corrected.alpha > faint.alpha)
        surfaces.forEach { assertContrast(corrected, it) }
    }

    @Test
    fun defaultProtectedCardsStayTranslucentAcrossThemesSeedsAndExtremeWallpapers() {
        listOf(false, true).forEach { dark ->
            var minimum = 21f
            var alphaMin = 1f
            var alphaMax = 0f
            var samples = 0
            seeds.forEach { seed ->
                val original = dsFor(dark, nexioColors(dark, seed))
                dims.forEach { dim ->
                    val ds = wallpaperReadableDs(original, dim)
                    forEachMaterial { level ->
                        val request = appCardMaterialAlpha(dark)
                        val alpha = appCardSurfaceAlpha(ds.card, ds, request, dim,
                            canSampleGlass = level != NexioMaterialLevel.None)
                        if (level != NexioMaterialLevel.None) {
                            assertTrue("dark=$dark seed=$seed dim=$dim alpha=$alpha", alpha < 0.95f)
                            assertTrue(alpha >= request)
                            alphaMin = minOf(alphaMin, alpha)
                            alphaMax = maxOf(alphaMax, alpha)
                        } else assertEquals(1f, alpha, 0f)
                        images.forEach { image ->
                            val background = ds.card.copy(alpha = alpha).compositeOver(
                                wallpaperScrimColor(dark, dim).compositeOver(image))
                            foregrounds(ds).forEach { foreground ->
                                minimum = minOf(minimum, assertContrast(foreground, background))
                                samples++
                            }
                        }
                    }
                }
            }
            println("W02 cards dark=$dark samples=$samples minContrast=$minimum alpha=$alphaMin..$alphaMax")
        }
    }

    @Test
    fun tintedSurfacesUseTheSameProtectedComposition() {
        listOf(false, true).forEach { dark ->
            seeds.forEach { seed ->
                dims.forEach { dim ->
                    val ds = wallpaperReadableDs(dsFor(dark, nexioColors(dark, seed)), dim)
                    listOf(ds.card, ds.accentSoft, ds.successTint,
                        ds.danger.copy(alpha = 0.08f).compositeOver(ds.card)).forEach { base ->
                        val alpha = appCardSurfaceAlpha(base, ds, 0.18f, dim, canSampleGlass = true)
                        images.forEach { image ->
                            val surface = base.copy(alpha = alpha).compositeOver(
                                wallpaperScrimColor(dark, dim).compositeOver(image))
                            foregrounds(ds).forEach { assertContrast(it, surface) }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun strongerWallpaperScrimDoesNotRequireStrongerCardBacking() {
        listOf(false, true).forEach { dark ->
            seeds.forEach { seed ->
                // 固定文字以隔离遮罩变化，不把宿主的文字调整算作底衬变化。
                val ds = wallpaperReadableDs(dsFor(dark, nexioColors(dark, seed)), 0f)
                val weak = readableWallpaperSurfaceAlpha(ds.card, ds, 0.18f, 0f)
                val strong = readableWallpaperSurfaceAlpha(ds.card, ds, 0.18f, 0.85f)
                assertTrue(strong <= weak + 0.001f)
            }
        }
    }

    @Test
    fun shortTextBackingIsReadableWithoutTheOldOpaqueFloor() {
        listOf(false, true).forEach { dark ->
            seeds.forEach { seed ->
                dims.forEach { dim ->
                    val ds = wallpaperReadableDs(dsFor(dark, nexioColors(dark, seed)), dim)
                    val alpha = wallpaperTextSurfaceAlpha(ds.card, ds, dim)
                    assertTrue(alpha < if (dark) 0.78f else 0.84f)
                    images.forEach { image ->
                        val surface = ds.card.copy(alpha = alpha).compositeOver(
                            wallpaperScrimColor(dark, dim).compositeOver(image))
                        foregrounds(ds).forEach { assertContrast(it, surface) }
                    }
                }
            }
        }
        val ds = dsFor(false)
        val translucent = ds.card.copy(alpha = 0.42f)
        assertEquals(translucent.alpha, wallpaperTextSurfaceAlpha(translucent, ds, null), 0f)
    }

    @Test
    fun topBarTitleAndGlassIconRemainReadableOverScrolledContent() {
        listOf(false, true).forEach { dark ->
            var titleMinimum = 21f
            var iconMinimum = 21f
            seeds.forEach { seed ->
                dims.forEach { dim ->
                    val ds = wallpaperReadableDs(dsFor(dark, nexioColors(dark, seed)), dim)
                    val alpha = wallpaperTopBarSurfaceAlpha(ds)
                    val fill = CustomizeFill(ds.card).apply(NexioGlassStyle, dark)
                    assertTrue(alpha < 0.90f)
                    images.forEach { image ->
                        val header = ds.card.copy(alpha = alpha).compositeOver(image)
                        titleMinimum = minOf(titleMinimum, assertContrast(ds.text, header))
                        // 包含 shader 的最终 RGB 包络、材质淡入、透明倒角及纯色降级。
                        listOf(ds.text, ds.accent, ds.danger).forEach { requested ->
                            val tint = wallpaperTopBarIconColor(requested, ds)
                            val glass = fill.glassColor.copy(alpha = fill.unshade).compositeOver(image)
                            listOf(0f, 0.5f, 1f).forEach { opacity ->
                                val surface = glass.copy(alpha = opacity).compositeOver(header)
                                iconMinimum = minOf(iconMinimum, assertContrast(tint, surface, 3f))
                            }
                            iconMinimum = minOf(iconMinimum, assertContrast(tint, ds.card, 3f))
                        }
                    }
                }
            }
            println("W02 topBar dark=$dark titleMin=$titleMinimum iconMin=$iconMinimum")
        }
    }

    @Test
    fun explicitOptOutAndImpossibleCustomRolesKeepTheirFallbackContract() {
        val ds = dsFor(false)
        assertEquals(0.18f, appCardSurfaceAlpha(ds.card, ds, 0.18f, 0f,
            protectWallpaperText = false, canSampleGlass = true), 0f)
        val impossible = ds.copy(text = Color.Black, sub = Color.White)
        assertEquals(1f, readableWallpaperSurfaceAlpha(ds.card, impossible, 0.5f, 0f), 0f)
        assertEquals(1f, readableWallpaperSurfaceAlpha(ds.card, ds, 1f, 0f), 0f)
    }

    private fun foregrounds(ds: Ds) = listOf(ds.text, ds.sub, ds.accentText, ds.successText, ds.danger)

    private fun assertContrast(foreground: Color, background: Color, minRatio: Float = 4.5f): Float {
        val contrast = textContrast(foreground, background)
        assertTrue("foreground=$foreground background=$background contrast=$contrast", contrast >= minRatio)
        return contrast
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
