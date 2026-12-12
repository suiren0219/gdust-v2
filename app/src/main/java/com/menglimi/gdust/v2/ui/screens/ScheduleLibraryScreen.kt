package com.menglimi.gdust.v2.ui.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.*
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.text.NexioText as Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.menglimi.gdust.v2.data.CalendarInfo
import com.menglimi.gdust.v2.data.IndependentSchedule
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.data.ScheduleCatalog
import com.menglimi.gdust.v2.data.ScheduleShareCodec
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ScheduleLibraryScreen(
    repo: Repository,
    onBack: () -> Unit,
    onSelected: () -> Unit,
    onImportCloud: (() -> Unit)? = null,
    onShareCloud: (() -> Unit)? = null,
) {
    var catalog by remember { mutableStateOf(ScheduleCatalog()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(true) }
    var editor by remember { mutableStateOf<ScheduleDraft?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<IndependentSchedule?>(null) }
    val scope = rememberCoroutineScope()
    suspend fun refresh() { catalog = withContext(Dispatchers.IO) { repo.store.schedules.snapshot() } }
    LaunchedEffect(Unit) {
        try { refresh() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { error = "独立课表无法读取，原数据已保留。" }
        finally { busy = false }
    }
    DisposableEffect(repo) {
        val stop = repo.store.observeSchedule {
            scope.launch {
                runCatching { refresh() }
                    .onFailure { error = it.message?.take(180) ?: "课表列表刷新失败。" }
            }
        }
        onDispose { stop() }
    }
    fun run(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try { action(); refresh() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { error = failure.message?.take(180) ?: "操作未完成，原数据已保留。" }
            finally { busy = false }
        }
    }
    fun select(id: String) = run {
        withContext(Dispatchers.IO) { repo.store.selectSchedule(id) }
        onSelected()
    }
    fun saveDraft(draft: ScheduleDraft) = run {
        withContext(Dispatchers.IO) {
            val item = draft.id?.let { repo.store.schedules.update(it, draft.name, draft.remarks) }
                ?: repo.store.schedules.create(draft.name, draft.remarks, draft.calendar)
            if (draft.id == null) repo.store.selectSchedule(item.id)
        }
        showEditor = false
        onSelected()
    }
    fun confirmDelete(item: IndependentSchedule) = run {
        withContext(Dispatchers.IO) { repo.store.schedules.delete(item.id) }
        deleteTarget = null
        onSelected()
    }
    SettingSubPage("课表切换", "学校课表只读 · 独立课表单独保存、编辑和删除", onBack) {
        SettingGroup {
            ScheduleSelectionRow(
                "学校课表",
                "学校同步专用；不可改名、编辑或删除。学校导入与同步始终只更新这一份。",
                selected = catalog.selectedId == ScheduleCatalog.SCHOOL,
                enabled = !busy,
                onSelect = { select(ScheduleCatalog.SCHOOL) },
            )
            catalog.schedules.forEach { item ->
                SettingDivider()
                IndependentScheduleRow(
                    item = item,
                    selected = catalog.selectedId == item.id,
                    enabled = !busy,
                    onSelect = { select(item.id) },
                    onEdit = { editor = item.toDraft(); showEditor = true },
                    onDelete = { deleteTarget = item },
                )
            }
            if (catalog.schedules.isEmpty()) {
                SettingDivider()
                Text("还没有独立课表。可新建空白课表，或从个人课表云确认导入。",
                    fontSize = AppUiTokens.CaptionSize, lineHeight = 19.sp, color = LocalDs.current.sub,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
            }
            SettingDivider()
            SettingEditor {
                NexioActionButton("新建独立课表", enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    editor = ScheduleDraft(calendar = defaultCalendar(repo.store.schoolTermStartDate,
                        repo.store.schoolTermWeeks, repo.store.schoolTermCurrentWeek))
                    showEditor = true
                }
                if (onImportCloud != null) {
                    SettingActionText("从个人云导入", enabled = !busy, onClick = onImportCloud,
                        modifier = Modifier.fillMaxWidth())
                }
            }
        }
        if (catalog.selectedId != ScheduleCatalog.SCHOOL && catalog.selected != null) {
            val selectedSchedule = requireNotNull(catalog.selected)
            SettingGroup {
                SettingEditor {
                    Text("独立课表分享", color = LocalDs.current.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text("只分享当前独立课表；学校课表不提供普通课表分享。复用个人课表云的预览与确认流程。",
                        color = LocalDs.current.sub, fontSize = AppUiTokens.CaptionSize, lineHeight = 19.sp)
                    if (selectedSchedule.schedule.courseCount == 0) {
                        Text("当前课表还没有课程，暂不能分享。", color = LocalDs.current.sub,
                            fontSize = AppUiTokens.CaptionSize, lineHeight = 19.sp)
                    } else {
                        onShareCloud?.let { share ->
                            NexioActionButton("预览分享至个人云", enabled = !busy,
                                modifier = Modifier.fillMaxWidth(), onClick = share)
                        }
                    }
                }
            }
        }
        error?.let { FootnoteText(it, color = LocalDs.current.danger) }
    }

    ScheduleEditorDialog(
        show = showEditor,
        draft = editor,
        busy = busy,
        onNameChange = { editor = editor?.copy(name = it.take(128)) },
        onRemarksChange = { editor = editor?.copy(remarks = it.take(ScheduleShareCodec.MAX_REMARKS_LENGTH)) },
        onDismiss = { if (!busy) showEditor = false },
        onDismissFinished = { if (!showEditor) editor = null },
        onSave = { draft -> saveDraft(draft) },
    )
    val pendingDelete = deleteTarget
    NexioConfirmDialog(
        show = pendingDelete != null,
        title = "删除独立课表？",
        message = pendingDelete?.let { "将从本机删除「${it.name}」及其课程数据。此操作不可撤销。学校课表与个人云端文件不受影响。" }.orEmpty(),
        confirmText = "删除课表",
        dangerConfirm = true,
        onConfirm = { pendingDelete?.let(::confirmDelete) },
        onDismiss = { if (!busy) deleteTarget = null },
    )
}

private data class ScheduleDraft(
    val id: String? = null,
    val name: String = "",
    val remarks: String = "",
    val calendar: CalendarInfo,
) {
    val isEditing: Boolean get() = id != null
}

private fun IndependentSchedule.toDraft() = ScheduleDraft(
    id = id,
    name = name,
    remarks = schedule.remarks,
    calendar = schedule.calendar,
)

private fun defaultCalendar(startDate: String, weeks: Int, currentWeek: Int): CalendarInfo {
    val start = runCatching { java.time.LocalDate.parse(startDate).with(java.time.DayOfWeek.MONDAY) }.getOrNull()
        ?: java.time.LocalDate.now().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
    val duration = weeks.coerceIn(1, 60).takeIf { weeks > 0 } ?: 20
    val current = currentWeek.coerceIn(1, duration)
    return CalendarInfo(current, duration, start.toString(), start.year.toString(), "自定义")
}

@Composable
private fun ScheduleSelectionRow(
    title: String,
    summary: String,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
) {
    BasicComponent(
        title = title, summary = summary, enabled = enabled,
        modifier = Modifier.semantics { this.selected = selected },
        onClick = onSelect, onClickLabel = "切换到此课表",
        endActions = {
            if (selected) Icon(NexioIcons.Basic.Check, contentDescription = "当前课表",
                tint = LocalDs.current.accent, modifier = Modifier.size(20.dp))
        },
    )
}

@Composable
private fun IndependentScheduleRow(
    item: IndependentSchedule,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column {
        ScheduleSelectionRow(
            item.name,
            "${item.schedule.courseCount} 门课程 · ${item.origin.label}${if (item.revision > 0) " · 云端 v${item.revision}" else ""}${item.schedule.remarks.takeIf { it.isNotBlank() }?.let { "\n$it" }.orEmpty()}",
            selected = selected,
            enabled = enabled,
            onSelect = onSelect,
        )
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            SettingActionText("编辑", enabled = enabled, minHeight = 44.dp,
                onClick = onEdit)
            SettingActionText("删除", enabled = enabled, minHeight = 44.dp, onClick = onDelete)
        }
    }
}

@Composable
private fun ScheduleEditorDialog(
    show: Boolean,
    draft: ScheduleDraft?,
    busy: Boolean,
    onNameChange: (String) -> Unit,
    onRemarksChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    onSave: (ScheduleDraft) -> Unit,
) {
    OverlayDialog(show = show, title = if (draft?.isEditing == true) "编辑独立课表" else "新建独立课表",
        onDismissRequest = onDismiss, onDismissFinished = onDismissFinished) {
        val current = draft ?: return@OverlayDialog
        val nameValid = current.name.isNotBlank() && current.name.length <= 128
        Column(Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.55f).dp)
            .verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("学校课表不会被修改；重名会自动添加后缀。",
                color = LocalDs.current.sub, fontSize = AppUiTokens.CaptionSize, lineHeight = 19.sp)
            AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                NexioInput(current.name, onNameChange, "课表名称", enabled = !busy)
                Spacer(Modifier.height(12.dp))
                NexioInput(current.remarks, onRemarksChange, "备注（可选）", enabled = !busy,
                    singleLine = false, minLines = 2, maxLines = 6)
            }
            Text("${current.remarks.length}/${ScheduleShareCodec.MAX_REMARKS_LENGTH}",
                color = LocalDs.current.sub, fontSize = 12.sp, modifier = Modifier.align(Alignment.End))
            NexioActionButton(if (busy) "正在保存…" else "保存课表", enabled = !busy && nameValid,
                modifier = Modifier.fillMaxWidth()) { onSave(current.copy(name = current.name.trim(), remarks = current.remarks.trim())) }
            SettingActionText("取消", enabled = !busy, onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}
