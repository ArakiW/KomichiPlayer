package live.komichi.player.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * 远程数据源 ——
 *
 * 5 个 CMS 数据源 (cover/clip/gallery/recommend/update) 的统一"在线拉取"层.
 * 策略: **komichi.live 优先 → B 站兜底**.
 *
 * ## komichi.live 端点协议
 * 站方 (komichi.live) 在 Web 上把数据整理成 JSON, 客户端 OkHttp 拉取 + 解析.
 * 端点 schema (跟现有 /api/music /api/recommendations 同样的风格):
 *
 * ### GET https://komichi.live/api/cover
 * ```json
 * {
 *   "version": 1,
 *   "updatedAt": "2026-08-20T21:00:00Z",
 *   "songs": [
 *     {
 *       "title": "丸ノ内サディスティック",
 *       "artist": "椎名林檎",
 *       "language": "Japanese",
 *       "publishedAt": "2026-08-16",
 *       "bilibiliBv": "BV16RuU6AEvc",
 *       "bilibiliTimestampSec": 6197,
 *       "bilibiliUrl": "https://www.bilibili.com/video/BV16RuU6AEvc?t=6197"
 *     }
 *   ]
 * }
 * ```
 *
 * ### GET https://komichi.live/api/clip
 * 跟 cover 协议一致, 字段相同 (`songs` 数组). 切片 = 直播切片 / 高光时刻.
 *
 * ### GET https://komichi.live/api/gallery
 * ```json
 * {
 *   "version": 1,
 *   "updatedAt": "...",
 *   "images": [
 *     {
 *       "url": "https://komichi-vup.com/api/gallery/images/gallery/bilibili/2026/08/1233082851546628101/1.webp",
 *       "year": 2026,
 *       "month": 8,
 *       "postId": "1233082851546628101",
 *       "seq": 1,
 *       "caption": null
 *     }
 *   ]
 * }
 * ```
 *
 * ### GET https://komichi.live/api/recommendations
 * 跟原 MusicRepository.fetchRecommendations() 一致:
 * ```json
 * { "recommendations": [ { "id": 2, "kind": "album", "title": "OK Computer", "artist": "Radiohead",
 *                         "coverUrl": "/api/recommendations/covers?file=...",
 *                         "qqMusicUrl": "...", "appleMusicUrl": "...", "neteaseUrl": "...",
 *                         "kugouUrl": "...", "spotifyUrl": "..." } ] }
 * ```
 *
 * ### GET https://komichi.live/api/updates
 * ```json
 * { "updates": [ { "date": "2026-08-20", "note": "切 Q 版表情包 + 边缘吸附" } ] }
 * ```
 *
 * ## B 站兜底
 * 任意 komichi.live 端点失败 (5xx/timeout/JSON 错误), 自动回退 B 站:
 *   - cover / clip:  B 站 UP 主投稿空间 (`x/space/wbi/arc/search`), 按关键字筛
 *   - gallery:       B 站 UP 主动态图 (复用 [BilibiliDynamicRepository] 的抓取)
 *   - recommend:     不回退 (专辑推荐需要人维护, B 站没有对应概念)
 *   - update:        不回退 (changelog 跟 app 发版绑定, B 站没有意义)
 *
 * ## 失败处理
 *   - komichi.live 5xx / timeout / JSON parse error → 走 B 站兜底
 *   - B 站也失败 → 返回空列表 (UI 保留 assets 兜底内容)
 *   - 静默吞错, 不弹 toast
 */
class RemoteContentRepository(private val context: Context) {

    private val tag = "RemoteContentRepo"

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val bilibili = BilibiliDynamicRepository()
    private val cache = ContentSnapshotCache(context)

    // ─────────────────────────────────────────────────────────────────────
    // 公开 API — 5 个数据源
    // ─────────────────────────────────────────────────────────────────────

    /**
     * 翻唱列表: komichi.live/api/cover → 失败回退 B 站 UP 主投稿搜"翻唱"
     *
     * @return 非空 list (解析失败时回退到 B 站; 都失败时返回空 list, UI 保留 assets 兜底)
     */
    suspend fun fetchCovers(): List<CoverSong> = withContext(Dispatchers.IO) {
        val fromSite = fetchCoverFromVup()
        if (fromSite.isNotEmpty()) return@withContext fromSite
        Log.w(tag, "fetchCovers: komichi-vup.com 失败, 回退 B 站搜索")
        bilibili.searchVideosByTag(keyword = "翻唱", limit = 60).also {
            if (it.isNotEmpty()) cache.write("covers.json", encodeCoverList(it))
        }
    }

    /**
     * 切片列表: komichi.live/api/clip → 失败回退 B 站 UP 主投稿搜"切片"
     */
    suspend fun fetchClips(): List<CoverSong> = withContext(Dispatchers.IO) {
        val fromSite = fetchClipsFromTopic()
        if (fromSite.isNotEmpty()) return@withContext fromSite
        Log.w(tag, "fetchClips: B 站话题失败, 回退 UP 主投稿搜索")
        bilibili.searchVideosByTag(keyword = "切片", limit = 60).also {
            if (it.isNotEmpty()) cache.write("clips.json", encodeCoverList(it))
        }
    }

    /**
     * 画廊 (二创图): komichi.live/api/gallery → 失败回退 B 站 UP 主动态图
     */
    suspend fun fetchGallery(): List<GalleryImage> = withContext(Dispatchers.IO) {
        val fromSite = fetchGalleryFromKomichi()
        if (fromSite.isNotEmpty()) return@withContext fromSite
        Log.w(tag, "fetchGallery: komichi.live 失败, 回退 B 站动态图")
        bilibili.fetchLatestImages(limit = 60).also {
            if (it.isNotEmpty()) cache.write("gallery.json", encodeGalleryList(it))
        }
    }

    /**
     * 推荐专辑: 只走 komichi.live (无 B 站兜底). 失败时返回空 list, UI 保留 assets.
     */
    suspend fun fetchRecommends(): List<AlbumRecommendation> = withContext(Dispatchers.IO) {
        fetchRecommendsFromKomichi().also {
            if (it.isNotEmpty()) cache.write("recommendations.json", encodeRecommendList(it))
        }
    }

    /**
     * 更新日志: 只走 komichi.live (无 B 站兜底). 失败时返回空 list, UI 保留 assets.
     */
    suspend fun fetchUpdates(): List<UpdateEntry> = withContext(Dispatchers.IO) {
        fetchUpdatesFromKomichi().also {
            if (it.isNotEmpty()) cache.write("updates.json", encodeUpdateList(it))
        }
    }

    fun loadCachedCovers(): List<CoverSong> = decodeCoverList(cache.read("covers.json"))
    fun loadCachedClips(): List<CoverSong> = decodeCoverList(cache.read("clips.json"))
    fun loadCachedGallery(): List<GalleryImage> = decodeGalleryList(cache.read("gallery.json"))
    fun loadCachedRecommends(): List<AlbumRecommendation> = decodeRecommendList(cache.read("recommendations.json"))
    fun loadCachedUpdates(): List<UpdateEntry> = decodeUpdateList(cache.read("updates.json"))

    // ─────────────────────────────────────────────────────────────────────
    // komichi.live 端点 ——
    // ─────────────────────────────────────────────────────────────────────

    /** Parse the Next.js RSC payload currently embedded in komichi-vup.com/sings. */
    private fun fetchCoverFromVup(): List<CoverSong> = runCatching {
        val body = httpGet("$VUP_BASE/sings", accept = "text/html") ?: return@runCatching emptyList()
        // Next.js may split one JSON value across many self.__next_f.push script tags.
        // Decode every pushed JS string and join them before locating the songs array.
        val rsc = Regex("""self\.__next_f\.push\(\[1,("(?:\\.|[^"\\])*")\]\)""")
            .findAll(body)
            .joinToString(separator = "") { match ->
                JSONArray("[${match.groupValues[1]}]").getString(0)
            }
        val marker = "\"songs\":"
        val markerAt = rsc.indexOf(marker)
        if (markerAt < 0) return@runCatching emptyList()
        val start = rsc.indexOf('[', markerAt + marker.length)
        if (start < 0) return@runCatching emptyList()
        var depth = 0
        var end = -1
        var inString = false
        var escaped = false
        for (i in start until rsc.length) {
            val c = rsc[i]
            if (inString) {
                if (escaped) escaped = false
                else if (c == '\\') escaped = true
                else if (c == '"') inString = false
            } else {
                when (c) {
                    '"' -> inString = true
                    '[' -> depth++
                    ']' -> if (--depth == 0) { end = i; break }
                }
            }
        }
        if (end <= start) return@runCatching emptyList()
        val arr = JSONArray(rsc.substring(start, end + 1))
        val result = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val rawUrl = o.optString("bilibiliUrl")
                val bv = Regex("BV[0-9A-Za-z]+").find(rawUrl)?.value.orEmpty()
                if (bv.isBlank()) continue
                val seconds = Regex("[?&]t=(\\d+)").find(rawUrl)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                val dateDigits = Regex("\\((20\\d{6})\\)").find(o.optString("title"))?.groupValues?.get(1)
                val published = dateDigits?.let { "${it.substring(0, 4)}-${it.substring(4, 6)}-${it.substring(6, 8)}" }.orEmpty()
                add(CoverSong(
                    title = o.optString("title"),
                    artist = o.optString("artist"),
                    language = o.optString("language"),
                    publishedAt = published,
                    bilibiliBv = bv,
                    bilibiliTimestampSec = seconds,
                    bilibiliUrl = "https://www.bilibili.com/video/$bv" + if (seconds > 0) "?t=$seconds" else ""
                ))
            }
        }
        if (result.isNotEmpty()) cache.write("covers.json", encodeCoverList(result))
        result
    }.onFailure { Log.w(tag, "parse vup sings failed", it) }.getOrDefault(emptyList())

    /** Bilibili topic 1345550 is the maintained public clip feed. */
    private fun fetchClipsFromTopic(): List<CoverSong> = runCatching {
        val out = LinkedHashMap<String, CoverSong>()
        var offset = ""
        repeat(4) {
            val offsetPart = if (offset.isBlank()) "" else "&offset=" +
                URLEncoder.encode(offset, StandardCharsets.UTF_8.toString())
            val url = "$BILI_TOPIC_API?topic_id=$BILI_TOPIC_ID&sort_by=0&page_size=20&source=Web$offsetPart"
            val body = httpGet(url) ?: return@repeat
            val root = JSONObject(body)
            if (root.optInt("code") != 0) return@repeat
            val list = root.optJSONObject("data")?.optJSONObject("topic_card_list") ?: return@repeat
            val items = list.optJSONArray("items") ?: return@repeat
            for (i in 0 until items.length()) {
                val card = items.optJSONObject(i)?.optJSONObject("dynamic_card_item") ?: continue
                val archive = card.optJSONObject("modules")?.optJSONObject("module_dynamic")
                    ?.optJSONObject("major")?.optJSONObject("archive") ?: continue
                val bv = archive.optString("bvid")
                if (bv.isBlank()) continue
                val author = card.optJSONObject("modules")?.optJSONObject("module_author")
                val ts = author?.optLong("pub_ts", 0L) ?: 0L
                val date = if (ts > 0) java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                    .format(java.util.Date(ts * 1000L)) else ""
                out[bv] = CoverSong(
                    title = archive.optString("title"),
                    artist = author?.optString("name").orEmpty(),
                    language = "Chinese",
                    publishedAt = date,
                    bilibiliBv = bv,
                    bilibiliTimestampSec = 0,
                    bilibiliUrl = "https://www.bilibili.com/video/$bv"
                )
            }
            if (!list.optBoolean("has_more")) return@repeat
            offset = list.optString("offset")
            if (offset.isBlank()) return@repeat
        }
        out.values.toList().also { if (it.isNotEmpty()) cache.write("clips.json", encodeCoverList(it)) }
    }.onFailure { Log.w(tag, "parse Bilibili topic failed", it) }.getOrDefault(emptyList())

    private fun fetchGalleryFromKomichi(): List<GalleryImage> = runCatching {
        val body = httpGet("$KOMICHI_BASE/api/gallery") ?: return@runCatching emptyList()
        val root = JSONObject(body)
        val arr = root.optJSONArray("images") ?: return@runCatching emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                parseOneGalleryJson(arr.getJSONObject(i))?.let(::add)
            }
        }
    }.getOrElse { emptyList() }

    private fun fetchRecommendsFromKomichi(): List<AlbumRecommendation> = runCatching {
        val body = httpGet("$KOMICHI_BASE/api/recommendations") ?: return@runCatching emptyList()
        val root = JSONObject(body)
        val arr = root.optJSONArray("recommendations") ?: return@runCatching emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                parseOneRecommend(arr.getJSONObject(i))?.let(::add)
            }
        }
    }.getOrElse { emptyList() }

    private fun fetchUpdatesFromKomichi(): List<UpdateEntry> = runCatching {
        val body = httpGet("$KOMICHI_BASE/api/updates") ?: return@runCatching emptyList()
        val root = JSONObject(body)
        val arr = root.optJSONArray("updates") ?: return@runCatching emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(UpdateEntry(date = o.optString("date"), note = o.optString("note")))
            }
        }
    }.getOrElse { emptyList() }

    // ─────────────────────────────────────────────────────────────────────
    // JSON 解析器 ——
    // ─────────────────────────────────────────────────────────────────────

    private fun parseCoverArray(arr: JSONArray): List<CoverSong> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val bv = o.optString("bilibiliBv")
            val url = o.optString("bilibiliUrl").ifBlank {
                if (bv.isNotBlank()) "https://www.bilibili.com/video/$bv" else ""
            }
            add(
                CoverSong(
                    title = o.optString("title"),
                    artist = o.optString("artist"),
                    language = o.optString("language", "Chinese"),
                    publishedAt = o.optString("publishedAt"),
                    bilibiliBv = bv,
                    bilibiliTimestampSec = o.optInt("bilibiliTimestampSec", 0),
                    bilibiliUrl = url
                )
            )
        }
    }

    private fun parseOneGalleryJson(o: JSONObject): GalleryImage? {
        val url = o.optString("url").takeIf { it.isNotBlank() } ?: return null
        return GalleryImage(
            url = url,
            year = o.optInt("year"),
            month = o.optInt("month"),
            postId = o.optString("postId"),
            seq = o.optInt("seq", 1),
            caption = if (o.isNull("caption")) null else o.optString("caption")
        )
    }

    private fun parseOneRecommend(o: JSONObject): AlbumRecommendation? {
        val coverRaw = o.optString("coverUrl")
        val coverUrl = if (coverRaw.startsWith("http")) coverRaw else KOMICHI_BASE + coverRaw
        return AlbumRecommendation(
            id = o.optLong("id", 0L),
            kind = o.optString("kind"),
            title = o.optString("title"),
            artist = o.optString("artist"),
            coverUrl = coverUrl,
            qqMusicUrl = o.optString("qqMusicUrl"),
            appleMusicUrl = o.optString("appleMusicUrl"),
            neteaseUrl = o.optString("neteaseUrl"),
            kugouUrl = o.optString("kugouUrl"),
            spotifyUrl = o.optString("spotifyUrl")
        )
    }

    // ─────────────────────────────────────────────────────────────────────
    // HTTP 工具 ——
    // ─────────────────────────────────────────────────────────────────────

    private fun httpGet(url: String, accept: String = "application/json"): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "KomichiAndroidPlayer/1.0")
            .header("Accept", accept)
            .header("Referer", "https://www.bilibili.com/v/topic/detail/?topic_id=$BILI_TOPIC_ID")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                Log.w(tag, "http $url -> ${resp.code}")
                return@runCatching null
            }
            resp.body?.string()
        }
    }.getOrNull()

    private fun encodeCoverList(items: List<CoverSong>) = JSONObject().put("songs", JSONArray().apply {
        items.forEach { s -> put(JSONObject().apply {
            put("title", s.title); put("artist", s.artist); put("language", s.language)
            put("publishedAt", s.publishedAt); put("bilibiliBv", s.bilibiliBv)
            put("bilibiliTimestampSec", s.bilibiliTimestampSec); put("bilibiliUrl", s.bilibiliUrl)
        }) }
    }).toString()

    private fun decodeCoverList(raw: String?): List<CoverSong> = runCatching {
        parseCoverArray(JSONObject(raw ?: return emptyList()).optJSONArray("songs") ?: JSONArray())
    }.getOrDefault(emptyList())

    private fun encodeGalleryList(items: List<GalleryImage>) = JSONObject().put("images", JSONArray().apply {
        items.forEach { g -> put(JSONObject().apply {
            put("url", g.url); put("year", g.year); put("month", g.month); put("postId", g.postId)
            put("seq", g.seq); put("caption", g.caption)
        }) }
    }).toString()
    private fun decodeGalleryList(raw: String?): List<GalleryImage> = runCatching {
        val a = JSONObject(raw ?: return emptyList()).optJSONArray("images") ?: JSONArray()
        buildList { for (i in 0 until a.length()) parseOneGalleryJson(a.getJSONObject(i))?.let(::add) }
    }.getOrDefault(emptyList())

    private fun encodeRecommendList(items: List<AlbumRecommendation>) = JSONObject().put("recommendations", JSONArray().apply {
        items.forEach { r -> put(JSONObject().apply {
            put("id", r.id); put("kind", r.kind); put("title", r.title); put("artist", r.artist)
            put("coverUrl", r.coverUrl); put("qqMusicUrl", r.qqMusicUrl); put("appleMusicUrl", r.appleMusicUrl)
            put("neteaseUrl", r.neteaseUrl); put("kugouUrl", r.kugouUrl); put("spotifyUrl", r.spotifyUrl)
        }) }
    }).toString()
    private fun decodeRecommendList(raw: String?): List<AlbumRecommendation> = runCatching {
        val a = JSONObject(raw ?: return emptyList()).optJSONArray("recommendations") ?: JSONArray()
        buildList { for (i in 0 until a.length()) parseOneRecommend(a.getJSONObject(i))?.let(::add) }
    }.getOrDefault(emptyList())

    private fun encodeUpdateList(items: List<UpdateEntry>) = JSONObject().put("updates", JSONArray().apply {
        items.forEach { put(JSONObject().put("date", it.date).put("note", it.note)) }
    }).toString()
    private fun decodeUpdateList(raw: String?): List<UpdateEntry> = runCatching {
        val a = JSONObject(raw ?: return emptyList()).optJSONArray("updates") ?: JSONArray()
        buildList { for (i in 0 until a.length()) a.optJSONObject(i)?.let { add(UpdateEntry(it.optString("date"), it.optString("note"))) } }
    }.getOrDefault(emptyList())

    companion object {
        /** komichi.live 站点根 (跟 MusicRepository.BASE 保持一致) */
        const val KOMICHI_BASE = "https://komichi.live"
        const val VUP_BASE = "https://komichi-vup.com"
        const val BILI_TOPIC_ID = "1345550"
        const val BILI_TOPIC_API = "https://api.bilibili.com/x/polymer/web-dynamic/v1/feed/topic"
    }
}
