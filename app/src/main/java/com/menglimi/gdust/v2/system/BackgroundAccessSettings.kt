package com.menglimi.gdust.v2.system

import android.Manifest
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

internal data class BackgroundAccessStatus(
    val notifications: NotificationAccess,
    val ignoresBatteryOptimizations: Boolean?,
    val backgroundRestricted: Boolean?,
)

/** Android 13+ 可检测的真实状态；厂商自启动没有统一查询接口，不在此推断。 */
internal object BackgroundAccessSettings {
    fun readStatus(context: Context): BackgroundAccessStatus = BackgroundAccessStatus(
        notifications = BackgroundAccessPolicy.notificationAccess(
            permissionGranted = runCatching {
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            }.getOrNull(),
            appEnabled = runCatching {
                context.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled()
            }.getOrNull(),
        ),
        ignoresBatteryOptimizations = runCatching {
            context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName)
        }.getOrNull(),
        backgroundRestricted = runCatching {
            context.getSystemService(ActivityManager::class.java)?.isBackgroundRestricted
        }.getOrNull(),
    )

    /** 返回成功打开的入口，不代表用户已修改任何开关。 */
    fun open(context: Context, setting: BackgroundSetting): BackgroundSettingsPage? {
        for (target in BackgroundAccessPolicy.settingsTargets(setting, Build.MANUFACTURER)) {
            val intent = when (target.page) {
                BackgroundSettingsPage.NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                // 只打开优化名单；不使用 ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS 或新增豁免权限。
                BackgroundSettingsPage.BATTERY_OPTIMIZATION -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                BackgroundSettingsPage.VENDOR_BACKGROUND -> Intent().setComponent(
                    ComponentName(target.packageName, target.activityName),
                )
                BackgroundSettingsPage.APP_DETAILS -> Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}"),
                )
                BackgroundSettingsPage.SYSTEM_SETTINGS -> Intent(Settings.ACTION_SETTINGS)
            }
            if (tryOpen(context, intent)) return target.page
        }
        return null
    }

    private fun tryOpen(context: Context, intent: Intent): Boolean = try {
        // 不预先 resolveActivity，避免 Android 包可见性把可启动的厂商页误判为不存在。
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
