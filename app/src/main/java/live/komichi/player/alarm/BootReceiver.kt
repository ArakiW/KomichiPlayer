package live.komichi.player.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 开机后自动重新调度闹钟 (因为闹钟会被 BOOT_COMPLETED 清掉).
 *
 * 注册权限: android.permission.RECEIVE_BOOT_COMPLETED
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == "android.intent.action.QUICKBOOT_POWERON" ||
            intent.action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            // 重新调度闹钟 (LiveAlarmManager 自己会判断 isEnabled 开关)
            LiveAlarmManager(context).schedule()
        }
    }
}