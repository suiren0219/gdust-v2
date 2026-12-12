// Nexio schedule controls retain GDUST week selection, course aggregation and display preferences.
package com.menglimi.gdust.v2.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.haooz.nexioui.basiccomponent.BasicComponent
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
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppMaterialStyle
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.CardTextColorMode
import com.menglimi.gdust.v2.ui.LocalCardAppearance
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.LocalPageActive
import com.menglimi.gdust.v2.ui.NexioTopBarGlassIconButton
import com.menglimi.gdust.v2.ui.persistCardAppearanceConfig
import com.menglimi.gdust.v2.ui.rememberSurfaceBackdrop
import com.menglimi.gdust.v2.ui.wallpaperRegionSurface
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
    val status = when {
        currentWeek < 1 -> "未开学"
        currentWeek > totalWeeks -> "已结束"
        week == currentWeek -> "本周"
        else -> "非本周"
    }
    val weekEnd = weekStart?.plusDays(6)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 360.dp || LocalDensity.current.fontScale >= 1.3f
        Row(
            Modifier.fillMaxWidth().padding(horizontal = nexioPagePadding(), vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BasicComponent(
                modifier = Modifier.weight(1f).wallpaperRegionSurface(14.dp),
                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                onClick = onChooseWeek,
                onClickLabel = "选择周次",
            ) {
                Text("第 $week 周", fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, color = ds.text)
                Text(
                    if (weekStart != null && weekEnd != null)
                        "$status · ${weekStart.monthValue}/${weekStart.dayOfMonth} – ${weekEnd.monthValue}/${weekEnd.dayOfMonth}"
                    else "$status · 点此选择周次",
                    fontSize = 13.sp, lineHeight = 18.sp, color = ds.sub,
                )
            }
            if (!compact && currentWeek in 1..totalWeeks && week != currentWeek) {
                SettingActionText("回本周", onClick = onCurrentWeek)
            }
            if (!compact) NexioTopBarGlassIconButton(
                icon = NexioIcons.Basic.ArrowUpDown, contentDescription = "选择周次",
                onClick = onChooseWeek, backdrop = backdrop,
            )
            Box {
                NexioTopBarGlassIconButton(
                    icon = NexioIcons.More, contentDescription = "课表菜单",
                    onClick = { showMenu = true }, backdrop = backdrop,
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
        AppCard(Modifier.widthIn(max = 280.dp).fillMaxWidth()
            .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.65f).dp)
            .verticalScroll(rememberScrollState()), insideMargin = PaddingValues(vertical = 6.dp)) {
            ScheduleMenuItem("选择周次", NexioIcons.Basic.FastForward, onChooseWeek)
            ScheduleMenuItem("显示设置", NexioIcons.Background, onDisplaySettings)
            ScheduleMenuItem("切换学期", NexioIcons.Normal.ConvertFile, onSwitchTerm)
            ScheduleMenuItem("导入课表", NexioIcons.Backup, onImport)
        }
    }
}

@Composable
private fun ScheduleMenuItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    BasicComponent(
        title = label,
        onClick = onClick,
        startAction = { Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp), tint = LocalDs.current.text) },
    )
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
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.48f).dp.coerceAtMost(420.dp)
    LaunchedEffect(show, totalWeeks, selectedWeek) {
        if (show && totalWeeks > 0) {
            val targetIndex = if (selectedWeek <= 8) 0 else (selectedWeek - 5).coerceIn(0, totalWeeks - 1)
            gridState.scrollToItem(targetIndex)
        }
    }
    OverlayDialog(show = show, title = "选择周次", summary = "共 $totalWeeks 周", onDismissRequest = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap)) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 76.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)), state = gridState,
                modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items((1..totalWeeks).toList(), key = { it }) { week ->
                    val picked = week == selectedWeek
                    val count = weekCounts[week] ?: 0
                    AppCard(
                        modifier = Modifier.heightIn(min = 72.dp).semantics { selected = picked },
                        cornerRadius = AppUiTokens.ItemCorner,
                        onClick = { onPick(week) },
                    ) {
                        Column(
                            Modifier.fillMaxWidth().background(if (picked) ds.accentSoft else Color.Transparent)
                                .padding(horizontal = 4.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("第 $week 周", fontSize = 13.sp,
                                fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium,
                                color = if (picked) ds.accentText else ds.text)
                            Text(when {
                                week == currentWeek -> "本周"
                                count > 0 -> "$count 门课"
                                fullTermImported -> "无课"
                                else -> "未获取"
                            }, fontSize = 12.sp, color = if (week == currentWeek) ds.accentText else ds.sub)
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NexioActionButton("回本周", enabled = currentWeek in 1..totalWeeks,
                    modifier = Modifier.fillMaxWidth(), onClick = { onPick(currentWeek) })
                SettingActionText("取消", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
            }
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
    content: @Composable ColumnScope.() -> Unit,
) {
    val bodyScrollState = rememberScrollState()
    val currentShow by rememberUpdatedState(show)
    val currentOnDismissFinished by rememberUpdatedState(onDismissFinished)
    LaunchedEffect(show) { if (show) bodyScrollState.scrollTo(0) }
    BlurBottomSheet(
        show = show, title = title, dimBackground = true, onDismissRequest = onDismiss,
        contentCanScrollBackward = { bodyScrollState.canScrollBackward },
    ) {
        // 内容在原生退出动画结束后才离开组合，期间保留课程与面板高度。
        DisposableEffect(Unit) {
            onDispose { if (!currentShow) currentOnDismissFinished() }
        }
        Column(
            Modifier.fillMaxWidth().verticalScroll(bodyScrollState)
                .padding(start = 16.dp, end = 16.dp, top = 76.dp, bottom = 12.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
        ) {
            content()
            NexioActionButton(doneText, modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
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
    ScheduleSheet(show, "课程详情", "知道了", onDismiss, onDismissFinished) {
        Text("第 $week 周 · 此时段及其他周次的实际排课", color = LocalDs.current.sub, fontSize = 13.sp, lineHeight = 19.sp)
        lessons.forEach { lesson ->
            AppCard(Modifier.fillMaxWidth()) {
                BasicComponent(
                    title = lesson.name,
                    summary = buildString {
                        append(formatScheduleWeeks(lesson.weeks, allWeeks))
                        append("\n第 ${lesson.startSection}–${lesson.endSection} 节")
                        val start = ScheduleTimes.start(lesson.startSection)
                        val end = ScheduleTimes.end(lesson.endSection)
                        if (start.isNotEmpty() && end.isNotEmpty()) append(" · $start–$end")
                        if (lesson.room.isNotBlank()) append("\n地点 · ${lesson.room}")
                        if (lesson.teacher.isNotBlank()) append("\n教师 · ${lesson.teacher}")
                    },
                    startAction = { Box(Modifier.size(8.dp).background(CourseColors.tint(lesson.name), CircleShape)) },
                )
            }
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
    val context = LocalContext.current
    val cardConfig = LocalCardAppearance.current
    ScheduleSheet(show, "课表显示设置", "完成", onDismiss) {
        AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ScheduleChoice("卡片外观风格", AppMaterialStyle.entries.map { it to it.label }, cardConfig.style,
                    onSelect = { persistCardAppearanceConfig(context, cardConfig.copy(style = it)) }, flow = true)
                ScheduleChoice("课程文字配色", CardTextColorMode.entries.map { it to it.label }, cardConfig.courseTextColor,
                    onSelect = { persistCardAppearanceConfig(context, cardConfig.copy(courseTextColor = it)) }, flow = true)
            }
        }
        AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ScheduleChoice("卡片字号", listOf(0.85f to "小", 1f to "标准", 1.15f to "大", 1.3f to "特大"),
                    listOf(0.85f, 1f, 1.15f, 1.3f).minBy { kotlin.math.abs(it - textScale) }, onScale)
                ScheduleChoice("卡片高度 · ${rowHeight}dp", listOf(48 to "紧凑", 54 to "标准", 64 to "宽松"),
                    listOf(48, 54, 64).minBy { kotlin.math.abs(it - rowHeight) }, onRowHeight)
                ScheduleChoice("卡片圆角", listOf(6 to "小", 10 to "中", 14 to "大"),
                    listOf(6, 10, 14).minBy { kotlin.math.abs(it - corner) }, onCorner)
                ScheduleChoice("内容对齐", listOf(false to "左对齐", true to "居中"), alignCenter, onAlignCenter)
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
private fun <T> ScheduleChoice(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    flow: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, fontSize = 13.sp, lineHeight = 19.sp, color = LocalDs.current.sub)
        if (!flow && LocalDensity.current.fontScale < 1.3f) {
            SegmentedChoice(options = options, selected = selected, onSelect = onSelect)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (value, text) ->
                    val picked = value == selected
                    Box(Modifier.widthIn(min = 64.dp).heightIn(min = 44.dp)
                        .background(if (picked) LocalDs.current.accentSoft else LocalDs.current.inset,
                            com.haooz.softglass.shape.ContinuousRoundedRectangle(AppUiTokens.ItemCorner))
                        .selectable(selected = picked, role = Role.RadioButton, onClick = { onSelect(value) })
                        .padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(text, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium,
                            color = if (picked) LocalDs.current.accentText else LocalDs.current.text)
                    }
                }
            }
        }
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
    OverlayDialog(show = show, title = "切换学期",
        summary = if (year.isNotBlank()) "$year 学年" else "选择学期", onDismissRequest = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap)) {
            AppCard(Modifier.fillMaxWidth()) {
                listOf("3" to "第一学期", "12" to "第二学期").forEachIndexed { index, (code, label) ->
                    if (index > 0) SettingDivider()
                    val picked = code == current
                    BasicComponent(
                        modifier = Modifier.semantics { selected = picked }, title = label,
                        onClick = { if (picked) onDismiss() else onPick(code) },
                        endActions = {
                            if (picked) Icon(NexioIcons.Basic.Check, contentDescription = "当前学期",
                                tint = ds.accent, modifier = Modifier.size(20.dp))
                        },
                    )
                }
            }
            Text("切换后会重新同步该学期课表。同步失败时可从课表菜单重新导入。",
                fontSize = 12.sp, lineHeight = 17.sp, color = ds.sub)
            SettingActionText("取消", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}
