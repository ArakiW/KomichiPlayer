package live.komichi.player.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import live.komichi.player.MainActivity
import live.komichi.player.R
import live.komichi.player.data.AppPreferences
import live.komichi.player.shimeji.ShimejiService
import live.komichi.player.ui.shimeji.ShimejiBootGuideActivity
import java.util.concurrent.TimeUnit

/**
 * Shimeji 心跳: 每 15 分钟跳一次.
 *
 *  跳到时:
 *  - 如果 ShimejiService 运行中, 写 prefs.shimejiLastHeartbeatAt = now
 *  - 如果 ShimejiService 不在运行, 不写心跳, 让 ShimejiService.onCreate 上报告一次
 *
 *  设计点: 不依赖 ShimejiService 实例, 仅看 [ShimejiService.running] 静态字段.
 *  WorkManager 本身会被 Android 系统优先级调度, 这个 Worker 本身走到就证明进程还活着.
 */
class ShimejiHeartbeatWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val prefs = AppPreferences(ctx)
        if (ShimejiService.running) {
            prefs.shimejiLastHeartbeatAt = System.currentTimeMillis()
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_NAME = "komichi_shimeji_heartbeat"

        /** 在 App 启动 / Shimeji 开启时调用一次. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ShimejiHeartbeatWorker>(15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
        }
    }
}

/**
 * 发送 "小路被系统杀了" 通知. 调用时机:
 *  - ShimejiService.onCreate: 上次心跳 > 30 分钟前, 说明服务被系统杀过
 *  - 点击通知跳到保活引导页
 */
object ShimejiKilledNotifier {
    private const val CHANNEL_ID = "shimeji_killed"
    private const val NOTIF_ID = 9101

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.shimeji_killed_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.shimeji_killed_channel_desc)
        }
        nm.createNotificationChannel(channel)
    }

    fun notify(context: Context) {
        ensureChannel(context)
        val tap = PendingIntent.getActivity(
            context, 0,
            Intent(context, ShimejiBootGuideActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.shimeji_killed_title))
            .setContentText(context.getString(R.string.shimeji_killed_text))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIF_ID, n)
    }
}
