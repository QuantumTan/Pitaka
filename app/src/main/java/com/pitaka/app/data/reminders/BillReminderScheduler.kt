package com.pitaka.app.data.reminders

import android.content.Context
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.ZonedDateTime

object BillReminderScheduler {
    fun computeInitialDelayMillis(
        now: ZonedDateTime,
        targetHour: Int,
    ): Long = PitakaReminderScheduler.computeInitialDelayMillis(now, targetHour)

    fun scheduleDaily(
        context: Context,
        enabled: Boolean = true,
        hourOfDay: Int = 8,
        replaceExisting: Boolean = false,
    ) {
        PitakaReminderScheduler.scheduleBillReminders(
            context = context,
            enabled = enabled,
            hourOfDay = hourOfDay,
            replaceExisting = replaceExisting,
        )
    }

    fun enqueueImmediateCheck(context: Context) {
        val request = OneTimeWorkRequestBuilder<BillReminderWorker>().build()
        WorkManager.getInstance(context.applicationContext).enqueue(request)
    }
}
