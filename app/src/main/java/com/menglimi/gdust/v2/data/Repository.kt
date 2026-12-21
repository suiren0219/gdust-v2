package com.menglimi.gdust.v2.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import okhttp3.HttpUrl.Companion.toHttpUrl

internal data class AutomaticMaintenanceMirror(val generation: String?, val scheduledAt: Long?)

internal const val AUTOMATIC_MAINTENANCE_GENERATION_TAG_PREFIX = "gdust_maintenance_generation:"

internal fun automaticMaintenanceGenerationTag(generation: String): String =
    "$AUTOMATIC_MAINTENANCE_GENERATION_TAG_PREFIX$generation"

internal fun automaticMaintenanceGenerationFromTags(tags: Set<String>): String? = tags
    .firstOrNull { it.startsWith(AUTOMATIC_MAINTENANCE_GENERATION_TAG_PREFIX) }
    ?.removePrefix(AUTOMATIC_MAINTENANCE_GENERATION_TAG_PREFIX)
    ?.takeIf { it.isNotBlank() }

internal fun automaticMaintenanceMirror(generation: String?, scheduledAt: Long): AutomaticMaintenanceMirror =
    AutomaticMaintenanceMirror(generation?.takeIf { it.isNotBlank() }, scheduledAt.takeIf { it > 0L })

internal fun hasAutomaticMaintenanceScheduledMirror(vararg mirrors: AutomaticMaintenanceMirror): Boolean =
    mirrors.any { it.generation != null && it.scheduledAt != null }

data class AutomaticMaintenanceStatus(
    val enabled: Boolean,
    val syncEligible: Boolean,
    val blockReason: AutomaticSyncBlockReason?,
    val nextSyncAt: Long?,
    val scheduledWakeAt: Long?,
    val hasScheduledWorkMirror: Boolean,
    val powerBinding: Boolean,
    val powerPreset: PowerQueryPreset,
    val lastSuccessfulSyncAt: Long?,
    val lastAttemptAt: Long?,
    val authPaused: Boolean,
    val chain: AutomaticMaintenanceChain?,
    val powerWorkState: AutomaticMaintenanceWorkState?,
    val scheduleWorkState: AutomaticMaintenanceWorkState?,
)

/** Scheduled work is best-effort maintenance; it does not keep the app process alive. */
internal fun automaticMaintenanceNeedsRepair(status: AutomaticMaintenanceStatus): Boolean {
    fun AutomaticMaintenanceWorkState?.isActive() = this == AutomaticMaintenanceWorkState.ENQUEUED ||
        this == AutomaticMaintenanceWorkState.RUNNING || this == AutomaticMaintenanceWorkState.BLOCKED
    val powerExpected = status.powerBinding && status.powerPreset != PowerQueryPreset.MANUAL
    return when {
        powerExpected -> !status.hasScheduledWorkMirror || !status.powerWorkState.isActive()
        status.syncEligible -> !status.hasScheduledWorkMirror || !status.scheduleWorkState.isActive()
        else -> false
    }
}

internal fun decodePowerSamples(json: String?, gson: Gson): List<Store.Sample> {
    val type = object : TypeToken<List<Store.Sample?>>() {}.type
    return runCatching {
        gson.fromJson<List<Store.Sample?>>(json ?: "[]", type).orEmpty().filterNotNull()
    }.getOrDefault(emptyList())
}

internal class RememberedLegacyLogin(val account: String, val password: String)

internal fun decodeRememberedLegacyLogin(account: String?, password: String?): RememberedLegacyLogin? {
    val normalizedAccount = account?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val savedPassword = password?.takeIf { it.isNotEmpty() } ?: return null
    return RememberedLegacyLogin(normalizedAccount, savedPassword)
}

/**
 * 本机存储（v2）：凭据/会话/课表缓存/待办/设置全部只在本机。
 * 敏感项走 EncryptedSharedPreferences；课表/待办为非敏感缓存走普通 prefs。
 */
class Store(context: Context) {

    private val app = context.applicationContext
    private val gson = Gson()

    // EncryptedSharedPreferences 初始化要读 keystore（冷启动 100–500ms），且每次 new Store 都会重建：
    // 改懒加载——Worker 等只碰 plain 的路径不再付这笔开销；App 启动时后台预热一次。
    // Keystore 主密钥失效或密文损坏时仅清理损坏加密文件后重建一次，避免后续每次读取都反复崩溃。
    private val secure: android.content.SharedPreferences by lazy {
        fun create(): android.content.SharedPreferences = EncryptedSharedPreferences.create(
            app, "gdust_secure",
            MasterKey.Builder(app).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
        try {
            create()
        } catch (_: java.security.GeneralSecurityException) {
            runCatching { app.deleteSharedPreferences("gdust_secure") }
            create()
        }
    }

    /** 主线程外预热加密存储（App 启动时调用，避免首次敏感读写卡主线程）。 */
    fun warmSecure() {
        runCatching { secure }
    }

    private val plain = app.getSharedPreferences("gdust_cache", Context.MODE_PRIVATE)
    internal val schedules = ScheduleLibrary(
        read = { plain.getString(ScheduleLibrary.KEY, null) },
        write = { check(plain.edit().putString(ScheduleLibrary.KEY, it).commit()) { "课表保存失败，原数据已保留" } },
    )
    internal val selectedIndependentSchedule: IndependentSchedule? get() = runCatching { schedules.snapshot().selected }.getOrNull()
    val isIndependentSchedule: Boolean get() = selectedIndependentSchedule != null
    val currentScheduleName: String get() = selectedIndependentSchedule?.name ?: "学校课表"
    internal fun importIndependentSchedule(document: String, revision: Long): IndependentSchedule = schedules.import(document, revision)
    internal fun importScheduleFile(document: String): IndependentSchedule = schedules.import(
        document, 0, origin = IndependentScheduleOrigin.FILE_IMPORT,
    )
    internal fun selectSchedule(id: String) = schedules.select(id)
    internal fun exportCurrentSchedule(): String = selectedIndependentSchedule?.schedule?.document
        ?: error("请先切换到独立课表，再上传个人云")
    internal var automaticSyncNeedsLogin: Boolean
        get() = plain.getBoolean("auto_sync_needs_login", false)
        set(value) {
            plain.edit().putBoolean("auto_sync_needs_login", value).apply()
            if (!value) com.menglimi.gdust.v2.work.ScheduleSyncWorker.clearAuthNotification(app)
        }
    internal var lastAutoSyncAttemptAt: Long
        get() = plain.getLong("last_auto_sync_attempt_at", 0L)
        set(value) { plain.edit().putLong("last_auto_sync_attempt_at", value).apply() }

    internal fun automaticMaintenanceMirror(preferencesName: String, generationKey: String): AutomaticMaintenanceMirror {
        val preferences = app.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        return automaticMaintenanceMirror(
            preferences.getString(generationKey, null), preferences.getLong("scheduled_at", 0L),
        )
    }

    private var String.s: String
        get() = secure.getString(this, null).orEmpty()
        set(v) = secure.edit().putString(this, v).apply()

    // ── 会话与凭据 ──
    var portalToken: String
        get() = "token".s
        set(v) { "token".s = v }
    /** 仅保留旧版本存储键以兼容迁移；一次性 CAS ticket 不再保存或用于续租。 */
    var casTicket: String
        get() = "ticket".s
        set(v) { "ticket".s = v }
    var jobNumber: String
        get() = "job".s
        set(v) { "job".s = v }
    var realName: String
        get() = "name".s
        set(v) { "name".s = v }

    internal fun rememberedLegacyLogin(): RememberedLegacyLogin? = decodeRememberedLegacyLogin(
        secure.getString("legacy_login_account", null),
        secure.getString("legacy_login_password", null),
    )

    internal fun saveRememberedLegacyLogin(account: String, password: String): Boolean {
        val credentials = decodeRememberedLegacyLogin(account, password) ?: return false
        return secure.edit()
            .putString("legacy_login_account", credentials.account)
            .putString("legacy_login_password", credentials.password)
            .commit()
    }

    internal fun clearRememberedLegacyLogin(): Boolean = secure.edit()
        .remove("legacy_login_account")
        .remove("legacy_login_password")
        .commit()

    /** 仅保存来自已认证教务页面的生日月日；不保存出生年份，也不进入备份。 */
    val birthdayMonthDay: String
        get() = if (jobNumber.isNotBlank() && "birthday_account".s == jobNumber) "birthday_month_day".s else ""

    internal fun saveBirthday(monthDay: java.time.MonthDay, account: String) {
        if (account.isBlank() || account != jobNumber) return
        secure.edit().putString("birthday_account", account)
            .putString("birthday_month_day", monthDay.toString()).apply()
        plain.edit().putLong("birthday_revision", System.nanoTime()).apply()
    }

    fun birthdayDue(today: java.time.LocalDate = java.time.LocalDate.now()): Boolean =
        Birthday.shouldShow(birthdayMonthDay, "birthday_shown".s, today)

    fun markBirthdayShown(today: java.time.LocalDate = java.time.LocalDate.now()) {
        "birthday_shown".s = today.toString()
    }

    fun observeBirthday(listener: () -> Unit): () -> Unit {
        val observer = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "birthday_revision") listener()
        }
        plain.registerOnSharedPreferenceChangeListener(observer)
        return { plain.unregisterOnSharedPreferenceChangeListener(observer) }
    }

    // 水电绑定（三静态值）
    var powerAccount: String
        get() = "pacc".s
        set(v) { "pacc".s = v }
    var powerCode: Int
        get() = secure.getInt("pcode", 0)
        set(v) = secure.edit().putInt("pcode", v).apply()
    var powerRoomVerify: String
        get() = "prv".s
        set(v) { "prv".s = v }
    var powerRoomName: String
        get() = "prn".s
        set(v) { "prn".s = v }

    // Local MCP token is optional; the service always binds to loopback.
    var localMcpToken: String
        get() = "local_mcp_token".s
        set(value) { "local_mcp_token".s = value.trim() }

    var localMcpEnabled: Boolean
        get() = secure.getBoolean("local_mcp_enabled", false)
        set(value) { secure.edit().putBoolean("local_mcp_enabled", value).apply() }

    // LLM（用户自填，无内置默认）
    var llmBase: String
        get() = "lbase".s
        set(v) { "lbase".s = v }
    var llmKey: String
        get() = "lkey".s
        set(v) { "lkey".s = v }
    var llmModel: String
        get() = "lmodel".s
        set(v) { "lmodel".s = v }

    // ── 课表缓存 ──
    fun saveCalendar(cal: CalendarInfo) = plain.edit().putString("calendar", gson.toJson(cal)).apply()
    fun loadCalendar(): CalendarInfo? = selectedIndependentSchedule?.schedule?.calendar?.let { cal ->
        val week = com.menglimi.gdust.v2.ui.schedule.ScheduleTimes.weekAt(java.time.LocalDate.parse(cal.startDate), java.time.LocalDate.now())
        cal.copy(week = week.coerceIn(1, cal.allWeek))
    } ?: loadSchoolCalendar()
    internal fun loadSchoolCalendar(): CalendarInfo? = plain.getString("calendar", null)?.let {
        runCatching { gson.fromJson(it, CalendarInfo::class.java) }.getOrNull()
    }

    val scheduleSource: String get() = if (isIndependentSchedule) "cloud_import" else schoolScheduleSource
    internal val schoolScheduleSource: String get() = plain.getString("schedule_source", "legacy") ?: "legacy"

    fun saveBlocks(blocks: List<CourseBlock>, source: String = "portal_week") = plain.edit()
        .putString("blocks", gson.toJson(blocks))
        .putString("schedule_source", source)
        .apply()

    /** 校历、课程和成功时间属于同一快照，避免观察者读到半份新学期。 */
    internal fun saveSchedule(cal: CalendarInfo, blocks: List<CourseBlock>, source: String, syncedAt: Long? = null) {
        val edit = plain.edit().putString("calendar", gson.toJson(cal))
            .putString("blocks", gson.toJson(blocks)).putString("schedule_source", source)
        if (syncedAt != null) edit.putLong("last_sync_at", syncedAt)
        check(edit.commit()) { "课表已读取，但未能保存到本机。" }
    }

    fun loadBlocks(): List<CourseBlock> = selectedIndependentSchedule?.schedule?.blocks ?: loadSchoolBlocks()
    internal fun loadSchoolBlocks(): List<CourseBlock> {
        val t = object : TypeToken<List<CourseBlock>>() {}.type
        val blocks = runCatching {
            gson.fromJson<List<CourseBlock>>(plain.getString("blocks", "[]"), t)
        }.getOrDefault(emptyList())
        if (schoolScheduleSource != "legacy") return blocks
        // 旧版曾复制单周缓存：只有日期与真实周次一致的条目可以继续显示。
        val start = runCatching { java.time.LocalDate.parse(loadSchoolCalendar()?.startDate) }.getOrNull()
            ?: return emptyList()
        return blocks.filter { block ->
            val date = runCatching { java.time.LocalDate.parse(block.date) }.getOrNull()
            date != null && date.dayOfWeek.value == block.day &&
                java.time.temporal.ChronoUnit.DAYS.between(start, date) / 7 + 1 == block.week.toLong()
        }
    }

    // ── 学习通 tab 签名缓存：courseId → (enc/workEnc/t) ──
    // 免去每次同步都拉 138KB 的课程页；签名疑似失效时由调用方刷新并回写。
    fun loadChxTabCache(): Map<Long, ChxWorkTabs> {
        val t = object : TypeToken<Map<Long, ChxWorkTabs>>() {}.type
        return runCatching { gson.fromJson<Map<Long, ChxWorkTabs>>(plain.getString("chx_tabs", "[]"), t) }
            .getOrNull().orEmpty()
    }

    fun saveChxTabCache(cache: Map<Long, ChxWorkTabs>) = synchronized(todoLock) {
        plain.edit().putString("chx_tabs", gson.toJson(cache)).commit()
    }

    // ── 待办提醒 ──
    /** 待办到期提醒总开关（独立于课程提醒）。 */
    var todoReminderEnabled: Boolean
        get() = plain.getBoolean("todo_reminder_enabled", false)
        set(v) = plain.edit().putBoolean("todo_reminder_enabled", v).apply()
    /** 提前提醒分钟数：0 / 10 / 30 / 60 / 1440。 */
    var todoReminderLead: Int
        get() = plain.getInt("todo_reminder_lead", 60)
        set(v) = plain.edit().putInt("todo_reminder_lead", v).apply()
    /** 只提醒作业/考试（关=所有带截止时间的待办都提醒）。 */
    var todoReminderOnlyDatedTypes: Boolean
        get() = plain.getBoolean("todo_reminder_types", true)
        set(v) = plain.edit().putBoolean("todo_reminder_types", v).apply()
    /** 已提醒过的待办 key（兼容旧单键，现以有界集合按具体条目 ID + 截止时间 + 提前量去重）。 */
    var lastTodoReminderKey: String
        get() = plain.getString("todo_reminder_key", "") ?: ""
        set(v) = plain.edit().putString("todo_reminder_key", v).apply()

    private fun readOrderedKeys(orderedKey: String, legacySetKey: String, legacySingleKey: String): LinkedHashSet<String> {
        val result = linkedSetOf<String>()
        val raw = plain.getString(orderedKey, null)
        if (!raw.isNullOrBlank()) {
            runCatching {
                com.google.gson.JsonParser.parseString(raw).asJsonArray.forEach { el ->
                    if (el.isJsonPrimitive && el.asJsonPrimitive.isString) {
                        el.asString.takeIf { it.isNotBlank() }?.let { result += it }
                    }
                }
            }
        } else {
            plain.getStringSet(legacySetKey, null)?.forEach { key ->
                if (key.isNotBlank()) result += key
            }
        }
        plain.getString(legacySingleKey, "")?.takeIf { it.isNotBlank() }?.let { result += it }
        return result
    }

    private fun writeOrderedKeys(orderedKey: String, legacySetKey: String, legacySingleKey: String, values: Set<String>, limit: Int) {
        val bounded = values.filter { it.isNotBlank() }.distinct().takeLast(limit)
        val json = com.google.gson.JsonArray().apply { bounded.forEach(::add) }.toString()
        plain.edit()
            .putString(orderedKey, json)
            .putStringSet(legacySetKey, bounded.toSet())
            .putString(legacySingleKey, bounded.lastOrNull().orEmpty())
            .apply()
    }

    var remindedTodoKeys: Set<String>
        get() = readOrderedKeys("todo_reminder_keys_ordered", "todo_reminder_keys", "todo_reminder_key")
        set(v) = writeOrderedKeys("todo_reminder_keys_ordered", "todo_reminder_keys", "todo_reminder_key", v, 200)

    // ── 待办（结构化模型见 TodoModel.kt，带旧 JSON 兼容默认值）──

    companion object {
        private val todoLock = Any()
    }

    private val todoSnapshots = TodoSnapshotCache { parseTodos(it, gson) }

    /** 页面监听共享解码结果；保留原始 JSON 检查，以感知其他 Store 的写入。 */
    fun loadTodos(): List<Todo> = synchronized(todoLock) {
        todoSnapshots.load(plain.getString("todos", "[]").orEmpty())
    }

    fun updateTodos(transform: (List<Todo>) -> List<Todo>): List<Todo> = synchronized(todoLock) {
        val current = loadTodos()
        transform(current).also { updated ->
            if (updated != current) check(plain.edit().putString("todos", gson.toJson(updated)).commit()) {
                "待办保存失败，请重试"
            }
        }
    }

    /** 按稳定 ID 设置完成态；与同步共用锁内最新快照，重复 callback 不反转状态。 */
    fun setTodoDone(id: Long, done: Boolean): List<Todo> = updateTodos { current ->
        current.map { if (it.id == id && it.done != done) it.copy(done = done) else it }
    }

    fun addTodo(
        text: String,
        kind: TodoKind = TodoKind.GENERAL,
        course: String = "",
        dueAt: Long = 0L,
    ): List<Todo> = updateTodos { items ->
        val id = generateSequence(System.currentTimeMillis()) { it + 1 }
            .first { candidate -> items.none { it.id == candidate } }
        listOf(Todo(id, text, false, kind, course, dueAt, "manual")) + items
    }

    /** 原地编辑已有待办的标题、类型、课程与截止时间（保留完成态与来源）。 */
    fun updateTodo(
        id: Long,
        text: String,
        kind: TodoKind,
        course: String,
        dueAt: Long,
    ): List<Todo> = updateTodos { items ->
        items.map {
            if (it.id == id) it.copy(text = text, kind = kind, course = course, dueAt = dueAt) else it
        }
    }

    var chxNotificationsEnabled: Boolean
        get() = plain.getBoolean("chx_notifications_enabled", false)
        set(value) = plain.edit().putBoolean("chx_notifications_enabled", value).apply()

    /** 独立于通知与学校自动同步，默认关闭。 */
    var chxNightSyncEnabled: Boolean
        get() = plain.getBoolean("chx_night_sync_enabled", false)
        set(value) = plain.edit().putBoolean("chx_night_sync_enabled", value).apply()

    internal fun chxNightOwner(): String = plain.getString("chx_night_owner", "").orEmpty()
    internal fun chxNightRetryAt(): Long = plain.getLong("chx_night_retry_at", 0L)
    internal fun chxNightCursor(owner: String): String =
        if (chxNightOwner() == owner) plain.getString("chx_night_cursor", "").orEmpty() else ""
    internal fun chxNightBlocked(owner: String): Boolean =
        (chxNightOwner() == owner && plain.getBoolean("chx_night_blocked", false)) ||
            plain.getLong("chx_night_retry_at", 0L) > System.currentTimeMillis()

    internal fun bindChxNightOwner(owner: String) = synchronized(todoLock) {
        if (chxNightOwner() != owner) check(plain.edit().putString("chx_night_owner", owner)
            .remove("chx_night_cursor").remove("chx_night_blocked").commit()) { "夜间同步身份保存失败" }
    }

    internal fun blockChxNight(owner: String, retryAt: Long = 0L) = synchronized(todoLock) {
        val edit = plain.edit().putLong("chx_night_retry_at", maxOf(plain.getLong("chx_night_retry_at", 0L), retryAt))
        if (chxNightOwner() == owner) edit.putBoolean("chx_night_blocked", true)
        check(edit.commit()) { "夜间同步暂停状态保存失败" }
    }

    internal fun clearChxNightBlock(owner: String) = synchronized(todoLock) {
        if (chxNightOwner() == owner) check(plain.edit().remove("chx_night_blocked").commit()) {
            "夜间同步恢复状态保存失败"
        }
    }

    private fun chxTodoOwner(): String? = plain.getString("chx_todo_owner", null)?.takeIf { it.isNotBlank() }
        ?: chxCourseSnapshotOwner?.let { ChxNightBatch.owner(jobNumber, it) }

    /** 待办归属、更新与游标同一次提交，失败或取消的批次不会留下半批结果。 */
    internal fun commitChxNightBatch(owner: String, cursor: String, updates: Collection<Todo>, checkCurrent: () -> Unit) =
        synchronized(todoLock) {
            checkCurrent()
            check(chxNightOwner() == owner) { "夜间同步身份已变更" }
            val previous = chxTodoOwner()
            val merged = ChxNightBatch.mergeOwned(loadTodos(), updates, previous, owner)
            val edit = plain.edit().putString("todos", gson.toJson(merged))
                .putString("chx_todo_owner", owner).putString("chx_night_cursor", cursor)
            if (previous != owner) edit.remove("chx_tabs").remove("chx_seen_notifications")
            checkCurrent()
            check(edit.commit()) { "夜间同步保存失败，游标未推进" }
        }

    // ── 学习通联动：只存 CAS 单点后拿到的超星 Cookie，不存密码 ──
    var chxCookie: String
        get() = "chx_cookie".s
        set(v) { "chx_cookie".s = v }

    var chxCookieAt: Long
        get() = plain.getLong("chx_cookie_at", 0L)
        set(v) = plain.edit().putLong("chx_cookie_at", v).apply()

    fun saveChxCookie(cookie: String) {
        chxCookie = cookie
        chxCookieAt = System.currentTimeMillis()
    }

    fun clearChxCookie() {
        chxCookie = ""
        chxCookieAt = 0L
    }

    val hasChxSession: Boolean get() = ChxSso.hasSessionCookie(chxCookie)

    fun addChxNotification(key: String, text: String): Boolean = synchronized(todoLock) {
        val type = object : TypeToken<List<String>>() {}.type
        val seen = runCatching {
            gson.fromJson<List<String>>(plain.getString("chx_seen_notifications", "[]"), type)
        }.getOrNull().orEmpty()
        if (key in seen) return@synchronized false
        val items = loadTodos()
        val id = generateSequence(System.currentTimeMillis()) { it + 1 }
            .first { candidate -> items.none { it.id == candidate } }
        val (kind, course) = classifyNotificationTodo(text)
        val todo = Todo(id = id, text = text, done = false, kind = kind, course = course, source = "chaoxing")
        plain.edit()
            .putString("todos", gson.toJson(listOf(todo) + items))
            .putString("chx_seen_notifications", gson.toJson((seen + key).takeLast(500)))
            .commit()
    }

    private fun observePlainKeys(
        keys: Set<String>?,
        keyPrefix: String? = null,
        listener: () -> Unit,
    ): () -> Unit {
        val looper = runCatching { android.os.Looper.getMainLooper() }.getOrNull()
        val handler = looper?.let { android.os.Handler(it) }
        val refresh = Runnable { listener() }
        val observer = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            val matched = when {
                key == null -> true
                keys != null && key in keys -> true
                keyPrefix != null && key.startsWith(keyPrefix) -> true
                else -> false
            }
            if (matched) {
                if (handler != null) {
                    handler.removeCallbacks(refresh)
                    handler.post(refresh)
                } else {
                    listener()
                }
            }
        }
        plain.registerOnSharedPreferenceChangeListener(observer)
        return {
            plain.unregisterOnSharedPreferenceChangeListener(observer)
            handler?.removeCallbacks(refresh)
        }
    }

    fun observeTodos(listener: () -> Unit): () -> Unit =
        observePlainKeys(keys = setOf("todos"), listener = listener)

    data class Sample(val time: Long, val odd: Double)

    /** 本机采样序列，供折线图与用量估计使用，保留最近 30 天。 */
    fun loadSamples(): List<Sample> = decodePowerSamples(plain.getString("samples", "[]"), gson)

    /** 同一采样桶保留最后一个值，兼容短间隔预设且不增加网络查询。 */
    fun addSample(odd: Double) {
        val now = System.currentTimeMillis()
        val kept = PowerQueryPolicy.appendSample(loadSamples().map { PowerSample(it.time, it.odd) }, PowerSample(now, odd))
            .map { Sample(it.time, it.odd) }
        plain.edit().putString("samples", gson.toJson(kept)).apply()
    }

    var uiStyle: String
        get() = plain.getString("ui_style", "SOFT") ?: "SOFT"
        set(v) = plain.edit().putString("ui_style", v).apply()

    /** 卡片玻璃折射强度：OFF / WEAK / DEFAULT / STRONG / EXTREME。 */
    var cardRefraction: String
        get() = plain.getString("card_refraction", "DEFAULT") ?: "DEFAULT"
        set(v) = plain.edit().putString("card_refraction", v).apply()

    /** 卡片玻璃倒角方向边光开关。 */
    var cardEdgeRim: Boolean
        get() = plain.getBoolean("card_edge_rim", true)
        set(v) = plain.edit().putBoolean("card_edge_rim", v).apply()

    /** 卡片采样模糊半径（px，0..24）。 */
    var cardBlurPx: Float
        get() = plain.getFloat("card_blur_px", 12f).coerceIn(0f, 24f)
        set(v) = plain.edit().putFloat("card_blur_px", v.coerceIn(0f, 24f)).apply()

    /** 卡片玻璃基准底衬不透明度（0.12..0.92，实际渲染受对比度下限保护）。 */
    var cardSurfaceAlpha: Float
        get() = plain.getFloat("card_surface_alpha", 0.34f).coerceIn(0.12f, 0.92f)
        set(v) = plain.edit().putFloat("card_surface_alpha", v.coerceIn(0.12f, 0.92f)).apply()

    /** 课表卡片文字配色风格：COLORFUL / SOLID。 */
    var cardTextColor: String
        get() = plain.getString("card_text_color", "COLORFUL") ?: "COLORFUL"
        set(v) = plain.edit().putString("card_text_color", v).apply()

    /** 启动默认 tab：0 今日 / 1 课表 / 2 电费 / 3 待办。 */
    var startTab: Int
        get() = plain.getInt("start_tab", 1)
        set(v) = plain.edit().putInt("start_tab", v.coerceIn(0, 3)).apply()

    /** 莫奈取色：用系统壁纸色（Material You）生成整套 Ds 令牌；关=默认蓝。 */
    var monetEnabled: Boolean
        get() = plain.getBoolean("monet_enabled", false)
        set(v) = plain.edit().putBoolean("monet_enabled", v).apply()

    // ── 学期日历设置：只校正日期映射，不生成课程 ──
    /** 学期第一周周一，YYYY-MM-DD；空=用校历 startTime。 */
    internal val schoolTermStartDate: String get() = plain.getString("term_start", "") ?: ""
    var termStartDate: String
        get() = selectedIndependentSchedule?.schedule?.calendar?.startDate ?: schoolTermStartDate
        set(v) = plain.edit().putString("term_start", v).apply()

    /** 学期总周数；0=用校历 allWeek。 */
    internal val schoolTermWeeks: Int get() = plain.getInt("term_weeks", 0)
    var termWeeks: Int
        get() = selectedIndependentSchedule?.schedule?.calendar?.allWeek ?: schoolTermWeeks
        set(v) = plain.edit().putInt("term_weeks", v).apply()

    /** 手动指定当前周；0=用校历 week。 */
    internal val schoolTermCurrentWeek: Int get() = plain.getInt("term_week", 0)
    var termCurrentWeek: Int
        get() = if (isIndependentSchedule) loadCalendar()?.week ?: 1 else schoolTermCurrentWeek
        set(v) = plain.edit().putInt("term_week", v).apply()

    /** 壁纸：本机文件路径（空=不用壁纸）；模糊 dp；压暗 0~0.8。 */
    var wallpaperPath: String
        get() = plain.getString("wallpaper_path", "") ?: ""
        set(v) = plain.edit().putString("wallpaper_path", v).apply()

    var wallpaperBlur: Float
        get() = plain.getFloat("wallpaper_blur", 16f).coerceIn(0f, 40f)
        set(v) = plain.edit().putFloat("wallpaper_blur", v.coerceIn(0f, 40f)).apply()

    var wallpaperDim: Float
        get() = plain.getFloat("wallpaper_dim", 0.35f).coerceIn(0f, 0.85f)
        set(v) = plain.edit().putFloat("wallpaper_dim", v.coerceIn(0f, 0.85f)).apply()

    /** 课表格子字号倍率（0.85 小 / 1.0 标准 / 1.15 大 / 1.3 特大）。 */
    var courseTextScale: Float
        get() = plain.getFloat("course_text_scale", 1.0f).coerceIn(0.7f, 1.4f)
        set(v) = plain.edit().putFloat("course_text_scale", v.coerceIn(0.7f, 1.4f)).apply()

    /** 智能显示周末：开启时隐藏无课的周六日，关闭则始终显示 7 天。 */
    var smartHideWeekend: Boolean
        get() = plain.getBoolean("smart_hide_weekend", true)
        set(v) = plain.edit().putBoolean("smart_hide_weekend", v).apply()

    /** 课表格子高度 dp（48 紧凑 / 56 标准 / 64 宽松）。 */
    var courseRowHeight: Int
        get() = plain.getInt("course_row_h", 56).coerceIn(44, 72)
        set(v) = plain.edit().putInt("course_row_h", v.coerceIn(44, 72)).apply()

    // ── 使用须知与教务夜间关闭提醒 ──
    /** 免责声明已确认（首次进入 App 弹一次）。 */
    var disclaimerAccepted: Boolean
        get() = plain.getBoolean("disclaimer_accepted", false)
        set(v) = plain.edit().putBoolean("disclaimer_accepted", v).apply()
    /** 后台设置引导已完成或明确稍后；不代表系统权限已授予。 */
    var backgroundGuideCompleted: Boolean
        get() = plain.getBoolean("background_guide_completed", false)
        set(v) = plain.edit().putBoolean("background_guide_completed", v).apply()
    /** 教务夜间关闭提醒开关（默认开：失败且处于时段内时提示）。 */
    var maintenanceReminderEnabled: Boolean
        get() = plain.getBoolean("maintenance_reminder", true)
        set(v) = plain.edit().putBoolean("maintenance_reminder", v).apply()
    /** 教务夜间关闭开始分钟数（默认 23:00）。 */
    var maintenanceStartMin: Int
        get() = plain.getInt("maintenance_start", MaintenanceWindow.DEFAULT_START_MIN).coerceIn(0, 1439)
        set(v) = plain.edit().putInt("maintenance_start", v.coerceIn(0, 1439)).apply()
    /** 教务夜间关闭结束分钟数（默认 06:30，跨午夜允许 start > end）。 */
    var maintenanceEndMin: Int
        get() = plain.getInt("maintenance_end", MaintenanceWindow.DEFAULT_END_MIN).coerceIn(0, 1439)
        set(v) = plain.edit().putInt("maintenance_end", v.coerceIn(0, 1439)).apply()

    /** 课表格子圆角 dp。 */
    var courseCorner: Int
        get() = plain.getInt("course_corner", 10).coerceIn(4, 20)
        set(v) = plain.edit().putInt("course_corner", v.coerceIn(4, 20)).apply()

    /** 格子内容是否居中（false=左对齐）。 */
    var cardAlignCenter: Boolean
        get() = plain.getBoolean("card_align_center", false)
        set(v) = plain.edit().putBoolean("card_align_center", v).apply()

    /** 课表格子上是否显示教师。 */
    var showTeacherOnCard: Boolean
        get() = plain.getBoolean("card_teacher", true)
        set(v) = plain.edit().putBoolean("card_teacher", v).apply()

    /** 课表格子上是否显示地点。 */
    var showClassroomOnCard: Boolean
        get() = plain.getBoolean("card_classroom", true)
        set(v) = plain.edit().putBoolean("card_classroom", v).apply()

    // ── 课程提醒 ──
    /** 课前提醒总开关。 */
    var reminderEnabled: Boolean
        get() = plain.getBoolean("reminder_enabled", false)
        set(v) = plain.edit().putBoolean("reminder_enabled", v).apply()
    /** 提前分钟数（5/10/20/30）。 */
    var reminderLead: Int
        get() = plain.getInt("reminder_lead", 20).coerceIn(5, 60)
        set(v) = plain.edit().putInt("reminder_lead", v.coerceIn(5, 60)).apply()
    /** 次日课程提醒开关（每晚汇总明天课表）。 */
    var nextDayReminder: Boolean
        get() = plain.getBoolean("nextday_reminder", false)
        set(v) = plain.edit().putBoolean("nextday_reminder", v).apply()
    /** 次日提醒触发小时（默认 23 点）。 */
    var nextDayHour: Int
        get() = plain.getInt("nextday_hour", 23).coerceIn(0, 23)
        set(v) = plain.edit().putInt("nextday_hour", v.coerceIn(0, 23)).apply()
    /** 课中提醒（快下课时提示）。 */
    var inClassReminder: Boolean
        get() = plain.getBoolean("inclass_reminder", false)
        set(v) = plain.edit().putBoolean("inclass_reminder", v).apply()
    /** 课中提醒提前分钟（距下课）。 */
    var inClassLead: Int
        get() = plain.getInt("inclass_lead", 10).coerceIn(3, 30)
        set(v) = plain.edit().putInt("inclass_lead", v.coerceIn(3, 30)).apply()
    // ── 超级岛显示（对齐 Nexio 课程提醒设置）──
    /** 超级岛左侧：0 课程名 / 1 上课地点 / 2 倒计时。 */
    var islandLeftMode: Int
        get() = plain.getInt("island_left_mode", 1).coerceIn(0, 2)
        set(v) = plain.edit().putInt("island_left_mode", v).apply()
    /** 超级岛右侧：0 课程名 / 1 上课地点 / 2 倒计时。 */
    var islandRightMode: Int
        get() = plain.getInt("island_right_mode", 2).coerceIn(0, 2)
        set(v) = plain.edit().putInt("island_right_mode", v).apply()
    /** 课中岛右侧：0 课程名 / 1 上课地点 / 2 倒计时。 */
    var islandInClassRightMode: Int
        get() = plain.getInt("island_in_class_right_mode", 2).coerceIn(0, 2)
        set(v) = plain.edit().putInt("island_in_class_right_mode", v).apply()
    /** 息屏显示：0 课程名称 / 1 上课地点。 */
    var islandAodMode: Int
        get() = plain.getInt("island_aod_mode", 0).coerceIn(0, 1)
        set(v) = plain.edit().putInt("island_aod_mode", v).apply()

    /** 缩略态地点：去掉「教学楼/松/实验楼」等前缀，只保留能塞进岛里的短名。 */
    fun shortClassroom(room: String): String {
        val t = room.trim()
        return t.replace(Regex("^(教学楼|实验楼|松山湖|博|松)"), "")
            .replace(Regex("[（(].*?[)）]"), "")
            .take(8).ifEmpty { t.take(8) }
    }

    /** 缩略态课程名：去掉罗马数字后缀与「基础与应用」等长尾。 */
    fun shortCourse(name: String): String = name.trim()
        .replace(Regex("[ⅠⅡⅢⅣⅤI I I I I I]+$", RegexOption.IGNORE_CASE), "")
        .replace("基础与应用", "")
        .take(8)

    /** 超级岛（HyperOS 焦点通知）开关。 */
    var islandEnabled: Boolean
        get() = plain.getBoolean("island_enabled", true)
        set(v) = plain.edit().putBoolean("island_enabled", v).apply()

    /** 去重键：同一节课/同一个晚上只提醒一次（有界集合防止 10 分钟窗口内相邻事件覆盖重发）。 */
    var lastReminderKey: String
        get() = plain.getString("last_reminder_key", "") ?: ""
        set(v) = plain.edit().putString("last_reminder_key", v).apply()

    var recentLessonReminderKeys: Set<String>
        get() = readOrderedKeys("lesson_reminder_keys_ordered", "lesson_reminder_keys", "last_reminder_key")
        set(v) = writeOrderedKeys("lesson_reminder_keys_ordered", "lesson_reminder_keys", "last_reminder_key", v, 32)

    /** 逐条已读按学校账号隔离；旧全局水位无法辨别实际阅读情况，不继承。 */
    fun readNoticeIds(account: String = jobNumber): Set<String> {
        val key = noticeReadStorageKey(account) ?: return emptySet()
        return plain.getStringSet(key, emptySet()).orEmpty().toSet()
    }

    fun markNoticesRead(account: String, notices: List<Notice>) {
        if (account != jobNumber) return
        val key = noticeReadStorageKey(account) ?: return
        plain.edit().putStringSet(key, readNoticeIds(account) + notices.map { it.readId })
            .remove("notice_read_at").apply()
    }

    fun observeNoticeReads(listener: () -> Unit): () -> Unit =
        observePlainKeys(keys = null, keyPrefix = "notice_read_ids_", listener = listener)

    /** 联动会话保存/清除时回调（chx_cookie_at 在 plain prefs，写 Secure 不触发重组，以它为准）。 */
    fun observeChxSession(listener: () -> Unit): () -> Unit =
        observePlainKeys(keys = setOf("chx_cookie_at"), listener = listener)

    /** 上次成功同步整学期的时间戳（用于 App 打开时判断要不要顺手续租刷新）。 */
    var lastSyncAt: Long
        get() = plain.getLong("last_sync_at", 0L)
        set(v) = plain.edit().putLong("last_sync_at", v).apply()

    fun observeSchedule(listener: () -> Unit): () -> Unit =
        observePlainKeys(keys = setOf("blocks", "calendar", "last_sync_at", ScheduleLibrary.KEY), listener = listener)

    /** 学校自动维护默认关闭；旧版本开启值须在阅读说明后重新确认。 */
    var autoSyncEnabled: Boolean
        get() = ScheduleSyncPolicy.enabled(plain.getBoolean("auto_sync", false),
            plain.getBoolean("auto_sync_consent_v1", false))
        set(v) {
            val edit = plain.edit().putBoolean("auto_sync", v).putBoolean("auto_sync_consent_v1", v)
            if (!v) edit.remove("last_auto_sync_attempt_at").remove("auto_sync_needs_login")
            edit.apply()
            AppActivityLog.record("SETTINGS", "SCHOOL_MAINTENANCE", if (v) "ENABLED" else "DISABLED")
            if (v) com.menglimi.gdust.v2.work.ScheduleSyncWorker.schedule(app)
            else com.menglimi.gdust.v2.work.ScheduleSyncWorker.cancel(app)
        }

    fun observeAutomaticSync(listener: () -> Unit): () -> Unit =
        observePlainKeys(keys = setOf("auto_sync", "auto_sync_consent_v1"), listener = listener)

    var powerQueryPreset: PowerQueryPreset
        get() = plain.getString("power_query_preset", null)?.let(PowerQueryPreset::fromKey)
            ?: if (plain.contains("sample_interval")) PowerQueryPreset.CUSTOM else PowerQueryPreset.BALANCED
        set(value) { plain.edit().putString("power_query_preset", value.key).apply(); publishPowerWorkerConfig() }

    var sampleIntervalMinutes: Int
        get() = plain.getInt("sample_interval", 60).coerceIn(15, 120)
        set(v) {
            plain.edit().putInt("sample_interval", v.coerceIn(15, 120))
                .putString("power_query_preset", PowerQueryPreset.CUSTOM.key).apply()
            publishPowerWorkerConfig()
        }

    var warnThreshold: Float
        get() = plain.getFloat("warn_th", 20f)
        set(v) { plain.edit().putFloat("warn_th", v).apply(); publishPowerWorkerConfig() }
    var warnDropRate: Float
        get() = plain.getFloat("warn_drop", 5f)
        set(v) { plain.edit().putFloat("warn_drop", v).apply(); publishPowerWorkerConfig() }

    /** Worker 只读取绑定配置镜像；换宿舍时在共享锁内清掉旧宿舍采样，防止在途请求回写串宿舍。 */
    fun publishPowerWorkerConfig() {
        val power = app.getSharedPreferences("gdust_power", Context.MODE_PRIVATE)
        val account = powerAccount
        val code = powerCode
        val verify = powerRoomVerify
        val name = powerRoomName
        val threshold = warnThreshold
        val dropRate = warnDropRate
        val interval = sampleIntervalMinutes
        val presetKey = powerQueryPreset.key
        val bindingChanged = power.getString("account", "").orEmpty() != account ||
            power.getInt("code", 0) != code || power.getString("verify", "").orEmpty() != verify
        com.menglimi.gdust.v2.work.PowerWorker.updateBindingConfig(bindingChanged) {
            val edit = power.edit()
            if (bindingChanged) {
                plain.edit().remove("samples").commit()
                listOf("last_sample", "prev_odd", "low_warn", "drop_warn", "cached_detail", "cached_binding", "last_attempt")
                    .forEach(edit::remove)
            }
            edit.putString("account", account)
                .putInt("code", code)
                .putString("verify", verify)
                .putString("name", name)
                .putFloat("threshold", threshold)
                .putFloat("drop_rate", dropRate)
                .putInt("interval", interval)
                .putString("query_preset", presetKey)
                .commit()
        }
        com.menglimi.gdust.v2.work.PowerWorker.schedule(app)
    }

    val hasSession: Boolean get() = portalToken.isNotEmpty() && jobNumber.isNotEmpty()
    val hasPowerBinding: Boolean get() = powerAccount.isNotBlank() && powerCode > 0 && powerRoomVerify.isNotBlank()
    val hasLlm: Boolean get() = llmBase.isNotEmpty() && llmKey.isNotEmpty() && llmModel.isNotEmpty()

    internal fun loadGradeSnapshot(year: String, semester: String, source: GradeSource = GradeSource.TEACHING): DataSnapshot<GradeReport>? {
        val owner = if (source == GradeSource.PORTAL) jobNumber.takeIf { it.isNotBlank() } else gradeSnapshotOwner()
        if (owner == null || webLogoutPending) return null
        val kind = if (source == GradeSource.PORTAL) "portal_grades" else "grades"
        return DataSnapshots.grades(secure.getString(snapshotKey(kind, owner, year, semester), null), year, semester)
    }

    internal fun saveGradeSnapshot(year: String, semester: String, snapshot: DataSnapshot<GradeReport>,
        source: GradeSource = GradeSource.TEACHING): Boolean {
        if (webLogoutPending) return false
        val owner = if (source == GradeSource.PORTAL) jobNumber.takeIf { it.isNotBlank() } ?: return false
            else gradeSnapshotOwner() ?: java.util.UUID.randomUUID().toString().also {
                secure.edit().putString("teaching_snapshot_owner", it).commit()
            }
        val kind = if (source == GradeSource.PORTAL) "portal_grades" else "grades"
        return secure.edit().putString(snapshotKey(kind, owner, year, semester), DataSnapshots.encode(snapshot)).commit()
    }

    private fun gradeSnapshotOwner(): String? = jobNumber.takeIf { it.isNotBlank() }?.let { account ->
        secure.getString(snapshotKey("teaching_owner", account), null)?.takeIf { it.isNotBlank() } ?: account
    } ?: secure.getString("teaching_snapshot_owner", null)?.takeIf { it.isNotBlank() }

    /** 网页教务先于门户确认身份时，把匿名快照归到已确认账号；不复制或丢弃原始资料。 */
    internal fun promoteTeachingSnapshotOwner(account: String) {
        if (jobNumber.isNotBlank() || account.isBlank()) return
        val anonymous = secure.getString("teaching_snapshot_owner", null)?.takeIf { it.isNotBlank() } ?: return
        secure.edit().putString(snapshotKey("teaching_owner", account), anonymous).commit()
    }

    internal val chxCourseSnapshotOwner: String?
        get() = secure.getString("chx_snapshot_owner", null)?.takeIf { it.isNotBlank() }

    /** 只在业务读取成功后切换快照归属，Cookie 候选本身不算认证证据。 */
    internal fun acceptChxSnapshotOwner(uid: String) = synchronized(todoLock) {
        require(uid.isNotBlank())
        val owner = ChxNightBatch.owner(jobNumber, uid)
        val edit = plain.edit().putString("chx_todo_owner", owner)
        if (chxTodoOwner() != owner) {
            edit.remove("chx_tabs").remove("chx_seen_notifications")
                .putString("todos", gson.toJson(loadTodos().filterNot { it.source == "chaoxing" }))
        }
        check(secure.edit().putString("chx_snapshot_owner", uid).commit()) { "未能保存学习通资料归属。" }
        check(edit.commit()) { "未能保存学习通待办归属。" }
    }

    internal fun loadChxCourseSnapshot(uid: String): DataSnapshot<ChxCourseOverview>? {
        if (uid.isBlank() || webLogoutPending) return null
        return DataSnapshots.courses(secure.getString(snapshotKey("chx_courses", uid), null))
    }

    internal fun saveChxCourseSnapshot(uid: String, overview: ChxCourseOverview): Boolean {
        if (uid.isBlank() || webLogoutPending) return false
        val snapshot = DataSnapshot(overview, overview.loadedAt.coerceAtLeast(1L))
        return secure.edit().putString(snapshotKey("chx_courses", uid), DataSnapshots.encode(snapshot))
            .putString("chx_snapshot_owner", uid).commit()
    }

    internal fun loadNoticeSnapshot(source: NoticeSource): DataSnapshot<List<Notice>>? {
        val owner = if (source == NoticeSource.ACADEMIC) "public" else jobNumber.takeIf { it.isNotBlank() } ?: return null
        if (webLogoutPending && source != NoticeSource.ACADEMIC) return null
        return DataSnapshots.notices(secure.getString(snapshotKey("notices", owner, source.name), null))
    }

    internal fun saveNoticeSnapshot(source: NoticeSource, snapshot: DataSnapshot<List<Notice>>): Boolean {
        val owner = if (source == NoticeSource.ACADEMIC) "public" else jobNumber.takeIf { it.isNotBlank() } ?: return false
        if (webLogoutPending && source != NoticeSource.ACADEMIC) return false
        return secure.edit().putString(snapshotKey("notices", owner, source.name), DataSnapshots.encode(snapshot)).commit()
    }

    private fun localDataOwner(create: Boolean = false): String? {
        if (jobNumber.isNotBlank()) return jobNumber
        secure.getString("local_data_owner", null)?.takeIf { it.isNotBlank() }?.let { return it }
        if (!create) return null
        val owner = java.util.UUID.randomUUID().toString()
        return owner.takeIf { secure.edit().putString("local_data_owner", it).commit() }
    }

    // Repository 绑定后，旧页面的同步归档入口也与异步快照共用同一把会话锁。
    internal var aiChatPersistence: AiChatPersistence? = null

    fun loadAiChatJson(): String? = aiChatPersistence?.read() ?: loadAiChatJsonDirect()

    internal fun loadAiChatJsonDirect(): String? {
        val owner = localDataOwner() ?: return null
        return secure.getString(snapshotKey("ai_chat", owner), null)
    }

    fun saveAiChatJson(json: String): Boolean =
        aiChatPersistence?.saveNow(json) ?: saveAiChatJsonDirect(json)

    internal fun saveAiChatJsonDirect(json: String): Boolean {
        if (!com.menglimi.gdust.v2.ui.screens.isValidAiChatJson(json)) return false
        val owner = localDataOwner(create = true) ?: return false
        return secure.edit().putString(snapshotKey("ai_chat", owner), json).commit()
    }

    /** 历史对话只保存在现有加密、账号隔离的私有偏好中，不进入应用备份。 */
    fun loadAiChatHistoryJson(): String? {
        val owner = localDataOwner() ?: return null
        return secure.getString(snapshotKey("ai_chat_history", owner), null)
    }

    /** 无效 JSON 拒绝写入；每账号单独存储，遵循原对话快照的清理范围。 */
    fun saveAiChatHistoryJson(json: String): Boolean {
        if (!com.menglimi.gdust.v2.ui.screens.isValidAiChatHistory(json)) return false
        val owner = localDataOwner(create = true) ?: return false
        return secure.edit().putString(snapshotKey("ai_chat_history", owner), json).commit()
    }

    /** 归档与当前快照进行会话校验，然后以一次加密偏好提交归档并清空当前。 */
    fun archiveAiChatAndResetCurrent(historyJson: String): Boolean =
        aiChatPersistence?.archive(historyJson)
            ?: archiveAiChatAndResetCurrentDirect(historyJson, loadAiChatJsonDirect())

    internal fun archiveAiChatAndResetCurrentDirect(historyJson: String, currentJson: String?): Boolean {
        if (!com.menglimi.gdust.v2.ui.screens.isValidAiChatHistory(historyJson)) return false
        val owner = localDataOwner(create = true) ?: return false
        val historyKey = snapshotKey("ai_chat_history", owner)
        val currentKey = snapshotKey("ai_chat", owner)
        val oldHistory = secure.getString(historyKey, null)
        if (!com.menglimi.gdust.v2.ui.screens.isValidAiChatArchive(historyJson, currentJson, oldHistory)) return false
        return secure.edit().putString(historyKey, historyJson)
            .putString(currentKey, "[]")
            .commit()
    }

    fun loadNoticeSummary(notices: List<Notice>): String? {
        val owner = localDataOwner() ?: return null
        return secure.getString(snapshotKey("notice_summary", owner, gson.toJson(notices)), null)
    }

    fun saveNoticeSummary(notices: List<Notice>, summary: String): Boolean {
        if (summary.isBlank()) return false
        val owner = localDataOwner(create = true) ?: return false
        return secure.edit().putString(snapshotKey("notice_summary", owner, gson.toJson(notices)), summary).commit()
    }

    internal fun loadPowerRooms(account: String, code: Int): DataSnapshot<List<PowerRoom>>? =
        DataSnapshots.powerRooms(secure.getString(snapshotKey("power_rooms", account, code.toString()), null))

    internal fun savePowerRooms(account: String, code: Int, rooms: List<PowerRoom>): Boolean = secure.edit()
        .putString(snapshotKey("power_rooms", account, code.toString()),
            DataSnapshots.encode(DataSnapshot(rooms, System.currentTimeMillis()))).commit()

    private fun snapshotKey(kind: String, vararg values: String): String {
        val source = values.joinToString("") { "${it.length}:$it" }
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(source.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "snapshot_${kind}_$digest"
    }

    /** 手动网页备用导入后复用 WebView 自己的持久 CookieManager 会话；白名单见 ChxSso.isTeachingWebEntry。 */
    fun saveWebImport(pageUrl: String) {
        require(ChxSso.isTeachingWebEntry(pageUrl)) { "只保存学校域名的网页入口" }
        if (jobNumber.isBlank() && gradeSnapshotOwner() == null) secure.edit()
            .putString("teaching_snapshot_owner", java.util.UUID.randomUUID().toString()).apply()
        plain.edit().putString("web_import_page", pageUrl).apply()
    }

    fun loadWebImportPage(): String = plain.getString("web_import_page", "").orEmpty()

    fun clearWebImportPage() { plain.edit().remove("web_import_page").apply() }

    fun clearPortalSession() {
        secure.edit().remove("token").apply()
    }

    var webLogoutPending: Boolean
        get() = plain.getBoolean("web_logout_pending", false)
        set(value) = plain.edit().putBoolean("web_logout_pending", value).apply()

    internal fun clearAccountSession(preserveSnapshots: Boolean = false) {
        val secureEdit = secure.edit().remove("token").remove("ticket").remove("job").remove("name")
            .remove("chx_cookie").remove("birthday_account").remove("birthday_month_day").remove("birthday_shown")
            .remove("teaching_snapshot_owner").remove("chx_snapshot_owner").remove("local_data_owner")
        secure.all.keys.filter { (!preserveSnapshots && it.startsWith("snapshot_")) ||
            it.startsWith("snapshot_ai_chat_") || it.startsWith("snapshot_ai_chat_history_") ||
            it.startsWith("snapshot_notice_summary_") }.forEach(secureEdit::remove)
        secureEdit.apply()
        plain.edit().remove("blocks").remove("calendar").remove("schedule_source")
            .remove("web_import_page").remove("chx_cookie_at").remove("last_sync_at")
            .remove("chx_tabs").remove("chx_seen_notifications").remove("chx_todo_owner")
            .remove("notice_read_at").putBoolean("web_logout_pending", true).apply()
        updateTodos { items -> items.filterNot { it.source == "chaoxing" } }
        plain.edit().remove("last_auto_sync_attempt_at").remove("auto_sync_needs_login").apply()
    }

    // ── 备份与恢复：只含课表/校历/待办/采样/偏好；不含登录凭证与密码 ──

    fun exportBackup(): String {
        val payload = mapOf(
            "app" to "gdust-v2",
            "schema" to 1,
            "exportedAt" to System.currentTimeMillis(),
            "calendar" to plain.getString("calendar", null),
            "blocks" to plain.getString("blocks", null),
            "schedule_source" to schoolScheduleSource,
            "todos" to plain.getString("todos", null),
            "samples" to plain.getString("samples", null),
            "term_start" to schoolTermStartDate,
            "term_weeks" to schoolTermWeeks,
            "term_week" to schoolTermCurrentWeek,
            "start_tab" to startTab,
            "theme_mode" to (plain.getString("theme_mode", "SYSTEM") ?: "SYSTEM"),
            "ui_style" to uiStyle,
            "card_refraction" to cardRefraction,
            "card_edge_rim" to cardEdgeRim,
            "card_blur_px" to cardBlurPx,
            "card_surface_alpha" to cardSurfaceAlpha,
            "card_text_color" to cardTextColor,
            "monet_enabled" to monetEnabled,
            "sample_interval" to sampleIntervalMinutes,
            "power_query_preset" to powerQueryPreset.key,
            "warn_th" to warnThreshold,
            "warn_drop" to warnDropRate,
            "power" to if (hasPowerBinding) mapOf(
                "account" to powerAccount, "code" to powerCode,
                "verify" to powerRoomVerify, "name" to powerRoomName,
            ) else null,
        )
        return gson.toJson(payload)
    }

    /** 恢复备份并返回条目摘要；结构不认识的字段忽略，坏文件抛异常。 */
    fun importBackup(json: String): String {
        val root = runCatching { gson.fromJson(json, Map::class.java) as Map<*, *> }
            .getOrElse { error("备份文件格式无效") }
        require(root["app"] == "gdust-v2") { "不是本应用的备份文件" }
        val edit = plain.edit()
        (root["calendar"] as? String)?.let { raw ->
            runCatching { com.google.gson.JsonParser.parseString(raw).asJsonObject }.getOrNull()
                ?.let { edit.putString("calendar", raw) }
        }
        (root["blocks"] as? String)?.let { raw ->
            runCatching { com.google.gson.JsonParser.parseString(raw).asJsonArray }.getOrNull()
                ?.let { edit.putString("blocks", raw) }
        }
        (root["schedule_source"] as? String)?.takeIf { it.length <= 64 }?.let { edit.putString("schedule_source", it) }
        val restoredTodosJson = (root["todos"] as? String)?.let { raw ->
            // 先校验可解析再在 todoLock 内落盘，防止损坏片段覆盖既有待办。
            runCatching { com.google.gson.JsonParser.parseString(raw).asJsonArray }.getOrNull()?.let { raw }
        }
        val restoredSamples = (root["samples"] as? String)?.let { raw ->
            runCatching { com.google.gson.JsonParser.parseString(raw).asJsonArray }.getOrNull()?.let { raw }
        }
        (root["term_start"] as? String)?.let { edit.putString("term_start", it) }
        (root["term_weeks"] as? Double)?.takeIf { it.isFinite() }?.let { edit.putInt("term_weeks", it.toInt().coerceIn(0, 52)) }
        (root["term_week"] as? Double)?.takeIf { it.isFinite() }?.let { edit.putInt("term_week", it.toInt().coerceIn(0, 52)) }
        (root["start_tab"] as? Double)?.takeIf { it.isFinite() }?.let { edit.putInt("start_tab", it.toInt().coerceIn(0, 3)) }
        (root["theme_mode"] as? String)?.let {
            edit.putString("theme_mode", com.menglimi.gdust.v2.ui.AppThemeMode.fromKey(it).key)
        }
        (root["ui_style"] as? String)?.let {
            edit.putString("ui_style", com.menglimi.gdust.v2.ui.AppMaterialStyle.fromKey(it).key)
        }
        (root["card_refraction"] as? String)?.let {
            edit.putString("card_refraction", com.menglimi.gdust.v2.ui.CardRefractionLevel.fromKey(it).key)
        }
        (root["card_edge_rim"] as? Boolean)?.let { edit.putBoolean("card_edge_rim", it) }
        (root["card_blur_px"] as? Number)?.let { edit.putFloat("card_blur_px", it.toFloat().coerceIn(0f, 24f)) }
        (root["card_surface_alpha"] as? Number)?.let { edit.putFloat("card_surface_alpha", it.toFloat().coerceIn(0.12f, 0.92f)) }
        (root["card_text_color"] as? String)?.let {
            edit.putString("card_text_color", com.menglimi.gdust.v2.ui.CardTextColorMode.fromKey(it).key)
        }
        (root["monet_enabled"] as? Boolean)?.let { edit.putBoolean("monet_enabled", it) }
        (root["sample_interval"] as? Double)?.let {
            edit.putInt("sample_interval", it.toInt().coerceIn(15, 120))
                .putString("power_query_preset", PowerQueryPreset.CUSTOM.key)
        }
        (root["power_query_preset"] as? String)?.let {
            edit.putString("power_query_preset", PowerQueryPreset.fromKey(it).key)
        }
        (root["warn_th"] as? Double)?.toFloat()?.takeIf { it.isFinite() && it >= 0f }
            ?.let { edit.putFloat("warn_th", it) }
        (root["warn_drop"] as? Double)?.toFloat()?.takeIf { it.isFinite() && it > 0f }
            ?.let { edit.putFloat("warn_drop", it) }
        (root["power"] as? Map<*, *>)?.let { p ->
            secure.edit()
                .putString("pacc", p["account"]?.toString().orEmpty())
                .putInt("pcode", (p["code"] as? Double)?.toInt() ?: 0)
                .putString("prv", p["verify"]?.toString().orEmpty())
                .putString("prn", p["name"]?.toString().orEmpty())
                .apply()
        }
        edit.apply()
        if (restoredTodosJson != null) {
            synchronized(todoLock) {
                plain.edit().putString("todos", restoredTodosJson).commit()
            }
        }
        publishPowerWorkerConfig()
        restoredSamples?.let { plain.edit().putString("samples", it).apply() }
        val blocks = loadBlocks().size
        val todos = loadTodos().size
        return "课表 $blocks 张卡 · 待办 $todos 条 · 偏好与水电绑定已恢复"
    }
}

/** 成功加载且识别作业详情页；deadlineMillis=0 表示详情没有可用截止时间。 */
internal data class ChxWorkDetailParseResult(val deadlineMillis: Long)

/** 非作业详情页返回 null；已识别详情即使没有截止时间也是成功解析。 */
internal fun parseChxWorkDetail(html: String, nowMillis: Long): ChxWorkDetailParseResult? {
    val detail = org.jsoup.Jsoup.parse(html).selectFirst(".infoHead") ?: return null
    return ChxWorkDetailParseResult(ChxWorkParser.parseDeadlineMillis(detail.outerHtml(), nowMillis))
}

/** 会话门面：所有数据操作的唯一入口。 */
class Repository(context: Context) {

    private val app = context.applicationContext
    val store = Store(context)
    private val sessionGuard = SessionGuard()
    private val aiChatPersistence = AiChatPersistence(
        guard = sessionGuard,
        currentAccount = { store.jobNumber },
        readCurrent = store::loadAiChatJsonDirect,
        writeCurrent = store::saveAiChatJsonDirect,
        archiveAndReset = store::archiveAiChatAndResetCurrentDirect,
    ).also { store.aiChatPersistence = it }
    private val mutableSessionVersion = MutableStateFlow(0L)
    val sessionVersion = mutableSessionVersion.asStateFlow()
    private val mutableAccountLogin = MutableStateFlow(if (store.hasSession) AccountLoginState.UNVERIFIED else AccountLoginState.SIGNED_OUT)
    val accountLogin = mutableAccountLogin.asStateFlow()
    private val accountCheckMutex = Mutex()
    private var accountCheckedAt = 0L
    private val mutableChxSessionVersion = MutableStateFlow(0L)
    val chxSessionVersion = mutableChxSessionVersion.asStateFlow()
    @Volatile private var clearingChxSession = false
    private val authenticationMutex = Mutex()
    private val scheduleSync = ScheduleSyncCoordinator(sessionGuard)
    private val foregroundSessions = ForegroundSessionMaintenance()
    private val webCleanupMutex = Mutex()
    private val chxSessionMutex = Mutex()
    private val chxRequests = ChxRequestControl(onPause = { identity, pause ->
        val uid = identity.uid
        if (uid != null) {
            store.blockChxNight(ChxNightBatch.owner(store.jobNumber, uid), pause.retryAt)
        } else if (pause.retryAt > 0L) {
            store.blockChxNight(store.chxNightOwner(), pause.retryAt)
        }
    }, onRecovered = { identity ->
        identity.uid?.let { uid -> store.clearChxNightBlock(ChxNightBatch.owner(store.jobNumber, uid)) }
    })
    private val chxWorkSync = ChxWorkSync()
    private val chxWorkMutex = Mutex()
    val chxRequestPause = chxRequests.pause
    private val api = GdustApi()
    private val teachingSso = TeachingSsoClient()
    private val gdustTimetablePackRepository = GdustTimetablePackRepository(app)
    /** 登录后教务会话 Cookie 持久化在这里；后续同步、续租、定时任务共用。 */
    val teachingCookies = PersistentCookieJar(context)

    // ── 三服务连接状态：进程内 StateFlow，模型与转换见 SchoolServicesState.kt ──
    private val mutableServiceConnections = MutableStateFlow(SchoolServicesState())

    /** 转换器锁内统一发布：StateFlow 只在 tracker 更新点写入，不会回退到旧快照。 */
    private val servicesTracker = SchoolServicesTracker {
        mutableServiceConnections.value = it
    }

    /** UI 订阅：门户/教务/学习通独立认证状态与读取问题；首次访问即完成版本绑定与 store 恢复（SAVED）。 */
    val serviceConnections: StateFlow<SchoolServicesState>
        get() {
            ensureServicesBound()
            return mutableServiceConnections
        }

    internal fun portalSession(): PortalSession? {
        val version = sessionGuard.current()
        return sessionGuard.withCurrent(version) {
            if (!store.hasSession || store.webLogoutPending) null
            else PortalSession(store.jobNumber, store.portalToken, version)
        }
    }

    fun isCurrentSession(version: Long): Boolean = sessionGuard.current() == version

    internal fun <T> withCurrentSession(version: Long, block: () -> T): T = sessionGuard.withCurrent(version, block)

    /** 同步交接不可变快照给进程队列；worker 在 SessionGuard 锁内再次核对版本和账号后写盘。 */
    internal fun enqueueAiChatSave(version: Long, account: String, json: String): Boolean =
        aiChatPersistence.enqueue(version, account, json)

    /** WebView 重新认证前使旧课程请求过期，不清除正在复用的网页 Cookie。 */
    fun invalidateChxRequests() = synchronized(sessionGuard) {
        mutableChxSessionVersion.value++
        chxWorkSync.invalidate()
        // 只作废学习通进行中的检查，保留已经验证的连接状态及同 UID 恢复目标。
        ensureServicesBound()
        servicesTracker.bindChx(mutableChxSessionVersion.value)
    }

    /** 只有实时网页有效会话的 UID 才能绑定业务；请求版本失效不等同于身份变化。 */
    private suspend fun currentChxIdentity(version: Long, chxVersion: Long): ChxRequestControl.Identity =
        withContext(Dispatchers.Main.immediate) {
            webCleanupMutex.withLock {
                sessionGuard.withCurrent(version) {
                    if (store.webLogoutPending || clearingChxSession || chxSessionVersion.value != chxVersion) {
                        throw CancellationException("学习通登录状态已变更")
                    }
                    val uid = DataSnapshots.cookieOwner(ChxWebSession.candidateCookie())
                        ?: throw AuthFailed(401, "请先登录学习通")
                    bindChxRequestIdentity(uid)
                }
            }
        }

    private fun bindChxRequestIdentity(uid: String): ChxRequestControl.Identity {
        val identity = chxRequests.bindIdentity(uid)
        store.bindChxNightOwner(ChxNightBatch.owner(store.jobNumber, uid))
        chxRequests.restoreCooldown(store.chxNightRetryAt())
        return identity
    }

    /** HTTP 早锁存只核对身份，不检查 Job 或普通请求版本，以保留同身份取消后收到的暂停。 */
    private fun checkChxIdentity(expected: ChxRequestControl.Identity) {
        chxRequests.checkIdentity(expected)
        val uid = DataSnapshots.cookieOwner(ChxWebSession.candidateCookie())
        if (uid != expected.uid) {
            if (uid != null) chxRequests.bindIdentity(uid)
            throw CancellationException("学习通身份已变更")
        }
        chxRequests.checkIdentity(expected)
    }

    internal fun saveWebSession(pageUrl: String, version: Long, generation: Long? = null): Boolean =
        sessionGuard.withCurrent(version) {
            if (store.webLogoutPending || !TeachingEndpoints.isLandingPage(pageUrl)) return@withCurrent false
            store.saveWebImport(pageUrl.substringBefore('?').substringBefore('#'))
            store.automaticSyncNeedsLogin = false
            applyServicePatch(SchoolService.TEACHING, version, null, ServiceAuthStatus.SAVED, null,
                System.currentTimeMillis(), generation)
            true
        }

    /** 继续学校网页认证时保留同一 CookieManager；只在尚未完成退出清理时先清理。 */
    internal suspend fun prepareSchoolWebLogin(): Long = authenticationMutex.withLock {
        currentCoroutineContext().ensureActive()
        val version = sessionGuard.current()
        if (store.webLogoutPending) check(clearWebLoginData()) { "旧网页会话尚未清除，请重试退出后再登录。" }
        currentCoroutineContext().ensureActive()
        sessionGuard.withCurrent(version) {
            // 历史版本曾持久化一次性票据；新流程绝不拿它续换或跨服务使用。
            store.casTicket = ""
            invalidateChxRequests()
        }
        version
    }

    /** 门户网页自己消费 ticket 后，只桥接最终 TOKEN，并用门户身份接口独立确认。 */
    internal suspend fun acceptPortalWebSession(token: String, version: Long, generation: Long? = null): Boolean =
        withContext(Dispatchers.Main.immediate) {
        if (generation == null) return@withContext withServiceProbe(SchoolService.PORTAL, version, null) {
            acceptPortalWebSession(token, version, it)
        }
        currentCoroutineContext().ensureActive()
        sessionGuard.withCurrent(version) { check(!store.webLogoutPending) }
        val identity = runCatching { api.userInfo(token) }
        identity.exceptionOrNull()?.let { failure ->
            if (failure is CancellationException) throw failure
            recordServiceFailure(SchoolService.PORTAL, version, null, failure, generation)
        }
        val (account, name) = identity.getOrThrow()
        currentCoroutineContext().ensureActive()
        if (account.isBlank() || account.equals("guest", ignoreCase = true)) {
            // TOKEN 被换出 guest 身份：明确拒绝，不是网络问题。
            applyServicePatch(SchoolService.PORTAL, version, null, ServiceAuthStatus.AUTH_REQUIRED, null,
                System.currentTimeMillis(), generation)
            return@withContext false
        }
        sessionGuard.withCurrent(version) {
            check(!store.webLogoutPending)
            if (!servicesTracker.accepts(SchoolService.PORTAL, version, null, generation)) {
                throw CancellationException("门户验证状态已变更")
            }
            if (store.jobNumber.isNotBlank() && store.jobNumber != account) throw SchoolAccountMismatchException()
            store.promoteTeachingSnapshotOwner(account)
            store.portalToken = token
            store.jobNumber = account
            store.realName = name
            mutableAccountLogin.value = AccountLoginState.VALID
            accountCheckedAt = android.os.SystemClock.elapsedRealtime()
            applyServicePatch(SchoolService.PORTAL, version, null, ServiceAuthStatus.VERIFIED, null,
                System.currentTimeMillis(), generation)
        }
        true
    }

    /** 用 CookieManager 针对精确课表 URL 取 Cookie，教务自己返回业务 JSON 后才保存入口。 */
    internal suspend fun verifyTeachingWebSession(pageUrl: String, version: Long, generation: Long? = null): Boolean? =
        withContext(Dispatchers.Main.immediate) {
            if (generation == null) return@withContext withServiceProbe(SchoolService.TEACHING, version, null) {
                verifyTeachingWebSession(pageUrl, version, it)
            }
            val probeJob = currentCoroutineContext()[Job]
            fun checkSession() {
                probeJob?.ensureActive()
                sessionGuard.withCurrent(version) {
                    if (store.webLogoutPending || !servicesTracker.accepts(SchoolService.TEACHING, version, null, generation)) {
                        throw CancellationException("网页登录状态已变更")
                    }
                }
            }
            checkSession()
            val request = teachingProbeRequest(pageUrl, store.loadSchoolCalendar()) ?: run {
                // 连验证请求都构造不出来：无会话材料，不是明确拒绝。
                applyServicePatch(SchoolService.TEACHING, version, null, ServiceAuthStatus.NOT_CONNECTED, null,
                    System.currentTimeMillis(), generation)
                return@withContext false
            }
            val hasCookie = webCleanupMutex.withLock {
                checkSession()
                !android.webkit.CookieManager.getInstance().getCookie(request.url.toString()).isNullOrBlank()
            }
            if (!hasCookie) {
                applyServicePatch(SchoolService.TEACHING, version, null, ServiceAuthStatus.NOT_CONNECTED, null,
                    System.currentTimeMillis(), generation)
                return@withContext false
            }
            val client = SessionHttpClient(allowedUrl = { it == request.url }, checkSession = ::checkSession,
                webCookieMutex = webCleanupMutex)
            var verificationFailed = false
            val verified = try {
                teachingSessionEvidence(client.execute(request))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                // 保留失败证据：网络不可达与业务/格式失败分开，不吞成“不确定”。
                recordServiceFailure(SchoolService.TEACHING, version, null, e, generation)
                verificationFailed = true
                null
            }
            checkSession()
            when (verified) {
                true -> {
                    saveWebSession(pageUrl, version, generation)
                    applyServicePatch(SchoolService.TEACHING, version, null, ServiceAuthStatus.VERIFIED, null,
                        System.currentTimeMillis(), generation)
                }
                false -> applyServicePatch(SchoolService.TEACHING, version, null, ServiceAuthStatus.AUTH_REQUIRED,
                    null, System.currentTimeMillis(), generation)
                null -> if (!verificationFailed) {
                    applyServicePatch(SchoolService.TEACHING, version, null, null, ServiceProblem.UNCONFIRMED,
                        System.currentTimeMillis(), generation)
                }
            }
            verified
        }

    /** 仅跟随当前已认证教务页面的只读个人信息菜单；获取不到生日不影响服务连接。 */
    suspend fun refreshTeachingBirthday(): Boolean = withContext(Dispatchers.IO) {
        val version = sessionGuard.current()
        val probeJob = currentCoroutineContext()[Job]
        val (account, pageUrl) = sessionGuard.withCurrent(version) { store.jobNumber to store.loadWebImportPage() }
        if (account.isBlank() || !TeachingEndpoints.isLandingPage(pageUrl)) return@withContext false
        val base = TeachingEndpoints.baseForPage(pageUrl) ?: return@withContext false
        val page = pageUrl.toHttpUrl().newBuilder().query(null).fragment(null).build()
        fun checkSession() {
            probeJob?.ensureActive()
            sessionGuard.withCurrent(version) {
                if (store.webLogoutPending || store.jobNumber != account) throw CancellationException("网页登录状态已变更")
            }
        }
        try {
            val http = SessionHttpClient(allowedUrl = { TeachingBirthdayApi.isAllowed(base, page, it) },
                checkSession = ::checkSession, webCookieMutex = webCleanupMutex)
            val birthday = TeachingBirthdayApi(http::execute).load(page.toString(), account) ?: return@withContext false
            checkSession()
            sessionGuard.withCurrent(version) { store.saveBirthday(birthday, account) }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    internal fun saveChxCandidate(cookie: String, version: Long, chxVersion: Long): Boolean = sessionGuard.withCurrent(version) {
        if (store.webLogoutPending || clearingChxSession || chxSessionVersion.value != chxVersion ||
            !ChxSso.hasSessionCookie(cookie)) return@withCurrent false
        if (store.chxCookie != cookie) store.saveChxCookie(cookie)
        true
    }

    private fun teachingSessionJar(version: Long) = object : okhttp3.CookieJar {
        override fun loadForRequest(url: okhttp3.HttpUrl) = sessionGuard.withCurrent(version) {
            teachingCookies.loadForRequest(url)
        }
        override fun saveFromResponse(url: okhttp3.HttpUrl, cookies: List<okhttp3.Cookie>) {
            sessionGuard.withCurrent(version) { teachingCookies.saveFromResponse(url, cookies) }
        }
    }

    private fun resetAccountSession(preserveSnapshots: Boolean = false): Long = synchronized(sessionGuard) {
        val version = sessionGuard.invalidate()
        sessionGuard.withCurrent(version) {
            teachingCookies.clear()
            store.clearAccountSession(preserveSnapshots)
            mutableAccountLogin.value = AccountLoginState.SIGNED_OUT
            accountCheckedAt = 0L
            if (!preserveSnapshots) lastSsoTicket = null
            invalidateChxRequests()
            chxRequests.invalidateIdentity()
            mutableSessionVersion.value = version
        }
        // 账号会话重置：三服务全部回到无候选；旧账号版本此后不能再写状态。
        servicesTracker.bindAccount(version) { SchoolServicesState() }
        // chx 版本与账号版本同步登记，否则重置后的 CHX 补丁会被版本校验拒绝。
        servicesTracker.bindChx(mutableChxSessionVersion.value)
        version
    }

    /** 本机退出：立刻隔离旧请求，随后等待 WebView 完成清理。个人偏好与手动待办保留。 */
    suspend fun logout(): Boolean = withContext(NonCancellable + Dispatchers.Main.immediate) {
        resetAccountSession()
        com.menglimi.gdust.v2.work.ScheduleSyncWorker.clearAuthNotification(app)
        com.menglimi.gdust.v2.work.ScheduleSyncWorker.cancel(app)
        com.menglimi.gdust.v2.work.LessonReminderWorker.cancel(app)
        val cleared = clearWebLoginData()
        try {
            com.menglimi.gdust.v2.widget.WidgetRefresher.refreshAll(app)
        } catch (_: Exception) { /* 小组件刷新失败不阻止本机退出。 */ }
        cleared
    }

    private suspend fun clearWebLoginData(): Boolean = webCleanupMutex.withLock {
        withContext(Dispatchers.Main.immediate) {
            try {
                val cm = android.webkit.CookieManager.getInstance()
                val completed = withTimeoutOrNull(5_000L) {
                    suspendCancellableCoroutine { continuation ->
                        cm.removeAllCookies {
                            if (continuation.isActive) continuation.resume(true)
                        }
                    }
                } == true
                cm.flush()
                android.webkit.WebStorage.getInstance().deleteAllData()
                val cleared = completed && !cm.hasCookies()
                store.webLogoutPending = !cleared
                cleared
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
        }
    }

    private suspend fun beginLogin(): Long {
        val version = sessionGuard.current()
        // 认证失败、取消或断网均不动现有资料；只有显式退出遗留的清理需要先完成。
        if (store.webLogoutPending) check(clearWebLoginData()) { "旧网页会话尚未清除，请重试退出后再登录。" }
        currentCoroutineContext().ensureActive()
        sessionGuard.withCurrent(version) { }
        return version
    }

    /** 校历：优先本机缓存；没有再找门户；都没有就给可操作提示。 */
    private fun calendarForSync(raw: CalendarInfo, semester: String? = null): CalendarInfo = DataSnapshots.calendarForSync(
        raw, semester, store.schoolTermStartDate, store.schoolTermWeeks, store.schoolTermCurrentWeek,
    )

    private suspend fun resolveOptionalCalendar(version: Long): CalendarInfo? {
        sessionGuard.withCurrent(version) { store.loadSchoolCalendar() }?.let { return it }
        val portal = portalSession()
        if (portal != null) {
            try {
                return api.calendar(portal.token, portal.account)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) { }
        }
        sessionGuard.withCurrent(version) { }
        return null
    }

    /** 兼容旧调用入口；一次性 ticket 已消费，续租只能复用真实会话或重新走学校 SSO。 */
    suspend fun syncTermWithLogin(): Pair<CalendarInfo, List<CourseBlock>> {
        sessionGuard.withCurrent(sessionGuard.current()) { store.casTicket = "" }
        if (!hasTeachingSession()) {
            applyServicePatch(SchoolService.TEACHING, sessionGuard.current(), null, ServiceAuthStatus.NOT_CONNECTED,
                null, System.currentTimeMillis())
            throw AuthFailed(401, "请完成学校统一登录，自动连接教务后再同步。")
        }
        return syncTermWithCookies()
    }

    /** 四小时维护期限与电量调度共用；失败退避不改变上次成功时间，重开 App 不推迟期限。 */
    fun nextAutomaticSyncAt(now: Long = System.currentTimeMillis()): Long? = automaticSyncSchedule(now).second

    private fun automaticSyncSchedule(now: Long): Pair<AutomaticSyncBlockReason?, Long?> {
        val reason = automaticSyncBlockReason(
            enabled = store.autoSyncEnabled,
            webLogoutPending = store.webLogoutPending,
            authenticationNeedsLogin = store.automaticSyncNeedsLogin,
            hasSchoolAccount = store.jobNumber.isNotBlank(),
            hasSchoolSession = store.hasSession || TeachingEndpoints.isLandingPage(store.loadWebImportPage()),
        )
        val nextAt = if (reason == null) ScheduleSyncPolicy.nextAt(now, store.lastSyncAt, store.lastAutoSyncAttemptAt)
            else null
        return reason to nextAt
    }

    /**
     * Read-only local snapshot for the maintenance settings row. WorkManager is queried via Flow on IO;
     * unlike [recheckAutomaticMaintenance], this method never enqueues work or contacts school services.
     */
    suspend fun automaticMaintenanceStatus(): AutomaticMaintenanceStatus = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val (blockReason, nextSyncAt) = automaticSyncSchedule(now)
        val powerMirror = store.automaticMaintenanceMirror("gdust_power", "scheduled_generation")
        val scheduleMirror = store.automaticMaintenanceMirror("gdust_schedule_sync", "generation")
        val chain = automaticMaintenanceChain(powerMirror.generation, scheduleMirror.generation)
        val manager = runCatching { WorkManager.getInstance(app) }.getOrNull()
        suspend fun state(name: String, mirror: AutomaticMaintenanceMirror): AutomaticMaintenanceWorkState? {
            val generation = mirror.generation ?: return null
            if (manager == null) return AutomaticMaintenanceWorkState.UNKNOWN
            return try {
                val work = manager.getWorkInfosForUniqueWorkFlow(name).first()
                automaticMaintenanceWorkState(generation, work.map { info ->
                    val matchedGeneration = automaticMaintenanceGenerationFromTags(info.tags).orEmpty()
                    matchedGeneration to when (info.state) {
                        WorkInfo.State.ENQUEUED -> AutomaticMaintenanceWorkState.ENQUEUED
                        WorkInfo.State.RUNNING -> AutomaticMaintenanceWorkState.RUNNING
                        WorkInfo.State.BLOCKED -> AutomaticMaintenanceWorkState.BLOCKED
                        WorkInfo.State.SUCCEEDED -> AutomaticMaintenanceWorkState.SUCCEEDED
                        WorkInfo.State.FAILED -> AutomaticMaintenanceWorkState.FAILED
                        WorkInfo.State.CANCELLED -> AutomaticMaintenanceWorkState.CANCELLED
                    }
                })
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                AutomaticMaintenanceWorkState.UNKNOWN
            }
        }
        val powerState = state("gdust_power_chain", powerMirror)
        val scheduleState = state("gdust_schedule_sync_chain", scheduleMirror)
        AutomaticMaintenanceStatus(
            enabled = store.autoSyncEnabled,
            syncEligible = blockReason == null,
            blockReason = blockReason,
            nextSyncAt = nextSyncAt,
            scheduledWakeAt = listOfNotNull(powerMirror.scheduledAt, scheduleMirror.scheduledAt).minOrNull(),
            hasScheduledWorkMirror = hasAutomaticMaintenanceScheduledMirror(powerMirror, scheduleMirror),
            powerBinding = store.hasPowerBinding,
            powerPreset = store.powerQueryPreset,
            lastSuccessfulSyncAt = store.lastSyncAt.takeIf { it > 0L },
            lastAttemptAt = store.lastAutoSyncAttemptAt.takeIf { it > 0L },
            authPaused = blockReason == AutomaticSyncBlockReason.AUTHENTICATION_REQUIRED,
            chain = chain,
            powerWorkState = powerState,
            scheduleWorkState = scheduleState,
        )
    }

    /** Explicit user action to repair stale WorkManager state; no network/auth bypass is performed. */
    suspend fun recheckAutomaticMaintenance(): AutomaticMaintenanceStatus {
        val current = automaticMaintenanceStatus()
        if (automaticMaintenanceNeedsRepair(current)) {
            withContext(Dispatchers.IO) { com.menglimi.gdust.v2.work.PowerWorker.recheck(app) }
        }
        return automaticMaintenanceStatus()
    }

    /** 快照写盘与附加状态检查在 IO 上的同一个会话临界区完成。 */
    private suspend fun persistScheduleOnIo(
        version: Long,
        calendar: CalendarInfo,
        blocks: List<CourseBlock>,
        source: String,
        syncedAt: Long,
        beforeSave: () -> Unit = {},
    ) = scheduleSync.persist(version) {
        beforeSave()
        store.saveSchedule(calendar, blocks, source, syncedAt)
    }

    /** 每四小时用学校 SSO 维护会话并拉整学期；与前台/电量请求串行去重。 */
    suspend fun syncTermSilentlyIfDue(): Pair<CalendarInfo, List<CourseBlock>>? = scheduleSync.withLock {
        val version = sessionGuard.current()
        val now = System.currentTimeMillis()
        val due = nextAutomaticSyncAt(now) ?: return@withLock null
        if (due > now) return@withLock null
        checkAutomaticSync(version)
        sessionGuard.withCurrent(version) { store.lastAutoSyncAttemptAt = now }
        val renewal = runCatching { renewSchoolSession(version, background = true) }
        renewal.exceptionOrNull()?.let {
            if (it is CancellationException || it is SchoolAccountMismatchException) throw it
        }
        checkAutomaticSync(version)
        val (cal, blocks) = try {
            readTermWithCookies(version)
        } catch (error: AuthFailed) {
            // 会话恢复遇到网络/维护异常时，不把它伪装成需要用户重新绑定。
            val failure = renewal.exceptionOrNull()
            if (failure != null && failure !is AuthFailed) throw failure
            sessionGuard.withCurrent(version) {
                checkAutomaticSync(version)
                store.automaticSyncNeedsLogin = true
            }
            throw error
        }
        persistScheduleOnIo(version, cal, blocks, "zf_term", System.currentTimeMillis()) {
            checkAutomaticSync(version)
            store.automaticSyncNeedsLogin = false
        }
        cal to blocks
    }

    private fun checkAutomaticSync(version: Long) {
        sessionGuard.withCurrent(version) {
            if (!store.autoSyncEnabled || store.webLogoutPending) throw CancellationException("自动同步已停止")
        }
    }

    /** 门户与教务前台维护须先开启；学习通继续沿用其独立暂停规则。 */
    suspend fun maintainForegroundSessions(): Set<SchoolService> = withContext(Dispatchers.Main.immediate) {
        val version = sessionGuard.current()
        val automaticMaintenance = store.autoSyncEnabled
        val services = if (automaticMaintenance) SchoolService.entries.toSet() else setOf(SchoolService.CHX)
        val requestJob = currentCoroutineContext()[Job]
        fun checkSession() {
            requestJob?.ensureActive()
            sessionGuard.withCurrent(version) {
                if (store.webLogoutPending || store.autoSyncEnabled != automaticMaintenance) {
                    throw CancellationException("学校自动维护设置已变更")
                }
            }
        }
        val ready = foregroundSessions.run(version,
            hasContext = {
                !store.webLogoutPending && (store.jobNumber.isNotBlank() || store.hasSession ||
                    hasTeachingSession() || store.hasChxSession || ChxWebSession.hasCasWebSession())
            },
            checkCurrent = ::checkSession,
            probe = { service ->
                if (service == SchoolService.CHX && (clearingChxSession || chxRequestPause.value != null)) null
                else {
                    refreshServiceConnection(service)
                    val status = serviceConnections.value[service]
                    when {
                        status.problem != null -> null
                        status.auth == ServiceAuthStatus.VERIFIED -> true
                        status.auth in setOf(ServiceAuthStatus.AUTH_REQUIRED, ServiceAuthStatus.NOT_CONNECTED) -> false
                        else -> null
                    }
                }
            },
            canRenew = { service ->
                ChxWebSession.hasCasWebSession() && (service != SchoolService.CHX ||
                    (!clearingChxSession && chxRequestPause.value == null &&
                        !store.chxNightBlocked(store.chxNightOwner())))
            },
            renew = { missing -> renewSchoolServices(version, services = missing, checkAdditional = ::checkSession) },
            services = services,
        )
        checkSession()
        sessionGuard.withCurrent(version) {
            if (SchoolService.TEACHING in ready) store.automaticSyncNeedsLogin = false
        }
        ready
    }

    private suspend fun renewSchoolSession(version: Long, background: Boolean = false) {
        val result = renewSchoolServices(version, background)
        // 门户不可用不能遮蔽独立教务恢复的业务结果。
        requireNotNull(result[SchoolService.TEACHING]).getOrThrow()
    }

    private suspend fun renewSchoolServices(
        version: Long,
        background: Boolean = false,
        services: List<SchoolService> = listOf(SchoolService.PORTAL, SchoolService.TEACHING),
        checkAdditional: () -> Unit = {},
    ): Map<SchoolService, Result<Unit>> = authenticationMutex.withLock {
        val requestJob = currentCoroutineContext()[Job]
        val chxVersion = chxSessionVersion.value
        fun checkSession() {
            requestJob?.ensureActive()
            sessionGuard.withCurrent(version) {
                if (store.webLogoutPending) throw CancellationException("学校登录状态已变更")
            }
            if (background) checkAutomaticSync(version)
            checkAdditional()
        }
        checkSession()
        val page = sessionGuard.withCurrent(version) { store.loadWebImportPage() }
        var generation: Long? = null
        var chxWebOwner: Any? = null
        fun checkService(service: SchoolService) {
            checkSession()
            if (!servicesTracker.accepts(service, version,
                    if (service == SchoolService.CHX) chxVersion else null, requireNotNull(generation))) {
                throw CancellationException("服务验证状态已变更")
            }
            if (service == SchoolService.CHX) {
                if (clearingChxSession || chxSessionVersion.value != chxVersion) {
                    throw CancellationException("学习通登录状态已变更")
                }
                chxRequests.check()
                if (store.chxNightBlocked(store.chxNightOwner())) {
                    throw ChxCourseReadException("学习通请求已暂停，请完成网页验证后重试。")
                }
            }
        }
        SchoolSessionRenewal(app, ::checkSession,
            acceptPortal = { token ->
                checkService(SchoolService.PORTAL)
                acceptPortalWebSession(token, version, generation).also { checkSession() }
            },
            verifyTeaching = { url ->
                checkService(SchoolService.TEACHING)
                verifyTeachingWebSession(url, version, generation).also { checkSession() }
            },
            verifyChx = {
                checkService(SchoolService.CHX)
                chxSessionAlive(generation).also { checkSession() }
            },
            checkService = ::checkService,
            onChxHttpError = { response ->
                chxWebOwner?.let { chxRequests.recordResponse(it, response) }
            },
            runService = { service, action ->
                withServiceProbe(service, version, if (service == SchoolService.CHX) chxVersion else null) { probe ->
                    generation = probe
                    AppActivityLog.record("AUTH", service.name, "STARTED")
                    if (service == SchoolService.CHX) {
                        DataSnapshots.cookieOwner(ChxWebSession.candidateCookie())?.let(::bindChxRequestIdentity)
                        val identity = chxRequests.currentIdentity()
                        chxWebOwner = chxRequests.webOwner {
                            sessionGuard.withCurrent(version) {
                                if (store.webLogoutPending || clearingChxSession) {
                                    throw CancellationException("学习通身份已变更")
                                }
                            }
                            if (identity.uid != null) checkChxIdentity(identity)
                        }
                    }
                    try {
                        action().also { outcome ->
                            AppActivityLog.record("AUTH", service.name, if (outcome.isSuccess) "SUCCESS" else "FAILED")
                            outcome.exceptionOrNull()?.let { failure ->
                                recordServiceFailure(service, version,
                                    if (service == SchoolService.CHX) chxVersion else null, failure, probe)
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        AppActivityLog.record("AUTH", service.name, "CANCELLED")
                        throw cancelled
                    } catch (mismatch: SchoolAccountMismatchException) {
                        recordServiceFailure(service, version, null, mismatch, probe)
                        throw mismatch
                    }
                }
            },
        ).renew(page, services).also { checkSession() }
    }

    /** 手动同步先复用 Cookie；只有明确认证失效才静默恢复一次，不重放旧 ticket。 */
    suspend fun syncTermWithCookies(semester: String? = null): Pair<CalendarInfo, List<CourseBlock>> = scheduleSync.withLock {
        val version = sessionGuard.current()
        val (cal, blocks) = try {
            readTermWithCookies(version, semester)
        } catch (_: AuthFailed) {
            renewSchoolSession(version)
            readTermWithCookies(version, semester)
        }
        currentCoroutineContext().ensureActive()
        persistScheduleOnIo(version, cal, blocks, "zf_term", System.currentTimeMillis()) {
            store.automaticSyncNeedsLogin = false
        }
        cal to blocks
    }

    private suspend fun readTermWithCookies(version: Long, semester: String? = null): Pair<CalendarInfo, List<CourseBlock>> {
        require(semester == null || semester in setOf("3", "12")) { "请选择有效学期。" }
        val baseCalendar = resolveOptionalCalendar(version)
        return withServiceProbe(SchoolService.TEACHING, version, null) { generation ->
        val hasDirectCookie = sessionGuard.withCurrent(version) {
            listOf("172.16.254.1", "gkjx.gdust.edu.cn", "webvpn.gdust.edu.cn")
                .any(teachingCookies::hasSessionFor)
        }
        val page = sessionGuard.withCurrent(version) { store.loadWebImportPage() }
        val (cal, blocks) = try {
            if (TeachingEndpoints.isLandingPage(page)) {
                fetchWebTerm(baseCalendar, semester, page, version)
            } else if (hasDirectCookie) {
                teachingSso.fetchTermWithCookies(
                    baseCalendar = baseCalendar,
                    explicitSemester = semester,
                    jar = teachingSessionJar(version),
                    pack = gdustTimetablePackRepository.load(),
                    applyOverrides = { raw -> sessionGuard.withCurrent(version) { calendarForSync(raw) } },
                )
            } else {
                throw AuthFailed(401, "教务会话已失效，请完成学校统一登录。")
            }
        } catch (e: Exception) {
            // 校历门户请求和本机存储不在标记范围内；认证失效与取消原样抛出。
            recordServiceFailure(SchoolService.TEACHING, version, null, e, generation)
            throw e.asTeachingSyncFailure()
        }
        currentCoroutineContext().ensureActive()
        sessionGuard.withCurrent(version) { }
        applyServicePatch(SchoolService.TEACHING, version, null, ServiceAuthStatus.VERIFIED, null,
            System.currentTimeMillis(), generation)
        cal to blocks
        }
    }

    /**
     * 用网页登录留下的会话读取**指定**学期课表。
     * 教务网页导入页：网页在统一登录 Activity（SchoolLoginActivity）里完成认证，回到 Compose 后走这里读，
     * 不再依赖页面内 JS fetch。
     */
    suspend fun importTermWithWebSession(cal: CalendarInfo): List<CourseBlock> = scheduleSync.withLock {
        val version = sessionGuard.current()
        withServiceProbe(SchoolService.TEACHING, version, null) { generation ->
        val target = sessionGuard.withCurrent(version) { calendarForSync(cal) }
        val page = sessionGuard.withCurrent(version) { store.loadWebImportPage() }
        val blocks = try {
            fetchExplicitWebTerm(target, page, version)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            recordServiceFailure(SchoolService.TEACHING, version, null, e, generation)
            throw e
        }
        currentCoroutineContext().ensureActive()
        persistScheduleOnIo(version, target, blocks, "zf_term", System.currentTimeMillis())
        applyServicePatch(SchoolService.TEACHING, version, null, ServiceAuthStatus.VERIFIED, null,
            System.currentTimeMillis(), generation)
        blocks
        }
    }

    /** 使用 JSON 适配包读取课表并直查教务周次校历；默认同步遇空课表时自动回退候选学期。 */
    private suspend fun fetchWebTerm(
        baseCalendar: CalendarInfo?,
        semester: String?,
        page: String,
        version: Long,
    ): Pair<CalendarInfo, List<CourseBlock>> {
        val probeJob = currentCoroutineContext()[Job]
        fun checkSession() {
            probeJob?.ensureActive()
            sessionGuard.withCurrent(version) {
                if (store.webLogoutPending) throw CancellationException("网页登录状态已变更")
            }
        }
        checkSession()
        if (!TeachingEndpoints.isLandingPage(page)) {
            throw AuthFailed(401, "还没有教务网页会话，请先完成学校统一登录。")
        }
        val base = TeachingEndpoints.baseForPage(page)
            ?: throw AuthFailed(401, "还没有教务网页会话，请先完成学校统一登录。")
        val pack = gdustTimetablePackRepository.load()
        val client = SessionHttpClient(
            allowedUrl = { TeachingEndpoints.allowsScheduleRequest(base, it) },
            checkSession = ::checkSession,
            webCookieMutex = webCleanupMutex,
        )
        val result = GdustJsonTimetableClient(pack, client::execute).syncTerm(
            base = base,
            baseCalendar = baseCalendar,
            explicitSemester = semester,
            allowFallback = semester == null,
            applyOverrides = { raw -> sessionGuard.withCurrent(version) { calendarForSync(raw) } },
        )
        checkSession()
        return result.calendar to result.blocks
    }

    /** 手工指定学期导入：仅读取用户指定的学期与开学日，不做跨学期回退。 */
    private suspend fun fetchExplicitWebTerm(cal: CalendarInfo, page: String, version: Long): List<CourseBlock> {
        val probeJob = currentCoroutineContext()[Job]
        fun checkSession() {
            probeJob?.ensureActive()
            sessionGuard.withCurrent(version) {
                if (store.webLogoutPending) throw CancellationException("网页登录状态已变更")
            }
        }
        checkSession()
        if (!TeachingEndpoints.isLandingPage(page)) {
            throw AuthFailed(401, "还没有教务网页会话，请先完成学校统一登录。")
        }
        val base = TeachingEndpoints.baseForPage(page)
            ?: throw AuthFailed(401, "还没有教务网页会话，请先完成学校统一登录。")
        val pack = gdustTimetablePackRepository.load()
        val client = SessionHttpClient(
            allowedUrl = { pack.allowsRequest(base, it) },
            checkSession = ::checkSession,
            webCookieMutex = webCleanupMutex,
        )
        val result = GdustJsonTimetableClient(pack, client::execute).sync(base, cal)
        checkSession()
        return result.blocks
    }

    /** 是否已有任一教务会话（直连 Cookie 或网页登录会话）。 */
    fun hasTeachingSession(): Boolean {
        if (listOf("172.16.254.1", "gkjx.gdust.edu.cn", "webvpn.gdust.edu.cn")
                .any(teachingCookies::hasSessionFor)) return true
        val page = store.loadWebImportPage()
        return page.isNotBlank() && !android.webkit.CookieManager.getInstance()
            .getCookie(page).isNullOrBlank()
    }

    /** 教务状态只认业务接口；网页会话与读取课表使用同一个 CookieManager。 */
    suspend fun teachingSessionAlive(): Boolean = runCatching {
        val version = sessionGuard.current()
        val page = sessionGuard.withCurrent(version) { store.loadWebImportPage() }
        if (TeachingEndpoints.isLandingPage(page)) verifyTeachingWebSession(page, version) == true
        else false // 旧 Cookie 只能说明本机保存过会话，不能证明本次教务认证有效。
    }.onFailure { if (it is CancellationException) throw it }.getOrDefault(false)
    // ── 三服务连接状态维护：绑定、探活与结果记录 ──

    /**
     * 绑定当前账号版本并同步学习通版本；版本变化才读 store 恢复（SAVED，不恢复 VERIFIED）。
     * 幂等：已绑定且版本未变时零开销，不降级既有状态；所有写路径入口都会先走到这里。
     */
    private fun ensureServicesBound(): Boolean = synchronized(sessionGuard) {
        val changed = servicesTracker.bindAccount(sessionGuard.current()) { restoredServiceState() }
        servicesTracker.bindChx(mutableChxSessionVersion.value)
        changed
    }

    /** 进程恢复只认凭据材料：一律 SAVED，等下一次真实验证再升级。 */
    private fun restoredServiceState(): SchoolServicesState {
        if (store.webLogoutPending) return SchoolServicesState()
        val saved = SchoolServiceStatus(auth = ServiceAuthStatus.SAVED)
        // 恢复只读保存过的入口，不在 Worker 冷启动时初始化 WebView；真实 Cookie 由探活检查。
        val teachingSaved = TeachingEndpoints.isLandingPage(store.loadWebImportPage()) ||
            listOf("172.16.254.1", "gkjx.gdust.edu.cn", "webvpn.gdust.edu.cn").any(teachingCookies::hasSessionFor)
        return SchoolServicesState(
            portal = if (store.hasSession) saved else SchoolServiceStatus(),
            teaching = if (teachingSaved) saved else SchoolServiceStatus(),
            chx = if (store.hasChxSession) saved else SchoolServiceStatus(),
        )
    }

    private fun applyServicePatch(
        service: SchoolService,
        version: Long,
        chxVersion: Long?,
        auth: ServiceAuthStatus?,
        problem: ServiceProblem?,
        checkedAt: Long = 0L,
        generation: Long? = null,
    ): Boolean = synchronized(sessionGuard) {
        if (!isCurrentSession(version)) return@synchronized false
        ensureServicesBound()
        servicesTracker.patch(service, version, chxVersion, auth, problem, checkedAt, generation) != null
    }

    private fun applyChxServicePatchForIdentity(
        version: Long,
        chxVersion: Long,
        identity: ChxRequestControl.Identity,
        auth: ServiceAuthStatus?,
        problem: ServiceProblem?,
        checkedAt: Long,
        generation: Long? = null,
    ): Boolean = synchronized(sessionGuard) {
        if (!isCurrentSession(version) || store.webLogoutPending || clearingChxSession ||
            chxSessionVersion.value != chxVersion
        ) return@synchronized false
        ensureServicesBound()
        chxRequests.withIdentity(identity, { checkChxIdentity(identity) }, checkRequests = false) {
            if (auth == ServiceAuthStatus.AUTH_REQUIRED) {
                identity.uid?.let { store.blockChxNight(ChxNightBatch.owner(store.jobNumber, it)) }
            }
            servicesTracker.patch(SchoolService.CHX, version, chxVersion, auth, problem, checkedAt, generation) != null
        }
    }

    /** 身份读取失败也要校验会话版本，避免旧 UID 的结果覆盖新身份连接状态。 */
    private fun recordChxIdentityFailure(version: Long, chxVersion: Long, failure: Throwable) {
        if (failure is CancellationException) return
        synchronized(sessionGuard) {
            if (!isCurrentSession(version) || store.webLogoutPending || clearingChxSession ||
                this.chxSessionVersion.value != chxVersion
            ) return
            ensureServicesBound()
            val expected = chxRequests.currentIdentity()
            val currentCookie = ChxWebSession.candidateCookie()
            fun ensureNoNewCookieIdentity() {
                val cookie = ChxWebSession.candidateCookie()
                if (cookie != currentCookie || DataSnapshots.cookieOwner(cookie) != null) {
                    throw CancellationException("学习通身份已变更")
                }
            }
            chxRequests.withIdentity(expected, ::ensureNoNewCookieIdentity, checkRequests = false) {
                val auth = if (failure is AuthFailed) {
                    if (currentCookie == null) ServiceAuthStatus.NOT_CONNECTED else ServiceAuthStatus.AUTH_REQUIRED
                } else null
                val problem = if (failure is AuthFailed) null else
                    if (failure.isNetworkDown()) ServiceProblem.NETWORK else ServiceProblem.READ
                servicesTracker.patch(SchoolService.CHX, version, chxVersion, auth, problem,
                    System.currentTimeMillis())
            }
        }
    }

    private fun recordChxServiceFailure(
        version: Long,
        chxVersion: Long,
        identity: ChxRequestControl.Identity,
        failure: Throwable,
        generation: Long,
    ) {
        if (failure is CancellationException) return
        applyChxServicePatchForIdentity(
            version, chxVersion, identity,
            auth = if (failure is AuthFailed) ServiceAuthStatus.AUTH_REQUIRED else null,
            problem = if (failure is AuthFailed) null else
                if (failure.isNetworkDown()) ServiceProblem.NETWORK else ServiceProblem.READ,
            checkedAt = System.currentTimeMillis(),
            generation = generation,
        )
    }

    /** 每次实际请求均携带服务代数；重新登录、退出或更新的请求都会令旧结果失效。 */
    private fun beginServiceProbe(service: SchoolService, version: Long, chxVersion: Long?): Long =
        sessionGuard.withCurrent(version) {
            ensureServicesBound()
            servicesTracker.beginProbe(service, version, chxVersion)
                ?: throw CancellationException("服务连接状态已变更")
        }

    private suspend fun <T> withServiceProbe(
        service: SchoolService, version: Long, chxVersion: Long?,
        block: suspend (Long) -> T,
    ): T {
        val generation = beginServiceProbe(service, version, chxVersion)
        try {
            return block(generation)
        } finally {
            servicesTracker.cancelProbe(service, version, chxVersion, generation)
        }
    }

    /** 业务失败统一记录：AuthFailed=明确拒绝；网络不可达=NETWORK；其余业务/格式=READ；取消不落状态。 */
    private fun recordServiceFailure(
        service: SchoolService,
        version: Long,
        chxVersion: Long?,
        failure: Throwable,
        generation: Long? = null,
    ) {
        if (failure is CancellationException) return
        AppActivityLog.failure("SESSION", service.name, failure)
        if (failure is AuthFailed) {
            applyServicePatch(service, version, chxVersion, ServiceAuthStatus.AUTH_REQUIRED, null,
                System.currentTimeMillis(), generation)
        } else {
            applyServicePatch(service, version, chxVersion, null,
                if (failure.isNetworkDown()) ServiceProblem.NETWORK else ServiceProblem.READ,
                System.currentTimeMillis(), generation)
        }
    }

    /**
     * 只检查指定服务的连接；结果落 [serviceConnections]，普通异常不冒给 UI（取消照常抛）。
     * 探活令牌传递给内部记录点：内部带令牌提交不递增代数，外层 finish 仍有效；
     * 期间任何无令牌补丁（新登录/业务结果）会作废旧令牌，晚到的探活结果被拒。
     */
    suspend fun refreshServiceConnection(service: SchoolService) {
        ensureServicesBound()
        val version = sessionVersion.value
        val chxVersion = mutableChxSessionVersion.value
        val guardedChx = if (service == SchoolService.CHX) chxVersion else null
        val probe = servicesTracker.beginProbe(service, version, guardedChx)
        if (probe == null) return
        AppActivityLog.record("SESSION", service.name, "STARTED")
        try {
            val outcome = when (service) {
                SchoolService.PORTAL -> probePortal(probe)
                SchoolService.TEACHING -> probeTeaching(version, probe)
                SchoolService.CHX -> probeChx(probe)
            }
            if (outcome.skipFinish) {
                // false/null 的细分（无候选 vs 明确拒绝 vs 分类失败）已由被探方法内部记录，这里只收尾。
                servicesTracker.cancelProbe(service, version, guardedChx, probe)
            } else {
                servicesTracker.finishProbe(service, version, guardedChx, probe, outcome.auth, outcome.problem,
                    System.currentTimeMillis())
            }
            val status = servicesTracker.snapshot()[service]
            AppActivityLog.record("SESSION", service.name, when {
                status.problem != null -> "FAILED"
                status.auth == ServiceAuthStatus.VERIFIED -> "SUCCESS"
                else -> "SKIPPED"
            })
        } catch (cancelled: CancellationException) {
            AppActivityLog.record("SESSION", service.name, "CANCELLED")
            servicesTracker.cancelProbe(service, version, guardedChx, probe)
            throw cancelled
        } catch (failure: Exception) {
            recordServiceFailure(service, version, guardedChx, failure, probe)
            servicesTracker.cancelProbe(service, version, guardedChx, probe)
        }
    }

    private class ProbeOutcome(val auth: ServiceAuthStatus?, val problem: ServiceProblem?, val skipFinish: Boolean = false)

    private suspend fun probePortal(generation: Long): ProbeOutcome {
        refreshAccountLogin(force = true, generation = generation)
        return ProbeOutcome(null, null, skipFinish = true)
    }

    private suspend fun probeTeaching(version: Long, generation: Long): ProbeOutcome {
        if (!hasTeachingSession()) return ProbeOutcome(ServiceAuthStatus.NOT_CONNECTED, null)
        val page = sessionGuard.withCurrent(version) { store.loadWebImportPage() }
        if (!TeachingEndpoints.isLandingPage(page)) {
            // 只有直连 Cookie 候选：没有可复用的业务探活入口。从未验证过升级为 SAVED，其余保持原认证。
            val auth = if (mutableServiceConnections.value[SchoolService.TEACHING].auth ==
                ServiceAuthStatus.NOT_CONNECTED
            ) ServiceAuthStatus.SAVED else null
            return ProbeOutcome(auth, ServiceProblem.UNCONFIRMED)
        }
        return when (verifyTeachingWebSession(page, version, generation)) {
            true -> ProbeOutcome(ServiceAuthStatus.VERIFIED, null)
            else -> ProbeOutcome(null, null, skipFinish = true)
        }
    }

    private suspend fun probeChx(generation: Long): ProbeOutcome {
        chxSessionAlive(generation)
        // 分类已由探活写入；只收尾，不能把 NETWORK/READ 再覆盖成 UNCONFIRMED。
        return ProbeOutcome(null, null, skipFinish = true)
    }

    /**
     * 网页加载/验证失败（非明确拒绝）：只补问题标记——已分类的证据（NETWORK/READ）与
     * 已判定的明确拒绝都不覆盖；供登录 Activity 调用，不抛。
     */
    fun recordServiceUnavailable(service: SchoolService, version: Long) {
        runCatching {
            ensureServicesBound()
            val current = mutableServiceConnections.value[service]
            if (current.auth == ServiceAuthStatus.AUTH_REQUIRED) return
            servicesTracker.patch(service, version,
                if (service == SchoolService.CHX) mutableChxSessionVersion.value else null,
                null, current.problem ?: ServiceProblem.UNCONFIRMED, System.currentTimeMillis())
        }
    }

    /** 明确拒绝（认证页出现/业务 401）：标 AUTH_REQUIRED；供登录 Activity 调用，不抛。 */
    fun recordServiceAuthRequired(service: SchoolService, version: Long) {
        runCatching {
            ensureServicesBound()
            servicesTracker.patch(service, version,
                if (service == SchoolService.CHX) mutableChxSessionVersion.value else null,
                ServiceAuthStatus.AUTH_REQUIRED, null, System.currentTimeMillis())
        }
    }
    /** 验证身份接口，校历停服不应把可用登录误报为失效；短期复用结果避免重复唤醒。 */
    suspend fun refreshAccountLogin(force: Boolean = false, generation: Long? = null): AccountLoginState =
        accountCheckMutex.withLock {
            if (generation != null) refreshAccountLoginLocked(force, generation)
            else withServiceProbe(SchoolService.PORTAL, sessionGuard.current(), null) {
                refreshAccountLoginLocked(force, it)
            }
        }

    private suspend fun refreshAccountLoginLocked(force: Boolean, generation: Long): AccountLoginState {
        val version = sessionGuard.current()
        if (!servicesTracker.accepts(SchoolService.PORTAL, version, null, generation)) {
            throw CancellationException("门户验证状态已变更")
        }
        val session = portalSession()
        if (session == null) {
            ensureServicesBound()
            // 明确拒绝（EXPIRED/AUTH_REQUIRED）保持原状，不被无候选覆盖；其余回到无候选。
            if (mutableAccountLogin.value != AccountLoginState.EXPIRED &&
                mutableServiceConnections.value[SchoolService.PORTAL].auth != ServiceAuthStatus.AUTH_REQUIRED
            ) {
                applyServicePatch(SchoolService.PORTAL, sessionVersion.value, null, ServiceAuthStatus.NOT_CONNECTED,
                    null, System.currentTimeMillis(), generation)
            }
            if (mutableAccountLogin.value != AccountLoginState.EXPIRED) mutableAccountLogin.value = AccountLoginState.SIGNED_OUT
            return mutableAccountLogin.value
        }
        val now = android.os.SystemClock.elapsedRealtime()
        val retryAfter = if (mutableAccountLogin.value == AccountLoginState.VALID) 5 * 60_000L else 30_000L
        if (!force && accountCheckedAt > 0 && now - accountCheckedAt in 0 until retryAfter) {
            return mutableAccountLogin.value
        }
        ensureServicesBound()
        mutableAccountLogin.value = AccountLoginState.CHECKING
        try {
            val (account, name) = api.userInfo(session.token)
            sessionGuard.withCurrent(session.version) {
                if (portalSession() != session ||
                    !servicesTracker.accepts(SchoolService.PORTAL, session.version, null, generation)) {
                    throw CancellationException("登录状态已变更")
                }
                val state = accountLoginState(session.account, account, null)
                if (state == AccountLoginState.VALID && name.isNotBlank()) store.realName = name
                mutableAccountLogin.value = state
                if (state == AccountLoginState.VALID) {
                    applyServicePatch(SchoolService.PORTAL, session.version, null, ServiceAuthStatus.VERIFIED, null,
                        System.currentTimeMillis(), generation)
                } else {
                    // 账号不匹配等不确定情况：保持过去认证，只标记问题。
                    applyServicePatch(SchoolService.PORTAL, session.version, null, null, ServiceProblem.UNCONFIRMED,
                        System.currentTimeMillis(), generation)
                }
            }
        } catch (e: CancellationException) {
            if (isCurrentSession(session.version) && mutableAccountLogin.value == AccountLoginState.CHECKING &&
                servicesTracker.accepts(SchoolService.PORTAL, session.version, null, generation)) {
                mutableAccountLogin.value = AccountLoginState.UNVERIFIED
            }
            throw e
        } catch (e: Exception) {
            sessionGuard.withCurrent(session.version) {
                if (portalSession() != session ||
                    !servicesTracker.accepts(SchoolService.PORTAL, session.version, null, generation)) {
                    throw CancellationException("登录状态已变更")
                }
                if (e is AuthFailed) store.clearPortalSession()
                mutableAccountLogin.value = accountLoginState(session.account, null, e)
            }
            recordServiceFailure(SchoolService.PORTAL, session.version, null, e, generation)
        }
        accountCheckedAt = android.os.SystemClock.elapsedRealtime()
        return mutableAccountLogin.value
    }

    suspend fun isSessionAlive(): Boolean {
        val state = refreshAccountLogin()
        // 网络或格式错误保留离线会话，但状态卡不会因此显示绿色。
        return state != AccountLoginState.EXPIRED && store.hasSession
    }

    suspend fun fetchCaptcha() = api.captcha()

    /** 原生兼容登录仅把新票交给门户一次；网页 CAS 会话由学校统一登录流程建立。 */
    suspend fun login(account: String, password: String, code: String, uuid: String) = authenticationMutex.withLock {
        val version = beginLogin()
        val ticket = api.login(account, password, code, uuid)
        applySessions(account, ticket, version)
    }

    /** 重复 SSE 投递只保留摘要去重，不持久化一次性票据，也不把它再交给其他服务。 */
    private var lastSsoTicket: String? = null

    suspend fun finishSso(rawTicket: String) = authenticationMutex.withLock {
        val ticket = rawTicket.trim()
        require(ticket.isNotBlank()) { "登录票据为空，请重新扫码" }
        val fingerprint = java.security.MessageDigest.getInstance("SHA-256")
            .digest(ticket.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        if (fingerprint == lastSsoTicket) return@withLock
        val version = beginLogin()
        sessionGuard.withCurrent(version) { lastSsoTicket = fingerprint }
        applySessions("", ticket, version)
    }

    /** 一张票只兑换门户一次；网络结果不明时也不重试，教务/学习通由网页 SSO 各取自己的票。 */
    private suspend fun applySessions(fallbackJob: String, ticket: String, version: Long) {
        sessionGuard.withCurrent(version) { }
        val token = api.exchangeToken(ticket)
        val (job, name) = api.userInfo(token)
        if (token.isBlank() || job.isBlank() || job.equals("guest", ignoreCase = true)) {
            throw AuthFailed(401, "未能确认学校账号，请重新登录。")
        }
        if (fallbackJob.isNotBlank() && fallbackJob != job) {
            throw AuthFailed(401, "登录身份与输入账号不一致，请重新登录。")
        }
        currentCoroutineContext().ensureActive()
        val changedAccount = sessionGuard.withCurrent(version) {
            store.jobNumber.isNotBlank() && store.jobNumber != job
        }
        var acceptedVersion = version
        if (changedAccount) {
            // 新身份已由业务接口确认；清网页会话失败也不提前清本地资料。
            val cleared = clearWebLoginData()
            if (!cleared) {
                sessionGuard.withCurrent(version) { store.webLogoutPending = false }
                error("旧网页会话尚未清除，请稍后重新登录。")
            }
            currentCoroutineContext().ensureActive()
            sessionGuard.withCurrent(version) { acceptedVersion = resetAccountSession(preserveSnapshots = true) }
        }
        sessionGuard.withCurrent(acceptedVersion) {
            store.promoteTeachingSnapshotOwner(job)
            store.portalToken = token
            store.jobNumber = job
            if (name.isNotBlank() || changedAccount) store.realName = name
            store.casTicket = ""
            store.webLogoutPending = false
            store.automaticSyncNeedsLogin = false
            mutableAccountLogin.value = AccountLoginState.VALID
            accountCheckedAt = android.os.SystemClock.elapsedRealtime()
            if (!changedAccount) {
                val nextVersion = sessionGuard.invalidate()
                invalidateChxRequests()
                mutableSessionVersion.value = nextVersion
                acceptedVersion = nextVersion
            }
            applyServicePatch(SchoolService.PORTAL, acceptedVersion, null,
                ServiceAuthStatus.VERIFIED, null, System.currentTimeMillis())
        }
    }

    fun subscribeSse() = api.subscribeSse()
    fun mobieAuthUrl(clientId: String) = api.mobieAuthUrl(clientId)

    /** 同步门户实际返回的课程；单周响应不能推断其他周。 */
    suspend fun syncSchedule(): Pair<CalendarInfo, List<CourseBlock>> = scheduleSync.withLock {
        val session = portalSession() ?: run {
            applyServicePatch(SchoolService.PORTAL, sessionVersion.value, null, ServiceAuthStatus.NOT_CONNECTED, null,
                System.currentTimeMillis())
            error("请先登录学校门户")
        }
        withServiceProbe(SchoolService.PORTAL, session.version, null) { generation ->
            val raw = try {
                api.calendar(session.token, session.account)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                recordServiceFailure(SchoolService.PORTAL, session.version, null, e, generation)
                throw e
            }
            val cal = sessionGuard.withCurrent(session.version) { calendarForSync(raw) }
            // 已有真实学期课表时，门户快照不参与覆盖；更新应重新读取正方学期响应。
            val imported = sessionGuard.withCurrent(session.version) {
                if (store.schoolScheduleSource == "zf_term") requireNotNull(store.loadSchoolCalendar()) to store.loadSchoolBlocks()
                else null
            }
            if (imported != null) {
                applyServicePatch(SchoolService.PORTAL, session.version, null, ServiceAuthStatus.VERIFIED, null,
                    System.currentTimeMillis(), generation)
                return@withServiceProbe imported
            }
            val blocks = try {
                mergeLessons(api.lessons(session.token, session.account))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                recordServiceFailure(SchoolService.PORTAL, session.version, null, e, generation)
                throw e
            }
            currentCoroutineContext().ensureActive()
            persistScheduleOnIo(session.version, cal, blocks, "portal_week", System.currentTimeMillis())
            applyServicePatch(SchoolService.PORTAL, session.version, null, ServiceAuthStatus.VERIFIED, null,
                System.currentTimeMillis(), generation)
            cal to blocks
        }
    }

    suspend fun notices(): List<Notice> = notices(portalSession() ?: error("请先登录学校门户"))

    /**
     * 同步学习通作业到待办（阶段2）。
     *
     * 链路（端点全部来自真实抓包，见 docs/EXTENDING.md §3.4）：
     * 课程列表 → 每门课的课程页（隐藏域 workEnc）→ `mooc2/work/list` → 解析条目。
     *
     * 待办 id = 学习通 workId（与手动待办的时间戳 id 天然不冲突，互不覆盖）；
     * 重复同步只更新文本/截止/完成态，不重复添加；手动勾选的保持勾选；
     * 截止时间优先读取详情绝对时间，短期复用已确认结果；列表剩余时间仅作兜底。
     *
     * @return 结果文案（中文，直接展示）
     */
    /** 作业同步失败计数：按异常类型统计，不解析文案。 */
    private class ChxSyncFailureCounts(val authFailures: Int, val readFailures: Int)

    /** 本地资格检查；不发请求、不初始化 WebView，也不写偏好。时间窗口由调度器另行判断。 */
    fun chxNightSyncEligible(): Boolean {
        if (com.menglimi.gdust.v2.BuildConfig.PREVIEW_TARGET || !store.chxNightSyncEnabled ||
            store.webLogoutPending || clearingChxSession || !store.hasChxSession ||
            mutableServiceConnections.value.chx.auth == ServiceAuthStatus.AUTH_REQUIRED ||
            chxRequestPause.value != null
        ) return false
        val uid = DataSnapshots.cookieOwner(store.chxCookie) ?: return false
        return !store.chxNightBlocked(ChxNightBatch.owner(store.jobNumber, uid))
    }

    private enum class ChxWorkMode(val scope: String) { MANUAL("manual"), NIGHT("night") }

    private fun checkChxNightWindow() {
        if (com.menglimi.gdust.v2.BuildConfig.PREVIEW_TARGET || !store.chxNightSyncEnabled ||
            !ChxNightSyncPolicy.isNight(System.currentTimeMillis(), java.time.ZoneId.systemDefault())) {
            throw CancellationException("夜间同步已停止或已离开夜间窗口")
        }
    }

    suspend fun chxSyncWorkTodos(): String = chxSyncWorkTodos(ChxWorkMode.MANUAL)

    suspend fun chxSyncNightWorkTodos(checkAdditional: () -> Unit = {}): String =
        chxSyncWorkTodos(ChxWorkMode.NIGHT, checkAdditional)

    private suspend fun chxSyncWorkTodos(
        mode: ChxWorkMode,
        checkAdditional: () -> Unit = {},
    ): String {
        fun checkMode() {
            if (mode == ChxWorkMode.NIGHT) {
                checkAdditional()
                checkChxNightWindow()
                if (!chxNightSyncEligible()) throw CancellationException("夜间同步当前不可用")
            }
        }
        checkMode()
        val version = sessionGuard.current()
        val chxVersion = chxSessionVersion.value
        fun checkSession() = sessionGuard.withCurrent(version) {
            if (store.webLogoutPending || clearingChxSession || chxSessionVersion.value != chxVersion) {
                throw CancellationException("学习通登录状态已变更")
            }
        }
        currentCoroutineContext().ensureActive()
        checkSession()
        val identity = try {
            currentChxIdentity(version, chxVersion)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            recordChxIdentityFailure(version, chxVersion, e)
            throw e
        }
        fun checkCurrent() {
            checkSession()
            checkChxIdentity(identity)
            chxRequests.check()
            checkMode()
        }
        val key = ChxWorkSync.Key(version, chxVersion, identity, mode.scope)
        return chxWorkSync.run(key, ::checkCurrent) { details ->
            chxWorkMutex.withLock {
                checkCurrent()
                withServiceProbe(SchoolService.CHX, version, chxVersion) { generation ->
                    try {
                        val (summary, counts) = if (mode == ChxWorkMode.NIGHT) {
                            chxSyncNightWorkTodosUnchecked(version, chxVersion, identity, details, ::checkMode)
                        } else {
                            chxSyncWorkTodosUnchecked(version, chxVersion, identity, details)
                        }
                        val auth = if (counts.authFailures > 0) ServiceAuthStatus.AUTH_REQUIRED
                            else ServiceAuthStatus.VERIFIED
                        val problem = if (counts.authFailures > 0) null
                            else if (counts.readFailures > 0) ServiceProblem.READ else null
                        applyChxServicePatchForIdentity(version, chxVersion, identity, auth, problem,
                            System.currentTimeMillis(), generation)
                        if (mode == ChxWorkMode.MANUAL && counts.authFailures == 0 && counts.readFailures == 0) {
                            sessionGuard.withCurrent(version) {
                                chxRequests.withIdentity(identity, { checkChxIdentity(identity) }) {
                                    store.clearChxNightBlock(ChxNightBatch.owner(store.jobNumber, requireNotNull(identity.uid)))
                                }
                            }
                        }
                        summary
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        recordChxServiceFailure(version, chxVersion, identity, e, generation)
                        throw e
                    }
                }
            }
        }
    }

    private suspend fun chxSyncNightWorkTodosUnchecked(
        version: Long,
        chxVersion: Long,
        identity: ChxRequestControl.Identity,
        details: ChxWorkSync.Details,
        checkAdditional: () -> Unit,
    ): Pair<String, ChxSyncFailureCounts> {
        val syncJob = currentCoroutineContext()[Job]
        val owner = ChxNightBatch.owner(store.jobNumber, requireNotNull(identity.uid))
        fun checkSession() {
            syncJob?.ensureActive()
            sessionGuard.withCurrent(version) {
                if (store.webLogoutPending || clearingChxSession || chxSessionVersion.value != chxVersion) {
                    throw CancellationException("学习通登录状态已变更")
                }
            }
        }
        fun checkIdentity() = checkChxIdentity(identity)
        fun checkCurrent() {
            checkSession()
            checkIdentity()
            chxRequests.check()
            checkAdditional()
            if (store.chxNightOwner() != owner) throw CancellationException("夜间同步身份已变更")
        }
        fun workApi(requestOwner: Any, checkRequest: () -> Unit) = ChxApi(SessionHttpClient(
            ChxApi::isAllowedUrl, checkRequest, webCookieMutex = webCleanupMutex,
            chxRequests = chxRequests, requestOwner = requestOwner,
            chxBeforeRecovery = { kotlinx.coroutines.delay(1_500L) }), listsOnly = true)
        checkCurrent()
        val courses = chxRequests.read(version, ::checkSession,
            identity = identity, checkIdentity = ::checkIdentity, checkAdditional = checkAdditional) { requestOwner, checkRequest ->
            workApi(requestOwner, checkRequest).courses()
        }
        checkCurrent()
        val selection = ChxNightBatch.select(courses, store.chxNightCursor(owner))
        val updates = ChxNightBatch.read(selection, ::checkCurrent) { course ->
            // 每课现取签名；只读取列表，不请求详情、题目、考试或学习记录。
            val tabs = chxRequests.read(version, ::checkSession,
                identity = identity, checkIdentity = ::checkIdentity, checkAdditional = checkAdditional) { requestOwner, checkRequest ->
                workApi(requestOwner, checkRequest).courseTabs(course)
            }
            checkCurrent()
            val items = chxRequests.read(version, ::checkSession,
                identity = identity, checkIdentity = ::checkIdentity, checkAdditional = checkAdditional) { requestOwner, checkRequest ->
                workApi(requestOwner, checkRequest).workList(course, tabs)
            }
            checkCurrent()
            val listedAt = System.currentTimeMillis()
            items.filter { it.workId > 0 }.map { item ->
                val pending = item.status == "未交"
                val remaining = if (pending) ChxWorkParser.remainingMillis(item.remainingText) else 0L
                Todo(item.workId, item.title, !pending, TodoKind.HOMEWORK, course.name,
                    if (remaining > 0 && remaining <= Long.MAX_VALUE - listedAt) listedAt + remaining else 0L,
                    "chaoxing")
            }
        }
        sessionGuard.withCurrent(version) {
            chxRequests.withIdentity(identity, ::checkIdentity) {
                chxWorkSync.commit(details, syncJob, ::checkCurrent) {
                    store.commitChxNightBatch(owner, selection.cursor, updates, ::checkCurrent)
                }
            }
        }
        return "夜间同步完成：检查了 ${selection.courses.size} 门课，读取 ${updates.size} 条作业；其他本地待办已保留" to
            ChxSyncFailureCounts(0, 0)
    }

    private suspend fun chxSyncWorkTodosUnchecked(
        version: Long,
        chxVersion: Long,
        identity: ChxRequestControl.Identity,
        details: ChxWorkSync.Details,
    ): Pair<String, ChxSyncFailureCounts> {
        var authFailures = 0
        var readFailures = 0
        val syncJob = currentCoroutineContext()[Job]
        fun checkSession() {
            syncJob?.ensureActive()
            sessionGuard.withCurrent(version) {
                if (store.webLogoutPending || clearingChxSession || chxSessionVersion.value != chxVersion) {
                    throw CancellationException("学习通登录状态已变更")
                }
            }
        }
        checkSession()
        fun checkIdentity() = checkChxIdentity(identity)
        fun checkCurrent() {
            checkSession()
            checkIdentity()
            chxRequests.check()
        }
        checkCurrent()
        fun workApi(owner: Any, checkCurrent: () -> Unit) = ChxApi(SessionHttpClient(
            ChxApi::isAllowedUrl, checkCurrent, webCookieMutex = webCleanupMutex,
            chxRequests = chxRequests, requestOwner = owner,
            chxBeforeRecovery = { kotlinx.coroutines.delay(1_500L) }))
        val courses = chxRequests.read(version, ::checkSession,
            identity = identity, checkIdentity = ::checkIdentity) { owner, checkCurrent ->
            workApi(owner, checkCurrent).courses()
        }
        checkCurrent()
        if (courses.isEmpty()) {
            return "已读取课程列表，当前没有课程；本地待办已保留" to ChxSyncFailureCounts(0, 0)
        }
        var added = 0
        var updated = 0
        var pending = 0
        var scanned = 0
        var failed = 0
        val failureCounts = linkedMapOf<String, Int>()
        val updates = mutableMapOf<Long, Todo>()
        // 任务点完成不代表没有作业；每门课程独立读取，单课失败不取消全部结果。
        val semaphore = Semaphore(3)
        val results = coroutineScope {
            courses.map { course ->
                async {
                    semaphore.withPermit {
                        val result = try {
                            checkSession()
                            val tabs = chxRequests.read(version, ::checkSession,
                                identity = identity, checkIdentity = ::checkIdentity) { owner, checkCurrent ->
                                workApi(owner, checkCurrent).courseTabs(course)
                            }
                            val items = chxRequests.read(version, ::checkSession,
                                identity = identity, checkIdentity = ::checkIdentity) { owner, checkCurrent ->
                                workApi(owner, checkCurrent).workList(course, tabs)
                            }
                            val listedAt = System.currentTimeMillis()
                            val detailed = items.map { item ->
                                val absoluteDue = try {
                                    details.deadline(course, item, listedAt, ::checkCurrent) {
                                        chxRequests.read<ChxWorkDetailParseResult?>(
                                            version, ::checkSession, validateRecovery = { it != null },
                                            identity = identity, checkIdentity = ::checkIdentity,
                                        ) { owner, checkCurrent ->
                                            parseChxWorkDetail(
                                                workApi(owner, checkCurrent).workDetailHtml(item.detailUrl), listedAt)
                                        }
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: AuthFailed) {
                                    throw e
                                } catch (e: ChxCourseReadException) {
                                    if (e.pausesRequests || e is com.menglimi.chaoxing.ChxCookieWriteException) throw e
                                    0L
                                } catch (_: Exception) {
                                    0L
                                }
                                item to absoluteDue
                            }
                            Result.success(detailed)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                        course to result
                    }
                }
            }.awaitAll()
        }
        checkSession()
        // 任一课程/详情触发暂停时整轮不落盘，保留原有截止时间与完成态。
        results.firstNotNullOfOrNull { (_, result) ->
            result.exceptionOrNull()?.takeIf { failure ->
                failure is ChxCourseReadException &&
                    (failure.pausesRequests || failure is com.menglimi.chaoxing.ChxCookieWriteException)
            }
        }?.let { throw it }
        chxRequests.check()
        for ((course, result) in results) {
            val items = result.getOrNull()
            if (items == null) {
                failed++
                val failure = result.exceptionOrNull()
                // 认证证据与读取失败分开计数，供连接状态结构化记录（不解析文案）。
                if (failure is AuthFailed) authFailures++ else readFailures++
                val reason = if (failure is AuthFailed || failure is ChxCourseReadException) failure.message ?: "请求未完成" else "请求未完成"
                failureCounts[reason] = (failureCounts[reason] ?: 0) + 1
                continue
            }
            scanned++
            for ((item, absoluteDue) in items) {
                if (item.workId <= 0) continue
                val isPending = item.status == "未交"
                if (isPending) pending++
                // 详情页给了绝对截止时间就用它；否则回退列表页的相对剩余时间；
                // 都解析不出就记 0=无截止信息（不能写成 now，否则刚同步完就显示「今天已过期」）
                val remaining = ChxWorkParser.remainingMillis(item.remainingText)
                val due = when {
                    !isPending -> 0L
                    absoluteDue > 0L -> absoluteDue
                    remaining > 0L -> System.currentTimeMillis() + remaining
                    else -> 0L
                }
                updates[item.workId] = Todo(
                    id = item.workId,
                    text = item.title,
                    done = !isPending,
                    kind = TodoKind.HOMEWORK,
                    course = course.name,
                    dueAt = due,
                    source = "chaoxing",
                )
            }
        }
        val failures = ChxReadDiagnostics.failures(failureCounts)
        if (scanned == 0) {
            val message = "$failed 门课程未能读取，本地待办已保留。\n$failures"
            if (authFailures > 0) throw AuthFailed(401, message)
            throw ChxCourseReadException(message)
        }
        if (updates.isEmpty()) {
            return sessionGuard.withCurrent(version) {
                checkSession()
                chxRequests.withIdentity(identity, ::checkIdentity) {
                    checkCurrent()
                    chxWorkSync.commit(details, syncJob, ::checkCurrent) {
                        val summary = if (failed == 0) "已检查 $scanned 门课程，未发现作业；本地待办已保留"
                            else "部分完成：已检查 $scanned 门课程${failSuffix(failed, failures)}；本地待办已保留"
                        summary to ChxSyncFailureCounts(authFailures, readFailures)
                    }
                }
            }
        }
        var merged = 0
        sessionGuard.withCurrent(version) {
            checkSession()
            chxRequests.withIdentity(identity, ::checkIdentity) {
                chxWorkSync.commit(details, syncJob, ::checkCurrent) {
                    store.acceptChxSnapshotOwner(requireNotNull(identity.uid))
                    store.updateTodos { current ->
                        val byId = current.associateBy { it.id }.toMutableMap()
                        // 通知监听写入的条目与 web 清单是两套 id（时间戳 vs workId），但文本/课程相同；
                        // 同步时按归一化文本合并，避免同一条作业出现两次。
                        fun norm(s: String) = s.filter { it.isLetterOrDigit() }.lowercase()
                        fun sameTask(a: Todo, b: Todo): Boolean {
                            if (a.id == b.id) return false
                            if (a.source != "chaoxing" || b.source != "chaoxing") return false
                            if (a.course.isNotBlank() && b.course.isNotBlank() && a.course != b.course) return false
                            val x = norm(a.text)
                            val y = norm(b.text)
                            return x.isNotEmpty() && y.isNotEmpty() && (x.contains(y) || y.contains(x))
                        }
                        // 先合并不在本轮清单里的通知条目（id 不在 updates 中）
                        val others = current.filter { it.id !in updates.keys }
                        val consumed = mutableSetOf<Long>()
                        for ((id, todo) in updates) {
                            val existing = byId[id]
                            if (existing == null) {
                                val dup = others.firstOrNull { it.id !in consumed && sameTask(it, todo) }
                                if (dup != null) {
                                    consumed += dup.id
                                    byId.remove(dup.id)
                                    byId[id] = todo.copy(done = todo.done || dup.done, dueAt = todo.dueAt.takeIf { it > 0 } ?: dup.dueAt)
                                    merged++
                                } else {
                                    added++
                                    byId[id] = todo
                                }
                            } else {
                                updated++
                                // 完成态只置 true 不回退（手动勾选的保持勾选）；
                                // 手动改过类型的保留手动分类，否则跟随同步结果
                                byId[id] = existing.copy(
                                    text = todo.text,
                                    done = existing.done || todo.done,
                                    kind = if (existing.source == "manual") existing.kind else todo.kind,
                                    course = todo.course,
                                    dueAt = todo.dueAt,
                                )
                            }
                        }
                        // 兜底：清单里已存在的作业，若还有重复的通知条目，也一并合并
                        val webTodos = byId.values.filter { it.id in updates.keys }
                        for (n in others) {
                            if (n.id in consumed) continue
                            val target = webTodos.firstOrNull { sameTask(it, n) }
                            if (target != null) {
                                val t = byId[target.id] ?: continue
                                byId[target.id] = t.copy(
                                    done = t.done || n.done,
                                    dueAt = t.dueAt.takeIf { it > 0 } ?: n.dueAt,
                                )
                                byId.remove(n.id)
                                merged++
                            }
                        }
                        byId.values.toList()
                    }
                }
            }
        }
        return (if (failed > 0) "部分完成" else "同步完成") + "：检查了 $scanned 门课${failSuffix(failed, failures)}，" +
            "新增 $added 条、更新 $updated 条" +
            (if (merged > 0) "、合并 $merged 条通知重复" else "") +
            "，未交 $pending 条" to ChxSyncFailureCounts(authFailures, readFailures)
    }

    private fun failSuffix(failed: Int, details: String): String =
        if (failed == 0) "" else "（$failed 门读取失败：\n$details）"

    /** 网页明确“完成检查”才允许重查原受阻业务；返回、探活和刷新均不会解除暂停。 */
    internal suspend fun checkChxRecoveryAfterWebVerification(version: Long, chxVersion: Long) =
        withContext(Dispatchers.Main.immediate) {
            val recoveryJob = currentCoroutineContext()[Job]
            fun checkSession() {
                recoveryJob?.ensureActive()
                sessionGuard.withCurrent(version) {
                    if (store.webLogoutPending || clearingChxSession || chxSessionVersion.value != chxVersion) {
                        throw CancellationException("学习通登录状态已变更")
                    }
                }
            }
            chxSessionMutex.withLock {
                checkSession()
                val identity = currentChxIdentity(version, chxVersion)
                chxRequests.recover(version, ::checkSession, afterWebVerification = true,
                    identity = identity, checkIdentity = { checkChxIdentity(identity) })
                checkSession()
            }
        }

    /** 学习通会话探活与课程读取共用实时网页 Cookie；存储快照不是独立的登录凭证。 */
    suspend fun chxSessionAlive(generation: Long? = null): Boolean? = withContext(Dispatchers.Main.immediate) {
        if (generation == null) return@withContext withServiceProbe(
            SchoolService.CHX, sessionGuard.current(), chxSessionVersion.value,
        ) { chxSessionAlive(it) }
        chxSessionMutex.withLock {
            val probeJob = currentCoroutineContext()[Job]
            val version = sessionGuard.current()
            val chxVersion = chxSessionVersion.value
            fun checkSession() {
                probeJob?.ensureActive()
                sessionGuard.withCurrent(version) {
                    if (store.webLogoutPending || clearingChxSession || chxSessionVersion.value != chxVersion ||
                        !servicesTracker.accepts(SchoolService.CHX, version, chxVersion, generation)) {
                        throw CancellationException("学习通登录状态已变更")
                    }
                }
            }
            checkSession()
            if (ChxWebSession.candidateCookie() == null) {
                store.clearChxCookie()
                val auth = if (servicesTracker.snapshot().chx.auth == ServiceAuthStatus.AUTH_REQUIRED)
                    ServiceAuthStatus.AUTH_REQUIRED else ServiceAuthStatus.NOT_CONNECTED
                applyServicePatch(SchoolService.CHX, version, chxVersion, auth, null,
                    System.currentTimeMillis(), generation)
                return@withLock false
            }
            val identity = currentChxIdentity(version, chxVersion)
            chxRequests.check()
            val home = ChxSso.HOME.toHttpUrl()
            var failureRecorded = false
            val result = ChxWebSession.verifyCandidate(
                readCookie = ChxWebSession::candidateCookie,
                probe = {
                    try {
                        chxRequests.read(version, ::checkSession, validateRecovery = { it == true },
                            identity = identity, checkIdentity = { checkChxIdentity(identity) }) { owner, checkCurrent ->
                            val http = SessionHttpClient(allowedUrl = { it == home }, checkSession = checkCurrent,
                                webCookieMutex = webCleanupMutex, chxRequests = chxRequests, requestOwner = owner,
                                chxBeforeRecovery = { kotlinx.coroutines.delay(1_500L) })
                            val response = http.execute(okhttp3.Request.Builder().url(home)
                                .header("User-Agent", ChxCourseApi.USER_AGENT).get().build())
                            ChxApi.sessionEvidence(response.status, ChxSso.HOME, response.body, response.location)
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: ChxCourseReadException) {
                        recordServiceFailure(SchoolService.CHX, version, chxVersion, failure, generation)
                        throw failure
                    } catch (e: Exception) {
                        // 保留网络/读取证据，随后不覆盖为“不确定”。
                        recordServiceFailure(SchoolService.CHX, version, chxVersion, e, generation)
                        failureRecorded = true
                        null
                    }
                },
                checkCurrent = ::checkSession,
                saveCandidate = { saveChxCandidate(it, version, chxVersion) },
                clearCandidate = { store.clearChxCookie() },
            )
            when (result) {
                true -> applyServicePatch(SchoolService.CHX, version, chxVersion, ServiceAuthStatus.VERIFIED, null,
                    System.currentTimeMillis(), generation)
                false -> applyServicePatch(SchoolService.CHX, version, chxVersion, ServiceAuthStatus.AUTH_REQUIRED,
                    null, System.currentTimeMillis(), generation)
                null -> if (!failureRecorded) {
                    applyServicePatch(SchoolService.CHX, version, chxVersion, null, ServiceProblem.UNCONFIRMED,
                        System.currentTimeMillis(), generation)
                }
            }
            result
        }
    }

    /** 只清理学习通和 CAS 的已知网页存储范围，返回本机清理结果。 */
    suspend fun clearChxSession(): Boolean = withContext(NonCancellable + Dispatchers.Main.immediate) {
        clearingChxSession = true
        invalidateChxRequests()
        chxRequests.invalidateIdentity()
        store.clearChxCookie()
        val cleared = try {
            webCleanupMutex.withLock { ChxWebSession.clear() }
        } finally {
            clearingChxSession = false
            invalidateChxRequests()
        }
        applyServicePatch(SchoolService.CHX, sessionVersion.value, mutableChxSessionVersion.value,
            ServiceAuthStatus.NOT_CONNECTED, null, System.currentTimeMillis())
        cleared
    }

    suspend fun summarize(): String {
        val session = portalSession() ?: error("请先登录学校门户")
        return summarize(notices(session), session)
    }

    suspend fun chat(messages: List<AiChatMessage>, attachments: List<IncomingFile> = emptyList()): String {
        val version = sessionGuard.current()
        val result = api.complete(store.llmBase, store.llmKey, store.llmModel, messages, attachments)
        currentCoroutineContext().ensureActive()
        sessionGuard.withCurrent(version) { }
        return result
    }

    internal suspend fun summarize(notices: List<Notice>, session: PortalSession?): String {
        val version = sessionGuard.current()
        fun checkSession() = sessionGuard.withCurrent(version) {
            if (session != portalSession()) throw CancellationException("登录状态已变更")
        }
        checkSession()
        val result = api.summarize(store.llmBase, store.llmKey, store.llmModel, notices)
        currentCoroutineContext().ensureActive()
        checkSession()
        sessionGuard.withCurrent(version) {
            check(store.saveNoticeSummary(notices, result)) { "摘要已生成，但未能保存到本机。" }
        }
        return result
    }

    internal suspend fun notices(session: PortalSession, source: NoticeSource = NoticeSource.PORTAL): List<Notice> {
        if (session != portalSession()) throw CancellationException("登录状态已变更")
        val result = if (source == NoticeSource.PORTAL) api.notices(session.token, session.account)
            else api.news(session.token, source)
        if (session != portalSession()) throw CancellationException("登录状态已变更")
        return result
    }

    internal fun loadGradeSnapshot(year: String, semester: String, source: GradeSource = GradeSource.TEACHING): DataSnapshot<GradeReport>? =
        store.loadGradeSnapshot(year, semester, source)

    suspend fun grades(year: String, semester: String, source: GradeSource): DataSnapshot<GradeReport> =
        if (source == GradeSource.PORTAL) portalGrades(year, semester) else grades(year, semester)

    /** 门户 TOKEN 与教务 Cookie 各自独立，查询失败不切源、不覆盖另一来源的快照。 */
    private suspend fun portalGrades(year: String, semester: String): DataSnapshot<GradeReport> {
        val session = portalSession() ?: run {
            applyServicePatch(SchoolService.PORTAL, sessionVersion.value, null, ServiceAuthStatus.NOT_CONNECTED, null,
                System.currentTimeMillis())
            throw AuthFailed(401, "请先登录学校门户")
        }
        return withServiceProbe(SchoolService.PORTAL, session.version, null) { generation ->
            fun checkSession() = sessionGuard.withCurrent(session.version) {
                if (store.webLogoutPending || session != portalSession()) throw CancellationException("学校登录状态已变更")
            }
            try {
                checkSession()
                val http = SessionHttpClient(PortalGradeApi::allowsRequest, ::checkSession, cookieJar = okhttp3.CookieJar.NO_COOKIES)
                val report = PortalGradeApi(http::execute).load(session.token, session.account, year, semester)
                currentCoroutineContext().ensureActive()
                checkSession()
                val snapshot = DataSnapshot(report, System.currentTimeMillis())
                withContext(Dispatchers.IO) {
                    currentCoroutineContext().ensureActive()
                    sessionGuard.withCurrent(session.version) {
                        checkSession()
                        check(store.saveGradeSnapshot(year, semester, snapshot, GradeSource.PORTAL)) { "成绩已读取，但未能保存到本机。" }
                    }
                }
                applyServicePatch(SchoolService.PORTAL, session.version, null, ServiceAuthStatus.VERIFIED, null,
                    System.currentTimeMillis(), generation)
                snapshot
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                checkSession()
                recordServiceFailure(SchoolService.PORTAL, session.version, null, failure, generation)
                throw failure
            }
        }
    }

    internal suspend fun loadChxCourseSnapshot(): ChxCourseOverview? = withContext(Dispatchers.Main.immediate) {
        if (store.webLogoutPending || clearingChxSession) return@withContext null
        val version = sessionGuard.current()
        val uid = webCleanupMutex.withLock {
            sessionGuard.withCurrent(version) {
                val live = android.webkit.CookieManager.getInstance().getCookie(ChxSso.HOME)
                DataSnapshots.courseSnapshotOwner(live, store.chxCookie, store.chxCourseSnapshotOwner)
            }
        } ?: return@withContext null
        sessionGuard.withCurrent(version) { store.loadChxCourseSnapshot(uid)?.data }
    }

    internal fun loadNoticeSnapshot(source: NoticeSource): DataSnapshot<List<Notice>>? =
        store.loadNoticeSnapshot(source)

    internal fun saveNoticeSnapshot(source: NoticeSource, snapshot: DataSnapshot<List<Notice>>) {
        check(store.saveNoticeSnapshot(source, snapshot)) { "通知已读取，但未能保存到本机。" }
    }

    /** 成绩只读取已建立的教务会话；不重放历史票据，失败可继续尝试同站点的网页会话。 */
    suspend fun grades(year: String, semester: String): DataSnapshot<GradeReport> = withContext(Dispatchers.Main.immediate) {
        val version = sessionGuard.current()
        withServiceProbe(SchoolService.TEACHING, version, null) { generation ->
        fun checkSession() = sessionGuard.withCurrent(version) {
            if (store.webLogoutPending) throw CancellationException("网页会话正在清理")
        }
        checkSession()
        val savedBase = TeachingEndpoints.baseForPage(store.loadWebImportPage())
        val bases = (listOfNotNull(savedBase) + TeachingEndpoints.bases).distinct()
        val jar = teachingSessionJar(version)
        var failure: Exception? = null
        for (base in bases) {
            val probe = "$base/cjcx/cjcx_cxDgXscj.html".toHttpUrl()
            val hasWeb = webCleanupMutex.withLock {
                checkSession()
                !android.webkit.CookieManager.getInstance().getCookie(probe.toString()).isNullOrBlank()
            }
            val hasDirect = jar.loadForRequest(probe).isNotEmpty()
            // 用户最近从网页登录时优先复用它，避免旧原生 Cookie 遮蔽新网页会话。
            for (web in if (base == savedBase) listOf(true, false) else listOf(false, true)) {
                if ((web && !hasWeb) || (!web && !hasDirect)) continue
                try {
                    val http = SessionHttpClient(
                        allowedUrl = { TeachingEndpoints.allowsGradeRequest(base, it) },
                        checkSession = ::checkSession,
                        cookieJar = if (web) null else jar,
                        webCookieMutex = webCleanupMutex,
                    )
                    val report = TeachingGradeApi(http, base).load(year, semester)
                    currentCoroutineContext().ensureActive()
                    checkSession()
                    val snapshot = DataSnapshot(report, System.currentTimeMillis())
                    withContext(Dispatchers.IO) {
                        currentCoroutineContext().ensureActive()
                        sessionGuard.withCurrent(version) {
                            checkSession()
                            check(store.saveGradeSnapshot(year, semester, snapshot)) { "成绩已读取，但未能保存到本机。" }
                        }
                    }
                    applyServicePatch(SchoolService.TEACHING, version, null, ServiceAuthStatus.VERIFIED, null,
                        System.currentTimeMillis(), generation)
                    return@withServiceProbe snapshot
                } catch (e: CancellationException) {
                    throw e
                } catch (e: GradeLoadException) {
                    // 已读到业务响应，分页/格式异常应明确报告，不换站点悄悄掩盖。
                    applyServicePatch(SchoolService.TEACHING, version, null, null, ServiceProblem.READ,
                        System.currentTimeMillis(), generation)
                    throw e
                } catch (e: Exception) {
                    if (failure == null || e !is AuthFailed) failure = e
                }
            }
        }
        checkSession()
        val finalFailure = failure ?: AuthFailed(401, "请先完成教务网页登录")
        if (failure == null) {
            applyServicePatch(SchoolService.TEACHING, version, null, ServiceAuthStatus.NOT_CONNECTED, null,
                System.currentTimeMillis(), generation)
        } else {
            recordServiceFailure(SchoolService.TEACHING, version, null, finalFailure, generation)
        }
        throw finalFailure
        }
    }

    /** 学习通课程与任务点只用应用内网页会话；快照变化后旧请求不得回填。 */
    suspend fun chxCourses(): ChxCourseOverview = withContext(Dispatchers.Main.immediate) {
        val version = sessionGuard.current()
        val chxVersion = chxSessionVersion.value
        withServiceProbe(SchoolService.CHX, version, chxVersion) { generation ->
        fun checkSession() = sessionGuard.withCurrent(version) {
            if (store.webLogoutPending || clearingChxSession || chxSessionVersion.value != chxVersion) {
                throw CancellationException("学习通登录状态已变更")
            }
        }
        val uid = webCleanupMutex.withLock {
            checkSession()
            DataSnapshots.cookieOwner(android.webkit.CookieManager.getInstance().getCookie(ChxSso.HOME))
                ?: run {
                    val auth = if (servicesTracker.snapshot().chx.auth == ServiceAuthStatus.AUTH_REQUIRED)
                        ServiceAuthStatus.AUTH_REQUIRED else ServiceAuthStatus.NOT_CONNECTED
                    applyServicePatch(SchoolService.CHX, version, chxVersion, auth, null,
                        System.currentTimeMillis(), generation)
                    throw AuthFailed(401, "请先登录学习通")
                }
        }
        val identity = bindChxRequestIdentity(uid)
        chxRequests.check()
        val current = try {
            chxRequests.read(version, ::checkSession,
                validateRecovery = { it.progressError == null && !it.progressAuthRequired },
                identity = identity, checkIdentity = { checkChxIdentity(identity) }) { owner, checkCurrent ->
                val http = SessionHttpClient(ChxCourseApi::isAllowedUrl, checkCurrent,
                    webCookieMutex = webCleanupMutex, chxRequests = chxRequests, requestOwner = owner,
                    chxBeforeRecovery = { kotlinx.coroutines.delay(1_500L) })
                ChxCourseApi(http).load()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            recordServiceFailure(SchoolService.CHX, version, chxVersion, e, generation)
            throw e
        }
        currentCoroutineContext().ensureActive()
        webCleanupMutex.withLock {
            checkSession()
            val live = DataSnapshots.cookieOwner(android.webkit.CookieManager.getInstance().getCookie(ChxSso.HOME))
            if (live != null && live != uid) throw CancellationException("学习通登录状态已变更")
        }
        val overview = withContext(Dispatchers.IO) {
            currentCoroutineContext().ensureActive()
            sessionGuard.withCurrent(version) {
                checkSession()
                chxRequests.withIdentity(identity, { checkChxIdentity(identity) }) {
                    val merged = DataSnapshots.mergeCourseProgress(store.loadChxCourseSnapshot(uid)?.data, current)
                    store.acceptChxSnapshotOwner(uid)
                    check(store.saveChxCourseSnapshot(uid, merged)) { "课程已读取，但未能保存到本机。" }
                    merged
                }
            }
        }
        checkSession()
        if (overview.progressAuthRequired) {
            applyServicePatch(SchoolService.CHX, version, chxVersion, ServiceAuthStatus.AUTH_REQUIRED, null,
                System.currentTimeMillis(), generation)
        } else {
            // 课程列表读取成功即认证有效；进度/任务点的业务失败保留认证并标 READ。
            applyServicePatch(SchoolService.CHX, version, chxVersion, ServiceAuthStatus.VERIFIED,
                if (overview.progressError.isNullOrBlank()) null else ServiceProblem.READ,
                System.currentTimeMillis(), generation)
        }
        overview
        }
    }

    // 水电（无需学校登录态）：宿舍列表成功落盘；详情复用前台/Worker 共用的带绑定校验缓存。
    internal fun loadPowerRoomsSnapshot(account: String, code: Int): DataSnapshot<List<PowerRoom>>? =
        store.loadPowerRooms(account, code)

    suspend fun powerRooms(account: String, code: Int): List<PowerRoom> {
        val version = sessionGuard.current()
        val rooms = api.powerRooms(account, code)
        currentCoroutineContext().ensureActive()
        sessionGuard.withCurrent(version) {
            check(store.savePowerRooms(account, code, rooms)) { "宿舍列表已读取，但未能保存到本机。" }
        }
        return rooms
    }

    suspend fun powerOdd(): Double? = powerDetail().odd

    suspend fun powerDetail(): PowerDetail =
        com.menglimi.gdust.v2.work.PowerWorker.query(app, force = true)?.detail ?: error("请先绑定宿舍")

    fun savePowerBinding(account: String, code: Int, room: PowerRoom) {
        store.powerAccount = account
        store.powerCode = code
        store.powerRoomVerify = room.verify
        store.powerRoomName = room.name
        store.publishPowerWorkerConfig()
    }
}
