// Course timing and grouping are GDUST local logic; presentation uses NexioUI.
package com.menglimi.gdust.v2.ui.screens

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.All
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Email
import com.haooz.nexioui.icon.extended.GridView
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.data.CalendarInfo
import com.menglimi.gdust.v2.data.CourseBlock
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.data.TodoKind
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.DateCourseStatus as TodayCourseStatus
import com.menglimi.gdust.v2.ui.LocalCardAppearance
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.LocalPageActive
import com.menglimi.gdust.v2.ui.NexioPageScaffold
import com.menglimi.gdust.v2.ui.NexioTopBarGlassIconButton
import com.menglimi.gdust.v2.ui.dateContentSlideOffset
import com.menglimi.gdust.v2.ui.dateSwipe
import com.menglimi.gdust.v2.ui.schedule.CellLesson
import com.menglimi.gdust.v2.ui.schedule.CourseColors
import com.menglimi.gdust.v2.ui.schedule.ScheduleLessonSheet
import com.menglimi.gdust.v2.ui.schedule.ScheduleTimes
import com.menglimi.gdust.v2.ui.schedule.aggregateCellLessons
import com.menglimi.gdust.v2.ui.schedule.scheduleDisplayBlocks
import com.menglimi.gdust.v2.ui.todayEndedCourseExpansionKey
import com.menglimi.gdust.v2.ui.wallpaperTextSurface
import com.menglimi.gdust.v2.work.PowerWorker
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun TodayScreen(
    repo: Repository,
    calendar: CalendarInfo?,
    blocks: List<CourseBlock>,
    onOpenNotices: () -> Unit = {},
    unreadCount: Int = 0,
    onOpenSchedule: () -> Unit = {},
    onImport: () -> Unit = {},
    onOpenServices: () -> Unit = {},
    onService: (CampusService) -> Unit = {},
    hasImportedSchedule: Boolean = blocks.isNotEmpty(),
    serviceSummary: String = "",
    onServices: (() -> Unit)? = null,
    scheduleSource: String = "legacy",
) {
    val ds = LocalDs.current
    val context = LocalContext.current
    val store = remember(repo) { repo.store }
    val active = LocalPageActive.current
    val now by rememberTodayMinuteClock(active)
    val today = now.toLocalDate()
    // null 表示跟随真实今天，跨午夜自动更新；浏览其他日时保留绝对日期。
    var selectedEpochDay by rememberSaveable(calendar?.year, calendar?.semester, calendar?.startDate) {
        mutableStateOf<Long?>(null)
    }
    val selectedDate = selectedEpochDay?.let(LocalDate::ofEpochDay) ?: today
    var dateDirection by remember { mutableIntStateOf(1) }
    val direction by rememberUpdatedState(dateDirection)
    val selectDate: (LocalDate) -> Unit = { date ->
        dateDirection = date.compareTo(selectedDate).coerceIn(-1, 1)
        selectedEpochDay = date.takeUnless { it == today }?.toEpochDay()
    }
    val anchorSyncAt = store.lastSyncAt.takeIf { scheduleSource == "zf_term" && it > 0L }
    val anchorEpochDay by rememberSaveable(calendar, scheduleSource, anchorSyncAt) {
        mutableStateOf(
            (anchorSyncAt?.let {
                Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
            } ?: today).toEpochDay(),
        )
    }
    val schedule = remember(blocks, calendar, scheduleSource, hasImportedSchedule, anchorEpochDay) {
        TodaySchedule(blocks, calendar, scheduleSource, hasImportedSchedule || blocks.isNotEmpty(), LocalDate.ofEpochDay(anchorEpochDay))
    }
    val termStart = remember(calendar?.startDate) { ScheduleTimes.parseDate(calendar?.startDate) }
    val validBlocks = remember(blocks, termStart) { scheduleDisplayBlocks(blocks, termStart) }
    val totalWeeks = remember(calendar?.allWeek, validBlocks) {
        maxOf(calendar?.allWeek?.takeIf { it > 0 } ?: 20, validBlocks.maxOfOrNull { it.week } ?: 1)
    }
    val selectedWeek = schedule.weekAt(selectedDate)
    val weekText = when {
        selectedWeek == null -> if (hasImportedSchedule || blocks.isNotEmpty()) "按课程日期展示" else "导入课表，查看安排"
        selectedWeek <= 0 -> "学期尚未开始"
        calendar != null && calendar.allWeek > 0 && selectedWeek > calendar.allWeek -> "本学期已结束"
        else -> "第 $selectedWeek 周"
    }
    val selectedAgenda = remember(schedule, selectedDate, now) { schedule.agendaAt(selectedDate, now) }
    val statsText = remember(selectedAgenda, selectedDate, today, now) {
        todayAgendaStatsText(selectedAgenda, selectedDate == today, now, selectedDate)
    }
    val preferences = remember(context) { context.getSharedPreferences("gdust_cache", Context.MODE_PRIVATE) }
    var showTeacher by remember(store) { mutableStateOf(store.showTeacherOnCard) }
    DisposableEffect(preferences, store) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == "card_teacher") showTeacher = store.showTeacherOnCard
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    var todos by remember(store) { mutableStateOf(store.loadTodos()) }
    DisposableEffect(store, active) {
        val stop = if (active) store.observeTodos { todos = store.loadTodos() } else null
        if (active) todos = store.loadTodos()
        onDispose { stop?.invoke() }
    }
    val nowMs = remember(now) { now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val (pendingTodos, overdueTodos, nextDue) = remember(todos, nowMs) {
        val pending = todos.filterNot { it.done }
        val overdue = pending.count { it.dueAt > 0 && it.dueAt < nowMs }
        val upcoming = pending.filter { it.dueAt >= nowMs }.minByOrNull { it.dueAt }
        Triple(pending, overdue, upcoming)
    }
    var hasPower by remember(store) { mutableStateOf(store.hasPowerBinding) }
    var roomName by remember(store) { mutableStateOf(store.powerRoomName) }
    var reading by remember(context) { mutableStateOf(PowerWorker.cachedReading(context)) }
    DisposableEffect(store, context, active) {
        val powerPreferences = context.getSharedPreferences("gdust_power", Context.MODE_PRIVATE)
        val refresh = {
            hasPower = store.hasPowerBinding
            roomName = store.powerRoomName
            reading = PowerWorker.cachedReading(context)
        }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refresh() }
        if (active) {
            refresh()
            powerPreferences.registerOnSharedPreferenceChangeListener(listener)
        }
        onDispose { powerPreferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(selectedDate) { listState.scrollToItem(0) }
    var expandedDayList by rememberSaveable(calendar?.year, calendar?.semester, calendar?.startDate) { mutableStateOf(false) }
    var shortcutsExpanded by remember { mutableStateOf(false) }
    var selectedCourse by remember { mutableStateOf<CourseBlock?>(null) }
    var showLessonSheet by remember { mutableStateOf(false) }
    LaunchedEffect(active) { if (!active) shortcutsExpanded = false }

    val openCourseDetail: (CourseBlock) -> Unit = { block ->
        selectedCourse = block
        showLessonSheet = true
    }

    // 壁纸采样与文字保护由 AppCard 统一处理，页面沿用全局材质选择。
    NexioPageScaffold(
        title = "${selectedDate.monthValue}月${selectedDate.dayOfMonth}日 ${ScheduleTimes.dayNames[selectedDate.dayOfWeek.value - 1]}",
        hasBottomBar = true,
        endAction = { backdrop, backdropAlpha, shadowAlpha ->
            Box {
                NexioTopBarGlassIconButton(
                    icon = if (shortcutsExpanded) NexioIcons.Close else NexioIcons.All,
                    contentDescription = if (shortcutsExpanded) "收起校园快捷入口" else
                        "展开公告与校园服务${if (unreadCount > 0) "，$unreadCount 条公告未读" else ""}",
                    onClick = { shortcutsExpanded = !shortcutsExpanded },
                    backdrop = backdrop,
                    backdropAlpha = backdropAlpha,
                    shadowAlpha = shadowAlpha,
                )
                if (unreadCount > 0) {
                    Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(6.dp).background(ds.danger, CircleShape))
                }
                if (active && shortcutsExpanded) {
                    NexioPopupMenu(
                        items = listOf(
                            NexioPopupMenuItem(
                                label = "学校公告",
                                icon = NexioIcons.Email,
                                badge = unreadCount.takeIf { it > 0 }?.let { if (it > 99) "99+" else it.toString() },
                                onClick = { shortcutsExpanded = false; onOpenNotices() },
                            ),
                            NexioPopupMenuItem(
                                label = "全部校园服务",
                                icon = NexioIcons.GridView,
                                onClick = { shortcutsExpanded = false; onOpenServices() },
                            ),
                        ),
                        onDismiss = { shortcutsExpanded = false },
                        offsetY = 48.dp,
                    )
                }
            }
        },
    ) { scaffoldPadding, _, _ ->
        val pagePad = nexioPagePadding()
        LazyColumn(
            modifier = Modifier.fillMaxSize()
                .dateSwipe { offset -> selectDate(selectedDate.plusDays(offset.toLong())) }
                .overScrollVertical().scrollEndHaptic(),
            state = listState,
            contentPadding = PaddingValues(
                start = pagePad,
                end = pagePad,
                top = scaffoldPadding.calculateTopPadding(),
                bottom = scaffoldPadding.calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
        ) {
            item(key = "today-date-navigation") {
                TodayDateNavigation(
                    weekText = weekText,
                    statsText = statsText,
                    isToday = selectedDate == today,
                    expanded = expandedDayList,
                    onToggle = { expandedDayList = !expandedDayList },
                    onDayOffset = { selectDate(selectedDate.plusDays(it.toLong())) },
                    onToday = { selectDate(today) },
                )
            }
            item(key = "today-date-content") {
                AnimatedContent(
                    targetState = selectedDate,
                    transitionSpec = {
                        (slideInHorizontally(tween(180, easing = FastOutSlowInEasing)) {
                            dateContentSlideOffset(it, direction, entering = true)
                        } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(tween(140, easing = FastOutSlowInEasing)) {
                                dateContentSlideOffset(it, direction, entering = false)
                            } + fadeOut(tween(120))) using null
                    },
                    label = "today-date-content",
                ) { date ->
                    val agenda = remember(schedule, date, now) { schedule.agendaAt(date, now) }
                    TodayAgendaContent(
                        agenda = agenda,
                        date = date,
                        now = now,
                        calendar = calendar,
                        preferences = preferences,
                        showTeacher = showTeacher,
                        source = scheduleSource,
                        onCourseClick = openCourseDetail,
                        onOpenSchedule = onOpenSchedule,
                        onImport = onImport,
                    )
                }
            }
            item(key = "today-power") {
                val odd = reading?.detail?.odd.takeIf { hasPower }
                val powerAccent = when {
                    odd == null -> ds.accent
                    odd < store.warnThreshold -> SettingsAccents.Orange
                    else -> ds.success
                }
                TodayAppearanceCard(powerAccent, hero = true) {
                    SettingOption(
                        title = "宿舍电量",
                        subtitle = when {
                            !hasPower -> "绑定宿舍，查看剩余电量"
                            odd == null -> roomName.ifBlank { "已绑定宿舍" } + " · 暂无缓存"
                            else -> roomName.ifBlank { "已绑定宿舍" } + " · 本地缓存 ${dashboardTime(reading!!.updatedAt)}"
                        },
                        detail = odd?.let { "%.1f 度".format(it) } ?: if (hasPower) "查看" else "未绑定",
                        onClick = { if (active) onService(CampusService.POWER) },
                    )
                }
            }
            item(key = "today-overview") {
                TodayAppearanceCard(ds.accent, hero = true) {
                    SettingOption(
                        title = "待办事项 · ${pendingTodos.size}",
                        subtitle = if (overdueTodos > 0) "$overdueTodos 项已到期" else
                            nextDue?.let { "最近到期 ${dashboardTime(it.dueAt)} · ${it.text}" } ?: "查看作业、考试与日常安排",
                        danger = overdueTodos > 0,
                        onClick = { if (active) onService(CampusService.TODO) },
                    )
                    SettingDivider()
                    SettingOption(
                        title = "学校公告",
                        subtitle = if (unreadCount > 0) "$unreadCount 条未读公告" else "查看学校最新通知",
                        onClick = onOpenNotices,
                    )
                    if (serviceSummary.isNotBlank() && onServices != null) {
                        SettingDivider()
                        SettingOption(
                            title = "服务连接",
                            subtitle = serviceSummary.replace('\n', ' '),
                            onClick = onServices,
                        )
                    }
                }
            }
        }
    }

    if (active) {
        val normalizedSelected = remember(selectedCourse, termStart) {
            selectedCourse?.let { block ->
                scheduleDisplayBlocks(listOf(block), termStart).firstOrNull() ?: block
            }
        }
        val selectedLessons = remember(normalizedSelected, validBlocks) {
            val target = normalizedSelected ?: return@remember emptyList()
            val aggregated = aggregateCellLessons(target, validBlocks)
            if (aggregated.isNotEmpty()) aggregated
            else listOf(
                CellLesson(
                    name = target.name,
                    room = target.room,
                    teacher = target.teacher,
                    startSection = target.startSection,
                    endSection = target.endSection,
                    weeks = listOfNotNull(target.week.takeIf { it > 0 }),
                ),
            )
        }
        ScheduleLessonSheet(
            show = showLessonSheet,
            lessons = selectedLessons,
            week = normalizedSelected?.week?.takeIf { it > 0 } ?: selectedWeek?.takeIf { it > 0 } ?: calendar?.week ?: 1,
            allWeeks = totalWeeks,
            onDismiss = { showLessonSheet = false },
            onDismissFinished = { selectedCourse = null },
            onAddTodo = { lesson ->
                runCatching {
                    store.addTodo(
                        text = "${lesson.name} · 课后作业",
                        kind = TodoKind.HOMEWORK,
                        course = lesson.name,
                    )
                }.onSuccess { updated ->
                    todos = updated
                    Toast.makeText(context, "已加入待办：${lesson.name}", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "加入待办失败，请重试", Toast.LENGTH_SHORT).show()
                }
            },
            secondaryActionText = "前往周课表",
            onSecondaryAction = {
                showLessonSheet = false
                onOpenSchedule()
            },
        )
    }
}

private fun todayAgendaStatsText(
    agenda: TodayAgenda,
    isToday: Boolean,
    now: LocalDateTime,
    date: LocalDate,
): String {
    if (agenda.courses.isEmpty()) {
        return when (agenda.dataState) {
            TodayAgendaDataState.Confirmed -> "暂无课程"
            else -> agenda.summary.trailing
        }
    }
    if (!isToday) return "${agenda.courses.size} 门 · 课程预览"
    val counts = agenda.courses.groupingBy { it.statusAt(now, date) }.eachCount()
    val ongoing = counts[TodayCourseStatus.Ongoing] ?: 0
    val notStarted = counts[TodayCourseStatus.NotStarted] ?: 0
    val ended = counts[TodayCourseStatus.Ended] ?: 0
    val unknown = counts[TodayCourseStatus.Unknown] ?: 0
    if (ended == agenda.courses.size && ongoing == 0 && notStarted == 0 && unknown == 0) {
        return "${agenda.courses.size} 门 · 今日课程已全部结束"
    }
    val parts = buildList {
        add("${agenda.courses.size} 门")
        if (ongoing > 0) add("进行 $ongoing")
        if (notStarted > 0) add("待上 $notStarted")
        if (ended > 0) add("结束 $ended")
        if (unknown > 0) add("待确认 $unknown")
    }
    return parts.joinToString(" · ")
}

@Composable
private fun TodayDateNavigation(
    weekText: String,
    statsText: String,
    isToday: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDayOffset: (Int) -> Unit,
    onToday: () -> Unit,
) {
    val ds = LocalDs.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) -90f else 90f,
        label = "today_date_chevron",
    )
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(ContinuousRoundedRectangle(AppUiTokens.ItemCorner))
                .wallpaperTextSurface()
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = if (expanded) "已展开" else "已收起" }
                .padding(horizontal = AppUiTokens.TextInset, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    weekText,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium,
                    color = ds.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (statsText.isNotBlank()) {
                    Text(
                        statsText,
                        fontSize = AppUiTokens.FootnoteSize,
                        lineHeight = 17.sp,
                        color = ds.sub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                if (isToday) "今天" else "切换日期",
                fontSize = AppUiTokens.CaptionSize,
                fontWeight = FontWeight.Medium,
                color = ds.accentText,
            )
            Icon(
                imageVector = NexioIcons.ChevronForward,
                contentDescription = if (expanded) "收起日期导航" else "展开日期导航",
                tint = ds.sub,
                modifier = Modifier.size(16.dp).rotate(chevronRotation),
            )
        }
        CardExpand(visible = expanded) {
            AppCard(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FlatIconButton(onClick = { onDayOffset(-1) }, minHeight = 44.dp, minWidth = 44.dp) {
                        Icon(NexioIcons.ChevronBackward, "前一天", tint = ds.text, modifier = Modifier.size(20.dp))
                    }
                    SettingActionText(
                        if (isToday) "今天" else "回到今天",
                        onClick = onToday,
                        modifier = Modifier.weight(1f),
                        minHeight = 44.dp,
                    )
                    FlatIconButton(onClick = { onDayOffset(1) }, minHeight = 44.dp, minWidth = 44.dp) {
                        Icon(NexioIcons.ChevronForward, "后一天", tint = ds.text, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayAgendaContent(
    agenda: TodayAgenda,
    date: LocalDate,
    now: LocalDateTime,
    calendar: CalendarInfo?,
    preferences: SharedPreferences,
    showTeacher: Boolean,
    source: String,
    onCourseClick: (CourseBlock) -> Unit,
    onOpenSchedule: () -> Unit,
    onImport: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap)) {
        agenda.nextCourse?.let { course ->
            TodayNextCourse(course, now, date, showTeacher) { onCourseClick(course.block) }
        }
        if (agenda.courses.isEmpty()) {
            val label = if (date == now.toLocalDate()) "今天" else "这天"
            val missing = agenda.dataState == TodayAgendaDataState.CoverageMissing
            val notImported = agenda.dataState == TodayAgendaDataState.NotImported
            NexioStateCard(
                title = when (agenda.dataState) {
                    TodayAgendaDataState.NotImported -> "还没有导入课表"
                    TodayAgendaDataState.DateUnconfirmed -> "课表日期待确认"
                    TodayAgendaDataState.CoverageMissing -> "${label}课表尚未同步"
                    TodayAgendaDataState.Confirmed -> "${label}没有课程"
                },
                message = when (agenda.dataState) {
                    TodayAgendaDataState.NotImported -> "导入本学期课表后，今日课程和下一课会显示在这里。"
                    TodayAgendaDataState.DateUnconfirmed -> "部分课程缺少日期，请检查课表中的学期设置。"
                    TodayAgendaDataState.CoverageMissing -> if (source == "portal_week")
                        "门户单周缓存未覆盖${label}，请导入整学期课表后确认。" else "现有缓存未覆盖${label}，暂时无法确认课程。"
                    TodayAgendaDataState.Confirmed -> "已导入的课表中没有${label}的安排。"
                },
                actionText = if (missing || notImported) "导入课表" else "查看课表",
                onAction = if (missing || notImported) onImport else onOpenSchedule,
            )
        } else {
            agenda.hint?.takeIf { it != "今日课程已全部结束" }?.let { hint ->
                FootnoteText(hint)
            }
            val expansionKey = todayEndedCourseExpansionKey(calendar?.year, calendar?.semester, calendar?.startDate, date)
            var endedExpanded by rememberSaveable(expansionKey) { mutableStateOf(preferences.getBoolean(expansionKey, true)) }
            TodayCourseTimeline(
                courses = if (endedExpanded) agenda.courses else agenda.groups.notEnded,
                heroCourse = agenda.nextCourse,
                now = now,
                date = date,
                showTeacher = showTeacher,
                onCourseClick = onCourseClick,
            )
            AppCard(Modifier.fillMaxWidth()) {
                if (agenda.groups.ended.isNotEmpty()) {
                    SettingOption(
                        title = "已结束课程 · ${agenda.groups.ended.size} 门",
                        switch = endedExpanded,
                        onSwitch = {
                            endedExpanded = it
                            preferences.edit().putBoolean(expansionKey, it).apply()
                        },
                    )
                    SettingDivider()
                }
                SettingOption(title = "查看完整课表", onClick = onOpenSchedule)
            }
        }
    }
}

@Composable
private fun TodayNextCourse(
    course: TodayCourse,
    now: LocalDateTime,
    date: LocalDate,
    showTeacher: Boolean,
    onClick: () -> Unit,
) {
    val ds = LocalDs.current
    val ongoing = course.statusAt(now, date) == TodayCourseStatus.Ongoing
    val boundary = if (ongoing) course.end else course.start
    TodayAppearanceCard(CourseColors.tint(course.block.name), hero = true, padded = true, onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap)) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    if (ongoing) "正在上课" else "下节课",
                    fontSize = AppUiTokens.CaptionSize,
                    fontWeight = FontWeight.Medium,
                    color = if (ongoing) ds.successText else ds.accentText,
                )
                boundary?.let {
                    Text(remainingTime(now.toLocalTime(), it, ongoing), fontSize = AppUiTokens.CaptionSize, color = ds.sub)
                }
            }
            Text(course.block.name, fontSize = AppUiTokens.HeroTitleSize, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, color = ds.text)
            Text(course.timeRange + " · " + course.sectionLabel, fontSize = 14.sp, lineHeight = 20.sp, color = ds.accentText)
            Text(course.metadata(showTeacher), fontSize = 14.sp, lineHeight = 21.sp, color = ds.sub)
        }
    }
}

@Composable
private fun TodayCourseTimeline(
    courses: List<TodayCourse>,
    heroCourse: TodayCourse?,
    now: LocalDateTime,
    date: LocalDate,
    showTeacher: Boolean,
    onCourseClick: (CourseBlock) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap)) {
        courses.groupBy {
            when (it.block.startSection) {
                in 1..4 -> "上午课程"
                in 5..8 -> "下午课程"
                in 9..Int.MAX_VALUE -> "晚上课程"
                else -> "节次待确认"
            }
        }.forEach { (label, periodCourses) ->
            SectionHeader(label)
            periodCourses.forEach { course ->
                if (heroCourse != null && course.block == heroCourse.block) {
                    TodayCompactHeroCard(course, now, date) { onCourseClick(course.block) }
                } else {
                    TodayTimelineCard(course, now, date, showTeacher) { onCourseClick(course.block) }
                }
            }
        }
    }
}

@Composable
private fun TodayCompactHeroCard(
    course: TodayCourse,
    now: LocalDateTime,
    date: LocalDate,
    onClick: () -> Unit,
) {
    val ds = LocalDs.current
    val ongoing = course.statusAt(now, date) == TodayCourseStatus.Ongoing
    val badgeShape = remember { ContinuousRoundedRectangle(100.dp) }
    val tint = CourseColors.tint(course.block.name)
    TodayAppearanceCard(tint, hero = ongoing, padded = false, onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = AppUiTokens.CardPadding, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(8.dp).background(tint, CircleShape))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    course.block.name,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Medium,
                    color = ds.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${course.timeRange} · ${course.sectionLabel}",
                    fontSize = AppUiTokens.FootnoteSize,
                    lineHeight = 17.sp,
                    color = ds.sub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .clip(badgeShape)
                    .background(if (ongoing) ds.successTint else ds.accentSoft)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (ongoing) "进行中" else "即将上课",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (ongoing) ds.successText else ds.accentText,
                )
            }
        }
    }
}

@Composable
private fun TodayTimelineCard(
    course: TodayCourse,
    now: LocalDateTime,
    date: LocalDate,
    showTeacher: Boolean,
    onClick: () -> Unit,
) {
    val ds = LocalDs.current
    val status = course.statusAt(now, date)
    val statusColor = when (status) {
        TodayCourseStatus.Ongoing -> ds.successText
        TodayCourseStatus.Unknown -> ds.danger
        else -> ds.sub
    }
    TodayAppearanceCard(
        CourseColors.tint(course.block.name),
        hero = status == TodayCourseStatus.Ongoing,
        padded = true,
        onClick = onClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(course.block.name, fontSize = AppUiTokens.CardTitleSize, lineHeight = 24.sp, fontWeight = FontWeight.Medium, color = ds.text)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(course.timeRange, fontSize = 14.sp, lineHeight = 20.sp, color = ds.accentText)
                Text(status.label, fontSize = AppUiTokens.CaptionSize, lineHeight = 20.sp, color = statusColor)
            }
            Text(
                course.sectionLabel + " · " + course.metadata(showTeacher),
                fontSize = AppUiTokens.CaptionSize,
                lineHeight = 20.sp,
                color = ds.sub,
            )
        }
    }
}

@Composable
private fun TodayAppearanceCard(
    accent: Color,
    hero: Boolean = false,
    padded: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cardConfig = LocalCardAppearance.current
    val stripColor = if (hero || padded) accent else null
    val stripClearance = if (cardConfig.style.usesAccentStrip && stripColor != null) 4.dp else 0.dp
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        accentStripColor = stripColor,
        cardTintColor = accent,
    ) {
        Column(
            Modifier.fillMaxWidth().then(
                if (padded) Modifier.padding(
                    start = AppUiTokens.CardPadding + stripClearance,
                    end = AppUiTokens.CardPadding,
                    top = AppUiTokens.CardPadding,
                    bottom = AppUiTokens.CardPadding,
                ) else Modifier.padding(start = stripClearance),
            ),
            content = content,
        )
    }
}

private val dashboardTimeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm")
private fun dashboardTime(time: Long): String = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).format(dashboardTimeFormat)

private fun remainingTime(now: LocalTime, boundary: LocalTime, inClass: Boolean): String {
    val minutes = ((Duration.between(now, boundary).toMillis() + 59_999L) / 60_000L).coerceAtLeast(1)
    val duration = when {
        minutes < 60 -> "$minutes 分钟"
        minutes % 60L == 0L -> "${minutes / 60} 小时"
        else -> "${minutes / 60} 小时 ${minutes % 60} 分钟"
    }
    return if (inClass) "距下课 $duration" else "距上课 $duration"
}

/** 页面共用一个分钟时钟；离开今日页或退到后台时停止，恢复时立即更新。 */
@Composable
private fun rememberTodayMinuteClock(active: Boolean): State<LocalDateTime> {
    val owner = LocalLifecycleOwner.current
    val clock = remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(owner, active) {
        if (active) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (currentCoroutineContext().isActive) {
                clock.value = LocalDateTime.now()
                delay((60_000L - System.currentTimeMillis() % 60_000L).coerceAtLeast(1L))
            }
        }
    }
    return clock
}
