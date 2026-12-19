package com.menglimi.gdust.v2.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.haooz.nexioui.theme.NexioColorScheme
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioLightColorScheme
import com.haooz.nexioui.theme.NexioTextStyles
import com.haooz.nexioui.theme.NexioTheme
import com.materialkolor.dynamiccolor.MaterialDynamicColors
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeTonalSpot

private val SuccessColor = Color(0xFF36D267)

private fun successSurface(card: Color, dark: Boolean): Color =
    if (dark) SuccessColor.copy(alpha = 0.16f).compositeOver(card) else Color(0xFFDEFAE4)

/** 应用语义色映射到 NexioUI，业务页与组件库共享深浅色。 */
data class Ds(
    val bg: Color,
    val card: Color,
    val cardStroke: Color,
    val text: Color,
    val sub: Color,
    val accent: Color,
    val accentSoft: Color,
    val breakBar: Color,
    val danger: Color,
    val isDark: Boolean,
    /** 卡片内嵌的次级底面（日期框、内嵌列表、输入区）；深色下不透出纯黑页面底。 */
    val inset: Color,
) {
    val brandBlue: Color get() = accent
    /** 文字与图形强调色分离；每个不可变实例只计算一次，copy 后重新计算。 */
    val accentText: Color by lazy { readableText(accent) }
    val successText: Color by lazy { readableText(success) }

    internal fun readableText(color: Color): Color = readableSemanticText(
        color, listOf(bg, card, inset, breakBar, accentSoft, successTint),
        preferredSurface = card, preferredRatio = 6.5f,
    )
    /** 主操作按钮统一按白字对比度解析，不再区分固定蓝与 Monet。 */
    val primaryAction: Color by lazy { readablePrimaryAction(accent) }
    /** 危险操作按钮使用满足白字对比度的深红底，不影响错误状态文字色。 */
    val dangerAction: Color get() = Color(0xFFB3261E)
    val success: Color get() = SuccessColor
    val successTint: Color get() = successSurface(card, isDark)
    val chartGreen: Color get() = if (isDark) Color(0xFF4ADE80) else Color(0xFF23C55E)
}

val LocalDs = staticCompositionLocalOf<Ds> { error("no Ds") }

/** Material You 只负责生成色板；应用与组件库在同一处校准文字对比度。 */
fun nexioColors(dark: Boolean, seedColor: Color? = null): NexioColorScheme {
    val base = (if (dark) NexioDarkColorScheme else NexioLightColorScheme).let {
        it.copy(
            background = if (dark) Color(0xFF101010) else it.surface,
            surface = if (dark) Color(0xFF101010) else it.surface,
            surfaceContainerHigh = if (dark) Color(0xFF363636) else it.surfaceContainerHigh,
            surfaceContainerHighest = if (dark) Color(0xFF404040) else it.surfaceContainerHighest,
            primary = Color(0xFF0A84FF),
        )
    }
    val seed = seedColor ?: return base.withReadableContent(dark)
    return runCatching {
        val scheme = SchemeTonalSpot(Hct.fromInt(seed.toArgb()), dark, 0.0)
        val roles = MaterialDynamicColors()
        val roleColor: (com.materialkolor.dynamiccolor.DynamicColor) -> Color = { role ->
            Color(role.getArgb(scheme))
        }
        // 莫奈下收敛背景与容器的彩度并固定浅色「卡亮于画布」层级，避免泥浊底色与玻璃/课表配色打架。
        val bgColor = if (dark) {
            restrainSurfaceChroma(roleColor(roles.background), maxChroma = 5.0)
        } else {
            androidx.compose.ui.graphics.lerp(
                restrainSurfaceChroma(roleColor(roles.surfaceContainerLow), maxChroma = 7.0),
                Color(0xFFF3F4F6),
                0.28f,
            )
        }
        val cardColor = if (dark) {
            restrainSurfaceChroma(roleColor(roles.surfaceContainer), maxChroma = 7.0)
        } else {
            androidx.compose.ui.graphics.lerp(
                roleColor(roles.surfaceContainerLowest),
                roleColor(roles.primaryContainer),
                0.06f,
            ).copy(alpha = 1f)
        }
        val insetColor = if (dark) {
            restrainSurfaceChroma(roleColor(roles.surfaceContainerHigh), maxChroma = 8.0)
        } else {
            androidx.compose.ui.graphics.lerp(
                restrainSurfaceChroma(roleColor(roles.surfaceContainer), maxChroma = 8.0),
                Color(0xFFECEEF2),
                0.30f,
            )
        }
        val breakColor = if (dark) {
            restrainSurfaceChroma(roleColor(roles.surfaceContainerHighest), maxChroma = 8.0)
        } else {
            androidx.compose.ui.graphics.lerp(
                restrainSurfaceChroma(roleColor(roles.surfaceContainerHigh), maxChroma = 8.0),
                Color(0xFFE5E8EE),
                0.30f,
            )
        }
        base.copy(
            primary = roleColor(roles.primary),
            onPrimary = roleColor(roles.onPrimary),
            background = bgColor,
            onBackground = roleColor(roles.onBackground),
            surface = bgColor,
            onSurface = roleColor(roles.onSurface),
            surfaceVariant = insetColor,
            onSurfaceVariant = roleColor(roles.onSurfaceVariant),
            onSurfaceVariantSummary = roleColor(roles.onSurfaceVariant),
            onSurfaceVariantActions = roleColor(roles.outline),
            outline = roleColor(roles.outline),
            dividerLine = roleColor(roles.outlineVariant),
            secondary = roleColor(roles.secondary),
            onSecondary = roleColor(roles.onSecondary),
            onSecondaryVariant = roleColor(roles.onSurfaceVariant),
            disabledSecondaryVariant = insetColor,
            secondaryContainer = roleColor(roles.secondaryContainer),
            onSecondaryContainer = roleColor(roles.onSecondaryContainer),
            tertiaryContainer = roleColor(roles.tertiaryContainer),
            onTertiaryContainer = roleColor(roles.onTertiaryContainer),
            secondaryVariant = insetColor,
            onSurfaceSecondary = roleColor(roles.onSurfaceVariant),
            surfaceContainer = cardColor,
            onSurfaceContainer = roleColor(roles.onSurface),
            onSurfaceContainerHigh = roleColor(roles.onSurfaceVariant),
            onSurfaceContainerHighest = roleColor(roles.onSurface),
            surfaceContainerHigh = insetColor,
            surfaceContainerHighest = breakColor,
            disabledPrimarySlider = roleColor(roles.primaryContainer),
            disabledPrimaryButton = roleColor(roles.primaryContainer),
            disabledOnPrimaryButton = roleColor(roles.onPrimaryContainer),
            disabledSecondary = insetColor,
            disabledOnPrimary = roleColor(roles.onSurfaceVariant),
            disabledOnSurface = roleColor(roles.onSurfaceVariant).copy(alpha = 0.65f),
            disabledOnSecondaryVariant = roleColor(roles.onSurfaceVariant).copy(alpha = 0.65f),
            sliderBackground = insetColor.copy(alpha = 0.42f),
            sliderKeyPoint = roleColor(roles.outlineVariant).copy(alpha = 0.5f),
            sliderKeyPointForeground = roleColor(roles.primaryContainer),
        )
    }.getOrElse {
        // 取色引擎不可用时保留系统种子色，表面回退到同一套默认色板。
        base.copy(primary = seed)
    }.withReadableContent(dark)
}

private fun restrainSurfaceChroma(color: Color, maxChroma: Double): Color {
    val hct = Hct.fromInt(color.toArgb())
    return if (hct.chroma <= maxChroma) color else Color(Hct.from(hct.hue, maxChroma, hct.tone).toInt())
}

private fun NexioColorScheme.withReadableContent(dark: Boolean): NexioColorScheme {
    val tint = primary.copy(alpha = if (dark) 0.20f else 0.10f).compositeOver(surfaceContainer)
    val surfaces = listOf(background, surface, surfaceVariant, surfaceContainer,
        surfaceContainerHigh, surfaceContainerHighest, tint, successSurface(surfaceContainer, dark))
    val body = readableSemanticText(onSurfaceContainer, surfaces, minRatio = 7f)
    val summary = readableSemanticText(onSurfaceVariantSummary, surfaces, minRatio = 4.6f,
        preferredSurface = surfaceContainer, preferredRatio = 6.0f)
    return copy(
        onPrimary = readableSemanticText(onPrimary, listOf(primary)),
        primaryContainer = tint,
        onPrimaryContainer = readableSemanticText(primary, surfaces, preferredSurface = surfaceContainer, preferredRatio = 6f),
        onBackground = body,
        onSurface = body,
        onSurfaceContainer = body,
        onSurfaceContainerHighest = body,
        onSurfaceVariant = summary,
        onSurfaceVariantSummary = summary,
        onSurfaceContainerHigh = summary,
        onSurfaceSecondary = summary,
        onSecondary = readableSemanticText(onSecondary, listOf(secondary)),
        onSecondaryVariant = readableSemanticText(onSecondaryVariant, listOf(secondaryVariant)),
        onSecondaryContainer = readableSemanticText(onSecondaryContainer, listOf(secondaryContainer)),
        onTertiaryContainer = readableSemanticText(onTertiaryContainer, listOf(tertiaryContainer)),
        error = readableSemanticText(error, surfaces, preferredSurface = surfaceContainer, preferredRatio = 6f),
    )
}

/** 深浅主题下确保主按钮底色的白字具有充足对比度。 */
internal fun readablePrimaryAction(accent: Color): Color =
    readableSemanticText(accent.copy(alpha = 1f), listOf(Color.White))

internal fun textContrast(foreground: Color, surface: Color): Float {
    val a = foreground.compositeOver(surface).luminance()
    val b = surface.luminance()
    return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
}

/** 保留可读原色；不足时校准实际显示色的 HCT tone，无共同解时返回最佳候选。 */
internal fun readableSemanticText(
    foreground: Color,
    surfaces: List<Color>,
    minRatio: Float = 4.5f,
    preferredSurface: Color? = null,
    preferredRatio: Float = minRatio,
): Color {
    require(minRatio in 1f..21f && preferredRatio in minRatio..21f)
    if (surfaces.isEmpty() || surfaces.all { textContrast(foreground, it) >= minRatio }) return foreground
    // 透明辅助字先按实际底面合成；保留低 alpha 会让任何 tone 都无法达到目标。
    val original = Hct.fromInt(foreground.compositeOver(preferredSurface ?: surfaces.first()).toArgb())
    val candidates = (0..100).map { tone ->
        Color(Hct.from(original.hue, original.chroma, tone.toDouble()).toInt())
    }
    fun worst(color: Color): Float = surfaces.minOf { textContrast(color, it) }
    val readable = candidates.filter { worst(it) >= minRatio + 0.01f }
    val preferred = if (preferredSurface == null) readable else readable.filter {
        textContrast(it, preferredSurface) >= preferredRatio
    }
    val eligible = preferred.ifEmpty { readable }
    return eligible.minByOrNull { kotlin.math.abs(Hct.fromInt(it.toArgb()).tone - original.tone) }
        ?: (candidates + foreground).maxBy { worst(it) }
}

/** Ds 只映射 Nexio 语义槽位；外部传入的自定义色板仍校准正文与状态文字。 */
fun dsFor(dark: Boolean, colors: NexioColorScheme = nexioColors(dark)): Ds = Ds(
    bg = colors.background,
    card = colors.surfaceContainer,
    cardStroke = Color.Transparent,
    text = colors.onSurfaceContainer,
    sub = colors.onSurfaceVariantSummary,
    accent = colors.primary,
    accentSoft = colors.primaryContainer,
    breakBar = colors.surfaceContainerHighest,
    danger = colors.error,
    isDark = dark,
    inset = colors.surfaceContainerHigh,
).let { ds ->
    val surfaces = listOf(ds.bg, ds.card, ds.inset, ds.breakBar, ds.accentSoft, ds.successTint)
    ds.copy(
        text = readableSemanticText(ds.text, surfaces, minRatio = 7f),
        sub = readableSemanticText(ds.sub, surfaces, preferredSurface = ds.card),
        danger = ds.readableText(ds.danger),
    )
}

/** Material3 各层级直接映射 Nexio；字号、字重、行高与颜色不另设默认值。 */
internal fun materialTypography(styles: NexioTextStyles): Typography = Typography(
    displayLarge = styles.title1,
    displayMedium = styles.title2,
    displaySmall = styles.title3,
    headlineLarge = styles.title1,
    headlineMedium = styles.title2,
    headlineSmall = styles.title3,
    titleLarge = styles.title4,
    titleMedium = styles.headline1,
    titleSmall = styles.headline2,
    bodyLarge = styles.body1,
    bodyMedium = styles.body2,
    bodySmall = styles.footnote1,
    labelLarge = styles.button,
    labelMedium = styles.subtitle,
    labelSmall = styles.footnote2,
)

internal fun materialColors(ds: Ds, colors: NexioColorScheme): ColorScheme =
    (if (ds.isDark) darkColorScheme() else lightColorScheme()).copy(
        primary = ds.accent,
        onPrimary = readableSemanticText(colors.onPrimary, listOf(ds.accent)),
        primaryContainer = ds.accentSoft,
        onPrimaryContainer = ds.accentText,
        secondary = colors.secondary,
        onSecondary = colors.onSecondary,
        secondaryContainer = colors.secondaryContainer,
        onSecondaryContainer = colors.onSecondaryContainer,
        tertiary = ds.accent,
        onTertiary = readableSemanticText(colors.onPrimary, listOf(ds.accent)),
        tertiaryContainer = colors.tertiaryContainer,
        onTertiaryContainer = colors.onTertiaryContainer,
        background = ds.bg,
        onBackground = ds.text,
        surface = ds.card,
        onSurface = ds.text,
        surfaceVariant = ds.inset,
        onSurfaceVariant = ds.sub,
        surfaceTint = Color.Transparent,
        surfaceBright = ds.breakBar,
        surfaceDim = ds.bg,
        surfaceContainerLowest = ds.bg,
        surfaceContainerLow = ds.card,
        surfaceContainer = ds.card,
        surfaceContainerHigh = ds.inset,
        surfaceContainerHighest = ds.breakBar,
        error = ds.danger,
        onError = readableSemanticText(ds.text, listOf(ds.danger)),
        errorContainer = ds.danger.copy(alpha = 0.12f).compositeOver(ds.card),
        onErrorContainer = ds.text,
        outline = colors.outline,
        outlineVariant = colors.dividerLine,
        inverseSurface = ds.text.copy(alpha = 1f),
        inverseOnSurface = ds.bg,
        inversePrimary = readableSemanticText(ds.accent, listOf(ds.text.copy(alpha = 1f))),
    )

/** 仅为仍使用 Material3 的组件提供兼容作用域，保留 Nexio 文字与按压反馈。 */
@Composable
fun WithTypography(ds: Ds, content: @Composable () -> Unit) {
    val colors = NexioTheme.colorScheme
    val styles = NexioTheme.textStyles
    val indication = LocalIndication.current
    val typography = remember(styles) { materialTypography(styles) }
    val colorScheme = remember(ds, colors) { materialColors(ds, colors) }
    MaterialTheme(colorScheme = colorScheme, typography = typography) {
        CompositionLocalProvider(
            LocalIndication provides indication,
            LocalContentColor provides ds.text,
            LocalTextStyle provides styles.main,
            content = content,
        )
    }
}

/** 兼容旧页面命名，外观由统一 NexioUI 卡片承接。 */
@Composable
fun GlassCard(
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    AppCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Box(androidx.compose.ui.Modifier.padding(AppUiTokens.CardPadding), content = content)
    }
}
