package com.pitaka.app.data.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pitaka.app.MainActivity
import com.pitaka.app.PitakaApplication
import com.pitaka.app.domain.calculator.Money
import java.time.LocalDate

class BillReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!canPostNotifications(applicationContext)) {
            return Result.success()
        }

        val app = applicationContext as? PitakaApplication ?: return Result.success()
        val todayEpochDay = LocalDate.now().toEpochDay()
        val dueBills = app.container.billRepository.getDueForReminder(todayEpochDay)
        if (dueBills.isEmpty()) {
            return Result.success()
        }

        ensureChannel(applicationContext)

        val title = if (dueBills.size == 1) {
            "Bill due: ${dueBills.first().rule.title}"
        } else {
            "${dueBills.size} bills due soon"
        }

        val totalDue = dueBills.sumOf { it.occurrence.expectedAmountCentavos }
        val body = if (dueBills.size == 1) {
            val item = dueBills.first()
            val diff = item.occurrence.dueEpochDay - todayEpochDay
            val whenLabel = when {
                diff < 0L -> "Overdue by ${-diff}d"
                diff == 0L -> "Due today"
                diff == 1L -> "Due tomorrow"
                else -> "Due in ${diff}d"
            }
            "${Money.formatPhp(item.occurrence.expectedAmountCentavos)} · $whenLabel"
        } else {
            val preview = dueBills.take(3).joinToString(", ") { it.rule.title }
            "${Money.formatPhp(totalDue)} total · $preview"
        }

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
        }
        return Result.success()
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Bill Reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Local reminders for upcoming and overdue bills"
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "pitaka_bill_reminders"
        const val NOTIFICATION_ID = 5001
    }
}
