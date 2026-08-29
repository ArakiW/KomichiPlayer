package live.komichi.player

import android.app.Application
import android.content.Context
import live.komichi.player.work.DynamicSyncWorker
import live.komichi.player.work.DynamicNotifier
import live.komichi.player.work.ReplyNotifier
import live.komichi.player.work.ContentSyncWorker

/**
 * 自定义 Application — App 启动时:
 *  - 注册全局 MediaController (供 widget / 通知读)
 *  - 注册 WorkManager 周期任务 (B 站动态同步)
 */
class KomichiApp : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(live.komichi.player.i18n.AppLanguageManager.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        PlayerControllerHolder.bind(this)
        DynamicNotifier.ensureChannel(this)
        ReplyNotifier.ensureChannel(this)
        val prefs = live.komichi.player.data.AppPreferences(this)
        if (prefs.dynamicSyncEnabled) {
            DynamicSyncWorker.schedule(this)
        }
        ContentSyncWorker.schedule(this)
    }

    override fun onTerminate() {
        super.onTerminate()
        PlayerControllerHolder.release()
    }
}
