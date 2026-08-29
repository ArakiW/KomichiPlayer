package live.komichi.player.shimeji

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import live.komichi.player.data.AppPreferences

/**
 * 全局 Shimeji 的无障碍服务.
 *
 * 用途:
 *  - 用户授权后, 启动 [ShimejiService] 后台渲染全局浮窗
 *  - 监听窗口变化, 收集当前前台 app 窗口的 bounds
 *  - 暴露最近一次窗口 bounds 给 [ShimejiService] 内的 mascot 用作"地面"
 *  - launcher 切换 / 锁屏检测, 调整 z-order (后续扩展)
 */
class ShimejiAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "onServiceConnected")
        val prefs = AppPreferences(this)
        if (prefs.petEnabled) {
            ShimejiService.start(this)
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        Log.i(TAG, "onUnbind")
        return super.onUnbind(intent)
    }

    override fun onInterrupt() { /* no-op */ }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                val root = try {
                    rootInActiveWindow
                } catch (_: Throwable) { null } ?: return
                val bounds = Rect()
                root.getBoundsInScreen(bounds)
                // 排除全屏根 (e.g. launcher 根) — 那个 bounds = 整个屏幕
                val screenBounds = android.graphics.Rect(0, 0, resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
                val isFullScreen = bounds.width() >= screenBounds.width() &&
                    bounds.height() >= screenBounds.height() - 1
                if (!isFullScreen && bounds.width() > 100 && bounds.height() > 100) {
                    ShimejiService.updateForegroundWindow(bounds)
                }
            }
        }
    }
}

private const val TAG = "ShimejiAcc"
