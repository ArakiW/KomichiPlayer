package live.komichi.player.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import live.komichi.player.data.AppPreferences
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
class BilibiliDynamicRepository {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", UA)
                .header("Referer", "https://space.bilibili.com/$MID/dynamic")
                .apply {
                    // SESSDATA 来自 prefs (用户在设置里手动填)
                    val sess = AppPreferences.sBilibiliSessdata
                    if (sess.isNotBlank()) {
                        header("Cookie", "SESSDATA=$sess")
                    }
                }
                .build()
            chain.proceed(req)
        }
        .build()

    /**
     * 拉 UP 主最新 [countLimit] 条动态.
     *
     * 新接口: https://api.bilibili.com/x/polymer/web-dynamic/v1/feed/space
     * 未登录 + 无风控参数 → 412. 必须带 SESSDATA (登录态).
     *
     * @return 解析后的列表; 失败返回空列表 (静默)
     */
    suspend fun fetchLatest(countLimit: Int = 20): List<DynamicItem> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$BASE_URL" +
                "?host_mid=$MID" +
                "&offset=" +
                "&timezone_offset=-480" +
                "&platform=web" +
                "&web_location=333.1387" +
                "&features=itemOpusStyle,listOnlyfans,opusBigCover,onlyfansVote,forwardListHidden,decorationCard,commentsNewVersion,onlyfansAssetsV2,ugcDelete,onlyfansQaCard"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "fetchLatest: http ${resp.code}")
                    return@withContext emptyList<DynamicItem>()
                }
                val body = resp.body?.string() ?: return@withContext emptyList<DynamicItem>()
                parseResponse(body, countLimit)
            }
        }.onFailure { Log.w(TAG, "fetchLatest failed", it) }
            .getOrDefault(emptyList())
    }

    private fun parseResponse(raw: String, countLimit: Int): List<DynamicItem> {
        val root = JSONObject(raw)
        if (root.optInt("code") != 0) {
            Log.w(TAG, "parseResponse: code=${root.optInt("code")} msg=${root.optString("message")}")
            return emptyList()
        }
        val data = root.optJSONObject("data") ?: return emptyList()
        val items = data.optJSONArray("items") ?: return emptyList()
        val result = ArrayList<DynamicItem>(minOf(items.length(), countLimit))
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val parsed = parseOneItem(item) ?: continue
            result += parsed
            if (result.size >= countLimit) break
        }
        return result
    }

    private fun parseOneItem(item: JSONObject): DynamicItem? {
        val id = item.optString("id_str").ifBlank {
            return null
        }
        val modules = item.optJSONObject("modules") ?: return null
        val author = modules.optJSONObject("module_author") ?: return null
        val dynamic = modules.optJSONObject("module_dynamic") ?: return null

        val mid = author.optLong("mid", MID)
        val timestamp = author.optLong("pub_ts", 0L) * 1000L
        if (timestamp <= 0L) return null

        val rawType = item.optString("type", "DYNAMIC_TYPE_NONE")
        val (type, text, images, bvid) = extractMajor(dynamic, rawType)

        val liveId = when (rawType) {
            "DYNAMIC_TYPE_LIVE", "DYNAMIC_TYPE_LIVE_RCMD" -> extractLiveRoomId(dynamic)
            else -> null
        }
        val url = when {
            bvid.isNotBlank() -> "https://www.bilibili.com/video/$bvid"
            liveId != null -> "https://live.bilibili.com/$liveId"
            else -> "https://t.bilibili.com/$id"
        }

        return DynamicItem(
            id = id,
            mid = mid,
            type = type,
            text = text,
            images = images,
            videoUrl = if (bvid.isNotBlank()) "https://www.bilibili.com/video/$bvid" else null,
            timestamp = timestamp,
            url = url
        )
    }

    /**
     * 从 modules.module_dynamic 提取 (type, text, imageUrls, bvid).
     * 不同 dynamic type 的 major 结构不同, 这里覆盖常见几种.
     */
    private fun extractMajor(dyn: JSONObject, type: String): Quadruple<String, String, List<String>, String> {
        val desc = dyn.optJSONObject("desc") ?: JSONObject()
        val text = desc.optString("text", "").trim()
        val major = dyn.optJSONObject("major") ?: JSONObject()
        var images = emptyList<String>()
        var bvid = ""
        var outType = "text"
        when (type) {
            "DYNAMIC_TYPE_AV" -> {
                outType = "video"
                val arch = major.optJSONObject("archive")
                if (arch != null) {
                    bvid = arch.optString("bvid", "")
                    val extraText = arch.optString("title", "").trim()
                    val combined = if (extraText.isNotEmpty() && text.isNotEmpty()) "$text\n$extraText" else text.ifEmpty { extraText }
                    return Quadruple(outType, combined, images, bvid)
                }
            }
            "DYNAMIC_TYPE_DRAW" -> {
                outType = "picture"
                val draw = major.optJSONObject("draw")
                if (draw != null) {
                    val arr = draw.optJSONArray("items")
                    if (arr != null) {
                        images = (0 until arr.length()).mapNotNull { idx ->
                            val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                            o.optString("src").ifBlank { null }
                        }
                    }
                }
            }
            "DYNAMIC_TYPE_ARTICLE" -> {
                outType = "article"
                val art = major.optJSONObject("article")
                if (art != null) {
                    val extra = art.optString("title", "").trim()
                    val combined = if (extra.isNotEmpty() && text.isNotEmpty()) "$text\n$extra" else text.ifEmpty { extra }
                    return Quadruple(outType, combined, images, bvid)
                }
            }
            "DYNAMIC_TYPE_LIVE", "DYNAMIC_TYPE_LIVE_RCMD" -> {
                outType = "live"
                return Quadruple(outType, text, images, bvid)
            }
            "DYNAMIC_TYPE_FORWARD" -> {
                outType = "share"
                return Quadruple(outType, text, images, bvid)
            }
        }
        return Quadruple(outType, text, images, bvid)
    }

    private fun extractLiveRoomId(dyn: JSONObject): Long? {
        val major = dyn.optJSONObject("major") ?: return null
        val liveRcmd = major.optJSONObject("live_rcmd") ?: return null
        val content = liveRcmd.optJSONObject("content") ?: return null
        if (!content.isNull("live_room_id")) return content.optLong("live_room_id")
        return liveRcmd.optLong("live_room_id", 0L).takeIf { it > 0 }
    }

    /** 临时 4 元组 (替代 Pair x2) */
    private data class Quadruple<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    /**
     * 兜底: 拉 UP 主最新投稿 (B 站 `x/space/arc/search`, 旧版无需 wbi 签名, 游客可访问).
     *
     * 用途: komichi.live 端点失败时, 用最新 30 条投稿当 cover/clip 列表.
     * 限制: 没办法按 tag 筛 (新接口要 wbi_sign), 所以 cover/clip 共用这一份.
     */
    suspend fun searchVideosByTag(keyword: String, limit: Int): List<live.komichi.player.data.CoverSong> =
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val url = "https://api.bilibili.com/x/space/arc/search" +
                    "?mid=$MID" +
                    "&pn=1" +
                    "&ps=$limit" +
                    "&order=pubdate" +
                    "&tid=0" +
                    "&keyword=$keyword"
                val req = okhttp3.Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext emptyList()
                    val body = resp.body?.string() ?: return@withContext emptyList()
                    parseSpaceSearch(body, keyword, limit)
                }
            }.onFailure { android.util.Log.w(TAG, "searchVideosByTag($keyword) failed", it) }
                .getOrDefault(emptyList())
        }

    private fun parseSpaceSearch(raw: String, keyword: String, limit: Int): List<live.komichi.player.data.CoverSong> {
        val root = org.json.JSONObject(raw)
        if (root.optInt("code") != 0) return emptyList()
        val data = root.optJSONObject("data") ?: return emptyList()
        val list = data.optJSONObject("list") ?: return emptyList()
        val vlist = list.optJSONArray("vlist") ?: return emptyList()
        val out = ArrayList<live.komichi.player.data.CoverSong>(minOf(vlist.length(), limit))
        for (i in 0 until vlist.length()) {
            val v = vlist.optJSONObject(i) ?: continue
            val title = v.optString("title").ifBlank { continue }
            val bvid = v.optString("bvid").ifBlank { continue }
            val author = v.optString("author").ifBlank { "四时小路" }
            val created = v.optLong("created", 0L) * 1000L
            val dateLabel = if (created > 0) {
                val df = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                df.format(java.util.Date(created))
            } else ""
            out += live.komichi.player.data.CoverSong(
                title = title,
                artist = author,
                language = "Chinese",
                publishedAt = dateLabel,
                bilibiliBv = bvid,
                bilibiliTimestampSec = 0,
                bilibiliUrl = "https://www.bilibili.com/video/$bvid"
            )
            if (out.size >= limit) break
        }
        android.util.Log.i(TAG, "parseSpaceSearch($keyword): ${out.size} vlist (of ${vlist.length()})")
        return out
    }

    /**
     * 兜底: 拉 UP 主动态图 (图集动态 + 视频封面图).
     *
     * 复用 [fetchLatest] 拿到的 DynamicItem 列表, 把 type=picture 的图聚合,
     * 加上 type=video 的封面图, 拼成 [GalleryImage] 列表.
     */
    suspend fun fetchLatestImages(limit: Int): List<live.komichi.player.data.GalleryImage> =
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val items = fetchLatest(countLimit = 30)
                val out = ArrayList<live.komichi.player.data.GalleryImage>()
                for (it in items) {
                    if (out.size >= limit) break
                    val ts = it.timestamp
                    val cal = java.util.Calendar.getInstance().apply { timeInMillis = ts }
                    val year = cal.get(java.util.Calendar.YEAR)
                    val month = cal.get(java.util.Calendar.MONTH) + 1
                    it.images.forEachIndexed { idx, url ->
                        if (out.size >= limit) return@forEachIndexed
                        out += live.komichi.player.data.GalleryImage(
                            url = url,
                            year = year,
                            month = month,
                            postId = it.id,
                            seq = idx + 1,
                            caption = null
                        )
                    }
                }
                out
            }.onFailure { android.util.Log.w(TAG, "fetchLatestImages failed", it) }
                .getOrDefault(emptyList())
        }

    companion object {
        private const val TAG = "BiliDynamic"
        private const val MID = 1512246445L       // 四时小路
        private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
        private const val BASE_URL = "https://api.bilibili.com/x/polymer/web-dynamic/v1/feed/space"
    }
}
