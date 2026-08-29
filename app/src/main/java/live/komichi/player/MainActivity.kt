package live.komichi.player

import android.Manifest
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.media.AudioManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import live.komichi.player.i18n.LocalizedText as Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import live.komichi.player.data.AppPreferences
import live.komichi.player.ui.ActiveSheet
import live.komichi.player.ui.CenterTab
import live.komichi.player.ui.PlayerViewModel
import live.komichi.player.ui.PlaylistScope
import live.komichi.player.ui.TrackSortOrder
import live.komichi.player.ui.screens.PlayerScreen
import live.komichi.player.ui.shimeji.ShimejiPermissionActivity
import live.komichi.player.ui.shimeji.ShimejiPermissionChecker
import live.komichi.player.ui.theme.KomichiPlayerTheme
import live.komichi.player.widget.KomichiLiveWidgetProvider
import live.komichi.player.work.DynamicSyncWorker
import live.komichi.player.work.ShimejiHeartbeatWorker
import live.komichi.player.i18n.AppLanguageManager
import live.komichi.player.shimeji.ShimejiService
import live.komichi.player.ui.LanguageSelectionScreen

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguageManager.wrap(newBase))
    }

    private val viewModel: PlayerViewModel by viewModels()

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        volumeControlStream = AudioManager.STREAM_MUSIC

        val firstPrefs = AppPreferences(applicationContext)
        if (!firstPrefs.hasSelectedLanguage) {
            setContent {
                KomichiPlayerTheme {
                    LanguageSelectionScreen { language ->
                        firstPrefs.selectLanguage(language)
                        recreate()
                    }
                }
            }
            return
        }

        viewModel.initController(this)
        // 同步 SESSDATA 到 BilibiliDynamicRepository 静态字段
        live.komichi.player.data.AppPreferences.sBilibiliSessdata = live.komichi.player.data.AppPreferences(applicationContext).bilibiliSessdata
        // 启动时主动拉一次 B 站最新动态, 让首次进入"动态" tab 就有数据
        if (live.komichi.player.data.AppPreferences(applicationContext).dynamicSyncEnabled) {
            viewModel.refreshDynamics()
        }
        // 同步绑定 widget 用 controller (新 widget 用 B 站直播状态, 不需要播放 controller)

        // 启动 B 站动态后台同步
        val prefs = AppPreferences(applicationContext)
        if (prefs.dynamicSyncEnabled) {
            DynamicSyncWorker.schedule(applicationContext)
        }

        // Shimeji 心跳: 每 15min 写一次心跳时间, 供 ShimejiService 检测是否被杀
        if (prefs.petEnabled) {
            ShimejiHeartbeatWorker.schedule(applicationContext)
            // 覆盖安装、进程重启或系统回收后，偏好仍是开启但前台服务已不存在。
            // 权限齐全时随主界面恢复，避免只剩心跳任务却没有实际桌宠窗口。
            // 绘制悬浮窗才是桌宠窗口的硬条件。无障碍服务负责增强跨 App
            // 感知，通知权限只影响通知可见性，都不应阻止已启用的桌宠恢复。
            if (ShimejiPermissionChecker.canDrawOverlays(applicationContext)) {
                runCatching { ShimejiService.start(applicationContext) }
            }
        }

        // Android 13+ 弹通知权限请求 (用户拒绝就不发, 不会崩)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // 全局桌面 Shimeji 启动权限检查: 如果用户曾主动开过 (prefs.petEnabled = true)
        // 但当前 3 项权限不全 (被系统重置 / 被其他 app 关了), 启动时提醒.
        val shimejiReEnable = prefs.petEnabled &&
            !ShimejiPermissionChecker.isShimejiReady(applicationContext)
        val missingItems = if (shimejiReEnable) {
            ShimejiPermissionChecker.missingLabels(applicationContext)
        } else emptyList()

        // B 站 SESSDATA 检测: 没填过 + 用户没明确 dismiss 过, 才弹 Dialog
        val biliAuthPrefs = live.komichi.player.data.AppPreferences(applicationContext)
        val needBiliAuth = biliAuthPrefs.bilibiliSessdata.isBlank() && !biliAuthPrefs.biliAuthDismissed

        setContent {
            val state by viewModel.uiState.collectAsState()
            val config = LocalConfiguration.current
            // 自适应 DPI:
            //   width >= 720dp  →  "wide" (大屏手机横屏 / 折叠屏展开 / 平板 / 桌面) — 双栏布局
            //   width <  720dp  →  "compact" (手机竖屏) — 单栏布局
            val isWide = config.screenWidthDp >= 720

            // 应用用户字号缩放: 在系统字号基础上叠加用户倍率。
            // 旧实现把系统 fontScale 直接替换为 0.85~1.50，在部分 ROM 上会和
            // 系统显示缩放互相抵消，看起来像“切换没有生效”。
            val baseDensity = LocalDensity.current
            val scaledDensity = remember(baseDensity, state.fontScale) {
                Density(
                    density = baseDensity.density,
                    fontScale = baseDensity.fontScale * state.fontScale.coerceIn(0.85f, 1.50f)
                )
            }

            // 启动时检测到全局桌面小路未准备好, 弹个轻量 AlertDialog 提醒用户.
            // 仅当 prefs.petEnabled = true 且本次检查未全部授权时才会弹,
            // 首次安装或从未开过 Shimeji 的用户不会被骗到这个对话框.
            var showShimejiDialog by remember { mutableStateOf(shimejiReEnable) }
            var showBiliAuthDialog by remember { mutableStateOf(needBiliAuth) }
            val biliAuthLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
            ) { result ->
                if (result.resultCode == android.app.Activity.RESULT_OK) {
                    showBiliAuthDialog = false
                }
            }

            CompositionLocalProvider(LocalDensity provides scaledDensity) {
                KomichiPlayerTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize().background(Color.Transparent),
                        color = Color.Transparent
                    ) {
                        PlayerScreen(
                            state = state,
                            onPlayPauseClick = { viewModel.togglePlayPause() },
                            onNextClick = { viewModel.playNext() },
                            onPrevClick = { viewModel.playPrevious() },
                            onSeekTo = { viewModel.seekTo(it) },
                            onShuffleClick = { viewModel.toggleShuffle() },
                            onRepeatClick = { viewModel.toggleRepeat() },
                            onTrackSelect = { viewModel.playTrackAt(it) },
                            onSearchChange = { viewModel.setSearchQuery(it) },
                            onSortChange = { viewModel.setSortOrder(it) },
                            onScopeChange = { viewModel.setScope(it) },
                            onVolumeChange = { viewModel.setVolume(it) },
                            onFavoriteToggle = { viewModel.toggleFavorite(it) },
                            onRefresh = { viewModel.refresh() },
                            onOpenSheet = { viewModel.openSheet(it) },
                            onOpenCenterTab = { tab -> viewModel.openSheetWithTab(ActiveSheet.CENTER, tab) },
                            onCloseSheet = { viewModel.closeSheet() },
                            onFontScaleChange = { viewModel.setFontScale(it) },
                            onCompactModeChange = { viewModel.setCompactMode(it) },
                            onLiveAlarmChange = { viewModel.setLiveAlarm(it) },
                            onLiveAlarmOffsetChange = { viewModel.setLiveAlarmOffset(it) },
                            onPetEnabledChange = { enabled ->
                                if (enabled) {
                                    // 记录用户的开启意图；旧实现只打开权限页，没有把开关写回，
                                    // 导致服务、后台自启和 UI 状态互相矛盾。
                                    viewModel.setPetEnabled(true)
                                    if (viewModel.uiState.value.petCount == 0) viewModel.setPetCount(1)
                                    viewModel.closeSheet()
                                    startActivity(
                                        Intent(this, live.komichi.player.ui.shimeji.ShimejiPermissionActivity::class.java)
                                    )
                                } else {
                                    viewModel.setPetEnabled(false)
                                }
                            },
                            onPetCountChange = { viewModel.setPetCount(it) },
                            onPetScopeChange = { viewModel.setPetScope(it) },
                            onPetFoldableSideChange = { viewModel.setPetFoldableSide(it) },
                            onPetWalkSpeedChange = { viewModel.setPetWalkSpeed(it) },
                            onPetSpriteDpChange = { viewModel.setPetSpriteDp(it) },
                            onPetStyleChange = { viewModel.setPetStyle(it) },
                            onPetEdgeInsetChange = { viewModel.setPetEdgeInsetDp(it) },
                            onDynamicSyncChange = { viewModel.setDynamicSyncEnabled(it) },
                            currentLanguage = prefs.language,
                            onLanguageChange = { language ->
                                prefs.selectLanguage(language)
                                recreate()
                            },
                            isWideLayout = isWide,
                            viewModel = viewModel
                        )
                    }
                    if (showShimejiDialog) {
                        ShimejiReEnableDialog(
                            missingItems = missingItems,
                            onConfirm = {
                                showShimejiDialog = false
                                startActivity(
                                    Intent(this, ShimejiPermissionActivity::class.java)
                                )
                            },
                            onDismiss = { showShimejiDialog = false }
                        )
                    }
                    if (showBiliAuthDialog) {
                        BiliAuthDialog(
                            onConfirm = {
                                biliAuthLauncher.launch(
                                    Intent(this, live.komichi.player.ui.bilibili.BilibiliAuthActivity::class.java)
                                )
                            },
                            onDismiss = {
                                showBiliAuthDialog = false
                                live.komichi.player.data.AppPreferences(applicationContext).biliAuthDismissed = true
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 仅当 KomichiPlayer 自己处于前台且抽屉可见时隐藏桌宠。
        live.komichi.player.shimeji.ShimejiService.activeSheetOpen =
            viewModel.uiState.value.activeSheet != ActiveSheet.NONE
    }

    override fun onPause() {
        // 离开 APP 后必须立即恢复全局桌宠；否则从设置抽屉跳系统权限页时会一直隐身。
        live.komichi.player.shimeji.ShimejiService.activeSheetOpen = false
        super.onPause()
    }
}

/**
 * 启动时检测到全局桌面小路权限不全, 弹这个轻量 AlertDialog 提示用户.
 * 只在用户曾主动开过 Shimeji (prefs.petEnabled = true) 时才弹, 首次安装用户不被打扰.
 */
/**
 * 启动时检测到 SESSDATA 未填, 弹这个 Dialog 引导用户授权.
 */
@androidx.compose.runtime.Composable
private fun BiliAuthDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("授权 B 站账号") },
        text = {
            androidx.compose.foundation.layout.Column {
                Text("B 站新接口需要登录态才能拉动态, 点「去授权」在 App 内登录你的 B 站账号, 授权后会自动拿 SESSDATA 用于拉取最新动态和回复。", color = live.komichi.player.ui.theme.TextPrimary, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Text("SESSDATA 只存在本机, 不上传任何服务器。", color = live.komichi.player.ui.theme.KomichiYellow, fontSize = 11.sp)
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onConfirm) {
                Text("去授权", color = live.komichi.player.ui.theme.KomichiRed, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text("以后再说", color = live.komichi.player.ui.theme.TextSecondary, fontSize = 13.sp)
            }
        },
        containerColor = live.komichi.player.ui.theme.Asphalt
    )
}

@androidx.compose.runtime.Composable
private fun ShimejiReEnableDialog(
    missingItems: List<String>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "✨ 全局桌面小路没跑起来",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            val body = buildString {
                append("检测到 KomichiPlayer 的全局桌面小路 Shimeji 没在跑 (可能被系统重置了无障示或浮窗权限).\n\n")
                append("还缺:")
                missingItems.forEach { append("\n• $it") }
                append("\n\n要让小路在你系统桌面上走来走去, 需要保持这些权限.")
            }
            Text(body, fontSize = 13.sp)
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("去开启", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("以后再说")
            }
        }
    )
}
