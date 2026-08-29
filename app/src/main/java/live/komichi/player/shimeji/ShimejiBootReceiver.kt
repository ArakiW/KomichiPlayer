package live.komichi.player.shimeji

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import live.komichi.player.data.AppPreferences

/**
 * 开机完成广播接收器 — 如果用户开启了 Shimeji, 自动拉起服务.
 *
 * 注意: 服务启动依赖 [SYSTEM_ALERT_WINDOW] 授权, 授权是 per-app 的永久状态,
 *      不会因为重启丢失, 所以开机后服务能直接起.
 */
class ShimejiBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != "android.intent.action.QUICKBOOT_POWERON") return
        val prefs = AppPreferences(context)
        if (prefs.petEnabled) {
            ShimejiService.start(context)
        }
    }
}
