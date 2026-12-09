package com.menglimi.gdust.v2.ui.screens

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.text.NexioText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.menglimi.gdust.v2.data.AuthFailed
import com.menglimi.gdust.v2.data.GradeLoadException
import com.menglimi.gdust.v2.data.GradeReport
import com.menglimi.gdust.v2.data.GradeSource
import com.menglimi.gdust.v2.data.SchoolService
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.data.TeachingGrade
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import java.io.IOException
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

@Composable
fun GradesScreen(repo: Repository, onBack: () -> Unit, onWebLogin: (SchoolService) -> Unit, refreshVersion: Int = 0) {
    val sessionVersion by repo.sessionVersion.collectAsState()
    var source by remember(repo) { mutableStateOf(if (repo.store.hasSession) GradeSource.PORTAL else GradeSource.TEACHING) }
    // 会话变化销毁成绩与旧请求；数据源保留，避免登录返回后误切另一服务。
    key(repo, sessionVersion, refreshVersion) {
        GradeContent(repo, sessionVersion, source, { source = it }, onBack, onWebLogin)
    }
}

private data class GradeSelection(val year: String, val semester: String, val source: GradeSource) {
    val valid: Boolean get() = year.matches(Regex("[0-9]{4}")) && semester in setOf("3", "12")
}

@Composable
private fun GradeContent(repo: Repository, sessionVersion: Long, source: GradeSource, onSourceChange: (GradeSource) -> Unit,
    onBack: () -> Unit, onWebLogin: (SchoolService) -> Unit) {
    val ds = LocalDs.current
    val calendar = remember { repo.store.loadCalendar() }
    var year by remember {
        mutableStateOf(calendar?.year?.takeIf { it.matches(Regex("[0-9]{4}")) } ?: LocalDate.now().year.toString())
    }
    var semester by remember { mutableStateOf(calendar?.semester?.takeIf { it == "3" || it == "12" } ?: "3") }
    val selection = GradeSelection(year, semester, source)
    // 同来源、同学期刷新才保留旧结果，切换筛选不能让其他来源或学期冒充当前成绩。
    val cached = remember(selection) {
        if (selection.valid) runCatching { repo.loadGradeSnapshot(year, semester, source) }.getOrNull() else null
    }
    var report by remember(selection) { mutableStateOf(cached?.data) }
    var updatedAt by remember(selection) { mutableStateOf(cached?.updatedAt ?: 0L) }
    var selected by remember(selection) { mutableStateOf<TeachingGrade?>(null) }
    var error by remember(selection) { mutableStateOf<String?>(null) }
    var needsLogin by remember(selection) { mutableStateOf(false) }
    var loading by remember(selection) { mutableStateOf(selection.valid) }
    var refresh by remember(selection) { mutableIntStateOf(0) }

    LaunchedEffect(selection, refresh) {
        if (!selection.valid || !repo.isCurrentSession(sessionVersion)) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        error = null
        needsLogin = false
        try {
            val result = repo.grades(selection.year, selection.semester, selection.source)
            currentCoroutineContext().ensureActive()
            if (repo.isCurrentSession(sessionVersion)) {
                report = result.data
                updatedAt = result.updatedAt
                selected = null
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (repo.isCurrentSession(sessionVersion)) {
                needsLogin = failure is AuthFailed
                // 不把异常 message、URL、响应片段或个人字段放进状态提示。
                error = when (failure) {
                    is AuthFailed -> "${source.label}未连接或登录已失效，请完成网页登录后返回刷新。"
                    is GradeLoadException -> failure.reason.message
                    is IOException -> "网络连接失败，请检查网络后重试。"
                    else -> "成绩暂时无法读取，请稍后重试。"
                }
            }
        } finally {
            if (repo.isCurrentSession(sessionVersion)) loading = false
        }
    }

    val currentSession = repo.isCurrentSession(sessionVersion)
    val visibleReport = report.takeIf { currentSession }
    val detail = selected.takeIf { currentSession }
    if (detail != null) {
        GradeDetails(detail, onBack = { selected = null })
        return
    }

    SettingSubPage("学期成绩", "按学年与学期查询学校成绩", onBack) {
        SettingGroup {
            SettingEditor {
                SegmentedChoice(GradeSource.entries.map { it.name to it.label }, source.name,
                    { onSourceChange(GradeSource.valueOf(it)) })
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("起始学年", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = ds.text)
                    BasicTextField(
                        value = year,
                        onValueChange = { value -> year = value.filter { it in '0'..'9' }.take(4) },
                        singleLine = true,
                        textStyle = TextStyle(color = ds.text, fontSize = 17.sp,
                            fontWeight = FontWeight.Medium, textAlign = TextAlign.End),
                        cursorBrush = SolidColor(ds.accent),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).padding(start = 16.dp)
                            .padding(vertical = 14.dp).semantics { contentDescription = "起始学年" },
                        decorationBox = { input ->
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                if (year.isEmpty()) Text("例如 2026，表示 2026–2027 学年", fontSize = 13.sp,
                                    color = ds.sub, textAlign = TextAlign.End, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                                input()
                            }
                        },
                    )
                }
                if (selection.valid) {
                    Text("${year}–${year.toInt() + 1} 学年", fontSize = 13.sp, color = ds.sub)
                }
                SegmentedChoice(
                    listOf("3" to "第一学期", "12" to "第二学期"),
                    semester,
                    { semester = it },
                )
                // 主操作：主蓝实心胶囊，按压反馈由 NexioActionButton 统一提供。
                NexioActionButton(
                    text = if (loading) "正在读取成绩…" else if (visibleReport == null) "查询成绩" else "刷新成绩",
                    enabled = selection.valid && !loading && currentSession,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { refresh++ },
                )
            }
        }

        val message = when {
            !currentSession -> "登录状态已变化，请重新查询。"
            !selection.valid -> "请输入四位起始学年。"
            loading && visibleReport != null -> "正在刷新，暂时显示上次完整查询结果。"
            loading -> "正在读取该学期的全部成绩…"
            error != null -> error.orEmpty() + if (visibleReport != null) "\n本次刷新未完成，已保留该学期上次的完整结果。" else ""
            visibleReport != null -> "已读取该学期全部 ${visibleReport.total} 条成绩。"
            else -> "选择学年和学期后查询成绩。"
        }
        FootnoteText(message,
            color = if (error != null && currentSession) ds.danger else Color.Unspecified,
            modifier = Modifier.padding(bottom = 8.dp))

        if (visibleReport != null && updatedAt > 0L) {
            val time = remember(updatedAt) {
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(updatedAt))
            }
            FootnoteText("最近成功刷新 $time" + if (loading || error != null) " · 显示本地缓存" else "",
                modifier = Modifier.padding(bottom = 8.dp))
        }

        CardExpand(visible = currentSession && (needsLogin || (!loading && visibleReport == null))) {
            Spacer(Modifier.height(8.dp))
            SettingGroup {
                NexioSettingOption(
                    title = "${source.label}网页登录",
                    subtitle = "登录完成后返回本页刷新",
                    onClick = { onWebLogin(source.service) },
                )
            }
        }

        if (visibleReport != null) {
            visibleReport.averageGradePoint?.takeIf { it.isNotBlank() }?.let { gpa ->
                FootnoteText("学校返回的平均学分绩点：$gpa", modifier = Modifier.padding(bottom = 8.dp))
            }
            SectionHeader(if (error != null || loading) "上次查询结果" else "成绩明细")
            if (visibleReport.entries.isEmpty()) {
                AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                    Text("该学期暂无成绩。", color = ds.sub, fontSize = 14.sp)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap)) {
                    visibleReport.entries.chunked(2).forEach { row ->
                        Row(
                            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
                        ) {
                            row.forEach { grade ->
                                GradeCourseCard(grade, Modifier.weight(1f).fillMaxHeight()) { selected = grade }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            FootnoteText("数据来源：${source.label}。成绩、学分和绩点按学校原文展示，点按课程查看详情。",
                modifier = Modifier.padding(top = AppUiTokens.CardGap))
        }
    }
}

@Composable
private fun GradeCourseCard(grade: TeachingGrade, modifier: Modifier, onClick: () -> Unit) {
    val ds = LocalDs.current
    AppCard(modifier, insideMargin = PaddingValues(AppUiTokens.CardPadding), onClick = onClick) {
        Text(grade.courseName.gradeText(), color = ds.text, fontSize = 17.sp,
            lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, minLines = 2, maxLines = 2,
            overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(16.dp))
        Text("成绩", color = ds.sub, fontSize = 13.sp)
        GradeValueText(grade.score)
        Spacer(Modifier.height(12.dp))
        Text("学分 ${grade.credits.gradeText()}", color = ds.sub, fontSize = 13.sp, lineHeight = 20.sp)
        Text("绩点 ${grade.gradePoint.gradeText()}", color = ds.sub, fontSize = 13.sp, lineHeight = 20.sp)
    }
}

@Composable
private fun GradeDetails(grade: TeachingGrade, onBack: () -> Unit) {
    SettingSubPage("成绩详情", "学校原文", onBack) {
        SectionHeader("成绩")
        val metrics = listOf(
            "成绩" to grade.score, "学分" to grade.credits,
            "绩点" to grade.gradePoint, "学分绩点" to grade.creditGradePoint,
        )
        Column(verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap)) {
            metrics.chunked(2).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
                ) {
                    row.forEach { (label, value) ->
                        GradeMetricCard(label, value, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
        SectionHeader("课程")
        AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                GradeDetailField("课程名称", grade.courseName)
                GradeDetailField("课程代码", grade.courseCode)
                GradeDetailField("学年", grade.yearLabel)
                GradeDetailField("学期", grade.semesterLabel)
                GradeDetailField("课程性质", grade.courseNature)
                GradeDetailField("开课部门", grade.department)
                GradeDetailField("考试性质", grade.examType)
            }
        }
        val optionalFields = listOf(
            "课程类别" to grade.courseCategory, "课程归属" to grade.courseAttribute,
            "考核方式" to grade.assessmentMethod, "教学班" to grade.teachingClass,
            "任课教师" to grade.teacher, "是否学位课程" to grade.degreeCourse,
            "课程标记" to grade.courseMark,
        ).filter { it.second != null }
        if (optionalFields.isNotEmpty()) {
            SectionHeader("其他信息")
            AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    optionalFields.forEach { (label, value) -> GradeDetailField(label, value.orEmpty()) }
                }
            }
        }
    }
}

@Composable
private fun GradeMetricCard(label: String, value: String, modifier: Modifier) {
    val ds = LocalDs.current
    AppCard(modifier, insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
        Text(label, color = ds.sub, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        GradeValueText(value)
    }
}

/** 数字用指标字号；等级制成绩（优秀、合格）或空值属于文字状态，用状态字号，行高不变以保持并排卡片对齐。 */
@Composable
private fun GradeValueText(value: String) {
    val ds = LocalDs.current
    val numeric = value.trim().toDoubleOrNull() != null
    Text(value.gradeText(), color = ds.text,
        fontSize = if (numeric) AppUiTokens.MetricSize else AppUiTokens.StatusSize,
        lineHeight = 40.sp, fontWeight = if (numeric) FontWeight.Bold else FontWeight.SemiBold)
}

@Composable
private fun GradeDetailField(label: String, value: String) {
    val ds = LocalDs.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = ds.sub, fontSize = 13.sp)
        Text(value.gradeText(), color = ds.text, fontSize = 16.sp, lineHeight = 24.sp)
    }
}

private fun String.gradeText(): String = ifBlank { "—" }
