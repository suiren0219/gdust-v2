package com.menglimi.gdust.v2.ui.screens

import org.junit.Assert.*
import org.junit.Test

class SettingsNavigationTest {
    @Test fun productionDirectoryCoversEachExistingEntryExactlyOnce() {
        val expected = setOf("profile", "grades", "schoolNotices", "fiveEducation", "chx", "term", "weekend",
            "autoSync", "maintenanceStatus", "maintenanceReminder", "maintenance", "sync", "webImport", "cachedCourses", "calendar", "schedules", "shareSchedule", "reminder",
            "permissions", "todoReminder", "backgroundGuide", "chxNotifications", "warn", "interval", "desktop", "startTab", "widgets", "export", "import",
            "llm", "summary", "mcp", "about", "activityLog", "exportSchedule", "importFile", "calendarSync",
            "theme", "monet", "material", "wallpaper")
        val entries = SettingsNavigation.categories.flatMap { it.entries }
        assertEquals(expected, entries.toSet())
        assertEquals(entries.size, entries.distinct().size)
        assertEquals(8, SettingsNavigation.categories.size)
        assertEquals("外观与数据", SettingsNavigation.categoryFor("exportSchedule").title)
        assertEquals("备份与日志", SettingsNavigation.appearanceSections.single { "exportSchedule" in it.second }.first)
        assertEquals("AI 与 MCP", SettingsNavigation.categoryFor("mcp").title)
        assertEquals("课表与同步", SettingsNavigation.categoryFor("schedules").title)
        assertEquals("学习通", SettingsNavigation.categoryFor("chx").title)
        assertEquals("学习通", SettingsNavigation.categoryFor("chxNotifications").title)
        assertEquals("提醒", SettingsNavigation.categoryFor("backgroundGuide").title)
        assertEquals("提醒", SettingsNavigation.categoryFor("permissions").title)
        assertTrue(SettingsNavigation.opensCategoryDirectly("关于"))
        assertFalse(SettingsNavigation.opensCategoryDirectly("提醒"))
    }

    @Test fun appearanceEntriesBelongToTheSameDirectoryAndSearchSource() {
        listOf("theme", "monet", "material", "wallpaper").forEach {
            assertEquals("外观与数据", SettingsNavigation.categoryFor(it).title)
        }
    }

    @Test fun permissionsAndBackgroundGuideAreSeparateEntriesInReminderCategory() {
        assertEquals("提醒", SettingsNavigation.categoryFor("permissions").title)
        assertEquals("提醒", SettingsNavigation.categoryFor("backgroundGuide").title)
        assertFalse(SettingsNavigation.opensCategoryDirectly("提醒"))
        assertTrue(SettingsNavigation.opensCategoryDirectly("关于"))
    }

    @Test fun serviceStatusIsHiddenFromDirectoryAndUnrelatedCategoriesWithoutSearch() {
        assertFalse(SettingsNavigation.showServiceStatus(null, ""))
        SettingsNavigation.categories.filter { it.title != "账号与服务" }.forEach {
            assertFalse(it.title, SettingsNavigation.showServiceStatus(it.title, ""))
            assertFalse(it.title, SettingsNavigation.showServiceStatus(it.title, "  "))
        }
    }

    @Test fun accountCategoryAndRelatedSearchExposeServiceStatus() {
        assertTrue(SettingsNavigation.showServiceStatus("账号与服务", ""))
        assertTrue(SettingsNavigation.showServiceStatus("账号与服务", "其他"))
        listOf("服务连接", "登录状态", "门户", "教务", "学习通", "验证").forEach {
            assertTrue(it, SettingsNavigation.showServiceStatus(null, " $it "))
            assertTrue(it, SettingsNavigation.showServiceStatus("外观与数据", it))
        }
        assertFalse(SettingsNavigation.showServiceStatus(null, "壁纸"))
        assertFalse(SettingsNavigation.showServiceStatus("提醒", "MCP"))
    }

    @Test fun narrowWidthsAndLargeFontsUseStackedLayout() {
        listOf(256f, 288f, 327f).forEach { width ->
            assertTrue("width=$width", settingsUseStackedLayout(width, 1f))
        }
        listOf(1.3f, 1.4f, 1.5f).forEach { scale ->
            listOf(288f, 328f, 568f).forEach { width ->
                assertTrue("width=$width, scale=$scale", settingsUseStackedLayout(width, scale))
            }
        }
        assertFalse(settingsUseStackedLayout(328f, 1f))
        assertFalse(settingsUseStackedLayout(568f, 1.2f))
    }

    @Test fun everyCategoryKeepsSearchDirectoryAndExitBackOrder() {
        SettingsNavigation.categories.forEach { category ->
            assertEquals(SettingsBack.CLEAR_SEARCH, SettingsNavigation.back(category.title, "权限"))
            assertEquals(SettingsBack.DIRECTORY, SettingsNavigation.back(category.title, ""))
            assertEquals(SettingsBack.CLEAR_SEARCH, SettingsNavigation.back(category.title, "  "))
        }
        assertEquals(SettingsBack.CLEAR_SEARCH, SettingsNavigation.back(null, "登录"))
        assertEquals(SettingsBack.CLEAR_SEARCH, SettingsNavigation.back(null, "  "))
        assertEquals(SettingsBack.EXIT, SettingsNavigation.back(null, ""))
    }

    @Test fun backClearsSearchBeforeReturningToDirectoryThenExits() {
        assertEquals(SettingsBack.CLEAR_SEARCH, SettingsNavigation.back("AI 与 MCP", "MCP"))
        assertEquals(SettingsBack.CLEAR_SEARCH, SettingsNavigation.back(null, "MCP"))
        assertEquals(SettingsBack.DIRECTORY, SettingsNavigation.back("AI 与 MCP", ""))
        assertEquals(SettingsBack.EXIT, SettingsNavigation.back(null, ""))
    }
}
