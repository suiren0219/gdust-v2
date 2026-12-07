package com.menglimi.gdust.v2.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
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
import androidx.glance.text.TextAlign
import androidx.glance.unit.ColorProvider
import com.menglimi.gdust.v2.data.Todo
import com.menglimi.gdust.v2.data.TodoGroups
import com.menglimi.gdust.v2.data.TodoKind

/** 待办沿用 Nexio 的标题、课程内卡与底对齐摘要，完成动作仍携带原始条目 ID。 */
class TodoWidget : GdustGlanceWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            GlanceTheme {
                RefreshAware {
                    val groups = WidgetDataSource.todos(LocalContext.current)
                    when (widgetLayout().shape) {
                        WidgetPresentation.Shape.WIDE -> TodoWide(groups)
                        WidgetPresentation.Shape.ROW -> TodoRow(groups)
                        else -> TodoFocus(groups)
                    }
                }
            }
        }
    }
}

private fun todoShell(dark: Boolean): Int =
    if (dark) WidgetStyle.BACKGROUND_DARK else WidgetStyle.BACKGROUND_LIGHT

private fun todoTypeBar(todo: Todo): ColorProvider = when (todo.kind) {
    TodoKind.EXAM -> c(Color(0xFF9B6BFF), Color(0xFFB99AFF))
    TodoKind.HOMEWORK -> c(Color(0xFFFF9F43), Color(0xFFFFB96B))
    TodoKind.GENERAL -> c(Color(WidgetStyle.ACCENT_LIGHT), Color(WidgetStyle.ACCENT_DARK))
}

private fun todoDue(item: WidgetPresentation.WidgetTodo): String =
    if (item.overdue && !item.dueLabel.startsWith("逾期")) "逾期 · ${item.dueLabel}" else item.dueLabel

private fun todoStatusColor(item: WidgetPresentation.WidgetTodo, dark: Boolean): ColorProvider =
    if (item.overdue) dangerColor() else subColor(dark)

@Composable
private fun TodoHeader(groups: TodoGroups, total: Int, layout: WidgetPresentation.Layout) {
    val dark = dark()
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        WText("待办", 14.sp, true, subColor(dark), modifier = GlanceModifier.defaultWeight())
        if (layout.contentWidth >= 82f * layout.fontScale) {
            WText(if (groups.overdue.isNotEmpty() && layout.contentWidth >= 160f * layout.fontScale)
                "$total 项 · ${groups.overdue.size} 逾期" else "$total 项", 12.sp, true,
                if (groups.overdue.isNotEmpty()) dangerColor() else subColor(dark), align = TextAlign.End)
        }
    }
}

/** 列表优先保留事项与截止，剩余数量只在有独立空间时放入底栏。 */
@Composable
private fun TodoWide(groups: TodoGroups) {
    val context = LocalContext.current
    val dark = dark()
    val layout = widgetLayout()
    val items = WidgetPresentation.pendingTodos(groups, System.currentTimeMillis())
    val nameLines = if (layout.fontScale > 1.1f) 2 else 1
    val cardHeight = maxOf(48f, layout.line(14f) * nameLines + layout.line(12f) + 8f)
    val available = (layout.contentHeight - layout.line(14f) - 8f).coerceAtLeast(0f)
    val maxSlots = when {
        layout.contentHeight >= 329f -> 5
        layout.contentHeight >= 202f -> 3
        else -> 2
    }
    val count = minOf(items.size, maxSlots, ((available + 7f) / (cardHeight + 7f)).toInt())
    val used = count * cardHeight + (count - 1).coerceAtLeast(0) * 7f
    val showMore = count in 1 until items.size && available - used >= layout.line(11f) + 4f
    SolidCard(openTab = 3, backgroundColor = todoShell(dark)) {
        Column(GlanceModifier.fillMaxSize()) {
            TodoHeader(groups, items.size, layout)
            Spacer(GlanceModifier.height(8.dp))
            if (count == 0) {
                Box(GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.Center) {
                    WText(if (items.isEmpty()) "暂无待办，安心休息" else "${items.size} 项待办，点按查看",
                        14.sp, false, subColor(dark), maxLines = 2, align = TextAlign.Center)
                }
            } else {
                items.take(count).forEachIndexed { index, item ->
                    Row(GlanceModifier.fillMaxWidth().height(cardHeight.dp)
                        .background(c(Color.White, Color(WidgetStyle.ITEM_DARK))).cornerRadius(12.dp)
                        .clickable(widgetOpenAction(context, 3, item.todo.id)).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(GlanceModifier.width(4.dp).height(28.dp).cornerRadius(2.dp)
                            .background(todoTypeBar(item.todo))) {}
                        TodoCheckbox(context, item.todo.id)
                        Spacer(GlanceModifier.width(4.dp))
                        Column(GlanceModifier.defaultWeight()) {
                            WText(item.todo.text, 14.sp, false, textColor(dark), maxLines = nameLines)
                            // 截止在课程前，长课程名不会遮住逾期和到期时间。
                            val detail = todoDue(item) + item.todo.course.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                            WText(detail, 12.sp, item.overdue, todoStatusColor(item, dark))
                        }
                    }
                    if (index < count - 1) Spacer(GlanceModifier.height(7.dp))
                }
                if (showMore) {
                    Spacer(GlanceModifier.height(4.dp))
                    WText("还有 ${items.size - count} 项", 11.sp, false, subColor(dark),
                        modifier = GlanceModifier.fillMaxWidth(), align = TextAlign.End)
                }
            }
        }
    }
}

/** 方卡与竖卡共用最近事项，按真实高度依次收减课程、底栏与完成按钮。 */
@Composable
private fun TodoFocus(groups: TodoGroups) {
    val context = LocalContext.current
    val dark = dark()
    val layout = widgetLayout()
    val items = WidgetPresentation.pendingTodos(groups, System.currentTimeMillis())
    val nearest = items.firstOrNull()
    val titleSize = if (layout.shape == WidgetPresentation.Shape.MEDIUM) 17f else 14f
    val showHeader = layout.contentHeight >= layout.line(14f) + layout.line(titleSize) * 2 + 8f
    val body = layout.contentHeight - if (showHeader) layout.line(14f) + 8f else 0f
    val showCheckbox = nearest != null && layout.contentWidth >= 40f && body >= 40f + 4f + layout.line(titleSize) * 2
    val textHeight = body - if (showCheckbox) 44f else 0f
    val showDue = nearest != null && textHeight >= layout.line(titleSize) * 2 + layout.line(12f) + 2f
    val showCourse = showDue && nearest.todo.course.isNotBlank() &&
        textHeight >= layout.line(titleSize) * 2 + layout.line(12f) * 2 + 4f
    val showFooter = showDue && textHeight >= layout.line(titleSize) * 3 + layout.line(12f) * (if (showCourse) 2 else 1) + layout.line(11f) + 10f
    val nameHeight = textHeight - (if (showDue) layout.line(12f) + 2f else 0f) -
        (if (showCourse) layout.line(12f) + 2f else 0f) - (if (showFooter) layout.line(11f) + 8f else 0f)
    val nameLines = (nameHeight / layout.line(titleSize)).toInt().coerceIn(1, 3)
    SolidCard(openTab = 3) {
        Column(GlanceModifier.fillMaxSize()) {
            if (showHeader) {
                TodoHeader(groups, items.size, layout)
                Spacer(GlanceModifier.height(8.dp))
            }
            Spacer(GlanceModifier.defaultWeight())
            if (nearest == null) {
                WText("暂无待办", 14.sp, false, subColor(dark), maxLines = nameLines)
            } else {
                if (showCheckbox) {
                    TodoCheckbox(context, nearest.todo.id)
                    Spacer(GlanceModifier.height(4.dp))
                }
                Column(GlanceModifier.fillMaxWidth().clickable(widgetOpenAction(context, 3, nearest.todo.id))) {
                    WText(nearest.todo.text, titleSize.sp, true, textColor(dark), maxLines = nameLines)
                    if (showDue) {
                        Spacer(GlanceModifier.height(2.dp))
                        WText(todoDue(nearest), 12.sp, nearest.overdue, todoStatusColor(nearest, dark))
                    }
                    if (showCourse) {
                        Spacer(GlanceModifier.height(2.dp))
                        WText(nearest.todo.course, 12.sp, false, subColor(dark))
                    }
                }
                if (showFooter) {
                    Spacer(GlanceModifier.height(8.dp))
                    WText(if (items.size > 1) "还有 ${items.size - 1} 项" else "没有更多待办",
                        11.sp, false, subColor(dark))
                }
            }
        }
    }
}

@Composable
private fun TodoRow(groups: TodoGroups) {
    val context = LocalContext.current
    val dark = dark()
    val layout = widgetLayout()
    val items = WidgetPresentation.pendingTodos(groups, System.currentTimeMillis())
    val nearest = items.firstOrNull()
    val showCheckbox = nearest != null && layout.contentHeight >= 40f && layout.contentWidth >= 120f * layout.fontScale
    val showDue = nearest != null && layout.contentHeight >= layout.line(14f) + layout.line(11f)
    val showCount = layout.contentWidth >= 250f * layout.fontScale
    SolidCard(openTab = 3) {
        Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            if (showCheckbox) {
                TodoCheckbox(context, nearest.todo.id)
                Spacer(GlanceModifier.width(4.dp))
            }
            Column(GlanceModifier.defaultWeight().clickable(widgetOpenAction(context, 3, nearest?.todo?.id))) {
                WText(nearest?.todo?.text ?: "暂无待办，安心休息", 14.sp, nearest != null, textColor(dark),
                    maxLines = if (showDue) 1 else (layout.contentHeight / layout.line(14f)).toInt().coerceIn(1, 2))
                if (showDue) WText(todoDue(nearest), 11.sp, nearest.overdue, todoStatusColor(nearest, dark))
            }
            if (showCount) {
                Spacer(GlanceModifier.width(8.dp))
                WText("${items.size} 项", 12.sp, true, subColor(dark), align = TextAlign.End)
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
