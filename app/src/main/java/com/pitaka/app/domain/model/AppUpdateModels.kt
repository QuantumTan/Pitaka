package com.pitaka.app.domain.model

import java.util.Locale

data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<AppVersion> {

    override fun compareTo(other: AppVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        private val SEMVER_REGEX = Regex("""^[vV]?(\d+)\.(\d+)(?:\.(\d+))?(?:[-+].*)?$""")

        fun parse(raw: String): AppVersion? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val match = SEMVER_REGEX.matchEntire(trimmed) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].ifEmpty { "0" }.toIntOrNull() ?: return null
            return AppVersion(major = major, minor = minor, patch = patch)
        }
    }
}

data class AvailableUpdate(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val assetName: String,
)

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

    data class Error(
        val message: String,
        val update: AvailableUpdate? = null,
    ) : AppUpdateState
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
