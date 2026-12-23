package com.menglimi.gdust.v2

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalInspectionMode
import com.menglimi.gdust.v2.service.LocalMcpService
import com.menglimi.gdust.v2.widget.LocalWidgetTodoId
import com.menglimi.gdust.v2.widget.WidgetOpenRequest
import com.menglimi.gdust.v2.widget.WidgetRefreshScheduler
import com.menglimi.gdust.v2.data.AiChatLine
import com.menglimi.gdust.v2.ui.AppRoot
import com.menglimi.gdust.v2.ui.AppTheme
import com.menglimi.gdust.v2.ui.rememberSchoolLoginHost
import com.menglimi.gdust.v2.ui.rememberWallpaperState
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val fileOpen: FileOpenViewModel by viewModels()

    private fun receiveFileIntent(intent: Intent?) {
        if (intent?.action !in setOf(Intent.ACTION_VIEW, Intent.ACTION_SEND)) return
        fileOpen.receive(intent)
        intent?.apply {
            action = Intent.ACTION_MAIN
            data = null
            clipData = null
            removeExtra(Intent.EXTRA_STREAM)
        }
    }
    private val widgetRequest = mutableStateOf<WidgetOpenRequest?>(null)
    private val widgetRequestVersion = mutableIntStateOf(0)

    private fun receiveWidgetIntent(intent: Intent?) {
        val request = WidgetOpenRequest.fromIntent(intent) ?: return
        widgetRequest.value = request
        widgetRequestVersion.intValue++
        // 已接收后清除路由信息，旋转/进程恢复不能再次覆盖用户后来选择的 tab。
        intent?.apply {
            action = Intent.ACTION_MAIN
            data = null
            removeExtra(WidgetOpenRequest.EXTRA_TAB)
            removeExtra(WidgetOpenRequest.EXTRA_TODO_ID)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receiveFileIntent(intent)
        receiveWidgetIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (BuildConfig.PREVIEW_TARGET) {
            finish()
            return
        }
        receiveFileIntent(intent)
        receiveWidgetIntent(intent)
        enableEdgeToEdge()
        val app = application as App
        WidgetRefreshScheduler.ensureScheduled(app)
        // 精确闹钟链与 6h 兜底同样做一次幂等补排（防 WorkManager 迁移竞态 / 系统清闹钟）
        if (app.repo.store.reminderEnabled) com.menglimi.gdust.v2.work.LessonReminderWorker.schedule(app)
        if (app.repo.store.todoReminderEnabled) com.menglimi.gdust.v2.work.LessonReminderAlarms.rescheduleTodo(app, app.repo.store)
        setContent {
            // 页面状态独立保存，配置变化和小部件深链均能恢复当前目的地。
            val tab = rememberSaveable { mutableIntStateOf(widgetRequest.value?.tab ?: app.repo.store.startTab) }
            val showSettings = rememberSaveable { mutableStateOf(false) }
            // 小部件打开本机内容可走 App 已有的预览模式，不要求教务会话仍然有效。
            val loggedIn = rememberSaveable { mutableStateOf(widgetRequest.value != null) }
            val checked = rememberSaveable { mutableStateOf(false) }
            val aiMessages = androidx.compose.runtime.remember { mutableStateOf(emptyList<AiChatLine>()) }
            val incomingFileState by fileOpen.state.collectAsState()
            val inspectionMode = LocalInspectionMode.current
            // 仅真实主入口恢复本机服务；离线预览 Activity 不经过此启动路径。
            LaunchedEffect(inspectionMode) {
                if (inspectionMode || !BuildConfig.MCP_ENABLED) return@LaunchedEffect
                val enabled = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.repo.store.localMcpEnabled }
                if (enabled) LocalMcpService.start(app)
            }
            // 定位与 navigationVersion 一起下发，避免旧页面先消费请求后又被导航重建。
            val focusedTodo = rememberSaveable { mutableStateOf<Long?>(null) }
            val navigationVersion = rememberSaveable { mutableIntStateOf(0) }
            val schoolLogin = rememberSchoolLoginHost(app.repo)
            val scheduleExportReport by fileOpen.scheduleExportReport.collectAsState()
            val scope = rememberCoroutineScope()
            val scheduleExportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json"),
            ) { uri -> fileOpen.finishScheduleExport(app.repo, uri) }
            LaunchedEffect(widgetRequestVersion.intValue) {
                widgetRequest.value?.let { request ->
                    tab.intValue = request.tab
                    showSettings.value = false
                    loggedIn.value = true
                    focusedTodo.value = request.todoId
                    navigationVersion.intValue++
                    widgetRequest.value = null
                }
            }
            // 提升到 navigationVersion 之外，避免点击小部件深链进 App 时销毁重建壁纸闪黑。
            val wallpaperState = rememberWallpaperState(app.repo.store)
            CompositionLocalProvider(LocalWidgetTodoId provides focusedTodo) {
                AppTheme {
                    // 热启动从设置的子页面进入时，也清除 AppRoot 内部的临时页面状态。
                    key(navigationVersion.intValue) {
                        AppRoot(app.repo, tab = tab, showSettings = showSettings, loggedIn = loggedIn,
                            checked = checked, schoolLogin = schoolLogin, aiMessages = aiMessages,
                            fileOpenState = incomingFileState, onFileConsumed = fileOpen::consume,
                            onOpenFile = fileOpen::open,
                            onExportSchedule = {
                                scope.launch {
                                    fileOpen.prepareScheduleExport(app.repo) { scheduleExportLauncher.launch(it) }
                                }
                            },
                            scheduleExportReport = scheduleExportReport,
                            onDismissScheduleExportReport = fileOpen::dismissScheduleExportReport,
                            wallpaperState = wallpaperState)
                    }
                }
            }
        }
    }
}
