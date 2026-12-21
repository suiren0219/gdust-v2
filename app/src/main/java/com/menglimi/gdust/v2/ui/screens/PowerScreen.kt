package com.menglimi.gdust.v2.ui.screens

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.basiccomponent.BasicComponentDefaults
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousCapsule
import com.menglimi.gdust.v2.data.PowerDetail
import com.menglimi.gdust.v2.data.PowerQueryPolicy
import com.menglimi.gdust.v2.data.PowerQueryPreset
import com.menglimi.gdust.v2.data.PowerRoom
import com.menglimi.gdust.v2.data.PowerSample
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.data.isNetworkDown
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalCardAppearance
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.LocalPageActive
import com.menglimi.gdust.v2.ui.NexioPageScaffold
import com.menglimi.gdust.v2.ui.NexioTopBarGlassIconButton
import com.menglimi.gdust.v2.work.PowerWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val powerUpdatedFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.CHINA)

private val powerCacheWatchKeys = setOf(
    "power_query_preset",
    "sample_interval",
    "warn_th",
    "warn_drop",
    "samples",
)

private val powerWorkerWatchKeys = setOf(
    "cached_detail",
    "last_sample",
    "cached_binding",
    "account",
    "code",
    "verify",
    "name",
    "threshold",
    "drop_rate",
    "interval",
    "query_preset",
)

/** Nexio 分组卡片；查询、绑定与采样沿用原有数据链路。 */
@Composable
fun PowerScreen(repo: Repository, onOpenHistory: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val active = LocalPageActive.current
    val ds = LocalDs.current
    val preferenceSummary = BasicComponentDefaults.summaryColor(color = nexioSupportingTextColor())
    val scope = rememberCoroutineScope()
    val store = repo.store

    var account by remember(store) { mutableStateOf(store.powerAccount) }
    var code by remember(store) { mutableStateOf(store.powerCode.takeIf { it > 0 }?.toString() ?: "") }
    var rooms by remember { mutableStateOf<List<PowerRoom>>(emptyList()) }
    val initialReading = remember(store, ctx) { PowerWorker.cachedReading(ctx) }
    var detail by remember(store) { mutableStateOf<PowerDetail?>(initialReading?.detail) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var netDown by remember { mutableStateOf(false) }
    var intervalSaved by remember { mutableStateOf(false) }
    var sampleIntervalLocal by remember(store) { mutableStateOf(store.sampleIntervalMinutes) }
    var queryPreset by remember(store) { mutableStateOf(store.powerQueryPreset) }
    var warnThresholdLocal by remember(store) { mutableStateOf(store.warnThreshold) }
    var warnDropRateLocal by remember(store) { mutableStateOf(store.warnDropRate) }
    var hasBinding by remember(store) { mutableStateOf(store.hasPowerBinding) }
    var editingBinding by remember { mutableStateOf(false) }
    var roomName by remember(store) { mutableStateOf(store.powerRoomName) }
    var roomQueryAccount by remember { mutableStateOf("") }
    var roomQueryCode by remember { mutableStateOf(0) }
    var updatedAt by remember(store) { mutableStateOf(initialReading?.updatedAt) }
    var samples by remember(store) { mutableStateOf<List<com.menglimi.gdust.v2.data.Store.Sample>>(emptyList()) }
    val sampleReloads = remember(store) { MutableStateFlow(0L) }
    var showHistory by remember { mutableStateOf(false) }

    fun syncFromStore() {
        val bound = store.hasPowerBinding
        val nextPreset = store.powerQueryPreset
        val nextInterval = store.sampleIntervalMinutes
        if (nextPreset != queryPreset || nextInterval != sampleIntervalLocal) {
            intervalSaved = false
        }
        hasBinding = bound
        roomName = store.powerRoomName
        if (!editingBinding) {
            account = store.powerAccount
            code = store.powerCode.takeIf { it > 0 }?.toString() ?: ""
        }
        queryPreset = nextPreset
        sampleIntervalLocal = nextInterval
        warnThresholdLocal = store.warnThreshold
        warnDropRateLocal = store.warnDropRate
        val reading = PowerWorker.cachedReading(ctx)
        detail = reading?.detail
        updatedAt = reading?.updatedAt
    }

    fun refresh(force: Boolean = true) {
        if (!store.hasPowerBinding || busy) return
        busy = true
        msg = ""
        netDown = false
        scope.launch {
            try {
                PowerWorker.query(ctx, force = force)?.let { result ->
                    detail = result.detail
                    updatedAt = result.updatedAt
                }
                sampleReloads.update { it + 1 }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                netDown = error.isNetworkDown()
                msg = error.message ?: "查询失败"
            } finally {
                busy = false
            }
        }
    }

    DisposableEffect(store, ctx, active) {
        if (!active) return@DisposableEffect onDispose {}
        syncFromStore()
        sampleReloads.update { it + 1 }
        val appCtx = ctx.applicationContext
        val cachePrefs = appCtx.getSharedPreferences("gdust_cache", Context.MODE_PRIVATE)
        val powerPrefs = appCtx.getSharedPreferences("gdust_power", Context.MODE_PRIVATE)
        val looper = runCatching { Looper.getMainLooper() }.getOrNull()
        val handler = looper?.let { Handler(it) }
        val refreshTask = Runnable { syncFromStore() }
        fun scheduleSync(loadSamples: Boolean = false) {
            if (handler == null || Looper.myLooper() == looper) {
                refreshTask.run()
            } else {
                handler.removeCallbacks(refreshTask)
                handler.post(refreshTask)
            }
            if (loadSamples) sampleReloads.update { it + 1 }
        }
        val cacheListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key in powerCacheWatchKeys) scheduleSync(key == null || key == "samples")
        }
        val powerListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key in powerWorkerWatchKeys) scheduleSync()
        }
        cachePrefs.registerOnSharedPreferenceChangeListener(cacheListener)
        powerPrefs.registerOnSharedPreferenceChangeListener(powerListener)
        onDispose {
            cachePrefs.unregisterOnSharedPreferenceChangeListener(cacheListener)
            powerPrefs.unregisterOnSharedPreferenceChangeListener(powerListener)
            handler?.removeCallbacks(refreshTask)
        }
    }

    LaunchedEffect(active, store) {
        if (!active) return@LaunchedEffect
        sampleReloads.collectLatest {
            samples = withContext(Dispatchers.IO) { store.loadSamples().sortedBy { it.time } }
        }
    }

    LaunchedEffect(active) {
        if (active && store.hasPowerBinding && store.powerQueryPreset != PowerQueryPreset.MANUAL) {
            refresh(force = false)
        }
    }

    BackHandler(enabled = active && editingBinding) {
        editingBinding = false
        account = store.powerAccount
        code = store.powerCode.takeIf { it > 0 }?.toString() ?: ""
        rooms = emptyList()
        msg = ""
    }

    val powerSamples = remember(samples) { samples.map { PowerSample(it.time, it.odd) } }
    val policyNow = remember(powerSamples, updatedAt, active) { System.currentTimeMillis() }
    val weekUsage = remember(detail, updatedAt) {
        preparePowerWeekUsage(
            detail?.weekUse.orEmpty(),
            updatedAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.of("Asia/Shanghai")).toLocalDate() },
        )
    }
    val estimate = remember(powerSamples, policyNow) {
        PowerQueryPolicy.estimate(powerSamples, policyNow)
    }
    val queryPlan = remember(queryPreset, sampleIntervalLocal, powerSamples, policyNow, warnThresholdLocal, warnDropRateLocal) {
        PowerQueryPolicy.plan(
            queryPreset,
            sampleIntervalLocal,
            powerSamples,
            policyNow,
            warnThresholdLocal.toDouble(),
            warnDropRateLocal.toDouble(),
        )
    }
    val updatedAtText = remember(updatedAt) {
        updatedAt?.let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(powerUpdatedFormatter)
        }
    }
    val presetOptions = remember { PowerQueryPreset.entries.map { it to it.title } }
    val intervalOptions = remember { listOf(15, 30, 60, 120).map { it to "${it}分" } }

    if (showHistory) {
        PowerHistoryScreen(repo, onBack = { showHistory = false }, hasBottomBar = true)
        return
    }
    val pullState = remember { PullToRefreshState() }
    val canRefresh = hasBinding && !editingBinding

    NexioPageScaffold(
        title = "宿舍电费",
        hasBottomBar = true,
        endAction = if (canRefresh) {
            { backdrop, bAlpha, sAlpha ->
                NexioTopBarGlassIconButton(
                    icon = NexioIcons.Refresh,
                    contentDescription = "刷新电量",
                    onClick = { refresh() },
                    backdrop = backdrop,
                    backdropAlpha = bAlpha,
                    shadowAlpha = sAlpha,
                    enabled = !busy,
                    iconTint = ds.accentText,
                )
            }
        } else null,
    ) { scaffoldPadding, _, _ ->
        PullToRefreshBox(
            isRefreshing = busy && canRefresh,
            onRefresh = { if (canRefresh) refresh() },
            state = pullState,
            modifier = Modifier.fillMaxSize(),
            indicator = {
                if (canRefresh) {
                    PullToRefreshDefaults.Indicator(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = scaffoldPadding.calculateTopPadding()),
                        isRefreshing = busy,
                        state = pullState,
                        containerColor = ds.card,
                        color = ds.accent,
                    )
                }
            },
        ) {
            Column(
                Modifier.fillMaxSize().imePadding().overScrollVertical().scrollEndHaptic()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = nexioPagePadding())
                    .padding(top = scaffoldPadding.calculateTopPadding(), bottom = scaffoldPadding.calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
            ) {
                PageSubtitle(if (hasBinding) roomName.ifBlank { "已绑定宿舍" } else "绑定宿舍，查看宿舍电量")
                if (msg.isNotEmpty()) {
                    NexioStateCard(
                        title = "查询未完成",
                        message = msg,
                        isError = true,
                        actionText = if (canRefresh && !busy) "重新查询" else null,
                        onAction = if (canRefresh && !busy) { { refresh() } } else null,
                    )
                }

                if (canRefresh) {
                    if (detail == null && !busy && msg.isEmpty()) {
                        NexioStateCard(
                            title = "尚未获取电量读数",
                            message = if (queryPreset == PowerQueryPreset.MANUAL) {
                                "当前为手动查询模式，点击下方按钮即可查询最新宿舍电量。"
                            } else {
                                "暂无本机电量缓存，点击下方按钮立即查询。"
                            },
                            actionText = "立即查询",
                            onAction = { refresh() },
                        )
                    } else {
                        val lowPower = detail?.odd?.let { it < warnThresholdLocal } == true
                        val thresholdLabel = if (warnThresholdLocal % 1f == 0f) {
                            warnThresholdLocal.toInt().toString()
                        } else {
                            "%.1f".format(Locale.US, warnThresholdLocal)
                        }
                        PowerBalanceCard(if (lowPower) SettingsAccents.Orange else ds.success) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("剩余电量", fontSize = AppUiTokens.CaptionSize, color = ds.sub, modifier = Modifier.weight(1f))
                                PowerStatus(
                                    when {
                                        lowPower -> "电量偏低"
                                        busy -> "更新中"
                                        msg.isNotEmpty() -> "更新失败"
                                        detail != null -> "已绑定"
                                        else -> "待查询"
                                    },
                                    warning = lowPower || msg.isNotEmpty(),
                                )
                            }
                            PowerReading(
                                detail?.odd?.let { "%.1f".format(it) } ?: "—",
                                "度",
                                prominent = true,
                                warning = lowPower,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                            Text(
                                when {
                                    busy -> "正在更新电量"
                                    msg.isNotEmpty() && detail != null -> "更新失败，保留上次查询结果"
                                    updatedAtText != null -> "最近查询 $updatedAtText"
                                    queryPreset == PowerQueryPreset.MANUAL -> "手动模式，点击刷新查询"
                                    else -> "等待查询"
                                },
                                fontSize = AppUiTokens.CaptionSize,
                                color = ds.sub,
                            )
                            if (lowPower) {
                                Text(
                                    "低于预警阈值 $thresholdLabel 度，请及时充值。",
                                    fontSize = AppUiTokens.CaptionSize,
                                    color = ds.danger,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }
                        }
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val metrics: @Composable (Modifier) -> Unit = { modifier ->
                                PowerMetric("今日用电", detail?.todayUse?.let { "%.1f".format(it) } ?: "—", "度", modifier)
                                PowerMetric(
                                    "粗估可用",
                                    estimate.daysLeft?.let { "约 %.1f".format(it) } ?: "—",
                                    "天",
                                    modifier,
                                    warning = estimate.daysLeft?.let { it < 3 } == true,
                                )
                            }
                            if (maxWidth < 360.dp || LocalDensity.current.fontScale > 1.2f) {
                                Column(verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap)) {
                                    metrics(Modifier.fillMaxWidth())
                                }
                            } else {
                                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap)) {
                                    metrics(Modifier.weight(1f).fillMaxHeight())
                                }
                            }
                        }
                        FootnoteText("粗估可用：${estimate.state.explanation}")
                        if (weekUsage.days.isNotEmpty()) PowerWeekUsageCard(weekUsage)
                    }

                    Column(Modifier.fillMaxWidth()) {
                        SectionHeader("查询与采样")
                        AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                            Text("查询预设", fontSize = AppUiTokens.CardTitleSize, fontWeight = FontWeight.SemiBold, color = ds.text)
                            SettingsChoice(
                                options = presetOptions,
                                selected = queryPreset,
                                onSelect = {
                                    queryPreset = it
                                    store.powerQueryPreset = it
                                    intervalSaved = true
                                },
                                modifier = Modifier.padding(top = 12.dp),
                            )
                            Text(
                                queryPreset.description,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = ds.sub,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                            CardExpand(visible = queryPreset == PowerQueryPreset.CUSTOM) {
                                Column(Modifier.padding(top = 12.dp)) {
                                    SettingsChoice(
                                        options = intervalOptions,
                                        selected = sampleIntervalLocal,
                                        onSelect = {
                                            sampleIntervalLocal = it
                                            store.sampleIntervalMinutes = it
                                            intervalSaved = true
                                        },
                                    )
                                }
                            }
                            Text(
                                (queryPlan.intervalMinutes?.let { "当前约每 $it 分钟采样" } ?: "仅手动刷新时采样") +
                                    "\n保留最近 30 天\n${queryPlan.reason}",
                                fontSize = AppUiTokens.CaptionSize,
                                lineHeight = 21.sp,
                                color = ds.sub,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                            Text(
                                "后台仅在 07:30–22:05 查询，实际执行可能受系统省电影响；随时可手动刷新。" +
                                    "低电量和掉电预警保留，同类提醒间隔 12 小时。",
                                fontSize = AppUiTokens.CaptionSize,
                                lineHeight = 21.sp,
                                color = ds.sub,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                            if (intervalSaved) {
                                Text(
                                    "已保存",
                                    fontSize = AppUiTokens.CaptionSize,
                                    color = ds.accentText,
                                    modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                        }
                    }
                    AppCard(Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = "重新绑定宿舍",
                            summary = roomName,
                            summaryColor = preferenceSummary,
                            enabled = !busy,
                            onClick = { editingBinding = true; rooms = emptyList(); msg = "" },
                        )
                    }
                } else if (!hasBinding && !editingBinding) {
                    NexioStateCard(
                        title = "尚未绑定宿舍",
                        message = "使用完美校园水电账号绑定宿舍房间后，即可查看剩余电量、近 7 日用电趋势与低电量预警。",
                        actionText = "绑定宿舍",
                        onAction = { editingBinding = true; rooms = emptyList(); msg = "" },
                    )
                } else {
                    AppCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (hasBinding) "重新绑定宿舍" else "绑定宿舍",
                                fontSize = AppUiTokens.CardTitleSize,
                                fontWeight = FontWeight.SemiBold,
                                color = ds.text,
                                modifier = Modifier.weight(1f),
                            )
                            PowerStatus(if (hasBinding) "修改绑定" else "未绑定")
                        }
                        Text(
                            "使用完美校园水电账号查询，选定房间后保存到本机。",
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = ds.sub,
                            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                        )
                        PowerBindingField(account, { account = it; rooms = emptyList() }, "水电账号（完美校园 outid）")
                        Spacer(Modifier.height(8.dp))
                        PowerBindingField(code, { code = it; rooms = emptyList() }, "学校代码（广科 1000145）", KeyboardType.Number)
                        NexioActionButton(
                            if (busy) "正在查询房间" else "查询我的房间",
                            enabled = !busy && account.isNotBlank() && (code.toIntOrNull() ?: 0) > 0,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        ) {
                            // 保留本次查询参数，避免输入变更后把房间绑定到另一个账号。
                            val requestedAccount = account.trim()
                            val requestedCode = code.toIntOrNull() ?: return@NexioActionButton
                            busy = true
                            rooms = emptyList()
                            msg = ""
                            netDown = false
                            scope.launch {
                                try {
                                    val result = repo.powerRooms(requestedAccount, requestedCode)
                                    if (account.trim() == requestedAccount && code.toIntOrNull() == requestedCode) {
                                        roomQueryAccount = requestedAccount
                                        roomQueryCode = requestedCode
                                        rooms = result
                                        if (result.isEmpty()) msg = "该账号名下没有房间，请检查账号与学校代码。"
                                    }
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    netDown = error.isNetworkDown()
                                    msg = error.message ?: "查询失败"
                                } finally {
                                    busy = false
                                }
                            }
                        }
                        SettingActionText(
                            text = if (hasBinding) "保留当前绑定" else "返回",
                            enabled = !busy,
                            onClick = {
                                editingBinding = false
                                account = store.powerAccount
                                code = store.powerCode.takeIf { it > 0 }?.toString() ?: ""
                                rooms = emptyList()
                                msg = ""
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                    if (rooms.isNotEmpty()) {
                        Column(Modifier.fillMaxWidth()) {
                            SectionHeader("选择房间")
                            AppCard(Modifier.fillMaxWidth()) {
                                rooms.forEachIndexed { index, room ->
                                    if (index > 0) SettingDivider()
                                    ArrowPreference(
                                        title = room.name,
                                        summary = "绑定此房间",
                                        summaryColor = preferenceSummary,
                                        enabled = !busy,
                                        onClick = {
                                            repo.savePowerBinding(roomQueryAccount, roomQueryCode, room)
                                            account = roomQueryAccount
                                            code = roomQueryCode.toString()
                                            roomName = room.name
                                            hasBinding = true
                                            editingBinding = false
                                            detail = null
                                            updatedAt = null
                                            rooms = emptyList()
                                            refresh()
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                // 本机历史不依赖当前绑定，未绑定时仍保留入口。
                AppCard(Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "查询历史记录",
                        summary = "按日历查看电量与采样明细 · 最近 30 天",
                        summaryColor = preferenceSummary,
                        onClick = {
                            if (onOpenHistory != null) onOpenHistory() else showHistory = true
                        },
                    )
                }
            }
        }
    }
    NetworkDownDialog(visible = active && netDown, onDismiss = { netDown = false })
}

@Composable
private fun PowerBalanceCard(accent: Color, content: @Composable ColumnScope.() -> Unit) {
    val cardConfig = LocalCardAppearance.current
    val stripClearance = if (cardConfig.style.usesAccentStrip) 4.dp else 0.dp
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        accentStripColor = accent,
        cardTintColor = accent,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(
                start = AppUiTokens.CardPadding + stripClearance,
                end = AppUiTokens.CardPadding,
                top = AppUiTokens.CardPadding,
                bottom = AppUiTokens.CardPadding,
            ),
            content = content,
        )
    }
}

@Composable
private fun PowerBindingField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    if (LocalDensity.current.fontScale <= 1.2f) {
        NexioField(value, onValueChange, label, keyboardType)
    } else {
        val ds = LocalDs.current
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, fontSize = AppUiTokens.CardTitleSize, lineHeight = 24.sp, color = ds.text)
            BasicTextField(
                value = value, onValueChange = onValueChange,
                singleLine = true,
                textStyle = NexioTheme.textStyles.body1.copy(color = ds.text, lineHeight = 24.sp),
                cursorBrush = SolidColor(ds.accent),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    .semantics { contentDescription = label },
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        if (value.isEmpty()) Text("请输入", fontSize = 16.sp, lineHeight = 24.sp, color = ds.sub)
                        inner()
                    }
                },
            )
        }
    }
}

@Composable
private fun PowerMetric(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier,
    warning: Boolean = false,
) {
    val ds = LocalDs.current
    AppCard(modifier, insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
        Text(label, fontSize = AppUiTokens.CaptionSize, lineHeight = 19.sp, color = ds.sub)
        PowerReading(value, unit, warning = warning, modifier = Modifier.padding(top = 8.dp))
    }
}

/** 主指标、次指标与历史共用；极长读数可横向查看，单位始终可见。 */
@Composable
internal fun PowerReading(
    value: String,
    unit: String,
    prominent: Boolean = false,
    warning: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val ds = LocalDs.current
    Row(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        BasicText(
            value,
            style = NexioTheme.textStyles.main.copy(
                fontSize = if (prominent) AppUiTokens.MetricSize else AppUiTokens.StatusSize,
                lineHeight = if (prominent) 42.sp else 30.sp,
                fontWeight = FontWeight.Bold,
                color = if (warning) ds.danger else ds.text,
            ),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(1f, fill = false).alignByBaseline().horizontalScroll(rememberScrollState()),
        )
        Text(unit, fontSize = AppUiTokens.CaptionSize, color = ds.sub,
            modifier = Modifier.alignByBaseline().padding(start = 6.dp))
    }
}

@Composable
private fun PowerStatus(label: String, warning: Boolean = false) {
    val ds = LocalDs.current
    Box(Modifier.background(ds.breakBar, ContinuousCapsule).padding(horizontal = 10.dp, vertical = 5.dp)) {
        Text(label, fontSize = AppUiTokens.FootnoteSize, fontWeight = FontWeight.Medium,
            color = if (warning) ds.danger else ds.sub)
    }
}
