package com.menglimi.gdust.v2.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.card.PressFeedbackType
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Back
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.LocalMaterialNoneEnabled
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overscroll.LocalOverScrollState
import com.haooz.nexioui.overscroll.OverScrollState
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topbarmaterial.LocalTopBarMaterial
import com.haooz.nexioui.topbarmaterial.rememberTopBarMaterialState
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.glass.CustomizeFill
import com.haooz.softglass.glass.ThemeFill
import com.haooz.softglass.platform.isRenderEffectSupported
import com.haooz.softglass.platform.isRuntimeShaderEffectSupported
import com.haooz.softglass.shape.ContinuousRoundedRectangle

object AppUiTokens {
    val PagePadding = 16.dp
    val TitleSize = 30.sp
    val TitleWeight = FontWeight.Normal
    val CardCorner = 18.dp
    val ItemCorner = 14.dp
    val CardGap = 12.dp
    val CardPadding = 16.dp
    val PreferenceRowMinHeight = 56.dp
    val PreferenceHorizontalPadding = 16.dp
    val PreferenceVerticalPadding = 14.dp
    val BottomBarClearance = 96.dp

    /** 卡片外的页面说明、分组标题与脚注相对页面边距的缩进，与折叠大标题左缘对齐。 */
    val TextInset = 12.dp

    // 字号层级：卡内文字不超过页面大标题的视觉分量。
    val CardTitleSize = 17.sp
    val HeroTitleSize = 22.sp
    val MetricSize = 34.sp
    val StatusSize = 22.sp
    val CaptionSize = 13.sp
    val FootnoteSize = 12.sp
}

@Composable
fun secondaryTextColor(): Color = LocalDs.current.sub

@Composable
fun Modifier.appSurface(cornerRadius: Dp = AppUiTokens.CardCorner): Modifier =
    appCardSurface(cornerRadius = cornerRadius, color = LocalDs.current.card)

/** 无壁纸直接使用 Nexio 实底；壁纸卡只采独立背景，再绘制受保护的磨砂底衬。 */
@Composable
internal fun Modifier.appCardSurface(
    cornerRadius: Dp,
    color: Color,
    protectWallpaperText: Boolean = true,
): Modifier {
    val ds = LocalDs.current
    val base = color.compositeOver(ds.card)
    val shape = remember(cornerRadius) { ContinuousRoundedRectangle(cornerRadius) }
    val wallpaperDim = LocalWallpaperState.current?.takeIf { it.bitmap != null }?.dim
        ?: return clip(shape).background(base, shape)
    val glassBackdrop = LocalWallpaperBackdrop.current
    val glassBlur = NexioMaterial.glassPanelBlurDp()
    val canSampleGlass = glassBackdrop != null && !LocalMaterialNoneEnabled.current &&
        NexioMaterial.glassEffectsEnabled() && glassBlur > 0f && isRenderEffectSupported()
    val requestedAlpha = appCardMaterialAlpha(ds.isDark)
    val surfaceAlpha = remember(base, ds, requestedAlpha, wallpaperDim, protectWallpaperText, canSampleGlass) {
        appCardSurfaceAlpha(base, ds, requestedAlpha, wallpaperDim, protectWallpaperText, canSampleGlass)
    }
    val surfaceColor = base.copy(alpha = surfaceAlpha)
    if (!canSampleGlass) return clip(shape).background(surfaceColor, shape)

    val glassEffects: GlassEffectScope.() -> Unit = remember(glassBlur) {
        {
            blur(glassBlur.dp.toPx(), TileMode.Mirror)
            padding = 0f
        }
    }
    val shapeBlock: () -> Shape = remember(shape) { { shape } }
    val onDrawSurface: DrawScope.() -> Unit = remember(surfaceColor) { { drawRect(surfaceColor) } }
    val highlight = remember(ds.isDark) {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = if (ds.isDark) 0.20f else 0.48f),
                Color.White.copy(alpha = if (ds.isDark) 0.04f else 0.12f)),
        )
    }
    return clip(shape).border(0.5.dp, highlight, shape).drawBackdrop(
        backdrop = checkNotNull(glassBackdrop),
        shape = shapeBlock,
        shadow = null,
        effects = glassEffects,
        onDrawSurface = onDrawSurface,
    )
}

/** 两态共享连续圆角与内边距；原生按压覆盖与内容保持同一轮廓。 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AppUiTokens.CardCorner,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ds = LocalDs.current
    Card(
        onClick = onClick,
        modifier = modifier.appCardSurface(cornerRadius = cornerRadius, color = ds.card),
        cornerRadius = cornerRadius,
        insideMargin = insideMargin,
        pressFeedbackType = PressFeedbackType.None,
        showIndication = onClick != null,
        colors = CardDefaults.defaultColors(color = Color.Transparent, contentColor = ds.text),
        content = content,
    )
}

/** 顶栏圆钮：统一封装 NexioUI 液态玻璃 IconButton，随页面滚动渐变显现玻璃质感。 */
@Composable
fun NexioTopBarGlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    backdrop: GlassBackdrop = rememberSurfaceBackdrop(LocalDs.current.bg),
    backdropAlpha: Float = 1f,
    shadowAlpha: Float = 1f,
    enabled: Boolean = true,
    iconTint: Color = Color.Unspecified,
) {
    val ds = LocalDs.current
    val hasWallpaper = hasActiveWallpaper()
    val requestedTint = if (iconTint == Color.Unspecified) ds.text else iconTint
    val readableTint = remember(requestedTint, ds, hasWallpaper) {
        if (hasWallpaper) wallpaperTopBarIconColor(requestedTint, ds) else requestedTint
    }
    // 壁纸圆钮统一使用卡片主题色，shader 的最终填充同时约束图标背后的亮度。
    IconButton(
        onClick = onClick,
        backdrop = if (isRuntimeShaderEffectSupported()) backdrop else rememberSurfaceBackdrop(ds.card),
        icon = icon,
        contentDescription = contentDescription,
        backdropAlpha = backdropAlpha,
        shadowAlpha = shadowAlpha,
        enabled = enabled,
        fill = if (hasWallpaper) CustomizeFill(ds.card) else ThemeFill,
        containerColor = ds.card,
        iconTint = readableTint,
    )
}

/**
 * 标准 NexioUI 页面骨架：
 * - 内容层与壁纸统一写入页面级 SoftGlass 采样层（[layerBackdrop]）
 * - 顶部悬浮 [ProgressiveBlurTopBar] + [CollapsibleTopAppBar]（大标题滚动平滑折叠 + 真 AGSL 渐进模糊）
 * - 返回键与右侧动作按钮均使用柔光玻璃圆钮，随滚动自动淡入材质与投影
 * - 下发 [PaddingValues] 自动避让状态栏、折叠顶栏高度以及底部导航栏/系统导航条
 */
@Composable
fun NexioPageScaffold(
    title: String,
    modifier: Modifier = Modifier,
    largeTitle: String = title,
    showLargeTitle: Boolean? = null,
    onBack: (() -> Unit)? = null,
    hasBottomBar: Boolean = false,
    startAction: (@Composable (backdrop: GlassBackdrop, backdropAlpha: Float, shadowAlpha: Float) -> Unit)? = null,
    endAction: (@Composable (backdrop: GlassBackdrop, backdropAlpha: Float, shadowAlpha: Float) -> Unit)? = null,
    floatingOverlay: @Composable BoxScope.(backdrop: GlassBackdrop) -> Unit = {},
    isolateTopBarContent: Boolean = false,
    content: @Composable BoxScope.(contentPadding: PaddingValues, scrollBehavior: SharedScrollBehavior, backdrop: GlassBackdrop) -> Unit,
) {
    val ds = LocalDs.current
    val scrollBehavior = rememberSharedScrollBehavior()
    val overScrollState = remember { OverScrollState() }
    val pageBackdrop = rememberAppBackdrop(ds.bg)
    var topBarHeight by remember { mutableStateOf(if (showLargeTitle == false) 56.dp else 108.dp) }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (hasBottomBar) AppUiTokens.BottomBarClearance + navBottom else navBottom + 24.dp
    val contentPadding = PaddingValues(
        // 独立视口已在滚动区域外避让顶栏，正文只保留原有的 8dp 间距。
        top = if (isolateTopBarContent) 8.dp else statusTop + topBarHeight + 8.dp,
        bottom = bottomPadding,
    )

    CompositionLocalProvider(LocalOverScrollState provides overScrollState) {
        val topBarMaterial = rememberTopBarMaterialState(scrollBehavior)
        CompositionLocalProvider(LocalTopBarMaterial provides topBarMaterial) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
            ) {
                // 采样层：包裹背景壁纸 + 可滚动正文；页面内联组件使用纯色 CanvasBackdrop，避免递归采样。
                val contentSafeBackdrop = rememberSurfaceBackdrop(ds.bg)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(pageBackdrop),
                ) {
                    AppWallpaperLayer()
                    if (isolateTopBarContent) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = statusTop + topBarHeight)
                                // 在正文进入采样层前裁切，回弹也不能越过当前顶栏底边。
                                .clipToBounds(),
                        ) {
                            content(contentPadding, scrollBehavior, contentSafeBackdrop)
                        }
                    } else {
                        content(contentPadding, scrollBehavior, contentSafeBackdrop)
                    }
                }

                val hasWallpaper = hasActiveWallpaper()
                val topBarContentHeight = statusTop + topBarHeight
                val topBarBlurHeight = topBarContentHeight + 48.dp
                val topBarSurface = remember(ds, hasWallpaper) {
                    if (hasWallpaper) ds.card.copy(alpha = wallpaperTopBarSurfaceAlpha(ds)) else Color.Transparent
                }
                val topBarScrim = remember(topBarSurface, topBarContentHeight, topBarBlurHeight) {
                    val color = topBarSurface
                    val hold = topBarContentHeight.value / topBarBlurHeight.value
                    Brush.verticalGradient(
                        0f to color,
                        hold to color,
                        (hold + (1f - hold) * 0.25f) to color.copy(alpha = color.alpha * 0.844f),
                        (hold + (1f - hold) * 0.50f) to color.copy(alpha = color.alpha * 0.50f),
                        (hold + (1f - hold) * 0.75f) to color.copy(alpha = color.alpha * 0.156f),
                        1f to Color.Transparent,
                    )
                }
                ProgressiveBlurTopBar(
                    backdrop = pageBackdrop,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    height = if (hasWallpaper) topBarBlurHeight else Dp.Unspecified,
                    tintColor = ds.bg,
                    tintIntensity = if (hasWallpaper) 0f else 0.2f,
                    edgeFadeStart = if (hasWallpaper) 0.45f else 0.88f,
                    maskAlpha = { if (hasWallpaper) 0f else 1f },
                    blurAlpha = if (hasWallpaper) 0.28f + 0.72f * topBarMaterial.alpha() else topBarMaterial.alpha(),
                ) {
                    // 标题区域保持安全亮度，48dp 过渡带平滑淡出；不随滚动消失。
                    if (hasWallpaper) {
                        Box(Modifier.fillMaxWidth().height(topBarBlurHeight).background(topBarScrim))
                    }
                    CollapsibleTopAppBar(
                        title = title,
                        titleColor = ds.text,
                        largeTitle = largeTitle,
                        showLargeTitle = showLargeTitle,
                        materialState = topBarMaterial,
                        scrollBehavior = scrollBehavior,
                        contentPadding = { measured -> topBarHeight = measured },
                        startAction = when {
                            startAction != null -> { bAlpha, sAlpha ->
                                startAction(pageBackdrop, bAlpha, sAlpha)
                            }
                            onBack != null -> { bAlpha, sAlpha ->
                                NexioTopBarGlassIconButton(
                                    icon = NexioIcons.Back,
                                    contentDescription = "返回",
                                    onClick = onBack,
                                    backdrop = pageBackdrop,
                                    backdropAlpha = bAlpha,
                                    shadowAlpha = sAlpha,
                                )
                            }
                            else -> null
                        },
                        endAction = endAction?.let { action ->
                            { bAlpha, sAlpha -> action(pageBackdrop, bAlpha, sAlpha) }
                        },
                    )
                }

                floatingOverlay(pageBackdrop)
            }
        }
    }
}
