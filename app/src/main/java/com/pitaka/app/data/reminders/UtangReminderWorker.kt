package com.pitaka.app.data.reminders

import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pitaka.app.MainActivity
import com.pitaka.app.PitakaApplication
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.DebtDirection
import java.time.LocalDate

class UtangReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PitakaApplication ?: return Result.success()
        return PitakaReminderScheduler.runReminderWork(runAttemptCount) {
            checkAndNotify(
                context = applicationContext,
                debtRepository = app.container.debtRepository,
                settingsRepository = app.container.settingsRepository,
            )
        }
    }

    companion object {
        const val CHANNEL_ID = PitakaNotificationHelper.CHANNEL_UTANG_REMINDERS
        const val NOTIFICATION_ID = PitakaNotificationHelper.NOTIFICATION_ID_UTANG
        const val DEFAULT_REMIND_DAYS_BEFORE = 2

        internal suspend fun checkAndNotify(
            context: Context,
            debtRepository: DebtRepository,
            settingsRepository: SettingsRepository,
            todayEpochDay: Long = LocalDate.now().toEpochDay(),
        ): Boolean {
            if (!settingsRepository.utangRemindersEnabled.value) {
                return false
            }
            if (!PitakaNotificationHelper.canPostNotifications(context)) {
                return false
            }

            val dueDebts = debtRepository.getDueForReminder(
                todayEpochDay = todayEpochDay,
                remindDaysBefore = DEFAULT_REMIND_DAYS_BEFORE,
            )
            if (dueDebts.isEmpty()) {
                return false
            }

            val title: String
            val body: String
            val inboxLines: List<String>
            val inboxSummary: String?

            if (dueDebts.size == 1) {
                val item = dueDebts.first()
                val diff = (item.debt.dueEpochDay ?: todayEpochDay) - todayEpochDay
                val whenLabel = PitakaNotificationHelper.formatRelativeDueLabel(diff)
                if (item.debt.direction == DebtDirection.I_OWE) {
                    title = "Utang due: ${item.personName}"
                    body = "You owe ${Money.formatPhp(item.remainingCentavos)}, $whenLabel"
                } else {
                    title = "Utang to collect: ${item.personName}"
                    body = "Owes you ${Money.formatPhp(item.remainingCentavos)}, $whenLabel"
                }
                inboxLines = emptyList()
                inboxSummary = null
            } else {
                title = "${dueDebts.size} utang due soon"
                val iOwe = dueDebts.filter { it.debt.direction == DebtDirection.I_OWE }
                val owedToMe = dueDebts.filter { it.debt.direction == DebtDirection.OWED_TO_ME }
                val parts = buildList {
                    if (iOwe.isNotEmpty()) {
                        add("${iOwe.size} to pay (${Money.formatPhp(iOwe.sumOf { it.remainingCentavos })})")
                    }
                    if (owedToMe.isNotEmpty()) {
                        add("${owedToMe.size} to collect (${Money.formatPhp(owedToMe.sumOf { it.remainingCentavos })})")
                    }
                }
                body = parts.joinToString(", ")
                inboxLines = dueDebts.take(5).map { item ->
                    val diff = (item.debt.dueEpochDay ?: todayEpochDay) - todayEpochDay
                    val whenLabel = PitakaNotificationHelper.formatRelativeDueLabel(diff)
                    val verb = if (item.debt.direction == DebtDirection.I_OWE) "You owe" else "Owes you"
                    "${item.personName}: $verb ${Money.formatPhp(item.remainingCentavos)}, $whenLabel"
                }
                inboxSummary = if (dueDebts.size > 5) {
                    "+${dueDebts.size - 5} more utang"
                } else {
                    body
                }
            }

            val targetDirection = if (dueDebts.all { it.debt.direction == DebtDirection.OWED_TO_ME }) {
                DebtDirection.OWED_TO_ME.name
            } else {
                DebtDirection.I_OWE.name
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_START_TAB, "BILLS_UTANG")
                putExtra(MainActivity.EXTRA_DUES_SECTION, "UTANG")
                putExtra(MainActivity.EXTRA_DUES_DEBT_DIRECTION, targetDirection)
            }

            return PitakaNotificationHelper.postPrivateNotification(
                context = context,
                channelId = CHANNEL_ID,
                channelName = "Utang Reminders",
                channelDescription = "Local reminders for upcoming and overdue personal debts",
                notificationId = NOTIFICATION_ID,
                title = title,
                body = body,
                publicText = "Upcoming utang reminder",
                launchIntent = launchIntent,
                inboxLines = inboxLines,
                inboxSummary = inboxSummary,
            )
        }
    }
}
