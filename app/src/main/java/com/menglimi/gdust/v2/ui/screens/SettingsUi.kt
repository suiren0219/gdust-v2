package com.menglimi.gdust.v2.ui.screens

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp

@Composable
internal fun SettingsSectionTitle(text: String) {
    SectionHeader(text)
}

@Composable
internal fun SettingsSectionCard(content: @Composable ColumnScope.() -> Unit) {
    SettingGroup(content = content)
}

@Composable
internal fun SettingsSectionDivider() {
    SettingDivider()
}

@Composable
internal fun SettingsCardExpand(visible: Boolean, content: @Composable ColumnScope.() -> Unit) {
    CardExpand(visible, Modifier.fillMaxWidth(), content)
}

/** 先判定按下位置，再识别横拖，避免抢走输入框的横向选择和滚动。 */
internal fun Modifier.settingsEdgeBack(onBack: () -> Unit): Modifier = pointerInput(onBack) {
    val edge = 32.dp.toPx()
    val threshold = 96.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (down.position.x !in 0f..edge) return@awaitEachGesture
        var distance = 0f
        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
            if (overSlop > 0f) {
                distance = overSlop
                change.consume()
            }
        }
        if (drag != null) {
            val completed = horizontalDrag(drag.id) { change ->
                distance += change.positionChange().x
                change.consume()
            }
            if (completed && distance >= threshold) onBack()
        }
    }
}
