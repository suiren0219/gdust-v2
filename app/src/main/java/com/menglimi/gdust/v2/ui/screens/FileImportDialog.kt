package com.menglimi.gdust.v2.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.nexioui.theme.NexioTheme
import com.menglimi.gdust.v2.data.FileImportPlan
import com.menglimi.gdust.v2.data.FileImportPreview
import com.menglimi.gdust.v2.data.IncomingFile
import com.menglimi.gdust.v2.ui.LocalDs

@Composable
internal fun FileImportDialog(
    file: IncomingFile,
    preview: FileImportPreview?,
    busy: Boolean,
    onImport: () -> Unit,
    onAi: () -> Unit,
    onDismiss: () -> Unit,
) {
    NexioDialog(show = true, title = "打开文件", onDismiss = { if (!busy) onDismiss() }) {
        Text(
            text = file.name,
            style = NexioTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
            color = LocalDs.current.text,
        )
        Text(
            text = "${(file.sizeBytes + 1023) / 1024} KB · ${file.mimeType}",
            style = NexioTheme.textStyles.footnote1,
            color = nexioSupportingTextColor(),
        )
        NexioDialogText(preview?.detail ?: "正在检查可导入的内容…")
        preview?.plan?.let { plan ->
            NexioActionButton(
                text = if (busy) "正在导入…" else when (plan) {
                    is FileImportPlan.Backup -> "恢复备份…"
                    is FileImportPlan.Calendar -> "导入为待办"
                    is FileImportPlan.Schedule -> "导入独立课表"
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                onClick = onImport,
            )
        }
        if ((file.textContent?.length ?: 0) <= com.menglimi.gdust.v2.data.MAX_INCOMING_TEXT_CHARS) {
            SettingActionText(
                text = "带入 AI 新对话",
                enabled = !busy,
                onClick = onAi,
                modifier = Modifier.fillMaxWidth(),
            )
            NexioDialogText("带入 AI 后会建立附件草稿；点击发送时才会将内容发给你配置的 AI 服务。")
        } else NexioDialogText("文件超过 AI 附件的 120000 字上限，仅支持本机导入。")
        SettingActionText(
            text = "取消",
            enabled = !busy,
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
