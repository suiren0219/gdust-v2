package com.menglimi.gdust.v2.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.basiccomponent.BasicComponentDefaults
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.softglass.shape.ContinuousCapsule
import com.menglimi.gdust.v2.data.Notice
import com.menglimi.gdust.v2.data.NoticeCategory
import com.menglimi.gdust.v2.data.NoticeSource
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.data.matches
import com.menglimi.gdust.v2.data.noticeLabel
import com.menglimi.gdust.v2.data.noticeWebUrl
import com.menglimi.gdust.v2.data.readId
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.NexioPageScaffold
import com.menglimi.gdust.v2.ui.wallpaperSurfaceColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** 学校通知与新闻：切换来源、筛选内容，并按当前来源生成标题摘要。 */
@Composable
fun NoticeScreen(
    repo: Repository,
    notices: List<Notice>,
    loading: Boolean,
    error: String?,
    readIds: Set<String>,
    updatedAt: Long,
    onMarkRead: (List<Notice>) -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    source: NoticeSource,
    onSourceChange: (NoticeSource) -> Unit,
    onConfigureAi: () -> Unit = {},
    offlinePreview: Boolean = false,
) {
    val preview = offlinePreview || com.menglimi.gdust.v2.BuildConfig.PREVIEW_TARGET
    val sessionVersion by repo.sessionVersion.collectAsState()
    // 换号或切换来源后销毁旧界面状态与协程，摘要、错误不会串到下一份列表。
    key(repo, sessionVersion, source) {
        val ds = LocalDs.current
        val scope = rememberCoroutineScope()
        val context = LocalContext.current
        val store = repo.store
        var summarizing by remember(notices) { mutableStateOf(false) }
        var summary by remember(notices, preview) {
            mutableStateOf(if (preview) null else store.loadNoticeSummary(notices))
        }
        var summaryError by remember(notices) { mutableStateOf("") }
        var summaryJob by remember(notices) { mutableStateOf<Job?>(null) }
        var openErrors by remember(notices) { mutableStateOf<Map<Notice, String>>(emptyMap()) }
        var category by remember { mutableStateOf(NoticeCategory.ALL) }
        val visibleNotices = notices.filter { it.matches(category) }
        val unreadCount = notices.count { it.readId !in readIds }
        val label = source.noticeLabel
        val timeFmt = remember {
            SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).apply {
                timeZone = TimeZone.getTimeZone("Asia/Shanghai")
            }
        }
        val updatedLabel = updatedAt.takeIf { it > 0L }?.let { timeFmt.format(Date(it)) }
        DisposableEffect(notices) { onDispose { summaryJob?.cancel() } }

        NexioPageScaffold(title = "学校通知", onBack = onBack) { padding, _, _ ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().overScrollVertical().scrollEndHaptic(),
                contentPadding = PaddingValues(
                    start = nexioPagePadding(), end = nexioPagePadding(),
                    top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
            ) {
                item { PageSubtitle("学校公告与新闻 · 手动刷新") }
                item {
                    AppCard(Modifier.fillMaxWidth()) {
                        SettingEditor {
                            SegmentedChoice(
                                listOf(NoticeSource.PORTAL to "门户", NoticeSource.ACADEMIC to "教务处", NoticeSource.CAMPUS to "官网"),
                                source, { if (!preview && it != source) onSourceChange(it) },
                            )
                            Text(
                                when (source) {
                                    NoticeSource.PORTAL -> "门户通知 · 部分原文会打开钉钉通知列表"
                                    NoticeSource.ACADEMIC -> "教务处公开公告 · 无需门户登录"
                                    NoticeSource.CAMPUS -> "学校官网新闻"
                                },
                                fontSize = 13.sp, lineHeight = 20.sp, color = ds.sub,
                            )
                            SegmentedChoice(
                                listOf(NoticeCategory.ALL to "全部", NoticeCategory.ACADEMIC to "教务", NoticeCategory.EXAM to "考试"),
                                category, { category = it },
                            )
                        }
                        SettingDivider()
                        BasicComponent(
                            title = when {
                                loading -> "正在更新$label…"
                                error != null -> "$label 更新失败"
                                notices.isNotEmpty() -> "${visibleNotices.size} 条相关公告 · $unreadCount 条未读"
                                updatedAt > 0L -> "暂无$label"
                                else -> "点击刷新获取通知"
                            },
                            titleColor = BasicComponentDefaults.titleColor(color = if (error != null && !loading) ds.danger else ds.text),
                            summaryColor = BasicComponentDefaults.summaryColor(color = if (error != null && !loading) ds.danger else ds.sub),
                            summary = listOfNotNull(error.takeIf { !loading }, updatedLabel?.let {
                                if (loading || error != null) "保留上次结果 · $it 更新" else "上次更新 $it"
                            }).joinToString("\n").ifBlank { null },
                            bottomAction = {
                                SettingActionText(if (loading) "更新中…" else "刷新", enabled = !preview && !loading,
                                    modifier = Modifier.fillMaxWidth(), onClick = { if (!preview) onRefresh() })
                            },
                        )
                    }
                }
                item {
                    Column {
                        SectionHeader("AI 总结")
                        AppCard(Modifier.fillMaxWidth()) {
                            // 长摘要共用一层静态主题底衬，避免壁纸纹理穿透正文。
                            Column(Modifier.fillMaxWidth().background(wallpaperSurfaceColor())
                                .padding(AppUiTokens.CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("当前来源 · ${notices.size} 条标题", fontSize = 13.sp, lineHeight = 20.sp, color = ds.sub)
                                Text(
                                    if (preview) "离线预览 · AI 请求、配置读取与摘要读取均已禁用。"
                                    else if (store.hasLlm) "将当前来源的公告标题发送给你配置的模型。"
                                    else "配置 AI 服务后，可总结当前来源的公告标题。",
                                    fontSize = 13.sp, lineHeight = 20.sp, color = ds.sub,
                                )
                                summary?.let { text ->
                                    SelectionContainer {
                                        Text(text, modifier = Modifier.fillMaxWidth(), fontSize = 15.sp, lineHeight = 23.sp, color = ds.text)
                                    }
                                }
                                CardExpand(visible = summaryError.isNotEmpty()) {
                                    Text(summaryError, fontSize = 13.sp, lineHeight = 20.sp, color = ds.danger)
                                }
                                if (!preview && !store.hasLlm) {
                                    NexioActionButton("配置 AI 服务", modifier = Modifier.fillMaxWidth(), onClick = onConfigureAi)
                                } else {
                                    NexioActionButton(
                                        text = if (summarizing) "总结中…" else if (summary == null) "AI 总结当前公告" else "重新总结",
                                        enabled = !preview && store.hasLlm && !summarizing && !loading && notices.isNotEmpty(),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        if (preview) return@NexioActionButton
                                        val session = repo.portalSession()
                                        if (repo.sessionVersion.value == sessionVersion) {
                                            val snapshot = notices.toList()
                                            summaryJob?.cancel()
                                            summarizing = true
                                            summaryError = ""
                                            summaryJob = scope.launch {
                                                try {
                                                    val result = repo.summarize(snapshot, session)
                                                    currentCoroutineContext().ensureActive()
                                                    if (repo.portalSession() == session && repo.sessionVersion.value == sessionVersion) summary = result
                                                } catch (e: CancellationException) {
                                                    throw e
                                                } catch (_: Exception) {
                                                    if (repo.portalSession() == session && repo.sessionVersion.value == sessionVersion) {
                                                        summaryError = "总结失败，请检查模型配置与网络后重试。"
                                                    }
                                                } finally {
                                                    summarizing = false
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Column {
                        SectionHeader(label, trailing = "${visibleNotices.size} 条")
                        if (visibleNotices.isNotEmpty()) {
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FootnoteText("打开浏览器后仅标记本机已读，不代表原文已加载或阅读。", Modifier.fillMaxWidth())
                                if (unreadCount > 0) SettingActionText("全部已读", enabled = !preview,
                                    modifier = Modifier.align(Alignment.End),
                                    onClick = { if (!preview) onMarkRead(notices) })
                            }
                        } else {
                            CampusStatusCard(
                                title = when {
                                    loading -> "正在加载$label…"
                                    error != null -> "暂时无法读取$label"
                                    notices.isNotEmpty() -> "没有匹配的公告"
                                    else -> "暂无$label"
                                },
                                message = when {
                                    loading -> "请稍候，正在获取当前来源。"
                                    error != null -> "请根据上方提示刷新重试。"
                                    notices.isNotEmpty() -> "可切换为「全部」查看当前来源的其他公告。"
                                    updatedAt > 0L -> "可稍后刷新。"
                                    source == NoticeSource.ACADEMIC -> "点击刷新获取公开公告，无需门户登录。"
                                    source == NoticeSource.CAMPUS -> "点击刷新获取学校官网新闻。"
                                    else -> "请先登录学校门户，再刷新通知。"
                                },
                                danger = error != null && !loading, loading = loading,
                            )
                        }
                    }
                }
                items(visibleNotices) { notice ->
                    val unread = notice.readId !in readIds
                    AppCard(Modifier.fillMaxWidth()) {
                        BasicComponent(
                            modifier = Modifier.semantics { stateDescription = if (unread) "未读公告" else "已读公告" },
                            role = Role.Button, enabled = !preview,
                            startAction = {
                                Box(Modifier.size(8.dp).background(if (unread) ds.accent else ds.breakBar, ContinuousCapsule))
                            },
                            onClick = {
                                val url = noticeWebUrl(notice.url)
                                val failure = if (url == null) "原文链接无效，无法打开。" else try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                        .addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    null
                                } catch (_: Exception) { "无法打开原文，请检查是否安装浏览器后重试。" }
                                if (failure == null) {
                                    openErrors = openErrors - notice
                                    // 只确认已成功发出打开网页请求，不能判断浏览器加载/阅读结果。
                                    if (unread) onMarkRead(listOf(notice))
                                } else openErrors = openErrors + (notice to failure)
                            },
                        ) {
                            Text(notice.title, fontSize = AppUiTokens.CardTitleSize, lineHeight = 24.sp,
                                fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal,
                                color = ds.text, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            Text(listOfNotNull(
                                if (unread) "未读" else "已读", notice.issuer?.takeIf { it.isNotBlank() },
                                if (notice.time > 0L) timeFmt.format(Date(notice.time)) else "发布时间未知",
                                notice.type.takeIf { it.isNotBlank() },
                            ).joinToString(" · "), fontSize = 13.sp, lineHeight = 20.sp, color = ds.sub,
                                modifier = Modifier.padding(top = 6.dp))
                            openErrors[notice]?.let { Text(it, fontSize = 13.sp, lineHeight = 20.sp, color = ds.danger) }
                        }
                    }
                }
            }
        }
    }
}
