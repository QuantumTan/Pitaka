package com.pitaka.app.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

sealed interface ApkInstallEvent {
    val sessionId: Int

    data class PendingUserAction(
        override val sessionId: Int,
        val confirmIntent: Intent,
    ) : ApkInstallEvent

    data class Succeeded(
        override val sessionId: Int,
    ) : ApkInstallEvent

    data class Aborted(
        override val sessionId: Int,
        val statusMessage: String?,
    ) : ApkInstallEvent

    data class Failed(
        override val sessionId: Int,
        val status: Int,
        val statusMessage: String?,
    ) : ApkInstallEvent
}

interface ApkPackageInstaller {
    fun canRequestPackageInstalls(): Boolean
    fun createUnknownSourcesSettingsIntent(): Intent
    suspend fun installApk(apkFile: File): Result<Int>
    fun abandonSession(sessionId: Int)
}

class ApkInstaller(
    private val context: Context,
) : ApkPackageInstaller {
    override fun canRequestPackageInstalls(): Boolean =
        context.packageManager.canRequestPackageInstalls()

    override fun createUnknownSourcesSettingsIntent(): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun createInstallIntent(apkFile: File): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    override suspend fun installApk(apkFile: File): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(apkFile.isFile && apkFile.length() > 0L) {
                "Downloaded update file is missing"
            }
            val packageInstaller = context.packageManager.packageInstaller

            // Clean up any stale uncommitted sessions created by Pitaka.
            packageInstaller.mySessions.forEach { existing ->
                runCatching { packageInstaller.abandonSession(existing.sessionId) }
            }

            val apkSize = apkFile.length()
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL,
            ).apply {
                setAppPackageName(context.packageName)
                setSize(apkSize)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
                }
            }

            val sessionId = packageInstaller.createSession(params)
            val session = packageInstaller.openSession(sessionId)
            var committed = false
            try {
                FileInputStream(apkFile).use { input ->
                    session.openWrite(SESSION_ENTRY_NAME, 0L, apkSize).use { output ->
                        val buffer = ByteArray(COPY_BUFFER_BYTES)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                        }
                        session.fsync(output)
                    }
                }

                val callbackIntent = Intent(context, ApkInstallResultReceiver::class.java).apply {
                    action = installResultAction(context)
                }
                val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    callbackIntent,
                    pendingFlags,
                )
                session.commit(pendingIntent.intentSender)
                committed = true
                sessionId
            } catch (error: Throwable) {
                if (!committed) {
                    runCatching { session.abandon() }
                }
                throw error
            } finally {
                runCatching { session.close() }
            }
        }
    }

    override fun abandonSession(sessionId: Int) {
        if (sessionId < 0) return
        runCatching {
            context.packageManager.packageInstaller.abandonSession(sessionId)
        }
    }

    companion object {
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val SESSION_ENTRY_NAME = "pitaka-update.apk"
        private const val COPY_BUFFER_BYTES = 64 * 1024

        fun installResultAction(context: Context): String =
            "${context.packageName}.ACTION_APK_INSTALL_RESULT"
    }
}
