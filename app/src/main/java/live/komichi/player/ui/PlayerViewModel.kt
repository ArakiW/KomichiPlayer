package live.komichi.player.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import live.komichi.player.data.BilibiliDynamicRepository
import live.komichi.player.work.DynamicNotifier
import live.komichi.player.work.DynamicSyncWorker
import live.komichi.player.alarm.LiveAlarmManager
import live.komichi.player.data.AlbumRecommendation
import live.komichi.player.data.AppPreferences
import live.komichi.player.data.CmsRepository
import live.komichi.player.data.ContentRepository
import live.komichi.player.data.CoverSong
import live.komichi.player.data.LocalMediaScanner
import live.komichi.player.data.LocalRecording
import live.komichi.player.data.GalleryImage
import live.komichi.player.data.KomichiProfile
import live.komichi.player.data.MusicRepository
import live.komichi.player.data.MusicTrack
import live.komichi.player.data.PlaylistStore
import live.komichi.player.data.UpdateEntry
import live.komichi.player.service.PlaybackService
import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt

/** 三种排序选项 — 对齐站点 web 1:1 */
enum class TrackSortOrder(val label: String, val remoteValue: String) {
    NAME_ASC("名称正序", "name-asc"),
    NAME_DESC("名称倒序", "name-desc"),
    NEWEST("最新加入", "newest")
}

/** 当前显示的是"全曲库"还是"我的收藏" */
enum class PlaylistScope(val label: String) {
    LIBRARY("全部曲库"),
    FAVORITES("我的收藏")
}

/** 抽屉 / 面板模式 — 同时只允许一个 sheet 显示 */
enum class ActiveSheet {
    NONE, CENTER, PROFILE, WORLD_CLOCK, SETTINGS
}

/** "小路中心" 抽屉内部 tab — 8 个标签覆盖全部入口 (曲库/翻唱/B站切片/推荐/画廊/更新/动态/录播) */
enum class CenterTab(val label: String) {
    LIBRARY("曲库"),
    COVERS("翻唱"),
    CLIPS("切片"),
    PICKS("推荐"),
    GALLERY("画廊"),
    CHANGELOG("更新"),
    DYNAMICS("动态"),
    RECORDINGS("录播")
}

data class PlayerUiState(
    val library: List<MusicTrack> = emptyList(),
    val favorites: List<MusicTrack> = emptyList(),
    val recommendations: List<AlbumRecommendation> = emptyList(),
    val profile: KomichiProfile? = null,
    val galleryImages: List<GalleryImage> = emptyList(),
    val coverSongs: List<CoverSong> = emptyList(),
    /** 切片 tab 内容 (默认 = coverSongs, 站方有独立 /api/clip 端点时会用真切片替换) */
    val clips: List<CoverSong> = emptyList(),
    val updates: List<UpdateEntry> = emptyList(),
    /** 4016 录播 (本地 /sdcard/KomichiPlayer/recordings/ 扫描) */
    val recordings: List<LocalRecording> = emptyList(),
    /** 正在刷新的数据源 (PullToRefresh 菊花) */
    val refreshing: Set<live.komichi.player.data.ContentRepository.SourceKey> = emptySet(),
    val currentTrackIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isLoading: Boolean = true,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffle: Boolean = false,
    val isRepeatOne: Boolean = false,
    val volume: Float = 0.8f,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val sortOrder: TrackSortOrder = TrackSortOrder.NAME_ASC,
    val scope: PlaylistScope = PlaylistScope.LIBRARY,
    val activeSheet: ActiveSheet = ActiveSheet.NONE,
    /** 打开 CenterSheet 时要默认切到哪个 tab (null = 不切, 保持上次) */
    val centerInitialTab: CenterTab? = null,
    val fontScale: Float = AppPreferences.DEFAULT_FONT_SCALE,
    val compactMode: Boolean = false,
    val liveAlarmEnabled: Boolean = false,
    val liveAlarmOffsetMin: Int = LiveAlarmManager.DEFAULT_OFFSET_MINUTES,
    val liveAlarmNextTriggerAt: Long = 0L,
    // 全局桌面小人 (Shimeji) 设置 — 由 AccessibilityService + WindowManager 浮窗渲染
    val petEnabled: Boolean = true,
    val petCount: Int = AppPreferences.DEFAULT_PET_COUNT,
    val petScope: Int = 0,             // 0=全部屏, 1=仅主屏
    val petFoldableSide: Int = 0,      // 0=双屏都跑, 1=上/左, 2=下/右, 3=自动
    val petWalkSpeed: Float = AppPreferences.DEFAULT_PET_WALK_SPEED,
    val petSpriteDp: Int = AppPreferences.DEFAULT_PET_SPRITE_DP,
    val petStyle: Int = AppPreferences.DEFAULT_PET_STYLE,         // 0=正常, 1=Q版
    val petEdgeInsetDp: Int = AppPreferences.DEFAULT_PET_EDGE_INSET_DP,
    // B 站动态同步
    val dynamicSyncEnabled: Boolean = true,
    val latestDynamics: List<live.komichi.player.data.DynamicItem> = emptyList(),
    val lastDynamicSyncAt: Long = 0L,
    /** 小路 B 站直播状态 (null=加载中) */
    val liveStatus: live.komichi.player.data.BilibiliLiveRepository.LiveStatus? = null,
    /** 当前曲目的 LRC 解析结果 (按 timestampMs 升序), 没歌词时为空 */
    val lyricLines: List<live.komichi.player.data.LrcParser.LrcLine> = emptyList(),
    /** 当前正在唱的那句歌词 (根据 currentPositionMs 实时计算) */
    val currentLyricLine: String? = null
) {
    val visibleTracks: List<MusicTrack>
        get() {
            val base = when (scope) {
                PlaylistScope.LIBRARY -> library
                PlaylistScope.FAVORITES -> favorites
            }
            val filtered = if (searchQuery.isBlank()) base
            else base.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                        it.artist.contains(searchQuery, ignoreCase = true) ||
                        it.name.contains(searchQuery, ignoreCase = true)
            }
            return when (sortOrder) {
                TrackSortOrder.NAME_ASC -> filtered.sortedWith(
                    compareBy(Collator.getInstance(Locale.CHINA)) { it.title }
                )
                TrackSortOrder.NAME_DESC -> filtered.sortedWith(
                    compareByDescending(Collator.getInstance(Locale.CHINA)) { it.title }
                )
                TrackSortOrder.NEWEST -> filtered.sortedByDescending { it.modifiedAtMs }
            }
        }

    val currentTrack: MusicTrack?
        get() = visibleTracks.getOrNull(currentTrackIndex.coerceAtLeast(0))

    /** 同一 Bilibili dynamic 动态的图聚合在一起, 用于 masonry 画廊 */
    val galleryPosts: List<live.komichi.player.data.GalleryPost>
        get() {
            val groups = galleryImages.groupBy { it.postId }
            return groups.entries.map { (postId, images) ->
                val first = images.first()
                live.komichi.player.data.GalleryPost(
                    postId = postId,
                    year = first.year,
                    month = first.month,
                    images = images.sortedBy { it.seq }
                )
            }.sortedByDescending { it.year * 100 + it.month }
        }
}

class PlayerViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = MusicRepository(app)
    private val playlistStore = PlaylistStore(app)
    private val cms = CmsRepository(app)
    private val dynamicRepo = BilibiliDynamicRepository()
    /** 7 个 tab 数据源统一入口 (assets 优先 + 后台在线拉取) */
    private val content = ContentRepository(app)
    /** 本地媒体扫描器: 4016 录播 + viviye 前世 */
    private val localScanner = LocalMediaScanner(app)
    private val prefs = AppPreferences(app)
    private val alarmMgr = LiveAlarmManager(app)
    private val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val systemVolumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refreshSystemVolume()
        }
    }

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState = _uiState.asStateFlow()

    // 桌面小人事件流已删 (Shimeji 走全局 Service, 不在 ViewModel 范围)

    private var mediaController: MediaController? = null

    init {
        // 0) 用户偏好 (字号 / 紧凑模式 / 桌面小人 / 动态同步) + 闹钟状态
        _uiState.update {
            it.copy(
                fontScale = prefs.fontScale,
                compactMode = prefs.compactMode,
                volume = readSystemVolume(),
                liveAlarmEnabled = alarmMgr.isEnabled,
                liveAlarmOffsetMin = alarmMgr.offsetMinutes,
                liveAlarmNextTriggerAt = alarmMgr.nextTriggerAt,
                petEnabled = prefs.petEnabled,
                petCount = prefs.petCount,
                petScope = prefs.petScope,
                petFoldableSide = prefs.petFoldableSide,
                petWalkSpeed = prefs.petWalkSpeed,
                petSpriteDp = prefs.petSpriteDp,
                petStyle = prefs.petStyle,
                petEdgeInsetDp = prefs.petEdgeInsetDp,
                dynamicSyncEnabled = prefs.dynamicSyncEnabled,
                lastDynamicSyncAt = prefs.lastDynamicSyncAt
            )
        }

        app.contentResolver.registerContentObserver(
            Settings.System.CONTENT_URI,
            true,
            systemVolumeObserver
        )

        // 1) 统一 7 个 tab 数据源 ——
        //    启动: assets 同步读 (秒开) → 后台在线拉取 (komichi.live → B 站兜底)
        viewModelScope.launch {
            content.loadInitial()
        }
        // 2) 订阅 StateFlow → UI 自动 rebuild
        viewModelScope.launch {
            content.tracks.collect { tracks ->
                val favNames = playlistStore.readPlaylist().toSet()
                val favs = tracks.filter { it.name in favNames }
                _uiState.update {
                    it.copy(
                        library = tracks,
                        favorites = favs,
                        scope = if (favs.isNotEmpty()) PlaylistScope.FAVORITES else PlaylistScope.LIBRARY,
                        isLoading = false
                    )
                }
                mediaController?.let { syncWithPlayer(it) }
            }
        }
        viewModelScope.launch { content.recommends.collect { recs -> _uiState.update { it.copy(recommendations = recs) } } }
        viewModelScope.launch { content.covers.collect { songs -> _uiState.update { it.copy(coverSongs = songs) } } }
        viewModelScope.launch { content.clips.collect { clips -> _uiState.update { it.copy(clips = clips) } } }
        viewModelScope.launch { content.gallery.collect { imgs -> _uiState.update { it.copy(galleryImages = imgs) } } }
        viewModelScope.launch { content.updates.collect { ups -> _uiState.update { it.copy(updates = ups) } } }
        viewModelScope.launch { content.dynamics.collect { dyn -> _uiState.update { it.copy(latestDynamics = dyn) } } }
        viewModelScope.launch { content.refreshing.collect { ref -> _uiState.update { it.copy(refreshing = ref) } } }
        // 3) profile 一次性从 assets 读 (没在 7 tab 数据源里, 但 UI 用到)
        viewModelScope.launch {
            val profile = cms.loadProfile()
            _uiState.update { it.copy(profile = profile) }
        }
        // 4) 本地媒体扫描 (4016 录播) — 同步,启动立即显示
        runCatching {
            val recordings = localScanner.scanRecordings()
            _uiState.update { it.copy(recordings = recordings) }
        }
        // 5) 拉取小路 B 站直播状态 (60s 缓存) — 用于首页置顶红色主题栏 + 桌面 widget
        refreshLiveStatus()
        startProgressTracking()
    }

    /** 手动刷新: 单个数据源 (PullToRefresh 触发) */
    fun refreshContent(key: live.komichi.player.data.ContentRepository.SourceKey) {
        content.refreshAsync(key)
    }

    /** 手动刷新: 所有 7 个数据源 */
    fun refreshAllContent() {
        viewModelScope.launch { content.refreshAll() }
    }

    /**
     * 拉取小路 B 站直播状态, 启动时 + 用户下拉刷新.
     */
    fun refreshLiveStatus(force: Boolean = false) {
        viewModelScope.launch {
            val status = live.komichi.player.data.BilibiliLiveRepository.fetchLiveStatus(force)
            _uiState.update { it.copy(liveStatus = status) }
        }
    }

    fun initController(context: Context) {
        if (mediaController != null) return
        val sessionToken = SessionToken(
            context.applicationContext,
            ComponentName(context.applicationContext, PlaybackService::class.java)
        )
        val controllerFuture = MediaController.Builder(context.applicationContext, sessionToken).buildAsync()
        controllerFuture.addListener({
            try {
                val controller = controllerFuture.get()
                mediaController = controller
                // App 内滑块代表系统媒体音量；播放器自身保持 100%，避免双重衰减。
                controller.volume = 1f
                setupPlayerListener(controller)
                syncWithPlayer(controller)
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "后台服务连接失败: ${e.message ?: ""}") }
            }
        }, MoreExecutors.directExecutor())
    }

    private fun setupPlayerListener(player: Player) {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.update { it.copy(isPlaying = isPlaying) }
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                val isBuffering = playbackState == Player.STATE_BUFFERING
                _uiState.update {
                    it.copy(
                        isBuffering = isBuffering,
                        durationMs = if (player.duration > 0) player.duration else it.durationMs
                    )
                }
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                _uiState.update { it.copy(currentTrackIndex = player.currentMediaItemIndex.coerceAtLeast(0)) }
            }
            override fun onPlayerError(error: PlaybackException) {
                _uiState.update { it.copy(errorMessage = "播放失败: ${error.errorCodeName}") }
            }
        })
    }

    private fun syncWithPlayer(player: Player) {
        val uiTracks = _uiState.value.visibleTracks
        if (uiTracks.isEmpty()) return
        if (player.mediaItemCount != uiTracks.size) {
            val items = uiTracks.map { track ->
                MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri(track.remoteUrl)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(track.title)
                            .setArtist(track.artist)
                            .setAlbumTitle("Komichi · ${track.dateLabel}")
                            .setArtworkUri(Uri.parse(track.coverUrl))
                            .build()
                    )
                    .build()
            }
            player.setMediaItems(items)
            player.prepare()
        }
        _uiState.update {
            it.copy(
                isPlaying = player.isPlaying,
                currentTrackIndex = player.currentMediaItemIndex.coerceAtLeast(0)
            )
        }
    }

    private fun startProgressTracking() {
        viewModelScope.launch {
            var lastWidgetRefresh = 0L
            var lastLyricTrackId: String? = null
            while (true) {
                val controller = mediaController
                val nowMs = System.currentTimeMillis()
                if (controller != null && controller.isPlaying) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = if (controller.duration > 0) controller.duration else 0L
                    val trackId = controller.currentMediaItem?.mediaId
                    // 歌词: track 变化时重新解析
                    val lines = if (trackId != null && trackId != lastLyricTrackId) {
                        val raw = _uiState.value.visibleTracks.firstOrNull { it.id == trackId }?.lyrics
                        live.komichi.player.data.LrcParser.parse(raw)
                    } else _uiState.value.lyricLines
                    if (trackId != null) lastLyricTrackId = trackId
                    val currentLine = live.komichi.player.data.LrcParser.currentLine(lines, pos)?.text
                    _uiState.update {
                        it.copy(
                            currentPositionMs = pos,
                            durationMs = if (dur > 0) dur else it.durationMs,
                            lyricLines = lines,
                            currentLyricLine = currentLine
                        )
                    }
                    // 同步到 widget holder (静态字段, 跨进程 / 跨 AppWidgetProvider 实例可读)
                    live.komichi.player.PlayerControllerHolder.setCurrentLyricLine(currentLine)
                }
                // 新 widget 用 B 站直播状态, 系统自动 10min+ 刷一次, 不需手动调
                delay(500)
            }
        }
    }

    /** 播放控制 / 切歌 后立刻刷 widget (不等 5s) */
    // —————— 播放控制 ——————

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) controller.pause() else {
            if (controller.mediaItemCount == 0) syncWithPlayer(controller)
            controller.play()
        }
        /* refreshWidget noop */
    }

    fun playTrackAt(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.seekToDefaultPosition(index)
            controller.play()
            _uiState.update { it.copy(currentTrackIndex = index, activeSheet = ActiveSheet.NONE) }
            /* refreshWidget noop */
        }
    }

    fun playNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem(); controller.play()
        } else { controller.seekToDefaultPosition(0); controller.play() }
        /* refreshWidget noop */
    }

    fun playPrevious() {
        val controller = mediaController ?: return
        if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem(); controller.play()
        } else { controller.seekTo(0L); controller.play() }
        /* refreshWidget noop */
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        controller.seekTo(positionMs)
        _uiState.update { it.copy(currentPositionMs = positionMs) }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val next = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = next
        _uiState.update { it.copy(isShuffle = next) }
    }

    fun toggleRepeat() {
        val controller = mediaController ?: return
        val next = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = next
        _uiState.update { it.copy(isRepeatOne = next == Player.REPEAT_MODE_ONE) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        runCatching {
            val minIdx = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                audioManager.getStreamMinVolume(AudioManager.STREAM_MUSIC)
            } else 0
            val maxIdx = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val target = (minIdx + clamped * (maxIdx - minIdx)).roundToInt()
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
        mediaController?.volume = 1f
        refreshSystemVolume()
    }

    fun refreshSystemVolume() {
        _uiState.update { it.copy(volume = readSystemVolume()) }
    }

    private fun readSystemVolume(): Float = runCatching {
        val minIdx = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            audioManager.getStreamMinVolume(AudioManager.STREAM_MUSIC)
        } else 0
        val maxIdx = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (maxIdx <= minIdx) 0f else (current - minIdx).toFloat() / (maxIdx - minIdx).toFloat()
    }.getOrDefault(0f).coerceIn(0f, 1f)

    override fun onCleared() {
        getApplication<Application>().contentResolver.unregisterContentObserver(systemVolumeObserver)
        mediaController?.release()
        mediaController = null
        super.onCleared()
    }

    // —————— 列表 / 收藏 / 搜索 UI ——————

    fun setSearchQuery(q: String) { _uiState.update { it.copy(searchQuery = q) } }

    fun setSortOrder(order: TrackSortOrder) {
        val previous = _uiState.value
        _uiState.update { it.copy(sortOrder = order) }
        mediaController?.let {
            val currentId = previous.currentTrack?.id
            syncWithPlayer(it)
            currentId?.let { id ->
                val newIndex = _uiState.value.visibleTracks.indexOfFirst { it.id == id }
                _uiState.update { it.copy(currentTrackIndex = newIndex) }
            }
        }
    }

    fun setScope(scope: PlaylistScope) {
        val previous = _uiState.value
        _uiState.update { it.copy(scope = scope) }
        mediaController?.let {
            val currentId = previous.currentTrack?.id
            if (previous.library.isNotEmpty()) {
                syncWithPlayer(it)
                currentId?.let { id ->
                    val newIndex = _uiState.value.visibleTracks.indexOfFirst { it.id == id }
                    _uiState.update { it.copy(currentTrackIndex = newIndex) }
                }
            }
        }
    }

    fun toggleFavorite(track: MusicTrack) {
        val isNowFavorite = playlistStore.toggle(track.name)
        val newFavs = if (isNowFavorite) {
            (_uiState.value.favorites + track)
        } else {
            _uiState.value.favorites.filterNot { it.name == track.name }
        }
        _uiState.update { it.copy(favorites = newFavs) }
    }

    fun isFavorite(track: MusicTrack): Boolean = playlistStore.contains(track.name)

    fun clearError() { _uiState.update { it.copy(errorMessage = null) } }

    fun openSheet(sheet: ActiveSheet) {
        _uiState.update { it.copy(activeSheet = sheet, centerInitialTab = null) }
    }

    /**
     * 打开 CenterSheet 并默认切到指定 tab.
     * 主页下方的 7 个入口按钮调用这个.
     */
    fun openSheetWithTab(sheet: ActiveSheet, tab: CenterTab) {
        _uiState.update { it.copy(activeSheet = sheet, centerInitialTab = tab) }
    }

    fun clearCenterInitialTab() {
        _uiState.update { it.copy(centerInitialTab = null) }
    }

    fun closeSheet() {
        _uiState.update { it.copy(activeSheet = ActiveSheet.NONE) }
    }

    fun refresh() {
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val tracks = repository.fetchOnlinePlaylist()
            val recs = repository.fetchRecommendations()
            val favNames = playlistStore.readPlaylist().toSet()
            val favs = tracks.filter { it.name in favNames }
            _uiState.update {
                it.copy(
                    library = tracks,
                    favorites = favs,
                    recommendations = recs,
                    isLoading = false,
                    errorMessage = null
                )
            }
            mediaController?.let { syncWithPlayer(it) }
        }
    }

    // —————— 用户偏好 ——————

    fun setFontScale(scale: Float) {
        prefs.fontScale = scale
        _uiState.update { it.copy(fontScale = prefs.fontScale) }
    }

    fun setCompactMode(enabled: Boolean) {
        prefs.compactMode = enabled
        _uiState.update { it.copy(compactMode = enabled) }
    }

    fun setPetEnabled(enabled: Boolean) {
        prefs.petEnabled = enabled
        _uiState.update { it.copy(petEnabled = enabled) }
        val ctx = getApplication<Application>()
        if (!enabled) {
            // 关掉直接停
            live.komichi.player.shimeji.ShimejiService.stop(ctx)
        }
        // 开启流程: 由 MainActivity 跳 ShimejiPermissionActivity, 引导页在完成后调 ShimejiService.start
    }

    fun setPetCount(count: Int) {
        val v = count.coerceIn(AppPreferences.MIN_PET_COUNT, AppPreferences.MAX_PET_COUNT)
        prefs.petCount = v
        _uiState.update { it.copy(petCount = v) }
    }

    fun setPetScope(scope: Int) {
        val v = scope.coerceIn(0, 1)
        prefs.petScope = v
        _uiState.update { it.copy(petScope = v) }
    }

    fun setPetFoldableSide(side: Int) {
        val v = side.coerceIn(0, 3)
        prefs.petFoldableSide = v
        _uiState.update { it.copy(petFoldableSide = v) }
    }

    /** 走路速度 (px / 秒), 保存后 ShimejiService 会自动应用 */
    fun setPetWalkSpeed(speed: Float) {
        val v = speed.coerceIn(AppPreferences.MIN_PET_WALK_SPEED, AppPreferences.MAX_PET_WALK_SPEED)
        prefs.petWalkSpeed = v
        _uiState.update { it.copy(petWalkSpeed = v) }
    }

    /** sprite 渲染大小 (dp), 保存后 ShimejiService 会自动重建 sprite 集 */
    fun setPetSpriteDp(dp: Int) {
        val v = dp.coerceIn(AppPreferences.MIN_PET_SPRITE_DP, AppPreferences.MAX_PET_SPRITE_DP)
        prefs.petSpriteDp = v
        _uiState.update { it.copy(petSpriteDp = v) }
    }

    /**
     * 切换小路样式 (0=正常版 走路动画 / 1=Q 版 18 帧表情包).
     * 改 prefs 后 ShimejiService.prefsListener 会自动 reload sprite + resyncMascots.
     */
    fun setPetStyle(style: Int) {
        val v = style.coerceIn(0, 1)
        prefs.petStyle = v
        _uiState.update { it.copy(petStyle = v) }
    }

    /**
     * 边缘吸附 (dp). sprite 走到屏幕边时中心保留这个距离, 半透明区不会太大点不到.
     * 改 prefs 后下次 spawn 新 mascot 时生效 (现有 mascot 在 resyncMascots 时会重新对齐).
     */
    fun setPetEdgeInsetDp(dp: Int) {
        val v = dp.coerceIn(AppPreferences.MIN_PET_EDGE_INSET_DP, AppPreferences.MAX_PET_EDGE_INSET_DP)
        prefs.petEdgeInsetDp = v
        _uiState.update { it.copy(petEdgeInsetDp = v) }
    }

    // —————— B 站动态同步 ——————

    /**
     * 主动拉一次最新动态 (用户下拉刷新 / 打开"动态" tab 时调用).
     * 也会更新 lastDynamicSyncAt 和 notifiedDynamicIds 集合 (对新动态发通知).
     */
    fun refreshDynamics() {
        viewModelScope.launch {
            val items: List<live.komichi.player.data.DynamicItem> = dynamicRepo.fetchLatest(countLimit = 20)
            val notified = prefs.notifiedDynamicIds
            val fresh = items.filter { it.id !in notified }
            if (fresh.isNotEmpty()) {
                val ctx = getApplication<Application>()
                fresh.sortedBy { it.timestamp }
                    .forEach { item ->
                    DynamicNotifier.notify(ctx, item)
                }
                prefs.notifiedDynamicIds = notified + fresh.map { it.id }
            }
            prefs.lastDynamicSyncAt = System.currentTimeMillis()
            _uiState.update {
                it.copy(
                    latestDynamics = items,
                    lastDynamicSyncAt = prefs.lastDynamicSyncAt
                )
            }
        }
    }

    /** 设置里切换同步开关. true → enqueue, false → cancel. */
    fun setDynamicSyncEnabled(enabled: Boolean) {
        prefs.dynamicSyncEnabled = enabled
        _uiState.update { it.copy(dynamicSyncEnabled = enabled) }
        val ctx = getApplication<Application>()
        if (enabled) {
            DynamicSyncWorker.schedule(ctx)
        } else {
            DynamicSyncWorker.cancel(ctx)
        }
    }

    // —————— 直播闹钟 ——————

    fun setLiveAlarm(enabled: Boolean) {
        alarmMgr.isEnabled = enabled
        if (enabled) alarmMgr.schedule() else alarmMgr.cancel()
        _uiState.update {
            it.copy(
                liveAlarmEnabled = alarmMgr.isEnabled,
                liveAlarmOffsetMin = alarmMgr.offsetMinutes,
                liveAlarmNextTriggerAt = alarmMgr.nextTriggerAt
            )
        }
    }

    fun setLiveAlarmOffset(min: Int) {
        alarmMgr.offsetMinutes = min
        if (alarmMgr.isEnabled) alarmMgr.schedule()
        _uiState.update {
            it.copy(
                liveAlarmOffsetMin = alarmMgr.offsetMinutes,
                liveAlarmNextTriggerAt = alarmMgr.nextTriggerAt
            )
        }
    }
}
