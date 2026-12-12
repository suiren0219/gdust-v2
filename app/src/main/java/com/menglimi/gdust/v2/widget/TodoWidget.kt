package com.menglimi.gdust.v2.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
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
import androidx.glance.text.TextAlign
import androidx.glance.unit.ColorProvider
import com.menglimi.gdust.v2.data.Todo
import com.menglimi.gdust.v2.widget.WidgetStyle.Type

/** 待办沿用 Nexio 的标题、内卡与底对齐摘要，完成动作仍携带原始条目 ID。 */
class TodoWidget : GdustGlanceWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideWidget {
            val items = WidgetPresentation.pendingTodos(WidgetDataSource.todos(LocalContext.current), System.currentTimeMillis())
            when (widgetLayout().shape) {
                WidgetPresentation.Shape.WIDE -> TodoWide(items)
                WidgetPresentation.Shape.ROW -> TodoRow(items)
                else -> TodoFocus(items)
            }
        }
    }
}

private fun todoTypeBar(todo: Todo): ColorProvider = c(
    Color(WidgetStyle.todoType(todo.kind, false)), Color(WidgetStyle.todoType(todo.kind, true)),
)

private fun todoDue(item: WidgetPresentation.WidgetTodo): String =
    if (item.overdue && !item.dueLabel.startsWith("逾期")) "逾期 · ${item.dueLabel}" else item.dueLabel

private fun todoStatusColor(item: WidgetPresentation.WidgetTodo, dark: Boolean): ColorProvider =
    if (item.overdue) dangerColor() else subColor(dark)

@Composable
private fun TodoHeader(items: List<WidgetPresentation.WidgetTodo>, measure: WidgetMeasure) {
    val dark = dark()
    val overdue = items.count { it.overdue }
    val full = "${items.size} 项" + if (overdue > 0) " · $overdue 逾期" else ""
    val count = if (measure.textWidth(full, Type.label, true) + measure.textWidth("待办", Type.title, true) + 8f <= measure.width)
        full else "${items.size} 项"
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        WText(measure.wrap("待办", Type.title, bold = true), Type.title.sp, true, subColor(dark),
            maxLines = measure.lines("待办", Type.title, bold = true), modifier = GlanceModifier.defaultWeight())
        if (measure.textWidth(count, Type.label, true) + measure.textWidth("待办", Type.title, true) + 8f <= measure.width)
            WText(count, Type.label.sp, true, if (overdue > 0) dangerColor() else subColor(dark), align = TextAlign.End)
    }
}

/** 列表逐项测量标题与截止；长课程名放不下时不挤占截止时间。 */
@Composable
private fun TodoWide(items: List<WidgetPresentation.WidgetTodo>) {
    val context = LocalContext.current
    val dark = dark()
    val measure = widgetMeasure()
    val textWidth = (measure.width - 64f).coerceAtLeast(1f)
    val available = measure.height - measure.line(Type.title) - 8f
    val heights = items.map {
        maxOf(52f, measure.line(Type.body) * measure.lines(it.todo.text, Type.body, textWidth) +
            measure.line(Type.label) * measure.lines(todoDue(it), Type.label, textWidth, it.overdue) + 12f)
    }
    var used = 0f
    val count = heights.take(if (measure.height >= 329f) 5 else if (measure.height >= 202f) 3 else 2).takeWhile { height ->
        val next = used + height + if (used > 0f) 8f else 0f
        (next <= available).also { if (it) used = next }
    }.size
    if (items.isNotEmpty() && count == 0) {
        TodoFocus(items)
        return
    }
    SolidCard(openTab = 3, backgroundColor = WidgetStyle.background(dark)) {
        Column(GlanceModifier.fillMaxSize()) {
            TodoHeader(items, measure)
            Spacer(GlanceModifier.height(8.dp))
            if (count == 0) {
                Box(GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.Center) {
                    WText(if (items.isEmpty()) "暂无待办，安心休息" else "${items.size} 项待办，点按查看",
                        Type.body.sp, false, subColor(dark), maxLines = (available / measure.line(Type.body)).toInt().coerceAtLeast(1),
                        align = TextAlign.Center)
                }
            } else {
                items.take(count).forEachIndexed { index, item ->
                    Row(GlanceModifier.fillMaxWidth().height(heights[index].dp).background(itemColor(dark))
                        .cornerRadius(WidgetStyle.itemRadius).clickable(widgetOpenAction(context, 3, item.todo.id))
                        .padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(GlanceModifier.width(4.dp).height(28.dp).cornerRadius(2.dp).background(todoTypeBar(item.todo))) {}
                        TodoCheckbox(context, item.todo.id)
                        Spacer(GlanceModifier.width(4.dp))
                        Column(GlanceModifier.defaultWeight()) {
                            val name = measure.wrap(item.todo.text, Type.body, textWidth)
                            val due = todoDue(item)
                            val detail = due + item.todo.course.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                            val shownDetail = if (measure.textWidth(detail, Type.label, item.overdue) <= textWidth) detail else due
                            val wrapped = measure.wrap(shownDetail, Type.label, textWidth, item.overdue)
                            WText(name, Type.body.sp, false, textColor(dark), maxLines = name.lines().size)
                            WText(wrapped, Type.label.sp, item.overdue, todoStatusColor(item, dark), maxLines = wrapped.lines().size)
                        }
                    }
                    if (index < count - 1) Spacer(GlanceModifier.height(8.dp))
                }
                if (count < items.size && available - used >= measure.line(Type.caption) + 4f) {
                    WText("还有 ${items.size - count} 项", Type.caption.sp, false, mutedColor(dark),
                        modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp), align = TextAlign.End)
                }
            }
        }
    }
}

internal data class TodoFocusPlan(
    val showHeader: Boolean, val showCheckbox: Boolean, val nameLines: Int,
    val due: String, val showDue: Boolean, val course: String, val showCourse: Boolean, val usedHeight: Float,
)

internal fun todoFocusPlan(item: WidgetPresentation.WidgetTodo?, measure: WidgetMeasure, titleSize: Float): TodoFocusPlan {
    val name = item?.todo?.text ?: "暂无待办"
    val requiredName = measure.lines(name, titleSize, bold = true)
    val minimumName = measure.line(titleSize) * minOf(requiredName, 2)
    val due = item?.let { measure.wrap(todoDue(it), Type.label, bold = it.overdue) }.orEmpty()
    val dueHeight = if (item != null) measure.line(Type.label) * due.lines().size + 2f else 0f
    val showDue = item != null && measure.height >= minimumName + dueHeight
    val detail = if (showDue) dueHeight else 0f
    val headerHeight = measure.line(Type.title) * measure.lines("待办", Type.title, bold = true)
    val showHeader = measure.height >= minimumName + detail + headerHeight + 8f
    val header = if (showHeader) headerHeight + 8f else 0f
    val showCheckbox = item != null && measure.width >= 40f && measure.height >= header + detail + minimumName + 44f
    val checkbox = if (showCheckbox) 44f else 0f
    val course = item?.todo?.course?.let { measure.wrap(it, Type.label) }.orEmpty()
    val courseHeight = if (course.isNotBlank()) measure.line(Type.label) * course.lines().size + 2f else 0f
    val showCourse = showDue && courseHeight > 0f && measure.height >=
        header + checkbox + detail + measure.line(titleSize) * requiredName + courseHeight
    val remaining = measure.height - header - checkbox - detail - if (showCourse) courseHeight else 0f
    val nameLines = minOf(requiredName, (remaining / measure.line(titleSize)).toInt().coerceAtLeast(1))
    return TodoFocusPlan(showHeader, showCheckbox, nameLines, due, showDue, course, showCourse,
        header + checkbox + detail + measure.line(titleSize) * nameLines + if (showCourse) courseHeight else 0f)
}

@Composable
private fun TodoFocus(items: List<WidgetPresentation.WidgetTodo>) {
    val context = LocalContext.current
    val dark = dark()
    val measure = widgetMeasure()
    val nearest = items.firstOrNull()
    val titleSize = if (widgetLayout().shape == WidgetPresentation.Shape.MEDIUM) Type.headline else Type.body
    val plan = todoFocusPlan(nearest, measure, titleSize)
    SolidCard(openTab = 3) {
        Column(GlanceModifier.fillMaxSize()) {
            if (plan.showHeader) {
                TodoHeader(items, measure)
                Spacer(GlanceModifier.height(8.dp))
            }
            Spacer(GlanceModifier.defaultWeight())
            if (plan.showCheckbox) {
                TodoCheckbox(context, nearest?.todo?.id)
                Spacer(GlanceModifier.height(4.dp))
            }
            Column(GlanceModifier.fillMaxWidth().clickable(widgetOpenAction(context, 3, nearest?.todo?.id))) {
                WText(measure.wrap(nearest?.todo?.text ?: "暂无待办", titleSize, bold = true), titleSize.sp, true,
                    textColor(dark), maxLines = plan.nameLines)
                if (plan.showDue && nearest != null) WText(plan.due, Type.label.sp, nearest.overdue, todoStatusColor(nearest, dark),
                    maxLines = plan.due.lines().size, modifier = GlanceModifier.padding(top = 2.dp))
                if (plan.showCourse) WText(plan.course, Type.label.sp, false, subColor(dark), maxLines = plan.course.lines().size,
                    modifier = GlanceModifier.padding(top = 2.dp))
            }
        }
    }
}

internal data class TodoRowPlan(
    val showCheckbox: Boolean, val textWidth: Float, val name: String, val nameLines: Int,
    val due: String, val showDue: Boolean, val usedHeight: Float,
)

internal fun todoRowPlan(nearest: WidgetPresentation.WidgetTodo?, measure: WidgetMeasure): TodoRowPlan {
    val showCheckbox = nearest != null && measure.height >= 40f && measure.width >= 120f * measure.scale
    val textWidth = measure.width - if (showCheckbox) 44f else 0f
    val name = measure.wrap(nearest?.todo?.text ?: "暂无待办，安心休息", Type.body, textWidth, nearest != null)
    val due = nearest?.let { measure.wrap(todoDue(it), Type.caption, textWidth, it.overdue) }.orEmpty()
    val showDue = nearest != null && measure.height >= measure.line(Type.body) + measure.line(Type.caption) * due.lines().size
    val detail = if (showDue) measure.line(Type.caption) * due.lines().size else 0f
    val nameLines = minOf(name.lines().size, ((measure.height - detail) / measure.line(Type.body)).toInt().coerceAtLeast(1))
    return TodoRowPlan(showCheckbox, textWidth, name, nameLines, due, showDue,
        maxOf(measure.line(Type.body) * nameLines + detail, if (showCheckbox) 40f else 0f))
}

@Composable
private fun TodoRow(items: List<WidgetPresentation.WidgetTodo>) {
    val context = LocalContext.current
    val dark = dark()
    val measure = widgetMeasure()
    val nearest = items.firstOrNull()
    val plan = todoRowPlan(nearest, measure)
    SolidCard(openTab = 3) {
        Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            if (plan.showCheckbox) {
                TodoCheckbox(context, nearest?.todo?.id)
                Spacer(GlanceModifier.width(4.dp))
            }
            Column(GlanceModifier.defaultWeight().clickable(widgetOpenAction(context, 3, nearest?.todo?.id))) {
                WText(plan.name, Type.body.sp, nearest != null, textColor(dark), maxLines = plan.nameLines)
                if (plan.showDue && nearest != null) WText(plan.due, Type.caption.sp, nearest.overdue, todoStatusColor(nearest, dark),
                    maxLines = plan.due.lines().size)
            }
        }
    }
}

/** 40dp 可触控区内绘制 24dp 圆圈；重复投递由完成 callback 单向置为已完成。 */
@Composable
private fun TodoCheckbox(context: Context, todoId: Long?) {
    val id = todoId ?: return
    val bitmap = WidgetStyle.checkbox(context, false, WidgetStyle.dp2px(context, 24)) ?: return
    Box(GlanceModifier.width(40.dp).height(40.dp).clickable(actionRunCallback<CompleteWidgetTodoAction>(
        actionParametersOf(CompleteWidgetTodoAction.TODO_ID to id))), contentAlignment = Alignment.Center) {
        Image(ImageProvider(bitmap), "完成待办", modifier = GlanceModifier.width(24.dp).height(24.dp))
    }
}

class TodoWideReceiver : GdustWidgetReceiver() { override val glanceAppWidget = TodoWidget() }
class TodoMediumReceiver : GdustWidgetReceiver() { override val glanceAppWidget = TodoWidget() }
class TodoTallReceiver : GdustWidgetReceiver() { override val glanceAppWidget = TodoWidget() }
class TodoRowReceiver : GdustWidgetReceiver() { override val glanceAppWidget = TodoWidget() }
