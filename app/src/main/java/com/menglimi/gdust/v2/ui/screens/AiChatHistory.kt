package com.menglimi.gdust.v2.ui.screens

import com.menglimi.gdust.v2.data.AiChatLine
import com.menglimi.gdust.v2.data.AiChatSession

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
