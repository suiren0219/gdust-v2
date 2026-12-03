package com.menglimi.gdust.v2.system

import java.util.Locale

internal enum class NotificationAccess {
    ALLOWED, PERMISSION_REQUIRED, APP_BLOCKED, UNKNOWN,
}

internal enum class BackgroundSetting {
    NOTIFICATIONS, BATTERY_OPTIMIZATION, AUTOSTART,
}

internal enum class BackgroundSettingsPage {
    NOTIFICATIONS, BATTERY_OPTIMIZATION, VENDOR_BACKGROUND, APP_DETAILS, SYSTEM_SETTINGS,
}

internal data class BackgroundSettingsTarget(
    val page: BackgroundSettingsPage,
    val packageName: String = "",
    val activityName: String = "",
)

/** 只决定显示状态与设置入口，不把打开设置当作授权。 */
internal object BackgroundAccessPolicy {
    fun notificationAccess(permissionGranted: Boolean?, appEnabled: Boolean?): NotificationAccess = when {
        permissionGranted == false -> NotificationAccess.PERMISSION_REQUIRED
        permissionGranted == true && appEnabled == false -> NotificationAccess.APP_BLOCKED
        permissionGranted == true && appEnabled == true -> NotificationAccess.ALLOWED
        else -> NotificationAccess.UNKNOWN
    }

    fun shouldRequestNotification(access: NotificationAccess, requestedThisVisit: Boolean): Boolean =
        access == NotificationAccess.PERMISSION_REQUIRED && !requestedThisVisit

    /** 厂商入口会随系统版本变化；所有路径都保留应用详情、系统设置两级回退。 */
    fun settingsTargets(setting: BackgroundSetting, manufacturer: String): List<BackgroundSettingsTarget> {
        val preferred = when (setting) {
            BackgroundSetting.NOTIFICATIONS -> listOf(BackgroundSettingsTarget(BackgroundSettingsPage.NOTIFICATIONS))
            BackgroundSetting.BATTERY_OPTIMIZATION -> listOf(BackgroundSettingsTarget(BackgroundSettingsPage.BATTERY_OPTIMIZATION))
            BackgroundSetting.AUTOSTART -> vendorTargets(manufacturer.trim().lowercase(Locale.ROOT))
        }
        return preferred + listOf(
            BackgroundSettingsTarget(BackgroundSettingsPage.APP_DETAILS),
            BackgroundSettingsTarget(BackgroundSettingsPage.SYSTEM_SETTINGS),
        )
    }

    private fun vendorTargets(manufacturer: String): List<BackgroundSettingsTarget> {
        val components = when (manufacturer) {
            "xiaomi", "redmi", "poco" -> listOf(
                "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
            )
            "huawei" -> listOf(
                "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            )
            "honor" -> listOf(
                "com.hihonor.systemmanager" to "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            )
            "oppo", "realme", "oneplus" -> listOf(
                "com.oplus.safecenter" to "com.oplus.safecenter.startupapp.StartupAppListActivity",
                "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            )
            "vivo", "iqoo" -> listOf(
                "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
            )
            "samsung" -> listOf(
                "com.samsung.android.lool" to "com.samsung.android.sm.ui.battery.BatteryActivity",
            )
            else -> emptyList()
        }
        return components.map { (packageName, activityName) ->
            BackgroundSettingsTarget(BackgroundSettingsPage.VENDOR_BACKGROUND, packageName, activityName)
        }
    }
}
