package com.menglimi.gdust.v2.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image as ComposeImage
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Background
import com.haooz.nexioui.icon.extended.Backup
import com.haooz.nexioui.icon.extended.BankCards
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Community
import com.haooz.nexioui.icon.extended.ContactsCircle
import com.haooz.nexioui.icon.extended.ConvertFile
import com.haooz.nexioui.icon.extended.Favorites
import com.haooz.nexioui.icon.extended.Folder
import com.haooz.nexioui.icon.extended.GridView
import com.haooz.nexioui.icon.extended.Home
import com.haooz.nexioui.icon.extended.Image
import com.haooz.nexioui.icon.extended.Import
import com.haooz.nexioui.icon.extended.Info
import com.haooz.nexioui.icon.extended.Layers
import com.haooz.nexioui.icon.extended.Link
import com.haooz.nexioui.icon.extended.ListView
import com.haooz.nexioui.icon.extended.Lock
import com.haooz.nexioui.icon.extended.Messages
import com.haooz.nexioui.icon.extended.MindMap
import com.haooz.nexioui.icon.extended.Months
import com.haooz.nexioui.icon.extended.Notes
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.icon.extended.Report
import com.haooz.nexioui.icon.extended.Search
import com.haooz.nexioui.icon.extended.Share
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.icon.extended.Theme
import com.haooz.nexioui.icon.extended.Timer
import com.haooz.nexioui.icon.extended.Tune
import com.haooz.nexioui.icon.extended.Unlock
import com.haooz.nexioui.icon.extended.Update
import com.haooz.nexioui.icon.extended.Weeks
import com.haooz.nexioui.icon.extended.Years
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.slider.Slider
import com.haooz.nexioui.slider.SliderHapticEffect
import com.haooz.nexioui.text.NexioText as Text
import com.menglimi.gdust.v2.data.AutomaticMaintenanceStatus
import com.menglimi.gdust.v2.data.AutomaticMaintenanceWorkState
import com.menglimi.gdust.v2.data.AutomaticSyncBlockReason
import com.menglimi.gdust.v2.data.PowerQueryPreset
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.ui.AiSparkleIcon
import com.menglimi.gdust.v2.ui.AppThemeMode
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.LocalPageActive
import com.menglimi.gdust.v2.ui.LocalWallpaperState
import com.menglimi.gdust.v2.ui.NexioPageScaffold
import com.menglimi.gdust.v2.ui.WallpaperState
import com.menglimi.gdust.v2.ui.persistAppMonetEnabled
import com.menglimi.gdust.v2.ui.persistAppThemeMode
import com.menglimi.gdust.v2.ui.persistCardAppearanceConfig
import com.menglimi.gdust.v2.ui.rememberAppAppearance
import com.menglimi.gdust.v2.ui.resetCardAppearanceConfig
import com.menglimi.gdust.v2.ui.wallpaperScrimColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

internal const val SCHOOL_MAINTENANCE_CONSENT_MESSAGE =
    "此功能默认关闭，开启学校门户/教务会话自动维护和课表同步后，由本机直连学校，使用已有会话尝试维护与同步，以 4 小时为目标；系统省电与后台限制可能延后执行，不保证永久保活或准点同步。\n\n" +
        "可能增加耗电和流量，学校仍可能要求验证码、限制请求（429）或要求手动认证。失败时仅保留状态，不会自动弹出登录页；需要时请自行连接或重新认证。\n\n" +
        "关闭会停止学校门户/教务会话自动维护和课表自动同步；本地缓存、手动同步与导入、通知提醒、学习通及宿舍电量的独立功能不受影响。只有点击“同意并开启”才启用，取消不修改设置。"

/**
 * Adapted from NexioSchedule, revision 28a99a3:
 * ui-shared/.../ui/screens/SettingsScreen.kt (SettingsEntryRow / SettingsEntryIcon),
 * SettingsSearch.kt and ui/activities/PreferenceSettingsScreen.kt.
 * Retains the grouped Miuix layout and icon geometry; actions use GDUST's local repository.
 */
@Composable
fun SettingsScreen(
    repo: Repository,
    syncError: String?,
    onSync: () -> Unit,
    onWebImport: () -> Unit,
    onReminder: () -> Unit,
    onTodoReminder: () -> Unit = {},
    onChxNotifications: () -> Unit,
    onChxEntry: () -> Unit,
    onProfile: () -> Unit,
    onAbout: () -> Unit,
    onExportBackup: ManagedActivityResultLauncher<String, Uri?>,
    onImportBackup: (Uri) -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit,
    loggedIn: Boolean = true,
    chxSessionSaved: Boolean = false,
    openSection: MutableState<String?>,
    openGroupState: MutableState<String?> = rememberSaveable { mutableStateOf(null) },
    syncing: Boolean = false,
    onOpenAiService: () -> Unit = {},
    onGrades: () -> Unit = {},
    onChxCourses: () -> Unit = {},
    onSchoolNotices: () -> Unit = {},
    onFiveEducation: () -> Unit = {},
    onReconnectService: ((com.menglimi.gdust.v2.data.SchoolService) -> Unit)? = null,
    offlinePreview: Boolean = false,
    onOpenMcp: () -> Unit = {},
    category: MutableState<String?> = openGroupState,
    onSchedules: () -> Unit = {},
    onShareSchedule: () -> Unit = onOpenMcp,
    onBackgroundGuide: () -> Unit = {},
    onPermissions: () -> Unit = {},
    onImportFile: () -> Unit = {},
    onSyncCalendar: () -> Unit = {},
) {
    val ds = LocalDs.current
    val active = LocalPageActive.current
    val preview = offlinePreview || com.menglimi.gdust.v2.BuildConfig.PREVIEW_TARGET
    val wallpaperState = LocalWallpaperState.current
    val secondary = ds.sub
    val store = repo.store
    val appearance = rememberAppAppearance().value
    var isIndependentSchedule by remember(store) { mutableStateOf(store.isIndependentSchedule) }
    var cachedBlockCount by remember(store) { mutableStateOf(store.loadBlocks().size) }
    var cachedCalendar by remember(store) { mutableStateOf(store.loadCalendar()) }
    var lastSyncAtLocal by remember(store) { mutableStateOf(store.lastSyncAt) }
    var reminderEnabledLocal by remember(store) { mutableStateOf(store.reminderEnabled) }
    var todoReminderEnabledLocal by remember(store) { mutableStateOf(store.todoReminderEnabled) }
    var hasLlmLocal by remember(store) { mutableStateOf(store.hasLlm) }
    var hasWebImportSession by remember(store) { mutableStateOf(store.loadWebImportPage().isNotBlank()) }
    DisposableEffect(store, active) {
        val refreshSchedule: () -> Unit = {
            isIndependentSchedule = store.isIndependentSchedule
            cachedBlockCount = store.loadBlocks().size
            cachedCalendar = store.loadCalendar()
            lastSyncAtLocal = store.lastSyncAt
        }
        val stop = if (active) store.observeSchedule(refreshSchedule) else null
        if (active) refreshSchedule()
        onDispose { stop?.invoke() }
    }
    val focusManager = LocalFocusManager.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var subPage by category

    var thresholdText by remember(store) { mutableStateOf(formatWarnNumber(store.warnThreshold)) }
    var dropText by remember(store) { mutableStateOf(formatWarnNumber(store.warnDropRate)) }
    var thresholdSaved by remember { mutableStateOf(false) }
    var thresholdError by remember { mutableStateOf<String?>(null) }
    var warnThresholdLocal by remember(store) { mutableStateOf(store.warnThreshold) }
    var termStart by rememberSaveable { mutableStateOf(store.termStartDate) }
    var termStartLocal by remember(store) { mutableStateOf(store.termStartDate) }
    // 普通 prefs 不会触发重组，选中态必须用本地镜像并同步写回。
    var startTabLocal by remember(store) { mutableStateOf(store.startTab) }
    var sampleIntervalLocal by remember(store) { mutableStateOf(store.sampleIntervalMinutes) }
    var powerPresetLocal by remember(store) { mutableStateOf(store.powerQueryPreset) }
    var smartWeekendLocal by remember(store) { mutableStateOf(store.smartHideWeekend) }
    var autoSyncLocal by remember(store) { mutableStateOf(store.autoSyncEnabled) }
    var showAutoSyncConsent by remember { mutableStateOf(false) }
    // 不保存到父页的 SaveableStateHolder；退出设置后不能恢复出日志覆盖层或待确认弹窗。
    var showActivityLog by remember { mutableStateOf(false) }
    // 教务夜间关闭：开关与 HH:mm 时段（prefs 不触发重组，用本地镜像）。
    var maintenanceLocal by remember(store) { mutableStateOf(store.maintenanceReminderEnabled) }
    var maintStartText by remember(store) { mutableStateOf(com.menglimi.gdust.v2.data.MaintenanceWindow.format(store.maintenanceStartMin)) }
    var maintEndText by remember(store) { mutableStateOf(com.menglimi.gdust.v2.data.MaintenanceWindow.format(store.maintenanceEndMin)) }
    var maintSaved by remember { mutableStateOf(false) }
    var maintError by remember { mutableStateOf<String?>(null) }
    var maintWindowLocal by remember(store) { mutableStateOf("${maintStartText}–${maintEndText}") }
    var termWeeksText by remember(store) { mutableStateOf(store.termWeeks.takeIf { it > 0 }?.toString() ?: "") }
    var termWeekText by remember(store) { mutableStateOf(store.termCurrentWeek.takeIf { it > 0 }?.toString() ?: "") }
    var termSaved by remember { mutableStateOf(false) }
    var termError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(active, store) {
        if (active) {
            autoSyncLocal = store.autoSyncEnabled
            smartWeekendLocal = store.smartHideWeekend
            powerPresetLocal = store.powerQueryPreset
            sampleIntervalLocal = store.sampleIntervalMinutes
            warnThresholdLocal = store.warnThreshold
            if (openSection.value != "warn") {
                thresholdText = formatWarnNumber(store.warnThreshold)
                dropText = formatWarnNumber(store.warnDropRate)
                thresholdSaved = false
                thresholdError = null
            }
            reminderEnabledLocal = store.reminderEnabled
            todoReminderEnabledLocal = store.todoReminderEnabled
            hasLlmLocal = store.hasLlm
            lastSyncAtLocal = store.lastSyncAt
            hasWebImportSession = store.loadWebImportPage().isNotBlank()
            startTabLocal = store.startTab
            termStartLocal = store.termStartDate
            if (openSection.value != "term") {
                termStart = store.termStartDate
                termWeeksText = store.termWeeks.takeIf { it > 0 }?.toString() ?: ""
                termWeekText = store.termCurrentWeek.takeIf { it > 0 }?.toString() ?: ""
            }
            maintenanceLocal = store.maintenanceReminderEnabled
            val startFmt = com.menglimi.gdust.v2.data.MaintenanceWindow.format(store.maintenanceStartMin)
            val endFmt = com.menglimi.gdust.v2.data.MaintenanceWindow.format(store.maintenanceEndMin)
            maintWindowLocal = "${startFmt}–${endFmt}"
            if (openSection.value != "maintenance") {
                maintStartText = startFmt
                maintEndText = endFmt
            }
        } else {
            showActivityLog = false
            showAutoSyncConsent = false
        }
    }
    var maintenanceStatus by remember(repo) { mutableStateOf<AutomaticMaintenanceStatus?>(null) }
    var maintenanceCheckRunning by remember { mutableStateOf(false) }
    var maintenanceCheckError by remember { mutableStateOf<String?>(null) }
    val maintenanceScope = rememberCoroutineScope()
    LaunchedEffect(repo, active, preview, autoSyncLocal, powerPresetLocal, openSection.value) {
        if (!active || preview) return@LaunchedEffect
        try {
            maintenanceStatus = repo.automaticMaintenanceStatus()
            maintenanceCheckError = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            maintenanceStatus = null
            maintenanceCheckError = "暂时无法读取后台任务状态，请重新检查。"
        }
    }
    var showWidgetPicker by rememberSaveable { mutableStateOf(false) }
    var showDesktopAppearance by rememberSaveable { mutableStateOf(false) }
    var showCardAppearance by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openSection.value) {
        if (openSection.value == "material" && !preview) {
            openSection.value = null
            showCardAppearance = true
        }
    }

    // 导入与恢复后的状态重载统一由宿主处理，不能在本页直接写 Store。
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onImportBackup)
    }

    fun toggle(section: String) {
        focusManager.clearFocus()
        openSection.value = if (openSection.value == section) null else section
    }

    val accountEntry = SettingsEntry(
        id = "profile", title = "个人信息", summary = "广东科技学院 · 本机数据与偏好",
        keywords = "账户 账号 学校 学号 姓名 登录 验证 隐私", icon = NexioIcons.ContactsCircle,
    )
    val entries = listOf(
            SettingsEntry(
                id = "theme", title = "应用主题", summary = appearance.themeMode.summary, icon = NexioIcons.Theme,
                detail = appearance.themeMode.label,
                keywords = "主题 深色 暗色 浅色 明亮 跟随系统 自动", onClick = { toggle("theme") },
                editor = {
                    SettingsChoice(
                        options = AppThemeMode.entries.map { it to it.label },
                        selected = appearance.themeMode,
                        onSelect = { persistAppThemeMode(context, it) },
                    )
                    Text(appearance.themeMode.summary, fontSize = 13.sp, color = secondary)
                },
            ),
            SettingsEntry(
                id = "monet", title = "动态取色（Monet）", summary = "优先提取自定义壁纸主色，无壁纸时跟随系统 Material You",
                icon = NexioIcons.Background, checked = appearance.monetEnabled,
                keywords = "Monet Material You 动态颜色 壁纸颜色 壁纸主色 系统主色",
                onCheckedChange = { enabled -> persistAppMonetEnabled(context, enabled) },
            ),
            SettingsEntry(
                id = "startTab", title = "启动页", summary = "下次打开时默认显示", icon = NexioIcons.Home,
                detail = when (startTabLocal) { 0 -> "今日"; 2 -> "电费"; 3 -> "待办"; else -> "课表" },
                onClick = { toggle("startTab") },
                editor = {
                    SettingsChoice(
                        // 持久化索引与原有四个业务页保持一致。
                        options = listOf(0 to "今日", 1 to "课表", 2 to "电费", 3 to "待办"),
                        selected = startTabLocal,
                        onSelect = { startTabLocal = it; store.startTab = it },
                    )
                },
            ),
            SettingsEntry(
                id = "desktop", title = "桌面名称与图标", summary = "自定义桌面入口的名称和图片", icon = NexioIcons.Favorites,
                keywords = "桌面 图标 名称 自定义 快捷方式", onClick = { showDesktopAppearance = true },
            ),
            SettingsEntry(
                id = "widgets", title = "桌面小部件", summary = "课表 / 电量 / 待办，分类挑选多种尺寸",
                icon = NexioIcons.GridView,
                keywords = "小组件 widget 添加 电量 待办 课表",
                onClick = { showWidgetPicker = true },
            ),
            SettingsEntry(
                id = "material", title = "卡片外观与玻璃材质", summary = appearance.cardAppearance.style.summary,
                icon = NexioIcons.Layers, detail = appearance.cardAppearance.style.label,
                keywords = "卡片 外观 风格 材质 玻璃 柔光 液态 磨砂 彩玻 极光 暖纸 纯色 折射 边光 模糊 通透度 SoftGlass 性能",
                onClick = { focusManager.clearFocus(); showCardAppearance = true },
            ),
            SettingsEntry(
                id = "wallpaper", title = "自定义壁纸", summary = "设置首页与课表背景，调节模糊和遮罩",
                icon = NexioIcons.Image, keywords = "壁纸 背景 模糊 磨砂 透明度 压暗 柔雾 遮罩",
                onClick = { toggle("wallpaper") },
                editor = { WallpaperAppearanceEditor(state = wallpaperState) },
            ),

            SettingsEntry(
                id = "term", title = "学期设置", summary = if (isIndependentSchedule) "独立课表沿用导入的学期，请切回学校课表再修改"
                    else "开学日期、总周数与当前周", icon = NexioIcons.Months, enabled = !isIndependentSchedule,
                keywords = "校历 开学日期 总周数 当前周", detail = termStartLocal.ifBlank { "跟随校历" },
                onClick = { toggle("term") },
                editor = {
                    TermDateField(
                        value = termStart,
                        onValueChange = { termStart = it; termSaved = false; termError = null },
                        fallback = cachedCalendar?.startDate.orEmpty(),
                        allowFollowCalendar = true,
                    )
                    SettingsField(termWeeksText, { termWeeksText = it; termSaved = false; termError = null }, "学期总周数", KeyboardType.Number)
                    SettingsField(termWeekText, { termWeekText = it; termSaved = false; termError = null }, "当前第几周", KeyboardType.Number)
                    NexioActionButton(
                        if (termSaved) "已保存，重新同步生效" else "保存学期设置",
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val total = if (termWeeksText.isBlank()) 0 else termWeeksText.toIntOrNull()
                        val current = if (termWeekText.isBlank()) 0 else termWeekText.toIntOrNull()
                        termError = when {
                            !DateWheelSelection.validTermStart(termStart) -> "请选择第一周的周一日期"
                            total == null || (termWeeksText.isNotBlank() && total !in 1..60) -> "学期总周数须为 1–60，留空跟随校历"
                            current == null || (termWeekText.isNotBlank() && current !in 1..60) -> "当前周须为 1–60，留空自动计算"
                            total > 0 && current > total -> "当前周不能超过学期总周数"
                            else -> null
                        }
                        if (termError == null) {
                            store.termStartDate = termStart.trim()
                            termStartLocal = store.termStartDate
                            store.termWeeks = total ?: 0
                            store.termCurrentWeek = current ?: 0
                            termSaved = true
                        }
                    }
                    termError?.let { Text(it, fontSize = 13.sp, color = ds.danger) }
                    Text("日期与周数可跟随校历；课程仍需从教务导入，未同步周次不代表无课。", fontSize = 13.sp, color = secondary)
                },
            ),
            SettingsEntry(
                id = "weekend", title = "智能显示周末", summary = "隐藏没有课程的周六、周日", icon = NexioIcons.Weeks,
                checked = smartWeekendLocal,
                onCheckedChange = { smartWeekendLocal = it; store.smartHideWeekend = it },
            ),

            SettingsEntry(
                id = "permissions", title = "权限设置", summary = "查看授权状态并打开对应系统设置", icon = NexioIcons.Unlock,
                keywords = "权限 通知 闹钟勿扰 电池 后台 自启动",
                onClick = onPermissions,
            ),
            SettingsEntry(
                id = "backgroundGuide", title = "后台运行引导", summary = "逐步了解通知、电池与自启动设置", icon = NexioIcons.Tune,
                keywords = "权限 后台无限制 自启动 通知 电池 优化 引导 保活",
                enabled = !preview, onClick = onBackgroundGuide,
            ),
            SettingsEntry(
                id = "reminder", title = "课程提醒", summary = "课前、次日与课中提醒", icon = NexioIcons.Alarm,
                detail = if (reminderEnabledLocal) "已开启" else "未开启", onClick = onReminder,
            ),
            SettingsEntry(
                id = "todoReminder", title = "待办提醒", summary = "作业、考试与自定义事项的到期提醒", icon = NexioIcons.Tasks,
                detail = if (todoReminderEnabledLocal) "已开启" else "未开启", onClick = onTodoReminder,
            ),

            SettingsEntry(
                id = "calendarSync", title = "一键同步到系统日历",
                summary = "替换专用本地日历中的当前课表与未完成有日期待办；空内容会清空旧条目",
                keywords = "系统日历 课程 待办 手动同步 专用 本地 覆盖", icon = NexioIcons.Tasks,
                enabled = !preview, onClick = onSyncCalendar,
            ),
            SettingsEntry(
                id = "sync", title = "账号直连同步", summary = "使用当前登录账号读取教务课表", icon = NexioIcons.Refresh,
                detail = when {
                    syncing -> "同步中"
                    syncError != null -> "失败"
                    lastSyncAtLocal > 0 -> "已同步"
                    else -> "未同步"
                },
                enabled = !preview && !syncing, onClick = onSync,
            ),
            SettingsEntry(
                id = "webImport", title = "网页登录导入", summary = "在教务网页导入学期课程", icon = NexioIcons.Import,
                keywords = "兼容备用 教务学期导入", detail = if (hasWebImportSession) "已保存会话" else null,
                enabled = !preview, onClick = onWebImport,
            ),
            SettingsEntry(
                id = "autoSync", title = "学校会话维护与课表同步", summary = "默认关闭，可选开启；以 4 小时为目标尝试维护并同步", icon = NexioIcons.Update,
                detail = maintenanceStatus?.let(::maintenanceStatusLabel),
                keywords = "自动同步 保活 学校 教务 会话 4小时 可选 同意",
                checked = autoSyncLocal, enabled = !preview,
                onCheckedChange = { enabled ->
                    if (active && !preview) {
                        if (enabled) showAutoSyncConsent = true
                        else {
                            showAutoSyncConsent = false
                            store.autoSyncEnabled = false
                            autoSyncLocal = store.autoSyncEnabled
                        }
                    }
                },
            ),
            SettingsEntry(
                id = "maintenanceStatus", title = "后台维护状态",
                summary = "查看资格、任务镜像与系统调度限制",
                icon = NexioIcons.Info,
                detail = maintenanceStatus?.let(::maintenanceStatusLabel) ?: if (preview) "离线预览" else "检查中",
                keywords = "自动同步 后台任务 WorkManager 调度 认证 网络 状态",
                enabled = !preview,
                onClick = { toggle("maintenanceStatus") },
                editor = {
                    AutomaticMaintenanceEditor(
                        status = maintenanceStatus,
                        loading = maintenanceCheckRunning,
                        error = maintenanceCheckError,
                        onRecheck = {
                            if (!maintenanceCheckRunning) {
                                maintenanceCheckRunning = true
                                maintenanceCheckError = null
                                maintenanceScope.launch {
                                    try {
                                        maintenanceStatus = repo.recheckAutomaticMaintenance()
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        maintenanceCheckError = "重新检查失败，请稍后再试。"
                                    } finally {
                                        maintenanceCheckRunning = false
                                    }
                                }
                            }
                        },
                    )
                },
            ),
            SettingsEntry(
                id = "maintenanceReminder", title = "教务维护提醒", summary = "同步失败时参考设定时段",
                icon = NexioIcons.Alarm,
                checked = maintenanceLocal,
                onCheckedChange = { maintenanceLocal = it; store.maintenanceReminderEnabled = it },
            ),
            SettingsEntry(
                id = "maintenance", title = "维护时段", icon = NexioIcons.Timer,
                summary = if (maintenanceLocal) "可跨午夜" else "提醒已关闭，仍可编辑时段",
                detail = maintWindowLocal,
                onClick = { toggle("maintenance") },
                editor = {
                    SettingsField(maintStartText, { maintStartText = it; maintSaved = false; maintError = null }, "开始时间（HH:mm）")
                    SettingsField(maintEndText, { maintEndText = it; maintSaved = false; maintError = null }, "结束时间（HH:mm）")
                    NexioActionButton(if (maintSaved) "已保存" else "保存时段", modifier = Modifier.fillMaxWidth()) {
                        val start = com.menglimi.gdust.v2.data.MaintenanceWindow.parse(maintStartText)
                        val end = com.menglimi.gdust.v2.data.MaintenanceWindow.parse(maintEndText)
                        maintError = when {
                            start == null || end == null -> "请输入有效时间，如 23:00 或 06:30"
                            start == end -> "开始时间与结束时间不能相同"
                            else -> null
                        }
                        if (maintError == null && start != null && end != null) {
                            store.maintenanceStartMin = start
                            store.maintenanceEndMin = end
                            maintStartText = com.menglimi.gdust.v2.data.MaintenanceWindow.format(start)
                            maintEndText = com.menglimi.gdust.v2.data.MaintenanceWindow.format(end)
                            maintWindowLocal = "${maintStartText}–${maintEndText}"
                            maintSaved = true
                        }
                    }
                    maintError?.let { Text(it, fontSize = 13.sp, color = ds.danger) }
                    Text("仅用于解释课表、成绩同步失败，不代表教务实际停服；学习通与电量查询不受影响。", fontSize = 13.sp, color = secondary)
                },
            ),

            SettingsEntry(
                id = "interval", title = "电量查询预设", summary = "按宿舍余量调整查询节奏", icon = NexioIcons.Timer,
                detail = powerPresetLocal.title, onClick = { toggle("interval") },
                editor = {
                    val presets = com.menglimi.gdust.v2.data.PowerQueryPreset.entries
                    SettingsChoice(
                        options = presets.map { it to it.title }, selected = powerPresetLocal,
                        onSelect = { powerPresetLocal = it; store.powerQueryPreset = it },
                    )
                    if (powerPresetLocal == com.menglimi.gdust.v2.data.PowerQueryPreset.CUSTOM) {
                        SettingsChoice(
                            options = listOf(15, 30, 60, 120).map { it to "${it}分" }, selected = sampleIntervalLocal,
                            onSelect = { sampleIntervalLocal = it; store.sampleIntervalMinutes = it },
                        )
                    }
                    Text(when (powerPresetLocal) {
                        com.menglimi.gdust.v2.data.PowerQueryPreset.MANUAL -> "仅点按查询时更新，停止后台电量任务。"
                        com.menglimi.gdust.v2.data.PowerQueryPreset.BALANCED -> "通常每 2 小时查询；余量偏低或预计不足两天时每小时查询。"
                        com.menglimi.gdust.v2.data.PowerQueryPreset.LOW_POWER -> "通常每小时查询；余量偏低或预计不足两天时每 30 分钟查询。"
                        com.menglimi.gdust.v2.data.PowerQueryPreset.CUSTOM -> "按自定间隔采样。后台仅在日间时段查询，系统省电策略可能延后执行。"
                    }, fontSize = 13.sp, color = secondary)
                },
            ),
            SettingsEntry(
                id = "warn", title = "低电量预警", summary = "剩余电量阈值与掉电速率", icon = NexioIcons.BankCards,
                detail = "${formatWarnNumber(warnThresholdLocal)} 度", onClick = { toggle("warn") },
                editor = {
                    SettingsField(thresholdText, { thresholdText = it; thresholdSaved = false; thresholdError = null }, "低电量阈值（度）", KeyboardType.Decimal)
                    SettingsField(dropText, { dropText = it; thresholdSaved = false; thresholdError = null }, "掉电速率（度/小时）", KeyboardType.Decimal)
                    NexioActionButton(if (thresholdSaved) "已保存" else "保存阈值", modifier = Modifier.fillMaxWidth()) {
                        val parsed = thresholdText.trim().toFloatOrNull()
                        val parsedDrop = dropText.trim().toFloatOrNull()
                        thresholdError = when {
                            parsed == null || !parsed.isFinite() || parsed <= 0f || parsed > 9999f ->
                                "低电量阈值请输入大于 0 且不超过 9999 的数字"
                            parsedDrop == null || !parsedDrop.isFinite() || parsedDrop <= 0f || parsedDrop > 9999f ->
                                "掉电速率请输入大于 0 且不超过 9999 的数字"
                            else -> null
                        }
                        if (thresholdError == null && parsed != null && parsedDrop != null) {
                            store.warnThreshold = parsed
                            store.warnDropRate = parsedDrop
                            warnThresholdLocal = parsed
                            thresholdText = formatWarnNumber(parsed)
                            dropText = formatWarnNumber(parsedDrop)
                            thresholdSaved = true
                        }
                    }
                    thresholdError?.let { Text(it, fontSize = 13.sp, color = ds.danger) }
                    Text("按电量查询预设执行，同类预警间隔 12 小时；手动模式只在查询时检查。", fontSize = 13.sp, color = secondary)
                },
            ),

            SettingsEntry(
                id = "cachedCourses", title = "本地缓存课程", icon = NexioIcons.ListView,
                detail = "$cachedBlockCount 张卡",
            ),
            SettingsEntry(
                id = "calendar", title = "校历", icon = NexioIcons.Years,
                detail = cachedCalendar?.let { "第 ${it.week}/${it.allWeek} 周" } ?: "未同步",
            ),
            SettingsEntry(
                id = "importFile", title = "导入文件",
                summary = "支持课表与备份 JSON、ICS 日历；ICS 转为待办，起止时间写入正文",
                keywords = "文件打开 导入 JSON ICS 日历 课表 待办 备份", icon = NexioIcons.Import,
                enabled = !preview, onClick = onImportFile,
            ),
            SettingsEntry(
                id = "export", title = "导出备份", summary = "课表、待办、偏好与水电绑定", icon = NexioIcons.Backup,
                keywords = "JSON 不含登录凭证 密码",
                onClick = { onExportBackup.launch("gdust-backup-${java.time.LocalDate.now()}.json") },
            ),
            SettingsEntry(
                id = "import", title = "导入备份", summary = "从 JSON 恢复，将覆盖现有数据与偏好", icon = NexioIcons.ConvertFile,
                onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) },
            ),
            SettingsEntry(
                id = SettingsNavigation.ACTIVITY_LOG_ENTRY, title = "活动日志",
                summary = "可选本机诊断：查看、导出与清空最近记录", icon = NexioIcons.Notes,
                keywords = "日志 诊断 崩溃 堆栈 保活 同步 任务 通知 导出 txt 隐私",
                enabled = !preview,
                onClick = {
                    focusManager.clearFocus()
                    showActivityLog = true
                },
            ),

            SettingsEntry(
                id = "grades", title = "学期成绩", summary = "按学期查询成绩、学分与绩点", icon = NexioIcons.Report,
                keywords = "教务 成绩 绩点 GPA", onClick = onGrades,
            ),
            SettingsEntry(
                id = "schoolNotices", title = "学校通知", summary = "门户通知、教务处公告与官网新闻", icon = NexioIcons.Messages,
                keywords = "通知 公告 教务 新闻 考试", onClick = onSchoolNotices,
            ),
            SettingsEntry(
                id = "chx", title = "课程与作业", summary = "查看学习通课程、任务点与同步作业", icon = NexioIcons.Link,
                keywords = "学习通 超星 课程 任务 作业 通知 登录 联动", onClick = onChxEntry,
            ),
            SettingsEntry(
                id = "fiveEducation", title = "五育综合数据平台", summary = "打开校内网页查看活动与学期记录", icon = NexioIcons.Community,
                detail = "网页", keywords = "活动 五育 综合评价", onClick = onFiveEducation,
            ),

            SettingsEntry(
                id = "llm", title = "AI 服务", summary = "模型连接、预设与测试", keywords = "AI 模型 地址 密钥 公告 总结", icon = AiSparkleIcon,
                detail = if (preview) "离线预览" else if (hasLlmLocal) "已配置" else "未配置",
                enabled = !preview, onClick = onOpenAiService,
            ),
            SettingsEntry(
                id = "summary", title = "生成公告总结", summary = "查看公告并按需生成或读取本机摘要",
                keywords = "AI 缓存 总结", icon = NexioIcons.Notes, enabled = !preview, onClick = onSchoolNotices,
            ),
            SettingsEntry(
                id = "mcp", title = "AI 与 MCP", summary = "本机只读服务 · 可选个人课表云", icon = NexioIcons.MindMap,
                keywords = "AI MCP 本地服务 云端 同步课表", enabled = !preview, onClick = onOpenMcp,
            ),

            SettingsEntry(
                id = "about", title = "关于与更新", summary = "版本、项目主页与数据来源",
                keywords = "GitHub 源码 开源 反馈 许可证",
                icon = NexioIcons.Info,
                onClick = {
                    query = ""
                    category.value = null
                    openSection.value = null
                    focusManager.clearFocus()
                    onAbout()
                },
            ),
    )
    val allEntries = (listOf(accountEntry.copy(onClick = onProfile)) + entries + listOf(
        SettingsEntry("chxNotifications", "学习通通知待办", NexioIcons.Messages, summary = "授权本机通知读取", onClick = onChxNotifications),
        SettingsEntry("schedules", "课表切换", NexioIcons.Folder, summary = "学校课表与独立云端课表", enabled = !preview, onClick = onSchedules),
        SettingsEntry("shareSchedule", "分享当前课表", NexioIcons.Share, summary = if (isIndependentSchedule) "导出当前独立课表供其他设备导入" else "请先切换到独立课表", enabled = !preview && isIndependentSchedule, onClick = onShareSchedule),
    )).map { entry ->
        if (preview && entry.id !in setOf("permissions", "about")) {
            entry.copy(enabled = false, onClick = {}, onCheckedChange = {}, editor = null)
        } else entry
    }
    val groups = SettingsNavigation.categories.map { c ->
        SettingsSection(c.title, allEntries.filter { it.id in c.entries })
    }
    val search = query.trim()
    val isDirectory = subPage == null && search.isBlank()
    val sourceGroups = if (subPage == null) groups else groups.filter { it.title == subPage }
    val showSearchBar = subPage == null || query.isNotEmpty() || sourceGroups.sumOf { it.entries.size } > 5
    val visibleGroups = sourceGroups.mapNotNull { group ->
        group.copy(entries = group.entries.filter { it.matches(search, group.title) })
            .takeIf { it.entries.isNotEmpty() }
    }
    val showServiceStatus = SettingsNavigation.showServiceStatus(subPage, search)
    val showLogout = !preview && subPage == null && loggedIn &&
        (search.isBlank() || "退出登录 清除本机数据 账户".contains(search, ignoreCase = true))
    val backAction = {
        when (SettingsNavigation.back(subPage, query)) {
            SettingsBack.CLEAR_SEARCH -> { query = ""; focusManager.clearFocus() }
            SettingsBack.DIRECTORY -> { subPage = null; openSection.value = null }
            SettingsBack.EXIT -> onBack()
        }
    }
    if (active && showActivityLog) {
        ActivityLogScreen(onBack = { showActivityLog = false }, offlinePreview = preview)
        return
    }
    val mainContentHolder = rememberSaveableStateHolder()

    Box(Modifier.fillMaxSize()) {
        when {
            active && showCardAppearance -> {
                CardAppearanceScreen(
                    config = appearance.cardAppearance,
                    wallpaperState = wallpaperState,
                    monetEnabled = appearance.monetEnabled,
                    onUpdate = { persistCardAppearanceConfig(context, it) },
                    onReset = { resetCardAppearanceConfig(context) },
                    onBack = { showCardAppearance = false },
                    onOpenWallpaper = {
                        showCardAppearance = false
                        query = ""
                        subPage = "外观与数据"
                        openSection.value = "wallpaper"
                    },
                )
            }
            active && showWidgetPicker -> {
                BackHandler(enabled = active) { showWidgetPicker = false }
                WidgetPreviewScreen(onBack = { showWidgetPicker = false })
            }
            active && showDesktopAppearance -> {
                DesktopAppearanceScreen(onBack = { showDesktopAppearance = false })
            }
            else -> {
                BackHandler(enabled = active) { backAction() }
                mainContentHolder.SaveableStateProvider("settings-main") {
                    // 分类变化时一起重建正文滚动、顶栏折叠及材质状态；普通重组保留状态。
                    key(subPage) {
                        val scrollState = rememberScrollState()
                        NexioPageScaffold(
                            title = subPage ?: "设置",
                            onBack = backAction,
                            modifier = Modifier.settingsEdgeBack { backAction() },
                            isolateTopBarContent = true,
                        ) { scaffoldPadding, _, _ ->
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .imePadding()
                                    .overScrollVertical()
                                    .scrollEndHaptic()
                                    .verticalScroll(scrollState)
                                    .padding(horizontal = nexioPagePadding())
                                    .padding(top = scaffoldPadding.calculateTopPadding(), bottom = scaffoldPadding.calculateBottomPadding()),
                            ) {
                                if (showSearchBar) {
                                    SettingsSearchField(query = query, onQueryChange = { query = it })
                                }
                                if (showServiceStatus) {
                                    ServiceStatusCard(
                                        repo,
                                        onReconnect = { service -> onReconnectService?.invoke(service) },
                                        actionsEnabled = !preview,
                                        offlinePreview = preview,
                                    )
                                }
                                if (isDirectory) {
                                    SettingsGroup {
                                        groups.forEachIndexed { index, group ->
                                            if (index > 0) SettingDivider()
                                            val destination = group.title
                                            val direct = SettingsNavigation.opensCategoryDirectly(destination)
                                            val click = {
                                                focusManager.clearFocus()
                                                query = ""
                                                openSection.value = null
                                                if (direct) {
                                                    category.value = null
                                                    onAbout()
                                                } else {
                                                    subPage = destination
                                                }
                                            }
                                            key(destination) {
                                                SettingsEntryPreference(SettingsEntry(
                                                    id = "category-$destination", title = destination,
                                                    summary = SettingsNavigation.categories.single { it.title == destination }.summary,
                                                    icon = group.entries.first().icon,
                                                    onClick = click,
                                                ))
                                            }
                                        }
                                    }
                                } else {
                                    visibleGroups.forEach { group ->
                                        if (subPage == "外观与数据" && search.isBlank()) {
                                            val sections = listOf(
                                                "主题与外观" to setOf("theme", "monet", "material", "wallpaper"),
                                                "桌面与入口" to setOf("startTab", "desktop", "widgets"),
                                                "备份与日志" to setOf("export", "import", "importFile", SettingsNavigation.ACTIVITY_LOG_ENTRY),
                                            )
                                            sections.forEach { (sectionTitle, ids) ->
                                                val sectionEntries = group.entries.filter { it.id in ids }
                                                if (sectionEntries.isNotEmpty()) {
                                                    key("外观-$sectionTitle") {
                                                        SectionHeader(sectionTitle)
                                                        SettingsGroup {
                                                            sectionEntries.forEachIndexed { index, entry ->
                                                                if (index > 0) SettingDivider()
                                                                key(entry.id) { SettingsGroupEntryWithEditor(entry, openSection, syncError) }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            key(group.title) {
                                                if (subPage == null) SectionHeader(group.title)
                                                SettingsGroup {
                                                    group.entries.forEachIndexed { index, entry ->
                                                        if (index > 0) SettingDivider()
                                                        key(entry.id) { SettingsGroupEntryWithEditor(entry, openSection, syncError) }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (showLogout) {
                                    SettingsGroup {
                                        SettingsEntryPreference(SettingsEntry(
                                            id = "logout", title = "退出登录", summary = "同时清除本机数据", icon = NexioIcons.Lock,
                                            danger = true, onClick = onLogout,
                                        ))
                                    }
                                }
                                if (!showServiceStatus && visibleGroups.isEmpty() && !showLogout && !isDirectory) {
                                    NexioStateCard(
                                        title = "没有找到相关设置",
                                        message = "未匹配到与「$search」相关的设置项，可以换个关键词或清除搜索。",
                                        actionText = if (query.isNotEmpty()) "清除搜索" else null,
                                        onAction = if (query.isNotEmpty()) { { query = ""; focusManager.clearFocus() } } else null,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (active && !showActivityLog && !preview && showAutoSyncConsent) {
        NexioConfirmDialog(
            show = true,
            title = "开启学校会话维护与课表同步？",
            message = SCHOOL_MAINTENANCE_CONSENT_MESSAGE,
            confirmText = "同意并开启",
            onConfirm = {
                showAutoSyncConsent = false
                if (active && !preview) {
                    store.autoSyncEnabled = true
                    autoSyncLocal = store.autoSyncEnabled
                }
            },
            onDismiss = { showAutoSyncConsent = false },
        )
    }
}

private fun formatWarnNumber(value: Float): String =
    if (value % 1f == 0f) value.toInt().toString() else "%.1f".format(Locale.US, value)

@Composable
private fun SettingsGroupEntryWithEditor(
    entry: SettingsEntry,
    openSection: MutableState<String?>,
    syncError: String?,
) {
    val isExpandable = entry.editor != null
    SettingsEntryPreference(
        entry = entry,
        expanded = if (isExpandable) openSection.value == entry.id else null,
    )
    CardExpand(visible = isExpandable && openSection.value == entry.id) {
        SettingEditor { entry.editor?.invoke() }
    }
    CardExpand(visible = entry.id == "sync" && syncError != null) {
        SettingEditor { Text(syncError.orEmpty(), fontSize = 13.sp, color = LocalDs.current.danger) }
    }
}

private fun maintenanceStatusLabel(status: AutomaticMaintenanceStatus): String = when (status.blockReason) {
    AutomaticSyncBlockReason.DISABLED -> "课表同步已关闭"
    AutomaticSyncBlockReason.LOGOUT_PENDING -> "退出登录待完成"
    AutomaticSyncBlockReason.AUTHENTICATION_REQUIRED -> "需要重新登录"
    AutomaticSyncBlockReason.SCHOOL_ACCOUNT_MISSING -> "缺少学校账号"
    AutomaticSyncBlockReason.SCHOOL_SESSION_MISSING -> "缺少学校会话"
    null -> when (if (status.powerBinding && status.powerPreset != PowerQueryPreset.MANUAL)
        status.powerWorkState else status.scheduleWorkState) {
        AutomaticMaintenanceWorkState.RUNNING -> "正在执行"
        AutomaticMaintenanceWorkState.ENQUEUED -> "等待系统调度"
        AutomaticMaintenanceWorkState.BLOCKED -> "等待前序任务"
        AutomaticMaintenanceWorkState.UNKNOWN -> "任务待核实"
        else -> "待检查补排"
    }
}

private fun maintenanceWorkLabel(state: AutomaticMaintenanceWorkState?): String = when (state) {
    AutomaticMaintenanceWorkState.ENQUEUED -> "已入队，等待系统调度"
    AutomaticMaintenanceWorkState.RUNNING -> "正在执行"
    AutomaticMaintenanceWorkState.BLOCKED -> "等待前序任务完成"
    AutomaticMaintenanceWorkState.SUCCEEDED -> "已完成"
    AutomaticMaintenanceWorkState.FAILED -> "执行失败"
    AutomaticMaintenanceWorkState.CANCELLED -> "已取消"
    AutomaticMaintenanceWorkState.UNKNOWN -> "未找到匹配记录或暂时无法核实"
    null -> "没有任务镜像"
}

@Composable
private fun AutomaticMaintenanceEditor(
    status: AutomaticMaintenanceStatus?,
    loading: Boolean,
    error: String?,
    onRecheck: () -> Unit,
) {
    val ds = LocalDs.current
    val formatter = remember { java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm") }
    fun time(value: Long?): String = value?.let {
        java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).format(formatter)
    } ?: "暂无"
    if (status != null) {
        Text("课表同步：${maintenanceStatusLabel(status)}", fontSize = 14.sp, color = ds.text)
        Text("下次同步目标：${time(status.nextSyncAt)}", fontSize = 13.sp, color = ds.sub)
        Text("上次成功：${time(status.lastSuccessfulSyncAt)} · 上次自动尝试：${time(status.lastAttemptAt)}",
            fontSize = 13.sp, color = ds.sub)
        Text("电量采样：${if (!status.powerBinding) "未绑定宿舍" else status.powerPreset.title}",
            fontSize = 14.sp, color = ds.text)
        Text("电量任务：${maintenanceWorkLabel(status.powerWorkState)}", fontSize = 13.sp, color = ds.sub)
        Text("独立课表任务：${maintenanceWorkLabel(status.scheduleWorkState)}", fontSize = 13.sp, color = ds.sub)
        Text("计划唤醒镜像：${time(status.scheduledWakeAt)}", fontSize = 13.sp, color = ds.sub)
        Text("电量任务活跃时可合并课表同步；镜像时间是本机计划，不代表系统已执行。",
            fontSize = 13.sp, color = ds.sub)
    } else if (error == null) {
        Text("正在读取本机任务状态…", fontSize = 13.sp, color = ds.sub)
    }
    error?.let { Text(it, fontSize = 13.sp, color = ds.danger) }
    NexioActionButton(
        text = if (loading) "正在检查…" else "重新检查并补排",
        enabled = !loading,
        modifier = Modifier.fillMaxWidth(),
        onClick = onRecheck,
    )
    Text("仅检查本机任务，并在满足条件且任务缺失时补排。认证失效请先重新登录；网络、省电和后台限制可能延后执行，无法保证常驻或准点。",
        fontSize = 13.sp, color = ds.sub)
}

@Composable
private fun WallpaperAppearanceEditor(state: WallpaperState?) {
    val ds = LocalDs.current
    if (state == null) {
        Text("壁纸设置暂不可用，请重新进入设置页。", fontSize = 13.sp, color = ds.sub)
        return
    }
    // 拖拽过程中维持连续本地草稿，避免量化回写触发 SliderMotion.syncValue 打断手势；抬手时落盘。
    var blurDraft by remember { mutableFloatStateOf(state.blur) }
    var dimDraft by remember { mutableFloatStateOf(state.dim) }
    var draggingBlur by remember { mutableStateOf(false) }
    var draggingDim by remember { mutableStateOf(false) }
    val latestWallpaperState = rememberUpdatedState(state)
    DisposableEffect(Unit) {
        onDispose {
            val current = latestWallpaperState.value
            val blurDirty = draggingBlur
            val dimDirty = draggingDim
            if (blurDirty) {
                current.setBlur(blurDraft.roundToInt().toFloat().coerceIn(0f, 40f))
            }
            if (dimDirty) {
                current.setDim(((dimDraft * 100f).roundToInt() / 100f).coerceIn(0f, 0.85f))
            }
        }
    }
    LaunchedEffect(state.blur) {
        if (!draggingBlur) blurDraft = state.blur
    }
    LaunchedEffect(state.dim) {
        if (!draggingDim) dimDraft = state.dim
    }
    val blurTitle = "背景模糊"
    val dimTitle = if (ds.isDark) "背景压暗" else "背景柔雾"
    val blurKeyPoints = remember { listOf(0f, 8f, 16f, 24f, 32f, 40f) }
    val dimKeyPoints = remember { listOf(0f, 0.2f, 0.4f, 0.6f, 0.8f) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        state.bitmap?.let { image ->
            Box(
                Modifier.fillMaxWidth()
                    .heightIn(min = 112.dp, max = 128.dp)
                    .clip(com.haooz.softglass.shape.ContinuousRoundedRectangle(AppUiTokens.ItemCorner)),
            ) {
                Box(Modifier.matchParentSize().background(ds.bg)) {
                    ComposeImage(
                        bitmap = image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().blur(
                            blurDraft.dp.coerceIn(0.dp, 40.dp),
                            edgeTreatment = BlurredEdgeTreatment.Rectangle,
                        ),
                    )
                    Box(Modifier.fillMaxSize().background(wallpaperScrimColor(ds.isDark, dimDraft)))
                }
                Box(
                    Modifier.align(Alignment.BottomStart).padding(10.dp)
                        .background(
                            ds.card.copy(alpha = 0.72f),
                            com.haooz.softglass.shape.ContinuousRoundedRectangle(8.dp),
                        ).padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        "模糊 ${blurDraft.roundToInt()}dp · 遮罩 ${(dimDraft * 100).roundToInt()}%",
                        fontSize = 12.sp,
                        color = ds.text,
                    )
                }
            }
        }
        Text(
            if (state.bitmap != null) "已设置自定义壁纸" else "尚未设置壁纸",
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = ds.text,
        )
        SettingsActions { actionModifier ->
            SettingActionText(
                text = if (state.bitmap != null) "更换" else "选择图片",
                modifier = actionModifier,
                onClick = state.choose,
            )
            if (state.bitmap != null) {
                SettingActionText(
                    text = "清除",
                    modifier = actionModifier,
                    onClick = state.clear,
                    colors = ButtonDefaults.textButtonColors(textColor = ds.danger),
                )
            }
        }
        state.error?.let { Text(it, fontSize = 13.sp, color = ds.danger) }
        if (state.bitmap != null) {
            Text("$blurTitle · ${blurDraft.roundToInt()} dp", fontSize = 14.sp, color = ds.text)
            Slider(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { contentDescription = blurTitle },
                value = blurDraft,
                onValueChange = {
                    draggingBlur = true
                    blurDraft = it.coerceIn(0f, 40f)
                },
                onValueChangeFinished = {
                    draggingBlur = false
                    val committed = blurDraft.roundToInt().toFloat().coerceIn(0f, 40f)
                    blurDraft = committed
                    state.setBlur(committed)
                },
                valueRange = 0f..40f,
                showKeyPoints = true,
                keyPoints = blurKeyPoints,
                hapticEffect = SliderHapticEffect.Step,
            )
            Text("$dimTitle · ${(dimDraft * 100).roundToInt()}%", fontSize = 14.sp, color = ds.text)
            Slider(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { contentDescription = dimTitle },
                value = dimDraft,
                onValueChange = {
                    draggingDim = true
                    dimDraft = it.coerceIn(0f, 0.85f)
                },
                onValueChangeFinished = {
                    draggingDim = false
                    val committed = ((dimDraft * 100f).roundToInt() / 100f).coerceIn(0f, 0.85f)
                    dimDraft = committed
                    state.setDim(committed)
                },
                valueRange = 0f..0.85f,
                showKeyPoints = true,
                keyPoints = dimKeyPoints,
                hapticEffect = SliderHapticEffect.Step,
            )
            Text("壁纸保存在本机应用私有目录，不会上传，也不会写入备份文件。", fontSize = 13.sp, color = ds.sub)
        } else {
            Text("选择一张图片后可设置模糊与遮罩强度；深色主题压暗背景，浅色主题柔雾提亮，无壁纸时使用主题纯色背景。", fontSize = 13.sp, color = ds.sub)
        }
    }
}

private data class SettingsSection(val title: String, val entries: List<SettingsEntry>)

private data class SettingsEntry(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val summary: String? = null,
    val detail: String? = null,
    val keywords: String = "",
    val danger: Boolean = false,
    val enabled: Boolean = true,
    val checked: Boolean? = null,
    val onCheckedChange: ((Boolean) -> Unit)? = null,
    val onClick: (() -> Unit)? = null,
    val editor: (@Composable () -> Unit)? = null,
) {
    fun matches(query: String, group: String): Boolean = query.isBlank() ||
        listOf(title, summary.orEmpty(), keywords, group).any { it.contains(query, ignoreCase = true) }
}

@Composable
private fun SettingsEntryPreference(entry: SettingsEntry, expanded: Boolean? = null) {
    SettingsPreference(
        title = entry.title, subtitle = entry.summary, detail = entry.detail,
        icon = entry.icon, accent = settingsIconColor(entry.id), danger = entry.danger,
        enabled = entry.enabled, switch = entry.checked, onSwitch = entry.onCheckedChange,
        onClick = entry.onClick, expanded = expanded,
    )
}

private fun settingsIconColor(id: String): Color = when (id.removePrefix("category-")) {
    "学习通", "宿舍电量", "schoolNotices", "chxNotifications", "calendarSync", "webImport", "shareSchedule",
    "interval", "desktop", "monet", "export" -> SettingsAccents.Green
    "课表与同步", "grades", "term", "maintenanceReminder", "calendar", "reminder", "warn",
    "widgets", "import", "summary" -> SettingsAccents.Orange
    "提醒", "AI 与 MCP", "fiveEducation", "weekend", "maintenance", "todoReminder",
    "material", SettingsNavigation.ACTIVITY_LOG_ENTRY, "llm" -> SettingsAccents.Purple
    "关于", "about", "cachedCourses", "maintenanceStatus" -> SettingsAccents.Gray
    "permissions" -> SettingsAccents.Red
    else -> SettingsAccents.Blue
}

/** 在实底搜索卡中筛选本页的实际设置项。 */
@Composable
private fun SettingsSearchField(query: String, onQueryChange: (String) -> Unit) {
    val ds = LocalDs.current
    val focusManager = LocalFocusManager.current
    SettingsCard(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        insideMargin = PaddingValues(horizontal = AppUiTokens.CardPadding, vertical = 4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(NexioIcons.Search, contentDescription = null, modifier = Modifier.size(20.dp), tint = ds.sub)
            Spacer(Modifier.width(12.dp))
            BasicTextField(
                value = query, onValueChange = onQueryChange, modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                singleLine = true, textStyle = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, color = ds.text),
                cursorBrush = SolidColor(ds.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                decorationBox = { input ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text("搜索设置", fontSize = 16.sp, color = ds.sub)
                        input()
                    }
                },
            )
            if (query.isNotEmpty()) {
                FlatIconButton(onClick = { onQueryChange("") }, minWidth = 44.dp, minHeight = 44.dp) {
                    Icon(NexioIcons.Close, contentDescription = "清除搜索", modifier = Modifier.size(18.dp), tint = ds.sub)
                }
            }
        }
    }
}
