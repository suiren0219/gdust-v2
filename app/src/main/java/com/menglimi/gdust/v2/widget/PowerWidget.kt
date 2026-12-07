package com.menglimi.gdust.v2.widget

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Nexio 宿舍电费数值卡：整卡进入电量页，不显示状态环或容量百分比。
class PowerWidget : GdustGlanceWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            GlanceTheme {
                RefreshAware {
                    PowerCard(WidgetDataSource.load(LocalContext.current))
                }
            }
        }
    }
}

/** 保留已投递 RemoteViews 的七天 / 半月 callback；纯数值卡不再展示走势控件。 */
class PowerRangeToggleAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val target = parameters[TARGET] ?: 7
        context.getSharedPreferences("gdust_cache", Context.MODE_PRIVATE)
            .edit().putInt("widget_power_range", target).apply()
        WidgetRefresher.updatePower(context)
    }

    companion object {
        val TARGET = ActionParameters.Key<Int>("target")
    }
}

private val POWER_UPDATED_FORMAT = DateTimeFormatter.ofPattern("MM-dd HH:mm")

private data class PowerContent(
    val value: String,
    val status: String,
    val room: String,
    val updated: String,
    val low: Boolean,
    val hasReading: Boolean,
)

private fun powerContent(data: WidgetData): PowerContent {
    val reading = data.odd?.takeIf { data.powerBound && it.isFinite() }
    val now = data.now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val unknownTime = data.lastSampleAt <= 0L || data.lastSampleAt > now
    val stale = reading != null && (data.powerStale ||
        (!unknownTime && now - data.lastSampleAt > 24L * 60 * 60 * 1000))
    val low = WidgetPresentation.powerLow(reading, data.warnTh)
    val stamp = if (!unknownTime) POWER_UPDATED_FORMAT.format(
        Instant.ofEpochMilli(data.lastSampleAt).atZone(ZoneId.systemDefault()),
    ) else ""
    return PowerContent(
        value = reading?.let { WidgetPresentation.powerValue(it) } ?: "--",
        status = when {
            !data.powerBound -> "未绑定"
            reading == null -> "待查询"
            stale -> "旧读数"
            unknownTime -> "待核实"
            low -> "偏低"
            else -> "正常"
        },
        room = when {
            !data.powerBound -> "未绑定宿舍"
            else -> data.roomName.ifBlank { "已绑定宿舍" }
        },
        updated = when {
            !data.powerBound -> "点击前往绑定"
            reading == null -> "点击查看电量"
            data.lastSampleAt <= 0L -> "采样时间未知"
            data.lastSampleAt > now -> "采样时间待确认"
            stale -> "旧读数 · $stamp"
            else -> "更新于 $stamp"
        },
        low = low,
        hasReading = reading != null,
    )
}

private fun powerColor(value: Color): ColorProvider = c(value, value)
private fun powerTitle(dark: Boolean): ColorProvider = powerColor(
    if (dark) Color(0x80FFFFFF) else Color(0x99000000),
)
private fun powerCaption(dark: Boolean): ColorProvider = powerColor(
    if (dark) Color(0x66FFFFFF) else Color(0x66000000),
)
private fun powerRoomColor(dark: Boolean): ColorProvider = powerColor(
    if (dark) Color(0xE6FFFFFF) else Color.Black,
)
private fun powerAccent(dark: Boolean): ColorProvider = powerColor(Color(WidgetStyle.accent(dark)))
private fun powerDanger(dark: Boolean): ColorProvider = powerColor(Color(WidgetStyle.danger(dark)))
private fun powerStatusBackground(dark: Boolean, low: Boolean): ColorProvider = powerColor(when {
    low && dark -> Color(0x33F12522)
    low -> Color(0x24E94634)
    dark -> Color(0xFF2B3B54)
    else -> Color(0xFFEAF2FF)
})

/** 电量卡固定 12dp 内边距；数字预算扣除单位，测量完整小数后再调整核心字号。 */
private class PowerMetrics(context: Context, val width: Float, val height: Float) {
    val scale = context.resources.configuration.fontScale.takeIf { it.isFinite() && it > 0f }
        ?.coerceAtLeast(1f) ?: 1f
    private val density = context.resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }

    fun line(sp: Float): Float = sp * scale * 1.3f

    fun textWidth(text: String, sp: Float): Float {
        paint.textSize = sp * scale * density
        return paint.measureText(text) / density
    }

    fun number(value: String, availableWidth: Float, availableHeight: Float): WidgetPresentation.Metric {
        val measuredWidth = textWidth(value, 34f).coerceAtLeast(1f)
        val measuredHeight = maxOf(line(34f), (paint.fontMetrics.bottom - paint.fontMetrics.top) / density)
        val ratio = minOf(1f, (availableWidth - 1f).coerceAtLeast(1f) / measuredWidth,
            availableHeight.coerceAtLeast(1f) / measuredHeight.coerceAtLeast(1f))
        return WidgetPresentation.Metric(value, (34f * ratio).coerceAtLeast(1f))
    }

    fun pillWidth(text: String): Float = minOf(width, textWidth(text, 11f) + 15f)

    fun pillPadding(text: String): Float {
        val glyphWidth = text.maxOfOrNull { textWidth(it.toString(), 11f) } ?: 0f
        return minOf(7f, ((pillWidth(text) - glyphWidth - 1f) / 2f).coerceAtLeast(0f))
    }

    fun pillLines(text: String): Int {
        val available = (pillWidth(text) - pillPadding(text) * 2f).coerceAtLeast(1f)
        var lines = 1
        var used = 0f
        text.forEach {
            val glyphWidth = textWidth(it.toString(), 11f)
            if (used > 0f && used + glyphWidth > available) {
                lines++
                used = glyphWidth
            } else used += glyphWidth
        }
        return lines
    }

    fun pillHeight(text: String): Float = line(11f) * pillLines(text) + 4f
}

@Composable
private fun PowerCard(data: WidgetData) {
    val context = LocalContext.current
    val size = LocalSize.current
    val metrics = PowerMetrics(context, (size.width.value - 24f).coerceAtLeast(1f),
        (size.height.value - 24f).coerceAtLeast(1f))
    val dark = WidgetStyle.isDark(context)
    val content = powerContent(data).let {
        if (metrics.textWidth(it.status, 11f) + 15f <= metrics.width) it
        else it.copy(status = when (it.status) {
            "未绑定" -> "未绑"
            "待查询" -> "待查"
            "旧读数" -> "旧读"
            "待核实" -> "待核"
            else -> it.status
        })
    }
    SolidCard(
        openTab = 2,
        padding = 12.dp,
        backgroundColor = if (dark) WidgetStyle.POWER_CARD_DARK else WidgetStyle.CARD_LIGHT,
    ) {
        if (WidgetPresentation.shapeOf(size.width, size.height) == WidgetPresentation.Shape.ROW) {
            PowerRow(content, metrics, dark)
        } else {
            PowerVertical(content, metrics, dark)
        }
    }
}

/** 2×2 复制标题/胶囊与底对齐大读数；1×2、1×4 仅收减标题和详情。 */
@Composable
private fun PowerVertical(content: PowerContent, metrics: PowerMetrics, dark: Boolean) {
    val title = if (metrics.width >= 120f * metrics.scale) "宿舍电费" else "电费"
    val inlineHeader = metrics.textWidth(title, 13f) + metrics.pillWidth(content.status) + 6f <= metrics.width
    val fullHeaderHeight = if (inlineHeader) maxOf(metrics.line(13f), metrics.pillHeight(content.status))
        else metrics.line(13f) + 6f + metrics.pillHeight(content.status)
    val unitWidth = metrics.textWidth("度", 13f) + 4f
    val wantsStackedUnit = metrics.width < metrics.textWidth(content.value, 34f) + unitWidth + 1f
    val showUnit = !wantsStackedUnit || metrics.height >=
        metrics.pillHeight(content.status) + metrics.line(34f) + metrics.line(13f) + 4f
    val stackedUnit = wantsStackedUnit && showUnit
    val unitHeight = if (stackedUnit) metrics.line(13f) else 0f
    val showTitle = metrics.height >= fullHeaderHeight + metrics.line(34f) + unitHeight + 4f
    val headerHeight = if (showTitle) fullHeaderHeight else metrics.pillHeight(content.status)
    val bodyHeight = metrics.height - headerHeight - 4f
    val valueHeight = metrics.line(34f) + unitHeight
    val showUpdated = bodyHeight >= valueHeight + metrics.line(11f) + 2f
    val showRoom = showUpdated && bodyHeight >= valueHeight + metrics.line(11f) + 2f + metrics.line(13f) + 8f
    val metric = metrics.number(content.value,
        metrics.width - if (showUnit && !stackedUnit) unitWidth else 0f,
        bodyHeight - unitHeight - (if (showUpdated) metrics.line(11f) + 2f else 0f) -
            (if (showRoom) metrics.line(13f) + 8f else 0f))

    Column(modifier = GlanceModifier.fillMaxSize()) {
        if (showTitle && inlineHeader) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                WText(title, 13.sp, true, powerTitle(dark), modifier = GlanceModifier.defaultWeight())
                PowerStatusPill(content, metrics, dark)
            }
        } else {
            if (showTitle) {
                WText(title, 13.sp, true, powerTitle(dark))
                Spacer(GlanceModifier.height(6.dp))
            }
            PowerStatusPill(content, metrics, dark)
        }
        Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            Spacer(GlanceModifier.defaultWeight())
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                WText(metric.text, metric.sizeSp.sp, true, powerValueColor(content, dark))
                if (showUnit && !stackedUnit) PowerUnit(dark)
            }
            if (stackedUnit) WText("度", 13.sp, false, powerTitle(dark))
            if (showRoom) {
                Text(content.room,
                    modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp),
                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = powerRoomColor(dark)),
                    maxLines = 1)
            }
            if (showUpdated) {
                WText(content.updated, 11.sp, false, powerCaption(dark),
                    modifier = GlanceModifier.fillMaxWidth().padding(top = 2.dp))
            }
        }
    }
}

/** 4×1 保留完整读数和状态，空间允许时再展示标题与采样时间。 */
@Composable
private fun PowerRow(content: PowerContent, metrics: PowerMetrics, dark: Boolean) {
    val unitWidth = metrics.textWidth("度", 13f) + 4f
    val pillWidth = metrics.pillWidth(content.status)
    val valueWidth = metrics.textWidth(content.value, 34f) + unitWidth + 1f
    val showInfo = metrics.width >= valueWidth + pillWidth + 16f + 80f * metrics.scale
    val infoWidth = if (showInfo) minOf(120f * metrics.scale, metrics.width - valueWidth - pillWidth - 16f) else 0f
    val numberArea = metrics.width - pillWidth - 8f - (if (showInfo) infoWidth + 8f else 0f)
    val showUnit = numberArea >= metrics.textWidth(content.value, 13f) + unitWidth + 1f &&
        metrics.height >= metrics.line(13f) + 4f
    val numberWidth = numberArea - if (showUnit) unitWidth else 0f
    val metric = metrics.number(content.value, numberWidth, metrics.height)
    Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        if (showInfo) {
            Column(modifier = GlanceModifier.width(infoWidth.dp)) {
                WText("宿舍电费", 13.sp, true, powerTitle(dark))
                if (metrics.height >= metrics.line(13f) + metrics.line(11f) + 2f) {
                    WText(content.updated, 11.sp, false, powerCaption(dark), modifier = GlanceModifier.padding(top = 2.dp))
                }
            }
            Spacer(GlanceModifier.width(8.dp))
        }
        Row(modifier = GlanceModifier.defaultWeight(), verticalAlignment = Alignment.Bottom) {
            WText(metric.text, metric.sizeSp.sp, true, powerValueColor(content, dark))
            if (showUnit) PowerUnit(dark)
        }
        Spacer(GlanceModifier.width(8.dp))
        PowerStatusPill(content, metrics, dark)
    }
}

private fun powerValueColor(content: PowerContent, dark: Boolean): ColorProvider = when {
    content.low -> powerDanger(dark)
    content.hasReading -> powerAccent(dark)
    else -> powerTitle(dark)
}

@Composable
private fun PowerUnit(dark: Boolean) {
    WText("度", 13.sp, false, powerTitle(dark), modifier = GlanceModifier.padding(start = 4.dp, bottom = 4.dp))
}

@Composable
private fun PowerStatusPill(content: PowerContent, metrics: PowerMetrics, dark: Boolean) {
    Box(
        modifier = GlanceModifier.width(metrics.pillWidth(content.status).dp)
            .background(powerStatusBackground(dark, content.low))
            .cornerRadius(99.dp)
            .padding(horizontal = metrics.pillPadding(content.status).dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        WText(content.status, 11.sp, true, if (content.low) powerDanger(dark) else powerAccent(dark),
            maxLines = metrics.pillLines(content.status))
    }
}

class PowerWideReceiver : GdustWidgetReceiver() { override val glanceAppWidget = PowerWidget() }
class PowerMediumReceiver : GdustWidgetReceiver() { override val glanceAppWidget = PowerWidget() }
class PowerTallReceiver : GdustWidgetReceiver() { override val glanceAppWidget = PowerWidget() }
class PowerLongReceiver : GdustWidgetReceiver() { override val glanceAppWidget = PowerWidget() }
class PowerRowReceiver : GdustWidgetReceiver() { override val glanceAppWidget = PowerWidget() }
