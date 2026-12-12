package com.menglimi.gdust.v2.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.extended.Image
import com.haooz.nexioui.icon.extended.Info
import com.haooz.nexioui.icon.extended.Reset
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.slider.Slider
import com.haooz.nexioui.slider.SliderHapticEffect
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.platform.isRenderEffectSupported
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.ui.AppMaterialStyle
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.CardAppearanceConfig
import com.menglimi.gdust.v2.ui.CardRefractionLevel
import com.menglimi.gdust.v2.ui.CardTextColorMode
import com.menglimi.gdust.v2.ui.LocalCardAppearance
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.LocalPageActive
import com.menglimi.gdust.v2.ui.NexioPageScaffold
import com.menglimi.gdust.v2.ui.WallpaperState
import com.menglimi.gdust.v2.ui.appCardMaterialAlpha
import com.menglimi.gdust.v2.ui.appCardSurfaceAlpha
import com.menglimi.gdust.v2.ui.cardCrystalRim
import com.menglimi.gdust.v2.ui.effectiveCardBlurSigma
import com.menglimi.gdust.v2.ui.hasActiveWallpaper
import com.menglimi.gdust.v2.ui.readableSemanticText
import com.menglimi.gdust.v2.ui.rememberSurfaceBackdrop
import com.menglimi.gdust.v2.ui.resolveCardSurfaceColors
import com.menglimi.gdust.v2.ui.schedule.CourseColors
import com.menglimi.gdust.v2.ui.textContrast
import com.menglimi.gdust.v2.ui.wallpaperBackgrounds
import com.menglimi.gdust.v2.ui.wallpaperScrimColor
import com.menglimi.gdust.v2.ui.wallpaperTextSurface
import kotlin.math.roundToInt

internal fun mergeCardAppearanceDraft(
    current: CardAppearanceConfig,
    blurDraft: Float,
    blurDirty: Boolean,
    alphaDraft: Float,
    alphaDirty: Boolean,
): CardAppearanceConfig {
    if (!blurDirty && !alphaDirty) return current
    return current.copy(
        cardBlurPx = if (blurDirty) blurDraft.roundToInt().toFloat().coerceIn(
            CardAppearanceConfig.MIN_CARD_BLUR_PX,
            CardAppearanceConfig.MAX_CARD_BLUR_PX,
        ) else current.cardBlurPx,
        cardSurfaceAlpha = if (alphaDirty) ((alphaDraft * 100f).roundToInt() / 100f).coerceIn(
            CardAppearanceConfig.MIN_CARD_SURFACE_ALPHA,
            CardAppearanceConfig.MAX_CARD_SURFACE_ALPHA,
        ) else current.cardSurfaceAlpha,
    )
}

/**
 * 独立卡片外观工坊：紧凑顶栏 + 置顶实时预览舞台 + 横向可滑 7 套样卡条 + 按材质自适应折叠的光学滑杆。
 * 滑杆拖拽期间只更新本地连续浮点态驱动预览，抬手后落盘，避免截断手势状态机。
 */
@Composable
internal fun CardAppearanceScreen(
    config: CardAppearanceConfig,
    wallpaperState: WallpaperState?,
    monetEnabled: Boolean,
    onUpdate: (CardAppearanceConfig) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    onOpenWallpaper: (() -> Unit)? = null,
) {
    BackHandler(enabled = LocalPageActive.current) { onBack() }
    val pinned = LocalConfiguration.current.screenHeightDp >= 580 && LocalDensity.current.fontScale < 1.35f

    // 滑杆本地连续浮点态：拖动中途绝不回写 SharedPreferences，避免量化值反向触发 SliderMotion.syncValue 取消手势。
    var localBlur by remember { mutableFloatStateOf(config.cardBlurPx) }
    var localAlpha by remember { mutableFloatStateOf(config.cardSurfaceAlpha) }
    var draggingBlur by remember { mutableStateOf(false) }
    var draggingAlpha by remember { mutableStateOf(false) }
    LaunchedEffect(config.cardBlurPx) {
        if (!draggingBlur) localBlur = config.cardBlurPx
    }
    LaunchedEffect(config.cardSurfaceAlpha) {
        if (!draggingAlpha) localAlpha = config.cardSurfaceAlpha
    }

    val latestConfig = remember { mutableStateOf(config) }
    val latestOnUpdate = rememberUpdatedState(onUpdate)
    SideEffect { latestConfig.value = config }
    // SliderMotion 在惯性/吸附结束前可能被销毁；离页只提交尚未完成的字段。
    DisposableEffect(Unit) {
        onDispose {
            if (draggingBlur || draggingAlpha) {
                val current = latestConfig.value
                val next = mergeCardAppearanceDraft(current, localBlur, draggingBlur, localAlpha, draggingAlpha)
                draggingBlur = false
                draggingAlpha = false
                if (next != current) latestOnUpdate.value(next)
            }
        }
    }

    val liveConfig = remember(config, localBlur, localAlpha) {
        config.copy(cardBlurPx = localBlur, cardSurfaceAlpha = localAlpha)
    }

    fun applyConfigImmediate(next: CardAppearanceConfig) {
        draggingBlur = false
        draggingAlpha = false
        localBlur = next.cardBlurPx
        localAlpha = next.cardSurfaceAlpha
        latestConfig.value = next
        latestOnUpdate.value(next)
    }

    val onBlurDrag: (Float) -> Unit = { value ->
        draggingBlur = true
        localBlur = value
    }
    val onBlurFinish: () -> Unit = {
        if (draggingBlur) {
            val current = latestConfig.value
            val next = mergeCardAppearanceDraft(current, localBlur, true, localAlpha, false)
            draggingBlur = false
            localBlur = next.cardBlurPx
            latestConfig.value = next
            if (next != current) latestOnUpdate.value(next)
        }
    }
    val onAlphaDrag: (Float) -> Unit = { value ->
        draggingAlpha = true
        localAlpha = value
    }
    val onAlphaFinish: () -> Unit = {
        if (draggingAlpha) {
            val current = latestConfig.value
            val next = mergeCardAppearanceDraft(current, localBlur, false, localAlpha, true)
            draggingAlpha = false
            localAlpha = next.cardSurfaceAlpha
            latestConfig.value = next
            if (next != current) latestOnUpdate.value(next)
        }
    }
    val onResetAll: () -> Unit = {
        val defaults = CardAppearanceConfig()
        draggingBlur = false
        draggingAlpha = false
        localBlur = defaults.cardBlurPx
        localAlpha = defaults.cardSurfaceAlpha
        latestConfig.value = defaults
        onReset()
    }

    NexioPageScaffold(
        title = "卡片外观",
        showLargeTitle = false,
        onBack = onBack,
        modifier = Modifier.settingsEdgeBack(onBack),
        isolateTopBarContent = true,
    ) { scaffoldPadding, _, _ ->
        val pagePad = nexioPagePadding()
        if (pinned) {
            Column(Modifier.fillMaxSize().padding(top = scaffoldPadding.calculateTopPadding())) {
                Box(Modifier.fillMaxWidth().padding(horizontal = pagePad).padding(bottom = 10.dp)) {
                    CardAppearancePreview(
                        wallpaperState = wallpaperState,
                        config = liveConfig,
                        monetEnabled = monetEnabled,
                        compact = true,
                    )
                }
                SettingDivider()
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                        .overScrollVertical()
                        .scrollEndHaptic()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 6.dp, bottom = scaffoldPadding.calculateBottomPadding()),
                ) {
                    CardAppearanceControls(
                        config = config,
                        liveConfig = liveConfig,
                        wallpaperState = wallpaperState,
                        pagePad = pagePad,
                        onSelectStyle = { style -> applyConfigImmediate(config.switchingStyle(style)) },
                        onUpdateImmediate = ::applyConfigImmediate,
                        onBlurDrag = onBlurDrag,
                        onBlurFinish = onBlurFinish,
                        onAlphaDrag = onAlphaDrag,
                        onAlphaFinish = onAlphaFinish,
                        onRestorePreset = { applyConfigImmediate(config.switchingStyle(config.style)) },
                        onReset = onResetAll,
                        onOpenWallpaper = onOpenWallpaper,
                    )
                }
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .overScrollVertical()
                    .scrollEndHaptic()
                    .verticalScroll(rememberScrollState())
                    .padding(top = scaffoldPadding.calculateTopPadding(), bottom = scaffoldPadding.calculateBottomPadding()),
            ) {
                Box(Modifier.fillMaxWidth().padding(horizontal = pagePad).padding(bottom = 12.dp)) {
                    CardAppearancePreview(
                        wallpaperState = wallpaperState,
                        config = liveConfig,
                        monetEnabled = monetEnabled,
                        compact = false,
                    )
                }
                SettingDivider()
                Spacer(Modifier.height(6.dp))
                CardAppearanceControls(
                    config = config,
                    liveConfig = liveConfig,
                    wallpaperState = wallpaperState,
                    pagePad = pagePad,
                    onSelectStyle = { style -> applyConfigImmediate(config.switchingStyle(style)) },
                    onUpdateImmediate = ::applyConfigImmediate,
                    onBlurDrag = onBlurDrag,
                    onBlurFinish = onBlurFinish,
                    onAlphaDrag = onAlphaDrag,
                    onAlphaFinish = onAlphaFinish,
                    onRestorePreset = { applyConfigImmediate(config.switchingStyle(config.style)) },
                    onReset = onResetAll,
                    onOpenWallpaper = onOpenWallpaper,
                )
            }
        }
    }
}

@Composable
private fun CardAppearanceControls(
    config: CardAppearanceConfig,
    liveConfig: CardAppearanceConfig,
    wallpaperState: WallpaperState?,
    pagePad: Dp,
    onSelectStyle: (AppMaterialStyle) -> Unit,
    onUpdateImmediate: (CardAppearanceConfig) -> Unit,
    onBlurDrag: (Float) -> Unit,
    onBlurFinish: () -> Unit,
    onAlphaDrag: (Float) -> Unit,
    onAlphaFinish: () -> Unit,
    onRestorePreset: () -> Unit,
    onReset: () -> Unit,
    onOpenWallpaper: (() -> Unit)?,
) {
    val colors = NexioTheme.colorScheme
    val ds = LocalDs.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val backdrop = rememberSurfaceBackdrop(colors.surfaceContainerHigh)
    val style = liveConfig.style
    val blurOn = style.usesBackdropBlur
    val glassOn = style.usesGlassShader
    val isPreset = liveConfig.isPresetDefault()
    val isDefault = liveConfig == CardAppearanceConfig()

    SectionHeader("外观方案", Modifier.padding(horizontal = pagePad))
    AppearanceGallery(
        selectedStyle = style,
        wallpaperState = wallpaperState,
        contentPadding = PaddingValues(horizontal = pagePad),
        onSelect = onSelectStyle,
    )

    if (wallpaperState?.bitmap == null) {
        Spacer(Modifier.height(10.dp))
        NoWallpaperHintBanner(
            onOpenWallpaper = onOpenWallpaper,
            modifier = Modifier.padding(horizontal = pagePad),
        )
    }

    OpticalSectionHeader(
        showStatus = blurOn,
        isPresetDefault = isPreset,
        onRestorePreset = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onRestorePreset()
        },
        modifier = Modifier.padding(horizontal = pagePad),
    )

    Column(Modifier.fillMaxWidth().padding(horizontal = pagePad)) {
        AnimatedVisibility(
            visible = !blurOn,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            SettingsGroup {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = NexioIcons.Info,
                        contentDescription = null,
                        tint = ds.accentText,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (style == AppMaterialStyle.PAPER_FLAT) {
                            "暖纸轻卡采用温润低眩光实底与左侧强调色条，无需调节玻璃光学参数。"
                        } else {
                            "纯色无材质关闭玻璃采样与模糊以保持轻快省电，无需调节光学参数。"
                        },
                        style = NexioTheme.textStyles.footnote1,
                        color = colors.onSurfaceVariantSummary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = blurOn,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            val previewDim = wallpaperState?.dim ?: 0.20f
            val mappedAlpha = appCardMaterialAlpha(ds.isDark, liveConfig)
            val effectiveAlpha = remember(ds, liveConfig, previewDim) {
                appCardSurfaceAlpha(
                    base = ds.card,
                    ds = ds,
                    config = liveConfig,
                    wallpaperDim = previewDim,
                    protectWallpaperText = true,
                    canSampleGlass = true,
                )
            }
            val effectivePct = (effectiveAlpha * 100f).roundToInt()
            val guardLifted = effectiveAlpha > mappedAlpha + 0.015f

            SettingsGroup {
                AnimatedVisibility(
                    visible = glassOn,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "玻璃折射强度",
                                    Modifier.weight(1f),
                                    style = NexioTheme.textStyles.headline1,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.onSurface,
                                )
                                Text(
                                    liveConfig.refraction.label,
                                    style = NexioTheme.textStyles.body2,
                                    color = colors.onSurfaceVariantSummary,
                                )
                            }
                            RefractionPicker(
                                selected = liveConfig.refraction,
                                backdrop = backdrop,
                                onSelect = { onUpdateImmediate(config.copy(refraction = it)) },
                            )
                        }
                        SettingDivider()
                        SettingsPreference(
                            title = "玻璃倒角边光",
                            subtitle = "沿卡片轮廓呈现方向高光棱边",
                            switch = liveConfig.edgeRim,
                            onSwitch = { onUpdateImmediate(config.copy(edgeRim = it)) },
                        )
                        SettingDivider()
                    }
                }
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppearanceSlider(
                        title = "卡片模糊半径",
                        detail = "${liveConfig.cardBlurPx.roundToInt()} px",
                        value = liveConfig.cardBlurPx,
                        valueRange = CardAppearanceConfig.MIN_CARD_BLUR_PX..CardAppearanceConfig.MAX_CARD_BLUR_PX,
                        keyPoints = listOf(0f, 6f, 12f, 18f, 24f),
                        onValueChange = onBlurDrag,
                        onValueChangeFinished = onBlurFinish,
                    )
                    AppearanceSlider(
                        title = "卡片底衬不透明度",
                        detail = "${(liveConfig.cardSurfaceAlpha * 100f).roundToInt()}%",
                        value = liveConfig.cardSurfaceAlpha,
                        valueRange = CardAppearanceConfig.MIN_CARD_SURFACE_ALPHA..CardAppearanceConfig.MAX_CARD_SURFACE_ALPHA,
                        keyPoints = listOf(0.12f, 0.34f, 0.60f, 0.92f),
                        onValueChange = onAlphaDrag,
                        onValueChangeFinished = onAlphaFinish,
                    )
                    Text(
                        text = if (guardLifted) {
                            "数值越低背景穿透越明显；受可读性护栏保护，当前实际生效约 ${effectivePct}%。"
                        } else {
                            "数值越低背景穿透越明显，同时受对比度安全底线保护（当前实际生效约 ${effectivePct}%）。"
                        },
                        style = NexioTheme.textStyles.footnote1,
                        color = colors.onSurfaceVariantSummary,
                    )
                }
            }
        }

        SectionHeader("课表与默认")
        SettingsGroup {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "课表卡片文字配色",
                    style = NexioTheme.textStyles.headline1,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                )
                SettingsChoice(
                    options = CardTextColorMode.entries.map { it to it.label },
                    selected = liveConfig.courseTextColor,
                    onSelect = { onUpdateImmediate(config.copy(courseTextColor = it)) },
                )
            }
            SettingDivider()
            SettingsPreference(
                title = "恢复默认外观",
                subtitle = "还原为柔光玻璃及默认光学参数",
                detail = if (isDefault) "已是默认" else "重置",
                enabled = !isDefault,
                onClick = {
                    if (!isDefault) {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onReset()
                        Toast.makeText(context, "已恢复默认卡片外观", Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }
    }
}

@Composable
private fun NoWallpaperHintBanner(
    onOpenWallpaper: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = NexioTheme.colorScheme
    val ds = LocalDs.current
    val shape = remember { ContinuousRoundedRectangle(14.dp) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainer)
            .border(0.5.dp, colors.outline.copy(alpha = 0.22f), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = NexioIcons.Image,
            contentDescription = null,
            tint = ds.accentText,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = "未设壁纸时首页/课表保持主题实底，设壁纸后玻璃与模糊生效",
            style = NexioTheme.textStyles.footnote1,
            color = colors.onSurfaceVariantSummary,
            modifier = Modifier.weight(1f),
        )
        if (onOpenWallpaper != null) {
            Box(
                Modifier
                    .heightIn(min = 32.dp)
                    .clip(CircleShape)
                    .background(colors.primary.copy(alpha = 0.12f))
                    .clickable(role = Role.Button, onClick = onOpenWallpaper)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "去设壁纸",
                    style = NexioTheme.textStyles.footnote1,
                    fontWeight = FontWeight.Medium,
                    color = ds.accentText,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun OpticalSectionHeader(
    showStatus: Boolean,
    isPresetDefault: Boolean,
    onRestorePreset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ds = LocalDs.current
    val supportColor = nexioSupportingTextColor()
    val onWallpaper = hasActiveWallpaper()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = if (onWallpaper) 4.dp else 0.dp)
            .let { m -> if (showStatus) m.wallpaperTextSurface() else m },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmallTitle(
            text = "光学与材质微调",
            textColor = supportColor,
            insideMargin = PaddingValues(horizontal = AppUiTokens.TextInset, vertical = if (onWallpaper) 3.dp else 6.dp),
            modifier = Modifier
                .weight(1f)
                .let { m -> if (!showStatus) m.wallpaperTextSurface() else m }
                .semantics { heading() },
        )
        if (showStatus) {
            if (isPresetDefault) {
                Text(
                    text = "预设推荐",
                    style = NexioTheme.textStyles.footnote1,
                    color = supportColor,
                    maxLines = 1,
                    modifier = Modifier.padding(end = AppUiTokens.TextInset),
                )
            } else {
                Row(
                    modifier = Modifier.padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "已自定义",
                        style = NexioTheme.textStyles.footnote1,
                        color = supportColor,
                        maxLines = 1,
                    )
                    Row(
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .clip(CircleShape)
                            .background(NexioTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .clickable(role = Role.Button, onClick = onRestorePreset)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = NexioIcons.Reset,
                            contentDescription = null,
                            tint = ds.accentText,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "还原预设推荐",
                            style = NexioTheme.textStyles.footnote2,
                            fontWeight = FontWeight.Medium,
                            color = ds.accentText,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RefractionPicker(
    selected: CardRefractionLevel,
    backdrop: GlassBackdrop,
    onSelect: (CardRefractionLevel) -> Unit,
) {
    val options = remember { CardRefractionLevel.entries.map { it to it.label } }
    SettingsAdaptiveLayout { stacked ->
        if (!stacked && LocalDensity.current.fontScale <= 1.15f) {
            SegmentedChoice(options = options, selected = selected, onSelect = onSelect, backdrop = backdrop)
        } else {
            AppearanceChoices(options = options, selected = selected, onSelect = onSelect)
        }
    }
}

/** 预览只绘制局部背景与材质，不读取页面 backdrop，也不把卡片录入采样源。 */
@Composable
internal fun CardAppearancePreview(
    wallpaperState: WallpaperState?,
    config: CardAppearanceConfig = LocalCardAppearance.current,
    monetEnabled: Boolean = false,
    compact: Boolean = false,
) {
    val colors = NexioTheme.colorScheme
    val ds = LocalDs.current
    val hasWallpaper = wallpaperState?.bitmap != null
    var schedule by rememberSaveable { mutableStateOf(false) }
    var useAuroraScene by rememberSaveable(hasWallpaper) { mutableStateOf(false) }
    val activeWallpaper = if (useAuroraScene) null else wallpaperState
    val stageBackdrop = rememberSurfaceBackdrop(colors.surfaceContainerHigh)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SegmentedChoice(
                options = listOf(false to "今日卡", true to "课表卡"),
                selected = schedule,
                onSelect = { schedule = it },
                modifier = Modifier.weight(1f),
                backdrop = stageBackdrop,
            )
            if (hasWallpaper) {
                val label = if (useAuroraScene) "极光演示" else "当前壁纸"
                val toggleBg = if (useAuroraScene) colors.surfaceContainerHigh else colors.primary.copy(alpha = 0.14f)
                val toggleText = if (useAuroraScene) colors.onSurface else colors.onPrimaryContainer
                Box(
                    Modifier
                        .heightIn(min = 44.dp)
                        .clip(CircleShape)
                        .background(toggleBg)
                        .border(0.5.dp, colors.outline.copy(alpha = 0.25f), CircleShape)
                        .selectable(
                            selected = !useAuroraScene,
                            role = Role.Switch,
                            onClick = { useAuroraScene = !useAuroraScene },
                        )
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = NexioTheme.textStyles.footnote1, fontWeight = FontWeight.Medium, color = toggleText)
                }
            }
        }
        AppearanceScene(
            wallpaperState = activeWallpaper,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (compact) Modifier.height(156.dp) else Modifier)
                .border(0.5.dp, colors.outline.copy(alpha = 0.25f), ContinuousRoundedRectangle(20.dp)),
        ) { scene ->
            if (compact) {
                if (schedule) {
                    Column(
                        Modifier.fillMaxSize().padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val courses = listOf("高等数学", "大学英语", "程序设计", "大学物理")
                        courses.chunked(2).forEachIndexed { row, names ->
                            Row(
                                Modifier.weight(1f).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                names.forEachIndexed { column, name ->
                                    AppearancePreviewSurface(
                                        config, scene, CourseColors.tint(name), course = true,
                                        compact = true,
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                    ) { text, sub ->
                                        Text(name, style = NexioTheme.textStyles.body2, fontWeight = FontWeight.Medium,
                                            color = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (row == 0) "08:30 · A20${column + 1}" else "10:25 · B30${column + 1}",
                                            style = NexioTheme.textStyles.footnote2, color = sub,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        Modifier.fillMaxSize().padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppearancePreviewSurface(
                            config, scene, colors.primary, course = false, compact = true,
                            modifier = Modifier.weight(1.22f).fillMaxHeight(),
                        ) { text, sub ->
                            Text("今日课程", style = NexioTheme.textStyles.footnote2, color = sub)
                            Spacer(Modifier.weight(1f))
                            Text("高等数学", style = NexioTheme.textStyles.headline1, fontWeight = FontWeight.SemiBold,
                                color = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("08:30–10:05 · A201", style = NexioTheme.textStyles.footnote2, color = sub,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        AppearancePreviewSurface(
                            config, scene, ds.success, course = false, compact = true,
                            modifier = Modifier.weight(0.88f).fillMaxHeight(),
                        ) { text, sub ->
                            Text("宿舍电费", style = NexioTheme.textStyles.footnote2, color = sub)
                            Spacer(Modifier.weight(1f))
                            Text("26.8", style = NexioTheme.textStyles.title3, fontWeight = FontWeight.SemiBold,
                                color = text, maxLines = 1)
                            Text("余量充足", style = NexioTheme.textStyles.footnote2, color = sub, maxLines = 1)
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (schedule) {
                        val courses = listOf("高等数学", "大学英语", "程序设计", "大学物理")
                        courses.chunked(2).forEachIndexed { row, names ->
                            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                names.forEachIndexed { column, name ->
                                    AppearancePreviewSurface(
                                        config, scene, CourseColors.tint(name), course = true,
                                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 100.dp),
                                    ) { text, sub ->
                                        Text(name, style = NexioTheme.textStyles.body2, fontWeight = FontWeight.Medium, color = text)
                                        Text(if (row == 0) "08:30–10:05" else "10:25–12:00",
                                            style = NexioTheme.textStyles.footnote2, color = sub)
                                        Text("${if (column == 0) "周一" else "周二"} · A${row + 2}01",
                                            style = NexioTheme.textStyles.footnote2, color = sub)
                                    }
                                }
                            }
                        }
                    } else {
                        AppearancePreviewSurface(config, scene, colors.primary, course = false) { text, sub ->
                            Text("今日课程", style = NexioTheme.textStyles.footnote1, color = sub)
                            Text("高等数学", style = NexioTheme.textStyles.headline1, fontWeight = FontWeight.Medium, color = text)
                            Text("08:30–10:05 · A201", style = NexioTheme.textStyles.footnote1, color = sub)
                        }
                        AppearancePreviewSurface(config, scene, ds.success, course = false) { text, sub ->
                            Text("宿舍电费", style = NexioTheme.textStyles.footnote1, color = sub)
                            Text("26.8 kWh", style = NexioTheme.textStyles.title3, fontWeight = FontWeight.Medium, color = text)
                            Text("剩余电量 · 示例数据", style = NexioTheme.textStyles.footnote1, color = sub)
                        }
                    }
                }
            }
        }
        val bgDesc = if (activeWallpaper?.bitmap != null) "当前壁纸" else "极光演示"
        val monetDesc = if (monetEnabled) " · 莫奈联动" else ""
        Text(
            "${config.style.label} · ${bgDesc}$monetDesc",
            style = NexioTheme.textStyles.footnote1,
            color = colors.onSurfaceVariantSummary,
        )
    }
}

/** 7 套外观横向可滑样卡条：每张缩略预览一律按 presetDefaults(style) 渲染，不受用户光学滑杆污染。 */
@Composable
private fun AppearanceGallery(
    selectedStyle: AppMaterialStyle,
    wallpaperState: WallpaperState?,
    contentPadding: PaddingValues,
    onSelect: (AppMaterialStyle) -> Unit,
) {
    val colors = NexioTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale
    val cardWidth = maxOf(116.dp, (116f * fontScale.coerceAtMost(1.25f)).dp)
    val listState = rememberLazyListState()

    LaunchedEffect(selectedStyle) {
        val index = AppMaterialStyle.entries.indexOf(selectedStyle)
        if (index >= 0) {
            val visible = listState.layoutInfo.visibleItemsInfo
            val targetInfo = visible.firstOrNull { it.index == index }
            val fullyVisible = targetInfo != null &&
                targetInfo.offset >= listState.layoutInfo.viewportStartOffset &&
                targetInfo.offset + targetInfo.size <= listState.layoutInfo.viewportEndOffset
            if (!fullyVisible) {
                listState.animateScrollToItem(index)
            }
        }
    }

    LazyRow(
        state = listState,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().selectableGroup(),
    ) {
        items(AppMaterialStyle.entries, key = { it.key }) { style ->
            val selected = style == selectedStyle
            val presetConfig = remember(style) { CardAppearanceConfig.presetDefaults(style) }
            val shape = remember { ContinuousRoundedRectangle(16.dp) }
            val borderModifier = if (selected) {
                Modifier.border(2.dp, colors.primary, shape)
            } else {
                Modifier.border(0.5.dp, colors.outline.copy(alpha = 0.24f), shape)
            }
            Column(
                Modifier
                    .width(cardWidth)
                    .clip(shape)
                    .background(colors.surfaceContainer)
                    .then(borderModifier)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = {
                        if (!selected) {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onSelect(style)
                        }
                    })
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.fillMaxWidth()) {
                    AppearanceScene(
                        wallpaperState = wallpaperState,
                        cornerRadius = 12.dp,
                        modifier = Modifier.fillMaxWidth().height(68.dp),
                    ) { scene ->
                        AppearancePreviewSurface(
                            config = presetConfig,
                            scene = scene,
                            accent = colors.primary,
                            course = false,
                            thumbnail = true,
                            modifier = Modifier.fillMaxSize().padding(8.dp),
                        ) { text, sub ->
                            Box(Modifier.fillMaxWidth(0.58f).height(4.dp).background(text.copy(alpha = 0.72f), CircleShape))
                            Box(Modifier.fillMaxWidth(0.84f).height(3.5.dp).background(sub.copy(alpha = 0.48f), CircleShape))
                            Box(Modifier.fillMaxWidth(0.44f).height(3.5.dp).background(sub.copy(alpha = 0.36f), CircleShape))
                        }
                    }
                    if (selected) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(20.dp)
                                .background(colors.primary, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                NexioIcons.Basic.Check,
                                contentDescription = null,
                                tint = colors.onPrimary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
                Text(
                    style.label,
                    style = NexioTheme.textStyles.body2,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    style.galleryTag(),
                    style = NexioTheme.textStyles.footnote2,
                    color = colors.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun AppMaterialStyle.galleryTag(): String = when (this) {
    AppMaterialStyle.SOFT -> "柔和折射 · 边光"
    AppMaterialStyle.LIQUID -> "清透流动 · 镜面"
    AppMaterialStyle.FROSTED -> "高频雾面 · 纯净"
    AppMaterialStyle.TINTED_GLASS -> "双色晕染 · 水彩"
    AppMaterialStyle.CRYSTAL_RIM -> "极透晶体 · 双棱"
    AppMaterialStyle.PAPER_FLAT -> "温润暖纸 · 色条"
    AppMaterialStyle.NONE -> "纯正实底 · 省电"
}

@Composable
private fun <T> AppearanceChoices(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val colors = NexioTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    FlowRow(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            val chosen = value == selected
            Button(
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.Confirm); onSelect(value) },
                modifier = Modifier.heightIn(min = 44.dp).semantics {
                    this.contentDescription = label
                    this.selected = chosen
                    this.role = Role.RadioButton
                },
                minHeight = 44.dp, cornerRadius = 100.dp,
                insideMargin = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(
                    color = if (chosen) colors.primary else colors.surfaceContainerHigh,
                    contentColor = if (chosen) colors.onPrimary else colors.onSurface,
                ),
            ) {
                Text(
                    label,
                    style = NexioTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    color = if (chosen) colors.onPrimary else colors.onSurface,
                )
            }
        }
    }
}

@Composable
private fun AppearanceSlider(
    title: String,
    detail: String,
    value: Float,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float>,
    keyPoints: List<Float>,
    discrete: Boolean = false,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val colors = NexioTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SettingsAdaptiveLayout { stacked ->
            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        title,
                        style = NexioTheme.textStyles.headline1,
                        fontWeight = FontWeight.Medium,
                        color = if (enabled) colors.onSurface else colors.disabledOnSurface,
                    )
                    Text(detail, style = NexioTheme.textStyles.body2, color = colors.onSurfaceVariantSummary)
                }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        title,
                        Modifier.weight(1f),
                        style = NexioTheme.textStyles.headline1,
                        fontWeight = FontWeight.Medium,
                        color = if (enabled) colors.onSurface else colors.disabledOnSurface,
                    )
                    Text(detail, style = NexioTheme.textStyles.body2, color = colors.onSurfaceVariantSummary)
                }
            }
        }
        Slider(
            value = value.coerceIn(valueRange),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = title },
            valueRange = valueRange,
            showKeyPoints = true,
            keyPoints = keyPoints,
            settleToKeyPoints = discrete,
            hapticEffect = SliderHapticEffect.Step,
        )
    }
}

@Stable
private class AppearanceSceneState(val bitmap: ImageBitmap?, val dim: Float, val blurPx: Float) {
    var coordinates by mutableStateOf<LayoutCoordinates?>(null)
    var size by mutableStateOf(IntSize.Zero)
}

@Composable
private fun AppearanceScene(
    wallpaperState: WallpaperState?,
    modifier: Modifier,
    cornerRadius: Dp = 20.dp,
    content: @Composable (AppearanceSceneState) -> Unit,
) {
    val bitmap = wallpaperState?.bitmap
    val dim = wallpaperState?.dim ?: 0.20f
    val density = LocalDensity.current
    val blurPx = if (bitmap != null) with(density) { (wallpaperState.blur.coerceIn(0f, 40f)).dp.toPx() } else 0f
    val scene = remember(bitmap, dim, blurPx) { AppearanceSceneState(bitmap, dim, blurPx) }
    val dark = NexioTheme.isDark
    val clipShape = remember(cornerRadius) { ContinuousRoundedRectangle(cornerRadius) }
    Box(modifier.clip(clipShape).onGloballyPositioned {
        scene.coordinates = it
        scene.size = it.size
    }) {
        Canvas(Modifier.matchParentSize().graphicsLayer {
            renderEffect = if (blurPx > 0f && isRenderEffectSupported()) BlurEffect(blurPx, blurPx, TileMode.Clamp) else null
        }) {
            drawAppearanceBackground(bitmap, IntSize(size.width.roundToInt(), size.height.roundToInt()), dark, dim)
        }
        content(scene)
    }
}

/** 演示极光底板色集中于此；卡片表面与正文均复用实装引擎与 Nexio 语义色。 */
private object AppearanceDemoColors {
    val Aurora = listOf(Color(0xFF9ACCEC), Color(0xFF6D9FD4), Color(0xFF9E92DF), Color(0xFFE7B6CD))
    val Mint = Color(0xFF68D8C6)
    val Lavender = Color(0xFF8C80DA)
}

private fun DrawScope.drawAppearanceBackground(bitmap: ImageBitmap?, sceneSize: IntSize, dark: Boolean, dim: Float) {
    if (sceneSize.width <= 0 || sceneSize.height <= 0) return
    val extent = Size(sceneSize.width.toFloat(), sceneSize.height.toFloat())
    if (bitmap != null) {
        val scale = maxOf(extent.width / bitmap.width, extent.height / bitmap.height)
        val imageSize = IntSize((bitmap.width * scale).roundToInt(), (bitmap.height * scale).roundToInt())
        drawImage(
            bitmap,
            dstSize = imageSize,
            dstOffset = IntOffset((sceneSize.width - imageSize.width) / 2, (sceneSize.height - imageSize.height) / 2),
        )
    } else {
        drawRect(Brush.linearGradient(AppearanceDemoColors.Aurora, end = Offset(extent.width, extent.height)), size = extent)
        drawRect(
            Brush.radialGradient(
                listOf(AppearanceDemoColors.Mint, Color.Transparent),
                center = Offset(extent.width * 0.18f, extent.height * 0.30f),
                radius = extent.maxDimension * 0.72f,
            ),
            size = extent,
        )
        drawRect(
            Brush.radialGradient(
                listOf(AppearanceDemoColors.Lavender, Color.Transparent),
                center = Offset(extent.width * 0.86f, extent.height * 0.78f),
                radius = extent.maxDimension * 0.65f,
            ),
            size = extent,
        )
        for (index in 0..4) {
            drawLine(
                Color.White.copy(alpha = 0.24f),
                Offset(extent.width * (index * 0.23f - 0.2f), 0f),
                Offset(extent.width * (index * 0.23f + 0.6f), extent.height),
                strokeWidth = 2.5.dp.toPx(),
            )
        }
    }
    drawRect(wallpaperScrimColor(dark, dim), size = extent)
}

@Composable
private fun AppearancePreviewSurface(
    config: CardAppearanceConfig,
    scene: AppearanceSceneState,
    accent: Color,
    course: Boolean,
    compact: Boolean = false,
    thumbnail: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(text: Color, secondary: Color) -> Unit,
) {
    val colors = NexioTheme.colorScheme
    val ds = LocalDs.current
    val dark = NexioTheme.isDark
    val style = config.style
    val cornerRadius: Dp = if (thumbnail) 10.dp else 18.dp
    val shape = remember(cornerRadius) { ContinuousRoundedRectangle(cornerRadius) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val rawBase = if (course) {
        accent.copy(alpha = if (dark) 0.16f else 0.09f).compositeOver(colors.surfaceContainer)
    } else {
        colors.surfaceContainer
    }
    val surfaceColors = remember(rawBase, ds, style, accent) {
        resolveCardSurfaceColors(rawBase, ds, style, accent, canSampleGlass = style.usesBackdropBlur)
    }
    val text = remember(surfaceColors, accent, course, config.courseTextColor, colors.onSurface) {
        readableSemanticText(
            if (course && config.courseTextColor == CardTextColorMode.COLORFUL) accent else colors.onSurface,
            surfaceColors,
            minRatio = 6f,
        )
    }
    val secondary = remember(surfaceColors, text, course, colors.onSurfaceVariantSummary) {
        readableSemanticText(if (course) text else colors.onSurfaceVariantSummary, surfaceColors, minRatio = 6f)
    }
    val alpha = remember(surfaceColors, text, secondary, config, dark, scene.dim) {
        if (!style.usesBackdropBlur) 1f else {
            val requested = appCardMaterialAlpha(dark, config)
            surfaceColors.maxOf { color ->
                previewSurfaceAlpha(style, color, listOf(text, secondary), requested, dark, scene.dim)
            }
        }
    }
    val surfaceBrush = remember(surfaceColors, alpha) {
        val tinted = surfaceColors.map { it.copy(alpha = alpha) }
        Brush.linearGradient(if (tinted.size == 1) listOf(tinted[0], tinted[0]) else tinted)
    }
    val blur = effectiveCardBlurSigma(config)
    val refraction = if (style.usesGlassShader) config.refraction.scale else 0f
    val innerPad = if (thumbnail) 7.dp else if (compact) 11.dp else 14.dp
    val startPad = innerPad + if (style.usesAccentStrip) 5.dp else 0.dp
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .onGloballyPositioned { child ->
                scene.coordinates?.takeIf { it.isAttached && child.isAttached }?.let {
                    origin = it.localPositionOf(child, Offset.Zero)
                }
            },
    ) {
        if (style.usesBackdropBlur) {
            Canvas(Modifier.matchParentSize().graphicsLayer {
                renderEffect = if (blur > 0f && isRenderEffectSupported()) BlurEffect(blur, blur, TileMode.Clamp) else null
            }) {
                withTransform({ scale(1f + refraction * 0.045f, 1f + refraction * 0.045f, center) }) {
                    translate(-origin.x + refraction * 2.5.dp.toPx(), -origin.y - refraction * 2.5.dp.toPx()) {
                        drawAppearanceBackground(scene.bitmap, scene.size, dark, scene.dim)
                    }
                }
            }
        }
        Box(Modifier.matchParentSize().background(surfaceBrush))
        Canvas(Modifier.matchParentSize()) {
            when (style) {
                AppMaterialStyle.LIQUID -> {
                    // 液态镜面光带，一眼区别于柔光和磨砂。
                    drawRect(
                        Brush.linearGradient(
                            0f to Color.White.copy(alpha = if (dark) 0.14f else 0.30f),
                            0.38f to Color.Transparent,
                            0.72f to accent.copy(alpha = 0.10f * refraction.coerceAtLeast(0.5f)),
                            1f to Color.White.copy(alpha = if (dark) 0.10f else 0.22f),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height),
                        ),
                    )
                }
                AppMaterialStyle.FROSTED -> {
                    drawRect(Color.White.copy(alpha = if (dark) 0.04f else 0.12f))
                }
                AppMaterialStyle.PAPER_FLAT -> {
                    val stripW = 3.dp.toPx()
                    val vInset = minOf(if (thumbnail) 8.dp.toPx() else 12.dp.toPx(), size.height * 0.22f)
                    val h = (size.height - vInset * 2f).coerceAtLeast(0f)
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(4.dp.toPx(), vInset),
                        size = Size(stripW, h),
                        cornerRadius = CornerRadius(stripW / 2f),
                    )
                }
                else -> if (style.usesGlassShader) {
                    drawRect(
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.06f + refraction * 0.03f),
                                Color.Transparent,
                                accent.copy(alpha = refraction * 0.03f),
                            ),
                        ),
                    )
                }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (compact) Modifier.fillMaxHeight() else Modifier)
                .padding(start = startPad, end = innerPad, top = innerPad, bottom = innerPad),
            verticalArrangement = Arrangement.spacedBy(if (thumbnail) 3.dp else if (compact) 4.dp else 6.dp),
        ) {
            content(text, secondary)
        }
        when {
            style == AppMaterialStyle.PAPER_FLAT -> Box(
                Modifier.matchParentSize().border(0.5.dp, colors.onSurface.copy(alpha = if (dark) 0.10f else 0.07f), shape),
            )
            style == AppMaterialStyle.FROSTED -> Box(
                Modifier.matchParentSize().border(0.5.dp, Color.White.copy(alpha = if (dark) 0.10f else 0.26f), shape),
            )
            style.usesCrystalRim && config.edgeRim -> Box(
                Modifier.matchParentSize().cardCrystalRim(shape, ds, accent),
            )
            style.usesGlassShader && config.edgeRim -> {
                val isLiquid = style == AppMaterialStyle.LIQUID
                val outerWidth = if (isLiquid) 0.85.dp else 0.5.dp
                val light = Color.White.copy(
                    alpha = when {
                        isLiquid && dark -> 0.42f
                        isLiquid -> 0.70f
                        dark -> 0.24f
                        else -> 0.48f
                    },
                )
                Box(
                    Modifier.matchParentSize().border(
                        width = outerWidth,
                        brush = Brush.linearGradient(
                            listOf(
                                light,
                                when {
                                    style.usesColorTint -> accent.copy(alpha = 0.28f)
                                    isLiquid -> accent.copy(alpha = if (dark) 0.20f else 0.16f)
                                    else -> light.copy(alpha = 0.05f)
                                },
                                Color.White.copy(alpha = if (isLiquid) (if (dark) 0.18f else 0.30f) else (if (dark) 0.08f else 0.18f)),
                            ),
                        ),
                        shape = shape,
                    ),
                )
            }
        }
    }
}

private fun previewSurfaceAlpha(
    style: AppMaterialStyle,
    base: Color,
    foregrounds: List<Color>,
    requested: Float,
    dark: Boolean,
    dim: Float,
): Float {
    if (!style.usesBackdropBlur) return 1f
    val effDim = if (style.usesGlassShader) (dim * 0.75f).coerceAtLeast(0f) else dim
    val backgrounds = wallpaperBackgrounds(dark, effDim)
    fun readable(alpha: Float) = backgrounds.all { backdrop ->
        val surface = base.copy(alpha = alpha).compositeOver(backdrop)
        foregrounds.all { textContrast(it, surface) >= 4.6f }
    }
    var low = requested.coerceIn(0.06f, 0.98f)
    if (readable(low)) return low
    var high = 1f
    repeat(12) {
        val middle = (low + high) / 2
        if (readable(middle)) high = middle else low = middle
    }
    return high
}
