// Nexio schedule controls share the application theme and continuous SoftGlass surfaces.
// Week selection, course aggregation and GDUST display preferences stay local to the schedule.
package com.menglimi.gdust.v2.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.ArrowUpDown
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.basic.FastForward
import com.haooz.nexioui.icon.extended.Background
import com.haooz.nexioui.icon.extended.Backup
import com.haooz.nexioui.icon.extended.ConvertFile
import com.haooz.nexioui.icon.extended.More
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.LocalPageActive
import com.menglimi.gdust.v2.ui.NexioTopBarGlassIconButton
import com.menglimi.gdust.v2.ui.rememberSurfaceBackdrop
import com.menglimi.gdust.v2.ui.wallpaperTextSurface
import com.menglimi.gdust.v2.ui.screens.NexioActionButton
import com.menglimi.gdust.v2.ui.screens.SegmentedChoice
import com.menglimi.gdust.v2.ui.screens.SettingActionText
import com.menglimi.gdust.v2.ui.screens.SettingDivider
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
    var showMenu by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = nexioPagePadding())
            .padding(top = 10.dp, bottom = 10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .scheduleClickable(Color.Transparent, onChooseWeek)
                    .padding(vertical = 2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "第 $week 周",
                        fontSize = 26.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ds.text,
                        modifier = Modifier.wrapContentSize().wallpaperTextSurface(),
                    )
                    Text(
                        when {
                            currentWeek < 1 -> "未开学"
                            currentWeek > totalWeeks -> "已结束"
                            week == currentWeek -> "本周"
                            else -> "非本周"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (week == currentWeek) ds.accentText else ds.sub,
                        modifier = Modifier.wrapContentSize().wallpaperTextSurface(),
                    )
                }
                val weekEnd = weekStart?.plusDays(6)
                Text(
                    if (weekStart != null && weekEnd != null) {
                        "${weekStart.monthValue}月${weekStart.dayOfMonth}日 – ${weekEnd.monthValue}月${weekEnd.dayOfMonth}日"
                    } else "点此选择周次查看课程",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = ds.sub,
                    modifier = Modifier.padding(top = 2.dp).wrapContentSize().wallpaperTextSurface(),
                )
            }
            if (currentWeek in 1..totalWeeks && week != currentWeek) {
                NexioActionButton(text = "回本周", onClick = onCurrentWeek)
            }
            NexioTopBarGlassIconButton(
                icon = NexioIcons.Basic.ArrowUpDown,
                contentDescription = "选择周次",
                onClick = onChooseWeek,
                backdrop = backdrop,
            )
            Box {
                NexioTopBarGlassIconButton(
                    icon = NexioIcons.More,
                    contentDescription = "课表菜单",
                    onClick = { showMenu = true },
                    backdrop = backdrop,
                )
                if (active && showMenu) {
                    ScheduleMenu(
                        onChooseWeek = { showMenu = false; onChooseWeek() },
                        onDisplaySettings = { showMenu = false; onDisplaySettings() },
                        onSwitchTerm = { showMenu = false; onSwitchTerm() },
                        onImport = { showMenu = false; onImport() },
                        onDismiss = { showMenu = false },
                    )
                }
            }
        }
    }
}

/** 按下仅增加轻微 tint；区域底衬由调用方统一绘制。 */
@Composable
private fun Modifier.scheduleClickable(background: Color, onClick: () -> Unit): Modifier {
    val ds = LocalDs.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = remember { ContinuousRoundedRectangle(14.dp) }
    return clip(shape)
        .background(if (pressed) ds.accent.copy(alpha = 0.08f).compositeOver(background) else background)
        .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
}

/** 菜单固定锚定右上角，使用 NexioUI 连续圆角卡。 */
@Composable
private fun ScheduleMenu(
    onChooseWeek: () -> Unit,
    onDisplaySettings: () -> Unit,
    onSwitchTerm: () -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, with(density) { 52.dp.roundToPx() }),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        AppCard(
            modifier = Modifier.width(216.dp),
            insideMargin = PaddingValues(vertical = 6.dp),
        ) {
            ScheduleMenuItem("选择周次", NexioIcons.Basic.FastForward, onChooseWeek)
            ScheduleMenuItem("显示设置", NexioIcons.Background, onDisplaySettings)
            ScheduleMenuItem("切换学期", NexioIcons.Normal.ConvertFile, onSwitchTerm)
            ScheduleMenuItem("导入课表", NexioIcons.Backup, onImport)
        }
    }
}

@Composable
private fun ScheduleMenuItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    val ds = LocalDs.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .scheduleClickable(Color.Transparent, onClick)
            .padding(horizontal = AppUiTokens.CardPadding, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp), tint = ds.text)
        Text(label, fontSize = 15.sp, color = ds.text)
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
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.42f).dp.coerceAtMost(360.dp)
    LaunchedEffect(show, totalWeeks) {
        if (show) gridState.scrollToItem((selectedWeek - 1).coerceIn(0, totalWeeks - 1))
    }
    OverlayDialog(
        show = show,
        title = "选择周次",
        summary = "共 $totalWeeks 周",
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap)) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 66.dp),
                state = gridState,
                modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items((1..totalWeeks).toList(), key = { it }) { week ->
                    val picked = week == selectedWeek
                    val count = weekCounts[week] ?: 0
                    // 弹窗面板内的次级底面用 ds.inset：深色下 ds.bg 是纯黑，会在面板里挖出黑洞。
                    AppCard(
                        modifier = Modifier.heightIn(min = 72.dp).semantics { selected = picked },
                        cornerRadius = AppUiTokens.ItemCorner,
                        color = if (picked) ds.accent.copy(alpha = 0.18f).compositeOver(ds.card) else ds.inset,
                        onClick = { onPick(week) },
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                "第 $week 周",
                                fontSize = 13.sp,
                                fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium,
                                color = ds.text,
                            )
                            Text(
                                when {
                                    week == currentWeek -> "本周"
                                    count > 0 -> "$count 门课"
                                    fullTermImported -> "无课"
                                    else -> "未获取"
                                },
                                fontSize = 12.sp,
                                color = if (week == currentWeek) ds.accentText else ds.sub,
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingActionText(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                NexioActionButton(
                    text = "回本周",
                    enabled = currentWeek in 1..totalWeeks,
                    modifier = Modifier.weight(1f),
                    onClick = { onPick(currentWeek) },
                )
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
) {
    val ds = LocalDs.current
    val bodyScrollState = rememberScrollState()
    LaunchedEffect(show) {
        if (!show) onDismissFinished()
    }
    BlurBottomSheet(
        show = show,
        title = "课程详情",
        dimBackground = true,
        onDismissRequest = onDismiss,
        contentCanScrollBackward = { bodyScrollState.canScrollBackward },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(bodyScrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("第 $week 周 · 此时段及其他周次的实际排课", color = ds.sub, fontSize = 13.sp)
            lessons.forEach { lesson ->
                val surface = CourseColors.tint(lesson.name)
                    .copy(alpha = if (ds.isDark) 0.24f else 0.16f).compositeOver(ds.card)
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(AppUiTokens.CardPadding),
                    color = surface,
                ) {
                    Text(lesson.name, fontSize = AppUiTokens.CardTitleSize, fontWeight = FontWeight.SemiBold, color = ds.text)
                    Text(
                        formatScheduleWeeks(lesson.weeks, allWeeks),
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = ds.sub,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    val start = ScheduleTimes.start(lesson.startSection)
                    val end = ScheduleTimes.end(lesson.endSection)
                    Text(
                        buildString {
                            append("第 ${lesson.startSection}–${lesson.endSection} 节")
                            if (start.isNotEmpty() && end.isNotEmpty()) append(" · $start–$end")
                        },
                        fontSize = 13.sp,
                        color = ds.text,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    if (lesson.room.isNotBlank()) {
                        Text(lesson.room, fontSize = 13.sp, color = ds.text, modifier = Modifier.padding(top = 3.dp))
                    }
                    if (lesson.teacher.isNotBlank()) {
                        Text(lesson.teacher, fontSize = 13.sp, color = ds.sub, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
            NexioActionButton(
                text = "知道了",
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                onClick = onDismiss,
            )
        }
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
    val ds = LocalDs.current
    val bodyScrollState = rememberScrollState()
    BlurBottomSheet(
        show = show,
        title = "课表显示设置",
        dimBackground = true,
        onDismissRequest = onDismiss,
        contentCanScrollBackward = { bodyScrollState.canScrollBackward },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(bodyScrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
        ) {
            AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ScheduleChoice(
                        "卡片字号",
                        listOf(0.85f to "小", 1f to "标准", 1.15f to "大", 1.3f to "特大"),
                        listOf(0.85f, 1f, 1.15f, 1.3f).minBy { kotlin.math.abs(it - textScale) },
                        onScale,
                    )
                    ScheduleChoice(
                        "卡片高度 · ${rowHeight}dp",
                        listOf(48 to "紧凑", 54 to "标准", 64 to "宽松"),
                        listOf(48, 54, 64).minBy { kotlin.math.abs(it - rowHeight) },
                        onRowHeight,
                    )
                    ScheduleChoice(
                        "卡片圆角",
                        listOf(6 to "小", 10 to "中", 14 to "大"),
                        listOf(6, 10, 14).minBy { kotlin.math.abs(it - corner) },
                        onCorner,
                    )
                    ScheduleChoice(
                        "内容对齐",
                        listOf(false to "左对齐", true to "居中"),
                        alignCenter,
                        onAlignCenter,
                    )
                }
            }
            AppCard(Modifier.fillMaxWidth()) {
                SwitchPreference(
                    checked = showClassroom,
                    onCheckedChange = onClassroom,
                    title = "显示教室地点",
                )
                SettingDivider()
                SwitchPreference(
                    checked = showTeacher,
                    onCheckedChange = onTeacher,
                    title = "显示授课教师",
                )
                SettingDivider()
                SwitchPreference(
                    checked = smartWeekend,
                    onCheckedChange = onSmartWeekend,
                    title = "智能隐藏无课周末",
                )
            }
            NexioActionButton(
                text = "完成",
                modifier = Modifier.fillMaxWidth(),
                onClick = onDismiss,
            )
        }
    }
}

@Composable
private fun <T> ScheduleChoice(label: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val ds = LocalDs.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, fontSize = 13.sp, color = ds.sub)
        SegmentedChoice(options = options, selected = selected, onSelect = onSelect)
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
    OverlayDialog(
        show = show,
        title = "切换学期",
        summary = if (year.isNotBlank()) "$year 学年" else "选择学期",
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("3" to "第一学期", "12" to "第二学期").forEach { (code, label) ->
                val picked = code == current
                AppCard(
                    modifier = Modifier.fillMaxWidth().semantics { selected = picked },
                    cornerRadius = AppUiTokens.ItemCorner,
                    insideMargin = PaddingValues(AppUiTokens.CardPadding),
                    color = if (picked) ds.accent.copy(alpha = 0.18f).compositeOver(ds.card) else ds.inset,
                    onClick = { if (picked) onDismiss() else onPick(code) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, fontSize = 15.sp, color = ds.text, modifier = Modifier.weight(1f))
                        if (picked) {
                            Icon(
                                NexioIcons.Basic.Check,
                                contentDescription = "当前学期",
                                tint = ds.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
            Text(
                "切换后会重新同步该学期课表。同步失败时可从课表菜单重新导入。",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = ds.sub,
            )
            SettingActionText(
                text = "取消",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
