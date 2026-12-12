package com.menglimi.gdust.v2.widget

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.menglimi.gdust.v2.data.CourseBlock
import com.menglimi.gdust.v2.data.Todo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** 直接覆盖渲染调用的课表、电量、待办预算；字宽注入以免依赖 Android Paint。 */
class WidgetLayoutBudgetTest {
    private fun measure(width: Int, height: Int, scale: Float): WidgetMeasure {
        val layout = WidgetPresentation.layout(width.dp, height.dp, scale)
        return WidgetMeasure(layout.contentWidth, layout.contentHeight, layout.fontScale) { text, sp, _ ->
            text.sumOf { if (it.code > 127) 1.0 else if (it == '.') 0.3 else 0.62 }.toFloat() * sp * scale
        }
    }

    private val lesson = CourseBlock(1, 1, 1, 2, "高等数学", "A301", "老师", "2026-11-09")

    @Test
    fun longScheduleUsesRealStackedWidthAndFitsMultipleLessons() {
        val measure = measure(96, 340, 1f)
        val course = scheduleCourseLayout(measure, lesson, "08:30" to "10:05")
        assertTrue(course.stacked)
        assertEquals(68f, course.textWidth, 0.01f)
        val plan = scheduleListPlan(measure, measure.line(14f) + measure.line(12f), measure.line(11f) + 4f,
            List(5) { course.minimumHeight })
        assertTrue(plan.count >= 2)
        assertTrue(plan.rowHeight >= course.minimumHeight)
        assertTrue(plan.count * plan.rowHeight + (plan.count - 1) * 8f +
            measure.line(14f) + measure.line(12f) + 8f + measure.line(11f) + 4f <= measure.height + 0.01f)
        val empty = scheduleListPlan(measure, 20f, 0f, emptyList())
        assertEquals(0, empty.count)
        assertEquals(1, scheduleListPlan(measure, 20f, 0f, listOf(course.minimumHeight)).count)
    }

    @Test
    fun hiddenTimeColumnDoesNotConsumeNameWidth() {
        val measure = measure(250, 110, 2f)
        val course = scheduleCourseLayout(measure, lesson, "08:30" to "10:05")
        assertTrue(course.stacked)
        assertEquals(measure.width - course.padding * 2f, course.textWidth, 0.01f)
    }

    @Test
    fun powerKeepsExactValueAndUnitWithinEveryDeclaredVerticalSize() {
        listOf(57 to 110, 57 to 250, 96 to 340, 130 to 110, 180 to 180, 250 to 110, 340 to 170).forEach { (width, height) ->
            listOf(1f, 1.3f, 2f).forEach { scale ->
                val measure = measure(width, height, scale)
                listOf("正常", "未绑定", "旧读数", "待核实", "偏低").forEach { status ->
                    listOf("46.8", "19.9", "0.1", "--", "1234.5").forEach { value ->
                        val content = PowerContent(value, status, "主校区1栋101", "更新于 12-12 10:30", status == "偏低", value != "--")
                        val pill = powerPill(content, measure, measure.width)
                        val plan = powerVerticalPlan(content, measure, pill)
                        assertEquals(value, plan.metric.text.replace("\n", ""))
                        assertTrue(plan.metric.sizeSp >= WidgetStyle.Type.caption)
                        assertTrue("${width}x$height scale=$scale status=$status value=$value: $plan", plan.usedHeight <= measure.height + 0.01f)
                        val unitWidth = if (plan.inlineUnit) measure.textWidth("度", 12f) + 4f else 0f
                        plan.metric.text.lines().forEach {
                            assertTrue(measure.textWidth(it, plan.metric.sizeSp, true) <= measure.width - unitWidth + 0.01f)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun extremeNarrowPowerDropsPillBeforeLosingNumberOrUnit() {
        val measure = measure(57, 110, 2f)
        val content = PowerContent("19.9", "未绑定", "未绑定宿舍", "点击前往绑定", false, false)
        val plan = powerVerticalPlan(content, measure, powerPill(content, measure, measure.width))
        assertFalse(plan.showStatus)
        assertFalse(plan.inlineUnit)
        assertTrue(plan.usedHeight <= measure.height)
        assertEquals("19.9", plan.metric.text.replace("\n", ""))
    }

    @Test
    fun todoDueWrapsAndFitsTheActualFocusBudget() {
        val item = WidgetPresentation.WidgetTodo(Todo(1, "完成 Introduction to Computer Science 作业", false, course = "计算机科学基础"), "今天 23:59", true)
        listOf(57 to 110, 57 to 250, 96 to 340, 130 to 110, 180 to 180).forEach { (width, height) ->
            listOf(1f, 1.3f, 2f).forEach { scale ->
                val measure = measure(width, height, scale)
                val plan = todoFocusPlan(item, measure, 14f)
                assertTrue("${width}x$height scale=$scale: $plan", plan.usedHeight <= measure.height + 0.01f)
                if (plan.showDue) {
                    assertEquals("逾期 · 今天 23:59", plan.due.replace("\n", ""))
                    plan.due.lines().forEach { assertTrue(measure.textWidth(it, 12f, true) <= measure.width + 0.01f) }
                }
            }
        }
        val measure = measure(96, 340, 1f)
        assertTrue(todoFocusPlan(item, measure, 14f).showDue)
    }

    @Test
    fun scheduleNeverAllocatesAPartialFirstCardAndFocusFitsEverySize() {
        val date = LocalDate.of(2026, 11, 9)
        val data = WidgetData(18, WidgetData.Scope.TODAY_ALL, date, listOf(lesson), 19.9, "宿舍",
            termStart = date, now = LocalDateTime.of(date, java.time.LocalTime.of(8, 0)))
        listOf(57 to 110, 57 to 250, 96 to 192, 96 to 340, 130 to 110, 180 to 180, 250 to 110, 340 to 170).forEach { (width, height) ->
            listOf(1f, 1.3f, 2f).forEach { scale ->
                val measure = measure(width, height, scale)
                listOf(lesson, lesson.copy(name = "Introduction to Computer Science 实验课程", room = "第一教学楼 A301")).forEach { course ->
                    val snapshot = data.copy(lessons = listOf(course, course), scheduleStale = true)
                    val heading = scheduleHeading(snapshot, measure, list = true)
                    val minimum = scheduleCourseLayout(measure, course, "08:30" to "10:05").minimumHeight
                    val list = scheduleListPlan(measure, heading.height, 0f, List(5) { minimum })
                    if (list.count > 0) {
                        assertTrue(list.rowHeight >= minimum)
                        assertTrue(heading.height + 8f + list.rowHeight * list.count + (list.count - 1) * 8f <= measure.height + 0.01f)
                    }
                    val focus = scheduleFocusPlan(snapshot, measure)
                    assertTrue("${width}x$height scale=$scale: $focus", focus.usedHeight <= measure.height + 0.01f)
                    assertTrue(focus.nameLines >= 1)
                    val empty = scheduleFocusPlan(snapshot.copy(lessons = emptyList()), measure)
                    assertTrue(empty.bodyHeight >= measure.line(WidgetStyle.Type.body))
                }
            }
        }
        val short = measure(250, 110, 2f)
        assertEquals(0, scheduleListPlan(short, 40f, 0f, listOf(100f)).count)
        val narrow = measure(57, 250, 2f)
        val heading = scheduleHeading(data, narrow, list = true)
        assertTrue(heading.height >= narrow.line(14f) * 2 + narrow.line(12f))
    }

    @Test
    fun powerRowsKeepNumberUnitAndPillInsideShortCards() {
        listOf(150 to 72, 250 to 72, 340 to 74, 420 to 90).forEach { (width, height) ->
            listOf(1f, 1.3f, 2f).forEach { scale ->
                val measure = measure(width, height, scale)
                listOf("正常", "未绑定", "旧读数", "待核实", "偏低").forEach { status ->
                    listOf("19.9", "1234.5", "--").forEach { value ->
                        val content = PowerContent(value, status, "宿舍", "更新于 12-12 10:30", status == "偏低", value != "--")
                        val pill = powerPill(content, measure, measure.width / 3f)
                        val plan = powerRowPlan(content, measure, pill)
                        assertEquals(value, plan.metric.text.replace("\n", ""))
                        assertTrue("${width}x$height scale=$scale: $plan", plan.usedHeight <= measure.height + 0.01f)
                        plan.metric.text.lines().forEach {
                            assertTrue(measure.textWidth(it, plan.metric.sizeSp, true) <= plan.numberWidth + 0.01f)
                        }
                        val reserved = measure.textWidth("度", 12f) + 4f +
                            (if (plan.showStatus) pill.width + 8f else 0f) +
                            (if (plan.infoWidth > 0f) plan.infoWidth + 8f else 0f)
                        assertTrue(plan.numberWidth + reserved <= measure.width + 0.01f)
                        if (plan.showStatus) assertTrue(pill.height <= measure.height)
                    }
                }
            }
        }
    }

    @Test
    fun narrowNumbersUseFullLinesAndPreserveSurrogatePairs() {
        val measure = measure(57, 110, 2f)
        listOf("19.9", "1234.5").forEach { value ->
            val metric = measure.number(value, measure.width, measure.height - measure.line(12f))
            assertEquals(value, metric.text.replace("\n", ""))
            assertTrue(measure.line(metric.sizeSp) * metric.text.lines().size + measure.line(12f) <= measure.height + 0.01f)
        }
        val text = "实验😀课程"
        val wrapped = measure.wrap(text, 14f)
        assertEquals(text, wrapped.replace("\n", ""))
        assertFalse(wrapped.contains("\uD83D\n\uDE00"))
    }

    @Test
    fun todoFocusAndRowsReserveCompleteHeaderAndEmptyStateLines() {
        val item = WidgetPresentation.WidgetTodo(Todo(1, "完成很长的课程作业与实验报告", false, course = "计算机基础"), "今天 23:59", true)
        listOf(57 to 110, 57 to 250, 96 to 192, 130 to 110, 180 to 180, 250 to 110, 340 to 170).forEach { (width, height) ->
            listOf(1f, 1.3f, 2f).forEach { scale ->
                val measure = measure(width, height, scale)
                listOf(item, null).forEach { nearest ->
                    val titleSize = if (WidgetPresentation.shapeOf(width.dp, height.dp) == WidgetPresentation.Shape.MEDIUM) 17f else 14f
                    val plan = todoFocusPlan(nearest, measure, titleSize)
                    assertTrue("${width}x$height scale=$scale: $plan", plan.usedHeight <= measure.height + 0.01f)
                }
            }
        }
        listOf(150 to 72, 250 to 72, 340 to 74).forEach { (width, height) ->
            listOf(1f, 1.3f, 2f).forEach { scale ->
                val measure = measure(width, height, scale)
                listOf(item, null).forEach { nearest ->
                    val plan = todoRowPlan(nearest, measure)
                    assertTrue(plan.usedHeight <= measure.height + 0.01f)
                    plan.name.lines().forEach { assertTrue(measure.textWidth(it, 14f, nearest != null) <= plan.textWidth + 0.01f) }
                }
            }
        }
    }

    @Test
    fun allTextAndStatusColorsPassOnActualOpaqueSurfaces() {
        listOf(false, true).forEach { dark ->
            val surfaces = listOf(WidgetStyle.background(dark), WidgetStyle.card(dark), WidgetStyle.item(dark),
                if (dark) WidgetStyle.POWER_CARD_DARK else WidgetStyle.CARD_LIGHT)
            surfaces.forEach { background ->
                listOf(WidgetStyle.text(dark), WidgetStyle.sub(dark), WidgetStyle.muted(dark)).forEach {
                    assertTrue(WidgetStyle.contrastRatio(it.toArgb(), background) >= 4.5)
                }
                assertTrue(WidgetStyle.contrastRatio(WidgetStyle.accentText(dark), background) >= 4.5)
                assertTrue(WidgetStyle.contrastRatio(WidgetStyle.dangerText(dark), background) >= 4.5)
            }
            listOf(false, true).forEach { low ->
                val background = WidgetStyle.statusBackground(dark, low)
                assertEquals(255, background ushr 24)
                val foreground = if (low) WidgetStyle.dangerText(dark) else WidgetStyle.accentText(dark)
                assertTrue(WidgetStyle.contrastRatio(foreground, background) >= 4.5)
            }
            val active = WidgetStyle.statusBackground(dark, false)
            listOf(WidgetStyle.text(dark), WidgetStyle.sub(dark)).forEach {
                assertTrue(WidgetStyle.contrastRatio(it.toArgb(), active) >= 4.5)
            }
            assertTrue(WidgetStyle.contrastRatio(WidgetStyle.sub(dark).toArgb(), WidgetStyle.statusBackground(dark, false)) >= 4.5)
        }
    }
}
