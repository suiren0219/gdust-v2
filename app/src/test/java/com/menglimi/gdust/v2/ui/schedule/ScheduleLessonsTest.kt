// Regression tests for GDUST's pure schedule slot/weekly detail adaptation.
package com.menglimi.gdust.v2.ui.schedule

import com.menglimi.gdust.v2.data.CourseBlock
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleLessonsTest {
    private fun lesson(
        name: String = "高等数学",
        week: Int = 1,
        day: Int = 1,
        start: Int = 1,
        end: Int = 2,
        room: String = "A101",
        teacher: String = "张老师",
        parity: Int = 0,
    ) = CourseBlock(week, day, start, end, name, room, teacher, "", parity)

    @Test
    fun displayRecoversMissingWeekAndDayFromActualDate() {
        val block = lesson(week = 0, day = 0).copy(date = "2026-09-16T00:00:00+08:00")
        val result = scheduleDisplayBlocks(listOf(block), LocalDate.of(2026, 9, 7))
        assertEquals(listOf(block.copy(week = 2, day = 3)), result)
        assertEquals(0, block.week)
        assertEquals(0, block.day)
    }

    @Test
    fun displayUsesActualDateWhenImportedPositionDisagrees() {
        val block = lesson(week = 9, day = 1).copy(date = "2026-09-09")
        val result = scheduleDisplayBlocks(listOf(block), LocalDate.of(2026, 9, 7))
        assertEquals(listOf(block.copy(week = 1, day = 3)), result)
    }

    @Test
    fun displayWithoutCalendarKeepsKnownWeekAndUsesDatedDayOnly() {
        val block = lesson(week = 7, day = 0).copy(date = "2026-09-13")
        assertEquals(listOf(block.copy(day = 7)), scheduleDisplayBlocks(listOf(block), null))
        assertTrue(scheduleDisplayBlocks(listOf(block.copy(week = 0)), null).isEmpty())
    }

    @Test
    fun displayWithoutUsableDatesKeepsValidImportedPositions() {
        val noDate = lesson(week = 3, day = 4)
        val invalidDate = lesson(week = 4, day = 5).copy(date = "2026-02-30")
        val blocks = listOf(noDate, invalidDate, noDate.copy(week = 0), noDate.copy(day = 8))
        assertEquals(listOf(noDate, invalidDate), scheduleDisplayBlocks(blocks, LocalDate.of(2026, 9, 7)))
        assertEquals(listOf(noDate, invalidDate), scheduleDisplayBlocks(blocks, null))
    }

    @Test
    fun displayRejectsUnplaceableDatesAndInvalidSectionSpans() {
        val beforeTerm = lesson().copy(date = "2026-09-06")
        val zeroSection = lesson(start = 0)
        val reversedSection = lesson(start = 4, end = 3)
        assertTrue(scheduleDisplayBlocks(listOf(beforeTerm, zeroSection, reversedSection), LocalDate.of(2026, 9, 7)).isEmpty())
    }

    @Test
    fun displayDeduplicatesAfterPositioningWithoutExpandingWeeksOrSections() {
        val block = lesson(week = 0, day = 0, start = 3, end = 6, parity = 1).copy(date = "2026-09-07")
        val positioned = block.copy(week = 1, day = 1)
        val result = scheduleDisplayBlocks(listOf(block, positioned, block), LocalDate.of(2026, 9, 7))
        assertEquals(listOf(positioned), result)
        assertEquals(listOf(1), aggregateCellLessons(result.single(), result).single().weeks)
    }

    @Test
    fun aggregateKeepsOnlyImportedWeeksAndDeduplicatesResponses() {
        val selected = lesson(week = 1, parity = 1)
        val later = lesson(week = 7, parity = 1)
        val result = aggregateCellLessons(selected, listOf(later, selected, later, selected))
        assertEquals(1, result.size)
        assertEquals(listOf(1, 7), result.single().weeks)
        assertEquals(1, result.single().startSection)
        assertEquals(2, result.single().endSection)
    }

    @Test
    fun sameNameWithDifferentRoomTeacherOrSpanRemainsSeparate() {
        val selected = lesson()
        val changedRoom = lesson(week = 2, room = "B202")
        val changedTeacher = lesson(week = 3, teacher = "李老师")
        val changedSpan = lesson(week = 4, start = 2, end = 3)
        val result = aggregateCellLessons(selected, listOf(selected, changedRoom, changedTeacher, changedSpan))
        assertEquals(4, result.size)
        assertTrue(result.any { it.room == "B202" && it.weeks == listOf(2) })
        assertTrue(result.any { it.teacher == "李老师" && it.weeks == listOf(3) })
        assertTrue(result.any { it.startSection == 2 && it.endSection == 3 && it.weeks == listOf(4) })
        assertFalse(result.any { it.startSection == 1 && it.endSection == 3 })
    }

    @Test
    fun aggregateExcludesOtherDaysAndNonOverlappingSlots() {
        val selected = lesson()
        val result = aggregateCellLessons(
            selected,
            listOf(selected, lesson(day = 2), lesson(start = 3, end = 4), lesson(week = 2, start = 5, end = 6)),
        )
        assertEquals(1, result.size)
        assertEquals(listOf(1), result.single().weeks)
    }

    @Test
    fun currentWeekConnectedOverlapsIncludeEveryHiddenLessonInDetails() {
        val first = lesson(name = "课程甲", start = 1, end = 2)
        val bridge = lesson(name = "课程乙", start = 2, end = 4)
        val last = lesson(name = "课程丙", start = 4, end = 5)
        val otherWeek = lesson(name = "课程丁", week = 3, start = 5, end = 6)
        val unrelated = lesson(name = "课程戊", start = 6, end = 7)
        val result = aggregateCellLessons(first, listOf(unrelated, otherWeek, last, first, bridge))
        assertEquals(listOf("课程甲", "课程乙", "课程丙", "课程丁"), result.map { it.name })
        assertEquals(listOf(3), result.last().weeks)
        assertEquals(5, result.last().startSection)
        assertEquals(6, result.last().endSection)
    }

    @Test
    fun anOverlapOnlyInAnotherWeekDoesNotPullInUnrelatedCurrentCourses() {
        val first = lesson(name = "课程甲", start = 1, end = 2)
        val otherWeekBridge = lesson(name = "课程乙", week = 2, start = 2, end = 4)
        val currentLater = lesson(name = "课程丙", start = 4, end = 5)
        val result = aggregateCellLessons(first, listOf(first, otherWeekBridge, currentLater))
        assertEquals(listOf("课程甲", "课程乙"), result.map { it.name })
    }

    @Test
    fun badgesMatchDetailsForRepeatedWeeksAndConnectedOverlaps() {
        val first = lesson()
        val repeat = first.copy(week = 3, date = "2026-09-21", weekParity = 1)
        val adjacent = lesson(start = 3, end = 4)
        val bridge = lesson(week = 2, start = 2, end = 3)
        val variants = listOf(first.copy(name = "物理"), first.copy(room = "B202"), first.copy(teacher = "李老师"))
        val cases = listOf(
            listOf(first, repeat, first, adjacent, first.copy(day = 2, name = "英语")),
            listOf(adjacent, first, bridge),
            listOf(adjacent, bridge.copy(week = 1), first, lesson(start = 4, end = 5)),
            listOf(first, lesson(start = 1, end = 6), adjacent, lesson(start = 5, end = 6)),
        ) + variants.map { listOf(first, it.copy(week = 2)) }
        for (blocks in cases) {
            val byDay = blocks.groupBy { it.day }
            for (block in blocks) {
                assertEquals(aggregateCellLessons(block, blocks).size > 1,
                    hasMultipleCellLessons(block, byDay.getValue(block.day)))
            }
        }
    }

    @Test
    fun badgesUseTheSamePositionedBlocksAsTheDetailSheet() {
        val start = LocalDate.of(2026, 9, 7)
        val monday = lesson(day = 5, week = 9).copy(date = "2026-09-07")
        val blocks = scheduleDisplayBlocks(listOf(
            monday, lesson(), lesson(day = 1, name = "无效", start = 0),
            lesson(day = 1, name = "英语").copy(date = "2026-09-08"),
            lesson(day = 6, name = "物理").copy(date = "2026-09-14"),
        ), start)
        val byDay = blocks.groupBy { it.day }
        val first = blocks.first()
        assertEquals(1, first.week)
        assertEquals(1, first.day)
        assertEquals(2, byDay.getValue(1).distinctBy { it.name }.size)
        for (block in blocks) {
            assertEquals(aggregateCellLessons(block, blocks).size > 1,
                hasMultipleCellLessons(block, byDay.getValue(block.day)))
        }
        assertFalse(hasMultipleCellLessons(byDay.getValue(2).single(), byDay.getValue(2)))
    }

    @Test
    fun badgeStopsAfterFirstDistinctOverlap() {
        val first = lesson()
        val blocks = object : AbstractList<CourseBlock>() {
            override val size = 1000
            override fun get(index: Int) = when (index) {
                0 -> first
                1 -> first.copy(room = "B202")
                else -> error("不应继续扫描后面的课程")
            }
        }
        assertTrue(hasMultipleCellLessons(first, blocks))
    }

    @Test
    fun groupingHandlesUnsortedAndTransitiveOverlapsButNotAdjacentSlots() {
        val first = lesson(name = "甲", start = 1, end = 2)
        val bridge = lesson(name = "乙", start = 2, end = 4)
        val last = lesson(name = "丙", start = 4, end = 5)
        val adjacent = lesson(name = "丁", start = 6, end = 7)
        assertEquals(
            listOf(listOf(first, bridge, last), listOf(adjacent)),
            groupOverlappingLessons(listOf(adjacent, last, first, bridge)),
        )
        assertTrue(groupOverlappingLessons(emptyList()).isEmpty())
    }

    @Test
    fun lanesShareOnlyExactSpansAndNeverChangeActualBlocks() {
        val first = lesson(name = "甲", start = 1, end = 2)
        val sameSlot = lesson(name = "乙", start = 1, end = 2)
        val overlap = lesson(name = "丙", start = 2, end = 4)
        val later = lesson(name = "丁", start = 4, end = 5)
        val blocks = listOf(later, overlap, sameSlot, first)
        val lanes = lessonLanes(blocks)
        assertEquals(2, lanes.size)
        assertEquals(blocks.toSet(), lanes.flatten().flatten().toSet())
        assertTrue(lanes.flatten().any { it.toSet() == setOf(first, sameSlot) })
        lanes.forEach { lane ->
            lane.zipWithNext().forEach { (a, b) -> assertTrue(a.first().endSection < b.first().startSection) }
            lane.forEach { slot -> assertEquals(1, slot.map { it.startSection to it.endSection }.distinct().size) }
        }
        assertTrue(lessonLanes(emptyList()).isEmpty())
    }

    @Test
    fun oneSectionCardKeepsLocationAndDropsTeacherBeforeLocation() {
        val layout = courseTextLayout(38f, 14.2f, 12f, showRoom = true, showTeacher = true)
        assertEquals(CourseTextLayout(nameLines = 1, roomLines = 1, teacherLines = 0), layout)
        val large = courseTextLayout(38f, 19.88f, 16.8f, showRoom = true, showTeacher = true)
        assertEquals(CourseTextLayout(nameLines = 1, roomLines = 0, teacherLines = 0), large)
    }

    @Test
    fun shortNamesLeaveRemainingSpaceForRoomAndTeacher() {
        val layout = courseTextLayout(92f, 14.2f, 12f, true, true, actualNameLines = 1)
        assertEquals(CourseTextLayout(nameLines = 4, roomLines = 3, teacherLines = 3), layout)
        val longName = courseTextLayout(92f, 14.2f, 12f, true, true, actualNameLines = 4)
        assertEquals(CourseTextLayout(nameLines = 4, roomLines = 1, teacherLines = 1), longName)
    }

    @Test
    fun scaledCourseTextStaysWithinItsReservedHeight() {
        for (height in listOf(32f, 38f, 48f, 80f, 92f, 112f)) {
            for (scale in listOf(0.7f, 0.85f, 1f, 1.15f, 1.3f, 1.4f, 2f)) {
                for (showRoom in listOf(false, true)) {
                    for (showTeacher in listOf(false, true)) {
                        val title = 14.2f * scale
                        val detail = 12f * scale
                        val layout = courseTextLayout(height, title, detail, showRoom, showTeacher)
                        val infoCount = listOf(layout.roomLines, layout.teacherLines).count { it > 0 }
                        val used = layout.nameLines * title + (layout.roomLines + layout.teacherLines) * detail + infoCount * 2f
                        assertTrue("height=$height scale=$scale room=$showRoom teacher=$showTeacher", used <= height + 0.001f)
                        if (!showRoom) assertEquals(0, layout.roomLines)
                        if (!showTeacher) assertEquals(0, layout.teacherLines)
                    }
                }
            }
        }
    }

    @Test
    fun weekLabelsRequireActualCompleteCoverageForEveryWeek() {
        assertEquals("每周", formatScheduleWeeks(listOf(4, 2, 1, 3, 3), allWeeks = 4))
        assertEquals("1–2 周、4 周", formatScheduleWeeks(listOf(1, 2, 2, 4), allWeeks = 4))
        assertEquals("2–5 周", formatScheduleWeeks(listOf(2, 3, 4, 5), allWeeks = 4))
        assertEquals("1 周、3 周、7 周", formatScheduleWeeks(listOf(7, 1, 3), allWeeks = 16))
        assertEquals("", formatScheduleWeeks(emptyList(), allWeeks = 16))
    }
}
