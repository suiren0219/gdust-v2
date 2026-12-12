package com.menglimi.gdust.v2.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.menglimi.gdust.v2.ui.schedule.CourseColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardAppearancePresetTest {
    private val dims = listOf(0f, 0.35f, 0.85f)
    private val wallpapers = mapOf("black" to Color.Black, "white" to Color.White)
    private val surfaceAlphas = listOf(
        CardAppearanceConfig.MIN_CARD_SURFACE_ALPHA,
        CardAppearanceConfig.DEFAULT_CARD_SURFACE_ALPHA,
        CardAppearanceConfig.MAX_CARD_SURFACE_ALPHA,
    )

    @Test
    fun presetsDefineSevenUniqueMetadataValues() {
        val styles = AppMaterialStyle.entries
        assertEquals(7, styles.size)
        assertEquals(
            setOf("SOFT", "LIQUID", "FROSTED", "TINTED_GLASS", "CRYSTAL_RIM", "PAPER_FLAT", "NONE"),
            styles.map { it.key }.toSet(),
        )
        val fields = mapOf(
            "key" to styles.map { it.key },
            "label" to styles.map { it.label },
            "shortLabel" to styles.map { it.shortLabel },
            "summary" to styles.map { it.summary },
        )
        fields.forEach { (field, values) ->
            assertTrue("$field must not be blank", values.all { it.isNotBlank() })
            assertEquals("$field must be unique", styles.size, values.distinct().size)
        }
    }

    @Test
    fun presetKeysParseWithoutCaseSensitivity() {
        AppMaterialStyle.entries.forEach { style ->
            keyVariants(style.key).forEach { key ->
                assertEquals("key=$key", style, AppMaterialStyle.fromKey(key))
            }
        }
    }

    @Test
    fun unknownPresetKeysFallBackToSoft() {
        listOf(null, "", " ", "\t", "invalid", "SOFT_GLASS", "PAPER").forEach { key ->
            assertEquals("key=$key", AppMaterialStyle.SOFT, AppMaterialStyle.fromKey(key))
        }
    }

    @Test
    fun legacyPresetKeysKeepTheirExistingMeanings() {
        val legacy = mapOf(
            "SOFT" to AppMaterialStyle.SOFT,
            "LIQUID" to AppMaterialStyle.LIQUID,
            "FROSTED" to AppMaterialStyle.FROSTED,
            "NONE" to AppMaterialStyle.NONE,
        )
        legacy.forEach { (key, style) ->
            assertEquals(key, style.key)
            keyVariants(key).forEach { storedKey ->
                assertEquals("legacy key=$storedKey", style, AppMaterialStyle.fromKey(storedKey))
            }
        }
    }

    @Test
    fun presetsExposeExpectedMaterialCapabilities() {
        val levels = mapOf(
            AppMaterialStyle.SOFT to NexioMaterialLevel.Soft,
            AppMaterialStyle.LIQUID to NexioMaterialLevel.Liquid,
            AppMaterialStyle.FROSTED to NexioMaterialLevel.Frosted,
            AppMaterialStyle.TINTED_GLASS to NexioMaterialLevel.Soft,
            AppMaterialStyle.CRYSTAL_RIM to NexioMaterialLevel.Liquid,
            AppMaterialStyle.PAPER_FLAT to NexioMaterialLevel.None,
            AppMaterialStyle.NONE to NexioMaterialLevel.None,
        )
        val shaderStyles = setOf(AppMaterialStyle.SOFT, AppMaterialStyle.LIQUID,
            AppMaterialStyle.TINTED_GLASS, AppMaterialStyle.CRYSTAL_RIM)
        val blurredStyles = shaderStyles + AppMaterialStyle.FROSTED
        AppMaterialStyle.entries.forEach { style ->
            assertEquals("$style level", levels.getValue(style), style.level)
            assertEquals("$style shader", style in shaderStyles, style.usesGlassShader)
            assertEquals("$style blur", style in blurredStyles, style.usesBackdropBlur)
            assertEquals("$style accent strip", style == AppMaterialStyle.PAPER_FLAT, style.usesAccentStrip)
            assertEquals("$style color tint", style == AppMaterialStyle.TINTED_GLASS, style.usesColorTint)
            assertEquals("$style crystal rim", style == AppMaterialStyle.CRYSTAL_RIM, style.usesCrystalRim)
        }
    }

    @Test
    fun applyingEachPresetSelectsItsMaterialLevel() {
        forEachPreset { style ->
            assertEquals("$style level", style.level, NexioMaterial.level)
            applyNexioMaterial(style.key)
            assertEquals("$style repeated application", style.level, NexioMaterial.level)
            assertEquals("$style effects", style.usesBackdropBlur, NexioMaterial.glassEffectsEnabled())
        }
    }

    @Test
    fun refractionLevelsHaveFiveStrictlyIncreasingScales() {
        val levels = CardRefractionLevel.entries
        assertEquals(listOf("OFF", "WEAK", "DEFAULT", "STRONG", "EXTREME"), levels.map { it.key })
        assertTrue(levels.all { it.label.isNotBlank() && it.scale.isFinite() })
        assertEquals(levels.size, levels.map { it.label }.distinct().size)
        assertEquals(0f, CardRefractionLevel.OFF.scale, 0f)
        assertEquals(1f, CardRefractionLevel.DEFAULT.scale, 0f)
        levels.zipWithNext().forEach { (lower, higher) ->
            assertTrue("$lower < $higher", lower.scale < higher.scale)
        }
    }

    @Test
    fun refractionKeysParseAndFallBackToDefault() {
        CardRefractionLevel.entries.forEach { level ->
            keyVariants(level.key).forEach { key ->
                assertEquals("key=$key", level, CardRefractionLevel.fromKey(key))
            }
        }
        listOf(null, "", " ", "invalid", "SOFT", "1").forEach { key ->
            assertEquals("key=$key", CardRefractionLevel.DEFAULT, CardRefractionLevel.fromKey(key))
        }
    }

    @Test
    fun textColorKeysParseAndFallBackToColorful() {
        val modes = CardTextColorMode.entries
        assertEquals(listOf("COLORFUL", "SOLID"), modes.map { it.key })
        assertTrue(modes.all { it.label.isNotBlank() })
        assertEquals(modes.size, modes.map { it.label }.distinct().size)
        modes.forEach { mode ->
            keyVariants(mode.key).forEach { key ->
                assertEquals("key=$key", mode, CardTextColorMode.fromKey(key))
            }
        }
        listOf(null, "", " ", "invalid", "SOFT", "MONO").forEach { key ->
            assertEquals("key=$key", CardTextColorMode.COLORFUL, CardTextColorMode.fromKey(key))
        }
    }

    @Test
    fun defaultAppearanceMatchesStoredPreferenceDefaults() {
        val config = CardAppearanceConfig()
        assertEquals(AppMaterialStyle.SOFT, config.style)
        assertEquals(CardRefractionLevel.DEFAULT, config.refraction)
        assertTrue(config.edgeRim)
        assertEquals(12f, config.cardBlurPx, 0f)
        assertEquals(CardAppearanceConfig.DEFAULT_CARD_BLUR_PX, config.cardBlurPx, 0f)
        assertEquals(0.34f, config.cardSurfaceAlpha, 0f)
        assertEquals(CardAppearanceConfig.DEFAULT_CARD_SURFACE_ALPHA, config.cardSurfaceAlpha, 0f)
        assertEquals(CardTextColorMode.COLORFUL, config.courseTextColor)
    }

    @Test
    fun appearanceBoundsContainValidDefaults() {
        val minBlur = CardAppearanceConfig.MIN_CARD_BLUR_PX
        val maxBlur = CardAppearanceConfig.MAX_CARD_BLUR_PX
        val minAlpha = CardAppearanceConfig.MIN_CARD_SURFACE_ALPHA
        val maxAlpha = CardAppearanceConfig.MAX_CARD_SURFACE_ALPHA
        assertTrue(listOf(minBlur, maxBlur, CardAppearanceConfig.DEFAULT_CARD_BLUR_PX,
            minAlpha, maxAlpha, CardAppearanceConfig.DEFAULT_CARD_SURFACE_ALPHA).all { it.isFinite() })
        assertTrue(minBlur >= 0f && minBlur < maxBlur)
        assertTrue(CardAppearanceConfig.DEFAULT_CARD_BLUR_PX in minBlur..maxBlur)
        assertTrue(minAlpha >= 0f && minAlpha < maxAlpha && maxAlpha <= 1f)
        assertTrue(CardAppearanceConfig.DEFAULT_CARD_SURFACE_ALPHA in minAlpha..maxAlpha)
    }

    @Test
    fun everyPresetKeepsAllTextReadableOverExtremeWallpapers() {
        assertEquals(4.6f, WallpaperTextContrast, 0f)
        forEachPreset { style ->
            listOf(false, true).forEach { dark ->
                val original = dsFor(dark, nexioColors(dark))
                dims.forEach { dim ->
                    val ds = wallpaperReadableDs(original, dim)
                    (surfaceAlphas + appCardMaterialAlpha(dark)).forEach { request ->
                        val alpha = appCardSurfaceAlpha(ds.card, ds, request, dim,
                            canSampleGlass = style.usesBackdropBlur)
                        val label = "$style dark=$dark dim=$dim request=$request alpha=$alpha"
                        assertTrue(label, alpha.isFinite() && alpha in request..1f)
                        wallpapers.forEach { (name, wallpaper) ->
                            val background = wallpaperScrimColor(dark, dim).compositeOver(wallpaper)
                            val surface = ds.card.copy(alpha = alpha).compositeOver(background)
                            foregrounds(ds).forEach { (role, foreground) ->
                                assertContrast("$label wallpaper=$name role=$role", foreground, surface,
                                    WallpaperTextContrast)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun cardsWithoutWallpaperAreAlwaysOpaque() {
        forEachPreset { style ->
            listOf(false, true).forEach { dark ->
                val ds = dsFor(dark, nexioColors(dark))
                (listOf(-1f, 0f, 1f, 2f) + surfaceAlphas).forEach { request ->
                    listOf(false, true).forEach { sampling ->
                        listOf(false, true).forEach { protection ->
                            assertEquals("$style dark=$dark request=$request sampling=$sampling protection=$protection",
                                1f, appCardSurfaceAlpha(ds.card, ds, request, null,
                                    protectWallpaperText = protection, canSampleGlass = sampling), 0f)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun flatPresetsAndUnavailableSamplingAreAlwaysOpaque() {
        forEachPreset { style ->
            val flat = style == AppMaterialStyle.PAPER_FLAT || style == AppMaterialStyle.NONE
            if (flat) {
                assertEquals(NexioMaterialLevel.None, NexioMaterial.level)
                assertEquals(false, style.usesBackdropBlur)
                assertEquals(0f, NexioMaterial.glassBlurDp(), 0f)
                assertEquals(0f, NexioMaterial.glassPanelBlurDp(), 0f)
                assertEquals(0f, NexioMaterial.glassDialogBlurDp(), 0f)
            }
            listOf(false, true).forEach { dark ->
                dims.forEach { dim ->
                    val ds = wallpaperReadableDs(dsFor(dark, nexioColors(dark)), dim)
                    (listOf(-1f, 0f, 1f, 2f) + surfaceAlphas).forEach { request ->
                        listOf(false, true).forEach { protection ->
                            assertEquals("$style unavailable sampling dark=$dark dim=$dim request=$request protection=$protection",
                                1f, appCardSurfaceAlpha(ds.card, ds, request, dim,
                                    protectWallpaperText = protection, canSampleGlass = false), 0f)
                            if (flat) {
                                assertEquals("$style flat dark=$dark dim=$dim request=$request protection=$protection",
                                    1f, appCardSurfaceAlpha(ds.card, ds, request, dim,
                                        protectWallpaperText = protection, canSampleGlass = style.usesBackdropBlur), 0f)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun chineseCourseNamesStayReadableInEverySurfaceState() {
        val names = listOf("高等数学", "大学英语", "大学物理", "线性代数", "概率论与数理统计", "离散数学",
            "程序设计基础", "数据结构", "计算机网络", "操作系统", "数据库原理", "体育")
        listOf(false, true).forEach { dark ->
            val ds = dsFor(dark, nexioColors(dark))
            names.forEach { name ->
                listOf(false, true).forEach { onWallpaper ->
                    listOf(false, true).forEach { past ->
                        val surface = CourseColors.surface(name, dark, ds.card, onWallpaper, past)
                        assertTrue("$name surface alpha", surface.background.alpha in 0f..1f)
                        if (!onWallpaper) assertEquals(1f, surface.background.alpha, 0f)
                        wallpapers.forEach { (wallpaperName, wallpaper) ->
                            assertContrast("$name dark=$dark onWallpaper=$onWallpaper past=$past wallpaper=$wallpaperName",
                                surface.text, surface.background.compositeOver(wallpaper), 4.5f)
                        }
                    }
                }
            }
        }
    }

    private fun keyVariants(key: String): List<String> = listOf(
        key,
        key.map { it.lowercaseChar() }.joinToString(""),
        key.mapIndexed { index, char ->
            if (index % 2 == 0) char.lowercaseChar() else char.uppercaseChar()
        }.joinToString(""),
    )

    private fun foregrounds(ds: Ds) = mapOf(
        "text" to ds.text, "sub" to ds.sub, "accentText" to ds.accentText,
        "successText" to ds.successText, "danger" to ds.danger,
    )

    // 独立计算最终合成面的对比度，不调用待测的文字校准／对比度函数。
    private fun assertContrast(label: String, foreground: Color, background: Color, minimum: Float) {
        val textLuminance = foreground.compositeOver(background).luminance()
        val backgroundLuminance = background.luminance()
        val ratio = (maxOf(textLuminance, backgroundLuminance) + 0.05f) /
            (minOf(textLuminance, backgroundLuminance) + 0.05f)
        assertTrue("$label ratio=$ratio required=$minimum text=$foreground surface=$background", ratio >= minimum)
    }

    private fun forEachPreset(check: (AppMaterialStyle) -> Unit) {
        val previous = NexioMaterial.level
        try {
            AppMaterialStyle.entries.forEach { style ->
                applyNexioMaterial(style.key)
                check(style)
            }
        } finally {
            NexioMaterial.level = previous
        }
    }
}
