package live.komichi.player.data

/**
 * 一条 B 站回复 (简化模型, 够 UI 渲染和通知推送).
 *
 * B 站 reply API 入口: type=11 表示动态; oid=dynamic_id
 *   GET https://api.bilibili.com/x/v2/reply
 *     ?type=11
 *     &oid={dynamic_id}
 *     &sort=2 (按热度) / sort=0 (按时间)
 *     &ps=20
 */
data class ReplyItem(
    val rpid: Long,
    val oid: String,           // 对应 dynamic_id
    val mid: Long,             // 回复者 UID
    val uname: String,         // 回复者昵称
    val avatar: String,        // 头像 URL
    val message: String,       // 文本 (HTML 已剥离, 短)
    val timestamp: Long,       // 发布时间戳 (ms)
    val like: Int = 0,
    val url: String
) {
    fun displayText(): String = "$uname: ${message.take(60)}"
}
