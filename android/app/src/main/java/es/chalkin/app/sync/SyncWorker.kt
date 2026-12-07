package es.chalkin.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import es.chalkin.app.ChalkinApplication
import es.chalkin.app.notifications.LocalNotifications

class SyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? ChalkinApplication ?: return Result.failure()
        return try {
            val outcome = app.syncRepository.syncPending()
            if (outcome.failed > 0) {
                LocalNotifications.notifySyncError(applicationContext, outcome.failed)
                if (runAttemptCount < 5) Result.retry() else Result.failure()
            } else {
                Result.success()
            }
        } catch (error: Exception) {
            if (runAttemptCount < 5) Result.retry() else Result.failure()
        }
    }
}
