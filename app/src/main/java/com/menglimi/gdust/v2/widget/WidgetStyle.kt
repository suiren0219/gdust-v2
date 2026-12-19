package com.menglimi.gdust.v2.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.TypedValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.pow
import com.menglimi.gdust.v2.data.Store
import com.menglimi.gdust.v2.data.TodoKind
import com.menglimi.gdust.v2.ui.AppMaterialStyle
import com.menglimi.gdust.v2.ui.nexioColors

internal data class WidgetPalette(
    val material: AppMaterialStyle,
    val dark: Boolean,
    val accent: Int,
    val card: Int,
    val background: Int,
    val item: Int,
    val powerCard: Int,
    val accentText: Int = WidgetStyle.accentText(dark),
    val statusBg: Int = WidgetStyle.statusBackground(dark, false),
)

/**
 * Nexio 小部件 tokens：20dp 实底外壳、课程内卡和日夜配色。
 * 数字与文字布局共用字号预算；材质仅改变实底色与装饰，不采样桌面壁纸。
 */
object WidgetStyle {

    /** Nexio 标准桌面外壳圆角。 */
    val radius: Dp = 20.dp
    val itemRadius: Dp = 12.dp
    val pillRadius: Dp = 99.dp

    /** 以 sp / dp 存储，布局预算与实际渲染共用，放大字体时减内容而不缩小正文。 */
    object Type {
        const val title = 14f
        const val headline = 17f
        const val body = 14f
        const val label = 12f
        const val caption = 11f
        const val number = 34f
        const val compactNumber = 32f
    }

    object Space {
        const val card = 12f
        const val compactCard = 10f
        const val narrowCard = 6f
        const val gap = 8f
        const val smallGap = 4f
        const val row = 40f
    }

    // ── Nexio 色板：列表外底与内卡分层，电量沿用宿舍电费专用色板 ──
    const val BACKGROUND_LIGHT = 0xFFF7F7F7.toInt()
    const val CARD_LIGHT = 0xFFFFFFFF.toInt()
    const val TEXT_LIGHT = 0xFF000000.toInt()
    const val SUB_LIGHT = 0xFF5F6368.toInt()
    const val MUTED_LIGHT = 0xFF6B6F76.toInt()
    const val BACKGROUND_DARK = 0xFF151719.toInt()
    const val CARD_DARK = 0xFF202124.toInt()
    const val ITEM_DARK = 0xFF2A2D31.toInt()
    const val POWER_CARD_DARK = 0xFF23262B.toInt()
    const val TEXT_DARK = 0xFFEEEEEE.toInt()
    const val SUB_DARK = 0xFFB8BCC4.toInt()
    const val MUTED_DARK = 0xFF9AA0AA.toInt()
    const val ACCENT_LIGHT = 0xFF3482FF.toInt()
    const val ACCENT_DARK = 0xFF5B95FF.toInt()
    const val DANGER = 0xFFE94634.toInt()
    const val DANGER_DARK = 0xFFF12522.toInt()
    const val STATUS_GREEN = 0xFF30D158.toInt()
    const val ROW_CARD = 0xFF000000.toInt()

    fun isDark(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    fun accent(dark: Boolean): Int = if (dark) ACCENT_DARK else ACCENT_LIGHT
    fun danger(dark: Boolean): Int = if (dark) DANGER_DARK else DANGER
    fun card(dark: Boolean): Int = if (dark) CARD_DARK else CARD_LIGHT
    fun background(dark: Boolean): Int = if (dark) BACKGROUND_DARK else BACKGROUND_LIGHT
    fun item(dark: Boolean): Int = if (dark) ITEM_DARK else CARD_LIGHT

    internal fun palette(context: Context): WidgetPalette {
        val store = Store(context)
        val dark = isDark(context)
        val material = AppMaterialStyle.fromKey(store.uiStyle)
        val seed = if (store.monetEnabled) {
            val prefs = context.applicationContext.getSharedPreferences("gdust_cache", Context.MODE_PRIVATE)
            com.menglimi.gdust.v2.ui.readPersistedWallpaperSeed(prefs)
                ?: runCatching { Color(context.getColor(android.R.color.system_accent1_500)) }.getOrNull()
        } else null
        val accent = nexioColors(dark, seed).primary.toArgb()
        fun surface(base: Int, tint: Float): Int = readableSurface(when (material) {
            AppMaterialStyle.TINTED_GLASS -> blend(accent, base, tint)
            else -> base
        }, dark)
        val card = when (material) {
            AppMaterialStyle.CRYSTAL_RIM -> if (dark) 0xFF14171C.toInt() else 0xFFFDFEFF.toInt()
            AppMaterialStyle.PAPER_FLAT -> if (dark) 0xFF242320.toInt() else 0xFFFFFBF2.toInt()
            else -> card(dark)
        }
        val background = when (material) {
            AppMaterialStyle.CRYSTAL_RIM -> if (dark) 0xFF0F1216.toInt() else 0xFFF0F3F8.toInt()
            AppMaterialStyle.PAPER_FLAT -> if (dark) 0xFF191A18.toInt() else 0xFFF3EFE6.toInt()
            else -> background(dark)
        }
        val item = when (material) {
            AppMaterialStyle.CRYSTAL_RIM -> if (dark) 0xFF252A32.toInt() else CARD_LIGHT
            AppMaterialStyle.PAPER_FLAT -> if (dark) 0xFF302F2B.toInt() else 0xFFFFFDF8.toInt()
            else -> item(dark)
        }
        val powerCard = if (material == AppMaterialStyle.CRYSTAL_RIM || material == AppMaterialStyle.PAPER_FLAT)
            card else if (dark) POWER_CARD_DARK else CARD_LIGHT
        val finalCard = surface(card, 0.035f)
        val finalBackground = surface(background, 0.045f)
        val finalItem = surface(item, 0.02f)
        val finalPowerCard = surface(powerCard, 0.035f)
        val statusBg = dynamicStatusBackground(accent, finalCard, dark)
        val dynamicAccentText = readableForeground(
            accent, finalCard, finalBackground, finalItem, finalPowerCard, statusBg,
        )
        return WidgetPalette(
            material = material,
            dark = dark,
            accent = accent,
            card = finalCard,
            background = finalBackground,
            item = finalItem,
            powerCard = finalPowerCard,
            accentText = dynamicAccentText,
            statusBg = statusBg,
        )
    }

    /** 复用既有文字色；极淡染色也须守住辅助字和强调字的 4.5:1 对比度。 */
    private fun readableSurface(base: Int, dark: Boolean): Int {
        val foregrounds = listOf(text(dark).toArgb(), sub(dark).toArgb(), muted(dark).toArgb(),
            accentText(dark), dangerText(dark))
        val target = if (dark) TEXT_LIGHT else CARD_LIGHT
        return (0..100).asSequence().map { blend(target, base, it / 100f) }
            .firstOrNull { color -> foregrounds.all { contrastRatio(it, color) >= 4.5 } }
            ?: target
    }

    /** 动态状态胶囊与进行中课程浅底：确保常规主/副文字均满足 >= 4.5:1 对比度。 */
    internal fun dynamicStatusBackground(accent: Int, card: Int, dark: Boolean): Int {
        val base = blend(accent, card, if (dark) 0.24f else 0.14f)
        val foregrounds = listOf(text(dark).toArgb(), sub(dark).toArgb())
        if (foregrounds.all { contrastRatio(it, base) >= 4.5 }) return base
        return (0..100).asSequence()
            .map { blend(card, base, it / 100f) }
            .firstOrNull { bg -> foregrounds.all { contrastRatio(it, bg) >= 4.5 } }
            ?: card
    }

    internal fun statusBackground(palette: WidgetPalette, low: Boolean): Int =
        if (low) statusBackground(palette.dark, true) else palette.statusBg

    internal fun informationAccent(base: Int, palette: WidgetPalette): Int {
        if (palette.material != AppMaterialStyle.PAPER_FLAT) return base
        val target = if (palette.dark) CARD_LIGHT else TEXT_LIGHT
        val surfaces = listOf(palette.card, palette.background, palette.item, palette.statusBg)
        return (0..100).asSequence().map { blend(target, base, it / 100f) }
            .firstOrNull { color -> surfaces.all { contrastRatio(color, it) >= 3.0 } }
            ?: target
    }

    fun todoType(kind: TodoKind, dark: Boolean): Int = when (kind) {
        TodoKind.EXAM -> if (dark) 0xFFB99AFF.toInt() else 0xFF9B6BFF.toInt()
        TodoKind.HOMEWORK -> if (dark) 0xFFFFB96B.toInt() else 0xFFFF9F43.toInt()
        TodoKind.GENERAL -> accent(dark)
    }

    /** 状态胶囊的实底，避免透明色在不同启动器上合成出不一致的灰度。 */
    fun statusBackground(dark: Boolean, low: Boolean): Int = blend(
        if (low) danger(dark) else accent(dark),
        card(dark),
        when {
            low && dark -> 0.24f
            low -> 0.12f
            dark -> 0.24f
            else -> 0.14f
        },
    )
    private val accentTextLight = readableForeground(ACCENT_LIGHT, CARD_LIGHT, statusBackground(false, false))
    private val accentTextDark = readableForeground(ACCENT_DARK, CARD_DARK, ITEM_DARK, POWER_CARD_DARK, statusBackground(true, false))
    private val dangerTextLight = readableForeground(DANGER, CARD_LIGHT, statusBackground(false, true))
    private val dangerTextDark = readableForeground(DANGER_DARK, CARD_DARK, ITEM_DARK, POWER_CARD_DARK, statusBackground(true, true))

    fun accentText(dark: Boolean): Int = if (dark) accentTextDark else accentTextLight
    fun dangerText(dark: Boolean): Int = if (dark) dangerTextDark else dangerTextLight

    internal fun blend(foreground: Int, background: Int, alpha: Float): Int {
        fun channel(shift: Int): Int = (((foreground ushr shift and 255) * alpha +
            (background ushr shift and 255) * (1f - alpha)) + 0.5f).toInt()
        return (255 shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    internal fun contrastRatio(foreground: Int, background: Int): Double {
        fun luminance(color: Int): Double {
            fun linear(shift: Int): Double {
                val value = (color ushr shift and 255) / 255.0
                return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0)
        }
        val a = luminance(foreground)
        val b = luminance(background)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private fun readableForeground(base: Int, vararg backgrounds: Int): Int {
        val target = if (contrastRatio(TEXT_LIGHT, backgrounds.first()) >= 4.5) TEXT_LIGHT else 0xFFFFFFFF.toInt()
        return (0..100).asSequence().map { blend(target, base, it / 100f) }
            .firstOrNull { color -> backgrounds.all { contrastRatio(color, it) >= 4.5 } }
            ?: target
    }

    fun text(dark: Boolean): Color = if (dark) Color(TEXT_DARK) else Color(TEXT_LIGHT)
    fun sub(dark: Boolean): Color = Color(if (dark) SUB_DARK else SUB_LIGHT)
    fun muted(dark: Boolean): Color = Color(if (dark) MUTED_DARK else MUTED_LIGHT)

    /** 强调色柔和实底（节次胶囊 / 类型徽章 / 切换钮激活态）。 */
    fun accentSoft(dark: Boolean): Color = Color(statusBackground(dark, false))

    /** 兼容旧入口；外壳始终实底，极光细边与暖纸色标直接绘入同一张 bitmap。 */
    fun glassCard(context: Context, widthPx: Int, heightPx: Int, radiusPx: Float): Bitmap {
        val palette = palette(context)
        return materialCard(palette, palette.card, widthPx, heightPx, radiusPx, context.resources.displayMetrics.density)
    }

    internal fun materialCard(
        palette: WidgetPalette,
        color: Int,
        widthPx: Int,
        heightPx: Int,
        radiusPx: Float,
        density: Float,
    ): Bitmap {
        val bitmap = solidCard(color, widthPx, heightPx, radiusPx)
        val canvas = Canvas(bitmap)
        val width = bitmap.width.toFloat()
        val height = bitmap.height.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (palette.material) {
            AppMaterialStyle.CRYSTAL_RIM -> {
                val stroke = density * 0.8f
                val inset = stroke / 2f
                val neutral = if (palette.dark) CARD_LIGHT else TEXT_LIGHT
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = stroke
                paint.shader = LinearGradient(0f, 0f, width, height,
                    intArrayOf(blend(palette.accent, color, 0.35f), blend(neutral, color, 0.14f),
                        blend(palette.accent, color, 0.2f)), null, Shader.TileMode.CLAMP)
                canvas.drawRoundRect(inset, inset, width - inset, height - inset,
                    (radiusPx - inset).coerceAtLeast(0f), (radiusPx - inset).coerceAtLeast(0f), paint)
            }
            AppMaterialStyle.PAPER_FLAT -> {
                val top = minOf(radiusPx, height / 3f)
                paint.color = informationAccent(palette.accent, palette)
                canvas.drawRoundRect(3f * density, top, 5f * density, height - top, density, density, paint)
            }
            else -> Unit
        }
        return bitmap
    }

    fun solidCard(color: Int, widthPx: Int, heightPx: Int, radiusPx: Float): Bitmap {
        val width = widthPx.coerceAtLeast(1)
        val height = heightPx.coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radiusPx, radiusPx, paint)
        return bmp
    }

    /** 状态环为整圈颜色提示，不编码容量或百分比；低于预警阈值时变红。 */
    fun powerStatusRing(context: Context, diameterPx: Int, low: Boolean): Bitmap? {
        if (diameterPx <= 0) return null
        val bmp = Bitmap.createBitmap(diameterPx, diameterPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val stroke = diameterPx * 0.09f
        val radius = diameterPx / 2f - stroke / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (low) 0xFFFF6B6B.toInt() else STATUS_GREEN
            style = Paint.Style.STROKE
            strokeWidth = stroke
        }
        canvas.drawCircle(diameterPx / 2f, diameterPx / 2f, radius, paint)
        return bmp
    }

    /**
     * 电量走势图：折线 + 纯色面积 + 末点 + 刻度（纵轴上下界、横轴起止时间、
     * 两条淡网格、预警红虚线）。左侧与底部留白给刻度文字。
     */
    fun trend(
        context: Context,
        samples: List<Store.Sample>,
        widthPx: Int,
        heightPx: Int,
        days: Int,
        warnTh: Float,
    ): Bitmap? {
        if (widthPx <= 0 || heightPx <= 0) return null
        val palette = palette(context)
        val dark = palette.dark
        val accent = palette.accent
        val danger = danger(dark)
        val d = { dp: Float -> dp * context.resources.displayMetrics.density }
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val subText = sub(dark).toArgb()

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subText
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, Type.caption, context.resources.displayMetrics)
        }
        val metrics = textPaint.fontMetrics
        val textHeight = metrics.descent - metrics.ascent
        val lo = samples.minOfOrNull { it.odd } ?: 0.0
        val hi = samples.maxOfOrNull { it.odd } ?: 0.0
        val loLabel = "%.0f".format(kotlin.math.floor(lo))
        val hiLabel = "%.0f".format(kotlin.math.ceil(hi))
        // 留白按真正的文字宽高计算，字体放大与四位数刻度不会撞到绘图区。
        val plotLeft = maxOf(textPaint.measureText(loLabel), textPaint.measureText(hiLabel)) + d(8f)
        val plotRight = widthPx - d(5f)
        val plotTop = textHeight / 2f + d(2f)
        val plotBottom = heightPx - textHeight - d(7f)
        if (plotRight - plotLeft < d(32f) || plotBottom - plotTop < d(16f)) return null

        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) android.graphics.Color.argb(40, 255, 255, 255) else android.graphics.Color.argb(34, 0, 0, 0)
            strokeWidth = d(1f)
        }
        // 水平网格（1/3 与 2/3 处），横轴基线
        listOf(1f / 3, 2f / 3).forEach { f ->
            val y = plotTop + (plotBottom - plotTop) * f
            canvas.drawLine(plotLeft, y, plotRight, y, grid)
        }
        val baseline = Paint(grid).apply {
            color = if (dark) android.graphics.Color.argb(70, 255, 255, 255) else android.graphics.Color.argb(52, 0, 0, 0)
        }
        canvas.drawLine(plotLeft, plotBottom, plotRight, plotBottom, baseline)

        if (samples.size < 2) {
            textPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("积累中", plotLeft, plotTop - metrics.ascent, textPaint)
            return bmp
        }

        val span = (hi - lo).takeIf { it > 0.05 } ?: 1.0
        fun x(t: Long): Float {
            val first = samples.first().time
            val total = (samples.last().time - first).coerceAtLeast(1L).toFloat()
            return plotLeft + ((t - first).coerceAtLeast(0L) / total) * (plotRight - plotLeft)
        }
        fun y(v: Double) = plotTop + (1 - ((v - lo) / span)).toFloat() * (plotBottom - plotTop)

        // 均匀填充面积 + 折线
        val path = Path()
        samples.forEachIndexed { i, s ->
            if (i == 0) path.moveTo(x(s.time), y(s.odd)) else path.lineTo(x(s.time), y(s.odd))
        }
        val area = Path(path).apply {
            lineTo(x(samples.last().time), plotBottom)
            lineTo(plotLeft, plotBottom)
            close()
        }
        val areaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.statusBg
        }
        canvas.drawPath(area, areaPaint)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            strokeWidth = d(2.2f)
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(path, line)

        // 预警线（范围内才画）：红虚线 + 左侧红字
        if (warnTh.toDouble() > lo && warnTh.toDouble() < hi) {
            val wy = y(warnTh.toDouble())
            val warn = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = danger
                strokeWidth = d(1.2f)
                pathEffect = DashPathEffect(floatArrayOf(d(3f), d(3f)), 0f)
            }
            canvas.drawLine(plotLeft, wy, plotRight, wy, warn)
            // 太接近上下界时只画警戒线，避免三组刻度叠在一起。
            if (wy - plotTop > textHeight && plotBottom - wy > textHeight) {
                textPaint.color = dangerText(dark)
                textPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("%.0f".format(warnTh), plotLeft - d(6f), wy - (metrics.ascent + metrics.descent) / 2, textPaint)
                textPaint.color = subText
            }
        }

        // 纵轴刻度：顶部 hi、底部 lo（取整显示）
        textPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(hiLabel, plotLeft - d(6f), plotTop - (metrics.ascent + metrics.descent) / 2, textPaint)
        canvas.drawText(loLabel, plotLeft - d(6f), plotBottom, textPaint)

        // 横轴：起止时间（覆盖 >48h 用 M/d，否则 HH:mm，由 Presentation 决定）
        val stats = WidgetPresentation.trendStats(samples, 0L, System.currentTimeMillis())
        if (stats != null) {
            val baselineY = heightPx - metrics.descent - d(1f)
            if (textPaint.measureText(stats.startLabel) + textPaint.measureText(stats.endLabel) + d(8f) <= plotRight - plotLeft) {
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawText(stats.startLabel, plotLeft, baselineY, textPaint)
            }
            textPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(stats.endLabel, plotRight, baselineY, textPaint)
        }

        // 末点：浅色卡用深色轮廓、深色卡用白色轮廓，保持与底色的对比
        val last = samples.last()
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawCircle(x(last.time), y(last.odd), d(3f), dot)
        dot.color = if (dark) android.graphics.Color.WHITE else TEXT_LIGHT
        dot.style = Paint.Style.STROKE
        dot.strokeWidth = d(1.4f)
        canvas.drawCircle(x(last.time), y(last.odd), d(3f), dot)
        if (plotBottom - plotTop >= textHeight * 2) {
            val valuePaint = Paint(textPaint).apply {
                color = palette.accentText
                isFakeBoldText = true
                textAlign = Paint.Align.RIGHT
            }
            val valueY = (y(last.odd) - d(6f)).coerceAtLeast(plotTop - metrics.ascent)
            canvas.drawText("%.1f".format(last.odd), plotRight, valueY, valuePaint)
        }
        return bmp
    }

    /** 勾选圆圈：未完成为描边圆环，完成为实底对勾（用于待办条子）。 */
    fun checkbox(context: Context, checked: Boolean, sizePx: Int): Bitmap? {
        if (sizePx <= 0) return null
        val palette = palette(context)
        val dark = palette.dark
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val d = { dp: Float -> dp * context.resources.displayMetrics.density }
        val c = sizePx / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (checked) {
            paint.color = palette.accent
            canvas.drawCircle(c, c, c - d(1f), paint)
            paint.color = android.graphics.Color.WHITE
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = d(2f)
            paint.strokeCap = Paint.Cap.ROUND
            val s = sizePx * 0.30f
            val path = Path().apply {
                moveTo(c - s * 0.6f, c + s * 0.05f)
                lineTo(c - s * 0.1f, c + s * 0.5f)
                lineTo(c + s * 0.7f, c - s * 0.5f)
            }
            canvas.drawPath(path, paint)
        } else {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = d(1.6f)
            paint.color = sub(dark).toArgb()
            canvas.drawCircle(c, c, c - d(1.5f), paint)
        }
        return bmp
    }

    fun dp2px(context: Context, dp: Int): Int = (dp * context.resources.displayMetrics.density).toInt()
}
