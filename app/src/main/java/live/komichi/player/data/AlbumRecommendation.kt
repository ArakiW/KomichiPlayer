package live.komichi.player.data

/**
 * 一条"小路推荐"专辑。
 *
 * 数据模型对应 komichi.live 的真实 `/api/recommendations` 返回结构：
 *   {
 *     "id": 2,
 *     "kind": "album",
 *     "title": "OK Computer",
 *     "artist": "Radiohead",
 *     "coverUrl": "/api/recommendations/covers?file=c190db91-….webp",
 *     "qqMusicUrl": "...",
 *     "appleMusicUrl": "...",
 *     "neteaseUrl": "...",
 *     "kugouUrl": "...",
 *     "spotifyUrl": "...",
 *     "createdAt": "...",
 *     "updatedAt": "..."
 *   }
 */
data class AlbumRecommendation(
    val id: Long,
    val kind: String,
    val title: String,
    val artist: String,
    val coverUrl: String,
    val qqMusicUrl: String,
    val appleMusicUrl: String,
    val neteaseUrl: String,
    val kugouUrl: String,
    val spotifyUrl: String
)
