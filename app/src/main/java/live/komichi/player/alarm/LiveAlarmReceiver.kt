package live.komichi.player.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import live.komichi.player.MainActivity
import live.komichi.player.R
import live.komichi.player.alarm.LiveAlarmManager.Companion.LIVE_HOUR
import live.komichi.player.alarm.LiveAlarmManager.Companion.LIVE_MINUTE
import live.komichi.player.util.BilibiliNavigation
import live.komichi.player.i18n.AppLanguageManager

/**
 * 接收闹钟广播, 弹出"小路开播了"通知 + 自动安排下一周的闹钟.
 */
class LiveAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_LIVE_ALARM) return

        val ctx = context.applicationContext

        // 1. 弹出通知 (Deep-link 直接打开 B 站直播房间)
        ensureChannel(ctx)

        val openLiveIntent = BilibiliNavigation.liveRoomIntent(ctx)
        val openPi = PendingIntent.getActivity(
            ctx, 0, openLiveIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val openAppIntent = Intent(ctx, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openAppPi = PendingIntent.getActivity(
            ctx, 1, openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val offsetMin = intent.getIntExtra(EXTRA_OFFSET_MIN, 5)
        val title = AppLanguageManager.translate(ctx, if (offsetMin == 0) {
            "🎙 小路开播啦!"
        } else {
            "🕐 距小路开播还有 $offsetMin 分钟"
        })

        val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setColor(0xFFFF2231.toInt())
            .setContentTitle(title)
            .setContentText(AppLanguageManager.translate(ctx, "每周一早 8:00 · B 站直播间 #1700301235"))
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                AppLanguageManager.translate(ctx, "现在是每周一早上的音乐电台时间!\n" +
                "点击下方按钮一键进入 B 站直播间, 和小路一起听歌.\n\n" +
                "⏰ 提醒时间: 每周一 上午 " +
                String.format("%02d:%02d", LIVE_HOUR, LIVE_MINUTE) +
                "\n" +
                "📺 直播房间: https://live.bilibili.com/1700301235")
            ))
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE)
            .setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                android.media.AudioManager.STREAM_NOTIFICATION
            )
            .addAction(android.R.drawable.ic_media_play, AppLanguageManager.translate(ctx, "去直播间"), openPi)
            .addAction(android.R.drawable.ic_menu_compass, AppLanguageManager.translate(ctx, "打开 APP"), openAppPi)
            .build()

        try {
            NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // 用户未授予 POST_NOTIFICATIONS 权限, 静默失败
        }

        // 2. 自动调度下一周的闹钟 (滚动)
        LiveAlarmManager(ctx).schedule()
    }

    private fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    AppLanguageManager.translate(ctx, "小路直播提醒"),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = AppLanguageManager.translate(ctx, "小路每周一早 8:00 开音乐电台直播, 提前通知")
                    enableVibration(true)
                    setSound(
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .build()
                    )
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        const val ACTION_LIVE_ALARM = "live.komichi.player.LIVE_ALARM"
        const val EXTRA_OFFSET_MIN = "offset_min"
        private const val CHANNEL_ID = "komichi_live_alarm_channel"
        private const val NOTIFICATION_ID = 1700301235
    }
}
