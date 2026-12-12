// Regression tests for the Nexio-derived course palette and contrast fallback.
package com.menglimi.gdust.v2.ui.schedule

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseColorsTest {
    private fun contrast(text: Color, background: Color): Float {
        val a = text.compositeOver(background).luminance()
        val b = background.luminance()
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }

    @Test
    fun courseSurfacesKeepAllPaletteTextReadableAcrossThemesAndWallpapers() {
        val wallpapers = listOf(Color.Black, Color.White, Color.Gray, Color.Red, Color.Green, Color.Blue)
        val themes = listOf(false to Color(0xFFF7F7F7), true to Color(0xFF242424))
        themes.forEach { (dark, base) ->
            for (name in ('A'..'K').map { it.toString() }) {
                for (onWallpaper in listOf(false, true)) {
                    for (past in listOf(false, true)) {
                        val surface = CourseColors.surface(name, dark, base, onWallpaper, past)
                        wallpapers.forEach { wallpaper ->
                            val background = surface.background.compositeOver(wallpaper)
                            assertTrue("$name dark=$dark wallpaper=$onWallpaper past=$past background=$wallpaper",
                                contrast(surface.text, background) >= 4.5f)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun wallpaperSurfacesRemainTranslucentAndPlainSurfacesKeepTheOriginalTint() {
        for ((dark, base) in listOf(false to Color(0xFFF7F7F7), true to Color(0xFF242424))) {
            for (name in ('A'..'K').map { it.toString() }) {
                val plain = CourseColors.surface(name, dark, base, onWallpaper = false)
                val wallpaper = CourseColors.surface(name, dark, base, onWallpaper = true)
                assertEquals(CourseColors.bg(name, dark).compositeOver(base), plain.background)
                assertEquals(1f, plain.background.alpha, 0.001f)
                assertTrue(wallpaper.background.alpha in 0.78f..0.99f)
                assertEquals(1f, wallpaper.text.alpha, 0.001f)
            }
        }
    }

    @Test
    fun pastCoursesUseTheSameNeutralSurfaceRegardlessOfName() {
        for ((dark, base) in listOf(false to Color(0xFFF7F7F7), true to Color(0xFF242424))) {
            for (wallpaper in listOf(false, true)) {
                val surfaces = ('A'..'K').map { CourseColors.surface(it.toString(), dark, base, wallpaper, isPast = true) }
                assertEquals(1, surfaces.distinct().size)
            }
        }
    }

    @Test
    fun customSurfaceColorsStillHaveAReadableForeground() {
        for (dark in listOf(false, true)) {
            for (base in listOf(Color.White, Color.Black, Color.Gray, Color(0xFF767676), Color.Cyan, Color.Magenta)) {
                val surface = CourseColors.surface("离散数学", dark, base, onWallpaper = true)
                listOf(Color.Black, Color.White, Color.Gray).forEach { wallpaper ->
                    assertTrue("dark=$dark base=$base wallpaper=$wallpaper",
                        contrast(surface.text, surface.background.compositeOver(wallpaper)) >= 4.5f)
                }
            }
        }
    }

    @Test
    fun materialAndContrastLayersPreserveReadabilityAtEveryOpacity() {
        for ((dark, base) in listOf(false to Color(0xFFF7F7F7), true to Color(0xFF242424))) {
            for (name in ('A'..'K').map { it.toString() }) {
                for (past in listOf(false, true)) {
                    val surface = CourseColors.surface(name, dark, base, onWallpaper = true, isPast = past)
                    for (materialAlpha in listOf(0f, 0.24f, 0.5f, 0.68f, 0.9f, 1f)) {
                        val overlay = surface.overlayAlpha(materialAlpha)
                        val combined = materialAlpha + overlay * (1f - materialAlpha)
                        assertTrue(combined + 0.001f >= surface.background.alpha)
                        for (wallpaper in listOf(Color.Black, Color.White, Color.Gray, Color.Red, Color.Blue)) {
                            val material = surface.background.copy(alpha = materialAlpha).compositeOver(wallpaper)
                            val rendered = surface.background.copy(alpha = overlay).compositeOver(material)
                            assertTrue("$name dark=$dark past=$past material=$materialAlpha wallpaper=$wallpaper",
                                contrast(surface.text, rendered) >= 4.5f)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun paletteAndSourceAlphaAreStableAcrossRecompositionInputs() {
        assertEquals(CourseColors.tint("离散数学"), CourseColors.tint("离散数学"))
        assertEquals(0.12f, CourseColors.bg("离散数学", false).alpha, 0.003f)
        assertEquals(CourseColors.bg("离散数学", false), CourseColors.bg("离散数学", true))
        assertEquals(11, ('A'..'K').map { CourseColors.tint(it.toString()) }.distinct().size)
    }
}
