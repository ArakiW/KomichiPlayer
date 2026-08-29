package live.komichi.player.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import live.komichi.player.R
import live.komichi.player.data.DynamicItem
import live.komichi.player.data.ReplyItem
import live.komichi.player.util.BilibiliNavigation
import live.komichi.player.i18n.AppLanguageManager
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * B 站回复通知推送.
 *
 *  - 独立 channel (HIGH)
 *  - 使用 [NotificationCompat.MessagingStyle]: 每条回复一行, 带头像
 *  - 异步下载第一条新回复的头像 (3s 超时, 失败 fallback 默认)
 *  - 点击 → 跳回复最多的那条 dynamic 的 B 站链接
 */
object ReplyNotifier {
    private const val CHANNEL_ID = "komichi_reply"
    private const val CHANNEL_NAME = "小路动态新回复"
    private const val CHANNEL_DESC = "小路 B 站动态收到新回复时通知"
    private const val NOTIF_ID = 1_000_000_001

    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .build()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (mgr.getNotificationChannel(CHANNEL_ID) != null) return
        val ch = NotificationChannel(
            CHANNEL_ID,
            AppLanguageManager.translate(context, CHANNEL_NAME),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = AppLanguageManager.translate(context, CHANNEL_DESC)
            enableLights(true)
            enableVibration(true)
        }
        mgr.createNotificationChannel(ch)
    }

    /**
     * 异步发新回复通知.
     * - 同步构造消息列表, 异步下载第一张头像
     * - 若 3s 内下载成功, 第二次 notify 用同一 id 覆盖
     */
    fun notifyNewReplies(
        context: Context,
        newReplies: List<ReplyItem>,
        allDynamics: List<DynamicItem>
    ) {
        if (newReplies.isEmpty()) return
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        // 选回复数最多的 dynamic 作为跳转目标
        val byOid = newReplies.groupBy { it.oid }
        val topOid = byOid.maxBy { it.value.size }?.key ?: return
        val targetUrl = allDynamics.firstOrNull { it.id == topOid }?.url
            ?: "https://t.bilibili.com/$topOid"

        val intent = BilibiliNavigation.urlIntent(context, targetUrl)
        val pi = PendingIntent.getActivity(
            context,
            CHANNEL_ID.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 第一次发: 无头像
        val n0 = buildNotification(context, newReplies, pi, null)
        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID, n0)
        } catch (_: SecurityException) { return }

        // 异步下载第一条的头像, 成功后覆盖
        val first = newReplies.first()
        if (first.avatar.isBlank()) return
        Thread {
            runCatching {
                val req = Request.Builder()
                    .url(first.avatar)
                    .header("User-Agent", "Mozilla/5.0")
                    .build()
                okHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val bytes = resp.body?.bytes() ?: return@runCatching null
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    // 缩放到合理大小 (避免太大)
                    bmp?.let { scaleAvatar(it) }
                }
            }.getOrNull()?.let { avatar ->
                val n1 = buildNotification(context, newReplies, pi, avatar)
                try {
                    NotificationManagerCompat.from(context).notify(NOTIF_ID, n1)
                } catch (_: SecurityException) { }
            }
        }.start()
    }

    private fun buildNotification(
        context: Context,
        newReplies: List<ReplyItem>,
        pi: PendingIntent,
        firstAvatar: Bitmap?
    ): android.app.Notification {
        val title = AppLanguageManager.translate(context, if (newReplies.size == 1) {
            "${newReplies[0].uname} 回复了小路"
        } else {
            "小路动态收到 ${newReplies.size} 条新回复"
        })

        val style = NotificationCompat.MessagingStyle(AppLanguageManager.translate(context, "小路"))
            .setGroupConversation(false)

        newReplies.sortedBy { it.timestamp }.forEach { r ->
            val person = Person.Builder()
                .setName(r.uname.ifBlank { AppLanguageManager.translate(context, "小路粉丝") })
                .setKey(r.rpid.toString())
                .apply {
                    // 只给第一条带头像 (避免多请求)
                    if (firstAvatar != null && r.rpid == newReplies.first().rpid) {
                        setIcon(IconCompat.createWithBitmap(firstAvatar))
                    }
                }
                .build()
            style.addMessage(r.message, r.timestamp, person)
        }

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(newReplies.first().let { "${it.uname}: ${it.message.take(60)}" })
            .setStyle(style)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setNumber(newReplies.size)
            .build()
    }

    private fun scaleAvatar(src: Bitmap): Bitmap {
        val target = 192
        if (src.width <= target && src.height <= target) return src
        val scale = target.toFloat() / maxOf(src.width, src.height)
        val w = (src.width * scale).toInt().coerceAtLeast(target)
        val h = (src.height * scale).toInt().coerceAtLeast(target)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }
}
