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
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.MotionDurationScale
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
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull

internal val LocalPageActive = staticCompositionLocalOf { true }

// 根宿主显式接收壁纸；嵌套宿主沿用继承状态，并向父宿主回报。
private val LocalTransitionWallpaperReporter = staticCompositionLocalOf<((WallpaperState) -> Unit)?> { null }

/** 保留组合树；退出快照只用于显示，不作为任何玻璃组件的采样源。 */
@Composable
internal fun <T : Any> ContinuousPageHost(
    targetState: T,
    modifier: Modifier = Modifier,
    retainedKeys: Set<T> = emptySet(),
    resetKey: Any? = Unit,
    backgroundColor: Color = LocalDs.current.bg,
    wallpaperState: WallpaperState? = null,
    content: @Composable (T) -> Unit,
) {
    key(resetKey) {
        ContinuousPageContent(targetState, modifier, retainedKeys, backgroundColor, wallpaperState, content)
    }
}

@Composable
private fun <T : Any> ContinuousPageContent(
    targetState: T,
    modifier: Modifier,
    retainedKeys: Set<T>,
    backgroundColor: Color,
    wallpaperState: WallpaperState?,
    content: @Composable (T) -> Unit,
) {
    val parentActive = LocalPageActive.current
    val latestActive by rememberUpdatedState(parentActive)
    val latestRetained by rememberUpdatedState(retainedKeys)
    val inheritedWallpaper = LocalWallpaperState.current
    val parentWallpaperReporter = LocalTransitionWallpaperReporter.current
    var reportedWallpaper by remember { mutableStateOf<WallpaperState?>(null) }
    val transitionWallpaper = wallpaperState ?: inheritedWallpaper ?: reportedWallpaper
    val latestWallpaper by rememberUpdatedState(transitionWallpaper)
    val reportWallpaper = remember { { state: WallpaperState -> reportedWallpaper = state } }
    SideEffect { transitionWallpaper?.let { parentWallpaperReporter?.invoke(it) } }
    val captureLayer = rememberGraphicsLayer()
    val visibility = remember { Animatable(1f) }
    val pages = remember { mutableStateListOf(targetState) }
    var displayed by remember { mutableStateOf(targetState) }
    var outgoing by remember { mutableStateOf<ImageBitmap?>(null) }
    var captureRequest by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }
    var incomingReady by remember { mutableStateOf(true) }
    val focusManager = LocalFocusManager.current

    // 保留集合更新不取消动画；改选保留当前亮度，父页面失活则直接收敛到目标。
    LaunchedEffect(targetState, parentActive) {
        fun showTarget() {
            if (targetState !in pages) pages.add(targetState)
            displayed = targetState
            pages.removeAll { it != displayed && it !in latestRetained }
        }
        suspend fun finishDirectly() {
            visibility.snapTo(1f)
            outgoing = null
            showTarget()
            incomingReady = true
        }
        val source = continuousPageTransitionSource(
            active = latestActive,
            motionScale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f,
            hasBackground = latestWallpaper != null,
            hasOutgoingSnapshot = outgoing != null,
            visibility = visibility.value,
        )
        if (source == ContinuousPageTransitionSource.Direct) {
            if (displayed != targetState) focusManager.clearFocus(force = true)
            finishDirectly()
            return@LaunchedEffect
        }
        if (displayed != targetState) {
            val frozen = when (source) {
                ContinuousPageTransitionSource.ExistingSnapshot -> outgoing
                ContinuousPageTransitionSource.CurrentPage -> {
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
                        request.cancel()
                    }
                }
                else -> null
            }
            // 读回快照后再次检查取消，旧请求不能覆盖后续目标。
            coroutineContext.ensureActive()
            focusManager.clearFocus(force = true)
            if (source == ContinuousPageTransitionSource.CurrentPage && frozen == null) {
                finishDirectly()
                return@LaunchedEffect
            }
            outgoing = frozen
            incomingReady = false
            showTarget()
        }
        if (!incomingReady) {
            if (outgoing != null) {
                // 先完整退出快照；新页在此阶段始终为零透明度。
                visibility.animateTo(0f, tween(110, easing = FastOutSlowInEasing))
                outgoing = null
            }
            // 零透明度交接后再进入，背景由独立壁纸层承接。
            withFrameNanos { }
            withFrameNanos { }
            visibility.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
        }
        outgoing = null
        incomingReady = true
    }
    DisposableEffect(Unit) {
        onDispose {
            captureRequest?.cancel()
            captureRequest = null
            outgoing = null
        }
    }
    LaunchedEffect(displayed, retainedKeys) {
        pages.removeAll { it != displayed && it !in retainedKeys }
    }

    // 转场期间页内返回已停用，由父生命周期下的宿主消费，避免落到 Activity 默认退出。
    BackHandler(enabled = parentActive && (displayed != targetState || outgoing != null || !incomingReady)) { }

    Box(modifier.fillMaxSize().background(backgroundColor)) {
        // 不参与页面透明度或快照采样，出入场交接时壁纸保持完整。
        transitionWallpaper?.let { AppWallpaperLayer(it) }
        // 录制原始页面，透明度在容器外应用；连切时不录入兄弟快照或二次乘算透明度。
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = continuousPageTransitionAlphas(visibility.value, outgoing != null).incoming
            }.drawWithContent {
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
            CompositionLocalProvider(LocalTransitionWallpaperReporter provides reportWallpaper) {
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
        }
        outgoing?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize().clearAndSetSemantics { }.graphicsLayer {
                    alpha = continuousPageTransitionAlphas(visibility.value, hasOutgoingSnapshot = outgoing === bitmap).outgoing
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
