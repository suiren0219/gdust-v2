package com.menglimi.gdust.v2.ui.screens

internal data class SettingsCategory(val title: String, val summary: String, val entries: Set<String>)

/** 目录与搜索复用同一份分类，防止二级页迁移遗漏原入口。 */
internal object SettingsNavigation {
    const val ACTIVITY_LOG_ENTRY = "activityLog"

    val appearanceSections = listOf(
        "主题与外观" to setOf("theme", "monet", "material", "wallpaper"),
        "桌面与入口" to setOf("startTab", "desktop", "widgets"),
        "备份与日志" to setOf("export", "exportSchedule", "import", "importFile", ACTIVITY_LOG_ENTRY),
    )

    val categories = listOf(
        SettingsCategory("账号与服务", "个人信息、门户与教务服务", setOf("profile", "grades", "schoolNotices", "fiveEducation")),
        SettingsCategory("学习通", "课程、作业与通知待办", setOf("chx", "chxNotifications")),
        SettingsCategory("课表与同步", "学期、可选会话维护与课表切换", setOf("term", "weekend", "autoSync", "maintenanceStatus", "maintenanceReminder", "maintenance", "sync", "webImport", "cachedCourses", "calendar", "schedules", "shareSchedule", "calendarSync")),
        SettingsCategory("提醒", "课程、待办与后台设置", setOf("permissions", "backgroundGuide", "reminder", "todoReminder")),
        SettingsCategory("宿舍电量", "采样节奏与低电量预警", setOf("warn", "interval")),
        SettingsCategory("外观与数据", "启动页、外观、备份与活动日志", appearanceSections.flatMap { it.second }.toSet()),
        SettingsCategory("AI 与 MCP", "模型配置、公告总结与课表工具", setOf("llm", "summary", "mcp")),
        SettingsCategory("关于", "版本、更新与数据来源", setOf("about")),
    )
    fun categoryFor(id: String): SettingsCategory = categories.single { id in it.entries }

    fun opensCategoryDirectly(title: String): Boolean = title == "关于"

    fun showServiceStatus(category: String?, query: String): Boolean {
        val search = query.trim()
        return category == "账号与服务" || (search.isNotEmpty() &&
            "服务连接 登录状态 门户 教务 学习通 验证".contains(search, ignoreCase = true))
    }

    fun back(category: String?, query: String): SettingsBack = when {
        query.isNotEmpty() -> SettingsBack.CLEAR_SEARCH
        category != null -> SettingsBack.DIRECTORY
        else -> SettingsBack.EXIT
    }
}

internal enum class SettingsBack { CLEAR_SEARCH, DIRECTORY, EXIT }
