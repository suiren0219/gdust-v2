package com.menglimi.gdust.v2.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.text.NexioText as Text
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
    OverlayDialog(show = true, title = "打开文件", onDismissRequest = { if (!busy) onDismiss() }) {
        val ds = LocalDs.current
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(file.name, fontSize = 17.sp, color = ds.text)
            Text("${(file.sizeBytes + 1023) / 1024} KB · ${file.mimeType}", fontSize = 13.sp, color = ds.sub)
            Text(
                preview?.detail ?: "正在检查可导入的内容…",
                fontSize = 14.sp, color = ds.sub,
                modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
            )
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
            SettingActionText(text = "带入 AI 新对话", onClick = { if (!busy) onAi() }, modifier = Modifier.fillMaxWidth())
            Text("带入 AI 后会建立附件草稿；点击发送时才会将内容发给你配置的 AI 服务。", fontSize = 13.sp, color = ds.sub)
            SettingActionText(text = "取消", onClick = { if (!busy) onDismiss() }, modifier = Modifier.fillMaxWidth())
        }
    }
}
