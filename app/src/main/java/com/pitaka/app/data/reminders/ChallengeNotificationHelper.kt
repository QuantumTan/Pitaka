package com.pitaka.app.data.reminders

import android.content.Context
import android.content.Intent
import com.pitaka.app.MainActivity
import com.pitaka.app.domain.calculator.Money

sealed interface ChallengeActivityAlert {
    val challengeId: String
    val challengeTitle: String

    data class PartnerJoined(
        override val challengeId: String,
        override val challengeTitle: String,
        val partnerName: String,
    ) : ChallengeActivityAlert

    data class PartnerCalledYouOut(
        override val challengeId: String,
        override val challengeTitle: String,
        val partnerName: String,
        val ruleTitle: String,
        val amountCentavos: Long,
        val note: String,
    ) : ChallengeActivityAlert

    data class PartnerLoggedSlip(
        override val challengeId: String,
        override val challengeTitle: String,
        val partnerName: String,
        val ruleTitle: String,
        val amountCentavos: Long,
        val isDeposited: Boolean,
    ) : ChallengeActivityAlert

    data class PartnerDepositedSlip(
        override val challengeId: String,
        override val challengeTitle: String,
        val partnerName: String,
        val ruleTitle: String,
        val amountCentavos: Long,
    ) : ChallengeActivityAlert
}

object ChallengeNotificationHelper {
    const val CHANNEL_ID = PitakaNotificationHelper.CHANNEL_CHALLENGE_ALERTS
    const val CHANNEL_NAME = "Challenge Jar Alerts"
    const val CHANNEL_DESCRIPTION = "Friend joins, call-outs, logged slips, and pending deposit reminders"

    fun buildLaunchIntent(
        context: Context,
        challengeId: String? = null,
    ): Intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(MainActivity.EXTRA_OPEN_CHALLENGE_JAR, true)
        if (!challengeId.isNullOrBlank()) {
            putExtra(MainActivity.EXTRA_CHALLENGE_ID, challengeId)
        }
    }

    fun formatActivityCopy(alert: ChallengeActivityAlert): Triple<String, String, String> = when (alert) {
        is ChallengeActivityAlert.PartnerJoined -> Triple(
            "${alert.partnerName} joined your challenge",
            "Live sync is active in ${alert.challengeTitle}.",
            "Your friend joined a Challenge Jar",
        )

        is ChallengeActivityAlert.PartnerCalledYouOut -> {
            val cleanNote = alert.note.trim().take(120)
            val body = if (cleanNote.isNotEmpty()) {
                "${alert.ruleTitle} (${Money.formatPhp(alert.amountCentavos)}): $cleanNote"
            } else {
                "${alert.ruleTitle} (${Money.formatPhp(alert.amountCentavos)}) in ${alert.challengeTitle}"
            }
            Triple(
                "${alert.partnerName} called you out!",
                body,
                "New Challenge Jar call-out",
            )
        }

        is ChallengeActivityAlert.PartnerLoggedSlip -> {
            val statusSuffix = if (alert.isDeposited) "and deposited into jar" else "(pending deposit)"
            Triple(
                "${alert.partnerName} logged a slip",
                "${alert.ruleTitle} (${Money.formatPhp(alert.amountCentavos)}) $statusSuffix",
                "New Challenge Jar activity",
            )
        }

        is ChallengeActivityAlert.PartnerDepositedSlip -> Triple(
            "${alert.partnerName} deposited to the jar",
            "${Money.formatPhp(alert.amountCentavos)} for ${alert.ruleTitle} in ${alert.challengeTitle}",
            "Challenge Jar deposit received",
        )
    }

    fun postActivityAlert(
        context: Context,
        alert: ChallengeActivityAlert,
    ): Boolean {
        val (title, body, publicText) = formatActivityCopy(alert)
        val notificationId = PitakaNotificationHelper.NOTIFICATION_ID_CHALLENGE_ACTIVITY_BASE +
            (alert.challengeId.hashCode() and 0xFF)
        return PitakaNotificationHelper.postPrivateNotification(
            context = context,
            channelId = CHANNEL_ID,
            channelName = CHANNEL_NAME,
            channelDescription = CHANNEL_DESCRIPTION,
            notificationId = notificationId,
            title = title,
            body = body,
            publicText = publicText,
            launchIntent = buildLaunchIntent(context, alert.challengeId),
            bigText = body,
        )
    }
}
