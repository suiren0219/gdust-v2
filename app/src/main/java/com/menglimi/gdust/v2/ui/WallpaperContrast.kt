package com.menglimi.gdust.v2.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.haooz.nexioui.material.NexioMaterial

/** 全部页面外卡与设置分组共用同一材质底衬。 */
internal fun appCardMaterialAlpha(isDark: Boolean): Float =
    NexioMaterial.glassSurfaceAlpha(if (isDark) 0.50f else 0.68f, isLight = !isDark)

/** 普通卡保留材质请求；文字保护只作用于显式选择的表面，无采样能力时沿用实色回退。 */
internal fun appCardSurfaceAlpha(
    base: Color,
    ds: Ds,
    requestedAlpha: Float,
    wallpaperDim: Float?,
    protectWallpaperText: Boolean,
    canSampleGlass: Boolean,
): Float = when {
    !canSampleGlass -> 1f
    wallpaperDim == null || !protectWallpaperText -> requestedAlpha
    else -> readableWallpaperSurfaceAlpha(base, ds, requestedAlpha, wallpaperDim)
}

/** 短字静态底衬独立于玻璃档位；无可用壁纸时保留原底色。 */
internal fun wallpaperTextSurfaceAlpha(base: Color, ds: Ds, wallpaperDim: Float?): Float =
    if (wallpaperDim == null) base.alpha else readableWallpaperSurfaceAlpha(
        base, ds, if (ds.isDark) 0.78f else 0.84f, wallpaperDim,
    )

/** 黑白端点的静态 alpha 合成模型，不包含 SoftGlass 的折射、色调及边缘光照。 */
internal fun readableWallpaperSurfaceAlpha(
    base: Color,
    ds: Ds,
    requestedAlpha: Float,
    dim: Float,
): Float {
    val start = requestedAlpha.coerceIn(0f, 1f)
    val scrim = wallpaperScrimColor(ds.isDark, dim)
    val backgrounds = listOf(Color.Black, Color.White).map { scrim.compositeOver(it) }
    val foregrounds = listOf(ds.text, ds.sub, ds.accentText, ds.successText, ds.danger)
    fun readable(alpha: Float): Boolean = backgrounds.all { wallpaper ->
        val surface = base.copy(alpha = alpha).compositeOver(wallpaper)
        foregrounds.all { textContrast(it, surface) >= 4.5f }
    }
    if (readable(start)) return start
    // 自定义卡底本身不满足全部文字角色时，回退实色，不把该结果称为达标。
    if (!readable(1f)) return 1f
    var low = start
    var high = 1f
    repeat(16) {
        val middle = (low + high) / 2f
        if (readable(middle)) high = middle else low = middle
    }
    return high
}
