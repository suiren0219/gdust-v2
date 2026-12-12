package com.menglimi.gdust.v2.debug

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.datastore.preferences.core.emptyPreferences
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.compose
import com.google.gson.Gson
import com.menglimi.gdust.v2.data.CalendarInfo
import com.menglimi.gdust.v2.data.ChxCourse
import com.menglimi.gdust.v2.data.ChxCourseOverview
import com.menglimi.gdust.v2.data.ChxCourseProgress
import com.menglimi.gdust.v2.data.CourseBlock
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.data.Store
import com.menglimi.gdust.v2.data.Todo
import com.menglimi.gdust.v2.data.TodoKind
import com.menglimi.gdust.v2.data.PowerDetail
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.scaffold.Scaffold as NexioScaffold
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.menglimi.gdust.v2.ui.AppMaterialStyle
import com.menglimi.gdust.v2.ui.CardAppearanceConfig
import com.menglimi.gdust.v2.ui.CardRefractionLevel
import com.menglimi.gdust.v2.ui.CardTextColorMode
import com.menglimi.gdust.v2.ui.LocalCardAppearance
import com.menglimi.gdust.v2.ui.AppThemeMode
import com.menglimi.gdust.v2.ui.AppWallpaperBackground
import com.menglimi.gdust.v2.ui.AppWallpaperLayer
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.NexioAppTheme
import com.menglimi.gdust.v2.ui.NexioPageScaffold
import com.menglimi.gdust.v2.ui.WallpaperState
import com.menglimi.gdust.v2.ui.rememberAppBackdrop
import com.menglimi.gdust.v2.ui.nexio.NexioBottomBar
import com.menglimi.gdust.v2.ui.schedule.ScheduleScreen
import com.menglimi.gdust.v2.ui.screens.AboutScreen
import com.menglimi.gdust.v2.ui.AppCard
import com.haooz.nexioui.text.NexioText as Text
import com.menglimi.gdust.v2.ui.screens.ChxCoursesScreen
import com.menglimi.gdust.v2.ui.screens.ChxEntryScreen
import com.menglimi.gdust.v2.ui.screens.chxCoursesDemoOverview
import com.menglimi.gdust.v2.ui.screens.PageTitle
import com.menglimi.gdust.v2.ui.screens.SectionHeader
import com.menglimi.gdust.v2.ui.screens.nexioPagePadding
import com.menglimi.gdust.v2.ui.screens.AiChatLine
import com.menglimi.gdust.v2.ui.screens.AiChatScreen
import com.menglimi.gdust.v2.ui.screens.AiServiceSettingsScreen
import com.menglimi.gdust.v2.ui.screens.LoginScreen
import com.menglimi.gdust.v2.ui.screens.CampusService
import com.menglimi.gdust.v2.ui.screens.CampusServicesScreen
import com.menglimi.gdust.v2.ui.screens.NoticeScreen
import com.menglimi.gdust.v2.data.Notice
import com.menglimi.gdust.v2.data.NoticeSource
import com.menglimi.gdust.v2.data.readId
import com.menglimi.gdust.v2.ui.screens.PermissionSettingsScreen
import com.menglimi.gdust.v2.ui.screens.PowerHistoryScreen
import com.menglimi.gdust.v2.ui.screens.ProfileScreen
import com.menglimi.gdust.v2.ui.screens.SettingsScreen
import com.menglimi.gdust.v2.ui.screens.TodayScreen
import com.menglimi.gdust.v2.ui.screens.TermImportScreen
import com.menglimi.gdust.v2.ui.screens.TodoScreen
import com.menglimi.gdust.v2.ui.screens.WidgetPreviewScreen
import com.menglimi.gdust.v2.widget.PowerWidget
import com.menglimi.gdust.v2.widget.ScheduleWidget
import com.menglimi.gdust.v2.widget.TodoWidget
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID

/** 仅 debug 的本机视觉入口；不借用 App.repo，不启动登录、同步或后台任务。 */
class CZeroPreviewActivity : ComponentActivity() {
    private lateinit var previewContext: PreviewContext
    private lateinit var repo: Repository
    private var request by mutableStateOf(PreviewRequest())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        previewContext = PreviewContext(this)
        request = PreviewRequest.from(intent).copy(revision = savedInstanceState?.getInt("preview_revision") ?: 0)
        seedPreview(previewContext, reset = savedInstanceState == null)
        previewContext.setAppearance(request, savedInstanceState)
        repo = Repository(previewContext)
        setContent {
            CompositionLocalProvider(LocalContext provides previewContext) {
                key(
                    request.revision, request.screen, request.kind, request.shape,
                    request.width, request.height, request.section,
                    request.material.key, request.cardAppearance, request.theme.key, request.wallpaper,
                ) {
                    NexioAppTheme {
                        val wallpaper = remember(request.wallpaper) {
                            WallpaperState(
                                bitmap = when (request.wallpaper) {
                                    "demo" -> contrastPreviewWallpaper()
                                    "calm" -> calmPreviewWallpaper()
                                    else -> null
                                },
                                blur = 0f,
                                dim = 0f,
                                error = null,
                                choose = {},
                                clear = {},
                                setBlur = {},
                                setDim = {},
                            )
                        }
                        AppWallpaperBackground(wallpaper) { PreviewPages(repo, request) }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("preview_revision", request.revision)
        previewContext.saveAppearance(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // adb 热启动也重新装载 fixture；旋转/深浅色重建则保留本次交互。
        val nextRequest = PreviewRequest.from(intent).copy(revision = request.revision + 1)
        seedPreview(previewContext, reset = true)
        previewContext.setAppearance(nextRequest)
        repo = Repository(previewContext)
        request = nextRequest
    }
}

/** Store、Repository 及 WidgetDataSource 的 applicationContext 路径都留在隔离区。 */
private class PreviewContext(base: Context) : ContextWrapper(base) {
    private val cache by lazy {
        PreviewAppearancePreferences(super.getSharedPreferences("czero_preview_gdust_cache", MODE_PRIVATE))
    }

    override fun getApplicationContext(): Context = this

    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
        if (name == "gdust_cache") cache else super.getSharedPreferences("czero_preview_$name", mode)

    fun setAppearance(request: PreviewRequest, restored: Bundle? = null) {
        val appearance = request.cardAppearance
        cache.edit()
            .putString("ui_style", restored?.getString("preview_material") ?: request.material.key)
            .putString("theme_mode", restored?.getString("preview_theme") ?: request.theme.key)
            .putBoolean("monet_enabled", restored?.getBoolean("preview_monet", request.monet) ?: request.monet)
            .putString("card_refraction", restored?.getString("preview_card_refraction") ?: appearance.refraction.key)
            .putBoolean("card_edge_rim", restored?.getBoolean("preview_card_edge_rim", appearance.edgeRim) ?: appearance.edgeRim)
            .putFloat("card_blur_px", restored?.getFloat("preview_card_blur_px", appearance.cardBlurPx) ?: appearance.cardBlurPx)
            .putFloat("card_surface_alpha", restored?.getFloat("preview_card_surface_alpha", appearance.cardSurfaceAlpha) ?: appearance.cardSurfaceAlpha)
            .putString("card_text_color", restored?.getString("preview_card_text_color") ?: appearance.courseTextColor.key)
            .apply()
    }

    fun saveAppearance(outState: Bundle) {
        outState.putString("preview_material", cache.getString("ui_style", AppMaterialStyle.SOFT.key))
        outState.putString("preview_theme", cache.getString("theme_mode", AppThemeMode.SYSTEM.key))
        outState.putBoolean("preview_monet", cache.getBoolean("monet_enabled", false))
        outState.putString("preview_card_refraction", cache.getString("card_refraction", CardRefractionLevel.DEFAULT.key))
        outState.putBoolean("preview_card_edge_rim", cache.getBoolean("card_edge_rim", true))
        outState.putFloat("preview_card_blur_px", cache.getFloat("card_blur_px", CardAppearanceConfig.DEFAULT_CARD_BLUR_PX))
        outState.putFloat("preview_card_surface_alpha", cache.getFloat("card_surface_alpha", CardAppearanceConfig.DEFAULT_CARD_SURFACE_ALPHA))
        outState.putString("preview_card_text_color", cache.getString("card_text_color", CardTextColorMode.COLORFUL.key))
    }
}

/** 仅外观键留在内存；fixture 仍使用原有隔离缓存，生产主题和设置监听同一个偏好入口。 */
private class PreviewAppearancePreferences(private val delegate: SharedPreferences) : SharedPreferences by delegate {
    private val defaults = mapOf<String, Any>(
        "ui_style" to AppMaterialStyle.SOFT.key,
        "theme_mode" to AppThemeMode.SYSTEM.key,
        "monet_enabled" to false,
        "card_refraction" to CardRefractionLevel.DEFAULT.key,
        "card_edge_rim" to true,
        "card_blur_px" to CardAppearanceConfig.DEFAULT_CARD_BLUR_PX,
        "card_surface_alpha" to CardAppearanceConfig.DEFAULT_CARD_SURFACE_ALPHA,
        "card_text_color" to CardTextColorMode.COLORFUL.key,
    )
    private val values = defaults.toMutableMap()
    private val listeners = mutableSetOf<SharedPreferences.OnSharedPreferenceChangeListener>()

    override fun getString(key: String, defValue: String?): String? =
        if (key in defaults) values[key] as? String ?: defValue else delegate.getString(key, defValue)

    override fun getBoolean(key: String, defValue: Boolean): Boolean =
        if (key in defaults) values[key] as? Boolean ?: defValue else delegate.getBoolean(key, defValue)

    override fun getFloat(key: String, defValue: Float): Float =
        if (key in defaults) values[key] as? Float ?: defValue else delegate.getFloat(key, defValue)

    override fun contains(key: String): Boolean = key in defaults || delegate.contains(key)

    override fun getAll(): MutableMap<String, *> {
        val all = delegate.all.toMutableMap()
        all.putAll((this@PreviewAppearancePreferences).values)
        return all
    }

    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        listeners += listener
        delegate.registerOnSharedPreferenceChangeListener(listener)
    }

    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        listeners -= listener
        delegate.unregisterOnSharedPreferenceChangeListener(listener)
    }

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val editor = delegate.edit()
        private val pending = mutableMapOf<String, Any>()

        override fun putString(key: String, value: String?): SharedPreferences.Editor = apply {
            if (key in defaults) pending[key] = value ?: defaults.getValue(key) else editor.putString(key, value)
        }
        override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor = apply {
            if (key in defaults) pending[key] = value else editor.putBoolean(key, value)
        }
        override fun putStringSet(key: String, value: MutableSet<String>?): SharedPreferences.Editor = apply {
            editor.putStringSet(key, value)
        }
        override fun putInt(key: String, value: Int): SharedPreferences.Editor = apply { editor.putInt(key, value) }
        override fun putLong(key: String, value: Long): SharedPreferences.Editor = apply { editor.putLong(key, value) }
        override fun putFloat(key: String, value: Float): SharedPreferences.Editor = apply {
            if (key in defaults) pending[key] = value else editor.putFloat(key, value)
        }
        override fun remove(key: String): SharedPreferences.Editor = apply {
            if (key in defaults) pending[key] = defaults.getValue(key) else editor.remove(key)
        }
        override fun clear(): SharedPreferences.Editor = apply {
            editor.clear()
            pending.putAll(defaults)
        }
        private fun publish() {
            val changed = pending.filter { (key, value) -> values[key] != value }.keys
            values.putAll(pending)
            pending.clear()
            changed.forEach { key ->
                listeners.toList().forEach { it.onSharedPreferenceChanged(this@PreviewAppearancePreferences, key) }
            }
        }
        override fun commit(): Boolean {
            publish()
            return editor.commit()
        }
        override fun apply() {
            publish()
            editor.apply()
        }
    }
}

private val mainPages = listOf("today", "schedule", "power", "todo")
private val previewPages = mainPages + listOf("history", "widgets", "settings", "appearance_editor", "permission_settings", "profile", "about", "widget_render", "term_import", "identity", "identity_pending", "birthday", "desktop", "learning_result", "schedule_loading", "services", "service_status", "chx_entry", "chx_courses", "notices", "ai", "ai_settings", "login", "surfaces")

/** Intent：screen/route；material 支持全部 AppMaterialStyle；card_* 光学参数仅驻留隔离内存，主题默认 SYSTEM。 */
private data class PreviewRequest(
    val screen: String = "today",
    val kind: String = "schedule",
    val shape: String = "wide",
    val width: Int = 0,
    val height: Int = 0,
    val section: String? = null,
    val material: AppMaterialStyle = AppMaterialStyle.SOFT,
    val cardAppearance: CardAppearanceConfig = CardAppearanceConfig(style = material),
    val theme: AppThemeMode = AppThemeMode.SYSTEM,
    val monet: Boolean = false,
    val wallpaper: String = "none",
    val revision: Int = 0,
) {
    companion object {
        fun from(intent: Intent): PreviewRequest {
            val route = (intent.getStringExtra("screen") ?: intent.getStringExtra("route"))?.lowercase(Locale.ROOT)
            val material = AppMaterialStyle.fromKey(intent.getStringExtra("material"))
            val defaults = CardAppearanceConfig.presetDefaults(material)
            fun boundedFloat(key: String, default: Float, min: Float, max: Float): Float =
                intent.getFloatExtra(key, default).takeIf { it.isFinite() }?.coerceIn(min, max) ?: default
            return PreviewRequest(
                screen = when (route) {
                    "cards" -> "surfaces"
                    else -> route?.takeIf { it in previewPages } ?: "today"
                },
                kind = intent.getStringExtra("kind")?.lowercase(Locale.ROOT)
                    ?.takeIf { it in listOf("schedule", "power", "todo") } ?: "schedule",
                shape = intent.getStringExtra("shape")?.lowercase(Locale.ROOT)
                    ?.takeIf { it in listOf("wide", "medium", "tall", "row") } ?: "wide",
                width = intent.getIntExtra("width", 0).takeIf { it in 57..420 } ?: 0,
                height = intent.getIntExtra("height", 0).takeIf { it in 48..600 } ?: 0,
                section = intent.getStringExtra("open_section") ?: intent.getStringExtra("section"),
                material = material,
                cardAppearance = CardAppearanceConfig(
                    style = material,
                    refraction = intent.getStringExtra("card_refraction")?.let { CardRefractionLevel.fromKey(it) } ?: defaults.refraction,
                    edgeRim = intent.getBooleanExtra("card_edge_rim", defaults.edgeRim),
                    cardBlurPx = boundedFloat("card_blur_px", defaults.cardBlurPx,
                        CardAppearanceConfig.MIN_CARD_BLUR_PX, CardAppearanceConfig.MAX_CARD_BLUR_PX),
                    cardSurfaceAlpha = boundedFloat("card_surface_alpha", defaults.cardSurfaceAlpha,
                        CardAppearanceConfig.MIN_CARD_SURFACE_ALPHA, CardAppearanceConfig.MAX_CARD_SURFACE_ALPHA),
                    courseTextColor = CardTextColorMode.fromKey(intent.getStringExtra("card_text_color")),
                ),
                theme = (intent.getStringExtra("theme") ?: intent.getStringExtra("theme_mode"))?.let {
                    AppThemeMode.fromKey(it)
                } ?: if (intent.hasExtra("dark")) {
                    if (intent.getBooleanExtra("dark", false)) AppThemeMode.DARK else AppThemeMode.LIGHT
                } else AppThemeMode.SYSTEM,
                monet = intent.getBooleanExtra("monet", false),
                wallpaper = when (intent.getStringExtra("wallpaper")?.lowercase(Locale.ROOT)) {
                    "demo", "contrast" -> "demo"
                    "calm" -> "calm"
                    else -> "none"
                },
            )
        }
    }
}

/** 固定黑白棋盘及彩色条带；仅在内存绘制，不读取文件、URI、系统壁纸或网络。 */
private fun contrastPreviewWallpaper() = Bitmap.createBitmap(512, 1024, Bitmap.Config.ARGB_8888).apply {
    val canvas = Canvas(this)
    val paint = Paint()
    for (row in 0 until 16) {
        for (column in 0 until 8) {
            paint.color = if ((row + column) % 2 == 0) android.graphics.Color.WHITE else android.graphics.Color.BLACK
            canvas.drawRect(column * 64f, row * 64f, (column + 1) * 64f, (row + 1) * 64f, paint)
        }
    }
    paint.color = android.graphics.Color.CYAN
    canvas.drawRect(96f, 0f, 120f, 1024f, paint)
    paint.color = android.graphics.Color.MAGENTA
    canvas.drawRect(384f, 0f, 408f, 1024f, paint)
}.asImageBitmap()

/** 柔和山景只用于交付预览；与诊断棋盘一样在内存绘制，不读取外部资源。 */
private fun calmPreviewWallpaper() = Bitmap.createBitmap(512, 1024, Bitmap.Config.ARGB_8888).apply {
    val canvas = Canvas(this)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.drawColor(android.graphics.Color.rgb(168, 185, 190))
    paint.color = android.graphics.Color.rgb(222, 213, 189)
    canvas.drawCircle(376f, 192f, 72f, paint)
    listOf(
        android.graphics.Color.rgb(137, 160, 163) to 420f,
        android.graphics.Color.rgb(107, 136, 143) to 610f,
        android.graphics.Color.rgb(75, 111, 121) to 810f,
    ).forEachIndexed { index, (color, top) ->
        val path = android.graphics.Path().apply {
            moveTo(-32f, top)
            cubicTo(112f, top - 150f + index * 30f, 262f, top + 100f, 544f, top - 56f)
            lineTo(544f, 1024f)
            lineTo(-32f, 1024f)
            close()
        }
        paint.color = color
        canvas.drawPath(path, paint)
    }
}.asImageBitmap()

@Composable
private fun PreviewPages(repo: Repository, request: PreviewRequest) {
    val context = LocalContext.current
    val store = repo.store
    var screen by rememberSaveable(request.revision, request.screen) { mutableStateOf(request.screen) }
    var tab by rememberSaveable(request.revision, request.screen) {
        mutableStateOf(mainPages.indexOf(request.screen).coerceAtLeast(0))
    }
    val openSection = rememberSaveable(request.revision, request.section) { mutableStateOf(request.section) }
    val settingsCategory = rememberSaveable(request.revision, request.screen, request.section) {
        mutableStateOf<String?>(when {
            request.screen == "service_status" -> "账号与服务"
            // SettingsScreen 已接收展开键；离线模式是否开放画廊仍由生产页面决定。
            request.screen == "settings" && request.section == "material" -> "外观与数据"
            else -> null
        })
    }
    var aiMessages by remember { mutableStateOf<List<AiChatLine>>(emptyList()) }
    var chatInputFocused by remember { mutableStateOf(false) }
    var noticeSource by remember { mutableStateOf(NoticeSource.ACADEMIC) }
    var noticeReadIds by remember { mutableStateOf(emptySet<String>()) }
    val previewNotices = remember {
        val now = System.currentTimeMillis()
        listOf(
            Notice("关于期末考试安排的通知（示例）", "https://example.invalid/exams",
                "考试通知", "教务处（示例）", now),
            Notice("下学期选课与课程安排说明（示例）", "https://example.invalid/courses",
                "教务通知", "教务处（示例）", now - 86_400_000L),
            Notice("校园学习空间开放时间调整（示例）", "https://example.invalid/campus",
                "校园通知", "图书馆（示例）", now - 172_800_000L),
        )
    }
    val calendar = remember(repo) { store.loadCalendar() }
    val blocks = remember(repo) { store.loadBlocks() }
    val offlineAction: () -> Unit = {
        Toast.makeText(context, "此入口仅验收本机页面", Toast.LENGTH_SHORT).show()
    }
    val back: () -> Unit = {
        screen = when (screen) {
            "history" -> "power"
            "service_status", "chx_entry", "chx_courses", "services" -> "settings"
            "settings" -> mainPages[tab]
            else -> "settings"
        }
        mainPages.indexOf(screen).takeIf { it >= 0 }?.let { tab = it }
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val result = runCatching {
                checkNotNull(context.contentResolver.openOutputStream(uri)) { "无法打开文件" }
                    .bufferedWriter().use { it.write(store.exportBackup()) }
            }
            Toast.makeText(context, if (result.isSuccess) "已导出本机预览数据" else "导出失败", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler(enabled = screen !in mainPages, onBack = back)
    val previewBackdrop = rememberAppBackdrop(LocalDs.current.bg)
    CompositionLocalProvider(
        LocalOverlayDialogBackdrop provides previewBackdrop,
    ) {
        NexioScaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().layerBackdrop(previewBackdrop)) {
                    AppWallpaperLayer()
                    key(screen) {
            when (screen) {
                "today" -> TodayScreen(
                    repo = repo,
                    calendar = calendar,
                    blocks = blocks,
                    onOpenNotices = offlineAction,
                    onOpenSchedule = { tab = 1; screen = "schedule" },
                    onImport = offlineAction,
                    onOpenServices = { screen = "services" },
                    onService = { service ->
                        when (service) {
                            CampusService.TODO -> { tab = 3; screen = "todo" }
                            CampusService.POWER -> { tab = 2; screen = "power" }
                            else -> offlineAction()
                        }
                    },
                    hasImportedSchedule = true,
                    serviceSummary = "离线演示 · 门户、教务与学习通状态均为本机假数据",
                    onServices = { settingsCategory.value = "账号与服务"; screen = "service_status" },
                )
                "schedule" -> ScheduleScreen(
                    repo = repo,
                    calendar = calendar,
                    blocks = blocks,
                    syncError = null,
                    onPrevWeek = {},
                    onNextWeek = {},
                    onSwitchTerm = { offlineAction() },
                    onImport = offlineAction,
                )
                "power" -> OfflinePowerPreview(onBack = { tab = 0; screen = "today" }, onAction = offlineAction)
                "todo" -> TodoScreen(repo, onOpenAi = { screen = "ai" })
                "service_status" -> {
                    SettingsScreen(
                        repo = repo,
                        syncError = null,
                        onSync = offlineAction,
                        onWebImport = offlineAction,
                        onReminder = offlineAction,
                        onChxNotifications = offlineAction,
                        onChxEntry = { screen = "chx_entry" },
                        onProfile = offlineAction,
                        onAbout = { screen = "about" },
                        onPermissions = { screen = "permission_settings" },
                        onExportBackup = exportLauncher,
                        onImportBackup = { offlineAction() },
                        onLogout = offlineAction,
                        onBack = back,
                        loggedIn = false,
                        chxSessionSaved = false,
                        openSection = openSection,
                        category = settingsCategory,
                        onReconnectService = { offlineAction() },
                        offlinePreview = true,
                        onGrades = offlineAction,
                        onChxCourses = { screen = "chx_courses" },
                        onSchoolNotices = offlineAction,
                        onFiveEducation = offlineAction,
                    )
                }
                "chx_entry" -> ChxEntryScreen(
                    repo = repo,
                    onBack = back,
                    onCourses = { screen = "chx_courses" },
                    onConnect = { offlineAction() },
                    onNotifications = { offlineAction() },
                    offlinePreview = true,
                )
                "chx_courses" -> ChxCoursesScreen(
                    repo = repo,
                    onBack = back,
                    onLogin = { offlineAction() },
                    onOpenCourse = { offlineAction() },
                    offlineOverview = remember { chxCoursesDemoOverview() },
                )
                "services" -> CampusServicesScreen(false, "", { screen = "login" }, { offlineAction() }, back)
                "login" -> LoginScreen(repo, offlineAction, { screen = "settings" }, { screen = "today" }, offlineAction)
                "notices" -> NoticeScreen(
                    repo, previewNotices, false, null, noticeReadIds, previewNotices.first().time,
                    { selected -> noticeReadIds = noticeReadIds + selected.map { it.readId } },
                    back, offlineAction, noticeSource, { noticeSource = it },
                    offlinePreview = true,
                )
                "ai" -> AiChatScreen(
                    repo, calendar, blocks, store.loadTodos(), aiMessages, { aiMessages = it }, { chatInputFocused = it }, back,
                    { screen = "ai_settings" },
                    offlinePreview = true,
                )
                "ai_settings" -> AiServiceSettingsScreen(repo, back, { screen = "notices" }, offlinePreview = true)
                "history" -> PowerHistoryScreen(repo, onBack = back)
                "widgets" -> WidgetPreviewScreen(onBack = back)
                "identity", "identity_pending" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    com.menglimi.gdust.v2.ui.screens.AccountIdentityContent(
                        name = "示例同学", account = "demo-0001",
                        state = if (screen == "identity") com.menglimi.gdust.v2.data.AccountLoginState.VALID
                            else com.menglimi.gdust.v2.data.AccountLoginState.UNAVAILABLE,
                        canVerify = true, onVerify = offlineAction, onOpenProfile = { screen = "profile" },
                    )
                }
                "birthday" -> com.menglimi.gdust.v2.ui.screens.BirthdayDialog(onDismiss = back)
                "desktop" -> com.menglimi.gdust.v2.ui.screens.DesktopAppearanceScreen(onBack = back)
                "appearance_editor" -> {
                    val appearance = com.menglimi.gdust.v2.ui.rememberAppAppearance().value
                    com.menglimi.gdust.v2.ui.screens.CardAppearanceScreen(
                        config = appearance.cardAppearance,
                        wallpaperState = com.menglimi.gdust.v2.ui.LocalWallpaperState.current,
                        monetEnabled = appearance.monetEnabled,
                        onUpdate = { com.menglimi.gdust.v2.ui.persistCardAppearanceConfig(context, it) },
                        onReset = { com.menglimi.gdust.v2.ui.resetCardAppearanceConfig(context) },
                        onBack = back,
                        onOpenWallpaper = {
                            settingsCategory.value = "外观与数据"
                            openSection.value = "wallpaper"
                            screen = "settings"
                        },
                    )
                }
                "learning_result" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    com.menglimi.gdust.v2.ui.screens.ChxSyncResult(
                        "部分完成：检查了 12 门课（42 门读取失败：\n22 门：课程跳转暂不支持\n19 门：作业列表结构无法识别\n1 门：请求未完成），新增 3 条、更新 5 条，未交 6 条", false)
                }
                "profile" -> ProfileScreen(repo, onBack = back)
                "about" -> AboutScreen(repo, onBack = back)
                "permission_settings" -> PermissionSettingsScreen(onBack = back)
                "surfaces" -> OfflineCardPreview(request, onBack = back)
                "widget_render" -> RealWidgetPreview(request.kind, request.shape, request.width, request.height)
                "term_import" -> TermImportScreen(repo, onBack = back, onImported = { _, _ -> offlineAction() })
                "schedule_loading" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    com.menglimi.gdust.v2.ui.screens.ScheduleLoadingCard(
                        "读取学期课表", "动画预览 · 正在读取所选学期的课程与周次。", onCancel = back)
                }
                "settings" -> SettingsScreen(
                    repo = repo,
                    category = settingsCategory,
                    syncError = null,
                    onSync = offlineAction,
                    onWebImport = offlineAction,
                    onReminder = offlineAction,
                    onTodoReminder = offlineAction,
                    onChxNotifications = offlineAction,
                    onChxEntry = offlineAction,
                    onReconnectService = { offlineAction() },
                    onProfile = { screen = "profile" },
                    onAbout = { screen = "about" },
                    onPermissions = { screen = "permission_settings" },
                    onExportBackup = exportLauncher,
                    // 不把外部备份中的水电绑定或会话带进视觉 fixture。
                    onImportBackup = { offlineAction() },
                    onLogout = offlineAction,
                    onBack = back,
                    loggedIn = false,
                    chxSessionSaved = false,
                    openSection = openSection,
                    onGrades = offlineAction,
                    onChxCourses = offlineAction,
                    onSchoolNotices = { screen = "notices" },
                    onOpenAiService = { screen = "ai_settings" },
                    onFiveEducation = offlineAction,
                    offlinePreview = true,
                )
            }
        }
                }
        if ((screen in mainPages || screen == "ai") && !chatInputFocused) {
            NexioBottomBar(
                selectedTab = if (screen == "ai") 4 else tab,
                onTabSelected = { tab = it; screen = mainPages[it] },
                onSettings = { screen = "settings" },
                backdrop = previewBackdrop,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
            }
        }
    }
}

@Composable
private fun OfflineCardPreview(request: PreviewRequest, onBack: () -> Unit) {
    val ds = LocalDs.current
    val appearance = LocalCardAppearance.current
    var clicks by rememberSaveable { mutableStateOf(0) }
    NexioPageScaffold(title = "离线卡片预览", onBack = onBack) { contentPadding, _, _ ->
        Column(
            modifier = Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(horizontal = nexioPagePadding()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "${appearance.style.key} · ${if (ds.isDark) "DARK" else "LIGHT"} · ${request.wallpaper}\n" +
                    "折射 ${appearance.refraction.key} · 边光 ${appearance.edgeRim} · 模糊 ${appearance.cardBlurPx}px\n" +
                    "底衬 ${appearance.cardSurfaceAlpha} · 文字 ${appearance.courseTextColor.key}",
                fontSize = 13.sp,
                color = ds.sub,
                modifier = Modifier.background(ds.bg).padding(8.dp),
            )
            listOf(
                Triple("宽卡 · 2:1", 340.dp, 2f),
                Triple("方卡 · 1:1", 200.dp, 1f),
                Triple("高卡 · 1:2", 160.dp, 0.5f),
            ).forEach { (label, maxWidth, ratio) ->
                AppCard(
                    modifier = Modifier.widthIn(max = maxWidth).fillMaxWidth().aspectRatio(ratio),
                    insideMargin = PaddingValues(16.dp),
                ) {
                    Text(label, fontSize = 17.sp, color = ds.text)
                    Text("46.8", fontSize = 34.sp, color = ds.text, modifier = Modifier.padding(top = 8.dp))
                    Text("本机合成读数 · 长标题与多行说明的可读性检查", fontSize = 13.sp, color = ds.sub)
                }
            }
            AppCard(
                modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(2f),
                cornerRadius = 28.dp,
                insideMargin = PaddingValues(16.dp),
                onClick = { clicks++ },
            ) {
                Text("自定义圆角 · 28dp", fontSize = 17.sp, color = ds.text)
                Text("已点击 $clicks 次", fontSize = 22.sp, color = ds.text, modifier = Modifier.padding(top = 8.dp))
                Text("点击检查计数更新与自定义圆角裁切。", fontSize = 13.sp, color = ds.sub)
            }
        }
    }
}

@Composable
private fun OfflinePowerPreview(onBack: () -> Unit, onAction: () -> Unit) {
    val ds = LocalDs.current
    Column(
        Modifier
            .fillMaxSize()
            .background(ds.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = nexioPagePadding(), vertical = 24.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
    ) {
        PageTitle(title = "宿舍电量预览", onBack = onBack)
        AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
            Text("离线安全预览，不读取真实宿舍绑定、电量数据或网络服务。", fontSize = 13.sp, color = ds.sub)
            Text("示例余量", fontSize = 13.sp, color = ds.sub, modifier = Modifier.padding(top = 16.dp))
            Text("-- 度", fontSize = 34.sp, color = ds.text)
            Text("这是纯本机占位页面。", fontSize = 13.sp, color = ds.sub)
        }
        SectionHeader("离线操作")
        AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp), onClick = onAction) {
            Text("本地预览操作", fontSize = 15.sp, color = ds.text)
        }
    }
}

/** 直接走生产 Glance 布局，默认假 widget ID + 内存 state，不申请 launcher 绑定。 */
@Composable
private fun RealWidgetPreview(kind: String, shape: String, width: Int, height: Int) {
    val context = LocalContext.current
    val size = remember(shape, width, height) {
        if (width > 0 && height > 0) DpSize(width.dp, height.dp)
        else when (shape) {
            "medium" -> DpSize(180.dp, 180.dp)
            "tall" -> DpSize(96.dp, 192.dp)
            "row" -> DpSize(340.dp, 74.dp)
            else -> DpSize(340.dp, 170.dp)
        }
    }
    var remoteViews by remember(context, kind, size) { mutableStateOf<RemoteViews?>(null) }
    LaunchedEffect(context, kind, size) {
        val widget: GlanceAppWidget = when (kind) {
            "power" -> PowerWidget()
            "todo" -> TodoWidget()
            else -> ScheduleWidget()
        }
        remoteViews = widget.compose(context = context, size = size, state = emptyPreferences())
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        remoteViews?.let { views ->
            AndroidView(
                modifier = Modifier.size(size.width, size.height),
                factory = { isolated ->
                    // RemoteViews 中的生产 PendingIntent 不能发给原应用或 widget receiver。
                    object : FrameLayout(isolated) {
                        override fun onInterceptTouchEvent(event: MotionEvent): Boolean = true
                        override fun onTouchEvent(event: MotionEvent): Boolean = true
                    }.apply {
                        addView(views.apply(isolated, this), FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT,
                        ))
                    }
                },
            )
        }
    }
}

/** 每次显式启动重置 fixture；日期跨周仍正确，绝不读写真实缓存或写任何安全凭据。 */
private fun seedPreview(context: Context, reset: Boolean) {
    val today = LocalDate.now()
    val cache = context.getSharedPreferences("gdust_cache", Context.MODE_PRIVATE)
    if (!reset && cache.getString("czero_seed_date", null) == today.toString()) return
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val termStart = monday.minusWeeks(7)
    val calendar = CalendarInfo(
        week = 8,
        allWeek = 20,
        startDate = termStart.toString(),
        year = today.year.toString(),
        semester = if (today.monthValue >= 8) "3" else "12",
    )
    val shortNames = listOf("高等数学", "大学英语", "数据结构", "体育", "线性代数")
    val dates = ((0L..4L).map(monday::plusDays) + today + today.plusDays(1)).distinct().sorted()
    val blocks = dates.flatMap { date ->
        val week = (ChronoUnit.DAYS.between(termStart, date) / 7).toInt() + 1
        listOf(
            CourseBlock(week, date.dayOfWeek.value, 1, 2, shortNames[(date.dayOfWeek.value - 1) % shortNames.size],
                "博学楼 A203", "陈老师", date.toString()),
            CourseBlock(week, date.dayOfWeek.value, 5, 7, "面向对象程序设计与软件工程综合实践（项目实验）",
                "信息工程实验中心 B502", "林老师", date.toString()),
            CourseBlock(week, date.dayOfWeek.value, 9, 10, "自习", "图书馆 302", "", date.toString()),
        )
    }
    val zone = ZoneId.systemDefault()
    fun due(days: Long, hour: Int) = today.plusDays(days).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    val todos = listOf(
        Todo(101, "完成第三章习题并整理错题", false, TodoKind.HOMEWORK, "高等数学", due(-1, 20)),
        Todo(102, "提交小组项目设计报告与原型，检查长标题换行和截止时间展示", false,
            TodoKind.HOMEWORK, "面向对象程序设计与软件工程综合实践", due(0, 23)),
        Todo(103, "英语听力测验", false, TodoKind.EXAM, "大学英语", due(0, 19)),
        Todo(104, "复习树与图，完成算法复杂度分析", false, TodoKind.HOMEWORK, "数据结构", due(1, 18)),
        Todo(105, "归还图书", false),
        Todo(106, "提交实验一报告", true, TodoKind.HOMEWORK, "程序设计", due(-2, 18)),
        Todo(107, "整理本周笔记", true, dueAt = due(0, 12)),
    )
    // 30 个本地自然日的逐小时采样，包含充值上跳；最后一个点固定为 46.8 度。
    val now = System.currentTimeMillis()
    val firstSample = today.minusDays(29).atStartOfDay(zone).toInstant().toEpochMilli()
    val times = generateSequence(firstSample) { it + 3_600_000L }.takeWhile { it < now }.toList() + now
    val rechargeAt = today.minusDays(9).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    val samples = times.map { time ->
        val elapsedHours = (now - time) / 3_600_000.0
        val odd = 46.8 + elapsedHours * 0.13 - if (time < rechargeAt) 40.0 else 0.0
        Store.Sample(time, kotlin.math.round(odd * 10.0) / 10.0)
    }
    // 清理的对象已经过 PreviewContext 加前缀；安全存储从不 seed/clear。
    cache.edit().clear()
        .putString("czero_seed_date", today.toString())
        .putString("samples", Gson().toJson(samples))
        .putBoolean("auto_sync", false)
        .putBoolean("reminder_enabled", false)
        .putBoolean("todo_reminder_enabled", false)
        .putFloat("warn_th", 20f)
        .putInt("widget_power_range", 7)
        .apply()
    Store(context).apply {
        saveCalendar(calendar)
        saveBlocks(blocks, source = "portal_week")
        updateTodos { todos }
    }
    context.getSharedPreferences("gdust_power", Context.MODE_PRIVATE).edit().clear()
        .putFloat("prev_odd", 46.8f)
        .putString("account", "preview-account")
        .putInt("code", 1)
        .putString("verify", "preview-binding")
        .putString("cached_binding", Gson().toJson(listOf("preview-account", 1, "preview-binding")).toByteArray()
            .let { bytes -> java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
                .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) } })
        .putString("cached_detail", Gson().toJson(PowerDetail(46.8, 2.1, emptyList(), 20.0, 100.0)))
        .putString("name", "松山湖校区 · 6 栋 502")
        .putLong("last_sample", now)
        .apply()
}
