package com.menglimi.gdust.v2.widget

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.menglimi.gdust.v2.widget.WidgetStyle.Type

private val LocalWidgetPalette = staticCompositionLocalOf<WidgetPalette?> { null }
internal enum class WidgetSurface { CARD, LIST, POWER }

/** Nexio 小部件共享容器与文字；生产和应用内预览使用同一套 Glance 布局。 */
abstract class GdustGlanceWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Exact

    protected suspend fun provideWidget(content: @Composable () -> Unit): Nothing = provideContent {
        GlanceTheme { RefreshAware(content) }
    }
}

/** 三类小部件共用字形测量，字号预算与实际渲染使用同一个字体缩放。 */
internal class WidgetMeasure(
    val width: Float,
    val height: Float,
    val scale: Float,
    private val widthOf: (String, Float, Boolean) -> Float,
) {
    constructor(context: Context, width: Float, height: Float) : this(
        width, height, WidgetPresentation.fontScale(context.resources.configuration.fontScale), textMeasurer(context),
    )

    fun line(sp: Float): Float = sp * scale * 1.3f
    fun textWidth(text: String, sp: Float, bold: Boolean = false): Float = widthOf(text, sp, bold)

    private companion object {
        fun textMeasurer(context: Context): (String, Float, Boolean) -> Float {
            val density = context.resources.displayMetrics.density
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            return { text, sp, bold ->
                paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, context.resources.displayMetrics)
                paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                paint.measureText(text) / density
            }
        }
    }

    fun lines(text: String, sp: Float, available: Float = width, bold: Boolean = false): Int =
        wrap(text, sp, available, bold).lines().size

    fun wrap(text: String, sp: Float, available: Float = width, bold: Boolean = false): String {
        var current = ""
        return buildString {
            var index = 0
            while (index < text.length) {
                val codePoint = text.codePointAt(index)
                val char = String(Character.toChars(codePoint))
                index += Character.charCount(codePoint)
                if (char == "\n") current = ""
                else {
                    if (current.isNotEmpty() && textWidth(current + char, sp, bold) > available.coerceAtLeast(1f)) {
                        append('\n')
                        current = ""
                    }
                    current += char
                }
                append(char)
            }
        }
    }

    fun number(value: String, availableWidth: Float, availableHeight: Float): WidgetPresentation.Metric {
        val width = (availableWidth - 1f).coerceAtLeast(1f)
        fun metric(sp: Float) = WidgetPresentation.Metric(wrap(value, sp, width, true), sp)
        val singleLine = textWidth(value, Type.caption, true) <= width
        fun fits(metric: WidgetPresentation.Metric): Boolean =
            (!singleLine || metric.text.lines().size == 1) &&
                line(metric.sizeSp) * metric.text.lines().size <= availableHeight &&
                metric.text.lines().all { textWidth(it, metric.sizeSp, true) <= width }
        var low = Type.caption
        var high = Type.number
        // 每次重新测量，兼容 Android 14+ 非线性字号缩放与窄卡的完整数字换行。
        repeat(16) {
            val middle = (low + high) / 2f
            if (fits(metric(middle))) low = middle else high = middle
        }
        return metric(low)
    }
}

internal fun c(day: Color, night: Color) = ColorProvider(day, night)
internal fun fixedColor(color: Color): ColorProvider = ColorProvider(color)

@Composable
internal fun dark(): Boolean = WidgetStyle.isDark(LocalContext.current)

@Composable
internal fun widgetLayout(): WidgetPresentation.Layout {
    val size = LocalSize.current
    return WidgetPresentation.layout(size.width, size.height, LocalContext.current.resources.configuration.fontScale)
}

@Composable
internal fun widgetMeasure(): WidgetMeasure {
    val layout = widgetLayout()
    return WidgetMeasure(LocalContext.current, layout.contentWidth, layout.contentHeight)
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
    fontSize = size.value.coerceAtLeast(Type.caption).sp,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    color = color,
    textAlign = align,
), maxLines = maxLines.coerceAtLeast(1))

@Composable
internal fun accentFg(dark: Boolean) = fixedColor(Color(
    LocalWidgetPalette.current?.takeIf { it.dark == dark }?.accentText ?: WidgetStyle.accentText(dark),
))
internal fun textColor(dark: Boolean) = fixedColor(WidgetStyle.text(dark))
internal fun subColor(dark: Boolean) = fixedColor(WidgetStyle.sub(dark))
internal fun mutedColor(dark: Boolean) = fixedColor(WidgetStyle.muted(dark))
internal fun dangerColor() = c(Color(WidgetStyle.dangerText(false)), Color(WidgetStyle.dangerText(true)))
@Composable
internal fun widgetPalette(): WidgetPalette =
    LocalWidgetPalette.current ?: WidgetStyle.palette(LocalContext.current)

@Composable
internal fun informationAccent(color: Color): ColorProvider =
    fixedColor(Color(WidgetStyle.informationAccent(color.toArgb(), widgetPalette())))

@Composable
internal fun itemColor(dark: Boolean) = fixedColor(Color(
    LocalWidgetPalette.current?.takeIf { it.dark == dark }?.item ?: WidgetStyle.item(dark),
))

/** 实底卡容器；整卡进入对应页面，内部待办完成动作保留自己的点击行为。 */
@Composable
internal fun SolidCard(
    openTab: Int,
    padding: Dp = widgetLayout().padding,
    surface: WidgetSurface = WidgetSurface.CARD,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val density = context.resources.displayMetrics.density
    val palette = widgetPalette()
    val bmp = WidgetStyle.materialCard(
        palette,
        when (surface) {
            WidgetSurface.CARD -> palette.card
            WidgetSurface.LIST -> palette.background
            WidgetSurface.POWER -> palette.powerCard
        },
        (size.width.value * density).toInt(),
        (size.height.value * density).toInt(),
        WidgetStyle.radius.value * density,
        density,
    )
    Box(modifier = GlanceModifier.fillMaxSize()
        .background(ImageProvider(bmp), ContentScale.FillBounds)
        .cornerRadius(WidgetStyle.radius)
        .padding(padding)
        .clickable(widgetOpenAction(context, openTab)),
    ) { content() }
}

/** 渲染时观察刷新版本：活跃 session 的 state 更新也会重新读取缓存。 */
@Composable
internal fun RefreshAware(content: @Composable () -> Unit) {
    val refresh = currentState<Preferences>()[WIDGET_REFRESH_VERSION] ?: 0L
    key(refresh) {
        val palette = WidgetStyle.palette(LocalContext.current)
        CompositionLocalProvider(LocalWidgetPalette provides palette) { content() }
    }
}
