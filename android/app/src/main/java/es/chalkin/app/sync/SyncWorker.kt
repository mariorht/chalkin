package es.chalkin.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import es.chalkin.app.ChalkinApplication
import es.chalkin.app.notifications.LocalNotifications
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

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
                // Individual session errors from /api/sync are permanent payload/validation errors;
                // do not spin retrying them 5 times.
                Result.failure()
            } else {
                Result.success()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (http: HttpException) {
            val code = http.code()
            val transient = code == 408 || code == 429 || code >= 500
            if (transient && runAttemptCount < 5) Result.retry() else Result.failure()
        } catch (_: Exception) {
            if (runAttemptCount < 5) Result.retry() else Result.failure()
        }
    }
}
