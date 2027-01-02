package com.pitaka.app.data.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pitaka.app.PitakaApplication
import com.pitaka.app.data.repository.ChallengeRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.domain.calculator.Money
import kotlinx.coroutines.flow.first

class ChallengePendingReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PitakaApplication ?: return Result.success()
        app.awaitInitialized()
        return PitakaReminderScheduler.runReminderWork(runAttemptCount) {
            checkAndNotify(
                context = applicationContext,
                challengeRepository = app.container.challengeRepository,
                settingsRepository = app.container.settingsRepository,
            )
        }
    }

    companion object {
        const val CHANNEL_ID = ChallengeNotificationHelper.CHANNEL_ID
        const val NOTIFICATION_ID = PitakaNotificationHelper.NOTIFICATION_ID_CHALLENGE_PENDING

        internal suspend fun checkAndNotify(
            context: Context,
            challengeRepository: ChallengeRepository,
            settingsRepository: SettingsRepository,
        ): Boolean {
            if (!settingsRepository.challengeRemindersEnabled.value) {
                return false
            }
            if (!PitakaNotificationHelper.canPostNotifications(context)) {
                return false
            }

            val summariesWithPending = challengeRepository.observeActiveChallengesWithSummary()
                .first()
                .filter { it.myPendingCentavos > 0L && it.pendingMineCount > 0 }
            if (summariesWithPending.isEmpty()) {
                return false
            }

            val totalPendingCentavos = summariesWithPending.sumOf { it.myPendingCentavos }
            val totalSlipCount = summariesWithPending.sumOf { it.pendingMineCount }
            val single = summariesWithPending.singleOrNull()

            val title = if (single != null) {
                "Pending deposit in ${single.jar.title}"
            } else {
                "Pending Challenge Jar deposits"
            }

            val body = if (single != null) {
                val slipWord = if (single.pendingMineCount == 1) "slip" else "slips"
                "${Money.formatPhp(single.myPendingCentavos)} across ${single.pendingMineCount} $slipWord waiting to deposit into Alkansya."
            } else {
                val slipWord = if (totalSlipCount == 1) "slip" else "slips"
                "${Money.formatPhp(totalPendingCentavos)} across $totalSlipCount $slipWord in ${summariesWithPending.size} challenge jars."
            }

            val inboxLines = if (summariesWithPending.size > 1) {
                summariesWithPending.take(5).map { s ->
                    val slipWord = if (s.pendingMineCount == 1) "slip" else "slips"
                    "${s.jar.title}: ${Money.formatPhp(s.myPendingCentavos)} (${s.pendingMineCount} $slipWord)"
                }
            } else {
                emptyList()
            }

            return PitakaNotificationHelper.postPrivateNotification(
                context = context,
                channelId = CHANNEL_ID,
                channelName = ChallengeNotificationHelper.CHANNEL_NAME,
                channelDescription = ChallengeNotificationHelper.CHANNEL_DESCRIPTION,
                notificationId = NOTIFICATION_ID,
                title = title,
                body = body,
                publicText = "Challenge Jar deposit reminder",
                launchIntent = ChallengeNotificationHelper.buildLaunchIntent(
                    context = context,
                    challengeId = single?.jar?.id,
                ),
                inboxLines = inboxLines,
                inboxSummary = if (summariesWithPending.size > 1) "${Money.formatPhp(totalPendingCentavos)} total pending" else null,
                bigText = if (single != null) body else null,
            )
        }
    }
}
