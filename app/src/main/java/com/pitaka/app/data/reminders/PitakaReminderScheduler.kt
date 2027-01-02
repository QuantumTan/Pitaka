package com.pitaka.app.data.reminders

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.domain.calculator.suspendRunCatching
import java.time.DayOfWeek
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object PitakaReminderScheduler {
    const val WORK_BILLS = "pitaka_daily_bill_reminders"
    const val WORK_UTANG = "pitaka_daily_utang_reminders"
    const val WORK_DAILY_NUDGE = "pitaka_daily_logging_nudge"
    const val WORK_WEEKLY_RECAP = "pitaka_weekly_spending_recap"
    const val WORK_SAVINGS = "pitaka_daily_savings_reminders"
    const val WORK_CHALLENGE_PENDING = "pitaka_daily_challenge_pending_reminders"
    const val WORK_CHALLENGE_SYNC = "pitaka_periodic_challenge_sync"

    private val MIN_INITIAL_DELAY_MILLIS = TimeUnit.MINUTES.toMillis(1)
    internal const val MAX_WORKER_RETRY_ATTEMPTS = 3

    internal suspend fun runReminderWork(
        runAttemptCount: Int,
        block: suspend () -> Unit,
    ): ListenableWorker.Result = suspendRunCatching {
        block()
    }.fold(
        onSuccess = { ListenableWorker.Result.success() },
        onFailure = {
            if (runAttemptCount < MAX_WORKER_RETRY_ATTEMPTS) {
                ListenableWorker.Result.retry()
            } else {
                ListenableWorker.Result.failure()
            }
        },
    )

    fun computeInitialDelayMillis(
        now: ZonedDateTime,
        targetHour: Int,
    ): Long {
        val clampedHour = targetHour.coerceIn(0, 23)
        val sameDayTarget = now.toLocalDate().atTime(clampedHour, 0).atZone(now.zone)
        val nextRun = if (now.hour < clampedHour) {
            sameDayTarget
        } else {
            sameDayTarget.plusDays(1)
        }
        val delayMillis = Duration.between(now, nextRun).toMillis()
        return delayMillis.coerceAtLeast(MIN_INITIAL_DELAY_MILLIS)
    }

    fun computeWeeklyInitialDelayMillis(
        now: ZonedDateTime,
        targetDay: DayOfWeek = DayOfWeek.SUNDAY,
        targetHour: Int,
    ): Long {
        val clampedHour = targetHour.coerceIn(0, 23)
        val rawDaysAhead = (targetDay.value - now.dayOfWeek.value + 7) % 7
        val candidate = now.toLocalDate()
            .plusDays(rawDaysAhead.toLong())
            .atTime(clampedHour, 0)
            .atZone(now.zone)
        val nextRun = if (rawDaysAhead == 0 && now.hour >= clampedHour) {
            candidate.plusWeeks(1)
        } else {
            candidate
        }
        val delayMillis = Duration.between(now, nextRun).toMillis()
        return delayMillis.coerceAtLeast(MIN_INITIAL_DELAY_MILLIS)
    }

    fun scheduleBillReminders(
        context: Context,
        enabled: Boolean,
        hourOfDay: Int = 8,
        replaceExisting: Boolean = false,
    ) = scheduleDailyWorker<BillReminderWorker>(
        context = context,
        uniqueWorkName = WORK_BILLS,
        enabled = enabled,
        hourOfDay = hourOfDay,
        replaceExisting = replaceExisting,
    )

    fun scheduleUtangReminders(
        context: Context,
        enabled: Boolean,
        hourOfDay: Int = 9,
        replaceExisting: Boolean = false,
    ) = scheduleDailyWorker<UtangReminderWorker>(
        context = context,
        uniqueWorkName = WORK_UTANG,
        enabled = enabled,
        hourOfDay = hourOfDay,
        replaceExisting = replaceExisting,
    )

    fun scheduleDailyNudge(
        context: Context,
        enabled: Boolean,
        hourOfDay: Int = 20,
        replaceExisting: Boolean = false,
    ) = scheduleDailyWorker<DailyLoggingNudgeWorker>(
        context = context,
        uniqueWorkName = WORK_DAILY_NUDGE,
        enabled = enabled,
        hourOfDay = hourOfDay,
        replaceExisting = replaceExisting,
    )

    fun scheduleWeeklyRecap(
        context: Context,
        enabled: Boolean,
        hourOfDay: Int = 18,
        replaceExisting: Boolean = false,
    ) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_WEEKLY_RECAP)
            return
        }
        val initialDelayMillis = computeWeeklyInitialDelayMillis(
            now = ZonedDateTime.now(),
            targetDay = DayOfWeek.SUNDAY,
            targetHour = hourOfDay,
        )
        val request = PeriodicWorkRequestBuilder<WeeklyRecapWorker>(7, TimeUnit.DAYS)
            .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            .build()
        val policy = if (replaceExisting) {
            ExistingPeriodicWorkPolicy.UPDATE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }
        workManager.enqueueUniquePeriodicWork(
            WORK_WEEKLY_RECAP,
            policy,
            request,
        )
    }

    fun scheduleSavingsReminders(
        context: Context,
        enabled: Boolean,
        hourOfDay: Int = 9,
        replaceExisting: Boolean = false,
    ) = scheduleDailyWorker<SavingsDeadlineWorker>(
        context = context,
        uniqueWorkName = WORK_SAVINGS,
        enabled = enabled,
        hourOfDay = hourOfDay,
        replaceExisting = replaceExisting,
    )

    fun scheduleChallengeReminders(
        context: Context,
        enabled: Boolean,
        hourOfDay: Int = 19,
        replaceExisting: Boolean = false,
    ) {
        scheduleDailyWorker<ChallengePendingReminderWorker>(
            context = context,
            uniqueWorkName = WORK_CHALLENGE_PENDING,
            enabled = enabled,
            hourOfDay = hourOfDay,
            replaceExisting = replaceExisting,
        )
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_CHALLENGE_SYNC)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val syncRequest = PeriodicWorkRequestBuilder<ChallengeSyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        val policy = if (replaceExisting) {
            ExistingPeriodicWorkPolicy.UPDATE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }
        workManager.enqueueUniquePeriodicWork(
            WORK_CHALLENGE_SYNC,
            policy,
            syncRequest,
        )
    }

    fun syncAllForCurrentZone(
        context: Context,
        settings: SettingsRepository,
        preferences: PitakaPreferences,
        currentZoneId: ZoneId = ZoneId.systemDefault(),
    ): Boolean = syncAllWithTimezone(
        preferences = preferences,
        currentZoneId = currentZoneId,
    ) { replaceExisting ->
        syncAll(
            context = context,
            settings = settings,
            replaceExisting = replaceExisting,
        )
    }

    internal fun syncAllWithTimezone(
        preferences: PitakaPreferences,
        currentZoneId: ZoneId = ZoneId.systemDefault(),
        schedule: (replaceExisting: Boolean) -> Unit,
    ): Boolean {
        val currentId = currentZoneId.id
        val lastZoneId = preferences.getLastScheduledReminderZoneId()
        val zoneChanged = lastZoneId != currentId
        schedule(zoneChanged)
        preferences.setLastScheduledReminderZoneId(currentId)
        return zoneChanged
    }

    fun syncAll(
        context: Context,
        settings: SettingsRepository,
        replaceExisting: Boolean = false,
    ) {
        scheduleBillReminders(
            context = context,
            enabled = settings.billRemindersEnabled.value,
            hourOfDay = settings.billReminderHour.value,
            replaceExisting = replaceExisting,
        )
        scheduleUtangReminders(
            context = context,
            enabled = settings.utangRemindersEnabled.value,
            hourOfDay = settings.utangReminderHour.value,
            replaceExisting = replaceExisting,
        )
        scheduleDailyNudge(
            context = context,
            enabled = settings.dailyNudgeEnabled.value,
            hourOfDay = settings.dailyNudgeHour.value,
            replaceExisting = replaceExisting,
        )
        scheduleWeeklyRecap(
            context = context,
            enabled = settings.weeklyRecapEnabled.value,
            hourOfDay = settings.weeklyRecapHour.value,
            replaceExisting = replaceExisting,
        )
        scheduleSavingsReminders(
            context = context,
            enabled = settings.savingsRemindersEnabled.value,
            hourOfDay = settings.savingsReminderHour.value,
            replaceExisting = replaceExisting,
        )
        scheduleChallengeReminders(
            context = context,
            enabled = settings.challengeRemindersEnabled.value,
            hourOfDay = settings.challengeReminderHour.value,
            replaceExisting = replaceExisting,
        )
    }

    private inline fun <reified W : ListenableWorker> scheduleDailyWorker(
        context: Context,
        uniqueWorkName: String,
        enabled: Boolean,
        hourOfDay: Int,
        replaceExisting: Boolean,
    ) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(uniqueWorkName)
            return
        }
        val initialDelayMillis = computeInitialDelayMillis(
            now = ZonedDateTime.now(),
            targetHour = hourOfDay,
        )
        val request = PeriodicWorkRequestBuilder<W>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            .build()
        val policy = if (replaceExisting) {
            ExistingPeriodicWorkPolicy.UPDATE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }
        workManager.enqueueUniquePeriodicWork(
            uniqueWorkName,
            policy,
            request,
        )
    }
}
