package com.menglimi.gdust.v2

import android.app.Activity
import android.app.Application
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.menglimi.gdust.v2.data.AppActivityLog
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.ui.applyNexioMaterial
import com.menglimi.gdust.v2.widget.WidgetRefreshScheduler
import com.menglimi.gdust.v2.widget.WidgetRefresher
import com.menglimi.gdust.v2.work.ChxNightSyncWorker
import com.menglimi.gdust.v2.work.LessonReminderAlarms

class App : Application() {

    lateinit var repo: Repository
        private set

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scheduleKeys = setOf("calendar", "blocks", "schedule_source", "term_start", "term_weeks", "term_week",
        com.menglimi.gdust.v2.data.ScheduleLibrary.KEY)
    private val todoReminderKeys = setOf("todos", "todo_reminder_enabled", "todo_reminder_lead", "todo_reminder_types")
    private val chxNightKeys = setOf("chx_night_sync_enabled", "chx_cookie_at", "web_logout_pending",
        "chx_night_owner", "chx_night_blocked", "chx_night_retry_at")
    private val widgetKeys = scheduleKeys + setOf(
        "todos", "samples", "warn_th", "widget_power_range", "ui_style", "monet_enabled", "last_sync_at",
        "wallpaper_seed", "wallpaper_path",
        "card_refraction", "card_edge_rim", "card_blur_px", "card_surface_alpha", "card_text_color",
    )
    private val rescheduleScheduleTask = Runnable {
        LessonReminderAlarms.reschedule(this, repo.store)
        com.menglimi.gdust.v2.work.ClassDndAlarms.reschedule(this, repo.store)
    }
    private val rescheduleTodoTask = Runnable {
        LessonReminderAlarms.rescheduleTodo(this, repo.store)
    }
    private val refreshWidgetsTask = Runnable {
        WidgetRefresher.refreshAll(this)
    }
    private val rescheduleChxNightTask = Runnable {
        ChxNightSyncWorker.schedule(this)
    }

    private fun postCoalesced(task: Runnable) {
        mainHandler.removeCallbacks(task)
        mainHandler.post(task)
    }

    // SharedPreferences 仅弱引用 listener，由 Application 持有至进程结束；同步/通知/导入等所有写入经主线程合并防抖。
    private val cacheChanges = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key in scheduleKeys) postCoalesced(rescheduleScheduleTask)
        if (key == null || key in todoReminderKeys) postCoalesced(rescheduleTodoTask)
        if (key == null || key in widgetKeys) postCoalesced(refreshWidgetsTask)
        if (key == null || key in chxNightKeys) postCoalesced(rescheduleChxNightTask)
    }
    private val powerChanges = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key in setOf("prev_odd", "last_sample", "name", "threshold", "account", "code", "verify", "cached_detail", "cached_binding")) {
            postCoalesced(refreshWidgetsTask)
        }
    }

    override fun onCreate() {
        super.onCreate()
        AppActivityLog.install(this)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, state: Bundle?) {
                AppActivityLog.record("ACTIVITY", "CREATED")
            }
            override fun onActivityResumed(activity: Activity) {
                AppActivityLog.record("ACTIVITY", "RESUMED")
            }
            override fun onActivityPaused(activity: Activity) {
                AppActivityLog.record("ACTIVITY", "PAUSED")
            }
            override fun onActivityDestroyed(activity: Activity) {
                AppActivityLog.record("ACTIVITY", "DESTROYED")
            }
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
        })
        // 研究线诊断：debug 包开放 WebView 远程调试（chrome://inspect / CDP），
        // 用于查看 CAS/学习通页面白屏时的 DOM、控制台与网络失败；release 不开。
        val debuggable = applicationInfo.flags and
            android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (debuggable) {
            android.webkit.WebView.setWebContentsDebuggingEnabled(true)
        }
        repo = Repository(this)
        applyNexioMaterial(repo.store.uiStyle)
        getSharedPreferences("gdust_cache", MODE_PRIVATE).registerOnSharedPreferenceChangeListener(cacheChanges)
        getSharedPreferences("gdust_power", MODE_PRIVATE).registerOnSharedPreferenceChangeListener(powerChanges)
        WidgetRefreshScheduler.ensureScheduled(this)
        // 加密存储预热与电量配置发布串行置于同一后台线程，避免主线程撞上 Keystore 懒加载阻塞冷启动。
        Thread({
            repo.store.warmSecure()
            repo.store.publishPowerWorkerConfig()
        }, "gdust-app-init").start()
        ChxNightSyncWorker.schedule(this)
        com.menglimi.gdust.v2.work.ClassDndAlarms.initialize(this)
        // 课程提醒（课前 + 次日）；开关在设置里控制
        if (repo.store.reminderEnabled) {
            com.menglimi.gdust.v2.work.LessonReminderWorker.schedule(this)
        } else {
            com.menglimi.gdust.v2.work.LessonNotificationExpiry.reschedule(this, repo.store)
        }
        if (repo.store.todoReminderEnabled) {
            LessonReminderAlarms.rescheduleTodo(this, repo.store)
            LessonReminderAlarms.scheduleFallback(this)
        }
    }
}
