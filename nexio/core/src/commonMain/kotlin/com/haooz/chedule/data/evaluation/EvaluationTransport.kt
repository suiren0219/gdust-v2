package com.haooz.chedule.data.evaluation

import com.haooz.chedule.data.platform.HttpService

/**
 * 把现有 [HttpService] 接到教评 SDK。
 *
 * [baseUrl] 应由宿主根据已验证的正方教务入口提供，例如包含 `/jwglxt` 的上下文根。
 * SDK 只拼接固定的教评相对路径，不接受页面返回的跳转地址，也不代管 Cookie。
 */
class HttpServiceEvaluationTransport(
    private val http: HttpService,
    private val baseUrl: String,
    private val isAllowedUrl: (String) -> Boolean,
) : EvaluationTransport {

    override suspend fun post(
        path: String,
        body: String,
        contentType: String,
    ): EvaluationOperationResult {
        val url = joinUrl(baseUrl, path)
        require(isAllowedUrl(url)) { "教务 URL 未通过宿主白名单校验" }
        val result = http.post(
            url = url,
            body = body,
            contentType = contentType,
            headers = mapOf("Accept" to "application/json, text/html, */*"),
        )
        return EvaluationOperationResult(result.code, result.text)
    }

    private fun joinUrl(base: String, path: String): String {
        val normalizedBase = base.trimEnd('/')
        val schemeEnd = normalizedBase.indexOf("://")
        require(schemeEnd > 0) { "教务 baseUrl 必须是绝对 HTTP(S) URL" }
        val scheme = normalizedBase.substring(0, schemeEnd).lowercase()
        require(scheme == "http" || scheme == "https") { "教务 baseUrl 只允许 HTTP(S)" }
        require(normalizedBase.substring(schemeEnd + 3).isNotBlank()) { "教务 baseUrl 缺少 host" }
        require(!path.contains("://") && !path.startsWith("//")) { "教评路径必须是相对路径" }
        return normalizedBase + "/" + path.trimStart('/')
    }
}
