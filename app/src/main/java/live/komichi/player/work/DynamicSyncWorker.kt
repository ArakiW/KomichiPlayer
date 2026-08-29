package live.komichi.player.work

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import live.komichi.player.MainActivity
import live.komichi.player.data.AppPreferences
import live.komichi.player.data.BilibiliDynamicRepository
import live.komichi.player.data.BilibiliLiveRepository
import live.komichi.player.data.BilibiliReplyRepository
import live.komichi.player.data.ReplyItem
import java.util.concurrent.TimeUnit

/**
 * 周期同步 B 站最新动态 + 回复:
 *  1. 拉最近 15 条动态
 *  2. 跟 prefs.notifiedDynamicIds 比对 → 对新动态发通知
 *  3. 对每条 dynamic 拉最新回复列表, 比对 replyCountByDynamic → 增加就合并推一条 "N 条新回复"
 *  4. 持久化 lastDynamicSyncAt + notifiedDynamicIds + replyCountByDynamic + notifiedReplyRpids
 *
 *  - 周期: 30 分钟 (WorkManager periodic 最小 15 分钟)
 *  - 约束: 需要网络
 *  - 策略: KEEP (用户已开过后, 不要因进程被回收重设过期时间)
 */
class DynamicSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val prefs = AppPreferences(ctx)
        if (!prefs.dynamicSyncEnabled) {
            return Result.success()   // 用户关了
        }
        return try {
            // Worker 可能在开机后、MainActivity 尚未启动时运行，不能依赖 Activity
            // 去初始化静态 cookie。
            AppPreferences.sBilibiliSessdata = prefs.bilibiliSessdata

            // 动态流不保证一定产生“开播动态”，单独轮询直播状态，并仅在状态
            // 从未开播变为开播时通知一次。网络失败时不覆盖旧状态。
            val live = BilibiliLiveRepository.fetchLiveStatus(force = true)
            if (live.sourceAvailable) {
                if (live.isLive && !prefs.lastKnownLive) {
                    DynamicNotifier.notifyLive(ctx, live)
                }
                prefs.lastKnownLive = live.isLive
            }

            val dynamicRepo = BilibiliDynamicRepository()
            val replyRepo = BilibiliReplyRepository()

            // 1) 拉动态
            val items = dynamicRepo.fetchLatest(countLimit = 15)
            val notifiedDyn = prefs.notifiedDynamicIds
            val fresh = items.filter { it.id !in notifiedDyn }
            if (fresh.isNotEmpty()) {
                fresh.sortedBy { it.timestamp }.forEach { item ->
                    DynamicNotifier.notify(ctx, item)
                }
                prefs.notifiedDynamicIds = notifiedDyn + fresh.map { it.id }
            }

            // 2) 拉每条 dynamic 的回复, 对比上次记录的 count
            val oldCounts = prefs.replyCountByDynamic
            val newCounts = HashMap<String, Int>()
            val notifiedReplies = prefs.notifiedReplyRpids.toMutableSet()
            // 收集新回复 (用于后续通知合并)
            val newReplies = ArrayList<ReplyItem>()

            for (item in items) {
                if (item.type == "live") continue  // 直播不查回复
                val result = replyRepo.fetchReplies(item.id, sort = 2, ps = 30)
                newCounts[item.id] = result.totalCount
                val old = oldCounts[item.id] ?: 0
                if (result.totalCount > old) {
                    // 找当前页里没通知过的 rpid
                    result.replies.sortedByDescending { it.timestamp }.forEach { r ->
                        if (r.rpid.toString() !in notifiedReplies && newReplies.size < 8) {
                            newReplies += r
                            notifiedReplies += r.rpid.toString()
                        }
                    }
                }
            }

            if (newReplies.isNotEmpty()) {
                ReplyNotifier.notifyNewReplies(ctx, newReplies, items)
            }

            prefs.replyCountByDynamic = newCounts
            prefs.notifiedReplyRpids = notifiedReplies
            prefs.lastDynamicSyncAt = System.currentTimeMillis()
            Result.success()
        } catch (t: Throwable) {
            Log.w(TAG, "sync failed", t)
            // 失败重试 (WorkManager 自带退避)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "DynamicSync"
        private const val UNIQUE_NAME = "komichi_dynamic_sync"

        /** 在 App 启动时调用一次, 注册周期任务. */
        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<DynamicSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setInitialDelay(2, TimeUnit.MINUTES)   // 安装/启动后 2 分钟先跑一次
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        /** 用户在设置里关闭同步时调用. */
        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
        }
    }
}
