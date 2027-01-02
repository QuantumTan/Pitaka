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
import com.pitaka.app.MainActivity
import com.pitaka.app.R

object PitakaNotificationHelper {
    const val CHANNEL_BILL_REMINDERS = "pitaka_bill_reminders"
    const val CHANNEL_UTANG_REMINDERS = "pitaka_utang_reminders"
    const val CHANNEL_DAILY_NUDGE = "pitaka_daily_logging_nudge"
    const val CHANNEL_WEEKLY_RECAP = "pitaka_weekly_recap"
    const val CHANNEL_SAVINGS_REMINDERS = "pitaka_savings_reminders"
    const val CHANNEL_CHALLENGE_ALERTS = "pitaka_challenge_alerts"

    const val NOTIFICATION_ID_BILLS = 5001
    const val NOTIFICATION_ID_UTANG = 5002
    const val NOTIFICATION_ID_DAILY_NUDGE = 5003
    const val NOTIFICATION_ID_WEEKLY_RECAP = 5004
    const val NOTIFICATION_ID_SAVINGS = 5005
    const val NOTIFICATION_ID_TEST = 5006
    const val NOTIFICATION_ID_CHALLENGE_PENDING = 5007
    const val NOTIFICATION_ID_CHALLENGE_ACTIVITY_BASE = 5100

    fun canPostNotifications(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return false
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureChannel(
        context: Context,
        channelId: String,
        name: String,
        description: String,
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            channelId,
            name,
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            this.description = description
        }
        manager.createNotificationChannel(channel)
    }

    fun postPrivateNotification(
        context: Context,
        channelId: String,
        channelName: String,
        channelDescription: String,
        notificationId: Int,
        title: String,
        body: String,
        publicText: String,
        launchIntent: Intent,
        inboxLines: List<String> = emptyList(),
        inboxSummary: String? = null,
        bigText: String? = null,
    ): Boolean {
        if (!canPostNotifications(context)) {
            return false
        }

        ensureChannel(
            context = context,
            channelId = channelId,
            name = channelName,
            description = channelDescription,
        )

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val publicNotification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_pitaka)
            .setContentTitle("Pitaka")
            .setContentText(publicText)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_pitaka)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicNotification)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        if (inboxLines.isNotEmpty()) {
            val style = NotificationCompat.InboxStyle().setBigContentTitle(title)
            inboxLines.take(5).forEach { line -> style.addLine(line) }
            if (!inboxSummary.isNullOrBlank()) {
                style.setSummaryText(inboxSummary)
            }
            builder.setStyle(style)
        } else if (!bigText.isNullOrBlank()) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
        }

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun postTestNotification(context: Context): Boolean {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_START_TAB, "HOME")
        }
        return postPrivateNotification(
            context = context,
            channelId = CHANNEL_BILL_REMINDERS,
            channelName = "Bill Reminders",
            channelDescription = "Local reminders for upcoming and overdue bills",
            notificationId = NOTIFICATION_ID_TEST,
            title = "Pitaka notifications are on",
            body = "Local reminders are active. Amounts stay hidden on your lock screen.",
            publicText = "Pitaka notification test",
            launchIntent = launchIntent,
        )
    }

    fun formatRelativeDueLabel(diffDays: Long): String = when {
        diffDays < 0L -> "Overdue by ${-diffDays}d"
        diffDays == 0L -> "Due today"
        diffDays == 1L -> "Due tomorrow"
        else -> "Due in ${diffDays}d"
    }
}
