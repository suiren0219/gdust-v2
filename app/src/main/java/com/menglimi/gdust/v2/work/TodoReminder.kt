package com.menglimi.gdust.v2.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.menglimi.gdust.v2.MainActivity
import com.menglimi.gdust.v2.data.AppActivityLog
import com.menglimi.gdust.v2.data.Store
import com.menglimi.gdust.v2.data.Todo
import com.menglimi.gdust.v2.data.TodoKind
import com.menglimi.gdust.v2.widget.WidgetOpenRequest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException

/**
 * 纯 JVM 可测的待办提醒规划结果：
 * - [dueNow]：当前时刻应立即发出的到期提醒（已去重、未超迟到宽限、按触发优先级排序）；
 * - [nextAlarm]：下一次精确闹钟目标 `(待办, 触发时刻)`，仅包含尚未到达的未来触发时刻；
 * - [activeKeys]：按当前未完成且未删待办裁剪后的有效已提醒键集合。
 */
data class TodoReminderPlan(
    val dueNow: List<Todo>,
    val nextAlarm: Pair<Todo, Long>?,
    val activeKeys: Set<String>,
)

internal fun todoReminderKey(todo: Todo, leadMinutes: Int): String =
    "${todo.id}:${todo.dueAt}:$leadMinutes"

internal fun planTodoReminders(
    todos: List<Todo>,
    enabled: Boolean,
    leadMinutes: Int,
    onlyDatedTypes: Boolean,
    remindedKeys: Set<String>,
    nowMillis: Long,
    graceMillis: Long = 10 * 60_000L,
): TodoReminderPlan {
    val safeLead = leadMinutes.coerceAtLeast(0)
    val safeGrace = graceMillis.coerceAtLeast(0L)
    val validKeys = todos.asSequence()
        .filter { !it.done && it.dueAt > 0L }
        .map { todoReminderKey(it, safeLead) }
        .toSet()
    val activeKeys = remindedKeys.filterTo(LinkedHashSet()) { it in validKeys }
    if (!enabled) {
        return TodoReminderPlan(dueNow = emptyList(), nextAlarm = null, activeKeys = activeKeys)
    }

    val leadMs = safeLead * 60_000L
    val eligible = todos.filter { t ->
        !t.done && t.dueAt > 0L && (!onlyDatedTypes || t.kind != TodoKind.GENERAL)
    }
    val dueNow = eligible
        .filter { todo ->
            val key = todoReminderKey(todo, safeLead)
            if (key in activeKeys) return@filter false
            val triggerAt = todo.dueAt - leadMs
            // 宽限相对实际触发时刻计算；准时模式允许到点及小幅迟到，绝不提前发送。
            triggerAt <= nowMillis && nowMillis - triggerAt <= safeGrace
        }
        .sortedWith(compareBy<Todo>({ it.dueAt - leadMs }, { it.dueAt }, { it.id }))

    val dueNowIds = dueNow.mapTo(HashSet()) { it.id }
    val nextAlarm = eligible
        .asSequence()
        .filter { todo ->
            todo.id !in dueNowIds && todoReminderKey(todo, safeLead) !in activeKeys
        }
        .map { todo -> todo to (todo.dueAt - leadMs) }
        .filter { (_, triggerAt) -> triggerAt > nowMillis }
        .minWithOrNull(compareBy<Pair<Todo, Long>>({ it.second }, { it.first.dueAt }, { it.first.id }))

    return TodoReminderPlan(
        dueNow = dueNow,
        nextAlarm = nextAlarm,
        activeKeys = activeKeys,
    )
}

/** 待办到期提醒：独立渠道、独立开关、独立去重键，复用精确闹钟链。 */
object TodoReminder {

    const val CHANNEL = "gdust_todo_reminder"
    internal const val NOTIFICATION_ID = 4100
    private const val TEST_NOTIFICATION_ID = 41
    internal val dispatchLock = Any()
    private val dueFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

    internal fun notificationTagFor(todoId: Long): String = "gdust_todo:$todoId"

    /** 未来最早一条需要提醒的待办（复用统一规划器，不跳过临近触发条目）。 */
    internal fun next(store: Store, nowMillis: Long): Todo? =
        planTodoReminders(
            todos = store.loadTodos(),
            enabled = store.todoReminderEnabled,
            leadMinutes = store.todoReminderLead,
            onlyDatedTypes = store.todoReminderOnlyDatedTypes,
            remindedKeys = store.remindedTodoKeys,
            nowMillis = nowMillis,
        ).nextAlarm?.first

    /** 下一次提醒时刻（epoch ms）；没有则 null。 */
    internal fun nextAt(store: Store, nowMillis: Long): Long? =
        planTodoReminders(
            todos = store.loadTodos(),
            enabled = store.todoReminderEnabled,
            leadMinutes = store.todoReminderLead,
            onlyDatedTypes = store.todoReminderOnlyDatedTypes,
            remindedKeys = store.remindedTodoKeys,
            nowMillis = nowMillis,
        ).nextAlarm?.second

    /**
     * 闹钟广播与 6h 兜底 Worker 唯一真实触发入口：
     * 绝不构造示例作业；逐条以完整 Long tag + 固定 ID 发送，点击通过 [WidgetOpenRequest] 直达待办并高亮，
     * 每条发出后立即记录去重键并裁剪陈旧键；与重排共用锁，防止 Worker/广播并发重复发送。
     */
    fun fireDue(
        ctx: Context,
        store: Store,
        nowMillis: Long = System.currentTimeMillis(),
    ): Int = synchronized(dispatchLock) {
        if (!store.todoReminderEnabled || !hasNotificationPermission(ctx)) return@synchronized 0
        val leadMinutes = store.todoReminderLead.coerceAtLeast(0)
        val existingKeys = store.remindedTodoKeys
        val plan = planTodoReminders(
            todos = store.loadTodos(),
            enabled = true,
            leadMinutes = leadMinutes,
            onlyDatedTypes = store.todoReminderOnlyDatedTypes,
            remindedKeys = existingKeys,
            nowMillis = nowMillis,
        )
        val updatedKeys = plan.activeKeys.toMutableSet()
        if (plan.dueNow.isEmpty()) {
            if (plan.activeKeys != existingKeys) {
                store.remindedTodoKeys = plan.activeKeys
            }
            return@synchronized 0
        }

        var sent = 0
        for (todo in plan.dueNow) {
            val submitted = postNotification(
                ctx = ctx,
                notificationId = NOTIFICATION_ID,
                notificationTag = notificationTagFor(todo.id),
                todo = todo,
                leadMinutes = leadMinutes,
                nowMillis = nowMillis,
                includeTodoId = true,
            )
            if (submitted) {
                sent++
                updatedKeys += todoReminderKey(todo, leadMinutes)
                store.remindedTodoKeys = updatedKeys
            }
        }
        if (sent == 0 && plan.activeKeys != existingKeys) {
            store.remindedTodoKeys = plan.activeKeys
        }
        sent
    }

    /** 兼容旧调用签名：直接委托 [fireDue]，绝不生成示例假通知。 */
    fun fire(ctx: Context, store: Store): Int = fireDue(ctx, store)

    /** 专供设置页「测试提醒」按钮调用：构造示例作业并提交测试通知，返回是否成功提交。 */
    fun sendTest(ctx: Context): Boolean {
        if (!hasNotificationPermission(ctx)) {
            logActivity("DISABLED")
            return false
        }
        val nowMillis = System.currentTimeMillis()
        val leadMinutes = Store(ctx).todoReminderLead.coerceAtLeast(0)
        val sample = Todo(
            id = 0L,
            text = "示例作业：点击查看待办列表",
            done = false,
            kind = TodoKind.HOMEWORK,
            course = "测试课程",
            dueAt = nowMillis + leadMinutes.coerceAtLeast(1) * 60_000L,
            source = "test",
        )
        return postNotification(
            ctx = ctx,
            notificationId = TEST_NOTIFICATION_ID,
            todo = sample,
            leadMinutes = leadMinutes,
            nowMillis = nowMillis,
            includeTodoId = false,
            requireEnabledChannel = true,
        )
    }

    private fun hasNotificationPermission(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                ctx,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    private fun postNotification(
        ctx: Context,
        notificationId: Int,
        todo: Todo,
        leadMinutes: Int,
        nowMillis: Long,
        includeTodoId: Boolean,
        requireEnabledChannel: Boolean = false,
        notificationTag: String? = null,
    ): Boolean {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "待办提醒", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "作业、考试与自定义待办的到期提醒" },
        )
        val openIntent = Intent(ctx, MainActivity::class.java)
            .setAction(WidgetOpenRequest.ACTION)
            .setData(
                Uri.Builder()
                    .scheme("gdust-todo-reminder")
                    .authority("open")
                    .appendPath("3")
                    .apply { if (includeTodoId && todo.id > 0L) appendPath(todo.id.toString()) }
                    .build(),
            )
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(WidgetOpenRequest.EXTRA_TAB, 3)
            .apply {
                if (includeTodoId && todo.id > 0L) {
                    putExtra(WidgetOpenRequest.EXTRA_TODO_ID, todo.id)
                }
            }
        val pi = PendingIntent.getActivity(
            ctx,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val kindLabel = when (todo.kind) {
            TodoKind.EXAM -> "考试"
            TodoKind.HOMEWORK -> "作业"
            TodoKind.GENERAL -> "待办"
        }
        val leadLabel = formatLeadLabel(todo.dueAt, nowMillis, leadMinutes)
        val dueText = todo.dueAt.takeIf { it > 0L }?.let { formatDueTime(it) }
        val courseLabel = todo.course.ifBlank { "待办" }
        val bigText = buildString {
            append(todo.text)
            append('\n')
            if (todo.course.isNotBlank()) append(todo.course).append(" · ")
            if (dueText != null) append("截止 ").append(dueText).append(" · ")
            append(leadLabel)
        }
        val blocked = runCatching {
            !nm.areNotificationsEnabled() ||
                nm.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
        }.getOrDefault(false)
        return try {
            nm.notify(
                notificationTag,
                notificationId,
                NotificationCompat.Builder(ctx, CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_popup_reminder)
                    .setContentTitle("${kindLabel}提醒 · $courseLabel")
                    .setContentText("${todo.text} · $leadLabel")
                    .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build(),
            )
            logActivity(if (blocked) "DISABLED" else "SUCCESS")
            if (requireEnabledChannel) !blocked else true
        } catch (error: CancellationException) {
            throw error
        } catch (error: SecurityException) {
            logActivity("DISABLED")
            runCatching { AppActivityLog.failure("NOTICE", "TODO_NOTICE", error) }
            false
        } catch (error: Exception) {
            runCatching { AppActivityLog.failure("NOTICE", "TODO_NOTICE", error) }
            false
        }
    }

    private fun formatLeadLabel(dueAt: Long, nowMillis: Long, leadMinutes: Int): String {
        if (dueAt <= 0L) {
            return when {
                leadMinutes >= 1440 -> "明天到期"
                leadMinutes <= 0 -> "即将到期"
                else -> "$leadMinutes 分钟后到期"
            }
        }
        if (dueAt <= nowMillis) return if (dueAt == nowMillis) "现在到期" else "已到期"
        val remainingMin = ((dueAt - nowMillis + 59_999L) / 60_000L).coerceAtLeast(1L)
        return when {
            remainingMin >= 1440L -> "${remainingMin / 1440L} 天后到期"
            remainingMin >= 60L -> {
                val hours = remainingMin / 60L
                val mins = remainingMin % 60L
                if (mins == 0L) "${hours} 小时后到期" else "${hours} 小时 ${mins} 分钟后到期"
            }
            else -> "${remainingMin} 分钟后到期"
        }
    }

    private fun formatDueTime(dueAt: Long): String =
        Instant.ofEpochMilli(dueAt).atZone(ZoneId.systemDefault()).format(dueFormatter)

    private fun logActivity(outcome: String) {
        runCatching { AppActivityLog.record("NOTICE", "TODO_NOTICE", outcome) }
    }
}
