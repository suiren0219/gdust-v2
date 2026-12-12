package com.menglimi.gdust.v2.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import com.menglimi.gdust.v2.ui.AppTheme
import com.menglimi.gdust.v2.ui.LocalDs
import androidx.core.content.ContextCompat
import com.menglimi.gdust.v2.App
import com.menglimi.gdust.v2.data.Repository
import java.net.URI

/**
 * 教务网页登录（独立 Activity 承载 WebView）。
 *
 * 与学习通联动同一个坑：Compose `AndroidView` 里的 WebView 视口单位恒为 0，
 * 学校页面（Tailwind/`100vh` 布局）会白屏；裸 Activity 承载正常。
 *
 * 流程：在页内登录门户 → 进入正方教务 → 点右上「读取课表」→ 保存当前页地址并返回；
 * 真正的读取由调用方走 [Repository.importTermWithWebSession]（OkHttp + CookieManager 会话）。
 */
class TeachingWebActivity : ComponentActivity() {

    companion object {
        const val EXTRA_URL = "url"
        private const val REQ_CAMERA = 7101
        private const val PORTAL_ENTRY = "https://portal.gdust.edu.cn"
        private const val VPN_LOGIN =
            "https://webvpn.gdust.edu.cn/https/77726476706e69737468656265737421f3f652d220347d436a468ca88d1b203b" +
                "/cas/?service=https%3A%2F%2Fwebvpn.gdust.edu.cn%2Flogin%3Fcas_login%3Dtrue"
    }

    private lateinit var repo: Repository
    private lateinit var web: WebView
    private var pageMessage by mutableStateOf("请先进入教务系统，再点“读取课表”。")
    private var pageError by mutableStateOf(false)
    private var pageProgress by mutableIntStateOf(0)
    private var pendingPermission: PermissionRequest? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repo = (application as App).repo
        val debuggable = applicationInfo.flags and
            android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        WebView.setWebContentsDebuggingEnabled(debuggable)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        web = WebView(this)
        configure(web)
        val toolbar = ComposeView(this).apply {
            setContent {
                AppTheme {
                    val ds = LocalDs.current
                    SideEffect {
                        root.setBackgroundColor(ds.bg.toArgb())
                        web.setBackgroundColor(ds.bg.toArgb())
                    }
                    CampusWebToolbar(
                        title = "教务网页登录", message = pageMessage, error = pageError,
                        progress = pageProgress,
                        onBack = { if (web.canGoBack()) web.goBack() else finishWithResult(RESULT_CANCELED) },
                        onReload = { web.reload() }, onClose = { finishWithResult(RESULT_CANCELED) },
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingActionText("门户", modifier = Modifier.weight(1f), onClick = { web.loadUrl(PORTAL_ENTRY) })
                            SettingActionText("WebVPN", modifier = Modifier.weight(1f), onClick = { web.loadUrl(VPN_LOGIN) })
                        }
                        NexioActionButton("读取课表", modifier = Modifier.fillMaxWidth(), onClick = ::tryRead)
                    }
                }
            }
        }
        root.addView(campusWebToolbarContainer(this, toolbar),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(
                androidx.core.view.WindowInsetsCompat.Type.systemBars() or
                    androidx.core.view.WindowInsetsCompat.Type.displayCutout() or
                    androidx.core.view.WindowInsetsCompat.Type.ime(),
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        onBackPressedDispatcher.addCallback(this) {
            if (web.canGoBack()) web.goBack() else finishWithResult(RESULT_CANCELED)
        }

        val saved = repo.store.loadWebImportPage()
        web.loadUrl(
            intent.getStringExtra(EXTRA_URL)
                ?: saved.takeIf(::schoolUrl)
                ?: PORTAL_ENTRY,
        )
    }

    override fun onStop() {
        super.onStop()
        CookieManager.getInstance().flush()
    }

    private fun finishWithResult(code: Int) {
        CookieManager.getInstance().flush()
        setResult(code)
        finish()
    }

    /** 点在「读取课表」：只在教务页面才允许返回（门户登录态 ≠ 教务会话）。 */
    private fun tryRead() {
        val url = web.url.orEmpty()
        val host = runCatching { URI(url).host.orEmpty().lowercase() }.getOrDefault("")
        when (host) {
            "gkjx.gdust.edu.cn", "172.16.254.1", "webvpn.gdust.edu.cn" -> {
                repo.store.saveWebImport(url)
                finishWithResult(RESULT_OK)
            }

            "portal.gdust.edu.cn" ->
                pageMessage = "还在学校门户：请先点进「教务系统」，再点读取"

            else -> pageMessage = "请在教务系统页面点读取（当前：$host）"
        }
    }

    private fun schoolUrl(url: String): Boolean = runCatching {
        val uri = URI(url)
        val host = uri.host.orEmpty().lowercase()
        uri.scheme in listOf("https", "http") &&
            (host == "gdust.edu.cn" || host.endsWith(".gdust.edu.cn") || host == "172.16.254.1")
    }.getOrDefault(false)

    @SuppressLint("SetJavaScriptEnabled")
    private fun configure(web: WebView) {
        CookieManager.getInstance().setAcceptCookie(true)
        // 学校登录页的扫码二维码多为跨域 iframe/canvas：必须允许第三方 Cookie 与混合内容
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.databaseEnabled = true
        web.settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        web.settings.userAgentString =
            "Mozilla/5.0 (Linux; Android 13; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        web.settings.loadWithOverviewMode = true
        web.settings.useWideViewPort = true
        web.settings.javaScriptCanOpenWindowsAutomatically = true
        web.settings.setSupportMultipleWindows(false)
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.settings.allowFileAccess = false
        web.settings.allowContentAccess = false

        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                pageError = false
                pageProgress = 0
                pageMessage = "正在加载 ${Uri.parse(url).host.orEmpty()}…"
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                // 门户二级页、钉钉授权页、SSO 跳转都允许继续
                val scheme = request.url.scheme.orEmpty().lowercase()
                if (scheme == "http" || scheme == "https") return false
                // dingtalk:// alipays:// 等交系统打开，别让 WebView 卡在加载中
                runCatching {
                    view.context.startActivity(
                        android.content.Intent(android.content.Intent.ACTION_VIEW, request.url),
                    )
                }
                pageMessage = "已用系统打开 $scheme 链接，返回本页继续"
                return true
            }

            override fun onPageFinished(view: WebView, url: String) {
                pageProgress = 100
                if (pageError) return
                val host = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("")
                pageMessage = host
                android.util.Log.i("TeachWeb", "onPageFinished $url")
                // 页面真正进入正方教务后记住入口；Cookie 由 CookieManager 自己持久化
                if (url.contains("/kbcx/")) runCatching { repo.store.saveWebImport(url) }
                // WebVPN 在校园网 IP 下会返回拒绝页
                view.evaluateJavascript(
                    "(document.body&&document.body.innerText||'').slice(0,400)",
                ) { text ->
                    if (text != null && (text.contains("拒绝登录") || text.contains("校园网"))) {
                        pageMessage = "WebVPN 拒绝校园网 IP（学校策略）：请点「门户」从门户进入教务"
                    }
                }
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: android.webkit.SslErrorHandler,
                error: android.net.http.SslError,
            ) {
                handler.cancel()
                pageError = true
                pageProgress = 100
                pageMessage = "页面证书验证失败，已停止加载，请联系学校检查证书"
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                android.util.Log.w("TeachWeb", "onReceivedError ${error.errorCode} ${request.url}")
                if (request.isForMainFrame) {
                    pageError = true
                    pageProgress = 100
                    pageMessage = "页面加载失败，请检查网络后刷新。"
                }
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse,
            ) {
                android.util.Log.w("TeachWeb", "http ${errorResponse.statusCode} ${request.url}")
                if (request.isForMainFrame) {
                    pageError = true
                    pageProgress = 100
                    pageMessage = "页面请求失败（HTTP ${errorResponse.statusCode}），请刷新重试。"
                }
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                if (!pageError) pageProgress = newProgress.coerceIn(0, 100)
            }

            override fun onPermissionRequest(request: PermissionRequest) {
                val wantsCamera = request.resources.any {
                    it == PermissionRequest.RESOURCE_VIDEO_CAPTURE
                }
                val granted = ContextCompat.checkSelfPermission(
                    this@TeachingWebActivity,
                    Manifest.permission.CAMERA,
                ) == PackageManager.PERMISSION_GRANTED
                if (wantsCamera && !granted) {
                    // 等系统弹窗；结果在 onRequestPermissionsResult 里 grant/deny
                    pendingPermission = request
                    requestPermissions(arrayOf(Manifest.permission.CAMERA), REQ_CAMERA)
                } else {
                    request.grant(request.resources)
                }
            }

            override fun onConsoleMessage(msg: android.webkit.ConsoleMessage): Boolean {
                android.util.Log.d("TeachWeb", "console ${msg.message()} @${msg.sourceId()}:${msg.lineNumber()}")
                return true
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_CAMERA) return
        val req = pendingPermission
        pendingPermission = null
        if (req == null) return
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            req.grant(req.resources)
        } else {
            req.deny()
        }
    }
}
