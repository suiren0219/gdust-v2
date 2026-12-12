package com.menglimi.gdust.v2.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import com.haooz.nexioui.material.NexioGlassStyle
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.softglass.glass.CustomizeFill

internal const val WallpaperTextContrast = 4.6f
private val WallpaperExtremes = listOf(Color.Black, Color.White)

/** 遮罩保留滑杆全程变化；安全下限让主文字可直接置于极端明暗壁纸上。 */
internal fun wallpaperScrimColor(isDark: Boolean, dim: Float): Color {
    val floor = if (isDark) 0.60f else 0.50f
    val strength = floor + (0.85f - floor) * dim.coerceIn(0f, 0.85f) / 0.85f
    return (if (isDark) Color.Black else Color.White).copy(alpha = strength)
}

internal fun wallpaperBackgrounds(isDark: Boolean, dim: Float): List<Color> {
    val scrim = wallpaperScrimColor(isDark, dim)
    return WallpaperExtremes.map { scrim.compositeOver(it) }
}

/** 保留主题色与文字层级，优先只增强透明度；每次主题或遮罩变化只在宿主计算一次。 */
internal fun wallpaperReadableDs(ds: Ds, dim: Float): Ds {
    val surfaces = wallpaperBackgrounds(ds.isDark, dim) +
        listOf(ds.bg, ds.card, ds.inset, ds.breakBar, ds.accentSoft, ds.successTint)
    return ds.copy(
        text = wallpaperReadableForeground(ds.text, surfaces, ds.isDark),
        sub = wallpaperReadableForeground(ds.sub, surfaces, ds.isDark),
    )
}

internal fun wallpaperReadableForeground(
    color: Color,
    surfaces: List<Color>,
    isDark: Boolean,
    minRatio: Float = WallpaperTextContrast,
): Color {
    fun readable(candidate: Color) = surfaces.all { textContrast(candidate, it) >= minRatio }
    if (readable(color)) return color
    val opaque = color.copy(alpha = 1f)
    val end = if (readable(opaque)) opaque else if (isDark) Color.White else Color.Black
    var low = 0f
    var high = 1f
    repeat(12) {
        val middle = (low + high) / 2f
        if (readable(lerp(color, end, middle))) high = middle else low = middle
    }
    return lerp(color, end, high)
}

/** 全部外卡共用材质请求；可读性补偿在壁纸遮罩合成后计算。 */
internal fun appCardMaterialAlpha(isDark: Boolean): Float =
    NexioMaterial.glassSurfaceAlpha(if (isDark) 0.50f else 0.68f, isLight = !isDark)

/** 样卡只依赖传入配置，不读取全局材质档；透明度滑杆在各玻璃档拉开清澈度与层次差异。 */
internal fun appCardMaterialAlpha(isDark: Boolean, config: CardAppearanceConfig): Float {
    val alpha = config.cardSurfaceAlpha.coerceIn(0f, 1f)
    return when (config.style) {
        AppMaterialStyle.CRYSTAL_RIM -> (alpha * 0.56f).coerceIn(0.08f, 0.85f)
        AppMaterialStyle.LIQUID -> (alpha * 0.72f).coerceIn(0.10f, 0.88f)
        AppMaterialStyle.TINTED_GLASS -> (alpha * 0.86f).coerceIn(0.12f, 0.90f)
        AppMaterialStyle.SOFT -> alpha
        AppMaterialStyle.FROSTED -> (alpha + if (isDark) 0.14f else 0.18f).coerceIn(0.24f, 0.96f)
        AppMaterialStyle.PAPER_FLAT, AppMaterialStyle.NONE -> 1f
    }.coerceIn(0f, 1f)
}

internal fun appCardSurfaceAlpha(
    base: Color,
    ds: Ds,
    config: CardAppearanceConfig,
    wallpaperDim: Float?,
    protectWallpaperText: Boolean = true,
    canSampleGlass: Boolean,
    extraForegrounds: List<Color> = emptyList(),
): Float = when {
    wallpaperDim == null || !canSampleGlass || !config.style.usesBackdropBlur -> 1f
    !protectWallpaperText -> appCardMaterialAlpha(ds.isDark, config)
    else -> readableWallpaperSurfaceAlpha(
        base, ds, appCardMaterialAlpha(ds.isDark, config), wallpaperDim, config, extraForegrounds,
    )
}

internal fun appCardSurfaceAlpha(
    base: Color,
    ds: Ds,
    requestedAlpha: Float,
    wallpaperDim: Float?,
    protectWallpaperText: Boolean = true,
    canSampleGlass: Boolean,
): Float = when {
    wallpaperDim == null || !canSampleGlass -> 1f
    !protectWallpaperText -> requestedAlpha.coerceIn(0f, 1f)
    else -> readableWallpaperSurfaceAlpha(base, ds, requestedAlpha, wallpaperDim)
}

/** 短字沿用同一个保护模型，不再额外强加 78% / 84% 的静态实底。 */
internal fun wallpaperTextSurfaceAlpha(base: Color, ds: Ds, wallpaperDim: Float?): Float =
    if (wallpaperDim == null) base.alpha else readableWallpaperSurfaceAlpha(base, ds, 0.12f, wallpaperDim)

internal fun readableWallpaperSurfaceAlpha(
    base: Color,
    ds: Ds,
    requestedAlpha: Float,
    dim: Float,
): Float = readableSurfaceAlpha(
    base, listOf(ds.text, ds.sub, ds.accentText, ds.successText, ds.danger),
    wallpaperBackgrounds(ds.isDark, dim), requestedAlpha,
)

/** 实时 shader 会略微改变边缘亮度；按衰减后真实遮罩包络护栏，避免将玻璃强行拉回实底。 */
internal fun readableWallpaperSurfaceAlpha(
    base: Color,
    ds: Ds,
    requestedAlpha: Float,
    dim: Float,
    config: CardAppearanceConfig,
    extraForegrounds: List<Color> = emptyList(),
): Float {
    if (!config.style.usesBackdropBlur) return 1f
    val backgrounds = if (config.style.usesGlassShader) {
        wallpaperBackgrounds(ds.isDark, (dim * 0.75f).coerceAtLeast(0f))
    } else {
        wallpaperBackgrounds(ds.isDark, dim)
    }
    val foregrounds = if (extraForegrounds.isEmpty()) {
        listOf(ds.text, ds.sub, ds.accentText, ds.successText, ds.danger)
    } else {
        listOf(ds.text, ds.sub, ds.accentText, ds.successText, ds.danger) + extraForegrounds
    }
    return readableSurfaceAlpha(base, foregrounds, backgrounds, requestedAlpha)
}

/** 顶栏还会采到正文，按未遮罩的完整明暗范围保护标题和圆钮。 */
internal fun wallpaperTopBarSurfaceAlpha(ds: Ds): Float =
    readableSurfaceAlpha(ds.card, listOf(ds.text), WallpaperExtremes, 0.12f)

/** shader 最终填充后的包络与无材质、淡出端点共同约束功能图标（3:1）。 */
internal fun wallpaperTopBarIconColor(color: Color, ds: Ds): Color {
    val fill = CustomizeFill(ds.card).apply(NexioGlassStyle, ds.isDark)
    val surfaces = WallpaperExtremes.map { fill.glassColor.copy(alpha = fill.unshade).compositeOver(it) } +
        WallpaperExtremes.map { ds.card.copy(alpha = wallpaperTopBarSurfaceAlpha(ds)).compositeOver(it) }
    return wallpaperReadableForeground(color, surfaces, ds.isDark, minRatio = 3.1f)
}

/** 磨砂仅做颜色凸组合，黑白包络覆盖任意图片；不将液态 shader 的调色当作安全依据。 */
private fun readableSurfaceAlpha(
    base: Color,
    foregrounds: List<Color>,
    backgrounds: List<Color>,
    requestedAlpha: Float,
): Float {
    val start = requestedAlpha.coerceIn(0f, 1f)
    fun readable(alpha: Float): Boolean = backgrounds.all { background ->
        val surface = base.copy(alpha = alpha).compositeOver(background)
        foregrounds.all { textContrast(it, surface) >= WallpaperTextContrast }
    }
    if (readable(start)) return start
    // 任意自定义底色或相互冲突的文字角色可能无解；仅此时保留实底兜底。
    if (!readable(1f)) return 1f
    var low = start
    var high = 1f
    repeat(12) {
        val middle = (low + high) / 2f
        if (readable(middle)) high = middle else low = middle
    }
    return high
}
