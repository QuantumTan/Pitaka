package com.pitaka.app.data.reminders

import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pitaka.app.MainActivity
import com.pitaka.app.PitakaApplication
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.domain.calculator.Money
import java.time.LocalDate

class BillReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PitakaApplication ?: return Result.success()
        return PitakaReminderScheduler.runReminderWork(runAttemptCount) {
            checkAndNotify(
                context = applicationContext,
                billRepository = app.container.billRepository,
                settingsRepository = app.container.settingsRepository,
            )
        }
    }

    companion object {
        const val CHANNEL_ID = PitakaNotificationHelper.CHANNEL_BILL_REMINDERS
        const val NOTIFICATION_ID = PitakaNotificationHelper.NOTIFICATION_ID_BILLS

        internal suspend fun checkAndNotify(
            context: Context,
            billRepository: BillRepository,
            settingsRepository: SettingsRepository,
            todayEpochDay: Long = LocalDate.now().toEpochDay(),
        ): Boolean {
            if (!settingsRepository.billRemindersEnabled.value) {
                return false
            }
            if (!PitakaNotificationHelper.canPostNotifications(context)) {
                return false
            }

            val dueBills = billRepository.getDueForReminder(todayEpochDay)
            if (dueBills.isEmpty()) {
                return false
            }

            val title = if (dueBills.size == 1) {
                "Bill due: ${dueBills.first().rule.title}"
            } else {
                "${dueBills.size} bills due soon"
            }

            val totalDue = dueBills.sumOf { it.occurrence.expectedAmountCentavos }
            val body = if (dueBills.size == 1) {
                val item = dueBills.first()
                val whenLabel = PitakaNotificationHelper.formatRelativeDueLabel(
                    item.occurrence.dueEpochDay - todayEpochDay,
                )
                "${Money.formatPhp(item.occurrence.expectedAmountCentavos)}, $whenLabel"
            } else {
                val preview = dueBills.take(3).joinToString(", ") { it.rule.title }
                "${Money.formatPhp(totalDue)} total: $preview"
            }

            val inboxLines = if (dueBills.size > 1) {
                dueBills.take(5).map { item ->
                    val whenLabel = PitakaNotificationHelper.formatRelativeDueLabel(
                        item.occurrence.dueEpochDay - todayEpochDay,
                    )
                    "${item.rule.title}: ${Money.formatPhp(item.occurrence.expectedAmountCentavos)}, $whenLabel"
                }
            } else {
                emptyList()
            }
            val inboxSummary = when {
                dueBills.size > 5 -> "+${dueBills.size - 5} more bills"
                dueBills.size > 1 -> "${Money.formatPhp(totalDue)} total"
                else -> null
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_START_TAB, "BILLS_UTANG")
                putExtra(MainActivity.EXTRA_DUES_SECTION, "BILLS")
            }

            return PitakaNotificationHelper.postPrivateNotification(
                context = context,
                channelId = CHANNEL_ID,
                channelName = "Bill Reminders",
                channelDescription = "Local reminders for upcoming and overdue bills",
                notificationId = NOTIFICATION_ID,
                title = title,
                body = body,
                publicText = "Upcoming bill reminder",
                launchIntent = launchIntent,
                inboxLines = inboxLines,
                inboxSummary = inboxSummary,
            )
        }
    }
}
