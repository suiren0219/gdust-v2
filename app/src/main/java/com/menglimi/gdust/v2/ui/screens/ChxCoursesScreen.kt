package com.menglimi.gdust.v2.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.semantics.Role
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.menglimi.gdust.v2.ui.NexioPageScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.progressindicator.LinearProgressIndicator as NexioLinearProgressIndicator
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults as NexioProgressIndicatorDefaults
import com.haooz.nexioui.text.NexioText as Text
import com.menglimi.gdust.v2.data.AuthFailed
import com.menglimi.gdust.v2.data.ChxCourse
import com.menglimi.gdust.v2.data.ChxCourseOverview
import com.menglimi.gdust.v2.data.ChxCourseReadException
import com.menglimi.gdust.v2.data.ChxCourseProgress
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChxCoursesScreen(
    repo: Repository,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onOpenCourse: (String) -> Unit,
    offlineOverview: ChxCourseOverview? = null,
) {
    val ds = LocalDs.current
    val scope = rememberCoroutineScope()
    val offlineMode = offlineOverview != null
    val sessionVersion by repo.sessionVersion.collectAsState()
    val chxVersion by repo.chxSessionVersion.collectAsState()
    val requestPause = if (offlineMode) null else repo.chxRequestPause.collectAsState().value
    val controller = remember(repo, scope, chxVersion, offlineOverview) {
        ChxCoursesController(
            scope = scope,
            load = {
                if (offlineMode) checkNotNull(offlineOverview) { "离线课程演示数据缺失" }
                else repo.chxCourses()
            },
            isCurrentSession = { version -> offlineMode || repo.sessionVersion.value == version },
        )
    }
    val loadedState by controller.state.collectAsState()
    // 新会话的首帧也不展示上一账号的数据，不等待 LaunchedEffect 才隐藏。
    val state = if (offlineMode || loadedState.sessionVersion == sessionVersion) loadedState
        else ChxCoursesUiState(sessionVersion)
    LaunchedEffect(controller, sessionVersion) {
        controller.changeSession(sessionVersion)
        if (!offlineMode) controller.restore(repo.loadChxCourseSnapshot())
        controller.refresh()
    }
    DisposableEffect(controller) { onDispose { controller.cancel() } }

    val overview = state.overview
    val status = chxCoursesPresentation(state, requestPause != null)
    NexioPageScaffold("课程与任务进度", onBack = onBack) { padding, _, _ ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().overScrollVertical().scrollEndHaptic(),
            contentPadding = PaddingValues(
                start = nexioPagePadding(), end = nexioPagePadding(),
                top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
        ) {
            item {
                PageSubtitle(if (offlineMode) "离线演示 · 虚构课程，不访问账户、Cookie 或网络"
                    else "学习通 · 任务点进度与作业待办分别统计")
            }
            item {
                CampusStatusCard(status.title, status.message, status.danger, state.loading) {
                    requestPause?.let {
                        Text(it.exception().message.orEmpty(), fontSize = 13.sp, lineHeight = 20.sp,
                            color = ds.danger, modifier = Modifier.padding(top = 8.dp))
                    }
                    overview?.let {
                        val time = remember(it.loadedAt) {
                            SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(it.loadedAt))
                        }
                        Text("最近读取 $time" + if (state.stale) " · 上次结果" else "",
                            fontSize = 13.sp, color = ds.sub, modifier = Modifier.padding(top = 8.dp))
                        if (it.progressError != null) {
                            val known = it.courses.count { course -> course.progress != null }
                            Text("任务进度已读取 $known 门 · 未读取 ${it.courses.size - known} 门",
                                fontSize = 13.sp, lineHeight = 20.sp, color = ds.sub, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                    listOfNotNull(state.error, overview?.progressError).distinct().takeIf { it.isNotEmpty() }?.let {
                        ChxReadDetails(it.joinToString("\n"))
                    }
                    if (state.authRequired || requestPause != null) {
                        NexioActionButton(
                            if (requestPause != null) "打开网页验证并检查恢复" else "重新连接学习通",
                            enabled = !offlineMode, modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            onClick = {
                                if (requestPause != null) onOpenCourse(com.menglimi.gdust.v2.data.ChxSso.HOME)
                                else onLogin()
                            },
                        )
                    }
                    SettingActionText(
                        text = if (state.loading) "重新刷新" else "刷新课程", enabled = requestPause == null,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp), onClick = controller::refresh,
                    )
                }
            }
            if (overview != null) {
                item { SectionHeader("当前课程页", trailing = "${overview.courses.size} 门") }
                items(overview.courses) { course -> ChxCourseItem(course, onOpenCourse) }
            }
        }
    }
}

internal data class ChxCoursesPresentation(val title: String, val message: String, val danger: Boolean = false)

internal fun chxCoursesPresentation(state: ChxCoursesUiState, paused: Boolean): ChxCoursesPresentation = when {
    paused -> ChxCoursesPresentation("学习通读取已暂停", "请在网页完成验证；冷却结束后点“完成验证，检查恢复”。检查成功前保持暂停。", true)
    state.authRequired -> ChxCoursesPresentation("需要重新连接", "课程或任务进度要求重新认证，已有课程仍保留。", true)
    state.loading -> ChxCoursesPresentation("正在读取课程与任务进度", if (state.overview == null) "请稍候。" else "暂时显示上次读取的课程。")
    state.error != null -> ChxCoursesPresentation("课程读取失败", if (state.overview == null) "可刷新后重试。" else "已保留上次读取的课程。", true)
    state.overview?.progressError != null -> ChxCoursesPresentation("进度读取未完成", "课程列表已保留，部分任务点进度未知。", true)
    state.stale -> ChxCoursesPresentation("上次读取的课程", "刷新尚未成功，以下为本地保存结果。")
    state.overview != null -> ChxCoursesPresentation("已读取当前课程页", "点按课程进入学习通网页；任务点进度不代表作业提交情况。")
    else -> ChxCoursesPresentation("尚未读取课程", "请刷新获取当前课程页。")
}

@Composable
private fun ChxCourseItem(course: ChxCourse, onOpenCourse: (String) -> Unit) {
    val ds = LocalDs.current
    val progress = course.progress
    AppCard(Modifier.fillMaxWidth()) {
        CampusAdaptiveContent { stacked ->
            BasicComponent(
                onClick = { onOpenCourse(course.url) }, role = Role.Button,
                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                endActions = if (!stacked && progress != null) {
                    { ChxProgressText(progress) }
                } else null,
            ) {
                Text(course.name, fontSize = AppUiTokens.CardTitleSize, lineHeight = 24.sp,
                    fontWeight = FontWeight.Medium, color = ds.text)
                if (course.description.isNotBlank()) Text(course.description, fontSize = 13.sp, lineHeight = 20.sp,
                    color = ds.sub, modifier = Modifier.padding(top = 4.dp))
                if (stacked && progress != null) ChxProgressText(progress, Modifier.padding(top = 8.dp))
                Text(if (progress == null) "任务点进度未知" else "任务点 ${progress.jobFinishCount} / ${progress.jobCount}",
                    fontSize = 13.sp, lineHeight = 20.sp, color = ds.sub, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (progress != null) NexioLinearProgressIndicator(
            progress = (progress.jobRate / 100.0).toFloat(),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 14.dp),
            colors = NexioProgressIndicatorDefaults.progressIndicatorColors(foregroundColor = ds.accentText, backgroundColor = ds.breakBar),
        )
    }
}

@Composable
private fun ChxProgressText(progress: ChxCourseProgress, modifier: Modifier = Modifier) {
    Text("${BigDecimal.valueOf(progress.jobRate).stripTrailingZeros().toPlainString()}%",
        modifier = modifier, fontSize = AppUiTokens.StatusSize, lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold, color = LocalDs.current.text)
}

internal fun chxCoursesDemoOverview(): ChxCourseOverview = ChxCourseOverview(
    courses = listOf(
        ChxCourse(
            clazzId = "offline-class-1",
            courseId = "offline-course-1",
            curPersonId = "offline-user-1",
            name = "离线演示：数据结构",
            description = "仅用于本机界面验收的虚构课程",
            url = "https://example.invalid/course",
            progress = ChxCourseProgress(10, 8, 80.0),
        ),
    ),
)

internal data class ChxCoursesUiState(
    val sessionVersion: Long? = null,
    val overview: ChxCourseOverview? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val stale: Boolean = false,
    val authRequired: Boolean = false,
)

/** 在页面协程作用域中使用；序号与会话版本同时隔离取消后仍返回的旧结果。 */
internal class ChxCoursesController(
    private val scope: CoroutineScope,
    private val load: suspend () -> ChxCourseOverview,
    private val isCurrentSession: (Long) -> Boolean,
) {
    private val mutableState = MutableStateFlow(ChxCoursesUiState())
    val state = mutableState.asStateFlow()
    private var job: Job? = null
    private var requestNumber = 0L

    fun changeSession(version: Long) {
        if (mutableState.value.sessionVersion == version) return
        cancel()
        mutableState.value = ChxCoursesUiState(sessionVersion = version)
    }

    fun restore(overview: ChxCourseOverview?) {
        val version = mutableState.value.sessionVersion ?: return
        if (overview == null || !isCurrentSession(version) || mutableState.value.overview != null) return
        mutableState.value = ChxCoursesUiState(version, overview, stale = true,
            authRequired = overview.progressAuthRequired)
    }

    fun refresh() {
        val version = mutableState.value.sessionVersion ?: return
        if (!isCurrentSession(version)) return
        val number = ++requestNumber
        job?.cancel()
        mutableState.value = mutableState.value.copy(loading = true, error = null)
        job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val result = load()
                currentCoroutineContext().ensureActive()
                if (isCurrent(number, version)) {
                    if (result.courses.isEmpty()) throw ChxCourseReadException("未能识别当前课程页，请稍后重试。")
                    mutableState.value = ChxCoursesUiState(version, result, authRequired = result.progressAuthRequired)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                if (isCurrent(number, version)) {
                    mutableState.value = mutableState.value.copy(
                        error = when (error) {
                            is AuthFailed -> "学习通会话已失效，请重新登录。"
                            is ChxCourseReadException -> error.message
                            else -> "课程读取失败，请检查网络后重试。"
                        },
                        stale = mutableState.value.overview != null,
                        authRequired = error is AuthFailed || mutableState.value.authRequired,
                    )
                }
            } finally {
                if (isCurrent(number, version)) mutableState.value = mutableState.value.copy(loading = false)
            }
        }.also { it.start() }
    }

    fun cancel() {
        ++requestNumber
        job?.cancel()
        job = null
        mutableState.value = mutableState.value.copy(loading = false)
    }

    private fun isCurrent(number: Long, version: Long): Boolean = requestNumber == number &&
        mutableState.value.sessionVersion == version && isCurrentSession(version)
}
