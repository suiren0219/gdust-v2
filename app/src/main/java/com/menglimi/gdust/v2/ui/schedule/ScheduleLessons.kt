// Schedule-only GDUST adaptation of the slot/detail model in NexioSchedule revision 28a99a3:
// ui-shared/src/portable/kotlin/com/haooz/chedule/ui/activities/classschedule/DayColumn.kt and
// ui-shared/src/commonMain/kotlin/com/haooz/chedule/ui/activities/classschedule/MainScheduleScreen.kt.
// Pure helpers retain actual imported weeks and section spans; they never expand week parity.
package com.menglimi.gdust.v2.ui.schedule

import com.menglimi.gdust.v2.data.CourseBlock
import java.time.LocalDate

/** 只定位已导入的课程；与今日页一样优先使用实际日期，不推断其他周的排课。 */
internal fun scheduleDisplayBlocks(blocks: List<CourseBlock>, termStart: LocalDate?): List<CourseBlock> =
    blocks.mapNotNull { block ->
        if (block.startSection < 1 || block.endSection < block.startSection) return@mapNotNull null
        val date = ScheduleTimes.parseDate(block.date)
        val week = if (date != null && termStart != null) ScheduleTimes.weekAt(termStart, date) else block.week
        val day = date?.dayOfWeek?.value ?: block.day
        if (week < 1 || day !in 1..7) return@mapNotNull null
        block.copy(week = week, day = day)
    }.distinct()

internal data class CourseTextLayout(val nameLines: Int, val roomLines: Int, val teacherLines: Int)

/** 先为地点和教师留一行，剩余高度给课名；空间不足时依次隐藏教师、地点。 */
internal fun courseTextLayout(
    height: Float,
    nameLine: Float,
    infoLine: Float,
    showRoom: Boolean,
    showTeacher: Boolean,
    actualNameLines: Int? = null,
): CourseTextLayout {
    val available = height.coerceAtLeast(0f)
    val titleLine = nameLine.coerceAtLeast(1f)
    val detailLine = infoLine.coerceAtLeast(1f)
    var room = if (showRoom) 1 else 0
    var teacher = if (showTeacher) 1 else 0
    if (available < titleLine + (room + teacher) * (detailLine + 2f)) teacher = 0
    if (available < titleLine + (room + teacher) * (detailLine + 2f)) room = 0
    val count = room + teacher
    val nameLines = ((available - count * (detailLine + 2f)) / titleLine).toInt().coerceAtLeast(1)
    val infoLines = if (count == 0) 0 else
        ((available - (actualNameLines ?: nameLines).coerceIn(1, nameLines) * titleLine - count * 2f) /
            (detailLine * count)).toInt().coerceAtLeast(1)
    return CourseTextLayout(nameLines, room * infoLines, teacher * infoLines)
}

internal data class CellLesson(
    val name: String,
    val room: String,
    val teacher: String,
    val startSection: Int,
    val endSection: Int,
    val weeks: List<Int>,
)

private fun sameCell(a: CourseBlock, b: CourseBlock): Boolean =
    a.day == b.day && a.startSection <= b.endSection && a.endSection >= b.startSection

/** selected 来自本学期课表。传递重叠链中第一个不同的课程必与原时段相交，角标无需构造详情。 */
internal fun hasMultipleCellLessons(selected: CourseBlock, dayBlocks: List<CourseBlock>): Boolean =
    dayBlocks.any { other ->
        sameCell(selected, other) && (selected.startSection != other.startSection ||
            selected.endSection != other.endSection || selected.name != other.name ||
            selected.room != other.room || selected.teacher != other.teacher)
    }

/** Input is a single day of a single week; adjacent, non-overlapping lessons stay separate. */
internal fun groupOverlappingLessons(blocks: List<CourseBlock>): List<List<CourseBlock>> {
    val groups = mutableListOf<MutableList<CourseBlock>>()
    var groupEnd = 0
    for (block in blocks.sortedBy { it.startSection }) {
        val last = groups.lastOrNull()
        if (last != null && block.startSection <= groupEnd) {
            last.add(block)
            groupEnd = maxOf(groupEnd, block.endSection)
        } else {
            groups.add(mutableListOf(block))
            groupEnd = block.endSection
        }
    }
    return groups
}

/** Exact slots share a card, partial overlaps share the day width without changing any span. */
internal fun lessonLanes(group: List<CourseBlock>): List<List<List<CourseBlock>>> {
    val slots = group.groupBy { it.startSection to it.endSection }.values.sortedBy { it.first().startSection }
    val lanes = mutableListOf<MutableList<List<CourseBlock>>>()
    slots.forEach { slot ->
        val lane = lanes.firstOrNull { it.last().first().endSection < slot.first().startSection }
        if (lane == null) lanes.add(mutableListOf(slot)) else lane.add(slot)
    }
    return lanes
}

internal fun aggregateCellLessons(selected: CourseBlock, blocks: List<CourseBlock>): List<CellLesson> {
    // Include the whole connected overlap group in this week, then all actual weeks at those slots.
    val currentGroup = groupOverlappingLessons(blocks.filter { it.week == selected.week && it.day == selected.day })
        .firstOrNull { selected in it } ?: listOf(selected)
    return blocks.filter { candidate -> currentGroup.any { sameCell(it, candidate) } }
        .groupBy { listOf(it.name, it.room, it.teacher, it.startSection, it.endSection) }
        .values.map { group ->
            val first = group.first()
            CellLesson(first.name, first.room, first.teacher, first.startSection, first.endSection, group.map { it.week }.distinct().sorted())
        }.sortedWith(compareBy<CellLesson> { it.startSection }.thenBy { it.name })
}

internal fun formatScheduleWeeks(weeks: List<Int>, allWeeks: Int): String {
    val sorted = weeks.distinct().sorted()
    if (sorted.isEmpty()) return ""
    if (sorted == (1..allWeeks).toList()) return "每周"
    val ranges = mutableListOf<String>()
    var first = sorted.first()
    var last = first
    fun flush() { ranges += if (first == last) "$first 周" else "$first–$last 周" }
    sorted.drop(1).forEach { week ->
        if (week != last + 1) { flush(); first = week }
        last = week
    }
    flush()
    return ranges.joinToString("、")
}
