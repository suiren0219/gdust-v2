package com.menglimi.gdust.v2.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

internal val LocalPageActive = staticCompositionLocalOf { true }

/** 保留组合树；退出快照只用于显示，不作为任何玻璃组件的采样源。 */
@Composable
internal fun <T : Any> ContinuousPageHost(
    targetState: T,
    modifier: Modifier = Modifier,
    retainedKeys: Set<T> = emptySet(),
    resetKey: Any? = Unit,
    backgroundColor: Color = LocalDs.current.bg,
    content: @Composable (T) -> Unit,
) {
    key(resetKey) {
        ContinuousPageContent(targetState, modifier, retainedKeys, backgroundColor, content)
    }
}

@Composable
private fun <T : Any> ContinuousPageContent(
    targetState: T,
    modifier: Modifier,
    retainedKeys: Set<T>,
    backgroundColor: Color,
    content: @Composable (T) -> Unit,
) {
    val parentActive = LocalPageActive.current
    val latestActive by rememberUpdatedState(parentActive)
    val latestRetained by rememberUpdatedState(retainedKeys)
    val captureLayer = rememberGraphicsLayer()
    val progress = remember { Animatable(1f) }
    val pages = remember { mutableStateListOf(targetState) }
    var displayed by remember { mutableStateOf(targetState) }
    var outgoing by remember { mutableStateOf<ImageBitmap?>(null) }
    var captureRequest by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }
    var incomingReady by remember { mutableStateOf(true) }
    val focusManager = LocalFocusManager.current

    // 保留集合更新不取消正在播放的动画；真正导航和父页面失活才中断。
    LaunchedEffect(targetState, parentActive) {
        if (displayed != targetState) {
            val frozen = if (latestActive) {
                val request = CompletableDeferred<Unit>()
                captureRequest = request
                try {
                    val captured = withTimeoutOrNull(250L) { request.await(); true } == true
                    if (captured && latestActive && captureLayer.size.width > 0 && captureLayer.size.height > 0) {
                        captureLayer.toImageBitmap()
                    } else null
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                } catch (_: OutOfMemoryError) {
                    null
                } finally {
                    if (captureRequest === request) captureRequest = null
                }
            } else null
            val animate = latestActive && frozen != null
            focusManager.clearFocus(force = true)
            outgoing = if (animate) frozen else null
            progress.snapTo(if (animate) 0f else 1f)
            incomingReady = !animate
            if (targetState !in pages) pages.add(targetState)
            displayed = targetState
            pages.removeAll { it != displayed && it !in latestRetained }
        }
        if (latestActive && outgoing != null) {
            // 等新页首帧完成绘制；等待期间由完整源快照覆盖。
            withFrameNanos { }
            withFrameNanos { }
            progress.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        } else {
            progress.snapTo(1f)
        }
        outgoing = null
        incomingReady = true
    }
    LaunchedEffect(displayed, retainedKeys) {
        pages.removeAll { it != displayed && it !in retainedKeys }
    }

    // 转场期间页内返回已停用，由父生命周期下的宿主消费，避免落到 Activity 默认退出。
    BackHandler(enabled = parentActive && (displayed != targetState || outgoing != null || !incomingReady)) { }

    Box(modifier.fillMaxSize().background(backgroundColor)) {
        // 将录制范围限制在页面树内；淡出快照是兄弟绘制层，快速连切时不会被再次录入。
        Box(
            Modifier.fillMaxSize().drawWithContent {
                val request = captureRequest
                if (request != null && !request.isCompleted) {
                    val source = this
                    captureLayer.record {
                        drawRect(backgroundColor)
                        source.drawContent()
                    }
                    drawLayer(captureLayer)
                    request.complete(Unit)
                } else {
                    drawContent()
                }
            },
        ) {
        pages.forEach { page ->
            key(page) {
                val visible = page == displayed
                val active = visible && parentActive && displayed == targetState && incomingReady && outgoing == null
                PageLifecycle(active) {
                    Box(
                        Modifier.fillMaxSize()
                            .layout { measurable, constraints ->
                                if (visible) {
                                    val placeable = measurable.measure(constraints)
                                    layout(placeable.width, placeable.height) {
                                        // 新页保持完整尺寸和不透明度；退出层淡出即形成交叉渐变，避免露出黑底。
                                        placeable.place(0, 0)
                                    }
                                } else {
                                    // 不测量、不放置隐藏页，保留 remember 与滚动状态。
                                    layout(constraints.minWidth, constraints.minHeight) { }
                                }
                            }
                            .then(if (active) Modifier else Modifier.clearAndSetSemantics { })
                            .pointerInput(active) {
                                if (!active) awaitPointerEventScope {
                                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                                }
                            },
                    ) { content(page) }
                }
            }
        }
        }
        outgoing?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize().clearAndSetSemantics { }.graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    alpha = 1f - p
                },
            )
        }
    }
}

/** 隐藏页降到 CREATED，暂停生命周期感知订阅与返回处理。 */
@Composable
private fun PageLifecycle(active: Boolean, content: @Composable () -> Unit) {
    val parent = LocalLifecycleOwner.current
    val owner = remember(parent) { RetainedPageLifecycle() }
    DisposableEffect(parent, owner, active) {
        fun update() {
            val state = parent.lifecycle.currentState
            owner.registry.currentState = if (active || state < Lifecycle.State.CREATED) state else Lifecycle.State.CREATED
        }
        val observer = LifecycleEventObserver { _, _ -> update() }
        parent.lifecycle.addObserver(observer)
        update()
        onDispose { parent.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(owner) {
        onDispose { owner.registry.currentState = Lifecycle.State.DESTROYED }
    }
    CompositionLocalProvider(LocalLifecycleOwner provides owner, LocalPageActive provides active, content = content)
}

private class RetainedPageLifecycle : LifecycleOwner {
    val registry = LifecycleRegistry(this).apply { currentState = Lifecycle.State.CREATED }
    override val lifecycle: Lifecycle get() = registry
}
