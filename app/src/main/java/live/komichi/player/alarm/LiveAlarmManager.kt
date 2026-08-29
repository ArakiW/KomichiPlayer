package live.komichi.player.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.edit
import java.util.Calendar

/**
 * 小路直播闹钟提醒.
 *
 * - 小路固定每周一早上 08:00 开音乐电台 (来源: moegirl + komichi.cn + komichi-vup)
 * - 默认在开播前 5 分钟提醒, 可在 SETTINGS 里改成 0/5/10/15/30 分钟
 * - 使用 AlarmManager.setExactAndAllowWhileIdle (精准闹钟, 即使待机也唤醒)
 * - Android 12+ 需要 SCHEDULE_EXACT_ALARM 权限; 用户开启后我们调度精准闹钟
 * - Android 13+ 推荐用 USE_EXACT_ALARM (普通应用也能用)
 *
 * 使用:
 *   LiveAlarmManager(context).apply {
 *     isEnabled = true
 *     offsetMinutes = 10
 *     schedule()
 *   }
 */
class LiveAlarmManager(context: Context) {

    private val ctx: Context = context.applicationContext
    private val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var isEnabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) { prefs.edit { putBoolean(KEY_ENABLED, value) } }

    /** 提前 N 分钟提醒 (0 / 5 / 10 / 15 / 30) */
    var offsetMinutes: Int
        get() = prefs.getInt(KEY_OFFSET, DEFAULT_OFFSET_MINUTES)
        set(value) { prefs.edit { putInt(KEY_OFFSET, value.coerceIn(0, 60)) } }

    /** 下一次闹钟触发的时间 (毫秒), 用于 UI 显示 */
    var nextTriggerAt: Long
        get() = prefs.getLong(KEY_NEXT_TRIGGER, 0L)
        set(value) { prefs.edit { putLong(KEY_NEXT_TRIGGER, value) } }

    /** 调度下周的闹钟 */
    fun schedule() {
        val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        if (!isEnabled) {
            cancel()
            return
        }
        val triggerAt = computeNextMondayAlarmTime()
        nextTriggerAt = triggerAt

        val intent = Intent(ctx, LiveAlarmReceiver::class.java).apply {
            action = LiveAlarmReceiver.ACTION_LIVE_ALARM
            putExtra(LiveAlarmReceiver.EXTRA_OFFSET_MIN, offsetMinutes)
        }
        val pi = PendingIntent.getBroadcast(
            ctx,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // 调度
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12+ 检查精准闹钟权限
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                // 没有权限时用 inexact 闹钟, 不会很准但能唤起
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    /** 取消闹钟 */
    fun cancel() {
        val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(ctx, LiveAlarmReceiver::class.java).apply {
            action = LiveAlarmReceiver.ACTION_LIVE_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            ctx, REQUEST_CODE, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        alarmManager.cancel(pi)
        nextTriggerAt = 0L
    }

    /** 计算下次直播前 N 分钟的闹钟时间 (毫秒) */
    fun computeNextMondayAlarmTime(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, LIVE_HOUR)
        cal.set(Calendar.MINUTE, LIVE_MINUTE)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        // 找到下一个周一
        while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY || cal.timeInMillis <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        cal.add(Calendar.MINUTE, -offsetMinutes)
        return cal.timeInMillis
    }

    companion object {
        private const val PREFS = "komichi_live_alarm"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_OFFSET = "offset_min"
        private const val KEY_NEXT_TRIGGER = "next_trigger_at"
        private const val REQUEST_CODE = 1001

        /** 小路固定开播时间: 每周一早 08:00 */
        const val LIVE_HOUR = 8
        const val LIVE_MINUTE = 0

        /** 默认提前 5 分钟提醒 */
        const val DEFAULT_OFFSET_MINUTES = 5

        /** 提前多少分钟的预设选项 */
        val OFFSET_PRESETS = listOf(0, 5, 10, 15, 30)
    }
}