package com.menglimi.gdust.v2.ui.schedule

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.menglimi.gdust.v2.data.CourseBlock
import com.menglimi.gdust.v2.ui.AppMaterialStyle
import com.menglimi.gdust.v2.ui.CardTextColorMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** 广科作息（第 1 节 08:30 起，共 10 节；额外节次保留刻度，不编造时间）。 */
object ScheduleTimes {
    val slots = listOf(
        "08:30" to "09:15",
        "09:20" to "10:05",
        "10:25" to "11:10",
        "11:15" to "12:00",
        "14:40" to "15:25",
        "15:30" to "16:15",
        "16:30" to "17:15",
        "17:20" to "18:05",
        "19:30" to "20:15",
        "20:20" to "21:05",
    )
    const val TOTAL_SECTIONS = 12
    val dayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    private val times = slots.map { (start, end) -> LocalTime.parse(start) to LocalTime.parse(end) }

    data class SectionPosition(val section: Int, val progress: Float)

    enum class LessonTimeStatus { PAST, ONGOING, UPCOMING, UNKNOWN }

    fun start(s: Int) = slots.getOrNull(s - 1)?.first.orEmpty()
    fun end(s: Int) = slots.getOrNull(s - 1)?.second.orEmpty()

    /** 半开区间：下课整分钟起不再标记“进行中”。 */
    fun currentSection(now: LocalTime): Int? =
        times.indexOfFirst { (start, end) -> !now.isBefore(start) && now.isBefore(end) }
            .takeIf { it >= 0 }?.plus(1)

    fun sectionProgress(section: Int, now: LocalTime): Float? {
        val (start, end) = times.getOrNull(section - 1) ?: return null
        if (now.isBefore(start) || !now.isBefore(end)) return null
        return (now.toSecondOfDay() - start.toSecondOfDay()).toFloat() /
            (end.toSecondOfDay() - start.toSecondOfDay())
    }

    /** 当前时间在作息表中的位置；课间不伪造正在上课的位置。 */
    fun sectionPosition(now: LocalTime): SectionPosition? {
        val section = currentSection(now) ?: return null
        val progress = sectionProgress(section, now) ?: return null
        return SectionPosition(section, progress)
    }

    fun parseDate(value: String?): LocalDate? {
        val text = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        // Keep the date stated by the portal; an offset must not shift a class into another day.
        return runCatching {
            if (text.length == 10) LocalDate.parse(text)
            else {
                // The portal also emits SQL-style yyyy-MM-dd HH:mm:ss values.
                val iso = if (text.getOrNull(10) == ' ') text.replaceRange(10, 11, "T") else text
                LocalDate.from(DateTimeFormatter.ISO_DATE_TIME.parse(iso))
            }
        }.getOrNull()
    }

    fun dateAt(termStart: LocalDate?, week: Int, day: Int): LocalDate? =
        if (week > 0 && day in 1..7) termStart?.plusDays((week - 1L) * 7 + day - 1L) else null

    fun weekAt(termStart: LocalDate, date: LocalDate): Int =
        Math.floorDiv(ChronoUnit.DAYS.between(termStart, date), 7L).toInt() + 1

    /** 实际排课日期优先；只有未提供日期时才使用校历。 */
    fun lessonDate(block: CourseBlock, termStart: LocalDate?): LocalDate? =
        if (block.date.isBlank()) dateAt(termStart, block.week, block.day) else parseDate(block.date)

    fun isOngoing(block: CourseBlock, termStart: LocalDate?, now: LocalDateTime): Boolean =
        timeStatus(block, termStart, now) == LessonTimeStatus.ONGOING

    fun isPast(block: CourseBlock, termStart: LocalDate?, now: LocalDateTime): Boolean =
        timeStatus(block, termStart, now) == LessonTimeStatus.PAST

    /** 卡片着色、进行中提示与小组件共用完整日期状态。 */
    fun timeStatus(block: CourseBlock, termStart: LocalDate?, now: LocalDateTime): LessonTimeStatus {
        val date = lessonDate(block, termStart) ?: return LessonTimeStatus.UNKNOWN
        if (date.isBefore(now.toLocalDate())) return LessonTimeStatus.PAST
        if (date.isAfter(now.toLocalDate())) return LessonTimeStatus.UPCOMING
        if (times.getOrNull(block.startSection - 1) == null || times.getOrNull(block.endSection - 1) == null) {
            return LessonTimeStatus.UNKNOWN
        }
        val time = now.toLocalTime()
        val segments = segments(block.startSection, block.endSection)
        if (segments.isEmpty()) return LessonTimeStatus.UNKNOWN
        if (segments.any { segment ->
                val start = times[segment.first - 1].first
                val end = times[segment.last - 1].second
                !time.isBefore(start) && time.isBefore(end)
            }) return LessonTimeStatus.ONGOING
        val finalEnd = times[segments.last().last - 1].second
        return if (!time.isBefore(finalEnd)) LessonTimeStatus.PAST else LessonTimeStatus.UPCOMING
    }

    /** Adapted from Nexio DayColumn.kt: courses crossing break dividers are separate visual segments. */
    fun segments(start: Int, end: Int): List<IntRange> = buildList {
        if (start < 1 || end < start) return@buildList
        var first = start
        for (boundary in listOf(4, 8)) {
            if (first <= boundary && boundary < end) {
                add(first..boundary)
                first = boundary + 1
            }
        }
        if (first <= end) add(first..end)
    }
}

/**
 * Adapted from NexioSchedule revision 28a99a3:
 * core/src/commonMain/kotlin/com/haooz/chedule/data/model/Course.kt (11 course colors),
 * ui-shared/src/portable/kotlin/com/haooz/chedule/ui/activities/classschedule/CourseCard.kt,
 * and ui-shared/src/portable/kotlin/com/haooz/chedule/ui/theme/ScheduleColors.kt
 * (0.12 surface alpha, wallpaper tint adjustment, 0.74 monochrome text).
 * Course names supply stable colors because GDUST CourseBlock has no colorRes field.
 */
object CourseColors {
    private val palette = listOf(
        0xFF4CAF50, 0xFF2196F3, 0xFFFF9800, 0xFFF44336, 0xFFE6B422,
        0xFFE91E63, 0xFF00BCD4, 0xFF3F51B5, 0xFFAB47BC, 0xFF009688, 0xFF673AB7,
    )

    fun tint(name: String): Color {
        val index = Math.floorMod(name.sumOf { it.code }, palette.size)
        return Color(palette[index])
    }

    @Suppress("UNUSED_PARAMETER")
    fun bg(name: String, isDark: Boolean): Color = tint(name).copy(alpha = 0.12f)

    fun text(name: String, isDark: Boolean, onWallpaper: Boolean, monochrome: Boolean): Color {
        val neutral = if (isDark) Color.White else Color.Black
        if (monochrome) return neutral.copy(alpha = 0.74f)
        return lerp(tint(name), neutral, if (onWallpaper) 0.36f else 0.2f)
    }

    internal fun watercolor(name: String, isDark: Boolean, isPast: Boolean): Color {
        val pigment = lerp(tint(name), if (isDark) Color.White else Color.Gray, if (isPast) 0.75f else 0.25f)
        return pigment.copy(alpha = if (isPast) 0.03f else if (isDark) 0.10f else 0.08f)
    }

    data class Surface(val background: Color, val text: Color) {
        fun overlayAlpha(materialAlpha: Float): Float {
            val alpha = background.copy(alpha = materialAlpha.coerceIn(0f, 1f)).alpha
            // sRGB 的两层 alpha 都会量化到 8 位，向上保留一档，避免合成后低于可读下限。
            return if (alpha >= 1f) 0f else
                ((background.alpha - alpha) / (1f - alpha) + 1f / 255f).coerceIn(0f, 1f)
        }
    }

    /** 原版 12% 课程色；壁纸上保留透色，同时以黑白端点约束整块文字的对比度。 */
    fun surface(name: String, isDark: Boolean, base: Color, onWallpaper: Boolean, isPast: Boolean = false): Surface =
        surface(name, isDark, base, onWallpaper, isPast, AppMaterialStyle.SOFT, CardTextColorMode.COLORFUL)

    /**
     * 按课表卡片外观分流底色与前景；旧重载保留给既有调用方和历史数据测试。
     * 所有分支最后仍通过黑白极端背景做 4.5:1 对比度护栏。
     */
    fun surface(
        name: String,
        isDark: Boolean,
        base: Color,
        onWallpaper: Boolean,
        isPast: Boolean = false,
        style: AppMaterialStyle = AppMaterialStyle.SOFT,
        textColorMode: CardTextColorMode = CardTextColorMode.COLORFUL,
    ): Surface {
        val neutral = if (isDark) Color.White else Color.Black
        val courseTint = tint(name)
        val tintAlpha = when (style) {
            AppMaterialStyle.TINTED_GLASS -> 0.18f
            AppMaterialStyle.CRYSTAL_RIM -> 0.10f
            AppMaterialStyle.PAPER_FLAT -> if (isDark) 0.10f else 0.08f
            else -> 0.12f
        }
        val tintColor = if (isPast) neutral.copy(alpha = 0.06f) else courseTint.copy(alpha = tintAlpha)
        val fill = if (style == AppMaterialStyle.PAPER_FLAT) {
            val paper = if (isDark) Color(0xFF23211E) else Color(0xFFFAF6EE)
            tintColor.compositeOver(paper)
        } else {
            tintColor.compositeOver(base.copy(alpha = 1f))
        }
        val preferred = if (textColorMode == CardTextColorMode.SOLID || isPast) {
            neutral.copy(alpha = 1f)
        } else {
            text(name, isDark, onWallpaper, monochrome = false).copy(alpha = 1f)
        }
        var alpha = when (style) {
            AppMaterialStyle.PAPER_FLAT -> 1f
            AppMaterialStyle.CRYSTAL_RIM -> if (onWallpaper) 0.44f else 1f
            AppMaterialStyle.LIQUID -> if (onWallpaper) 0.56f else 1f
            AppMaterialStyle.TINTED_GLASS -> if (onWallpaper) 0.62f else 1f
            else -> if (onWallpaper) 0.78f else 1f
        }
        val watercolor = watercolor(name, isDark, isPast)
        fun backgrounds(): List<Color> {
            val surfaces = listOf(Color.Black, Color.White).map { fill.copy(alpha = alpha).compositeOver(it) }
            // 彩玻正文下的渐变从透明到最浓晕染，连同完全实底的降级路径一起保护。
            return if (style == AppMaterialStyle.TINTED_GLASS) {
                val bases = surfaces + fill
                bases + bases.map { watercolor.compositeOver(it) }
            } else surfaces
        }
        // 极端自定义底色也有同一可读前景，不能只对主题底色做一次检查。
        while (backgrounds().any { contrast(neutral, it) < 4.5f } && alpha < 1f) {
            alpha = (alpha + 0.02f).coerceAtMost(1f)
        }
        val surfaces = backgrounds()
        val target = if (surfaces.minOf { contrast(Color.Black, it) } >= surfaces.minOf { contrast(Color.White, it) })
            Color.Black else Color.White
        var foreground = preferred
        for (step in 0..20) {
            foreground = lerp(preferred, target, step / 20f)
            if (surfaces.all { contrast(foreground, it) >= 4.5f }) break
        }
        return Surface(fill.copy(alpha = alpha), foreground)
    }

    private fun contrast(text: Color, background: Color): Float {
        val a = text.compositeOver(background).luminance()
        val b = background.luminance()
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }
}
