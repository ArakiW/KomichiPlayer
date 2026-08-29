package live.komichi.player.data

/**
 * 一张 komichi-vup.com 画廊 (二创) 中的图片.
 *
 * 数据模型对应 komichi-vup.com /en/gallery 真实结构:
 *   {
 *     "url":        "https://komichi-vup.com/api/gallery/images/gallery/bilibili/2026/08/1233082851546628101/1.webp",
 *     "year":       "2026",
 *     "month":      "08",
 *     "pid":        "1233082851546628101",   // Bilibili dynamic id of the source post
 *     "seq":        1,                        // index inside that post (some posts have 1..5)
 *     "caption":    null
 *   }
 */
data class GalleryImage(
    val url: String,
    val year: Int,
    val month: Int,
    val postId: String,
    val seq: Int,
    val caption: String?
)

/** 用于 UI 的聚合视图: 把同一 dynamic post 的多张图聚成一组 */
data class GalleryPost(
    val postId: String,
    val year: Int,
    val month: Int,
    val images: List<GalleryImage>
)