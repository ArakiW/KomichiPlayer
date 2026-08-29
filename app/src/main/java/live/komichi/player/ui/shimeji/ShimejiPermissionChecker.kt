package live.komichi.player.ui.shimeji

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import androidx.core.content.ContextCompat
import live.komichi.player.shimeji.ShimejiAccessibilityService

/**
 * 全局桌面 Shimeji 启动需要的 3 项权限的状态检查器.
 *
 * 抽出到独立对象, 以便 MainActivity 在启动时调用,
 * 也使 ShimejiPermissionActivity 里三项权限检查的代码不重复.
 */
object ShimejiPermissionChecker {

    /** 系统能否在其他应用上层绘制 (SYSTEM_ALERT_WINDOW) */
    fun canDrawOverlays(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else true

    /**
     * 是否已开启本 app 的无障示服务.
     *
     * 读 Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, 逐个比较 component.
     * 安卓上存的格式是 "pkg/component", 区分大小写.
     * 为了兼容不同 ROM, 又加上 endsWith 匹配.
     */
    fun isAccessibilityEnabled(context: Context): Boolean {
        val pkg = context.packageName
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        val expectedShort = "/$pkg/${ShimejiAccessibilityService::class.java.simpleName}"
        while (splitter.hasNext()) {
            val s = splitter.next()
            if (s.equals(pkg + "/live.komichi.player.shimeji.ShimejiAccessibilityService", ignoreCase = true)) {
                return true
            }
            if (s.endsWith(expectedShort, ignoreCase = true)) return true
            if (s.endsWith("/shimeji.ShimejiAccessibilityService", ignoreCase = true)) return true
        }
        return false
    }

    /** 是否已授予通知权限 (Android 13+ 才需要) */
    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /** 三项全部授权 → Shimeji 可以走 */
    fun isShimejiReady(context: Context): Boolean =
        canDrawOverlays(context) && isAccessibilityEnabled(context) && hasNotificationPermission(context)

    /**
     * 给 UI 用的类人语言描述, 什么项没开.
     * 例如: "无障示服务 + 通知权限"
     */
    fun missingLabels(context: Context): List<String> {
        val list = mutableListOf<String>()
        if (!canDrawOverlays(context)) list.add("显示在其他应用上层")
        if (!isAccessibilityEnabled(context)) list.add("无障示服务")
        if (!hasNotificationPermission(context)) list.add("通知权限")
        return list
    }
}
