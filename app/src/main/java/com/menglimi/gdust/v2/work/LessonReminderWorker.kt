package com.menglimi.gdust.v2.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Bundle
import androidx.core.app.NotificationCompat
import com.menglimi.gdust.v2.MainActivity
import com.menglimi.gdust.v2.R
import com.menglimi.gdust.v2.data.Store
import com.menglimi.gdust.v2.ui.schedule.ScheduleTimes
import org.json.JSONObject
import java.time.LocalTime
import java.time.ZoneId

/**
 * 课程提醒通知（v9 起对齐 Nexio 课程提醒卡的字段结构）：
 * - 状态栏岛：`博 A201 | 01:00 上课`（左：地点，右：系统 Chronometer 倒计时）
 * - 锁屏/息屏卡：课程名 / 第 N-M 节｜地点 / 即将上课 · 倒计时 / 地点 / 「上课勿扰」
 * - 普通通知栏：课程名 + 节次｜地点，系统不支持焦点通知时仍可读
 *
 * 字段名与官方 V3 协议一致，参照 NexioSchedule 28a99a3 的
 * IslandNotificationHelper.buildFocusJson() 与 HyperNotification 的 FocusTemplateV3。
 */
object LessonReminderWorker {

    const val CHANNEL = "gdust_lesson_reminder"
    private const val BUSINESS_TAG = "course_reminder"

    /** 渠道重要性由系统/用户管理；上课勿扰通过独立系统规则实现。 */
    private fun ensureAudibleChannel(ctx: Context, nm: NotificationManager) {
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "课程提醒", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "课前提醒与次日课程汇总"
            },
        )
    }

    /** 按 [ReminderEvent] 发一条提醒，写去重键，刷新桌面小组件。 */
    internal fun emit(ctx: Context, store: Store, event: ReminderEvent) {
        val now = System.currentTimeMillis()
        val expiresAtMillis = lessonNotificationDeadline(event) ?: return
        // 非精确闹钟/Worker 可能晚到；下课后不发布倒计时已结束的新岛。
        if (expiresAtMillis <= now) {
            store.lastReminderKey = event.key
            return
        }
        val timeoutSec = lessonIslandTimeoutSeconds(expiresAtMillis, now)
        val dndWindow = event.block?.let { block ->
            val termStart = ScheduleTimes.parseDate(store.termStartDate.ifBlank { store.loadCalendar()?.startDate.orEmpty() })
            classDndWindows(listOf(block), termStart).firstOrNull { it.endMillis > now }
        }
        when (event.kind) {
            ReminderKind.BEFORE_CLASS -> {
                val b = event.block ?: return
                val start = LocalTime.parse(event.startText)
                val startMillis = event.date.atTime(start).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val minutes = ((startMillis - now) / 60_000L).coerceAtLeast(0)
                val content = "第 ${b.startSection}-${b.endSection} 节 | ${b.room}"
                post(
                    ctx, 21,
                    title = b.name,
                    text = content,
                    ticker = "${store.shortClassroom(b.room)}  ${minutes}分钟后上课",
                    island = store.islandEnabled,
                    dndWindow = dndWindow,
                    expiresAtMillis = expiresAtMillis,
                    event = event,
                    islandExtras = focusJson(
                        ctx = ctx, store = store, dndWindow = dndWindow,
                        courseName = b.name, content = content, classroom = b.room,
                        startMillis = startMillis, endMillis = null,
                        timeoutSec = timeoutSec,
                        inClass = false,
                    ),
                )
            }
            ReminderKind.IN_CLASS -> {
                val b = event.block ?: return
                val end = LocalTime.parse(event.endText)
                val endMillis = event.date.atTime(end).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val left = ((endMillis - now) / 60_000L).coerceAtLeast(0)
                val content = "第 ${b.startSection}-${b.endSection} 节 | ${b.room}"
                post(
                    ctx, 23,
                    title = b.name,
                    text = "$content · 还有 $left 分钟下课",
                    ticker = "${store.shortClassroom(b.room)}  ${left}分钟后下课",
                    island = store.islandEnabled,
                    dndWindow = dndWindow,
                    expiresAtMillis = expiresAtMillis,
                    event = event,
                    islandExtras = focusJson(
                        ctx = ctx, store = store, dndWindow = dndWindow,
                        courseName = b.name, content = content, classroom = b.room,
                        startMillis = null, endMillis = endMillis,
                        timeoutSec = timeoutSec,
                        inClass = true,
                    ),
                )
            }
            ReminderKind.NEXT_DAY -> {
                val lessons = event.nextDayBlocks
                if (lessons.isEmpty()) return
                val summary = lessons.joinToString("\n") { b ->
                    "${ScheduleTimes.start(b.startSection).ifEmpty { "${b.startSection}节" }} ${b.name}" +
                        if (b.room.isNotBlank()) " @${b.room}" else ""
                }
                post(
                    ctx, 22,
                    title = "明天 ${lessons.size} 节课",
                    text = summary,
                    ticker = "明天 ${lessons.first().name} 等 ${lessons.size} 节课",
                    island = store.islandEnabled,
                    dndWindow = dndWindow,
                    expiresAtMillis = expiresAtMillis,
                    event = event,
                    islandExtras = focusJson(
                        ctx = ctx, store = store, dndWindow = dndWindow,
                        courseName = "明天 ${lessons.size} 节课",
                        content = lessons.first().name + " 等 ${lessons.size} 门课",
                        classroom = lessons.first().room,
                        startMillis = null, endMillis = null,
                        timeoutSec = timeoutSec,
                        inClass = false,
                    ),
                )
            }
        }
        store.lastReminderKey = event.key
        runCatching { com.menglimi.gdust.v2.widget.WidgetRefresher.refreshAll(ctx) }
    }

    /** 发一条提醒（课前/课中/次日/测试共用）。 */
    internal fun post(
        ctx: Context,
        id: Int,
        title: String,
        text: String,
        ticker: String,
        island: Boolean = true,
        islandExtras: Bundle? = null,
        dndWindow: ClassDndWindow? = null,
        expiresAtMillis: Long? = null,
        event: ReminderEvent? = null,
    ) {
        val now = System.currentTimeMillis()
        val deadline = expiresAtMillis ?: dndWindow?.endMillis ?: (now + 25 * 60_000L)
        val timeout = lessonNotificationTimeout(deadline, now)
        if (timeout == 0L) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureAudibleChannel(ctx, nm)
        val pi = PendingIntent.getActivity(
            ctx, id, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(text)
            .setTicker(ticker)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setTimeoutAfter(timeout)
        dndWindow?.let { window ->
            val action = PendingIntent.getBroadcast(
                ctx, id,
                Intent(ctx, ClassDndToggleReceiver::class.java).setAction(ClassDndToggleReceiver.ACTION)
                    .putExtra(ClassDndToggleReceiver.EXTRA_START, window.startMillis)
                    .putExtra(ClassDndToggleReceiver.EXTRA_END, window.endMillis),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(android.R.drawable.ic_lock_silent_mode, "本次上课${ClassDndAlarms.sessionLabel(ctx)}", action)
        }
        if (island && islandExtras != null) builder.addExtras(islandExtras)
        LessonNotificationExpiry.post(ctx, id, builder.build(), deadline, event)
    }

    /**
     * 组装焦点通知/超级岛 V3 JSON（Nexio 同款字段）：
     * baseInfo{type:2,title,content} + hintInfo{timerInfo,subTitle,subContent,actionInfo}
     * + param_island{bigIslandArea{imageTextInfoLeft, sameWidthDigitInfo/timerInfo}, smallIslandArea}。
     */
    private fun focusJson(
        ctx: Context,
        store: Store,
        courseName: String,
        content: String,
        classroom: String,
        startMillis: Long?,
        endMillis: Long?,
        timeoutSec: Int,
        inClass: Boolean,
        dndWindow: ClassDndWindow? = null,
    ): Bundle {
        val now = System.currentTimeMillis()
        val shortRoom = store.shortClassroom(classroom)
        val shortName = store.shortCourse(courseName)
        val counting = (if (inClass) endMillis else startMillis)?.let { it > now } == true
        val timerTarget = if (inClass) endMillis else startMillis
        val leftMode = store.islandLeftMode
        val rightMode = if (inClass) store.islandInClassRightMode else store.islandRightMode
        val minutesShort = timerTarget?.let { ((it - now + 59_999L) / 60_000L).toString().padStart(2, '0') + "分钟" } ?: "--"

        fun modeText(mode: Int) = when (mode) {
            0 -> shortName
            1 -> shortRoom
            else -> minutesShort
        }

        fun timerInfo() = JSONObject().apply {
            put("timerType", if (counting) -1 else 0)
            put("timerWhen", timerTarget ?: 0L)
            put("timerTotal", 0L)
            put("timerSystemCurrent", now)
        }

        val actionIntent = dndWindow?.let { window ->
            Intent(ctx, ClassDndToggleReceiver::class.java).setAction(ClassDndToggleReceiver.ACTION)
                .putExtra(ClassDndToggleReceiver.EXTRA_START, window.startMillis)
                .putExtra(ClassDndToggleReceiver.EXTRA_END, window.endMillis)
                .toUri(Intent.URI_INTENT_SCHEME)
        }

        val paramV2 = JSONObject().apply {
            put("protocol", 1)
            put("business", BUSINESS_TAG)
            put("enableFloat", true)
            put("updatable", true)
            put("reopen", "reopen")
            put("sequence", now / 1000L)
            put("isShowNotification", true)
            put("aodTitle", if (store.islandAodMode == 1) shortRoom.ifEmpty { shortName } else shortName)
            put("ticker", "$shortRoom  ${if (inClass) "下课" else "上课"}")

            put("baseInfo", JSONObject().apply {
                put("type", 2)
                put("title", courseName)
                put("content", content)
                put("showDivider", true)
                put("showContentDivider", false)
                put("colorTitle", "#111111")
                put("colorTitleDark", "#ffffff")
                put("colorContent", "#333333")
                put("colorContentDark", "#cccccc")
            })

            put("hintInfo", JSONObject().apply {
                put("type", 2)
                put("content", if (inClass) "距下课" else "即将上课")
                put("title", "")
                put("timerInfo", timerInfo())
                put("subContent", "地点")
                put("subTitle", classroom)
                put("colorContent", "#666666")
                put("colorContentDark", "#aaaaaa")
                put("colorSubTitle", "#222222")
                put("colorSubTitleDark", "#eeeeee")
                if (actionIntent != null) put("actionInfo", JSONObject().apply {
                    put("actionTitle", "上课${ClassDndAlarms.sessionLabel(ctx)}")
                    put("actionIntentType", 2)
                    put("actionIntent", actionIntent)
                })
            })

            put("param_island", JSONObject().apply {
                put("islandProperty", 1)
                put("islandTimeout", timeoutSec)
                put("bigIslandArea", JSONObject().apply {
                    put("templateNo", 2)
                    put("imageTextInfoLeft", JSONObject().apply {
                        put("type", 1)
                        put("textInfo", JSONObject().apply {
                            put("title", modeText(leftMode))
                            put("content", "")
                            put("showHighlightColor", false)
                            put("narrowFont", false)
                        })
                    })
                    if (rightMode == 2 && counting) {
                        put("sameWidthDigitInfo", JSONObject().apply {
                            put("content", if (inClass) "下课" else "上课")
                            put("showHighlightColor", false)
                            put("timerInfo", timerInfo())
                        })
                    } else {
                        put("textInfo", JSONObject().apply {
                            put("title", modeText(rightMode))
                            put("content", "")
                            put("showHighlightColor", false)
                            put("narrowFont", false)
                        })
                    }
                })
                put("smallIslandArea", JSONObject().apply {
                    put("picInfo", JSONObject().apply {
                        put("type", 1)
                        put("pic", "miui.focus.pic_small")
                        put("picDark", "miui.focus.pic_small_dark")
                    })
                })
            })
        }
        val pics = Bundle().apply {
            val smallIcon = Icon.createWithResource(ctx, R.mipmap.ic_launcher)
            putParcelable("miui.focus.pic_small", smallIcon)
            putParcelable("miui.focus.pic_small_dark", smallIcon)
        }
        return Bundle().apply {
            putString("miui.focus.param", JSONObject().put("param_v2", paramV2).toString())
            putBundle("miui.focus.pics", pics)
        }
    }

    /** 设置页「测试提醒」按钮：20 分钟后上课的大学英语 II。 */
    fun sendTest(ctx: Context, island: Boolean) {
        val store = Store(ctx)
        val startMillis = System.currentTimeMillis() + 20 * 60_000L
        post(
            ctx, 29,
            "大学英语II",
            "第 3-4 节 | 博 A201",
            "博 A201  20分钟后上课",
            island,
            focusJson(
                ctx = ctx, store = store,
                courseName = "大学英语II", content = "第 3-4 节 | 博 A201", classroom = "博 A201",
                startMillis = startMillis, endMillis = null,
                timeoutSec = 25 * 60,
                inClass = false,
            ),
        )
    }

    /** 兼容旧调用：重排精确闹钟 + 6h 兜底。 */
    fun schedule(ctx: Context) {
        val store = Store(ctx)
        LessonReminderAlarms.reschedule(ctx, store)
        LessonReminderAlarms.scheduleFallback(ctx)
    }

    fun cancel(ctx: Context) {
        val store = Store(ctx)
        LessonReminderAlarms.reschedule(ctx, store)
        LessonReminderAlarms.cancelFallback(ctx)
    }
}
