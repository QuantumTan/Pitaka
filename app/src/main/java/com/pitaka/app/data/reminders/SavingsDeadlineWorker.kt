package com.pitaka.app.data.reminders

import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pitaka.app.MainActivity
import com.pitaka.app.PitakaApplication
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.SavingsGoalProgress
import java.time.LocalDate
import kotlin.math.roundToInt

class SavingsDeadlineWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PitakaApplication ?: return Result.success()
        return PitakaReminderScheduler.runReminderWork(runAttemptCount) {
            checkAndNotify(
                context = applicationContext,
                savingsRepository = app.container.savingsRepository,
                settingsRepository = app.container.settingsRepository,
            )
        }
    }

    companion object {
        const val CHANNEL_ID = PitakaNotificationHelper.CHANNEL_SAVINGS_REMINDERS
        const val NOTIFICATION_ID = PitakaNotificationHelper.NOTIFICATION_ID_SAVINGS
        const val DEFAULT_REMIND_DAYS_BEFORE = 7

        internal suspend fun checkAndNotify(
            context: Context,
            savingsRepository: SavingsRepository,
            settingsRepository: SettingsRepository,
            todayEpochDay: Long = LocalDate.now().toEpochDay(),
        ): Boolean {
            if (!settingsRepository.savingsRemindersEnabled.value) {
                return false
            }
            if (!PitakaNotificationHelper.canPostNotifications(context)) {
                return false
            }

            val dueGoals = savingsRepository.getDeadlinesDueForReminder(
                todayEpochDay = todayEpochDay,
                remindDaysBefore = DEFAULT_REMIND_DAYS_BEFORE,
            )
            if (dueGoals.isEmpty()) {
                return false
            }

            val title: String
            val body: String
            val inboxLines: List<String>
            val inboxSummary: String?

            if (dueGoals.size == 1) {
                val item = dueGoals.first()
                title = "Alkansya deadline: ${item.goal.name}"
                body = formatGoalSummary(item, todayEpochDay)
                inboxLines = emptyList()
                inboxSummary = null
            } else {
                title = "${dueGoals.size} Alkansya deadlines near"
                body = dueGoals.take(3).joinToString(", ") { it.goal.name }
                inboxLines = dueGoals.take(5).map { item ->
                    "${item.goal.name}: ${formatGoalSummary(item, todayEpochDay)}"
                }
                inboxSummary = if (dueGoals.size > 5) {
                    "+${dueGoals.size - 5} more goals"
                } else {
                    null
                }
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_START_TAB, "SAVINGS")
            }

            return PitakaNotificationHelper.postPrivateNotification(
                context = context,
                channelId = CHANNEL_ID,
                channelName = "Alkansya Deadlines",
                channelDescription = "Reminders for approaching savings goal target dates",
                notificationId = NOTIFICATION_ID,
                title = title,
                body = body,
                publicText = "Alkansya goal deadline reminder",
                launchIntent = launchIntent,
                inboxLines = inboxLines,
                inboxSummary = inboxSummary,
            )
        }

        private fun formatGoalSummary(
            item: SavingsGoalProgress,
            todayEpochDay: Long,
        ): String {
            val diff = (item.goal.deadlineEpochDay ?: todayEpochDay) - todayEpochDay
            val whenLabel = when {
                diff < 0L -> "Target date passed (${-diff}d ago)"
                diff == 0L -> "Target date today"
                diff == 1L -> "1d left"
                else -> "${diff}d left"
            }
            val target = item.goal.targetCentavos
            return if (target != null && target > 0L) {
                val remaining = (target - item.allocatedCentavos).coerceAtLeast(0L)
                val pct = ((item.allocatedCentavos.toFloat() / target.toFloat()) * 100f)
                    .roundToInt()
                    .coerceIn(0, 100)
                "${Money.formatPhp(remaining)} left ($pct%), $whenLabel"
            } else {
                "${Money.formatPhp(item.allocatedCentavos)} saved, $whenLabel"
            }
        }
    }
}
