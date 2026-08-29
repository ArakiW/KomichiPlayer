package live.komichi.player.data

/**
 * 一条 komichi-vup.com /en/sings 上的小路翻唱曲 (Cover song).
 *
 * 数据模型对应 /en/sings 真实结构 (rendered HTML row):
 *   {
 *     "title":   "丸ノ内サディスティック(丸之内虐待狂)",
 *     "artist":  "椎名林檎",
 *     "language":"Japanese",          // Chinese / Japanese / English / Korean
 *     "publishedAt":"2026-08-16",     // parsed from "(20260816)" suffix in title
 *     "bilibiliBv":"BV16RuU6AEvc",
 *     "bilibiliTimestampSec": 6197,   // 视频里的起始秒
 *     "bilibiliUrl":"https://www.bilibili.com/video/BV16RuU6AEvc?t=6197"
 *   }
 *
 * 我们在 APP 中点击歌曲时, 用 `bilibiliUrl` 跳转到 Bili APP / Web.
 * 如果安装了 Bili 客户端, 系统会通过 deep-link / intent 自动选择客户端.
 */
data class CoverSong(
    val title: String,
    val artist: String,
    val language: String,
    val publishedAt: String,
    val bilibiliBv: String,
    val bilibiliTimestampSec: Int,
    val bilibiliUrl: String
)