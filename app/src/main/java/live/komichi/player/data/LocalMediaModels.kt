package live.komichi.player.data

/**
 * 本地录播 (一个录播 = 一个子目录, 里面是 Cover + 视频 + 字幕).
 *
 * 数据源: `/sdcard/KomichiPlayer/recordings/<folderName>/`
 * 典型结构:
 *   <folderName>/Cover.jpg
 *   <folderName>/<basename>.ass                 ← 字幕
 *   <folderName>/<basename>_清晰 480P.mp4       ← 视频
 *   或分段:
 *   <folderName>/0-<basename>.ass + 0-<basename>_清晰 480P.mp4
 *   <folderName>/1-<basename>.ass + 1-<basename>_清晰 480P.mp4
 *
 * 路径用 [file://] URI (ExoPlayer 直接吃), 不用 SAF 避免 permission 复杂度.
 */
data class LocalRecording(
    /** 文件夹名 = 完整标题, 例如 "【直播回放】... 2026年08月15日09点场" */
    val folderName: String,
    /** 解析后的纯标题 (去掉 【tag】 前缀和末尾日期) */
    val title: String,
    /** 解析后的日期标签, 例如 "8月15日" 或 "8月15日 09点" */
    val dateLabel: String,
    /** Cover.jpg 本地绝对路径 */
    val coverPath: String,
    /** 视频文件本地绝对路径列表 (按字母序 = 0-, 1-... 顺序) */
    val videoPaths: List<String>,
    /** 字幕文件本地绝对路径列表 (跟 videoPaths 一一对应) */
    val assPaths: List<String>,
    /** 文件夹绝对路径 */
    val rootPath: String
) {
    val firstVideo: String? get() = videoPaths.firstOrNull()
    val firstAss: String? get() = assPaths.firstOrNull()
}

/**
 * 前世 (viviye) — 一个 mp4 = 一个视频, 文件名是 hash, 无元信息.
 *
 * 数据源: app-private `files/KomichiMedia/vivi/<hash>.kve` (AES-256-CBC at rest)
 * 神秘入口: 点击主页面标题 10 次解锁 → 全屏页面 → 临时解密播放.
 */
data class LocalViviClip(
    /** 文件名 (hash) */
    val fileName: String,
    /** mp4 绝对路径 */
    val videoPath: String,
    /** 文件大小 (bytes), 用于排序和显示 */
    val sizeBytes: Long,
    /** true means KVE1 encrypted media; plaintext is only created in internal cache while playing. */
    val encrypted: Boolean = true
)
