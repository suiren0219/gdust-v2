package com.menglimi.gdust.v2.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ContactsCircle
import com.haooz.nexioui.icon.extended.Search
import com.haooz.nexioui.icon.extended.Theme
import com.haooz.nexioui.icon.extended.Unlock
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText as Text
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.menglimi.gdust.v2.data.Repository
import com.menglimi.gdust.v2.data.isNetworkDown
import com.menglimi.gdust.v2.ui.AppUiTokens
import com.menglimi.gdust.v2.ui.LocalDs
import com.menglimi.gdust.v2.ui.NexioPageScaffold

@Composable
fun LoginScreen(
    repo: Repository,
    onLoggedIn: () -> Unit,
    onOpenSettings: () -> Unit,
    onPreview: () -> Unit,
    onSchoolLogin: () -> Unit,
) {
    val ds = LocalDs.current
    val scope = rememberCoroutineScope()

    val rememberedCredentials = remember(repo) { repo.store.rememberedLegacyLogin() }
    var account by remember(repo) { mutableStateOf(rememberedCredentials?.account.orEmpty()) }
    var password by remember(repo) { mutableStateOf(rememberedCredentials?.password.orEmpty()) }
    var rememberCredentials by remember(repo) { mutableStateOf(rememberedCredentials != null) }
    var error by remember { mutableStateOf("") }
    var showLegacy by remember { mutableStateOf(false) }
    val login = remember(repo, scope) {
        LegacyLoginController(scope, {
            repo.fetchCaptcha().also {
                check(BitmapFactory.decodeByteArray(it.imageBytes, 0, it.imageBytes.size) != null)
            }
        }, { account, password, code, uuid -> repo.login(account, password, code, uuid) })
    }
    val loginState by login.state.collectAsState()
    val captcha = remember(loginState.captcha) {
        loginState.captcha?.imageBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }
    DisposableEffect(login, showLegacy) {
        if (showLegacy) login.refreshCaptcha()
        onDispose { login.cancel() }
    }
    val insetShape = remember { ContinuousRoundedRectangle(AppUiTokens.ItemCorner) }

    NexioPageScaffold(
        title = "广科课程表",
        isolateTopBarContent = true,
    ) { scaffoldPadding, _, _ ->
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .overScrollVertical()
                .scrollEndHaptic()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = nexioPagePadding())
                .padding(top = scaffoldPadding.calculateTopPadding(), bottom = scaffoldPadding.calculateBottomPadding()),
        ) {
            PageSubtitle("课表 · 电费 · 待办 · 通知总结", Modifier.padding(bottom = 12.dp))

            SectionHeader("连接学校服务")
            SettingsGroup {
                SettingsPreference("学校统一登录", "在学校页面完成认证，依次连接门户、教务与学习通。",
                    icon = NexioIcons.Unlock)
                SettingEditor { LoginActionButton(text = "学校统一登录", onClick = onSchoolLogin) }
            }
            SectionHeader("兼容登录")
            SettingsGroup {
                SettingsPreference("账号与验证码", "统一登录遇到问题时可尝试，登录后继续补全其他服务认证。",
                    icon = NexioIcons.ContactsCircle, accent = SettingsAccents.Green,
                    detail = if (showLegacy) "收起" else "展开", onClick = { showLegacy = !showLegacy })
                CardExpand(visible = showLegacy) {
                    Column {
                        SettingDivider()
                        SettingEditor {
                            SettingsField(account, { account = it }, "学号", KeyboardType.Number, enabled = !loginState.submitting)
                            SettingDivider()
                            SettingsField(password, { password = it }, "密码", visual = PasswordVisualTransformation(), enabled = !loginState.submitting)
                            SettingsPreference(
                                title = "记住账号和密码",
                                subtitle = "登录成功后加密保存在本机；验证码仍需手动输入。退出登录时保留，关闭后立即清除。",
                                switch = rememberCredentials,
                                enabled = !loginState.submitting,
                                onSwitch = { enabled ->
                                    if (enabled) {
                                        rememberCredentials = true
                                    } else if (runCatching { repo.store.clearRememberedLegacyLogin() }.getOrDefault(false)) {
                                        rememberCredentials = false
                                    } else {
                                        error = "无法清除已保存的登录信息，请重试。"
                                    }
                                },
                            )
                            SettingDivider()
                            SettingsField(loginState.code, login::changeCode, "验证码",
                                enabled = !loginState.submitting && !loginState.loadingCaptcha && captcha != null)
                            Text("点按图片刷新", fontSize = 13.sp, lineHeight = 20.sp, color = ds.sub)
                            Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(insetShape).background(ds.inset)
                                .clickable(enabled = !loginState.submitting && !loginState.loadingCaptcha,
                                    role = Role.Button, onClickLabel = "刷新验证码") { login.refreshCaptcha() },
                                contentAlignment = Alignment.Center) {
                                captcha?.let { Image(it, "验证码", contentScale = ContentScale.Fit,
                                    modifier = Modifier.width(112.dp).height(48.dp)) }
                                    ?: Text(if (loginState.loadingCaptcha) "加载中…" else "点击重试",
                                        fontSize = 13.sp, lineHeight = 20.sp, color = ds.sub,
                                        modifier = Modifier.padding(8.dp))
                            }
                            loginState.loginError?.let { Text(it, fontSize = 13.sp, lineHeight = 20.sp, color = ds.danger) }
                            loginState.captchaError?.let { Text(it, fontSize = 13.sp, lineHeight = 20.sp, color = ds.danger) }
                            LoginActionButton(if (loginState.submitting) "正在登录…" else "账号登录并继续认证",
                                enabled = captcha != null && loginState.canSubmit(account, password)) {
                                error = ""
                                login.submit(account, password) {
                                    val credentialsSaved = runCatching {
                                        if (rememberCredentials) {
                                            repo.store.saveRememberedLegacyLogin(account, password)
                                        } else {
                                            repo.store.clearRememberedLegacyLogin()
                                        }
                                    }.getOrDefault(false)
                                    if (!credentialsSaved && rememberCredentials) {
                                        error = "登录成功，但无法保存记住登录设置；下次登录时请重新输入。"
                                    }
                                    onLoggedIn()
                                }
                            }
                        }
                    }
                }
            }
            DingTalkSection(repo = repo, onLoggedIn = onLoggedIn, onError = { error = it })
            SectionHeader("先体验一下")
            SettingsGroup {
                SettingsPreference("免登录预览", "使用离线演示数据查看界面", icon = NexioIcons.Search,
                    accent = SettingsAccents.Orange, onClick = onPreview)
                SettingDivider()
                SettingsPreference("设置与关于", "未登录也可查看应用设置", icon = NexioIcons.Theme,
                    accent = SettingsAccents.Purple, onClick = onOpenSettings)
            }

            if (error.isNotEmpty()) {
                FootnoteText(error, Modifier.padding(top = 12.dp), color = ds.danger)
            }

            FootnoteText(
                "认证直接在学校和学习通页面完成。密码默认不保存；只有兼容登录勾选“记住账号和密码”后，才会以加密形式保存在本机。验证码仍需每次手动输入。\n" +
                    "已连接的服务保留在本机；部分服务暂不可用时，可以稍后继续连接。",
                Modifier.padding(top = 20.dp),
            )
        }
    }
}

/** 账号登录中的操作使用共享主按钮；上方多留 4dp，与卡内 8dp 段距合计 12dp。 */
@Composable
private fun LoginActionButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    NexioActionButton(
        text = text,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        onClick = onClick,
    )
}

/** 钉钉扫码登录：SSE 拿 clientId → App 自绘二维码 → 钉钉扫 → ticket 回传换 TOKEN。 */
@Composable
private fun DingTalkSection(repo: Repository, onLoggedIn: () -> Unit, onError: (String) -> Unit) {
    val ds = LocalDs.current
    var active by remember { mutableStateOf(false) }
    // 会话序号：换票失败自动重试或手动刷新时递增，重启 SSE 连接拿新的 clientId/票据
    var sessionTick by remember { mutableStateOf(0) }
    var autoRetry by remember { mutableStateOf(0) }
    var clientId by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("") }
    var netDown by remember { mutableStateOf(false) }

    LaunchedEffect(active, sessionTick) {
        if (!active) return@LaunchedEffect
        var attempt = 0
        while (active && attempt < 3) {
            attempt++
            status = if (attempt == 1) "正在连接认证服务…" else "连接中断，正在重试（$attempt/3）…"
            // SSE 断连（Software caused connection abort 等）会沿 flow 抛异常：重连几次再报错
            val result = runCatching {
                repo.subscribeSse().collect { ev ->
                    when (ev) {
                        is com.menglimi.gdust.v2.data.SseEvent.Hello -> {
                            clientId = ev.clientId
                            status = "二维码已就绪，用钉钉扫一扫"
                        }
                        is com.menglimi.gdust.v2.data.SseEvent.Ticket -> {
                            status = "授权成功，正在进入…"
                            runCatching { repo.finishSso(ev.ticket) }
                                .onSuccess {
                                    autoRetry = 0
                                    active = false
                                    onLoggedIn()
                                }
                                .onFailure {
                                    // 失败后旧票据作废：同一张一次性票据不能重扫
                                    clientId = null
                                    if (it.isNetworkDown()) netDown = true
                                    // 概率性失败多为学校响应慢导致票据过期：自动换新二维码再试，
                                    // 超过次数后停下交还给用户（可手动刷新）
                                    if (autoRetry < 2 && !it.isNetworkDown()) {
                                        autoRetry++
                                        status = "票据未能换取会话，正在生成新的二维码…（$autoRetry/2）"
                                        sessionTick++
                                    } else {
                                        status = ""
                                        onError("票据换取失败：${it.message}\n请点「刷新二维码」再扫一次，或改用网页登录导入。")
                                    }
                                }
                        }
                        is com.menglimi.gdust.v2.data.SseEvent.NeedBind ->
                            onError("钉钉未绑定校园账号，请在钉钉打开的页面里完成绑定后重试")
                        is com.menglimi.gdust.v2.data.SseEvent.Error -> onError(ev.message)
                    }
                }
            }
            if (result.isSuccess || !active) return@LaunchedEffect
            val err = result.exceptionOrNull()
            // 最后一次失败才提示；中间失败静默重连
            if (attempt >= 3) {
                active = false
                clientId = null
                if (err?.isNetworkDown() == true) netDown = true
                else onError("认证服务连接不稳定，请重试")
                return@LaunchedEffect
            }
            kotlinx.coroutines.delay(1200L * attempt)
        }
    }

    SettingsGroup {
        SettingsPreference("钉钉扫码登录", "用已绑定校园账号的钉钉扫码授权", icon = NexioIcons.ContactsCircle,
            accent = SettingsAccents.Blue)
        SettingEditor {
            val cid = clientId
            if (cid == null) {
                Text("点下方按钮生成二维码，用钉钉扫一扫即可授权", fontSize = 13.sp, color = ds.sub)
                SettingActionText(text = if (active) "连接中…" else "生成登录二维码",
                    enabled = !active, modifier = Modifier.fillMaxWidth(), onClick = {
                    autoRetry = 0
                    active = true
                })
            } else {
                // 自绘二维码：内容 = CAS 授权页 URL（钉钉内打开会走 JSAPI 免登）
                val url = repo.mobieAuthUrl(cid)
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    QrCodeImage(content = url, size = 210.dp)
                }
                Text(status.ifEmpty { "用钉钉扫一扫上面的二维码" }, fontSize = 13.sp, color = ds.sub)
                // 手动刷新：换一张新的 clientId/票据；二维码过期或怀疑被占用时用。
                // 等待扫码期间 SSE 仍在挂起，刷新会重启会话序号取消旧连接。
                SettingActionText(text = "刷新二维码", modifier = Modifier.fillMaxWidth(), onClick = {
                    autoRetry = 0
                    clientId = null
                    status = ""
                    sessionTick++
                })
                Text("也可复制授权链接到钉钉内打开", fontSize = 13.sp, color = ds.sub)
            }
        }
    }

    NetworkDownDialog(visible = netDown, onDismiss = { netDown = false })
}

/**
 * 钉钉登录二维码：ZXing 生成最小矩阵 → 预渲染成 ImageBitmap → 一次 drawImage。
 * 不逐格绘制（512×512 会 26 万次 drawRect 直接掉帧）；前景固定纯黑，绝不吃主题色（否则扫不出来）。
 */
@Composable
private fun QrCodeImage(content: String, size: androidx.compose.ui.unit.Dp) {
    val bitmap = remember(content) { renderQrBitmap(content) }
    if (bitmap == null) {
        Text("二维码生成失败，请重试", fontSize = 13.sp, color = LocalDs.current.danger)
        return
    }
    androidx.compose.foundation.Image(
        bitmap = bitmap,
        contentDescription = "钉钉登录二维码",
        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
        filterQuality = androidx.compose.ui.graphics.FilterQuality.None,
        modifier = Modifier
            .widthIn(max = size).fillMaxWidth().aspectRatio(1f)
            // 二维码底必须保持纯白才能被扫描，只统一为连续圆角。
            .background(Color.White, remember { ContinuousRoundedRectangle(AppUiTokens.ItemCorner) })
            .padding(8.dp),
    )
}

/** 生成 N×N 黑白位图（宽高传 0 让 ZXing 用最小尺寸，一个模块一个像素）。 */
private fun renderQrBitmap(content: String): androidx.compose.ui.graphics.ImageBitmap? = runCatching {
    val hints = mapOf(
        com.google.zxing.EncodeHintType.MARGIN to 4,
        com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8",
        com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M,
    )
    val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(
        content,
        com.google.zxing.BarcodeFormat.QR_CODE,
        0,
        0,
        hints,
    )
    val w = matrix.width
    val h = matrix.height
    val pixels = IntArray(w * h)
    for (y in 0 until h) {
        for (x in 0 until w) {
            pixels[y * w + x] = if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
    }
    val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
    bmp.setPixels(pixels, 0, w, 0, 0, w, h)
    bmp.asImageBitmap()
}.getOrNull()
