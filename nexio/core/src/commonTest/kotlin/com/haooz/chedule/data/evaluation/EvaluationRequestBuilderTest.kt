package com.haooz.chedule.data.evaluation

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EvaluationRequestBuilderTest {

    private val course = EvaluationCourse(
        securityToken = "teacher-1",
        teachingClassId = "class-1",
        teacherName = "教师",
        courseName = "课程",
        courseId = "course-1",
        courseTypeCode = "01",
        courseTypeName = "理论",
        submitStatus = "未评",
        rubricId = "rubric-1",
    )

    private val template = EvaluationTemplate(
        panelId = "panel-1",
        formId = "form-1",
        sections = listOf(
            EvaluationSection(
                id = "section-1",
                title = "学习目标",
                questions = listOf(
                    EvaluationQuestion(
                        id = "question-1",
                        text = "目标？",
                        sectionId = "section-1",
                        rubricBankId = "bank-1",
                        scoreGroupId = "group-1",
                        options = listOf(
                            EvaluationOption("option-1", "优秀"),
                            EvaluationOption("option-2", "良好"),
                        ),
                    ),
                ),
            ),
        ),
    )

    @Test
    fun `表单字段按动态题目 ID 生成并进行 URL 编码`() {
        val body = buildEvaluationBody(
            course = course,
            template = template,
            draft = EvaluationDraft(
                answers = mapOf("question-1" to "option-1"),
                comment = "很好 & 继续",
            ),
            submitting = true,
        )

        assertContains(body, "modelList%5B0%5D.pjmbmcb_id=panel-1")
        assertContains(body, "modelList%5B0%5D.xspjList%5B0%5D.childXspjList%5B0%5D.pfdjdmxmb_id=option-1")
        assertContains(body, "modelList%5B0%5D.py=%E5%BE%88%E5%A5%BD%20%26%20%E7%BB%A7%E7%BB%AD")
        assertContains(body, "modelList%5B0%5D.pjzt=1")
    }

    @Test
    fun `提交不允许缺少答案`() {
        assertFailsWith<EvaluationProtocolException> {
            buildEvaluationBody(course, template, EvaluationDraft(), submitting = true)
        }
    }

    @Test
    fun `答案选项必须属于对应题目`() {
        assertFailsWith<EvaluationProtocolException> {
            buildEvaluationBody(
                course,
                template,
                EvaluationDraft(answers = mapOf("question-1" to "not-an-option")),
                submitting = false,
            )
        }
    }

    @Test
    fun `列表请求分页参数稳定`() {
        val body = buildListBody(page = 2, pageSize = 150, nowMillis = 1234)
        assertContains(body, "queryModel.showCount=150")
        assertContains(body, "queryModel.currentPage=2")
        assertContains(body, "nd=1234")
        assertEquals(false, body.contains(" "))
    }
}
