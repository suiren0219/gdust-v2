package com.menglimi.gdust.v2.data

import android.annotation.SuppressLint
import android.content.Context
import android.net.http.SslError
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.IOException
import kotlin.coroutines.resume

internal class SchoolAccountMismatchException : IllegalStateException(
    "学校网页账号与当前账号不同，请先退出当前账号再登录。",
)

internal suspend fun renewSchoolServicesIndependently(
    services: List<SchoolService>,
    timeoutMillis: Long = 45_000L,
    runService: suspend (SchoolService, suspend () -> Result<Unit>) -> Result<Unit> = { _, action -> action() },
    renew: suspend (SchoolService) -> Unit,
): Map<SchoolService, Result<Unit>> {
    val results = linkedMapOf<SchoolService, Result<Unit>>()
    for (service in services.distinct()) {
        currentCoroutineContext().ensureActive()
        results[service] = runService(service) {
            try {
                withTimeout(timeoutMillis) { renew(service) }
                Result.success(Unit)
            } catch (timeout: TimeoutCancellationException) {
                if (!currentCoroutineContext().isActive) throw timeout
                Result.failure(IOException("${service.label}会话恢复超时，请稍后重试", timeout))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (mismatch: SchoolAccountMismatchException) {
                throw mismatch
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }
    return results
}

/** 只复用学校网页自己的会话；新票由各服务页面消费，不读密码或持久化 ticket。 */
internal class SchoolSessionRenewal(
    private val context: Context,
    private val checkSession: () -> Unit,
    private val acceptPortal: suspend (String) -> Boolean,
    private val verifyTeaching: suspend (String) -> Boolean?,
    private val verifyChx: suspend () -> Boolean? = { false },
    private val checkService: (SchoolService) -> Unit = {},
    private val onChxHttpError: (SessionResponse) -> Unit = {},
    private val runService: suspend (SchoolService, suspend () -> Result<Unit>) -> Result<Unit> = { _, action -> action() },
) {
    private data class Page(val url: String, val revision: Long, val loaded: Boolean = false)

    suspend fun renew(
        teachingPage: String,
        services: List<SchoolService> = listOf(SchoolService.PORTAL, SchoolService.TEACHING),
    ): Map<SchoolService, Result<Unit>> = withContext(Dispatchers.Main.immediate) {
        renewSchoolServicesIndependently(services, runService = runService) { service ->
            renewService(service, teachingPage)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun renewService(service: SchoolService, teachingPage: String) {
        fun checkCurrent() {
            checkSession()
            checkService(service)
        }
        checkCurrent()
        // CookieManager 仍共享学校会话；页面与回调按服务隔离，旧页不能污染下一服务。
        val web = WebView(context.applicationContext)
        var page = Page("", 0L)
        var failure: Exception? = null
        var active = true
        fun allowNavigation(view: WebView): Boolean = try {
            checkCurrent()
            true
        } catch (error: Exception) {
            failure = error
            view.stopLoading()
            false
        }
        try {
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
            web.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                javaScriptCanOpenWindowsAutomatically = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                userAgentString = "Mozilla/5.0 (Linux; Android 13; K) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
            }
            web.layout(0, 0, 1080, 1920)
            web.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    if (!active || !allowNavigation(view)) return true
                    if (SchoolSessionRenewalPolicy.allows(request.url.toString())) return false
                    if (request.isForMainFrame) failure = IOException("${service.label}会话跳转到未许可的地址")
                    return true
                }

                override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                    if (!active || !allowNavigation(view)) return
                    if (!SchoolSessionRenewalPolicy.allows(url)) {
                        failure = IOException("${service.label}会话跳转到未许可的地址")
                        view.stopLoading()
                        return
                    }
                    page = Page(url, page.revision + 1)
                }

                override fun onPageFinished(view: WebView, url: String) {
                    if (!active) return
                    if (view.url?.substringBefore('#') == url.substringBefore('#') &&
                        page.url.substringBefore('#') == url.substringBefore('#')) {
                        page = page.copy(url = view.url ?: url, loaded = true)
                    }
                }

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (active && request.isForMainFrame) failure = IOException("${service.label}会话页面暂时无法连接")
                }

                override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                    if (service == SchoolService.CHX && request.isForMainFrame && response.statusCode == 429) {
                        // 已收到的同身份 429 必须锁存，不能先被 Job 取消或普通探活代数过滤。
                        fun header(name: String) = response.responseHeaders?.entries
                            ?.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
                        try {
                            onChxHttpError(SessionResponse(429, "", null, header("Retry-After"), header("Date")))
                        } catch (error: Exception) {
                            failure = error
                        }
                    }
                    if (active && request.isForMainFrame) failure = IOException("${service.label}会话页面 HTTP ${response.statusCode}")
                }

                override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                    handler.cancel()
                    if (active) failure = IOException("${service.label}会话页面证书验证失败")
                }
            }
            val entry = when (service) {
                SchoolService.PORTAL -> SchoolLoginWeb.portalLoginUrl
                SchoolService.TEACHING -> SchoolSessionRenewalPolicy.teachingEntry(teachingPage)
                SchoolService.CHX -> ChxSso.fyssoUrl
            }
            checkCurrent()
            web.loadUrl(entry)
            var authenticationPageSince = 0L
            var authenticationRevision = -1L
            while (true) {
                currentCoroutineContext().ensureActive()
                checkCurrent()
                failure?.let { throw it }
                val current = page
                val url = web.url.orEmpty()
                if (!current.loaded || current.url.substringBefore('#') != url.substringBefore('#')) {
                    delay(250L)
                    continue
                }
                if (!SchoolSessionRenewalPolicy.allows(url)) {
                    throw IOException("${service.label}会话跳转到未许可的地址")
                }
                if (SchoolLoginWeb.isAuthenticationPage(url)) {
                    // 允许学校页面自行跳转；停留三秒后交给用户认证，不填密码或处理验证码。
                    if (authenticationRevision != current.revision) {
                        authenticationRevision = current.revision
                        authenticationPageSince = android.os.SystemClock.elapsedRealtime()
                    }
                    if (android.os.SystemClock.elapsedRealtime() - authenticationPageSince >= 3_000L) {
                        throw AuthFailed(401, "学校会话需要重新认证，请扫码绑定一次。")
                    }
                } else {
                    authenticationRevision = -1L
                    val servicePage = if (service == SchoolService.CHX) SchoolSessionRenewalPolicy.isChxHome(url)
                        else SchoolLoginWeb.isServicePage(service, url)
                    if (servicePage) {
                        val verified = when (service) {
                            SchoolService.PORTAL -> {
                                var token: String? = null
                                for (attempt in 0 until 30) {
                                    checkCurrent()
                                    if (page.revision != current.revision) break
                                    token = SchoolLoginWeb.portalToken(url, evaluate(web, SchoolLoginWeb.portalSessionScript))
                                    if (token != null) break
                                    delay(500L)
                                }
                                if (page.revision != current.revision) continue
                                token?.let { acceptPortal(it) }
                                    ?: throw IOException("门户暂未返回可验证的登录状态")
                            }
                            SchoolService.TEACHING -> verifyTeaching(url)
                            SchoolService.CHX -> verifyChx()
                        }
                        currentCoroutineContext().ensureActive()
                        checkCurrent()
                        failure?.let { throw it }
                        if (page.revision != current.revision ||
                            web.url.orEmpty().substringBefore('#') != url.substringBefore('#')) continue
                        if (verified == true) {
                            CookieManager.getInstance().flush()
                            break
                        }
                        if (verified == false) {
                            throw AuthFailed(401, "学校会话需要重新认证，请扫码绑定一次。")
                        }
                        throw IOException("${service.label}暂时未返回可验证数据")
                    }
                }
                delay(500L)
            }
        } finally {
            active = false
            withContext(NonCancellable + Dispatchers.Main.immediate) {
                try {
                    web.stopLoading()
                } finally {
                    web.webViewClient = WebViewClient()
                    web.destroy()
                }
            }
        }
    }

    private suspend fun evaluate(web: WebView, script: String): String? = withTimeout(3_000L) {
        suspendCancellableCoroutine { continuation ->
            web.evaluateJavascript(script) { result ->
                if (continuation.isActive) continuation.resume(result)
            }
        }
    }
}

internal object SchoolSessionRenewalPolicy {
    fun allows(value: String): Boolean {
        val url = value.toHttpUrlOrNull() ?: return false
        if (url.username.isNotEmpty() || url.password.isNotEmpty() || ChxSso.isSchoolLogoutUrl(value)) return false
        // 只补充已知学校 SSO 回调与课程首页；未知超星中转页仍拒绝，不猜测新路径。
        if (url.scheme == "http" && url.port == 80 && url.host == "gdkjxy.fysso.chaoxing.com") {
            return url.encodedPath == "/sso/gdkjxy"
        }
        if (isChxHome(value)) return true
        if (url.scheme == "https" && url.port == 443 && url.host == "webvpn.gdust.edu.cn") {
            val login = requireNotNull(ChxSso.TEACHING_VPN_LOGIN.toHttpUrlOrNull())
            if (url.encodedPath == login.encodedPath || url.encodedPath == "/login") return true
        }
        if (SchoolLoginWeb.isPortalPage(value)) return true
        if (url.scheme == "https" && url.port == 443 && url.host == "cas.gdust.edu.cn") {
            return url.encodedPath == "/cas" || url.encodedPath.startsWith("/cas/") ||
                url.encodedPath.startsWith("/lyuapServer/")
        }
        val base = TeachingEndpoints.baseForPage(value) ?: return false
        val prefix = requireNotNull(base.toHttpUrlOrNull()).encodedPath.trimEnd('/')
        return url.encodedPath.removePrefix(prefix).let { path ->
            path.startsWith("/sso/") || path.startsWith("/xtgl/") || path.startsWith("/kbcx/")
        }
    }

    fun isChxHome(value: String): Boolean {
        val url = value.toHttpUrlOrNull() ?: return false
        val home = requireNotNull(ChxSso.HOME.toHttpUrlOrNull())
        return url.username.isEmpty() && url.password.isEmpty() &&
            url.scheme == home.scheme && url.host == home.host && url.port == home.port &&
            url.encodedPath == home.encodedPath
    }

    fun teachingEntry(page: String): String = when (page.toHttpUrlOrNull()?.host) {
        "172.16.254.1" -> ChxSso.campusTeachingWebUrl
        "webvpn.gdust.edu.cn" -> ChxSso.TEACHING_VPN_LOGIN
        else -> ChxSso.teachingWebUrl
    }
}
