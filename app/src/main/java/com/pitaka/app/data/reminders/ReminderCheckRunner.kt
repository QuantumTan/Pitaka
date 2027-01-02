package com.pitaka.app.data.reminders

import android.content.Context
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.ChallengeRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.domain.model.ReminderCheckResult
import com.pitaka.app.domain.model.ReminderKind
import java.time.LocalDate

class ReminderCheckRunner(
    private val context: Context,
    private val billRepository: BillRepository,
    private val debtRepository: DebtRepository,
    private val savingsRepository: SavingsRepository,
    private val settingsRepository: SettingsRepository,
    private val challengeRepository: ChallengeRepository? = null,
) {
    suspend fun checkDueRemindersNow(
        todayEpochDay: Long = LocalDate.now().toEpochDay(),
    ): ReminderCheckResult {
        if (!PitakaNotificationHelper.canPostNotifications(context)) {
            return ReminderCheckResult(permissionMissing = true, postedKinds = emptyList())
        }

        val posted = buildList {
            if (BillReminderWorker.checkAndNotify(context, billRepository, settingsRepository, todayEpochDay)) {
                add(ReminderKind.BILLS)
            }
            if (UtangReminderWorker.checkAndNotify(context, debtRepository, settingsRepository, todayEpochDay)) {
                add(ReminderKind.UTANG)
            }
            if (SavingsDeadlineWorker.checkAndNotify(context, savingsRepository, settingsRepository, todayEpochDay)) {
                add(ReminderKind.SAVINGS_DEADLINE)
            }
            if (challengeRepository != null &&
                ChallengePendingReminderWorker.checkAndNotify(context, challengeRepository, settingsRepository)
            ) {
                add(ReminderKind.CHALLENGE_JAR)
            }
        }

        return ReminderCheckResult(
            permissionMissing = false,
            postedKinds = posted,
        )
    }

    fun sendTestNotification(): Boolean = PitakaNotificationHelper.postTestNotification(context)
}
