package live.komichi.player.data

/**
 * 一条 B 站动态 (简化模型, 够 UI 渲染和通知推送).
 *
 * @param id       B 站 dynamic_id (字符串, 唯一)
 * @param mid      UP 主 UID (固定为 1512246445 = 四时小路)
 * @param type     动态类型: text / picture / video / article / live / share
 * @param text     纯文本 (HTML 已剥离, 短)
 * @param images   图片 URL 列表 (0~9 张)
 * @param videoUrl 若 type=video, 跳转 B 站视频 URL; 否则 null
 * @param timestamp  发布时间戳 (ms)
 * @param url      通用跳转 URL (动态详情)
 */
data class DynamicItem(
    val id: String,
    val mid: Long,
    val type: String,
    val text: String,
    val images: List<String>,
    val videoUrl: String?,
    val timestamp: Long,
    val url: String
) {
    /** 用于通知推送的简短标题 */
    fun notifyTitle(): String = when (type) {
        "video" -> "小路更新了视频"
        "picture" -> "小路发了新图"
        "text" -> "小路发了新动态"
        "article" -> "小路更新了专栏"
        "live" -> "小路开直播了"
        "share" -> "小路分享了内容"
        else -> "小路有新动态"
    }
}
