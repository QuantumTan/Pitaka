package com.pitaka.app.data.repository

import com.pitaka.app.data.update.ApkFileDownloader
import com.pitaka.app.data.update.UpdateReleaseSource
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AvailableUpdate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdateRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakePrefs : UpdatePreferenceStore {
        override var lastUpdateCheckMillis: Long? = null
        override var dismissedUpdateVersion: String? = null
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
            file.writeBytes(byteArrayOf(1, 2, 3, 4))
            return Result.success(file)
        }

        override fun cleanupOldDownloads() {
            cleanedUp = true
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
}
