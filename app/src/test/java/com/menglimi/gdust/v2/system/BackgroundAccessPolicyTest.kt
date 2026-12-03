package com.menglimi.gdust.v2.system

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundAccessPolicyTest {
    @Test fun notificationPermissionAndAppSwitchAreBothRequired() {
        assertEquals(NotificationAccess.ALLOWED, BackgroundAccessPolicy.notificationAccess(true, true))
        assertEquals(NotificationAccess.APP_BLOCKED, BackgroundAccessPolicy.notificationAccess(true, false))
        assertEquals(NotificationAccess.PERMISSION_REQUIRED, BackgroundAccessPolicy.notificationAccess(false, true))
        assertEquals(NotificationAccess.PERMISSION_REQUIRED, BackgroundAccessPolicy.notificationAccess(false, false))
    }

    @Test fun unavailableStateIsNeverReportedAsAllowed() {
        assertEquals(NotificationAccess.UNKNOWN, BackgroundAccessPolicy.notificationAccess(null, true))
        assertEquals(NotificationAccess.UNKNOWN, BackgroundAccessPolicy.notificationAccess(true, null))
        assertEquals(NotificationAccess.UNKNOWN, BackgroundAccessPolicy.notificationAccess(null, null))
        assertEquals(NotificationAccess.PERMISSION_REQUIRED, BackgroundAccessPolicy.notificationAccess(false, null))
    }

    @Test fun denialFallsBackToSettingsInsteadOfRepeatingRuntimePrompt() {
        assertTrue(BackgroundAccessPolicy.shouldRequestNotification(NotificationAccess.PERMISSION_REQUIRED, false))
        assertFalse(BackgroundAccessPolicy.shouldRequestNotification(NotificationAccess.PERMISSION_REQUIRED, true))
        for (access in listOf(NotificationAccess.ALLOWED, NotificationAccess.APP_BLOCKED, NotificationAccess.UNKNOWN)) {
            assertFalse(BackgroundAccessPolicy.shouldRequestNotification(access, false))
            assertFalse(BackgroundAccessPolicy.shouldRequestNotification(access, true))
        }
    }

    @Test fun notificationAndBatterySettingsRetainBothFallbacks() {
        assertEquals(
            listOf(BackgroundSettingsPage.NOTIFICATIONS, BackgroundSettingsPage.APP_DETAILS, BackgroundSettingsPage.SYSTEM_SETTINGS),
            pages(BackgroundSetting.NOTIFICATIONS, "Xiaomi"),
        )
        assertEquals(
            listOf(BackgroundSettingsPage.BATTERY_OPTIMIZATION, BackgroundSettingsPage.APP_DETAILS, BackgroundSettingsPage.SYSTEM_SETTINGS),
            pages(BackgroundSetting.BATTERY_OPTIMIZATION, "unknown"),
        )
    }

    @Test fun unknownVendorUsesAppDetailsWithoutGuessingAnAutostartPermission() {
        assertEquals(
            listOf(BackgroundSettingsPage.APP_DETAILS, BackgroundSettingsPage.SYSTEM_SETTINGS),
            pages(BackgroundSetting.AUTOSTART, "unknown"),
        )
        assertEquals(pages(BackgroundSetting.AUTOSTART, "unknown"), pages(BackgroundSetting.AUTOSTART, ""))
    }

    @Test fun knownVendorEntriesPrecedeFallbackAndHaveExplicitComponents() {
        for (manufacturer in listOf("xiaomi", "redmi", "poco", "huawei", "honor", "oppo", "realme", "oneplus", "vivo", "iqoo", "samsung")) {
            val targets = BackgroundAccessPolicy.settingsTargets(BackgroundSetting.AUTOSTART, manufacturer)
            assertEquals(BackgroundSettingsPage.VENDOR_BACKGROUND, targets.first().page)
            assertEquals(BackgroundSettingsPage.APP_DETAILS, targets[targets.lastIndex - 1].page)
            assertEquals(BackgroundSettingsPage.SYSTEM_SETTINGS, targets.last().page)
            assertTrue(targets.dropLast(2).all { it.packageName.isNotBlank() && it.activityName.isNotBlank() })
        }
    }

    @Test fun manufacturerMatchingIgnoresCaseWhitespaceAndDeviceLocale() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals(
                BackgroundAccessPolicy.settingsTargets(BackgroundSetting.AUTOSTART, "xiaomi"),
                BackgroundAccessPolicy.settingsTargets(BackgroundSetting.AUTOSTART, " XIAOMI "),
            )
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test fun honorAndOplusKeepLegacyVendorEntryBeforeGenericFallback() {
        assertEquals(
            listOf("com.hihonor.systemmanager", "com.huawei.systemmanager", "", ""),
            BackgroundAccessPolicy.settingsTargets(BackgroundSetting.AUTOSTART, "honor").map { it.packageName },
        )
        assertEquals(
            listOf("com.oplus.safecenter", "com.coloros.safecenter", "", ""),
            BackgroundAccessPolicy.settingsTargets(BackgroundSetting.AUTOSTART, "oneplus").map { it.packageName },
        )
    }

    private fun pages(setting: BackgroundSetting, manufacturer: String): List<BackgroundSettingsPage> =
        BackgroundAccessPolicy.settingsTargets(setting, manufacturer).map { it.page }
}
