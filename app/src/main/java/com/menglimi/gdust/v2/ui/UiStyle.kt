package com.menglimi.gdust.v2.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel

/**
 * 应用级卡片外观与 NexioUI 材质方案，与 Store.uiStyle 持久化键一一对应。
 * 保留既有 SOFT / LIQUID / FROSTED / NONE 键兼容旧配置，新增三套高辨识度方案。
 */
enum class AppMaterialStyle(
    val key: String,
    val label: String,
    val shortLabel: String,
    val summary: String,
    val level: NexioMaterialLevel,
) {
    SOFT("SOFT", "柔光玻璃", "柔光", "Nexio 柔光折射、倒角方向边光与连续曲率", NexioMaterialLevel.Soft),
    LIQUID("LIQUID", "液态玻璃", "液态", "清透液态位移折射与锐利动态高光", NexioMaterialLevel.Liquid),
    FROSTED("FROSTED", "清透磨砂", "磨砂", "高频冰霜雾面磨砂，克制柔和无折射", NexioMaterialLevel.Frosted),
    TINTED_GLASS("TINTED_GLASS", "水彩彩玻", "彩玻", "莫奈/课程主题色轻盈晕染进柔光玻璃", NexioMaterialLevel.Soft),
    CRYSTAL_RIM("CRYSTAL_RIM", "极光棱边", "极光", "高通透薄底衬与厚切双层方向高光棱边", NexioMaterialLevel.Liquid),
    PAPER_FLAT("PAPER_FLAT", "暖纸轻卡", "暖纸", "温润低眩光实底与左侧强调色条，无惧复杂壁纸", NexioMaterialLevel.None),
    NONE("NONE", "纯色无材质", "纯色", "关闭玻璃采样与模糊，极致轻快省电", NexioMaterialLevel.None),
    ;

    val usesGlassShader: Boolean
        get() = this == SOFT || this == LIQUID || this == TINTED_GLASS || this == CRYSTAL_RIM

    val usesBackdropBlur: Boolean
        get() = level != NexioMaterialLevel.None

    val usesAccentStrip: Boolean
        get() = this == PAPER_FLAT

    val usesColorTint: Boolean
        get() = this == TINTED_GLASS

    val usesCrystalRim: Boolean
        get() = this == CRYSTAL_RIM

    companion object {
        fun fromKey(key: String?): AppMaterialStyle =
            entries.first { it.key == com.menglimi.gdust.v2.data.AppearanceStorageContract.materialStyle(key) }
    }
}

/** 卡片玻璃折射强度档位（借鉴 NexioSchedule AppearanceConfig.CardRefractionLevel）。 */
enum class CardRefractionLevel(
    val key: String,
    val label: String,
    val scale: Float,
) {
    OFF("OFF", "关闭", 0f),
    WEAK("WEAK", "较弱", 0.75f),
    DEFAULT("DEFAULT", "默认", 1f),
    STRONG("STRONG", "较强", 1.25f),
    EXTREME("EXTREME", "最强", 1.5f),
    ;

    companion object {
        fun fromKey(key: String?): CardRefractionLevel =
            entries.first { it.key == com.menglimi.gdust.v2.data.AppearanceStorageContract.cardRefraction(key) }
    }
}

/** 课表卡片文字配色风格（借鉴 NexioSchedule CardTextColor）。 */
enum class CardTextColorMode(
    val key: String,
    val label: String,
) {
    COLORFUL("COLORFUL", "彩色"),
    SOLID("SOLID", "纯色"),
    ;

    companion object {
        fun fromKey(key: String?): CardTextColorMode =
            entries.first { it.key == com.menglimi.gdust.v2.data.AppearanceStorageContract.cardTextColor(key) }
    }
}

/** 卡片外观光学与配色配置（不可变值对象，供全站卡片、课表与设置预览共用）。 */
@Immutable
data class CardAppearanceConfig(
    val style: AppMaterialStyle = AppMaterialStyle.SOFT,
    val refraction: CardRefractionLevel = CardRefractionLevel.DEFAULT,
    val edgeRim: Boolean = true,
    val cardBlurPx: Float = DEFAULT_CARD_BLUR_PX,
    val cardSurfaceAlpha: Float = DEFAULT_CARD_SURFACE_ALPHA,
    val courseTextColor: CardTextColorMode = CardTextColorMode.COLORFUL,
) {
    /** 仅判断 4 项光学参数是否处于当前预设的推荐档，跨预设共享的课表文字配色不计入偏离。 */
    fun isPresetDefault(): Boolean {
        val base = presetDefaults(style)
        return refraction == base.refraction &&
            edgeRim == base.edgeRim &&
            kotlin.math.abs(cardBlurPx - base.cardBlurPx) < 0.01f &&
            kotlin.math.abs(cardSurfaceAlpha - base.cardSurfaceAlpha) < 0.005f
    }

    /** 切换外观方案时自动套用目标预设的推荐光学配置，并保留用户的课表文字配色选择。 */
    fun switchingStyle(target: AppMaterialStyle): CardAppearanceConfig =
        presetDefaults(target).copy(courseTextColor = courseTextColor)

    companion object {
        const val MIN_CARD_BLUR_PX = 0f
        const val MAX_CARD_BLUR_PX = 24f
        const val DEFAULT_CARD_BLUR_PX = 12f
        const val MIN_CARD_SURFACE_ALPHA = 0.12f
        const val MAX_CARD_SURFACE_ALPHA = 0.92f
        const val DEFAULT_CARD_SURFACE_ALPHA = 0.34f

        /** 7 套外观各自独立的推荐光学档案，切预设不串味；SOFT 与默认构造值完全一致。 */
        fun presetDefaults(style: AppMaterialStyle): CardAppearanceConfig = when (style) {
            AppMaterialStyle.SOFT -> CardAppearanceConfig(
                style = AppMaterialStyle.SOFT,
                refraction = CardRefractionLevel.DEFAULT,
                edgeRim = true,
                cardBlurPx = DEFAULT_CARD_BLUR_PX,
                cardSurfaceAlpha = DEFAULT_CARD_SURFACE_ALPHA,
            )
            AppMaterialStyle.LIQUID -> CardAppearanceConfig(
                style = AppMaterialStyle.LIQUID,
                refraction = CardRefractionLevel.STRONG,
                edgeRim = true,
                cardBlurPx = 10f,
                cardSurfaceAlpha = 0.28f,
            )
            AppMaterialStyle.FROSTED -> CardAppearanceConfig(
                style = AppMaterialStyle.FROSTED,
                refraction = CardRefractionLevel.OFF,
                edgeRim = false,
                cardBlurPx = 18f,
                cardSurfaceAlpha = 0.44f,
            )
            AppMaterialStyle.TINTED_GLASS -> CardAppearanceConfig(
                style = AppMaterialStyle.TINTED_GLASS,
                refraction = CardRefractionLevel.DEFAULT,
                edgeRim = true,
                cardBlurPx = 14f,
                cardSurfaceAlpha = 0.36f,
            )
            AppMaterialStyle.CRYSTAL_RIM -> CardAppearanceConfig(
                style = AppMaterialStyle.CRYSTAL_RIM,
                refraction = CardRefractionLevel.STRONG,
                edgeRim = true,
                cardBlurPx = 8f,
                cardSurfaceAlpha = 0.24f,
            )
            AppMaterialStyle.PAPER_FLAT -> CardAppearanceConfig(
                style = AppMaterialStyle.PAPER_FLAT,
                refraction = CardRefractionLevel.OFF,
                edgeRim = false,
                cardBlurPx = 0f,
                cardSurfaceAlpha = MAX_CARD_SURFACE_ALPHA,
            )
            AppMaterialStyle.NONE -> CardAppearanceConfig(
                style = AppMaterialStyle.NONE,
                refraction = CardRefractionLevel.OFF,
                edgeRim = false,
                cardBlurPx = 0f,
                cardSurfaceAlpha = MAX_CARD_SURFACE_ALPHA,
            )
        }
    }
}

/** 实装卡片与工坊预览共用的模糊半径计算源，消除各预设模糊分叉与磨砂低段死区。 */
internal fun effectiveCardBlurSigma(config: CardAppearanceConfig): Float {
    if (!config.style.usesBackdropBlur) return 0f
    val raw = config.cardBlurPx.coerceIn(
        CardAppearanceConfig.MIN_CARD_BLUR_PX,
        CardAppearanceConfig.MAX_CARD_BLUR_PX,
    )
    return when (config.style) {
        AppMaterialStyle.CRYSTAL_RIM -> raw * 0.55f
        AppMaterialStyle.LIQUID -> raw * 0.65f
        AppMaterialStyle.FROSTED -> raw * 1.25f
        else -> raw
    }.coerceIn(0f, 30f)
}

val LocalCardAppearance = staticCompositionLocalOf { CardAppearanceConfig() }

fun applyNexioMaterial(uiStyleKey: String?) {
    val level = AppMaterialStyle.fromKey(uiStyleKey).level
    if (NexioMaterial.level != level) NexioMaterial.level = level
}

/** 统一应用主题入口，全部业务页面与弹层共享 NexioTheme + SoftGlass。 */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    NexioAppTheme(content)
}
