package com.menglimi.gdust.v2.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import com.haooz.nexioui.basiccomponent.BasicComponent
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.menglimi.gdust.v2.data.AuthFailed
import com.menglimi.gdust.v2.data.GradeLoadException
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
                SegmentedChoice(GradeSource.entries.map { it to it.label }, source, onSourceChange)
                NexioField(
                    value = year,
                    onValueChange = { value -> year = value.filter { it in '0'..'9' }.take(4) },
                    placeholder = "起始学年", hint = "例如 2026", keyboardType = KeyboardType.Number,
                )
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
            SectionHeader(if (error != null || loading) "上次查询汇总" else "学期汇总")
            val credits = visibleReport.entries.map { it.credits.trim().toBigDecimalOrNull() }
            val totalCredits = if (credits.all { it != null }) credits.filterNotNull()
                .fold(java.math.BigDecimal.ZERO, java.math.BigDecimal::add).stripTrailingZeros().toPlainString() else "—"
            AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                CampusAdaptiveContent { stacked ->
                    if (stacked) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            GradeMetric("平均学分绩点", visibleReport.averageGradePoint.orEmpty())
                            GradeMetric("课程学分合计", totalCredits)
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            GradeMetric("平均学分绩点", visibleReport.averageGradePoint.orEmpty(), Modifier.weight(1f))
                            GradeMetric("课程学分合计", totalCredits, Modifier.weight(1f))
                        }
                    }
                }
                Text("GPA 按学校返回值展示；学分为本页课程相加，不代表已获学分，缺值时不估算。",
                    fontSize = 13.sp, lineHeight = 20.sp, color = ds.sub, modifier = Modifier.padding(top = 12.dp))
            }
            SectionHeader(if (error != null || loading) "上次查询结果" else "成绩明细", trailing = "${visibleReport.total} 门")
            if (visibleReport.entries.isEmpty()) {
                CampusStatusCard("该学期暂无成绩", "可稍后刷新，或切换学期查询。")
            } else {
                AppCard(Modifier.fillMaxWidth()) {
                    visibleReport.entries.forEachIndexed { index, grade ->
                        if (index > 0) SettingDivider()
                        GradeCourseRow(grade) { selected = grade }
                    }
                }
            }
            FootnoteText("数据来源：${source.label}。成绩、学分和绩点按学校原文展示，点按课程查看详情。",
                modifier = Modifier.padding(top = AppUiTokens.CardGap))
        }
    }
}

@Composable
private fun GradeCourseRow(grade: TeachingGrade, onClick: () -> Unit) {
    val ds = LocalDs.current
    CampusAdaptiveContent { stacked ->
        BasicComponent(
            onClick = onClick, role = androidx.compose.ui.semantics.Role.Button,
            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            endActions = if (stacked) null else {
                {
                    Column(Modifier.widthIn(max = 112.dp), horizontalAlignment = Alignment.End) {
                        GradeCourseScore(grade, TextAlign.End)
                    }
                }
            },
        ) {
            Text(grade.courseName.gradeText(), color = ds.text, fontSize = 17.sp,
                lineHeight = 24.sp, fontWeight = FontWeight.Medium)
            if (stacked) {
                Column(Modifier.padding(top = 12.dp)) { GradeCourseScore(grade) }
            }
            Text("学分 ${grade.credits.gradeText()} · 绩点 ${grade.gradePoint.gradeText()}",
                color = ds.sub, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun GradeCourseScore(grade: TeachingGrade, textAlign: TextAlign = TextAlign.Start) {
    val ds = LocalDs.current
    Text("成绩", color = ds.sub, fontSize = 13.sp, lineHeight = 20.sp, textAlign = textAlign)
    Text(grade.score.gradeText(), color = ds.text, fontSize = AppUiTokens.StatusSize,
        lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, textAlign = textAlign)
}

@Composable
private fun GradeDetails(grade: TeachingGrade, onBack: () -> Unit) {
    SettingSubPage("成绩详情", "学校原文", onBack) {
        SectionHeader("成绩")
        val metrics = listOf(
            "成绩" to grade.score, "学分" to grade.credits,
            "绩点" to grade.gradePoint, "学分绩点" to grade.creditGradePoint,
        )
        CampusAdaptiveContent { stacked ->
            Column(verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap)) {
                metrics.chunked(if (stacked) 1 else 2).forEach { row ->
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
    AppCard(modifier, insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
        GradeMetric(label, value)
    }
}

@Composable
private fun GradeMetric(label: String, value: String, modifier: Modifier = Modifier) {
    val ds = LocalDs.current
    Column(modifier) {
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
