// Todo grouping and storage are GDUST local logic; presentation uses NexioUI.
package com.menglimi.gdust.v2.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.checkbox.Checkbox
import com.haooz.nexioui.checkbox.CheckboxDefaults
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.icon.extended.Undo
import com.haooz.nexioui.numberpicker.NumberPicker
import com.haooz.nexioui.numberpicker.NumberPickerDefaults
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.data.Todo
import com.menglimi.gdust.v2.data.TodoKind
import com.menglimi.gdust.v2.data.classifyNotificationTodo
import com.menglimi.gdust.v2.data.groupTodos
import com.menglimi.gdust.v2.data.sortTodosByUrgency
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalCardAppearance
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.LocalPageActive
import com.menglimi.gdust.v2.ui.NexioPageScaffold
import com.menglimi.gdust.v2.ui.NexioTopBarGlassIconButton
import com.menglimi.gdust.v2.ui.nexio.bottomBarClearance
import com.menglimi.gdust.v2.ui.wallpaperTextSurface
import com.menglimi.gdust.v2.widget.LocalWidgetTodoId
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val dueFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")
private val fullDueFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

private fun formatTodoDue(dueAt: Long): String =
    Instant.ofEpochMilli(dueAt).atZone(ZoneId.systemDefault()).format(dueFormatter)

private fun formatTodoFullDue(dueAt: Long): String =
    Instant.ofEpochMilli(dueAt).atZone(ZoneId.systemDefault()).format(fullDueFormatter)

private fun todoWeekday(date: LocalDate): String = "周" + "一二三四五六日"[date.dayOfWeek.value - 1]

private enum class TodoViewMode(val label: String) {
    BY_TIME("按时间"),
    BY_COURSE("按课程"),
}

private enum class TodoFilter(val label: String) {
    ALL("全部"),
    OVERDUE("已逾期"),
    HOMEWORK("作业"),
    EXAM("考试"),
}

internal enum class TodoDuePreset(val label: String) {
    NONE("不设置"),
    TODAY("今天 23:59"),
    TOMORROW("明天 23:59"),
    THIS_SUNDAY("本周日 23:59"),
    CUSTOM("自定义时间"),
}

private data class TodoSection(
    val key: String,
    val title: String,
    val items: List<Todo>,
    val danger: Boolean = false,
    val suffix: String = "",
)

private data class TodoBoardState(
    val totalPending: Int,
    val overdueCount: Int,
    val homeworkCount: Int,
    val examCount: Int,
    val completed: List<Todo>,
    val sections: List<TodoSection>,
)

private data class DeletedTodoUndo(
    val todo: Todo,
    val index: Int,
    val token: Long,
)

@Composable
fun TodoScreen(
    repo: Repository,
    onOpenAi: () -> Unit = {},
    onOpenAiHistory: () -> Unit = {},
) {
    val store = repo.store
    val active = LocalPageActive.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    var items by remember(store) { mutableStateOf(store.loadTodos()) }
    var todosReady by remember(store, active) { mutableStateOf(false) }
    var courseOptions by remember(store) { mutableStateOf<List<String>>(emptyList()) }

    var viewMode by rememberSaveable { mutableStateOf(TodoViewMode.BY_TIME) }
    var filter by rememberSaveable { mutableStateOf(TodoFilter.ALL) }
    var doneExpanded by rememberSaveable { mutableStateOf(false) }

    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editingTodoId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editorSession by rememberSaveable { mutableIntStateOf(0) }
    var editingSnapshot by remember { mutableStateOf<Todo?>(null) }

    var showClearConfirm by rememberSaveable { mutableStateOf(false) }
    var undoBanner by remember { mutableStateOf<DeletedTodoUndo?>(null) }
    var addedTodoId by rememberSaveable { mutableStateOf<Long?>(null) }

    val nowMs by rememberTodoMinuteClock(active)
    val minuteBucket = nowMs / 60_000L

    DisposableEffect(store, active) {
        val stop = if (active) {
            store.observeTodos {
                scope.launch(Dispatchers.IO) {
                    val fresh = store.loadTodos()
                    withContext(Dispatchers.Main) { items = fresh }
                }
            }
        } else null
        onDispose { stop?.invoke() }
    }
    LaunchedEffect(store, active) {
        if (!active) return@LaunchedEffect
        val (freshTodos, courses) = withContext(Dispatchers.IO) {
            val loadedTodos = store.loadTodos()
            val loadedCourses = store.loadBlocks()
                .asSequence()
                .map { it.name.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .sorted()
                .toList()
            loadedTodos to loadedCourses
        }
        items = freshTodos
        courseOptions = courses
        todosReady = true
    }

    val board = remember(items, minuteBucket, viewMode, filter) {
        buildTodoBoard(items, nowMs, viewMode, filter)
    }

    val listState = rememberLazyListState()
    val widgetTodo = LocalWidgetTodoId.current
    val requestedId = widgetTodo?.value ?: addedTodoId
    var highlightedId by remember { mutableStateOf<Long?>(null) }
    var highlightRemainingMs by remember(highlightedId) { mutableLongStateOf(3_000L) }

    // 顶部概览卡占索引 0，分组起始索引为 1。
    val targetIndex = remember(requestedId, board, doneExpanded) {
        val id = requestedId ?: return@remember null
        var index = 1
        var found: Int? = null
        for (section in board.sections) {
            index++
            val offset = section.items.indexOfFirst { it.id == id }
            if (offset >= 0) {
                found = index + offset
                break
            }
            index += section.items.size
        }
        if (found == null) {
            if (board.sections.isEmpty()) index++
            val doneOffset = board.completed.indexOfFirst { it.id == id }
            if (doneOffset >= 0 && doneExpanded) {
                found = index + 1 + doneOffset
            }
        }
        found
    }

    val canLocate = active && todosReady
    LaunchedEffect(canLocate, requestedId, targetIndex, items, filter) {
        if (!canLocate) return@LaunchedEffect
        val id = requestedId ?: return@LaunchedEffect
        val target = items.firstOrNull { it.id == id }
        if (target == null) {
            if (widgetTodo?.value == id) widgetTodo.value = null
            if (addedTodoId == id) addedTodoId = null
        } else if (target.done && !doneExpanded) {
            doneExpanded = true
        } else if (!target.done && targetIndex == null && filter != TodoFilter.ALL) {
            filter = TodoFilter.ALL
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
    LaunchedEffect(undoBanner?.token, active) {
        if (!active) {
            undoBanner = null
            return@LaunchedEffect
        }
        if (undoBanner != null) {
            delay(3_500L)
            undoBanner = null
        }
    }

    fun openNewEditor() {
        editingTodoId = null
        editingSnapshot = null
        editorSession++
        showEditor = true
    }

    fun openEditEditor(todo: Todo) {
        editingTodoId = todo.id
        editingSnapshot = todo
        editorSession++
        showEditor = true
    }

    fun dismissEditor() {
        showEditor = false
        keyboard?.hide()
        focusManager.clearFocus()
    }

    LaunchedEffect(active) {
        if (!active) {
            dismissEditor()
            showClearConfirm = false
        }
    }

    fun saveEditor(text: String, kind: TodoKind, course: String, dueAt: Long) {
        if (!showEditor || !active) return
        val editId = editingTodoId
        dismissEditor()
        scope.launch(Dispatchers.IO) {
            val result = runCatching {
                if (editId == null) {
                    store.addTodo(text, kind = kind, course = course, dueAt = dueAt)
                } else {
                    store.updateTodo(editId, text = text, kind = kind, course = course, dueAt = dueAt)
                }
            }
            withContext(Dispatchers.Main) {
                result.onSuccess { updated ->
                    items = updated
                    addedTodoId = editId ?: updated.firstOrNull()?.id
                    Toast.makeText(context, if (editId == null) "待办已添加" else "待办已更新", Toast.LENGTH_SHORT).show()
                }.onFailure { error ->
                    Toast.makeText(context, error.message ?: "待办保存失败，请重试", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun setDone(id: Long, done: Boolean) {
        scope.launch(Dispatchers.IO) {
            val result = runCatching { store.setTodoDone(id, done) }
            withContext(Dispatchers.Main) {
                result.onSuccess { items = it }
                    .onFailure { Toast.makeText(context, it.message ?: "操作失败，请重试", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    fun deleteTodo(todo: Todo) {
        val originalIndex = items.indexOfFirst { it.id == todo.id }.coerceAtLeast(0)
        scope.launch(Dispatchers.IO) {
            val result = runCatching { store.updateTodos { current -> current.filterNot { it.id == todo.id } } }
            withContext(Dispatchers.Main) {
                result.onSuccess { updated ->
                    items = updated
                    undoBanner = DeletedTodoUndo(todo = todo, index = originalIndex, token = System.nanoTime())
                }.onFailure {
                    Toast.makeText(context, it.message ?: "删除失败，请重试", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun restoreDeletedTodo() {
        val pending = undoBanner ?: return
        undoBanner = null
        scope.launch(Dispatchers.IO) {
            val result = runCatching {
                store.updateTodos { current ->
                    if (current.any { it.id == pending.todo.id }) current
                    else {
                        val restored = current.toMutableList()
                        restored.add(pending.index.coerceIn(0, restored.size), pending.todo)
                        restored
                    }
                }
            }
            withContext(Dispatchers.Main) {
                result.onSuccess { updated ->
                    items = updated
                    addedTodoId = pending.todo.id
                }.onFailure {
                    Toast.makeText(context, it.message ?: "撤销失败，请重试", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun clearCompleted() {
        scope.launch(Dispatchers.IO) {
            val result = runCatching { store.updateTodos { current -> current.filterNot { it.done } } }
            withContext(Dispatchers.Main) {
                result.onSuccess { updated ->
                    items = updated
                    Toast.makeText(context, "已清理已完成事项", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, it.message ?: "清理失败，请重试", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val resolvedEditingTodo = remember(editingTodoId, editingSnapshot, items) {
        val id = editingTodoId ?: return@remember null
        editingSnapshot?.takeIf { it.id == id } ?: items.firstOrNull { it.id == id }
    }

    NexioPageScaffold(
        title = "待办",
        hasBottomBar = true,
        endAction = { backdrop, backdropAlpha, shadowAlpha ->
            NexioTopBarGlassIconButton(
                icon = NexioIcons.Add,
                contentDescription = "添加待办",
                onClick = { openNewEditor() },
                backdrop = backdrop,
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
        floatingOverlay = {
            AnimatedVisibility(
                visible = undoBanner != null && active,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = nexioPagePadding())
                    .padding(bottom = bottomBarClearance(12.dp)),
            ) {
                val pending = undoBanner
                if (pending != null) {
                    TodoUndoBanner(
                        todoText = pending.todo.text,
                        onUndo = { restoreDeletedTodo() },
                        onDismiss = { undoBanner = null },
                    )
                }
            }
        },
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
            item(key = "todo-overview") {
                TodoOverviewCard(
                    board = board,
                    viewMode = viewMode,
                    filter = filter,
                    onViewModeChange = { viewMode = it },
                    onFilterChange = { filter = it },
                    onOpenAi = onOpenAi,
                    onOpenAiHistory = onOpenAiHistory,
                )
            }

            board.sections.forEach { section ->
                item(key = "head-${section.key}") {
                    TodoGroupHeading(
                        title = section.title,
                        count = section.items.size,
                        danger = section.danger,
                        suffix = section.suffix,
                    )
                }
                items(section.items, key = { "${section.key}-${it.id}" }) { item ->
                    TodoItemCard(
                        item = item,
                        nowMs = nowMs,
                        onToggle = { setDone(item.id, it) },
                        onEdit = { openEditEditor(item) },
                        onDelete = { deleteTodo(item) },
                        highlighted = highlightedId == item.id,
                    )
                }
            }

            if (board.sections.isEmpty()) {
                item(key = "todo-empty") {
                    if (board.totalPending == 0) {
                        TodoEmptyCard(
                            title = "待办都完成了",
                            message = "点右上角 + 可随时添加待办并设置截止时间；已完成事项保留在下方。",
                            actionText = "添加待办",
                            onAction = { openNewEditor() },
                        )
                    } else {
                        TodoEmptyCard(
                            title = "当前筛选下没有待办",
                            message = "可以切换到其他状态筛选，或查看全部待办。",
                            actionText = "查看全部",
                            onAction = { filter = TodoFilter.ALL },
                        )
                    }
                }
            }

            if (board.completed.isNotEmpty()) {
                item(key = "head-done") {
                    AppCard(
                        Modifier
                            .fillMaxWidth()
                            .semantics { stateDescription = if (doneExpanded) "已展开" else "已折叠" },
                    ) {
                        SettingOption(
                            title = "已完成 ${board.completed.size}",
                            subtitle = "已完成事项可以随时恢复或编辑",
                            detail = if (doneExpanded) "收起" else "展开",
                            onClick = { doneExpanded = !doneExpanded },
                        )
                    }
                }
                if (doneExpanded) {
                    items(board.completed, key = { "done-${it.id}" }) { item ->
                        TodoItemCard(
                            item = item,
                            nowMs = nowMs,
                            onToggle = { setDone(item.id, it) },
                            onEdit = { openEditEditor(item) },
                            onDelete = { deleteTodo(item) },
                            highlighted = highlightedId == item.id,
                        )
                    }
                    item(key = "clear-done") {
                        AppCard(Modifier.fillMaxWidth()) {
                            SettingOption(
                                title = "清理已完成",
                                subtitle = "删除 ${board.completed.size} 项已完成事项",
                                danger = true,
                                onClick = { showClearConfirm = true },
                            )
                        }
                    }
                }
            }
        }
    }

    TodoEditorDialog(
        show = showEditor && active,
        sessionKey = editorSession,
        editingTodo = resolvedEditingTodo,
        courseOptions = courseOptions,
        onDismiss = { dismissEditor() },
        onSave = ::saveEditor,
    )

    NexioConfirmDialog(
        show = showClearConfirm && active,
        title = "清理已完成待办",
        message = "确定删除全部 ${board.completed.size} 项已完成事项吗？清理后无法撤销。",
        confirmText = "清理",
        dangerConfirm = true,
        onDismiss = { showClearConfirm = false },
        onConfirm = {
            showClearConfirm = false
            clearCompleted()
        },
    )
}

private fun buildTodoBoard(
    items: List<Todo>,
    nowMs: Long,
    viewMode: TodoViewMode,
    filter: TodoFilter,
): TodoBoardState {
    val allGroups = groupTodos(items, nowMs)
    val allPending = allGroups.overdue + allGroups.today + allGroups.thisWeek + allGroups.later + allGroups.noDue
    val overdueCount = allPending.count { it.dueAt in 1 until nowMs }
    val homeworkCount = allPending.count { it.kind == TodoKind.HOMEWORK }
    val examCount = allPending.count { it.kind == TodoKind.EXAM }

    val filteredPending = when (filter) {
        TodoFilter.ALL -> allPending
        TodoFilter.OVERDUE -> allPending.filter { it.dueAt in 1 until nowMs }
        TodoFilter.HOMEWORK -> allPending.filter { it.kind == TodoKind.HOMEWORK }
        TodoFilter.EXAM -> allPending.filter { it.kind == TodoKind.EXAM }
    }

    val sections = when (viewMode) {
        TodoViewMode.BY_TIME -> {
            val g = groupTodos(filteredPending, nowMs)
            buildList {
                if (g.overdue.isNotEmpty()) {
                    add(TodoSection("time-overdue", "已逾期", g.overdue, danger = true))
                }
                if (g.today.isNotEmpty()) {
                    val todayOverdue = g.today.count { it.dueAt in 1 until nowMs }
                    add(
                        TodoSection(
                            key = "time-today",
                            title = "今天到期",
                            items = g.today,
                            suffix = if (todayOverdue > 0) "$todayOverdue 项已过截止" else "",
                        ),
                    )
                }
                if (g.thisWeek.isNotEmpty()) {
                    add(TodoSection("time-week", "本周内", g.thisWeek))
                }
                if (g.later.isNotEmpty()) {
                    add(TodoSection("time-later", "以后", g.later))
                }
                if (g.noDue.isNotEmpty()) {
                    add(TodoSection("time-nodue", "无截止时间", g.noDue))
                }
            }
        }
        TodoViewMode.BY_COURSE -> {
            val exams = sortTodosByUrgency(filteredPending.filter { it.kind == TodoKind.EXAM })
            val byCourse = filteredPending
                .filter { it.kind != TodoKind.EXAM }
                .groupBy { it.course.ifBlank { "其他" } }
                .entries
                .sortedWith(
                    compareBy(
                        { it.key == "其他" },
                        { e -> e.value.filter { t -> t.dueAt > 0L }.minOfOrNull { t -> t.dueAt } ?: Long.MAX_VALUE },
                        { it.key },
                    ),
                )
            buildList {
                if (exams.isNotEmpty()) {
                    val examOverdue = exams.count { it.dueAt in 1 until nowMs }
                    add(
                        TodoSection(
                            key = "course-exam",
                            title = "考试",
                            items = exams,
                            suffix = if (examOverdue > 0) "$examOverdue 项已逾期" else "",
                        ),
                    )
                }
                byCourse.forEach { (course, courseItems) ->
                    val sorted = sortTodosByUrgency(courseItems)
                    val courseOverdue = sorted.count { it.dueAt in 1 until nowMs }
                    add(
                        TodoSection(
                            key = "course-$course",
                            title = course,
                            items = sorted,
                            suffix = if (courseOverdue > 0) "$courseOverdue 项已逾期" else "",
                        ),
                    )
                }
            }
        }
    }

    return TodoBoardState(
        totalPending = allGroups.pendingCount,
        overdueCount = overdueCount,
        homeworkCount = homeworkCount,
        examCount = examCount,
        completed = allGroups.completed,
        sections = sections,
    )
}

@Composable
private fun TodoOverviewCard(
    board: TodoBoardState,
    viewMode: TodoViewMode,
    filter: TodoFilter,
    onViewModeChange: (TodoViewMode) -> Unit,
    onFilterChange: (TodoFilter) -> Unit,
    onOpenAi: () -> Unit,
    onOpenAiHistory: () -> Unit,
) {
    val ds = LocalDs.current
    TodoAppearanceCard(ds.accent, emphasize = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppUiTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "待完成 ${board.totalPending}",
                    fontSize = AppUiTokens.CardTitleSize,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ds.text,
                )
                val summary = buildString {
                    if (board.overdueCount > 0) append("${board.overdueCount} 项已逾期 · ")
                    append("已完成 ${board.completed.size} 项")
                }
                Text(
                    text = summary,
                    fontSize = AppUiTokens.CaptionSize,
                    lineHeight = 18.sp,
                    color = if (board.overdueCount > 0) ds.danger else ds.sub,
                )
            }

            BoxWithConstraints(Modifier.fillMaxWidth()) {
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

            SegmentedChoice(
                options = TodoViewMode.entries.map { it to it.label },
                selected = viewMode,
                onSelect = onViewModeChange,
            )

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TodoFilter.entries.forEach { option ->
                    val count = when (option) {
                        TodoFilter.ALL -> board.totalPending
                        TodoFilter.OVERDUE -> board.overdueCount
                        TodoFilter.HOMEWORK -> board.homeworkCount
                        TodoFilter.EXAM -> board.examCount
                    }
                    val label = if (option != TodoFilter.ALL && count > 0) "${option.label} $count" else option.label
                    TodoChoiceChip(
                        label = label,
                        selected = filter == option,
                        danger = option == TodoFilter.OVERDUE && board.overdueCount > 0,
                        onClick = { onFilterChange(option) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TodoChoiceChip(
    label: String,
    selected: Boolean,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val ds = LocalDs.current
    val haptic = LocalHapticFeedback.current
    val containerColor = when {
        selected && danger -> ds.dangerAction
        selected -> ds.primaryAction
        danger -> ds.danger.copy(alpha = 0.12f)
        else -> ds.inset
    }
    val contentColor = when {
        selected -> Color.White
        danger -> ds.danger
        else -> ds.text
    }
    Button(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        modifier = Modifier
            .heightIn(min = 38.dp)
            .semantics {
                this.selected = selected
                role = Role.RadioButton
            },
        minHeight = 38.dp,
        cornerRadius = 100.dp,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
        colors = ButtonDefaults.buttonColors(
            color = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TodoUndoBanner(
    todoText: String,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ds = LocalDs.current
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = NexioIcons.Undo,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = ds.accentText,
            )
            Text(
                text = "已删除「$todoText」",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = ds.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            SettingActionText(
                text = "撤销",
                onClick = onUndo,
                minHeight = 36.dp,
                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                colors = ButtonDefaults.textButtonColors(
                    color = ds.primaryAction,
                    textColor = Color.White,
                    alpha = 1f,
                ),
            )
            FlatIconButton(
                onClick = onDismiss,
                minWidth = 36.dp,
                minHeight = 36.dp,
                modifier = Modifier.semantics { contentDescription = "关闭撤销提示" },
            ) {
                Icon(NexioIcons.Close, null, Modifier.size(16.dp), tint = ds.sub)
            }
        }
    }
}

@Composable
private fun TodoEditorDialog(
    show: Boolean,
    sessionKey: Int,
    editingTodo: Todo?,
    courseOptions: List<String>,
    onDismiss: () -> Unit,
    onSave: (text: String, kind: TodoKind, course: String, dueAt: Long) -> Unit,
) {
    val ds = LocalDs.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val isEdit = remember(sessionKey) { editingTodo != null }
    var text by remember(sessionKey) { mutableStateOf(editingTodo?.text.orEmpty()) }
    var kind by remember(sessionKey) { mutableStateOf(editingTodo?.kind ?: TodoKind.GENERAL) }
    var kindManuallyPicked by remember(sessionKey) { mutableStateOf(editingTodo != null) }
    var course by remember(sessionKey) { mutableStateOf(editingTodo?.course.orEmpty()) }
    var courseManuallyEdited by remember(sessionKey) { mutableStateOf(editingTodo != null) }
    var invalid by remember(sessionKey) { mutableStateOf(false) }

    var dueSelection by remember(sessionKey) {
        mutableStateOf(TodoEditorDueSelection.fromDueAt(editingTodo?.dueAt ?: 0L))
    }
    val duePreset = dueSelection.preset
    val customDateTime = dueSelection.customDateTime
    var customPickerExpanded by remember(sessionKey) { mutableStateOf(false) }

    val resolvedDueAt = dueSelection.dueAt

    fun submit() {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            invalid = true
            return
        }
        onSave(trimmed, kind, course.trim(), resolvedDueAt)
    }

    NexioDialog(
        show = show,
        title = if (isEdit) "编辑待办" else "添加待办",
        onDismiss = onDismiss,
        actions = {
            SettingActionText("取消", onClick = onDismiss, modifier = Modifier.weight(1f))
            NexioActionButton(
                text = if (isEdit) "保存" else "添加",
                modifier = Modifier.weight(1f),
                onClick = ::submit,
            )
        },
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NexioInput(
                value = text,
                onValueChange = { next ->
                    text = next
                    invalid = false
                    if (!isEdit) {
                        val (inferredKind, inferredCourse) = classifyNotificationTodo(next)
                        if (!kindManuallyPicked) {
                            kind = inferredKind
                        }
                        if (!courseManuallyEdited && inferredCourse.isNotBlank()) {
                            course = inferredCourse
                        }
                    }
                },
                label = "待办内容",
                singleLine = false,
                minLines = 2,
                maxLines = 4,
                requestFocus = show && !isEdit,
            )
            if (invalid) {
                Text(
                    text = "请输入待办内容",
                    fontSize = 13.sp,
                    color = ds.danger,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            // 类型选择
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("类型", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ds.text)
                SettingsChoice(
                    options = listOf(
                        TodoKind.GENERAL to "普通事项",
                        TodoKind.HOMEWORK to "作业",
                        TodoKind.EXAM to "考试",
                    ),
                    selected = kind,
                    onSelect = {
                        kind = it
                        kindManuallyPicked = true
                    },
                )
            }

            // 关联课程快选 + 手动输入
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("关联课程（选填）", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ds.text)
                if (courseOptions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        courseOptions.forEach { option ->
                            val picked = course.trim() == option
                            TodoChoiceChip(
                                label = option,
                                selected = picked,
                                onClick = {
                                    course = if (picked) "" else option
                                    courseManuallyEdited = true
                                },
                            )
                        }
                    }
                }
                NexioInput(
                    value = course,
                    onValueChange = {
                        course = it
                        courseManuallyEdited = true
                    },
                    label = "手动输入课程名（可留空）",
                    singleLine = true,
                    trailingIcon = if (course.isNotBlank()) {
                        {
                            FlatIconButton(
                                onClick = {
                                    course = ""
                                    courseManuallyEdited = true
                                },
                                minWidth = 36.dp,
                                minHeight = 36.dp,
                                modifier = Modifier.semantics { contentDescription = "清空课程名" },
                            ) {
                                Icon(NexioIcons.Close, null, Modifier.size(16.dp), tint = ds.sub)
                            }
                        }
                    } else null,
                )
            }

            // 截止时间设置
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("截止时间", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ds.text)
                    Text(
                        text = if (resolvedDueAt > 0L) formatTodoFullDue(resolvedDueAt) else "未设置",
                        fontSize = 13.sp,
                        fontWeight = if (resolvedDueAt > 0L) FontWeight.Medium else FontWeight.Normal,
                        color = if (resolvedDueAt > 0L) ds.accentText else ds.sub,
                    )
                }
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TodoDuePreset.entries.forEach { preset ->
                        TodoChoiceChip(
                            label = preset.label,
                            selected = duePreset == preset,
                            onClick = {
                                if (preset == TodoDuePreset.CUSTOM) {
                                    val expand = duePreset != TodoDuePreset.CUSTOM || !customPickerExpanded
                                    dueSelection = dueSelection.selectPreset(preset)
                                    customPickerExpanded = expand
                                    if (expand) {
                                        focusManager.clearFocus()
                                        keyboard?.hide()
                                    }
                                } else {
                                    dueSelection = dueSelection.selectPreset(preset)
                                    customPickerExpanded = false
                                }
                            },
                        )
                    }
                }
                if (duePreset == TodoDuePreset.CUSTOM && !customPickerExpanded && resolvedDueAt > 0L) {
                    Text(
                        text = "当前截止：${formatTodoFullDue(resolvedDueAt)}（${todoWeekday(customDateTime.toLocalDate())}），再点「自定义时间」展开滚轮调整",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = ds.sub,
                    )
                }
                CardExpand(visible = duePreset == TodoDuePreset.CUSTOM && customPickerExpanded) {
                    TodoCustomDateTimePicker(
                        dateTime = customDateTime,
                        onDateTimeChange = { dueSelection = dueSelection.selectCustomDateTime(it) },
                    )
                }
            }
        }
    }
}

/** 仅明确选择时间时重算截止值；打开编辑器或展开滚轮都保留原始毫秒与时区偏移。 */
internal data class TodoEditorDueSelection(
    val dueAt: Long,
    val preset: TodoDuePreset,
    val customDateTime: LocalDateTime,
) {
    companion object {
        fun fromDueAt(
            dueAt: Long,
            zone: ZoneId = ZoneId.systemDefault(),
            today: LocalDate = LocalDate.now(zone),
        ): TodoEditorDueSelection = TodoEditorDueSelection(
            dueAt = dueAt,
            preset = if (dueAt > 0L) TodoDuePreset.CUSTOM else TodoDuePreset.NONE,
            customDateTime = if (dueAt > 0L) {
                Instant.ofEpochMilli(dueAt).atZone(zone).toLocalDateTime()
            } else {
                today.atTime(23, 59)
            },
        )
    }

    fun selectPreset(
        next: TodoDuePreset,
        zone: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zone),
    ): TodoEditorDueSelection {
        if (next == TodoDuePreset.CUSTOM && preset == TodoDuePreset.CUSTOM) return this
        val nextDateTime = when (next) {
            TodoDuePreset.TODAY -> today.atTime(23, 59)
            TodoDuePreset.TOMORROW -> today.plusDays(1).atTime(23, 59)
            TodoDuePreset.THIS_SUNDAY -> today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(23, 59)
            TodoDuePreset.NONE, TodoDuePreset.CUSTOM -> customDateTime
        }
        return copy(
            dueAt = if (next == TodoDuePreset.NONE) 0L else nextDateTime.atZone(zone).toInstant().toEpochMilli(),
            preset = next,
            customDateTime = nextDateTime,
        )
    }

    fun selectCustomDateTime(
        next: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
    ): TodoEditorDueSelection {
        val minute = next.withSecond(0).withNano(0)
        if (preset == TodoDuePreset.CUSTOM && minute == customDateTime.withSecond(0).withNano(0)) return this
        return copy(
            dueAt = minute.atZone(zone).toInstant().toEpochMilli(),
            preset = TodoDuePreset.CUSTOM,
            customDateTime = minute,
        )
    }
}

@Composable
private fun TodoCustomDateTimePicker(
    dateTime: LocalDateTime,
    onDateTimeChange: (LocalDateTime) -> Unit,
) {
    val ds = LocalDs.current
    val date = dateTime.toLocalDate()
    val thisYear = remember { LocalDate.now().year }
    val years = minOf(thisYear - 1, date.year)..maxOf(thisYear + 5, date.year)
    val itemHeight = (40f * LocalDensity.current.fontScale.coerceAtLeast(1f)).dp
    val quickTimes = remember { listOf(9 to 0, 12 to 0, 18 to 0, 22 to 0, 23 to 59) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedRectangle(AppUiTokens.ItemCorner))
            .background(ds.inset)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "目标截止：${dateTime.format(fullDueFormatter)} · ${todoWeekday(date)}",
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            color = ds.accentText,
        )
        // 年 / 月 / 日 滚轮
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clip(ContinuousRoundedRectangle(AppUiTokens.ItemCorner))
                    .background(ds.breakBar),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TodoWheelColumn("年", date.year, years, Modifier.weight(1.3f), itemHeight) { year ->
                    val nextDate = DateWheelSelection.changeMonth(date, year = year)
                    onDateTimeChange(nextDate.atTime(dateTime.hour, dateTime.minute))
                }
                TodoWheelColumn("月", date.monthValue, 1..12, Modifier.weight(1f), itemHeight) { month ->
                    val nextDate = DateWheelSelection.changeMonth(date, month = month)
                    onDateTimeChange(nextDate.atTime(dateTime.hour, dateTime.minute))
                }
                TodoWheelColumn("日", date.dayOfMonth, 1..date.lengthOfMonth(), Modifier.weight(1f), itemHeight) { day ->
                    onDateTimeChange(date.withDayOfMonth(day).atTime(dateTime.hour, dateTime.minute))
                }
            }
        }
        // 时 / 分 滚轮
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clip(ContinuousRoundedRectangle(AppUiTokens.ItemCorner))
                    .background(ds.breakBar),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TodoWheelColumn(
                    label = "时",
                    value = dateTime.hour,
                    range = 0..23,
                    modifier = Modifier.weight(1f),
                    itemHeight = itemHeight,
                    wrapAround = true,
                    padZero = true,
                ) { hour ->
                    onDateTimeChange(date.atTime(hour, dateTime.minute))
                }
                TodoWheelColumn(
                    label = "分",
                    value = dateTime.minute,
                    range = 0..59,
                    modifier = Modifier.weight(1f),
                    itemHeight = itemHeight,
                    wrapAround = true,
                    padZero = true,
                ) { minute ->
                    onDateTimeChange(date.atTime(dateTime.hour, minute))
                }
            }
        }
        // 常用时刻快选
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            quickTimes.forEach { (h, m) ->
                val textLabel = "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
                TodoChoiceChip(
                    label = textLabel,
                    selected = dateTime.hour == h && dateTime.minute == m,
                    onClick = { onDateTimeChange(date.atTime(h, m)) },
                )
            }
        }
    }
}

@Composable
private fun TodoWheelColumn(
    label: String,
    value: Int,
    range: IntRange,
    modifier: Modifier,
    itemHeight: Dp,
    wrapAround: Boolean = false,
    padZero: Boolean = false,
    onValueChange: (Int) -> Unit,
) {
    val ds = LocalDs.current
    fun formatValue(v: Int): String = if (padZero) "${v.toString().padStart(2, '0')}$label" else "$v$label"
    NumberPicker(
        value = value,
        onValueChange = onValueChange,
        range = range,
        label = ::formatValue,
        visibleItemCount = 3,
        wrapAround = wrapAround,
        itemHeight = itemHeight,
        colors = NumberPickerDefaults.colors(selectedTextColor = ds.text, unselectedTextColor = ds.sub),
        textStyle = NexioTheme.textStyles.headline1.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = label
            stateDescription = formatValue(value)
            progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), range.first.toFloat()..range.last.toFloat())
            setProgress { target -> onValueChange(target.roundToInt().coerceIn(range)); true }
            customActions = listOf(
                CustomAccessibilityAction("上一$label") {
                    if (value > range.first) { onValueChange(value - 1); true }
                    else if (wrapAround) { onValueChange(range.last); true }
                    else false
                },
                CustomAccessibilityAction("下一$label") {
                    if (value < range.last) { onValueChange(value + 1); true }
                    else if (wrapAround) { onValueChange(range.first); true }
                    else false
                },
            )
        },
    )
}

@Composable
private fun TodoGroupHeading(
    title: String,
    count: Int,
    danger: Boolean = false,
    suffix: String = "",
) {
    val ds = LocalDs.current
    Column(Modifier.fillMaxWidth()) {
        if (danger) {
            SmallTitle(
                text = "$title · $count 项",
                textColor = ds.danger,
                insideMargin = PaddingValues(horizontal = AppUiTokens.TextInset, vertical = 6.dp),
                modifier = Modifier
                    .padding(top = 10.dp)
                    .wallpaperTextSurface()
                    .semantics { heading() },
            )
        } else {
            SectionHeader("$title · $count 项")
        }
        if (suffix.isNotBlank()) {
            FootnoteText(suffix, color = ds.danger)
        }
    }
}

@Composable
private fun TodoItemCard(
    item: Todo,
    nowMs: Long,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    highlighted: Boolean = false,
) {
    val ds = LocalDs.current
    val haptic = LocalHapticFeedback.current
    val overdue = !item.done && item.dueAt in 1 until nowMs
    val urgent = !item.done && item.dueAt in nowMs..(nowMs + 24 * 60 * 60 * 1_000L)
    val kindLabel = when (item.kind) {
        TodoKind.EXAM -> "考试"
        TodoKind.HOMEWORK -> "作业"
        TodoKind.GENERAL -> "事项"
    }
    val dueText = item.dueAt.takeIf { it > 0L }?.let { formatTodoDue(it) }
    val badgeBg = when {
        item.done -> ds.inset
        item.kind == TodoKind.EXAM -> ds.danger.copy(alpha = 0.14f)
        item.kind == TodoKind.HOMEWORK -> ds.accentSoft
        else -> ds.inset
    }
    val badgeFg = when {
        item.done -> ds.sub
        item.kind == TodoKind.EXAM -> ds.danger
        item.kind == TodoKind.HOMEWORK -> ds.accentText
        else -> ds.sub
    }

    TodoAppearanceCard(
        accent = if (overdue) ds.danger else ds.accent,
        emphasize = overdue || urgent || highlighted,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // 左侧独立 48x48dp 勾选热区：仅切换完成态；已勾选态去掉外层灰色描边
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .toggleable(
                        value = item.done,
                        role = Role.Checkbox,
                        onValueChange = { checked ->
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onToggle(checked)
                        },
                    )
                    .semantics {
                        contentDescription = if (item.done) "恢复待办：${item.text}" else "完成待办：${item.text}"
                        stateDescription = if (item.done) "已完成" else "待完成"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Checkbox(
                    state = if (item.done) ToggleableState.On else ToggleableState.Off,
                    onClick = null,
                    modifier = Modifier
                        .then(if (item.done) Modifier else Modifier.border(1.5.dp, ds.sub, CircleShape))
                        .clearAndSetSemantics {},
                    colors = CheckboxDefaults.colors(
                        checkedBackgroundColor = ds.primaryAction,
                        checkedForegroundColor = Color.White,
                        uncheckedBackgroundColor = ds.inset,
                    ),
                )
            }

            // 中部独立点击编辑热区：单行紧凑元信息（类型徽标 · 课程 · 截止时间）
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(ContinuousRoundedRectangle(AppUiTokens.ItemCorner))
                    .clickable(role = Role.Button, onClickLabel = "编辑待办", onClick = onEdit)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = buildString {
                            append(kindLabel)
                            if (item.course.isNotBlank()) append("，").append(item.course)
                            append("，").append(item.text)
                            if (dueText != null) {
                                append(if (overdue) "，已逾期 " else "，截止 ").append(dueText)
                            }
                            if (item.done) append("，已完成")
                        }
                    },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.text,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (item.done) ds.sub else ds.text,
                    textDecoration = if (item.done) TextDecoration.LineThrough else null,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(ContinuousRoundedRectangle(6.dp))
                            .background(badgeBg)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = kindLabel,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeFg,
                            maxLines = 1,
                        )
                    }
                    if (item.course.isNotBlank()) {
                        Text(
                            text = item.course,
                            fontSize = AppUiTokens.FootnoteSize,
                            lineHeight = 17.sp,
                            color = if (highlighted) ds.accentText else ds.sub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (dueText != null) {
                        if (item.course.isNotBlank()) {
                            Text(
                                text = "·",
                                fontSize = AppUiTokens.FootnoteSize,
                                color = ds.sub,
                            )
                        }
                        val dueColor = when {
                            overdue -> ds.danger
                            urgent -> ds.accentText
                            else -> ds.sub
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = NexioIcons.Alarm,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = dueColor,
                            )
                            Text(
                                text = if (overdue) "已逾期 $dueText" else dueText,
                                fontSize = AppUiTokens.FootnoteSize,
                                lineHeight = 17.sp,
                                fontWeight = if (overdue || urgent) FontWeight.Medium else FontWeight.Normal,
                                color = dueColor,
                                maxLines = 1,
                            )
                        }
                    }
                    if (highlighted) {
                        Text(
                            text = "· 已定位",
                            fontSize = AppUiTokens.FootnoteSize,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = ds.accentText,
                            maxLines = 1,
                        )
                    }
                }
            }

            FlatIconButton(
                onClick = onDelete,
                minWidth = 44.dp,
                minHeight = 44.dp,
                modifier = Modifier.semantics { contentDescription = "删除待办：${item.text}" },
            ) {
                Icon(NexioIcons.Delete, null, Modifier.size(20.dp), tint = ds.sub)
            }
        }
    }
}

@Composable
private fun TodoAppearanceCard(accent: Color, emphasize: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val cardConfig = LocalCardAppearance.current
    val stripColor = accent.takeIf { emphasize }
    val stripClearance = if (cardConfig.style.usesAccentStrip && stripColor != null) 4.dp else 0.dp
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        accentStripColor = stripColor,
        cardTintColor = accent,
    ) {
        Column(Modifier.fillMaxWidth().padding(start = stripClearance), content = content)
    }
}

@Composable
private fun TodoEmptyCard(
    title: String,
    message: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val ds = LocalDs.current
    AppCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
        Text(title, fontSize = AppUiTokens.CardTitleSize, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = ds.text)
        Text(message, fontSize = 14.sp, lineHeight = 21.sp, color = ds.sub, modifier = Modifier.padding(top = 8.dp))
        if (actionText != null && onAction != null) {
            SettingActionText(
                text = actionText,
                onClick = onAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            )
        }
    }
}

/** 仅在待办页处于前台可见且页面活跃时运行的分钟级时钟；跨午夜或过截止自动刷新状态。 */
@Composable
private fun rememberTodoMinuteClock(active: Boolean): State<Long> {
    val owner = LocalLifecycleOwner.current
    val clock = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(owner, active) {
        if (active) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (currentCoroutineContext().isActive) {
                    val now = System.currentTimeMillis()
                    clock.longValue = now
                    delay((60_000L - now % 60_000L).coerceAtLeast(1L))
                }
            }
        }
    }
    return clock
}
