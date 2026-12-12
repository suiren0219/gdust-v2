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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.lerp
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
import com.haooz.nexioui.material.NexioGlassStyle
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
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.glass.CustomizeFill
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.glass.SoftGlassStyle
import com.haooz.softglass.glass.ThemeFill
import com.haooz.softglass.glass.applySoftGlass
import com.haooz.softglass.glass.glassBlurRadiusForSigma
import com.haooz.softglass.liquidClear
import com.haooz.softglass.platform.isSoftGlassShaderAvailable
import com.haooz.softglass.platform.isRenderEffectSupported
import com.haooz.softglass.platform.isRuntimeShaderEffectSupported
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.ui.nexio.bottomBarClearance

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
    const val StackedWidthDp = 328f
    const val StackedFontScale = 1.3f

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

/** 保留旧入口；卡片外观统一交给配置驱动的表面引擎。 */
@Composable
internal fun Modifier.appCardSurface(
    cornerRadius: Dp,
    color: Color,
    protectWallpaperText: Boolean = true,
): Modifier = appCardSurface(cornerRadius, color, protectWallpaperText, null, null, null)

/** 统一解析七套卡片外观的表面基色，供实装卡片与工坊预览共用。 */
internal fun resolveCardSurfaceColors(
    base: Color,
    ds: Ds,
    style: AppMaterialStyle,
    tint: Color,
    canSampleGlass: Boolean,
): List<Color> = when (style) {
    AppMaterialStyle.TINTED_GLASS -> {
        // 先向中性净玻收敛再叠双色水彩，莫奈模式下不与主题底色打架发浑。
        val cleanBase = lerp(
            base,
            if (ds.isDark) Color(0xFF1B1E24) else Color(0xFFFCFDFF),
            if (canSampleGlass) 0.45f else 0.25f,
        )
        val neighbor = shiftHarmoniousHue(tint, 24f)
        listOf(
            tint.copy(alpha = if (ds.isDark) 0.16f else 0.11f).compositeOver(cleanBase),
            neighbor.copy(alpha = if (ds.isDark) 0.24f else 0.17f).compositeOver(cleanBase),
        )
    }
    AppMaterialStyle.CRYSTAL_RIM -> listOf(
        lerp(base, if (ds.isDark) Color(0xFF14181F) else Color(0xFFFBFCFF), 0.35f),
    )
    AppMaterialStyle.LIQUID -> listOf(
        lerp(base, lerp(if (ds.isDark) ds.inset else Color(0xFFFCFDFF), tint, 0.10f), 0.14f),
    )
    AppMaterialStyle.FROSTED -> listOf(
        lerp(base, if (ds.isDark) Color(0xFF282A2E) else Color(0xFFFDFDFE), 0.26f),
    )
    AppMaterialStyle.PAPER_FLAT -> listOf(
        // 高权重锚定温润纸感，开启莫奈时只由强调色条呼应主题而不染脏纸面。
        if (ds.isDark) lerp(base, Color(0xFF23211E), 0.80f)
        else lerp(base, Color(0xFFFAF6EE), 0.84f),
    )
    else -> listOf(base)
}

@Composable
internal fun Modifier.appCardSurface(
    cornerRadius: Dp,
    color: Color,
    protectWallpaperText: Boolean = true,
    accentStripColor: Color? = null,
    cardTintColor: Color? = null,
    styleOverride: CardAppearanceConfig? = null,
    extraForegrounds: List<Color> = emptyList(),
    accentStripWidth: Dp = 3.dp,
    accentStripInset: Dp = 4.dp,
): Modifier {
    val ds = LocalDs.current
    val cardConfig = styleOverride ?: LocalCardAppearance.current
    val style = cardConfig.style
    val base = color.compositeOver(ds.card).copy(alpha = 1f)
    val shape = remember(cornerRadius) { ContinuousRoundedRectangle(cornerRadius) }
    val wallpaperDim = LocalWallpaperState.current?.takeIf { it.bitmap != null }?.dim
    val glassBackdrop = LocalWallpaperBackdrop.current
    // 样卡不受全局 NexioMaterial 档位影响，可在同一画廊同时展示七套材质。
    val canSampleGlass = wallpaperDim != null && glassBackdrop != null &&
        style.usesBackdropBlur && isRenderEffectSupported()
    val canUseShader = canSampleGlass && style.usesGlassShader &&
        isSoftGlassShaderAvailable() && isRuntimeShaderEffectSupported()
    val tint = (cardTintColor ?: ds.accent).let { if (it == Color.Unspecified) ds.accent else it }
    val surfaceColors = remember(base, ds, style, tint, canSampleGlass) {
        resolveCardSurfaceColors(base, ds, style, tint, canSampleGlass)
    }
    // 用相同 alpha 保护整个渐变，两个端点与可选业务前景色均一步进入单层对比度护栏。
    val surfaceAlpha = remember(surfaceColors, ds, cardConfig, wallpaperDim, protectWallpaperText, canSampleGlass, extraForegrounds) {
        surfaceColors.maxOf {
            appCardSurfaceAlpha(it, ds, cardConfig, wallpaperDim, protectWallpaperText, canSampleGlass, extraForegrounds)
        }
    }
    val surfaceBrush = remember(surfaceColors, surfaceAlpha) {
        val colors = surfaceColors.map { it.copy(alpha = surfaceAlpha) }
        Brush.linearGradient(if (colors.size == 1) listOf(colors[0], colors[0]) else colors)
    }
    var surface = clip(shape)
    if (canSampleGlass) {
        val sigma = effectiveCardBlurSigma(cardConfig)
        val opticalStyle = remember(cardConfig, cornerRadius, sigma) {
            cardGlassStyle(cardConfig, cornerRadius, sigma)
        }
        val latestStyle = rememberUpdatedState(opticalStyle)
        val latestSigma = rememberUpdatedState(sigma)
        val latestShaderEnabled = rememberUpdatedState(canUseShader)
        val shapeBlock: () -> Shape = remember(shape) { { shape } }
        val latestSurfaceBrush = rememberUpdatedState(surfaceBrush)
        val onDrawSurface: DrawScope.() -> Unit = remember {
            { drawRect(latestSurfaceBrush.value) }
        }
        val effects: GlassEffectScope.() -> Unit = remember(cornerRadius) {
            {
                blur(glassBlurRadiusForSigma(latestSigma.value).coerceAtLeast(0f), TileMode.Mirror)
                padding = 0f
                if (latestShaderEnabled.value && isRuntimeShaderEffectSupported()) {
                    runtimeShaderEffect(
                        key = "GdustSoftGlassCard_${size.width.toInt()}x${size.height.toInt()}",
                        shaderString = SOFT_GLASS_LIVE_SHADER,
                        uniformShaderName = "content",
                    ) {
                        applySoftGlass(
                            style = latestStyle.value,
                            width = size.width,
                            height = size.height,
                            radiusPx = cornerRadius.toPx(),
                        )
                    }
                }
            }
        }
        surface = surface.drawBackdrop(
            backdrop = checkNotNull(glassBackdrop),
            shape = shapeBlock,
            shadow = null,
            effects = effects,
            onDrawSurface = onDrawSurface,
        )
    } else {
        surface = surface.background(surfaceBrush, shape)
    }
    val showRim = cardConfig.edgeRim && (wallpaperDim != null || style == AppMaterialStyle.CRYSTAL_RIM || style == AppMaterialStyle.TINTED_GLASS)
    surface = when {
        style == AppMaterialStyle.PAPER_FLAT -> surface.border(
            0.5.dp, ds.text.copy(alpha = if (ds.isDark) 0.09f else 0.06f), shape,
        )
        style == AppMaterialStyle.FROSTED && wallpaperDim != null -> surface.border(
            0.5.dp, Color.White.copy(alpha = if (ds.isDark) 0.10f else 0.28f), shape,
        )
        style == AppMaterialStyle.CRYSTAL_RIM && showRim -> surface.cardCrystalRim(shape, ds, tint)
        style.usesGlassShader && showRim -> {
            val isLiquid = style == AppMaterialStyle.LIQUID
            val highlight = remember(ds.isDark, style, tint) {
                val light = Color.White.copy(alpha = when {
                    isLiquid && ds.isDark -> 0.42f
                    isLiquid -> 0.70f
                    ds.isDark -> 0.24f
                    else -> 0.48f
                })
                Brush.linearGradient(listOf(
                    light,
                    when {
                        style.usesColorTint -> tint.copy(alpha = 0.28f)
                        isLiquid -> tint.copy(alpha = if (ds.isDark) 0.20f else 0.16f)
                        else -> light.copy(alpha = 0.05f)
                    },
                    Color.White.copy(alpha = if (isLiquid) (if (ds.isDark) 0.18f else 0.30f) else (if (ds.isDark) 0.08f else 0.18f)),
                ))
            }
            surface.border(if (isLiquid) 0.85.dp else 0.5.dp, highlight, shape)
        }
        else -> surface
    }
    return if (style.usesAccentStrip && accentStripColor != null && accentStripColor != Color.Unspecified) {
        surface.drawWithContent {
            drawContent()
            val stripWidth = minOf(accentStripWidth.toPx(), size.width)
            val verticalInset = minOf(12.dp.toPx(), size.height * 0.22f)
            val stripHeight = (size.height - verticalInset * 2f).coerceAtLeast(0f)
            if (stripWidth > 0f && stripHeight > 0f) {
                // 保持在连续圆角内侧且与正文留出舒展呼吸距，不改变正文内边距。
                val left = minOf(accentStripInset.toPx(), (size.width - stripWidth).coerceAtLeast(0f))
                drawRoundRect(
                    color = accentStripColor,
                    topLeft = Offset(left, verticalInset),
                    size = Size(stripWidth, stripHeight),
                    cornerRadius = CornerRadius(stripWidth / 2f),
                )
            }
        }
    } else surface
}

private fun shiftHarmoniousHue(color: Color, degrees: Float): Color {
    val argb = android.graphics.Color.argb(
        (color.alpha * 255).toInt(), (color.red * 255).toInt(),
        (color.green * 255).toInt(), (color.blue * 255).toInt(),
    )
    val hct = com.materialkolor.hct.Hct.fromInt(argb)
    return Color(com.materialkolor.hct.Hct.from((hct.hue + degrees) % 360.0, hct.chroma.coerceAtLeast(18.0), hct.tone).toInt())
}

private fun cardGlassStyle(config: CardAppearanceConfig, cornerRadius: Dp, sigma: Float): SoftGlassStyle {
    val crystal = config.style.usesCrystalRim
    val liquid = config.style == AppMaterialStyle.LIQUID
    val glass = NexioGlassStyle.copy(
        cornerRadius = cornerRadius,
        refractionScale = config.refraction.scale,
        smallBlurRadius = sigma,
        edgeWidth = NexioGlassStyle.edgeWidth * when {
            crystal -> 1.35f
            liquid -> 1.15f
            else -> 1f
        },
        edgeHighlight = config.edgeRim,
        lightIntensity = when {
            crystal -> 1.12f
            liquid -> 0.98f
            else -> 0.8f
        },
        lightOppositeIntensity = when {
            crystal -> 0.63f
            liquid -> 0.54f
            else -> 0.45f
        },
        lightAngleRange = 1.78f,
        edgeLightFalloff = 0.86f,
    )
    return if (liquid || crystal) {
        glass.copy(liquidRefraction = true).liquidClear()
    } else glass
}

/** 两层边缘均落在卡片内侧，保留连续曲率，无额外投影。 */
internal fun Modifier.cardCrystalRim(shape: Shape, ds: Ds, accent: Color = ds.accent): Modifier = drawWithContent {
    drawContent()
    val outer = Brush.linearGradient(
        0f to Color.White.copy(alpha = if (ds.isDark) 0.66f else 0.88f),
        0.28f to accent.copy(alpha = 0.44f),
        0.58f to Color.Transparent,
        1f to Color.White.copy(alpha = if (ds.isDark) 0.22f else 0.38f),
    )
    val outerWidth = 1.dp.toPx()
    inset(outerWidth / 2f) {
        drawOutline(shape.createOutline(size, layoutDirection, this), outer, style = Stroke(outerWidth))
    }
    val inner = Brush.linearGradient(
        0f to accent.copy(alpha = 0.26f),
        0.48f to Color.Transparent,
        1f to Color.White.copy(alpha = if (ds.isDark) 0.30f else 0.44f),
        start = Offset(size.width, 0f),
        end = Offset(0f, size.height),
    )
    val innerWidth = 0.5.dp.toPx()
    if (size.minDimension > outerWidth * 3f) inset(outerWidth * 1.5f) {
        drawOutline(shape.createOutline(size, layoutDirection, this), inner, style = Stroke(innerWidth))
    }
}

/** 保留旧位置参数与显式 content 调用，新增配置入口仍以 content 为尾随 lambda。 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AppUiTokens.CardCorner,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) = AppCard(modifier, cornerRadius, insideMargin, onClick, null, null, null, content)

/** 两态共享连续圆角与内边距；原生按压覆盖与内容保持同一轮廓。 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AppUiTokens.CardCorner,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    onClick: (() -> Unit)? = null,
    accentStripColor: Color? = null,
    cardTintColor: Color? = null,
    styleOverride: CardAppearanceConfig? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ds = LocalDs.current
    Card(
        onClick = onClick,
        modifier = modifier.appCardSurface(
            cornerRadius = cornerRadius,
            color = ds.card,
            accentStripColor = accentStripColor,
            cardTintColor = cardTintColor,
            styleOverride = styleOverride,
        ),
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
    val bottomPadding = if (hasBottomBar) bottomBarClearance(16.dp) else navBottom + 24.dp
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
                // 独立正文视口已在顶栏底边裁切，遮罩仅收口 8dp，不再向下侵占正文顶部控件 48dp。
                val topBarBlurHeight = topBarContentHeight + if (isolateTopBarContent) 8.dp else 48.dp
                val topBarSurface = remember(ds, hasWallpaper) {
                    if (hasWallpaper) ds.card.copy(alpha = wallpaperTopBarSurfaceAlpha(ds)) else Color.Transparent
                }
                val topBarScrim = remember(topBarSurface, topBarContentHeight, topBarBlurHeight) {
                    val color = topBarSurface
                    val hold = if (topBarBlurHeight > 0.dp) {
                        (topBarContentHeight.value / topBarBlurHeight.value).coerceIn(0f, 1f)
                    } else 1f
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
