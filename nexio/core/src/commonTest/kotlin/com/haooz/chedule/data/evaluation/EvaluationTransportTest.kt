package com.haooz.chedule.data.evaluation

import com.haooz.chedule.data.platform.HttpResult
import com.haooz.chedule.data.platform.HttpService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.test.runTest

class EvaluationTransportTest {

    private class FakeHttpService : HttpService {
        var url: String? = null
        var body: String? = null
        var contentType: String? = null

        override suspend fun get(url: String, headers: Map<String, String>, maxBytes: Long) =
            error("GET 不应被调用")

        override suspend fun post(
            url: String,
            body: String,
            contentType: String,
            headers: Map<String, String>,
        ): HttpResult {
            this.url = url
            this.body = body
            this.contentType = contentType
            return HttpResult(200, "ok".encodeToByteArray())
        }

        override suspend fun request(
            method: String,
            url: String,
            body: String?,
            contentType: String?,
            headers: Map<String, String>,
        ) = error("request 不应被调用")
    }

    @Test
    fun `适配器拼接宿主 URL 并保留表单类型`() = runTest {
        val http = FakeHttpService()
        val transport = HttpServiceEvaluationTransport(
            http = http,
            baseUrl = "https://jw.example.edu/jwglxt/",
            isAllowedUrl = { it.startsWith("https://jw.example.edu/") },
        )

        val result = transport.post("xspjgl/xspj_bcXspj.html?gnmkdm=N401605", "a=b")

        assertEquals("https://jw.example.edu/jwglxt/xspjgl/xspj_bcXspj.html?gnmkdm=N401605", http.url)
        assertEquals("a=b", http.body)
        assertEquals(FORM_CONTENT_TYPE, http.contentType)
        assertEquals(200, result.code)
        assertEquals("ok", result.body)
    }

    @Test
    fun `拒绝非 HTTP scheme`() {
        val http = FakeHttpService()
        val transport = HttpServiceEvaluationTransport(
            http = http,
            baseUrl = "file:///tmp",
            isAllowedUrl = { true },
        )
        assertFailsWith<IllegalArgumentException> {
            runTest { transport.post("xspjgl/test", "") }
        }
    }

    @Test
    fun `请求必须通过宿主 URL 白名单`() {
        val http = FakeHttpService()
        val transport = HttpServiceEvaluationTransport(
            http = http,
            baseUrl = "https://not-allowed.example/jwglxt",
            isAllowedUrl = { false },
        )
        assertFailsWith<IllegalArgumentException> {
            runTest { transport.post("xspjgl/test", "") }
        }
        assertEquals(null, http.url)
    }
}
