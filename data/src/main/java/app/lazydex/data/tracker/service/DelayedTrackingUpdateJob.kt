package app.lazydex.data.tracker.service

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.lazydex.data.local.dao.MediaLinkDao
import app.lazydex.data.tracker.anilist.AnilistTokenStore
import app.lazydex.data.tracker.sync.AnilistSyncEngine
import app.lazydex.data.tracker.sync.TrackChapter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

class DelayedTrackingUpdateJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams), KoinComponent {

    private val delayedTrackingStore: DelayedTrackingStore by inject()
    private val trackChapter: TrackChapter by inject()
    private val syncEngine: AnilistSyncEngine by inject()
    private val mediaLinkDao: MediaLinkDao by inject()
    private val tokenStore: AnilistTokenStore by inject()

    override suspend fun doWork(): Result {
        return processQueue(
            context = context,
            runAttemptCount = runAttemptCount,
            delayedTrackingStore = delayedTrackingStore,
            trackChapter = trackChapter,
            syncEngine = syncEngine,
            mediaLinkDao = mediaLinkDao,
            tokenStore = tokenStore,
        )
    }

    companion object {
        private const val TAG = "DelayedTrackingUpdate"

        internal suspend fun processQueue(
            context: Context,
            runAttemptCount: Int,
            delayedTrackingStore: DelayedTrackingStore,
            trackChapter: TrackChapter,
            syncEngine: AnilistSyncEngine,
            mediaLinkDao: MediaLinkDao? = null,
            tokenStore: AnilistTokenStore? = null,
            ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        ): Result = withContext(ioDispatcher) {
            if (runAttemptCount > 3) {
                return@withContext Result.failure()
            }

            if (tokenStore != null && !tokenStore.isLoggedIn) {
                delayedTrackingStore.getItems().forEach { delayedTrackingStore.remove(it.mediaId) }
                return@withContext Result.success()
            }

            val items = delayedTrackingStore.getItems()
            for (item in items) {
                if (mediaLinkDao != null) {
                    val hasLinked = mediaLinkDao.getByMediaId(item.mediaId).any {
                        it.providerId == AnilistSyncEngine.PROVIDER_ID && it.state == "LINKED"
                    }
                    if (!hasLinked) {
                        delayedTrackingStore.remove(item.mediaId)
                        continue
                    }
                }
                when {
                    item.status != null -> {
                        if (syncEngine.pushDirtyItem(item.mediaId)) {
                            delayedTrackingStore.remove(item.mediaId)
                        }
                    }
                    item.lastProgressRead != null -> {
                        trackChapter.await(
                            context,
                            item.mediaId,
                            item.lastProgressRead.toDouble(),
                            setupJobOnFailure = false
                        )
                    }
                    else -> delayedTrackingStore.remove(item.mediaId)
                }
            }

            // Also sweep any remaining dirty links
            syncEngine.pushDirtyLinks()

            if (delayedTrackingStore.getItems().isEmpty()) Result.success() else Result.retry()
        }

        fun setupTask(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<DelayedTrackingUpdateJob>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .addTag(TAG)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                TAG,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
