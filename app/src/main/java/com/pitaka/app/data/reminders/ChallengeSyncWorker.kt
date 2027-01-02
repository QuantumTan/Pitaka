package com.pitaka.app.data.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pitaka.app.PitakaApplication

/**
 * Periodic background worker that pulls shared Challenge Jar updates from Firestore
 * so friend joins, call-outs, slips, and deposits notify you even while Pitaka is closed.
 */
class ChallengeSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PitakaApplication ?: return Result.success()
        app.awaitInitialized()
        if (!app.container.settingsRepository.challengeRemindersEnabled.value) {
            return Result.success()
        }
        return PitakaReminderScheduler.runReminderWork(runAttemptCount) {
            app.container.challengeSyncManager.syncAllNow(forceNetworkAttempt = false)
        }
    }
}
