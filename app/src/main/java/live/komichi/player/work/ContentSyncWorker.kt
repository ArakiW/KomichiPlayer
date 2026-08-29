package live.komichi.player.work

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import live.komichi.player.data.MusicRepository
import live.komichi.player.data.RemoteContentRepository
import java.util.concurrent.TimeUnit

/** Refreshes all public content snapshots even when the player UI is not open. */
class ContentSyncWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = try {
        val music = MusicRepository(applicationContext)
        val remote = RemoteContentRepository(applicationContext)
        music.fetchOnlinePlaylist()
        remote.fetchCovers()
        remote.fetchClips()
        remote.fetchRecommends()
        remote.fetchGallery()
        remote.fetchUpdates()
        Result.success()
    } catch (t: Throwable) {
        Log.w(TAG, "content refresh failed", t)
        Result.retry()
    }

    companion object {
        private const val TAG = "ContentSyncWorker"
        private const val UNIQUE_NAME = "komichi_public_content_sync"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ContentSyncWorker>(6, TimeUnit.HOURS)
                .setInitialDelay(10, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
