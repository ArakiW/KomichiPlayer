package live.komichi.player.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * 抓取 komichi.live 的官方播放列表与推荐专辑。
 *
 * 网络层 ——
 *  * 在线优先调用 `https://komichi.live/api/music`  (返回 `{tracks:[{name,title,url,size,modifiedAt}]}`)
 *  * 推荐调用 `https://komichi.live/api/recommendations`  (返回 `{recommendations:[…]}`)
 *  * 任何网络错误 / 5xx 都会自动回退到 `assets/music.json` 与 `assets/recommendations.json`
 *  * 完全没有网络时,也能保证 UI 有内容可显示
 *
 * 解析层 ——
 *  * 文件名统一格式: `{歌名} | {M月D 日} Cover {原唱} .mp3`
 *  * 我们把这条规则也写进解析器,这样如果是新加的歌曲也能正确显示
 *  * 真实的音频 URL 由服务端预签名 (`/api/music?file=<urlencode(filename)>`),客户端原样保留
 */
class MusicRepository(private val context: Context) {

    private val cache = ContentSnapshotCache(context)

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    /** 站点的默认封面 (主页背景图与 OG 图, 我们用作兜底) */
    private val defaultCoverUrl = "$BASE/komichi-violet-collage-v2.png"

    /** 线上抓取播放列表,失败时回退到 assets/music.json */
    suspend fun fetchOnlinePlaylist(): List<MusicTrack> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("$BASE/api/music")
                .header("User-Agent", "KomichiAndroidPlayer/1.0")
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return@withContext loadAssetFallback()
                    cache.write("music.json", body)
                    return@withContext parseMusicJson(body)
                }
            }
        } catch (_: Exception) {
            // 网络失败 — 走回退
        }
        loadAssetFallback()
    }

    /** 抓取官方推荐专辑,失败时回退到 assets/recommendations.json */
    suspend fun fetchRecommendations(): List<AlbumRecommendation> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("$BASE/api/recommendations")
                .header("User-Agent", "KomichiAndroidPlayer/1.0")
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return@withContext loadRecommendationsFallback()
                    return@withContext parseRecommendationsJson(body)
                }
            }
        } catch (_: Exception) {
            // 走回退
        }
        loadRecommendationsFallback()
    }

    /** 直接读取打包在 APK 里的 music.json 兜底列表 */
    fun loadAssetFallback(): List<MusicTrack> {
        return try {
            context.assets.open("music.json").use { input ->
                BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).use { br ->
                    parseMusicJson(br.readText())
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Last successful network playlist, retained across process restarts. */
    fun loadCachedPlaylist(): List<MusicTrack> =
        cache.read("music.json")?.let(::parseMusicJson).orEmpty()

    private fun loadRecommendationsFallback(): List<AlbumRecommendation> {
        return try {
            context.assets.open("recommendations.json").use { input ->
                BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).use { br ->
                    parseRecommendationsJson(br.readText())
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** 解析 `{"tracks":[{name,title,url,size,modifiedAt},…]}` */
    private fun parseMusicJson(json: String): List<MusicTrack> {
        return runCatching {
            val root = JSONObject(json)
            val arr = root.optJSONArray("tracks") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    parseOneMusicTrack(arr.getJSONObject(i))?.let(::add)
                }
            }
        }.getOrElse { emptyList() }
            .ifEmpty { emptyList() }
    }

    private fun parseRecommendationsJson(json: String): List<AlbumRecommendation> {
        return runCatching {
            val root = JSONObject(json)
            val arr = root.optJSONArray("recommendations") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    parseOneRecommendation(arr.getJSONObject(i))?.let(::add)
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun parseOneMusicTrack(obj: JSONObject): MusicTrack? {
        val name = obj.optString("name").takeIf { it.isNotBlank() } ?: return null
        val title = obj.optString("title").takeIf { it.isNotBlank() } ?: name
        val relativeUrl = obj.optString("url")
        val size = obj.optLong("size", 0L)
        val modifiedAt = obj.optString("modifiedAt")

        val absUrl = if (relativeUrl.startsWith("http")) relativeUrl else BASE + relativeUrl
        val (artist, dateLabel) = parseTitleMeta(title)

        return MusicTrack(
            id = name,                            // 用文件名作为稳定 ID
            name = name,
            title = stripDateFromTitle(title),    // 列表里只展示歌曲名
            artist = artist,                      // 解析出的原唱
            dateLabel = dateLabel,                // 例如 "8月8"
            remoteUrl = absUrl,                   // ExoPlayer 真正拉取的地址
            coverUrl = defaultCoverUrl,           // 全站统一封面
            bytes = size,
            modifiedAtMs = parseIso8601(modifiedAt)
        )
    }

    private fun parseOneRecommendation(obj: JSONObject): AlbumRecommendation? {
        val coverRaw = obj.optString("coverUrl")
        val coverUrl = if (coverRaw.startsWith("http")) coverRaw else BASE + coverRaw
        return AlbumRecommendation(
            id = obj.optLong("id", 0L),
            kind = obj.optString("kind", "album"),
            title = obj.optString("title"),
            artist = obj.optString("artist"),
            coverUrl = coverUrl,
            qqMusicUrl = obj.optString("qqMusicUrl"),
            appleMusicUrl = obj.optString("appleMusicUrl"),
            neteaseUrl = obj.optString("neteaseUrl"),
            kugouUrl = obj.optString("kugouUrl"),
            spotifyUrl = obj.optString("spotifyUrl")
        )
    }

    /**
     * 从 "春日影 | 8月8 Cover MyGO!!!!!" 解析出 ("MyGO!!!!!", "8月8")。
     * 注意这一规则完全照搬站点后台 JS 的文件名规范。
     */
    private fun parseTitleMeta(rawTitle: String): Pair<String, String> {
        val coverIdx = rawTitle.lastIndexOf("Cover ")
        return if (coverIdx >= 0) {
            val artist = rawTitle.substring(coverIdx + "Cover ".length).trim()
            val left = rawTitle.substring(0, coverIdx).trim()
            val dateLabel = left.substringAfter('|', missingDelimiterValue = "").trim()
            artist to dateLabel
        } else {
            "四时小路 Komichi" to ""
        }
    }

    /** 把 "春日影 | 8月8 Cover MyGO!!!!!" 精炼成 "春日影" */
    private fun stripDateFromTitle(rawTitle: String): String {
        val idx = rawTitle.indexOf('|')
        return if (idx > 0) rawTitle.substring(0, idx).trim() else rawTitle
    }

    /** ISO8601 → 毫秒,容错 */
    private fun parseIso8601(text: String): Long {
        if (text.isBlank()) return 0L
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            fmt.parse(text)?.time ?: 0L
        } catch (_: Exception) {
            try {
                val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                fmt.parse(text)?.time ?: 0L
            } catch (_: Exception) { 0L }
        }
    }

    companion object {
        const val BASE = "https://komichi.live"
    }
}
