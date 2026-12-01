package com.haooz.nexioui.blurbottomsheet

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** 弹窗吸附档位。 */
internal enum class BlurBottomSheetDetent {
    CONTENT,
    EXPANDED,
    DISMISS,
}

/** 根据当前展开比例、收起位移与速度决定落点。 */
internal fun resolveBlurBottomSheetDetent(
    expansionFraction: Float,
    dismissOffsetPx: Float,
    velocityY: Float,
    velocityThresholdPx: Float,
    dismissThresholdPx: Float,
): BlurBottomSheetDetent {
    if (dismissOffsetPx > dismissThresholdPx) return BlurBottomSheetDetent.DISMISS
    if (expansionFraction <= 0.001f && velocityY > velocityThresholdPx) {
        return BlurBottomSheetDetent.DISMISS
    }
    if (velocityY < -velocityThresholdPx) return BlurBottomSheetDetent.EXPANDED
    if (velocityY > velocityThresholdPx) return BlurBottomSheetDetent.CONTENT
    return if (expansionFraction >= 0.5f) {
        BlurBottomSheetDetent.EXPANDED
    } else {
        BlurBottomSheetDetent.CONTENT
    }
}

/** 内容当前是否处于展开（全屏）状态。 */
val LocalBlurBottomSheetContentExpanded = compositionLocalOf { false }

/**
 * 弹窗的展开 / 收起状态机。
 *
 * 拖动与吸附动画写同一组快照值；每个手势使用代次隔离，迟到的动画不能覆盖新手势。
 */
@Stable
class BlurBottomSheetDetentState {
    private val expansion = mutableFloatStateOf(0f)
    private val dismissOffset = mutableFloatStateOf(0f)
    private var generation = 0L
    private var dragging = false
    private var dragMoved = false
    private var settleJob: Job? = null
    private var settleTarget: Float? = null
    private var interruptedTarget: Float? = null

    val collapsedHeightPx = mutableIntStateOf(0)
    private var expansionRangePx = 0

    val expansionFraction: Float
        get() = expansion.floatValue

    val dismissOffsetPx: Float
        get() = dismissOffset.floatValue

    fun updateCollapsedHeight(heightPx: Int) {
        if (
            expansionFraction <= 0.001f && heightPx > 0 && collapsedHeightPx.intValue != heightPx
        ) {
            collapsedHeightPx.intValue = heightPx
        }
    }

    fun updateExpansionRange(maxHeightPx: Int) {
        expansionRangePx = (maxHeightPx - collapsedHeightPx.intValue).coerceAtLeast(0)
    }

    fun reset() {
        cancel()
        expansion.floatValue = 0f
        collapsedHeightPx.intValue = 0
        expansionRangePx = 0
    }

    /** 每次调用开启一个新手势，同步冻结吸附动画；调用方须在该手势内复用返回的代次。 */
    fun beginDrag(): Long {
        interruptedTarget = settleTarget ?: interruptedTarget
        generation++
        settleJob?.cancel()
        settleJob = null
        settleTarget = null
        dragging = true
        dragMoved = false
        return generation
    }

    internal fun isCurrentSession(sessionId: Long): Boolean = generation == sessionId

    fun dragBy(deltaY: Float, sessionId: Long = generation) {
        if (!isCurrentSession(sessionId) || !dragging) return
        var remaining = deltaY
        var nextExpansion = expansionFraction
        var nextDismissOffset = dismissOffsetPx
        val range = expansionRangePx.toFloat()

        if (remaining < 0f) {
            val restoredOffset = minOf(-remaining, nextDismissOffset)
            nextDismissOffset -= restoredOffset
            remaining += restoredOffset
            if (range > 0f) nextExpansion = (nextExpansion - remaining / range).coerceIn(0f, 1f)
        } else if (remaining > 0f) {
            if (range > 0f) {
                val collapseDistance = minOf(remaining, nextExpansion * range)
                nextExpansion = (nextExpansion - collapseDistance / range).coerceIn(0f, 1f)
                remaining -= collapseDistance
            }
            nextDismissOffset += remaining
        }

        if (nextExpansion != expansionFraction || nextDismissOffset != dismissOffsetPx) {
            dragMoved = true
            interruptedTarget = null
        }
        expansion.floatValue = nextExpansion
        dismissOffset.floatValue = nextDismissOffset
    }

    /** 正文向上时只还原下拉位移，剩余量继续交给子滚动。 */
    internal fun consumeDismissOffset(deltaY: Float, sessionId: Long = generation): Float {
        if (!isCurrentSession(sessionId) || !dragging || deltaY >= 0f || dismissOffsetPx <= 0f) return 0f
        val consumed = -minOf(-deltaY, dismissOffsetPx)
        dismissOffset.floatValue = (dismissOffsetPx + consumed).coerceAtLeast(0f)
        if (consumed != 0f) {
            dragMoved = true
            interruptedTarget = null
        }
        return consumed
    }

    /** 离开组合或关闭面板时使旧手势与动画失效，不触发关闭回调。 */
    fun cancel() {
        generation++
        settleJob?.cancel()
        settleJob = null
        settleTarget = null
        interruptedTarget = null
        dragging = false
        dragMoved = false
        expansion.floatValue = if (expansionFraction >= 0.5f) 1f else 0f
        dismissOffset.floatValue = 0f
    }

    suspend fun settle(
        velocityY: Float,
        velocityThresholdPx: Float,
        dismissThresholdPx: Float,
        onDismiss: () -> Unit,
        sessionId: Long,
        allowDismiss: Boolean = true,
    ) {
        if (!isCurrentSession(sessionId) || !dragging) return
        coroutineScope {
            coroutineContext.ensureActive()
            dragging = false
            val target = when {
                !dragMoved && interruptedTarget != null -> {
                    if (interruptedTarget!! >= 0.5f) BlurBottomSheetDetent.EXPANDED
                    else BlurBottomSheetDetent.CONTENT
                }
                allowDismiss -> resolveBlurBottomSheetDetent(
                    expansionFraction = expansionFraction,
                    dismissOffsetPx = dismissOffsetPx,
                    velocityY = velocityY,
                    velocityThresholdPx = velocityThresholdPx,
                    dismissThresholdPx = dismissThresholdPx,
                )
                expansionFraction >= 0.5f -> BlurBottomSheetDetent.EXPANDED
                else -> BlurBottomSheetDetent.CONTENT
            }
            if (target == BlurBottomSheetDetent.DISMISS) {
                if (isCurrentSession(sessionId)) onDismiss()
                return@coroutineScope
            }

            val startExpansion = expansionFraction
            val startDismissOffset = dismissOffsetPx
            val targetExpansion = if (target == BlurBottomSheetDetent.EXPANDED) 1f else 0f
            val initialVelocity = if (expansionRangePx > 0) {
                (-velocityY / expansionRangePx).coerceIn(-4f, 4f)
            } else {
                0f
            }
            val animationJob = coroutineContext[Job]
            settleJob = animationJob
            settleTarget = targetExpansion
            try {
                coroutineScope {
                    launch {
                        animate(
                            initialValue = startExpansion,
                            targetValue = targetExpansion,
                            initialVelocity = initialVelocity,
                            animationSpec = spring(
                                dampingRatio = 0.9f,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ) { value, _ ->
                            if (isCurrentSession(sessionId)) expansion.floatValue = value.coerceIn(0f, 1f)
                        }
                    }
                    launch {
                        animate(
                            initialValue = startDismissOffset,
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.9f,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ) { value, _ ->
                            if (isCurrentSession(sessionId)) dismissOffset.floatValue = value.coerceAtLeast(0f)
                        }
                    }
                }
                if (isCurrentSession(sessionId)) {
                    expansion.floatValue = targetExpansion
                    dismissOffset.floatValue = 0f
                }
            } finally {
                if (isCurrentSession(sessionId) && settleJob === animationJob) {
                    settleJob = null
                    settleTarget = null
                    interruptedTarget = null
                    dragMoved = false
                }
            }
        }
    }
}

/** 按展开比例在内容高度与可用最大高度之间取当前高度。 */
fun Modifier.blurBottomSheetDetentHeight(
    state: BlurBottomSheetDetentState,
): Modifier = layout { measurable, constraints ->
    val maxHeight = constraints.maxHeight
    state.updateExpansionRange(maxHeight)
    val collapsedHeight = state.collapsedHeightPx.intValue
    val expansionFraction = state.expansionFraction
    if (collapsedHeight == 0 || expansionFraction <= 0.001f) {
        val placeable = measurable.measure(constraints.copy(minHeight = 0))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    } else {
        val boundedCollapsedHeight = collapsedHeight.coerceAtMost(maxHeight)
        val targetHeight = (
            boundedCollapsedHeight +
                (maxHeight - boundedCollapsedHeight) * expansionFraction
            ).roundToInt().coerceIn(0, maxHeight)
        val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = targetHeight))
        layout(placeable.width, targetHeight) { placeable.place(0, 0) }
    }
}
