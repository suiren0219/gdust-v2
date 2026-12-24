package com.haooz.chedule.data.evaluation

private const val LIST_PATH = "xspjgl/xspj_cxXspjIndex.html?doType=query&gnmkdm=N401605"
private const val DETAIL_PATH = "xspjgl/xspj_cxXspjDisplay.html?gnmkdm=N401605"
private const val SAVE_PATH = "xspjgl/xspj_bcXspj.html?gnmkdm=N401605"
private const val SUBMIT_PATH = "xspjgl/xspj_tjXspj.html?gnmkdm=N401605"

internal object EvaluationEndpoints {
    const val list = LIST_PATH
    const val detail = DETAIL_PATH
    const val save = SAVE_PATH
    const val submit = SUBMIT_PATH
}

internal class FormBodyBuilder {
    private val pairs = mutableListOf<Pair<String, String>>()

    fun put(key: String, value: String?): FormBodyBuilder {
        if (value != null) pairs += key to value
        return this
    }

    fun build(): String = pairs.joinToString("&") { (key, value) ->
        "${formEncode(key)}=${formEncode(value)}"
    }
}

private fun formEncode(value: String): String {
    val bytes = value.encodeToByteArray()
    val out = StringBuilder(bytes.size)
    for (byte in bytes) {
        val code = byte.toInt() and 0xff
        if (code in 0x30..0x39 || code in 0x41..0x5a || code in 0x61..0x7a || code == 0x2d || code == 0x2e || code == 0x5f || code == 0x7e) {
            out.append(code.toChar())
        } else {
            out.append('%')
            out.append(HEX[(code ushr 4) and 0x0f])
            out.append(HEX[code and 0x0f])
        }
    }
    return out.toString()
}

private const val HEX = "0123456789ABCDEF"

internal fun buildListBody(
    page: Int,
    pageSize: Int,
    nowMillis: Long,
): String = FormBodyBuilder()
    .put("_search", "false")
    .put("nd", nowMillis.toString())
    .put("queryModel.showCount", pageSize.toString())
    .put("queryModel.currentPage", page.toString())
    .put("queryModel.sortName", "")
    .put("queryModel.sortOrder", "asc")
    .put("time", "1")
    .build()

internal fun buildDetailBody(course: EvaluationCourse): String = FormBodyBuilder()
    .put("jgh_id", course.securityToken)
    .put("jxb_id", course.teachingClassId)
    .put("kch_id", course.courseId)
    .put("xsdm", course.courseTypeCode)
    .put("pjmbmcb_id", course.rubricId)
    .build()

internal fun buildEvaluationBody(
    course: EvaluationCourse,
    template: EvaluationTemplate,
    draft: EvaluationDraft,
    submitting: Boolean,
): String {
    validateDraft(template, draft, submitting)

    val body = FormBodyBuilder()
        .put("ztpjbl", "100")
        .put("jszdpjbl", "0")
        .put("xykzpjbl", "0")
        .put("jxb_id", course.teachingClassId)
        .put("kch_id", course.courseId)
        .put("jgh_id", course.securityToken)
        .put("xsdm", course.courseTypeCode)
        .put("modelList[0].pjmbmcb_id", template.panelId)
        .put("modelList[0].pjdxdm", template.targetCode)
        .put("modelList[0].py", draft.comment)
        .put("modelList[0].xspfb_id", template.formId)
        .put("modelList[0].pjzt", if (submitting) "1" else "0")
        .put("tjzt", "0")

    template.sections.forEachIndexed { sectionIndex, section ->
        val sectionPrefix = "modelList[0].xspjList[$sectionIndex]"
        body.put("$sectionPrefix.pjzbxm_id", section.id)
        section.questions.forEachIndexed { questionIndex, question ->
            val prefix = "$sectionPrefix.childXspjList[$questionIndex]"
            body.put("$prefix.zsmbmcb_id", question.scoreGroupId)
            body.put("$prefix.pjzbxm_id", question.id)
            body.put("$prefix.pfdjdmb_id", question.rubricBankId)
            body.put("$prefix.pfdjdmxmb_id", draft.answers[question.id])
        }
    }
    return body.build()
}

private fun validateDraft(
    template: EvaluationTemplate,
    draft: EvaluationDraft,
    submitting: Boolean,
) {
    if (draft.comment.length > 500) {
        throw EvaluationProtocolException("评语不能超过 500 个字符")
    }
    val questions = template.questions.associateBy { it.id }
    val unknown = draft.answers.keys - questions.keys
    if (unknown.isNotEmpty()) {
        throw EvaluationProtocolException("答案包含未知题目: ${unknown.joinToString()}")
    }
    val invalidOptions = draft.answers.entries.filter { (questionId, optionId) ->
        questions.getValue(questionId).options.none { it.id == optionId }
    }
    if (invalidOptions.isNotEmpty()) {
        throw EvaluationProtocolException("答案包含不属于题目的选项")
    }
    if (submitting) {
        val missing = questions.keys - draft.answers.keys
        if (missing.isNotEmpty()) {
            throw EvaluationProtocolException("提交前仍有 ${missing.size} 道题未作答")
        }
    }
}
