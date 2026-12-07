package com.menglimi.gdust.v2.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.theme.NexioColorScheme
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioLightColorScheme
import com.materialkolor.dynamiccolor.MaterialDynamicColors
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeTonalSpot
import androidx.compose.ui.unit.sp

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
        preferredSurface = card, preferredRatio = 6f,
    )
    /** 主操作按钮保持白字可读；默认蓝沿用现有值，Monet 主色按需压暗。 */
    val primaryAction: Color get() = if (accent == Color(0xFF0A84FF)) Color(0xFF0066CC) else readablePrimaryAction(accent)
    /** 危险操作按钮使用满足白字对比度的深红底，不影响错误状态文字色。 */
    val dangerAction: Color get() = Color(0xFFB3261E)
    val success: Color get() = Color(0xFF36D267)
    val successTint: Color get() = if (isDark) success.copy(alpha = 0.16f).compositeOver(card) else Color(0xFFDEFAE4)
    val chartGreen: Color get() = if (isDark) Color(0xFF4ADE80) else Color(0xFF23C55E)
}

val LocalDs = staticCompositionLocalOf<Ds> { error("no Ds") }

/** 基于 Android 提供的 Material You 主色生成材料方案，并将完整语义色槽同步到 NexioUI。 */
fun nexioColors(dark: Boolean, seedColor: Color? = null): NexioColorScheme {
    val base = if (dark) NexioDarkColorScheme else NexioLightColorScheme
    val seed = seedColor ?: return base.copy(
        background = if (dark) Color(0xFF101010) else base.surface,
        surface = if (dark) Color(0xFF101010) else base.surface,
        surfaceVariant = if (dark) Color(0xFF242424) else base.surfaceVariant,
        secondary = if (dark) Color(0xFF242424) else base.secondary,
        secondaryContainer = if (dark) Color(0xFF2E2E2E) else base.secondaryContainer,
        surfaceContainer = if (dark) Color(0xFF242424) else base.surfaceContainer,
        surfaceContainerHigh = if (dark) Color(0xFF363636) else base.surfaceContainerHigh,
        surfaceContainerHighest = if (dark) Color(0xFF404040) else base.surfaceContainerHighest,
        primary = Color(0xFF0A84FF),
        onPrimary = Color.White,
        onSurfaceVariantSummary = if (dark) base.onSurfaceVariantSummary.copy(alpha = 0.7f) else base.onSurfaceVariantSummary,
    )

    return runCatching {
        val scheme = SchemeTonalSpot(Hct.fromInt(seed.toArgb()), dark, 0.0)
        val roles = MaterialDynamicColors()
        val roleColor: (com.materialkolor.dynamiccolor.DynamicColor) -> Color = { role ->
            Color(role.getArgb(scheme))
        }
        base.copy(
            primary = roleColor(roles.primary),
            onPrimary = roleColor(roles.onPrimary),
            primaryContainer = roleColor(roles.primaryContainer),
            onPrimaryContainer = roleColor(roles.onPrimaryContainer),
            background = if (dark) seed.copy(alpha = 0.08f).compositeOver(Color(0xFF101010)) else roleColor(roles.background),
            onBackground = roleColor(roles.onBackground),
            surface = if (dark) seed.copy(alpha = 0.12f).compositeOver(Color(0xFF101010)) else roleColor(roles.surface),
            onSurface = roleColor(roles.onSurface),
            surfaceVariant = roleColor(roles.surfaceVariant),
            onSurfaceVariant = roleColor(roles.onSurfaceVariant),
            onSurfaceVariantSummary = roleColor(roles.onSurfaceVariant),
            onSurfaceVariantActions = roleColor(roles.outline).copy(alpha = if (dark) 0.65f else 0.5f),
            outline = roleColor(roles.outline),
            dividerLine = roleColor(roles.outlineVariant),
            secondary = roleColor(roles.secondary),
            onSecondary = roleColor(roles.onSecondary),
            onSecondaryVariant = roleColor(roles.onSurfaceVariant),
            disabledSecondaryVariant = roleColor(roles.surfaceContainerHigh),
            secondaryContainer = roleColor(roles.secondaryContainer),
            onSecondaryContainer = roleColor(roles.onSecondaryContainer),
            tertiaryContainer = roleColor(roles.tertiaryContainer),
            onTertiaryContainer = roleColor(roles.onTertiaryContainer),
            secondaryVariant = roleColor(roles.surfaceContainerHigh),
            onSurfaceSecondary = roleColor(roles.onSurfaceVariant),
            surfaceContainer = if (dark) {
                roleColor(roles.surfaceContainerLow).copy(alpha = 0.45f).compositeOver(Color(0xFF242424))
            } else roleColor(roles.surfaceContainerLow),
            onSurfaceContainer = roleColor(roles.onSurface),
            onSurfaceContainerHigh = roleColor(roles.onSurfaceVariant),
            onSurfaceContainerHighest = roleColor(roles.onSurface),
            surfaceContainerHigh = if (dark) {
                roleColor(roles.surfaceContainerHigh).copy(alpha = 0.5f).compositeOver(Color(0xFF303030))
            } else roleColor(roles.surfaceContainerHigh),
            surfaceContainerHighest = if (dark) {
                roleColor(roles.surfaceContainerHighest).copy(alpha = 0.5f).compositeOver(Color(0xFF383838))
            } else roleColor(roles.surfaceContainerHighest),
            // Monet 负责品牌、强调与表面；错误与警告语义继续沿用应用原色，避免被主题着色误染。
            error = base.error,
            disabledPrimarySlider = roleColor(roles.primaryContainer),
            disabledPrimaryButton = roleColor(roles.primaryContainer),
            disabledOnPrimaryButton = roleColor(roles.onPrimaryContainer),
            disabledSecondary = roleColor(roles.surfaceContainerHigh),
            disabledOnPrimary = roleColor(roles.onSurfaceVariant),
            disabledOnSurface = roleColor(roles.onSurfaceVariant).copy(alpha = 0.65f),
            disabledOnSecondaryVariant = roleColor(roles.onSurfaceVariant).copy(alpha = 0.65f),
            sliderBackground = roleColor(roles.surfaceContainerHigh).copy(alpha = 0.35f),
            sliderKeyPoint = roleColor(roles.outlineVariant).copy(alpha = 0.5f),
            sliderKeyPointForeground = roleColor(roles.primaryContainer),
        )
    }.getOrElse {
        // Material You seed 可用但配色引擎异常时，仍用它即时替换强调色，而不是悄悄恢复固定蓝。
        base.copy(
            primary = seed,
            onPrimary = if (seed.luminance() < 0.5f) Color.White else Color.Black,
            primaryContainer = seed.copy(alpha = 0.22f).compositeOver(base.surfaceContainer),
            onPrimaryContainer = seed,
            background = base.surface,
            onBackground = base.onBackground,
            surface = base.surface,
            onSurface = base.onSurface,
            surfaceContainer = seed.copy(alpha = if (dark) 0.13f else 0.09f).compositeOver(base.surfaceContainer),
            surfaceContainerHigh = seed.copy(alpha = if (dark) 0.20f else 0.14f).compositeOver(base.surfaceContainerHigh),
            surfaceContainerHighest = seed.copy(alpha = if (dark) 0.24f else 0.18f).compositeOver(base.surfaceContainerHighest),
            onSurfaceContainer = base.onSurfaceContainer,
            onSurfaceVariantSummary = base.onSurfaceVariantSummary,
            secondaryContainer = seed.copy(alpha = if (dark) 0.25f else 0.14f).compositeOver(base.surfaceContainer),
            tertiaryContainer = seed.copy(alpha = if (dark) 0.22f else 0.12f).compositeOver(base.surfaceContainer),
            sliderKeyPointForeground = seed,
        )
    }
}

/** 深浅主题下确保 Monet 主按钮底色的白字具有充足对比度。 */
internal fun readablePrimaryAction(accent: Color): Color {
    var action = accent
    while (action.luminance() > 0.18f) {
        action = Color(
            red = action.red * 0.82f,
            green = action.green * 0.82f,
            blue = action.blue * 0.82f,
            alpha = action.alpha,
        )
    }
    return action
}

internal fun textContrast(foreground: Color, surface: Color): Float {
    val a = foreground.compositeOver(surface).luminance()
    val b = surface.luminance()
    return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
}

/** 保留色相并调整 HCT tone；无共同解时返回候选中最好的最差比值，不承诺达标。 */
internal fun readableSemanticText(
    foreground: Color,
    surfaces: List<Color>,
    minRatio: Float = 4.5f,
    preferredSurface: Color? = null,
    preferredRatio: Float = minRatio,
): Color {
    require(minRatio in 1f..21f && preferredRatio in minRatio..21f)
    if (surfaces.isEmpty() || surfaces.all { textContrast(foreground, it) >= minRatio }) return foreground
    val original = Hct.fromInt(foreground.toArgb())
    val candidates = (0..100).map { tone ->
        Color(Hct.from(original.hue, original.chroma, tone.toDouble()).toInt()).copy(alpha = foreground.alpha)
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

/** 由主题色板生成卡片、强调色与说明色；无 Monet 时保留当前 GDUST 设计令牌。 */
fun dsFor(dark: Boolean, colors: NexioColorScheme = nexioColors(dark)): Ds = Ds(
    bg = colors.background,
    card = colors.surfaceContainer,
    cardStroke = Color.Transparent,
    text = colors.onSurfaceContainer,
    sub = colors.onSurfaceVariantSummary,
    accent = colors.primary,
    accentSoft = colors.primary.copy(alpha = if (dark) 0.20f else 0.10f).compositeOver(colors.surfaceContainer),
    // 深色默认方案需要主动拉开日期条和内嵌面的亮度；Monet 采用对应动态中性色阶。
    breakBar = if (dark && colors.primary == Color(0xFF0A84FF)) Color(0xFF363636) else colors.surfaceContainerHigh,
    danger = colors.error,
    isDark = dark,
    inset = if (dark && colors.primary == Color(0xFF0A84FF)) Color(0xFF2E2E2E) else colors.surfaceContainerHigh,
).let { ds -> ds.copy(danger = ds.readableText(colors.error)) }

/** Material 排版统一：主文字与页面底色保持高对比。 */
@Composable
fun WithTypography(ds: Ds, content: @Composable () -> Unit) {
    androidx.compose.material3.MaterialTheme(
        colorScheme = if (ds.isDark) {
            androidx.compose.material3.darkColorScheme(
                background = ds.bg,
                surface = ds.card,
                primary = ds.accent,
                onBackground = ds.text,
                onSurface = ds.text,
                onSurfaceVariant = ds.sub,
                primaryContainer = ds.accentSoft,
                onPrimaryContainer = ds.accent,
                error = ds.danger,
                outline = ds.sub,
                onPrimary = Color.White,
                surfaceTint = Color.Transparent,
                surfaceContainer = ds.card,
                surfaceContainerHigh = ds.card,
                surfaceContainerHighest = ds.breakBar,
                surfaceContainerLow = ds.card,
                surfaceContainerLowest = ds.bg,
                secondary = ds.accent,
                onSecondary = Color.Black,
                secondaryContainer = ds.accentSoft,
                onSecondaryContainer = ds.text,
                tertiary = ds.accent,
                onTertiary = Color.Black,
                tertiaryContainer = ds.accentSoft,
                onTertiaryContainer = ds.text,
                errorContainer = ds.danger.copy(alpha = 0.12f).compositeOver(ds.card),
                onErrorContainer = ds.text,
            )
        } else {
            androidx.compose.material3.lightColorScheme(
                background = ds.bg,
                surface = ds.card,
                primary = ds.accent,
                onBackground = ds.text,
                onSurface = ds.text,
                onSurfaceVariant = ds.sub,
                primaryContainer = ds.accentSoft,
                onPrimaryContainer = ds.accent,
                error = ds.danger,
                outline = ds.sub,
                onPrimary = Color.White,
                surfaceTint = Color.Transparent,
                surfaceContainer = ds.card,
                surfaceContainerHigh = ds.card,
                surfaceContainerHighest = ds.breakBar,
                surfaceContainerLow = ds.card,
                surfaceContainerLowest = ds.bg,
                secondary = ds.accent,
                onSecondary = Color.Black,
                secondaryContainer = ds.accentSoft,
                onSecondaryContainer = ds.text,
                tertiary = ds.accent,
                onTertiary = Color.Black,
                tertiaryContainer = ds.accentSoft,
                onTertiaryContainer = ds.text,
                errorContainer = ds.danger.copy(alpha = 0.12f).compositeOver(ds.card),
                onErrorContainer = ds.text,
            )
        },
        typography = androidx.compose.material3.Typography(
            headlineLarge = androidx.compose.ui.text.TextStyle(
                fontSize = 35.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                color = ds.text,
            ),
            titleMedium = androidx.compose.ui.text.TextStyle(
                fontSize = 17.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                color = ds.text,
            ),
            bodyLarge = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, color = ds.text),
            bodySmall = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = ds.sub),
            labelSmall = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = ds.sub),
        ),
        content = content,
    )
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
