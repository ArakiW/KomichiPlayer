package live.komichi.player.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 7 个 tab 数据源统一入口 ——
 *
 * 把 7 个数据源 (曲库/翻唱/切片/推荐/画廊/更新/动态) 集中管理, 用统一的
 * "assets 优先 + 后台在线拉取 + 失败静默" 策略.
 *
 * 启动时:
 *   1. [loadInitial] 同步读 assets → UI 立即有内容
 *   2. 后台 [refreshAll] 拉所有 7 个数据源 → 成功就 update StateFlow
 *
 * 拉取策略 (每个数据源独立):
 *   - 优先 `komichi.live/api/{key}` (站方维护)
 *   - 失败时: cover/clip/gallery 回退 B 站 API; recommend/update 不回退
 *   - 全失败: 保留 assets 内容
 *
 * UI 接入:
 *   - 每个 tab 订阅对应的 StateFlow, 数据变就 rebuild
 *   - 下拉刷新调 [refresh] 强制拉单个或 [refreshAll] 全部
 *   - [refreshing] StateFlow 显示"正在拉"状态
 *
 * 单例: 跟 PlayerViewModel 生命周期走, 通常 app 进程存活期间常驻.
 */
class ContentRepository(private val context: Context) {

    private val tag = "ContentRepo"

    private val musicRepo = MusicRepository(context)
    private val dynamicRepo = BilibiliDynamicRepository()
    private val cmsRepo = CmsRepository(context)
    private val remoteRepo = RemoteContentRepository(context)

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    // ─────────────────────────────────────────────────────────────────────
    // 7 个 StateFlow (UI 直接 collect 这些)
    // ─────────────────────────────────────────────────────────────────────

    private val _tracks = MutableStateFlow<List<MusicTrack>>(emptyList())
    val tracks: StateFlow<List<MusicTrack>> = _tracks.asStateFlow()

    private val _covers = MutableStateFlow<List<CoverSong>>(emptyList())
    val covers: StateFlow<List<CoverSong>> = _covers.asStateFlow()

    private val _clips = MutableStateFlow<List<CoverSong>>(emptyList())
    val clips: StateFlow<List<CoverSong>> = _clips.asStateFlow()

    private val _recommends = MutableStateFlow<List<AlbumRecommendation>>(emptyList())
    val recommends: StateFlow<List<AlbumRecommendation>> = _recommends.asStateFlow()

    private val _gallery = MutableStateFlow<List<GalleryImage>>(emptyList())
    val gallery: StateFlow<List<GalleryImage>> = _gallery.asStateFlow()

    private val _updates = MutableStateFlow<List<UpdateEntry>>(emptyList())
    val updates: StateFlow<List<UpdateEntry>> = _updates.asStateFlow()

    private val _dynamics = MutableStateFlow<List<DynamicItem>>(emptyList())
    val dynamics: StateFlow<List<DynamicItem>> = _dynamics.asStateFlow()

    private val _refreshing = MutableStateFlow<Set<SourceKey>>(emptySet())
    val refreshing: StateFlow<Set<SourceKey>> = _refreshing.asStateFlow()

    enum class SourceKey { TRACKS, COVERS, CLIPS, RECOMMENDS, GALLERY, UPDATES, DYNAMICS }

    // ─────────────────────────────────────────────────────────────────────
    // 公开 API
    // ─────────────────────────────────────────────────────────────────────

    /**
     * 启动时调: 同步读 assets (秒开), 然后后台并行拉 7 个数据源.
     */
    suspend fun loadInitial() {
        // 1) assets 同步读,UI 立即有数据
        try {
            val assetTracks = musicRepo.loadAssetFallback()
            if (assetTracks.isNotEmpty()) _tracks.value = assetTracks
        } catch (e: Exception) {
            Log.w(tag, "load tracks asset failed", e)
        }
        try {
            val assetRecs = cmsRepo.loadRecommendationsFallback()
            if (assetRecs.isNotEmpty()) _recommends.value = assetRecs
        } catch (e: Exception) {
            Log.w(tag, "load recs asset failed", e)
        }
        try {
            val assetGallery = cmsRepo.loadGalleryImages()
            if (assetGallery.isNotEmpty()) _gallery.value = assetGallery
        } catch (e: Exception) {
            Log.w(tag, "load gallery asset failed", e)
        }
        try {
            val assetUpdates = cmsRepo.loadUpdates()
            if (assetUpdates.isNotEmpty()) _updates.value = assetUpdates
        } catch (e: Exception) {
            Log.w(tag, "load updates asset failed", e)
        }
        try {
            val assetCovers = cmsRepo.loadCoverSongs()
            if (assetCovers.isNotEmpty()) {
                _covers.value = assetCovers
                _clips.value = assetCovers  // CLIPS tab 默认复用 COVERS (站方可能分两个端点)
            }
        } catch (e: Exception) {
            Log.w(tag, "load covers asset failed", e)
        }

        // 2) 用上一次后台同步成功的 app-private 快照覆盖 assets。这样离线启动
        // 也能看到最近内容，而不是每次退回安装包编译时的旧清单。
        musicRepo.loadCachedPlaylist().takeIf { it.isNotEmpty() }?.let { _tracks.value = it }
        remoteRepo.loadCachedCovers().takeIf { it.isNotEmpty() }?.let { _covers.value = it }
        remoteRepo.loadCachedClips().takeIf { it.isNotEmpty() }?.let { _clips.value = it }
        remoteRepo.loadCachedRecommends().takeIf { it.isNotEmpty() }?.let { _recommends.value = it }
        remoteRepo.loadCachedGallery().takeIf { it.isNotEmpty() }?.let { _gallery.value = it }
        remoteRepo.loadCachedUpdates().takeIf { it.isNotEmpty() }?.let { _updates.value = it }

        // 3) 后台拉所有
        refreshAll()
    }

    /**
     * 强制重新拉所有 7 个数据源 (并行).
     * UI 可以接到 refreshing StateFlow 显示菊花.
     */
    suspend fun refreshAll() {
        kotlinx.coroutines.coroutineScope {
            SourceKey.values().map { key ->
                async { refresh(key) }
            }.awaitAll()
        }
    }

    /**
     * 强制重新拉单个数据源.
     */
    suspend fun refresh(key: SourceKey) {
        _refreshing.value = _refreshing.value + key
        try {
            when (key) {
                SourceKey.TRACKS -> {
                    val newTracks = musicRepo.fetchOnlinePlaylist()
                    if (newTracks.isNotEmpty()) _tracks.value = newTracks
                }
                SourceKey.COVERS -> {
                    val newCovers = remoteRepo.fetchCovers()
                    if (newCovers.isNotEmpty()) _covers.value = newCovers
                }
                SourceKey.CLIPS -> {
                    val newClips = remoteRepo.fetchClips()
                    if (newClips.isNotEmpty()) _clips.value = newClips
                }
                SourceKey.RECOMMENDS -> {
                    val newRecs = remoteRepo.fetchRecommends()
                    if (newRecs.isNotEmpty()) _recommends.value = newRecs
                }
                SourceKey.GALLERY -> {
                    val newGallery = remoteRepo.fetchGallery()
                    if (newGallery.isNotEmpty()) _gallery.value = newGallery
                }
                SourceKey.UPDATES -> {
                    val newUpdates = remoteRepo.fetchUpdates()
                    if (newUpdates.isNotEmpty()) _updates.value = newUpdates
                }
                SourceKey.DYNAMICS -> {
                    val newDyn = dynamicRepo.fetchLatest(countLimit = 20)
                    if (newDyn.isNotEmpty()) _dynamics.value = newDyn
                }
            }
        } catch (e: Exception) {
            Log.w(tag, "refresh $key failed", e)
            // 静默吞错, 保留旧值
        } finally {
            _refreshing.value = _refreshing.value - key
        }
    }

    /** 异步 fire-and-forget 刷新某个 key (UI 触发用) */
    fun refreshAsync(key: SourceKey) {
        scope.launch { refresh(key) }
    }
}
