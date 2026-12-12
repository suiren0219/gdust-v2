package com.menglimi.gdust.v2.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.cornerRadius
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
import com.menglimi.gdust.v2.widget.WidgetStyle.Type
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Nexio 宿舍电量数值卡：整卡进入电量页，不显示状态环或容量百分比。
class PowerWidget : GdustGlanceWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideWidget { PowerCard(WidgetDataSource.load(LocalContext.current)) }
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

internal data class PowerContent(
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

internal data class PowerPill(val text: String, val width: Float, val height: Float, val padding: Float)

internal fun powerPill(content: PowerContent, measure: WidgetMeasure, maxWidth: Float): PowerPill {
    val padding = if (maxWidth < 60f * measure.scale) 3f else 7f
    val width = minOf(maxWidth, measure.textWidth(content.status, Type.caption, true) + padding * 2f + 1f)
    val text = measure.wrap(content.status, Type.caption, width - padding * 2f, true)
    return PowerPill(text, width, measure.line(Type.caption) * text.lines().size + 4f, padding)
}

@Composable
private fun PowerCard(data: WidgetData) {
    val layout = widgetLayout()
    val measure = widgetMeasure()
    val dark = dark()
    val content = powerContent(data)
    val row = layout.shape == WidgetPresentation.Shape.ROW
    val pill = powerPill(content, measure, if (row) measure.width / 3f else measure.width)
    SolidCard(openTab = 2, backgroundColor = if (dark) WidgetStyle.POWER_CARD_DARK else WidgetStyle.CARD_LIGHT) {
        if (row) PowerRow(content, measure, pill, dark) else PowerVertical(content, measure, pill, dark)
    }
}

internal data class PowerVerticalPlan(
    val title: String, val inlineHeader: Boolean, val inlineUnit: Boolean,
    val showTitle: Boolean, val showStatus: Boolean, val showUpdated: Boolean, val showRoom: Boolean,
    val metric: WidgetPresentation.Metric, val room: String, val updated: String, val usedHeight: Float,
)

internal fun powerVerticalPlan(content: PowerContent, measure: WidgetMeasure, pill: PowerPill): PowerVerticalPlan {
    val title = if (measure.width >= 120f * measure.scale) "宿舍电量" else "电量"
    val inlineHeader = measure.textWidth(title, Type.title, true) + pill.width + 8f <= measure.width
    val titleHeight = measure.line(Type.title) * measure.lines(title, Type.title, bold = true)
    val fullHeader = if (inlineHeader) maxOf(titleHeight, pill.height) else titleHeight + 4f + pill.height
    val inlineUnit = measure.width >= measure.textWidth(content.value, Type.number, true) + measure.textWidth("度", Type.label) + 4f
    val unitWidth = if (inlineUnit) measure.textWidth("度", Type.label) + 4f else 0f
    val unitHeight = if (inlineUnit) 0f else measure.line(Type.label)
    val valueWidth = measure.width - unitWidth
    val minimumNumber = measure.wrap(content.value, Type.caption, valueWidth - 1f, true)
    fun core(metric: WidgetPresentation.Metric): Float = maxOf(measure.line(metric.sizeSp) * metric.text.lines().size,
        if (inlineUnit) measure.line(Type.label) + 2f else 0f) + unitHeight
    val minimumCore = core(WidgetPresentation.Metric(minimumNumber, Type.caption))
    val preferred = measure.number(content.value, valueWidth, measure.height - unitHeight)
    val preferredCore = core(preferred)
    val showStatus = measure.height >= pill.height + 8f + minimumCore
    val showTitle = showStatus && measure.height >= fullHeader + 8f + preferredCore
    val header = if (showTitle) fullHeader + 8f else if (showStatus) pill.height + 8f else 0f
    val updated = measure.wrap(content.updated, Type.caption)
    val updatedHeight = measure.line(Type.caption) * updated.lines().size + 2f
    val room = measure.wrap(content.room, Type.label, bold = true)
    val roomHeight = measure.line(Type.label) * room.lines().size + 8f
    val showUpdated = measure.height >= header + preferredCore + updatedHeight
    val showRoom = showUpdated && measure.height >= header + preferredCore + updatedHeight + roomHeight
    val detailHeight = (if (showUpdated) updatedHeight else 0f) + (if (showRoom) roomHeight else 0f)
    val metric = measure.number(content.value, valueWidth, measure.height - header - detailHeight - unitHeight)
    return PowerVerticalPlan(title, inlineHeader, inlineUnit, showTitle, showStatus, showUpdated, showRoom,
        metric, room, updated, header + core(metric) + detailHeight)
}

/** 窄卡优先完整读数与单位，状态、标题和详情仅占用剩余高度。 */
@Composable
private fun PowerVertical(content: PowerContent, measure: WidgetMeasure, pill: PowerPill, dark: Boolean) {
    val plan = powerVerticalPlan(content, measure, pill)
    Column(GlanceModifier.fillMaxSize()) {
        if (plan.showTitle && plan.inlineHeader) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                WText(plan.title, Type.title.sp, true, subColor(dark), modifier = GlanceModifier.defaultWeight())
                PowerStatusPill(content, pill, dark)
            }
        } else if (plan.showStatus) {
            if (plan.showTitle) WText(measure.wrap(plan.title, Type.title, bold = true), Type.title.sp, true, subColor(dark),
                maxLines = measure.lines(plan.title, Type.title, bold = true), modifier = GlanceModifier.padding(bottom = 4.dp))
            PowerStatusPill(content, pill, dark)
        }
        if (plan.showStatus) Spacer(GlanceModifier.height(8.dp))
        Spacer(GlanceModifier.defaultWeight())
        PowerValue(content, plan.metric, dark, plan.inlineUnit)
        if (!plan.inlineUnit) WText("度", Type.label.sp, false, subColor(dark))
        if (plan.showRoom) WText(plan.room, Type.label.sp, true, textColor(dark), maxLines = plan.room.lines().size,
            modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp))
        if (plan.showUpdated) WText(plan.updated, Type.caption.sp, false, mutedColor(dark), maxLines = plan.updated.lines().size,
            modifier = GlanceModifier.fillMaxWidth().padding(top = 2.dp))
    }
}

internal data class PowerRowPlan(
    val showStatus: Boolean, val infoWidth: Float, val numberWidth: Float,
    val metric: WidgetPresentation.Metric, val updated: String, val showUpdated: Boolean, val usedHeight: Float,
)

internal fun powerRowPlan(content: PowerContent, measure: WidgetMeasure, pill: PowerPill): PowerRowPlan {
    val unitWidth = measure.textWidth("度", Type.label) + 4f
    val minimumValue = measure.textWidth(content.value, Type.caption, true) + 1f
    val showStatus = pill.height <= measure.height && measure.width >= minimumValue + unitWidth + pill.width + 8f
    val statusWidth = if (showStatus) pill.width + 8f else 0f
    val valueWidth = measure.textWidth(content.value, Type.number, true) + unitWidth + 1f
    val availableInfo = measure.width - valueWidth - statusWidth - 8f
    val infoWidth = if (availableInfo >= maxOf(100f * measure.scale, measure.textWidth("宿舍电量", Type.title, true)) &&
        measure.height >= measure.line(Type.title)) availableInfo else 0f
    val numberWidth = measure.width - statusWidth - unitWidth - if (infoWidth > 0f) infoWidth + 8f else 0f
    val metric = measure.number(content.value, numberWidth, measure.height)
    val updated = measure.wrap(content.updated, Type.caption, infoWidth)
    val showUpdated = infoWidth > 0f && measure.height >= measure.line(Type.title) +
        measure.line(Type.caption) * updated.lines().size + 2f
    val infoHeight = if (infoWidth > 0f) measure.line(Type.title) +
        if (showUpdated) measure.line(Type.caption) * updated.lines().size + 2f else 0f else 0f
    return PowerRowPlan(showStatus, infoWidth, numberWidth, metric, updated, showUpdated,
        maxOf(measure.line(metric.sizeSp) * metric.text.lines().size, measure.line(Type.label) + 2f,
            if (showStatus) pill.height else 0f, infoHeight))
}

/** 横条共享同一读数和状态胶囊，详情仅在宽度与高度都足够时展示。 */
@Composable
private fun PowerRow(content: PowerContent, measure: WidgetMeasure, pill: PowerPill, dark: Boolean) {
    val plan = powerRowPlan(content, measure, pill)
    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        if (plan.infoWidth > 0f) {
            Column(GlanceModifier.width(plan.infoWidth.dp)) {
                WText("宿舍电量", Type.title.sp, true, subColor(dark))
                if (plan.showUpdated) WText(plan.updated, Type.caption.sp, false, mutedColor(dark), maxLines = plan.updated.lines().size,
                    modifier = GlanceModifier.padding(top = 2.dp))
            }
            Spacer(GlanceModifier.width(8.dp))
        }
        Box(GlanceModifier.defaultWeight()) { PowerValue(content, plan.metric, dark, inlineUnit = true) }
        if (plan.showStatus) {
            Spacer(GlanceModifier.width(8.dp))
            PowerStatusPill(content, pill, dark)
        }
    }
}

@Composable
private fun PowerValue(content: PowerContent, metric: WidgetPresentation.Metric, dark: Boolean, inlineUnit: Boolean) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        WText(metric.text, metric.sizeSp.sp, true, when {
            content.low -> dangerColor()
            content.hasReading -> accentFg(dark)
            else -> subColor(dark)
        }, maxLines = metric.text.lines().size)
        if (inlineUnit) WText("度", Type.label.sp, false, subColor(dark), modifier = GlanceModifier.padding(start = 4.dp, bottom = 2.dp))
    }
}

@Composable
private fun PowerStatusPill(content: PowerContent, pill: PowerPill, dark: Boolean) {
    Box(GlanceModifier.width(pill.width.dp)
        .background(fixedColor(Color(WidgetStyle.statusBackground(dark, content.low))))
        .cornerRadius(WidgetStyle.pillRadius).padding(horizontal = pill.padding.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center) {
        WText(pill.text, Type.caption.sp, true, if (content.low) dangerColor() else accentFg(dark), maxLines = pill.text.lines().size)
    }
}

class PowerWideReceiver : GdustWidgetReceiver() { override val glanceAppWidget = PowerWidget() }
class PowerMediumReceiver : GdustWidgetReceiver() { override val glanceAppWidget = PowerWidget() }
class PowerTallReceiver : GdustWidgetReceiver() { override val glanceAppWidget = PowerWidget() }
class PowerLongReceiver : GdustWidgetReceiver() { override val glanceAppWidget = PowerWidget() }
class PowerRowReceiver : GdustWidgetReceiver() { override val glanceAppWidget = PowerWidget() }
