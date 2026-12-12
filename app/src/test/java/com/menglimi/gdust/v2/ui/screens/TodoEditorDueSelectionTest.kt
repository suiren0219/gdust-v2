package com.menglimi.gdust.v2.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class TodoEditorDueSelectionTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 12, 12)
    private val original = Instant.parse("2026-12-13T09:45:37.628Z").toEpochMilli()

    @Test
    fun titleOnlyEditPreservesImportedSecondsAndMilliseconds() {
        val selection = TodoEditorDueSelection.fromDueAt(original, zone, today)

        assertEquals(original, selection.dueAt)
        assertEquals(TodoDuePreset.CUSTOM, selection.preset)
        assertEquals(LocalDateTime.of(2026, 12, 13, 17, 45, 37, 628_000_000), selection.customDateTime)
    }

    @Test
    fun expandingCustomPickerDoesNotChangeExistingDeadline() {
        val selection = TodoEditorDueSelection.fromDueAt(original, zone, today)

        assertSame(selection, selection.selectPreset(TodoDuePreset.CUSTOM, zone, today))
        assertEquals(original, selection.selectPreset(TodoDuePreset.CUSTOM, zone, today).dueAt)
    }

    @Test
    fun unchangedWheelMinuteDoesNotDiscardHiddenPrecision() {
        val selection = TodoEditorDueSelection.fromDueAt(original, zone, today)
        val displayedMinute = selection.customDateTime.withSecond(0).withNano(0)

        assertSame(selection, selection.selectCustomDateTime(displayedMinute, zone))
    }

    @Test
    fun changingWheelCommitsTheChosenMinute() {
        val selection = TodoEditorDueSelection.fromDueAt(original, zone, today)
        val changed = selection.selectCustomDateTime(selection.customDateTime.plusMinutes(1), zone)
        val expected = LocalDateTime.of(2026, 12, 13, 17, 46)

        assertEquals(expected.atZone(zone).toInstant().toEpochMilli(), changed.dueAt)
        assertEquals(expected, changed.customDateTime)
        assertEquals(TodoDuePreset.CUSTOM, changed.preset)
    }

    @Test
    fun explicitPresetSelectionIsResolvedOnceAtSelectionTime() {
        val selection = TodoEditorDueSelection.fromDueAt(original, zone, today)
        val tomorrow = selection.selectPreset(TodoDuePreset.TOMORROW, zone, today)
        val expected = today.plusDays(1).atTime(23, 59)

        assertEquals(expected.atZone(zone).toInstant().toEpochMilli(), tomorrow.dueAt)
        assertEquals(expected, tomorrow.customDateTime)
        // 展开滚轮发生在跨午夜之后，也不重新以“明天”计算。
        assertEquals(tomorrow.dueAt, tomorrow.selectPreset(TodoDuePreset.CUSTOM, zone, today.plusDays(1)).dueAt)
        assertEquals(
            today.plusDays(1).atTime(23, 59).atZone(zone).toInstant().toEpochMilli(),
            selection.selectPreset(TodoDuePreset.THIS_SUNDAY, zone, today).dueAt,
        )
    }

    @Test
    fun removingDeadlineAndCreatingUndatedTodoKeepZero() {
        val selection = TodoEditorDueSelection.fromDueAt(original, zone, today)
        val cleared = selection.selectPreset(TodoDuePreset.NONE, zone, today)
        val newTodo = TodoEditorDueSelection.fromDueAt(0L, zone, today)

        assertEquals(0L, cleared.dueAt)
        assertEquals(TodoDuePreset.NONE, cleared.preset)
        assertEquals(0L, newTodo.dueAt)
        assertEquals(today.atTime(23, 59), newTodo.customDateTime)
        assertEquals(
            today.atTime(23, 59).atZone(zone).toInstant().toEpochMilli(),
            newTodo.selectPreset(TodoDuePreset.CUSTOM, zone, today).dueAt,
        )
    }

    @Test
    fun untouchedDeadlineKeepsLaterOffsetDuringDaylightSavingOverlap() {
        val overlapZone = ZoneId.of("Europe/Berlin")
        // 02:30 在这天出现两次；重新从 LocalDateTime 计算会选到更早的偏移。
        val laterOffset = Instant.parse("2026-10-25T01:30:45.987Z").toEpochMilli()
        val selection = TodoEditorDueSelection.fromDueAt(laterOffset, overlapZone, today)

        assertEquals(laterOffset, selection.dueAt)
        assertEquals(laterOffset, selection.selectPreset(TodoDuePreset.CUSTOM, overlapZone, today).dueAt)
        assertEquals(
            laterOffset,
            selection.selectCustomDateTime(selection.customDateTime.withSecond(0).withNano(0), overlapZone).dueAt,
        )
    }
}
