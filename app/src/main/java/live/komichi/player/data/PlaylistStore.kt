package live.komichi.player.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONArray

/**
 * 本地收藏歌单。
 *
 * 网站用 `localStorage["komichi-playlist-v1"]` 存了用户手动喜欢的歌曲名列表,
 * Android 端我们用 SharedPreferences 模拟同样行为。
 *  - "name_asc" / "name_desc" / "newest" 排序
 *  - 自定义顺序 (用户拖拽 / 手动加入) 也用相同 key 存储
 *
 * 因为存储的是文件名而不是结构化的 MusicRecord, 所以任何时候只要
 * MusicRepository 还在, 都可以用这些名字查回当前最新的曲目。
 */
class PlaylistStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 读取收藏列表 (按用户保存的顺序) */
    fun readPlaylist(): List<String> {
        val raw = prefs.getString(KEY_PLAYLIST, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "")
                    if (v.isNotBlank()) add(v)
                }
            }
        }.getOrElse { emptyList() }
    }

    /** 写入收藏列表 (覆盖). 长度为 0 时就清除整个键 */
    fun writePlaylist(names: List<String>) {
        if (names.isEmpty()) {
            prefs.edit { remove(KEY_PLAYLIST) }
            return
        }
        // 站点规则: 去重、最多 500
        val clean = LinkedHashSet(names.filter { it.isNotBlank() && it.length <= 240 }).toList().take(500)
        val arr = JSONArray()
        clean.forEach { arr.put(it) }
        prefs.edit { putString(KEY_PLAYLIST, arr.toString()) }
    }

    fun toggle(name: String): Boolean {
        val current = readPlaylist().toMutableList()
        val removed = current.remove(name)
        if (!removed) current.add(name)
        writePlaylist(current)
        return !removed
    }

    fun contains(name: String): Boolean = readPlaylist().contains(name)

    fun clear() {
        prefs.edit { remove(KEY_PLAYLIST) }
    }

    companion object {
        private const val PREFS = "komichi_player_prefs"
        private const val KEY_PLAYLIST = "komichi-playlist-v1"
    }
}
