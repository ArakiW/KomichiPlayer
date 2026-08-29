package live.komichi.player.util

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * B 站页面跳转的唯一入口。
 *
 * 已安装 B 站时优先走其原生 scheme；否则回退到 HTTPS。这样播放器、通知和
 * 桌面小组件不会各自维护一套容易失效的 Intent 映射。
 */
object BilibiliNavigation {
    const val BILI_PACKAGE = "tv.danmaku.bili"
    const val KOMICHI_MID = 1512246445L
    const val KOMICHI_ROOM_ID = 1700301235L

    fun liveRoomIntent(context: Context, roomId: Long = KOMICHI_ROOM_ID): Intent =
        preferredIntent(
            context = context,
            appUri = "bilibili://live/$roomId",
            webUri = "https://live.bilibili.com/$roomId"
        )

    fun userSpaceIntent(context: Context, mid: Long = KOMICHI_MID): Intent =
        preferredIntent(
            context = context,
            appUri = "bilibili://space/$mid",
            webUri = "https://space.bilibili.com/$mid"
        )

    fun urlIntent(context: Context, url: String): Intent {
        val uri = Uri.parse(url)
        val host = uri.host.orEmpty()
        return when {
            host == "live.bilibili.com" -> {
                val roomId = uri.pathSegments.firstOrNull()?.toLongOrNull() ?: KOMICHI_ROOM_ID
                liveRoomIntent(context, roomId)
            }
            host == "space.bilibili.com" -> {
                val mid = uri.pathSegments.firstOrNull()?.toLongOrNull() ?: KOMICHI_MID
                userSpaceIntent(context, mid)
            }
            host.endsWith("bilibili.com") || host == "b23.tv" ->
                Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackageIfResolvable(context, BILI_PACKAGE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            else -> Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun openLiveRoom(context: Context, roomId: Long = KOMICHI_ROOM_ID): Boolean =
        start(context, liveRoomIntent(context, roomId))

    fun openUserSpace(context: Context, mid: Long = KOMICHI_MID): Boolean =
        start(context, userSpaceIntent(context, mid))

    fun openUrl(context: Context, url: String): Boolean = start(context, urlIntent(context, url))

    private fun preferredIntent(context: Context, appUri: String, webUri: String): Intent {
        val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(appUri)).apply {
            setPackage(BILI_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (appIntent.resolveActivity(context.packageManager) != null) return appIntent
        return Intent(Intent.ACTION_VIEW, Uri.parse(webUri)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun Intent.setPackageIfResolvable(context: Context, packageName: String) {
        val packaged = Intent(this).setPackage(packageName)
        if (packaged.resolveActivity(context.packageManager) != null) setPackage(packageName)
    }

    private fun start(context: Context, intent: Intent): Boolean = runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
