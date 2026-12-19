package com.pitaka.app.data.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AvailableUpdate
import com.pitaka.app.domain.model.UpdateErrorKind
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

sealed interface ApkVerificationResult {
    data object Valid : ApkVerificationResult

    data class Invalid(
        val kind: UpdateErrorKind,
        val title: String,
        val message: String,
        val guidance: String? = null,
        val technicalDetail: String? = null,
    ) : ApkVerificationResult {
        fun toErrorState(update: AvailableUpdate): AppUpdateState.Error = AppUpdateState.Error(
            kind = kind,
            title = title,
            message = message,
            guidance = guidance,
            technicalDetail = technicalDetail,
            update = update,
        )
    }
}

fun interface UpdateApkVerifier {
    fun verify(apkFile: File): ApkVerificationResult
}

internal data class ApkPackageMetadata(
    val packageName: String,
    val versionCode: Long,
    val minSdkVersion: Int,
    val signingCertSha256: Set<String>,
)

internal interface ApkMetadataReader {
    fun readInstalledPackage(): ApkPackageMetadata?
    fun readArchivePackage(apkFile: File): ApkPackageMetadata?
}

class AndroidApkVerifier internal constructor(
    private val expectedPackageName: String,
    private val metadataReader: ApkMetadataReader,
    private val deviceSdkInt: Int = Build.VERSION.SDK_INT,
) : UpdateApkVerifier {

    constructor(context: Context) : this(
        expectedPackageName = context.packageName,
        metadataReader = PackageManagerApkMetadataReader(context.applicationContext),
        deviceSdkInt = Build.VERSION.SDK_INT,
    )

    override fun verify(apkFile: File): ApkVerificationResult {
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            return ApkVerificationResult.Invalid(
                kind = UpdateErrorKind.INSTALL_FILE_MISSING,
                title = "Update file missing",
                message = "The downloaded update file couldn't be found. Download it again to install.",
                technicalDetail = "Missing or empty APK at ${apkFile.name}",
            )
        }

        if (!hasZipMagicHeader(apkFile)) {
            return ApkVerificationResult.Invalid(
                kind = UpdateErrorKind.CORRUPT_APK,
                title = "Update file corrupted",
                message = "The downloaded file isn't a valid Android APK archive. Download it again to get a fresh copy.",
                technicalDetail = "Invalid ZIP header",
            )
        }

        val archiveMeta = metadataReader.readArchivePackage(apkFile)
            ?: return ApkVerificationResult.Invalid(
                kind = UpdateErrorKind.CORRUPT_APK,
                title = "Update file unreadable",
                message = "Android couldn't read package info from the downloaded APK. It may be corrupted, so please download it again.",
                technicalDetail = "PackageManager.getPackageArchiveInfo returned null",
            )

        if (archiveMeta.packageName != expectedPackageName) {
            return ApkVerificationResult.Invalid(
                kind = UpdateErrorKind.PACKAGE_MISMATCH,
                title = "Different app build",
                message = "This release is for ${archiveMeta.packageName}, which can't overwrite $expectedPackageName in place (for example, when running Pitaka Debug).",
                guidance = UpdateErrorMapper.BACKUP_AND_REINSTALL_GUIDANCE,
                technicalDetail = "Expected $expectedPackageName, got ${archiveMeta.packageName}",
            )
        }

        if (archiveMeta.minSdkVersion > 0 && archiveMeta.minSdkVersion > deviceSdkInt) {
            return ApkVerificationResult.Invalid(
                kind = UpdateErrorKind.INCOMPATIBLE_DEVICE,
                title = "Update requires newer Android",
                message = "This Pitaka release requires Android API ${archiveMeta.minSdkVersion}, which isn't supported by this device (API $deviceSdkInt).",
                technicalDetail = "minSdk=${archiveMeta.minSdkVersion}, deviceSdk=$deviceSdkInt",
            )
        }

        val installedMeta = metadataReader.readInstalledPackage()
            ?: return ApkVerificationResult.Invalid(
                kind = UpdateErrorKind.CORRUPT_APK,
                title = "Could not verify installed build",
                message = "Android couldn't read signing details for the currently installed Pitaka app, so this update was blocked for your safety.",
                technicalDetail = "PackageManager.getPackageInfo returned null for $expectedPackageName",
            )

        if (archiveMeta.versionCode < installedMeta.versionCode) {
            return ApkVerificationResult.Invalid(
                kind = UpdateErrorKind.VERSION_DOWNGRADE,
                title = "Newer build already installed",
                message = "The downloaded update (build ${archiveMeta.versionCode}) is older than the build already on your phone (build ${installedMeta.versionCode}).",
                guidance = UpdateErrorMapper.BACKUP_AND_REINSTALL_GUIDANCE,
                technicalDetail = "installed=${installedMeta.versionCode}, apk=${archiveMeta.versionCode}",
            )
        }

        if (installedMeta.signingCertSha256.isEmpty()) {
            return ApkVerificationResult.Invalid(
                kind = UpdateErrorKind.CORRUPT_APK,
                title = "Could not verify installed signature",
                message = "Android couldn't read the signing certificate of the installed Pitaka build, so this update was blocked for your safety.",
                technicalDetail = "Installed signing certificates empty for $expectedPackageName",
            )
        }

        if (archiveMeta.signingCertSha256.isEmpty()) {
            return ApkVerificationResult.Invalid(
                kind = UpdateErrorKind.CORRUPT_APK,
                title = "Update missing signature",
                message = "The downloaded update APK doesn't contain a valid signing certificate. Download it again or check the release.",
                technicalDetail = "APK signing certificates empty",
            )
        }

        if ((installedMeta.signingCertSha256 intersect archiveMeta.signingCertSha256).isEmpty()) {
            val installedShort = installedMeta.signingCertSha256.first().take(8)
            val archiveShort = archiveMeta.signingCertSha256.first().take(8)
            return ApkVerificationResult.Invalid(
                kind = UpdateErrorKind.SIGNATURE_MISMATCH,
                title = "Can't install over this build",
                message = "This phone's Pitaka was signed with a different key (for example, a debug or test build), so Android will block installing the release update over it.",
                guidance = UpdateErrorMapper.BACKUP_AND_REINSTALL_GUIDANCE,
                technicalDetail = "Signing key mismatch (installed=$installedShort…, update=$archiveShort…)",
            )
        }

        return ApkVerificationResult.Valid
    }

    companion object {
        internal fun hasZipMagicHeader(file: File): Boolean = runCatching {
            FileInputStream(file).use { input ->
                val header = ByteArray(4)
                val read = input.read(header)
                read == 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        }.getOrDefault(false)
    }
}

private class PackageManagerApkMetadataReader(
    private val context: Context,
) : ApkMetadataReader {

    override fun readInstalledPackage(): ApkPackageMetadata? {
        val pm = context.packageManager
        val info = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull() ?: return null
        return info.toMetadata()
    }

    override fun readArchivePackage(apkFile: File): ApkPackageMetadata? {
        val pm = context.packageManager
        val info = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull() ?: return null
        return info.toMetadata()
    }

    private fun PackageInfo.toMetadata(): ApkPackageMetadata {
        val certs = extractSigningCertSha256(this)
        val minSdk = applicationInfo?.minSdkVersion ?: 0
        return ApkPackageMetadata(
            packageName = packageName,
            versionCode = PackageInfoCompat.getLongVersionCode(this),
            minSdkVersion = minSdk,
            signingCertSha256 = certs,
        )
    }

    private fun extractSigningCertSha256(info: PackageInfo): Set<String> {
        val signatures: List<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            buildList {
                signingInfo.apkContentsSigners?.let { addAll(it) }
                if (!signingInfo.hasMultipleSigners()) {
                    signingInfo.signingCertificateHistory?.let { addAll(it) }
                }
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.toList().orEmpty()
        }
        if (signatures.isEmpty()) return emptySet()
        val digest = MessageDigest.getInstance("SHA-256")
        return signatures.mapTo(linkedSetOf()) { sig ->
            digest.digest(sig.toByteArray()).joinToString("") { byte -> "%02x".format(byte) }
        }
    }
}
