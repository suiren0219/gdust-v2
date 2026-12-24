package com.menglimi.gdust.v2.data

import com.google.gson.JsonParser
import java.security.MessageDigest
import java.time.format.DateTimeFormatter

internal sealed interface FileImportPlan {
    data class Schedule(val document: String, val name: String, val courseCount: Int) : FileImportPlan
    data class Backup(val document: String) : FileImportPlan
    data class Calendar(val events: List<IcsImportEvent>) : FileImportPlan
}

internal data class FileImportPreview(val plan: FileImportPlan?, val detail: String)

internal fun inspectImportFile(file: IncomingFile): FileImportPreview {
    val text = file.textContent?.trimStart('\uFEFF', ' ', '\r', '\n', '\t')
        ?: return FileImportPreview(null, "图片可带入 AI 新对话，请在发送前确认模型支持图片。")
    return try {
        when {
            text.startsWith("BEGIN:VCALENDAR", ignoreCase = true) -> {
                val events = IcsImportCodec.parse(text)
                require(events.isNotEmpty()) { "日历文件没有可导入的事件" }
                FileImportPreview(FileImportPlan.Calendar(events),
                    "识别到 ${events.size} 项日历事件。导入为个人待办，以开始时间作为提醒时间；结束时间、地点与说明保留在正文。重复导入相同事件会跳过。\n\n" +
                        events.take(3).joinToString("\n") { "${it.start.toLocalDate()} · ${it.title}" })
            }
            text.startsWith("{") -> {
                val root = JsonParser.parseString(text).asJsonObject
                when {
                    root.get("app")?.takeIf { it.isJsonPrimitive }?.asString == "gdust-v2" -> {
                        require(root.get("schema")?.asInt == 1) { "不支持此备份版本" }
                        FileImportPreview(FileImportPlan.Backup(text),
                            "识别到本应用备份。恢复会覆盖备份中包含的学校课表、待办、偏好与水电绑定，请先导出当前备份。独立课表与 AI 历史不在此备份范围。")
                    }
                    root.has("schedule_name") && root.has("courses") -> {
                        val parsed = ScheduleShareCodec.parseExchange(text)
                        FileImportPreview(FileImportPlan.Schedule(text, parsed.name, parsed.courseCount),
                            "课表「${parsed.name}」· ${parsed.courseCount} 门课程 · ${parsed.blocks.size} 次排课。\n将新增并切换到独立课表，已有课表保留。")
                    }
                    else -> FileImportPreview(null, "此 JSON 不是可识别的课表或本应用备份，可带入 AI 新对话。")
                }
            }
            else -> FileImportPreview(null, "此文件可带入 AI 新对话。直接导入支持兼容课表 JSON、本应用备份 JSON 和 ICS 日历。")
        }
    } catch (error: Exception) {
        val hint = if (text.length <= MAX_INCOMING_TEXT_CHARS) "。仍可带入 AI 阅读。" else "。"
        FileImportPreview(null, "无法直接导入：${error.message ?: "文件格式不受支持"}$hint")
    }
}

internal fun mergeCalendarTodos(current: List<Todo>, events: List<IcsImportEvent>, now: Long): List<Todo> {
    val existing = current.mapTo(mutableSetOf()) { it.source }
    val ids = current.mapTo(mutableSetOf()) { it.id }
    var nextId = now.coerceAtLeast(1L)
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm XXX")
    val added = events.mapNotNull { event ->
        val digest = MessageDigest.getInstance("SHA-256").digest(
            listOf(event.title, event.start.toInstant(), event.end.toInstant(), event.location, event.description)
                .joinToString("\u0000").toByteArray(Charsets.UTF_8),
        ).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        val source = "ics:$digest"
        if (!existing.add(source)) return@mapNotNull null
        while (!ids.add(nextId)) nextId++
        val text = buildString {
            append(event.title)
            append("\n日历时间：${event.start.format(formatter)} 至 ${event.end.format(formatter)}")
            if (event.allDay) append("（全天）")
            if (event.location.isNotBlank()) append("\n地点：${event.location}")
            if (event.description.isNotBlank()) append("\n${event.description}")
        }
        Todo(nextId++, text, false, dueAt = event.start.toInstant().toEpochMilli(), source = source)
    }
    return added + current
}
