package com.menglimi.gdust.v2.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.cardexpand.CardExpand
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.work.LessonReminderAlarms
import com.menglimi.gdust.v2.work.TodoReminder
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val testTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

/** 待办提醒独立调度；权限从系统设置返回时重新读取。 */
@Composable
fun TodoReminderScreen(repo: Repository, onBack: () -> Unit) {
    val store = repo.store
    val ctx = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var revision by remember { mutableIntStateOf(0) }
    var testMsg by remember { mutableStateOf("") }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) revision++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    fun save(block: () -> Unit) {
        block()
        LessonReminderAlarms.rescheduleTodo(ctx, store)
        if (store.todoReminderEnabled) {
            LessonReminderAlarms.scheduleFallback(ctx)
        } else if (!store.reminderEnabled) {
            LessonReminderAlarms.cancelFallback(ctx)
        }
        revision++
    }
    val exact = remember(revision) { LessonReminderAlarms.canScheduleExact(ctx) }
    val (enabled, lead, onlyDatedTypes) = remember(store, revision) {
        Triple(store.todoReminderEnabled, store.todoReminderLead, store.todoReminderOnlyDatedTypes)
    }
    SettingSubPage("待办提醒", "作业 · 考试 · 自定义事项的到期提醒", onBack) {
        SettingGroup {
            SettingOption("开启待办提醒", "按截止时间提前提醒；只提醒设置了时间的待办",
                switch = enabled,
                onSwitch = { on -> save { store.todoReminderEnabled = on } })
        }
        SectionHeader("提醒规则")
        SettingGroup {
            SettingOption("提前提醒时间", subtitle = when (lead) {
                0 -> "准时"; 1440 -> "提前 1 天"; else -> "提前 $lead 分钟"
            })
            SettingEditor {
                val options = listOf(0 to "准时", 10 to "10 分", 30 to "30 分", 60 to "1 小时", 1440 to "1 天")
                if (LocalDensity.current.fontScale > 1.2f) {
                    val ds = LocalDs.current
                    FlowRow(Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        options.forEach { (minutes, label) ->
                            SettingActionText(label,
                                onClick = { save { store.todoReminderLead = minutes } },
                                modifier = Modifier.semantics { role = Role.RadioButton; selected = lead == minutes },
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                colors = ButtonDefaults.textButtonColors(
                                    color = if (lead == minutes) ds.primaryAction else ds.inset,
                                    textColor = if (lead == minutes) Color.White else ds.text,
                                    alpha = 1f,
                                ))
                        }
                    }
                } else {
                    SegmentedChoice(options = options, selected = lead,
                        onSelect = { save { store.todoReminderLead = it } })
                }
            }
            SettingDivider()
            SettingOption("只提醒作业与考试", "关闭后，带截止时间的普通事项也会提醒",
                switch = onlyDatedTypes,
                onSwitch = { on -> save { store.todoReminderOnlyDatedTypes = on } })
        }
        SectionHeader("权限与测试")
        SettingGroup {
            SettingOption("精确闹钟权限", if (exact) "已授权" else "未授权，可能延迟送达",
                detail = if (exact) "已授权" else "去授权",
                onClick = { LessonReminderAlarms.openExactAlarmSettings(ctx) })
            SettingDivider()
            SettingOption("通知权限", "用于接收待办到期提醒", detail = "去设置", onClick = {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            })
            SettingDivider()
            SettingOption("测试提醒", "发一条示例待办通知", onClick = {
                testMsg = if (TodoReminder.sendTest(ctx)) {
                    "已发出 · ${LocalTime.now().format(testTimeFormatter)}；没收到请检查勿扰与通知渠道。"
                } else "通知权限未授权，请在上方「通知权限」允许后重试。"
            })
            CardExpand(testMsg.isNotBlank()) {
                SettingEditor { FootnoteText(testMsg, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            }
        }
        FootnoteText("截止时间由作业/考试导入或手动设置；文本中的「作业」「考试」可自动分类。\n" +
            "HyperOS 需允许自启动与精确定时，避免闹钟被系统清理。")
    }
}
