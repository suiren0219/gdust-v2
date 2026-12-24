package com.menglimi.gdust.v2.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.menglimi.gdust.v2.BuildConfig
import com.menglimi.gdust.v2.FileOpenState
import com.menglimi.gdust.v2.data.CalendarScheduleSync
import com.menglimi.gdust.v2.data.CalendarSyncResult
import com.menglimi.gdust.v2.data.FileImportPlan
import com.menglimi.gdust.v2.data.FileImportPreview
import com.menglimi.gdust.v2.data.IncomingFile
import com.menglimi.gdust.v2.data.AiChatLine
import com.menglimi.gdust.v2.data.encodeAiChat
import com.menglimi.gdust.v2.data.restoreAiChat
import com.menglimi.gdust.v2.data.inspectImportFile
import com.menglimi.gdust.v2.data.mergeCalendarTodos
import com.menglimi.gdust.v2.ui.screens.FileImportDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.menglimi.gdust.v2.data.CalendarInfo
import com.menglimi.gdust.v2.data.CourseBlock
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.data.AuthFailed
import com.menglimi.gdust.v2.data.SchoolService
import com.menglimi.gdust.v2.data.ServiceAuthStatus
import com.menglimi.gdust.v2.data.TeachingSyncFailure
import com.menglimi.gdust.v2.data.isNetworkDown
import com.menglimi.gdust.v2.data.syncFailureMessage
import com.menglimi.gdust.v2.ui.schedule.ScheduleScreen
import com.menglimi.gdust.v2.ui.screens.LoginScreen
import com.menglimi.gdust.v2.ui.screens.InfoDialog
import com.menglimi.gdust.v2.ui.screens.PowerHistoryScreen
import com.menglimi.gdust.v2.ui.screens.PowerScreen
import com.menglimi.gdust.v2.ui.screens.SettingsScreen
import com.menglimi.gdust.v2.ui.screens.McpSettingsScreen
import com.menglimi.gdust.v2.ui.screens.SettingsNavigation
import com.menglimi.gdust.v2.ui.screens.TermImportScreen
import com.menglimi.gdust.v2.ui.screens.TodayScreen
import com.menglimi.gdust.v2.ui.screens.TodoScreen
import com.menglimi.gdust.v2.ui.screens.WidgetPreviewScreen
import com.menglimi.gdust.v2.ui.screens.ProfileScreen
import com.menglimi.gdust.v2.ui.screens.AboutScreen
import com.menglimi.gdust.v2.ui.screens.PermissionSettingsScreen
import com.menglimi.gdust.v2.ui.screens.CampusService
import com.menglimi.gdust.v2.ui.screens.CampusServicesScreen
import com.menglimi.gdust.v2.ui.screens.NoticeScreen
import com.menglimi.gdust.v2.ui.screens.ReminderScreen
import com.menglimi.gdust.v2.ui.screens.BackgroundAccessScreen
import com.menglimi.gdust.v2.ui.screens.ChxNotificationScreen
import com.menglimi.gdust.v2.ui.screens.ChxEntryScreen
import com.menglimi.gdust.v2.ui.screens.ChxCoursesScreen
import com.menglimi.gdust.v2.ui.screens.ChxWebActivity
import com.menglimi.gdust.v2.ui.screens.GradesScreen
import com.menglimi.gdust.v2.ui.screens.AiChatScreen
import com.menglimi.gdust.v2.ui.screens.AiServiceSettingsScreen
import com.menglimi.gdust.v2.data.NoticeFeed
import com.menglimi.gdust.v2.data.readId
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.scaffold.Scaffold as NexioScaffold
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.menglimi.gdust.v2.ui.screens.NexioConfirmDialog
import com.menglimi.gdust.v2.ui.screens.NexioDialog
import com.menglimi.gdust.v2.data.AppActivityLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private class SyncOutcome(val data: Pair<CalendarInfo, List<CourseBlock>>?)

private data class AccountSecureSnapshot(
    val jobNumber: String = "",
    val realName: String = "",
    val hasPortalSession: Boolean = false,
    val hasPortalOrTicket: Boolean = false,
    val hasChx: Boolean = false,
)

/** 首次使用须知：说明本机直连与数据边界，确认一次即可。 */
private const val DISCLAIMER_TEXT =
    "本应用在你的设备上直连学校教务系统与学习通（超星）官方接口：登录、课表、作业、考试与电量查询" +
        "都由本机直接请求学校服务器与超星服务器，不经过作者或任何第三方服务器。\n\n" +
        "· 密码默认不保存；仅当你在兼容登录中主动选择“记住账号和密码”时，才会加密保存在本机，退出登录时保留、关闭选项后清除。作者不收集、不中转、看不到你的任何数据。\n" +
        "· 请仅使用本人账号，并遵守学校相关规定。\n" +
        "· 作业与考试只做查询和到期提醒，本应用不会自动提交任何作业或考试。\n" +
        "· 学校服务器的可用性不受本应用控制，维护安排以学校通知为准。\n\n" +
        "继续使用即表示你已知悉并同意以上内容。"

@Composable
fun AppRoot(
    repo: Repository,
    tab: androidx.compose.runtime.MutableIntState,
    showSettings: androidx.compose.runtime.MutableState<Boolean>,
    loggedIn: androidx.compose.runtime.MutableState<Boolean>,
    checked: androidx.compose.runtime.MutableState<Boolean>,
    schoolLogin: SchoolLoginHost,
    aiMessages: androidx.compose.runtime.MutableState<List<AiChatLine>>,
    fileOpenState: FileOpenState = FileOpenState(),
    onFileConsumed: () -> Unit = {},
    onOpenFile: (android.net.Uri) -> Unit = {},
    onExportSchedule: () -> Unit = {},
    scheduleExportReport: String? = null,
    onDismissScheduleExportReport: () -> Unit = {},
    wallpaperState: WallpaperState? = null,
) {
    if (BuildConfig.PREVIEW_TARGET) return
    val scope = rememberCoroutineScope()
    val activeWallpaperState = wallpaperState ?: rememberWallpaperState(repo.store)
    val rootBackdrop = rememberAppBackdrop(LocalDs.current.bg)
    // 登录与启动状态由 MainActivity 保存，配置重建后保留。

    var calendar by remember { mutableStateOf<CalendarInfo?>(repo.store.loadCalendar()) }
    var blocks by remember { mutableStateOf<List<CourseBlock>>(repo.store.loadBlocks()) }
    var syncError by remember { mutableStateOf<String?>(null) }
    var syncing by remember { mutableStateOf(false) }
    var syncInBackground by remember { mutableStateOf(false) }
    var syncUserInitiated by remember { mutableStateOf(true) }
    var syncFailureService by remember { mutableStateOf<SchoolService?>(null) }
    var syncNeedsAuthentication by remember { mutableStateOf(false) }
    var syncNetworkFailure by remember { mutableStateOf(false) }
    var activeSyncService by remember { mutableStateOf<SchoolService?>(null) }
    var showWebImport by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var webImportReport by remember { mutableStateOf<String?>(null) }
    var showProfile by remember { mutableStateOf(false) }
    var showNotices by remember { mutableStateOf(false) }
    var showReminder by remember { mutableStateOf(false) }
    var showTodoReminder by remember { mutableStateOf(false) }
    var showChxNotifications by remember { mutableStateOf(false) }
    var showChxEntry by remember { mutableStateOf(false) }
    var showGrades by remember { mutableStateOf(false) }
    var showChxCourses by remember { mutableStateOf(false) }
    var showWidgets by remember { mutableStateOf(false) }
    var showPowerHistory by remember { mutableStateOf(false) }
    var showAiSettings by remember { mutableStateOf(false) }
    var showMcpSettings by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showSchedules by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val settingsCategory = androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val settingsPageState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val sessionVersion by repo.sessionVersion.collectAsState()
    val connections by repo.serviceConnections.collectAsState()
    var accountSnapshot by remember(repo) { mutableStateOf(AccountSecureSnapshot()) }
    var accountLoaded by remember(repo) { mutableStateOf(false) }
    var hostAccountResetVersion by remember(repo) { mutableIntStateOf(0) }
    val chatAccount = accountSnapshot.jobNumber
    var aiMessagesState by remember(repo) { mutableStateOf(aiMessages.value) }
    val onAiMessagesChange: (List<AiChatLine>) -> Unit = remember(repo, chatAccount, sessionVersion) {
        val expectedAccount = chatAccount
        val expectedVersion = sessionVersion
        return@remember { updated ->
            val encoded = encodeAiChat(updated)
            if (repo.enqueueAiChatSave(expectedVersion, expectedAccount, encoded)) {
                aiMessagesState = updated
                aiMessages.value = updated
            }
        }
    }
    var webReturnVersion by remember { mutableIntStateOf(0) }
    var schoolLoginMessage by remember { mutableStateOf<String?>(null) }
    val publicNotices = remember(repo) { com.menglimi.gdust.v2.data.SchoolNoticeApi() }
    val noticeAccount = accountSnapshot.jobNumber
    val noticeFeed = remember(repo, noticeAccount, sessionVersion) {
        val expectedVersion = sessionVersion
        val expectedAccount = noticeAccount
        NoticeFeed(
            repo::portalSession,
            repo::notices,
            publicNotices::notices,
            loadSnapshot = repo::loadNoticeSnapshot,
            ioDispatcher = Dispatchers.IO,
            commitSnapshot = { _, source, snapshot ->
                repo.withCurrentSession(expectedVersion) {
                    if (repo.store.jobNumber != expectedAccount) {
                        throw CancellationException("通知所属账号已变更")
                    }
                    repo.saveNoticeSnapshot(source, snapshot)
                }
            },
        )
    }
    LaunchedEffect(noticeFeed) {
        noticeFeed.restoreInitialAsync()
    }
    val noticeState by noticeFeed.state.collectAsState()
    val notices = noticeState.notices
    val noticesLoading = noticeState.loading
    val noticesError = noticeState.error
    var readNoticeIds by remember(noticeAccount) { mutableStateOf(repo.store.readNoticeIds(noticeAccount)) }
    var syncJob by remember { mutableStateOf<Job?>(null) }
    var loggingOut by remember { mutableStateOf(false) }
    var logoutFailed by remember { mutableStateOf(repo.store.webLogoutPending) }
    var showAbout by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showPermissionSettings by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showServices by remember { mutableStateOf(false) }
    // 免责声明：普通 prefs 不触发重组，用状态控制弹窗，确认后写盘不再出现。
    var disclaimerShown by remember { mutableStateOf(!repo.store.disclaimerAccepted) }
    var showBackgroundGuide by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(!repo.store.backgroundGuideCompleted)
    }

    DisposableEffect(repo) {
        val stop = repo.store.observeSchedule {
            calendar = repo.store.loadCalendar()
            blocks = repo.store.loadBlocks()
        }
        onDispose { stop() }
    }
    DisposableEffect(repo, noticeAccount) {
        val stop = repo.store.observeNoticeReads {
            readNoticeIds = repo.store.readNoticeIds(noticeAccount)
        }
        onDispose { stop() }
    }
    // 联动状态底层落在 EncryptedSharedPreferences：异步加载避免冷启动阻塞主线程，通过 chx_cookie_at 监听同步。
    var chxSessionSaved by remember(repo) { mutableStateOf(false) }
    LaunchedEffect(repo, sessionVersion) {
        chxSessionSaved = withContext(Dispatchers.IO) { repo.store.hasChxSession }
    }
    DisposableEffect(repo) {
        val stop = repo.store.observeChxSession {
            scope.launch { chxSessionSaved = withContext(Dispatchers.IO) { repo.store.hasChxSession } }
        }
        onDispose { stop() }
    }
    DisposableEffect(noticeFeed) {
        onDispose { noticeFeed.clear() }
    }
    // 备份导出：SAF 建文档，写入后提示
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeRevision by remember { mutableIntStateOf(0) }
    var resumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumed = true
                resumeRevision++
            } else if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                resumed = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val serviceWeb = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { webReturnVersion++ }
    fun openServiceWeb(url: String) {
        serviceWeb.launch(android.content.Intent(context, ChxWebActivity::class.java)
            .putExtra(ChxWebActivity.EXTRA_URL, url))
    }
    var exportReport by remember { mutableStateOf<String?>(null) }
    var termSwitchNotice by remember { mutableStateOf<String?>(null) }
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                exportReport = runCatching {
                    withContext(Dispatchers.IO) {
                        val payload = repo.store.exportBackup()
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                            it.write(payload)
                        } ?: error("无法写入所选位置")
                    }
                    "备份已导出到所选位置。"
                }.getOrElse { error ->
                    if (error is CancellationException) throw error
                    "备份导出失败：${error.message ?: "请检查存储位置后重试"}"
                }
            }
        }
    }
    var importReport by remember { mutableStateOf<String?>(null) }
    var fileInspection by remember { mutableStateOf<Pair<IncomingFile, FileImportPreview>?>(null) }
    val filePreview = fileInspection?.takeIf { it.first == fileOpenState.file }?.second
    var importingFile by remember { mutableStateOf(false) }
    var confirmBackup by remember(fileOpenState.file) { mutableStateOf(false) }
    var aiAttachment by remember(repo, chatAccount) { mutableStateOf<IncomingFile?>(null) }
    var syncingCalendar by remember { mutableStateOf(false) }
    var confirmCalendar by remember { mutableStateOf(false) }
    var calendarReport by remember { mutableStateOf<String?>(null) }
    val filePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(onOpenFile) }
    fun chooseFile() {
        filePicker.launch(arrayOf("text/*", "image/*", "application/json", "application/pdf", "application/ics",
            "application/xml", "application/octet-stream", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
    }
    LaunchedEffect(fileOpenState.file) {
        val file = fileOpenState.file ?: return@LaunchedEffect
        fileInspection = file to withContext(Dispatchers.Default) { inspectImportFile(file) }
    }
    fun performCalendarSync() {
        if (syncingCalendar) return
        syncingCalendar = true
        val calendarSnapshot = calendar
        val blockSnapshot = blocks.toList()
        scope.launch {
            try {
                val todoSnapshot = withContext(Dispatchers.IO) { repo.store.loadTodos() }
                calendarReport = when (val result = CalendarScheduleSync.sync(
                    context, calendarSnapshot, blockSnapshot, todoSnapshot, repo.store.reminderLead,
                )) {
                    is CalendarSyncResult.Success -> result.message
                    CalendarSyncResult.PermissionDenied -> "未获得日历读写权限，请在系统权限设置中允许后重试。"
                    is CalendarSyncResult.Failed -> result.message
                }
            } finally { syncingCalendar = false }
        }
    }
    val calendarPermissions = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        if (CalendarScheduleSync.hasPermission(context)) performCalendarSync()
        else calendarReport = "未获得日历读写权限，尚未同步。可再次点按入口或前往系统权限设置。"
    }
    fun importFile(plan: FileImportPlan) {
        if (importingFile) return
        importingFile = true
        val version = repo.sessionVersion.value
        scope.launch {
            try {
                val previousSync = syncJob
                syncJob = null
                previousSync?.cancel()
                syncing = false
                activeSyncService = null
                syncInBackground = false
                previousSync?.join()
                val report = withContext(Dispatchers.IO) {
                    repo.withCurrentSession(version) {
                        when (plan) {
                            is FileImportPlan.Schedule -> {
                                val schedule = repo.store.importScheduleFile(plan.document)
                                "已导入独立课表「${schedule.name}」，原课表已保留。"
                            }
                            is FileImportPlan.Backup -> "备份已恢复：${repo.store.importBackup(plan.document)}"
                            is FileImportPlan.Calendar -> {
                                var addedCount = 0
                                repo.store.updateTodos { current ->
                                    mergeCalendarTodos(current, plan.events, System.currentTimeMillis()).also {
                                        addedCount = it.size - current.size
                                    }
                                }
                                "已导入 $addedCount 条待办，跳过 ${plan.events.size - addedCount} 条重复事件。开始时间作为提醒时间，结束时间与地点保存在正文。"
                            }
                        }
                    }
                }
                if (!repo.isCurrentSession(version)) return@launch
                calendar = repo.store.loadCalendar()
                blocks = repo.store.loadBlocks()
                syncError = null
                showSettings.value = false
                if (plan !is FileImportPlan.Backup) {
                    loggedIn.value = true
                    tab.intValue = if (plan is FileImportPlan.Schedule) 1 else 3
                }
                onFileConsumed()
                importReport = report
                if (repo.store.todoReminderEnabled) com.menglimi.gdust.v2.work.LessonReminderAlarms.rescheduleTodo(context, repo.store)
                if (repo.store.reminderEnabled) com.menglimi.gdust.v2.work.LessonReminderWorker.schedule(context)
                com.menglimi.gdust.v2.widget.WidgetRefresher.refreshAll(context)
                com.menglimi.gdust.v2.widget.WidgetRefreshScheduler.ensureScheduled(context)
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (error: Exception) {
                if (repo.isCurrentSession(version)) importReport = error.message ?: "导入失败，请重试"
            } finally { importingFile = false; confirmBackup = false }
        }
    }
    fun fileToAi(file: IncomingFile) {
        showSettings.value = false
        settingsCategory.value = null
        showWebImport = false
        showProfile = false
        showNotices = false
        showReminder = false
        showTodoReminder = false
        showChxNotifications = false
        showChxEntry = false
        showGrades = false
        showChxCourses = false
        showWidgets = false
        showPowerHistory = false
        showAiSettings = false
        showMcpSettings = false
        showSchedules = false
        showAbout = false
        showPermissionSettings = false
        showServices = false
        tab.intValue = 4
        aiAttachment = file
        onFileConsumed()
    }
    // 设置页当前展开的编辑区（切风格重建时收起即可，不影响页面栈）
    val openSection = remember { mutableStateOf<String?>(null) }
    // 组合期不调用 repo.hasTeachingSession() 或加密存储，避免冷启动唤醒 CookieManager / Keystore。
    val hasSavedTeaching = connections[SchoolService.TEACHING].auth != ServiceAuthStatus.NOT_CONNECTED ||
        repo.store.loadWebImportPage().isNotBlank()
    val hasAccount = connections.hasRestorableSession || accountSnapshot.hasPortalOrTicket || hasSavedTeaching

    fun loadNotices(source: com.menglimi.gdust.v2.data.NoticeSource = noticeFeed.state.value.source) {
        noticeFeed.refresh(scope, source)
    }

    fun openSettings(category: String? = null) {
        settingsCategory.value = category
        openSection.value = null
        showSettings.value = true
    }

    fun openCampusService(service: CampusService) {
        when (service) {
            CampusService.SCHEDULE -> { showServices = false; tab.intValue = 1 }
            CampusService.TODO -> { showServices = false; tab.intValue = 3 }
            CampusService.POWER -> { showServices = false; tab.intValue = 2 }
            CampusService.GRADES -> showGrades = true
            CampusService.CHX_COURSES -> showChxCourses = true
            CampusService.IMPORT -> showWebImport = true
            CampusService.NOTICES -> { showNotices = true; loadNotices() }
            CampusService.FIVE_EDUCATION -> openServiceWeb("http://172.16.1.232/index")
            CampusService.LESSON_REMINDER -> showReminder = true
            CampusService.TODO_REMINDER -> showTodoReminder = true
            CampusService.WIDGETS -> showWidgets = true
            CampusService.CHX_LINK -> showChxEntry = true
            CampusService.CHX_NOTIFICATIONS -> showChxNotifications = true
            CampusService.SUMMARY -> { showNotices = true; loadNotices() }
            CampusService.SETTINGS -> openSettings()
        }
    }


    fun sync(preferred: SchoolService? = null, silentIfDue: Boolean = false, targetSemester: String? = null,
        userInitiated: Boolean = !silentIfDue) {
        if (syncing || syncJob?.isActive == true) {
            if (!userInitiated || syncUserInitiated) return
            syncJob?.cancel()
            syncJob = null
            syncing = false
            syncInBackground = false
            activeSyncService = null
        }
        if (!userInitiated && !repo.store.autoSyncEnabled) return
        if (silentIfDue && (repo.nextAutomaticSyncAt() ?: Long.MAX_VALUE) > System.currentTimeMillis()) return
        syncUserInitiated = userInitiated
        val version = repo.sessionVersion.value
        syncJob = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            var didStartSync = false
            var selectedService: SchoolService? = null
            try {
                val (portalSaved, teachingSaved) = withContext(Dispatchers.IO) {
                    repo.store.hasSession to repo.hasTeachingSession()
                }
                if (syncJob !== coroutineContext[Job] || !repo.isCurrentSession(version)) return@launch
                if (targetSemester != null && !teachingSaved) {
                    syncError = "切换学期需要连接教务网页，原学期课表已保留。"
                    return@launch
                }
                val service = selectScheduleService(
                    if (targetSemester != null) SchoolService.TEACHING else preferred,
                    repo.serviceConnections.value, portalSaved, teachingSaved,
                )
                if (service == null) {
                    if (silentIfDue) return@launch
                    syncFailureService = preferred ?: SchoolService.TEACHING
                    syncNeedsAuthentication = true
                    syncNetworkFailure = false
                    syncError = "请先连接${syncFailureService!!.label}；其他已连接服务和本地数据仍可使用。"
                    return@launch
                }
                selectedService = service
                didStartSync = true
                syncing = true
                syncInBackground = !userInitiated
                activeSyncService = service
                AppActivityLog.record("SYNC", if (userInitiated) "MANUAL" else "AUTOMATIC", "STARTED")
                syncError = null
                syncFailureService = null
                syncNeedsAuthentication = false
                syncNetworkFailure = false
                // 用 SyncOutcome 区分静默同步“未到期返回 null”与 60 秒超时（超时应记 FAILED 而非 SKIPPED）。
                val outcome = kotlinx.coroutines.withTimeoutOrNull(60_000L) {
                    val data = when {
                        targetSemester != null -> repo.syncTermWithCookies(semester = targetSemester)
                        silentIfDue -> repo.syncTermSilentlyIfDue()
                        service == SchoolService.TEACHING -> repo.syncTermWithCookies()
                        else -> repo.syncSchedule()
                    }
                    SyncOutcome(data)
                } ?: throw java.net.SocketTimeoutException("读取课表超过 60 秒，已停止等待。")
                val result = outcome.data
                AppActivityLog.record("SYNC", if (userInitiated) "MANUAL" else "AUTOMATIC",
                    if (result != null) "SUCCESS" else "SKIPPED")
                if (syncJob === coroutineContext[Job] && repo.isCurrentSession(version) && result != null) {
                    calendar = repo.store.loadCalendar()
                    blocks = repo.store.loadBlocks()
                }
            } catch (cancelled: CancellationException) {
                if (didStartSync) {
                    AppActivityLog.record("SYNC", if (userInitiated) "MANUAL" else "AUTOMATIC", "CANCELLED")
                }
                throw cancelled
            } catch (error: Exception) {
                AppActivityLog.failure("SYNC", if (userInitiated) "MANUAL" else "AUTOMATIC", error)
                if (syncJob === coroutineContext[Job] && repo.isCurrentSession(version)) {
                    syncFailureService = selectedService
                    syncNeedsAuthentication = error is AuthFailed
                    syncNetworkFailure = error.isNetworkDown()
                    val sourcedError = if (selectedService == SchoolService.TEACHING &&
                        error is java.net.SocketTimeoutException) TeachingSyncFailure(error) else error
                    syncError = syncFailureMessage(
                        sourcedError, java.time.LocalTime.now(), repo.store.maintenanceStartMin,
                        repo.store.maintenanceEndMin, repo.store.maintenanceReminderEnabled,
                    )
                }
            } finally {
                // 已取消的旧任务不能收起新任务的进度，也不重复重排后台调度链。
                if (syncJob === coroutineContext[Job]) {
                    syncing = false
                    syncInBackground = false
                    activeSyncService = null
                    syncJob = null
                    if (didStartSync && repo.isCurrentSession(version)) {
                        com.menglimi.gdust.v2.work.ScheduleSyncWorker.schedule(context)
                    }
                }
            }
        }
        syncJob?.start()
    }

    fun openSchoolLogin() {
        syncError = null
        syncFailureService = null
        syncNeedsAuthentication = false
        syncNetworkFailure = false
        AppActivityLog.record("AUTH", "LOGIN", "STARTED")
        schoolLogin.launch(null)
    }

    fun openServiceLogin(service: SchoolService) {
        syncError = null
        syncFailureService = null
        syncNeedsAuthentication = false
        syncNetworkFailure = false
        AppActivityLog.record("AUTH", service.name, "STARTED")
        schoolLogin.launch(service)
    }

    fun openLearningLogin() = openServiceLogin(SchoolService.CHX)

    var automaticSchoolMaintenance by remember(repo) { mutableStateOf(repo.store.autoSyncEnabled) }
    DisposableEffect(repo) {
        val stop = repo.store.observeAutomaticSync { automaticSchoolMaintenance = repo.store.autoSyncEnabled }
        onDispose { stop() }
    }
    LaunchedEffect(automaticSchoolMaintenance) {
        if (!automaticSchoolMaintenance && !syncUserInitiated) syncJob?.cancel()
    }
    LaunchedEffect(repo, resumed, resumeRevision, checked.value, schoolLogin.inProgress,
        schoolLogin.result?.requestId, automaticSchoolMaintenance) {
        if (!resumed || !checked.value || schoolLogin.inProgress || schoolLogin.result != null) return@LaunchedEffect
        try {
            val ready = repo.maintainForegroundSessions()
            if (SchoolService.PORTAL in ready) {
                if (automaticSchoolMaintenance && blocks.isEmpty() && SchoolService.TEACHING !in ready) {
                    sync(SchoolService.PORTAL, userInitiated = false)
                }
                loadNotices()
            }
            com.menglimi.gdust.v2.work.ScheduleSyncWorker.schedule(context)
            if (automaticSchoolMaintenance && repo.nextAutomaticSyncAt()?.let { it <= System.currentTimeMillis() } == true) {
                sync(silentIfDue = true, userInitiated = false)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            AppActivityLog.failure("SESSION", "FOREGROUND", error)
        }
    }

    LaunchedEffect(schoolLogin.result?.requestId) {
        val result = schoolLogin.result ?: return@LaunchedEffect
        schoolLogin.consume()
        if (!repo.isCurrentSession(result.sessionVersion)) return@LaunchedEffect
        val entering = !loggedIn.value
        webReturnVersion++
        if (result.anyReady) {
            loggedIn.value = true
            if (entering && result.chx && result.scheduleService == null) {
                showSettings.value = false
                showChxEntry = true
            }
            result.scheduleService?.takeIf { automaticSchoolMaintenance }?.let { service ->
                sync(service, userInitiated = false)
            }
            if (result.teaching) {
                scope.launch(Dispatchers.IO) {
                    if (repo.store.birthdayMonthDay.isBlank()) repo.refreshTeachingBirthday()
                }
            }
        }
        schoolLoginMessage = result.message
    }

    fun logout() {
        if (loggingOut) return
        loggingOut = true
        logoutFailed = false
        noticeFeed.clear()
        syncJob?.cancel()
        syncJob = null
        syncing = false
        syncInBackground = false
        blocks = emptyList()
        calendar = null
        syncError = null
        syncFailureService = null
        syncNeedsAuthentication = false
        syncNetworkFailure = false
        activeSyncService = null
        schoolLoginMessage = null
        schoolLogin.consume()
        webImportReport = null
        importReport = null
        exportReport = null
        termSwitchNotice = null
        showNotices = false
        showWebImport = false
        accountSnapshot = AccountSecureSnapshot()
        accountLoaded = true
        hostAccountResetVersion++
        aiMessagesState = emptyList()
        aiMessages.value = emptyList()
        showChxEntry = false
        showGrades = false
        showChxCourses = false
        showProfile = false
        showPowerHistory = false
        showAiSettings = false
        showMcpSettings = false
        showSchedules = false
        showServices = false
        showReminder = false
        showTodoReminder = false
        showChxNotifications = false
        showWidgets = false
        showAbout = false
        showPermissionSettings = false
        settingsCategory.value = null
        openSection.value = null
        settingsPageState.removeState("settings")
        showSettings.value = false
        loggedIn.value = false
        scope.launch {
            try {
                logoutFailed = !repo.logout()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                logoutFailed = true
            } finally {
                loggingOut = false
            }
        }
    }

    LaunchedEffect(repo, sessionVersion) {
        if (sessionVersion == 0L) return@LaunchedEffect
        val (snapshot, restoredChat) = withContext(Dispatchers.IO) {
            val sec = AccountSecureSnapshot(
                jobNumber = repo.store.jobNumber,
                realName = repo.store.realName,
                hasPortalSession = repo.store.hasSession,
                hasPortalOrTicket = repo.store.hasSession || repo.store.casTicket.isNotBlank(),
                hasChx = repo.store.hasChxSession,
            )
            val chat = restoreAiChat(repo.store.loadAiChatJson())
            sec to chat
        }
        val previousJob = accountSnapshot.jobNumber
        accountSnapshot = snapshot
        if (accountLoaded && snapshot.jobNumber != previousJob) hostAccountResetVersion++
        accountLoaded = true
        aiMessagesState = restoredChat
        aiMessages.value = restoredChat
        if (!snapshot.hasPortalSession) {
            noticeFeed.clear()
            syncJob?.cancel()
            syncJob = null
            syncing = false
            syncInBackground = false
            calendar = repo.store.loadCalendar()
            blocks = repo.store.loadBlocks()
        }
    }

    LaunchedEffect(repo, webReturnVersion) {
        if (webReturnVersion == 0) return@LaunchedEffect
        val previousJob = accountSnapshot.jobNumber
        val (snapshot, restoredChat) = withContext(Dispatchers.IO) {
            val sec = AccountSecureSnapshot(
                jobNumber = repo.store.jobNumber,
                realName = repo.store.realName,
                hasPortalSession = repo.store.hasSession,
                hasPortalOrTicket = repo.store.hasSession || repo.store.casTicket.isNotBlank(),
                hasChx = repo.store.hasChxSession,
            )
            val chat = if (sec.jobNumber != previousJob) {
                restoreAiChat(repo.store.loadAiChatJson())
            } else null
            sec to chat
        }
        accountSnapshot = snapshot
        if (accountLoaded && snapshot.jobNumber != previousJob) hostAccountResetVersion++
        accountLoaded = true
        if (restoredChat != null) {
            aiMessagesState = restoredChat
            aiMessages.value = restoredChat
        }
    }

    LaunchedEffect(Unit) {
        // App 打开即刷新桌面小组件（课程/电量可能变了）
        runCatching {
            com.menglimi.gdust.v2.widget.WidgetRefresher.refreshAll(context)
        }
        // 先恢复本机会话和缓存页面，网络校验在后；超时不让启动卡在空白页；加密存储读盘全部置于 IO。
        val offlineSchedule = blocks.isNotEmpty()
        val (snapshot, hasTeaching, restoredChat) = withContext(Dispatchers.IO) {
            val sec = AccountSecureSnapshot(
                jobNumber = repo.store.jobNumber,
                realName = repo.store.realName,
                hasPortalSession = repo.store.hasSession,
                hasPortalOrTicket = repo.store.hasSession || repo.store.casTicket.isNotBlank(),
                hasChx = repo.store.hasChxSession,
            )
            val teaching = repo.store.loadWebImportPage().isNotBlank() || repo.hasTeachingSession()
            val chat = restoreAiChat(repo.store.loadAiChatJson())
            Triple(sec, teaching, chat)
        }
        val previousJob = accountSnapshot.jobNumber
        accountSnapshot = snapshot
        if (accountLoaded && snapshot.jobNumber != previousJob) hostAccountResetVersion++
        accountLoaded = true
        if (aiMessagesState.isEmpty() && restoredChat.isNotEmpty()) {
            aiMessagesState = restoredChat
            aiMessages.value = restoredChat
        }
        val available = repo.serviceConnections.value.hasRestorableSession ||
            snapshot.hasPortalSession || hasTeaching || snapshot.hasChx
        loggedIn.value = loggedIn.value || available || offlineSchedule
        checked.value = true
        // 三服务探活及静默恢复由前台维护统一去重，避免旧门户探活遮蔽新凭据。
    }

    CompositionLocalProvider(
        LocalOverlayDialogBackdrop provides rootBackdrop,
    ) {
        NexioScaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) {
            AppWallpaperBackground(activeWallpaperState, Modifier.layerBackdrop(rootBackdrop)) {
                ContinuousPageHost(
                    retainedKeys = buildSet {
                        if (loggedIn.value || tab.intValue == 4) add("main")
                        if (showSettings.value) add("settings")
                        if (showPermissionSettings) add("permission_settings")
                        if (showChxEntry) add("chx_entry")
                    },
                    resetKey = sessionVersion to hostAccountResetVersion,
                    backgroundColor = Color.Transparent,
                    targetState = when {
                        !checked.value -> "loading"
                        showBackgroundGuide && !disclaimerShown -> "background_guide"
                        showPermissionSettings -> "permission_settings"
                        showWebImport -> "web_import"
                        showGrades -> "grades"
                        showChxCourses -> "chx_courses"
                        showNotices -> "notices"
                        showReminder -> "reminder"
                        showTodoReminder -> "todo_reminder"
                        showChxNotifications -> "chx_notifications"
                        showChxEntry -> "chx_entry"
                        showProfile -> "profile"
                        showAbout -> "about"
                        showWidgets -> "widgets"
                        showPowerHistory -> "power_history"
                        showAiSettings -> "ai_settings"
                        showMcpSettings -> "mcp_settings"
                        showSchedules -> "schedule_library"
                        showSettings.value -> "settings"
                        showServices -> "services"
                        tab.intValue == 4 -> "main"
                        !loggedIn.value -> "login"
                        else -> "main"
                    },
                ) { state ->
                    when (state) {
                        "background_guide" -> BackgroundAccessScreen(onFinish = {
                            repo.store.backgroundGuideCompleted = true
                            showBackgroundGuide = false
                        })
                        "web_import" -> {
                            androidx.activity.compose.BackHandler { showWebImport = false }
                            TermImportScreen(
                                repo = repo,
                                onBack = { showWebImport = false },
                                onImported = { cal, list ->
                                    repo.store.selectSchedule(com.menglimi.gdust.v2.data.ScheduleCatalog.SCHOOL)
                                    calendar = cal
                                    blocks = list
                                    showWebImport = false
                                    showSettings.value = false
                                    loggedIn.value = true
                                    tab.intValue = 1
                                    webImportReport = "网页导入成功：${list.size} 条真实排课，覆盖 ${list.map { it.week }.distinct().size} 周。"
                                },
                            )
                        }
                        "reminder" -> {
                            androidx.activity.compose.BackHandler { showReminder = false }
                            ReminderScreen(repo = repo, onBack = { showReminder = false })
                        }
                        "todo_reminder" -> {
                            androidx.activity.compose.BackHandler { showTodoReminder = false }
                            com.menglimi.gdust.v2.ui.screens.TodoReminderScreen(repo = repo, onBack = { showTodoReminder = false })
                        }
                        "chx_notifications" -> {
                            androidx.activity.compose.BackHandler { showChxNotifications = false }
                            ChxNotificationScreen(repo = repo, onBack = { showChxNotifications = false })
                        }
                        "grades" -> GradesScreen(repo = repo, onBack = { showGrades = false },
                            onWebLogin = { openServiceLogin(it) }, refreshVersion = webReturnVersion)
                        "chx_courses" -> androidx.compose.runtime.key(webReturnVersion) {
                            ChxCoursesScreen(repo = repo, onBack = { showChxCourses = false },
                                onLogin = ::openLearningLogin, onOpenCourse = ::openServiceWeb)
                        }
                        "chx_entry" -> {
                            androidx.activity.compose.BackHandler { showChxEntry = false }
                            androidx.compose.runtime.key(webReturnVersion) {
                                ChxEntryScreen(repo = repo, onBack = { showChxEntry = false },
                                    onCourses = { showChxCourses = true }, onConnect = ::openLearningLogin,
                                    onNotifications = { showChxNotifications = true })
                            }
                        }
                        "notices" -> {
                            androidx.activity.compose.BackHandler { showNotices = false }
                            NoticeScreen(
                                repo = repo,
                                notices = notices,
                                loading = noticesLoading,
                                error = noticesError,
                                readIds = readNoticeIds,
                                updatedAt = noticeState.updatedAt,
                                onMarkRead = { items -> repo.store.markNoticesRead(noticeAccount, items) },
                                onBack = { showNotices = false },
                                onRefresh = { loadNotices() },
                                source = noticeState.source,
                                onSourceChange = { loadNotices(it) },
                                onConfigureAi = { showNotices = false; showAiSettings = true },
                            )
                        }
                        "profile" -> {
                            androidx.activity.compose.BackHandler { showProfile = false }
                            ProfileScreen(repo = repo, onBack = { showProfile = false })
                        }
                        "about" -> {
                            androidx.activity.compose.BackHandler { showAbout = false }
                            AboutScreen(repo = repo, onBack = { showAbout = false })
                        }
                        "permission_settings" -> PermissionSettingsScreen(
                            onBack = { showPermissionSettings = false },
                        )
                        "widgets" -> {
                            androidx.activity.compose.BackHandler { showWidgets = false }
                            WidgetPreviewScreen(onBack = { showWidgets = false })
                        }
                        "power_history" -> {
                            androidx.activity.compose.BackHandler { showPowerHistory = false }
                            PowerHistoryScreen(repo = repo, onBack = { showPowerHistory = false })
                        }
                        "ai_settings" -> {
                            AiServiceSettingsScreen(
                                repo = repo,
                                onBack = { showAiSettings = false },
                                onOpenNotices = { showNotices = true; loadNotices() },
                            )
                        }
                        "mcp_settings" -> McpSettingsScreen(repo = repo, onBack = { showMcpSettings = false }, onImported = {
                            calendar = repo.store.loadCalendar(); blocks = repo.store.loadBlocks()
                            showMcpSettings = false; showSettings.value = false; tab.intValue = 1; loggedIn.value = true
                        })
                        "schedule_library" -> com.menglimi.gdust.v2.ui.screens.ScheduleLibraryScreen(
                            repo,
                            onBack = { showSchedules = false },
                            onSelected = {
                                calendar = repo.store.loadCalendar()
                                blocks = repo.store.loadBlocks()
                            },
                            onImportCloud = { showMcpSettings = true },
                            onShareCloud = { if (repo.store.isIndependentSchedule) showMcpSettings = true },
                        )
                        "services" -> CampusServicesScreen(
                            signedIn = hasAccount,
                            accountName = accountSnapshot.realName,
                            onLogin = { showServices = false; showSettings.value = false; loggedIn.value = false },
                            onOpen = ::openCampusService,
                            onBack = { showServices = false },
                        )
                        "login" -> LoginScreen(
                            repo = repo,
                            onLoggedIn = {
                                loggedIn.value = true
                                openSchoolLogin()
                            },
                            onOpenSettings = { openSettings() },
                            onPreview = { loggedIn.value = true },
                            onSchoolLogin = ::openSchoolLogin,
                        )
                        "settings" -> settingsPageState.SaveableStateProvider("settings") { SettingsScreen(
                            repo = repo,
                            syncError = syncError,
                            onSync = { sync() },
                            onWebImport = { showWebImport = true },
                            onReminder = { showReminder = true },
                            onBackgroundGuide = { showBackgroundGuide = true },
                            onPermissions = { showPermissionSettings = true },
                            onTodoReminder = { showTodoReminder = true },
                            onChxNotifications = { showChxNotifications = true },
                            onChxEntry = { showChxEntry = true },
                            onGrades = { showGrades = true },
                            onChxCourses = { showChxCourses = true },
                            onSchoolNotices = { showNotices = true; loadNotices() },
                            onFiveEducation = { openServiceWeb("http://172.16.1.232/index") },
                            onOpenAiService = { showAiSettings = true },
                            onProfile = { showProfile = true },
                            onAbout = { showAbout = true },
                            onExportBackup = exportLauncher,
                            onExportSchedule = onExportSchedule,
                            onImportBackup = { uri -> onOpenFile(uri) },
                            onImportFile = ::chooseFile,
                            onSyncCalendar = { if (!syncingCalendar) confirmCalendar = true },
                            onLogout = { logout() },
                            onReconnectService = { openSchoolLogin() },
                            openGroupState = settingsCategory,
                            onOpenMcp = { showMcpSettings = true },
                            category = settingsCategory,
                            onSchedules = { showSchedules = true },
                            onShareSchedule = { showMcpSettings = true },
                            loggedIn = connections.hasRestorableSession || accountSnapshot.hasPortalSession ||
                                hasSavedTeaching || accountSnapshot.hasChx,
                            chxSessionSaved = chxSessionSaved,
                            openSection = openSection,
                            syncing = syncing && syncUserInitiated,
                            onBack = {
                                showSettings.value = false
                                settingsCategory.value = null
                                openSection.value = null
                                settingsPageState.removeState("settings")
                            },
                        ) }
                        "main" -> MainScaffold(
                            repo = repo,
                            accountResetVersion = hostAccountResetVersion,
                            tab = tab.intValue,
                            onTab = { tab.intValue = it },
                            onSettings = { openSettings() },
                            serviceSummary = serviceConnectionSummary(connections) +
                                if (syncing) "\n${activeSyncService?.label.orEmpty()}课表同步中，可继续使用其他服务" else "",
                            onServiceConnections = { openSettings(SettingsNavigation.categoryFor("profile").title) },
                            onOpenServices = { showServices = true },
                            onService = ::openCampusService,
                            onOpenAiService = { showAiSettings = true },
                            onOpenPowerHistory = { showPowerHistory = true },
                            settingsSelected = showSettings.value,
                            onOpenNotices = { showNotices = true; loadNotices() },
                            unreadCount = notices.count { it.readId !in readNoticeIds },
                            onImport = { showWebImport = true },
                            calendar = calendar,
                            blocks = blocks,
                            syncError = syncError,
                            aiMessages = aiMessagesState,
                            initialAttachment = aiAttachment,
                            onAttachmentConsumed = { aiAttachment = null },
                            onAiMessagesChange = onAiMessagesChange,
                            onSwitchTerm = { sem ->
                                val cal = calendar
                                when {
                                    repo.store.isIndependentSchedule -> {
                                        termSwitchNotice = "当前正在查看独立导入课表，请先在「课表管理」切回学校课表后再切换学期。"
                                    }
                                    cal == null -> {
                                        termSwitchNotice = "尚未获取到校历信息，请先同步或网页导入一次课表后再切换学期。"
                                    }
                                    sem != cal.semester -> {
                                        sync(targetSemester = sem)
                                    }
                                }
                            },
                        )
                        else -> Box(Modifier.fillMaxSize().background(LocalDs.current.bg))
                    }
                }
            }

            if (!disclaimerShown && !showBackgroundGuide && checked.value) {
                if (fileOpenState.loading) InfoDialog("正在读取文件", "正在本机读取并检查文件内容…", onFileConsumed, "取消读取")
                fileOpenState.error?.let { InfoDialog("文件读取失败", it, onFileConsumed) }
                fileOpenState.file?.let { file ->
                    if (!confirmBackup) FileImportDialog(
                        file = file,
                        preview = filePreview,
                        busy = importingFile,
                        onImport = {
                            filePreview?.plan?.let { plan ->
                                if (plan is FileImportPlan.Backup) confirmBackup = true else importFile(plan)
                            }
                        },
                        onAi = { fileToAi(file) },
                        onDismiss = onFileConsumed,
                    )
                    NexioConfirmDialog(
                        show = confirmBackup,
                        title = "恢复备份并覆盖数据？",
                        message = "恢复将覆盖备份中包含的学校课表、待办、偏好和水电绑定。请确认已保存需要保留的数据。",
                        confirmText = if (importingFile) "正在恢复…" else "恢复备份",
                        dangerConfirm = true,
                        onConfirm = { filePreview?.plan?.let(::importFile) },
                        onDismiss = { if (!importingFile) confirmBackup = false },
                    )
                }
            }
            NexioConfirmDialog(
                show = confirmCalendar,
                title = "同步到系统日历",
                message = "将当前课表和未完成且有日期的待办写入「广科课表」专用日历。每次同步会替换该专用日历的旧条目，其他日历不受影响。无课程和有效待办时会清空旧条目。\n\n待办以提醒时间开始，默认持续 1 小时。日历可能与应用同时提醒。",
                confirmText = "一键同步",
                onConfirm = {
                    confirmCalendar = false
                    if (CalendarScheduleSync.hasPermission(context)) performCalendarSync()
                    else calendarPermissions.launch(CalendarScheduleSync.missingPermissions(context))
                },
                onDismiss = { confirmCalendar = false },
            )
            calendarReport?.let { InfoDialog("系统日历同步", it, { calendarReport = null }) }
            if (syncingCalendar) InfoDialog("正在同步日历", "正在写入专用日历，请稍候…", {}, "同步中…")
            NexioConfirmDialog(
                show = logoutFailed && !loggingOut,
                title = "退出未完全完成",
                message = "本机账号数据已隔离，但网页会话清理未确认。可重试清理，不影响重新登录。",
                confirmText = "重试清理",
                dismissText = "稍后处理",
                onConfirm = { logoutFailed = false; logout() },
                onDismiss = { logoutFailed = false },
            )
            NexioDialog(
                show = shouldShowSyncLoadingDialog(
                    syncing = syncing,
                    syncInBackground = syncInBackground,
                    showWebImport = showWebImport,
                    showBackgroundGuide = showBackgroundGuide,
                    schoolLoginMessage = schoolLoginMessage,
                    loginVisible = !loggedIn.value,
                ),
                onDismiss = { syncInBackground = true },
            ) {
                com.menglimi.gdust.v2.ui.screens.ScheduleLoadingCard(
                    title = "正在同步课表",
                    detail = if (activeSyncService == SchoolService.TEACHING) "正在读取教务课程与周次，原课表会保留到读取成功。"
                        else "正在读取学校门户课表，原课表会保留到读取成功。",
                    onCancel = {
                        syncJob?.cancel()
                        syncJob = null
                        syncing = false
                        syncInBackground = false
                        activeSyncService = null
                    },
                    onContinue = { syncInBackground = true },
                )
            }
            com.menglimi.gdust.v2.ui.screens.BirthdayCelebration(repo,
                enabled = loggedIn.value && !loggingOut && !disclaimerShown && !showBackgroundGuide && schoolLoginMessage == null &&
                    webImportReport == null && importReport == null && exportReport == null && scheduleExportReport == null && termSwitchNotice == null &&
                    syncError == null && !showWebImport)
            NexioConfirmDialog(
                show = schoolLoginMessage != null && !showBackgroundGuide && !disclaimerShown,
                title = "学校服务连接",
                message = "${schoolLoginMessage.orEmpty()}\n\n已连接的服务可继续使用，可在设置中再次发起完整连接。",
                confirmText = "继续使用",
                dismissText = "管理连接",
                onConfirm = { schoolLoginMessage = null },
                onDismiss = {
                    schoolLoginMessage = null
                    openSettings(SettingsNavigation.categoryFor("profile").title)
                    showChxEntry = false
                    showChxCourses = false
                    showGrades = false
                },
            )
            if (webImportReport != null) InfoDialog("网页登录导入完成", webImportReport!!, onDismiss = { webImportReport = null })
            if (importReport != null) {
                InfoDialog("文件导入结果", importReport!!, onDismiss = { importReport = null })
            }
            exportReport?.let { InfoDialog("备份导出", it, onDismiss = { exportReport = null }) }
            scheduleExportReport?.let { InfoDialog("通用课表 JSON", it, onDismiss = onDismissScheduleExportReport) }
            termSwitchNotice?.let { InfoDialog("切换学期", it, onDismiss = { termSwitchNotice = null }) }
            if (disclaimerShown) {
                InfoDialog(
                    title = "使用须知与免责声明",
                    message = DISCLAIMER_TEXT,
                    confirmText = "我已阅读并同意",
                    onDismiss = {
                        repo.store.disclaimerAccepted = true
                        disclaimerShown = false
                    },
                )
            }
            val failedService = syncFailureService
            NexioConfirmDialog(
                show = shouldShowSyncFailureDialog(
                    syncError = syncError,
                    syncing = syncing,
                    schoolLoginMessage = schoolLoginMessage,
                    disclaimerShown = disclaimerShown,
                    showBackgroundGuide = showBackgroundGuide,
                    loginVisible = !loggedIn.value,
                    userInitiated = syncUserInitiated,
                ),
                title = when {
                    syncNeedsAuthentication -> "${failedService?.label ?: "学校服务"}需要认证"
                    syncNetworkFailure -> "${failedService?.label ?: "学校服务"}连接暂时中断"
                    else -> "数据读取未完成"
                },
                message = syncError.orEmpty().take(300) + "\n\n已保存的数据和其他服务仍可使用。",
                confirmText = when {
                    syncNeedsAuthentication -> "连接${failedService?.label.orEmpty()}"
                    failedService != null -> "重试读取"
                    else -> "知道了"
                },
                dismissText = "稍后处理",
                extraActionText = if (failedService == SchoolService.TEACHING && !syncNeedsAuthentication) "学期设置与导入" else null,
                onExtraAction = if (failedService == SchoolService.TEACHING && !syncNeedsAuthentication) {
                    { syncError = null; showWebImport = true }
                } else null,
                onConfirm = {
                    val authenticate = syncNeedsAuthentication
                    syncError = null
                    if (authenticate && failedService != null) openServiceLogin(failedService)
                    else if (failedService != null) sync(failedService)
                },
                onDismiss = { syncError = null },
            )
        }
    }
}

private val MainTabKeys = (0..4).toSet()

@Composable
private fun MainScaffold(
    repo: Repository,
    accountResetVersion: Int,
    tab: Int,
    aiMessages: List<AiChatLine>,
    onAiMessagesChange: (List<AiChatLine>) -> Unit,
    onTab: (Int) -> Unit,
    onSettings: () -> Unit,
    serviceSummary: String,
    onOpenServices: () -> Unit,
    onServiceConnections: () -> Unit,
    onService: (CampusService) -> Unit,
    onOpenAiService: () -> Unit,
    onOpenPowerHistory: () -> Unit = {},
    settingsSelected: Boolean,
    onOpenNotices: () -> Unit = {},
    unreadCount: Int = 0,
    calendar: CalendarInfo?,
    blocks: List<CourseBlock>,
    syncError: String?,
    onSwitchTerm: (String) -> Unit = {},
    onImport: () -> Unit = {},
    initialAttachment: IncomingFile? = null,
    onAttachmentConsumed: () -> Unit = {},
) {
    val chatSessionVersion by repo.sessionVersion.collectAsState()
    var todos by remember(repo) { mutableStateOf(repo.store.loadTodos()) }
    DisposableEffect(repo) {
        val stop = repo.store.observeTodos { todos = repo.store.loadTodos() }
        onDispose { stop() }
    }
    var chatInputFocused by remember { mutableStateOf(false) }
    var openAiHistory by remember { mutableStateOf(false) }
    val keyboardVisible = androidx.compose.foundation.layout.WindowInsets.ime
        .getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    // 只采样根路由独立绘制的壁纸层，避免把含玻璃控件的主 Tab 宿主回读成采样源。
    val mainBackdrop = LocalWallpaperBackdrop.current ?: rememberSurfaceBackdrop(LocalDs.current.bg)
    Box(Modifier.fillMaxSize()) {
        ContinuousPageHost(
            targetState = tab,
            retainedKeys = MainTabKeys,
            resetKey = chatSessionVersion to accountResetVersion,
            backgroundColor = Color.Transparent,
        ) { page ->
            when (page) {
                0 -> TodayScreen(
                    repo = repo,
                    calendar = calendar,
                    blocks = blocks,
                    onOpenNotices = onOpenNotices,
                    unreadCount = unreadCount,
                    onOpenSchedule = { onTab(1) },
                    onImport = onImport,
                    onOpenServices = onOpenServices,
                    onService = onService,
                    hasImportedSchedule = repo.store.scheduleSource == "zf_term" || blocks.isNotEmpty(),
                    serviceSummary = serviceSummary,
                    onServices = onServiceConnections,
                    scheduleSource = repo.store.scheduleSource,
                )
                1 -> ScheduleScreen(
                    repo = repo,
                    calendar = calendar,
                    blocks = blocks,
                    syncError = syncError,
                    onPrevWeek = {},
                    onNextWeek = {},
                    onSwitchTerm = onSwitchTerm,
                    fullTermImported = repo.store.scheduleSource in setOf("zf_term", "cloud_import"),
                    onImport = onImport,
                )
                2 -> PowerScreen(repo, onOpenHistory = onOpenPowerHistory)
                3 -> TodoScreen(
                    repo,
                    onOpenAi = { onTab(4) },
                    onOpenAiHistory = { openAiHistory = true; onTab(4) },
                )
                4 -> androidx.compose.runtime.key(chatSessionVersion, accountResetVersion) {
                    AiChatScreen(
                        repo = repo,
                        calendar = calendar,
                        blocks = blocks,
                        todos = todos,
                        messages = aiMessages,
                        onMessagesChange = onAiMessagesChange,
                        onInputFocusChanged = { chatInputFocused = it },
                        onBack = { onTab(3) },
                        onSettings = onOpenAiService,
                        openHistory = openAiHistory,
                        onHistoryOpened = { openAiHistory = false },
                        initialAttachment = initialAttachment,
                        onAttachmentConsumed = onAttachmentConsumed,
                    )
                }
            }
        }
        if (!chatInputFocused && !keyboardVisible) com.menglimi.gdust.v2.ui.nexio.NexioBottomBar(
            selectedTab = tab,
            onTabSelected = onTab,
            onSettings = onSettings,
            settingsSelected = settingsSelected,
            backdrop = mainBackdrop,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
