package com.pitaka.app.data.update

import android.content.ActivityNotFoundException
import android.content.pm.PackageInstaller
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AvailableUpdate
import com.pitaka.app.domain.model.UpdateErrorKind
import com.pitaka.app.domain.model.formatUpdateByteSize
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class RateLimitException(message: String = "GitHub rate limit reached") : IOException(message)

class HttpStatusException(val statusCode: Int, message: String = "HTTP $statusCode") : IOException(message)

class IncompleteReleaseException(
    val tagName: String,
    message: String = "Release $tagName has no installable APK attached yet",
) : IOException(message)

class InvalidReleaseDataException(message: String = "Invalid release metadata") : IOException(message)

class InsufficientStorageException(
    val requiredBytes: Long,
    val availableBytes: Long,
    message: String = "Not enough free storage space",
) : IOException(message)

class CorruptApkException(message: String = "Downloaded APK is invalid or corrupted") : IOException(message)

object UpdateErrorMapper {

    const val BACKUP_AND_REINSTALL_GUIDANCE =
        "To update without losing your records:\n" +
            "1. Open Profile, then Data & backup, then Save JSON backup.\n" +
            "2. Uninstall this Pitaka app from your phone.\n" +
            "3. Install the release APK.\n" +
            "4. Open Pitaka and restore your JSON backup."

    fun fromCheckThrowable(
        error: Throwable,
        lastUpdate: AvailableUpdate? = null,
    ): AppUpdateState.Error = when (error) {
        is UnknownHostException,
        is ConnectException,
        is NoRouteToHostException -> AppUpdateState.Error(
            kind = UpdateErrorKind.NETWORK_OFFLINE,
            title = "No internet connection",
            message = "Pitaka couldn't reach GitHub to check for updates. Connect to Wi-Fi or mobile data and try again.",
            technicalDetail = shortDetail(error),
            update = lastUpdate,
        )

        is SocketTimeoutException -> AppUpdateState.Error(
            kind = UpdateErrorKind.TIMEOUT,
            title = "Connection timed out",
            message = "GitHub took too long to respond. Try checking again in a moment.",
            technicalDetail = shortDetail(error),
            update = lastUpdate,
        )

        is SSLException -> AppUpdateState.Error(
            kind = UpdateErrorKind.NETWORK_OFFLINE,
            title = "Secure connection failed",
            message = "Pitaka couldn't verify a secure connection to GitHub. Check your phone's date and time or network connection, then try again.",
            technicalDetail = shortDetail(error),
            update = lastUpdate,
        )

        is RateLimitException -> AppUpdateState.Error(
            kind = UpdateErrorKind.RATE_LIMITED,
            title = "Too many update checks",
            message = "GitHub temporarily rate-limited update checks from this network. Please wait a while and try again.",
            technicalDetail = error.message,
            update = lastUpdate,
        )

        is IncompleteReleaseException -> AppUpdateState.Error(
            kind = UpdateErrorKind.RELEASE_MALFORMED,
            title = "Update is still preparing",
            message = "Release ${error.tagName} was published, but its Android APK isn't ready to download yet. Try again in a few minutes.",
            technicalDetail = error.message,
            update = lastUpdate,
        )

        is InvalidReleaseDataException -> AppUpdateState.Error(
            kind = UpdateErrorKind.RELEASE_MALFORMED,
            title = "Unexpected update response",
            message = "Pitaka received unreadable release information from GitHub. Try again later.",
            technicalDetail = error.message,
            update = lastUpdate,
        )

        is HttpStatusException -> AppUpdateState.Error(
            kind = UpdateErrorKind.SERVER_ERROR,
            title = "Update server unavailable",
            message = if (error.statusCode in 500..599) {
                "GitHub Releases is temporarily unavailable. Please try again later."
            } else {
                "GitHub couldn't serve update details right now. Please try again later."
            },
            technicalDetail = "HTTP ${error.statusCode}",
            update = lastUpdate,
        )

        else -> AppUpdateState.Error(
            kind = UpdateErrorKind.UNKNOWN,
            title = "Couldn't check for updates",
            message = "Something went wrong while checking for updates. Please try again.",
            technicalDetail = shortDetail(error),
            update = lastUpdate,
        )
    }

    fun fromDownloadThrowable(
        error: Throwable,
        update: AvailableUpdate,
    ): AppUpdateState.Error = when {
        error is InsufficientStorageException || isOutOfSpaceError(error) -> {
            val needLabel = (error as? InsufficientStorageException)
                ?.requiredBytes
                ?.let(::formatUpdateByteSize)
                ?.takeIf { it.isNotEmpty() }
            AppUpdateState.Error(
                kind = UpdateErrorKind.INSUFFICIENT_STORAGE,
                title = "Not enough storage",
                message = if (needLabel != null) {
                    "Pitaka needs about $needLabel of free storage to download this update. Free up some space and try again."
                } else {
                    "Your phone ran out of storage while downloading the update. Free up some space and try again."
                },
                technicalDetail = shortDetail(error),
                update = update,
            )
        }

        error is CorruptApkException -> AppUpdateState.Error(
            kind = UpdateErrorKind.CORRUPT_APK,
            title = "Update file invalid",
            message = "The downloaded file wasn't a valid Android update package. If you're on public Wi-Fi, sign in to the network and download again.",
            technicalDetail = shortDetail(error),
            update = update,
        )

        error is UnknownHostException || error is ConnectException || error is NoRouteToHostException -> AppUpdateState.Error(
            kind = UpdateErrorKind.DOWNLOAD_INTERRUPTED,
            title = "Download interrupted",
            message = "Lost internet connection while downloading Pitaka v${update.versionName}. Reconnect and download again.",
            technicalDetail = shortDetail(error),
            update = update,
        )

        error is SocketTimeoutException -> AppUpdateState.Error(
            kind = UpdateErrorKind.DOWNLOAD_INTERRUPTED,
            title = "Download timed out",
            message = "The download stopped responding before finishing. Check your connection and download again.",
            technicalDetail = shortDetail(error),
            update = update,
        )

        error is SSLException -> AppUpdateState.Error(
            kind = UpdateErrorKind.DOWNLOAD_INTERRUPTED,
            title = "Secure download failed",
            message = "Couldn't establish a secure download connection. Check your date, time, or network and try again.",
            technicalDetail = shortDetail(error),
            update = update,
        )

        error is HttpStatusException -> AppUpdateState.Error(
            kind = UpdateErrorKind.DOWNLOAD_INTERRUPTED,
            title = "Download unavailable",
            message = "GitHub couldn't deliver the update APK right now. Please try downloading again.",
            technicalDetail = "HTTP ${error.statusCode}",
            update = update,
        )

        else -> AppUpdateState.Error(
            kind = UpdateErrorKind.DOWNLOAD_INTERRUPTED,
            title = "Download failed",
            message = "Pitaka couldn't finish downloading v${update.versionName}. Please try again.",
            technicalDetail = shortDetail(error),
            update = update,
        )
    }

    fun fromInstallLaunchThrowable(
        error: Throwable,
        update: AvailableUpdate,
        apkFilePath: String?,
    ): AppUpdateState.Error = when {
        error is InsufficientStorageException || isOutOfSpaceError(error) -> AppUpdateState.Error(
            kind = UpdateErrorKind.INSUFFICIENT_STORAGE,
            title = "Not enough storage",
            message = "Your phone doesn't have enough free space to prepare the update. Free up space and try again.",
            technicalDetail = shortDetail(error),
            update = update,
            apkFilePath = apkFilePath,
        )

        error is IllegalArgumentException && error.message?.contains("missing", ignoreCase = true) == true -> AppUpdateState.Error(
            kind = UpdateErrorKind.INSTALL_FILE_MISSING,
            title = "Update file missing",
            message = "The downloaded update file was cleared by Android before installation. Download it again to continue.",
            technicalDetail = shortDetail(error),
            update = update,
        )

        error is ActivityNotFoundException -> AppUpdateState.Error(
            kind = UpdateErrorKind.INSTALL_FAILED,
            title = "Installer unavailable",
            message = "Android couldn't open the system app installer on this device.",
            technicalDetail = shortDetail(error),
            update = update,
            apkFilePath = apkFilePath,
        )

        error is SecurityException -> AppUpdateState.Error(
            kind = UpdateErrorKind.INSTALL_BLOCKED,
            title = "Install permission blocked",
            message = "Android blocked Pitaka from starting the installer. Confirm \"Allow from this source\" is enabled for Pitaka in Settings.",
            technicalDetail = shortDetail(error),
            update = update,
            apkFilePath = apkFilePath,
        )

        else -> AppUpdateState.Error(
            kind = UpdateErrorKind.INSTALL_FAILED,
            title = "Couldn't start installer",
            message = "Pitaka couldn't hand the update off to Android's installer. You can try installing again or re-download the update.",
            technicalDetail = shortDetail(error),
            update = update,
            apkFilePath = apkFilePath,
        )
    }

    fun fromInstallStatus(
        status: Int,
        statusMessage: String?,
        update: AvailableUpdate,
        apkFilePath: String?,
    ): AppUpdateState.Error {
        val cleanStatusMsg = statusMessage?.trim()?.takeIf { it.isNotEmpty() }
        return when (status) {
            PackageInstaller.STATUS_FAILURE_CONFLICT -> AppUpdateState.Error(
                kind = UpdateErrorKind.SIGNATURE_MISMATCH,
                title = "Can't install over this build",
                message = "Android rejected the update because the currently installed Pitaka uses a different signing key (such as a debug or test build).",
                guidance = BACKUP_AND_REINSTALL_GUIDANCE,
                technicalDetail = cleanStatusMsg ?: "STATUS_FAILURE_CONFLICT",
                update = update,
            )

            PackageInstaller.STATUS_FAILURE_STORAGE -> AppUpdateState.Error(
                kind = UpdateErrorKind.INSUFFICIENT_STORAGE,
                title = "Not enough storage",
                message = "Android didn't have enough free storage to install Pitaka v${update.versionName}. Free up some space and try again.",
                technicalDetail = cleanStatusMsg ?: "STATUS_FAILURE_STORAGE",
                update = update,
                apkFilePath = apkFilePath,
            )

            PackageInstaller.STATUS_FAILURE_INVALID -> AppUpdateState.Error(
                kind = UpdateErrorKind.CORRUPT_APK,
                title = "Update package invalid",
                message = "Android couldn't verify the downloaded APK. Download the update again to get a fresh copy.",
                technicalDetail = cleanStatusMsg ?: "STATUS_FAILURE_INVALID",
                update = update,
            )

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> AppUpdateState.Error(
                kind = UpdateErrorKind.INCOMPATIBLE_DEVICE,
                title = "Update not compatible",
                message = "This release isn't compatible with your device or Android version.",
                technicalDetail = cleanStatusMsg ?: "STATUS_FAILURE_INCOMPATIBLE",
                update = update,
            )

            PackageInstaller.STATUS_FAILURE_BLOCKED -> AppUpdateState.Error(
                kind = UpdateErrorKind.INSTALL_BLOCKED,
                title = "Install blocked by device",
                message = "Android security or Play Protect blocked the installation. Check your device security settings and try again.",
                technicalDetail = cleanStatusMsg ?: "STATUS_FAILURE_BLOCKED",
                update = update,
                apkFilePath = apkFilePath,
            )

            else -> {
                val lower = cleanStatusMsg?.lowercase().orEmpty()
                if (lower.contains("downgrade")) {
                    AppUpdateState.Error(
                        kind = UpdateErrorKind.VERSION_DOWNGRADE,
                        title = "Newer build already installed",
                        message = "Android won't install an older build over a newer one.",
                        guidance = BACKUP_AND_REINSTALL_GUIDANCE,
                        technicalDetail = cleanStatusMsg,
                        update = update,
                    )
                } else if (lower.contains("signature") || lower.contains("incompatible") || lower.contains("conflict")) {
                    AppUpdateState.Error(
                        kind = UpdateErrorKind.SIGNATURE_MISMATCH,
                        title = "Can't install over this build",
                        message = "Android rejected the update because the installed Pitaka app conflicts with this release.",
                        guidance = BACKUP_AND_REINSTALL_GUIDANCE,
                        technicalDetail = cleanStatusMsg,
                        update = update,
                    )
                } else {
                    AppUpdateState.Error(
                        kind = UpdateErrorKind.INSTALL_FAILED,
                        title = "App not installed",
                        message = "Android couldn't finish installing Pitaka v${update.versionName}. You can try again or re-download the update.",
                        technicalDetail = cleanStatusMsg ?: "Install status $status",
                        update = update,
                        apkFilePath = apkFilePath,
                    )
                }
            }
        }
    }

    private fun isOutOfSpaceError(error: Throwable): Boolean {
        var current: Throwable? = error
        while (current != null) {
            val msg = current.message?.lowercase().orEmpty()
            if (msg.contains("enospc") || msg.contains("no space left")) {
                return true
            }
            current = current.cause
        }
        return false
    }

    private fun shortDetail(error: Throwable): String? {
        val msg = error.message?.trim()?.takeIf { it.isNotEmpty() }
        val simpleName = error::class.java.simpleName.takeIf { it.isNotEmpty() }
        return when {
            msg != null && simpleName != null && !msg.startsWith(simpleName) -> "$simpleName: $msg"
            msg != null -> msg
            else -> simpleName
        }?.take(180)
    }
}
