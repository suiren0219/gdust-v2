package com.haooz.chedule.data.evaluation

/** 正方教评列表中的一门教学班。 */
data class EvaluationCourse(
    /** 正方返回的教师安全标识，提交时作为 jgh_id 使用。 */
    val securityToken: String,
    val teachingClassId: String,
    val teacherName: String,
    val courseName: String,
    val courseId: String,
    val courseTypeCode: String,
    val courseTypeName: String,
    val submitStatus: String,
    val rubricId: String? = null,
)

data class EvaluationCoursePage(
    val currentPage: Int,
    val totalPage: Int,
    val totalCount: Int,
    val items: List<EvaluationCourse>,
)

data class EvaluationOption(
    val id: String,
    val label: String,
)

data class EvaluationQuestion(
    val id: String,
    val text: String,
    val sectionId: String,
    val rubricBankId: String?,
    val scoreGroupId: String?,
    val options: List<EvaluationOption>,
)

data class EvaluationSection(
    val id: String,
    val title: String,
    val questions: List<EvaluationQuestion>,
)

data class EvaluationTemplate(
    val panelId: String,
    val formId: String?,
    val targetCode: String = "01",
    val sections: List<EvaluationSection>,
) {
    val questions: List<EvaluationQuestion>
        get() = sections.flatMap { it.questions }

    val questionCount: Int
        get() = questions.size
}

data class EvaluationDraft(
    val answers: Map<String, String> = emptyMap(),
    val comment: String = "",
)

data class EvaluationOperationResult(
    val code: Int,
    val body: String,
) {
    val isSuccessful: Boolean
        get() = code in 200..299
}

/** 由宿主注入的教务 HTTP 传输，不在 SDK 内创建登录态或保存 Cookie。 */
interface EvaluationTransport {
    suspend fun post(
        path: String,
        body: String,
        contentType: String = FORM_CONTENT_TYPE,
    ): EvaluationOperationResult
}

const val FORM_CONTENT_TYPE = "application/x-www-form-urlencoded;charset=UTF-8"

open class EvaluationException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

class EvaluationAuthenticationException(message: String) : EvaluationException(message)

class EvaluationProtocolException(message: String, cause: Throwable? = null) : EvaluationException(message, cause)

class EvaluationHttpException(
    val endpoint: String,
    val responseCode: Int,
    message: String,
) : EvaluationException(message)
