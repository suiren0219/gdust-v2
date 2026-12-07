package com.menglimi.gdust.v2.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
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
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.ui.NexioPageScaffold
import com.menglimi.gdust.v2.ui.NexioTopBarGlassIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.menglimi.gdust.v2.data.PowerDetail
import com.menglimi.gdust.v2.data.PowerQueryPolicy
import com.menglimi.gdust.v2.data.PowerQueryPreset
import com.menglimi.gdust.v2.data.PowerSample
import com.menglimi.gdust.v2.data.PowerRoom
import com.menglimi.gdust.v2.work.PowerWorker
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.data.isNetworkDown
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.LocalPageActive
import com.menglimi.gdust.v2.ui.secondaryTextColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * Layout adapted from NexioSchedule, revision 28a99a3:
 * ui-shared/.../ui/screens/SettingsScreen.kt and ui/activities/PreferenceSettingsScreen.kt.
 * Uses the same large-title, grouped-card and Miuix preference rhythm with real power data.
 */
@Composable
fun PowerScreen(repo: Repository) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val active = LocalPageActive.current
    val ds = LocalDs.current
    val secondary = secondaryTextColor()
    val preferenceSummary = BasicComponentDefaults.summaryColor(color = secondary)
    val scope = rememberCoroutineScope()
    val store = repo.store

    var account by remember { mutableStateOf(store.powerAccount) }
    var code by remember { mutableStateOf(store.powerCode.takeIf { it > 0 }?.toString() ?: "") }
    var rooms by remember { mutableStateOf<List<PowerRoom>>(emptyList()) }
    val initialReading = remember { PowerWorker.cachedReading(ctx) }
    var detail by remember { mutableStateOf<PowerDetail?>(initialReading?.detail) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var netDown by remember { mutableStateOf(false) }
    var intervalSaved by remember { mutableStateOf(false) }
    var sampleIntervalLocal by remember { mutableStateOf(store.sampleIntervalMinutes) }
    var queryPreset by remember { mutableStateOf(store.powerQueryPreset) }
    var hasBinding by remember { mutableStateOf(store.hasPowerBinding) }
    var editingBinding by remember { mutableStateOf(false) }
    var roomName by remember { mutableStateOf(store.powerRoomName) }
    var roomQueryAccount by remember { mutableStateOf("") }
    var roomQueryCode by remember { mutableStateOf(0) }
    var updatedAt by remember { mutableStateOf(initialReading?.updatedAt) }
    var showHistory by remember { mutableStateOf(false) }

    fun refresh(force: Boolean = true) {
        if (!hasBinding || busy) return
        busy = true
        msg = ""
        netDown = false
        scope.launch {
            try {
                PowerWorker.query(ctx, force = force)?.let { result ->
                    detail = result.detail
                    updatedAt = result.updatedAt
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

    LaunchedEffect(active) {
        if (active && queryPreset != PowerQueryPreset.MANUAL) refresh(force = false)
    }
    val samples = remember(detail, busy, roomName) { store.loadSamples().sortedBy { it.time } }
    val powerSamples = remember(samples) { samples.map { PowerSample(it.time, it.odd) } }
    val now = System.currentTimeMillis()
    val weekUsage = remember(detail, updatedAt) {
        preparePowerWeekUsage(
            detail?.weekUse.orEmpty(),
            updatedAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.of("Asia/Shanghai")).toLocalDate() },
        )
    }
    val estimate = PowerQueryPolicy.estimate(powerSamples, now)
    val queryPlan = PowerQueryPolicy.plan(queryPreset, sampleIntervalLocal, powerSamples, now,
        store.warnThreshold.toDouble(), store.warnDropRate.toDouble())
    // 历史记录是独立子页（日历视图），返回时回到电量页。
    if (showHistory) {
        PowerHistoryScreen(repo, onBack = { showHistory = false })
        return
    }
    val pullState = remember { androidx.compose.material3.pulltorefresh.PullToRefreshState() }

    NexioPageScaffold(
        title = "宿舍电费",
        hasBottomBar = true,
        endAction = if (hasBinding && !editingBinding) {
            { backdrop, bAlpha, sAlpha ->
                NexioTopBarGlassIconButton(
                    icon = NexioIcons.Refresh,
                    contentDescription = "刷新电量",
                    onClick = { refresh() },
                    backdrop = backdrop,
                    backdropAlpha = bAlpha,
                    shadowAlpha = sAlpha,
                    enabled = !busy,
                    iconTint = ds.accent,
                )
            }
        } else null,
    ) { scaffoldPadding, _, _ ->
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = busy && hasBinding && !editingBinding,
        onRefresh = { if (!editingBinding) refresh() },
        state = pullState,
        modifier = Modifier.fillMaxSize(),
    ) {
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
        PageSubtitle(if (hasBinding) roomName.ifBlank { "已绑定宿舍" } else "绑定宿舍，查看宿舍电量")
        Spacer(Modifier.height(AppUiTokens.CardGap))

        CardExpand(visible = msg.isNotEmpty()) {
            Column {
                AppCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("查询未完成", fontSize = AppUiTokens.CardTitleSize, fontWeight = FontWeight.SemiBold, color = ds.danger)
                        Text(msg, fontSize = 14.sp, lineHeight = 21.sp, color = secondary)
                        if (hasBinding && !editingBinding) {
                            NexioActionButton("重新查询", enabled = !busy, modifier = Modifier.padding(top = 4.dp)) { refresh() }
                        }
                    }
                }
                Spacer(Modifier.height(AppUiTokens.CardGap))
            }
        }

        if (hasBinding && !editingBinding) {
            val daysLeft = estimate.daysLeft
            AppCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("剩余电量", fontSize = AppUiTokens.CaptionSize, color = secondary)
                    // “查询中”是文字状态，用状态字号；读数与占位符用指标字号。
                    val querying = detail?.odd == null && busy
                    Row(Modifier.fillMaxWidth()) {
                        // 单位先占位，读数按剩余宽度缩小，保留完整数值。
                        BasicText(
                            detail?.odd?.let { "%.1f".format(it) } ?: if (busy) "查询中" else "--",
                            style = NexioTheme.textStyles.main.copy(
                                fontSize = if (querying) AppUiTokens.StatusSize else AppUiTokens.MetricSize,
                                fontWeight = if (querying) FontWeight.SemiBold else FontWeight.Bold,
                                color = if (detail?.odd?.let { it < store.warnThreshold } == true) ds.danger else ds.text,
                            ),
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = 1.sp,
                                maxFontSize = if (querying) AppUiTokens.StatusSize else AppUiTokens.MetricSize,
                                stepSize = 0.5.sp,
                            ),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
                        )
                        Text(
                            "度", fontSize = AppUiTokens.CaptionSize, color = secondary,
                            modifier = Modifier.alignByBaseline().padding(start = 6.dp),
                        )
                    }
                    Text(
                        when {
                            busy -> "正在更新电量"
                            msg.isNotEmpty() && detail != null -> "更新失败，保留上次查询结果"
                            updatedAt != null -> "最近查询 " + java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA)
                                .format(java.util.Date(updatedAt!!))
                            queryPreset == PowerQueryPreset.MANUAL -> "手动模式，点击刷新查询"
                            else -> "等待查询"
                        },
                        fontSize = AppUiTokens.CaptionSize, color = secondary,
                    )
                }
            }
            Spacer(Modifier.height(AppUiTokens.CardGap))
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap)) {
                AppCard(Modifier.weight(1f).fillMaxHeight(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                    PowerMetric("今日用电", detail?.todayUse?.let { "%.1f".format(it) } ?: "—", unit = "度")
                }
                AppCard(Modifier.weight(1f).fillMaxHeight(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                    PowerMetric("粗估可用", daysLeft?.let { "约 %.1f".format(it) } ?: "—", unit = "天",
                        warn = daysLeft?.let { it < 3 } == true)
                    Text(
                        estimate.state.explanation,
                        fontSize = AppUiTokens.CaptionSize,
                        lineHeight = 19.sp,
                        color = secondary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(AppUiTokens.CardGap))

            if (weekUsage.days.isNotEmpty()) {
                PowerWeekUsageCard(weekUsage)
                Spacer(Modifier.height(AppUiTokens.CardGap))
            }

            SectionHeader("查询与采样")
            SettingGroup {
                ArrowPreference(
                    title = if (busy) "正在刷新" else "立即刷新",
                    summary = "从完美校园更新电量", summaryColor = preferenceSummary, onClick = { refresh() }, enabled = !busy,
                )
                ArrowPreference(
                    title = "重新绑定宿舍", summary = roomName, summaryColor = preferenceSummary, enabled = !busy,
                    onClick = { editingBinding = true; rooms = emptyList(); msg = "" },
                )
            }
            AppCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("查询预设", fontSize = AppUiTokens.CardTitleSize, fontWeight = FontWeight.SemiBold, color = ds.text)
                    SegmentedChoice(
                        options = PowerQueryPreset.entries.map { it to it.title },
                        selected = queryPreset,
                        onSelect = {
                            queryPreset = it
                            store.powerQueryPreset = it
                            intervalSaved = true
                        },
                    )
                    Text(queryPreset.description, fontSize = 14.sp, lineHeight = 20.sp, color = secondary)
                    CardExpand(visible = queryPreset == PowerQueryPreset.CUSTOM) {
                        Column {
                            SegmentedChoice(
                                options = listOf(15, 30, 60, 120).map { it to "${it}分" },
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
                        "${queryPreset.title} · " +
                            (queryPlan.intervalMinutes?.let { "当前约每 $it 分钟采样" } ?: "仅手动刷新时采样") +
                            "，保留最近 30 天。",
                        fontSize = AppUiTokens.CaptionSize, lineHeight = 19.sp, color = secondary,
                    )
                    Text(
                        queryPlan.intervalMinutes?.let { "当前节奏约 $it 分钟 · ${queryPlan.reason}" } ?: queryPlan.reason,
                        fontSize = AppUiTokens.CaptionSize, color = secondary,
                    )
                    Text(
                        "后台仅在 07:30–22:05 查询，实际执行可能受系统省电影响；随时可手动刷新。" +
                            "低电量和掉电预警保留，同类提醒间隔 12 小时。",
                        fontSize = AppUiTokens.CaptionSize, lineHeight = 19.sp, color = secondary,
                    )
                    if (intervalSaved) Text("已保存", fontSize = AppUiTokens.CaptionSize, color = ds.accentText)
                }
            }
            Spacer(Modifier.height(AppUiTokens.CardGap))
        } else {
            AppCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (hasBinding) "重新绑定宿舍" else "绑定宿舍", fontSize = AppUiTokens.CardTitleSize, fontWeight = FontWeight.SemiBold, color = ds.text)
                    Text("使用完美校园水电账号查询，选定房间后保存到本机。", fontSize = 14.sp, color = secondary)
                    NexioField(account, { account = it; rooms = emptyList() }, "水电账号（完美校园 outid）")
                    NexioField(code, { code = it; rooms = emptyList() }, "学校代码（广科 1000145）", KeyboardType.Number)
                    // 表单主操作整宽；“保留当前绑定”是次操作，在下方同宽。
                    NexioActionButton(
                        if (busy) "正在查询房间" else "查询我的房间",
                        enabled = !busy && account.isNotBlank() && (code.toIntOrNull() ?: 0) > 0,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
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
                    if (hasBinding) {
                        SettingActionText(
                            text = "保留当前绑定",
                            enabled = !busy,
                            onClick = {
                                editingBinding = false
                                account = store.powerAccount
                                code = store.powerCode.toString()
                                rooms = emptyList()
                                msg = ""
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            Spacer(Modifier.height(AppUiTokens.CardGap))
            if (rooms.isNotEmpty()) {
                SectionHeader("选择房间")
                // SettingGroup 自带卡后间距，与历史卡之间保持 12dp。
                SettingGroup {
                    rooms.forEach { room ->
                        ArrowPreference(
                            title = room.name, summary = "绑定此房间", summaryColor = preferenceSummary, enabled = !busy,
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

        // 历史记录入口放在绑定分支之外：本机采样历史不依赖是否已绑定房间。
        AppCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("查询历史记录", fontSize = AppUiTokens.CardTitleSize, fontWeight = FontWeight.SemiBold, color = ds.text)
                Text("按日历查看每天的电量与采样明细，保留最近 30 天。", fontSize = 14.sp, lineHeight = 21.sp, color = secondary)
                NexioActionButton("打开历史记录", modifier = Modifier.padding(top = 4.dp)) { showHistory = true }
            }
        }
    }
    } // PullToRefreshBox
    } // NexioPageScaffold

    NetworkDownDialog(visible = active && netDown, onDismiss = { netDown = false })
}


/** 只展示学校详情中的周用电；不从余额或本机采样推导缺失日期。 */
@Composable
private fun PowerWeekUsageCard(usage: PowerWeekUsage) {
    val ds = LocalDs.current
    val secondary = secondaryTextColor()
    val maxKwh = usage.days.maxOf { it.kwh }

    AppCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "最近一周用电",
                fontSize = AppUiTokens.CardTitleSize,
                fontWeight = FontWeight.SemiBold,
                color = ds.text,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                if (usage.orderedByDate) "最新有效返回日起的 7 日内 · kWh（千瓦时）"
                else "学校近一周返回 · 按返回顺序 · kWh（千瓦时）",
                fontSize = AppUiTokens.CaptionSize,
                color = secondary,
            )
            val fontScale = LocalDensity.current.fontScale
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // 窄屏或大字体时横向滚动，日期和数值不缩成小字。
                val longestLabel = usage.days.maxOf { maxOf(it.valueLabel.length, it.axisLabel.length) }
                val columnWidth = maxOf(48.dp, (longestLabel * 8 + 8).dp) * fontScale
                val chartWidth = maxOf(maxWidth, columnWidth * usage.days.size)
                Row(Modifier.horizontalScroll(rememberScrollState()).fillMaxWidth()) {
                    Row(Modifier.width(chartWidth)) {
                        usage.days.forEach { day ->
                            Column(
                                modifier = Modifier.weight(1f).clearAndSetSemantics {
                                    contentDescription = day.contentDescription
                                },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    day.valueLabel,
                                    fontSize = AppUiTokens.FootnoteSize,
                                    color = ds.sub,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Canvas(Modifier.fillMaxWidth().height(84.dp)) {
                                    val baseline = size.height - 1.dp.toPx()
                                    drawLine(
                                        color = ds.cardStroke,
                                        start = Offset(0f, baseline),
                                        end = Offset(size.width, baseline),
                                        strokeWidth = 1.dp.toPx(),
                                    )
                                    val barWidth = minOf(18.dp.toPx(), size.width * 0.7f)
                                    if (day.kwh == 0.0) {
                                        // 零值只有基线标记，不绘制有高度的耗电柱。
                                        drawLine(
                                            color = ds.accent,
                                            start = Offset((size.width - barWidth) / 2f, baseline),
                                            end = Offset((size.width + barWidth) / 2f, baseline),
                                            strokeWidth = 2.dp.toPx(),
                                        )
                                    } else {
                                        val barHeight = baseline * day.heightFraction(maxKwh)
                                        drawRoundRect(
                                            color = ds.accent,
                                            topLeft = Offset((size.width - barWidth) / 2f, baseline - barHeight),
                                            size = Size(barWidth, barHeight),
                                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                                        )
                                    }
                                }
                                Text(
                                    day.axisLabel,
                                    fontSize = AppUiTokens.FootnoteSize,
                                    color = secondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
            Text(
                "仅显示学校提供的 ${usage.days.size} 条有效记录，缺失日期不计为零。",
                fontSize = AppUiTokens.CaptionSize,
                color = secondary,
            )
        }
    }
}

/** 页面专用信息列，与余额卡分离，窄屏也能保留完整标签。 */
@Composable
private fun PowerMetric(label: String, value: String, unit: String, warn: Boolean = false) {
    val ds = LocalDs.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, fontSize = AppUiTokens.CaptionSize, color = ds.sub)
        Row(Modifier.fillMaxWidth()) {
            BasicText(
                value,
                style = NexioTheme.textStyles.main.copy(
                    fontSize = AppUiTokens.MetricSize,
                    fontWeight = FontWeight.Bold,
                    color = if (warn) ds.danger else ds.text,
                ),
                autoSize = TextAutoSize.StepBased(
                    minFontSize = 1.sp,
                    maxFontSize = AppUiTokens.MetricSize,
                    stepSize = 0.5.sp,
                ),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
            )
            Text(
                unit, fontSize = AppUiTokens.CaptionSize, color = ds.sub,
                modifier = Modifier.alignByBaseline().padding(start = 5.dp),
            )
        }
    }
}
