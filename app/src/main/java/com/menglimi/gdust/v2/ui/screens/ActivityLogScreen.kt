package com.menglimi.gdust.v2.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.basiccomponent.BasicComponentDefaults
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.BuildConfig
import com.menglimi.gdust.v2.data.AppActivityLog
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.LocalPageActive
import com.menglimi.gdust.v2.ui.NexioPageScaffold
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val ACTIVITY_LOG_CONSENT_MESSAGE =
    "活动日志默认关闭，仅在本机私有目录限量保存诊断记录，旧记录会轮换覆盖。\n\n" +
        "记录崩溃类型、有界脱敏堆栈，以及会话维护、同步、后台任务和通知等事件的必要元数据；不记录账号密码、登录凭据或通知正文。\n\n" +
        "不会自动上传。你可以查看、手动导出 TXT 或清空记录；关闭后停止新增，已有记录仍可查看和清空。导出前请自行检查文件内容，仅分享给你信任的人。\n\n" +
        "原生崩溃、系统杀进程等情况不保证捕获，日志不能保证解释所有异常。只有点击“同意并开启”才启用，取消不启用。"

// 只限制页面排版量；手动导出仍使用核心提供的完整有界快照。
private const val ACTIVITY_LOG_DISPLAY_CHARS = 24_000
private const val ACTIVITY_LOG_DISPLAY_LINES = 200

private data class ActivityLogView(
    val enabled: Boolean = false,
    val text: String = "",
    val truncated: Boolean = false,
)

private fun activityLogView(context: android.content.Context): ActivityLogView {
    val enabled = AppActivityLog.isEnabled(context)
    val snapshot = AppActivityLog.snapshot()
    val tail = snapshot.takeLast(ACTIVITY_LOG_DISPLAY_CHARS)
    val lines = tail.lineSequence().toList().takeLast(ACTIVITY_LOG_DISPLAY_LINES)
    return ActivityLogView(
        enabled = enabled,
        text = lines.joinToString("\n"),
        truncated = snapshot.length > tail.length || lines.size < tail.lineSequence().count(),
    )
}

/** 本机诊断子页。预览不接触主日志；所有快照、偏好和文件 IO 均在后台执行。 */
@Composable
fun ActivityLogScreen(onBack: () -> Unit, offlinePreview: Boolean = false) {
    val ds = LocalDs.current
    val context = LocalContext.current.applicationContext
    val active = LocalPageActive.current
    val preview = offlinePreview || BuildConfig.PREVIEW_TARGET
    val scope = rememberCoroutineScope()
    var view by remember { mutableStateOf(ActivityLogView()) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var exportPending by remember { mutableStateOf(false) }
    var showEnableConsent by remember { mutableStateOf(false) }
    var showClearConsent by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<String?>(null) }
    var reportError by remember { mutableStateOf(false) }
    val canAct = active && !preview && !busy && !exportPending

    suspend fun updateLog(success: String? = null, action: () -> Unit = {}) {
        busy = true
        report = null
        reportError = false
        try {
            view = withContext(Dispatchers.IO) {
                action()
                activityLogView(context)
            }
            loaded = true
            report = success
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            report = "操作失败，原有记录可能仍在本机，请稍后重试。"
            reportError = true
        } finally {
            busy = false
        }
    }

    LaunchedEffect(active, preview) {
        if (!active) {
            showEnableConsent = false
            showClearConsent = false
        } else if (!preview) {
            updateLog()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        exportPending = false
        if (preview || !active) return@rememberLauncherForActivityResult
        if (uri == null) {
            report = "已取消导出，未写入文件。"
            reportError = false
        } else {
            busy = true
            report = "正在导出…"
            reportError = false
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val snapshot = AppActivityLog.snapshot()
                        val output = context.contentResolver.openOutputStream(uri, "wt")
                            ?: error("无法打开所选文件")
                        output.bufferedWriter(Charsets.UTF_8).use { it.write(snapshot) }
                    }
                    report = "活动日志已导出到所选 TXT 文件。"
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    report = "导出失败，目标文件可能为空或不完整，请重新选择位置重试。"
                    reportError = true
                } finally {
                    busy = false
                }
            }
        }
    }

    BackHandler(enabled = active) { onBack() }
    NexioPageScaffold(
        title = "活动日志",
        onBack = onBack,
        modifier = Modifier.settingsEdgeBack(onBack),
        isolateTopBarContent = true,
    ) { padding, _, _ ->
        Column(
            Modifier.fillMaxSize()
                .overScrollVertical()
                .scrollEndHaptic()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = nexioPagePadding())
                .padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()),
        ) {
            PageSubtitle(
                if (preview) "离线预览不读取或修改本机活动日志。" else "可选的本机诊断，用于排查崩溃、会话维护、同步、任务与通知问题。",
                Modifier.padding(bottom = AppUiTokens.CardGap),
            )
            SettingGroup {
                SwitchPreference(
                    title = "记录活动日志",
                    summary = when {
                        preview -> "离线预览不可用"
                        !loaded && busy -> "正在读取开关状态…"
                        !loaded -> "未能读取状态，请刷新后重试"
                        view.enabled -> "已开启，仅本机限量保存"
                        else -> "默认关闭；已有记录仍可查看、导出和清空"
                    },
                    checked = view.enabled,
                    enabled = canAct && loaded,
                    titleColor = BasicComponentDefaults.titleColor(color = ds.text),
                    summaryColor = BasicComponentDefaults.summaryColor(color = ds.sub),
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    onCheckedChange = { enabled ->
                        if (canAct) {
                            if (enabled) showEnableConsent = true
                            else scope.launch {
                                updateLog("已关闭记录，已有历史保留。") {
                                    AppActivityLog.setEnabled(context, false)
                                    check(!AppActivityLog.isEnabled(context))
                                }
                            }
                        }
                    },
                )
                SettingDivider()
                SettingEditor {
                    Text(
                        "只保留必要的诊断元数据、崩溃类型与有界脱敏堆栈，不记录凭据或通知正文，不自动上传。原生崩溃和系统杀进程不保证捕获。",
                        fontSize = 13.sp, lineHeight = 19.sp, color = ds.sub,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SettingActionText(
                            text = "刷新", enabled = canAct, modifier = Modifier.weight(1f),
                            onClick = { if (canAct) scope.launch { updateLog("已刷新最近记录。") } },
                        )
                        NexioActionButton(
                            text = "导出 TXT", enabled = canAct, modifier = Modifier.weight(1f),
                            onClick = {
                                if (canAct) {
                                    exportPending = true
                                    try {
                                        exportLauncher.launch("gdust-activity-log-${java.time.LocalDate.now()}.txt")
                                    } catch (_: Exception) {
                                        exportPending = false
                                        report = "无法打开保存位置，请稍后重试。"
                                        reportError = true
                                    }
                                }
                            },
                        )
                    }
                    SettingActionText(
                        text = "清空本机日志", enabled = canAct,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { if (canAct) showClearConsent = true },
                    )
                    if (busy || exportPending) {
                        Text(if (exportPending) "请选择导出位置…" else "正在处理…", fontSize = 13.sp, color = ds.sub)
                    }
                    report?.let {
                        Text(it, fontSize = 13.sp, lineHeight = 19.sp, color = if (reportError) ds.danger else ds.text)
                    }
                }
            }
            SectionHeader("最近记录")
            SettingGroup {
                SettingEditor {
                    Text(
                        if (view.truncated) "仅显示最近 200 行且不超过 24,000 字符；导出包含完整的本机有界快照。"
                        else "可长按选择文字；手动刷新读取最新记录。",
                        fontSize = 13.sp, lineHeight = 19.sp, color = ds.sub,
                    )
                    val shape = remember { ContinuousRoundedRectangle(AppUiTokens.ItemCorner) }
                    SelectionContainer {
                        Text(
                            text = when {
                                preview -> "离线预览不读取主日志。"
                                !loaded && busy -> "正在读取日志…"
                                !loaded -> "日志未加载，请点击刷新重试。"
                                view.text.isBlank() -> "暂无可显示的记录；若预期有历史，请重试刷新。"
                                else -> view.text
                            },
                            modifier = Modifier.fillMaxWidth()
                                .heightIn(min = 120.dp, max = 360.dp)
                                .clip(shape).background(ds.inset)
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp, lineHeight = 18.sp, color = ds.text,
                        )
                    }
                }
            }
            FootnoteText("关闭只停止新增记录；清空只删除应用内日志，不会删除已经手动导出的文件。")
        }
    }

    if (active && !preview && showEnableConsent) {
        NexioConfirmDialog(
            show = true, title = "开启活动日志？", message = ACTIVITY_LOG_CONSENT_MESSAGE,
            confirmText = "同意并开启",
            onConfirm = {
                showEnableConsent = false
                if (canAct) scope.launch {
                    updateLog("已开启本机活动日志。") {
                        AppActivityLog.setEnabled(context, true)
                        check(AppActivityLog.isEnabled(context))
                    }
                }
            },
            onDismiss = { showEnableConsent = false },
        )
    }
    if (active && !preview && showClearConsent) {
        NexioConfirmDialog(
            show = true, title = "清空本机日志？",
            message = "将删除应用内已有诊断记录，无法撤销。记录开启时，新事件仍可能继续产生；已导出的 TXT 文件不会被删除。",
            confirmText = "清空", dangerConfirm = true,
            onConfirm = {
                showClearConsent = false
                if (canAct) scope.launch {
                    updateLog("已执行清空；记录开启时可能继续产生新事件。") { AppActivityLog.clear() }
                }
            },
            onDismiss = { showClearConsent = false },
        )
    }
}
