package com.menglimi.gdust.v2.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.theme.NexioColorScheme
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioLightColorScheme
import com.haooz.nexioui.theme.NexioTextStyles
import com.materialkolor.hct.Hct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CZeroContrastTest {
    private data class ThemeCase(val dark: Boolean, val seed: Color?, val colors: NexioColorScheme) {
        val ds = dsFor(dark, colors)
        val surfaces = mapOf("bg" to ds.bg, "card" to ds.card, "inset" to ds.inset,
            "breakBar" to ds.breakBar, "accentSoft" to ds.accentSoft, "successTint" to ds.successTint)
        val description = "dark=$dark seed=$seed"
    }

    private val themes by lazy {
        val seeds = listOf(null, Color(0xFFFFD600), Color(0xFF00E5FF), Color(0xFFFF4081),
            Color(0xFF1A237E), Color(0xFF6750A4), Color.Red, Color.Green, Color.Blue,
            Color.Gray, Color.Black, Color.White) + (0 until 360 step 30).map {
            Color(Hct.from(it.toDouble(), 60.0, 60.0).toInt())
        }
        listOf(false, true).flatMap { dark ->
            seeds.map { seed -> ThemeCase(dark, seed, nexioColors(dark, seed)) }
        }
    }

    // 独立计算对比度，避免测试与待测校准逻辑共享同一断言实现。
    private fun contrast(foreground: Color, background: Color): Float {
        val a = foreground.compositeOver(background).luminance()
        val b = background.luminance()
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }

    private fun assertContrast(label: String, foreground: Color, background: Color, minimum: Float = 4.5f) {
        val ratio = contrast(foreground, background)
        assertTrue("$label ratio=$ratio required=$minimum text=$foreground surface=$background", ratio >= minimum)
    }

    @Test
    fun bodyNumbersAndLabelsRemainReadableAcrossAllCardStates() {
        themes.forEach { theme ->
            theme.surfaces.forEach { (name, surface) ->
                assertContrast("body/numbers ${theme.description} $name", theme.ds.text, surface, 7f)
                assertContrast("summary/footnote ${theme.description} $name", theme.ds.sub, surface)
            }
        }
    }

    @Test
    fun semanticTextRemainsReadableOnEveryThemeSurface() {
        themes.forEach { theme ->
            val ds = theme.ds
            mapOf("accent" to ds.accentText, "success" to ds.successText, "danger" to ds.danger).forEach { (role, text) ->
                theme.surfaces.forEach { (name, surface) ->
                    assertContrast("$role ${theme.description} $name", text, surface)
                }
            }
            assertEquals(theme.colors.primary, ds.accent)
            assertEquals(ds.accent, ds.brandBlue)
            assertEquals(Color(0xFF36D267), ds.success)
        }
    }

    @Test
    fun nexioAndDsShareReadableForegroundsAndSurfaceRoles() {
        themes.forEach { theme ->
            val colors = theme.colors
            val ds = theme.ds
            assertEquals(colors.background, ds.bg)
            assertEquals(colors.surfaceContainer, ds.card)
            assertEquals(colors.surfaceContainerHigh, ds.inset)
            assertEquals(colors.surfaceContainerHighest, ds.breakBar)
            assertEquals(colors.primaryContainer, ds.accentSoft)
            assertEquals(colors.onSurfaceContainer, ds.text)
            assertEquals(colors.onSurfaceVariantSummary, ds.sub)
            assertEquals(colors.error, ds.danger)
            val surfaces = theme.surfaces + mapOf("surface" to colors.surface, "surfaceVariant" to colors.surfaceVariant)
            val foregrounds = mapOf(
                "onBackground" to colors.onBackground, "onSurface" to colors.onSurface,
                "onSurfaceContainer" to colors.onSurfaceContainer, "onSurfaceContainerHighest" to colors.onSurfaceContainerHighest,
                "summary" to colors.onSurfaceVariantSummary, "onSurfaceVariant" to colors.onSurfaceVariant,
                "onSurfaceContainerHigh" to colors.onSurfaceContainerHigh, "secondary" to colors.onSurfaceSecondary,
                "accent" to colors.onPrimaryContainer, "error" to colors.error,
            )
            foregrounds.forEach { (role, text) ->
                surfaces.forEach { (name, surface) ->
                    assertContrast("Nexio $role ${theme.description} $name", text, surface)
                }
            }
            listOf(colors.primary to colors.onPrimary, colors.secondary to colors.onSecondary,
                colors.secondaryVariant to colors.onSecondaryVariant, colors.secondaryContainer to colors.onSecondaryContainer,
                colors.tertiaryContainer to colors.onTertiaryContainer).forEach { (surface, text) ->
                assertContrast("Nexio container ${theme.description}", text, surface)
            }
        }
    }

    @Test
    fun materialCompatibilityBridgeKeepsContainerLabelsReadable() {
        themes.forEach { theme ->
            val colors = materialColors(theme.ds, theme.colors)
            listOf(colors.primary to colors.onPrimary, colors.primaryContainer to colors.onPrimaryContainer,
                colors.secondary to colors.onSecondary, colors.secondaryContainer to colors.onSecondaryContainer,
                colors.tertiary to colors.onTertiary, colors.tertiaryContainer to colors.onTertiaryContainer,
                colors.error to colors.onError, colors.errorContainer to colors.onErrorContainer,
                colors.inverseSurface to colors.inverseOnSurface, colors.inverseSurface to colors.inversePrimary).forEach { (surface, text) ->
                assertContrast("M3 container ${theme.description}", text, surface)
            }
            listOf(colors.background, colors.surface, colors.surfaceVariant, colors.surfaceBright, colors.surfaceDim,
                colors.surfaceContainerLowest, colors.surfaceContainerLow, colors.surfaceContainer,
                colors.surfaceContainerHigh, colors.surfaceContainerHighest).forEach { surface ->
                assertContrast("M3 body ${theme.description}", colors.onSurface, surface, 7f)
                assertContrast("M3 summary ${theme.description}", colors.onSurfaceVariant, surface)
            }
        }
    }

    @Test
    fun materialTypographyUsesCurrentNexioStylesWithoutExtraSizesOrColors() {
        val defaults = NexioTextStyles()
        val custom = defaults.copy(
            title1 = defaults.title1.copy(fontSize = 30.sp, fontFamily = FontFamily.Monospace),
            headline1 = defaults.headline1.copy(fontSize = 18.sp, lineHeight = 25.sp),
            body1 = defaults.body1.copy(fontSize = 15.sp),
        )
        listOf(defaults, custom).forEach { styles ->
            val typography = materialTypography(styles)
            val expected = listOf(styles.title1, styles.title2, styles.title3,
                styles.title1, styles.title2, styles.title3, styles.title4, styles.headline1, styles.headline2,
                styles.body1, styles.body2, styles.footnote1, styles.button, styles.subtitle, styles.footnote2)
            val actual = listOf(typography.displayLarge, typography.displayMedium, typography.displaySmall,
                typography.headlineLarge, typography.headlineMedium, typography.headlineSmall,
                typography.titleLarge, typography.titleMedium, typography.titleSmall,
                typography.bodyLarge, typography.bodyMedium, typography.bodySmall,
                typography.labelLarge, typography.labelMedium, typography.labelSmall)
            assertEquals(expected, actual)
            actual.forEach { assertEquals(Color.Unspecified, it.color) }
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
        listOf(copied.bg, copied.card, copied.inset, copied.breakBar, copied.accentSoft, copied.successTint).forEach { surface ->
            assertContrast("copied accent", copied.accentText, surface)
            assertContrast("copied success", copied.successText, surface)
        }
        assertEquals(Color.Black, readableSemanticText(Color.Black, listOf(Color.White)))
    }

    @Test
    fun translucentAndCustomForegroundsAreCorrectedWithoutChangingSurfaces() {
        listOf(false, true).forEach { dark ->
            val original = nexioColors(dark)
            val unreadable = (if (dark) Color.White else Color.Black).copy(alpha = 0.05f)
            val custom = original.copy(onSurfaceContainer = unreadable, onSurfaceVariantSummary = unreadable, error = unreadable)
            val ds = dsFor(dark, custom)
            assertEquals(original.background, ds.bg)
            assertEquals(original.surfaceContainer, ds.card)
            assertEquals(original.surfaceContainerHigh, ds.inset)
            assertEquals(original.surfaceContainerHighest, ds.breakBar)
            listOf(ds.bg, ds.card, ds.inset, ds.breakBar, ds.accentSoft, ds.successTint).forEach { surface ->
                assertContrast("custom body dark=$dark", ds.text, surface, 7f)
                assertContrast("custom summary dark=$dark", ds.sub, surface)
                assertContrast("custom danger dark=$dark", ds.danger, surface)
            }
        }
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
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromKey("dark"))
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
        }
    }

    @Test
    fun dangerRetainsRedSemanticsAcrossDefaultAndMonetThemes() {
        themes.forEach { theme ->
            val original = if (theme.dark) NexioDarkColorScheme.error else NexioLightColorScheme.error
            val originalHue = Hct.fromInt(original.toArgb()).hue
            val actualHue = Hct.fromInt(theme.colors.error.toArgb()).hue
            val difference = kotlin.math.abs(originalHue - actualHue)
            assertTrue("error hue ${theme.description}", minOf(difference, 360.0 - difference) <= 6.0)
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
    fun surfacesStayOpaqueAndOrderedOverArbitraryWallpaper() {
        themes.forEach { theme ->
            theme.surfaces.forEach { (name, surface) ->
                assertEquals("${theme.description} $name", 1f, surface.alpha, 0.001f)
                assertEquals(surface.compositeOver(Color.Black), surface.compositeOver(Color.White))
            }
            if (theme.dark) {
                assertTrue(theme.ds.bg.luminance() < theme.ds.card.luminance())
                assertTrue(theme.ds.card.luminance() < theme.ds.inset.luminance())
                assertTrue(theme.ds.inset.luminance() < theme.ds.breakBar.luminance())
            }
        }
    }

    @Test
    fun primaryAndDangerButtonLabelsMeetNormalTextContrast() {
        themes.forEach { theme ->
            assertContrast("primary button ${theme.description}", Color.White, theme.ds.primaryAction)
            assertContrast("danger button ${theme.description}", Color.White, theme.ds.dangerAction)
        }
        listOf(Color.White, Color.Black, Color.Yellow, Color.Cyan, Color.Red.copy(alpha = 0.1f)).forEach { accent ->
            val action = readablePrimaryAction(accent)
            assertEquals(1f, action.alpha, 0f)
            assertContrast("custom action", Color.White, action)
        }
    }

    @Test
    fun materialKeysKeepTheirExistingLevelsAndNoneFallback() {
        val previous = NexioMaterial.level
        try {
            val expected = mapOf("SOFT" to NexioMaterialLevel.Soft, "LIQUID" to NexioMaterialLevel.Liquid,
                "FROSTED" to NexioMaterialLevel.Frosted, "NONE" to NexioMaterialLevel.None)
            expected.forEach { (key, level) ->
                assertEquals(level, AppMaterialStyle.fromKey(key.lowercase()).level)
                applyNexioMaterial(key)
                applyNexioMaterial(key)
                assertEquals(level, NexioMaterial.level)
                assertEquals(level != NexioMaterialLevel.None, NexioMaterial.glassEffectsEnabled())
            }
            listOf(null, "invalid").forEach { key ->
                applyNexioMaterial(key)
                assertEquals(NexioMaterialLevel.Soft, NexioMaterial.level)
            }
        } finally {
            NexioMaterial.level = previous
        }
    }

    @Test
    fun lightMonetKeepsCardsBrighterThanCanvasAcrossAllSeeds() {
        themes.filter { !it.dark && it.seed != null }.forEach { theme ->
            assertTrue(
                "light card must float brighter than background (${theme.description}): " +
                    "card=${theme.ds.card.luminance()} bg=${theme.ds.bg.luminance()}",
                theme.ds.card.luminance() > theme.ds.bg.luminance(),
            )
            assertTrue(
                "light card must be brighter than inset (${theme.description}): " +
                    "card=${theme.ds.card.luminance()} inset=${theme.ds.inset.luminance()}",
                theme.ds.card.luminance() > theme.ds.inset.luminance(),
            )
        }
    }

    @Test
    fun wallpaperSeedExtractorPicksVibrantHueAndIgnoresGrayscale() {
        val grayscale = intArrayOf(0xFF000000.toInt(), 0xFF444444.toInt(), 0xFFAAAAAA.toInt(), 0xFFFFFFFF.toInt())
        assertEquals(null, extractWallpaperSeedArgb(grayscale))

        val aurora = intArrayOf(
            0xFF3482FF.toInt(), 0xFF4DA3FF.toInt(), 0xFF5A9BFF.toInt(),
            0xFF101014.toInt(), 0xFF8C80DA.toInt(),
        )
        val extracted = extractWallpaperSeedArgb(aurora)
        assertTrue("expected non-null vibrant seed", extracted != null)
        val hue = Hct.fromInt(extracted!!).hue
        assertTrue("expected blue/indigo hue in 210..300, was $hue", hue in 210.0..300.0)
    }
}
