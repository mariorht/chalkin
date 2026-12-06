package es.chalkin.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import es.chalkin.app.ChalkinApplication

class SyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? ChalkinApplication ?: return Result.failure()
        return try {
            app.syncRepository.syncPending()
            Result.success()
        } catch (error: Exception) {
            if (runAttemptCount < 5) Result.retry() else Result.failure()
        }
    }
}
