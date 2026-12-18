package com.pitaka.app.data.update

import android.content.ActivityNotFoundException
import android.content.pm.PackageInstaller
import com.pitaka.app.domain.model.AvailableUpdate
import com.pitaka.app.domain.model.UpdateErrorKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

class UpdateErrorMapperTest {

    private val sampleUpdate = AvailableUpdate(
        versionName = "0.2.0",
        tagName = "v0.2.0",
        releaseNotes = "Fixes",
        apkDownloadUrl = "https://github.com/QuantumTan/Pitaka/releases/download/v0.2.0/pitaka.apk",
        apkSizeBytes = 15L * 1024L * 1024L,
        assetName = "pitaka.apk",
    )

    @Test
    fun mapsCheckErrorsToFriendlyKindsAndMessages() {
        val offline = UpdateErrorMapper.fromCheckThrowable(UnknownHostException("api.github.com"))
        assertEquals(UpdateErrorKind.NETWORK_OFFLINE, offline.kind)
        assertEquals("No internet connection", offline.title)
        assertFalse(offline.isDownloadError)

        val timeout = UpdateErrorMapper.fromCheckThrowable(SocketTimeoutException("Read timed out"))
        assertEquals(UpdateErrorKind.TIMEOUT, timeout.kind)

        val ssl = UpdateErrorMapper.fromCheckThrowable(SSLHandshakeException("Cert expired"))
        assertEquals(UpdateErrorKind.NETWORK_OFFLINE, ssl.kind)
        assertTrue(ssl.title.contains("Secure"))

        val rateLimit = UpdateErrorMapper.fromCheckThrowable(RateLimitException())
        assertEquals(UpdateErrorKind.RATE_LIMITED, rateLimit.kind)

        val incomplete = UpdateErrorMapper.fromCheckThrowable(IncompleteReleaseException("v0.2.0"))
        assertEquals(UpdateErrorKind.RELEASE_MALFORMED, incomplete.kind)
        assertTrue(incomplete.message.contains("v0.2.0"))

        val server = UpdateErrorMapper.fromCheckThrowable(HttpStatusException(503))
        assertEquals(UpdateErrorKind.SERVER_ERROR, server.kind)
        assertEquals("HTTP 503", server.technicalDetail)
    }

    @Test
    fun mapsDownloadErrorsIncludingStorageAndCorruptApk() {
        val storage = UpdateErrorMapper.fromDownloadThrowable(
            InsufficientStorageException(requiredBytes = 35L * 1024L * 1024L, availableBytes = 5L * 1024L * 1024L),
            sampleUpdate,
        )
        assertEquals(UpdateErrorKind.INSUFFICIENT_STORAGE, storage.kind)
        assertTrue(storage.canRetryDownload)
        assertTrue(storage.message.contains("35.0 MB"))

        val enospc = UpdateErrorMapper.fromDownloadThrowable(
            IOException("write failed: ENOSPC (No space left on device)"),
            sampleUpdate,
        )
        assertEquals(UpdateErrorKind.INSUFFICIENT_STORAGE, enospc.kind)

        val corrupt = UpdateErrorMapper.fromDownloadThrowable(CorruptApkException("Not a ZIP"), sampleUpdate)
        assertEquals(UpdateErrorKind.CORRUPT_APK, corrupt.kind)
        assertTrue(corrupt.canRetryDownload)
    }

    @Test
    fun mapsInstallLaunchAndPackageInstallerStatusCodes() {
        val noInstaller = UpdateErrorMapper.fromInstallLaunchThrowable(
            ActivityNotFoundException("No handler"),
            sampleUpdate,
            "/tmp/pitaka.apk",
        )
        assertEquals(UpdateErrorKind.INSTALL_FAILED, noInstaller.kind)
        assertTrue(noInstaller.canRetryInstall)

        val conflict = UpdateErrorMapper.fromInstallStatus(
            status = PackageInstaller.STATUS_FAILURE_CONFLICT,
            statusMessage = "INSTALL_FAILED_UPDATE_INCOMPATIBLE",
            update = sampleUpdate,
            apkFilePath = null,
        )
        assertEquals(UpdateErrorKind.SIGNATURE_MISMATCH, conflict.kind)
        assertTrue(conflict.suggestsBackupAndReinstall)
        assertNotNull(conflict.guidance)

        val storage = UpdateErrorMapper.fromInstallStatus(
            status = PackageInstaller.STATUS_FAILURE_STORAGE,
            statusMessage = "INSTALL_FAILED_INSUFFICIENT_STORAGE",
            update = sampleUpdate,
            apkFilePath = "/tmp/pitaka.apk",
        )
        assertEquals(UpdateErrorKind.INSUFFICIENT_STORAGE, storage.kind)

        val invalid = UpdateErrorMapper.fromInstallStatus(
            status = PackageInstaller.STATUS_FAILURE_INVALID,
            statusMessage = "INSTALL_PARSE_FAILED_NO_CERTIFICATES",
            update = sampleUpdate,
            apkFilePath = null,
        )
        assertEquals(UpdateErrorKind.CORRUPT_APK, invalid.kind)
        assertTrue(invalid.canRetryDownload)

        val incompatible = UpdateErrorMapper.fromInstallStatus(
            status = PackageInstaller.STATUS_FAILURE_INCOMPATIBLE,
            statusMessage = "INSTALL_FAILED_OLDER_SDK",
            update = sampleUpdate,
            apkFilePath = null,
        )
        assertEquals(UpdateErrorKind.INCOMPATIBLE_DEVICE, incompatible.kind)

        val blocked = UpdateErrorMapper.fromInstallStatus(
            status = PackageInstaller.STATUS_FAILURE_BLOCKED,
            statusMessage = "Blocked by Play Protect",
            update = sampleUpdate,
            apkFilePath = "/tmp/pitaka.apk",
        )
        assertEquals(UpdateErrorKind.INSTALL_BLOCKED, blocked.kind)
        assertTrue(blocked.canRetryInstall)

        val downgrade = UpdateErrorMapper.fromInstallStatus(
            status = PackageInstaller.STATUS_FAILURE,
            statusMessage = "INSTALL_FAILED_VERSION_DOWNGRADE",
            update = sampleUpdate,
            apkFilePath = null,
        )
        assertEquals(UpdateErrorKind.VERSION_DOWNGRADE, downgrade.kind)
        assertTrue(downgrade.suggestsBackupAndReinstall)
    }
}
