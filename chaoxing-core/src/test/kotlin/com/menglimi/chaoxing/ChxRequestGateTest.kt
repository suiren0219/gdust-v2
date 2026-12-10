package com.menglimi.chaoxing

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ChxRequestGateTest {
    @Test fun retryAfterSupportsSecondsHttpDatesAndMissingHeaders() {
        val now = 1_000_000L
        assertEquals(now + 120_000, ChxResponse(429, "", retryAfter = "120").requestPause(now)!!.retryAt)
        assertEquals(now + 90_000, ChxResponse(429, "", retryAfter = "Tue, 17 Nov 2026 10:01:30 GMT",
            serverDate = "Tue, 17 Nov 2026 10:00:00 GMT").requestPause(now)!!.retryAt)
        for (value in listOf(null, "bad", "-1")) {
            assertEquals(now + 60_000, ChxResponse(429, "private", retryAfter = value).requestPause(now)!!.retryAt)
        }
        assertEquals(Long.MAX_VALUE, ChxResponse(429, "", retryAfter = Long.MAX_VALUE.toString()).requestPause(now)!!.retryAt)
        assertNull(ChxResponse(403, "拒绝访问").requestPause(now))
        assertFalse(ChxResponse(429, "private").requestPause(now)!!.exception().message!!.contains("private"))
    }

    @Test fun topLevelCodeFieldsRecognizeExactVerificationCodes() {
        for (field in listOf("code", "errorCode")) {
            for (value in listOf("\"0910\"", "9010", "\"9010\"")) {
                val body = """{"$field":$value}"""
                assertTrue(body, ChxResponse(200, body).requestPause()?.verificationRequired == true)
            }
        }
    }

    @Test fun unrelatedOrInexactCodesDoNotPauseReads() {
        for (field in listOf("code", "errorCode")) {
            for (value in listOf("\"0401\"", "401", "910", "\"910\"", "\" 0910\"", "\"0910 \"",
                "\"1090107\"", "\"109107\"", "null", "true", "[]", "{}")) {
                val body = """{"$field":$value}"""
                assertNull(body, ChxResponse(200, body).requestPause())
            }
        }
        assertNull(ChxResponse(200, """{"data":{"code":"0910"},"message":"验证码"}""").requestPause())
        assertNull(ChxResponse(403, "拒绝访问").requestPause())
    }

    @Test fun html0910WithOrWithoutVerificationInputPausesReads() {
        for (input in listOf("", """<input name="ucode">""")) {
            val body = "<html><body><p>【0910】操作异常，请输入图片中的验证码</p>$input</body></html>"
            assertTrue(body, ChxResponse(200, body).requestPause()?.verificationRequired == true)
        }
    }

    @Test fun htmlVerificationCodesMustBeIndependentNumericTokens() {
        for (code in listOf("9010", "0910")) {
            for (token in listOf(code, "【$code】", "错误码：$code，")) {
                val body = "<p>${token}操作异常，请输入验证码</p>"
                assertTrue(body, ChxResponse(200, body).requestPause()?.verificationRequired == true)
            }
            for (number in listOf("1$code", "${code}2", "1${code}2")) {
                val body = "<p>课程编号【$number】操作异常，请输入验证码</p>"
                assertNull(body, ChxResponse(200, body).requestPause())
            }
        }
    }

    @Test fun hiddenMarkupAndOrdinaryCourseDescriptionsDoNotPauseReads() {
        for (code in listOf("0910", "9010")) {
            for (tag in listOf("script", "style", "template")) {
                val body = "<html><body><p>课程说明</p><$tag>【$code】操作异常，请输入验证码" +
                    "<input name=\"ucode\"></$tag></body></html>"
                assertNull(body, ChxResponse(200, body).requestPause())
                val hiddenCode = "<html><body><p>操作异常，请输入验证码</p><$tag>$code</$tag></body></html>"
                assertNull(hiddenCode, ChxResponse(200, hiddenCode).requestPause())
            }
            for (description in listOf("课程编号 $code，课程说明：如何找回验证码？", "课程 $code 操作异常处理说明",
                "课程说明：操作异常时如何找回验证码？", "【0401】操作异常，请输入验证码")) {
                assertNull(description, ChxResponse(200, "<p>$description</p>").requestPause())
            }
        }
    }

    @Test fun string0910PausesQueuedRequestsBeforeAnotherTransportCall() = runBlocking {
        val gate = ChxRequestGate(intervalMillis = 0)
        val started = CompletableDeferred<Unit>()
        val response = CompletableDeferred<ChxResponse>()
        var calls = 0
        val first = async { runCatching { gate.execute("work", {}) { calls++; started.complete(Unit); response.await() } } }
        started.await()
        val queued = async { runCatching { gate.execute("progress", {}) { calls++; ChxResponse(200, "") } } }
        yield()
        response.complete(ChxResponse(200, """{"code":"0910"}"""))
        val firstFailure = first.await().exceptionOrNull()
        val queuedFailure = queued.await().exceptionOrNull()
        assertTrue(firstFailure is ChxCourseReadException && firstFailure.verificationRequired)
        assertTrue(queuedFailure is ChxCourseReadException && queuedFailure.verificationRequired)
        assertEquals(1, calls)
        assertEquals(ChxRequestPause(true), gate.pause.value)
        assertTrue(gate.causedPause("work"))
        assertFalse(gate.causedPause("progress"))
    }

    @Test fun rateLimitWithString0910KeepsCooldownAndManualVerificationRecovery() = runBlocking {
        var now = 10_000L
        val gate = ChxRequestGate({ now }, intervalMillis = 0)
        var calls = 0
        val failure = runCatching { gate.execute("first", {}) {
            calls++
            ChxResponse(429, """{"errorCode":"0910"}""", retryAfter = "2")
        } }.exceptionOrNull() as ChxCourseReadException
        assertTrue(failure.verificationRequired)
        assertEquals(12_000L, failure.retryAt)
        assertEquals(ChxRequestPause(true, 12_000L), gate.pause.value)
        assertThrows(ChxCourseReadException::class.java) { gate.beginRecovery("early", true) }
        now = 12_000L
        assertThrows(ChxCourseReadException::class.java) { gate.beginRecovery("refresh", false) }
        val blocked = runCatching { gate.execute("queued", {}) { calls++; ChxResponse(200, "") } }.exceptionOrNull()
        assertTrue(blocked is ChxCourseReadException && blocked.verificationRequired)
        assertEquals(1, calls)
        gate.beginRecovery("verified", true)
        gate.execute("verified", {}) { calls++; ChxResponse(200, "") }
        gate.finishRecovery("verified", false)
        assertEquals(ChxRequestPause(true, 12_000L), gate.pause.value)
        gate.beginRecovery("verified-again", true)
        gate.execute("verified-again", {}) { calls++; ChxResponse(200, "") }
        gate.finishRecovery("verified-again", true)
        assertNull(gate.pause.value)
        assertEquals(3, calls)
    }

    @Test fun verifyPromptPageVariantsPauseReads() {
        // processVerifyPng 提示页：输入框名为 ucode，正文只有"操作异常，请输入图片中的验证码"。
        val prompt = ChxResponse(200, """<html><body><h3>提示页面</h3>
            <p>【9010】操作异常，请输入图片中的验证码</p>
            <img src="processVerifyPng"><form action="verify"><input type="text" id="ucode" name="ucode">
            <input type="submit" value="提交"></form></body></html>""")
        assertTrue(prompt.requestPause()!!.verificationRequired)
        // 无标准输入字段的正文变体：9010 与验证码文案同时出现。
        val flagged = ChxResponse(200, "<html><body><h3>提示页面</h3><p>【9010】操作异常，请输入图片中的验证码</p>"
            + """<img src="processVerifyPng"><input type="submit" value="提交"></body></html>""")
        assertTrue(flagged.requestPause()!!.verificationRequired)
        // 普通页面提到验证码但没有对应输入框或 9010 组合，不能当成风控。
        val normal = ChxResponse(200, "<html><body><p>课程讨论：如何找回验证码？</p></body></html>")
        assertNull(normal.requestPause())
    }

    @Test fun responsesPauseQueuedRequestsBeforeAnyMoreNetworkCalls() = runBlocking {
        val gate = ChxRequestGate(intervalMillis = 0)
        val started = CompletableDeferred<Unit>()
        val response = CompletableDeferred<ChxResponse>()
        var calls = 0
        val first = async { runCatching { gate.execute("work", {}) { calls++; started.complete(Unit); response.await() } } }
        started.await()
        val queued = async { runCatching { gate.execute("progress", {}) { calls++; ChxResponse(200, "") } } }
        yield()
        response.complete(ChxResponse(200, """{"code":9010}"""))
        assertTrue((first.await().exceptionOrNull() as ChxCourseReadException).verificationRequired)
        assertTrue((queued.await().exceptionOrNull() as ChxCourseReadException).verificationRequired)
        assertEquals(1, calls)
        assertTrue(gate.causedPause("work"))
        assertFalse(gate.causedPause("progress"))
    }

    @Test fun failedCookieCommitPausesQueuedRequestsBeforeAnotherCall() = runBlocking {
        val gate = ChxRequestGate(intervalMillis = 0)
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val failure = ChxCookieWriteException(verificationRequired = true, retryAt = 30_000L)
        var calls = 0
        val first = async { runCatching { gate.execute("work", {}) {
            calls++; started.complete(Unit); release.await(); throw failure
        } } }
        started.await()
        val queued = async { runCatching { gate.execute("progress", {}) { calls++; ChxResponse(200, "") } } }
        yield()
        release.complete(Unit)
        assertTrue(first.await().exceptionOrNull() === failure)
        val blocked = queued.await().exceptionOrNull() as ChxCourseReadException
        assertTrue(blocked.verificationRequired)
        assertEquals(30_000L, blocked.retryAt)
        assertEquals(1, calls)
        assertEquals(ChxRequestPause(true, 30_000L), gate.pause.value)
        assertTrue(gate.causedPause("work"))
        assertFalse(gate.causedPause("progress"))
    }

    @Test fun cooldownRequiresManualRecoveryAndFailedCheckKeepsThePause() = runBlocking {
        var now = 10_000L
        val gate = ChxRequestGate({ now }, intervalMillis = 0)
        runCatching { gate.execute("first", {}) { ChxResponse(429, "", retryAfter = "2") } }
        assertThrows(ChxCourseReadException::class.java) { gate.beginRecovery("early", true) }
        now += 2_000
        assertThrows(ChxCourseReadException::class.java) { gate.check("normal") }
        gate.beginRecovery("recheck", false)
        assertThrows(ChxCourseReadException::class.java) { gate.check("other") }
        gate.execute("recheck", {}) { ChxResponse(200, "") }
        gate.finishRecovery("recheck", false)
        assertNotNull(gate.pause.value)
        gate.beginRecovery("again", false)
        gate.execute("again", {}) { ChxResponse(200, "") }
        gate.finishRecovery("again", true)
        assertNull(gate.pause.value)
    }

    @Test fun rateLimitAndVerificationRequireBothCooldownAndExplicitRecovery() = runBlocking {
        var now = 10_000L
        val gate = ChxRequestGate({ now }, intervalMillis = 0)
        val stopped = ChxResponse(429,
            """<form><p>安全验证，请输入验证码</p><input name="ucode"></form>""",
            retryAfter = "2").requestPause(now)!!
        assertTrue(stopped.verificationRequired)
        assertEquals(12_000L, stopped.retryAt)
        gate.restore(stopped)
        assertThrows(ChxCourseReadException::class.java) { gate.beginRecovery("early", true) }
        now = 12_000L
        assertThrows(ChxCourseReadException::class.java) { gate.beginRecovery("refresh", false) }
        var calls = 0
        assertThrows(ChxCourseReadException::class.java) { runBlocking {
            gate.execute("queued", {}) { calls++; ChxResponse(200, "") }
        } }
        assertEquals(0, calls)
        gate.beginRecovery("verified", true)
        gate.execute("verified", {}) { calls++; ChxResponse(200, "") }
        gate.finishRecovery("verified", false)
        assertEquals(stopped, gate.pause.value)
        gate.beginRecovery("verified-again", true)
        gate.execute("verified-again", {}) { calls++; ChxResponse(200, "") }
        gate.finishRecovery("verified-again", true)
        assertNull(gate.pause.value)
        assertEquals(2, calls)
    }

    @Test fun verificationCannotBeClearedByRefreshOrAFailedVerification() = runBlocking {
        val gate = ChxRequestGate(intervalMillis = 0)
        gate.restore(ChxRequestPause(true))
        assertThrows(ChxCourseReadException::class.java) { gate.beginRecovery("refresh", false) }
        gate.beginRecovery("verified", true)
        runCatching { gate.execute("verified", {}) { ChxResponse(200, """{"errorCode":"9010"}""") } }
        gate.finishRecovery("verified", true)
        assertTrue(gate.pause.value!!.verificationRequired)
    }

    @Test fun requestsAreSpacedAndCancellationNeverReleasesAPause() = runBlocking {
        var now = 10_000L
        val waits = mutableListOf<Long>()
        val gate = ChxRequestGate({ now }, wait = { waits += it; now += it })
        gate.execute("one", {}) { ChxResponse(200, "") }
        gate.execute("two", {}) { ChxResponse(200, "") }
        assertEquals(listOf(1_000L), waits)
        gate.restore(ChxRequestPause(true))
        gate.beginRecovery("cancelled", true)
        val failure = runCatching { gate.execute("cancelled", {}) { throw CancellationException("cancel") } }.exceptionOrNull()
        assertTrue(failure is CancellationException)
        gate.finishRecovery("cancelled", false)
        assertTrue(gate.pause.value!!.verificationRequired)
        assertThrows(ChxCourseReadException::class.java) { gate.check() }
        Unit
    }
}
