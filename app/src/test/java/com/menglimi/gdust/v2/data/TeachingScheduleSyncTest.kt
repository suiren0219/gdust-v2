package com.menglimi.gdust.v2.data

import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TeachingScheduleSyncTest {
    private val today = LocalDate.of(2026, 9, 21)
    private val pack by lazy { GdustTimetablePack.parse(GdustTimetablePackFixtures.readBundledJson()) }

    @Test
    fun scheduleEndpointAllowlistMatchesExactPathsAndQueriesAcrossAllBasesIncludingWebVpn() {
        for (base in TeachingEndpoints.bases) {
            assertTrue(base, TeachingEndpoints.allowsScheduleRequest(base, teachingIndexUrl(base)))
            assertTrue(base, TeachingEndpoints.allowsScheduleRequest(base, teachingCalendarUrl(base)))
            assertTrue(base, TeachingEndpoints.allowsScheduleRequest(base, teachingScheduleUrl(base)))
            assertFalse(base, TeachingEndpoints.allowsScheduleRequest(base, "$base/kbcx/xskbcx_cxXskbcxIndex.html".toHttpUrl()))
            assertFalse(base, TeachingEndpoints.allowsScheduleRequest(base, "$base/kbcx/xskbcxZccx_cxZcByXnxq.html?gnmkdm=OTHER".toHttpUrl()))
            assertFalse(base, TeachingEndpoints.allowsScheduleRequest(base, "$base/xtgl/login_slogin.html".toHttpUrl()))
            assertFalse(base, TeachingEndpoints.allowsScheduleRequest(base, "$base/cjcx/cjcx_cxXsgrcj.html".toHttpUrl()))
            assertFalse(base, TeachingEndpoints.allowsScheduleRequest(base, "${teachingScheduleUrl(base)}#frag".toHttpUrl()))
        }
        val vpnBase = VPN_TEACHING_ENDPOINT.substringBefore("/kbcx/")
        assertFalse(TeachingEndpoints.allowsScheduleRequest(
            vpnBase, "https://webvpn.gdust.edu.cn/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151".toHttpUrl(),
        ))
        assertFalse(TeachingEndpoints.allowsScheduleRequest(
            "http://evil.test", "http://evil.test/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151".toHttpUrl(),
        ))
        assertFalse(TeachingEndpoints.allowsScheduleRequest(
            TeachingEndpoints.bases[1], "http://user@gkjx.gdust.edu.cn/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151".toHttpUrl(),
        ))
    }

    @Test
    fun parseTeachingCalendarReadsFirstWeekMondayAndWeekCount() {
        val term = TeachingTermKey("2026", "3")
        val json = (1..20).joinToString(prefix = "[", postfix = "]") { week ->
            val date = LocalDate.of(2026, 8, 31).plusWeeks(week - 1L)
            """{"zs":"$week","rq":"$date 至 ${date.plusDays(6)}"}"""
        }
        val cal = requireNotNull(parseTeachingCalendar(SessionResponse(200, json, null), term, today))
        assertEquals("2026-08-31", cal.startDate)
        assertEquals(20, cal.allWeek)
        assertEquals(4, cal.week)
        assertEquals("2026", cal.year)
        assertEquals("3", cal.semester)

        val altJson = """[{"zsmc":"2","zcrq":"2026-09-07"},{"zsmc":"1","zcrq":"2026-08-31"}]"""
        val alt = requireNotNull(parseTeachingCalendar(SessionResponse(200, altJson, null), term, today))
        assertEquals("2026-08-31", alt.startDate)
        assertEquals(2, alt.allWeek)
    }

    @Test
    fun parseTeachingCalendarRejectsNonMondayAndPropagatesAuthFailure() {
        val term = TeachingTermKey("2026", "3")
        assertNull(parseTeachingCalendar(
            SessionResponse(200, """[{"zs":"1","rq":"2026-09-01"}]""", null), term, today,
        ))
        assertNull(parseTeachingCalendar(SessionResponse(200, "[]", null), term, today))
        assertNull(parseTeachingCalendar(SessionResponse(500, "error", null), term, today))

        for (reply in listOf(
            SessionResponse(401, "", null),
            SessionResponse(901, "", null),
            SessionResponse(302, "", "/xtgl/login_slogin.html"),
            SessionResponse(200, "<html><title>统一身份认证</title></html>", null),
            SessionResponse(200, """{"code":401}""", null),
        )) {
            assertThrows(AuthFailed::class.java) { parseTeachingCalendar(reply, term, today) }
        }
    }

    @Test
    fun parseTeachingTermOptionsAndFallbackOrderMatchUpstreamPack() {
        val html = """
            <html><body>
              <select id="xqm">
                <option value="">全部</option>
                <option value="3">1</option>
                <option value="12">2</option>
                <option value="16" disabled>3</option>
                <option value="12">2重复</option>
              </select>
            </body></html>
        """.trimIndent()
        val options = parseTeachingTermOptions(SessionResponse(200, html, null))
        assertEquals(listOf("3", "12"), options)

        assertEquals(
            listOf(
                TeachingTermKey("2026", "12"),
                TeachingTermKey("2025", "3"),
                TeachingTermKey("2025", "12"),
            ),
            fallbackTeachingTerms(TeachingTermKey("2026", "3"), options, maxTries = 4),
        )
        assertEquals(
            listOf(
                TeachingTermKey("2026", "3"),
                TeachingTermKey("2026", "16"),
                TeachingTermKey("2025", "3"),
                TeachingTermKey("2025", "12"),
            ),
            fallbackTeachingTerms(TeachingTermKey("2026", "12"), listOf("3", "12", "16"), maxTries = 4),
        )
    }

    @Test
    fun syncTermWorksWithoutPortalCalendarByQueryingTeachingCalendarDirectly() = runBlocking {
        val base = VPN_TEACHING_ENDPOINT.substringBefore("/kbcx/")
        val seenRequests = mutableListOf<String>()
        val client = GdustJsonTimetableClient(pack) { req ->
            seenRequests += "${req.method} ${req.url}"
            assertEquals(TEACHING_AJAX_ACCEPT, req.header("Accept"))
            assertEquals(teachingIndexUrl(base).toString(), req.header("Referer"))
            assertEquals("XMLHttpRequest", req.header("X-Requested-With"))
            when {
                req.url.encodedPath.endsWith("xskbcx_cxXsgrkb.html") ->
                    SessionResponse(200, """{"kbList":[{"kcmc":"算法","xqj":"1","jcs":"1-2节","zcd":"1-4周","xm":"张老师","cdmc":"A101"}]}""", null)
                req.url.encodedPath.endsWith("xskbcxZccx_cxZcByXnxq.html") ->
                    SessionResponse(200, """[{"zs":"1","rq":"2026-08-31"},{"zs":"2","rq":"2026-09-07"},{"zs":"3","rq":"2026-09-14"},{"zs":"4","rq":"2026-09-21"}]""", null)
                else -> error("unexpected ${req.url}")
            }
        }

        val result = client.syncTerm(base, baseCalendar = null, today = { today })

        assertEquals(CalendarInfo(4, 4, "2026-08-31", "2026", "3"), result.calendar)
        assertEquals(4, result.blocks.size)
        assertEquals("2026-08-31", result.blocks.first().date)
        assertEquals(2, seenRequests.size)
    }

    @Test
    fun switchingSemesterUsesTargetSemesterTeachingCalendarInsteadOfOldStartDate() = runBlocking {
        val base = PUBLIC_TEACHING_ENDPOINT.substringBefore("/kbcx/")
        val cachedTerm1 = CalendarInfo(4, 20, "2026-08-31", "2026", "3")
        val client = GdustJsonTimetableClient(pack) { req ->
            val form = req.body as FormBody
            val params = (0 until form.size).associate { form.name(it) to form.value(it) }
            assertEquals("2026", params["xnm"])
            assertEquals("12", params["xqm"])
            when {
                req.url.encodedPath.endsWith("xskbcx_cxXsgrkb.html") ->
                    SessionResponse(200, """{"kbList":[{"kcmc":"春季课","xqj":"2","jcs":"3-4","zcd":"1-2周","xm":"王老师","cdmc":"B202"}]}""", null)
                req.url.encodedPath.endsWith("xskbcxZccx_cxZcByXnxq.html") ->
                    SessionResponse(200, """[{"zs":"1","rq":"2027-02-22"},{"zs":"2","rq":"2027-03-01"}]""", null)
                else -> error("unexpected ${req.url}")
            }
        }

        val result = client.syncTerm(
            base = base,
            baseCalendar = cachedTerm1,
            explicitSemester = "12",
            allowFallback = false,
            applyOverrides = { it.copy(startDate = "2026-08-31") },
            today = { LocalDate.of(2027, 2, 23) },
        )

        assertEquals("2027-02-22", result.calendar.startDate)
        assertEquals(2, result.calendar.allWeek)
        assertEquals("12", result.calendar.semester)
        assertEquals("2027-02-23", result.blocks.first().date)
    }

    @Test
    fun emptyPrimaryTermFallsBackToCandidateTermWithItsOwnCalendar() = runBlocking {
        val base = PUBLIC_TEACHING_ENDPOINT.substringBefore("/kbcx/")
        val triedKbTerms = mutableListOf<TeachingTermKey>()
        val client = GdustJsonTimetableClient(pack) { req ->
            when {
                req.url.encodedPath.endsWith("xskbcx_cxXskbcxIndex.html") ->
                    SessionResponse(200, """<select id="xqm"><option value="3">1</option><option value="12">2</option></select>""", null)
                req.url.encodedPath.endsWith("xskbcx_cxXsgrkb.html") -> {
                    val form = req.body as FormBody
                    val term = TeachingTermKey(form.value(0), form.value(1))
                    triedKbTerms += term
                    if (term == TeachingTermKey("2025", "12")) {
                        SessionResponse(200, """{"kbList":[{"kcmc":"上学期课","xqj":"1","jcs":"1-2","zcd":"1周","xm":"李老师","cdmc":"C303"}]}""", null)
                    } else {
                        SessionResponse(200, """{"kbList":[]}""", null)
                    }
                }
                req.url.encodedPath.endsWith("xskbcxZccx_cxZcByXnxq.html") -> {
                    val form = req.body as FormBody
                    assertEquals("2025", form.value(0))
                    assertEquals("12", form.value(1))
                    SessionResponse(200, """[{"zs":"1","rq":"2026-03-02"},{"zs":"2","rq":"2026-03-09"}]""", null)
                }
                else -> error("unexpected ${req.url}")
            }
        }

        val result = client.syncTerm(
            base = base,
            baseCalendar = CalendarInfo(1, 20, "2026-08-31", "2026", "3"),
            today = { today },
        )

        assertEquals(
            listOf(
                TeachingTermKey("2026", "3"),
                TeachingTermKey("2026", "12"),
                TeachingTermKey("2025", "3"),
                TeachingTermKey("2025", "12"),
            ),
            triedKbTerms,
        )
        assertEquals(CalendarInfo(2, 2, "2026-03-02", "2025", "12"), result.calendar)
        assertEquals("上学期课", result.blocks.single().name)
        assertEquals("2026-03-02", result.blocks.single().date)
    }

    @Test
    fun explicitSemesterDoesNotFallbackAndAuthFailurePropagatesImmediately() {
        val base = PUBLIC_TEACHING_ENDPOINT.substringBefore("/kbcx/")
        var calls = 0
        val emptyClient = GdustJsonTimetableClient(pack) {
            calls++
            SessionResponse(200, """{"kbList":[]}""", null)
        }

        val emptyError = assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                emptyClient.syncTerm(
                    base = base,
                    baseCalendar = CalendarInfo(1, 20, "2026-08-31", "2026", "3"),
                    explicitSemester = "12",
                    allowFallback = false,
                    today = { today },
                )
            }
        }
        assertTrue(emptyError.message.orEmpty().contains("无课"))
        assertEquals(1, calls)

        var authCalls = 0
        val authClient = GdustJsonTimetableClient(pack) { req ->
            authCalls++
            if (req.url.encodedPath.endsWith("xskbcx_cxXsgrkb.html")) {
                SessionResponse(200, """{"kbList":[]}""", null)
            } else {
                SessionResponse(302, "", "/xtgl/login_slogin.html")
            }
        }

        assertThrows(AuthFailed::class.java) {
            runBlocking {
                authClient.syncTerm(
                    base = base,
                    baseCalendar = CalendarInfo(1, 20, "2026-08-31", "2026", "3"),
                    today = { today },
                )
            }
        }
        assertEquals(2, authCalls)
    }

    @Test
    fun fallbackSkipsCandidateWhenItsTeachingCalendarIsUnavailableInsteadOfCorruptingDates() = runBlocking {
        val base = PUBLIC_TEACHING_ENDPOINT.substringBefore("/kbcx/")
        val client = GdustJsonTimetableClient(pack) { req ->
            when {
                req.url.encodedPath.endsWith("xskbcx_cxXskbcxIndex.html") ->
                    SessionResponse(200, """<select id="xqm"><option value="3">1</option><option value="12">2</option></select>""", null)
                req.url.encodedPath.endsWith("xskbcx_cxXsgrkb.html") -> {
                    val form = req.body as FormBody
                    if (form.value(0) == "2026" && form.value(1) == "3") {
                        SessionResponse(200, """{"kbList":[]}""", null)
                    } else {
                        SessionResponse(200, """{"kbList":[{"kcmc":"候选课","xqj":"1","jcs":"1-2","zcd":"1周","xm":"赵老师","cdmc":"D404"}]}""", null)
                    }
                }
                req.url.encodedPath.endsWith("xskbcxZccx_cxZcByXnxq.html") -> {
                    val form = req.body as FormBody
                    if (form.value(0) == "2026" && form.value(1) == "12") {
                        SessionResponse(500, "", null)
                    } else {
                        SessionResponse(200, """[{"zs":"1","rq":"2025-09-01"}]""", null)
                    }
                }
                else -> error("unexpected ${req.url}")
            }
        }

        val result = client.syncTerm(
            base = base,
            baseCalendar = CalendarInfo(1, 20, "2026-08-31", "2026", "3"),
            today = { today },
        )
        assertEquals("2025", result.calendar.year)
        assertEquals("3", result.calendar.semester)
        assertEquals("2025-09-01", result.calendar.startDate)
        assertNotNull(result.blocks.singleOrNull())
    }
}
