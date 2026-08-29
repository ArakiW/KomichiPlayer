package live.komichi.player

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import live.komichi.player.service.PlaybackService
import java.util.concurrent.atomic.AtomicReference

/**
 * Application-scoped MediaController 单例.
 *
 * 桌面小部件 / 通知 / 第三方调用都可以从这里读"当前曲目 + 播放状态",
 * 不需要每次都重新绑定 Service.
 *
 *  - bind() 异步连接 PlaybackService, 完成后写入 controller
 *  - release() 解绑, 在 App 退出时调用
 *  - get() 返回当前 controller, 可能为 null (未连接)
 *
 *  - currentLyricLine: 由 ViewModel 每 0.5s 写入, widget 直接读
 */
object PlayerControllerHolder {
    private val ref = AtomicReference<MediaController?>(null)

    @Volatile
    var currentLyricLine: String? = null
        private set

    /** 由 ViewModel 调用: 写入当前正在唱的歌词行 (无歌词时传 null) */
    fun setCurrentLyricLine(text: String?) {
        currentLyricLine = text
    }

    fun bind(context: Context) {
        if (ref.get() != null) return
        val token = SessionToken(
            context.applicationContext,
            ComponentName(context.applicationContext, PlaybackService::class.java)
        )
        val future = MediaController.Builder(context.applicationContext, token).buildAsync()
        future.addListener({
            runCatching {
                val c = future.get()
                ref.set(c)
            }
        }, MoreExecutors.directExecutor())
    }

    fun release() {
        ref.getAndSet(null)?.release()
    }

    fun get(): MediaController? = ref.get()

    /** 当前曲目快照 (用于 widget / 通知快速读取) */
    data class Snapshot(
        val title: String,
        val artist: String,
        val coverUrl: String?,
        val isPlaying: Boolean,
        val positionMs: Long,
        val durationMs: Long,
        val lyricLine: String?
    )

    fun snapshot(): Snapshot? {
        val c = get() ?: return null
        val item = c.currentMediaItem ?: return null
        val md: MediaMetadata = item.mediaMetadata
        return Snapshot(
            title = md.title?.toString().orEmpty().ifBlank { item.mediaId },
            artist = md.artist?.toString().orEmpty(),
            coverUrl = md.artworkUri?.toString(),
            isPlaying = c.isPlaying,
            positionMs = c.currentPosition.coerceAtLeast(0L),
            durationMs = c.duration.takeIf { it > 0 } ?: 0L,
            lyricLine = currentLyricLine
        )
    }
}
