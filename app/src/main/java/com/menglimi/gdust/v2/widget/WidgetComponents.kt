package com.menglimi.gdust.v2.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.menglimi.gdust.v2.widget.WidgetStyle.Type

/** Nexio 小部件共享容器与文字；生产和应用内预览使用同一套 Glance 布局。 */
abstract class GdustGlanceWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Exact
}

// ── 渲染小工具 ──────────────────────────────────────────────────────────────

internal fun c(day: Color, night: Color) = ColorProvider(day, night)

@Composable
internal fun dark(): Boolean = WidgetStyle.isDark(LocalContext.current)

@Composable
internal fun widgetLayout(): WidgetPresentation.Layout {
    val size = LocalSize.current
    return WidgetPresentation.layout(size.width, size.height, LocalContext.current.resources.configuration.fontScale)
}

@Composable
internal fun WText(
    text: String,
    size: TextUnit,
    bold: Boolean,
    color: ColorProvider,
    maxLines: Int = 1,
    modifier: GlanceModifier = GlanceModifier,
    align: TextAlign = TextAlign.Start,
) = Text(text, modifier = modifier, style = TextStyle(
    fontSize = size,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    color = color,
    textAlign = align,
), maxLines = maxLines)

@Composable
internal fun CenteredText(text: String, size: TextUnit, bold: Boolean, color: ColorProvider, maxLines: Int = 2) =
    WText(text, size, bold, color, maxLines, GlanceModifier.fillMaxWidth(), TextAlign.Center)

internal fun accentSoftBg(dark: Boolean) = c(WidgetStyle.accentSoft(dark), WidgetStyle.accentSoft(dark))
internal fun accentFg(dark: Boolean) = c(Color(WidgetStyle.accentText(dark)), Color(WidgetStyle.accentText(dark)))
internal fun textColor(dark: Boolean) = c(WidgetStyle.text(dark), WidgetStyle.text(dark))
internal fun subColor(dark: Boolean) = c(WidgetStyle.sub(dark), WidgetStyle.sub(dark))
internal fun dangerColor() = c(Color(WidgetStyle.dangerText(false)), Color(WidgetStyle.dangerText(true)))
internal val ROW_BG = c(Color(WidgetStyle.ROW_CARD), Color(WidgetStyle.ROW_CARD))
internal val ROW_TEXT = c(Color.White, Color.White)
internal val ROW_SUB = c(Color(0xFFB8B8BD), Color(0xFFB8B8BD))
internal val ROW_GREEN = c(Color(WidgetStyle.STATUS_GREEN), Color(WidgetStyle.STATUS_GREEN))
internal val ROW_RED = c(Color(0xFFFF6B6B), Color(0xFFFF6B6B))

/** 实底卡容器；整卡进入对应页面，内部待办完成与电量切换保留自己的点击行为。 */
@Composable
internal fun SolidCard(
    openTab: Int,
    padding: Dp = widgetLayout().padding,
    backgroundColor: Int? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val density = context.resources.displayMetrics.density
    val bmp = WidgetStyle.solidCard(
        backgroundColor ?: WidgetStyle.card(WidgetStyle.isDark(context)),
        (size.width.value * density).toInt(),
        (size.height.value * density).toInt(),
        WidgetStyle.radius.value * density,
    )
    Box(modifier = GlanceModifier.fillMaxSize()
        .background(ImageProvider(bmp), ContentScale.FillBounds)
        .cornerRadius(WidgetStyle.radius)
        .padding(padding)
        .clickable(widgetOpenAction(context, openTab)),
    ) { content() }
}

/** 节次 / 类型徽章胶囊；固定列宽与系统字体一起增长。 */
@Composable
internal fun Badge(text: String, bg: ColorProvider, fg: ColorProvider, fixedWidth: Dp? = null) {
    var modifier: GlanceModifier = GlanceModifier
    if (fixedWidth != null) modifier = modifier.width(fixedWidth * widgetLayout().fontScale)
    modifier = modifier.cornerRadius(9.dp).background(bg).padding(horizontal = 7.dp, vertical = 3.dp)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        WText(text, Type.caption.sp, true, fg, align = TextAlign.Center)
    }
}

/** 渲染时观察刷新版本：活跃 session 的 state 更新也会重新读取缓存。 */
@Composable
internal fun RefreshAware(content: @Composable () -> Unit) {
    val refresh = currentState<Preferences>()[WIDGET_REFRESH_VERSION] ?: 0L
    key(refresh) { content() }
}
