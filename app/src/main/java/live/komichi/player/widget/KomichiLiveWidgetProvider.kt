package live.komichi.player.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import live.komichi.player.util.BilibiliNavigation
import live.komichi.player.i18n.AppLanguageManager
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import live.komichi.player.MainActivity
import live.komichi.player.R
import live.komichi.player.data.BilibiliLiveRepository

/**
 * 小路 B 站直播状态桌面小部件 —— 6 种尺寸共用 base class.
 *
 *   1x1  头像 + 状态圆点
 *   1x2  头像 + 状态文字 (竖向)
 *   2x1  头像 + 状态文字 (横向)
 *   2x2  头像 + 状态 + 房间号
 *   4x1  头像 + 状态 + 房间号 (横长)
 *   4x2  头像 + 状态 + 房间号 + 标题 (横长大)
 *
 * 刷新触发:
 *   - onUpdate: 系统周期 (10min+ 一次)
 *   - 主动调 [KomichiLiveWidgetUpdater.updateAll] (B 站状态变化时)
 *
 * 内容源: [BilibiliLiveRepository.fetchLiveStatus] (60s 缓存)
 *
 * 点击 → 跳 B 站直播间 live.bilibili.com/{roomId}
 */
open class KomichiLiveWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            updateOne(context, appWidgetManager, id)
        }
    }

    private fun updateOne(
        context: Context,
        manager: AppWidgetManager,
        widgetId: Int
    ) {
        val info = manager.getAppWidgetInfo(widgetId) ?: return
        val layoutId = info.initialLayout
        val rv = RemoteViews(context.packageName, layoutId)

        // 同步取缓存 (60s 内), 不阻塞 widget 更新
        val status = BilibiliLiveRepository.cached
            ?: BilibiliLiveRepository.LiveStatus(
                isLive = false,
                roomId = 1700301235L,
                title = "四时小路直播间",
                coverUrl = null
            )

        when (layoutId) {
            R.layout.widget_1x1 -> render1x1(context, rv, status, widgetId)
            R.layout.widget_1x2 -> render1x2(context, rv, status, widgetId)
            R.layout.widget_2x1 -> render2x1(context, rv, status, widgetId)
            R.layout.widget_2x2 -> render2x2(context, rv, status, widgetId)
            R.layout.widget_4x1 -> render4x1(context, rv, status, widgetId)
            R.layout.widget_4x2 -> render4x2(context, rv, status, widgetId)
        }
        manager.updateAppWidget(widgetId, rv)
    }

    // ───── 6 种尺寸渲染 ─────

    private fun render1x1(ctx: Context, rv: RemoteViews, s: BilibiliLiveRepository.LiveStatus, id: Int) {
        applyClick(ctx, rv, s, id)
        rv.setViewVisibility(R.id.status_dot, View.VISIBLE)
        rv.setImageViewResource(
            R.id.status_dot,
            if (s.isLive) R.drawable.ic_live_dot_red else R.drawable.ic_live_dot_gray
        )
    }

    private fun render1x2(ctx: Context, rv: RemoteViews, s: BilibiliLiveRepository.LiveStatus, id: Int) {
        applyClick(ctx, rv, s, id)
        rv.setImageViewResource(
            R.id.status_dot,
            if (s.isLive) R.drawable.ic_live_dot_red else R.drawable.ic_live_dot_gray
        )
        rv.setTextViewText(
            R.id.status_text,
            AppLanguageManager.translate(ctx, if (s.isLive) "直播中" else "未开播")
        )
        rv.setTextColor(R.id.status_text, ctx.resources.getColor(
            if (s.isLive) R.color.widget_live_red else R.color.widget_offline_gray,
            null
        ))
    }

    private fun render2x1(ctx: Context, rv: RemoteViews, s: BilibiliLiveRepository.LiveStatus, id: Int) {
        applyClick(ctx, rv, s, id)
        rv.setImageViewResource(
            R.id.status_dot,
            if (s.isLive) R.drawable.ic_live_dot_red else R.drawable.ic_live_dot_gray
        )
        rv.setTextViewText(
            R.id.status_text,
            AppLanguageManager.translate(ctx, if (s.isLive) "小路正在直播中" else "小路今天还没开播")
        )
    }

    private fun render2x2(ctx: Context, rv: RemoteViews, s: BilibiliLiveRepository.LiveStatus, id: Int) {
        applyClick(ctx, rv, s, id)
        rv.setImageViewResource(
            R.id.status_dot,
            if (s.isLive) R.drawable.ic_live_dot_red else R.drawable.ic_live_dot_gray
        )
        rv.setTextViewText(
            R.id.status_text,
            AppLanguageManager.translate(ctx, if (s.isLive) "正在直播中" else "未开播")
        )
        rv.setTextViewText(
            R.id.room_text,
            AppLanguageManager.translate(ctx, "房间 #${s.roomId}")
        )
        rv.setTextViewText(
            R.id.title_text,
            s.title
        )
    }

    private fun render4x1(ctx: Context, rv: RemoteViews, s: BilibiliLiveRepository.LiveStatus, id: Int) {
        applyClick(ctx, rv, s, id)
        rv.setImageViewResource(
            R.id.status_dot,
            if (s.isLive) R.drawable.ic_live_dot_red else R.drawable.ic_live_dot_gray
        )
        rv.setTextViewText(
            R.id.status_text,
            AppLanguageManager.translate(ctx, if (s.isLive) "小路正在直播中 · 点击进入" else "小路今天还没开播 · 订阅提醒")
        )
        rv.setTextViewText(
            R.id.room_text,
            AppLanguageManager.translate(ctx, "房间 #${s.roomId}")
        )
    }

    private fun render4x2(ctx: Context, rv: RemoteViews, s: BilibiliLiveRepository.LiveStatus, id: Int) {
        applyClick(ctx, rv, s, id)
        rv.setImageViewResource(
            R.id.status_dot,
            if (s.isLive) R.drawable.ic_live_dot_red else R.drawable.ic_live_dot_gray
        )
        rv.setTextViewText(
            R.id.status_text,
            AppLanguageManager.translate(ctx, if (s.isLive) "小路正在直播中 · 点击进入直播间" else "小路今天还没开播")
        )
        rv.setTextViewText(
            R.id.room_text,
            AppLanguageManager.translate(ctx, "房间 #${s.roomId}")
        )
        rv.setTextViewText(
            R.id.title_text,
            s.title
        )
    }

    /**
     * 整个 widget 点击 → 直接跳 B 站直播间 (web URL 唤起 B 站 App / 浏览器).
     */
    private fun applyClick(ctx: Context, rv: RemoteViews, s: BilibiliLiveRepository.LiveStatus, id: Int) {
        val launchIntent = BilibiliNavigation.liveRoomIntent(ctx, s.roomId)
        val pi = PendingIntent.getActivity(
            ctx, id, launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // 整个 widget 背景 + 头像可点
        rv.setOnClickPendingIntent(R.id.widget_root, pi)
        rv.setOnClickPendingIntent(R.id.avatar, pi)
    }
}
