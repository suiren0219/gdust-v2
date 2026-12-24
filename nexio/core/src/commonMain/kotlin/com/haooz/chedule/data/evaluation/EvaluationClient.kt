package com.haooz.chedule.data.evaluation

import com.haooz.chedule.data.util.optInt
import com.haooz.chedule.data.util.optJsonArray
import com.haooz.chedule.data.util.optString
import com.haooz.chedule.data.util.parseJsonObject
import kotlinx.datetime.Clock
import kotlinx.serialization.json.jsonObject

/**
 * 正方教评 SDK。
 *
 * 这个类只负责教评协议和数据模型：登录、Cookie、入口域名白名单、重定向策略及取消
 * 由课表宿主通过 [EvaluationTransport] 注入。这样不会在 SDK 内复制账号密码，也不会
 * 把浏览器会话转发到第三方服务。
 */
class EvaluationClient(
    private val transport: EvaluationTransport,
    private val nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {

    suspend fun listCourses(
        page: Int = 1,
        pageSize: Int = 150,
    ): EvaluationCoursePage {
        require(page >= 1) { "page 必须从 1 开始" }
        require(pageSize in 1..500) { "pageSize 必须在 1 到 500 之间" }
        val result = transport.post(
            path = EvaluationEndpoints.list,
            body = buildListBody(page, pageSize, nowMillis()),
        )
        val body = checked(EvaluationEndpoints.list, result)
        return try {
            val root = parseJsonObject(body)
            val items = root.optJsonArray("items")?.mapNotNull { element ->
                runCatching {
                    val item = element.jsonObject
                    EvaluationCourse(
                        securityToken = item.optString("jgh_id"),
                        teachingClassId = item.optString("jxb_id"),
                        teacherName = item.optString("jzgmc"),
                        courseName = item.optString("kcmc"),
                        courseId = item.optString("kch_id"),
                        courseTypeCode = item.optString("xsdm"),
                        courseTypeName = item.optString("xsmc"),
                        submitStatus = item.optString("tjztmc"),
                        rubricId = item.optString("pjmbmcb_id").takeIf { it.isNotBlank() },
                    )
                }.getOrNull()
            }.orEmpty()
            EvaluationCoursePage(
                currentPage = root.optInt("currentPage", page),
                totalPage = root.optInt("totalPage", 1),
                totalCount = root.optInt("totalCount", items.size),
                items = items,
            )
        } catch (e: EvaluationException) {
            throw e
        } catch (e: Exception) {
            throw EvaluationProtocolException("教评列表响应不是可识别的 JSON", e)
        }
    }

    suspend fun getTemplate(course: EvaluationCourse): EvaluationTemplate {
        val result = transport.post(
            path = EvaluationEndpoints.detail,
            body = buildDetailBody(course),
        )
        val body = checked(EvaluationEndpoints.detail, result)
        return EvaluationHtmlParser.parse(body)
    }

    suspend fun save(
        course: EvaluationCourse,
        template: EvaluationTemplate,
        draft: EvaluationDraft,
    ): EvaluationOperationResult {
        val result = transport.post(
            path = EvaluationEndpoints.save,
            body = buildEvaluationBody(course, template, draft, submitting = false),
        )
        return checkedResult(EvaluationEndpoints.save, result)
    }

    suspend fun submit(
        course: EvaluationCourse,
        template: EvaluationTemplate,
        draft: EvaluationDraft,
    ): EvaluationOperationResult {
        val result = transport.post(
            path = EvaluationEndpoints.submit,
            body = buildEvaluationBody(course, template, draft, submitting = true),
        )
        return checkedResult(EvaluationEndpoints.submit, result)
    }

    private fun checked(endpoint: String, result: EvaluationOperationResult): String {
        checkedResult(endpoint, result)
        return result.body
    }

    private fun checkedResult(
        endpoint: String,
        result: EvaluationOperationResult,
    ): EvaluationOperationResult {
        if (looksLikeLoginPage(result.body)) {
            throw EvaluationAuthenticationException("教务会话已失效，请先在课表软件中重新登录")
        }
        if (!result.isSuccessful) {
            if (result.code == 401 || result.code == 403) {
                throw EvaluationAuthenticationException("教务会话已失效，请先在课表软件中重新登录")
            }
            throw EvaluationHttpException(
                endpoint = endpoint,
                responseCode = result.code,
                message = "教评请求失败: HTTP ${result.code}",
            )
        }
        return result
    }

    private fun looksLikeLoginPage(body: String): Boolean {
        val normalized = body.take(16_384).lowercase()
        return normalized.contains("用户登录") ||
            normalized.contains("登录系统") ||
            normalized.contains("login_slogin") ||
            normalized.contains("name=\"loginform\"")
    }
}
