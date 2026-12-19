package com.pitaka.app.data.reminders

import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pitaka.app.MainActivity
import com.pitaka.app.PitakaApplication
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import java.time.LocalDate
import java.time.ZoneId

class DailyLoggingNudgeWorker(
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
        const val CHANNEL_ID = PitakaNotificationHelper.CHANNEL_DAILY_NUDGE
        const val NOTIFICATION_ID = PitakaNotificationHelper.NOTIFICATION_ID_DAILY_NUDGE

        internal suspend fun checkAndNotify(
            context: Context,
            transactionRepository: TransactionRepository,
            settingsRepository: SettingsRepository,
            today: LocalDate = LocalDate.now(),
            zoneId: ZoneId = ZoneId.systemDefault(),
        ): Boolean {
            if (!settingsRepository.dailyNudgeEnabled.value) {
                return false
            }
            if (!PitakaNotificationHelper.canPostNotifications(context)) {
                return false
            }
            if (transactionRepository.hasActivityOnDate(today, zoneId)) {
                return false
            }
            if (today.toEpochDay() in settingsRepository.noSpendEpochDays.value) {
                return false
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_START_TAB, "HOME")
                putExtra(MainActivity.EXTRA_OPEN_QUICK_ADD, true)
            }

            return PitakaNotificationHelper.postPrivateNotification(
                context = context,
                channelId = CHANNEL_ID,
                channelName = "Daily Check-in",
                channelDescription = "Optional evening reminder to log today's expenses",
                notificationId = NOTIFICATION_ID,
                title = "Log today's gastos?",
                body = "No entries yet today. Tap to log in seconds.",
                publicText = "Daily check-in reminder",
                launchIntent = launchIntent,
            )
        }
    }
}
