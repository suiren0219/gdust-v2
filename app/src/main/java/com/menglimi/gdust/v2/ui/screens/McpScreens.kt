package com.menglimi.gdust.v2.ui.screens

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Backup
import com.haooz.nexioui.icon.extended.Link
import com.haooz.nexioui.text.NexioText as Text
import com.menglimi.gdust.v2.data.CloudMcpPrefs
import com.menglimi.gdust.v2.data.CloudMcpRepository
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.service.LocalMcpRuntime
import com.menglimi.gdust.v2.service.LocalMcpService
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun McpSettingsScreen(
    repo: Repository,
    onBack: () -> Unit,
    onImported: () -> Unit = {},
    offlinePreview: Boolean = false,
) {
    val preview = offlinePreview || com.menglimi.gdust.v2.BuildConfig.PREVIEW_TARGET ||
        !com.menglimi.gdust.v2.BuildConfig.MCP_ENABLED
    if (preview) {
        SettingSubPage("MCP", "离线预览 · 本机服务与云端操作已禁用。", onBack) {
            SectionHeader("离线预览")
            SettingsGroup {
                Text("不会读取或保存 MCP 配置，不会启动本机服务，也不会发送远程请求。",
                    color = LocalDs.current.sub, fontSize = 13.sp, lineHeight = 19.sp,
                    modifier = Modifier.padding(AppUiTokens.CardPadding))
            }
        }
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime by LocalMcpRuntime.status.collectAsState()
    var localEnabled by remember { mutableStateOf(false) }
    var localBusy by remember { mutableStateOf(true) }
    var token by remember { mutableStateOf("") }
    var savedToken by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val localDirty = token != savedToken
    val controller = remember(repo, context) {
        CloudMcpController(scope, CloudMcpRepository(CloudMcpPrefs(context)),
            exportSchedule = { withContext(Dispatchers.IO) { repo.store.exportCurrentSchedule() } },
            importSchedule = { preview -> withContext(Dispatchers.IO) {
                repo.store.importIndependentSchedule(preview.document, preview.revision).name
            } })
    }
    val page by controller.state.collectAsState()
    DisposableEffect(controller) { controller.load(); onDispose { controller.close() } }
    LaunchedEffect(page.importedName) { if (page.importedName != null) onImported() }
    LaunchedEffect(Unit) {
        try {
            val config = withContext(Dispatchers.IO) { repo.store.localMcpEnabled to repo.store.localMcpToken }
            localEnabled = config.first; token = config.second; savedToken = config.second
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { localError = "本机配置无法读取，请稍后重试。" }
        finally { localBusy = false }
    }
    LaunchedEffect(runtime.error) { if (runtime.error != null) localEnabled = false }
    val back = { if (!page.confirming && !localBusy && !runtime.starting) onBack() }
    SettingSubPage("MCP", "手机本机只读服务 · 可选个人课表云", back) {
        SectionHeader("手机本机 MCP")
        SettingsGroup {
            SettingsPreference("启用本机 MCP", "仅同一台手机可连接，不向局域网开放。",
                icon = NexioIcons.Link, enabled = !localBusy && !runtime.starting && (localEnabled || !localDirty),
                detail = when { runtime.starting -> "启动中"; runtime.running -> "运行中"; else -> "已停止" },
                switch = localEnabled, onSwitch = { enabled ->
                    if (!localBusy && !runtime.starting && (!enabled || !localDirty)) {
                        localBusy = true
                        scope.launch {
                            try {
                                val effectiveToken = withContext(Dispatchers.IO) {
                                    val ensured = if (enabled) LocalMcpService.ensureToken(repo.store) else repo.store.localMcpToken
                                    repo.store.localMcpEnabled = enabled
                                    ensured
                                }
                                if (enabled && token.isBlank()) {
                                    token = effectiveToken; savedToken = effectiveToken
                                }
                                localEnabled = enabled; localError = null
                                if (enabled) LocalMcpService.start(context) else LocalMcpService.stop(context)
                            } catch (cancelled: CancellationException) { throw cancelled }
                            catch (_: Exception) { localError = "本机开关保存失败，请重试。" }
                            finally { localBusy = false }
                        }
                    }
                })
            SettingDivider()
            SettingEditor {
                Text("五个只读工具：按周、日期或关键词查课，读取学期与待办。没有修改课表或联网同步工具。", color = LocalDs.current.sub, fontSize = 13.sp, lineHeight = 19.sp)
                Text(LocalMcpService.url, color = LocalDs.current.text, fontSize = 13.sp, lineHeight = 20.sp)
                SettingActionText(text = "复制", modifier = Modifier.fillMaxWidth(),
                    onClick = { copySensitive(context, LocalMcpService.url) })
                PrivateMcpField("访问 Token", token, { if (it.length <= 4096) token = it }, "留空将在启用时自动生成随机 Token",
                    enabled = !localBusy && !localEnabled && !runtime.running && !runtime.starting)
                Text("先关闭服务再修改 Token；所有请求均须携带 Authorization: Bearer Token，留空启用时将自动生成随机密钥。", color = LocalDs.current.sub, fontSize = 13.sp, lineHeight = 19.sp)
                if (savedToken.isNotBlank()) {
                    SettingActionText(text = "复制访问 Token", modifier = Modifier.fillMaxWidth(),
                        onClick = { copySensitive(context, savedToken) })
                }
                NexioActionButton(if (localDirty) "保存 Token" else "Token 已保存", enabled = localDirty && !localBusy && !localEnabled && !runtime.running,
                    modifier = Modifier.fillMaxWidth()) {
                    localBusy = true
                    scope.launch {
                        try {
                            val normalized = token.trim()
                            require(normalized.isEmpty() || normalized.all { it.code in 33..126 })
                            withContext(Dispatchers.IO) { repo.store.localMcpToken = normalized }
                            token = normalized; savedToken = normalized; localError = null
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { localError = "Token 保存失败，请使用无空格的 ASCII 字符。" }
                        finally { localBusy = false }
                    }
                }
                (localError ?: runtime.error)?.let { Text(it, fontSize = 13.sp, color = LocalDs.current.danger) }
            }
        }
        SectionHeader("个人课表云（可选）")
        SettingsGroup {
            SettingsPreference("允许连接个人云", "默认关闭。开关和配置保存都不会联网；仅手动操作才发请求。",
                icon = NexioIcons.Backup, accent = SettingsAccents.Purple, enabled = !page.busy,
                switch = page.draft.enabled, onSwitch = { controller.edit(page.draft.copy(enabled = it)) })
            SettingDivider()
            SettingEditor {
                PrivateMcpField("HTTPS 地址", page.draft.url, { if (it.length <= 2048) controller.edit(page.draft.copy(url = it)) },
                    "https://你的个人云/mcp", !page.busy, secret = false)
                PrivateMcpField("Bearer Token", page.draft.token, { if (it.length <= 4096) controller.edit(page.draft.copy(token = it)) },
                    "仅加密保存于本机，不进入备份", !page.busy)
                SettingsActions { actionModifier ->
                    NexioActionButton(if (page.dirty) "保存配置" else "已保存", !page.busy && page.dirty, actionModifier) { controller.save() }
                    NexioActionButton("测试连接", page.canRequest, actionModifier) { controller.inspect() }
                }
                Text(page.error ?: page.message, color = if (page.error == null) LocalDs.current.sub else LocalDs.current.danger,
                    fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
        SectionHeader("上传当前课表")
        SettingsGroup {
            SettingsPreference("上传当前课表", "先预览再确认；确认会替换个人云已有的课表。")
            SettingEditor {
                NexioActionButton("预览上传", page.canRequest, Modifier.fillMaxWidth()) { controller.previewUpload() }
                page.upload?.let { preview ->
                    Text("${preview.courseCount} 门 · 基于云端版本 ${preview.baseRevision}\n${if (preview.replaces) "确认将替换个人云已有课表" else "确认将在个人云新建课表"}",
                        color = LocalDs.current.sub, fontSize = 13.sp, lineHeight = 19.sp)
                    SettingsActions { actionModifier ->
                        SettingActionText(text = "取消预览", enabled = !page.busy, onClick = { controller.cancelPreview() },
                            modifier = actionModifier)
                        NexioActionButton("确认上传", page.canRequest, actionModifier) { controller.confirmUpload() }
                    }
                }
            }
        }
        SectionHeader("下载为独立课表")
        SettingsGroup {
            SettingsPreference("下载为独立课表", "确认后新建并切换，原课表保留；重名自动加后缀。")
            SettingEditor {
                NexioActionButton("预览下载", page.canRequest, Modifier.fillMaxWidth()) { controller.previewDownload() }
                page.download?.let { preview ->
                    Text("${preview.scheduleName} · ${preview.courseCount} 门 · 云端版本 ${preview.revision}", color = LocalDs.current.sub, fontSize = 13.sp, lineHeight = 19.sp)
                    SettingsActions { actionModifier ->
                        SettingActionText(text = "取消预览", enabled = !page.busy, onClick = { controller.cancelPreview() },
                            modifier = actionModifier)
                        NexioActionButton("确认导入", page.canRequest, actionModifier) { controller.confirmDownload() }
                    }
                }
                Text("首版支持广科 4＋4＋2 节固定作息。不支持的自定义作息、假期调休、教学周重组和单日例外会明确拒绝，不会静默丢弃。", color = LocalDs.current.sub, fontSize = 13.sp, lineHeight = 19.sp)
                if (page.confirming) Text("正在确认，请留在此页；不会自动重试提交。", color = LocalDs.current.sub, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun PrivateMcpField(label: String, value: String, onChange: (String) -> Unit, hint: String, enabled: Boolean = true, secret: Boolean = true) {
    var shown by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(shown) { if (shown) { delay(30_000); shown = false } }
    LaunchedEffect(windowFocused, enabled) { if (!windowFocused || !enabled) shown = false }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsField(value, onChange, label, hint = hint, modifier = Modifier.onFocusChanged {
            if (focused && !it.hasFocus) shown = false
            focused = it.hasFocus
        }, visual = if (!secret || shown) VisualTransformation.None else PasswordVisualTransformation(), enabled = enabled)
        if (secret) SettingActionText(text = if (shown) "隐藏" else "显示", onClick = { shown = !shown },
            modifier = Modifier.fillMaxWidth(), enabled = enabled)
    }
}

private fun copySensitive(context: Context, value: String) {
    val clip = ClipData.newPlainText("本机 MCP 地址", value)
    clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    Toast.makeText(context, "地址已复制，剪贴板内容标记为敏感", Toast.LENGTH_SHORT).show()
}
