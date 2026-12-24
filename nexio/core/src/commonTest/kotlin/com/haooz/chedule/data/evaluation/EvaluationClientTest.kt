package com.haooz.chedule.data.evaluation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.test.runTest

class EvaluationClientTest {

    private class FakeTransport(
        private val responses: Map<String, EvaluationOperationResult>,
    ) : EvaluationTransport {
        val calls = mutableListOf<Pair<String, String>>()

        override suspend fun post(
            path: String,
            body: String,
            contentType: String,
        ): EvaluationOperationResult {
            calls += path to body
            return responses[path] ?: error("没有为 $path 配置响应")
        }
    }

    @Test
    fun `列表响应解析为课程模型`() = runTest {
        val fake = FakeTransport(
            mapOf(
                EvaluationEndpoints.list to EvaluationOperationResult(
                    200,
                    """
                    {"currentPage":1,"totalPage":1,"totalCount":1,"items":[
                      {"jgh_id":"teacher-token","jxb_id":"class-1","jzgmc":"教师","kcmc":"课程",
                       "kch_id":"course-1","xsdm":"01","xsmc":"理论","tjztmc":"未评","pjmbmcb_id":"rubric-1"}
                    ]}
                    """.trimIndent(),
                ),
            ),
        )
        val client = EvaluationClient(fake, nowMillis = { 99L })

        val page = client.listCourses()

        assertEquals(1, page.totalCount)
        assertEquals("课程", page.items.single().courseName)
        assertEquals("teacher-token", page.items.single().securityToken)
        assertEquals(1, fake.calls.size)
        assertEquals(EvaluationEndpoints.list, fake.calls.single().first)
        assertEquals(true, fake.calls.single().second.contains("nd=99"))
    }

    @Test
    fun `登录页响应转换为认证异常`() = runTest {
        val fake = FakeTransport(
            mapOf(
                EvaluationEndpoints.list to EvaluationOperationResult(
                    200,
                    "<html><title>用户登录</title></html>",
                ),
            ),
        )

        assertFailsWith<EvaluationAuthenticationException> {
            EvaluationClient(fake).listCourses()
        }
    }

    @Test
    fun `HTTP 200 登录页仍识别为会话失效`() = runTest {
        val fake = FakeTransport(
            mapOf(
                EvaluationEndpoints.submit to EvaluationOperationResult(
                    200,
                    "<html><title>登录系统</title></html>",
                ),
            ),
        )
        val course = EvaluationCourse("t", "c", "教师", "课程", "k", "01", "理论", "未评")
        val template = EvaluationTemplate(
            panelId = "p",
            formId = null,
            sections = listOf(
                EvaluationSection(
                    "s",
                    "",
                    listOf(
                        EvaluationQuestion("q", "", "s", null, null, listOf(EvaluationOption("o", "优秀"))),
                    ),
                ),
            ),
        )

        assertFailsWith<EvaluationAuthenticationException> {
            EvaluationClient(fake).submit(course, template, EvaluationDraft(mapOf("q" to "o")))
        }
    }

    @Test
    fun `保存和提交分别调用固定端点`() = runTest {
        val fake = FakeTransport(
            mapOf(
                EvaluationEndpoints.save to EvaluationOperationResult(200, "保存成功"),
                EvaluationEndpoints.submit to EvaluationOperationResult(200, "提交成功"),
            ),
        )
        val course = EvaluationCourse("t", "c", "教师", "课程", "k", "01", "理论", "未评")
        val template = EvaluationTemplate(
            panelId = "p",
            formId = null,
            sections = listOf(
                EvaluationSection(
                    "s",
                    "",
                    listOf(
                        EvaluationQuestion(
                            "q",
                            "",
                            "s",
                            null,
                            null,
                            listOf(EvaluationOption("o", "优秀")),
                        ),
                    ),
                ),
            ),
        )
        val draft = EvaluationDraft(mapOf("q" to "o"), "评语")
        val client = EvaluationClient(fake)

        client.save(course, template, draft)
        client.submit(course, template, draft)

        assertEquals(
            listOf(EvaluationEndpoints.save, EvaluationEndpoints.submit),
            fake.calls.map { it.first },
        )
    }
}
