package com.menglimi.gdust.v2.ui.screens

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerWeekUsageTest {
    @Test
    fun datedRecordsAreSortedAndLimitedToLatestSevenDays() {
        val result = preparePowerWeekUsage(
            listOf(
                "2026-11-30" to 3.0,
                "2026-11-22" to 8.0,
                "2026-11-24" to 2.0,
                "2026-11-29" to 1.0,
                "2026-11-23" to 7.0,
                "2026-11-28" to 0.0,
                "2026-11-25" to 4.0,
                "2026-11-26" to 5.0,
                "2026-11-27" to 6.0,
            ),
            readingDate = LocalDate.of(2026, 11, 30),
        )

        assertTrue(result.orderedByDate)
        assertEquals(
            listOf("2026-11-24", "2026-11-25", "2026-11-26", "2026-11-27", "2026-11-28", "2026-11-29", "2026-11-30"),
            result.days.map { it.sourceLabel },
        )
        assertEquals(0.0, result.days[4].kwh, 0.0)
    }

    @Test
    fun monthDayRecordsUseReadingDateForYearRolloverWithoutChangingLabels() {
        val result = preparePowerWeekUsage(
            listOf("12/30" to 1.0, "1/1" to 2.0, "12/31" to 3.0),
            readingDate = LocalDate.of(2027, 1, 2),
        )

        assertTrue(result.orderedByDate)
        assertEquals(listOf("12/30", "12/31", "1/1"), result.days.map { it.sourceLabel })
        assertEquals(listOf("12/30", "12/31", "1/1"), result.days.map { it.axisLabel })
    }

    @Test
    fun duplicateDatesKeepLastValidValueAndInvalidLaterValueCannotEraseIt() {
        val result = preparePowerWeekUsage(
            listOf(
                "2026-11-29" to 1.5,
                "2026/11/29" to 2.5,
                "2026-11-29" to Double.NaN,
                "2026-11-30" to 0.0,
            ),
            readingDate = LocalDate.of(2026, 11, 30),
        )

        assertEquals(listOf("2026/11/29", "2026-11-30"), result.days.map { it.sourceLabel })
        assertEquals(listOf(2.5, 0.0), result.days.map { it.kwh })
    }

    @Test
    fun invalidValuesAndDatesAreDroppedRatherThanConvertedToZero() {
        val result = preparePowerWeekUsage(
            listOf(
                "2026-02-30" to 2.0,
                "2026-11-28" to -1.0,
                "2026-11-29" to Double.POSITIVE_INFINITY,
                "2026-11-30" to 0.0,
            ),
            readingDate = LocalDate.of(2026, 11, 30),
        )

        assertEquals(1, result.days.size)
        assertEquals("2026-11-30", result.days.single().sourceLabel)
        assertEquals(0.0, result.days.single().kwh, 0.0)
    }

    @Test
    fun weekdayLabelsRetainSchoolOrderAndSourceSemantics() {
        val result = preparePowerWeekUsage(
            listOf("星期三" to 1.0, "一" to 0.0, "周日" to 2.0, "星期二" to 3.0),
            readingDate = LocalDate.of(2026, 11, 30),
        )

        assertFalse(result.orderedByDate)
        assertEquals(listOf("星期三", "一", "周日", "星期二"), result.days.map { it.sourceLabel })
        assertEquals(listOf("周三", "周一", "周日", "周二"), result.days.map { it.axisLabel })
        assertTrue(result.days[1].contentDescription.contains("kWh"))
        assertEquals("0", result.days[1].valueLabel)
    }

    @Test
    fun missingWeekdaysRemainMissingAndOnlySevenEntriesAreShown() {
        val result = preparePowerWeekUsage((1..9).map { "星期${"一二三四五六日"[(it - 1) % 7]}" to it.toDouble() })

        assertEquals(7, result.days.size)
        assertEquals(listOf("星期三", "星期四", "星期五", "星期六", "星期日", "星期一", "星期二"), result.days.map { it.sourceLabel })
        assertFalse(result.days.any { it.kwh == 0.0 })
    }

    @Test
    fun labelsKeepSmallValuesReadableAndAccessibilityRetainsExactValue() {
        val result = preparePowerWeekUsage(listOf("周一" to 0.001, "周二" to 1.235, "周三" to 10_000.0))

        assertEquals(listOf("<0.01", "1.24", "1.00E+4"), result.days.map { it.valueLabel })
        assertTrue(result.days[0].contentDescription.contains("0.001 kWh"))
        assertTrue(result.days[1].contentDescription.contains("1.235 kWh"))
        assertTrue(result.days[2].contentDescription.contains("10000 kWh"))
    }

    @Test
    fun veryLargeFiniteValuesKeepChartProportionsFinite() {
        val result = preparePowerWeekUsage(listOf("周一" to Double.MAX_VALUE, "周二" to Double.MAX_VALUE / 2))

        assertEquals(1f, result.days[0].heightFraction(Double.MAX_VALUE), 0f)
        assertEquals(0.5f, result.days[1].heightFraction(Double.MAX_VALUE), 0f)
        assertTrue(result.days.all { it.valueLabel.length <= 10 })
    }

    @Test
    fun missingDatesStayAbsentWithinTheSevenDayWindow() {
        val result = preparePowerWeekUsage(
            listOf("2026-11-30" to 0.0, "2026-11-24" to 2.0, "2026-11-23" to 3.0),
            readingDate = LocalDate.of(2026, 11, 30),
        )

        assertTrue(result.orderedByDate)
        assertEquals(listOf("11/24", "11/30"), result.days.map { it.axisLabel })
        assertEquals(listOf(2.0, 0.0), result.days.map { it.kwh })
    }

    @Test
    fun noValidRecordsProducesAnEmptyChartWithoutInventedDays() {
        val result = preparePowerWeekUsage(listOf("未知日期" to 2.0, "周一" to Double.NaN, "周二" to -1.0))

        assertTrue(result.days.isEmpty())
        assertFalse(result.orderedByDate)
    }

    @Test
    fun zeroOnlyChartHasFiniteZeroHeightFractionsAndAccurateLabels() {
        val result = preparePowerWeekUsage(listOf("2026-11-30" to 0.0), LocalDate.of(2026, 11, 30))

        assertEquals(0f, result.days.single().heightFraction(0.0), 0f)
        assertEquals("0", result.days.single().valueLabel)
        assertTrue(result.days.single().contentDescription.contains("0 kWh"))
    }
}
