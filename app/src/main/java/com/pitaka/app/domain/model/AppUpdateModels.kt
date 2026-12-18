package com.pitaka.app.domain.model

import kotlinx.serialization.Serializable
import java.util.Locale

data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null,
) : Comparable<AppVersion> {

    val isPreRelease: Boolean
        get() = !preRelease.isNullOrEmpty()

    override fun compareTo(other: AppVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)
        if (isPreRelease != other.isPreRelease) {
            return if (isPreRelease) -1 else 1
        }
        return (preRelease ?: "").compareTo(other.preRelease ?: "", ignoreCase = true)
    }

    override fun toString(): String = buildString {
        append("$major.$minor.$patch")
        if (!preRelease.isNullOrEmpty()) {
            append("-$preRelease")
        }
    }

    companion object {
        private val SEMVER_REGEX = Regex("""^[vV]?(\d+)\.(\d+)(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?(?:\+.*)?$""")

        fun parse(raw: String): AppVersion? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val match = SEMVER_REGEX.matchEntire(trimmed) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].ifEmpty { "0" }.toIntOrNull() ?: return null
            val pre = match.groupValues[4].takeIf { it.isNotBlank() }
            return AppVersion(major = major, minor = minor, patch = patch, preRelease = pre)
        }
    }
}

@Serializable
data class AvailableUpdate(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val assetName: String,
)

@Serializable
data class PendingUpdateInstall(
    val update: AvailableUpdate,
    val apkFilePath: String,
)

enum class UpdateErrorKind {
    NETWORK_OFFLINE,
    TIMEOUT,
    RATE_LIMITED,
    SERVER_ERROR,
    RELEASE_MALFORMED,
    INSUFFICIENT_STORAGE,
    DOWNLOAD_INTERRUPTED,
    CORRUPT_APK,
    INSTALL_FILE_MISSING,
    SIGNATURE_MISMATCH,
    PACKAGE_MISMATCH,
    VERSION_DOWNGRADE,
    INCOMPATIBLE_DEVICE,
    INSTALL_BLOCKED,
    INSTALL_FAILED,
    UNKNOWN,
}

sealed interface AppUpdateState {
    data object Idle : AppUpdateState

    data class Checking(
        val isManual: Boolean,
    ) : AppUpdateState

    data class UpToDate(
        val currentVersionName: String,
    ) : AppUpdateState

    data class Available(
        val update: AvailableUpdate,
        val currentVersionName: String,
        val showDialog: Boolean,
    ) : AppUpdateState

    data class Downloading(
        val update: AvailableUpdate,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : AppUpdateState {
        val progressFraction: Float?
            get() = if (totalBytes > 0L) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
    }

    data class NeedsInstallPermission(
        val update: AvailableUpdate,
        val apkFilePath: String,
    ) : AppUpdateState

    data class ReadyToInstall(
        val update: AvailableUpdate,
        val apkFilePath: String,
    ) : AppUpdateState

    data class Installing(
        val update: AvailableUpdate,
        val apkFilePath: String,
    ) : AppUpdateState

    data class Error(
        val kind: UpdateErrorKind,
        val title: String,
        val message: String,
        val guidance: String? = null,
        val technicalDetail: String? = null,
        val update: AvailableUpdate? = null,
        val apkFilePath: String? = null,
    ) : AppUpdateState {
        val isDownloadError: Boolean
            get() = kind in DOWNLOAD_ERROR_KINDS

        val canRetryDownload: Boolean
            get() = update != null && kind in RETRY_DOWNLOAD_KINDS

        val canRetryInstall: Boolean
            get() = update != null && apkFilePath != null && kind in RETRY_INSTALL_KINDS

        val suggestsBackupAndReinstall: Boolean
            get() = kind == UpdateErrorKind.SIGNATURE_MISMATCH ||
                kind == UpdateErrorKind.PACKAGE_MISMATCH ||
                kind == UpdateErrorKind.VERSION_DOWNGRADE

        companion object {
            private val DOWNLOAD_ERROR_KINDS = setOf(
                UpdateErrorKind.DOWNLOAD_INTERRUPTED,
                UpdateErrorKind.INSUFFICIENT_STORAGE,
                UpdateErrorKind.CORRUPT_APK,
                UpdateErrorKind.INSTALL_FILE_MISSING,
            )
            private val RETRY_DOWNLOAD_KINDS = setOf(
                UpdateErrorKind.DOWNLOAD_INTERRUPTED,
                UpdateErrorKind.CORRUPT_APK,
                UpdateErrorKind.INSTALL_FILE_MISSING,
                UpdateErrorKind.INSUFFICIENT_STORAGE,
            )
            private val RETRY_INSTALL_KINDS = setOf(
                UpdateErrorKind.INSTALL_FAILED,
                UpdateErrorKind.INSTALL_BLOCKED,
            )
        }
    }
}

fun formatUpdateByteSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = bytes / 1024.0
    if (kb < 1024.0) {
        return String.format(Locale.US, "%.0f KB", kb)
    }
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}
