package live.komichi.player.data

/**
 * 一条音乐轨道。
 *
 * 数据模型必须完全对应 komichi.live 的真实 `/api/music` 返回结构：
 *   {
 *     "name":       "爱你 | 8月8 Cover 王心凌 .mp3",
 *     "title":      "爱你 | 8月8 Cover 王心凌",
 *     "url":        "/api/music?file=%E7%88%B1%E4%BD%A0%20%7C%208%E6%9C%888%20Cover%20%E7%8E%8B%E5%BF%83%E5%87%8C%20.mp3",
 *     "size":       8539250,
 *     "modifiedAt": "2026-08-09T05:16:16.000Z"
 *   }
 *
 * 我们的 Android 端额外补全了 ExoPlayer / MediaSession 需要的字段：
 *   - id           : 媒体库内唯一 ID (这里用 name 当 ID)
 *   - artist       : 从 "title | 日期 Cover 原唱" 中推断 (例如 "王心凌")
 *   - dateLabel    : 抓取自 "8月8 / 8月15" 的演出日期字符串
 *   - bytes        : 文件字节数 (来自 size 字段)
 *   - remoteUrl    : 经 AudioRepository 解析后的绝对 URL, ExoPlayer 用它
 *   - coverUrl     : 远程封面 (Komichi 的现场封面图, 来自网站公开资源)
 *   - modifiedAtMs : 服务器 mtime (毫秒), 用于"最新加入"排序
 */
data class MusicTrack(
    val id: String,
    val name: String,
    val title: String,
    val artist: String,
    val dateLabel: String,
    val remoteUrl: String,
    val coverUrl: String,
    val bytes: Long,
    val modifiedAtMs: Long,
    /** LRC 歌词 (原始文本). 解析后用 [LrcParser] 拿当前行.  */
    val lyrics: String? = null
)
