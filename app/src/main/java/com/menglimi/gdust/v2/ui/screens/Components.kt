package com.menglimi.gdust.v2.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.basiccomponent.BasicComponentDefaults
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.button.TextButtonColors
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Back
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.segmentedcontrol.SegmentedControl
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.nexioui.textfield.TextField as NexioTextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.hasActiveWallpaper
import com.menglimi.gdust.v2.ui.rememberSurfaceBackdrop
import com.menglimi.gdust.v2.ui.appCardSurface
import com.menglimi.gdust.v2.ui.wallpaperTextSurface
import kotlin.math.roundToInt

private val PreferenceMargin = PaddingValues(
    horizontal = AppUiTokens.PreferenceHorizontalPadding,
    vertical = AppUiTokens.PreferenceVerticalPadding,
)

@Composable
fun nexioPagePadding(): Dp = if (LocalConfiguration.current.screenWidthDp >= 600) 20.dp else AppUiTokens.PagePadding

@Composable
internal fun nexioSupportingTextColor(): Color {
    val ds = LocalDs.current
    val readable = remember(ds) { ds.readableText(ds.sub) }
    return if (hasActiveWallpaper()) ds.text else readable
}

/** 兼容旧调用的页头；新页面优先使用 NexioPageScaffold 的可折叠大标题顶栏。 */
@Composable
fun PageTitle(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null) {
    val ds = LocalDs.current
    Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        if (onBack != null) {
            FlatIconButton(onClick = onBack, backgroundColor = ds.card, minWidth = 44.dp, minHeight = 44.dp) {
                Icon(NexioIcons.Back, "返回", Modifier.size(22.dp), tint = ds.text)
            }
            Spacer(Modifier.height(10.dp))
        }
        Text(
            text = title,
            fontSize = AppUiTokens.TitleSize,
            fontWeight = AppUiTokens.TitleWeight,
            color = ds.text,
            modifier = Modifier.wallpaperTextSurface().semantics { heading() },
        )
        if (!subtitle.isNullOrBlank()) {
            PageSubtitle(subtitle, Modifier.padding(top = 6.dp))
        }
    }
}

/** 分组标题；遵循邻近原则：上方留足组间呼吸距、下方紧贴所属卡片，壁纸下采用轻巧护衬。 */
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    protectFromWallpaper: Boolean = true,
) {
    val color = nexioSupportingTextColor()
    val onWallpaper = hasActiveWallpaper()
    Row(
        modifier = modifier.fillMaxWidth()
            .padding(top = 10.dp, bottom = if (onWallpaper) 4.dp else 0.dp)
            .let { m -> if (trailing != null && protectFromWallpaper) m.wallpaperTextSurface() else m },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmallTitle(
            text = text,
            textColor = color,
            insideMargin = PaddingValues(horizontal = AppUiTokens.TextInset, vertical = if (onWallpaper) 3.dp else 6.dp),
            modifier = (if (trailing != null) Modifier.weight(1f) else Modifier)
                .let { m -> if (trailing == null && protectFromWallpaper) m.wallpaperTextSurface() else m }
                .semantics { heading() },
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = NexioTheme.textStyles.footnote1,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 132.dp).padding(end = AppUiTokens.TextInset),
            )
        }
    }
}

/** 折叠大标题下方的页面说明，作为正文第一项放置。 */
@Composable
fun PageSubtitle(text: String, modifier: Modifier = Modifier) {
    PageSupportingText(text, modifier, NexioTheme.textStyles.body2.copy(lineHeight = 20.sp))
}

/** 卡片之间的说明脚注，与分组标题同一左缘。 */
@Composable
fun FootnoteText(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    PageSupportingText(text, modifier, NexioTheme.textStyles.footnote1.copy(lineHeight = 19.sp), color)
}

@Composable
private fun PageSupportingText(text: String, modifier: Modifier, style: TextStyle, color: Color = Color.Unspecified) {
    Text(
        text = text,
        style = style,
        color = color.takeOrElse { nexioSupportingTextColor() },
        modifier = modifier.padding(horizontal = AppUiTokens.TextInset - 4.dp)
            .wallpaperTextSurface().padding(horizontal = 4.dp),
    )
}

/** 设置入口图标底色，集中保留 Nexio 设置目录的固定分类色。 */
object SettingsAccents {
    val Blue = Color(0xFF3482FF)
    val Green = Color(0xFF1DCD3A)
    val Purple = Color(0xFF7767F9)
    val Red = Color(0xFFFA382E)
    val Orange = Color(0xFFFF8A00)
    val Gray = Color(0xFF8C9DB0)
}

/** 设置目录等列表行的彩色图标底块（28dp / 8dp 连续圆角 / 白色字形）。 */
@Composable
fun AppIconTile(icon: ImageVector, color: Color, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    val shape = remember(size) { ContinuousRoundedRectangle(size * (8f / 28f)) }
    Box(modifier.size(size).clip(shape).background(color), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(size * (22f / 28f)), tint = Color.White)
    }
}

@Composable
fun SettingGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    AppCard(modifier.fillMaxWidth(), content = content)
    Spacer(Modifier.height(AppUiTokens.CardGap))
}

@Composable
fun SettingOption(
    title: String,
    subtitle: String? = null,
    detail: String? = null,
    danger: Boolean = false,
    switch: Boolean? = null,
    onSwitch: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    PreferenceContent(title, subtitle, detail, danger, onClick, null, switch, onSwitch)
}

@Composable
private fun PreferenceContent(
    title: String,
    subtitle: String?,
    detail: String?,
    danger: Boolean,
    onClick: (() -> Unit)?,
    trailing: (@Composable () -> Unit)?,
    switch: Boolean? = null,
    onSwitch: ((Boolean) -> Unit)? = null,
) {
    val titleColor = BasicComponentDefaults.titleColor(if (danger) LocalDs.current.danger else LocalDs.current.text)
    val summaryColor = BasicComponentDefaults.summaryColor(nexioSupportingTextColor())
    val summary = subtitle?.takeIf { it.isNotBlank() }
    val endActions: @Composable RowScope.() -> Unit = {
        if (detail != null) {
            Text(
                text = detail,
                style = NexioTheme.textStyles.footnote1,
                color = nexioSupportingTextColor(),
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 132.dp),
            )
        }
        if (trailing != null) {
            Box(Modifier.padding(start = if (detail == null) 0.dp else 8.dp)) { trailing() }
        }
    }
    when {
        switch != null && onSwitch != null -> SwitchPreference(
            checked = switch, onCheckedChange = onSwitch, title = title,
            titleColor = titleColor, summary = summary, summaryColor = summaryColor,
            insideMargin = PreferenceMargin, endActions = endActions,
        )
        trailing == null && onClick != null -> ArrowPreference(
            title = title, titleColor = titleColor, summary = summary, summaryColor = summaryColor,
            insideMargin = PreferenceMargin, onClick = onClick, endActions = endActions,
        )
        else -> BasicComponent(
            title = title, titleColor = titleColor, summary = summary, summaryColor = summaryColor,
            insideMargin = PreferenceMargin, onClick = onClick,
            endActions = endActions.takeIf { detail != null || trailing != null },
        )
    }
}

/** 空态与错误提示共用偏好行排版；动作可选，壁纸下按整卡保护文字。 */
@Composable
fun NexioStateCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val ds = LocalDs.current
    Card(
        modifier = modifier.fillMaxWidth().appCardSurface(AppUiTokens.CardCorner, ds.card, protectWallpaperText = true),
        cornerRadius = AppUiTokens.CardCorner,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent, contentColor = ds.text),
    ) {
        BasicComponent(
            title = title,
            titleColor = BasicComponentDefaults.titleColor(if (isError) ds.danger else ds.text),
            summary = message,
            summaryColor = BasicComponentDefaults.summaryColor(nexioSupportingTextColor()),
            insideMargin = PreferenceMargin,
            bottomAction = if (actionText != null && onAction != null) {
                { SettingActionText(actionText, onClick = onAction, modifier = Modifier.fillMaxWidth()) }
            } else null,
        )
    }
}

/** NexioUI 标准细分隔线，设置页兼容入口也复用此处。 */
@Composable
fun SettingDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = AppUiTokens.PreferenceHorizontalPadding),
        thickness = 0.5.dp,
        color = NexioTheme.colorScheme.onSurfaceVariantActions.copy(alpha = 0.1f),
    )
}

@Composable
fun SettingEditor(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(PreferenceMargin), Arrangement.spacedBy(AppUiTokens.CardGap), content = content)
}

/** 分段样式、拖动与触感由 NexioUI 承接；长选项横滚，无障碍操作由兼容层补齐。 */
@Composable
fun <T> SegmentedChoice(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: GlassBackdrop = rememberSurfaceBackdrop(LocalDs.current.breakBar),
) {
    if (options.isEmpty()) return
    val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelStyle = NexioTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium)
    val minimumWidth = remember(options, density, measurer, labelStyle) {
        with(density) {
            (options.maxOf { measurer.measure(it.second, labelStyle).size.width }.toDp() + 24.dp) * options.size + 8.dp
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth().semantics(mergeDescendants = true) {
        stateDescription = options[selectedIndex].second
        progressBarRangeInfo = ProgressBarRangeInfo(selectedIndex.toFloat(), 0f..options.lastIndex.toFloat(), (options.size - 2).coerceAtLeast(0))
        setProgress { onSelect(options[it.roundToInt().coerceIn(options.indices)].first); true }
        customActions = options.map { (value, label) -> CustomAccessibilityAction(label) { onSelect(value); true } }
    }) {
        val controlWidth = maxOf(maxWidth, minimumWidth)
        val scroll = rememberScrollState()
        val viewportWidth = maxWidth
        LaunchedEffect(selectedIndex, controlWidth, viewportWidth, density, scroll.maxValue) {
            val offset = (controlWidth - 8.dp) * ((selectedIndex + 0.5f) / options.size) + 4.dp - viewportWidth / 2
            scroll.animateScrollTo(with(density) { offset.roundToPx() }.coerceIn(0, scroll.maxValue))
        }
        Box(Modifier.horizontalScroll(scroll)) {
            SegmentedControl(
                options = options.map { it.second },
                selectedIndex = selectedIndex,
                onSelect = { index -> options.getOrNull(index)?.let { onSelect(it.first) } },
                backdrop = backdrop,
                modifier = Modifier.width(controlWidth),
                containerHeight = 44.dp,
            )
        }
    }
}

/** 堆叠式输入直接复用 NexioUI 的浮动标签、连续圆角底衬与弹窗内配色。 */
@Composable
fun NexioInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 6,
    minLines: Int = 1,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    requestFocus: Boolean = false,
) {
    NexioTextField(
        value = value, onValueChange = onValueChange, label = label,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label }, insideMargin = DpSize(16.dp, 14.dp),
        useLabelAsPlaceholder = true, enabled = enabled, readOnly = readOnly,
        leadingIcon = leadingIcon, trailingIcon = trailingIcon,
        singleLine = singleLine, maxLines = maxLines, minLines = minLines,
        requestFocus = requestFocus,
    )
}

/** 行内输入保留键盘类型与掩码；NexioUI 的裸输入暂未暴露这两项能力。 */
@Composable
fun NexioField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier,
    visual: VisualTransformation = VisualTransformation.None,
    enabled: Boolean = true,
    hint: String = "请输入",
) {
    val ds = LocalDs.current
    val textStyle = NexioTheme.textStyles.headline1.copy(
        fontWeight = FontWeight.Medium,
        color = if (enabled) ds.text else nexioSupportingTextColor(),
    )
    Row(
        modifier.fillMaxWidth().heightIn(min = AppUiTokens.PreferenceRowMinHeight).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(placeholder, Modifier.weight(1f), style = textStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        BasicTextField(
            value = value, onValueChange = onValueChange, enabled = enabled,
            modifier = Modifier.weight(1f).heightIn(min = 44.dp).semantics { contentDescription = placeholder },
            textStyle = textStyle.copy(textAlign = TextAlign.End),
            singleLine = true, cursorBrush = SolidColor(ds.accent),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType), visualTransformation = visual,
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    if (value.isEmpty()) Text(hint, style = NexioTheme.textStyles.body2, color = nexioSupportingTextColor(), textAlign = TextAlign.End)
                    inner()
                }
            },
        )
    }
}

@Composable
fun NexioActionButton(
    text: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val ds = LocalDs.current
    val haptic = LocalHapticFeedback.current
    Button(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.Confirm); onClick() },
        enabled = enabled, modifier = modifier.heightIn(min = 44.dp),
        cornerRadius = 100.dp, minHeight = 44.dp,
        insideMargin = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColorsPrimary(
            color = if (danger) ds.dangerAction else ds.primaryAction,
            contentColor = Color.White,
        ),
    ) {
        Text(text, style = NexioTheme.textStyles.body2.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium))
    }
}

/** 统一顶部弹出菜单：固定宽度上限、左侧图标、标准分隔线与可选右侧徽标。 */
internal data class NexioPopupMenuItem(
    val label: String,
    val icon: ImageVector,
    val badge: String? = null,
    val onClick: () -> Unit,
)

@Composable
internal fun NexioPopupMenu(
    items: List<NexioPopupMenuItem>,
    onDismiss: () -> Unit,
    offsetY: Dp = 48.dp,
) {
    val density = LocalDensity.current
    val ds = LocalDs.current
    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, with(density) { offsetY.roundToPx() }),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        AppCard(
            modifier = Modifier
                .widthIn(min = 188.dp, max = 256.dp)
                .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.65f).dp)
                .verticalScroll(rememberScrollState()),
            insideMargin = PaddingValues(vertical = 4.dp),
        ) {
            items.forEachIndexed { index, item ->
                if (index > 0) SettingDivider()
                BasicComponent(
                    title = item.label,
                    onClick = item.onClick,
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    startAction = {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = ds.text,
                        )
                    },
                    endActions = item.badge?.takeIf { it.isNotBlank() }?.let { badge ->
                        {
                            Box(
                                modifier = Modifier
                                    .clip(ContinuousRoundedRectangle(100.dp))
                                    .background(ds.dangerAction)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(badge, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun SettingActionText(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 44.dp,
    cornerRadius: Dp = 100.dp,
    insideMargin: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
    textStyle: TextStyle = TextStyle(fontSize = 15.sp),
    colors: TextButtonColors = ButtonDefaults.textButtonColors(
        disabledColor = if (hasActiveWallpaper()) LocalDs.current.card.copy(alpha = 0.84f) else LocalDs.current.inset,
        disabledTextColor = LocalDs.current.sub.copy(alpha = 0.72f),
    ),
) {
    FlatTextButton(
        text = text, onClick = onClick, enabled = enabled,
        modifier = modifier.heightIn(min = minHeight), cornerRadius = cornerRadius,
        minHeight = minHeight, insideMargin = insideMargin, colors = colors, textStyle = textStyle,
    )
}

/** 保留原生弹窗布局与返回行为；长正文随父约束滚动，可选操作区固定在正文外。 */
@Composable
internal fun NexioDialog(
    show: Boolean,
    title: String? = null,
    summary: String? = null,
    onDismiss: () -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    OverlayDialog(
        show = show, title = title, summary = summary,
        titleColor = LocalDs.current.text, summaryColor = nexioSupportingTextColor(),
        liquidGlassBackdrop = if (hasActiveWallpaper()) null else LocalOverlayDialogBackdrop.current,
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.65f).dp),
            verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
        ) {
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
                content = content,
            )
            if (actions != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }
    }
}

@Composable
internal fun NexioDialogText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = LocalDs.current.text, style = NexioTheme.textStyles.body2.copy(lineHeight = 22.sp))
}

@Composable
fun InfoDialog(title: String, message: String, onDismiss: () -> Unit, confirmText: String = "知道了") {
    NexioDialog(show = true, title = title, onDismiss = onDismiss) {
        NexioDialogText(message)
        NexioActionButton(confirmText, modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
    }
}

@Composable
fun NexioConfirmDialog(
    show: Boolean,
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String = "取消",
    dangerConfirm: Boolean = false,
    extraActionText: String? = null,
    onExtraAction: (() -> Unit)? = null,
) {
    NexioDialog(show = show, title = title, onDismiss = onDismiss) {
        NexioDialogText(message)
        if (extraActionText != null && onExtraAction != null) {
            SettingActionText(extraActionText, onClick = onExtraAction, modifier = Modifier.fillMaxWidth())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap)) {
            SettingActionText(dismissText, onClick = onDismiss, modifier = Modifier.weight(1f))
            NexioActionButton(confirmText, danger = dangerConfirm, modifier = Modifier.weight(1f), onClick = onConfirm)
        }
    }
}

@Composable
fun NetworkDownDialog(visible: Boolean, onDismiss: () -> Unit, message: String? = null) {
    if (visible) {
        InfoDialog(
            title = "学校官网无法访问",
            message = message ?: "连不上学校服务器（教务/水电），可能是校园网波动或学校维护中。\n检查手机网络后稍后再试。",
            onDismiss = onDismiss,
        )
    }
}
