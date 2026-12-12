package com.menglimi.gdust.v2.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.slider.Slider
import com.haooz.nexioui.slider.SliderHapticEffect
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.softglass.platform.isRenderEffectSupported
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.ui.AppMaterialStyle
import com.menglimi.gdust.v2.ui.CardAppearanceConfig
import com.menglimi.gdust.v2.ui.CardRefractionLevel
import com.menglimi.gdust.v2.ui.CardTextColorMode
import com.menglimi.gdust.v2.ui.LocalCardAppearance
import com.menglimi.gdust.v2.ui.WallpaperState
import com.menglimi.gdust.v2.ui.readableSemanticText
import com.menglimi.gdust.v2.ui.schedule.CourseColors
import com.menglimi.gdust.v2.ui.textContrast
import com.menglimi.gdust.v2.ui.wallpaperBackgrounds
import com.menglimi.gdust.v2.ui.wallpaperScrimColor
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
internal fun CardAppearanceEditor(
    config: CardAppearanceConfig,
    wallpaperState: WallpaperState?,
    onUpdate: (CardAppearanceConfig) -> Unit,
    onReset: () -> Unit,
) {
    val colors = NexioTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var current by remember(config) { mutableStateOf(config) }
    var showOptics by rememberSaveable { mutableStateOf(true) }
    val update: (CardAppearanceConfig) -> Unit = { current = it; onUpdate(it) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CardAppearancePreview(config = current, wallpaperState = wallpaperState)
        AppearanceSectionTitle("选择卡片外观")
        AppearanceGallery(current, wallpaperState) { style -> update(current.copy(style = style)) }
        Text(current.style.summary, style = NexioTheme.textStyles.footnote1,
            color = colors.onSurfaceVariantSummary)
        SettingsPreference(
            title = "光学与卡片微调",
            subtitle = if (showOptics) "点按收起 · 参数即时保存" else "折射、边光、模糊、底衬与文字",
            onClick = { showOptics = !showOptics },
        )
        CardExpand(visible = showOptics) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CardExpand(visible = current.style.usesGlassShader) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppearanceSlider(
                            title = "玻璃折射强度", detail = current.refraction.label,
                            value = current.refraction.ordinal.toFloat(), valueRange = 0f..4f,
                            keyPoints = listOf(0f, 1f, 2f, 3f, 4f), discrete = true,
                            onValueChange = {
                                update(current.copy(refraction = CardRefractionLevel.entries[it.roundToInt().coerceIn(0, 4)]))
                            },
                        )
                        Text(CardRefractionLevel.entries.joinToString(" / ") { it.label },
                            style = NexioTheme.textStyles.footnote1, color = colors.onSurfaceVariantSummary)
                        SettingsPreference(
                            title = "玻璃倒角边光", subtitle = "沿卡片边缘呈现方向高光",
                            switch = current.edgeRim, onSwitch = { update(current.copy(edgeRim = it)) },
                        )
                    }
                }
                if (!current.style.usesGlassShader) {
                    Text("${current.style.label}不使用折射与倒角边光。切回玻璃方案时保留原有参数。",
                        style = NexioTheme.textStyles.footnote1, color = colors.onSurfaceVariantSummary)
                }
                CardExpand(visible = current.style.usesBackdropBlur) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppearanceSlider(
                            title = "卡片模糊半径", detail = "${current.cardBlurPx.roundToInt()} px",
                            value = current.cardBlurPx,
                            valueRange = CardAppearanceConfig.MIN_CARD_BLUR_PX..CardAppearanceConfig.MAX_CARD_BLUR_PX,
                            keyPoints = listOf(0f, 6f, 12f, 18f, 24f),
                            onValueChange = { update(current.copy(cardBlurPx = it.roundToInt().toFloat())) },
                        )
                        AppearanceSlider(
                            title = "卡片底衬通透度", detail = "${(current.cardSurfaceAlpha * 100).roundToInt()}% 底衬",
                            value = current.cardSurfaceAlpha,
                            valueRange = CardAppearanceConfig.MIN_CARD_SURFACE_ALPHA..CardAppearanceConfig.MAX_CARD_SURFACE_ALPHA,
                            keyPoints = listOf(0.12f, 0.34f, 0.60f, 0.92f),
                            onValueChange = { update(current.copy(cardSurfaceAlpha = (it * 100).roundToInt() / 100f)) },
                        )
                        Text("底衬 12%–92%：数值越低越通透。实际效果受文字对比度安全底线保护，必要时会增强底衬。",
                            style = NexioTheme.textStyles.footnote1, color = colors.onSurfaceVariantSummary)
                    }
                }
                if (!current.style.usesBackdropBlur) {
                    Text("当前使用实底卡片，模糊与通透度不参与渲染。",
                        style = NexioTheme.textStyles.footnote1, color = colors.onSurfaceVariantSummary)
                }
                AppearanceSectionTitle("课表卡片文字配色")
                AppearanceChoices(
                    options = CardTextColorMode.entries.map { it to it.label },
                    selected = current.courseTextColor,
                    onSelect = { update(current.copy(courseTextColor = it)) },
                )
            }
        }
        SettingActionText(
            text = "恢复默认外观", modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                current = CardAppearanceConfig()
                onReset()
            },
        )
    }
}

/** 预览只绘制局部背景与材质，不读取页面 backdrop，也不把卡片录入采样源。 */
@Composable
internal fun CardAppearancePreview(
    wallpaperState: WallpaperState?,
    config: CardAppearanceConfig = LocalCardAppearance.current,
) {
    val colors = NexioTheme.colorScheme
    var schedule by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppearanceChoices(listOf(false to "今日卡", true to "课表卡"), schedule, { schedule = it })
        AppearanceScene(wallpaperState, Modifier.fillMaxWidth()) { scene ->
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
                    AppearancePreviewSurface(config, scene, colors.primary, course = false) { text, sub ->
                        Text("宿舍电费", style = NexioTheme.textStyles.footnote1, color = sub)
                        Text("26.8 kWh", style = NexioTheme.textStyles.title3, fontWeight = FontWeight.Medium, color = text)
                        Text("剩余电量 · 示例数据", style = NexioTheme.textStyles.footnote1, color = sub)
                    }
                }
            }
        }
        Text("${config.style.label} · ${if (wallpaperState?.bitmap != null) "当前壁纸" else "极光演示背景"} · 实时示意",
            style = NexioTheme.textStyles.footnote1, color = colors.onSurfaceVariantSummary)
    }
}

@Composable
private fun AppearanceGallery(
    config: CardAppearanceConfig,
    wallpaperState: WallpaperState?,
    onSelect: (AppMaterialStyle) -> Unit,
) {
    val colors = NexioTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val columns = if (maxWidth.value >= 270f * fontScale) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppMaterialStyle.entries.chunked(columns).forEach { styles ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    styles.forEach { style ->
                        val selected = style == config.style
                        val shape = ContinuousRoundedRectangle(20.dp)
                        Column(
                            Modifier.weight(1f).fillMaxHeight().heightIn(min = 172.dp)
                                .clip(shape).background(colors.surfaceContainerHigh)
                                .then(if (selected) Modifier.border(2.dp, colors.primary, shape) else Modifier)
                                .selectable(selected = selected, role = Role.RadioButton, onClick = {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        onSelect(style)
                                    }
                                }).padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.fillMaxWidth()) {
                                AppearanceScene(wallpaperState, Modifier.fillMaxWidth().height(86.dp)) { scene ->
                                    AppearancePreviewSurface(
                                        config.copy(style = style), scene, colors.primary, course = false,
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    ) { text, sub ->
                                        Box(Modifier.fillMaxWidth(0.55f).height(5.dp).background(text.copy(alpha = 0.65f), CircleShape))
                                        Box(Modifier.fillMaxWidth(0.78f).height(4.dp).background(sub.copy(alpha = 0.45f), CircleShape))
                                        Box(Modifier.fillMaxWidth(0.40f).height(4.dp).background(sub.copy(alpha = 0.35f), CircleShape))
                                    }
                                }
                                if (selected) {
                                    Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp)
                                        .background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
                                        Icon(NexioIcons.Basic.Check, contentDescription = null,
                                            tint = colors.onPrimary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            Text(style.label, style = NexioTheme.textStyles.headline1,
                                fontWeight = FontWeight.Medium, color = colors.onSurface)
                            Text(style.galleryTag(), style = NexioTheme.textStyles.footnote1,
                                color = colors.onSurfaceVariantSummary)
                        }
                    }
                    repeat(columns - styles.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private fun AppMaterialStyle.galleryTag(): String = when (this) {
    AppMaterialStyle.SOFT -> "柔和折射 · 细腻边光"
    AppMaterialStyle.LIQUID -> "清透流动 · 灵动高光"
    AppMaterialStyle.FROSTED -> "细密雾面 · 柔化背景"
    AppMaterialStyle.TINTED_GLASS -> "主题晕染 · 水彩透色"
    AppMaterialStyle.CRYSTAL_RIM -> "薄透底衬 · 双层棱边"
    AppMaterialStyle.PAPER_FLAT -> "温润纸感 · 左侧色条"
    AppMaterialStyle.NONE -> "主题实底 · 轻快省电"
}

@Composable
private fun AppearanceSectionTitle(text: String) {
    Text(text, style = NexioTheme.textStyles.subtitle, fontWeight = FontWeight.Medium,
        color = NexioTheme.colorScheme.onSurface)
}

@Composable
private fun <T> AppearanceChoices(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val colors = NexioTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    FlowRow(Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                Text(label, style = NexioTheme.textStyles.body2, fontWeight = FontWeight.Medium,
                    color = if (chosen) colors.onPrimary else colors.onSurface)
            }
        }
    }
}

@Composable
private fun AppearanceSlider(
    title: String,
    detail: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    keyPoints: List<Float>,
    discrete: Boolean = false,
    onValueChange: (Float) -> Unit,
) {
    val colors = NexioTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SettingsAdaptiveLayout { stacked ->
            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppearanceSectionTitle(title)
                    Text(detail, style = NexioTheme.textStyles.body2, color = colors.onSurfaceVariantSummary)
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(title, Modifier.weight(1f), style = NexioTheme.textStyles.headline1,
                        fontWeight = FontWeight.Medium, color = colors.onSurface)
                    Text(detail, style = NexioTheme.textStyles.body2, color = colors.onSurfaceVariantSummary)
                }
            }
        }
        Slider(
            value = value.coerceIn(valueRange), onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = title },
            valueRange = valueRange, showKeyPoints = true, keyPoints = keyPoints,
            settleToKeyPoints = discrete, hapticEffect = SliderHapticEffect.Step,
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
    content: @Composable (AppearanceSceneState) -> Unit,
) {
    val bitmap = wallpaperState?.bitmap
    val dim = wallpaperState?.dim ?: 0f
    val density = LocalDensity.current
    val blurPx = if (bitmap != null) with(density) { (wallpaperState.blur.coerceIn(0f, 40f)).dp.toPx() } else 0f
    val scene = remember(bitmap, dim, blurPx) { AppearanceSceneState(bitmap, dim, blurPx) }
    val dark = NexioTheme.isDark
    Box(modifier.clip(ContinuousRoundedRectangle(20.dp)).onGloballyPositioned {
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

/** 演示底板及暖纸色集中于此；正文与控件始终读取 Nexio 语义色。 */
private object AppearanceDemoColors {
    val Aurora = listOf(Color(0xFFB7D9ED), Color(0xFF8CB8D5), Color(0xFFB9B3E2), Color(0xFFF1CCCB))
    val Mint = Color(0xFF96DDCE)
    val Lavender = Color(0xFFA59BDA)
    val WarmPaper = Color(0xFFF5EAD6)
}

private fun DrawScope.drawAppearanceBackground(bitmap: ImageBitmap?, sceneSize: IntSize, dark: Boolean, dim: Float) {
    if (sceneSize.width <= 0 || sceneSize.height <= 0) return
    val extent = Size(sceneSize.width.toFloat(), sceneSize.height.toFloat())
    if (bitmap != null) {
        val scale = maxOf(extent.width / bitmap.width, extent.height / bitmap.height)
        val imageSize = IntSize((bitmap.width * scale).roundToInt(), (bitmap.height * scale).roundToInt())
        drawImage(bitmap, dstSize = imageSize,
            dstOffset = IntOffset((sceneSize.width - imageSize.width) / 2, (sceneSize.height - imageSize.height) / 2))
    } else {
        drawRect(Brush.linearGradient(AppearanceDemoColors.Aurora, end = Offset(extent.width, extent.height)), size = extent)
        drawRect(Brush.radialGradient(listOf(AppearanceDemoColors.Mint, Color.Transparent),
            center = Offset(extent.width * 0.18f, extent.height * 0.30f), radius = extent.maxDimension * 0.7f), size = extent)
        drawRect(Brush.radialGradient(listOf(AppearanceDemoColors.Lavender, Color.Transparent),
            center = Offset(extent.width * 0.86f, extent.height * 0.78f), radius = extent.maxDimension * 0.6f), size = extent)
        for (index in 0..4) {
            drawLine(AppearanceDemoColors.WarmPaper.copy(alpha = 0.22f),
                Offset(extent.width * (index * 0.23f - 0.2f), 0f),
                Offset(extent.width * (index * 0.23f + 0.6f), extent.height), strokeWidth = 3.dp.toPx())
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
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(text: Color, secondary: Color) -> Unit,
) {
    val colors = NexioTheme.colorScheme
    val dark = NexioTheme.isDark
    val style = config.style
    val shape = ContinuousRoundedRectangle(20.dp)
    var origin by remember { mutableStateOf(Offset.Zero) }
    val base = when {
        style.usesAccentStrip -> lerp(colors.surfaceContainer, AppearanceDemoColors.WarmPaper, if (dark) 0.06f else 0.46f)
        course -> accent.copy(alpha = if (dark) 0.16f else 0.09f).compositeOver(colors.surfaceContainer)
        else -> colors.surfaceContainer
    }
    val text = remember(base, accent, course, config.courseTextColor, colors.onSurface) {
        readableSemanticText(if (course && config.courseTextColor == CardTextColorMode.COLORFUL) accent else colors.onSurface,
            listOf(base), minRatio = 6f)
    }
    val secondary = remember(base, text, course, colors.onSurfaceVariantSummary) {
        readableSemanticText(if (course) text else colors.onSurfaceVariantSummary, listOf(base), minRatio = 6f)
    }
    val alpha = remember(base, text, secondary, config.cardSurfaceAlpha, style, dark, scene.dim) {
        if (!style.usesBackdropBlur) 1f else previewSurfaceAlpha(base, listOf(text, secondary),
            config.cardSurfaceAlpha, dark, scene.dim)
    }
    val blur = if (style.usesBackdropBlur) config.cardBlurPx * if (style == AppMaterialStyle.FROSTED) 1.35f else 1f else 0f
    val refraction = if (style.usesGlassShader) config.refraction.scale else 0f
    val rimLight = if (dark) colors.onSurface else colors.surfaceContainer
    Box(modifier.fillMaxWidth().clip(shape).onGloballyPositioned { child ->
        scene.coordinates?.takeIf { it.isAttached && child.isAttached }?.let {
            origin = it.localPositionOf(child, Offset.Zero)
        }
    }) {
        if (style.usesBackdropBlur) {
            Canvas(Modifier.matchParentSize().graphicsLayer {
                renderEffect = if (blur > 0f && isRenderEffectSupported()) BlurEffect(blur, blur, TileMode.Clamp) else null
            }) {
                withTransform({ scale(1f + refraction * 0.035f, 1f + refraction * 0.035f, center) }) {
                    translate(-origin.x + refraction * 2.dp.toPx(), -origin.y - refraction * 2.dp.toPx()) {
                        drawAppearanceBackground(scene.bitmap, scene.size, dark, scene.dim)
                    }
                }
            }
        }
        Box(Modifier.matchParentSize().background(base.copy(alpha = alpha)))
        Canvas(Modifier.matchParentSize()) {
            if (style.usesColorTint) {
                drawRect(Brush.linearGradient(listOf(accent.copy(alpha = 0.18f), Color.Transparent, accent.copy(alpha = 0.07f))))
            }
            if (style.usesGlassShader) {
                drawRect(Brush.linearGradient(listOf(rimLight.copy(alpha = 0.06f + refraction * 0.04f),
                    Color.Transparent, accent.copy(alpha = refraction * 0.035f))))
            }
            if (style.usesAccentStrip) {
                drawRoundRect(accent, topLeft = Offset(0f, 16.dp.toPx()),
                    size = Size(3.dp.toPx(), (size.height - 32.dp.toPx()).coerceAtLeast(0f)))
            }
        }
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            content(text, secondary)
        }
        if (style.usesGlassShader && config.edgeRim) {
            Box(Modifier.matchParentSize().border(
                width = if (style.usesCrystalRim) 2.dp else 1.dp,
                brush = Brush.linearGradient(listOf(rimLight.copy(alpha = 0.80f),
                    accent.copy(alpha = 0.10f), rimLight.copy(alpha = 0.40f))), shape = shape,
            ).then(if (style.usesCrystalRim) Modifier.padding(4.dp).border(0.75.dp,
                Brush.linearGradient(listOf(accent.copy(alpha = 0.45f), Color.Transparent, rimLight.copy(alpha = 0.55f))),
                ContinuousRoundedRectangle(16.dp)) else Modifier))
        }
    }
}

private fun previewSurfaceAlpha(base: Color, foregrounds: List<Color>, requested: Float, dark: Boolean, dim: Float): Float {
    val backgrounds = wallpaperBackgrounds(dark, dim)
    fun readable(alpha: Float) = backgrounds.all { backdrop ->
        val surface = base.copy(alpha = alpha).compositeOver(backdrop)
        foregrounds.all { textContrast(it, surface) >= 4.6f }
    }
    var low = requested.coerceIn(CardAppearanceConfig.MIN_CARD_SURFACE_ALPHA, CardAppearanceConfig.MAX_CARD_SURFACE_ALPHA)
    if (readable(low)) return low
    var high = 1f
    repeat(12) {
        val middle = (low + high) / 2
        if (readable(middle)) high = middle else low = middle
    }
    return high
}
