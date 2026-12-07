// Course timing and grouping are GDUST local logic; presentation uses NexioUI.
package com.menglimi.gdust.v2.ui.screens

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.All
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.ExpandLess
import com.haooz.nexioui.icon.extended.ExpandMore
import com.haooz.nexioui.icon.extended.Info
import com.haooz.nexioui.iconbutton.IconButton as NexioIconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.softglass.shape.ContinuousCapsule
import com.menglimi.gdust.v2.data.CalendarInfo
import com.menglimi.gdust.v2.data.CourseBlock
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.LocalPageActive
import com.menglimi.gdust.v2.ui.NexioPageScaffold
import com.menglimi.gdust.v2.ui.allCoursesEnded
import com.menglimi.gdust.v2.ui.dateContentSlideOffset
import com.menglimi.gdust.v2.ui.dateCourseStatus
import com.menglimi.gdust.v2.ui.dateSwipe
import com.menglimi.gdust.v2.ui.groupDateCourses
import com.menglimi.gdust.v2.ui.isConnectedServiceSummaryPart
import com.menglimi.gdust.v2.ui.selectedScheduleWeek
import com.menglimi.gdust.v2.ui.todayAssistantCourseIndex
import com.menglimi.gdust.v2.ui.todayEndedCourseExpansionKey
import com.menglimi.gdust.v2.ui.wallpaperTextSurface
import com.menglimi.gdust.v2.ui.DateCourseStatus as TodayCourseStatus
import com.menglimi.gdust.v2.ui.schedule.ScheduleTimes
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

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
    val active = LocalPageActive.current
    val now by rememberTodayMinuteClock()
    val today = now.toLocalDate()
    // null 表示跟随真实今天，跨午夜自动更新；浏览其他日时保留绝对日期。
    var selectedEpochDay by rememberSaveable(calendar?.year, calendar?.semester, calendar?.startDate) {
        mutableStateOf<Long?>(null)
    }
    val selectedDate = selectedEpochDay?.let(LocalDate::ofEpochDay) ?: today
    val isToday = selectedDate == today
    var dateDirection by remember { mutableIntStateOf(1) }
    val direction by rememberUpdatedState(dateDirection)
    val fallbackWeekAnchorSyncAt = repo.store.lastSyncAt.takeIf { scheduleSource == "zf_term" && it > 0L }
    val fallbackWeekAnchorEpochDay by rememberSaveable(
        calendar?.year,
        calendar?.semester,
        calendar?.startDate,
        calendar?.week,
        calendar?.allWeek,
        scheduleSource,
        fallbackWeekAnchorSyncAt,
    ) {
        val anchor = fallbackWeekAnchorSyncAt?.let {
            java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        } ?: today
        mutableStateOf(anchor.toEpochDay())
    }
    val fallbackWeekAnchor = LocalDate.ofEpochDay(fallbackWeekAnchorEpochDay)
    val datedBlocks = remember(blocks) { blocks.map { it to parseScheduleDate(it.date) } }
    val selectedWeek = remember(calendar, selectedDate, fallbackWeekAnchor) {
        selectedScheduleWeek(
            parseScheduleDate(calendar?.startDate.orEmpty()),
            calendar?.week,
            fallbackWeekAnchor,
            selectedDate,
        )
    }
    val selectedCourses = remember(datedBlocks, selectedWeek, selectedDate) {
        datedBlocks.filter { (block, date) ->
            if (date != null) date == selectedDate
            else selectedWeek != null && block.week == selectedWeek && block.day == selectedDate.dayOfWeek.value
        }.map { it.first }
            .distinctBy { listOf(it.name.trim(), it.room.trim(), it.teacher.trim(), it.startSection, it.endSection) }
            .map { TodayCourse(it) }
            .sortedBy { it.block.startSection }
    }
    val imported = hasImportedSchedule || blocks.isNotEmpty()
    val selectDate: (LocalDate) -> Unit = { date ->
        dateDirection = if (date >= selectedDate) 1 else -1
        selectedEpochDay = date.takeUnless { it == today }?.toEpochDay()
    }
    val store = remember(repo) { repo.store }
    var todos by remember(store) { mutableStateOf(store.loadTodos()) }
    DisposableEffect(store, active) {
        val stop = if (active) store.observeTodos { todos = store.loadTodos() } else null
        if (active) todos = store.loadTodos()
        onDispose { stop?.invoke() }
    }
    val nowMs = now.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    val pendingTodos = todos.filterNot { it.done }
    val overdueTodos = pendingTodos.count { it.dueAt > 0 && it.dueAt < nowMs }
    val nextDue = pendingTodos.filter { it.dueAt >= nowMs }.minByOrNull { it.dueAt }
    var hasPower by remember(store) { mutableStateOf(store.hasPowerBinding) }
    var powerRoomName by remember(store) { mutableStateOf(store.powerRoomName) }
    LaunchedEffect(store, active) {
        if (active) {
            hasPower = store.hasPowerBinding
            powerRoomName = store.powerRoomName
        }
    }
    val ds = LocalDs.current
    val weekText = when {
        selectedWeek == null -> if (imported) "按课程日期展示" else "导入课表，查看安排"
        selectedWeek <= 0 -> "学期尚未开始"
        calendar != null && calendar.allWeek > 0 && selectedWeek > calendar.allWeek -> "本学期已结束"
        else -> "第 $selectedWeek 周"
    }
    val dateSubtitle = "${ScheduleTimes.dayNames[selectedDate.dayOfWeek.value - 1]} · $weekText"
    val context = LocalContext.current
    var expandedDayList by rememberSaveable(calendar?.year, calendar?.semester, calendar?.startDate) {
        mutableStateOf(false)
    }
    val listState = rememberLazyListState()
    var showTeacher by remember { mutableStateOf(store.showTeacherOnCard) }
    val expansionPreferences = remember(context) {
        context.getSharedPreferences("gdust_cache", Context.MODE_PRIVATE)
    }
    DisposableEffect(store) {
        val preferences = context.getSharedPreferences("gdust_cache", Context.MODE_PRIVATE)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == "card_teacher") showTeacher = store.showTeacherOnCard
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    LaunchedEffect(selectedDate) { listState.scrollToItem(0) }
    var shortcutsExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(active) { if (!active) shortcutsExpanded = false }

    NexioPageScaffold(
        title = if (isToday) "今日" else "${selectedDate.monthValue}月${selectedDate.dayOfMonth}日",
        hasBottomBar = true,
        floatingOverlay = { backdrop ->
            if (active) {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(
                            start = nexioPagePadding(),
                            end = nexioPagePadding(),
                            top = 12.dp,
                            bottom = AppUiTokens.BottomBarClearance + 12.dp,
                        ),
                ) {
                    val menuWidth = maxWidth.coerceAtMost(280.dp)
                    val menuMaxHeight = (maxHeight - 56.dp - AppUiTokens.CardGap).coerceIn(0.dp, 360.dp)
                    val menuOffset = with(LocalDensity.current) { -(56.dp + AppUiTokens.CardGap).roundToPx() }
                    Box(Modifier.align(Alignment.BottomEnd)) {
                        NexioIconButton(
                            icon = if (shortcutsExpanded) NexioIcons.Close else NexioIcons.All,
                            contentDescription = if (shortcutsExpanded) "收起校园快捷入口" else
                                "展开公告与校园服务${if (unreadCount > 0) "，$unreadCount 条公告未读" else ""}",
                            onClick = { shortcutsExpanded = !shortcutsExpanded },
                            backdrop = backdrop,
                            buttonHeight = 56.dp,
                            iconTint = ds.text,
                            modifier = Modifier.clearAndSetSemantics {
                                role = Role.Button
                                contentDescription = if (shortcutsExpanded) "收起校园快捷入口" else
                                    "展开公告与校园服务${if (unreadCount > 0) "，$unreadCount 条公告未读" else ""}"
                                stateDescription = if (shortcutsExpanded) "已展开" else "已收起"
                                onClick {
                                    shortcutsExpanded = !shortcutsExpanded
                                    true
                                }
                            },
                        )
                        if (unreadCount > 0) {
                            Box(
                                Modifier.align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                                    .size(8.dp)
                                    .background(ds.danger, CircleShape),
                            )
                        }
                        if (shortcutsExpanded) {
                            Popup(
                                alignment = Alignment.BottomEnd,
                                offset = IntOffset(0, menuOffset),
                                onDismissRequest = { shortcutsExpanded = false },
                                properties = PopupProperties(focusable = true),
                            ) {
                                AppCard(
                                    modifier = Modifier.width(menuWidth).heightIn(max = menuMaxHeight),
                                ) {
                                    Column(Modifier.verticalScroll(rememberScrollState())) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                                .clickable(role = Role.Button) {
                                                    shortcutsExpanded = false
                                                    onOpenNotices()
                                                }
                                                .padding(AppUiTokens.CardPadding),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Icon(NexioIcons.Info, contentDescription = null, tint = ds.text, modifier = Modifier.size(22.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text("学校公告", fontSize = AppUiTokens.CardTitleSize, color = ds.text)
                                                if (unreadCount > 0) {
                                                    Text(
                                                        "$unreadCount 条未读",
                                                        fontSize = AppUiTokens.FootnoteSize,
                                                        color = ds.danger,
                                                    )
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                                .clickable(role = Role.Button) {
                                                    shortcutsExpanded = false
                                                    onOpenServices()
                                                }
                                                .padding(AppUiTokens.CardPadding),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Icon(NexioIcons.All, contentDescription = null, tint = ds.text, modifier = Modifier.size(22.dp))
                                            Text(
                                                "全部校园服务",
                                                modifier = Modifier.weight(1f),
                                                fontSize = AppUiTokens.CardTitleSize,
                                                color = ds.text,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { scaffoldPadding, _, _ ->
        val pagePad = nexioPagePadding()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .dateSwipe { offset -> selectDate(selectedDate.plusDays(offset.toLong())) }
                .overScrollVertical()
                .scrollEndHaptic(),
            state = listState,
            contentPadding = PaddingValues(
                start = pagePad,
                end = pagePad,
                top = scaffoldPadding.calculateTopPadding(),
                bottom = scaffoldPadding.calculateBottomPadding() + 56.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "today-date-subtitle") {
                PageSubtitle(dateSubtitle)
            }
            item(key = "today-shortcuts") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampusMetricColumn(
                        label = "待办",
                        value = pendingTodos.size.toString(),
                        modifier = Modifier.weight(1f),
                        description = when {
                            overdueTodos > 0 -> "$overdueTodos 项已到期"
                            nextDue != null -> "最近到期 ${dashboardTime(nextDue.dueAt)}"
                            else -> "作业、考试与日常事项"
                        },
                        warning = overdueTodos > 0,
                        onClick = { if (active) onService(CampusService.TODO) },
                    )
                    CampusMetricColumn(
                        label = "电量",
                        value = if (hasPower) "已绑定" else "未绑定",
                        modifier = Modifier.weight(1f),
                        description = if (hasPower) powerRoomName.substringAfterLast('·').trim().ifBlank { "查看电量" }
                            else "绑定宿舍",
                        warning = false,
                        onClick = { if (active) onService(CampusService.POWER) },
                        textStatus = true,
                        positiveStatus = hasPower,
                    )
                }
            }
            if (serviceSummary.isNotBlank() && onServices != null) {
                item(key = "service-connections") {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .clickable(role = Role.Button, onClick = onServices)
                            .padding(horizontal = AppUiTokens.TextInset),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("服务连接", fontSize = AppUiTokens.CaptionSize, fontWeight = FontWeight.Medium, color = ds.text)
                        Text(
                            buildAnnotatedString {
                                serviceSummary.split('·', '\n').forEachIndexed { index, part ->
                                    if (index > 0) append(" · ")
                                    withStyle(SpanStyle(color = if (isConnectedServiceSummaryPart(part)) ds.successText else ds.sub)) {
                                        append(part.trim())
                                    }
                                }
                            },
                            fontSize = AppUiTokens.FootnoteSize,
                            lineHeight = 17.sp,
                            color = ds.sub,
                            modifier = Modifier.weight(1f).padding(start = 10.dp, top = 8.dp, bottom = 8.dp),
                        )
                        Icon(NexioIcons.ChevronForward, contentDescription = "服务连接状态", tint = ds.sub, modifier = Modifier.size(18.dp))
                    }
                }
            }
            val statusCounts = selectedCourses.map { it.statusAt(now, selectedDate) }
                .fold(Triple(0, 0, 0)) { (pending, ongoing, unknown), status ->
                    Triple(
                        pending + if (status == TodayCourseStatus.NotStarted) 1 else 0,
                        ongoing + if (status == TodayCourseStatus.Ongoing) 1 else 0,
                        unknown + if (status == TodayCourseStatus.Unknown) 1 else 0,
                    )
                }
            val selectedDateWeekStart = selectedDate.minusDays((selectedDate.dayOfWeek.value - 1).toLong())
            val selectedDateCovered = datedBlocks.any { (block, blockDate) ->
                if (blockDate != null) blockDate.minusDays((blockDate.dayOfWeek.value - 1).toLong()) == selectedDateWeekStart
                else selectedWeek != null && block.week == selectedWeek
            }
            val agendaDataState = todayAgendaDataState(
                imported = imported,
                scheduleSource = scheduleSource,
                dateWeek = selectedWeek,
                hasUndatedBlocks = datedBlocks.any { it.second == null },
                hasBlocksInSelectedWeek = selectedDateCovered,
            )
            val agendaSummary = todayAgendaSummary(
                isToday = isToday,
                total = selectedCourses.size,
                notStarted = statusCounts.first,
                ongoing = statusCounts.second,
                ended = (selectedCourses.size - statusCounts.first - statusCounts.second - statusCounts.third)
                    .coerceAtLeast(0),
                unknown = statusCounts.third,
                hasCourses = selectedCourses.isNotEmpty(),
                dataState = agendaDataState,
            )
            item(key = "today-agenda-overview") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                        SectionHeader(
                            "全天课程 · ${selectedDate.monthValue}月${selectedDate.dayOfMonth}日",
                            modifier = Modifier.weight(1f),
                            trailing = if (isToday) null else "课程预览",
                        )
                        Box(
                            Modifier.size(40.dp)
                                .clickable(role = Role.Button) { expandedDayList = !expandedDayList }
                                .semantics { stateDescription = if (expandedDayList) "已展开" else "已收起" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (expandedDayList) NexioIcons.ExpandLess else NexioIcons.ExpandMore,
                                contentDescription = if (expandedDayList) "收起日期切换" else "展开日期切换",
                                tint = ds.sub,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    CardExpand(visible = expandedDayList) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            listOf(
                                "前一天" to { selectDate(selectedDate.minusDays(1)) },
                                (if (isToday) "今天" else "回到今天") to { selectDate(today) },
                                "后一天" to { selectDate(selectedDate.plusDays(1)) },
                            ).forEach { (label, onClick) ->
                                Box(
                                    Modifier.weight(1f).heightIn(min = 40.dp)
                                        .clickable(role = Role.Button, onClick = onClick)
                                        .padding(horizontal = 4.dp, vertical = 6.dp).wallpaperTextSurface(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        label,
                                        fontSize = AppUiTokens.CaptionSize,
                                        textAlign = TextAlign.Center,
                                        color = if (label == "前一天" || label == "后一天") ds.sub else ds.accentText,
                                        fontWeight = if (label == "今天") FontWeight.SemiBold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = AppUiTokens.TextInset - 4.dp)
                            .heightIn(min = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            agendaSummary.title,
                            fontSize = AppUiTokens.CaptionSize,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = ds.text,
                            modifier = Modifier.wallpaperTextSurface(),
                        )
                        if (agendaSummary.trailing.isNotBlank()) {
                            Text(
                                agendaSummary.trailing,
                                fontSize = AppUiTokens.FootnoteSize,
                                lineHeight = 17.sp,
                                color = ds.sub,
                                modifier = Modifier.wallpaperTextSurface(),
                            )
                        }
                    }
                }
            }
            item(key = "today-date-content") {
                AnimatedContent(
                    targetState = selectedDate,
                    transitionSpec = {
                        (slideInHorizontally(tween(180, easing = FastOutSlowInEasing)) {
                            dateContentSlideOffset(it, direction, entering = true)
                        } +
                            fadeIn(tween(180, easing = FastOutSlowInEasing))) togetherWith
                            (slideOutHorizontally(tween(140, easing = FastOutSlowInEasing)) {
                                dateContentSlideOffset(it, direction, entering = false)
                            } + fadeOut(tween(120, easing = FastOutSlowInEasing))) using null
                    },
                    label = "today-date-content",
                ) { date ->
                    val dateWeek = remember(calendar, date, fallbackWeekAnchor) {
                        selectedScheduleWeek(
                            parseScheduleDate(calendar?.startDate.orEmpty()),
                            calendar?.week,
                            fallbackWeekAnchor,
                            date,
                        )
                    }
                    val dateCourses = remember(datedBlocks, date, dateWeek) {
                        datedBlocks.filter { (block, blockDate) ->
                            if (blockDate != null) blockDate == date
                            else dateWeek != null && block.week == dateWeek && block.day == date.dayOfWeek.value
                        }.map { it.first }
                            .distinctBy { listOf(it.name.trim(), it.room.trim(), it.teacher.trim(), it.startSection, it.endSection) }
                            .map(::TodayCourse)
                            .sortedBy { it.block.startSection }
                    }
                    val dateIsToday = date == today
                    val dateLabel = if (dateIsToday) "今天" else "这天"
                    val dateWeekStart = date.minusDays((date.dayOfWeek.value - 1).toLong())
                    val dateHasWeekCoverage = remember(datedBlocks, dateWeek, dateWeekStart) {
                        datedBlocks.any { (block, blockDate) ->
                            if (blockDate != null) blockDate.minusDays((blockDate.dayOfWeek.value - 1).toLong()) == dateWeekStart
                            else dateWeek != null && block.week == dateWeek
                        }
                    }
                    val dateDataState = todayAgendaDataState(
                        imported = imported,
                        scheduleSource = scheduleSource,
                        dateWeek = dateWeek,
                        hasUndatedBlocks = datedBlocks.any { it.second == null },
                        hasBlocksInSelectedWeek = dateHasWeekCoverage,
                    )
                    val dateMissingDates = dateDataState == TodayAgendaDataState.DateUnconfirmed
                    val dateCoverageMissing = dateDataState == TodayAgendaDataState.CoverageMissing

                    if (!imported) {
                        TodayEmptyCard(
                            title = "还没有导入课表",
                            message = "导入本学期课表后，今日课程和下一课会显示在这里。",
                            action = "导入课表",
                            onAction = onImport,
                        )
                    } else if (dateCourses.isEmpty()) {
                        TodayEmptyCard(
                            title = when {
                                dateMissingDates -> "课表日期待确认"
                                dateCoverageMissing -> if (dateIsToday) "今日课表尚未同步" else "所选日期课表尚未同步"
                                else -> "${dateLabel}没有课程"
                            },
                            message = when {
                                dateMissingDates -> "部分课程缺少日期，请检查课表中的学期设置。"
                                dateCoverageMissing && scheduleSource == "portal_week" -> "门户单周缓存未覆盖${dateLabel}，请导入整学期课表后确认。"
                                dateCoverageMissing -> "现有缓存未覆盖${dateLabel}，暂时无法确认课程。"
                                else -> "已导入的课表中没有${dateLabel}的安排。"
                            },
                            action = if (dateCoverageMissing && !dateMissingDates) "导入课表" else "查看课表",
                            onAction = if (dateCoverageMissing && !dateMissingDates) onImport else onOpenSchedule,
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (dateIsToday && allCoursesEnded(dateCourses.map { it.statusAt(now, date) })) {
                                Text(
                                    "今日课程已全部结束",
                                    fontSize = AppUiTokens.CaptionSize,
                                    color = ds.sub,
                                    modifier = Modifier.padding(horizontal = AppUiTokens.TextInset, vertical = 2.dp)
                                        .wallpaperTextSurface(),
                                )
                            }
                            val courseHint = when {
                                dateMissingDates || dateCourses.any { it.statusAt(now, date) == TodayCourseStatus.Unknown } ->
                                    "部分课程日期或时间待确认，请以完整课表为准"
                                dateCourses.count { it.statusAt(now, date) == TodayCourseStatus.Ongoing } > 1 ->
                                    "课程时间重叠，请查看下方安排"
                                else -> null
                            }
                            if (courseHint != null) {
                                Text(courseHint, fontSize = 12.sp, lineHeight = 18.sp, color = ds.sub,
                                    modifier = Modifier.padding(horizontal = AppUiTokens.TextInset).wallpaperTextSurface())
                            }
                            val courseGroups = remember(dateCourses, now, date) {
                                groupDateCourses(dateCourses) { it.statusAt(now, date) }
                            }
                            if (courseGroups.notEnded.isNotEmpty()) {
                                TodayCourseTimeline(courseGroups.notEnded, now, date, showTeacher, onOpenSchedule)
                            }
                            if (courseGroups.ended.isNotEmpty()) {
                                val expansionKey = todayEndedCourseExpansionKey(
                                    calendar?.year, calendar?.semester, calendar?.startDate, date,
                                )
                                var endedExpanded by rememberSaveable(expansionKey) {
                                    mutableStateOf(expansionPreferences.getBoolean(expansionKey, false))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        .clickable(role = Role.Button) {
                                            endedExpanded = !endedExpanded
                                            expansionPreferences.edit().putBoolean(expansionKey, endedExpanded).apply()
                                        }
                                        .semantics { stateDescription = if (endedExpanded) "已展开" else "已折叠" }
                                        .padding(horizontal = AppUiTokens.TextInset),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "已结束课程 · ${courseGroups.ended.size} 门",
                                        modifier = Modifier.weight(1f),
                                        fontSize = AppUiTokens.CaptionSize,
                                        color = ds.sub,
                                    )
                                    Icon(
                                        if (endedExpanded) NexioIcons.ExpandLess else NexioIcons.ExpandMore,
                                        contentDescription = if (endedExpanded) "收起已结束课程" else "展开已结束课程",
                                        tint = ds.sub,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                CardExpand(visible = endedExpanded) {
                                    TodayCourseTimeline(courseGroups.ended, now, date, showTeacher, onOpenSchedule)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp)
                                    .clickable(role = Role.Button, onClick = onOpenSchedule)
                                    .padding(horizontal = AppUiTokens.TextInset),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("查看完整课表", fontSize = 13.sp, color = ds.accentText,
                                    modifier = Modifier.weight(1f).wallpaperTextSurface())
                                Icon(NexioIcons.ChevronForward, contentDescription = null, tint = ds.sub,
                                    modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CampusMetricColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    description: String,
    warning: Boolean,
    onClick: () -> Unit,
    textStatus: Boolean = false,
    positiveStatus: Boolean = false,
) {
    val ds = LocalDs.current
    Column(
        modifier = modifier.heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = "$label，$value。$description"
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth().wallpaperTextSurface(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, fontSize = AppUiTokens.CaptionSize, color = ds.sub,
                modifier = Modifier.weight(1f))
            Text(
                value,
                fontSize = if (textStatus) 15.sp else 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    positiveStatus -> ds.successText
                    textStatus -> ds.sub
                    else -> ds.text
                },
                maxLines = 1,
            )
        }
        Text(
            description,
            fontSize = AppUiTokens.FootnoteSize,
            lineHeight = 17.sp,
            color = if (warning) ds.danger else ds.sub,
            modifier = Modifier.padding(top = 2.dp).wallpaperTextSurface(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun dashboardTime(time: Long): String = java.time.Instant.ofEpochMilli(time)
    .atZone(java.time.ZoneId.systemDefault())
    .format(java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm"))

@Composable
private fun TodayCourseTimeline(
    courses: List<TodayCourse>,
    now: LocalDateTime,
    date: LocalDate,
    showTeacher: Boolean,
    onOpenSchedule: () -> Unit,
) {
    val ds = LocalDs.current
    val nextIndex = if (date == now.toLocalDate()) {
        todayAssistantCourseIndex(courses.map { it.statusAt(now, date) })
    } else null
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf("上午" to 1..4, "下午" to 5..8, "晚上" to 9..Int.MAX_VALUE).forEach { (label, sections) ->
            val periodCourses = courses.filter { it.block.startSection in sections }
            if (periodCourses.isNotEmpty()) {
                Text(label, fontSize = 12.sp, color = ds.sub,
                    modifier = Modifier.padding(start = AppUiTokens.TextInset, top = 4.dp).wallpaperTextSurface())
                periodCourses.forEach { course ->
                    TodayTimelineCard(course, now, date, showTeacher, onOpenSchedule,
                        focused = courses.getOrNull(nextIndex ?: -1) == course)
                }
            }
        }
        val unspecified = courses.filter { it.block.startSection < 1 }
        if (unspecified.isNotEmpty()) {
            SectionHeader("节次待确认")
            unspecified.forEach { course -> TodayTimelineCard(course, now, date, showTeacher, onOpenSchedule) }
        }
    }
}

@Composable
private fun TodayTimelineCard(
    course: TodayCourse,
    now: LocalDateTime,
    date: LocalDate,
    showTeacher: Boolean,
    onOpenSchedule: () -> Unit,
    focused: Boolean = false,
) {
    val ds = LocalDs.current
    val status = course.statusAt(now, date)
    val inClass = status == TodayCourseStatus.Ongoing
    val boundary = if (inClass) course.end else course.start
    val statusText = if (focused && boundary != null) {
        "${if (inClass) "进行中" else "下一课"} · ${remainingTime(now.toLocalTime(), boundary, inClass)}"
    } else status.label
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 68.dp)
                .clickable(role = Role.Button, onClick = onOpenSchedule)
                .padding(horizontal = AppUiTokens.TextInset, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.width(44.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                if (course.start != null && course.end != null) {
                    Text(course.start.toString(), fontSize = 12.sp, lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium, color = ds.text, modifier = Modifier.wallpaperTextSurface())
                    Text(course.end.toString(), fontSize = 12.sp, lineHeight = 16.sp, color = ds.sub,
                        modifier = Modifier.wallpaperTextSurface())
                } else {
                    Text(course.block.sectionLabel(), fontSize = 12.sp, lineHeight = 16.sp, color = ds.sub,
                        modifier = Modifier.wallpaperTextSurface())
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(course.block.name, fontSize = 16.sp, lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold, color = ds.text, modifier = Modifier.wallpaperTextSurface())
                val metadata = listOf(course.block.room.ifBlank { "教室待定" },
                    course.block.teacher.takeIf { showTeacher }.orEmpty())
                    .filter { it.isNotBlank() }.joinToString(" · ")
                if (metadata.isNotBlank()) {
                    Text(metadata, fontSize = 12.sp, lineHeight = 16.sp, color = ds.sub,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.wallpaperTextSurface())
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(course.block.sectionLabel(), fontSize = 11.sp, lineHeight = 15.sp, color = ds.sub,
                        modifier = Modifier.wallpaperTextSurface())
                    Text(statusText, fontSize = 11.sp, lineHeight = 15.sp,
                        fontWeight = if (focused) FontWeight.Medium else FontWeight.Normal,
                        modifier = Modifier.wallpaperTextSurface(),
                        color = when (status) {
                            TodayCourseStatus.NotStarted -> ds.accentText
                            TodayCourseStatus.Ongoing -> ds.successText
                            TodayCourseStatus.Ended -> ds.sub
                            TodayCourseStatus.Unknown -> ds.danger
                        })
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(start = 66.dp, end = AppUiTokens.TextInset)
            .height(0.5.dp).background(ds.sub.copy(alpha = if (ds.isDark) 0.16f else 0.10f)))
    }
}

@Composable
private fun TodayEmptyCard(title: String, message: String, action: String, onAction: () -> Unit) {
    val ds = LocalDs.current
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(AppUiTokens.CardPadding),
        onClick = onAction,
    ) {
        Text(title, fontSize = AppUiTokens.CardTitleSize, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = ds.text)
        Text(message, fontSize = 14.sp, lineHeight = 21.sp, color = ds.sub, modifier = Modifier.padding(top = 8.dp))
        Text(
            action,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = ds.accentText,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

private data class TodayCourse(val block: CourseBlock) {
    val start: LocalTime? = runCatching { LocalTime.parse(ScheduleTimes.start(block.startSection)) }.getOrNull()
    val end: LocalTime? = runCatching { LocalTime.parse(ScheduleTimes.end(block.endSection)) }.getOrNull()
    private val validTime = start != null && end != null && end.isAfter(start)
    val timeRange: String get() = if (validTime) "$start - $end" else "上课时间待确认"

    fun statusAt(now: LocalDateTime, date: LocalDate = now.toLocalDate()): TodayCourseStatus =
        dateCourseStatus(date, now, start, end)
}

private fun CourseBlock.sectionLabel(): String = when {
    startSection < 1 || endSection < startSection -> "节次待确认"
    startSection == endSection -> "第 $startSection 节"
    else -> "第 $startSection-$endSection 节"
}

private fun CourseBlock.metadata(): String = listOf(room.ifBlank { "教室待定" }, teacher).filter { it.isNotBlank() }.joinToString(" / ")

private fun parseScheduleDate(value: String): LocalDate? = runCatching {
    LocalDate.parse(value.trim().substringBefore('T').substringBefore(' ').replace('/', '-'))
}.getOrNull()

private fun remainingTime(now: LocalTime, boundary: LocalTime, inClass: Boolean): String {
    val minutes = ((Duration.between(now, boundary).toMillis() + 59_999L) / 60_000L).coerceAtLeast(1)
    val duration = when {
        minutes < 60 -> "$minutes 分钟"
        minutes % 60L == 0L -> "${minutes / 60} 小时"
        else -> "${minutes / 60} 小时 ${minutes % 60} 分钟"
    }
    return if (inClass) "距下课 $duration" else "距上课 $duration"
}

/** One clock for the page, initialized immediately; stops in background and refreshes on resume. */
@Composable
private fun rememberTodayMinuteClock(): State<LocalDateTime> {
    val owner = LocalLifecycleOwner.current
    val clock = remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (currentCoroutineContext().isActive) {
                clock.value = LocalDateTime.now()
                delay((60_000L - System.currentTimeMillis() % 60_000L).coerceAtLeast(1L))
            }
        }
    }
    return clock
}
