package com.menglimi.gdust.v2.work

import com.menglimi.gdust.v2.data.Todo
import com.menglimi.gdust.v2.data.TodoKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoReminderPlannerTest {

    private val minute = 60_000L
    private val now = 1_765_000_000_000L

    @Test
    fun overdueTodoADoesNotHijackTodoBReminder() {
        val todoA = Todo(1L, "旧作业 A", done = false, kind = TodoKind.HOMEWORK, dueAt = now - 30 * minute)
        val todoB = Todo(2L, "新作业 B", done = false, kind = TodoKind.HOMEWORK, dueAt = now + 60 * minute)

        val plan = planTodoReminders(
            todos = listOf(todoA, todoB),
            enabled = true,
            leadMinutes = 60,
            onlyDatedTypes = true,
            remindedKeys = emptySet(),
            nowMillis = now,
        )

        assertEquals(listOf(todoB.id), plan.dueNow.map { it.id })
        assertNull(plan.nextAlarm)
    }

    @Test
    fun simultaneousDueTodosAllFireWithoutDroppingPeers() {
        val due = now + 30 * minute
        val b = Todo(10L, "高数作业", done = false, kind = TodoKind.HOMEWORK, dueAt = due)
        val c = Todo(11L, "英语测验", done = false, kind = TodoKind.EXAM, dueAt = due)

        val plan = planTodoReminders(
            todos = listOf(c, b),
            enabled = true,
            leadMinutes = 30,
            onlyDatedTypes = true,
            remindedKeys = emptySet(),
            nowMillis = now,
        )

        assertEquals(listOf(10L, 11L), plan.dueNow.map { it.id })
        assertTrue(TodoReminder.notificationTagFor(10L) != TodoReminder.notificationTagFor(11L))
    }

    @Test
    fun earlyWakeupAndRepeatedRescheduleKeepOriginalTrigger() {
        val todo = Todo(21L, "提前 30 秒唤醒的作业", done = false, kind = TodoKind.HOMEWORK, dueAt = now + 60 * minute + 30_000L)
        val triggerAt = todo.dueAt - 60 * minute

        for (currentTime in listOf(now, now + 29_999L)) {
            val plan = plan(listOf(todo), leadMinutes = 60, nowMillis = currentTime)
            assertTrue("未来触发项不能提前发送", plan.dueNow.isEmpty())
            assertEquals(todo to triggerAt, plan.nextAlarm)
        }

        val due = plan(listOf(todo), leadMinutes = 60, nowMillis = triggerAt)
        assertEquals(listOf(todo), due.dueNow)
        assertNull(due.nextAlarm)

        val sent = plan(
            listOf(todo), leadMinutes = 60, nowMillis = triggerAt,
            remindedKeys = setOf(todoReminderKey(todo, 60)),
        )
        assertTrue(sent.dueNow.isEmpty())
        assertNull("已发送条目不能重入立即闹钟", sent.nextAlarm)
    }

    @Test
    fun remindedKeyPreventsDuplicateAndReschedulingOnDueChangeReenables() {
        val original = Todo(31L, "实验报告", done = false, kind = TodoKind.HOMEWORK, dueAt = now + 60 * minute)
        val key = todoReminderKey(original, 60)

        val blocked = planTodoReminders(
            todos = listOf(original),
            enabled = true,
            leadMinutes = 60,
            onlyDatedTypes = true,
            remindedKeys = setOf(key),
            nowMillis = now,
        )
        assertTrue(blocked.dueNow.isEmpty())
        assertNull(blocked.nextAlarm)

        val postponed = original.copy(dueAt = now + 180 * minute)
        val replanned = planTodoReminders(
            todos = listOf(postponed),
            enabled = true,
            leadMinutes = 60,
            onlyDatedTypes = true,
            remindedKeys = setOf(key),
            nowMillis = now,
        )
        assertTrue(replanned.dueNow.isEmpty())
        assertEquals(postponed.id, replanned.nextAlarm?.first?.id)
        assertEquals(postponed.dueAt - 60 * minute, replanned.nextAlarm?.second)
        assertTrue("改期后旧键应自动裁剪", key !in replanned.activeKeys)
    }

    @Test
    fun respectsDisabledSwitchAndOnlyDatedTypesFilter() {
        val general = Todo(41L, "买充电线", done = false, kind = TodoKind.GENERAL, dueAt = now + 60 * minute)
        val homework = Todo(42L, "程序设计作业", done = false, kind = TodoKind.HOMEWORK, dueAt = now + 120 * minute)

        val disabled = planTodoReminders(
            todos = listOf(general, homework),
            enabled = false,
            leadMinutes = 60,
            onlyDatedTypes = false,
            remindedKeys = emptySet(),
            nowMillis = now,
        )
        assertTrue(disabled.dueNow.isEmpty())
        assertNull(disabled.nextAlarm)

        val onlyAcademic = planTodoReminders(
            todos = listOf(general, homework),
            enabled = true,
            leadMinutes = 60,
            onlyDatedTypes = true,
            remindedKeys = emptySet(),
            nowMillis = now,
        )
        assertTrue(onlyAcademic.dueNow.isEmpty())
        assertEquals(homework.id, onlyAcademic.nextAlarm?.first?.id)

        val allTypes = planTodoReminders(
            todos = listOf(general, homework),
            enabled = true,
            leadMinutes = 60,
            onlyDatedTypes = false,
            remindedKeys = emptySet(),
            nowMillis = now,
        )
        assertEquals(listOf(general.id), allTypes.dueNow.map { it.id })
        assertEquals(homework.id, allTypes.nextAlarm?.first?.id)
    }

    @Test
    fun prunesStaleKeysForCompletedAndDeletedTodos() {
        val active = Todo(51L, "进行中作业", done = false, kind = TodoKind.HOMEWORK, dueAt = now + 180 * minute)
        val done = Todo(52L, "已完成作业", done = true, kind = TodoKind.HOMEWORK, dueAt = now + 180 * minute)
        val activeKey = todoReminderKey(active, 60)
        val doneKey = todoReminderKey(done, 60)
        val deletedKey = "999:${now + 180 * minute}:60"

        val plan = planTodoReminders(
            todos = listOf(active, done),
            enabled = true,
            leadMinutes = 60,
            onlyDatedTypes = true,
            remindedKeys = setOf(activeKey, doneKey, deletedKey),
            nowMillis = now,
        )

        assertEquals(setOf(activeKey), plan.activeKeys)
    }

    @Test
    fun zeroLeadFiresAtDeadlineAndDeduplicates() {
        val todo = Todo(61L, "准时作业", false, TodoKind.HOMEWORK, dueAt = now)
        val due = plan(listOf(todo), leadMinutes = 0)
        assertEquals(listOf(todo), due.dueNow)
        assertNull(due.nextAlarm)

        val sent = plan(listOf(todo), leadMinutes = 0, remindedKeys = setOf(todoReminderKey(todo, 0)))
        assertTrue(sent.dueNow.isEmpty())
        assertNull(sent.nextAlarm)
    }

    @Test
    fun zeroLeadAcceptsLateGraceBoundaryButRejectsExpired() {
        val todo = Todo(62L, "迟到作业", false, TodoKind.HOMEWORK, dueAt = now)
        for (delay in listOf(1L, 30_000L, 10 * minute)) {
            assertEquals(listOf(todo), plan(listOf(todo), leadMinutes = 0, nowMillis = now + delay).dueNow)
        }
        val expired = plan(listOf(todo), leadMinutes = 0, nowMillis = now + 10 * minute + 1L)
        assertTrue(expired.dueNow.isEmpty())
        assertNull(expired.nextAlarm)
    }

    @Test
    fun explicitGraceIsMeasuredFromTriggerInsteadOfDeadline() {
        val todo = Todo(63L, "提前提醒", false, TodoKind.EXAM, dueAt = now + minute)
        assertEquals(listOf(todo), plan(listOf(todo), leadMinutes = 1, nowMillis = now + 90_000L, graceMillis = 90_000L).dueNow)
        assertTrue(plan(listOf(todo), leadMinutes = 1, nowMillis = now + 90_001L, graceMillis = 90_000L).dueNow.isEmpty())
        assertTrue(plan(listOf(todo), leadMinutes = 1, nowMillis = now + 1L, graceMillis = 0L).dueNow.isEmpty())
        assertEquals(listOf(todo), plan(listOf(todo), leadMinutes = 1, graceMillis = 0L).dueNow)
    }

    @Test
    fun rescheduleSeparatesCurrentDueFromNearFutureAndAdvancesAfterSend() {
        val due = Todo(64L, "当前到点", false, TodoKind.HOMEWORK, dueAt = now + 60 * minute)
        val near = Todo(65L, "30秒后", false, TodoKind.HOMEWORK, dueAt = now + 60 * minute + 30_000L)
        val later = Todo(66L, "更晚", false, TodoKind.EXAM, dueAt = now + 120 * minute)
        val todos = listOf(later, near, due)
        val initial = plan(todos, leadMinutes = 60)
        assertEquals(listOf(due), initial.dueNow)
        assertEquals(near to (now + 30_000L), initial.nextAlarm)

        val afterSend = plan(todos, leadMinutes = 60, remindedKeys = setOf(todoReminderKey(due, 60)))
        assertTrue(afterSend.dueNow.isEmpty())
        assertEquals(near to (now + 30_000L), afterSend.nextAlarm)

        val atNear = plan(todos, leadMinutes = 60, nowMillis = now + 30_000L, remindedKeys = setOf(todoReminderKey(due, 60)))
        assertEquals(listOf(near), atNear.dueNow)
        assertEquals(later to (now + 60 * minute), atNear.nextAlarm)
    }

    @Test
    fun fullLongNotificationTagsAvoidModuloAndIntTruncationCollisions() {
        val ids = listOf(10L, 910L, 10L + (1L shl 32), Long.MAX_VALUE, Long.MIN_VALUE)
        val identities = ids.map { TodoReminder.notificationTagFor(it) to TodoReminder.NOTIFICATION_ID }
        assertEquals(ids.size, identities.toSet().size)
        for ((id, identity) in ids.zip(identities)) {
            assertEquals("gdust_todo:$id", identity.first)
            assertEquals(4100, identity.second)
            assertEquals(identity.first, TodoReminder.notificationTagFor(id))
        }
    }

    private fun plan(
        todos: List<Todo>,
        leadMinutes: Int,
        nowMillis: Long = now,
        remindedKeys: Set<String> = emptySet(),
        graceMillis: Long = 10 * minute,
    ): TodoReminderPlan = planTodoReminders(
        todos = todos,
        enabled = true,
        leadMinutes = leadMinutes,
        onlyDatedTypes = true,
        remindedKeys = remindedKeys,
        nowMillis = nowMillis,
        graceMillis = graceMillis,
    )
}
