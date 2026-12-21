package com.menglimi.gdust.v2.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.basiccomponent.BasicComponentDefaults
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.switch.Switch
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.BuildConfig
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.LocalPageActive
import com.menglimi.gdust.v2.ui.NexioPageScaffold
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 作者署名与主页（改这里一处即可）。 */
internal const val APP_AUTHOR = "穗稔"
internal const val APP_GITHUB = "https://github.com/suiren0219/gdust-v2"
internal const val SCHOOL_SITE = "https://www.gdust.edu.cn"

internal fun openProjectHomepage(context: android.content.Context) {
    runCatching {
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(APP_GITHUB)))
    }.onFailure {
        context.getSystemService(android.content.ClipboardManager::class.java)
            .setPrimaryClip(android.content.ClipData.newPlainText("GitHub", APP_GITHUB))
        android.widget.Toast.makeText(context, "项目地址已复制", android.widget.Toast.LENGTH_SHORT).show()
    }
}

internal fun openSchoolSite(context: android.content.Context) {
    runCatching {
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(SCHOOL_SITE)))
    }.onFailure {
        context.getSystemService(android.content.ClipboardManager::class.java)
            .setPrimaryClip(android.content.ClipData.newPlainText("学校官网", SCHOOL_SITE))
        android.widget.Toast.makeText(context, "官网地址已复制", android.widget.Toast.LENGTH_SHORT).show()
    }
}

/** 设置分组卡片直接交由 AppCard 统一呈现当前材质与文字对比度护栏，不再叠加第二层实底遮住玻璃效果。 */
@Composable
internal fun SettingsCard(
    modifier: Modifier = Modifier,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    AppCard(modifier.fillMaxWidth(), insideMargin = insideMargin, content = content)
}

@Composable
internal fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    SettingsCard(content = content)
    Spacer(Modifier.height(AppUiTokens.CardGap))
}

/** 窄屏和大字号优先纵向展开，阈值按控件实际可用宽度计算。 */
internal fun settingsUseStackedLayout(availableWidthDp: Float, fontScale: Float): Boolean =
    availableWidthDp < AppUiTokens.StackedWidthDp || fontScale >= AppUiTokens.StackedFontScale

@Composable
internal fun SettingsAdaptiveLayout(content: @Composable (stacked: Boolean) -> Unit) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        content(settingsUseStackedLayout(maxWidth.value, fontScale))
    }
}

@Composable
internal fun SettingsActions(content: @Composable (Modifier) -> Unit) {
    SettingsAdaptiveLayout { stacked ->
        if (stacked) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                content(Modifier.fillMaxWidth())
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                content(Modifier.weight(1f))
            }
        }
    }
}

/** 空间充足时保留玻璃分段；窄屏和大字号将全部选项换行展示。 */
@Composable
internal fun <T> SettingsChoice(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ds = LocalDs.current
    val haptic = LocalHapticFeedback.current
    Box(modifier.fillMaxWidth()) {
        SettingsAdaptiveLayout { stacked ->
            if (!stacked) {
                SegmentedChoice(options, selected, onSelect)
            } else {
                FlowRow(Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { (value, label) ->
                        val chosen = value == selected
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onSelect(value)
                            },
                            modifier = Modifier.heightIn(min = 44.dp).semantics {
                                this.selected = chosen
                                role = Role.RadioButton
                            },
                            minHeight = 44.dp, cornerRadius = 100.dp,
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                color = if (chosen) ds.primaryAction else ds.inset,
                                contentColor = if (chosen) Color.White else ds.text,
                            ),
                        ) {
                            Text(label, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

/** 保留常规行内输入；空间不足时让标签和输入各占一行。 */
@Composable
internal fun SettingsField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier,
    visual: VisualTransformation = VisualTransformation.None,
    enabled: Boolean = true,
    hint: String = "请输入",
) {
    val ds = LocalDs.current
    Box(modifier.fillMaxWidth()) {
        SettingsAdaptiveLayout { stacked ->
            if (!stacked) {
                NexioField(value, onValueChange, label, keyboardType, visual = visual, enabled = enabled, hint = hint)
            } else {
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(label, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium,
                        color = if (enabled) ds.text else nexioSupportingTextColor())
                    BasicTextField(
                        value = value, onValueChange = onValueChange, enabled = enabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ContinuousRoundedRectangle(AppUiTokens.ItemCorner))
                            .background(ds.inset)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .heightIn(min = 24.dp)
                            .semantics { contentDescription = label },
                        textStyle = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, color = if (enabled) ds.text else nexioSupportingTextColor()),
                        singleLine = true, cursorBrush = SolidColor(ds.accent),
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType), visualTransformation = visual,
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                if (value.isEmpty()) Text(hint, fontSize = 14.sp, lineHeight = 20.sp, color = nexioSupportingTextColor())
                                inner()
                            }
                        },
                    )
                }
            }
        }
    }
}

/** 所有设置子页共用偏好行；支持内联展开旋转箭头（[expanded] != null），与二级页面右箭头明确区分。 */
@Composable
internal fun SettingsPreference(
    title: String,
    subtitle: String? = null,
    detail: String? = null,
    icon: ImageVector? = null,
    accent: Color = SettingsAccents.Blue,
    danger: Boolean = false,
    enabled: Boolean = true,
    switch: Boolean? = null,
    onSwitch: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    expanded: Boolean? = null,
) {
    val ds = LocalDs.current
    val supportColor = nexioSupportingTextColor()
    val haptic = LocalHapticFeedback.current
    val titleColor = BasicComponentDefaults.titleColor(color = if (danger) ds.danger else ds.text)
    val summaryColor = BasicComponentDefaults.summaryColor(color = supportColor)
    val margins = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    val leading: (@Composable () -> Unit)? = icon?.let { image ->
        { AppIconTile(image, if (danger) SettingsAccents.Red else accent, Modifier.padding(end = 8.dp)) }
    }
    val isSwitch = switch != null && onSwitch != null
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded == true) -90f else 90f,
        label = "settings_expand_chevron",
    )
    SettingsAdaptiveLayout { stacked ->
        val inlineDetail = detail?.takeUnless { stacked || it.length > 8 || isSwitch }
        val belowDetail = detail?.takeUnless { it == inlineDetail }
        val trailing: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
            inlineDetail?.let {
                Text(it, fontSize = 13.sp, lineHeight = 19.sp, color = supportColor, textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(max = 120.dp))
            }
            if (expanded != null) {
                Icon(
                    imageVector = NexioIcons.ChevronForward,
                    contentDescription = if (expanded) "收起" else "展开",
                    modifier = Modifier.padding(start = if (inlineDetail != null) 4.dp else 0.dp)
                        .size(16.dp).rotate(chevronRotation),
                    tint = supportColor,
                )
            }
        }
        val summary = listOfNotNull(subtitle, belowDetail).joinToString("\n").takeIf { it.isNotBlank() }
        when {
            isSwitch -> BasicComponent(
                modifier = modifier.toggleable(value = switch == true, enabled = enabled, role = Role.Switch,
                    onValueChange = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onSwitch(it)
                    }),
                title = title, summary = summary, titleColor = titleColor, summaryColor = summaryColor,
                startAction = leading.takeUnless { stacked },
                endActions = {
                    Box(Modifier.heightIn(min = 44.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                        Switch(checked = switch == true, onCheckedChange = null, enabled = enabled)
                    }
                },
                insideMargin = margins, enabled = enabled,
            )
            onClick != null && expanded != null -> BasicComponent(
                modifier = modifier, title = title, summary = summary, onClick = onClick, titleColor = titleColor,
                summaryColor = summaryColor, startAction = leading.takeUnless { stacked }, endActions = trailing,
                insideMargin = margins, enabled = enabled,
            )
            onClick != null -> ArrowPreference(
                modifier = modifier, title = title, summary = summary, onClick = onClick, titleColor = titleColor,
                summaryColor = summaryColor, startAction = leading.takeUnless { stacked }, endActions = trailing,
                insideMargin = margins, enabled = enabled,
            )
            else -> BasicComponent(
                modifier = modifier, title = title, summary = summary, titleColor = titleColor, summaryColor = summaryColor,
                startAction = leading.takeUnless { stacked }, endActions = trailing.takeIf { inlineDetail != null },
                insideMargin = margins, enabled = enabled,
            )
        }
    }
}

/** 设置二级页通用骨架：NexioUI 可折叠渐进模糊顶栏 + 玻璃返回按钮 + 左缘右滑返回手势 + 弹簧越界回弹。 */
@Composable
internal fun SettingSubPage(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    hasBottomBar: Boolean = false,
    content: @Composable () -> Unit,
) {
    androidx.activity.compose.BackHandler(enabled = LocalPageActive.current) { onBack() }

    NexioPageScaffold(
        title = title,
        onBack = onBack,
        hasBottomBar = hasBottomBar,
        modifier = Modifier.settingsEdgeBack(onBack),
        isolateTopBarContent = true,
    ) { scaffoldPadding, _, _ ->
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .overScrollVertical()
                .scrollEndHaptic()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = nexioPagePadding())
                .padding(top = scaffoldPadding.calculateTopPadding(), bottom = scaffoldPadding.calculateBottomPadding()),
        ) {
            if (subtitle.isNotBlank()) {
                PageSubtitle(subtitle, Modifier.padding(bottom = AppUiTokens.CardGap))
            }
            content()
        }
    }
}

/** 个人信息：本机身份快照（不做任何编辑上传，全部只读展示）。 */
@Composable
fun ProfileScreen(repo: Repository, onBack: () -> Unit, offlinePreview: Boolean = false) {
    val ds = LocalDs.current
    val preview = offlinePreview || BuildConfig.PREVIEW_TARGET
    val store = repo.store
    val context = LocalContext.current
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "2.0.0-alpha"
        }.getOrDefault("2.0.0-alpha")
    }
    val scope = rememberCoroutineScope()
    var birthdayReading by remember { mutableStateOf(false) }
    var birthdayStatus by remember { mutableStateOf(if (store.birthdayMonthDay.isBlank()) "尚未从教务获取" else "已保存生日月日") }
    SettingSubPage("个人信息", "账号与本机数据", onBack) {
        SectionHeader("身份")
        AccountIdentityCard(repo)
        SettingsGroup {
            SettingsPreference(title = "生日祝福", subtitle = "仅保存教务返回的月日，生日当天祝福一次；不推算年龄。", detail = birthdayStatus)
            SettingEditor {
                NexioActionButton(
                    if (birthdayReading) "正在读取…" else "从教务读取生日",
                    enabled = !preview && !birthdayReading,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (preview) return@NexioActionButton
                    birthdayReading = true
                    scope.launch {
                        try {
                            birthdayStatus = if (repo.refreshTeachingBirthday()) "已保存生日月日" else "教务未提供可识别的出生日期"
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            birthdayStatus = "读取失败，请检查教务登录状态后重试。"
                        } finally {
                            birthdayReading = false
                        }
                    }
                }
            }
        }
        SectionHeader("数据")
        SettingsGroup {
            SettingsPreference(title = "课表来源", detail = when (store.scheduleSource) {
                "zf_term" -> "教务整学期"; "portal_week" -> "门户本周"; else -> "未同步"
            })
            SettingDivider()
            SettingsPreference(title = "本地缓存课程", detail = "${store.loadBlocks().size} 张卡")
            SettingDivider()
            SettingsPreference(title = "校历", detail = store.loadCalendar()?.let { "第 ${it.week}/${it.allWeek} 周" } ?: "未同步")
            SettingDivider()
            SettingsPreference(
                title = "水电绑定",
                detail = if (store.hasPowerBinding) store.powerRoomName else "未绑定",
            )
        }
        SectionHeader("隐私")
        SettingsGroup {
            Text(
                "敏感登录凭证和水电绑定只存本机加密存储，课表缓存也仅保存在本机。\n无自建服务器、无账号体系、无遥测；密码默认不保存，只有兼容登录主动勾选记住后才会加密保存。",
                fontSize = 13.sp, lineHeight = 19.sp, color = ds.sub,
                modifier = Modifier.padding(AppUiTokens.CardPadding),
            )
        }
        FootnoteText("版本 $version · 作者 $APP_AUTHOR")
    }
}

/** 关于与更新：版本信息 + 更新说明 + 数据链路。 */
@Composable
fun AboutScreen(repo: Repository, onBack: () -> Unit) {
    val ds = LocalDs.current
    val context = LocalContext.current
    val pkgInfo = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
    }
    val versionName = pkgInfo?.versionName ?: "2.0.0-alpha"
    val versionCode = pkgInfo?.let {
        if (android.os.Build.VERSION.SDK_INT >= 28) it.longVersionCode else @Suppress("DEPRECATION") it.versionCode
    } ?: 1L
    SettingSubPage("关于与更新", "版本 · 更新说明 · 数据链路", onBack) {
        val hostContext = androidx.compose.ui.platform.LocalContext.current
        SectionHeader("版本")
        SettingsGroup {
            SettingsPreference(title = "作者", detail = APP_AUTHOR)
            SettingDivider()
            SettingsPreference(
                title = "项目主页",
                subtitle = "GitHub · 源码与问题反馈",
                onClick = { openProjectHomepage(hostContext) },
            )
            SettingDivider()
            SettingsPreference(
                title = "学校官网",
                subtitle = "广东科技学院 · gdust.edu.cn",
                onClick = { openSchoolSite(hostContext) },
            )
            SettingDivider()
            SettingsPreference(title = "当前版本", detail = "$versionName ($versionCode)")
        }
        SectionHeader("本版更新")
        SettingsGroup {
            Column(Modifier.padding(AppUiTokens.CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                UpdateItem("纯 NexioUI + SoftGlass 重构", "全站升级为 NexioUI 折叠渐进模糊顶栏、液态玻璃底栏、弹窗与多档材质切换")
                UpdateItem("真实学期课表", "教务学期导入按每门课的实际周次保存，分段开课、单双周、调课独立保留")
                UpdateItem("电量图表", "走势图加坐标轴刻度与时间轴、预警阈值虚线，点按查看任意采样点")
                UpdateItem("登录一次保持", "门户与教务会话本机加密保存；断网不掉登录，只有学校端失效才要求重登")
                UpdateItem("AI 服务", "手动配置兼容模型，获取模型列表并按需测试连接；对话历史保存在本机")
                UpdateItem("本机缓存", "成绩、学习通课程与公告保留最近成功结果，刷新失败时仍可查看")
                UpdateItem("交互", "课表左右滑翻周、设置右滑返回、电费下拉刷新、启动页自选")
            }
        }
        SectionHeader("数据链路")
        SettingsGroup {
            Text(
                "课表/校历/通知 → 学校门户（smart-admin-api）\n整学期课表 → 正方教务（经 WebVPN 或校内网）\n水电 → 完美校园智能水电接口\nAI 总结 → 你自填的 OpenAI 兼容端点",
                fontSize = 13.sp, lineHeight = 19.sp, color = ds.sub,
                modifier = Modifier.padding(AppUiTokens.CardPadding),
            )
        }
        SectionHeader("第三方开源组件")
        SettingsGroup {
            Column(Modifier.padding(AppUiTokens.CardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("NexioUI · Apache-2.0", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ds.text)
                Text("本应用包含固定版本的 NexioUI 源码。完整许可证与 NOTICE 随应用一并提供。",
                    fontSize = 13.sp, lineHeight = 19.sp, color = ds.sub)
            }
        }
        FootnoteText("广科课程表 · 由 $APP_AUTHOR 制作 · AGPL-3.0 开源\n个人项目，与广东科技学院官方无关 · 界面组件来自 NexioUI & SoftGlass")
    }
}

@Composable
private fun UpdateItem(title: String, desc: String) {
    val ds = LocalDs.current
    Column {
        Text("• $title", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ds.text)
        Text(desc, fontSize = 13.sp, lineHeight = 19.sp, color = ds.sub, modifier = Modifier.padding(start = 14.dp, top = 2.dp))
    }
}
