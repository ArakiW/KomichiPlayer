package live.komichi.player.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * B 站直播状态 ——
 *
 * 数据源: B 站 `live.bilibili.com/room/v1/Room/getRoomInfoOld?mid=1512246445` (游客可访问)
 * 返回: { code, msg, data: { roomid, live_status, ... } }
 *   live_status: 0=未开播, 1=直播中, 2=轮播中
 *
 * 用于: 首页置顶红色主题栏 + 桌面 widget 显示小路直播状态.
 *
 * 缓存 60s 避免频繁请求.
 */
object BilibiliLiveRepository {

    private val tag = "BiliLive"
    private const val MID = 1512246445L  // 四时小路

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    @Volatile var cached: LiveStatus? = null
        private set
    @Volatile private var cacheAt: Long = 0L
    private const val CACHE_TTL_MS = 60_000L

    data class LiveStatus(
        val isLive: Boolean,        // true=直播中或轮播中
        val roomId: Long,           // 房间号
        val title: String,          // 直播标题
        val coverUrl: String?,      // 直播封面
        val sourceAvailable: Boolean = true
    ) {
        val liveUrl: String get() = "https://live.bilibili.com/$roomId"
    }

    /**
     * 拉取小路直播状态, 优先返回缓存 (< 60s).
     * 失败返回 fallback (isLive=false, roomId=0).
     */
    suspend fun fetchLiveStatus(force: Boolean = false): LiveStatus = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && cached != null && now - cacheAt < CACHE_TTL_MS) {
            return@withContext cached!!
        }
        runCatching {
            val url = "https://api.live.bilibili.com/room/v1/Room/getRoomInfoOld?mid=$MID"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "KomichiAndroidPlayer/1.0")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching fallback()
                val body = resp.body?.string() ?: return@runCatching fallback()
                val root = JSONObject(body)
                if (root.optInt("code") != 0) return@runCatching fallback()
                val data = root.optJSONObject("data") ?: return@runCatching fallback()
                val roomId = data.optLong("roomid", 0L)
                // getRoomInfoOld 线上响应目前使用 liveStatus；旧响应和 get_info
                // 使用 live_status。两个字段都兼容，避免把真实开播映射成未开播。
                val liveStatus = if (data.has("liveStatus")) {
                    data.optInt("liveStatus", 0)
                } else {
                    data.optInt("live_status", 0)
                }
                val title = data.optString("title", "四时小路直播间")
                val cover = data.optString("cover", "")
                val isLive = liveStatus == 1 || liveStatus == 2
                val status = LiveStatus(
                    isLive = isLive,
                    roomId = roomId,
                    title = title,
                    coverUrl = if (cover.isNotBlank()) cover else null
                )
                cached = status
                cacheAt = now
                Log.i(tag, "fetchLiveStatus: isLive=$isLive roomId=$roomId")
                status
            }
        }.onFailure { e ->
            Log.w(tag, "fetchLiveStatus failed", e)
        }.getOrElse { fallback() }
    }

    private fun fallback(): LiveStatus {
        // 默认 fallback: 当作未开播, roomId 用已知的小路房间 (1700301235)
        val status = LiveStatus(
            isLive = false,
            roomId = 1700301235L,
            title = "四时小路直播间",
            coverUrl = null,
            sourceAvailable = false
        )
        cached = status
        cacheAt = System.currentTimeMillis()
        return status
    }
}
