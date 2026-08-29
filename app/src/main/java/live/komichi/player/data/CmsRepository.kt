package live.komichi.player.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

/**
 * 加载小路在多个公开站点的 "内容层" 数据:
 *   - profile.json (komichi.cn + moegirl + komichi-vup 整合)
 *   - gallery.json (komichi-vup.com /en/gallery 二创图列表)
 *   - sings.json   (komichi-vup.com /en/sings 翻唱歌曲列表)
 *   - updates.json (changelog)
 *
 * 设计取舍:
 *   - 上述站点都没有标准化的 JSON API, 离线 asset 是主路径
 *   - 这里提供 "加载 + 解析" 的纯函数, 视图层只关心结果
 *   - 解析失败时一律返回 empty + 异常日志, 不抛给 UI
 */
class CmsRepository(private val context: Context) {

    /** 读取角色档案 (offline-first) */
    suspend fun loadProfile(): KomichiProfile = withContext(Dispatchers.IO) {
        runCatching {
            val raw = readAsset("profile.json")
            parseProfile(raw)
        }.getOrElse { fallbackProfile() }
    }

    /** 读取画廊 (offline-first) */
    suspend fun loadGalleryImages(): List<GalleryImage> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = readAsset("gallery.json")
            val arr = JSONObject(raw).optJSONArray("images") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    parseOneGalleryImage(arr.getJSONObject(i))?.let(::add)
                }
            }
        }.getOrElse { emptyList() }
    }

    /** 读取翻唱曲列表 */
    suspend fun loadCoverSongs(): List<CoverSong> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = readAsset("sings.json")
            val arr = JSONObject(raw).optJSONArray("songs") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    parseOneCoverSong(arr.getJSONObject(i))?.let(::add)
                }
            }
        }.getOrElse { emptyList() }
    }

    /** 读取 changelog */
    suspend fun loadUpdates(): List<UpdateEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = readAsset("updates.json")
            val arr = JSONObject(raw).optJSONArray("log") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(UpdateEntry(date = o.optString("date"), note = o.optString("note")))
                }
            }
        }.getOrElse { emptyList() }
    }

    /** 读 recommendations.json 兜底 (从 MusicRepository 接管) */
    suspend fun loadRecommendationsFallback(): List<AlbumRecommendation> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = readAsset("recommendations.json")
            val arr = JSONObject(raw).optJSONArray("recommendations") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val coverRaw = o.optString("coverUrl")
                    val coverUrl = if (coverRaw.startsWith("http")) coverRaw else "https://komichi.live$coverRaw"
                    add(AlbumRecommendation(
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
                    ))
                }
            }
        }.getOrElse { emptyList() }
    }

    // ——————— IO helpers ———————

    private fun readAsset(name: String): String {
        context.assets.open(name).use { input ->
            BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).use { br ->
                return br.readText()
            }
        }
    }

    // ——————— Parsers ———————

    private fun parseProfile(raw: String): KomichiProfile {
        val r = JSONObject(raw)
        val iden = r.optJSONObject("identity")
        val arch = r.optJSONObject("archetype")
        val facts = r.optJSONObject("facts")
        val music = r.optJSONObject("music")
        val notes = r.optJSONObject("characterNotes")
        val sched = r.optJSONObject("schedule")
        val social = r.optJSONObject("social")
        val img = r.optJSONObject("images")
        val colors = r.optJSONObject("themeColors")
        val wc = r.optJSONObject("worldClock")
        val achievements = r.optJSONArray("achievements")?.let { ja ->
            (0 until ja.length()).map {
                val o = ja.getJSONObject(it)
                Achievement(date = o.optString("date"), note = o.optString("note"))
            }
        } ?: emptyList()
        return KomichiProfile(
            heroSloganCn = arch?.optString("sloganCn").orEmpty(),
            catchphraseCn = arch?.optString("catchphraseCn").orEmpty(),
            conceptCn = arch?.optString("concept").orEmpty(),
            birthday = facts?.optString("birthday").orEmpty(),
            zodiac = facts?.optString("zodiac").orEmpty(),
            height = facts?.optString("height").orEmpty(),
            age = facts?.optString("age").orEmpty(),
            fanName = facts?.optString("fanName").orEmpty(),
            xiaoLuDay = facts?.optString("xiaoLuDay").orEmpty(),
            supportColorHex = iden?.optString("supportColor").orEmpty(),
            bilibiliSpaceUrl = iden?.optString("bilibiliSpace").orEmpty(),
            bilibiliLiveUrl = iden?.optString("bilibiliLiveRoom").orEmpty(),
            bilibiliTopicUrl = iden?.optString("biliTopic").orEmpty(),
            moegirlUrl = social?.optString("moegirl").orEmpty(),
            komichiCnUrl = social?.optString("site2").orEmpty(),
            komichiVupUrl = social?.optString("site3").orEmpty(),
            live2dModeler = iden?.optString("live2dModeler").orEmpty(),
            debut = arch?.optString("debut").orEmpty(),
            firstActivity = arch?.optString("firstActivity").orEmpty(),
            weeklyLive = sched?.optString("weeklyLive").orEmpty(),
            topImageUrl = img?.optString("moegirlTop").orEmpty(),
            avatarImageUrl = img?.optString("moegirlAvatar").orEmpty(),
            characterImageUrl = img?.optString("komichiCnCharacter").orEmpty(),
            characterSignImageUrl = img?.optString("moegirlFullBodySign").orEmpty(),
            noteHairDeco = notes?.optString("hairDeco").orEmpty(),
            noteBeautyMark = notes?.optString("beautyMark").orEmpty(),
            noteScarf = notes?.optString("scarf").orEmpty(),
            noteNecklace = notes?.optString("necklace").orEmpty(),
            noteWeapon = notes?.optString("weapon").orEmpty(),
            noteUniform = notes?.optString("uniform").orEmpty(),
            achievements = achievements,
            favoriteArtists = jsonArrayToStrings(music?.optJSONArray("favoriteArtists")),
            recentlyLikes = jsonArrayToStrings(music?.optJSONArray("recentlyLikes")),
            moePoints = jsonArrayToStrings(r.optJSONArray("moePoints")),
            favoriteItems = jsonArrayToStrings(notes?.optJSONArray("favoriteItems")),
            samePeriod = jsonArrayToStrings(r.optJSONArray("samePeriod")),
            favoriteVTuber = jsonArrayToStrings(r.optJSONArray("favoriteVTuber")),
            themeColorPrimaryHex = colors?.optString("siteHeroRed").orEmpty(),
            themeColorSecondaryHex = colors?.optString("siteSubBlue").orEmpty(),
            themeColorSupportHex = colors?.optString("supportRed").orEmpty(),
            themeColorSite1Hex = colors?.optString("komichiCnInk").orEmpty(),
            worldClockCities = jsonArrayToStrings(wc?.optJSONArray("cities")),
            site1 = social?.optString("site1").orEmpty(),
            site2 = social?.optString("site2").orEmpty(),
            site3 = social?.optString("site3").orEmpty(),
            roleCn = arch?.optString("roleCn").orEmpty(),
            subRoleCn = arch?.optString("subRoleCn").orEmpty(),
        )
    }

    private fun parseOneGalleryImage(o: JSONObject): GalleryImage? = runCatching {
        GalleryImage(
            url = o.optString("url"),
            year = o.optInt("year"),
            month = o.optInt("month"),
            postId = o.optString("pid"),
            seq = o.optInt("seq"),
            caption = o.optString("caption").takeIf { it.isNotBlank() }
        )
    }.getOrNull()

    private fun parseOneCoverSong(o: JSONObject): CoverSong? = runCatching {
        CoverSong(
            title = o.optString("title"),
            artist = o.optString("artist"),
            language = o.optString("language"),
            publishedAt = o.optString("publishedAt"),
            bilibiliBv = o.optString("bilibiliBv"),
            bilibiliTimestampSec = o.optInt("bilibiliTimestampSec"),
            bilibiliUrl = o.optString("bilibiliUrl")
        )
    }.getOrNull()

    private fun jsonArrayToStrings(ja: JSONArray?): List<String> {
        if (ja == null) return emptyList()
        return (0 until ja.length()).mapNotNull {
            val v = ja.optString(it, "")
            if (v.isNotBlank()) v else null
        }
    }

    /**
     * 解析失败时的最后兜底 — 给到一份 "都市传说系 虚拟主播" 的最小可显示信息.
     * 这样 UI 不会因为某个 asset 损坏就崩溃.
     */
    private fun fallbackProfile(): KomichiProfile = KomichiProfile(
        heroSloganCn = "凌晨四点，夜晚的十字路口。",
        catchphraseCn = "诞生于人类想要闪闪发光的欲望，于十字路口徘徊的四时小路登场！",
        conceptCn = "",
        birthday = "1月31日",
        zodiac = "水瓶座",
        height = "160 cm",
        age = "永远的18岁",
        fanName = "小路泥",
        xiaoLuDay = "4月16日",
        supportColorHex = "#FF2231",
        bilibiliSpaceUrl = "https://space.bilibili.com/1512246445",
        bilibiliLiveUrl = "https://live.bilibili.com/1700301235",
        bilibiliTopicUrl = "https://www.bilibili.com/v/topic/detail?topic_id=1345550",
        moegirlUrl = "https://zh.moegirl.org.cn/%E5%9B%9B%E6%97%B6%E5%B0%8F%E8%B7%AF",
        komichiCnUrl = "https://komichi.cn/",
        komichiVupUrl = "https://komichi-vup.com/",
        live2dModeler = "天雨Rainfall",
        debut = "2026-08-07",
        firstActivity = "2026-08-05",
        weeklyLive = "周一早 8:00 开播音乐电台",
        topImageUrl = "https://komichi.live/komichi-violet-collage-v2.png",
        avatarImageUrl = "",
        characterImageUrl = "",
        characterSignImageUrl = "",
        noteHairDeco = "是路牌 (hair accessory shaped like a road sign)",
        noteBeautyMark = "(:)",
        noteScarf = "红色围巾",
        noteNecklace = "是红绿灯",
        noteWeapon = "巨大路牌",
        noteUniform = "黑色学生制服",
        achievements = emptyList(),
        favoriteArtists = emptyList(),
        recentlyLikes = emptyList(),
        moePoints = emptyList(),
        favoriteItems = emptyList(),
        samePeriod = emptyList(),
        favoriteVTuber = emptyList(),
        themeColorPrimaryHex = "#DC3F51",
        themeColorSecondaryHex = "#4A42A3",
        themeColorSupportHex = "#FF2231",
        themeColorSite1Hex = "#080B10",
        worldClockCities = emptyList(),
        site1 = "https://komichi.live/",
        site2 = "https://komichi.cn/",
        site3 = "https://komichi-vup.com/",
        roleCn = "虚拟主播",
        subRoleCn = "都市传说系"
    )
}

data class UpdateEntry(val date: String, val note: String)