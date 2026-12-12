// Todo grouping and storage are GDUST local logic; presentation uses NexioUI.
package com.menglimi.gdust.v2.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.data.Todo
import com.menglimi.gdust.v2.data.TodoKind
import com.menglimi.gdust.v2.data.classifyNotificationTodo
import com.menglimi.gdust.v2.data.groupTodos
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppMaterialStyle
import com.menglimi.gdust.v2.ui.LocalCardAppearance
import com.menglimi.gdust.v2.ui.LocalWallpaperState
import com.menglimi.gdust.v2.ui.appCardMaterialAlpha
import com.menglimi.gdust.v2.ui.readableWallpaperSurfaceAlpha
import com.menglimi.gdust.v2.ui.textContrast
import com.menglimi.gdust.v2.ui.wallpaperBackgrounds
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.LocalPageActive
import com.menglimi.gdust.v2.widget.LocalWidgetTodoId
import androidx.compose.material3.Icon
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.checkbox.Checkbox
import com.haooz.nexioui.checkbox.CheckboxDefaults
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.nexioui.theme.NexioTheme
import com.menglimi.gdust.v2.ui.NexioPageScaffold
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dueFormat = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)

@Composable
fun TodoScreen(
    repo: Repository,
    onOpenAi: () -> Unit = {},
    onOpenAiHistory: () -> Unit = {},
) {
    val store = repo.store
    val active = LocalPageActive.current
    var items by remember(store) { mutableStateOf(store.loadTodos()) }
    var todosReady by remember(store, active) { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var draftError by rememberSaveable { mutableStateOf(false) }
    var addedTodoId by rememberSaveable { mutableStateOf<Long?>(null) }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    DisposableEffect(store, active) {
        val stop = if (active) store.observeTodos { items = store.loadTodos() } else null
        if (active) {
            items = store.loadTodos()
            todosReady = true
        }
        onDispose { stop?.invoke() }
    }
    val nowMs = System.currentTimeMillis()
    val groups = groupTodos(items, nowMs)
    val pendingAll = groups.overdue + groups.today + groups.thisWeek + groups.later + groups.noDue
    val exams = pendingAll.filter { it.kind == TodoKind.EXAM }.sortedBy { it.dueAt }
    val byCourse = pendingAll.filter { it.kind != TodoKind.EXAM }
        .groupBy { it.course.ifBlank { "其他" } }
        .entries
        .sortedWith(
            compareBy(
                { it.key == "其他" },
                { e -> e.value.filter { t -> t.dueAt > 0L }.minOfOrNull { t -> t.dueAt } ?: Long.MAX_VALUE },
                { it.key },
            ),
        )
        .map { it.key to it.value.sortedWith(compareBy({ it.dueAt <= 0L }, { it.dueAt })) }
    // 已完成默认折叠；小部件的旧卡片仍可定位已经完成的同一个 ID。
    var doneExpanded by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val widgetTodo = LocalWidgetTodoId.current
    val requestedId = widgetTodo?.value ?: addedTodoId
    var highlightedId by remember { mutableStateOf<Long?>(null) }
    var highlightRemainingMs by remember(highlightedId) { mutableStateOf(3_000L) }
    // 紧凑页头与添加入口各占一个 item，分组起始索引仍为 2。
    val targetIndex = requestedId?.let { id ->
        var index = 2
        var found: Int? = null
        if (exams.isNotEmpty()) {
            index++
            val offset = exams.indexOfFirst { it.id == id }
            if (offset >= 0) found = index + offset
            index += exams.size
        }
        byCourse.forEach { (_, courseItems) ->
            index++
            val offset = courseItems.indexOfFirst { it.id == id }
            if (offset >= 0) found = index + offset
            index += courseItems.size
        }
        if (groups.pendingCount == 0) index++
        val doneOffset = groups.completed.indexOfFirst { it.id == id }
        if (doneOffset >= 0 && doneExpanded) found = index + 1 + doneOffset
        found
    }
    val canLocate = active && todosReady
    LaunchedEffect(canLocate, requestedId, targetIndex, items) {
        if (!canLocate) return@LaunchedEffect
        val id = requestedId ?: return@LaunchedEffect
        val target = items.firstOrNull { it.id == id }
        if (target == null) {
            if (widgetTodo?.value == id) widgetTodo.value = null
            if (addedTodoId == id) addedTodoId = null
        } else if (target.done && !doneExpanded) {
            doneExpanded = true
        } else if (targetIndex != null) {
            listState.scrollToItem(targetIndex)
            highlightRemainingMs = 3_000L
            highlightedId = id
            if (widgetTodo?.value == id) widgetTodo.value = null
            if (addedTodoId == id) addedTodoId = null
        }
    }
    LaunchedEffect(active, highlightedId) {
        if (!active || highlightedId == null) return@LaunchedEffect
        val startedAt = android.os.SystemClock.elapsedRealtime()
        try {
            delay(highlightRemainingMs)
            highlightedId = null
        } finally {
            highlightRemainingMs = (highlightRemainingMs -
                (android.os.SystemClock.elapsedRealtime() - startedAt)).coerceAtLeast(0L)
        }
    }
    fun dismissEditor() {
        showEditor = false
        draft = ""
        draftError = false
        keyboard?.hide()
        focusManager.clearFocus()
    }
    LaunchedEffect(active) {
        if (!active) dismissEditor()
    }

    fun addDraft() {
        if (!showEditor || !active) return
        val text = draft.trim()
        if (text.isEmpty()) {
            draftError = true
            return
        }
        val (kind, course) = classifyNotificationTodo(text)
        val updated = store.addTodo(text, kind = kind, course = course)
        items = updated
        // addTodo 把新项放在返回快照首位，用稳定 ID 复用小部件定位流程。
        addedTodoId = updated.first().id
        dismissEditor()
        Toast.makeText(context, "待办已添加", Toast.LENGTH_SHORT).show()
    }
    fun setDone(id: Long, done: Boolean) {
        items = store.setTodoDone(id, done)
    }
    fun deleteTodo(id: Long) {
        items = store.updateTodos { current -> current.filterNot { it.id == id } }
    }

    NexioPageScaffold(
        title = "待办",
        hasBottomBar = true,
    ) { scaffoldPadding, _, _ ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .overScrollVertical()
                .scrollEndHaptic(),
            contentPadding = PaddingValues(
                start = nexioPagePadding(),
                end = nexioPagePadding(),
                top = scaffoldPadding.calculateTopPadding(),
                bottom = scaffoldPadding.calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
        ) {
            item(key = "todo-heading") {
                TodoAppearanceCard(LocalDs.current.accent, emphasize = false) {
                    SettingOption(title = "待完成 ${groups.pendingCount}", subtitle = "已完成 ${groups.completed.size} 项")
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 14.dp)) {
                        val density = LocalDensity.current
                        val textMeasurer = rememberTextMeasurer()
                        val buttonStyle = NexioTheme.textStyles.body2.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        val buttonWidth = with(density) {
                            textMeasurer.measure("AI 学习助手", buttonStyle, maxLines = 1).size.width.toDp()
                        } + 32.dp
                        if ((maxWidth - 8.dp) / 2 < buttonWidth) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SettingActionText("AI 学习助手", onClick = onOpenAi, modifier = Modifier.fillMaxWidth())
                                SettingActionText("历史对话", onClick = onOpenAiHistory, modifier = Modifier.fillMaxWidth())
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SettingActionText("AI 学习助手", onClick = onOpenAi, modifier = Modifier.weight(1f))
                                SettingActionText("历史对话", onClick = onOpenAiHistory, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            item(key = "todo-input") {
                AppCard(Modifier.fillMaxWidth()) {
                    SettingOption("添加待办", "记录作业、考试或要做的事", onClick = {
                        draftError = false
                        showEditor = true
                    })
                }
            }

            // 考试优先独立成段（跨课程、按截止时间排序）
            if (exams.isNotEmpty()) {
                item(key = "head-exam") { TodoGroupHeading("考试", exams.size) }
                items(exams, key = { "exam-${it.id}" }) { exam ->
                    TodoItemCard(exam, onToggle = { setDone(exam.id, it) }, onDelete = { deleteTodo(exam.id) },
                        highlighted = highlightedId == exam.id)
                }
            }

            // 课程优先分组：课程名作组头，组内有截止按时间升序、无截止垫底；
            // 课程按「组内最早截止」排序，没截止的课靠后，无课程的归「其他」垫底。
            byCourse.forEach { (course, courseItems) ->
                item(key = "head-course-$course") {
                    val overdue = courseItems.count { it.dueAt in 1 until nowMs }
                    TodoGroupHeading(
                        title = course,
                        count = courseItems.size,
                        suffix = if (overdue > 0) "$overdue 项已逾期" else "",
                    )
                }
                items(
                    courseItems,
                    key = { "todo-${it.id}" },
                ) { item ->
                    TodoItemCard(item, onToggle = { setDone(item.id, it) }, onDelete = { deleteTodo(item.id) },
                        highlighted = highlightedId == item.id)
                }
            }
            if (groups.pendingCount == 0) {
                item(key = "todo-empty") {
                    TodoEmptyCard("待办都完成了", "已完成的事项保留在下方，也可以重新勾选。")
                }
            }
            if (groups.completed.isNotEmpty()) {
                item(key = "head-done") {
                    AppCard(Modifier.fillMaxWidth()
                        .semantics { stateDescription = if (doneExpanded) "已展开" else "已折叠" }) {
                        SettingOption("已完成 ${groups.completed.size}", "已完成事项可以随时恢复",
                            detail = if (doneExpanded) "收起" else "展开",
                            onClick = { doneExpanded = !doneExpanded })
                    }
                }
                if (doneExpanded) {
                    items(groups.completed, key = { "done-${it.id}" }) { item ->
                        TodoItemCard(item, onToggle = { setDone(item.id, it) }, onDelete = { deleteTodo(item.id) },
                            highlighted = highlightedId == item.id)
                    }
                    item(key = "clear-done") {
                        AppCard(Modifier.fillMaxWidth()) {
                            SettingOption("清理已完成", "删除 ${groups.completed.size} 项已完成事项", danger = true,
                                onClick = { items = store.updateTodos { current -> current.filterNot { it.done } } })
                        }
                    }
                }
            }
        }
    }
    TodoEditorDialog(
        show = showEditor && active,
        draft = draft,
        invalid = draftError,
        onDraftChange = { draft = it; draftError = false },
        onDismiss = { dismissEditor() },
        onSave = { addDraft() },
    )
}

@Composable
private fun TodoEditorDialog(
    show: Boolean,
    draft: String,
    invalid: Boolean,
    onDraftChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val ds = LocalDs.current
    NexioDialog(
        show = show,
        title = "添加待办",
        onDismiss = onDismiss,
    ) {
        val focusRequester = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("待办内容", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = ds.text)
            BasicTextField(
                value = draft,
                onValueChange = onDraftChange,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .focusRequester(focusRequester)
                    .semantics { contentDescription = "待办内容" },
                textStyle = NexioTheme.textStyles.body1.copy(
                    fontSize = 16.sp, lineHeight = 24.sp, color = ds.text, textAlign = TextAlign.Start),
                minLines = 2,
                maxLines = 4,
                cursorBrush = SolidColor(ds.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSave() }),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth()) {
                        if (draft.isEmpty()) Text("作业、考试或要做的事", fontSize = 16.sp,
                            lineHeight = 24.sp, color = ds.sub)
                        inner()
                    }
                },
            )
            if (invalid) {
                Text("请输入待办内容", fontSize = 14.sp, color = ds.danger,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingActionText("取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                NexioActionButton("保存", modifier = Modifier.weight(1f), onClick = onSave)
            }
        }
    }
}

@Composable
private fun TodoGroupHeading(title: String, count: Int, suffix: String = "") {
    val ds = LocalDs.current
    Column(Modifier.fillMaxWidth()) {
        SectionHeader("$title · $count 项")
        if (suffix.isNotBlank()) {
            FootnoteText(suffix, color = ds.danger)
        }
    }
}

@Composable
private fun TodoItemCard(item: Todo, onToggle: (Boolean) -> Unit, onDelete: () -> Unit, highlighted: Boolean = false) {
    val ds = LocalDs.current
    val haptic = LocalHapticFeedback.current
    val now = System.currentTimeMillis()
    val overdue = !item.done && item.dueAt in 1 until now
    val urgent = !item.done && item.dueAt in now..(now + 24 * 60 * 60 * 1_000L)
    val label = when (item.kind) {
        TodoKind.EXAM -> "考试"
        TodoKind.HOMEWORK -> "作业"
        TodoKind.GENERAL -> "事项"
    }
    TodoAppearanceCard(if (overdue) ds.danger else ds.accent, emphasize = overdue || urgent) {
        Row(Modifier.fillMaxWidth().padding(AppUiTokens.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.weight(1f).heightIn(min = 48.dp)
                .toggleable(value = item.done, role = Role.Checkbox, onValueChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onToggle(it)
                })
                .semantics {
                    contentDescription = if (item.done) "恢复待办：${item.text}" else "完成待办：${item.text}"
                    stateDescription = if (item.done) "已完成" else "待完成"
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Checkbox(
                    state = if (item.done) ToggleableState.On else ToggleableState.Off,
                    onClick = null,
                    modifier = Modifier.border(1.5.dp, ds.sub, CircleShape).clearAndSetSemantics {},
                    colors = CheckboxDefaults.colors(
                        checkedBackgroundColor = ds.primaryAction,
                        checkedForegroundColor = androidx.compose.ui.graphics.Color.White,
                        uncheckedBackgroundColor = ds.inset,
                    ),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(listOf(label, item.course).filter { it.isNotBlank() }.joinToString(" · "),
                        fontSize = AppUiTokens.CaptionSize, color = if (highlighted) ds.accentText else ds.sub)
                    Text(item.text, fontSize = AppUiTokens.CardTitleSize, lineHeight = 24.sp,
                        fontWeight = FontWeight.Medium, color = ds.text,
                        textDecoration = if (item.done) TextDecoration.LineThrough else null)
                    Text(if (item.done) "已完成 · 点按恢复" else if (highlighted) "已定位此待办" else "点按标记完成",
                        fontSize = AppUiTokens.CaptionSize, color = if (highlighted) ds.accentText else ds.sub)
                }
            }
            FlatIconButton(onClick = onDelete, minWidth = 44.dp, minHeight = 44.dp,
                modifier = Modifier.semantics { contentDescription = "删除待办：${item.text}" }) {
                Icon(NexioIcons.Delete, null, Modifier.size(22.dp), tint = ds.sub)
            }
        }
        Text(
            text = if (item.dueAt <= 0L) "未设置截止时间" else
                "${if (overdue) "已逾期 · " else ""}${if (item.kind == TodoKind.EXAM) "考试时间" else "截止"} · ${dueFormat.format(Date(item.dueAt))}",
            fontSize = 14.sp, lineHeight = 21.sp,
            color = if (overdue) ds.danger else ds.sub,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun TodoAppearanceCard(accent: Color, emphasize: Boolean, content: @Composable ColumnScope.() -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().todoCardAppearance(accent, emphasize), content = content)
    }
}

@Composable
private fun Modifier.todoCardAppearance(accent: Color, emphasize: Boolean): Modifier {
    val cardConfig = LocalCardAppearance.current
    if ((cardConfig.style != AppMaterialStyle.PAPER_FLAT || !emphasize) &&
        cardConfig.style != AppMaterialStyle.TINTED_GLASS &&
        (cardConfig.style != AppMaterialStyle.CRYSTAL_RIM || !cardConfig.edgeRim)) return this
    val ds = LocalDs.current
    val wallpaperDim = LocalWallpaperState.current?.takeIf { it.bitmap != null }?.dim
    val tintAlpha = remember(cardConfig.style, accent, ds, wallpaperDim) {
        if (cardConfig.style != AppMaterialStyle.TINTED_GLASS) 0f else {
            val alpha = wallpaperDim?.let {
                readableWallpaperSurfaceAlpha(ds.card, ds, appCardMaterialAlpha(ds.isDark), it)
            } ?: 1f
            val surfaces = wallpaperDim?.let { dim -> wallpaperBackgrounds(ds.isDark, dim).map {
                ds.card.copy(alpha = alpha).compositeOver(it)
            } }.orEmpty() + ds.card
            val foregrounds = listOf(ds.text, ds.sub, ds.accentText, ds.danger)
            var strength = 0.06f
            // 状态色只晕染底面，不降低正文、到期提示和定位文字的可读性。
            while (strength > 0f && surfaces.any { surface -> foregrounds.any {
                textContrast(it, accent.copy(alpha = strength).compositeOver(surface)) <
                    minOf(4.6f, textContrast(it, surface))
            } }) strength = (strength - 0.005f).coerceAtLeast(0f)
            strength
        }
    }
    val shape = remember { ContinuousRoundedRectangle(AppUiTokens.CardCorner) }
    return clip(shape).drawWithContent {
        if (cardConfig.style == AppMaterialStyle.TINTED_GLASS && tintAlpha > 0f) {
            drawRect(Brush.linearGradient(listOf(accent.copy(alpha = tintAlpha),
                accent.copy(alpha = tintAlpha * 0.25f), accent.copy(alpha = 0f)),
                start = Offset.Zero, end = Offset(size.width, size.height)))
        }
        drawContent()
        if (cardConfig.style == AppMaterialStyle.PAPER_FLAT && emphasize) {
            val stripHeight = (size.height - 36.dp.toPx()).coerceIn(0f, 72.dp.toPx())
            drawRoundRect(accent, topLeft = Offset(6.dp.toPx(), 18.dp.toPx()),
                size = Size(3.5.dp.toPx(), stripHeight), cornerRadius = CornerRadius(1.75.dp.toPx()))
        } else if (cardConfig.style == AppMaterialStyle.CRYSTAL_RIM) {
            inset(0.75.dp.toPx()) {
                drawOutline(shape.createOutline(size, layoutDirection, this),
                    brush = Brush.linearGradient(listOf(Color.White.copy(alpha = if (ds.isDark) 0.52f else 0.76f),
                        accent.copy(alpha = 0.20f), Color.Transparent, accent.copy(alpha = 0.28f)),
                        start = Offset.Zero, end = Offset(size.width, size.height)), style = Stroke(0.75.dp.toPx()))
            }
        }
    }
}

@Composable
private fun TodoEmptyCard(title: String, message: String) {
    val ds = LocalDs.current
    AppCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
        Text(title, fontSize = AppUiTokens.CardTitleSize, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = ds.text)
        Text(message, fontSize = 14.sp, lineHeight = 21.sp, color = ds.sub, modifier = Modifier.padding(top = 8.dp))
    }
}
