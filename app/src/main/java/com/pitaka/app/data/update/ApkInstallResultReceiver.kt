package com.pitaka.app.data.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import com.pitaka.app.PitakaApplication

class ApkInstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ApkInstaller.installResultAction(context)) return

        val app = context.applicationContext as? PitakaApplication ?: return
        val status = intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS,
            PackageInstaller.STATUS_FAILURE,
        )
        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

        val event: ApkInstallEvent = when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java,
                )
                if (confirmIntent != null) {
                    ApkInstallEvent.PendingUserAction(
                        sessionId = sessionId,
                        confirmIntent = confirmIntent,
                    )
                } else {
                    ApkInstallEvent.Failed(
                        sessionId = sessionId,
                        status = PackageInstaller.STATUS_FAILURE,
                        statusMessage = "System installer confirmation intent was missing",
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> ApkInstallEvent.Succeeded(sessionId = sessionId)

            PackageInstaller.STATUS_FAILURE_ABORTED -> ApkInstallEvent.Aborted(
                sessionId = sessionId,
                statusMessage = statusMessage,
            )

            else -> ApkInstallEvent.Failed(
                sessionId = sessionId,
                status = status,
                statusMessage = statusMessage,
            )
        }

        app.container.appUpdateRepository.onInstallEvent(event)
    }
}
