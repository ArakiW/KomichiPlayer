package live.komichi.player.data

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.regex.Pattern

/**
 * 扫描本地固定路径下的录播 + viviye 资源.
 *
 * ## 路径
 * - 录播: app-private `files/KomichiMedia/recordings/<folder>/...`
 * - 前世: app-private `files/KomichiMedia/vivi/<hash>.kve`
 *
 * ## 策略
 * - sdcard 路径可能受 Android 11+ scoped storage 影响.
 *   Android 10+ 写 `/sdcard/` 需要 `MANAGE_EXTERNAL_STORAGE` 或用 `requestLegacyExternalStorage`.
 *   当前 targetSdk=35, 但读取 `getExternalStorageDirectory()` 仍能读 (MANAGE_EXTERNAL_STORAGE 时).
 * - 如果用户没开权限, 扫描结果为空 list, UI 提示"未找到本地资源".
 *
 * ## 性能
 * 4016 有 12 个录播, viviye 有 17 个 mp4, 扫一次 < 100ms. 启动时扫一次 + 内容层启动完成后扫一次.
 */
class LocalMediaScanner(private val context: Context) {

    private val tag = "LocalMediaScanner"

    private val baseDir: File
        get() = File(context.filesDir, "KomichiMedia")

    private val recordingsDir: File
        get() = File(baseDir, "recordings")

    private val viviDir: File
        get() = File(baseDir, "vivi")

    init {
        // Keep the installed media library in app-private storage. HyperOS may
        // expose ADB-created external files to `shell` while denying the app UID;
        // internal storage has stable ownership and is also private from other apps.
        recordingsDir.mkdirs()
        viviDir.mkdirs()
    }

    // ─────────────────────────────────────────────────────────────────────
    // 4016 录播
    // ─────────────────────────────────────────────────────────────────────

    /**
     * 扫描 4016 录播目录.
     * @return 按文件夹名排序的录播列表. 目录不存在/没权限时返回空 list.
     */
    fun scanRecordings(): List<LocalRecording> {
        if (!recordingsDir.exists() || !recordingsDir.isDirectory) {
            Log.i(tag, "recordingsDir 不存在: ${recordingsDir.absolutePath}")
            return emptyList()
        }
        val out = ArrayList<LocalRecording>()
        recordingsDir.listFiles { f -> f.isDirectory }?.sortedBy { it.name }?.forEach { dir ->
            val cover = File(dir, "Cover.jpg")
            if (!cover.exists()) {
                Log.w(tag, "skip ${dir.name}: 缺 Cover.jpg")
                return@forEach
            }
            val videos = dir.listFiles { f -> f.isFile && f.extension.equals("mp4", true) }
                ?.sortedBy { it.name }
                ?.map { it.absolutePath }
                ?: emptyList()
            if (videos.isEmpty()) {
                Log.w(tag, "skip ${dir.name}: 缺 mp4")
                return@forEach
            }
            // 字幕: 找跟 mp4 同名的 .ass
            val asses = dir.listFiles { f -> f.isFile && f.extension.equals("ass", true) }
                ?.sortedBy { it.name }
                ?.map { it.absolutePath }
                ?: emptyList()
            val (title, date) = parseFolderName(dir.name)
            out += LocalRecording(
                folderName = dir.name,
                title = title,
                dateLabel = date,
                coverPath = cover.absolutePath,
                videoPaths = videos,
                assPaths = asses,
                rootPath = dir.absolutePath
            )
        }
        Log.i(tag, "scanRecordings: ${out.size} 录播")
        return out
    }

    /**
     * 解析 4016 文件夹名, 提取纯标题 + 日期标签.
     *
     * 文件夹名格式 (多种, 4016 真实样本):
     *   "【四十小路首播回】嘘,你能看到我吗?2026年8月7日"
     *   "【四时小路Komichi】万字解析四时小路出道 2026年08月08日11点59分"
     *   "【直播回放】【万言堂代笔工坊】四时小路只是在玩游戏+ 2026年08月15日09点场"
     *   "杂谈【四时小路komichi】四时小路只是在聊天【无弹幕】 2026年8月10日"
     *   "歌回【四时小路komichi】四时小路只是在唱歌 2026年8月8日"
     *
     * 提取规则:
     *   1) 找最后一个 `+` 后面是日期, 截断; 标题 = 前半部分
     *   2) 没有 `+` 时, 找末尾的 "YYYY年M月D日[HH点MM分]场?" 模式, 截断
     *   3) 标题部分去掉所有 【...】 前缀
     */
    private fun parseFolderName(raw: String): Pair<String, String> {
        // 1) "+ YYYY..." 模式
        val plusDate = Pattern.compile(
            """\+\s*(\d{4})年(\d{1,2})月(\d{1,2})日(?:(\d{1,2})点(\d{1,2})分)?(?:场)?$"""
        ).matcher(raw)
        if (plusDate.find()) {
            val titleRaw = raw.substring(0, plusDate.start()).trim()
            val date = buildString {
                append(plusDate.group(2)!!.toInt()).append("月").append(plusDate.group(3)!!.toInt()).append("日")
                if (plusDate.group(4) != null) append(" ").append(plusDate.group(4)).append("点")
            }
            return stripBrackets(titleRaw) to date
        }
        // 2) 末尾 YYYY年M月D日[...场] 模式
        val endDate = Pattern.compile(
            """(\d{4})年(\d{1,2})月(\d{1,2})日(?:(\d{1,2})点(\d{1,2})分)?(?:场)?$"""
        ).matcher(raw)
        if (endDate.find()) {
            val titleRaw = raw.substring(0, endDate.start()).trim().trimEnd('+', ' ')
            val date = buildString {
                append(endDate.group(2)!!.toInt()).append("月").append(endDate.group(3)!!.toInt()).append("日")
                if (endDate.group(4) != null) append(" ").append(endDate.group(4)).append("点")
            }
            return stripBrackets(titleRaw) to date
        }
        return raw to ""
    }

    private fun stripBrackets(s: String): String {
        return s.replace(Regex("""【[^】]*】"""), "").trim()
    }

    // ─────────────────────────────────────────────────────────────────────
    // viviye 前世
    // ─────────────────────────────────────────────────────────────────────

    /**
     * 扫描 viviye 目录.
     * @return 17 个 hash 文件名 mp4 列表. 按文件大小倒序.
     */
    fun scanViviClips(): List<LocalViviClip> {
        if (!viviDir.exists() || !viviDir.isDirectory) {
            Log.i(tag, "viviDir 不存在: ${viviDir.absolutePath}")
            return emptyList()
        }
        val out = viviDir.listFiles { f -> f.isFile && f.extension.equals("kve", true) }
            ?.sortedByDescending { it.length() }
            ?.map {
                LocalViviClip(
                    fileName = it.name,
                    videoPath = it.absolutePath,
                    sizeBytes = it.length(),
                    encrypted = true
                )
            }
            ?: emptyList()
        Log.i(tag, "scanViviClips: ${out.size} 视频")
        return out
    }

    /** 文件大小转人类可读 (e.g. 23.4 MB) */
    fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }

    fun sdcardReady(): Boolean = baseDir.parentFile?.exists() == true

    fun recordingsDirPath(): String = recordingsDir.absolutePath
    fun viviDirPath(): String = viviDir.absolutePath
}
