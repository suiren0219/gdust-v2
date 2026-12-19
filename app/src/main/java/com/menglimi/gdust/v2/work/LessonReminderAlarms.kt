// SPDX-License-Identifier: AGPL-3.0-only
package com.menglimi.gdust.v2.work

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.menglimi.gdust.v2.data.CalendarInfo
import com.menglimi.gdust.v2.data.CourseBlock
import com.menglimi.gdust.v2.data.Store
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * 课程提醒的精确闹钟调度：从本机课表算出下一个待提醒时刻，用 `setExactAndAllowWhileIdle`
 * 定一个闹钟；触发后发通知并顺带排下一个。旧版 15 分钟轮询只在兜底心跳里保留（6 小时一次）。
 */
object LessonReminderAlarms {

    internal const val ACTION_FIRE = "com.menglimi.gdust.v2.LESSON_REMINDER_FIRE"
    internal const val ACTION_TODO_FIRE = "com.menglimi.gdust.v2.TODO_REMINDER_FIRE"
    internal const val EXTRA_TODO_ID = "todo_id"
    internal const val EXTRA_TRIGGER_AT = "todo_trigger_at"
    internal const val WORK_FALLBACK = "gdust_lesson_reminder_fallback"
    private const val WORK_LEGACY = "gdust_lesson_reminder"
    private const val REQ_CODE = 7717
    private const val REQ_CODE_TODO = 7718
    private val statusFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

    /** 精确闹钟是否可用（Android 12+ 可被用户在系统设置里撤销）。 */
    fun canScheduleExact(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    /** 打开系统「闹钟和提醒」授权页。 */
    fun openExactAlarmSettings(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || canScheduleExact(ctx)) return
        runCatching {
            ctx.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(android.net.Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    /** 重新计算并重排下一个闹钟；课表/设置变化、开机、时间变更、闹钟触发后都调用。 */
    fun reschedule(ctx: Context, store: Store) {
        LessonNotificationExpiry.reschedule(ctx, store)
        val alarm = ctx.getSystemService(AlarmManager::class.java)
        val pi = pendingIntent(ctx)
        alarm.cancel(pi)
        if (!store.reminderEnabled || !notificationAllowed(ctx)) return

        val cal = store.loadCalendar() ?: return
        val blocks = store.loadBlocks()
        if (blocks.isEmpty()) return
        val next = nextEvent(store, cal, blocks, System.currentTimeMillis()) ?: return
        scheduleAlarm(alarm, ctx, next.atMillis, pi)
    }

    private fun scheduleAlarm(alarm: AlarmManager, ctx: Context, atMillis: Long, pi: PendingIntent) {
        runCatching {
            if (canScheduleExact(ctx)) {
                try {
                    alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
                } catch (_: SecurityException) {
                    // 精确闹钟权限发生 TOCTOU 撤销时退化为非精确闹钟，避免丢失唤醒。
                    alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
                }
            } else {
                // 用户撤销精确权限：退化为非精确闹钟，6h 兜底 Worker 仍会补齐
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            }
        }
    }

    /** 重排时先消费到点提醒，再排未来闹钟；共用发送锁，避免并发重发或失败后的即时唤醒循环。 */
    fun rescheduleTodo(ctx: Context, store: Store): Unit = synchronized(TodoReminder.dispatchLock) {
        val alarm = ctx.getSystemService(AlarmManager::class.java)
        val nowMillis = System.currentTimeMillis()
        if (store.todoReminderEnabled && notificationAllowed(ctx)) {
            TodoReminder.fireDue(ctx, store, nowMillis = nowMillis)
        }
        // 发出后重读去重键，不能把本轮 dueNow 再排成一个立即触发的闹钟。
        val existingKeys = store.remindedTodoKeys
        val plan = planTodoReminders(
            todos = store.loadTodos(),
            enabled = store.todoReminderEnabled,
            leadMinutes = store.todoReminderLead,
            onlyDatedTypes = store.todoReminderOnlyDatedTypes,
            remindedKeys = existingKeys,
            nowMillis = nowMillis,
        )
        if (plan.activeKeys != existingKeys) {
            store.remindedTodoKeys = plan.activeKeys
        }
        if (!store.todoReminderEnabled || !notificationAllowed(ctx)) {
            alarm.cancel(todoPendingIntent(ctx))
            return@synchronized
        }
        scheduleFallback(ctx)
        val next = plan.nextAlarm
        if (next == null) {
            alarm.cancel(todoPendingIntent(ctx))
            return@synchronized
        }
        val (todo, triggerAt) = next
        val pi = todoPendingIntent(ctx, todoId = todo.id, triggerAt = triggerAt)
        alarm.cancel(pi)
        scheduleAlarm(alarm, ctx, triggerAt, pi)
    }

    /** 未来 48 小时内最早的一条提醒（已发过的 key 不再排）。 */
    internal fun nextEvent(
        store: Store,
        cal: CalendarInfo,
        blocks: List<CourseBlock>,
        nowMillis: Long,
    ): ReminderEvent? {
        val sentKeys = store.recentLessonReminderKeys
        val rules = ReminderRules(
            termStart = (store.termStartDate.takeIf { it.isNotBlank() } ?: cal.startDate)
                .let { com.menglimi.gdust.v2.ui.schedule.ScheduleTimes.parseDate(it) },
            calendarWeek = cal.week,
            leadMinutes = store.reminderLead,
            inClassEnabled = store.inClassReminder,
            inClassLeadMinutes = store.inClassLead,
            nextDayEnabled = store.nextDayReminder,
            nextDayHour = store.nextDayHour,
        )
        return planReminders(blocks, rules, nowMillis)
            .firstOrNull { it.atMillis > nowMillis && it.key !in sentKeys }
    }

    /** 处理一条到期提醒；返回 true 表示确实发了通知。 */
    internal fun fire(ctx: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val store = Store(ctx)
        if (!store.reminderEnabled || !notificationAllowed(ctx)) return false
        val cal = store.loadCalendar() ?: return false
        val blocks = store.loadBlocks()
        if (blocks.isEmpty()) return false
        val sentKeys = store.recentLessonReminderKeys
        // 放宽到 ±10 分钟：非精确模式/系统延迟也能命中；同刻多条冲突事件逐条补发，不丢第二条。
        val dueEvents = planReminders(
            blocks,
            ReminderRules(
                termStart = (store.termStartDate.takeIf { it.isNotBlank() } ?: cal.startDate)
                    .let { com.menglimi.gdust.v2.ui.schedule.ScheduleTimes.parseDate(it) },
                calendarWeek = cal.week,
                leadMinutes = store.reminderLead,
                inClassEnabled = store.inClassReminder,
                inClassLeadMinutes = store.inClassLead,
                nextDayEnabled = store.nextDayReminder,
                nextDayHour = store.nextDayHour,
            ),
            nowMillis,
        ).filter {
            it.key !in sentKeys && kotlin.math.abs(it.atMillis - nowMillis) <= 10 * 60_000L
        }
        if (dueEvents.isEmpty()) return false
        var updatedKeys = sentKeys
        for (event in dueEvents) {
            LessonReminderWorker.emit(ctx, store, event)
            updatedKeys = updatedKeys + event.key
        }
        store.recentLessonReminderKeys = updatedKeys
        return true
    }

    /** 兜底：精确闹钟被系统砍掉时，最多 6 小时补一次。 */
    fun scheduleFallback(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        wm.cancelUniqueWork(WORK_LEGACY) // 清掉 v7 及以前的 15 分钟周期轮询
        wm.enqueueUniquePeriodicWork(
            WORK_FALLBACK, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<LessonReminderFallbackWorker>(6, TimeUnit.HOURS).build(),
        )
    }

    fun cancelFallback(ctx: Context) {
        val store = Store(ctx)
        if (!store.reminderEnabled && !store.todoReminderEnabled &&
            !ClassDndAlarms.isEnabled(ctx) && !ClassDndAlarms.hasPendingSession(ctx)
        ) WorkManager.getInstance(ctx).cancelUniqueWork(WORK_FALLBACK)
    }

    private fun notificationAllowed(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun pendingIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, REQ_CODE,
        Intent(ctx, LessonReminderReceiver::class.java).setAction(ACTION_FIRE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun todoPendingIntent(
        ctx: Context,
        todoId: Long? = null,
        triggerAt: Long = 0L,
    ): PendingIntent = PendingIntent.getBroadcast(
        ctx, REQ_CODE_TODO,
        Intent(ctx, LessonReminderReceiver::class.java)
            .setAction(ACTION_TODO_FIRE)
            .apply {
                if (todoId != null) putExtra(EXTRA_TODO_ID, todoId)
                if (triggerAt > 0L) putExtra(EXTRA_TRIGGER_AT, triggerAt)
            },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** 供设置页显示诊断。 */
    fun status(ctx: Context, store: Store): String = buildString {
        append(if (canScheduleExact(ctx)) "精确闹钟已授权" else "精确闹钟未授权")
        val next = store.loadCalendar()?.let { cal ->
            nextEvent(store, cal, store.loadBlocks(), System.currentTimeMillis())
        }
        if (next != null) {
            val formatted = Instant.ofEpochMilli(next.atMillis)
                .atZone(ZoneId.systemDefault())
                .format(statusFormatter)
            append(" · 下次 $formatted")
        }
    }
}

/** 静态广播：闹钟到期 + 开机/时间变更后重排。 */
class LessonReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            LessonReminderAlarms.ACTION_FIRE -> {
                LessonReminderAlarms.fire(ctx)
                LessonReminderAlarms.reschedule(ctx, Store(ctx))
            }
            LessonReminderAlarms.ACTION_TODO_FIRE -> {
                // 以最新待办/提前量和真实时钟重算；旧广播目标不能越过触发时刻或迟到宽限。
                LessonReminderAlarms.rescheduleTodo(ctx, Store(ctx))
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                val store = Store(ctx)
                LessonReminderAlarms.reschedule(ctx, store)
                LessonReminderAlarms.rescheduleTodo(ctx, store)
                ClassDndAlarms.reschedule(ctx, store)
            }
        }
    }
}

/** 6 小时兜底：补发到期提醒 + 重排精确闹钟链。 */
class LessonReminderFallbackWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val store = Store(applicationContext)
        if (store.reminderEnabled) {
            LessonReminderAlarms.fire(applicationContext)
            LessonReminderAlarms.reschedule(applicationContext, store)
        } else {
            LessonNotificationExpiry.reschedule(applicationContext, store)
        }
        if (store.todoReminderEnabled) {
            LessonReminderAlarms.rescheduleTodo(applicationContext, store)
        }
        ClassDndAlarms.reschedule(applicationContext, store)
        return Result.success()
    }
}
