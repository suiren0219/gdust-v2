package com.menglimi.gdust.v2.ui.screens

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.haooz.nexioui.text.NexioText as Text
import com.menglimi.gdust.v2.service.ChxNotificationListener
import com.menglimi.gdust.v2.system.BackgroundAccessPolicy
import com.menglimi.gdust.v2.system.BackgroundAccessSettings
import com.menglimi.gdust.v2.system.BackgroundAccessStatus
import com.menglimi.gdust.v2.system.BackgroundSetting
import com.menglimi.gdust.v2.system.NotificationAccess
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.work.ClassDndAlarms
import com.menglimi.gdust.v2.work.LessonReminderAlarms

private enum class PermissionTarget { NOTIFICATIONS, CHX_LISTENER, EXACT_ALARM, DND, BATTERY, BACKGROUND }

private data class PermissionSnapshot(
    val background: BackgroundAccessStatus,
    val chxListener: Boolean?,
    val exactAlarm: Boolean?,
    val dnd: Boolean?,
)

/** 权限状态与系统入口清单；不复用首次使用的逐步后台教程。 */
@Composable
fun PermissionSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val ds = LocalDs.current
    var snapshot by remember(context) { mutableStateOf(readPermissionSnapshot(context)) }
    var returnedFromSettings by remember { mutableStateOf(false) }
    var notificationRequested by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var failedTarget by remember { mutableStateOf<PermissionTarget?>(null) }

    fun refresh() {
        snapshot = readPermissionSnapshot(context)
    }

    DisposableEffect(owner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refresh()
                if (returnedFromSettings) {
                    returnedFromSettings = false
                    error = "已重新检查可读取的权限状态；厂商自启动需要手动确认。"
                }
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refresh()
        error = if (snapshot.background.notifications == NotificationAccess.ALLOWED) {
            "通知权限已更新；各类提醒仍需在对应功能中开启。"
        } else {
            "通知权限尚未允许。再次点击通知权限可打开系统设置。"
        }
    }

    fun launch(target: PermissionTarget): Boolean = when (target) {
        PermissionTarget.NOTIFICATIONS -> BackgroundAccessSettings.open(context, BackgroundSetting.NOTIFICATIONS) != null
        PermissionTarget.BATTERY -> BackgroundAccessSettings.open(context, BackgroundSetting.BATTERY_OPTIMIZATION) != null
        PermissionTarget.BACKGROUND -> BackgroundAccessSettings.open(context, BackgroundSetting.AUTOSTART) != null
        PermissionTarget.CHX_LISTENER -> launchSystemSettings(context, listOf(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
            appDetailsIntent(context),
            Intent(Settings.ACTION_SETTINGS),
        ))
        PermissionTarget.EXACT_ALARM -> launchSystemSettings(context, buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(android.net.Uri.parse("package:${context.packageName}")))
                add(appDetailsIntent(context))
                add(Intent(Settings.ACTION_SETTINGS))
            }
        })
        PermissionTarget.DND -> launchSystemSettings(context, listOf(
            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
            appDetailsIntent(context),
            Intent(Settings.ACTION_SETTINGS),
        ))
    }

    fun open(target: PermissionTarget) {
        error = null
        failedTarget = null
        returnedFromSettings = false
        if (target == PermissionTarget.EXACT_ALARM && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            error = "当前 Android 版本无需单独授权精确闹钟。"
            return
        }
        val opened = runCatching { launch(target) }.getOrDefault(false)
        if (opened) {
            returnedFromSettings = true
            error = "已尝试打开系统设置；返回本页会自动重新检查状态。"
        } else {
            failedTarget = target
            error = "未能打开对应系统页面，本页仍可正常退出。可重试或从系统设置手动查找。"
        }
    }

    SettingSubPage("权限设置", "状态由系统读取；打开设置不代表权限已授予", onBack) {
        SectionHeader("应用通知")
        SettingsGroup {
            SettingsPreference(
                title = "通知权限",
                subtitle = "用于课程、待办、电量等已开启的提醒",
                detail = notificationStatus(snapshot.background.notifications),
                onClick = {
                    if (Build.VERSION.SDK_INT >= 33 && BackgroundAccessPolicy.shouldRequestNotification(
                            snapshot.background.notifications, notificationRequested,
                        )) {
                        notificationRequested = true
                        error = null
                        failedTarget = null
                        runCatching {
                            notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }.onFailure {
                            error = "系统通知授权窗口未能打开；可以使用下方系统设置入口。"
                            failedTarget = PermissionTarget.NOTIFICATIONS
                        }
                    } else open(PermissionTarget.NOTIFICATIONS)
                },
            )
            SettingDivider()
            SettingsPreference(
                title = "学习通通知待办",
                subtitle = "仅处理新收到的学习通通知，不读取账号密码",
                detail = snapshot.chxListener?.let { if (it) "已授权" else "未授权" } ?: "暂不可读取",
                onClick = { open(PermissionTarget.CHX_LISTENER) },
            )
        }

        SectionHeader("提醒权限")
        SettingsGroup {
            SettingsPreference(
                title = "精确闹钟",
                subtitle = "未授权时仍可能使用非精确提醒，送达时间可能延后",
                detail = when {
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> "系统可用"
                    snapshot.exactAlarm == true -> "已允许"
                    snapshot.exactAlarm == false -> "未允许"
                    else -> "暂不可读取"
                },
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) open(PermissionTarget.EXACT_ALARM)
                    else error = "当前 Android 版本无需单独授权精确闹钟。"
                },
            )
            SettingDivider()
            SettingsPreference(
                title = "勿扰访问",
                subtitle = "仅用于用户主动开启的上课勿扰规则",
                detail = snapshot.dnd?.let { if (it) "已授权" else "未授权" } ?: "暂不可读取",
                onClick = { open(PermissionTarget.DND) },
            )
        }

        SectionHeader("后台运行")
        SettingsGroup {
            SettingsPreference(
                title = "电池优化",
                subtitle = "不优化有助于后台任务及时运行，但不保证准点",
                detail = snapshot.background.ignoresBatteryOptimizations?.let { if (it) "已忽略" else "仍受限制" } ?: "暂不可读取",
                onClick = { open(PermissionTarget.BATTERY) },
            )
            SettingDivider()
            SettingsPreference(
                title = "系统后台限制",
                subtitle = "以 Android 当前提供的状态为准",
                detail = when (snapshot.background.backgroundRestricted) {
                    true -> "系统报告受限"
                    false -> "系统未报告限制"
                    null -> "暂不可读取"
                },
                onClick = { open(PermissionTarget.BACKGROUND) },
            )
            SettingDivider()
            SettingsPreference(
                title = "厂商自启动 / 后台策略",
                subtitle = "机型差异较大，系统没有通用的自动授权检测接口",
                detail = "需手动确认",
                onClick = { open(PermissionTarget.BACKGROUND) },
            )
        }
        FootnoteText("本页不会自动开启提醒、修改省电策略或把打开系统设置当作授权。若系统页面异常停留，先使用系统返回；回到本页后状态会自动刷新。")

        error?.let { message ->
            SettingsCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(AppUiTokens.CardPadding)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(message, color = if (failedTarget == null) ds.sub else ds.danger, fontSize = 13.sp, lineHeight = 19.sp)
                    failedTarget?.let { target ->
                        NexioActionButton("重试打开系统设置", modifier = Modifier.fillMaxWidth()) { open(target) }
                    }
                }
            }
        }
        SettingsGroup {
            SettingEditor {
                NexioActionButton("返回设置", modifier = Modifier.fillMaxWidth(), onClick = onBack)
            }
        }
    }
}

private fun readPermissionSnapshot(context: Context) = PermissionSnapshot(
    background = BackgroundAccessSettings.readStatus(context),
    chxListener = runCatching {
        val component = ComponentName(context, ChxNotificationListener::class.java)
        Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            .orEmpty().split(':').any { ComponentName.unflattenFromString(it) == component }
    }.getOrNull(),
    exactAlarm = runCatching { LessonReminderAlarms.canScheduleExact(context) }.getOrNull(),
    dnd = runCatching { ClassDndAlarms.hasPolicyAccess(context) }.getOrNull(),
)

private fun notificationStatus(access: NotificationAccess): String = when (access) {
    NotificationAccess.ALLOWED -> "已允许"
    NotificationAccess.PERMISSION_REQUIRED -> "未授权"
    NotificationAccess.APP_BLOCKED -> "应用通知已关闭"
    NotificationAccess.UNKNOWN -> "暂不可读取"
}

private fun appDetailsIntent(context: Context) = Intent(
    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
    android.net.Uri.parse("package:${context.packageName}"),
)

private fun launchSystemSettings(context: Context, intents: List<Intent>): Boolean {
    for (intent in intents) {
        val opened = runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (opened) return true
    }
    return false
}
