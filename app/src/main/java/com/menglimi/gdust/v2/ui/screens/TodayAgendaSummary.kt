package com.menglimi.gdust.v2.ui.screens

/** 当日课表的可信程度：只有确认已导入且覆盖所选日期时，空列表才能解释为“无课”。 */
internal enum class TodayAgendaDataState {
    Confirmed,
    NotImported,
    DateUnconfirmed,
    CoverageMissing,
}

internal data class TodayAgendaSummary(
    val title: String,
    val trailing: String,
)

/**
 * 判定所选日期的课表状态。
 *
 * 与今日页空态共用同一份判定：未导入优先于日期待确认，日期待确认优先于缓存未覆盖，
 * 避免把“尚未同步”误写成“暂无课程”。
 */
internal fun todayAgendaDataState(
    imported: Boolean,
    scheduleSource: String,
    dateWeek: Int?,
    hasUndatedBlocks: Boolean,
    hasBlocksInSelectedWeek: Boolean,
): TodayAgendaDataState = when {
    !imported -> TodayAgendaDataState.NotImported
    dateWeek == null && hasUndatedBlocks -> TodayAgendaDataState.DateUnconfirmed
    scheduleSource != "zf_term" && scheduleSource != "cloud_import" && !hasBlocksInSelectedWeek -> TodayAgendaDataState.CoverageMissing
    else -> TodayAgendaDataState.Confirmed
}

internal fun todayAgendaSummary(
    isToday: Boolean,
    total: Int,
    notStarted: Int,
    ongoing: Int,
    ended: Int,
    unknown: Int = 0,
    hasCourses: Boolean = true,
    dataState: TodayAgendaDataState = TodayAgendaDataState.Confirmed,
): TodayAgendaSummary = TodayAgendaSummary(
    title = if (dataState == TodayAgendaDataState.Confirmed && hasCourses) {
        "${if (isToday) "今日" else "当日"}安排 · $total 门"
    } else {
        "${if (isToday) "今日" else "当日"}安排"
    },
    trailing = when (dataState) {
        TodayAgendaDataState.NotImported -> "尚未导入课表"
        TodayAgendaDataState.DateUnconfirmed -> "课表日期待确认"
        TodayAgendaDataState.CoverageMissing -> "课表尚未同步"
        TodayAgendaDataState.Confirmed -> when {
            !hasCourses -> "暂无课程"
            !isToday -> "课程预览"
            unknown > 0 -> "待上 $notStarted · 进行 $ongoing · 结束 $ended · 待确认 $unknown"
            else -> "待上 $notStarted · 进行 $ongoing · 结束 $ended"
        }
    },
)
