package com.pitaka.app.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pitaka.app.PitakaApplication

class CloudSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PitakaApplication ?: return Result.success()
        app.awaitInitialized()
        val outcome = app.container.cloudSyncManager.syncNow(SyncTrigger.BACKGROUND_WORKER)
        return when (outcome) {
            SyncRunOutcome.SYNCED,
            SyncRunOutcome.NO_OP,
            SyncRunOutcome.SIGNED_OUT,
            SyncRunOutcome.UNAVAILABLE,
            SyncRunOutcome.CONFLICT_AWAITING_USER -> Result.success()

            SyncRunOutcome.OFFLINE,
            SyncRunOutcome.RETRYABLE_ERROR -> {
                if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.success()
            }

            SyncRunOutcome.PERMANENT_ERROR -> Result.success()
        }
    }

    companion object {
        private const val MAX_RETRY_ATTEMPTS = 5
    }
}
