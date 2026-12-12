package com.menglimi.gdust.v2.ui.screens

import com.google.gson.JsonParser
import java.util.UUID

/** 本机归档的只读会话；当前会话继续由 AppRoot 独立保存。 */
data class AiChatSession(
    val id: String,
    val updatedAt: Long,
    val messages: List<AiChatLine>,
)

internal const val MAX_AI_CHAT_SESSIONS = 50
internal const val MAX_AI_CHAT_HISTORY_CHARS = 512 * 1024

internal data class AiChatDisplay(val text: String, val attachment: String? = null, val reference: String = "")

private val attachmentMarker = Regex("\\n\\n\\[附件：([^\\n]+ · \\d+ 字节)\\](?=\\n|$)")

/** 只拆分发送时生成的附件段；原始消息继续用于归档与模型上下文。 */
internal fun AiChatLine.display(): AiChatDisplay {
    val marker = if (role == "user") attachmentMarker.find(content) else null
    return if (marker == null) AiChatDisplay(content) else AiChatDisplay(
        text = content.substring(0, marker.range.first),
        attachment = marker.groupValues[1],
        reference = content.substring(marker.range.last + 1).trimStart('\n'),
    )
}

internal fun AiChatSession.previewTitle(): String = messages.firstOrNull { it.role == "user" }
    ?.display()?.text?.replace(Regex("\\s+"), " ")?.trim()?.take(72)
    ?.takeIf { it.isNotBlank() } ?: "历史对话"

private fun decodeAiChat(json: String?): List<AiChatLine>? = runCatching {
    if (json.isNullOrBlank()) return@runCatching emptyList()
    JsonParser.parseString(json).asJsonArray.map { element ->
        val row = element.asJsonObject
        val id = row.get("id").asLong
        val role = row.get("role").asString
        val content = row.get("content").asString
        require(id > 0 && role in setOf("user", "assistant") && content.isNotBlank())
        AiChatLine(id, role, content)
    }.also { rows -> require(rows.map { it.id }.distinct().size == rows.size) }
}.getOrNull()

internal fun restoreAiChat(json: String?): List<AiChatLine> = decodeAiChat(json).orEmpty()

internal fun isValidAiChatJson(json: String?): Boolean =
    !json.isNullOrBlank() && decodeAiChat(json) != null

private fun encodeAiChatLine(line: AiChatLine) = com.google.gson.JsonObject().apply {
    addProperty("id", line.id)
    addProperty("role", line.role)
    addProperty("content", line.content)
}

internal fun encodeAiChat(messages: List<AiChatLine>): String = com.google.gson.JsonArray().apply {
    messages.forEach { add(encodeAiChatLine(it)) }
}.toString()

private fun decodeAiChatSessions(json: String?): List<AiChatSession>? = runCatching {
    if (json == null) return@runCatching emptyList()
    require(json.isNotBlank() && json.length <= MAX_AI_CHAT_HISTORY_CHARS)
    JsonParser.parseString(json).asJsonArray.map { element ->
        val row = element.asJsonObject
        val id = row.get("id").asString
        val updatedAt = row.get("updatedAt").asLong
        val messages = row.get("messages").asJsonArray.map { message ->
            val messageRow = message.asJsonObject
            AiChatLine(
                id = messageRow.get("id").asLong,
                role = messageRow.get("role").asString,
                content = messageRow.get("content").asString,
            ).also { line ->
                require(line.id > 0 && line.role in setOf("user", "assistant") && line.content.isNotBlank())
            }
        }
        require(id.isNotBlank() && id.length <= 64 && updatedAt > 0L && messages.isNotEmpty())
        require(messages.map { it.id }.distinct().size == messages.size)
        AiChatSession(id, updatedAt, messages)
    }.also { sessions ->
        require(sessions.map { it.id }.distinct().size == sessions.size)
    }.sortedWith(compareByDescending<AiChatSession> { it.updatedAt }.thenByDescending { it.id })
        .take(MAX_AI_CHAT_SESSIONS)
}.getOrNull()

internal fun restoreAiChatSessions(json: String?): List<AiChatSession> =
    decodeAiChatSessions(json).orEmpty()

internal fun isValidAiChatHistory(json: String?): Boolean =
    !json.isNullOrBlank() && decodeAiChatSessions(json) != null

/** 仅接受“旧历史 + 当前会话”完整归档；不允许用空/部分历史意外清空当前会话。 */
internal fun isValidAiChatArchive(
    historyJson: String,
    currentJson: String?,
    previousHistoryJson: String?,
): Boolean {
    val current = currentJson?.takeIf(::isValidAiChatJson)?.let(::restoreAiChat)?.takeIf { it.isNotEmpty() }
        ?: return false
    val previous = when {
        previousHistoryJson == null -> emptyList()
        !isValidAiChatHistory(previousHistoryJson) -> return false
        else -> restoreAiChatSessions(previousHistoryJson)
    }
    val history = decodeAiChatSessions(historyJson) ?: return false
    val newSessions = history.filterNot { session -> previous.any { it.id == session.id } }
    if (newSessions.size != 1) return false
    val archived = newSessions.single()
    if (archived.messages != current) return false
    val expected = archiveAiChatSession(previous, current, archived.updatedAt, archived.id) ?: return false
    return expected == history
}

private fun encodeAiChatSession(session: AiChatSession) = com.google.gson.JsonObject().apply {
    addProperty("id", session.id)
    addProperty("updatedAt", session.updatedAt)
    add("messages", com.google.gson.JsonArray().apply {
        session.messages.forEach { add(encodeAiChatLine(it)) }
    })
}

internal fun archiveAiChatSession(
    previous: List<AiChatSession>,
    messages: List<AiChatLine>,
    updatedAt: Long = System.currentTimeMillis(),
    id: String = UUID.randomUUID().toString(),
): List<AiChatSession>? {
    if (messages.isEmpty() || updatedAt <= 0L || id.isBlank() || id.length > 64 ||
        messages.any { it.id <= 0 || it.role !in setOf("user", "assistant") || it.content.isBlank() } ||
        messages.map { it.id }.distinct().size != messages.size
    ) return null
    val session = AiChatSession(id, updatedAt, messages.toList())
    val sessions = (listOf(session) + previous.filterNot { it.id == id })
        .sortedWith(compareByDescending<AiChatSession> { it.updatedAt }.thenByDescending { it.id })
        .take(MAX_AI_CHAT_SESSIONS)
    if (encodeAiChatSessions(sessions).length > MAX_AI_CHAT_HISTORY_CHARS) return null
    return sessions
}

internal fun encodeAiChatSessions(sessions: List<AiChatSession>): String = com.google.gson.JsonArray().apply {
    sessions.sortedWith(compareByDescending<AiChatSession> { it.updatedAt }.thenByDescending { it.id })
        .take(MAX_AI_CHAT_SESSIONS)
        .forEach { add(encodeAiChatSession(it)) }
}.toString()

internal fun archiveCurrentAiChat(
    previousJson: String?,
    messages: List<AiChatLine>,
    updatedAt: Long = System.currentTimeMillis(),
    id: String = UUID.randomUUID().toString(),
): String? {
    val existing = when {
        previousJson == null -> emptyList()
        else -> decodeAiChatSessions(previousJson) ?: return null
    }
    val sessions = archiveAiChatSession(existing, messages, updatedAt, id) ?: return null
    return encodeAiChatSessions(sessions)
}
