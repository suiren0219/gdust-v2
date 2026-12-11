package com.menglimi.gdust.v2.data

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Parcel
import android.provider.CalendarContract
import com.menglimi.gdust.v2.ui.schedule.ScheduleTimes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.ZoneId

sealed interface CalendarSyncResult {
    data class Success(
        val count: Int,
        val courseCount: Int,
        val todoCount: Int,
        val skippedTodoCount: Int,
    ) : CalendarSyncResult {
        val message: String get() = buildString {
            if (count == 0) append("已清空本应用专用日历中的旧条目。")
            else append("已替换本应用专用日历：$courseCount 节课程、$todoCount 条待办。")
            if (todoCount > 0) append("待办以截止/提醒时间开始，默认持续 1 小时。")
            if (skippedTodoCount > 0) append("已跳过 $skippedTodoCount 条已完成或无日期待办。")
        }
    }
    data object PermissionDenied : CalendarSyncResult
    data class Failed(val message: String) : CalendarSyncResult
}

/**
 * 单次显式同步。借鉴 Nexio CalendarScheduleSync 的事件与提醒写入方式，
 * 改为仅管理 applicationId 对应的本地专用日历；不搜索、写入或清理其他日历。
 * CalendarProvider 的单次无 yield applyBatch 事务包含归属断言、旧事件删除、全部新事件及提醒，
 * 任一操作失败整批回滚；新建专用日历也在同一事务中，避免留下半份同步。
 */
object CalendarScheduleSync {
    private val mutex = Mutex()
    private val permissions = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

    fun hasPermission(context: Context): Boolean = missingPermissions(context).isEmpty()

    fun missingPermissions(context: Context): Array<String> = permissions.filter {
        context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
    }.toTypedArray()

    suspend fun sync(
        context: Context,
        calendar: CalendarInfo?,
        blocks: List<CourseBlock>,
        todos: List<Todo>,
        reminderMinutes: Int = 10,
    ): CalendarSyncResult = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!hasPermission(context)) return@withLock CalendarSyncResult.PermissionDenied
            try {
                require(reminderMinutes in 0..10080) { "提醒提前量应在 0 分钟到 7 天之间。" }
                // 先完整规划，任何无效课表都不能导致旧日历被清空。
                val zone = ZoneId.systemDefault()
                val plan = planCalendarEvents(calendar, blocks, todos, ScheduleTimes.slots, zone)
                val owner = context.packageName
                val identity = calendarIdentity(owner)
                check(identity.accountType == CalendarContract.ACCOUNT_TYPE_LOCAL)
                val resolver = context.contentResolver
                val calendarUri = syncUri(CalendarContract.Calendars.CONTENT_URI, identity)
                val eventUri = syncUri(CalendarContract.Events.CONTENT_URI, identity)
                val reminderUri = syncUri(CalendarContract.Reminders.CONTENT_URI, identity)
                val ownershipSelection = "${CalendarContract.Calendars.ACCOUNT_NAME}=? AND " +
                    "${CalendarContract.Calendars.ACCOUNT_TYPE}=? AND ${CalendarContract.Calendars.NAME}=?"
                val ownershipArgs = arrayOf(identity.accountName, identity.accountType, identity.name)
                val owned: List<LocalCalendarRecord> = resolver.query(
                    CalendarContract.Calendars.CONTENT_URI,
                    arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.ACCOUNT_NAME,
                        CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.Calendars.NAME),
                    ownershipSelection, ownershipArgs, null,
                )?.use { cursor ->
                    buildList<LocalCalendarRecord> {
                        while (cursor.moveToNext()) add(LocalCalendarRecord(
                            cursor.getLong(0), LocalCalendarIdentity(cursor.getString(1), cursor.getString(2), cursor.getString(3)),
                        ))
                    }
                } ?: throw IllegalStateException("系统日历暂时不可用，请确认已安装并启用日历应用。")
                val ownedIds = ownedCalendarIds(owner, owned)
                val operations = arrayListOf<ContentProviderOperation>()
                val targetId = ownedIds.firstOrNull()
                var newCalendarIndex: Int? = null
                if (targetId == null && plan.events.isNotEmpty()) {
                    newCalendarIndex = operations.size
                    operations += ContentProviderOperation.newInsert(calendarUri).withValues(ContentValues().apply {
                        put(CalendarContract.Calendars.ACCOUNT_NAME, identity.accountName)
                        put(CalendarContract.Calendars.ACCOUNT_TYPE, identity.accountType)
                        put(CalendarContract.Calendars.NAME, identity.name)
                        put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, "广科课程表 · 课表与待办")
                        put(CalendarContract.Calendars.CALENDAR_COLOR, 0xFF3B82F6.toInt())
                        put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER)
                        put(CalendarContract.Calendars.OWNER_ACCOUNT, identity.accountName)
                        put(CalendarContract.Calendars.CALENDAR_TIME_ZONE, zone.id)
                        put(CalendarContract.Calendars.VISIBLE, 1)
                        put(CalendarContract.Calendars.SYNC_EVENTS, 1)
                        put(CalendarContract.Calendars.ALLOWED_REMINDERS, CalendarContract.Reminders.METHOD_ALERT.toString())
                    }).build()
                }
                for (id in ownedIds) {
                    // 在真正删除时再次核对所有权，防止查询后日历被改归其他账号。
                    operations += ContentProviderOperation.newAssertQuery(ContentUris.withAppendedId(calendarUri, id))
                        .withSelection(ownershipSelection, ownershipArgs).withExpectedCount(1).build()
                    operations += ContentProviderOperation.newDelete(eventUri)
                        .withSelection("${CalendarContract.Events.CALENDAR_ID}=?", arrayOf(id.toString())).build()
                }
                for (event in plan.events) {
                    val eventIndex = operations.size
                    val insert = ContentProviderOperation.newInsert(eventUri).withValues(ContentValues().apply {
                        if (targetId != null) put(CalendarContract.Events.CALENDAR_ID, targetId)
                        put(CalendarContract.Events.TITLE, event.title)
                        put(CalendarContract.Events.DESCRIPTION, event.description)
                        put(CalendarContract.Events.EVENT_LOCATION, event.location)
                        put(CalendarContract.Events.DTSTART, event.start.toInstant().toEpochMilli())
                        put(CalendarContract.Events.DTEND, event.end.toInstant().toEpochMilli())
                        put(CalendarContract.Events.EVENT_TIMEZONE, event.start.zone.id)
                        put(CalendarContract.Events.EVENT_END_TIMEZONE, event.end.zone.id)
                        put(CalendarContract.Events.HAS_ALARM, 1)
                        put(CalendarContract.Events.CUSTOM_APP_PACKAGE, owner)
                    })
                    if (targetId == null) insert.withValueBackReference(
                        CalendarContract.Events.CALENDAR_ID, requireNotNull(newCalendarIndex),
                    )
                    operations += insert.build()
                    operations += ContentProviderOperation.newInsert(reminderUri)
                        .withValueBackReference(CalendarContract.Reminders.EVENT_ID, eventIndex)
                        .withValue(CalendarContract.Reminders.MINUTES, reminderMinutes)
                        .withValue(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT).build()
                }
                if (operations.isNotEmpty()) {
                    // Binder 事务缓冲区通常只有 1 MiB；留出请求头和同进程并发事务余量。
                    // 不切分含删除的原子批次，超限必须在 provider 开始前失败并保留旧内容。
                    val parcel = Parcel.obtain()
                    try {
                        parcel.writeTypedList(operations)
                        require(parcel.dataSize() <= 400 * 1024) {
                            "本次日历内容较多，超过安全批量写入大小；尚未修改专用日历，请缩小范围后重试。"
                        }
                    } finally {
                        parcel.recycle()
                    }
                    val results = resolver.applyBatch(CalendarContract.AUTHORITY, operations)
                    check(results.size == operations.size) { "系统日历没有返回完整写入结果。" }
                    results.forEachIndexed { index, result ->
                        when {
                            operations[index].isInsert -> check(result.uri?.let { ContentUris.parseId(it) > 0 } == true) {
                                "系统日历未确认全部事件与提醒写入。"
                            }
                            operations[index].isAssertQuery -> check(result.count == 1) { "专用日历归属确认失败。" }
                            operations[index].isDelete -> check(result.count?.let { it >= 0 } == true) {
                                "系统日历未确认旧内容已替换。"
                            }
                        }
                    }
                }
                CalendarSyncResult.Success(plan.events.size, plan.courseCount, plan.todoCount, plan.skippedTodoCount)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                CalendarSyncResult.PermissionDenied
            } catch (invalid: IllegalArgumentException) {
                CalendarSyncResult.Failed(invalid.message ?: "课表或待办数据无效，请检查后重试。")
            } catch (_: Exception) {
                CalendarSyncResult.Failed("系统日历同步未完成，请确认日历可用后重试；内容较多时请缩小范围。")
            }
        }
    }

    private fun syncUri(uri: Uri, identity: LocalCalendarIdentity): Uri = uri.buildUpon()
        .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, identity.accountName)
        .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, identity.accountType).build()
}
