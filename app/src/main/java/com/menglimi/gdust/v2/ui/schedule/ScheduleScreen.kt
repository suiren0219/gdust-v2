// Course grouping and paging adapted from NexioSchedule revision 28a99a3.
// NexioUI surfaces preserve GDUST school times, preferences and date-based status.
package com.menglimi.gdust.v2.ui.schedule

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.card.PressFeedbackType
import com.haooz.nexioui.material.LocalMaterialNoneEnabled
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.data.CalendarInfo
import com.menglimi.gdust.v2.data.CourseBlock
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.data.TodoKind
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppMaterialStyle
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.AppWallpaperLayer
import com.menglimi.gdust.v2.ui.LocalCardAppearance
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.LocalPageActive
import com.menglimi.gdust.v2.ui.appCardSurface
import com.menglimi.gdust.v2.ui.hasActiveWallpaper
import com.menglimi.gdust.v2.ui.nexio.bottomBarClearance
import com.menglimi.gdust.v2.ui.rememberAppBackdrop
import com.menglimi.gdust.v2.ui.screens.NexioActionButton
import com.menglimi.gdust.v2.ui.screens.NexioStateCard
import com.menglimi.gdust.v2.ui.textContrast
import com.menglimi.gdust.v2.ui.wallpaperTextSurface
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal object ScheduleLayout {
    val RowHeight = 54.dp
    val SectionWidth = 36.dp
    val DateHeight = 40.dp
    val BreakHeight = 24.dp
    val CardGap = 2.dp

    fun sectionY(section: Int, rowHeight: Dp): Dp = rowHeight * (section - 1) +
        (if (section >= 5) BreakHeight else 0.dp) + (if (section >= 9) BreakHeight else 0.dp)
}

@Suppress("UNUSED_PARAMETER") // Legacy week callbacks remain source-compatible; the pager owns week navigation.
@Composable
fun ScheduleScreen(
    repo: Repository,
    calendar: CalendarInfo?,
    blocks: List<CourseBlock>,
    syncError: String?,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onSwitchTerm: (String) -> Unit = {},
    fullTermImported: Boolean = false,
    onImport: () -> Unit = {},
) {
    val active = LocalPageActive.current
    // One snapshot drives dates, week navigation, section markers and course status.
    val lifecycleOwner = LocalLifecycleOwner.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (currentCoroutineContext().isActive) {
                val tick = LocalDateTime.now()
                now = tick
                delay((60_000L - System.currentTimeMillis() % 60_000L).coerceAtLeast(1L))
            }
        }
    }
    val termStart = remember(calendar?.startDate) { ScheduleTimes.parseDate(calendar?.startDate) }
    val validBlocks = remember(blocks, termStart) { scheduleDisplayBlocks(blocks, termStart) }
    val totalWeeks = maxOf(calendar?.allWeek?.takeIf { it > 0 } ?: 20, validBlocks.maxOfOrNull { it.week } ?: 1)
    val currentWeek = termStart?.let { ScheduleTimes.weekAt(it, now.toLocalDate()) }
        ?: calendar?.week ?: 1
    val initialWeek = currentWeek.coerceIn(1, totalWeeks)
    val context = LocalContext.current
    val pagePadding = if (LocalConfiguration.current.screenWidthDp >= 600) 20.dp else AppUiTokens.PagePadding
    val stored = remember(context) { context.getSharedPreferences("gdust_cache", Context.MODE_PRIVATE) }
    var textScale by remember(repo) { mutableStateOf(repo.store.courseTextScale) }
    var showTeacher by remember(repo) { mutableStateOf(repo.store.showTeacherOnCard) }
    var showClassroom by remember(repo) { mutableStateOf(repo.store.showClassroomOnCard) }
    // Shared storage still defaults to 56dp/top-start. Use Nexio defaults only for unset keys.
    var rowHeight by remember(repo) {
        mutableStateOf(if (stored.contains("course_row_h")) repo.store.courseRowHeight else ScheduleLayout.RowHeight.value.toInt())
    }
    var corner by remember(repo) { mutableStateOf(repo.store.courseCorner) }
    var alignCenter by remember(repo) {
        mutableStateOf(if (stored.contains("card_align_center")) repo.store.cardAlignCenter else true)
    }
    var smartWeekend by remember(repo) { mutableStateOf(repo.store.smartHideWeekend) }
    val watchedPrefKeys = remember {
        setOf(
            "course_text_scale",
            "card_teacher",
            "card_classroom",
            "course_row_h",
            "course_corner",
            "card_align_center",
            "smart_hide_weekend",
        )
    }
    val syncDisplayPrefs = remember(repo, stored) {
        {
            textScale = repo.store.courseTextScale
            showTeacher = repo.store.showTeacherOnCard
            showClassroom = repo.store.showClassroomOnCard
            rowHeight = if (stored.contains("course_row_h")) repo.store.courseRowHeight else ScheduleLayout.RowHeight.value.toInt()
            corner = repo.store.courseCorner
            alignCenter = if (stored.contains("card_align_center")) repo.store.cardAlignCenter else true
            smartWeekend = repo.store.smartHideWeekend
        }
    }
    DisposableEffect(stored, syncDisplayPrefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key in watchedPrefKeys) syncDisplayPrefs()
        }
        stored.registerOnSharedPreferenceChangeListener(listener)
        onDispose { stored.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    LaunchedEffect(active, syncDisplayPrefs) {
        if (active) syncDisplayPrefs()
    }
    val systemFontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    var showDisplaySettings by remember { mutableStateOf(false) }
    var showTermSwitch by remember { mutableStateOf(false) }

    // Switching terms/start dates resets paging and selection even when the parent keeps this screen alive.
    key(calendar?.year, calendar?.semester, calendar?.startDate) {
        val pager = rememberPagerState(initialPage = initialWeek - 1, pageCount = { totalWeeks })
        val scope = rememberCoroutineScope()
        var selected by remember { mutableStateOf<CourseBlock?>(null) }
        var showLesson by remember { mutableStateOf(false) }
        var showWeekPicker by remember { mutableStateOf(false) }
        val displayWeek = pager.currentPage + 1
        var lastCurrentWeek by remember { mutableStateOf(currentWeek) }
        LaunchedEffect(currentWeek, totalWeeks) {
            // Follow midnight/week rollover only when the user was looking at the previous current week.
            if (pager.currentPage + 1 == lastCurrentWeek && currentWeek in 1..totalWeeks) {
                pager.scrollToPage(currentWeek - 1)
            } else if (pager.currentPage >= totalWeeks) {
                pager.scrollToPage(totalWeeks - 1)
            }
            lastCurrentWeek = currentWeek
        }
        val jumpToWeek: (Int) -> Unit = { week ->
            scope.launch { pager.animateScrollToPage((week - 1).coerceIn(0, totalWeeks - 1)) }
        }
        val blocksByWeek = remember(validBlocks) { validBlocks.groupBy { it.week } }
        val weekCounts = remember(blocksByWeek) { blocksByWeek.mapValues { it.value.size } }
        val termBlocksByDay = remember(validBlocks) { validBlocks.groupBy { it.day } }
        val ds = LocalDs.current
        val scheduleBackdrop = rememberAppBackdrop(ds.bg)
        val density = LocalDensity.current
        var headerHeight by remember { mutableStateOf(74.dp) }

        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().layerBackdrop(scheduleBackdrop)) {
                AppWallpaperLayer()
                Column(Modifier.fillMaxSize().background(Color.Transparent).statusBarsPadding()) {
                    Spacer(Modifier.height(headerHeight))
                    if (syncError != null) {
                        AppCard(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = pagePadding, vertical = 6.dp),
                            insideMargin = PaddingValues(AppUiTokens.CardPadding),
                            onClick = onImport,
                        ) {
                            Text("同步失败", color = ds.danger, fontSize = AppUiTokens.CardTitleSize, fontWeight = FontWeight.SemiBold)
                            Text(
                                "$syncError · 点击重新导入",
                                color = ds.sub,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                    HorizontalPager(
                        state = pager,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        key = { it },
                    ) { page ->
                        val week = page + 1
                        val weekBlocks = blocksByWeek[week].orEmpty()
                        WeekGrid(
                            week = week,
                            currentWeek = currentWeek,
                            totalWeeks = totalWeeks,
                            termStart = termStart,
                            blocks = weekBlocks,
                            termBlocksByDay = termBlocksByDay,
                            now = now,
                            textScale = textScale,
                            showTeacher = showTeacher,
                            showClassroom = showClassroom,
                            rowHeight = rowHeight.dp * systemFontScale,
                            cornerRadius = corner.coerceIn(6, 14).dp,
                            alignCenter = alignCenter,
                            smartHideWeekend = smartWeekend,
                            fullTermImported = fullTermImported,
                            emptyTitle = when {
                                validBlocks.isEmpty() && !fullTermImported -> "还没有课表"
                                fullTermImported && week == currentWeek -> "本周暂无课程"
                                fullTermImported -> "第 $week 周暂无课程"
                                else -> "第 $week 周尚未导入"
                            },
                            emptyMessage = if (fullTermImported) "当前教务课表中没有本周排课，调课后可从右上角菜单重新导入核对。"
                                else "导入教务学期课表，查看实际排课与完整周次。",
                            onImport = onImport,
                            onCurrentWeek = { jumpToWeek(currentWeek) },
                            onLessonClick = { selected = it; showLesson = true },
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().align(Alignment.TopCenter).statusBarsPadding()) {
                Box(Modifier.fillMaxWidth().onSizeChanged { headerHeight = with(density) { it.height.toDp() } }) {
                    ScheduleHeader(
                        week = displayWeek,
                        currentWeek = currentWeek,
                        totalWeeks = totalWeeks,
                        weekStart = ScheduleTimes.dateAt(termStart, displayWeek, 1),
                        backdrop = scheduleBackdrop,
                        onChooseWeek = { showWeekPicker = true },
                        onCurrentWeek = { jumpToWeek(currentWeek) },
                        onSwitchTerm = { showTermSwitch = true },
                        onDisplaySettings = { showDisplaySettings = true },
                        onImport = onImport,
                    )
                }
            }
        }
        // 根弹层只在活跃页组合，隐藏时保留显示标志和课程选择。
        if (active) {
            WeekPickerDialog(
                show = showWeekPicker,
                selectedWeek = displayWeek,
                currentWeek = currentWeek,
                totalWeeks = totalWeeks,
                weekCounts = weekCounts,
                fullTermImported = fullTermImported,
                onPick = { showWeekPicker = false; jumpToWeek(it) },
                onDismiss = { showWeekPicker = false },
            )
            val selectedBlock = selected
            val lessons = remember(selectedBlock, validBlocks) {
                if (selectedBlock == null) emptyList() else aggregateCellLessons(selectedBlock, validBlocks)
            }
            ScheduleLessonSheet(
                show = showLesson,
                lessons = lessons,
                week = selectedBlock?.week ?: displayWeek,
                allWeeks = totalWeeks,
                onDismiss = { showLesson = false },
                onDismissFinished = { selected = null },
                onAddTodo = { lesson ->
                    runCatching {
                        repo.store.addTodo(
                            text = "${lesson.name} · 课后作业",
                            kind = TodoKind.HOMEWORK,
                            course = lesson.name,
                        )
                    }.onSuccess {
                        Toast.makeText(context, "已加入待办：${lesson.name}", Toast.LENGTH_SHORT).show()
                    }.onFailure {
                        Toast.makeText(context, "加入待办失败，请重试", Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }
    }
    if (active) {
        ScheduleDisplayDialog(
            show = showDisplaySettings,
            textScale = textScale,
            showTeacher = showTeacher,
            showClassroom = showClassroom,
            rowHeight = rowHeight,
            corner = corner,
            alignCenter = alignCenter,
            smartWeekend = smartWeekend,
            onScale = { textScale = it; repo.store.courseTextScale = it },
            onTeacher = { showTeacher = it; repo.store.showTeacherOnCard = it },
            onClassroom = { showClassroom = it; repo.store.showClassroomOnCard = it },
            onRowHeight = { rowHeight = it; repo.store.courseRowHeight = it },
            onCorner = { corner = it; repo.store.courseCorner = it },
            onAlignCenter = { alignCenter = it; repo.store.cardAlignCenter = it },
            onSmartWeekend = { smartWeekend = it; repo.store.smartHideWeekend = it },
            onDismiss = { showDisplaySettings = false },
        )
        ScheduleTermDialog(
            show = showTermSwitch,
            year = calendar?.year.orEmpty(),
            current = calendar?.semester.orEmpty(),
            onPick = { showTermSwitch = false; onSwitchTerm(it) },
            onDismiss = { showTermSwitch = false },
        )
    }
}

@Composable
private fun WeekGrid(
    week: Int,
    currentWeek: Int,
    totalWeeks: Int,
    termStart: LocalDate?,
    blocks: List<CourseBlock>,
    termBlocksByDay: Map<Int, List<CourseBlock>>,
    now: LocalDateTime,
    textScale: Float,
    showTeacher: Boolean,
    showClassroom: Boolean,
    rowHeight: Dp,
    cornerRadius: Dp,
    alignCenter: Boolean,
    smartHideWeekend: Boolean,
    fullTermImported: Boolean,
    emptyTitle: String,
    emptyMessage: String,
    onImport: () -> Unit,
    onCurrentWeek: () -> Unit,
    onLessonClick: (CourseBlock) -> Unit,
) {
    val ds = LocalDs.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val pagePadding = if (screenWidthDp >= 600) 20.dp else AppUiTokens.PagePadding
    val today = now.toLocalDate()
    val time = now.toLocalTime()
    val days = remember(blocks, smartHideWeekend) {
        (1..7).filter { !smartHideWeekend || it <= 5 || blocks.any { block -> block.day == it } }
    }
    val dates = remember(termStart, week, days) { days.associateWith { ScheduleTimes.dateAt(termStart, week, it) } }
    // 广科作息只有 10 节；11/12 节按 Nexio 保留刻度，本地没有课就不显示这两行。
    val totalSections = remember(blocks) {
        val maxCourseSection = blocks.maxOfOrNull { it.endSection } ?: 0
        maxOf(ScheduleTimes.slots.size, maxCourseSection).coerceAtMost(ScheduleTimes.TOTAL_SECTIONS)
    }
    val gridHeight = remember(rowHeight, totalSections) { ScheduleLayout.sectionY(totalSections, rowHeight) + rowHeight }
    val currentSection = remember(dates, today, time) {
        if (dates.values.any { it == today }) ScheduleTimes.currentSection(time) else null
    }
    val currentPosition = remember(time) { ScheduleTimes.sectionPosition(time) }
    val bottomClearance = bottomBarClearance(16.dp)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val sectionWidth = remember(density, measurer, screenWidthDp) {
        with(density) {
            maxOf(
                if (screenWidthDp >= 600) 56.dp else ScheduleLayout.SectionWidth,
                measurer.measure("00:00", TextStyle(fontSize = 10.sp, lineHeight = 13.sp)).size.width.toDp() + 8.dp,
            )
        }
    }
    val dateHeight = remember(density, measurer) {
        with(density) {
            maxOf(
                ScheduleLayout.DateHeight,
                measurer.measure("周一", TextStyle(fontSize = 13.sp, lineHeight = 17.sp)).size.height.toDp() +
                    measurer.measure("12/31", TextStyle(fontSize = 11.sp, lineHeight = 15.sp)).size.height.toDp() + 8.dp,
            )
        }
    }
    val minimumDayWidth = remember(density, measurer) {
        with(density) {
            maxOf(
                44.dp * density.fontScale.coerceAtLeast(1f),
                measurer.measure("12/31", TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)).size.width.toDp() + 12.dp,
            )
        }
    }
    val dayLanesByDay = remember(blocks) {
        blocks.groupBy { it.day }.mapValues { (_, dayBlocks) ->
            groupOverlappingLessons(dayBlocks).map { group -> lessonLanes(group) }
        }
    }
    val maxOverlapLanes = remember(dayLanesByDay) {
        dayLanesByDay.values.flatten().maxOfOrNull { it.size } ?: 1
    }
    val canJumpCurrentWeek = currentWeek in 1..totalWeeks && week != currentWeek
    val guideColor = ds.sub.copy(alpha = 0.08f)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val dayWidth = (maxWidth - sectionWidth - 8.dp) / days.size
        val narrowOverlap = blocks.isNotEmpty() && (dayWidth / maxOverlapLanes) < minimumDayWidth
        if (dayWidth < minimumDayWidth * maxOf(1f, textScale) || narrowOverlap) {
            CompactWeekAgenda(
                week = week,
                days = days,
                dates = dates,
                blocks = blocks,
                termStart = termStart,
                now = now,
                textScale = textScale,
                showTeacher = showTeacher,
                showClassroom = showClassroom,
                bottomClearance = bottomClearance,
                fullTermImported = fullTermImported,
                canJumpCurrentWeek = canJumpCurrentWeek,
                emptyTitle = emptyTitle,
                emptyMessage = emptyMessage,
                onImport = onImport,
                onCurrentWeek = onCurrentWeek,
                onLessonClick = onLessonClick,
            )
            return@BoxWithConstraints
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
            Row(Modifier.fillMaxWidth().height(dateHeight).padding(end = 2.dp).wallpaperTextSurface()) {
                Box(Modifier.width(sectionWidth).height(dateHeight), contentAlignment = Alignment.Center) {
                    Text(dates.values.firstOrNull()?.let { "${it.monthValue}月" }.orEmpty(), fontSize = 11.sp, color = ds.sub)
                }
                days.forEach { day ->
                    val date = dates[day]
                    val isToday = date == today
                    Box(Modifier.weight(1f).height(dateHeight).padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
                        Column(
                            Modifier.fillMaxSize().semantics { selected = isToday }
                                .background(if (isToday) ds.accentSoft else Color.Transparent, ContinuousRoundedRectangle(10.dp)),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                ScheduleTimes.dayNames[day - 1],
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isToday) ds.accentText else ds.text,
                                maxLines = 1,
                            )
                            if (date != null) {
                                Text(
                                    "${date.monthValue}/${date.dayOfMonth}",
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = if (isToday) FontWeight.Medium else FontWeight.Normal,
                                    color = if (isToday) ds.accentText else ds.sub,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().overScrollVertical().scrollEndHaptic().verticalScroll(rememberScrollState())
                    .padding(top = 2.dp, bottom = bottomClearance),
            ) {
                if (blocks.isEmpty()) {
                    ScheduleEmptyState(
                        title = emptyTitle,
                        message = emptyMessage,
                        fullTermImported = fullTermImported,
                        canJumpCurrentWeek = canJumpCurrentWeek,
                        onImport = onImport,
                        onCurrentWeek = onCurrentWeek,
                        modifier = Modifier.padding(horizontal = pagePadding - 4.dp, vertical = 12.dp),
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(gridHeight)
                        .padding(end = 2.dp)
                        .drawWithCache {
                            val strokePx = 0.5.dp.toPx()
                            val startX = sectionWidth.toPx()
                            val guideYs = (1..totalSections).map { section ->
                                ScheduleLayout.sectionY(section, rowHeight).toPx()
                            }
                            onDrawBehind {
                                guideYs.forEach { y ->
                                    drawLine(
                                        color = guideColor,
                                        start = Offset(startX, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = strokePx,
                                    )
                                }
                            }
                        },
                ) {
                    Row(Modifier.fillMaxSize()) {
                        ScheduleSectionColumn(totalSections, currentSection, rowHeight, gridHeight, sectionWidth)
                        days.forEach { day ->
                            val dayGroups = dayLanesByDay[day].orEmpty()
                            val termDay = termBlocksByDay[day].orEmpty()
                            Box(Modifier.weight(1f).height(gridHeight)) {
                                // Keep every real section span. Only exactly matching slots share a card;
                                // partial overlaps get separate lanes rather than extending a representative.
                                dayGroups.forEach { lanes ->
                                    val slotWidth = dayWidth / lanes.size
                                    Row(Modifier.fillMaxSize()) {
                                        lanes.forEach { lane ->
                                            Box(Modifier.weight(1f).height(gridHeight)) {
                                                lane.forEach { slot ->
                                                    val block = slot.firstOrNull { ScheduleTimes.isOngoing(it, termStart, now) } ?: slot.first()
                                                    val multiple = remember(block, termDay) { hasMultipleCellLessons(block, termDay) }
                                                    val segments = remember(block.startSection, block.endSection) {
                                                        ScheduleTimes.segments(block.startSection, block.endSection)
                                                    }
                                                    segments.forEachIndexed { index, segment ->
                                                        LessonCard(
                                                            block = block,
                                                            isPast = slot.all {
                                                                ScheduleTimes.isPast(it.copy(startSection = segment.first, endSection = segment.last), termStart, now)
                                                            },
                                                            isOngoing = slot.any {
                                                                ScheduleTimes.isOngoing(it.copy(startSection = segment.first, endSection = segment.last), termStart, now)
                                                            },
                                                            hasMultipleCourses = index == 0 && multiple,
                                                            textScale = textScale,
                                                            showTeacher = showTeacher,
                                                            showClassroom = showClassroom,
                                                            cornerRadius = cornerRadius,
                                                            alignCenter = alignCenter,
                                                            cardHeight = rowHeight * (segment.last - segment.first + 1),
                                                            slotWidth = slotWidth,
                                                            smartHideWeekend = smartHideWeekend,
                                                            onClick = { onLessonClick(block) },
                                                            modifier = Modifier.offset(y = ScheduleLayout.sectionY(segment.first, rowHeight)),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                val markerY = currentPosition?.let { position ->
                                    ScheduleLayout.sectionY(position.section, rowHeight) + rowHeight * position.progress
                                }
                                if (dates[day] == today && markerY != null) {
                                    Row(
                                        Modifier.fillMaxWidth().offset(y = markerY).zIndex(2f),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(Modifier.size(6.dp).background(ds.text.copy(alpha = 0.72f), CircleShape))
                                        Box(
                                            Modifier.weight(1f).height(1.5.dp)
                                                .background(ds.text.copy(alpha = 0.62f), CircleShape),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    ScheduleBreakBand("午休", sectionWidth, Modifier.offset(y = ScheduleLayout.sectionY(5, rowHeight) - ScheduleLayout.BreakHeight))
                    ScheduleBreakBand("晚休", sectionWidth, Modifier.offset(y = ScheduleLayout.sectionY(9, rowHeight) - ScheduleLayout.BreakHeight))
                }
            }
        }
    }
}

/** 列宽不足时用日程卡保留完整文字，日期条点选切日，左右滑动继续由外层翻周承接。 */
@Composable
private fun CompactWeekAgenda(
    week: Int,
    days: List<Int>,
    dates: Map<Int, LocalDate?>,
    blocks: List<CourseBlock>,
    termStart: LocalDate?,
    now: LocalDateTime,
    textScale: Float,
    showTeacher: Boolean,
    showClassroom: Boolean,
    bottomClearance: Dp,
    fullTermImported: Boolean,
    canJumpCurrentWeek: Boolean,
    emptyTitle: String,
    emptyMessage: String,
    onImport: () -> Unit,
    onCurrentWeek: () -> Unit,
    onLessonClick: (CourseBlock) -> Unit,
) {
    val ds = LocalDs.current
    val cardConfig = LocalCardAppearance.current
    val onWallpaper = hasActiveWallpaper()
    val translucent = onWallpaper && cardConfig.style.usesBackdropBlur && !LocalMaterialNoneEnabled.current
    val pagePadding = if (LocalConfiguration.current.screenWidthDp >= 600) 20.dp else AppUiTokens.PagePadding
    var selectedDay by remember(week, days) {
        mutableStateOf(
            days.firstOrNull { dates[it] == now.toLocalDate() }
                ?: days.firstOrNull { day -> blocks.any { it.day == day } } ?: days.first(),
        )
    }
    val dateScroll = rememberLazyListState(initialFirstVisibleItemIndex = days.indexOf(selectedDay).coerceAtLeast(0))
    LaunchedEffect(selectedDay, days) {
        dateScroll.animateScrollToItem(days.indexOf(selectedDay).coerceAtLeast(0))
    }
    Column(Modifier.fillMaxSize()) {
        LazyRow(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp).wallpaperTextSurface(),
            state = dateScroll,
            contentPadding = PaddingValues(horizontal = pagePadding, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(days, key = { it }) { day ->
                val picked = day == selectedDay
                val isToday = dates[day] == now.toLocalDate()
                Column(
                    modifier = Modifier.widthIn(min = 44.dp).heightIn(min = 44.dp)
                        .background(if (picked) ds.accentSoft else Color.Transparent, ContinuousRoundedRectangle(10.dp))
                        .selectable(selected = picked, onClick = { selectedDay = day })
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        ScheduleTimes.dayNames[day - 1],
                        fontSize = 15.sp,
                        fontWeight = when {
                            picked -> FontWeight.Bold
                            isToday -> FontWeight.Medium
                            else -> FontWeight.Normal
                        },
                        color = if (picked || isToday) ds.accentText else ds.text,
                    )
                    dates[day]?.let {
                        Text(
                            "${it.monthValue}/${it.dayOfMonth}",
                            fontSize = 13.sp,
                            fontWeight = if (picked) FontWeight.Medium else FontWeight.Normal,
                            color = if (picked || isToday) ds.accentText else ds.sub,
                        )
                    }
                }
            }
        }
        AnimatedContent(
            targetState = selectedDay,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { (fadeIn(tween(160)) togetherWith fadeOut(tween(100))).using(null) },
            label = "compact-agenda-day",
        ) { day ->
            val dayLessons = remember(blocks, day) { blocks.filter { it.day == day }.sortedBy { it.startSection } }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = pagePadding)
                    .padding(top = 8.dp, bottom = bottomClearance),
                verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
            ) {
                Text(
                    "${ScheduleTimes.dayNames[day - 1]} · ${dayLessons.size} 堂课程",
                    fontSize = 13.sp,
                    color = ds.sub,
                    modifier = Modifier.wrapContentSize().wallpaperTextSurface(),
                )
                if (blocks.isEmpty()) {
                    ScheduleEmptyState(
                        title = emptyTitle,
                        message = emptyMessage,
                        fullTermImported = fullTermImported,
                        canJumpCurrentWeek = canJumpCurrentWeek,
                        onImport = onImport,
                        onCurrentWeek = onCurrentWeek,
                    )
                } else if (dayLessons.isEmpty()) {
                    NexioStateCard(
                        title = "这天没有课程",
                        message = "点击上方其他日期查看安排",
                    )
                }
                dayLessons.forEach { lesson ->
                    val timeStatus = ScheduleTimes.timeStatus(lesson, termStart, now)
                    val isPast = timeStatus == ScheduleTimes.LessonTimeStatus.PAST
                    val surface = remember(lesson.name, ds, translucent, isPast, cardConfig.style, cardConfig.courseTextColor) {
                        CourseColors.surface(
                            lesson.name, ds.isDark, ds.card, translucent, isPast,
                            cardConfig.style, cardConfig.courseTextColor,
                        )
                    }
                    val titleColor = surface.text
                    val subColor = remember(surface) { courseSubColor(surface) }
                    Card(
                        modifier = Modifier.fillMaxWidth()
                            .courseCardSurface(lesson.name, isPast, AppUiTokens.CardCorner, surface, titleColor, subColor),
                        cornerRadius = AppUiTokens.CardCorner,
                        insideMargin = PaddingValues(
                            start = AppUiTokens.CardPadding + if (cardConfig.style.usesAccentStrip) 4.dp else 0.dp,
                            end = AppUiTokens.CardPadding,
                            top = AppUiTokens.CardPadding,
                            bottom = AppUiTokens.CardPadding,
                        ),
                        colors = CardDefaults.defaultColors(color = Color.Transparent, contentColor = titleColor),
                        pressFeedbackType = PressFeedbackType.None,
                        showIndication = true,
                        onClick = { onLessonClick(lesson) },
                    ) {
                        val status = when (timeStatus) {
                            ScheduleTimes.LessonTimeStatus.ONGOING -> " · 上课中"
                            ScheduleTimes.LessonTimeStatus.PAST -> " · 已结束"
                            else -> ""
                        }
                        Text("第 ${lesson.startSection}–${lesson.endSection} 节$status", fontSize = 13.sp, color = subColor)
                        Text(
                            lesson.name,
                            fontSize = AppUiTokens.CardTitleSize * textScale.coerceIn(0.7f, 1.4f),
                            lineHeight = 24.sp * textScale.coerceIn(0.7f, 1.4f),
                            fontWeight = FontWeight.SemiBold,
                            color = titleColor,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        val start = ScheduleTimes.start(lesson.startSection)
                        val end = ScheduleTimes.end(lesson.endSection)
                        if (start.isNotBlank() && end.isNotBlank()) {
                            Text("$start–$end", fontSize = 14.sp, color = subColor, modifier = Modifier.padding(top = 8.dp))
                        }
                        if (showClassroom && lesson.room.isNotBlank()) {
                            Text(lesson.room, fontSize = 14.sp, color = subColor, modifier = Modifier.padding(top = 6.dp))
                        }
                        if (showTeacher && lesson.teacher.isNotBlank()) {
                            Text(lesson.teacher, fontSize = 13.sp, color = subColor, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleSectionColumn(totalSections: Int, currentSection: Int?, rowHeight: Dp, gridHeight: Dp, sectionWidth: Dp) {
    val ds = LocalDs.current
    Box(Modifier.width(sectionWidth).height(gridHeight).wallpaperTextSurface()) {
        for (section in 1..totalSections) {
            val current = section == currentSection
            Column(
                Modifier.fillMaxWidth().offset(y = ScheduleLayout.sectionY(section, rowHeight)).height(rowHeight)
                    .padding(vertical = 2.dp)
                    .background(if (current) ds.accentSoft else Color.Transparent, ContinuousRoundedRectangle(10.dp)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    "$section",
                    fontSize = 15.sp,
                    lineHeight = 18.sp,
                    fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
                    color = if (current) ds.accentText else ds.text,
                )
                if (ScheduleTimes.start(section).isNotEmpty()) {
                    val timeColor = if (current) ds.accentText else ds.sub
                    Text(ScheduleTimes.start(section), fontSize = 10.sp, lineHeight = 13.sp, color = timeColor)
                    Text(ScheduleTimes.end(section), fontSize = 10.sp, lineHeight = 13.sp, color = timeColor)
                }
            }
        }
    }
}

@Composable
private fun ScheduleBreakBand(text: String, sectionWidth: Dp, modifier: Modifier) {
    val ds = LocalDs.current
    val shape = remember { ContinuousRoundedRectangle(10.dp) }
    val surface = if (hasActiveWallpaper()) Modifier
        else Modifier.background(ds.breakBar, shape)
    Box(
        modifier.fillMaxWidth().height(ScheduleLayout.BreakHeight)
            .padding(start = sectionWidth + 2.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
            .then(surface),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = 10.sp,
            color = ds.sub,
            modifier = Modifier.wrapContentSize().wallpaperTextSurface(),
        )
    }
}

@Composable
private fun ScheduleEmptyState(
    title: String,
    message: String,
    fullTermImported: Boolean,
    canJumpCurrentWeek: Boolean,
    onImport: () -> Unit,
    onCurrentWeek: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (fullTermImported) {
        NexioStateCard(
            title = title,
            message = message,
            actionText = if (canJumpCurrentWeek) "回到本周" else null,
            onAction = if (canJumpCurrentWeek) onCurrentWeek else null,
            modifier = modifier,
        )
    } else {
        val ds = LocalDs.current
        AppCard(
            modifier = modifier.fillMaxWidth(),
            insideMargin = PaddingValues(AppUiTokens.CardPadding),
        ) {
            Text(title, fontSize = AppUiTokens.CardTitleSize, fontWeight = FontWeight.SemiBold, color = ds.text)
            Text(message, fontSize = 13.sp, lineHeight = 19.sp, color = ds.sub, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
            NexioActionButton("导入课表", onClick = onImport)
        }
    }
}

private fun courseSubColor(surface: CourseColors.Surface): Color {
    val candidate = surface.text.copy(alpha = 0.86f)
    return if (textContrast(candidate, surface.background.copy(alpha = 1f)) >= 4.6f) candidate else surface.text
}

/** 网格与窄屏议程统一复用单层 appCardSurface 护栏，保留彩玻水彩渐变与暖纸条呼吸距。 */
@Composable
private fun Modifier.courseCardSurface(
    name: String,
    isPast: Boolean,
    cornerRadius: Dp,
    surface: CourseColors.Surface,
    titleColor: Color = surface.text,
    subColor: Color = surface.text,
): Modifier {
    val ds = LocalDs.current
    val cardConfig = LocalCardAppearance.current
    val tint = CourseColors.tint(name)
    val effectiveTint = if (isPast) lerp(tint, ds.sub, 0.65f) else tint
    val extraForegrounds = remember(titleColor, subColor) {
        if (subColor == titleColor) listOf(titleColor) else listOf(titleColor, subColor)
    }
    return appCardSurface(
        cornerRadius = cornerRadius,
        color = surface.background.copy(alpha = 1f),
        protectWallpaperText = true,
        accentStripColor = if (cardConfig.style == AppMaterialStyle.PAPER_FLAT) effectiveTint else null,
        cardTintColor = effectiveTint,
        extraForegrounds = extraForegrounds,
        accentStripWidth = 2.5.dp,
        accentStripInset = 2.dp,
    )
}

@Composable
private fun LessonCard(
    block: CourseBlock,
    isPast: Boolean,
    isOngoing: Boolean,
    hasMultipleCourses: Boolean,
    textScale: Float,
    showTeacher: Boolean,
    showClassroom: Boolean,
    cornerRadius: Dp,
    alignCenter: Boolean,
    cardHeight: Dp,
    slotWidth: Dp,
    smartHideWeekend: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val ds = LocalDs.current
    val cardConfig = LocalCardAppearance.current
    val onWallpaper = hasActiveWallpaper()
    val translucent = onWallpaper && cardConfig.style.usesBackdropBlur && !LocalMaterialNoneEnabled.current
    val surface = remember(block.name, ds, translucent, isPast, cardConfig.style, cardConfig.courseTextColor) {
        CourseColors.surface(
            block.name, ds.isDark, ds.card, translucent, isPast,
            cardConfig.style, cardConfig.courseTextColor,
        )
    }
    val titleColor = surface.text
    val subColor = remember(surface) { courseSubColor(surface) }
    val scale = textScale.coerceIn(0.7f, 1.4f)
    val nameSize = (12.7f * scale).sp
    val nameLine = (14.2f * scale).sp
    val infoSize = (11f * scale).sp
    val infoLine = (12f * scale).sp
    val density = LocalDensity.current
    val shape = remember(cornerRadius) { ContinuousRoundedRectangle(cornerRadius) }
    var nameLineCount by remember(block.name, nameSize, slotWidth, smartHideWeekend, alignCenter) { mutableIntStateOf(1) }
    val topPad = if (hasMultipleCourses) 10.dp else 6.dp
    val bottomPad = 6.dp
    val startPad = if (cardConfig.style.usesAccentStrip) 9.dp else 5.dp
    val endPad = if (hasMultipleCourses && !alignCenter) 10.dp else 5.dp
    val layout = with(density) {
        // 扣除卡片外间距、内边距及中文字形上下安全余量，避免多行长课裁切底部教师/地点。
        val usableHeight = (cardHeight - ScheduleLayout.CardGap * 2 - topPad - bottomPad - 4.dp).value
        courseTextLayout(
            usableHeight,
            nameLine.toDp().value + 1.5f,
            infoLine.toDp().value + 1f,
            showClassroom && block.room.isNotBlank(),
            showTeacher && block.teacher.isNotBlank(),
            nameLineCount,
        )
    }
    val alignment = if (alignCenter) TextAlign.Center else TextAlign.Start
    Card(
        modifier = modifier.fillMaxWidth().height(cardHeight).padding(ScheduleLayout.CardGap)
            .courseCardSurface(block.name, isPast, cornerRadius, surface, titleColor, subColor),
        cornerRadius = cornerRadius,
        colors = CardDefaults.defaultColors(color = Color.Transparent, contentColor = titleColor),
        pressFeedbackType = PressFeedbackType.None,
        onClick = onClick,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .then(if (isOngoing) Modifier.border(1.5.dp, ds.accent, shape) else Modifier),
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .align(if (alignCenter) Alignment.Center else Alignment.TopStart)
                    .padding(start = startPad, end = endPad, top = topPad, bottom = bottomPad)
                    .clearAndSetSemantics {
                        contentDescription = buildString {
                            append(block.name)
                            if (block.room.isNotBlank()) append("，${block.room}")
                            if (block.teacher.isNotBlank()) append("，${block.teacher}")
                            append("，第 ${block.startSection} 至 ${block.endSection} 节")
                            if (isOngoing) append("，进行中") else if (isPast) append("，已结束")
                            if (hasMultipleCourses) append("，包含其他周次或重叠课程，点击查看")
                        }
                    },
                horizontalAlignment = if (alignCenter) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                Text(
                    block.name,
                    color = titleColor,
                    fontSize = nameSize,
                    fontWeight = FontWeight.Bold,
                    lineHeight = nameLine,
                    textAlign = alignment,
                    maxLines = layout.nameLines,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { nameLineCount = it.lineCount },
                )
                if (layout.roomLines > 0) {
                    Text(
                        "@${block.room}",
                        color = subColor,
                        fontSize = infoSize,
                        lineHeight = infoLine,
                        textAlign = alignment,
                        maxLines = layout.roomLines,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (layout.teacherLines > 0) {
                    Text(
                        block.teacher,
                        color = subColor,
                        fontSize = infoSize,
                        lineHeight = infoLine,
                        textAlign = alignment,
                        maxLines = layout.teacherLines,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (hasMultipleCourses) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 4.dp)
                        .size(5.dp)
                        .background(titleColor.copy(alpha = 0.85f), CircleShape),
                )
            }
        }
    }
}
