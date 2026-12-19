package com.pitaka.app.data.reminders

import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pitaka.app.MainActivity
import com.pitaka.app.PitakaApplication
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.domain.calculator.Money
import java.time.LocalDate
import java.time.ZoneId

class WeeklyRecapWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PitakaApplication ?: return Result.success()
        return PitakaReminderScheduler.runReminderWork(runAttemptCount) {
            checkAndNotify(
                context = applicationContext,
                transactionRepository = app.container.transactionRepository,
                settingsRepository = app.container.settingsRepository,
            )
        }
    }

    companion object {
        const val CHANNEL_ID = PitakaNotificationHelper.CHANNEL_WEEKLY_RECAP
        const val NOTIFICATION_ID = PitakaNotificationHelper.NOTIFICATION_ID_WEEKLY_RECAP

        internal suspend fun checkAndNotify(
            context: Context,
            transactionRepository: TransactionRepository,
            settingsRepository: SettingsRepository,
            today: LocalDate = LocalDate.now(),
            zoneId: ZoneId = ZoneId.systemDefault(),
        ): Boolean {
            if (!settingsRepository.weeklyRecapEnabled.value) {
                return false
            }
            if (!PitakaNotificationHelper.canPostNotifications(context)) {
                return false
            }

            val snapshot = transactionRepository.getWeeklySpendingSnapshot(
                endDateInclusive = today,
                zoneId = zoneId,
            )
            if (snapshot.totalCount == 0) {
                return false
            }

            val title = "Weekly spending recap"
            val body = if (snapshot.expenseCount > 0) {
                val entryWord = if (snapshot.expenseCount == 1) "entry" else "entries"
                val topPart = snapshot.topCategories.firstOrNull()?.let {
                    ", top: ${it.categoryName}"
                }.orEmpty()
                "${Money.formatPhp(snapshot.expenseCentavos)} spent across ${snapshot.expenseCount} $entryWord$topPart"
            } else {
                "${Money.formatPhp(snapshot.incomeCentavos)} income logged, ₱0 spent this week"
            }

            val bigText = buildString {
                append(body)
                val topThree = snapshot.topCategories.take(3)
                if (topThree.isNotEmpty()) {
                    topThree.forEach { cat ->
                        append("\n• ")
                        append(cat.categoryName)
                        append(": ")
                        append(Money.formatPhp(cat.totalCentavos))
                    }
                }
                if (snapshot.incomeCentavos > 0L && snapshot.expenseCount > 0) {
                    append("\nIncome: ")
                    append(Money.formatPhp(snapshot.incomeCentavos))
                }
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_OPEN_INSIGHTS, true)
            }

            return PitakaNotificationHelper.postPrivateNotification(
                context = context,
                channelId = CHANNEL_ID,
                channelName = "Weekly Spending Recap",
                channelDescription = "Sunday summary of your weekly spending",
                notificationId = NOTIFICATION_ID,
                title = title,
                body = body,
                publicText = "Your weekly spending recap is ready",
                launchIntent = launchIntent,
                bigText = bigText,
            )
        }
    }
}
