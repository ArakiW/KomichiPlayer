package live.komichi.player.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import live.komichi.player.MainActivity
import live.komichi.player.R
import live.komichi.player.data.DynamicItem
import live.komichi.player.data.BilibiliLiveRepository
import live.komichi.player.util.BilibiliNavigation
import live.komichi.player.i18n.AppLanguageManager

/**
 * 系统通知推送 — B 站动态.
 *
 *  - 普通动态 / 视频: 走 `komichi_dynamic` channel (HIGH 重要级, 横幅)
 *  - 直播开播: 走专门的 `komichi_dynamic_live` 高重要级 channel；系统允许
 *    全屏通知时可在锁屏显示提醒页。
 *  - 每个 dynamic 独立 notificationId (用 dynamic_id 的 hashCode)
 *  - 点击通知 → 打开 MainActivity 并通过 deep link 跳到 B 站 URL
 */
object DynamicNotifier {
    private const val CHANNEL_ID = "komichi_dynamic"
    private const val CHANNEL_NAME = "小路 B 站动态"
    private const val CHANNEL_DESC = "同步小路最新动态 / 视频"

    private const val LIVE_CHANNEL_ID = "komichi_dynamic_live"
    private const val LIVE_CHANNEL_NAME = "小路开播了！"
    private const val LIVE_CHANNEL_DESC = "小路开播时, 即使勿扰模式也会响铃 + 锁屏横幅"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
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
        if (mgr.getNotificationChannel(LIVE_CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                LIVE_CHANNEL_ID,
                AppLanguageManager.translate(context, LIVE_CHANNEL_NAME),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = AppLanguageManager.translate(context, LIVE_CHANNEL_DESC)
                enableLights(true)
                lightColor = 0xFFFF2231.toInt()
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 200, 100, 200, 100, 400)
                setBypassDnd(true)                  // 勿扰模式也响
                setShowBadge(true)
            }
            mgr.createNotificationChannel(ch)
        }
    }

    /**
     * 发一条通知. Android 13+ 没授权 POST_NOTIFICATIONS 时静默 return.
     * 直播开播 (item.type == "live") 走专门的 MAX channel + bypassDnd +
     *   setFullScreenIntent → 锁屏时自动弹出全屏 LiveLaunchActivity.
     */
    fun notify(context: Context, item: DynamicItem) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val isLive = item.type == "live"
        val channelId = if (isLive) LIVE_CHANNEL_ID else CHANNEL_ID
        val notifId = item.id.hashCode()
        val finalNotifId = if (isLive) notifId + 1_000_000_000 else notifId

        // 点击直接走统一的 B 站原生跳转；未安装 B 站时才回退网页。
        val targetIntent = BilibiliNavigation.urlIntent(context, item.url)
        val pi = PendingIntent.getActivity(
            context,
            notifId,
            targetIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = AppLanguageManager.translate(context, if (isLive) "🔴 小路开直播了！" else item.notifyTitle())

        val contentText = AppLanguageManager.translate(context, buildString {
            if (item.text.isNotBlank()) append(item.text.take(80))
            if (item.images.isNotEmpty()) {
                if (isNotEmpty()) append("  ·  ")
                append("📷 ${item.images.size} 张图")
            }
        }.ifBlank {
            if (isLive) "点击进入直播间 →" else "点击查看 →"
        })

        val bigText = AppLanguageManager.translate(context, if (isLive) {
            (item.text.ifBlank { "小路刚刚开播, 立即点进去看 →" }) +
                "\n\n🚪 直播间: ${item.url}"
        } else {
            item.text.ifBlank { "点击查看 →" } +
                (if (item.images.isNotEmpty()) "\n\n📷 ${item.images.size} 张图" else "")
        })

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setCategory(
                if (isLive) NotificationCompat.CATEGORY_REMINDER
                else NotificationCompat.CATEGORY_SOCIAL
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (isLive) {
            val fullScreenIntent = Intent(context, live.komichi.player.ui.live.LiveLaunchActivity::class.java).apply {
                putExtra(live.komichi.player.ui.live.LiveLaunchActivity.EXTRA_ROOM_ID,
                    item.url.substringAfterLast('/').substringBefore('?').toLongOrNull()
                        ?: BilibiliNavigation.KOMICHI_ROOM_ID)
                putExtra(live.komichi.player.ui.live.LiveLaunchActivity.EXTRA_TITLE, item.text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val fullScreenPi = PendingIntent.getActivity(
                context,
                finalNotifId,
                fullScreenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setColor(0xFFFF2231.toInt())
                .setColorized(true)
            val canUseFullScreen = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
                (context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true)
            if (canUseFullScreen) builder.setFullScreenIntent(fullScreenPi, true)
        } else {
            builder.setPriority(NotificationCompat.PRIORITY_HIGH)
        }

        try {
            NotificationManagerCompat.from(context).notify(finalNotifId, builder.build())
        } catch (_: SecurityException) {
            // Android 13+ 用户拒了权限
        }
    }

    fun notifyLive(context: Context, status: BilibiliLiveRepository.LiveStatus) {
        notify(
            context,
            DynamicItem(
                id = "live-${status.roomId}",
                mid = BilibiliNavigation.KOMICHI_MID,
                type = "live",
                text = status.title.ifBlank { "小路正在直播" },
                images = status.coverUrl?.let(::listOf) ?: emptyList(),
                videoUrl = null,
                timestamp = System.currentTimeMillis(),
                url = status.liveUrl
            )
        )
    }
}
