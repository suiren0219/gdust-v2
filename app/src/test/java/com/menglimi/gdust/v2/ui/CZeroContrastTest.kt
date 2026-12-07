package com.menglimi.gdust.v2.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CZeroContrastTest {
    private fun contrast(foreground: Color, background: Color): Float {
        val a = foreground.compositeOver(background).luminance()
        val b = background.luminance()
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }

    @Test
    fun bodyAndLabelsRemainReadableAcrossAllCardStates() {
        listOf(false, true).forEach { dark ->
            val ds = dsFor(dark)
            val surfaces = listOf(ds.bg, ds.card, ds.successTint, ds.accentSoft.compositeOver(ds.card), ds.breakBar, ds.inset)
            surfaces.forEach { surface ->
                assertTrue("primary dark=$dark surface=$surface", contrast(ds.text, surface) >= 7f)
                assertTrue("secondary dark=$dark surface=$surface", contrast(ds.sub, surface) >= 4.5f)
            }
        }
    }

    @Test
    fun semanticTextRemainsReadableOnEveryThemeSurface() {
        val seeds = listOf(null, Color(0xFFFFD600), Color(0xFF00E5FF), Color(0xFFFF4081),
            Color(0xFF1A237E), Color(0xFF6750A4), Color.Black, Color.White)
        listOf(false, true).forEach { dark ->
            seeds.forEach { seed ->
                val ds = dsFor(dark, nexioColors(dark, seed))
                val surfaces = listOf(ds.bg, ds.card, ds.inset, ds.breakBar, ds.accentSoft, ds.successTint)
                listOf(ds.accentText, ds.successText, ds.danger).forEach { foreground ->
                    surfaces.forEach { surface ->
                        assertTrue("dark=$dark seed=$seed text=$foreground surface=$surface",
                            contrast(foreground, surface) >= 4.5f)
                    }
                }
                assertEquals(nexioColors(dark, seed).primary, ds.accent)
                assertEquals(Color(0xFF36D267), ds.success)
                assertTrue(contrast(Color.White, ds.primaryAction) >= 4.5f)
            }
        }
    }

    @Test
    fun readableSemanticColorsArePreservedAndCopyRechecksSurfaces() {
        val original = dsFor(false).copy(accent = Color(0xFF003366))
        assertEquals(original.accent, original.accentText)
        val dark = dsFor(true)
        val copied = original.copy(bg = dark.bg, card = dark.card, inset = dark.inset,
            breakBar = dark.breakBar, accentSoft = dark.accentSoft, isDark = true)
        assertTrue(copied.accentText != original.accentText)
        assertTrue(contrast(copied.accentText, copied.card) >= 4.5f)
        assertEquals(Color.Black, readableSemanticText(Color.Black, listOf(Color.White)))
    }

    @Test
    fun impossibleSemanticSurfaceSetReturnsDeterministicBestEffort() {
        val foreground = Color.Red
        val surfaces = listOf(Color.Black, Color(0xFF777777), Color.White)
        val result = readableSemanticText(foreground, surfaces)
        assertEquals(result, readableSemanticText(foreground, surfaces))
        assertTrue(surfaces.minOf { contrast(result, it) } >= surfaces.minOf { contrast(foreground, it) })
    }

    @Test
    fun themeModesResolveSystemLightAndDarkIndependently() {
        assertEquals(true, resolveDarkTheme(AppThemeMode.SYSTEM, true))
        assertEquals(false, resolveDarkTheme(AppThemeMode.SYSTEM, false))
        assertEquals(false, resolveDarkTheme(AppThemeMode.LIGHT, true))
        assertEquals(false, resolveDarkTheme(AppThemeMode.LIGHT, false))
        assertEquals(true, resolveDarkTheme(AppThemeMode.DARK, true))
        assertEquals(true, resolveDarkTheme(AppThemeMode.DARK, false))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromKey("invalid"))
    }

    @Test
    fun monetSchemeChangesNexioAndAppColorsAndStaysReadable() {
        listOf(false, true).forEach { dark ->
            val default = nexioColors(dark)
            val monet = nexioColors(dark, Color(0xFF6750A4))
            assertTrue("primary dark=$dark", default.primary != monet.primary)
            assertTrue("surface dark=$dark", default.surface != monet.surface)
            assertTrue("container dark=$dark", default.surfaceContainer != monet.surfaceContainer)
            assertEquals(monet.primary, dsFor(dark, monet).accent)
            assertEquals(monet.surfaceContainer, dsFor(dark, monet).card)
            assertTrue(
                "white primary action dark=$dark",
                contrast(Color.White, readablePrimaryAction(monet.primary)) >= 4.5f,
            )
        }
    }

    @Test
    fun dangerTextAndButtonsStayReadableAcrossDefaultAndMonetThemes() {
        val seeds = listOf(null, Color(0xFF6750A4), Color.Red, Color.Green, Color.Blue, Color.Black, Color.White)
        listOf(false, true).forEach { dark ->
            val default = nexioColors(dark)
            seeds.forEach { seed ->
                val colors = nexioColors(dark, seed)
                val ds = dsFor(dark, colors)
                assertTrue("danger text dark=$dark seed=$seed", contrast(ds.danger, ds.card) >= 4.5f)
                assertTrue("danger button dark=$dark seed=$seed", contrast(Color.White, ds.dangerAction) >= 4.5f)
                assertEquals("semantic error dark=$dark seed=$seed", default.error, colors.error)
            }
        }
    }

    @Test
    fun alreadyReadableDangerTextKeepsTheThemeSemanticColor() {
        listOf(false, true).forEach { dark ->
            val error = if (dark) Color(0xFFFFB4AB) else Color(0xFF8C1D18)
            val colors = nexioColors(dark).copy(error = error)
            assertEquals(error, dsFor(dark, colors).danger)
        }
    }

    @Test
    fun surfacesStayOpaqueOverArbitraryWallpaper() {
        listOf(false, true).forEach { dark ->
            val ds = dsFor(dark)
            listOf(ds.bg, ds.card, ds.successTint, ds.breakBar, ds.inset).forEach { surface ->
                assertEquals(1f, surface.alpha, 0.001f)
                assertEquals(surface.compositeOver(Color.Black), surface.compositeOver(Color.White))
            }
        }
    }

    @Test
    fun primaryAndDangerButtonLabelsMeetNormalTextContrast() {
        listOf(false, true).forEach { dark ->
            val ds = dsFor(dark)
            assertTrue("primary button dark=$dark", contrast(Color.White, ds.primaryAction) >= 4.5f)
            assertTrue("danger button dark=$dark", contrast(Color.White, ds.dangerAction) >= 4.5f)
        }
    }
}
