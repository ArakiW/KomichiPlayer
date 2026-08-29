package live.komichi.player.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import live.komichi.player.i18n.LocalizedText as Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import coil.compose.AsyncImage
import coil.request.ImageRequest
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import live.komichi.player.alarm.LiveAlarmManager
import live.komichi.player.data.AlbumRecommendation
import live.komichi.player.data.CoverSong
import live.komichi.player.data.GalleryImage
import live.komichi.player.data.GalleryPost
import live.komichi.player.data.KomichiProfile
import live.komichi.player.data.MusicTrack
import live.komichi.player.ui.ActiveSheet
import live.komichi.player.ui.CenterTab
import live.komichi.player.ui.PlayerUiState
import live.komichi.player.ui.PlaylistScope
import live.komichi.player.ui.TrackSortOrder
import live.komichi.player.ui.theme.Asphalt
import live.komichi.player.ui.theme.AsphaltDeep
import live.komichi.player.ui.theme.AsphaltSurface
import live.komichi.player.ui.theme.KomichiBlue
import live.komichi.player.ui.theme.KomichiBlueBright
import live.komichi.player.ui.theme.KomichiRed
import live.komichi.player.ui.theme.KomichiRedBright
import live.komichi.player.ui.theme.KomichiYellow
import live.komichi.player.ui.theme.NavyDark
import live.komichi.player.ui.theme.SurfaceDark
import live.komichi.player.ui.theme.TextPrimary
import live.komichi.player.ui.theme.TextSecondary
import live.komichi.player.util.WorldClock
import live.komichi.player.util.BilibiliNavigation
import live.komichi.player.i18n.AppLanguage
import live.komichi.player.i18n.AppLanguageManager
import androidx.compose.foundation.layout.FlowRow

/**
 * Komichi Player 主屏.
 *
 * 把以下 4 个公开站点的真实内容都整合进来:
 *   - komichi.live  → 音乐曲库 + 推荐专辑 (顶部)
 *   - komichi.cn    → 角色设定 / 站点介绍 (抽屉)
 *   - komichi-vup.com → 二创画廊 + 翻唱列表 + 04:00 世界时钟
 *   - moegirl + bili topic → 角色档案 + 周一电台 / 提交
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    state: PlayerUiState,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onPrevClick: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onShuffleClick: () -> Unit,
    onRepeatClick: () -> Unit,
    onTrackSelect: (Int) -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (TrackSortOrder) -> Unit,
    onScopeChange: (PlaylistScope) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onFavoriteToggle: (MusicTrack) -> Unit,
    onRefresh: () -> Unit,
    onOpenSheet: (ActiveSheet) -> Unit,
    onOpenCenterTab: (CenterTab) -> Unit = {},
    onCloseSheet: () -> Unit,
    onFontScaleChange: (Float) -> Unit = {},
    onCompactModeChange: (Boolean) -> Unit = {},
    onLiveAlarmChange: (Boolean) -> Unit = {},
    onLiveAlarmOffsetChange: (Int) -> Unit = {},
    onPetEnabledChange: (Boolean) -> Unit = {},
    onPetCountChange: (Int) -> Unit = {},
    onPetScopeChange: (Int) -> Unit = {},
    onPetFoldableSideChange: (Int) -> Unit = {},
    onPetWalkSpeedChange: (Float) -> Unit = {},
    onPetSpriteDpChange: (Int) -> Unit = {},
    onPetStyleChange: (Int) -> Unit = {},
    onPetEdgeInsetChange: (Int) -> Unit = {},
    onDynamicSyncChange: (Boolean) -> Unit = {},
    currentLanguage: AppLanguage = AppLanguage.SIMPLIFIED_CHINESE,
    onLanguageChange: (AppLanguage) -> Unit = {},
    isWideLayout: Boolean = false,
    /** ViewModel 引用, 用于订阅 petEvents 流. 不传则桌面小人收不到切歌/收藏事件. */
    viewModel: live.komichi.player.ui.PlayerViewModel? = null
) {
    val systemInsetBottom = WindowInsets.systemBars.asPaddingValues()
    val context = androidx.compose.ui.platform.LocalContext.current
    val localScanner = remember { live.komichi.player.data.LocalMediaScanner(context) }
    var showViviye by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "Vinyl")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "Rotation"
    )
    val currentRotation = if (state.isPlaying) rotation else 0f

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.errorMessage) {
        val msg = state.errorMessage
        if (!msg.isNullOrBlank()) snackbarHostState.showSnackbar(AppLanguageManager.translate(context, msg))
    }

    val currentLive = state.liveStatus
        ?: live.komichi.player.data.BilibiliLiveRepository.LiveStatus(
            isLive = false,
            roomId = BilibiliNavigation.KOMICHI_ROOM_ID,
            title = "四时小路直播间",
            coverUrl = null,
            sourceAvailable = false
        )

    // 桌面小人已迁到全局 Shimeji (AccessibilityService + WindowManager 全局浮窗),
    // 主屏里不再有 app 内 pet 层.

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // 0) 当前曲目的封面 → 高斯模糊 → 暗色蒙版 (静态, GPU 缓存, 切歌瞬间重新算)
        val coverUrl = state.currentTrack?.coverUrl
        if (!coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(coverUrl)
                    .crossfade(600)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(36.dp)
            )
            // 暗色蒙版, 保证控件可读
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Asphalt.copy(alpha = 0.65f),
                            0.5f to AsphaltDeep.copy(alpha = 0.75f),
                            1f to Asphalt.copy(alpha = 0.85f)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.30f))
            )
        } else {
            // 无封面时 fallback: 纯渐变
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(Asphalt, AsphaltDeep, Asphalt)))
            )
        }

        // 1) 桌面小人: 现在由全局 ShimejiAccessibilityService + 全局 WindowManager 浮窗
        //    渲染, 不在主屏 Box 内画 pet. 旧 KomichiPetField 引用已删.

        if (isWideLayout) {
            // ——— 宽屏布局 (平板 / 折叠屏展开 / 大屏手机横屏) ———
            // 左 5/12: 当前播放信息 + 控制
            // 右 7/12: 收藏/全部曲库的轻量列表 + 入口 chips
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxSize()) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier
                        .weight(5f)
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    TopBar(onOpenSheet = onOpenSheet, onRefresh = onRefresh, onUnlockViviye = { showViviye = true })
                    Spacer(Modifier.height(4.dp))
                    // 小路 B 站直播状态条 (置顶最醒目位置, 任何状态都显示)
                    LiveStatusBar(
                        isLive = currentLive.isLive,
                        title = currentLive.title,
                        roomId = currentLive.roomId,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    )
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            VinylCover(coverUrl = state.currentTrack?.coverUrl, rotation = currentRotation)
                            Spacer(Modifier.height(4.dp))
                            TrackInfo(track = state.currentTrack, isBuffering = state.isBuffering)
                            ProgressRow(positionMs = state.currentPositionMs, durationMs = state.durationMs, onSeekTo = onSeekTo)
                            Spacer(Modifier.height(8.dp))
                            MainControls(state, onPlayPauseClick, onPrevClick, onNextClick, onShuffleClick, onRepeatClick, onVolumeChange)
                        }
                        Column(modifier = Modifier.weight(1f).padding(start = 16.dp)) {
                            SidePanelLibraryList(
                                state = state,
                                onTrackSelect = onTrackSelect,
                                onFavoriteToggle = onFavoriteToggle,
                                onOpenSheet = onOpenSheet
                            )
                        }
                    }
                    BottomRow(
                        state = state,
                        onFavoriteToggle = { state.currentTrack?.let { onFavoriteToggle(it) } },
                        onOpenSheet = onOpenSheet
                    )
                    Spacer(Modifier.height(6.dp))
                    FunctionDrawerHandle(onOpen = { onOpenSheet(ActiveSheet.CENTER) })
                    Spacer(Modifier.height(systemInsetBottom.calculateBottomPadding()))
                }
            }
        } else {
            // ——— 紧凑布局 (手机竖屏) ———
            // 主页根节点必须是严格的一屏固定视口。1.7.5 曾在这里直接挂
            // verticalScroll，导致用户从任意位置拖动都会把标题、控制器和
            // 功能抽屉整体带走。高度适配只能由中间封面区域吸收，不能再让
            // 根容器滚动；需要滚动的曲库/设置仅在各自 BottomSheet 内处理。
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
            ) {
                TopBar(onOpenSheet = onOpenSheet, onRefresh = onRefresh, onUnlockViviye = { showViviye = true })
                LiveStatusBar(
                    isLive = currentLive.isLive,
                    title = currentLive.title,
                    roomId = currentLive.roomId,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
                )
                // 唱片是主页唯一允许伸缩的区域。小屏/大字号时缩小唱片，
                // 其余主操作仍完整留在屏幕内，且不会产生根级滚动手势。
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val available = (minOf(maxWidth, maxHeight) - 8.dp).coerceAtLeast(0.dp)
                    VinylCover(
                        coverUrl = state.currentTrack?.coverUrl,
                        rotation = currentRotation,
                        compact = state.compactMode,
                        maxOuterSize = available
                    )
                }
                TrackInfo(track = state.currentTrack, isBuffering = state.isBuffering)
                ProgressRow(positionMs = state.currentPositionMs, durationMs = state.durationMs, onSeekTo = onSeekTo)
                Spacer(Modifier.height(8.dp))
                MainControls(state, onPlayPauseClick, onPrevClick, onNextClick, onShuffleClick, onRepeatClick, onVolumeChange)
                BottomRow(
                    state = state,
                    onFavoriteToggle = { state.currentTrack?.let { onFavoriteToggle(it) } },
                    onOpenSheet = onOpenSheet
                )
                Spacer(Modifier.height(6.dp))
                FunctionDrawerHandle(onOpen = { onOpenSheet(ActiveSheet.CENTER) })
                Spacer(Modifier.height(systemInsetBottom.calculateBottomPadding()))
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = systemInsetBottom.calculateBottomPadding() + 24.dp),
            snackbar = { data -> Snackbar(snackbarData = data, containerColor = KomichiRed, contentColor = TextPrimary) }
        )

        // viviye (前世) 神秘入口全屏覆盖: 点击顶部标题 10 次触发
        if (showViviye) {
            live.komichi.player.ui.ViviyeScreen(
                scanner = localScanner,
                onClose = { showViviye = false }
            )
        }
    }

    // ——— 各种抽屉面板 ———
    if (state.activeSheet == ActiveSheet.CENTER) {
        ModalBottomSheet(
            onDismissRequest = onCloseSheet,
            containerColor = AsphaltSurface
        ) {
            CenterSheet(
                state = state,
                onSearchChange = onSearchChange,
                onSortChange = onSortChange,
                onScopeChange = onScopeChange,
                onTrackSelect = onTrackSelect,
                onFavoriteToggle = onFavoriteToggle,
                onRefreshDynamics = { viewModel?.refreshDynamics() },
                onRefreshAll = { viewModel?.refreshAllContent() },
                onCenterTabConsumed = { viewModel?.clearCenterInitialTab() },
                liveAlarmEnabled = state.liveAlarmEnabled,
                onLiveAlarmToggle = { onLiveAlarmChange(!state.liveAlarmEnabled) },
                liveRoomId = currentLive.roomId,
                onCloseSheet = onCloseSheet
            )
        }
    }
    if (state.activeSheet == ActiveSheet.PROFILE) {
        ModalBottomSheet(
            onDismissRequest = onCloseSheet,
            containerColor = AsphaltSurface
        ) {
            ProfileSheet(profile = state.profile, onCloseSheet = onCloseSheet)
        }
    }
    if (state.activeSheet == ActiveSheet.WORLD_CLOCK) {
        ModalBottomSheet(
            onDismissRequest = onCloseSheet,
            containerColor = AsphaltSurface
        ) {
            WorldClockSheet(onCloseSheet = onCloseSheet)
        }
    }
    // 全局小路 sprite 暂停: 当任意 sheet 弹起时让 sprite 渲染空白, 避免遮挡 sheet 内容
    androidx.compose.runtime.LaunchedEffect(state.activeSheet) {
        live.komichi.player.shimeji.ShimejiService.activeSheetOpen =
            state.activeSheet != ActiveSheet.NONE
    }
    if (state.activeSheet == ActiveSheet.SETTINGS) {
        ModalBottomSheet(
            onDismissRequest = onCloseSheet,
            containerColor = AsphaltSurface
        ) {
            SettingsSheet(
                currentFontScale = state.fontScale,
                compactMode = state.compactMode,
                liveAlarmEnabled = state.liveAlarmEnabled,
                liveAlarmOffsetMin = state.liveAlarmOffsetMin,
                liveAlarmNextTriggerAt = state.liveAlarmNextTriggerAt,
                petEnabled = state.petEnabled,
                petCount = state.petCount,
                petScope = state.petScope,
                petFoldableSide = state.petFoldableSide,
                petWalkSpeed = state.petWalkSpeed,
                petSpriteDp = state.petSpriteDp,
                petStyle = state.petStyle,
                petEdgeInsetDp = state.petEdgeInsetDp,
                dynamicSyncEnabled = state.dynamicSyncEnabled,
                onFontScaleChange = onFontScaleChange,
                onCompactModeChange = onCompactModeChange,
                onLiveAlarmChange = onLiveAlarmChange,
                onLiveAlarmOffsetChange = onLiveAlarmOffsetChange,
                onPetEnabledChange = onPetEnabledChange,
                onPetCountChange = onPetCountChange,
                onPetScopeChange = onPetScopeChange,
                onPetFoldableSideChange = onPetFoldableSideChange,
                onPetWalkSpeedChange = onPetWalkSpeedChange,
                onPetSpriteDpChange = onPetSpriteDpChange,
                onPetStyleChange = onPetStyleChange,
                onPetEdgeInsetChange = onPetEdgeInsetChange,
                onDynamicSyncChange = onDynamicSyncChange,
                currentLanguage = currentLanguage,
                onLanguageChange = onLanguageChange,
                onCloseSheet = onCloseSheet
            )
        }
    }
}

// ════════════════════════════════════════════════════════════════════════
//  顶部
// ════════════════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(
    onOpenSheet: (ActiveSheet) -> Unit,
    onRefresh: () -> Unit,
    /** viviye 神秘入口: 点击标题 10 次触发 */
    onUnlockViviye: () -> Unit
) {
    var tapCount by remember { mutableStateOf(0) }
    val lastTapTime = remember { mutableStateOf(0L) }

    fun handleTitleTap() {
        val now = System.currentTimeMillis()
        if (now - lastTapTime.value > 5000L) tapCount = 0
        lastTapTime.value = now
        tapCount += 1
        if (tapCount >= 10) {
            tapCount = 0
            onUnlockViviye()
        }
    }

    TopAppBar(
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { handleTitleTap() }
                        )
                    }
            ) {
                Text(
                    text = "四时小路 KOMICHI",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp,
                    color = KomichiRed
                )
                Text(
                    text = "和小路一起听歌 · 04:00",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = { onOpenSheet(ActiveSheet.PROFILE) }) {
                Icon(Icons.Rounded.Star, contentDescription = "小路档案", tint = KomichiYellow)
            }
        },
        actions = {
            IconButton(onClick = { onOpenSheet(ActiveSheet.CENTER) }) {
                Icon(Icons.Rounded.LibraryMusic, contentDescription = "小路中心", tint = TextPrimary)
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新歌单", tint = TextSecondary)
            }
            IconButton(onClick = { onOpenSheet(ActiveSheet.SETTINGS) }) {
                Icon(Icons.Rounded.Settings, contentDescription = "设置", tint = KomichiYellow)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            titleContentColor = TextPrimary
        )
    )
}

// ════════════════════════════════════════════════════════════════════════
//  主屏组件
// ════════════════════════════════════════════════════════════════════════

/**
 * 宽屏布局右侧栏: 快速曲库预览 + "打开小路中心" 单个入口.
 * 用来在平板 / 折叠屏 / 大屏手机上代替底部 chips, 让用户一眼看到当前曲目列表.
 */
@Composable
private fun SidePanelLibraryList(
    state: PlayerUiState,
    onTrackSelect: (Int) -> Unit,
    onFavoriteToggle: (MusicTrack) -> Unit,
    onOpenSheet: (ActiveSheet) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text("小路电台", color = KomichiRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text("共 ${state.library.size} 首 · 我的收藏 ${state.favorites.size}",
            color = TextSecondary, fontSize = 10.sp)
        Spacer(Modifier.height(8.dp))

        // 单个入口按钮 — 引导到统一的「小路中心」抽屉
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = KomichiRed.copy(alpha = 0.18f),
            border = androidx.compose.foundation.BorderStroke(1.dp, KomichiRed),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { onOpenSheet(ActiveSheet.CENTER) }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.LibraryMusic, contentDescription = null,
                    tint = KomichiRed, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("小路中心", color = TextPrimary,
                        fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("曲库 · 翻唱 · 推荐 · 画廊 · 更新",
                        color = TextSecondary, fontSize = 9.sp)
                }
                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null,
                    tint = KomichiRed, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(10.dp))

        // 当前列表预览 (前 12 条, 选中态)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(items = state.visibleTracks.take(12), key = { _, t -> t.id }) { index, track ->
                val isCurrent = state.currentTrack?.id == track.id
                val isFav = state.favorites.any { it.id == track.id }
                PlaylistRow(
                    index = index, track = track,
                    isCurrent = isCurrent, isPlayingCurrent = isCurrent && state.isPlaying,
                    isFavorite = isFav,
                    onSelect = { onTrackSelect(index) },
                    onToggleFavorite = { onFavoriteToggle(track) }
                )
            }
        }
    }
}

@Composable
private fun VinylCover(
    coverUrl: String?,
    rotation: Float,
    compact: Boolean = false,
    maxOuterSize: Dp? = null
) {
    val preferredOuterSize = if (compact) 205.dp else 260.dp
    val outerSize = maxOuterSize?.coerceAtMost(preferredOuterSize) ?: preferredOuterSize
    val discSize = outerSize * (244f / 260f)
    val coverSize = outerSize * (170f / 260f)
    val hubSize = (outerSize * (36f / 260f)).coerceAtMost(36.dp)
    val centerSize = (outerSize * (14f / 260f)).coerceAtMost(14.dp)
    Box(
        modifier = Modifier.fillMaxWidth().clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(outerSize)
                .shadow(elevation = 22.dp, shape = CircleShape, ambientColor = KomichiRed, spotColor = KomichiBlueBright)
                .background(
                    brush = Brush.radialGradient(colors = listOf(Color(0xFF25224F), Color(0xFF080B10))),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(modifier = Modifier.size(discSize).clip(CircleShape).background(Color(0xFF10101E)))
            AsyncImage(
                model = ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                    .data(coverUrl).crossfade(true).build(),
                contentDescription = "封面",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(coverSize).rotate(rotation).clip(CircleShape)
            )
            Box(modifier = Modifier.size(hubSize).clip(CircleShape).background(Asphalt))
            Box(modifier = Modifier.size(centerSize).clip(CircleShape).background(KomichiRed))
        }
    }
}

@Composable
private fun TrackInfo(track: MusicTrack?, isBuffering: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
    ) {
        Surface(
            color = KomichiRed.copy(alpha = 0.18f),
            shape = RoundedCornerShape(6.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, KomichiRed.copy(alpha = 0.55f))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(if (isBuffering) KomichiYellow else KomichiRed))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "小路电台 · 04:00",
                    color = TextPrimary, fontWeight = FontWeight.Bold,
                    fontSize = 10.sp, letterSpacing = 1.5.sp
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = track?.title ?: "正在加载小路电台...",
            style = MaterialTheme.typography.headlineSmall, color = TextPrimary,
            fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        val sub = when {
            track == null -> ""
            track.dateLabel.isNotBlank() -> "${track.artist} · ${track.dateLabel}"
            else -> track.artist
        }
        Text(
            text = sub.ifBlank { "Komichi · Live from 小路电台" },
            style = MaterialTheme.typography.bodyMedium, color = TextSecondary,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProgressRow(positionMs: Long, durationMs: Long, onSeekTo: (Long) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp)) {
        val progress = if (durationMs > 0) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f
        Slider(
            value = progress,
            onValueChange = { p -> onSeekTo((p * durationMs).toLong()) },
            colors = SliderDefaults.colors(
                thumbColor = KomichiRed, activeTrackColor = KomichiRed,
                inactiveTrackColor = TextSecondary.copy(alpha = 0.25f)
            )
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(positionMs), fontSize = 12.sp, color = TextSecondary)
            Text(if (durationMs > 0) formatTime(durationMs) else "—:—", fontSize = 12.sp, color = TextSecondary)
        }
    }
}

@Composable
private fun MainControls(
    state: PlayerUiState,
    onPlayPauseClick: () -> Unit,
    onPrevClick: () -> Unit,
    onNextClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onRepeatClick: () -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onShuffleClick) {
                Icon(Icons.Rounded.Shuffle, contentDescription = "随机",
                    tint = if (state.isShuffle) KomichiBlueBright else TextSecondary.copy(alpha = 0.55f))
            }
            IconButton(onClick = onPrevClick, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "上一首",
                    tint = TextPrimary, modifier = Modifier.size(34.dp))
            }
            FilledIconButton(
                onClick = onPlayPauseClick,
                modifier = Modifier.size(72.dp)
                    .shadow(14.dp, CircleShape, spotColor = KomichiRed, ambientColor = KomichiRed),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = KomichiRed, contentColor = TextPrimary
                )
            ) {
                if (state.isBuffering) {
                    CircularProgressIndicator(color = TextPrimary, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                } else {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "暂停" else "播放",
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
            IconButton(onClick = onNextClick, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "下一首",
                    tint = TextPrimary, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = onRepeatClick) {
                Icon(
                    imageVector = if (state.isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "循环",
                    tint = if (state.isRepeatOne) KomichiBlueBright else TextSecondary.copy(alpha = 0.55f)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.VolumeDown, contentDescription = null,
                tint = TextSecondary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Slider(
                value = state.volume, onValueChange = onVolumeChange, valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = KomichiBlue, activeTrackColor = KomichiBlue,
                    inactiveTrackColor = TextSecondary.copy(alpha = 0.25f)
                ),
                modifier = Modifier.weight(1f).semantics { contentDescription = "系统媒体音量" }
            )
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null,
                tint = TextSecondary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun BottomRow(
    state: PlayerUiState,
    onFavoriteToggle: () -> Unit,
    onOpenSheet: (ActiveSheet) -> Unit
) {
    val track = state.currentTrack
    if (track == null) {
        Spacer(Modifier.height(24.dp))
        return
    }
    val isFav = state.favorites.any { it.id == track.id }

    // 极简底部: 一个跟当前曲目联动的"收藏"按钮 + 一个 04:00 小工具.
    // 其他入口统一搬到 TopBar 的 "小路中心" 抽屉里, 避免重复铺入口.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // 收藏 (左侧, 大按钮风格)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (isFav) KomichiRed.copy(alpha = 0.22f) else AsphaltDeep,
            border = androidx.compose.foundation.BorderStroke(
                1.dp, if (isFav) KomichiRed else NavyDark
            ),
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onFavoriteToggle)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = null,
                    tint = if (isFav) KomichiRed else TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (isFav) "已收藏 · ${state.favorites.size}" else "收藏",
                    color = if (isFav) KomichiRed else TextPrimary,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }

        // 04:00 (右侧, 强调)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = KomichiYellow.copy(alpha = 0.20f),
            border = androidx.compose.foundation.BorderStroke(1.dp, KomichiYellow),
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .clickable { onOpenSheet(ActiveSheet.WORLD_CLOCK) }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.AccessTime,
                    contentDescription = null,
                    tint = KomichiYellow,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "04:00 计算器",
                    color = TextPrimary,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/** 播放器首页的四个高频动作：动态通知、直播间、直播提醒、上舰入口。 */
@Composable
private fun PlayerQuickActions(
    liveAlarmEnabled: Boolean,
    onOpenDynamics: () -> Unit,
    onOpenLive: () -> Unit,
    onLiveAlarmToggle: () -> Unit,
    onOpenGuard: () -> Unit
) {
    val actions = listOf(
        Triple(
            "关注/动态",
            Icons.Filled.Favorite,
            onOpenDynamics
        ),
        Triple("直播间", Icons.Rounded.PlayArrow, onOpenLive),
        Triple(
            if (liveAlarmEnabled) "直播提醒开" else "直播提醒",
            Icons.Rounded.AccessTime,
            onLiveAlarmToggle
        ),
        Triple("去上舰", Icons.Rounded.Shield, onOpenGuard)
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        actions.forEachIndexed { index, (label, icon, action) ->
            val active = index == 2 && liveAlarmEnabled
            val accent = when (index) {
                1, 3 -> KomichiRed
                else -> if (active) KomichiYellow else KomichiBlueBright
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = if (active) 0.24f else 0.12f),
                border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.72f)),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = action)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(
                        label,
                        color = TextPrimary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * 首页唯一的扩展功能入口。点按或向上滑动都会打开功能抽屉，避免快捷按钮
 * 与大字号互相挤压，同时保留单手操作的可发现性。
 */
@Composable
private fun FunctionDrawerHandle(onOpen: () -> Unit) {
    var dragDistance by remember { mutableStateOf(0f) }
    Surface(
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        color = AsphaltSurface.copy(alpha = 0.92f),
        border = androidx.compose.foundation.BorderStroke(1.dp, KomichiRed.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .pointerInput(onOpen) {
                detectVerticalDragGestures(
                    onDragStart = { dragDistance = 0f },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        dragDistance += amount
                    },
                    onDragEnd = {
                        if (dragDistance < -32f) onOpen()
                        dragDistance = 0f
                    },
                    onDragCancel = { dragDistance = 0f }
                )
            }
            .clickable(onClick = onOpen)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.width(38.dp).height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(KomichiRed.copy(alpha = 0.9f))
            )
            Spacer(Modifier.height(4.dp))
            Text("上滑打开功能抽屉", color = TextSecondary, fontSize = 11.sp)
        }
    }
}

/**
 * 主页面播放器下方的 7 个“小路中心”入口 pill chips.
 *
 * 点击跳到 CenterSheet 并默认切到对应 tab, 主体仅横向一行,
 * 7 个项 7 个 Pill 平均分布.
 */
@Composable
private fun CenterEntryRow(
    onOpenCenterTab: (CenterTab) -> Unit
) {
    val items = listOf(
        CenterTab.LIBRARY to "曲库",
        CenterTab.COVERS to "翻唱",
        CenterTab.CLIPS to "切片",
        CenterTab.PICKS to "推荐",
        CenterTab.GALLERY to "画廊",
        CenterTab.CHANGELOG to "更新",
        CenterTab.DYNAMICS to "动态"
    )
    val icons = mapOf(
        CenterTab.LIBRARY to Icons.Rounded.LibraryMusic,
        CenterTab.COVERS to Icons.AutoMirrored.Rounded.QueueMusic,
        CenterTab.CLIPS to Icons.Rounded.VideoLibrary,
        CenterTab.PICKS to Icons.Rounded.Star,
        CenterTab.GALLERY to Icons.Rounded.PhotoLibrary,
        CenterTab.CHANGELOG to Icons.Rounded.History,
        CenterTab.DYNAMICS to Icons.Rounded.Notifications
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { (tab, label) ->
            val icon = icons[tab]
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = KomichiRed.copy(alpha = 0.12f),
                border = androidx.compose.foundation.BorderStroke(1.dp, KomichiRed.copy(alpha = 0.55f)),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenCenterTab(tab) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (icon != null) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = KomichiRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.height(3.dp))
                    }
                    Text(
                        label,
                        color = TextPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickChip(
    text: String,
    onClick: () -> Unit,
    icon: (@Composable () -> Unit)? = null,
    accent: Color = KomichiRed
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = accent.copy(alpha = 0.20f),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                icon()
                Spacer(Modifier.width(4.dp))
            }
            Text(text, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ════════════════════════════════════════════════════════════════════════
//  「小路中心」抽屉 — 合并 5 个来源入口 (曲库 / 翻唱 / 推荐 / 画廊 / 更新)
// ════════════════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CenterSheet(
    state: PlayerUiState,
    onSearchChange: (String) -> Unit,
    onSortChange: (TrackSortOrder) -> Unit,
    onScopeChange: (PlaylistScope) -> Unit,
    onTrackSelect: (Int) -> Unit,
    onFavoriteToggle: (MusicTrack) -> Unit,
    onRefreshDynamics: () -> Unit,
    /** 7 个 tab 数据源统一刷新 — PullToRefresh 触发 */
    onRefreshAll: () -> Unit,
    onCenterTabConsumed: () -> Unit,
    liveAlarmEnabled: Boolean,
    onLiveAlarmToggle: () -> Unit,
    liveRoomId: Long,
    onCloseSheet: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf<CenterTab?>(null) }
    // 从主页的明确入口进入时直达内容；从“小路中心”进入时先展示分区目录。
    LaunchedEffect(state.centerInitialTab) {
        state.centerInitialTab?.let {
            selectedTab = it
            onCenterTabConsumed()
        }
    }
    LaunchedEffect(selectedTab) {
        if (selectedTab == CenterTab.DYNAMICS) {
            onRefreshDynamics()
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("小路中心", style = MaterialTheme.typography.titleLarge,
                    color = KomichiRed, fontWeight = FontWeight.Bold)
                Text(
                    if (selectedTab == null) "按分区选择功能，常用入口一眼就能找到"
                    else "${selectedTab?.label} · 向下浏览，或返回全部功能",
                    style = MaterialTheme.typography.bodySmall, color = TextSecondary
                )
            }
        }

        if (selectedTab == null) {
            FunctionDirectory(
                state = state,
                liveRoomId = liveRoomId,
                liveAlarmEnabled = liveAlarmEnabled,
                onSelect = { selectedTab = it },
                onOpenBiliSpace = { BilibiliNavigation.openUserSpace(context) },
                onOpenLive = { BilibiliNavigation.openLiveRoom(context, liveRoomId) },
                onLiveAlarmToggle = onLiveAlarmToggle,
                onOpenGuard = { BilibiliNavigation.openLiveRoom(context, liveRoomId) }
            )
        } else {
            TextButton(
                onClick = { selectedTab = null },
                modifier = Modifier.padding(horizontal = 10.dp)
            ) {
                Text("‹ 全部功能", color = KomichiRed, fontWeight = FontWeight.Bold)
            }

            val isRefreshing = state.refreshing.isNotEmpty()
            val pullState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefreshAll,
                state = pullState,
                modifier = Modifier.fillMaxWidth().heightIn(min = 420.dp, max = 620.dp),
                indicator = {
                    androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator(
                        state = pullState,
                        isRefreshing = isRefreshing,
                        modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter)
                    )
                }
            ) {
                when (selectedTab) {
                    CenterTab.LIBRARY -> PlaylistSheet(
                        state = state,
                        onSearchChange = onSearchChange,
                        onSortChange = onSortChange,
                        onScopeChange = onScopeChange,
                        onTrackSelect = onTrackSelect,
                        onFavoriteToggle = onFavoriteToggle,
                        isFavoriteLookup = { track -> state.favorites.any { it.id == track.id } }
                    )
                    CenterTab.COVERS -> SongsSheet(
                        songs = state.coverSongs, profile = state.profile,
                        onCloseSheet = onCloseSheet
                    )
                    CenterTab.CLIPS -> ClipsSheet(
                        clips = state.clips, profile = state.profile,
                        onCloseSheet = onCloseSheet
                    )
                    CenterTab.PICKS -> RecommendationsSheet(state.recommendations, onCloseSheet)
                    CenterTab.GALLERY -> GallerySheet(posts = state.galleryPosts, onCloseSheet = onCloseSheet)
                    CenterTab.CHANGELOG -> UpdatesSheet(
                        updates = state.updates, profile = state.profile, onCloseSheet = onCloseSheet
                    )
                    CenterTab.DYNAMICS -> DynamicsSheet(
                        items = state.latestDynamics,
                        syncEnabled = state.dynamicSyncEnabled,
                        lastSyncAt = state.lastDynamicSyncAt,
                        onRefresh = onRefreshDynamics,
                        onCloseSheet = onCloseSheet
                    )
                    CenterTab.RECORDINGS -> RecordingsSheet(
                        recordings = state.recordings,
                        onCloseSheet = onCloseSheet
                    )
                    null -> Unit
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

private data class DrawerDestination(
    val tab: CenterTab,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val accent: Color
)

private data class DrawerAction(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val accent: Color,
    val onClick: () -> Unit,
    val fullWidth: Boolean = false
)

@Composable
private fun FunctionDirectory(
    state: PlayerUiState,
    liveRoomId: Long,
    liveAlarmEnabled: Boolean,
    onSelect: (CenterTab) -> Unit,
    onOpenBiliSpace: () -> Unit,
    onOpenLive: () -> Unit,
    onLiveAlarmToggle: () -> Unit,
    onOpenGuard: () -> Unit
) {
    val media = listOf(
        DrawerDestination(CenterTab.LIBRARY, "音乐曲库", "${state.library.size} 首歌曲 · 收藏与搜索", Icons.Rounded.LibraryMusic, KomichiRed),
        DrawerDestination(CenterTab.COVERS, "翻唱收录", "${state.coverSongs.size} 首翻唱 · 按来源更新", Icons.AutoMirrored.Rounded.QueueMusic, KomichiBlueBright),
        DrawerDestination(CenterTab.CLIPS, "精彩切片", "${state.clips.size} 段在线切片", Icons.Rounded.VideoLibrary, KomichiYellow),
        DrawerDestination(CenterTab.RECORDINGS, "本地录播", "${state.recordings.size} 场完整录播 · 离线观看", Icons.Rounded.PlayArrow, KomichiRedBright)
    )
    val discover = listOf(
        DrawerDestination(CenterTab.DYNAMICS, "最新动态", "B 站动态、回复与通知", Icons.Rounded.Notifications, KomichiRed),
        DrawerDestination(CenterTab.GALLERY, "二创画廊", "${state.galleryPosts.size} 组图片内容", Icons.Rounded.PhotoLibrary, KomichiBlueBright),
        DrawerDestination(CenterTab.PICKS, "小路推荐", "${state.recommendations.size} 张专辑与歌单", Icons.Rounded.Star, KomichiYellow),
        DrawerDestination(CenterTab.CHANGELOG, "内容更新", "查看来源与最近同步内容", Icons.Rounded.History, KomichiBlueBright)
    )
    val liveActions = listOf(
        DrawerAction("B 站主页与关注", "打开小路主页，查看动态或一键关注", Icons.Filled.Favorite, KomichiRed, onOpenBiliSpace),
        DrawerAction("进入直播间", "直接打开房间 #$liveRoomId", Icons.Rounded.PlayArrow, KomichiRedBright, onOpenLive),
        DrawerAction(
            if (liveAlarmEnabled) "直播提醒已开启" else "开启直播提醒",
            if (liveAlarmEnabled) "开播时会发送系统通知" else "不错过小路的下一次开播",
            Icons.Rounded.AccessTime,
            if (liveAlarmEnabled) KomichiYellow else KomichiBlueBright,
            onLiveAlarmToggle
        ),
        DrawerAction("小路直播预约", "每周一早 8:00 · 打开 B 站主页", Icons.Rounded.AccessTime, KomichiBlue, onOpenBiliSpace),
        DrawerAction(
            "一键上舰 · 加入小路的 B 站舰队",
            "进入直播间，在弹幕下方找到上舰按钮",
            Icons.Rounded.Shield,
            KomichiRedBright,
            onOpenGuard,
            fullWidth = true
        )
    )

    Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 650.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        DrawerActionSection("直播与互动", "关注、直播和提醒", liveActions)
        Spacer(Modifier.height(18.dp))
        DrawerDestinationSection("收听与观看", "音乐、切片与完整录播", media, onSelect)
        Spacer(Modifier.height(18.dp))
        DrawerDestinationSection("发现小路", "动态、二创与内容更新", discover, onSelect)
    }
}

@Composable
private fun DrawerDestinationSection(
    title: String,
    subtitle: String,
    items: List<DrawerDestination>,
    onSelect: (CenterTab) -> Unit
) {
    DrawerSectionHeader(title, subtitle)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    DrawerModuleCard(
                        modifier = Modifier.weight(1f),
                        title = item.title,
                        description = item.description,
                        icon = item.icon,
                        accent = item.accent,
                        onClick = { onSelect(item.tab) }
                    )
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DrawerActionSection(title: String, subtitle: String, items: List<DrawerAction>) {
    DrawerSectionHeader(title, subtitle)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.filterNot { it.fullWidth }.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    DrawerModuleCard(
                        modifier = Modifier.weight(1f),
                        title = item.title,
                        description = item.description,
                        icon = item.icon,
                        accent = item.accent,
                        onClick = item.onClick
                    )
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        items.filter { it.fullWidth }.forEach { item ->
            DrawerModuleCard(
                modifier = Modifier.fillMaxWidth(),
                title = item.title,
                description = item.description,
                icon = item.icon,
                accent = item.accent,
                showChevron = true,
                onClick = item.onClick
            )
        }
    }
}

@Composable
private fun DrawerSectionHeader(title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 7.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Text(subtitle, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DrawerModuleCard(
    modifier: Modifier = Modifier,
    title: String,
    description: String,
    icon: ImageVector,
    accent: Color,
    showChevron: Boolean = false,
    onClick: () -> Unit
) {
    val cardShape = RoundedCornerShape(14.dp)
    Surface(
        shape = cardShape,
        color = accent.copy(alpha = 0.11f),
        border = androidx.compose.foundation.BorderStroke(1.25.dp, accent.copy(alpha = 0.72f)),
        modifier = modifier
            .height(78.dp)
            .clip(cardShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(accent.copy(alpha = 0.19f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    description,
                    color = accent.copy(alpha = 0.72f),
                    fontSize = 9.5.sp,
                    lineHeight = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showChevron) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// Helper for the TabRow indicator offset (private extension) - 已废弃, 用默认 TabRow

// ════════════════════════════════════════════════════════════════════════
//  「B 站切片」面板 — 一键直达小路的所有 B 站入口 + 36 个切片列表
// ════════════════════════════════════════════════════════════════════════

@Composable
private fun ClipsSheet(
    clips: List<CoverSong>,
    profile: KomichiProfile?,
    onCloseSheet: () -> Unit
) {
    val context = LocalContext.current

    /** 一键打开 URL 的封装 */
    fun openUrl(url: String) { BilibiliNavigation.openUrl(context, url) }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Text("小路在 B 站的切片", style = MaterialTheme.typography.titleMedium,
            color = KomichiRed, fontWeight = FontWeight.Bold)
        Text("komichi-vup.com 收录的 ${clips.size} 段精彩切片 · 点击直接跳 B 站",
            style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.height(10.dp))

        // ——— Layer 1: 一键跳转入口 (B 站空间 / 直播 / 话题 / 搜索) ———
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClipEntryCard(
                modifier = Modifier.weight(1f),
                accent = KomichiRed,
                title = "B 站空间",
                subtitle = "UID 1512246445",
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                onClick = { openUrl("https://space.bilibili.com/1512246445") }
            )
            ClipEntryCard(
                modifier = Modifier.weight(1f),
                accent = KomichiRedBright,
                title = "B 站直播",
                subtitle = "房间 1700301235",
                icon = Icons.Rounded.PlayArrow,
                onClick = { openUrl("https://live.bilibili.com/1700301235") }
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClipEntryCard(
                modifier = Modifier.weight(1f),
                accent = KomichiYellow,
                title = "#新传单 话题",
                subtitle = "四时小路的新传单",
                icon = Icons.Rounded.Star,
                onClick = { openUrl("https://www.bilibili.com/v/topic/detail?topic_id=1345550") }
            )
            ClipEntryCard(
                modifier = Modifier.weight(1f),
                accent = KomichiBlue,
                title = "小路直播预约",
                subtitle = "每周一早 8:00",
                icon = Icons.Rounded.AccessTime,
                onClick = { openUrl("https://space.bilibili.com/1512246445") }
            )
        }

        // ——— 一键上舰 (醒目) ———
        Spacer(Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = KomichiRed.copy(alpha = 0.15f),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, KomichiRed),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { openUrl("https://live.bilibili.com/1700301235") }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(KomichiRed.copy(alpha = 0.30f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null,
                        tint = KomichiRed, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("一键上舰 · 加入小路的 B 站舰队",
                        color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("点击进入直播间, 在弹幕下方找到「上舰」按钮",
                        color = KomichiRed.copy(alpha = 0.85f), fontSize = 10.sp)
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null,
                    tint = KomichiRed, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.height(12.dp))

        // ——— Layer 2: 全部切片列表 ———
        Text("全部切片 (${clips.size})", color = KomichiYellow,
            fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))

        if (clips.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp), contentAlignment = Alignment.Center) {
                Text("切片加载中…", color = TextSecondary, fontSize = 12.sp)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                itemsIndexed(items = clips, key = { _, s -> "clip-" + s.bilibiliBv + s.bilibiliTimestampSec }) { _, clip ->
                    ClipRow(clip = clip, onClick = { openUrl(clip.bilibiliUrl) })
                }
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

/**
 * B 站入口卡片 (4 个等宽按钮).
 */
@Composable
private fun ClipEntryCard(
    modifier: Modifier = Modifier,
    accent: Color,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.16f),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = TextPrimary,
                    fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(subtitle, color = accent.copy(alpha = 0.8f),
                    fontSize = 10.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * 单个切片行 — 歌名 + 原唱 + 起播时间 + 一键跳转.
 */
@Composable
private fun ClipRow(clip: CoverSong, onClick: () -> Unit) {
    val langColor = when (clip.language.lowercase()) {
        "chinese", "中文", "zh" -> KomichiRed
        "japanese", "日语", "ja" -> KomichiBlue
        "english", "英语", "en" -> KomichiYellow
        "korean", "韩语", "ko" -> KomichiBlueBright
        else -> TextSecondary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1A1B2E))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(color = langColor.copy(alpha = 0.20f), shape = RoundedCornerShape(4.dp)) {
            Text(clip.language.take(2), color = langColor, fontSize = 9.sp,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(clip.title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text("${clip.artist} · ${formatSecondsToClock(clip.bilibiliTimestampSec)} 起播",
                color = TextSecondary, fontSize = 11.sp, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        // 跳转 B 站
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = KomichiRed.copy(alpha = 0.18f),
            border = androidx.compose.foundation.BorderStroke(1.dp, KomichiRed),
            modifier = Modifier.clip(RoundedCornerShape(6.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null,
                    tint = KomichiRed, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(2.dp))
                Text("切片", color = KomichiRed, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════════════
//  抽屉面板们
// ════════════════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistSheet(
    state: PlayerUiState,
    onSearchChange: (String) -> Unit,
    onSortChange: (TrackSortOrder) -> Unit,
    onScopeChange: (PlaylistScope) -> Unit,
    onTrackSelect: (Int) -> Unit,
    onFavoriteToggle: (MusicTrack) -> Unit,
    isFavoriteLookup: (MusicTrack) -> Boolean
) {
    val tracks = state.visibleTracks
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Text("小路电台 · 完整曲库", style = MaterialTheme.typography.titleLarge, color = KomichiRed, fontWeight = FontWeight.Bold)
        Text("共 ${state.library.size} 首歌 · 当前显示 ${tracks.size} 首", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = state.scope == PlaylistScope.LIBRARY,
                onClick = { onScopeChange(PlaylistScope.LIBRARY) },
                label = { Text("全部曲库 (${state.library.size})") },
                leadingIcon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = null) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = AsphaltDeep, labelColor = TextSecondary,
                    selectedContainerColor = KomichiRed.copy(alpha = 0.25f), selectedLabelColor = TextPrimary
                )
            )
            FilterChip(
                selected = state.scope == PlaylistScope.FAVORITES,
                onClick = { onScopeChange(PlaylistScope.FAVORITES) },
                label = { Text("我的收藏 (${state.favorites.size})") },
                leadingIcon = { Icon(Icons.Filled.Favorite, contentDescription = null) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = AsphaltDeep, labelColor = TextSecondary,
                    selectedContainerColor = KomichiBlue.copy(alpha = 0.25f), selectedLabelColor = TextPrimary
                )
            )
        }
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = state.searchQuery, onValueChange = onSearchChange,
            placeholder = { Text("搜歌名 / 原唱", color = TextSecondary) },
            singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = KomichiRed) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedBorderColor = KomichiRed, unfocusedBorderColor = NavyDark,
                cursorColor = KomichiRed, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
            )
        )

        var menuOpen by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("排序方式", color = TextSecondary, fontSize = 12.sp)
            Box {
                Surface(shape = RoundedCornerShape(8.dp), color = NavyDark,
                    modifier = Modifier.clickable { menuOpen = true }) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(state.sortOrder.label, color = TextPrimary, fontSize = 12.sp)
                    }
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    TrackSortOrder.values().forEach { order ->
                        DropdownMenuItem(
                            text = { Text(order.label) },
                            onClick = { onSortChange(order); menuOpen = false },
                            leadingIcon = {
                                AnimatedVisibility(visible = state.sortOrder == order, enter = fadeIn(), exit = fadeOut()) {
                                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = KomichiRed)
                                }
                            }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        if (tracks.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp), contentAlignment = Alignment.Center) {
                if (state.isLoading) CircularProgressIndicator(color = KomichiRed)
                else Text(if (state.scope == PlaylistScope.FAVORITES) "还没有收藏歌曲 — 听歌时点亮 ♡" else "没有匹配的歌曲", color = TextSecondary)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                itemsIndexed(items = tracks, key = { _, t -> t.id }) { index, track ->
                    val isCurrent = state.currentTrack?.id == track.id
                    val isFav = state.favorites.any { it.id == track.id }
                    PlaylistRow(
                        index = index, track = track,
                        isCurrent = isCurrent, isPlayingCurrent = isCurrent && state.isPlaying,
                        isFavorite = isFav,
                        onSelect = { onTrackSelect(index) },
                        onToggleFavorite = { onFavoriteToggle(track) }
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun PlaylistRow(
    index: Int, track: MusicTrack, isCurrent: Boolean,
    isPlayingCurrent: Boolean, isFavorite: Boolean,
    onSelect: () -> Unit, onToggleFavorite: () -> Unit
) {
    val container = when {
        isCurrent && isPlayingCurrent -> KomichiRed.copy(alpha = 0.22f)
        isCurrent -> KomichiRed.copy(alpha = 0.10f)
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(container)
            .clickable(onClick = onSelect)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("${index + 1}", color = if (isCurrent) KomichiRed else TextSecondary,
            fontSize = 14.sp, modifier = Modifier.width(36.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(track.title, color = if (isCurrent) KomichiRed else TextPrimary,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (track.dateLabel.isNotBlank()) "${track.artist} · ${track.dateLabel}" else track.artist,
                color = TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (isPlayingCurrent) {
            Icon(Icons.Rounded.Equalizer, contentDescription = "正在播放", tint = KomichiRed, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(36.dp)) {
            Icon(imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = "收藏",
                tint = if (isFavorite) KomichiRed else TextSecondary.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun RecommendationsSheet(recommendations: List<AlbumRecommendation>, onClose: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Text("小路推荐", style = MaterialTheme.typography.titleLarge, color = KomichiRed, fontWeight = FontWeight.Bold)
        Text("今晚想去哪里 — 听听小路在循环的专辑", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.height(16.dp))
        if (recommendations.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp), contentAlignment = Alignment.Center) {
                Text("还没有推荐专辑", color = TextSecondary)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
                itemsIndexed(items = recommendations, key = { _, r -> r.id }) { _, album ->
                    RecommendationRow(album)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun RecommendationRow(album: AlbumRecommendation) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, NavyDark, RoundedCornerShape(12.dp))
            .background(Color(0xFF2A2B45).copy(alpha = 0.6f))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = album.coverUrl,
                contentDescription = album.title, contentScale = ContentScale.Crop,
                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)).background(NavyDark)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = KomichiRed.copy(alpha = 0.18f), shape = RoundedCornerShape(4.dp)) {
                        Text("ALBUM", color = KomichiRed, fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(album.kind.uppercase(), color = TextSecondary, fontSize = 11.sp)
                }
                Spacer(Modifier.height(6.dp))
                Text(album.title, color = TextPrimary, fontWeight = FontWeight.Bold,
                    fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(album.artist, color = TextSecondary, fontSize = 13.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExternalLinkButton("QQ 音乐", album.qqMusicUrl, KomichiRed, context)
            ExternalLinkButton("Apple", album.appleMusicUrl, KomichiBlueBright, context)
            ExternalLinkButton("Spotify", album.spotifyUrl, KomichiYellow, context)
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExternalLinkButton("网易云", album.neteaseUrl, KomichiRedBright, context)
            ExternalLinkButton("酷狗", album.kugouUrl, KomichiBlue, context)
        }
    }
}

@Composable
private fun ExternalLinkButton(label: String, url: String, accent: Color, context: android.content.Context) {
    val enabled = url.isNotBlank()
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (enabled) accent.copy(alpha = 0.18f) else Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(
            1.dp, if (enabled) accent.copy(alpha = 0.7f) else NavyDark
        ),
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = enabled) {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
        }
    ) {
        Text(label, color = if (enabled) TextPrimary else TextSecondary.copy(alpha = 0.4f),
            fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

// ════════════════════════════════════════════════════════════════════════
//  档案抽屉
// ════════════════════════════════════════════════════════════════════════

@Composable
private fun ProfileSheet(profile: KomichiProfile?, onCloseSheet: () -> Unit) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
        if (profile == null) {
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = KomichiRed)
            }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = profile.avatarImageUrl.ifBlank { profile.characterImageUrl },
                contentDescription = "avatar",
                modifier = Modifier.size(64.dp).clip(CircleShape).background(NavyDark)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("四时小路 KOMICHI", color = KomichiRed,
                    fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text(profile.archetypeLabel(), color = TextSecondary, fontSize = 11.sp)
                Text("粉丝名 · ${profile.fanName}", color = TextPrimary, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))

        // 基本信息双列
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoCell(modifier = Modifier.weight(1f), label = "生日", value = profile.birthday)
            InfoCell(modifier = Modifier.weight(1f), label = "星座", value = profile.zodiac)
            InfoCell(modifier = Modifier.weight(1f), label = "身高", value = profile.height)
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoCell(modifier = Modifier.weight(1f), label = "年龄", value = profile.age)
            InfoCell(modifier = Modifier.weight(1f), label = "小路日", value = profile.xiaoLuDay)
            InfoCell(modifier = Modifier.weight(1f), label = "Live2D", value = profile.live2dModeler)
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoCell(modifier = Modifier.weight(1f), label = "出道", value = profile.debut)
            InfoCell(modifier = Modifier.weight(1f), label = "首活动", value = profile.firstActivity)
            InfoCell(modifier = Modifier.weight(1f), label = "开播", value = profile.weeklyLive)
        }

        Spacer(Modifier.height(12.dp))
        Surface(color = KomichiRed.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, KomichiRed.copy(alpha = 0.4f))) {
            Text(profile.catchphraseCn, color = TextPrimary, fontSize = 12.sp,
                modifier = Modifier.padding(10.dp))
        }

        Spacer(Modifier.height(12.dp))
        Text("设定", color = KomichiRed, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        ProfileRow("发饰", profile.noteHairDeco)
        ProfileRow("泪痣", profile.noteBeautyMark)
        ProfileRow("围巾", profile.noteScarf)
        ProfileRow("颈饰", profile.noteNecklace)
        ProfileRow("武器", profile.noteWeapon)

        Spacer(Modifier.height(12.dp))
        Text("喜欢的音乐人", color = KomichiRed, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        FlowChips(profile.favoriteArtists + profile.recentlyLikes)

        Spacer(Modifier.height(12.dp))
        Text("成就", color = KomichiRed, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        profile.achievements.forEach { ach ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Surface(color = KomichiYellow.copy(alpha = 0.20f), shape = RoundedCornerShape(4.dp)) {
                    Text(ach.date, color = KomichiYellow, fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(ach.note, color = TextPrimary, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(12.dp))

        // ——— 上舰 + 直播入口 (醒目) ———
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = KomichiRed.copy(alpha = 0.15f),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, KomichiRed),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                    BilibiliNavigation.openLiveRoom(context)
                }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(KomichiRed.copy(alpha = 0.30f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null,
                        tint = KomichiRed, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("一键上舰", color = TextPrimary,
                        fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("加入小路的 B 站舰队 (直播间 #1700301235)",
                        color = KomichiRed.copy(alpha = 0.85f), fontSize = 11.sp)
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null,
                    tint = KomichiRed, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(12.dp))

        Text("小路泥去哪儿", color = KomichiRed, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SocialLinkChip(modifier = Modifier.weight(1f), "B 站主页", profile.bilibiliSpaceUrl, KomichiBlue, context)
            SocialLinkChip(modifier = Modifier.weight(1f), "B 站直播", profile.bilibiliLiveUrl, KomichiRed, context)
            SocialLinkChip(modifier = Modifier.weight(1f), "#新传单", profile.bilibiliTopicUrl, KomichiYellow, context)
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SocialLinkChip(modifier = Modifier.weight(1f), "萌娘百科", profile.moegirlUrl, KomichiBlueBright, context)
            SocialLinkChip(modifier = Modifier.weight(1f), "komichi.cn", profile.komichiCnUrl, KomichiRedBright, context)
            SocialLinkChip(modifier = Modifier.weight(1f), "komichi-vup", profile.komichiVupUrl, KomichiBlue, context)
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun InfoCell(modifier: Modifier = Modifier, label: String, value: String) {
    Column(modifier = modifier
        .clip(RoundedCornerShape(8.dp))
        .background(Color(0xFF1A1B2E))
        .padding(horizontal = 10.dp, vertical = 8.dp)) {
        Text(label, color = TextSecondary, fontSize = 10.sp)
        Text(value, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text("$label: ", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.width(48.dp))
        Text(value, color = TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FlowChips(items: List<String>) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { tag ->
            Surface(color = KomichiBlue.copy(alpha = 0.18f), shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, KomichiBlue.copy(alpha = 0.6f))) {
                Text(tag, color = TextPrimary, fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
        }
    }
}

@Composable
private fun SocialLinkChip(modifier: Modifier = Modifier, label: String, url: String, accent: Color, context: android.content.Context) {
    val enabled = url.isNotBlank()
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (enabled) accent.copy(alpha = 0.18f) else Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (enabled) accent.copy(alpha = 0.7f) else NavyDark),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled) {
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }
            }
    ) {
        Text(label, color = if (enabled) TextPrimary else TextSecondary.copy(alpha = 0.4f),
            fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(vertical = 6.dp), textAlign = TextAlign.Center)
    }
}

// 组合角色类型与子类型, 在档案页副标题中显示
private fun KomichiProfile.archetypeLabel(): String =
    "${roleCn} · ${subRoleCn}"

// ════════════════════════════════════════════════════════════════════════
//  画廊抽屉 (masonry)
// ════════════════════════════════════════════════════════════════════════

@Composable
private fun GallerySheet(posts: List<GalleryPost>, onCloseSheet: () -> Unit) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text("小路二创画廊", style = MaterialTheme.typography.titleLarge,
            color = KomichiRed, fontWeight = FontWeight.Bold)
        Text("komichi-vup.com 二创合集 · ${posts.size} 个动态", style = MaterialTheme.typography.bodySmall,
            color = TextSecondary)
        Spacer(Modifier.height(12.dp))

        if (posts.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = KomichiRed)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().heightIn(max = 600.dp),
                contentPadding = PaddingValues(2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items = posts, key = { it.postId }) { post ->
                    GalleryPostCell(post = post, context = context)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun GalleryPostCell(post: GalleryPost, context: android.content.Context) {
    val first = post.images.first()
    val biliUrl = "https://www.bilibili.com/opus/detail?dynamic_id=${post.postId}"
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF1A1B2E),
        border = androidx.compose.foundation.BorderStroke(1.dp, NavyDark),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(biliUrl))
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }
            }
    ) {
        Column {
            AsyncImage(
                model = first.url,
                contentDescription = "粉丝二创",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (post.images.size > 1) 140.dp else 200.dp)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    .background(NavyDark)
            )
            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(color = KomichiRed.copy(alpha = 0.18f), shape = RoundedCornerShape(4.dp)) {
                    Text("${post.year}.${post.month.toString().padStart(2,'0')}",
                        color = KomichiRed, fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
                Spacer(Modifier.width(4.dp))
                if (post.images.size > 1) {
                    Text("${post.images.size} 张", color = TextSecondary, fontSize = 10.sp)
                }
                Spacer(Modifier.weight(1f))
                Text("查看原 B 站动态 ↗", color = KomichiBlueBright, fontSize = 10.sp)
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════════════
//  翻唱列表抽屉
// ════════════════════════════════════════════════════════════════════════

@Composable
private fun SongsSheet(songs: List<CoverSong>, profile: KomichiProfile?, onCloseSheet: () -> Unit) {
    val context = LocalContext.current
    var selectedSong by remember { mutableStateOf<CoverSong?>(null) }
    var query by remember { mutableStateOf("") }
    var langFilter by remember { mutableStateOf("全部") }

    val langOptions = remember(songs) {
        val s = songs.map { it.language }.toMutableSet().toMutableList()
        s.add(0, "全部")
        s.toList()
    }

    val filtered = remember(songs, query, langFilter) {
        songs.filter { song ->
            val q = query.trim()
            val matchQuery = q.isBlank() ||
                    song.title.contains(q, ignoreCase = true) ||
                    song.artist.contains(q, ignoreCase = true)
            val matchLang = langFilter == "全部" || song.language.equals(langFilter, ignoreCase = true)
            matchQuery && matchLang
        }
    }

    // 整体布局 (从下到上):
    //   0. 系统底部 inset
    //   1. [可选] sticky bottom 视频播放器 (16:9, 收起时可一键展开)
    //   2. 歌曲列表 (占据剩余空间)
    //   3. 顶部 header + 搜索 + 语言过滤 (固定)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        // ——— 顶部 header ———
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("小路会唱的曲", style = MaterialTheme.typography.titleLarge,
                    color = KomichiRed, fontWeight = FontWeight.Bold)
                Text("komichi-vup.com 收集的小路翻唱 ${songs.size} 首 · 点歌内嵌播放",
                    style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        if (profile != null && profile.bilibiliTopicUrl.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("#四时小路的新传单", color = KomichiYellow, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))

        // ——— 搜索 + 语言过滤 ———
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("搜歌名 / 原唱", color = TextSecondary) },
            singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = KomichiRed) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedBorderColor = KomichiRed, unfocusedBorderColor = NavyDark,
                cursorColor = KomichiRed, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
            )
        )
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            langOptions.forEach { lang ->
                val active = lang == langFilter
                FilterChip(
                    selected = active,
                    onClick = { langFilter = lang },
                    label = { Text(lang, fontSize = 10.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = AsphaltDeep,
                        labelColor = TextSecondary,
                        selectedContainerColor = KomichiRed.copy(alpha = 0.25f),
                        selectedLabelColor = TextPrimary
                    )
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        // ——— 歌曲列表 (占据剩余高度, 滚动区) ———
        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (songs.isEmpty()) "加载中..." else "没有匹配的翻唱曲",
                    color = TextSecondary, fontSize = 12.sp
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                itemsIndexed(items = filtered, key = { _, s -> s.bilibiliBv + s.bilibiliTimestampSec }) { _, song ->
                    val isSelected = selectedSong?.bilibiliBv == song.bilibiliBv &&
                            selectedSong?.bilibiliTimestampSec == song.bilibiliTimestampSec
                    CoverSongRow(
                        song = song,
                        context = context,
                        isSelected = isSelected,
                        onClick = { selectedSong = song }
                    )
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }

        // ——— sticky bottom mini-player ———
        selectedSong?.let { song ->
            Spacer(Modifier.height(8.dp))
            InlineVideoPlayer(
                song = song,
                onClose = { selectedSong = null },
                context = context
            )
        }

        Spacer(Modifier.height(WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()))
    }
}

/**
 * 内嵌 Bilibili H5 播放器的 Compose 容器.
 *
 * 设计思路 (层级):
 *   1. 顶部: 一行紧凑元数据 (语言胶囊 + 歌名 + 原唱 + 起播)
 *   2. 中部: 16:9 WebView (官方 B 站嵌入端点)
 *   3. 底部: 操作按钮 (去 B 站 / 收起)
 *
 * - 加载 `https://player.bilibili.com/player.html?bvid=...&autoplay=1&danmaku=0&t=N`
 *   (与 komichi-vup.com /en/sings 完全相同的嵌入端点)
 * - WebView 自带 UI 处理播放 / 进度条 / 全屏切换
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun InlineVideoPlayer(song: CoverSong, onClose: () -> Unit, context: android.content.Context) {
    val iframeUrl = "https://player.bilibili.com/player.html" +
            "?bvid=${song.bilibiliBv}" +
            "&autoplay=1" +
            "&danmaku=0" +
            "&t=${song.bilibiliTimestampSec}"

    val langColor = when (song.language.lowercase()) {
        "chinese", "中文", "zh" -> KomichiRed
        "japanese", "日语", "ja" -> KomichiBlue
        "english", "英语", "en" -> KomichiYellow
        "korean", "韩语", "ko" -> KomichiBlueBright
        else -> TextSecondary
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF10101E),
        border = androidx.compose.foundation.BorderStroke(1.dp, KomichiRed.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // ——— Layer 1: 顶部紧凑元数据 ———
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = langColor.copy(alpha = 0.20f), shape = RoundedCornerShape(4.dp)) {
                    Text(song.language.take(2), color = langColor, fontSize = 9.sp,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(song.title, color = TextPrimary, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${song.artist} · ${song.publishedAt} · 起播 ${formatSecondsToClock(song.bilibiliTimestampSec)}",
                        color = TextSecondary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onClose, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭播放器",
                        tint = TextSecondary, modifier = Modifier.size(16.dp))
                }
            }

            // ——— Layer 2: WebView (官方 B 站 H5 播放器, 16:9) ———
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                mediaPlaybackRequiresUserGesture = false
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                cacheMode = WebSettings.LOAD_NO_CACHE
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                userAgentString = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                            }
                            webChromeClient = WebChromeClient()
                            webViewClient = WebViewClient()
                            loadUrl(iframeUrl)
                        }
                    },
                    update = { webView ->
                        webView.loadUrl(iframeUrl)
                    }
                )
            }

            // ——— Layer 3: 操作按钮 ———
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("内嵌 B 站 H5 播放器", color = TextSecondary, fontSize = 9.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = KomichiBlue.copy(alpha = 0.18f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, KomichiBlueBright),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(song.bilibiliUrl))
                                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(intent)
                                }
                            }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null,
                                tint = KomichiBlueBright, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("去 B 站", color = TextPrimary, fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Transparent,
                        border = androidx.compose.foundation.BorderStroke(1.dp, NavyDark),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onClose)
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Close, contentDescription = null,
                                tint = TextSecondary, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("收起", color = TextSecondary, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun formatSecondsToClock(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return String.format("%d:%02d", m, s)
}

@Composable
private fun CoverSongRow(
    song: CoverSong,
    context: android.content.Context,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    val langColor = when (song.language.lowercase()) {
        "chinese", "中文", "zh" -> KomichiRed
        "japanese", "日语", "ja" -> KomichiBlue
        "english", "英语", "en" -> KomichiYellow
        "korean", "韩语", "ko" -> KomichiBlueBright
        else -> TextSecondary
    }
    val container = if (isSelected) KomichiRed.copy(alpha = 0.18f) else Color(0xFF1A1B2E)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(container)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(color = langColor.copy(alpha = 0.20f), shape = RoundedCornerShape(4.dp)) {
            Text(song.language.take(2), color = langColor, fontSize = 9.sp,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(song.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${song.artist} · ${song.publishedAt}", color = TextSecondary, fontSize = 11.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.PlayArrow, contentDescription = "去 B 站看",
            tint = KomichiRedBright, modifier = Modifier.size(20.dp))
    }
}

// ════════════════════════════════════════════════════════════════════════
//  04:00 世界时钟抽屉
// ════════════════════════════════════════════════════════════════════════

@Composable
private fun WorldClockSheet(onCloseSheet: () -> Unit) {
    var beijingTime by remember { mutableStateOf(WorldClock.nowBeijing()) }
    val states = remember(beijingTime) { WorldClock.compute(beijingTime) }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Text("凌晨四点计算器", style = MaterialTheme.typography.titleLarge,
            color = KomichiRed, fontWeight = FontWeight.Bold)
        Text("输入北京时间, 找到此刻小路在的城市", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = beijingTime,
            onValueChange = { v ->
                if (v.length <= 5 && v.all { it.isDigit() || it == ':' }) beijingTime = v
            },
            label = { Text("北京时间 HH:mm") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedBorderColor = KomichiRed, unfocusedBorderColor = NavyDark,
                cursorColor = KomichiRed, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
            )
        )

        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickChip("现在", onClick = { beijingTime = WorldClock.nowBeijing() }, accent = KomichiBlue)
            QuickChip("00:00", onClick = { beijingTime = "00:00" }, accent = KomichiRed)
            QuickChip("04:00", onClick = { beijingTime = "04:00" }, accent = KomichiYellow)
            QuickChip("12:00", onClick = { beijingTime = "12:00" }, accent = KomichiBlueBright)
        }

        Spacer(Modifier.height(12.dp))
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
            itemsIndexed(states) { _, st ->
                val bg = if (st.isCurrentlyFourAm) KomichiRed.copy(alpha = 0.22f) else Color.Transparent
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(bg)
                        .padding(vertical = 8.dp, horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(st.city.nameCn, color = TextPrimary, fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(st.localTime, color = if (st.isCurrentlyFourAm) KomichiRed else TextSecondary,
                        fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    if (st.isCurrentlyFourAm) {
                        Spacer(Modifier.width(8.dp))
                        Surface(color = KomichiRed, shape = RoundedCornerShape(4.dp)) {
                            Text("04:00 在此", color = TextPrimary, fontSize = 9.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

// ════════════════════════════════════════════════════════════════════════
//  更新日志抽屉
// ════════════════════════════════════════════════════════════════════════

@Composable
private fun UpdatesSheet(updates: List<live.komichi.player.data.UpdateEntry>, profile: KomichiProfile?, onCloseSheet: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Text("更新日志", style = MaterialTheme.typography.titleLarge, color = KomichiRed, fontWeight = FontWeight.Bold)
        Text("来自 komichi-vup / komichi.live / 萌娘百科的内容更新",
            style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.height(12.dp))
        if (updates.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = KomichiRed)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                itemsIndexed(updates) { _, u ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Surface(color = KomichiYellow.copy(alpha = 0.20f), shape = RoundedCornerShape(4.dp)) {
                            Text(u.date, color = KomichiYellow, fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(u.note, color = TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

// ════════════════════════════════════════════════════════════════════════
//  设置抽屉 (字号 / 紧凑模式)
// ════════════════════════════════════════════════════════════════════════

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SettingsSheet(
    currentFontScale: Float,
    compactMode: Boolean,
    liveAlarmEnabled: Boolean,
    liveAlarmOffsetMin: Int,
    liveAlarmNextTriggerAt: Long,
    petEnabled: Boolean,
    petCount: Int,
    petScope: Int,
    petFoldableSide: Int,
    dynamicSyncEnabled: Boolean,
    onFontScaleChange: (Float) -> Unit,
    onCompactModeChange: (Boolean) -> Unit,
    onLiveAlarmChange: (Boolean) -> Unit,
    onLiveAlarmOffsetChange: (Int) -> Unit,
    onPetEnabledChange: (Boolean) -> Unit,
    onPetCountChange: (Int) -> Unit,
    onPetScopeChange: (Int) -> Unit,
    onPetFoldableSideChange: (Int) -> Unit,
    petWalkSpeed: Float,
    petSpriteDp: Int,
    petStyle: Int,
    petEdgeInsetDp: Int,
    onPetWalkSpeedChange: (Float) -> Unit,
    onPetSpriteDpChange: (Int) -> Unit,
    onPetStyleChange: (Int) -> Unit,
    onPetEdgeInsetChange: (Int) -> Unit,
    onDynamicSyncChange: (Boolean) -> Unit,
    currentLanguage: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onCloseSheet: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val presets = live.komichi.player.data.AppPreferences.FONT_SCALE_PRESETS
    val labels = mapOf(
        0.85f to "小",
        1.0f to "默认",
        1.15f to "中",
        1.30f to "大",
        1.50f to "特大"
    )
    val offsetOptions = listOf(0, 5, 10, 15, 30)
    val offsetText: (Int) -> String = { min ->
        when {
            min == 0 -> "准时"
            else -> "$min 分钟前"
        }
    }
    val petCountOptions = live.komichi.player.data.AppPreferences.PET_COUNT_PRESETS
    val petScopeOptions = listOf(0 to "全部屏", 1 to "仅主屏")
    val petFoldableOptions = listOf(
        0 to "双屏都跑",
        1 to "上/左半",
        2 to "下/右半",
        3 to "自动 (==双屏)"
    )
    val petStyleOptions = listOf(
        0 to "正常版 (4 帧走路)",
        1 to "Q 版表情包 (18 帧)"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Settings, contentDescription = null, tint = KomichiYellow)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("显示设置", style = MaterialTheme.typography.titleLarge,
                    color = KomichiRed, fontWeight = FontWeight.Bold)
                Text("字号 / 紧凑模式 / 桌面小路 / 直播闹钟",
                    style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        // 顶部提示: sprite 已暂时移开,关闭本 sheet 后恢复
        Spacer(Modifier.height(8.dp))
        androidx.compose.material3.Surface(
            color = KomichiYellow.copy(alpha = 0.18f),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    androidx.compose.material.icons.Icons.Rounded.Close,
                    contentDescription = null,
                    tint = KomichiYellow,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "全局小路已暂时移开 (避开本面板), 关闭后自动恢复显示",
                    color = TextPrimary,
                    fontSize = 10.sp
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        // ——— 应用语言 ———
        Text("语言", color = KomichiYellow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AppLanguage.entries.forEach { language ->
                FilterChip(
                    selected = currentLanguage == language,
                    onClick = { onLanguageChange(language) },
                    label = { androidx.compose.material3.Text(language.nativeName, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = AsphaltDeep,
                        labelColor = TextSecondary,
                        selectedContainerColor = KomichiRed.copy(alpha = 0.25f),
                        selectedLabelColor = TextPrimary
                    )
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        // ——— 字号档位 ———
        Text("字号", color = KomichiYellow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        Text("当前: ${labels.entries.firstOrNull { it.key == currentFontScale }?.value ?: "自定义"} (×${"%.2f".format(currentFontScale)})",
            color = TextSecondary, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            presets.forEach { preset ->
                val active = kotlin.math.abs(currentFontScale - preset) < 0.02f
                FilterChip(
                    selected = active,
                    onClick = { onFontScaleChange(preset) },
                    label = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(labels[preset] ?: "?", fontSize = 12.sp)
                            Text("×${"%.2f".format(preset)}", fontSize = 9.sp)
                        }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = AsphaltDeep,
                        labelColor = TextSecondary,
                        selectedContainerColor = KomichiRed.copy(alpha = 0.25f),
                        selectedLabelColor = TextPrimary
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // ——— 紧凑模式 ———
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("紧凑模式", color = KomichiYellow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("缩小间距, 适合小屏手机", color = TextSecondary, fontSize = 11.sp)
            }
            Switch(
                checked = compactMode,
                onCheckedChange = onCompactModeChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = KomichiRed,
                    checkedTrackColor = KomichiRed.copy(alpha = 0.5f),
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = NavyDark
                )
            )
        }

        // ——— 全局桌面小路 (Shimeji) ———
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Star, contentDescription = null, tint = KomichiRed)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("全局桌面小路 (Shimeji)", color = KomichiRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("跨 app 行走、攀爬、休息 · 轻点摸摸 / 双击玩耍 / 拖拽投掷",
                    color = TextSecondary, fontSize = 11.sp)
            }
            Switch(
                checked = petEnabled,
                onCheckedChange = onPetEnabledChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = KomichiRed,
                    checkedTrackColor = KomichiRed.copy(alpha = 0.5f),
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = NavyDark
                )
            )
        }

        if (true) {  // 始终显示 sub-options, 不依赖 petEnabled 开关
            // ——— 小路样式 —
            Spacer(Modifier.height(6.dp))
            Text("小路样式", color = KomichiYellow, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("Q 版 = 18 种表情状态 · 正常版 = 4 帧动作循环",
                color = TextSecondary, fontSize = 10.sp)
            Spacer(Modifier.height(4.dp))
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                petStyleOptions.forEach { (v, label) ->
                    val active = petStyle == v
                    FilterChip(selected = active, onClick = { onPetStyleChange(v) },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = AsphaltDeep, labelColor = TextSecondary,
                            selectedContainerColor = KomichiRed.copy(alpha = 0.30f),
                            selectedLabelColor = TextPrimary))
                }
            }
            // ——— 数量 —
            Spacer(Modifier.height(6.dp))
            Text("数量 ${petCount} 只", color = KomichiYellow, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Slider(value = petCount.toFloat(),
                onValueChange = { onPetCountChange(it.toInt().coerceIn(0, 5)) },
                valueRange = 0f..5f, steps = 4,
                colors = SliderDefaults.colors(thumbColor = KomichiRed, activeTrackColor = KomichiRed,
                    inactiveTrackColor = TextSecondary.copy(alpha = 0.25f)))
            // ——— 走路速度 ——
            Spacer(Modifier.height(4.dp))
            Text("走路速度 ${petWalkSpeed.toInt()} px/s", color = KomichiYellow, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Slider(value = petWalkSpeed,
                onValueChange = { onPetWalkSpeedChange(it) },
                valueRange = 30f..300f, steps = 26,
                colors = SliderDefaults.colors(thumbColor = KomichiRed, activeTrackColor = KomichiRed,
                    inactiveTrackColor = TextSecondary.copy(alpha = 0.25f)))
            // ——— 小路大小 ——
            Spacer(Modifier.height(4.dp))
            Text("小路大小 ${petSpriteDp} dp", color = KomichiYellow, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Slider(value = petSpriteDp.toFloat(),
                onValueChange = { onPetSpriteDpChange(it.toInt()) },
                valueRange = 80f..320f, steps = 23,
                colors = SliderDefaults.colors(thumbColor = KomichiRed, activeTrackColor = KomichiRed,
                    inactiveTrackColor = TextSecondary.copy(alpha = 0.25f)))
            // ——— 边缘吸附 ——
            Spacer(Modifier.height(4.dp))
            Text("边缘活动边距 ${petEdgeInsetDp} dp", color = KomichiYellow, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Slider(value = petEdgeInsetDp.toFloat(),
                onValueChange = { onPetEdgeInsetChange(it.toInt()) },
                valueRange = 0f..100f, steps = 19,
                colors = SliderDefaults.colors(thumbColor = KomichiRed, activeTrackColor = KomichiRed,
                    inactiveTrackColor = TextSecondary.copy(alpha = 0.25f)))
            // ——— 显示范围 ——
            Spacer(Modifier.height(6.dp))
            Text("显示范围", color = KomichiYellow, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                petScopeOptions.forEach { (v, label) ->
                    val active = petScope == v
                    FilterChip(selected = active, onClick = { onPetScopeChange(v) },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = AsphaltDeep, labelColor = TextSecondary,
                            selectedContainerColor = KomichiRed.copy(alpha = 0.30f),
                            selectedLabelColor = TextPrimary))
                }
            }
            // ——— 服务状态 —
            Spacer(Modifier.height(4.dp))
            val ctx = androidx.compose.ui.platform.LocalContext.current
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(
                        if (live.komichi.player.shimeji.ShimejiService.running) KomichiYellow
                        else TextSecondary.copy(alpha = 0.4f)))
                Spacer(Modifier.width(6.dp))
                Text(if (live.komichi.player.shimeji.ShimejiService.running) "Shimeji 服务在跑" else "Shimeji 未启动",
                    color = TextSecondary, fontSize = 10.sp)
                Spacer(Modifier.weight(1f))
                Text("保活设置", color = KomichiRed, fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                        ctx.startActivity(
                            android.content.Intent(ctx,
                                live.komichi.player.ui.shimeji.ShimejiBootGuideActivity::class.java))})
            }
        }

        // --- 直播闹钟提醒 ---
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Notifications, contentDescription = null, tint = KomichiRed)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("直播闹钟提醒", color = KomichiRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("小路每周一早 8:00 开音乐电台 (房间 #1700301235)", color = TextSecondary, fontSize = 11.sp)
            }
            Switch(checked = liveAlarmEnabled, onCheckedChange = onLiveAlarmChange,
                colors = SwitchDefaults.colors(checkedThumbColor = KomichiRed,
                    checkedTrackColor = KomichiRed.copy(alpha = 0.5f),
                    uncheckedThumbColor = TextSecondary, uncheckedTrackColor = NavyDark))
        }
        if (liveAlarmEnabled) {
            Spacer(Modifier.height(4.dp))
            androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                color = KomichiRed.copy(alpha = 0.10f),
                border = androidx.compose.foundation.BorderStroke(1.dp, KomichiRed.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("提醒时机", color = KomichiYellow, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    // FlowRow 让 4 个 chip 排不下一行时自动换行, 不会像 Row 那样把最后一个挤到竖排
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        offsetOptions.forEach { min ->
                            val active = liveAlarmOffsetMin == min
                            FilterChip(selected = active, onClick = { onLiveAlarmOffsetChange(min) },
                                label = { Text(offsetText(min), fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = AsphaltDeep, labelColor = TextSecondary,
                                    selectedContainerColor = KomichiRed.copy(alpha = 0.30f),
                                    selectedLabelColor = TextPrimary))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (liveAlarmNextTriggerAt > 0) {
                        val dt = java.text.SimpleDateFormat("yyyy-MM-dd EEE HH:mm", java.util.Locale.CHINA).apply {
                            timeZone = java.util.TimeZone.getDefault()
                        }
                        Text("下次响铃: ${dt.format(java.util.Date(liveAlarmNextTriggerAt))}", color = KomichiYellow, fontSize = 11.sp)
                    } else {
                        Text("开启后立刻计算下次开播时间", color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }
        }

                // ——— B 站动态同步推送 ———
        if (dynamicSyncEnabled) {
            Spacer(Modifier.height(6.dp))
            Text(
                "• 打开「小路中心 → 动态」tab 可看历史 + 手动刷新",
                color = TextSecondary, fontSize = 10.sp
            )
            Text(
                "• Android 13+ 首次发通知会弹权限请求",
                color = TextSecondary, fontSize = 10.sp
            )
        }

        Spacer(Modifier.height(10.dp))
        Text("⚙ 设置会立刻应用并保存, 下次打开依然生效",
            color = TextSecondary.copy(alpha = 0.6f), fontSize = 9.sp)
        Spacer(Modifier.height(10.dp))
    }
}

// ════════════════════════════════════════════════════════════════════════
//  util
// ════════════════════════════════════════════════════════════════════════

fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%d:%02d", minutes, seconds)
}

// ════════════════════════════════════════════════════════════════════════
// ════════════════════════════════════════════════════════════════════════
//  「录播」面板 — 本地 4016 录播 (Cover + 标题 + 日期 + 视频列表)
// ════════════════════════════════════════════════════════════════════════

@Composable
private fun RecordingsSheet(
    recordings: List<live.komichi.player.data.LocalRecording>,
    onCloseSheet: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var playing by remember { androidx.compose.runtime.mutableStateOf<live.komichi.player.data.LocalRecording?>(null) }

    // 播放态: 全屏 ExoPlayer
    playing?.let { rec ->
        live.komichi.player.ui.LocalRecordingPlayerScreen(
            recording = rec,
            onClose = { playing = null }
        )
        return
    }

    val scanner = remember { live.komichi.player.data.LocalMediaScanner(context) }

    Column(modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp, vertical = 8.dp)
        .verticalScroll(rememberScrollState())
    ) {
        Text("本地录播 (4016)", color = KomichiRed, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(
            "${recordings.size} 段直播回放 · 来自 /sdcard/KomichiPlayer/recordings/",
            color = TextSecondary, fontSize = 11.sp
        )
        Spacer(Modifier.height(8.dp))

        if (recordings.isEmpty()) {
            // 没扫到 → 提示用户手动复制
            androidx.compose.material3.Surface(
                color = KomichiRed.copy(alpha = 0.10f),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, KomichiRed.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("没找到本地录播", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("把本地录播文件夹复制到设备的 KomichiMedia/recordings 目录:", color = TextSecondary, fontSize = 11.sp)
                    Text(scanner.recordingsDirPath(), color = KomichiRed, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(6.dp))
                    Text("每个录播文件夹需要含 Cover.jpg + mp4 + 可选 ass 字幕。复制后重启 app 自动扫描。",
                        color = TextSecondary, fontSize = 10.sp)
                }
            }
        } else {
            recordings.forEach { rec ->
                RecordingRow(
                    rec = rec,
                    onClick = { playing = rec }
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun RecordingRow(
    rec: live.komichi.player.data.LocalRecording,
    onClick: () -> Unit
) {
    androidx.compose.material3.Surface(
        color = AsphaltSurface.copy(alpha = 0.6f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Cover
            coil.compose.AsyncImage(
                model = rec.coverPath,
                contentDescription = rec.title,
                modifier = Modifier
                    .size(width = 80.dp, height = 56.dp)
                    .clip(RoundedCornerShape(4.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    rec.title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${rec.dateLabel}  ·  ${rec.videoPaths.size} 段视频" +
                        if (rec.assPaths.isNotEmpty()) "  ·  ${rec.assPaths.size} 字幕" else "",
                    color = TextSecondary,
                    fontSize = 10.sp
                )
            }
            androidx.compose.material3.Icon(
                androidx.compose.material.icons.Icons.Rounded.PlayArrow,
                contentDescription = "播放",
                tint = KomichiRed,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

//  「动态」面板 — B 站最新动态列表 + 同步状态
// ════════════════════════════════════════════════════════════════════════

@Composable
private fun DynamicsSheet(
    items: List<live.komichi.player.data.DynamicItem>,
    syncEnabled: Boolean,
    lastSyncAt: Long,
    onRefresh: () -> Unit,
    onCloseSheet: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val sdf = remember {
        java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA).apply {
            timeZone = java.util.TimeZone.getDefault()
        }
    }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("小路动态", style = MaterialTheme.typography.titleLarge,
                    color = KomichiRed, fontWeight = FontWeight.Bold)
                val lastText = if (lastSyncAt > 0) {
                    val dt = (System.currentTimeMillis() - lastSyncAt) / 60000
                    when {
                        dt < 1 -> "刚刚同步"
                        dt < 60 -> "${dt} 分钟前同步"
                        else -> "${dt / 60} 小时前同步"
                    }
                } else "尚未同步"
                Text(
                    "UID 1512246445 · $lastText",
                    style = MaterialTheme.typography.bodySmall, color = TextSecondary
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = KomichiYellow)
            }
        }
        Spacer(Modifier.height(8.dp))

        if (!syncEnabled) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = KomichiRed.copy(alpha = 0.10f),
                border = androidx.compose.foundation.BorderStroke(1.dp, KomichiRed.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "⚠️ 动态推送已关闭",
                        color = KomichiRed, fontSize = 13.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        "在「设置」里开启后会每 30 分钟拉一次最新动态, 新动态会发系统通知",
                        color = TextSecondary, fontSize = 11.sp
                    )
                }
            }
        }

        if (items.isEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text(
                if (syncEnabled) {
                    if (live.komichi.player.data.AppPreferences.sBilibiliSessdata.isBlank())
                        "请在「设置」里填 B 站 SESSDATA (抓包 api.bilibili.com 请求 Cookie)"
                    else "暂无动态, 点右上角 ↻ 试试"
                } else "—",
                color = TextSecondary, fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
                items(items.size) { idx ->
                    val item = items[idx]
                    val timeText = remember(item.timestamp) { sdf.format(java.util.Date(item.timestamp)) }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AsphaltDeep,
                        border = androidx.compose.foundation.BorderStroke(1.dp, NavyDark),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(item.url))
                                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(intent)
                                }
                            }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val typeLabel = when (item.type) {
                                    "video" -> "▶ 视频"
                                    "picture" -> "📷 图文"
                                    "text" -> "✏ 文字"
                                    "article" -> "📄 专栏"
                                    "live" -> "🔴 直播"
                                    "share" -> "↗ 分享"
                                    else -> "• 其他"
                                }
                                Text(typeLabel, color = KomichiYellow, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.weight(1f))
                                Text(timeText, color = TextSecondary, fontSize = 10.sp)
                            }
                            if (item.text.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    item.text.take(160),
                                    color = TextPrimary,
                                    fontSize = 12.sp,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (item.images.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    item.images.take(3).forEach { url ->
                                        coil.compose.AsyncImage(
                                            model = url,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(60.dp)
                                                .padding(end = 4.dp)
                                                .clip(RoundedCornerShape(4.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    if (item.images.size > 3) {
                                        Text(
                                            "+${item.images.size - 3}",
                                            color = TextSecondary,
                                            fontSize = 10.sp,
                                            modifier = Modifier.align(Alignment.CenterVertically)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Suppress("unused")
private val _refs = PaddingValues(0.dp)
