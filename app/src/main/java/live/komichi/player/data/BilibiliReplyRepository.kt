package live.komichi.player.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 拉 B 站动态下的回复.
 *
 * 公开 API (无需 cookie, 但可能风控):
 *   GET https://api.bilibili.com/x/v2/reply?type=11&oid={dynamic_id}&sort=2&ps=20
 *
 * 失败 → 返回空 (replies=[], totalCount=0), 静默.
 */
class BilibiliReplyRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", UA)
                .header("Referer", "https://t.bilibili.com/")
                .build()
            chain.proceed(req)
        }
        .build()
) {

    /** 拉某条动态的回复 + 总数. 默认按热度 (sort=2) */
    suspend fun fetchReplies(oid: String, sort: Int = 2, ps: Int = 20): ReplyFetchResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "$BASE_URL?type=11&oid=$oid&sort=$sort&ps=$ps"
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        Log.w(TAG, "fetchReplies: http ${resp.code} (oid=$oid)")
                        return@withContext ReplyFetchResult(emptyList(), 0)
                    }
                    val body = resp.body?.string() ?: return@withContext ReplyFetchResult(emptyList(), 0)
                    parseResponse(body, oid)
                }
            }.onFailure { Log.w(TAG, "fetchReplies failed oid=$oid", it) }
                .getOrDefault(ReplyFetchResult(emptyList(), 0))
        }

    private fun parseResponse(raw: String, oid: String): ReplyFetchResult {
        val root = JSONObject(raw)
        if (root.optInt("code") != 0) {
            Log.w(TAG, "parseResponse: code=${root.optInt("code")} oid=$oid msg=${root.optString("message")}")
            return ReplyFetchResult(emptyList(), 0)
        }
        val data = root.optJSONObject("data") ?: return ReplyFetchResult(emptyList(), 0)
        val page = data.optJSONObject("page")
        val totalCount = page?.optInt("count", 0) ?: 0
        val replies = data.optJSONArray("replies") ?: return ReplyFetchResult(emptyList(), totalCount)
        val items = (0 until replies.length()).mapNotNull { i ->
            val r = replies.optJSONObject(i) ?: return@mapNotNull null
            val member = r.optJSONObject("member")
            val content = r.optJSONObject("content")
            val rpid = r.optLong("rpid", 0L)
            if (rpid == 0L) return@mapNotNull null
            ReplyItem(
                rpid = rpid,
                oid = oid,
                mid = member?.optLong("mid", 0L) ?: 0L,
                uname = member?.optString("uname").orEmpty(),
                avatar = member?.optString("avatar").orEmpty(),
                message = stripHtml(content?.optString("message").orEmpty()),
                timestamp = (r.optLong("ctime", System.currentTimeMillis() / 1000)) * 1000L,
                like = r.optInt("like", 0),
                url = "https://t.bilibili.com/$oid"
            )
        }
        return ReplyFetchResult(items, totalCount)
    }

    private fun stripHtml(s: String): String =
        s.replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .trim()

    companion object {
        private const val TAG = "BiliReply"
        private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
        private const val BASE_URL = "https://api.bilibili.com/x/v2/reply"
    }
}

/** 回复拉取结果: 该页回复列表 + 总回复数 (用于和上次比对) */
data class ReplyFetchResult(val replies: List<ReplyItem>, val totalCount: Int)
