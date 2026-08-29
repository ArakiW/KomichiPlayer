package live.komichi.player.ui.shimeji

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import live.komichi.player.i18n.LocalizedText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import live.komichi.player.data.AppPreferences
import live.komichi.player.shimeji.ShimejiAccessibilityService
import live.komichi.player.shimeji.ShimejiService
import live.komichi.player.ui.theme.Asphalt
import live.komichi.player.ui.theme.AsphaltDeep
import live.komichi.player.ui.theme.KomichiRed
import live.komichi.player.ui.theme.KomichiYellow
import live.komichi.player.ui.theme.TextPrimary
import live.komichi.player.ui.theme.TextSecondary

/**
 * 全局 Shimeji 权限引导页.
 *
 * 检测 3 项权限, 全开后启动 [ShimejiService]:
 *  1. SYSTEM_ALERT_WINDOW      → 设置 → 应用 → 特殊权限 → 显示在其他应用上层
 *  2. BIND_ACCESSIBILITY_SERVICE → 设置 → 无障碍 → KomichiPlayer Shimeji
 *  3. POST_NOTIFICATIONS (13+)  → 通知权限
 */
class ShimejiPermissionActivity : live.komichi.player.i18n.LocalizedActivity() {

    private var autoStartArmed = true

    private val requestNotification =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { tryAutoStart() }

    /**
     * 刷新计数器 — 提到 Activity 字段, 每次 onResume +1, Compose 自动重组,
     * PermissionScreen 里 [remember(refresh)] 会重新计算权限状态.
     *
     * 重要: 不能在 onResume 里再调一次 setContent { ... } 把 Composable 树整个替换掉,
     * 否则会把上一次 setContent 写好的 UI 全部清空 → 页面空白.
     */
    private val refreshState = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PermissionScreen(
                refresh = refreshState.intValue,
                onRequestOverlay = { requestOverlay() },
                onRequestAccessibility = { requestAccessibility() },
                onRequestNotification = { requestNotification() },
                onStartShimeji = { startShimeji() },
                onClose = { finish() }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        // 递增 refresh 触发 Compose 重组, remember(refresh) 重新读系统权限
        refreshState.intValue = refreshState.intValue + 1
        tryAutoStart()
    }

    private fun startShimeji() {
        if (!ShimejiPermissionChecker.isShimejiReady(applicationContext)) return
        autoStartArmed = false
        AppPreferences(applicationContext).apply {
            petEnabled = true
            if (petCount == 0) petCount = 1
        }
        ShimejiService.activeSheetOpen = false
        val started = runCatching { ShimejiService.start(applicationContext) }
            .onFailure { android.util.Log.e("ShimejiPermission", "start failed", it) }
            .isSuccess
        if (!started) {
            autoStartArmed = true
            return
        }
        setResult(Activity.RESULT_OK)
        // 服务启动后, 自动跳到分步保活引导 (各 ROM 厂商)
        runCatching {
            startActivity(
                Intent(this, ShimejiBootGuideActivity::class.java)
            )
        }
        finish()
    }

    /** 最后一项系统权限开启后回到本页，直接完成用户刚才请求的启动动作。 */
    private fun tryAutoStart() {
        if (!autoStartArmed || !ShimejiPermissionChecker.isShimejiReady(applicationContext)) return
        window.decorView.postDelayed({
            if (autoStartArmed && ShimejiPermissionChecker.isShimejiReady(applicationContext)) startShimeji()
        }, 250L)
    }

    private fun requestOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
    }

    /**
     * 跳到无障碍设置, 并尽量直接定位到 KomichiPlayer Shimeji 这一条.
     *
     * 小米 15 Ultra (HyperOS 2) 上, 标准 [Settings.ACTION_ACCESSIBILITY_SETTINGS] 跳进去要
     * 用户自己翻 "已下载的应用" 才能找到, 体验差. 优化路径:
     *
     *  1) Android 12+ 通用: ACTION_ACCESSIBILITY_SETTINGS + EXTRA_FRAGMENT_ARG_KEY 直跳 component
     *  2) 标准无障碍主页
     *  3) MIUI 隐私中心 → 无障碍 (HyperOS 走 com.miui.privacycenter, 旧 MIUI 走 com.miui.securitycenter)
     *  4) App 详情页 (最后保底, 至少能让用户看到"权限"里勾无障碍)
     */
    private fun requestAccessibility() {
        val svcComponent = ComponentName(this, ShimejiAccessibilityService::class.java)
        val componentStr = svcComponent.flattenToString()

        val candidates = mutableListOf<Intent>().apply {
            // 1) 直跳 component (Android 12+ / MIUI 14+ / HyperOS 1+ 都认)
            // EXTRA_FRAGMENT_ARG_KEY 是 Settings 的 hidden 静态字段, 直接用字符串字面量
            add(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                putExtra("settings:fragment_args_key", componentStr)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            // 2) 标准无障示主页
            add(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            // 3) MIUI 隐私中心 (小米 15U HyperOS 2 走这个)
            add(Intent().apply {
                component = ComponentName(
                    "com.miui.privacycenter",
                    "com.miui.privacycenter.activity.AccessibilityActivity"
                )
                putExtra("component_name", componentStr)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            // 4) 老 MIUI 安全中心
            add(Intent().apply {
                component = ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.securitycenter.AccessibilitySettingsActivity"
                )
                putExtra("component_name", componentStr)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }

        for (intent in candidates) {
            if (runCatching {
                    if (intent.resolveActivity(packageManager) != null) {
                        startActivity(intent); true
                    } else false
                }.getOrDefault(false)
            ) return
        }

        // 5) 全部失败, 跳 app 详情页 (让用户自己看)
        runCatching {
            startActivity(
                Intent("android.settings.APPLICATION_DETAILS_SETTINGS").apply {
                    data = Uri.parse("package:$packageName")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    private fun requestNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotification.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@Composable
private fun PermissionScreen(
    refresh: Int,
    onRequestOverlay: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestNotification: () -> Unit,
    onStartShimeji: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    // 用 refresh 触发重新计算
    val overlayGranted = remember(refresh) { canDrawOverlays(context) }
    val accGranted = remember(refresh) { isAccessibilityEnabled(context) }
    val notifGranted = remember(refresh) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }
    val allGranted = overlayGranted && accGranted && notifGranted

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Asphalt)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            Spacer(Modifier.height(40.dp))
            Text(
                "✨ 全局桌面 Shimeji",
                color = KomichiRed,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "开启 3 个权限后, 一群小路会在系统桌面上走来走去, 跨 app 都能看到",
                color = TextSecondary,
                fontSize = 13.sp
            )

            Spacer(Modifier.height(28.dp))

            // 三项权限卡片
            PermissionCard(
                title = "1. 显示在其他应用上层",
                desc = "让小路浮窗能画在所有 app 上面",
                granted = overlayGranted,
                onClick = onRequestOverlay
            )
            Spacer(Modifier.height(12.dp))
            PermissionCard(
                title = "2. 无障碍服务",
                desc = "Shimeji 的核心, 跨 app 渲染需要",
                granted = accGranted,
                onClick = onRequestAccessibility
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Spacer(Modifier.height(12.dp))
                PermissionCard(
                    title = "3. 通知权限",
                    desc = "前台服务通知 + 直播开播推送",
                    granted = notifGranted,
                    onClick = onRequestNotification
                )
            }

            Spacer(Modifier.weight(1f))

            // 启动按钮
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(if (allGranted) KomichiRed else AsphaltDeep)
                    .clickable(enabled = allGranted) { onStartShimeji() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (allGranted) "✨  启动小路 Shimeji" else "请先开启上方 3 项权限",
                    color = if (allGranted) Color.White else TextSecondary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "稍后再说",
                color = TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClose),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    desc: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(AsphaltDeep)
            .clickable(enabled = !granted) { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (granted) KomichiYellow else Color(0xFF555555)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (granted) "✓" else "!",
                color = if (granted) Color(0xFF1A1A1A) else Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                desc,
                color = TextSecondary,
                fontSize = 10.sp
            )
        }
        Text(
            if (granted) "已授权" else "去授权 >",
            color = if (granted) KomichiYellow else KomichiRed,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun canDrawOverlays(context: android.content.Context): Boolean =
    ShimejiPermissionChecker.canDrawOverlays(context)

private fun isAccessibilityEnabled(context: android.content.Context): Boolean =
    ShimejiPermissionChecker.isAccessibilityEnabled(context)
