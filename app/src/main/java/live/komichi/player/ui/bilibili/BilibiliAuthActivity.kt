package live.komichi.player.ui.bilibili

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import live.komichi.player.data.AppPreferences
import live.komichi.player.i18n.LocalizedText as Text
import live.komichi.player.ui.theme.Asphalt
import live.komichi.player.ui.theme.AsphaltDeep
import live.komichi.player.ui.theme.KomichiRed
import live.komichi.player.ui.theme.KomichiYellow
import live.komichi.player.ui.theme.TextPrimary
import live.komichi.player.ui.theme.TextSecondary

/**
 * B 站授权页。
 *
 * Android 的应用沙箱不允许读取已安装 B 站 App 的 Cookie，因此这里打开 B 站官方
 * HTTPS 登录页。用户在本应用 WebView 完成登录后，自动从本 WebView 的 CookieManager
 * 识别 HttpOnly SESSDATA，并只保存到 KomichiPlayer 的私有 SharedPreferences。
 */
class BilibiliAuthActivity : live.komichi.player.i18n.LocalizedActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var authStatus by mutableStateOf("正在打开 B 站安全登录页…")
    private var captured = false
    private lateinit var webView: WebView

    private val cookieProbe = object : Runnable {
        override fun run() {
            if (!captured) {
                captureSessdataFromWebView()
                handler.postDelayed(this, COOKIE_PROBE_MS)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = createLoginWebView()
        setContent {
            AuthScreen(
                webView = webView,
                status = authStatus,
                onSaveManual = { saveSessdata(normalizeSessdata(it)) },
                onReload = {
                    authStatus = "正在重新载入登录页…"
                    webView.loadUrl(LOGIN_URL)
                },
                onClose = { finish() }
            )
        }
        webView.loadUrl(LOGIN_URL)
    }

    override fun onResume() {
        super.onResume()
        // 登录表单属于敏感输入界面，避免全局桌宠遮挡手机号、验证码或密码输入。
        live.komichi.player.shimeji.ShimejiService.activeSheetOpen = true
        handler.removeCallbacks(cookieProbe)
        handler.post(cookieProbe)
    }

    override fun onPause() {
        handler.removeCallbacks(cookieProbe)
        live.komichi.player.shimeji.ShimejiService.activeSheetOpen = false
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacks(cookieProbe)
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.webViewClient = WebViewClient()
            webView.destroy()
        }
        super.onDestroy()
    }

    private fun createLoginWebView(): WebView = WebView(this).apply {
        setBackgroundColor(android.graphics.Color.rgb(8, 11, 16))
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.safeBrowsingEnabled = true
        }
        val loginWebView = this
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(loginWebView, true)
        }
        webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                authStatus = "正在载入 B 站官方页面…"
                captureSessdataFromWebView()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                authStatus = "请完成 B 站登录，成功后会自动返回"
                captureSessdataFromWebView()
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                captureSessdataFromWebView()
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val scheme = request?.url?.scheme?.lowercase()
                return scheme != "https" && scheme != "http"
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    authStatus = "登录页加载失败，请检查网络后重试"
                }
            }
        }
    }

    private fun captureSessdataFromWebView() {
        if (captured) return
        val cookieManager = CookieManager.getInstance()
        val sessdata = COOKIE_URLS.asSequence()
            .mapNotNull { cookieManager.getCookie(it) }
            .mapNotNull(::extractSessdata)
            .firstOrNull { it.isNotBlank() }
        if (!sessdata.isNullOrBlank()) saveSessdata(sessdata)
    }

    private fun saveSessdata(raw: String) {
        val sessdata = normalizeSessdata(raw)
        if (sessdata.isBlank() || captured) return
        captured = true
        handler.removeCallbacks(cookieProbe)
        AppPreferences(applicationContext).apply {
            bilibiliSessdata = sessdata
            biliAuthDismissed = false
        }
        AppPreferences.sBilibiliSessdata = sessdata
        CookieManager.getInstance().flush()
        authStatus = "授权成功，正在返回…"
        setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_SESSDATA, "captured"))
        handler.postDelayed({ finish() }, 650L)
    }

    companion object {
        const val EXTRA_SESSDATA = "sessdata"
        private const val LOGIN_URL = "https://passport.bilibili.com/login"
        private const val COOKIE_PROBE_MS = 900L
        private val COOKIE_URLS = listOf(
            "https://www.bilibili.com/",
            "https://passport.bilibili.com/",
            "https://api.bilibili.com/"
        )

        private fun extractSessdata(cookieHeader: String): String? = cookieHeader
            .split(';')
            .asSequence()
            .map(String::trim)
            .firstOrNull { it.startsWith("SESSDATA=", ignoreCase = true) }
            ?.substringAfter('=')
            ?.trim()

        private fun normalizeSessdata(value: String): String =
            extractSessdata(value) ?: value.trim().removePrefix("SESSDATA=")
    }
}

@Composable
private fun AuthScreen(
    webView: WebView,
    status: String,
    onSaveManual: (String) -> Unit,
    onReload: () -> Unit,
    onClose: () -> Unit
) {
    var showManual by remember { mutableStateOf(false) }
    var manualValue by remember { mutableStateOf("") }
    Box(modifier = Modifier.fillMaxSize().background(Asphalt)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("B 站安全登录", color = KomichiRed, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("官方登录页 · 自动识别 SESSDATA", color = TextSecondary, fontSize = 11.sp)
                }
                TextButton(onClick = onClose) { Text("关闭", color = TextSecondary) }
            }

            Row(
                modifier = Modifier.fillMaxWidth().background(AsphaltDeep).padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(status, color = KomichiYellow, fontSize = 12.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onReload) { Text("重试", color = KomichiRed) }
            }

            AndroidView(
                factory = { webView },
                modifier = Modifier.fillMaxWidth().weight(1f)
            )

            Column(
                modifier = Modifier.fillMaxWidth().background(AsphaltDeep).navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    "登录成功后自动保存；SESSDATA 仅留在本机，不上传服务器。",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
                TextButton(onClick = { showManual = !showManual }) {
                    Text(if (showManual) "收起手动输入" else "登录页不可用？手动输入", color = TextPrimary)
                }
                if (showManual) {
                    OutlinedTextField(
                        value = manualValue,
                        onValueChange = { manualValue = it },
                        label = { Text("SESSDATA") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { onSaveManual(manualValue) },
                        enabled = manualValue.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = KomichiRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("保存并返回", color = TextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
