package com.menglimi.gdust.v2.data

import org.junit.Assert.assertEquals
import org.junit.Test

class NoticeNoiseFilterTest {
    @Test fun hidesClearPublicityAndMeetingReportsButKeepsUnknownTitles() {
        val titles = listOf("校长一行到学院调研", "学校召开年度工作部署会", "校园文艺晚会精彩回顾",
            "运动会开幕式圆满举行", "关于进一步推进相关工作的通知", "普通校园新闻")
        assertEquals(titles.takeLast(2), NoticeNoiseFilter.project(titles.map(::notice)).map { it.title })
    }

    @Test fun studentServicesAndActionableSafetyNoticesTakePriorityOverNoisePatterns() {
        val titles = listOf("关于文艺晚会期间停电的通知", "校领导调研考试安排", "召开学费缴费工作会",
            "校园音乐节志愿者报名通知", "召开奖学金申请专题会", "校长走访毕业实习单位",
            "文艺晚会期间校园安全疏散安排", "教务处关于补考成绩复核的通知")
        assertEquals(titles, NoticeNoiseFilter.project(titles.map(::notice)).map { it.title })
    }

    @Test fun genericPortalListUrlsNeverCollapseDifferentAnnouncements() {
        val notices = listOf(notice("第一条通知"), notice("第二条通知"), notice("第三条通知"))
        assertEquals(notices, NoticeNoiseFilter.project(notices))
    }

    @Test fun sameDayNormalizedTitlesAndArticleUrlsDeduplicateButKeepSeparateReminders() {
        val first = notice("关于缴费的通知", 100_000_000L).copy(url = "https://school.example/info/1/123.htm#top")
        val retitled = first.copy(title = "缴费安排说明", url = "https://school.example/info/1/123.htm#content", time = first.time - 1)
        val repost = first.copy(title = " 关于 缴费的通知 ", url = "https://other.example/456.htm", time = first.time - 2)
        val reminder = first.copy(time = first.time - 86_400_000L, url = "https://school.example/info/1/789.htm")
        assertEquals(listOf(first, reminder), NoticeNoiseFilter.project(listOf(repost, reminder, retitled, first)))
    }

    @Test fun articleQueryIdentifiersAreNotDiscardedAndProjectionDoesNotModifyInput() {
        val first = notice("未知日期通知", 0L).copy(url = "https://school.example/article?id=1")
        val second = first.copy(title = "另一条通知", url = "https://school.example/article?id=2", time = 2L)
        val original = listOf(first, second)
        assertEquals(listOf(second, first), NoticeNoiseFilter.project(original))
        assertEquals(listOf(first, second), original)
    }

    @Test fun campusNoiseRulesNeverSuppressPortalOrAcademicAnnouncements() {
        val notices = listOf(notice("校长一行到学院调研"), notice("学校召开年度工作部署会"))
        listOf(NoticeSource.PORTAL, NoticeSource.ACADEMIC).forEach { source ->
            assertEquals(notices, NoticeNoiseFilter.project(notices, source))
        }
        assertEquals(emptyList<Notice>(), NoticeNoiseFilter.project(notices, NoticeSource.CAMPUS))
    }

    @Test fun deadlinesAppealsAndActionableEventsRemainVisible() {
        val titles = listOf("文艺晚会志愿者招募", "书画展作品征集", "关于召开学生座谈会的通知",
            "歌唱比赛评选结果公示", "音乐节申诉截止提醒", "学校召开申诉工作会", "校园摄影展")
        assertEquals(titles, NoticeNoiseFilter.project(titles.map(::notice), NoticeSource.CAMPUS).map { it.title })
    }

    @Test fun routineAntiFraudAndSafetyTitlesAreHiddenAcrossPortalAndCampus() {
        val notices = listOf(
            "关于开展反诈骗宣传教育的通知", "反诈提醒第12期", "防范电信网络诈骗温馨提示",
            "谨防校园贷款诈骗", "教务处转发反诈宣传通知", "校园安全教育主题班会通知",
            "消防安全知识宣传", "宿舍安全提醒", "食品安全温馨提示", "交通安全倡议书",
            "安全第一，警钟长鸣", "防溺水教育提醒", "关于转发安全教育提醒的通知",
            "反　诈\n宣传第１３期",
        ).map(::notice)
        listOf(NoticeSource.PORTAL, NoticeSource.CAMPUS).forEach { source ->
            assertEquals(emptyList<Notice>(), NoticeNoiseFilter.project(notices, source))
        }
        assertEquals(notices, NoticeNoiseFilter.project(notices, NoticeSource.ACADEMIC))
    }

    @Test fun concreteActionsAndUrgentWarningsSurviveRoutineSafetyMatches() {
        val notices = listOf(
            "反诈宣传志愿者报名通知", "安全教育考试安排", "消防安全检查期间宿舍停电通知",
            "安全教育系统缴费退费通知", "安全教育材料提交截止提醒", "暴雨红色预警及安全提醒",
            "校园安全疏散通知", "防汛安全教育安排", "交通安全提醒及校门封闭安排",
            "关于反诈骗案件申诉办理的通知", "安全教育平台账号注册通知",
            "紧急消防安全提醒", "紧急安全提醒：宿舍燃气泄漏，请立即撤离",
            "安全提醒：校内发生火灾，请立即撤离", "煤气泄漏安全提示",
        ).map(::notice)
        NoticeSource.entries.forEach { source ->
            assertEquals(notices, NoticeNoiseFilter.project(notices, source))
        }
    }

    @Test fun safetyWordAloneAndUnrelatedMetadataDoNotSuppressUsefulOrUnknownNotices() {
        val notices = listOf("信息安全专业课程介绍", "安全实验室开放安排", "网络安全竞赛获奖名单",
            "校园道路施工安排", "普通校园新闻").map {
            notice(it).copy(type = "安全教育", issuer = "反诈宣传部门")
        }
        listOf(NoticeSource.PORTAL, NoticeSource.CAMPUS).forEach { source ->
            assertEquals(notices, NoticeNoiseFilter.project(notices, source))
        }
    }

    @Test fun filteredRepostCannotConsumeAnActionableNoticeWithTheSameArticleUrl() {
        val raw = listOf(
            notice("反诈安全教育提醒", 3_000L).copy(url = "https://school.example/info/1/123.htm"),
            notice("安全教育考试报名通知", 2_000L).copy(url = "https://school.example/info/1/123.htm"),
        )
        assertEquals(listOf(raw[1]), NoticeNoiseFilter.project(raw, NoticeSource.PORTAL))
        assertEquals("反诈安全教育提醒", raw[0].title)
        assertEquals(listOf(raw[1]), NoticeNoiseFilter.project(
            NoticeNoiseFilter.project(raw, NoticeSource.PORTAL), NoticeSource.PORTAL))
    }

    @Test fun sameDayDeduplicationUsesShanghaiTimeZoneRatherThanUtc() {
        // 2026-09-01 07:30 CST (UTC 2026-08-31 23:30) 与 08:30 CST (UTC 2026-09-01 00:30) 属东八区同一天
        val cstMorningEarly = java.time.ZonedDateTime.of(2026, 9, 1, 7, 30, 0, 0, java.time.ZoneId.of("Asia/Shanghai"))
            .toInstant().toEpochMilli()
        val cstMorningLater = java.time.ZonedDateTime.of(2026, 9, 1, 8, 30, 0, 0, java.time.ZoneId.of("Asia/Shanghai"))
            .toInstant().toEpochMilli()
        // 2026-09-02 00:30 CST 属东八区次日（尽管在 UTC 仍是 2026-09-01 16:30）
        val cstNextDay = java.time.ZonedDateTime.of(2026, 9, 2, 0, 30, 0, 0, java.time.ZoneId.of("Asia/Shanghai"))
            .toInstant().toEpochMilli()
        val n1 = notice("关于补考安排的通知", cstMorningEarly).copy(url = "https://school.example/info/1/101.htm")
        val n2 = notice("关于补考安排的通知", cstMorningLater).copy(url = "https://school.example/info/1/102.htm")
        val n3 = notice("关于补考安排的通知", cstNextDay).copy(url = "https://school.example/info/1/103.htm")
        assertEquals(listOf(n3, n2), NoticeNoiseFilter.project(listOf(n1, n2, n3), NoticeSource.PORTAL))
    }

    private fun notice(title: String, time: Long = 1_000L) = Notice(
        title, "https://app.dingtalk.com/blackboard/h5/listNotice", "门户通知", null, time,
    )
}
