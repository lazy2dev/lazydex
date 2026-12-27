package app.lazydex.backup

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.lazydex.data.local.ThemePreferences
import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.repository.MediaRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.IOException
import java.util.concurrent.TimeUnit

class AutoBackupWorker(
    private val context: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(context, workerParams), KoinComponent {

    private val repository: MediaRepository by inject()
    private val themePreferences: ThemePreferences by inject()

    override suspend fun doWork(): ListenableWorker.Result {
        return BackupCoordinator.mutex.withLock {
            val prefs = themePreferences.autoBackupPreferences.first()
            executeAutoBackup(
                dirUri = prefs.dirUri,
                loadItems = { repository.getAll() },
                writeBackup = { uriString, items ->
                    val target = BackupManager.resolveAutoBackupTarget(uriString)
                        ?: throw SecurityException("Invalid auto-backup location")
                    BackupManager.exportAutoBackup(context, target, items)
                },
                onSuccess = { timestamp ->
                    themePreferences.setLastAutoBackupTimestamp(timestamp)
                },
            )
        }
    }

    companion object {
        const val TAG_AUTO = "AutoBackupWorker"
        const val DEFAULT_INTERVAL_HOURS = 12
        val INTERVAL_OPTIONS: List<Int> = listOf(0, 1, 3, 6, 12, 24, 48, 168)

        internal suspend fun executeAutoBackup(
            dirUri: String,
            loadItems: suspend () -> List<MediaItem>,
            writeBackup: suspend (String, List<MediaItem>) -> String,
            onSuccess: suspend (Long) -> Unit,
            nowMillis: Long = System.currentTimeMillis(),
        ): ListenableWorker.Result {
            if (dirUri.isBlank()) {
                return ListenableWorker.Result.failure()
            }
            val items = try {
                loadItems()
            } catch (e: SecurityException) {
                return ListenableWorker.Result.failure()
            } catch (e: IOException) {
                return ListenableWorker.Result.retry()
            }
            if (items.isEmpty()) {
                return ListenableWorker.Result.success()
            }

            return try {
                writeBackup(dirUri, items)
                onSuccess(nowMillis)
                ListenableWorker.Result.success()
            } catch (e: SecurityException) {
                ListenableWorker.Result.failure()
            } catch (e: IOException) {
                ListenableWorker.Result.retry()
            } catch (e: Exception) {
                ListenableWorker.Result.failure()
            }
        }

        fun setupTask(
            context: Context,
            intervalHours: Int,
            existingPolicy: ExistingPeriodicWorkPolicy = ExistingPeriodicWorkPolicy.UPDATE,
        ) {
            val workManager = WorkManager.getInstance(context)
            if (intervalHours > 0) {
                val constraints = Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .setRequiresStorageNotLow(true)
                    .build()

                val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(
                    intervalHours.toLong(),
                    TimeUnit.HOURS,
                    10,
                    TimeUnit.MINUTES,
                )
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
                    .setConstraints(constraints)
                    .addTag(TAG_AUTO)
                    .build()

                workManager.enqueueUniquePeriodicWork(TAG_AUTO, existingPolicy, request)
            } else {
                workManager.cancelUniqueWork(TAG_AUTO)
            }
        }
    }
}
