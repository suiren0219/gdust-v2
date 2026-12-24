package com.haooz.chedule.data.evaluation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class EvaluationHtmlParserTest {

    @Test
    fun `动态解析问卷分组题目和选项`() {
        val template = EvaluationHtmlParser.parse(
            """
            <div class="panel panel-pjdx" data-pjmbmcb_id="panel-1" data-xspfb_id="form-1">
              <blockquote><p>学习目标</p></blockquote>
              <table data-pjzbxm_id="section-1">
                <tr class="tr-xspj" data-pjzbxm_id="question-1">
                  <td>*课程目标 &amp; 考核要求</td>
                  <td>
                    <label class="radio-inline"><input type="radio" data-pfdjdmxmb_id="option-good" data-pfdjdmb_id="bank-1" data-zsmbmcb_id="group-1">优秀</label>
                    <label class="radio-inline"><input type="radio" data-pfdjdmxmb_id="option-ok">合格</label>
                  </td>
                </tr>
              </table>
            </div>
            """.trimIndent(),
        )

        assertEquals("panel-1", template.panelId)
        assertEquals("form-1", template.formId)
        assertEquals(1, template.sections.size)
        assertEquals("学习目标", template.sections.single().title)
        val question = template.questions.single()
        assertEquals("question-1", question.id)
        assertEquals("*课程目标 & 考核要求", question.text)
        assertEquals("bank-1", question.rubricBankId)
        assertEquals("group-1", question.scoreGroupId)
        assertEquals(listOf("option-good", "option-ok"), question.options.map { it.id })
        assertEquals(listOf("优秀", "合格"), question.options.map { it.label })
    }

    @Test
    fun `缺少题目时拒绝协议响应`() {
        assertFailsWith<EvaluationProtocolException> {
            EvaluationHtmlParser.parse(
                "<div class=\"panel-pjdx\" data-pjmbmcb_id=\"panel\"><p>empty</p></div>",
            )
        }
    }

    @Test
    fun `可以解析多个分组`() {
        val html = """
            <div class="panel-pjdx" data-pjmbmcb_id="p">
              <blockquote><p>A</p></blockquote>
              <table data-pjzbxm_id="a"><tr class="tr-xspj" data-pjzbxm_id="q-a"><td>A?</td><td><input data-pfdjdmxmb_id="a-1"></td></tr></table>
              <blockquote><p>B</p></blockquote>
              <table data-pjzbxm_id="b"><tr class="tr-xspj" data-pjzbxm_id="q-b"><td>B?</td><td><input data-pfdjdmxmb_id="b-1"></td></tr></table>
            </div>
        """.trimIndent()

        val template = EvaluationHtmlParser.parse(html)
        assertEquals(listOf("a", "b"), template.sections.map { it.id })
        assertTrue(template.questionCount == 2)
    }
}
