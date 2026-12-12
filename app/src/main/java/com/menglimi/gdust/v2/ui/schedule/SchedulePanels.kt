// Nexio schedule controls retain GDUST week selection, course aggregation and display preferences.
package com.menglimi.gdust.v2.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.basic.FastForward
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Backup
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Contacts
import com.haooz.nexioui.icon.extended.ConvertFile
import com.haooz.nexioui.icon.extended.Location
import com.haooz.nexioui.icon.extended.More
import com.haooz.nexioui.icon.extended.Tune
import com.haooz.nexioui.icon.extended.Weeks
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.CardAppearanceConfig
import com.menglimi.gdust.v2.ui.CardTextColorMode
import com.menglimi.gdust.v2.ui.LocalCardAppearance
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.LocalPageActive
import com.menglimi.gdust.v2.ui.LocalWallpaperBackdrop
import com.menglimi.gdust.v2.ui.NexioTopBarGlassIconButton
import com.menglimi.gdust.v2.ui.hasActiveWallpaper
import com.menglimi.gdust.v2.ui.persistCardAppearanceConfig
import com.menglimi.gdust.v2.ui.rememberSurfaceBackdrop
import com.menglimi.gdust.v2.ui.wallpaperTextSurface
import com.menglimi.gdust.v2.ui.screens.NexioActionButton
import com.menglimi.gdust.v2.ui.screens.NexioDialog
import com.menglimi.gdust.v2.ui.screens.NexioPopupMenu
import com.menglimi.gdust.v2.ui.screens.NexioPopupMenuItem
import com.menglimi.gdust.v2.ui.screens.SettingActionText
import com.menglimi.gdust.v2.ui.screens.SettingDivider
import com.menglimi.gdust.v2.ui.screens.SettingsChoice
import com.menglimi.gdust.v2.ui.screens.nexioPagePadding
import java.time.LocalDate

@Composable
internal fun ScheduleHeader(
    week: Int,
    currentWeek: Int,
    totalWeeks: Int,
    weekStart: LocalDate?,
    backdrop: GlassBackdrop = rememberSurfaceBackdrop(LocalDs.current.breakBar),
    onChooseWeek: () -> Unit,
    onCurrentWeek: () -> Unit,
    onSwitchTerm: () -> Unit,
    onDisplaySettings: () -> Unit,
    onImport: () -> Unit,
) {
    val ds = LocalDs.current
    val active = LocalPageActive.current
    val onWallpaper = hasActiveWallpaper()
    var showMenu by remember { mutableStateOf(false) }
    LaunchedEffect(active) { if (!active) showMenu = false }
    val status = when {
        currentWeek < 1 -> "未开学"
        currentWeek > totalWeeks -> "已结束"
        week == currentWeek -> "本周"
        else -> "非本周"
    }
    val weekEnd = weekStart?.plusDays(6)
    val subtitle = if (weekStart != null && weekEnd != null) {
        "$status · ${weekStart.monthValue}/${weekStart.dayOfMonth} – ${weekEnd.monthValue}/${weekEnd.dayOfMonth}"
    } else {
        "$status · 点此选择周次"
    }
    val canJumpCurrentWeek = currentWeek in 1..totalWeeks && week != currentWeek
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 360.dp || LocalDensity.current.fontScale >= 1.3f
        Row(
            Modifier.fillMaxWidth().padding(horizontal = nexioPagePadding(), vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                Column(
                    modifier = Modifier
                        .wrapContentSize()
                        .clip(ContinuousRoundedRectangle(12.dp))
                        .wallpaperTextSurface()
                        .clickable(role = Role.Button, onClickLabel = "选择周次", onClick = onChooseWeek)
                        .heightIn(min = 44.dp)
                        .padding(horizontal = if (onWallpaper) 8.dp else 4.dp, vertical = 2.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "第 $week 周",
                            fontSize = 26.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ds.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = NexioIcons.ChevronForward,
                            contentDescription = null,
                            tint = ds.sub,
                            modifier = Modifier.size(16.dp).rotate(90f),
                        )
                    }
                    Text(
                        subtitle,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = ds.sub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!compact && canJumpCurrentWeek) {
                SettingActionText(
                    text = "回本周",
                    onClick = onCurrentWeek,
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(100.dp))
                        .wallpaperTextSurface(),
                )
            }
            if (!compact) {
                NexioTopBarGlassIconButton(
                    icon = NexioIcons.Tune,
                    contentDescription = "显示设置",
                    onClick = onDisplaySettings,
                    backdrop = backdrop,
                )
            }
            Box {
                NexioTopBarGlassIconButton(
                    icon = NexioIcons.More,
                    contentDescription = "课表菜单",
                    onClick = { showMenu = true },
                    backdrop = backdrop,
                )
                if (active && showMenu) {
                    val menuItems = buildList {
                        if (compact && canJumpCurrentWeek) {
                            add(NexioPopupMenuItem("回到本周", NexioIcons.Weeks) { showMenu = false; onCurrentWeek() })
                        }
                        add(NexioPopupMenuItem("选择周次", NexioIcons.Basic.FastForward) { showMenu = false; onChooseWeek() })
                        if (compact) {
                            add(NexioPopupMenuItem("显示设置", NexioIcons.Tune) { showMenu = false; onDisplaySettings() })
                        }
                        add(NexioPopupMenuItem("切换学期", NexioIcons.ConvertFile) { showMenu = false; onSwitchTerm() })
                        add(NexioPopupMenuItem("导入课表", NexioIcons.Backup) { showMenu = false; onImport() })
                    }
                    NexioPopupMenu(
                        items = menuItems,
                        onDismiss = { showMenu = false },
                        offsetY = 52.dp,
                    )
                }
            }
        }
    }
}

@Composable
internal fun WeekPickerDialog(
    show: Boolean,
    selectedWeek: Int,
    currentWeek: Int,
    totalWeeks: Int,
    weekCounts: Map<Int, Int>,
    fullTermImported: Boolean,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val ds = LocalDs.current
    val gridState = rememberLazyGridState()
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.42f).dp.coerceIn(180.dp, 380.dp)
    val cellShape = remember { ContinuousRoundedRectangle(AppUiTokens.ItemCorner) }
    LaunchedEffect(show, totalWeeks, selectedWeek) {
        if (show && totalWeeks > 0) {
            val targetIndex = if (selectedWeek <= 8) 0 else (selectedWeek - 5).coerceIn(0, totalWeeks - 1)
            gridState.scrollToItem(targetIndex)
        }
    }
    NexioDialog(
        show = show,
        title = "选择周次",
        summary = "共 $totalWeeks 周",
        onDismiss = onDismiss,
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 82.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)),
            state = gridState,
            modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items((1..totalWeeks).toList(), key = { it }) { week ->
                val picked = week == selectedWeek
                val isCurrent = week == currentWeek
                val count = weekCounts[week] ?: 0
                val subLabel = when {
                    isCurrent && count > 0 -> "本周 · ${count}门"
                    isCurrent && fullTermImported -> "本周 · 无课"
                    isCurrent -> "本周"
                    count > 0 -> "${count}门课"
                    fullTermImported -> "无课"
                    else -> "未获取"
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 66.dp)
                        .clip(cellShape)
                        .background(if (picked) ds.accentSoft else ds.card)
                        .then(
                            if (isCurrent && !picked) Modifier.border(1.dp, ds.accent.copy(alpha = 0.55f), cellShape)
                            else Modifier,
                        )
                        .semantics { selected = picked }
                        .clickable(role = Role.Button, onClick = { onPick(week) })
                        .padding(horizontal = 4.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "第 $week 周",
                        fontSize = 13.sp,
                        fontWeight = if (picked || isCurrent) FontWeight.Bold else FontWeight.Medium,
                        color = if (picked || isCurrent) ds.accentText else ds.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subLabel,
                        fontSize = 11.sp,
                        color = if (isCurrent || picked) ds.accentText else ds.sub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
        ) {
            SettingActionText("取消", onClick = onDismiss, modifier = Modifier.weight(1f))
            NexioActionButton(
                "回本周",
                enabled = currentWeek in 1..totalWeeks,
                modifier = Modifier.weight(1f),
                onClick = { onPick(currentWeek) },
            )
        }
    }
}

/** 正文滚动与底部面板手势共用同一 ScrollState，保持原有 detent 交接。 */
@Composable
private fun ScheduleSheet(
    show: Boolean,
    title: String,
    doneText: String,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
    secondaryActionText: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ds = LocalDs.current
    val bodyScrollState = rememberScrollState()
    val currentShow by rememberUpdatedState(show)
    val currentOnDismissFinished by rememberUpdatedState(onDismissFinished)
    LaunchedEffect(show) { if (show) bodyScrollState.scrollTo(0) }
    BlurBottomSheet(
        show = show,
        title = title,
        dimBackground = true,
        sheetBackgroundColor = ds.bg,
        onDismissRequest = onDismiss,
        contentCanScrollBackward = { bodyScrollState.canScrollBackward },
    ) {
        // 内容在原生退出动画结束后才离开组合，期间保留课程与面板高度。
        DisposableEffect(Unit) {
            onDispose { if (!currentShow) currentOnDismissFinished() }
        }
        // 实底抽屉内禁用根层壁纸采样，避免子卡片穿透实底面板透出后方壁纸造成文字杂乱。
        CompositionLocalProvider(LocalWallpaperBackdrop provides null) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(bodyScrollState)
                    .padding(start = 16.dp, end = 16.dp, top = 76.dp, bottom = 12.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
            ) {
                content()
                if (secondaryActionText != null && onSecondaryAction != null) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
                    ) {
                        SettingActionText(
                            text = secondaryActionText,
                            onClick = onSecondaryAction,
                            modifier = Modifier.weight(1f),
                        )
                        NexioActionButton(
                            text = doneText,
                            modifier = Modifier.weight(1f),
                            onClick = onDismiss,
                        )
                    }
                } else {
                    NexioActionButton(doneText, modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
                }
            }
        }
    }
}

@Composable
internal fun ScheduleLessonSheet(
    show: Boolean,
    lessons: List<CellLesson>,
    week: Int,
    allWeeks: Int,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    onAddTodo: ((CellLesson) -> Unit)? = null,
    secondaryActionText: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    val ds = LocalDs.current
    val ordered = remember(lessons, week) { lessons.sortedByDescending { week in it.weeks } }
    val pillShape = remember { ContinuousRoundedRectangle(100.dp) }
    ScheduleSheet(
        show = show,
        title = "课程详情",
        doneText = "知道了",
        onDismiss = onDismiss,
        onDismissFinished = onDismissFinished,
        secondaryActionText = secondaryActionText,
        onSecondaryAction = onSecondaryAction,
    ) {
        Text(
            if (ordered.size > 1) "第 $week 周 · 此时段共有 ${ordered.size} 门排课（含其他周次）"
            else "第 $week 周 · 此时段实际排课",
            color = ds.sub,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        ordered.forEach { lesson ->
            val inCurrentWeek = week in lesson.weeks
            val weeksText = formatScheduleWeeks(lesson.weeks, allWeeks).ifBlank { "第 $week 周" }
            val sectionText = buildString {
                if (lesson.startSection == lesson.endSection) append("第 ${lesson.startSection} 节")
                else append("第 ${lesson.startSection}–${lesson.endSection} 节")
                val start = ScheduleTimes.start(lesson.startSection)
                val end = ScheduleTimes.end(lesson.endSection)
                if (start.isNotEmpty() && end.isNotEmpty()) append(" · $start–$end")
            }
            AppCard(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppUiTokens.CardPadding, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier
                            .size(width = 4.dp, height = 18.dp)
                            .background(CourseColors.tint(lesson.name), pillShape),
                    )
                    Text(
                        lesson.name,
                        fontSize = AppUiTokens.CardTitleSize,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ds.text,
                        modifier = Modifier.weight(1f),
                    )
                    if (ordered.size > 1) {
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(if (inCurrentWeek) ds.accentSoft else ds.inset)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (inCurrentWeek) "本周" else "非本周",
                                fontSize = 11.sp,
                                fontWeight = if (inCurrentWeek) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (inCurrentWeek) ds.accentText else ds.sub,
                            )
                        }
                    }
                }
                SettingDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppUiTokens.CardPadding, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LessonDetailRow(NexioIcons.Weeks, "周次", weeksText)
                    LessonDetailRow(NexioIcons.Alarm, "节次", sectionText)
                    if (lesson.room.isNotBlank()) {
                        LessonDetailRow(NexioIcons.Location, "地点", lesson.room)
                    }
                    if (lesson.teacher.isNotBlank()) {
                        LessonDetailRow(NexioIcons.Contacts, "教师", lesson.teacher)
                    }
                }
                if (onAddTodo != null) {
                    SettingDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clickable(role = Role.Button, onClick = { onAddTodo(lesson) })
                            .padding(horizontal = AppUiTokens.CardPadding, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = NexioIcons.Add,
                            contentDescription = null,
                            tint = ds.accentText,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            "加入待办",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = ds.accentText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonDetailRow(icon: ImageVector, label: String, value: String) {
    val ds = LocalDs.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ds.sub,
            modifier = Modifier.padding(top = 2.dp).size(16.dp),
        )
        Text(
            label,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            color = ds.sub,
            modifier = Modifier.width(34.dp),
        )
        Text(
            value,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = ds.text,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun ScheduleDisplayDialog(
    show: Boolean,
    textScale: Float,
    showTeacher: Boolean,
    showClassroom: Boolean,
    rowHeight: Int,
    corner: Int,
    alignCenter: Boolean,
    smartWeekend: Boolean,
    onScale: (Float) -> Unit,
    onTeacher: (Boolean) -> Unit,
    onClassroom: (Boolean) -> Unit,
    onRowHeight: (Int) -> Unit,
    onCorner: (Int) -> Unit,
    onAlignCenter: (Boolean) -> Unit,
    onSmartWeekend: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val cardConfig = LocalCardAppearance.current
    ScheduleSheet(show, "课表显示设置", "完成", onDismiss) {
        ScheduleDisplayPreview(
            textScale = textScale,
            showTeacher = showTeacher,
            showClassroom = showClassroom,
            rowHeight = rowHeight,
            corner = corner,
            alignCenter = alignCenter,
            cardConfig = cardConfig,
        )
        AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                DisplayChoiceGroup(
                    label = "课程文字配色",
                    options = CardTextColorMode.entries.map { it to it.label },
                    selected = cardConfig.courseTextColor,
                    onSelect = { persistCardAppearanceConfig(context, cardConfig.copy(courseTextColor = it)) },
                )
                DisplayChoiceGroup(
                    label = "卡片字号",
                    options = listOf(0.85f to "小", 1f to "标准", 1.15f to "大", 1.3f to "特大"),
                    selected = listOf(0.85f, 1f, 1.15f, 1.3f).minBy { kotlin.math.abs(it - textScale) },
                    onSelect = onScale,
                )
                DisplayChoiceGroup(
                    label = "卡片高度 · ${rowHeight}dp",
                    options = listOf(48 to "紧凑", 54 to "标准", 64 to "宽松"),
                    selected = listOf(48, 54, 64).minBy { kotlin.math.abs(it - rowHeight) },
                    onSelect = onRowHeight,
                )
                DisplayChoiceGroup(
                    label = "卡片圆角",
                    options = listOf(6 to "小", 10 to "中", 14 to "大"),
                    selected = listOf(6, 10, 14).minBy { kotlin.math.abs(it - corner) },
                    onSelect = onCorner,
                )
                DisplayChoiceGroup(
                    label = "内容对齐",
                    options = listOf(false to "左对齐", true to "居中"),
                    selected = alignCenter,
                    onSelect = onAlignCenter,
                )
            }
        }
        AppCard(Modifier.fillMaxWidth()) {
            SwitchPreference(checked = showClassroom, onCheckedChange = onClassroom, title = "显示教室地点")
            SettingDivider()
            SwitchPreference(checked = showTeacher, onCheckedChange = onTeacher, title = "显示授课教师")
            SettingDivider()
            SwitchPreference(checked = smartWeekend, onCheckedChange = onSmartWeekend, title = "智能隐藏无课周末")
        }
    }
}

@Composable
private fun ScheduleDisplayPreview(
    textScale: Float,
    showTeacher: Boolean,
    showClassroom: Boolean,
    rowHeight: Int,
    corner: Int,
    alignCenter: Boolean,
    cardConfig: CardAppearanceConfig,
) {
    val ds = LocalDs.current
    val scale = textScale.coerceIn(0.7f, 1.4f)
    val nameSize = (12.7f * scale).sp
    val nameLine = (14.2f * scale).sp
    val infoSize = (11f * scale).sp
    val infoLine = (12.5f * scale).sp
    val cardCorner = corner.coerceIn(6, 14).dp
    val cardShape = remember(cardCorner) { ContinuousRoundedRectangle(cardCorner) }
    val previewHeight = (rowHeight * 1.45f).coerceIn(68f, 96f).dp
    val alignment = if (alignCenter) TextAlign.Center else TextAlign.Start
    val samples = remember {
        listOf(
            Triple("高等数学", "教A-301", "张明远"),
            Triple("大学英语", "外语楼204", "李清"),
        )
    }
    AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("实时预览", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = ds.sub)
                Text(
                    "${rowHeight}dp · 圆角 ${corner}dp · ${(scale * 100).toInt()}%",
                    fontSize = 11.sp,
                    color = ds.sub,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ContinuousRoundedRectangle(12.dp))
                    .background(ds.bg)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.width(20.dp).height(previewHeight),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("1", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = ds.sub)
                    Text("2", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = ds.sub)
                }
                samples.forEach { (name, room, teacher) ->
                    val surface = remember(name, ds, cardConfig.style, cardConfig.courseTextColor) {
                        CourseColors.surface(
                            name = name,
                            isDark = ds.isDark,
                            base = ds.card,
                            onWallpaper = false,
                            isPast = false,
                            style = cardConfig.style,
                            textColorMode = cardConfig.courseTextColor,
                        )
                    }
                    val stripTint = CourseColors.tint(name)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(previewHeight)
                            .clip(cardShape)
                            .background(surface.background.copy(alpha = 1f), cardShape)
                            .then(
                                if (cardConfig.style.usesAccentStrip) {
                                    Modifier.drawWithContent {
                                        drawContent()
                                        val stripW = 2.5.dp.toPx()
                                        val vInset = minOf(10.dp.toPx(), size.height * 0.2f)
                                        drawRoundRect(
                                            color = stripTint,
                                            topLeft = Offset(2.dp.toPx(), vInset),
                                            size = Size(stripW, (size.height - vInset * 2f).coerceAtLeast(0f)),
                                            cornerRadius = CornerRadius(stripW / 2f),
                                        )
                                    }
                                } else Modifier,
                            )
                            .padding(
                                start = if (cardConfig.style.usesAccentStrip) 9.dp else 6.dp,
                                end = 6.dp,
                                top = 6.dp,
                                bottom = 6.dp,
                            ),
                        contentAlignment = if (alignCenter) Alignment.Center else Alignment.TopStart,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (alignCenter) Alignment.CenterHorizontally else Alignment.Start,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                name,
                                color = surface.text,
                                fontSize = nameSize,
                                lineHeight = nameLine,
                                fontWeight = FontWeight.Bold,
                                textAlign = alignment,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (showClassroom) {
                                Text(
                                    "@$room",
                                    color = surface.text,
                                    fontSize = infoSize,
                                    lineHeight = infoLine,
                                    textAlign = alignment,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (showTeacher) {
                                Text(
                                    teacher,
                                    color = surface.text,
                                    fontSize = infoSize,
                                    lineHeight = infoLine,
                                    textAlign = alignment,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> DisplayChoiceGroup(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, fontSize = 13.sp, lineHeight = 19.sp, color = LocalDs.current.sub)
        SettingsChoice(options = options, selected = selected, onSelect = onSelect)
    }
}

@Composable
internal fun ScheduleTermDialog(
    show: Boolean,
    year: String,
    current: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val ds = LocalDs.current
    val cardShape = remember { ContinuousRoundedRectangle(AppUiTokens.CardCorner) }
    NexioDialog(
        show = show,
        title = "切换学期",
        summary = if (year.isNotBlank()) "$year 学年" else "选择学期",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(ds.card),
        ) {
            listOf("3" to "第一学期", "12" to "第二学期").forEachIndexed { index, (code, label) ->
                if (index > 0) SettingDivider()
                val picked = code == current
                BasicComponent(
                    modifier = Modifier.semantics { selected = picked },
                    title = label,
                    onClick = { if (picked) onDismiss() else onPick(code) },
                    endActions = {
                        if (picked) {
                            Icon(
                                NexioIcons.Basic.Check,
                                contentDescription = "当前学期",
                                tint = ds.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                )
            }
        }
        Text(
            "切换后会重新同步该学期课表。同步失败时可从课表菜单重新导入。",
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = ds.sub,
        )
        SettingActionText("取消", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}
