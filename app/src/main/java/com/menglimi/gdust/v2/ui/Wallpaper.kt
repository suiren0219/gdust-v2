package com.menglimi.gdust.v2.ui

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.AtomicFile
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.theme.LocalNexioColorScheme
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.glass.SoftGlassBackdrop
import com.haooz.softglass.glass.prepareSoftGlassBackdrop
import com.haooz.softglass.platform.isSoftGlassShaderAvailable
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.data.Store
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/** 全屏共享壁纸状态；图片复制到应用私有目录，避免系统 photo picker URI 权限过期。 */
@Composable
fun rememberWallpaperState(store: Store): WallpaperState {
    val context = LocalContext.current
    var revision by remember(store) { mutableStateOf(0) }
    var bitmap by remember(store) { mutableStateOf<ImageBitmap?>(null) }
    var loadError by remember(store) { mutableStateOf<String?>(null) }
    var blur by remember(store) { mutableFloatStateOf(store.wallpaperBlur) }
    var dim by remember(store) { mutableFloatStateOf(store.wallpaperDim) }

    LaunchedEffect(store, revision) {
        val path = store.wallpaperPath
        try {
            val loaded = if (path.isBlank()) null else withContext(Dispatchers.IO) {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, options)
                options.inSampleSize = calculateSampleSize(options.outWidth, options.outHeight,
                    context.resources.displayMetrics.widthPixels * 2, context.resources.displayMetrics.heightPixels * 2)
                options.inJustDecodeBounds = false
                BitmapFactory.decodeFile(path, options)?.asImageBitmap()
            }
            currentCoroutineContext().ensureActive()
            if (store.wallpaperPath == path) {
                bitmap = loaded
                loadError = if (path.isNotBlank() && loaded == null) "壁纸文件无法读取，重新选择一张图片即可。" else null
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            if (store.wallpaperPath == path) {
                bitmap = null
                loadError = "壁纸文件无法读取，重新选择一张图片即可。"
            }
        }
    }

    val scope = rememberCoroutineScope()
    val writeMutex = remember(store) { Mutex() }
    val requestGeneration = remember(store) { AtomicLong(0) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val generation = requestGeneration.incrementAndGet()
            scope.launch {
                val target = File(context.filesDir, WALLPAPER_FILE)
                val result = runCatching {
                    writeMutex.withLock {
                        withContext(Dispatchers.IO) {
                            val candidate = File.createTempFile("wallpaper-", ".image", context.cacheDir)
                            try {
                                context.contentResolver.openInputStream(uri)?.use { input ->
                                    candidate.outputStream().use(input::copyTo)
                                } ?: error("无法读取所选图片")
                                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                BitmapFactory.decodeFile(candidate.absolutePath, bounds)
                                check(bounds.outWidth > 0 && bounds.outHeight > 0) { "所选文件不是可用图片" }
                                val options = BitmapFactory.Options().apply {
                                    inSampleSize = calculateSampleSize(
                                        bounds.outWidth,
                                        bounds.outHeight,
                                        context.resources.displayMetrics.widthPixels * 2,
                                        context.resources.displayMetrics.heightPixels * 2,
                                    )
                                }
                                val decoded = BitmapFactory.decodeFile(candidate.absolutePath, options)
                                    ?: error("所选图片无法解码")
                                decoded.recycle()
                                currentCoroutineContext().ensureActive()
                                check(requestGeneration.get() == generation) { "选择已取消" }
                                val file = AtomicFile(target)
                                val output = file.startWrite()
                                try {
                                    candidate.inputStream().use { input -> input.copyTo(output) }
                                    currentCoroutineContext().ensureActive()
                                    check(requestGeneration.get() == generation) { "选择已取消" }
                                    file.finishWrite(output)
                                } catch (error: Exception) {
                                    file.failWrite(output)
                                    throw error
                                }
                            } finally {
                                candidate.delete()
                            }
                        }
                    }
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                }
                if (requestGeneration.get() == generation) {
                    result.onSuccess {
                        store.wallpaperPath = target.absolutePath
                        loadError = null
                        revision++
                    }.onFailure {
                        loadError = it.message ?: "无法保存壁纸"
                    }
                }
            }
        }
    }

    return remember(store, bitmap, loadError, revision, blur, dim) {
        WallpaperState(
            bitmap = bitmap,
            blur = blur,
            dim = dim,
            error = loadError,
            choose = { picker.launch("image/*") },
            clear = {
                requestGeneration.incrementAndGet()
                scope.launch {
                    writeMutex.withLock {
                        withContext(Dispatchers.IO) {
                            val file = AtomicFile(File(context.filesDir, WALLPAPER_FILE))
                            file.delete()
                            file.baseFile.delete()
                            File(context.filesDir, "$WALLPAPER_FILE.bak").delete()
                        }
                        store.wallpaperPath = ""
                        bitmap = null
                        loadError = null
                        revision++
                    }
                }
            },
            setBlur = { value -> blur = value.coerceIn(0f, 40f); store.wallpaperBlur = blur },
            setDim = { value -> dim = value.coerceIn(0f, 0.85f); store.wallpaperDim = dim },
        )
    }
}

class WallpaperState internal constructor(
    val bitmap: ImageBitmap?,
    val blur: Float,
    val dim: Float,
    val error: String?,
    val choose: () -> Unit,
    val clear: () -> Unit,
    val setBlur: (Float) -> Unit,
    val setDim: (Float) -> Unit,
)

val LocalWallpaperState = androidx.compose.runtime.staticCompositionLocalOf<WallpaperState?> { null }

/** 只记录壁纸的独立兄弟图层，卡片采样不会再包含卡片自身。 */
internal val LocalWallpaperBackdrop = androidx.compose.runtime.staticCompositionLocalOf<GlassBackdrop?> { null }

/** 壁纸金字塔按图片共享，供静态玻璃面板复用；实时卡片仍采独立壁纸图层。 */
internal val LocalWallpaperSoftGlassBackdrop =
    androidx.compose.runtime.staticCompositionLocalOf<SoftGlassBackdrop?> { null }

/** 仅绘制主题底色与自定义壁纸图层，便于在单页 SoftGlass 采样层内复用，避免顶栏渐进模糊丢失壁纸背景。 */
@Composable
fun AppWallpaperLayer(
    state: WallpaperState? = LocalWallpaperState.current,
    modifier: Modifier = Modifier,
) {
    val ds = LocalDs.current
    Box(modifier.fillMaxSize().clipToBounds().background(ds.bg)) {
        state?.bitmap?.let { image ->
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(
                    state.blur.dp.coerceIn(0.dp, 40.dp),
                    edgeTreatment = BlurredEdgeTreatment.Rectangle,
                ),
            )
            Box(Modifier.fillMaxSize().background(wallpaperScrimColor(ds.isDark, state.dim)))
        }
    }
}

/** Background image layer. With no custom image the normal theme surface stays fully functional. */
@Composable
fun AppWallpaperBackground(
    state: WallpaperState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val ds = LocalDs.current
    val hasWallpaper = state.bitmap != null
    val readableDs = remember(ds, hasWallpaper, state.dim) {
        if (hasWallpaper) wallpaperReadableDs(ds, state.dim) else ds
    }
    val colors = NexioTheme.colorScheme
    val readableColors = remember(colors, readableDs, hasWallpaper) {
        if (hasWallpaper) colors.copy(
            onSurface = readableDs.text,
            onBackground = readableDs.text,
            onSurfaceContainer = readableDs.text,
            onSurfaceVariantSummary = readableDs.sub,
        ) else colors
    }
    val materialColors = MaterialTheme.colorScheme
    val readableMaterialColors = remember(materialColors, readableDs, hasWallpaper) {
        if (hasWallpaper) materialColors.copy(
            onBackground = readableDs.text, onSurface = readableDs.text, onSurfaceVariant = readableDs.sub,
        ) else materialColors
    }
    val wallpaperBackdrop = rememberAppBackdrop(ds.bg)
    val cardConfig = LocalCardAppearance.current
    val bitmap = state.bitmap
    // lazy 保留已烘焙结果：切回玻璃或拖动滑杆都不重建，非玻璃档首次进入也不白烘焙。
    val preparedGlassBackdrop = remember(bitmap) {
        lazy(LazyThreadSafetyMode.NONE) { bitmap?.let(::prepareSoftGlassBackdrop) }
    }
    val softGlassBackdrop = if (bitmap != null && cardConfig.style.usesGlassShader &&
        isSoftGlassShaderAvailable()
    ) preparedGlassBackdrop.value else null
    CompositionLocalProvider(
        LocalDs provides readableDs,
        LocalNexioColorScheme provides readableColors,
        LocalWallpaperState provides state,
        LocalWallpaperBackdrop provides wallpaperBackdrop,
        LocalWallpaperSoftGlassBackdrop provides softGlassBackdrop,
        LocalContentColor provides readableDs.text,
    ) {
        MaterialTheme(colorScheme = readableMaterialColors) {
            Box(modifier.fillMaxSize()) {
                AppWallpaperLayer(state, Modifier.layerBackdrop(wallpaperBackdrop))
                content()
            }
        }
    }
}

/** 当前存在已加载的壁纸图片时启用底衬；无可用图片时沿用主题。 */
@Composable
fun hasActiveWallpaper(): Boolean = LocalWallpaperState.current?.bitmap != null

@Composable
fun wallpaperSurfaceColor(base: Color = LocalDs.current.card): Color {
    val ds = LocalDs.current
    val wallpaper = LocalWallpaperState.current
    if (wallpaper?.bitmap == null) return base
    val alpha = remember(base, ds, wallpaper.dim) {
        wallpaperTextSurfaceAlpha(base, ds, wallpaper.dim)
    }
    return base.copy(alpha = alpha)
}

/** 短字使用低浓度连续曲率底衬，不额外改变文字的测量尺寸。 */
@Composable
fun Modifier.wallpaperTextSurface(): Modifier = wallpaperTextBacking(10.dp)

@Composable
private fun Modifier.wallpaperTextBacking(cornerRadius: Dp): Modifier {
    if (!hasActiveWallpaper()) return this
    val shape = remember(cornerRadius) { ContinuousRoundedRectangle(cornerRadius) }
    return background(wallpaperSurfaceColor(), shape)
}

/** 相关说明共用轻薄底衬与内边距；无壁纸时不改变布局。 */
@Composable
internal fun Modifier.wallpaperStaticRegionSurface(
    contentPadding: PaddingValues = PaddingValues(horizontal = AppUiTokens.TextInset, vertical = 6.dp),
): Modifier = if (hasActiveWallpaper()) {
    wallpaperTextBacking(AppUiTokens.ItemCorner).padding(contentPadding)
} else this

/** 相关文字共用受保护的区域材质；无壁纸时保留原有主题布局。 */
@Composable
fun Modifier.wallpaperRegionSurface(cornerRadius: Dp = AppUiTokens.CardCorner): Modifier =
    if (hasActiveWallpaper()) appCardSurface(
        cornerRadius = cornerRadius,
        color = LocalDs.current.card,
        protectWallpaperText = true,
    ) else this

/** All business pages share the app theme surface; the wallpaper is drawn by the root background layer. */
@Composable
fun pageBackground(): Color = Color.Transparent

private const val WALLPAPER_FILE = "app_wallpaper_image"

private fun calculateSampleSize(width: Int, height: Int, targetWidth: Int, targetHeight: Int): Int {
    if (width <= 0 || height <= 0) return 1
    var sample = 1
    while (width / (sample * 2) >= targetWidth && height / (sample * 2) >= targetHeight) {
        sample *= 2
    }
    return sample
}
