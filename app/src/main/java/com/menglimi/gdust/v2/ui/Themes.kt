package com.menglimi.gdust.v2.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.haooz.nexioui.material.LocalMaterialNoneEnabled
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCanvasBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop

/** 当前页面/宿主共享的 SoftGlass 采样层；悬浮底栏、玻璃按钮、分段控件和弹窗统一从这里采样。 */
val LocalPageBackdrop = staticCompositionLocalOf<GlassBackdrop?> { null }

/** 创建以给定底色打底的 SoftGlass 采样层，避免边缘或透明区域采样出黑边。 */
@Composable
fun rememberAppBackdrop(baseColor: Color = NexioTheme.colorScheme.surface): LayerBackdrop {
    return rememberLayerBackdrop(
        onDraw = remember(baseColor) {
            {
                drawRect(baseColor)
                drawContent()
            }
        },
    )
}

/** 创建非递归的纯色 SoftGlass 采样层，供页面内联玻璃组件安全采样。 */
@Composable
fun rememberSurfaceBackdrop(color: Color = NexioTheme.colorScheme.surfaceContainerHigh): GlassBackdrop {
    return rememberCanvasBackdrop(
        onDraw = remember(color) {
            { drawRect(color) }
        },
    )
}

/** 获取安全的页面采样层；不回退到祖先覆盖层，避免 RenderNode 递归。 */
@Composable
fun currentPageBackdrop(fallbackColor: Color = NexioTheme.colorScheme.surface): GlassBackdrop {
    val hosted = LocalPageBackdrop.current
    if (hosted != null) return hosted
    return rememberSurfaceBackdrop(fallbackColor)
}

/** 纯 NexioUI 主题宿主：不再依赖 MiuixTheme 或旧 kyant backdrop，直接驱动 SoftGlass 材质档。 */
@Composable
fun NexioAppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ds = remember(dark) { dsFor(dark) }
    val colors = remember(dark) { nexioColors(dark) }
    val materialNone = NexioMaterial.isNone()
    NexioTheme(isDark = dark, colorScheme = colors) {
        CompositionLocalProvider(
            LocalDs provides ds,
            LocalMaterialNoneEnabled provides materialNone,
        ) {
            WithTypography(ds) {
                Box(Modifier.fillMaxSize().background(Color.Transparent)) {
                    content()
                }
            }
        }
    }
}
