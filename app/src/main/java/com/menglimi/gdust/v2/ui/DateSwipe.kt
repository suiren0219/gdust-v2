package com.menglimi.gdust.v2.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp

/** 只接管超过横向 touch slop 的拖动；点击、纵向滚动和系统边缘返回不受影响。 */
@Composable
internal fun Modifier.dateSwipe(onDayOffset: (Int) -> Unit): Modifier {
    val onOffset by rememberUpdatedState(onDayOffset)
    return pointerInput(Unit) {
        val edge = 24.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.position.x < edge || down.position.x > size.width - edge) return@awaitEachGesture
            // 每次手势读取当前视口，分屏或旋转后不沿用旧宽度的阈值。
            val threshold = (size.width * 0.2f).coerceIn(64.dp.toPx(), 160.dp.toPx())
            var distance = 0f
            val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                distance = overSlop
                change.consume()
            }
            if (drag != null) {
                val completed = horizontalDrag(drag.id) { change ->
                    distance += change.positionChange().x
                    change.consume()
                }
                if (completed) {
                    val offset = dateSwipeDayOffset(distance, threshold)
                    if (offset != 0) onOffset(offset.coerceIn(-1, 1))
                }
            }
        }
    }
}
