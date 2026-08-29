package live.komichi.player.data

/**
 * LRC 歌词解析器.
 *
 * LRC 格式:
 *   [00:12.34]歌词第一行
 *   [00:15.67]歌词第二行
 *   [00:20.00][00:55.00]同一行歌词多时间戳 (比如副歌)
 *
 * 输出: 按 timestampMs 升序的 [LrcLine] 列表.
 */
object LrcParser {

    data class LrcLine(val timestampMs: Long, val text: String)

    /** 返回按 timestampMs 升序的所有行. 解析失败返回 empty. */
    fun parse(raw: String?): List<LrcLine> {
        if (raw.isNullOrBlank()) return emptyList()
        val lines = ArrayList<LrcLine>(32)
        // 匹配 [mm:ss(.xxx)?] 时间戳
        val tagRegex = Regex("""\[(\d{1,2}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
        raw.lines().forEach { line ->
            val tags = tagRegex.findAll(line).toList()
            if (tags.isEmpty()) return@forEach
            // 去掉所有时间戳标签, 剩下就是歌词文本
            val text = tagRegex.replace(line, "").trim()
            if (text.isBlank()) return@forEach
            tags.forEach { match ->
                val mm = match.groupValues[1].toLongOrNull() ?: return@forEach
                val ss = match.groupValues[2].toLongOrNull() ?: return@forEach
                val frac = match.groupValues[3].toLongOrNull() ?: 0
                val ms = mm * 60_000L + ss * 1_000L +
                    if (match.groupValues[3].isEmpty()) 0L
                    else frac * when (match.groupValues[3].length) {
                        1 -> 100L
                        2 -> 10L
                        else -> 1L
                    }
                lines += LrcLine(ms, text)
            }
        }
        return lines.sortedBy { it.timestampMs }
    }

    /**
     * 给定 positionMs, 返回当前正在唱的歌词行.
     * - 找最后一行 timestamp <= positionMs 的
     * - 如果 positionMs 早于第一行, 返回 null
     * - 如果 positionMs 晚于最后一行, 返回最后一行
     */
    fun currentLine(lines: List<LrcLine>, positionMs: Long): LrcLine? {
        if (lines.isEmpty()) return null
        // 二分查找
        var lo = 0
        var hi = lines.size - 1
        var best: LrcLine? = null
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val l = lines[mid]
            if (l.timestampMs <= positionMs) {
                best = l
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return best
    }
}
