package com.menglimi.gdust.v2.widget

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.menglimi.gdust.v2.data.CourseBlock
import com.menglimi.gdust.v2.data.Todo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
            assertTrue(WidgetStyle.contrastRatio(WidgetStyle.sub(dark).toArgb(), WidgetStyle.statusBackground(dark, false)) >= 4.5)
        }
    }
}
