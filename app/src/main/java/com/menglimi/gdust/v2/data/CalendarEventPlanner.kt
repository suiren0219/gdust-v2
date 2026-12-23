package com.menglimi.gdust.v2.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

internal data class PlannedCalendarEvent(
    val title: String,
    val start: ZonedDateTime,
    val end: ZonedDateTime,
    val location: String,
    val description: String,
)

internal data class CalendarEventPlan(
    val events: List<PlannedCalendarEvent>,
    val courseCount: Int,
    val todoCount: Int,
    val skippedTodoCount: Int,
)

internal data class LocalCalendarIdentity(val accountName: String, val accountType: String, val name: String)
internal data class LocalCalendarRecord(val id: Long, val identity: LocalCalendarIdentity)

/** 三个持久字段共同证明归属；显示名称相同或仅带本包事件标记都不能取得日历所有权。 */
internal fun calendarIdentity(applicationId: String) = LocalCalendarIdentity(
    accountName = "$applicationId.local",
    accountType = "LOCAL",
    name = "$applicationId.schedule",
)

internal fun ownedCalendarIds(applicationId: String, calendars: List<LocalCalendarRecord>): List<Long> {
    val identity = calendarIdentity(applicationId)
    val ids = HashSet<Long>()
    calendars.forEach { calendar ->
        if (calendar.id > 0 && calendar.identity == identity) ids += calendar.id
    }
    return ids.sorted()
}

/** sectionTimes 由宿主传入 ScheduleTimes.slots，保持与课表、提醒共用一份作息。 */
internal fun planCalendarEvents(
    calendar: CalendarInfo?,
    blocks: List<CourseBlock>,
    todos: List<Todo>,
    sectionTimes: List<Pair<String, String>>,
    zone: ZoneId = ZoneId.systemDefault(),
): CalendarEventPlan {
    require(blocks.size <= 5000 && todos.size <= 5000) { "课程或待办超过 5000 条，请缩小范围后同步。" }
    val termStart = calendar?.startDate?.let(::calendarDate)
    val courses = blocks.distinct().map { block ->
        val date = if (block.date.isNotBlank()) {
            calendarDate(block.date)
        } else {
            require(block.week in 1..366 && block.day in 1..7) { "课程周次或星期无效，请检查课表后重试。" }
            termStart?.plusDays((block.week - 1L) * 7 + block.day - 1L)
        } ?: throw IllegalArgumentException("课程“${block.name.take(40)}”缺少有效日期或学期起点，尚未修改系统日历。")
        require(block.startSection >= 1 && block.endSection >= block.startSection) { "课程节次无效，请检查课表后重试。" }
        val startTime = sectionTimes.getOrNull(block.startSection - 1)?.first?.let(LocalTime::parse)
        val endTime = sectionTimes.getOrNull(block.endSection - 1)?.second?.let(LocalTime::parse)
        require(startTime != null && endTime != null && endTime > startTime) {
            "课程“${block.name.take(40)}”的节次没有已知作息，尚未修改系统日历。"
        }
        require(block.name.isNotBlank()) { "存在没有名称的课程，请检查后同步。" }
        PlannedCalendarEvent(
            title = block.name,
            start = date.atTime(startTime).atZone(zone),
            end = date.atTime(endTime).atZone(zone),
            location = block.room,
            description = listOfNotNull(
                "广科课程表 · 当前课表",
                block.teacher.takeIf(String::isNotBlank)?.let { "教师：$it" },
                "第 ${block.week} 周 · 第 ${block.startSection}–${block.endSection} 节",
            ).joinToString("\n"),
        )
    }
    val eligibleTodos = todos.filter { !it.done && it.dueAt > 0 }
    val todoEvents = eligibleTodos.map { todo ->
        val start = Instant.ofEpochMilli(todo.dueAt).atZone(zone)
        require(todo.text.isNotBlank()) { "存在没有内容的待办，请检查后同步。" }
        PlannedCalendarEvent(
            title = todo.text.lineSequence().first().take(200),
            start = start,
            end = start.plusHours(1),
            location = "",
            description = listOfNotNull(
                "广科课程表 · 待办",
                todo.course.takeIf(String::isNotBlank)?.let { "课程：$it" },
                todo.text,
                "待办仅有截止/提醒时间；日历以此为开始时间，默认持续 1 小时。",
            ).joinToString("\n"),
        )
    }
    require(courses.size + todoEvents.size <= 5000) { "同步事件超过 5000 条，请缩小范围后重试。" }
    return CalendarEventPlan(
        events = (courses + todoEvents).sortedWith(compareBy({ it.start.toInstant() }, { it.title })),
        courseCount = courses.size,
        todoCount = todoEvents.size,
        skippedTodoCount = todos.size - eligibleTodos.size,
    )
}

/** 保留服务端给出的自然日；与课表的 ISO/SQL 日期口径一致，不按偏移量改天。 */
private fun calendarDate(value: String): LocalDate? = runCatching {
    val text = value.trim()
    if (text.length == 10) LocalDate.parse(text)
    else LocalDate.from(DateTimeFormatter.ISO_DATE_TIME.parse(
        if (text.getOrNull(10) == ' ') text.replaceRange(10, 11, "T") else text,
    ))
}.getOrNull()
