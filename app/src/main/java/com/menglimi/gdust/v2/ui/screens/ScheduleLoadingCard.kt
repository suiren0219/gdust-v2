package com.menglimi.gdust.v2.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.text.NexioText as Text
import com.menglimi.gdust.v2.ui.AppCard
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** 仅展示真实等待时长；取消与超时由调用方控制。移出组合后计时和动画自动停止。 */
@Composable
fun ScheduleLoadingCard(
    title: String,
    detail: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    onContinue: (() -> Unit)? = null,
) {
    val startedAt by rememberSaveable { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var seconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(startedAt) {
        while (isActive) {
            seconds = ((SystemClock.elapsedRealtime() - startedAt) / 1_000L).coerceAtLeast(0L)
            delay(1_000L)
        }
    }
    AppCard(modifier.fillMaxWidth()) {
        BasicComponent(
            title = title, summary = detail,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            startAction = { CircularProgressIndicator(size = 28.dp, strokeWidth = 3.dp) },
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = AppUiTokens.CardPadding).padding(bottom = AppUiTokens.CardPadding)) {
            Text("已等待 $seconds 秒", color = LocalDs.current.sub, fontSize = 13.sp)
            onContinue?.let { action ->
                SettingActionText("后台继续，先用其他功能", onClick = action,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            }
            SettingActionText("取消读取", onClick = onCancel,
                modifier = Modifier.fillMaxWidth().padding(top = if (onContinue != null) 8.dp else 12.dp))
        }
    }
}
