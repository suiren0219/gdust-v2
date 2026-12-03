package com.menglimi.gdust.v2.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.menglimi.gdust.v2.system.BackgroundAccessPolicy
import com.menglimi.gdust.v2.system.BackgroundAccessSettings
import com.menglimi.gdust.v2.system.BackgroundAccessStatus
import com.menglimi.gdust.v2.system.BackgroundSetting
import com.menglimi.gdust.v2.system.BackgroundSettingsPage
import com.menglimi.gdust.v2.system.NotificationAccess
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.NexioPageScaffold

private const val GUIDE_LAST_STEP = 4
private const val GUIDE_FADE_MILLIS = 180

/**
 * 首次引导与设置页共用。只有末页的「完成 / 稍后再设置」回调；宿主决定是否保存完成标记。
 * 页面不改变功能开关、不启动调度，也不将访问系统设置视为已授权。
 */
@Composable
fun BackgroundAccessScreen(onFinish: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var status by remember(context) { mutableStateOf(BackgroundAccessSettings.readStatus(context)) }
    var notificationRequested by rememberSaveable { mutableStateOf(false) }
    var requesting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        status = BackgroundAccessSettings.readStatus(context)
    }

    fun moveTo(next: Int) {
        message = null
        step = next.coerceIn(0, GUIDE_LAST_STEP)
    }

    fun previous() {
        // 首步返回到检查结果，让用户明确选择完成或稍后，不暗中写入完成标记。
        moveTo(if (step > 0) step - 1 else GUIDE_LAST_STEP)
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        requesting = false
        refresh()
        message = if (status.notifications == NotificationAccess.ALLOWED) {
            "通知已允许。具体提醒还需在对应功能中开启，通知类别也可在系统设置中单独管理。"
        } else {
            "通知尚未允许。可打开通知设置手动开启，也可以跳过，之后再设置。"
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun openSettings(setting: BackgroundSetting) {
        message = when (BackgroundAccessSettings.open(context, setting)) {
            null -> "未能打开系统设置，请在系统设置中找到本应用，手动检查通知、电池和后台运行选项。"
            BackgroundSettingsPage.APP_DETAILS -> "已打开应用详情。请查找通知、电池、自启动或后台运行选项；返回后会重新读取可检测状态。"
            BackgroundSettingsPage.SYSTEM_SETTINGS -> "专用入口不可用，已打开系统设置。请找到本应用并手动检查相关选项。"
            BackgroundSettingsPage.VENDOR_BACKGROUND -> "已打开厂商后台设置。请找到本应用并检查相关开关；应用无法自动判断厂商自启动是否已允许。"
            else -> "返回后会重新读取系统状态；打开设置本身不会改变授权结果。"
        }
    }

    fun requestNotifications() {
        refresh()
        if (BackgroundAccessPolicy.shouldRequestNotification(status.notifications, notificationRequested)) {
            notificationRequested = true
            requesting = true
            try {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } catch (_: IllegalStateException) {
                requesting = false
                message = "暂时无法请求通知权限，请打开通知设置手动检查，或跳过此项。"
            }
        } else {
            openSettings(BackgroundSetting.NOTIFICATIONS)
        }
    }

    BackHandler { previous() }
    NexioPageScaffold(title = "后台运行引导", onBack = { previous() }) { padding, _, _ ->
        Crossfade(
            targetState = step,
            animationSpec = tween(GUIDE_FADE_MILLIS),
            label = "backgroundGuideStep",
        ) { currentStep ->
            // 每步独立滚动；按钮也在滚动内容中，大字体和窄屏不会挤掉操作区。
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppUiTokens.PagePadding)
                    .padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(AppUiTokens.CardGap),
            ) {
                Text(
                    text = "第 ${currentStep + 1} / ${GUIDE_LAST_STEP + 1} 步 · 每项都可跳过",
                    color = LocalDs.current.sub,
                    fontSize = AppUiTokens.CaptionSize,
                    modifier = Modifier.padding(horizontal = AppUiTokens.TextInset),
                )
                when (currentStep) {
                    0 -> GuideIntro()
                    1 -> GuideNotifications(status)
                    2 -> GuideBattery(status)
                    3 -> GuideAutostart(status)
                    else -> GuideSummary(status)
                }
                message?.let {
                    Text(
                        text = it,
                        color = LocalDs.current.sub,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        modifier = Modifier
                            .padding(horizontal = AppUiTokens.TextInset)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    when (currentStep) {
                        0 -> {
                            NexioActionButton("开始设置", modifier = Modifier.fillMaxWidth(), onClick = { moveTo(1) })
                            SettingActionText("稍后设置", modifier = Modifier.fillMaxWidth(), onClick = { moveTo(GUIDE_LAST_STEP) })
                        }
                        1 -> {
                            val allowed = status.notifications == NotificationAccess.ALLOWED
                            NexioActionButton(
                                text = when {
                                    allowed -> "下一步"
                                    requesting -> "等待系统授权…"
                                    BackgroundAccessPolicy.shouldRequestNotification(status.notifications, notificationRequested) -> "允许通知"
                                    else -> "打开通知设置"
                                },
                                enabled = !requesting,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { if (allowed) moveTo(2) else requestNotifications() },
                            )
                            SettingActionText(
                                text = if (allowed) "查看通知设置" else "跳过此项",
                                enabled = !requesting,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { if (allowed) openSettings(BackgroundSetting.NOTIFICATIONS) else moveTo(2) },
                            )
                        }
                        2 -> {
                            val ignored = status.ignoresBatteryOptimizations == true
                            NexioActionButton(
                                text = if (ignored) "下一步" else "打开电池优化设置",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { if (ignored) moveTo(3) else openSettings(BackgroundSetting.BATTERY_OPTIMIZATION) },
                            )
                            SettingActionText(
                                text = if (ignored) "查看电池优化设置" else "跳过此项",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { if (ignored) openSettings(BackgroundSetting.BATTERY_OPTIMIZATION) else moveTo(3) },
                            )
                        }
                        3 -> {
                            NexioActionButton(
                                "打开自启动 / 后台设置",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { openSettings(BackgroundSetting.AUTOSTART) },
                            )
                            SettingActionText("继续查看结果", modifier = Modifier.fillMaxWidth(), onClick = { moveTo(GUIDE_LAST_STEP) })
                            SettingActionText("跳过此项", modifier = Modifier.fillMaxWidth(), onClick = { moveTo(GUIDE_LAST_STEP) })
                        }
                        else -> {
                            NexioActionButton("完成", modifier = Modifier.fillMaxWidth(), onClick = onFinish)
                            SettingActionText("稍后再设置", modifier = Modifier.fillMaxWidth(), onClick = onFinish)
                            SettingActionText(
                                "重新检查系统状态",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { refresh(); message = "已重新读取可检测状态；厂商自启动仍需手动确认。" },
                            )
                        }
                    }
                    if (currentStep > 0) {
                        SettingActionText("上一步", modifier = Modifier.fillMaxWidth(), onClick = { moveTo(currentStep - 1) })
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideIntro() {
    GuideCard("让后台更新更顺畅") {
        GuideBody("开启自动同步后，应用会约每 4 小时尝试维护教务会话并更新课表。已有自动电量查询时，会尽量将两项任务合并唤醒，减少重复的后台工作。")
        GuideBody("这些设置有助于后台维护、课程与待办提醒，以及电量提醒。它们不会自动开启对应功能，也不会保证任务准点执行或会话永不失效。")
        GuideBody("省电模式、网络、学校服务和厂商限制都可能让任务延迟。系统强制停止后，需要重新打开应用恢复后台安排。")
    }
    GuideCard("由你决定") {
        GuideBody("接下来分别检查通知、电池优化和厂商后台设置。每项都可跳过，不影响继续使用；以后也能从设置再次打开本引导。")
    }
}

@Composable
private fun GuideNotifications(status: BackgroundAccessStatus) {
    GuideCard("接收需要你留意的消息") {
        GuideBody("通知用于课程、待办、电量等已开启的提醒，以及教务认证明确失效时的重新登录提示。只有点击下方按钮才会向系统请求通知权限。")
        GuideStatus("通知", notificationDescription(status.notifications))
        GuideBody("允许通知不代表所有通知类别都已开启，具体提醒仍需在对应功能中开启。拒绝后仍可继续使用应用，之后可在系统设置中调整。")
    }
}

@Composable
private fun GuideBattery(status: BackgroundAccessStatus) {
    GuideCard("检查电池优化") {
        GuideBody("电池优化可能延后后台维护与提醒。若你需要更连续的后台更新，可在系统电池优化列表中找到本应用，选择「不优化」；部分系统需先切换到「所有应用」。")
        GuideStatus("电池优化", batteryDescription(status.ignoresBatteryOptimizations))
        GuideBody("这里只打开系统设置列表，由你自行决定是否调整。即使已不受电池优化限制，系统仍可能因省电模式或厂商策略延迟任务。")
    }
}

@Composable
private fun GuideAutostart(status: BackgroundAccessStatus) {
    GuideCard("检查自启动与后台运行") {
        GuideBody("部分手机还需要允许自启动、后台活动，或将电池策略设为「无限制」。不同品牌的名称和位置不同；专用页面不可用时会尝试打开应用详情。")
        GuideStatus("厂商自启动", "无法自动检测，需手动确认")
        GuideStatus("系统后台限制", backgroundDescription(status.backgroundRestricted))
        GuideBody("打开设置不代表已经允许。请找到本应用并核对相关开关；上面的系统后台限制状态也不能代替厂商自启动状态。无需关闭整台手机的省电保护。")
    }
}

@Composable
private fun GuideSummary(status: BackgroundAccessStatus) {
    GuideCard("检查结果") {
        GuideStatus("通知", notificationDescription(status.notifications))
        GuideStatus("电池优化", batteryDescription(status.ignoresBatteryOptimizations))
        GuideStatus("系统后台限制", backgroundDescription(status.backgroundRestricted))
        GuideStatus("厂商自启动", "无法自动检测，需手动确认")
    }
    GuideCard("准备好后继续") {
        GuideBody("完成引导不会自动授予权限，也不会开启后台功能。尚未设置的项目可稍后从设置再次检查；实际执行时间和会话有效性仍取决于系统、网络与学校服务。")
    }
}

@Composable
private fun GuideCard(title: String, content: @Composable () -> Unit) {
    AppCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = title,
                fontSize = AppUiTokens.CardTitleSize,
                fontWeight = FontWeight.SemiBold,
                color = LocalDs.current.text,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

@Composable
private fun GuideBody(text: String) {
    Text(text, fontSize = 14.sp, lineHeight = 22.sp, color = LocalDs.current.sub)
}

@Composable
private fun GuideStatus(label: String, description: String) {
    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(label, fontSize = AppUiTokens.CaptionSize, color = LocalDs.current.sub)
        Text(description, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium, color = LocalDs.current.text)
    }
}

private fun notificationDescription(access: NotificationAccess): String = when (access) {
    NotificationAccess.ALLOWED -> "已允许应用通知（通知类别需在系统设置中单独检查）"
    NotificationAccess.PERMISSION_REQUIRED -> "尚未允许通知权限"
    NotificationAccess.APP_BLOCKED -> "应用通知已被系统关闭"
    NotificationAccess.UNKNOWN -> "暂时无法读取，请在通知设置中确认"
}

private fun batteryDescription(ignored: Boolean?): String = when (ignored) {
    true -> "已忽略电池优化"
    false -> "仍受电池优化限制"
    null -> "暂时无法读取，请在电池设置中确认"
}

private fun backgroundDescription(restricted: Boolean?): String = when (restricted) {
    true -> "系统报告后台运行受限"
    false -> "系统未报告后台限制（不代表已允许厂商自启动）"
    null -> "暂时无法读取，请在应用详情中确认"
}
