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

private data class PickedWallpaper(
    val image: ImageBitmap,
    val seedArgb: Int?,
)

/** 全屏共享壁纸状态；图片复制到应用私有目录，避免系统 photo picker URI 权限过期。 */
@Composable
fun rememberWallpaperState(store: Store): WallpaperState {
    val context = LocalContext.current
    var bitmap by remember(store) { mutableStateOf<ImageBitmap?>(null) }
    var loadError by remember(store) { mutableStateOf<String?>(null) }
    var blur by remember(store) { mutableFloatStateOf(store.wallpaperBlur) }
    var dim by remember(store) { mutableFloatStateOf(store.wallpaperDim) }
    val scope = rememberCoroutineScope()
    val writeMutex = remember(store) { Mutex() }
    val requestGeneration = remember(store) { AtomicLong(0) }

    LaunchedEffect(store) {
        val generation = requestGeneration.get()
        val path = store.wallpaperPath
        if (path.isBlank()) {
            bitmap = null
            loadError = null
            return@LaunchedEffect
        }
        try {
            val loaded = withContext(Dispatchers.IO) {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, options)
                if (options.outWidth <= 0 || options.outHeight <= 0) return@withContext null
                options.inSampleSize = calculateSampleSize(
                    options.outWidth,
                    options.outHeight,
                    context.resources.displayMetrics.widthPixels * 2,
                    context.resources.displayMetrics.heightPixels * 2,
                )
                options.inJustDecodeBounds = false
                BitmapFactory.decodeFile(path, options)?.let { raw ->
                    PickedWallpaper(raw.asImageBitmap(), sampleWallpaperSeedArgb(raw))
                }
            }
            currentCoroutineContext().ensureActive()
            if (requestGeneration.get() == generation && store.wallpaperPath == path) {
                if (loaded != null) {
                    bitmap = loaded.image
                    persistAppWallpaperSeed(context, loaded.seedArgb)
                    loadError = null
                } else {
                    bitmap = null
                    persistAppWallpaper(context, "", null)
                    loadError = "壁纸文件无法读取，重新选择一张图片即可。"
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            if (requestGeneration.get() == generation && store.wallpaperPath == path) {
                bitmap = null
                persistAppWallpaper(context, "", null)
                loadError = "壁纸文件无法读取，重新选择一张图片即可。"
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val generation = requestGeneration.incrementAndGet()
            scope.launch {
                val target = File(context.filesDir, WALLPAPER_FILE)
                val result = runCatching {
                    writeMutex.withLock {
                        withContext(Dispatchers.IO) {
                            val candidate = File.createTempFile("wallpaper-", ".image", context.cacheDir)
                            var decoded: android.graphics.Bitmap? = null
                            var handoff = false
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
                                val bitmapDecoded = BitmapFactory.decodeFile(candidate.absolutePath, options)
                                    ?: error("所选图片无法解码")
                                decoded = bitmapDecoded
                                val seedArgb = sampleWallpaperSeedArgb(bitmapDecoded)
                                val imageBitmap = bitmapDecoded.asImageBitmap()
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
                                handoff = true
                                PickedWallpaper(imageBitmap, seedArgb)
                            } finally {
                                if (!handoff) decoded?.recycle()
                                candidate.delete()
                            }
                        }
                    }
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                }
                if (requestGeneration.get() == generation) {
                    result.onSuccess { picked ->
                        // 单 Editor 原子写入路径与主色，直接更新内存态跳过二次解码与“新图旧色”中间帧。
                        persistAppWallpaper(context, target.absolutePath, picked.seedArgb)
                        bitmap = picked.image
                        loadError = null
                    }.onFailure {
                        loadError = it.message ?: "无法保存壁纸"
                    }
                }
            }
        }
    }

    return remember(store, bitmap, loadError, blur, dim) {
        WallpaperState(
            bitmap = bitmap,
            blur = blur,
            dim = dim,
            error = loadError,
            choose = { picker.launch("image/*") },
            clear = {
                val generation = requestGeneration.incrementAndGet()
                persistAppWallpaper(context, "", null)
                bitmap = null
                loadError = null
                scope.launch {
                    writeMutex.withLock {
                        if (requestGeneration.get() == generation) {
                            withContext(Dispatchers.IO) {
                                val file = AtomicFile(File(context.filesDir, WALLPAPER_FILE))
                                file.delete()
                                file.baseFile.delete()
                                File(context.filesDir, "$WALLPAPER_FILE.bak").delete()
                            }
                        }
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
    CompositionLocalProvider(
        LocalDs provides readableDs,
        LocalNexioColorScheme provides readableColors,
        LocalWallpaperState provides state,
        LocalWallpaperBackdrop provides wallpaperBackdrop,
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

private fun sampleWallpaperSeedArgb(bitmap: android.graphics.Bitmap): Int? {
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return null
    val cols = minOf(24, width)
    val rows = minOf(24, height)
    val samples = IntArray(cols * rows)
    var index = 0
    for (row in 0 until rows) {
        val y = ((row + 0.5f) * height / rows).toInt().coerceIn(0, height - 1)
        for (col in 0 until cols) {
            val x = ((col + 0.5f) * width / cols).toInt().coerceIn(0, width - 1)
            samples[index++] = bitmap.getPixel(x, y)
        }
    }
    return extractWallpaperSeedArgb(samples)
}

/** 从壁纸采样像素中提取纯净、可配色的主色调种子（全黑白灰壁纸返回 null，以便回退系统取色）。 */
internal fun extractWallpaperSeedArgb(argbPixels: IntArray): Int? {
    if (argbPixels.isEmpty()) return null
    val bucketCount = 24
    val bucketSize = 360.0 / bucketCount
    val bucketWeight = DoubleArray(bucketCount)
    val bucketHueSum = DoubleArray(bucketCount)
    val bucketChromaSum = DoubleArray(bucketCount)
    for (pixel in argbPixels) {
        val alpha = (pixel ushr 24) and 0xFF
        if (alpha < 128) continue
        val hct = com.materialkolor.hct.Hct.fromInt(pixel)
        if (hct.chroma < 14.0 || hct.tone < 12.0 || hct.tone > 94.0) continue
        val bucket = ((hct.hue / bucketSize).toInt()).coerceIn(0, bucketCount - 1)
        val toneFitness = 1.0 - kotlin.math.abs(hct.tone - 55.0) / 80.0
        val weight = hct.chroma * toneFitness.coerceAtLeast(0.25)
        bucketWeight[bucket] += weight
        bucketHueSum[bucket] += hct.hue * weight
        bucketChromaSum[bucket] += hct.chroma * weight
    }
    var bestBucket = -1
    var bestScore = 0.0
    for (i in 0 until bucketCount) {
        // 邻域平滑避免双色壁纸主色因跨 15° 桶边界被拆分。
        val prev = (i - 1 + bucketCount) % bucketCount
        val next = (i + 1) % bucketCount
        val score = bucketWeight[i] + 0.35 * (bucketWeight[prev] + bucketWeight[next])
        if (score > bestScore && bucketWeight[i] > 0.0) {
            bestScore = score
            bestBucket = i
        }
    }
    if (bestBucket < 0) return null
    val weight = bucketWeight[bestBucket]
    if (weight <= 0.0) return null
    val hue = (bucketHueSum[bestBucket] / weight).coerceIn(0.0, 360.0)
    val chroma = (bucketChromaSum[bestBucket] / weight).coerceIn(32.0, 64.0)
    return com.materialkolor.hct.Hct.from(hue, chroma, 50.0).toInt()
}

private fun calculateSampleSize(width: Int, height: Int, targetWidth: Int, targetHeight: Int): Int {
    if (width <= 0 || height <= 0) return 1
    var sample = 1
    while (width / (sample * 2) >= targetWidth && height / (sample * 2) >= targetHeight) {
        sample *= 2
    }
    return sample
}
