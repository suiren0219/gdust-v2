package com.menglimi.gdust.v2.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.basiccomponent.BasicComponentDefaults
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.SearchCleanup
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressindicator.LinearProgressIndicator
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.searchbar.InputField
import com.haooz.nexioui.text.NexioText as Text
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.NexioPageScaffold

/** 首页与服务目录共用入口定义，所有操作由 AppRoot 路由。 */
enum class CampusService(val title: String, val description: String, val group: String) {
    SCHEDULE("完整课表", "按周查看课程、教室与教师", "学习"),
    GRADES("学期成绩", "查询成绩、学分与绩点 GPA", "学习"),
    CHX_COURSES("学习通课程", "课程列表与任务点进度", "学习"),
    IMPORT("导入课表", "网页登录教务，导入整学期课程", "学习"),
    TODO("作业与待办", "考试、作业和自定义事项", "校园生活"),
    POWER("宿舍电量", "绑定宿舍，查看用电趋势与历史", "校园生活"),
    NOTICES("学校公告", "门户通知、教务处公告与官网新闻", "校园生活"),
    FIVE_EDUCATION("五育平台", "活动与综合评价 · 需校园网", "校园生活"),
    LESSON_REMINDER("课程提醒", "课前、次日与课中提醒", "提醒与桌面"),
    TODO_REMINDER("待办提醒", "作业、考试与事项的到期提醒", "提醒与桌面"),
    WIDGETS("桌面小部件", "课表、电量、待办 · 分类预览与添加", "提醒与桌面"),
    CHX_LINK("学习通联动", "登录学习通，手动同步作业", "连接与工具"),
    CHX_NOTIFICATIONS("学习通通知识别", "从通知生成待办 · 需授予通知读取权限", "连接与工具"),
    SUMMARY("公告总结", "使用已配置的 AI 服务提炼公告", "连接与工具"),
    SETTINGS("应用设置", "账号、外观、自动同步与数据备份", "连接与工具"),
}

@Composable
fun CampusServicesScreen(
    signedIn: Boolean,
    accountName: String,
    onLogin: () -> Unit,
    onOpen: (CampusService) -> Unit,
    onBack: () -> Unit,
) {
    val ds = LocalDs.current
    val focus = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    val search = query.trim()
    val services = CampusService.entries.filter {
        search.isBlank() || "${it.title} ${it.description} ${it.group}".contains(search, ignoreCase = true)
    }
    BackHandler {
        if (query.isNotEmpty()) { query = ""; focus.clearFocus() } else onBack()
    }
    NexioPageScaffold(
        title = "校园服务",
        onBack = { if (query.isNotEmpty()) { query = ""; focus.clearFocus() } else onBack() },
    ) { scaffoldPadding, _, _ ->
    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding().overScrollVertical().scrollEndHaptic(),
        contentPadding = PaddingValues(
            start = nexioPagePadding(),
            end = nexioPagePadding(),
            top = scaffoldPadding.calculateTopPadding(),
            bottom = scaffoldPadding.calculateBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PageSubtitle("学习、生活与提醒，都在这里")
        }
        item {
            CompositionLocalProvider(LocalContentColor provides ds.text) {
                InputField(
                    query = query, onQueryChange = { query = it },
                    onSearch = { focus.clearFocus() },
                    expanded = searching, onExpandedChange = { searching = it },
                    label = "搜索校园服务",
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            FlatIconButton(onClick = { query = "" }, minWidth = 44.dp, minHeight = 44.dp) {
                                Icon(NexioIcons.Basic.SearchCleanup, "清除搜索", Modifier.size(24.dp), tint = ds.text)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "搜索校园服务" },
                )
            }
        }
        if (search.isBlank()) item {
            DashboardCard {
                ServiceActionRow(
                    title = if (signedIn) accountName.ifBlank { "账号与个人信息" } else "登录校园账号",
                    description = if (signedIn) "账号信息与同步设置" else "登录后同步课表；电量和本地待办也可独立使用",
                    onClick = { if (signedIn) onOpen(CampusService.SETTINGS) else onLogin() },
                )
            }
        }
        services.groupBy { it.group }.forEach { (group, entries) ->
            // 分组标题与所属卡片放在同一项里，避免列表 12dp 间距把标题和卡片拉开。
            item(key = group) {
                Column {
                    SectionHeader(group)
                    DashboardCard {
                        entries.forEachIndexed { index, service ->
                            if (index > 0) SettingDivider()
                            ServiceActionRow(service.title, service.description, onClick = { onOpen(service) })
                        }
                    }
                }
            }
        }
        if (services.isEmpty()) item {
            CampusStatusCard("没有找到相关服务", "试试“课表”“学习通”或“提醒”。")
        }
        item { Spacer(Modifier.height(4.dp)) }
    }
    }
}

/** 窄内容区与系统大字号改为纵向排布，避免尾部指标或操作挤压正文。 */
@Composable
internal fun CampusAdaptiveContent(content: @Composable (stacked: Boolean) -> Unit) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        content(maxWidth < 320.dp || fontScale >= 1.3f)
    }
}

/** 默认连续圆角卡与 12dp 分组间距，适用于 Nexio 二级设置页。 */
@Composable
internal fun NexioSettingGroup(content: @Composable ColumnScope.() -> Unit) {
    DashboardCard(content = content)
    Spacer(Modifier.height(12.dp))
}

@Composable
internal fun NexioSettingOption(
    title: String,
    subtitle: String? = null,
    detail: String? = null,
    danger: Boolean = false,
    switch: Boolean? = null,
    onSwitch: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    SettingOption(title, subtitle, detail, danger, switch, onSwitch, onClick)
}

/** 通过共享 AppCard 使用 NexioUI 连续圆角与统一按压反馈。 */
@Composable
internal fun DashboardCard(
    modifier: Modifier = Modifier,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    AppCard(
        modifier = modifier.fillMaxWidth(),
        insideMargin = insideMargin,
        onClick = onClick,
        content = content,
    )
}

@Composable
internal fun ServiceActionRow(
    title: String,
    description: String,
    onClick: () -> Unit,
    detail: String? = null,
) {
    val ds = LocalDs.current
    CampusAdaptiveContent { stacked ->
        ArrowPreference(
            title = title,
            summary = description.takeUnless { stacked },
            onClick = onClick,
            titleColor = BasicComponentDefaults.titleColor(color = ds.text),
            summaryColor = BasicComponentDefaults.summaryColor(color = ds.sub),
            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            endActions = {
                if (!stacked && detail != null) Text(detail, fontSize = 13.sp, color = ds.accentText,
                    textAlign = TextAlign.End, modifier = Modifier.widthIn(max = 120.dp))
            },
            bottomAction = if (stacked) {
                {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(description, fontSize = 14.sp, lineHeight = 21.sp, color = ds.sub)
                        if (detail != null) Text(detail, fontSize = 13.sp, lineHeight = 20.sp, color = ds.accentText)
                    }
                }
            } else null,
        )
    }
}

/** 校园业务共用状态区，加载、空态与错误只保留一份布局。 */
@Composable
internal fun CampusStatusCard(
    title: String,
    message: String,
    danger: Boolean = false,
    loading: Boolean = false,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val ds = LocalDs.current
    AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
        Text(title, fontSize = AppUiTokens.CardTitleSize, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold,
            color = if (danger) ds.danger else ds.text)
        if (message.isNotBlank()) Text(message, fontSize = 14.sp, lineHeight = 21.sp, color = ds.sub,
            modifier = Modifier.padding(top = 8.dp))
        if (loading) LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            colors = ProgressIndicatorDefaults.progressIndicatorColors(foregroundColor = ds.accentText, backgroundColor = ds.breakBar),
        )
        content()
    }
}
