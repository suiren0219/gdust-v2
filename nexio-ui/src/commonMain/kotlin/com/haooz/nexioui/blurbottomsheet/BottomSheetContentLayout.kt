package com.haooz.nexioui.blurbottomsheet

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.NavigationEventState
import androidx.navigationevent.compose.rememberNavigationEventState
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.platform.asComposeShader
import com.haooz.softglass.platform.createGlassRuntimeShader
import com.haooz.softglass.platform.isRuntimeShaderSupported
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import kotlinx.coroutines.launch

/** 弹窗边缘高光着色器。 */
private const val SHEET_RIM_SHADER = """
uniform float2 uSize;
uniform float uRadius;
uniform float uEdgePx;
uniform float uTopAlpha;
uniform float uBottomAlpha;
uniform float2 uLight;
uniform float uFlat;
uniform float uCornerScale;

float sdRoundRect(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float2 normalAt(float2 p, float2 b, float r) {
    float e = 0.75;
    float dx = sdRoundRect(p + float2(e, 0.0), b, r) - sdRoundRect(p - float2(e, 0.0), b, r);
    float dy = sdRoundRect(p + float2(0.0, e), b, r) - sdRoundRect(p - float2(0.0, e), b, r);
    float2 g = float2(dx, dy);
    float len = length(g);
    return len > 1e-5 ? g / len : float2(0.0, -1.0);
}

half4 main(float2 fragCoord) {
    float2 hs = uSize * 0.5;
    float2 p = fragCoord - hs;
    float sd = sdRoundRect(p, hs, uRadius);
    if (sd > 0.0) {
        return half4(0.0);
    }
    float d = -sd;
    float2 n = normalAt(p, hs, uRadius);
    float ndl = dot(n, normalize(uLight));
    float2 qc = abs(p) - (hs - uRadius);
    float cornerness = smoothstep(0.0, uRadius * 0.55, min(qc.x, qc.y));
    float edge = uEdgePx * mix(1.0, uCornerScale, cornerness);
    float t = clamp(d / max(edge, 0.001), 0.0, 1.0);
    float f = 1.0 - smoothstep(uFlat, 1.0, t);
    float fromTop = p.y + hs.y;
    float fromBottom = hs.y - p.y;
    float topAmt = 1.0 - smoothstep(uRadius * 0.35, uRadius * 1.55, fromTop);
    float bottomAmt = clamp(-ndl, 0.0, 1.0) * (1.0 - smoothstep(0.0, uRadius * 1.3, fromBottom));
    float amount = topAmt * uTopAlpha + bottomAmt * uBottomAlpha;
    float a = clamp(f * amount, 0.0, 1.0);
    return half4(half3(1.0) * half(a), half(a));
}
"""

/** 弹窗上下方向的高光描边，直接作为画笔绘制，不建离屏层。 */
@Composable
internal fun Modifier.sheetRimHighlight(isDark: Boolean, cornerRadius: Dp): Modifier {
    if (!isRuntimeShaderSupported()) return this
    val density = LocalDensity.current
    val radiusPx = with(density) { cornerRadius.toPx() }
    val edgePx = with(density) { 2.2.dp.toPx() }
    val flat = if (isDark) 0f else 0.45f
    val cornerScale = 1f
    val topAlpha = if (isDark) 0.28f else 1f
    val bottomAlpha = if (isDark) 0.09f else 0.55f
    val shader = remember(radiusPx, edgePx, topAlpha, bottomAlpha, flat, cornerScale) {
        createGlassRuntimeShader(SHEET_RIM_SHADER).apply {
            setFloatUniform("uRadius", radiusPx)
            setFloatUniform("uEdgePx", edgePx)
            setFloatUniform("uTopAlpha", topAlpha)
            setFloatUniform("uBottomAlpha", bottomAlpha)
            setFloatUniform("uLight", 0f, -1f)
            setFloatUniform("uFlat", flat)
            setFloatUniform("uCornerScale", cornerScale)
        }
    }
    val brush = remember(shader) { ShaderBrush(shader.asComposeShader()) }
    return this.drawWithContent {
        drawContent()
        shader.setFloatUniform("uSize", size.width, size.height)
        drawRect(brush = brush)
    }
}

/** 内容顶部随滚动渐隐的遮罩。 */
internal fun Modifier.sheetTopOpacityMask(
    height: Dp,
    strength: () -> Float,
): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}.drawWithCache {
    val maskHeight = height.toPx()
    val stops = arrayOf(
        0f to Color.White.copy(alpha = 0.85f),
        0.45f to Color.White.copy(alpha = 0.55f),
        0.7f to Color.White.copy(alpha = 0.32f),
        0.85f to Color.White.copy(alpha = 0.14f),
        0.93f to Color.White.copy(alpha = 0.05f),
        1f to Color.Transparent,
    )
    val brush = Brush.verticalGradient(
        colorStops = stops,
        startY = 0f,
        endY = maskHeight,
    )
    onDrawWithContent {
        drawContent()
        val progress = strength().coerceIn(0f, 1f)
        if (progress > 0f) {
            drawRect(
                brush = brush,
                size = Size(size.width, maskHeight),
                alpha = progress,
                blendMode = BlendMode.DstOut,
            )
        }
    }
}

/**
 * 弹窗内容的累计滚动状态。
 *
 * 向下滚动为负、回到顶部归零；顶部下拉时另记一份越界量，用于驱动顶栏材质。
 */
internal class SheetScrollState(
    private val detentState: BlurBottomSheetDetentState? = null,
    private val velocityThresholdPx: Float = Float.POSITIVE_INFINITY,
    private val dismissThresholdPx: Float = Float.POSITIVE_INFINITY,
    onDismiss: () -> Unit = {},
) {

    var contentOffset by mutableFloatStateOf(0f)
        private set

    var overScrollOffset by mutableFloatStateOf(0f)
        private set

    private var enabled = true
    private var gestureId = 0L
    private var gesturePressed = false
    private var sessionInvalidated = false
    private var detentOwnedGesture = false
    private var activeSessionId: Long? = null
    private var currentOnDismiss = onDismiss

    val showTopBarMaterial: Boolean
        get() = contentOffset < 0f || overScrollOffset < 0f

    fun updateOnDismiss(onDismiss: () -> Unit) {
        currentOnDismiss = onDismiss
    }

    fun setEnabled(enabled: Boolean) {
        if (this.enabled == enabled) return
        this.enabled = enabled
        if (!enabled) cancelActiveDrag()
    }

    internal fun beginContentGesture(): Long {
        cancelOwnedSession()
        gestureId++
        gesturePressed = enabled
        sessionInvalidated = !enabled
        return gestureId
    }

    internal fun endContentGesture(id: Long, cancelled: Boolean): Long? {
        if (id != gestureId || !gesturePressed) return null
        gesturePressed = false
        overScrollOffset = 0f
        if (cancelled) {
            sessionInvalidated = true
            cancelOwnedSession()
            return null
        }
        return activeSessionId?.takeIf { detentOwnedGesture && detentState?.isCurrentSession(it) == true }
    }

    internal suspend fun settleContentGesture(sessionId: Long, velocityY: Float) {
        val state = detentState ?: return
        if (!enabled || !state.isCurrentSession(sessionId)) return
        try {
            state.settle(
                velocityY = velocityY,
                velocityThresholdPx = velocityThresholdPx,
                dismissThresholdPx = dismissThresholdPx,
                onDismiss = { if (enabled) currentOnDismiss() },
                sessionId = sessionId,
            )
        } finally {
            if (activeSessionId == sessionId) {
                activeSessionId = null
                detentOwnedGesture = false
            }
        }
    }

    private fun dragSession(state: BlurBottomSheetDetentState): Long? {
        if (!gesturePressed || sessionInvalidated) return null
        val sessionId = activeSessionId
        if (sessionId != null) {
            if (state.isCurrentSession(sessionId)) return sessionId
            sessionInvalidated = true
            detentOwnedGesture = false
            return null
        }
        return state.beginDrag().also {
            activeSessionId = it
            detentOwnedGesture = true
        }
    }

    private fun cancelOwnedSession() {
        val sessionId = activeSessionId
        activeSessionId = null
        detentOwnedGesture = false
        val state = detentState ?: return
        if (sessionId != null && state.isCurrentSession(sessionId)) state.cancel()
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {

        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (!enabled || !gesturePressed || source != NestedScrollSource.UserInput) return Offset.Zero
            if (available.y < 0f) overScrollOffset = available.y

            val state = detentState ?: return Offset.Zero
            if (available.y >= 0f || state.dismissOffsetPx <= 0f) return Offset.Zero

            val sessionId = dragSession(state) ?: return Offset.Zero
            val consumedY = state.consumeDismissOffset(available.y, sessionId)
            return Offset(0f, consumedY)
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (!enabled || !gesturePressed || source != NestedScrollSource.UserInput) return Offset.Zero
            contentOffset += consumed.y

            val state = detentState ?: return Offset.Zero
            if (available.y <= 0f) return Offset.Zero

            // 正文先回到顶部，只有未消费的下拉量才交给面板；本手势只接管一次。
            val sessionId = dragSession(state) ?: return Offset.Zero
            state.dragBy(available.y, sessionId)
            return Offset(0f, available.y)
        }

        override suspend fun onPreFling(available: Velocity): Velocity = Velocity.Zero

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = Velocity.Zero
    }

    /** 隐藏或离场时仅取消本正文拥有的会话，不使父级把手或 Initial pass 的 token 失效。 */
    fun cancelActiveDrag() {
        gestureId++
        gesturePressed = false
        sessionInvalidated = true
        overScrollOffset = 0f
        cancelOwnedSession()
    }
}

@Composable
internal fun rememberSheetScrollState(
    detentState: BlurBottomSheetDetentState? = null,
    velocityThresholdPx: Float = Float.POSITIVE_INFINITY,
    dismissThresholdPx: Float = Float.POSITIVE_INFINITY,
    onDismiss: () -> Unit = {},
    enabled: Boolean = true,
): SheetScrollState {
    val state = remember(detentState, velocityThresholdPx, dismissThresholdPx) {
        SheetScrollState(detentState, velocityThresholdPx, dismissThresholdPx, onDismiss)
    }
    state.updateOnDismiss(onDismiss)
    state.setEnabled(enabled)
    DisposableEffect(state) {
        onDispose { state.cancelActiveDrag() }
    }
    return state
}

/** 只观察正文物理手势边界，父级已消费的事件也照常观察，不参与事件消费。 */
internal fun Modifier.sheetScrollGestureObserver(
    state: SheetScrollState,
    scope: kotlinx.coroutines.CoroutineScope,
    enabled: Boolean = true,
): Modifier = pointerInput(state, enabled) {
    if (!enabled) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val tracker = VelocityTracker()
        var pointerPosition = Offset.Zero
        tracker.addPosition(down.uptimeMillis, pointerPosition)
        val gestureId = state.beginContentGesture()
        var released = false
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.firstOrNull { it.id == down.id }?.let {
                    pointerPosition += it.position - it.previousPosition
                    tracker.addPosition(it.uptimeMillis, pointerPosition)
                }
            } while (event.changes.any { it.pressed })
            released = true
        } finally {
            val sessionId = state.endContentGesture(gestureId, cancelled = !released)
            if (sessionId != null) {
                val velocityY = tracker.calculateVelocity().y
                scope.launch { state.settleContentGesture(sessionId, velocityY) }
            }
        }
    }
}

/** 返回手势状态；宿主未提供返回分发器时只保留点击外部关闭。 */
internal class BlurBottomSheetBackState(
    private val state: NavigationEventState<out NavigationEventInfo>?,
) {

    /** 手势进度 0f→1f；非手势期间为 null。 */
    fun backProgress(): Float? {
        val transition = state?.transitionState ?: return null
        return if (transition is NavigationEventTransitionState.InProgress &&
            transition.direction == NavigationEventTransitionState.TRANSITIONING_BACK
        ) {
            transition.latestEvent.progress
        } else {
            null
        }
    }

    @Composable
    fun handler(
        enabled: Boolean,
        onBackCompleted: () -> Unit,
        onBackCancelled: () -> Unit,
    ) {
        val current = state ?: return
        NavigationBackHandler(
            state = current,
            isBackEnabled = enabled,
            onBackCancelled = onBackCancelled,
            onBackCompleted = onBackCompleted,
        )
    }
}

@Composable
internal fun rememberBlurBottomSheetBackState(): BlurBottomSheetBackState {
    val owner = LocalNavigationEventDispatcherOwner.current
    return if (owner != null) {
        val navState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
        remember(navState) { BlurBottomSheetBackState(navState) }
    } else {
        remember { BlurBottomSheetBackState(null) }
    }
}

/** 顶部拖拽把手：按下放大，拖动时回传位移与松手速度。 */
@Composable
internal fun BlurBottomSheetDragHandle(
    enabled: Boolean = true,
    onDrag: (Float, Long) -> Unit = { _, _ -> },
    onDragStarted: () -> Long = { 0L },
    onDragStopped: suspend (Float, Long, Boolean) -> Unit = { _, _, _ -> },
) {
    val scope = rememberCoroutineScope()
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragStarted by rememberUpdatedState(onDragStarted)
    val currentOnDragStopped by rememberUpdatedState(onDragStopped)
    val pressScale = remember { Animatable(1f) }
    val pressWidth = remember { Animatable(45f) }
    var isPressing by remember { mutableStateOf(false) }
    val handleShape = remember { ContinuousRoundedRectangle(2.dp) }
    androidx.compose.runtime.LaunchedEffect(isPressing, enabled) {
        val pressed = isPressing && enabled
        val duration = if (pressed) 100 else 150
        launch { pressScale.animateTo(if (pressed) 1.15f else 1f, tween(duration)) }
        launch { pressWidth.animateTo(if (pressed) 55f else 45f, tween(duration)) }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .zIndex(2f)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!currentEnabled) return@awaitEachGesture
                    val tracker = VelocityTracker()
                    var pointerPosition = Offset.Zero
                    tracker.addPosition(down.uptimeMillis, pointerPosition)
                    var sessionId: Long? = null
                    var released = false
                    isPressing = true
                    try {
                        while (currentEnabled) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            // 同一事件的前后位置处于同一坐标系，避免面板移动反向抵消手指位移。
                            val pointerDelta = change.position - change.previousPosition
                            pointerPosition += pointerDelta
                            tracker.addPosition(change.uptimeMillis, pointerPosition)
                            if (!change.pressed) {
                                released = true
                                break
                            }
                            if (change.isConsumed) break
                            var delta = pointerDelta.y
                            if (sessionId == null) {
                                val totalY = pointerPosition.y
                                val totalX = pointerPosition.x
                                if (kotlin.math.abs(totalX) > viewConfiguration.touchSlop &&
                                    kotlin.math.abs(totalX) > kotlin.math.abs(totalY)
                                ) break
                                if (kotlin.math.abs(totalY) <= viewConfiguration.touchSlop) continue
                                sessionId = currentOnDragStarted()
                                delta = totalY - if (totalY > 0f) viewConfiguration.touchSlop
                                else -viewConfiguration.touchSlop
                            }
                            val gestureSession = sessionId
                            change.consume()
                            currentOnDrag(delta, gestureSession ?: continue)
                        }
                    } finally {
                        isPressing = false
                        // 局部不可变 token 随收尾协程捕获，不读取下一手势的可变状态。
                        val gestureSession = sessionId
                        val velocityY = if (released) tracker.calculateVelocity().y else 0f
                        if (gestureSession != null && currentEnabled) {
                            scope.launch {
                                if (currentEnabled) currentOnDragStopped(velocityY, gestureSession, released)
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(pressWidth.value.dp)
                .height(4.dp)
                .graphicsLayer { scaleY = pressScale.value }
                .clip(handleShape)
                .background(
                    NexioTheme.colorScheme.onSurfaceVariantSummary.copy(
                        alpha = 0.2f + if (isPressing) 0.15f else 0f,
                    ),
                ),
        )
    }
}

/**
 * 弹窗顶部渐隐底色与标题栏。
 *
 * @param titleBarHeight 标题栏固定高度，保证有无操作按钮时标题都垂直居中。
 * @param titleBarModifier 附加到标题栏（不含渐变层）的修饰符，用于平板版的水平避让。
 */
@Composable
internal fun BlurBottomSheetHeader(
    title: String,
    sheetBgColor: Color,
    titleBarHeight: Dp,
    titleBarModifier: Modifier = Modifier,
    startAction: @Composable (() -> Unit)? = null,
    endAction: @Composable (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(titleBarHeight)
            .zIndex(1f)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to sheetBgColor,
                        0.2f to sheetBgColor.copy(alpha = 0.95f),
                        0.5f to sheetBgColor.copy(alpha = 0.8f),
                        0.8f to sheetBgColor.copy(alpha = 0.45f),
                        1.0f to sheetBgColor.copy(alpha = 0f),
                    ),
                ),
            ),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(titleBarHeight)
            .then(titleBarModifier)
            .zIndex(2f),
    ) {
        NexioText(
            text = title,
            modifier = Modifier.align(Alignment.Center),
            fontSize = NexioTheme.textStyles.title4.fontSize,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            color = NexioTheme.colorScheme.onSurface,
        )
        if (startAction != null) {
            Box(modifier = Modifier.align(Alignment.CenterStart)) {
                startAction()
            }
        }
        if (endAction != null) {
            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                endAction()
            }
        }
    }
}
