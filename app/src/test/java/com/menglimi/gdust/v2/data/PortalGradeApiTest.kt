package com.menglimi.gdust.v2.data

import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** 直接注入合成 SessionResponse；不会创建网络客户端、连接学校或使用真实凭据。 */
class PortalGradeApiTest {
    @Test fun twoReadOnlyGetsUseFixedPortalEndpointsAndEncodeParametersOnce() = runBlocking<Unit> {
        val requests = mutableListOf<Request>()
        val job = "synthetic +/&?=#%学生"
        val report = scoreApi(EMPTY_DATA, requests).load(TOKEN, job, YEAR, "3")

        assertEquals(GradeReport(emptyList(), 0), report)
        assertEquals(2, requests.size)
        assertEquals(listOf("GET", "GET"), requests.map { it.method })
        assertEquals(listOf(MODE_PATH, SCORE_PATH), requests.map { it.url.encodedPath })
        assertTrue("两次请求都必须是门户 HTTPS 默认端口", requests.all {
            it.url.scheme == "https" && it.url.host == HOST && it.url.port == 443
        })
        requests.forEach { request ->
            assertTrue("请求必须通过固定地址白名单", PortalGradeApi.allowsRequest(request.url))
            assertNull("只读 GET 不得携带请求体", request.body)
            assertEquals(TOKEN, request.header("TOKEN"))
            assertEquals("application/json", request.header("Accept"))
            assertNull("门户成绩不使用教务 Cookie", request.header("Cookie"))
            assertNull("不得混用其他认证头", request.header("Authorization"))
            assertEquals("", request.url.username)
            assertEquals("", request.url.password)
            assertFalse("TOKEN 不得写入 URL", request.url.toString().contains(TOKEN))
        }
        assertNull("模式查询不得携带成绩参数", requests[0].url.encodedQuery)
        assertEquals(setOf("jobNumber", "year", "semester"), requests[1].url.queryParameterNames)
        assertEquals(job, requests[1].url.queryParameter("jobNumber"))
        assertEquals("2026-2027", requests[1].url.queryParameter("year"))
        assertEquals("1", requests[1].url.queryParameter("semester"))
        assertEquals(
            "jobNumber=synthetic%20%2B%2F%26%3F%3D%23%25%E5%AD%A6%E7%94%9F&year=2026-2027&semester=1",
            requests[1].url.encodedQuery,
        )
    }

    @Test fun firstSemesterMapsToOneAndKeepsSelectedTermInReport() = runBlocking<Unit> {
        val requests = mutableListOf<Request>()
        val report = scoreApi("""{"courseScoreListVOS":[$VALID_COURSE]}""", requests)
            .load(TOKEN, JOB, "1999", "3")

        assertEquals(2, requests.size)
        assertEquals("1999-2000", requests[1].url.queryParameter("year"))
        assertEquals("1", requests[1].url.queryParameter("semester"))
        assertEquals(expectedGrade(year = "1999"), report.entries.single())
    }

    @Test fun secondSemesterMapsToTwoAndKeepsSelectedTermInReport() = runBlocking<Unit> {
        val requests = mutableListOf<Request>()
        val report = scoreApi("""{"courseScoreListVOS":[$VALID_COURSE]}""", requests)
            .load(TOKEN, JOB, YEAR, "12")

        assertEquals(2, requests.size)
        assertEquals("2026-2027", requests[1].url.queryParameter("year"))
        assertEquals("2", requests[1].url.queryParameter("semester"))
        assertEquals(expectedGrade(semester = "12"), report.entries.single())
    }

    @Test fun schoolTextScoresRemainOriginalAndDoNotProduceDerivedGpa() = runBlocking<Unit> {
        val scores = listOf("合格", "缓考", "优秀")
        val rows = scores.mapIndexed { index, score ->
            """{"name":"合成课程$index","finalScore":"$score","xf":"2.0","jd":"免修"}"""
        }
        val report = scoreApi("""{"courseScoreListVOS":[${rows.joinToString(",")}]}""")
            .load(TOKEN, JOB, YEAR, "3")

        assertEquals(3, report.total)
        assertEquals(scores.mapIndexed { index, score ->
            expectedGrade(name = "合成课程$index", score = score, gradePoint = "免修")
        }, report.entries)
        assertNull("没有学校 gpa 时不得根据文本成绩或课程绩点推导", report.averageGradePoint)
    }

    @Test fun numericScoreCreditsGradePointAndGpaKeepOriginalLexemes() = runBlocking<Unit> {
        val data = """{"courseScoreListVOS":[{"name":"合成课程","finalScore":91.00,"xf":1.50,"jd":4.00}],"gpa":3.750}"""
        val report = scoreApi(data).load(TOKEN, JOB, YEAR, "3")

        assertEquals(1, report.total)
        assertEquals(expectedGrade(score = "91.00", credits = "1.50", gradePoint = "4.00"), report.entries.single())
        assertEquals("3.750", report.averageGradePoint)
    }

    @Test fun schoolReportedTextGpaIsPreservedInsteadOfRecomputed() = runBlocking<Unit> {
        val data = """{"courseScoreListVOS":[{"name":"合成课程","finalScore":"缓考","xf":"3.00","jd":"0.00"}],"gpa":"3.500"}"""
        val report = scoreApi(data).load(TOKEN, JOB, YEAR, "3")

        assertEquals("缓考", report.entries.single().score)
        assertEquals("0.00", report.entries.single().gradePoint)
        assertEquals("3.500", report.averageGradePoint)
    }

    @Test fun explicitNullCourseListIsAnEmptySuccessfulReportWithSchoolGpa() = runBlocking<Unit> {
        val requests = mutableListOf<Request>()
        val report = scoreApi("""{"courseScoreListVOS":null,"gpa":"3.50"}""", requests)
            .load(TOKEN, JOB, YEAR, "3")

        assertEquals(GradeReport(emptyList(), 0, "3.50"), report)
        assertEquals(2, requests.size)
    }

    @Test fun explicitEmptyCourseListIsAnEmptySuccessfulReport() = runBlocking<Unit> {
        val requests = mutableListOf<Request>()
        val report = scoreApi(EMPTY_DATA, requests).load(TOKEN, JOB, YEAR, "3")

        assertEquals(GradeReport(emptyList(), 0), report)
        assertEquals(2, requests.size)
    }

    @Test fun explicitNullScoreAndOptionalValuesStayEmptyWithoutInventingGpa() = runBlocking<Unit> {
        val data = """{"courseScoreListVOS":[{"name":"合成课程","finalScore":null,"xf":null,"jd":null}],"gpa":null}"""
        val report = scoreApi(data).load(TOKEN, JOB, YEAR, "3")

        assertEquals(expectedGrade(score = "", credits = "", gradePoint = ""), report.entries.single())
        assertNull(report.averageGradePoint)
    }

    @Test fun missingGradeFieldsNeverBecomeAnEmptySuccessfulReport() {
        for (data in listOf(
            "{}", """{"gpa":"3.50"}""",
            """{"courseScoreListVOS":[{}]}""",
            """{"courseScoreListVOS":[{"finalScore":"合格"}]}""",
            """{"courseScoreListVOS":[{"name":"合成课程","xf":"2.0","jd":"4.0"}]}""",
        )) {
            assertGradeFailure(response(envelope(data)), 2, GradeFailure.PORTAL_STRUCTURE)
        }
    }

    @Test fun wrongCourseListTypesNeverBecomeAnEmptySuccessfulReport() {
        for (list in listOf("false", "0", "\"\"", "\"合成响应标记\"", "{}")) {
            assertGradeFailure(response(envelope("""{"courseScoreListVOS":$list}""")), 2,
                GradeFailure.PORTAL_STRUCTURE)
        }
    }

    @Test fun wrongCourseFieldTypesAreRejectedInsteadOfGuessed() {
        val invalidCourses = listOf(
            """{"name":null,"finalScore":"合格"}""",
            """{"name":" ","finalScore":"合格"}""",
            """{"name":123,"finalScore":"合格"}""",
            """{"name":true,"finalScore":"合格"}""",
            """{"name":[],"finalScore":"合格"}""",
            """{"name":{},"finalScore":"合格"}""",
            """{"name":"合成课程","finalScore":true}""",
            """{"name":"合成课程","finalScore":[]}""",
            """{"name":"合成课程","finalScore":{}}""",
            """{"name":"合成课程","finalScore":"合格","xf":false}""",
            """{"name":"合成课程","finalScore":"合格","xf":[]}""",
            """{"name":"合成课程","finalScore":"合格","xf":{}}""",
            """{"name":"合成课程","finalScore":"合格","jd":true}""",
            """{"name":"合成课程","finalScore":"合格","jd":[]}""",
            """{"name":"合成课程","finalScore":"合格","jd":{}}""",
        )
        for (course in invalidCourses) {
            assertGradeFailure(response(envelope("""{"courseScoreListVOS":[$course]}""")), 2,
                GradeFailure.PORTAL_STRUCTURE)
        }
    }

    @Test fun partiallyBadRecordsRejectTheWholeReportWithoutSkippingEntries() {
        for (bad in listOf("null", "[]", "false", "123", "\"合成响应标记\"", "{}",
            """{"name":"损坏课程"}""", """{"name":"损坏课程","finalScore":{}}""")) {
            for (rows in listOf("$VALID_COURSE,$bad", "$bad,$VALID_COURSE")) {
                assertGradeFailure(response(envelope("""{"courseScoreListVOS":[$rows]}""")), 2,
                    GradeFailure.PORTAL_STRUCTURE)
            }
        }
    }

    @Test fun wrongGpaTypesCannotHideBehindAnOtherwiseValidOrEmptyReport() {
        for (gpa in listOf("true", "false", "[]", "{}")) {
            for (rows in listOf("[]", "[$VALID_COURSE]")) {
                assertGradeFailure(response(envelope("""{"courseScoreListVOS":$rows,"gpa":$gpa}""")), 2,
                    GradeFailure.PORTAL_STRUCTURE)
            }
        }
    }

    @Test fun malformedJsonFailsAtEitherStageInsteadOfBecomingEmptySuccess() {
        for (stage in 1..2) {
            val validBody = if (stage == 1) MODE_BODY else envelope(EMPTY_DATA)
            for (body in listOf(
                "", "{", "null", "[]", "false", "0", "\"合成响应标记\"", "合成响应标记",
                "<html>合成响应标记</html>",
                "{code:0,data:{isOpen:false}}", "{'code':0,'data':{'isOpen':false}}",
                "$validBody$validBody", "$validBody 合成响应标记", "$validBody/*合成响应标记*/",
                validBody.replace("\"code\":0", "\"code\":0,"),
            )) {
                assertGradeFailure(response(body), stage, GradeFailure.PORTAL_STRUCTURE)
            }
        }
    }

    @Test fun missingOrWrongEnvelopeDataFailsAtEitherStage() {
        for (stage in 1..2) {
            for (body in listOf(
                """{"code":0}""", """{"code":0,"data":null}""", """{"code":0,"data":[]}""",
                """{"code":0,"data":false}""", """{"code":0,"data":1}""",
                """{"code":0,"data":"合成响应标记"}""",
            )) {
                assertGradeFailure(response(body), stage, GradeFailure.PORTAL_STRUCTURE)
            }
        }
    }

    @Test fun businessRejectionOrMissingSuccessCannotReturnEmptyGradesAtEitherStage() {
        val rejectedEnvelopes = listOf(
            "{}", """{"code":500}""", """{"code":null}""", """{"code":false}""",
            """{"code":0.5}""", """{"code":"未知"}""", """{"code":[]}""", """{"code":{}}""",
            """{"success":false}""", """{"code":0,"success":false}""",
            """{"code":0,"success":null}""", """{"code":0,"success":"true"}""",
            """{"code":0,"success":1}""", """{"code":0,"success":[]}""", """{"code":0,"success":{}}""",
        )
        for (stage in 1..2) {
            val data = if (stage == 1) MODE_DATA else EMPTY_DATA
            for (rejected in rejectedEnvelopes) {
                val root = JsonParser.parseString(rejected).asJsonObject.apply {
                    add("data", JsonParser.parseString(data))
                    addProperty("msg", PRIVATE_MARKER)
                }
                assertGradeFailure(response(root.toString()), stage, GradeFailure.PORTAL_RESPONSE)
            }
        }
    }

    @Test fun explicitBooleanSuccessAndZeroBusinessCodeAreAccepted() = runBlocking<Unit> {
        for (header in listOf("""{"success":true}""", """{"code":0}""", """{"code":"0"}""",
            """{"code":0,"success":true}""")) {
            fun body(data: String) = JsonParser.parseString(header).asJsonObject.apply {
                add("data", JsonParser.parseString(data))
            }.toString()
            val requests = mutableListOf<Request>()
            val client = queuedApi(listOf(response(body(MODE_DATA)), response(body(EMPTY_DATA))), requests)

            assertEquals(GradeReport(emptyList(), 0), client.load(TOKEN, JOB, YEAR, "3"))
            assertEquals(2, requests.size)
        }
    }

    @Test fun subscriptionModeTrueStopsBeforeAnyGradeQuery() {
        val requests = mutableListOf<Request>()
        val client = queuedApi(listOf(response(envelope("""{"isOpen":true}""")), response(envelope(EMPTY_DATA))), requests)
        val error = assertThrows(GradeLoadException::class.java) { runBlocking {
            client.load(TOKEN, JOB, YEAR, "3")
        } }

        assertEquals(GradeFailure.PORTAL_SUBSCRIPTION, error.reason)
        assertEquals(1, requests.size)
        assertEquals(MODE_PATH, requests.single().url.encodedPath)
        assertTrue("订阅限制应提示官方入口而非静默空成功", error.message.orEmpty().contains("订阅"))
    }

    @Test fun missingOrWrongModeFormatStopsBeforeAnyGradeQuery() {
        for (data in listOf("{}", """{"isOpen":null}""", """{"isOpen":"false"}""",
            """{"isOpen":"true"}""", """{"isOpen":0}""", """{"isOpen":1}""",
            """{"isOpen":[]}""", """{"isOpen":{}}""")) {
            assertGradeFailure(response(envelope(data)), 1, GradeFailure.PORTAL_STRUCTURE)
        }
    }

    @Test fun http401IsAuthenticationFailureAtEitherStage() {
        for (stage in 1..2) {
            assertAuthFailure(SessionResponse(401, PRIVATE_MARKER, null), stage, 401)
        }
    }

    @Test fun http500AndOtherServerErrorsStayResponseFailuresEvenWithBadJson() {
        for (stage in 1..2) {
            for (status in listOf(500, 502, 503)) {
                for (body in listOf("{$PRIVATE_MARKER", "<html>$PRIVATE_MARKER</html>",
                    envelope(if (stage == 1) MODE_DATA else EMPTY_DATA))) {
                    assertGradeFailure(SessionResponse(status, body, null), stage, GradeFailure.PORTAL_RESPONSE)
                }
            }
        }
    }

    @Test fun expiredSessionBusinessCodesOverrideHttpErrorsAtEitherStage() {
        for (stage in 1..2) {
            for ((status, body, code) in listOf(
                Triple(200, """{"code":116,"msg":"$PRIVATE_MARKER","data":null}""", 116),
                Triple(200, """{"code":117,"msg":"$PRIVATE_MARKER","data":null}""", 117),
                Triple(200, """{"code":"117","msg":"$PRIVATE_MARKER","data":null}""", 117),
                Triple(500, """{"code":117,"msg":"$PRIVATE_MARKER","data":null}""", 117),
                Triple(401, """{"code":117,"msg":"$PRIVATE_MARKER","data":null}""", 117),
            )) {
                assertAuthFailure(SessionResponse(status, body, null), stage, code)
            }
        }
    }

    @Test fun portal401BusinessCodeCannotBecomeEmptySuccessAtEitherStage() {
        for (stage in 1..2) {
            val data = if (stage == 1) MODE_DATA else EMPTY_DATA
            for (code in listOf("401", "\"401\"")) {
                assertAuthFailure(response("""{"code":$code,"success":true,"msg":"$PRIVATE_MARKER","data":$data}"""),
                    stage, 401)
            }
        }
    }

    @Test fun cancellationDuringEitherRequestIsPropagatedUnchanged() {
        for (stage in 1..2) {
            val cancelled = CancellationException("合成测试取消")
            val requests = mutableListOf<Request>()
            val client = PortalGradeApi { request ->
                requests += request
                if (requests.size == stage) throw cancelled
                response(MODE_BODY)
            }
            val actual = assertThrows(CancellationException::class.java) { runBlocking {
                client.load(TOKEN, JOB, YEAR, "3")
            } }

            assertSame("不得吞掉取消或包装成成绩加载失败", cancelled, actual)
            assertEquals(stage, requests.size)
            assertEquals(listOf(MODE_PATH, SCORE_PATH).take(stage), requests.map { it.url.encodedPath })
        }
    }

    @Test fun allowsRequestAcceptsBothExactHttpsPortalEndpoints() {
        for (path in listOf(MODE_PATH, SCORE_PATH)) {
            for (url in listOf("https://$HOST$path", "https://$HOST:443$path?jobNumber=synthetic&year=2026-2027&semester=1")) {
                assertTrue("固定 HTTPS 门户地址应允许", PortalGradeApi.allowsRequest(url.toHttpUrl()))
            }
        }
    }

    @Test fun allowsRequestRejectsOtherDomainsAndEveryUnrelatedPath() {
        for (host in listOf("example.invalid", "cas.gdust.edu.cn", "portal.gdust.edu.cn.example.invalid", "sub.$HOST")) {
            for (path in listOf(MODE_PATH, SCORE_PATH)) {
                assertFalse("其他域名不得获得门户 TOKEN", PortalGradeApi.allowsRequest("https://$host$path".toHttpUrl()))
            }
        }
        for (path in listOf("/", "/smart-admin-api/user/login", "/smart-admin-api/app/zf/subscribe_school_score",
            "$MODE_PATH/", "$SCORE_PATH/", "$SCORE_PATH/extra", "/prefix$SCORE_PATH",
            "/smart-admin-api/app/zf%2Fget_school_score")) {
            assertFalse("其他路径不得获得门户 TOKEN", PortalGradeApi.allowsRequest("https://$HOST$path".toHttpUrl()))
        }
    }

    @Test fun allowsRequestRejectsHttpNondefaultPortsAndUrlCredentials() {
        for (path in listOf(MODE_PATH, SCORE_PATH)) {
            for (url in listOf(
                "http://$HOST$path", "http://$HOST:443$path", "https://$HOST:80$path",
                "https://$HOST:444$path", "https://$HOST:8443$path",
                "https://synthetic-user@$HOST$path", "https://synthetic-user:synthetic-password@$HOST$path",
                "https://:synthetic-password@$HOST$path",
            )) {
                assertFalse("不安全协议、端口或 URL 凭据必须拒绝", PortalGradeApi.allowsRequest(url.toHttpUrl()))
            }
        }
    }

    @Test fun oldGradeReportSnapshotWithoutGpaRemainsCompatible() {
        val oldJson = """{"data":{"entries":[{"year":"2026","semester":"3","yearLabel":"2026-2027","semesterLabel":"第一学期","courseCode":"","courseName":"合成课程","courseNature":"","score":"合格","credits":"2.0","gradePoint":"","creditGradePoint":"","examType":"","department":""}],"total":1},"updatedAt":$UPDATED_AT}"""
        assertFalse("旧快照确实不包含新增平均绩点字段",
            JsonParser.parseString(oldJson).asJsonObject.getAsJsonObject("data").has("averageGradePoint"))

        val restored = requireNotNull(DataSnapshots.grades(oldJson, YEAR, "3"))

        assertEquals(DataSnapshot(GradeReport(listOf(expectedGrade()), 1), UPDATED_AT), restored)
        assertNull(restored.data.averageGradePoint)
        assertEquals(restored, DataSnapshots.grades(DataSnapshots.encode(restored), YEAR, "3"))
    }

    @Test fun newSchoolGpaRoundTripsThroughDataSnapshotsWithoutLosingPrecision() = runBlocking<Unit> {
        for ((semester, gpaJson, expectedGpa) in listOf(
            Triple("3", "3.750", "3.750"), Triple("12", "\"4.00\"", "4.00"),
        )) {
            val report = scoreApi("""{"courseScoreListVOS":[$VALID_COURSE],"gpa":$gpaJson}""")
                .load(TOKEN, JOB, YEAR, semester)
            val snapshot = DataSnapshot(report, UPDATED_AT)
            val json = DataSnapshots.encode(snapshot)
            val restored = requireNotNull(DataSnapshots.grades(json, YEAR, semester))

            assertEquals(expectedGpa,
                JsonParser.parseString(json).asJsonObject.getAsJsonObject("data").get("averageGradePoint").asString)
            assertEquals(snapshot, restored)
            assertEquals(UPDATED_AT, restored.updatedAt)
            assertEquals(expectedGpa, restored.data.averageGradePoint)
            assertEquals(expectedGrade(semester = semester), restored.data.entries.single())
        }
    }

    private fun scoreApi(data: String, requests: MutableList<Request> = mutableListOf()): PortalGradeApi =
        queuedApi(listOf(response(MODE_BODY), response(envelope(data))), requests)

    private fun queuedApi(responses: List<SessionResponse>, requests: MutableList<Request>): PortalGradeApi =
        PortalGradeApi { request ->
            requests += request
            assertTrue("出现未预期的额外门户请求", requests.size <= responses.size)
            responses[requests.lastIndex]
        }

    private fun failureApi(reply: SessionResponse, stage: Int, requests: MutableList<Request>): PortalGradeApi =
        queuedApi(if (stage == 1) listOf(reply, response(envelope(EMPTY_DATA))) else listOf(response(MODE_BODY), reply), requests)

    private fun assertGradeFailure(reply: SessionResponse, stage: Int, reason: GradeFailure) {
        val requests = mutableListOf<Request>()
        val error = assertThrows(GradeLoadException::class.java) { runBlocking {
            failureApi(reply, stage, requests).load(TOKEN, JOB, YEAR, "3")
        } }
        assertEquals("错误分类必须准确，阶段 $stage", reason, error.reason)
        assertEquals("失败后不得继续查询，阶段 $stage", stage, requests.size)
        assertEquals(listOf(MODE_PATH, SCORE_PATH).take(stage), requests.map { it.url.encodedPath })
        assertFalse("错误提示不得泄露合成响应原文", error.message.orEmpty().contains(PRIVATE_MARKER))
    }

    private fun assertAuthFailure(reply: SessionResponse, stage: Int, code: Int) {
        val requests = mutableListOf<Request>()
        val error = assertThrows(AuthFailed::class.java) { runBlocking {
            failureApi(reply, stage, requests).load(TOKEN, JOB, YEAR, "3")
        } }
        assertEquals(code, error.code)
        assertEquals("认证失败后不得继续查询，阶段 $stage", stage, requests.size)
        assertEquals(listOf(MODE_PATH, SCORE_PATH).take(stage), requests.map { it.url.encodedPath })
        assertFalse("认证错误不得泄露合成响应原文", error.message.orEmpty().contains(PRIVATE_MARKER))
    }

    private fun expectedGrade(
        year: String = YEAR,
        semester: String = "3",
        name: String = "合成课程",
        score: String = "合格",
        credits: String = "2.0",
        gradePoint: String = "",
    ) = TeachingGrade(
        year = year, semester = semester, yearLabel = "$year-${year.toInt() + 1}",
        semesterLabel = if (semester == "3") "第一学期" else "第二学期",
        courseCode = "", courseName = name, courseNature = "", score = score, credits = credits,
        gradePoint = gradePoint, creditGradePoint = "", examType = "", department = "",
    )

    private fun response(body: String) = SessionResponse(200, body, null)
    private fun envelope(data: String) = """{"code":0,"data":$data}"""

    private companion object {
        const val HOST = "portal.gdust.edu.cn"
        const val MODE_PATH = "/smart-admin-api/app/zf/is_open_subscription_school_score"
        const val SCORE_PATH = "/smart-admin-api/app/zf/get_school_score"
        const val MODE_DATA = """{"isOpen":false}"""
        const val MODE_BODY = """{"code":0,"data":{"isOpen":false}}"""
        const val EMPTY_DATA = """{"courseScoreListVOS":[]}"""
        const val VALID_COURSE = """{"name":"合成课程","finalScore":"合格","xf":"2.0","jd":""}"""
        const val TOKEN = "synthetic-portal-token+/="
        const val JOB = "synthetic-student"
        const val YEAR = "2026"
        const val UPDATED_AT = 1_800_000_000_123L
        const val PRIVATE_MARKER = "合成响应标记"
    }
}
