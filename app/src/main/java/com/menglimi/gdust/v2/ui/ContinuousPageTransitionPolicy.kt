package com.menglimi.gdust.v2.ui

internal enum class ContinuousPageTransitionSource {
    Direct,
    ExistingSnapshot,
    CurrentPage,
    Background,
}

/** 连续改选沿用当前可见来源；零亮度交接时不录制尚未出现的页面。 */
internal fun continuousPageTransitionSource(
    active: Boolean,
    motionScale: Float,
    hasBackground: Boolean,
    hasOutgoingSnapshot: Boolean,
    visibility: Float,
): ContinuousPageTransitionSource = when {
    !active || !hasBackground || !motionScale.isFinite() || motionScale <= 0f ||
        !visibility.isFinite() -> ContinuousPageTransitionSource.Direct
    hasOutgoingSnapshot -> ContinuousPageTransitionSource.ExistingSnapshot
    visibility > 0f -> ContinuousPageTransitionSource.CurrentPage
    else -> ContinuousPageTransitionSource.Background
}

internal data class ContinuousPageTransitionAlphas(val outgoing: Float, val incoming: Float)

/** 出场快照存在时只显示快照，释放后才允许目标页入场。 */
internal fun continuousPageTransitionAlphas(
    visibility: Float,
    hasOutgoingSnapshot: Boolean,
): ContinuousPageTransitionAlphas {
    val alpha = if (visibility.isFinite()) visibility.coerceIn(0f, 1f) else 0f
    return if (hasOutgoingSnapshot) {
        ContinuousPageTransitionAlphas(outgoing = alpha, incoming = 0f)
    } else {
        ContinuousPageTransitionAlphas(outgoing = 0f, incoming = alpha)
    }
}
