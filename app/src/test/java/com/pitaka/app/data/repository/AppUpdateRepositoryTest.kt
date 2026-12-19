package com.pitaka.app.data.repository

import android.app.Application
import android.content.Intent
import android.content.pm.PackageInstaller
import com.pitaka.app.data.update.ApkFileDownloader
import com.pitaka.app.data.update.ApkInstallEvent
import com.pitaka.app.data.update.ApkPackageInstaller
import com.pitaka.app.data.update.ApkVerificationResult
import com.pitaka.app.data.update.UpdateApkVerifier
import com.pitaka.app.data.update.UpdateErrorMapper
import com.pitaka.app.data.update.UpdateReleaseSource
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AvailableUpdate
import com.pitaka.app.domain.model.UpdateErrorKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AppUpdateRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakePrefs : UpdatePreferenceStore {
        override var lastUpdateCheckMillis: Long? = null
        override var dismissedUpdateVersion: String? = null
        override var pendingUpdateInstallJson: String? = null
    }

    private class FakeReleaseSource(
        var nextResult: Result<AvailableUpdate?> = Result.success(null),
    ) : UpdateReleaseSource {
        var callCount: Int = 0
        override suspend fun fetchLatestRelease(): Result<AvailableUpdate?> {
            callCount++
            return nextResult
        }
    }

    private class FakeDownloader(
        private val file: File,
        var shouldFail: Boolean = false,
    ) : ApkFileDownloader {
        var cleanedUp = false
        override suspend fun download(
            update: AvailableUpdate,
            onProgress: (Long, Long) -> Unit,
        ): Result<File> {
            if (shouldFail) return Result.failure(IOException("Download interrupted"))
            onProgress(512L, 1024L)
            onProgress(1024L, 1024L)
            file.writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04))
            return Result.success(file)
        }

        override fun cleanupOldDownloads() {
            cleanedUp = true
        }
    }

    private class FakePackageInstaller(
        var canInstall: Boolean = true,
        var nextInstallResult: Result<Int> = Result.success(42),
    ) : ApkPackageInstaller {
        val abandonedSessions = mutableListOf<Int>()
        override fun canRequestPackageInstalls(): Boolean = canInstall
        override fun createUnknownSourcesSettingsIntent(): Intent = Intent()
        override suspend fun installApk(apkFile: File): Result<Int> = nextInstallResult
        override fun abandonSession(sessionId: Int) {
            abandonedSessions += sessionId
        }
    }

    private fun update(version: String) = AvailableUpdate(
        versionName = version,
        tagName = "v$version",
        releaseNotes = "Bug fixes",
        apkDownloadUrl = "https://github.com/QuantumTan/Pitaka/releases/download/v$version/pitaka.apk",
        apkSizeBytes = 1024L,
        assetName = "pitaka.apk",
    )

    @Test
    fun automaticCheckShowsPopupWhenNewerVersionFound() = runTest {
        val prefs = FakePrefs()
        val source = FakeReleaseSource(Result.success(update("0.2.0")))
        val downloader = FakeDownloader(tempFolder.newFile("pitaka.apk"))
        var now = 1_000_000L

        val repo = AppUpdateRepository(
            currentVersionName = "0.1.0",
            releaseSource = source,
            apkDownloader = downloader,
            preferenceStore = prefs,
            nowProvider = { now },
        )

        repo.checkForUpdates(manual = false)

        val state = repo.state.value as AppUpdateState.Available
        assertEquals("0.2.0", state.update.versionName)
        assertTrue(state.showDialog)
        assertEquals(now, prefs.lastUpdateCheckMillis)
    }

    @Test
    fun automaticCheckRespectsThrottleAndDismissedVersionWhileManualBypassesBoth() = runTest {
        val prefs = FakePrefs()
        val source = FakeReleaseSource(Result.success(update("0.2.0")))
        val downloader = FakeDownloader(tempFolder.newFile("pitaka.apk"))
        var now = 10_000_000L

        val repo = AppUpdateRepository(
            currentVersionName = "0.1.0",
            releaseSource = source,
            apkDownloader = downloader,
            preferenceStore = prefs,
            nowProvider = { now },
            autoCheckIntervalMillis = 6 * 60 * 60 * 1000L,
        )

        // First auto check runs
        repo.checkForUpdates(manual = false)
        assertEquals(1, source.callCount)
        assertTrue((repo.state.value as AppUpdateState.Available).showDialog)

        // User taps Later
        repo.dismissPromptForVersion("0.2.0")
        assertFalse((repo.state.value as AppUpdateState.Available).showDialog)
        assertEquals("0.2.0", prefs.dismissedUpdateVersion)

        // Auto check within 6 hours is throttled
        now += 60_000L
        repo.checkForUpdates(manual = false)
        assertEquals(1, source.callCount)

        // Auto check after 6 hours fetches again, but keeps showDialog = false because version was dismissed
        now += 7 * 60 * 60 * 1000L
        repo.checkForUpdates(manual = false)
        assertEquals(2, source.callCount)
        assertFalse((repo.state.value as AppUpdateState.Available).showDialog)

        // Manual check bypasses throttle AND re-opens the pop-up even if previously dismissed
        repo.checkForUpdates(manual = true)
        assertEquals(3, source.callCount)
        assertTrue((repo.state.value as AppUpdateState.Available).showDialog)
    }

    @Test
    fun upToDateAndOfflineErrorsBehaveSilentlyOnAutoCheckAndExplicitlyOnManualCheck() = runTest {
        val prefs = FakePrefs()
        val source = FakeReleaseSource(Result.success(update("0.1.0")))
        val downloader = FakeDownloader(tempFolder.newFile("pitaka.apk"))
        val repo = AppUpdateRepository(
            currentVersionName = "0.1.0",
            releaseSource = source,
            apkDownloader = downloader,
            preferenceStore = prefs,
        )

        repo.checkForUpdates(manual = false)
        assertEquals(AppUpdateState.Idle, repo.state.value)

        repo.checkForUpdates(manual = true)
        assertEquals(AppUpdateState.UpToDate("0.1.0"), repo.state.value)

        source.nextResult = Result.failure(IOException("No internet"))
        repo.checkForUpdates(manual = false)
        // Silent auto-check should not overwrite with Error
        assertFalse(repo.state.value is AppUpdateState.Error)

        repo.checkForUpdates(manual = true)
        assertTrue(repo.state.value is AppUpdateState.Error)
    }

    @Test
    fun downloadTransitionsToReadyOrNeedsPermissionBasedOnDeviceCapability() = runTest {
        val apkFile = tempFolder.newFile("pitaka-update.apk")
        val prefs = FakePrefs()
        val source = FakeReleaseSource(Result.success(update("0.2.0")))
        val downloader = FakeDownloader(apkFile)
        val repo = AppUpdateRepository(
            currentVersionName = "0.1.0",
            releaseSource = source,
            apkDownloader = downloader,
            preferenceStore = prefs,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        repo.checkForUpdates(manual = true)
        repo.startDownload(scope = this, canInstallPackages = { false })
        advanceUntilIdle()

        val needsPerm = repo.state.value as AppUpdateState.NeedsInstallPermission
        assertEquals(apkFile.absolutePath, needsPerm.apkFilePath)

        repo.markPermissionGrantedAndReady()
        val ready = repo.state.value as AppUpdateState.ReadyToInstall
        assertEquals(apkFile.absolutePath, ready.apkFilePath)
    }

    @Test
    fun preFlightSignatureMismatchFailsWithBackupGuidanceAndDeletesIncompatibleApk() = runTest {
        val apkFile = tempFolder.newFile("pitaka-mismatch.apk")
        val prefs = FakePrefs()
        val source = FakeReleaseSource(Result.success(update("0.2.0")))
        val downloader = FakeDownloader(apkFile)
        val rejectingVerifier = UpdateApkVerifier {
            ApkVerificationResult.Invalid(
                kind = UpdateErrorKind.SIGNATURE_MISMATCH,
                title = "Can't install over this build",
                message = "Signing keys differ.",
                guidance = UpdateErrorMapper.BACKUP_AND_REINSTALL_GUIDANCE,
            )
        }
        val repo = AppUpdateRepository(
            currentVersionName = "0.1.0",
            releaseSource = source,
            apkDownloader = downloader,
            preferenceStore = prefs,
            apkVerifier = rejectingVerifier,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        repo.checkForUpdates(manual = true)
        repo.startDownload(scope = this, canInstallPackages = { true })
        advanceUntilIdle()

        val err = repo.state.value as AppUpdateState.Error
        assertEquals(UpdateErrorKind.SIGNATURE_MISMATCH, err.kind)
        assertTrue(err.suggestsBackupAndReinstall)
        assertNull(prefs.pendingUpdateInstallJson)
        assertFalse(apkFile.exists())
    }

    @Test
    fun packageInstallerSessionHandlesPendingConfirmAbortAndConflictFailure() = runTest {
        val apkFile = tempFolder.newFile("pitaka-session.apk")
        val prefs = FakePrefs()
        val source = FakeReleaseSource(Result.success(update("0.2.0")))
        val downloader = FakeDownloader(apkFile)
        val installer = FakePackageInstaller(canInstall = true, nextInstallResult = Result.success(77))
        val repo = AppUpdateRepository(
            currentVersionName = "0.1.0",
            releaseSource = source,
            apkDownloader = downloader,
            preferenceStore = prefs,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        repo.checkForUpdates(manual = true)
        repo.startDownload(scope = this, canInstallPackages = { true })
        advanceUntilIdle()
        assertTrue(repo.state.value is AppUpdateState.ReadyToInstall)

        // Start install session
        repo.startInstall(scope = this, apkInstaller = installer)
        advanceUntilIdle()
        assertTrue(repo.state.value is AppUpdateState.Installing)

        // Pending user confirmation intent arrives
        val confirmIntent = Intent("android.content.pm.action.CONFIRM_INSTALL")
        repo.onInstallEvent(ApkInstallEvent.PendingUserAction(sessionId = 77, confirmIntent = confirmIntent))
        assertNotNull(repo.pendingConfirmIntent.value)
        repo.consumePendingConfirmIntent()
        assertNull(repo.pendingConfirmIntent.value)

        // User taps Cancel -> returns cleanly to ReadyToInstall
        repo.onInstallEvent(ApkInstallEvent.Aborted(sessionId = 77, statusMessage = "User canceled"))
        assertTrue(repo.state.value is AppUpdateState.ReadyToInstall)

        // Retry install, then Android reports STATUS_FAILURE_CONFLICT
        repo.startInstall(scope = this, apkInstaller = installer)
        advanceUntilIdle()
        repo.onInstallEvent(
            ApkInstallEvent.Failed(
                sessionId = 77,
                status = PackageInstaller.STATUS_FAILURE_CONFLICT,
                statusMessage = "INSTALL_FAILED_UPDATE_INCOMPATIBLE",
            ),
        )
        val err = repo.state.value as AppUpdateState.Error
        assertEquals(UpdateErrorKind.SIGNATURE_MISMATCH, err.kind)
        assertTrue(err.suggestsBackupAndReinstall)
        assertNull(prefs.pendingUpdateInstallJson)
    }

    @Test
    fun resumesPersistedDownloadedApkAfterProcessRestartAndDistinguishesErrorKinds() = runTest {
        val apkFile = tempFolder.newFile("pitaka-restart.apk")
        val prefs = FakePrefs()
        val source = FakeReleaseSource(Result.success(update("0.2.0")))
        val downloader = FakeDownloader(apkFile)
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val firstSessionRepo = AppUpdateRepository(
            currentVersionName = "0.1.0",
            releaseSource = source,
            apkDownloader = downloader,
            preferenceStore = prefs,
            ioDispatcher = testDispatcher,
        )

        firstSessionRepo.checkForUpdates(manual = true)
        firstSessionRepo.startDownload(scope = this, canInstallPackages = { false })
        advanceUntilIdle()
        assertTrue(firstSessionRepo.state.value is AppUpdateState.NeedsInstallPermission)
        assertTrue(prefs.pendingUpdateInstallJson != null)

        // Simulate Android 11+ process restart after user enables "Allow from this source"
        val restartedRepo = AppUpdateRepository(
            currentVersionName = "0.1.0",
            releaseSource = source,
            apkDownloader = downloader,
            preferenceStore = prefs,
            ioDispatcher = testDispatcher,
        )
        val resumed = restartedRepo.resumePendingInstallIfAny(canInstallPackages = { true })
        assertTrue(resumed)
        val ready = restartedRepo.state.value as AppUpdateState.ReadyToInstall
        assertEquals(apkFile.absolutePath, ready.apkFilePath)

        // Manual check while ReadyToInstall does not clobber the downloaded APK state
        restartedRepo.checkForUpdates(manual = true)
        assertTrue(restartedRepo.state.value is AppUpdateState.ReadyToInstall)

        // Once the app actually upgrades to 0.2.0, pending metadata is cleared
        val upgradedRepo = AppUpdateRepository(
            currentVersionName = "0.2.0",
            releaseSource = source,
            apkDownloader = downloader,
            preferenceStore = prefs,
            ioDispatcher = testDispatcher,
        )
        assertFalse(upgradedRepo.resumePendingInstallIfAny(canInstallPackages = { true }))
        assertEquals(null, prefs.pendingUpdateInstallJson)

        // Check errors vs download errors set isDownloadError appropriately
        val errSource = FakeReleaseSource(Result.failure(IOException("Timeout")))
        val errRepo = AppUpdateRepository(
            currentVersionName = "0.1.0",
            releaseSource = errSource,
            apkDownloader = downloader.apply { shouldFail = true },
            preferenceStore = FakePrefs(),
            ioDispatcher = testDispatcher,
        )
        errRepo.checkForUpdates(manual = true)
        val checkErr = errRepo.state.value as AppUpdateState.Error
        assertFalse(checkErr.isDownloadError)

        errSource.nextResult = Result.success(update("0.2.0"))
        errRepo.checkForUpdates(manual = true)
        errRepo.startDownload(scope = this, canInstallPackages = { true })
        advanceUntilIdle()
        val downloadErr = errRepo.state.value as AppUpdateState.Error
        assertTrue(downloadErr.isDownloadError)
    }

    @Test
    fun cancelInstallingDuringInFlightSession_ignoresAndAbandonsLateSessionId() = runTest {
        val apkFile = tempFolder.newFile("pitaka-race.apk")
        val prefs = FakePrefs()
        val source = FakeReleaseSource(Result.success(update("0.2.0")))
        val downloader = FakeDownloader(apkFile)
        val installDeferred = CompletableDeferred<Result<Int>>()
        val abandoned = mutableListOf<Int>()
        val installer = object : ApkPackageInstaller {
            override fun canRequestPackageInstalls(): Boolean = true
            override fun createUnknownSourcesSettingsIntent(): Intent = Intent()
            override suspend fun installApk(apkFile: File): Result<Int> =
                withContext(NonCancellable) { installDeferred.await() }
            override fun abandonSession(sessionId: Int) {
                abandoned += sessionId
            }
        }
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val repo = AppUpdateRepository(
            currentVersionName = "0.1.0",
            releaseSource = source,
            apkDownloader = downloader,
            preferenceStore = prefs,
            ioDispatcher = testDispatcher,
        )

        repo.checkForUpdates(manual = true)
        repo.startDownload(scope = this, canInstallPackages = { true })
        advanceUntilIdle()
        assertTrue(repo.state.value is AppUpdateState.ReadyToInstall)

        repo.startInstall(scope = this, apkInstaller = installer)
        testScheduler.runCurrent()
        assertTrue(repo.state.value is AppUpdateState.Installing)

        // Cancel while installApk() is still suspended
        repo.cancelInstalling(apkInstaller = installer)
        assertTrue(repo.state.value is AppUpdateState.ReadyToInstall)

        // Late sessionId returns after cancellation
        installDeferred.complete(Result.success(99))
        advanceUntilIdle()

        assertTrue(repo.state.value is AppUpdateState.ReadyToInstall)
        // Late session must be abandoned rather than leaked/recorded
        assertEquals(listOf(99), abandoned)
        // Subsequent install event for a new session is NOT filtered out by stale session 99
        repo.onInstallEvent(ApkInstallEvent.Succeeded(sessionId = 100))
        assertEquals(AppUpdateState.Idle, repo.state.value)
    }

    @Test
    fun diskCleanupAndApkExistsChecks_dispatchOntoIoDispatcherInsteadOfCallerThread() = runTest {
        val apkFile = tempFolder.newFile("pitaka-io.apk")
        val prefs = FakePrefs()
        val source = FakeReleaseSource(Result.success(update("0.2.0")))
        val downloader = FakeDownloader(apkFile)
        val installer = FakePackageInstaller(canInstall = true, nextInstallResult = Result.success(55))
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val repo = AppUpdateRepository(
            currentVersionName = "0.1.0",
            releaseSource = source,
            apkDownloader = downloader,
            preferenceStore = prefs,
            ioDispatcher = testDispatcher,
        )

        repo.checkForUpdates(manual = true)
        repo.startDownload(scope = this, canInstallPackages = { true })
        advanceUntilIdle()
        repo.startInstall(scope = this, apkInstaller = installer)
        advanceUntilIdle()

        // 1) Failed conflict purges APK asynchronously on ioDispatcher
        repo.onInstallEvent(
            ApkInstallEvent.Failed(
                sessionId = 55,
                status = PackageInstaller.STATUS_FAILURE_CONFLICT,
                statusMessage = "CONFLICT",
            ),
        )
        assertTrue("APK deletion must be dispatched on ioDispatcher, not caller thread", apkFile.exists())
        advanceUntilIdle()
        assertFalse(apkFile.exists())

        // 2) Succeeded cleans up old downloads asynchronously on ioDispatcher
        downloader.cleanedUp = false
        repo.onInstallEvent(ApkInstallEvent.Succeeded(sessionId = 55))
        assertFalse("cleanupOldDownloads must be dispatched on ioDispatcher, not caller thread", downloader.cleanedUp)
        advanceUntilIdle()
        assertTrue(downloader.cleanedUp)

        // 3) cancelInstalling checks missing APK off caller thread and downgrades ReadyToInstall -> Available
        val missingApk = tempFolder.newFile("pitaka-missing.apk")
        val downloader2 = FakeDownloader(missingApk)
        val repo2 = AppUpdateRepository(
            currentVersionName = "0.1.0",
            releaseSource = source,
            apkDownloader = downloader2,
            preferenceStore = FakePrefs(),
            ioDispatcher = testDispatcher,
        )
        repo2.checkForUpdates(manual = true)
        repo2.startDownload(scope = this, canInstallPackages = { true })
        advanceUntilIdle()
        repo2.startInstall(scope = this, apkInstaller = installer)
        advanceUntilIdle()
        assertTrue(missingApk.delete())

        repo2.cancelInstalling(apkInstaller = installer)
        // Optimistically ReadyToInstall until ioDispatcher verifies file absence
        assertTrue(repo2.state.value is AppUpdateState.ReadyToInstall)
        advanceUntilIdle()
        assertTrue(repo2.state.value is AppUpdateState.Available)
    }
}
