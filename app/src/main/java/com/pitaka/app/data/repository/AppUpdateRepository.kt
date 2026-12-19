package com.pitaka.app.data.repository

import android.content.Intent
import android.content.pm.PackageInstaller
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.update.ApkFileDownloader
import com.pitaka.app.data.update.ApkInstallEvent
import com.pitaka.app.data.update.ApkPackageInstaller
import com.pitaka.app.data.update.ApkVerificationResult
import com.pitaka.app.data.update.UpdateApkVerifier
import com.pitaka.app.data.update.UpdateErrorMapper
import com.pitaka.app.data.update.UpdateReleaseSource
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AppVersion
import com.pitaka.app.domain.model.AvailableUpdate
import com.pitaka.app.domain.model.PendingUpdateInstall
import com.pitaka.app.domain.model.UpdateErrorKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

interface UpdatePreferenceStore {
    var lastUpdateCheckMillis: Long?
    var dismissedUpdateVersion: String?
    var pendingUpdateInstallJson: String?
        get() = null
        set(_) {}
}

class PreferencesUpdateStore(
    private val preferences: PitakaPreferences,
) : UpdatePreferenceStore {
    override var lastUpdateCheckMillis: Long?
        get() = preferences.getLastUpdateCheckMillis()
        set(value) = preferences.setLastUpdateCheckMillis(value)

    override var dismissedUpdateVersion: String?
        get() = preferences.getDismissedUpdateVersion()
        set(value) = preferences.setDismissedUpdateVersion(value)

    override var pendingUpdateInstallJson: String?
        get() = preferences.getPendingUpdateInstallJson()
        set(value) = preferences.setPendingUpdateInstallJson(value)
}

class AppUpdateRepository(
    val currentVersionName: String,
    private val releaseSource: UpdateReleaseSource,
    private val apkDownloader: ApkFileDownloader,
    private val preferenceStore: UpdatePreferenceStore,
    private val apkVerifier: UpdateApkVerifier = UpdateApkVerifier { ApkVerificationResult.Valid },
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val autoCheckIntervalMillis: Long = DEFAULT_AUTO_CHECK_INTERVAL_MILLIS,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private val _pendingConfirmIntent = MutableStateFlow<Intent?>(null)
    val pendingConfirmIntent: StateFlow<Intent?> = _pendingConfirmIntent.asStateFlow()

    private val ioScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val trackingLock = Any()

    private var downloadJob: Job? = null
    private var installJob: Job? = null
    @Volatile
    private var activeDownloadToken: Any? = null
    @Volatile
    private var lastDiscoveredUpdate: AvailableUpdate? = null
    @Volatile
    private var activeInstallToken: Any? = null
    @Volatile
    private var activeInstallSessionId: Int = -1
    @Volatile
    private var activeInstallUpdate: AvailableUpdate? = null
    @Volatile
    private var activeInstallApkPath: String? = null

    private val pendingJson = Json {
        ignoreUnknownKeys = true
    }

    /**
     * Restores a downloaded APK install flow after Android 11+ restarts the app process
     * when the user grants "Allow from this source" in system settings.
     */
    suspend fun resumePendingInstallIfAny(canInstallPackages: () -> Boolean): Boolean {
        val currentState = _state.value
        if (currentState is AppUpdateState.Downloading ||
            currentState is AppUpdateState.ReadyToInstall ||
            currentState is AppUpdateState.NeedsInstallPermission ||
            currentState is AppUpdateState.Installing
        ) {
            return true
        }

        val raw = preferenceStore.pendingUpdateInstallJson ?: return false
        val pending = runCatching { pendingJson.decodeFromString<PendingUpdateInstall>(raw) }.getOrNull()
        if (pending == null) {
            preferenceStore.pendingUpdateInstallJson = null
            return false
        }

        val currentVersion = AppVersion.parse(currentVersionName)
        val pendingVersion = AppVersion.parse(pending.update.versionName)
        val apkFile = File(pending.apkFilePath)
        val isNewer = currentVersion != null && pendingVersion != null && pendingVersion > currentVersion
        val fileValid = withContext(ioDispatcher) { apkFile.isFile && apkFile.length() > 0L }

        if (!isNewer || !fileValid) {
            preferenceStore.pendingUpdateInstallJson = null
            if (!isNewer) {
                withContext(ioDispatcher) { apkDownloader.cleanupOldDownloads() }
            }
            return false
        }

        lastDiscoveredUpdate = pending.update
        val verification = withContext(ioDispatcher) { apkVerifier.verify(apkFile) }
        if (verification is ApkVerificationResult.Invalid) {
            handleVerificationFailure(
                invalid = verification,
                update = pending.update,
                apkFile = apkFile,
            )
            return true
        }

        _state.value = if (canInstallPackages()) {
            AppUpdateState.ReadyToInstall(
                update = pending.update,
                apkFilePath = pending.apkFilePath,
            )
        } else {
            AppUpdateState.NeedsInstallPermission(
                update = pending.update,
                apkFilePath = pending.apkFilePath,
            )
        }
        return true
    }

    suspend fun checkForUpdates(manual: Boolean) {
        val currentState = _state.value
        if (currentState is AppUpdateState.Downloading ||
            currentState is AppUpdateState.Checking ||
            currentState is AppUpdateState.ReadyToInstall ||
            currentState is AppUpdateState.NeedsInstallPermission ||
            currentState is AppUpdateState.Installing
        ) {
            return
        }

        val now = nowProvider()
        if (!manual) {
            val lastCheck = preferenceStore.lastUpdateCheckMillis
            if (lastCheck != null && (now - lastCheck) < autoCheckIntervalMillis) {
                return
            }
        }

        val previousState = _state.value
        _state.value = AppUpdateState.Checking(isManual = manual)

        val result = releaseSource.fetchLatestRelease()
        if (result.isFailure) {
            if (manual) {
                val error = result.exceptionOrNull() ?: IOException("Update check failed")
                _state.value = UpdateErrorMapper.fromCheckThrowable(
                    error = error,
                    lastUpdate = lastDiscoveredUpdate,
                )
            } else {
                _state.value = if (previousState is AppUpdateState.Available) previousState else AppUpdateState.Idle
            }
            return
        }

        preferenceStore.lastUpdateCheckMillis = now
        val latest = result.getOrNull()
        val currentVersion = AppVersion.parse(currentVersionName)
        val latestVersion = latest?.let { AppVersion.parse(it.versionName) }

        if (latest != null && currentVersion != null && latestVersion != null && latestVersion > currentVersion) {
            lastDiscoveredUpdate = latest
            val isDismissed = preferenceStore.dismissedUpdateVersion == latest.versionName
            _state.value = AppUpdateState.Available(
                update = latest,
                currentVersionName = currentVersionName,
                showDialog = manual || !isDismissed,
            )
        } else {
            lastDiscoveredUpdate = null
            preferenceStore.pendingUpdateInstallJson = null
            withContext(ioDispatcher) {
                apkDownloader.cleanupOldDownloads()
            }
            _state.value = if (manual) {
                AppUpdateState.UpToDate(currentVersionName = currentVersionName)
            } else {
                AppUpdateState.Idle
            }
        }
    }

    fun dismissPromptForVersion(versionName: String) {
        preferenceStore.dismissedUpdateVersion = versionName
        preferenceStore.pendingUpdateInstallJson = null
        clearActiveInstallTracking()
        val current = _state.value
        if (current is AppUpdateState.Available && current.update.versionName == versionName) {
            _state.value = current.copy(showDialog = false)
        } else if (current is AppUpdateState.ReadyToInstall ||
            current is AppUpdateState.NeedsInstallPermission ||
            current is AppUpdateState.Installing
        ) {
            val update = lastDiscoveredUpdate
            _state.value = if (update != null) {
                AppUpdateState.Available(
                    update = update,
                    currentVersionName = currentVersionName,
                    showDialog = false,
                )
            } else {
                AppUpdateState.Idle
            }
        }
    }

    fun openPromptForAvailableUpdate() {
        val update = lastDiscoveredUpdate ?: return
        _state.value = AppUpdateState.Available(
            update = update,
            currentVersionName = currentVersionName,
            showDialog = true,
        )
    }

    fun startDownload(
        scope: CoroutineScope,
        canInstallPackages: () -> Boolean,
    ) {
        val update = when (val current = _state.value) {
            is AppUpdateState.Available -> current.update
            is AppUpdateState.Error -> current.update
            is AppUpdateState.ReadyToInstall -> current.update
            is AppUpdateState.NeedsInstallPermission -> current.update
            is AppUpdateState.Installing -> current.update
            else -> lastDiscoveredUpdate
        } ?: return

        lastDiscoveredUpdate = update
        clearActiveInstallTracking()
        val token = Any()
        activeDownloadToken = token
        downloadJob?.cancel()
        _state.value = AppUpdateState.Downloading(
            update = update,
            downloadedBytes = 0L,
            totalBytes = update.apkSizeBytes,
        )

        downloadJob = scope.launch {
            try {
                val downloadResult = apkDownloader.download(update) { downloaded, total ->
                    if (activeDownloadToken === token) {
                        _state.value = AppUpdateState.Downloading(
                            update = update,
                            downloadedBytes = downloaded,
                            totalBytes = total,
                        )
                    }
                }
                if (activeDownloadToken !== token) return@launch
                if (downloadResult.isSuccess) {
                    val file = downloadResult.getOrThrow()
                    val verification = withContext(ioDispatcher) { apkVerifier.verify(file) }
                    if (activeDownloadToken !== token) return@launch
                    if (verification is ApkVerificationResult.Invalid) {
                        handleVerificationFailure(
                            invalid = verification,
                            update = update,
                            apkFile = file,
                        )
                        return@launch
                    }

                    preferenceStore.pendingUpdateInstallJson = pendingJson.encodeToString(
                        PendingUpdateInstall(
                            update = update,
                            apkFilePath = file.absolutePath,
                        ),
                    )
                    _state.value = if (canInstallPackages()) {
                        AppUpdateState.ReadyToInstall(
                            update = update,
                            apkFilePath = file.absolutePath,
                        )
                    } else {
                        AppUpdateState.NeedsInstallPermission(
                            update = update,
                            apkFilePath = file.absolutePath,
                        )
                    }
                } else {
                    val error = downloadResult.exceptionOrNull() ?: IOException("Download failed")
                    _state.value = UpdateErrorMapper.fromDownloadThrowable(
                        error = error,
                        update = update,
                    )
                }
            } catch (_: CancellationException) {
                if (activeDownloadToken === token) {
                    activeDownloadToken = null
                    _state.value = AppUpdateState.Available(
                        update = update,
                        currentVersionName = currentVersionName,
                        showDialog = false,
                    )
                }
            }
        }
    }

    fun cancelDownload() {
        activeDownloadToken = null
        downloadJob?.cancel()
        downloadJob = null
        preferenceStore.pendingUpdateInstallJson = null
        val update = lastDiscoveredUpdate
        _state.value = if (update != null) {
            AppUpdateState.Available(
                update = update,
                currentVersionName = currentVersionName,
                showDialog = false,
            )
        } else {
            AppUpdateState.Idle
        }
    }

    fun startInstall(
        scope: CoroutineScope,
        apkInstaller: ApkPackageInstaller,
    ) {
        val (update, apkFilePath) = when (val current = _state.value) {
            is AppUpdateState.ReadyToInstall -> current.update to current.apkFilePath
            is AppUpdateState.Error -> {
                val u = current.update ?: return
                val path = current.apkFilePath ?: return
                u to path
            }
            else -> return
        }

        if (!apkInstaller.canRequestPackageInstalls()) {
            _state.value = AppUpdateState.NeedsInstallPermission(
                update = update,
                apkFilePath = apkFilePath,
            )
            return
        }

        lastDiscoveredUpdate = update
        val installToken = Any()
        synchronized(trackingLock) {
            installJob?.cancel()
            activeInstallToken = installToken
            activeInstallSessionId = -1
            activeInstallUpdate = update
            activeInstallApkPath = apkFilePath
            _pendingConfirmIntent.value = null
            _state.value = AppUpdateState.Installing(
                update = update,
                apkFilePath = apkFilePath,
            )
        }

        val launchedJob = scope.launch {
            try {
                val apkFile = File(apkFilePath)
                val verification = withContext(ioDispatcher) { apkVerifier.verify(apkFile) }
                if (activeInstallToken !== installToken || _state.value !is AppUpdateState.Installing) {
                    return@launch
                }
                if (verification is ApkVerificationResult.Invalid) {
                    clearActiveInstallTracking()
                    handleVerificationFailure(
                        invalid = verification,
                        update = update,
                        apkFile = apkFile,
                    )
                    return@launch
                }

                val sessionResult = apkInstaller.installApk(apkFile)
                if (sessionResult.isSuccess) {
                    val sessionId = sessionResult.getOrThrow()
                    val shouldAbandon = synchronized(trackingLock) {
                        if (activeInstallToken === installToken && _state.value is AppUpdateState.Installing) {
                            activeInstallSessionId = sessionId
                            false
                        } else {
                            _state.value !is AppUpdateState.Idle
                        }
                    }
                    if (shouldAbandon && sessionId >= 0) {
                        runCatching { apkInstaller.abandonSession(sessionId) }
                    }
                } else {
                    val error = sessionResult.exceptionOrNull() ?: IOException("Install launch failed")
                    val shouldReportError = synchronized(trackingLock) {
                        if (activeInstallToken === installToken && _state.value is AppUpdateState.Installing) {
                            clearActiveInstallTrackingLocked()
                            true
                        } else {
                            false
                        }
                    }
                    if (shouldReportError) {
                        _state.value = UpdateErrorMapper.fromInstallLaunchThrowable(
                            error = error,
                            update = update,
                            apkFilePath = apkFilePath,
                        )
                    }
                }
            } catch (_: CancellationException) {
                // Cancellation is handled by cancelInstalling / dismissPromptForVersion
            }
        }
        synchronized(trackingLock) {
            if (activeInstallToken === installToken) {
                installJob = launchedJob
            }
        }
    }

    fun cancelInstalling(apkInstaller: ApkPackageInstaller? = null) {
        val (sessionId, update, apkPath) = synchronized(trackingLock) {
            val currentSessionId = activeInstallSessionId
            val currentState = _state.value
            val currentUpdate = activeInstallUpdate
                ?: (currentState as? AppUpdateState.Installing)?.update
                ?: lastDiscoveredUpdate
            val currentApkPath = activeInstallApkPath
                ?: (currentState as? AppUpdateState.Installing)?.apkFilePath
            clearActiveInstallTrackingLocked()
            Triple(currentSessionId, currentUpdate, currentApkPath)
        }
        if (sessionId >= 0) {
            apkInstaller?.abandonSession(sessionId)
        }
        when {
            update != null && apkPath != null -> {
                val readyState = AppUpdateState.ReadyToInstall(
                    update = update,
                    apkFilePath = apkPath,
                )
                _state.value = readyState
                ioScope.launch {
                    val exists = runCatching { File(apkPath).isFile }.getOrDefault(false)
                    if (!exists) {
                        _state.compareAndSet(
                            expect = readyState,
                            update = AppUpdateState.Available(
                                update = update,
                                currentVersionName = currentVersionName,
                                showDialog = false,
                            ),
                        )
                    }
                }
            }
            update != null -> {
                _state.value = AppUpdateState.Available(
                    update = update,
                    currentVersionName = currentVersionName,
                    showDialog = false,
                )
            }
            else -> {
                _state.value = AppUpdateState.Idle
            }
        }
    }

    fun onInstallEvent(event: ApkInstallEvent) {
        val (trackedSessionId, trackedUpdate, trackedApkPath) = synchronized(trackingLock) {
            Triple(activeInstallSessionId, activeInstallUpdate, activeInstallApkPath)
        }
        if (trackedSessionId >= 0 && event.sessionId >= 0 && event.sessionId != trackedSessionId) {
            return
        }
        val currentState = _state.value
        val update = trackedUpdate
            ?: (currentState as? AppUpdateState.Installing)?.update
            ?: (currentState as? AppUpdateState.ReadyToInstall)?.update
            ?: lastDiscoveredUpdate
        val apkPath = trackedApkPath
            ?: (currentState as? AppUpdateState.Installing)?.apkFilePath
            ?: (currentState as? AppUpdateState.ReadyToInstall)?.apkFilePath

        when (event) {
            is ApkInstallEvent.PendingUserAction -> {
                _pendingConfirmIntent.value = event.confirmIntent
            }

            is ApkInstallEvent.Succeeded -> {
                clearActiveInstallTracking()
                preferenceStore.pendingUpdateInstallJson = null
                ioScope.launch {
                    runCatching { apkDownloader.cleanupOldDownloads() }
                }
                _state.value = AppUpdateState.Idle
            }

            is ApkInstallEvent.Aborted -> {
                clearActiveInstallTracking()
                _state.value = when {
                    update != null && apkPath != null -> AppUpdateState.ReadyToInstall(
                        update = update,
                        apkFilePath = apkPath,
                    )
                    update != null -> AppUpdateState.Available(
                        update = update,
                        currentVersionName = currentVersionName,
                        showDialog = false,
                    )
                    else -> AppUpdateState.Idle
                }
            }

            is ApkInstallEvent.Failed -> {
                clearActiveInstallTracking()
                val shouldPurgeApk = event.status == PackageInstaller.STATUS_FAILURE_INVALID ||
                    event.status == PackageInstaller.STATUS_FAILURE_CONFLICT
                if (shouldPurgeApk) {
                    preferenceStore.pendingUpdateInstallJson = null
                    apkPath?.let { path ->
                        ioScope.launch {
                            runCatching { File(path).delete() }
                        }
                    }
                }
                if (update != null) {
                    _state.value = UpdateErrorMapper.fromInstallStatus(
                        status = event.status,
                        statusMessage = event.statusMessage,
                        update = update,
                        apkFilePath = if (shouldPurgeApk) null else apkPath,
                    )
                }
            }
        }
    }

    fun consumePendingConfirmIntent() {
        _pendingConfirmIntent.value = null
    }

    fun reportInstallLaunchFailure(error: Throwable) {
        val currentState = _state.value
        val update = activeInstallUpdate
            ?: (currentState as? AppUpdateState.Installing)?.update
            ?: (currentState as? AppUpdateState.ReadyToInstall)?.update
            ?: lastDiscoveredUpdate
        val apkPath = activeInstallApkPath
            ?: (currentState as? AppUpdateState.Installing)?.apkFilePath
            ?: (currentState as? AppUpdateState.ReadyToInstall)?.apkFilePath
        clearActiveInstallTracking()
        if (update != null) {
            _state.value = UpdateErrorMapper.fromInstallLaunchThrowable(
                error = error,
                update = update,
                apkFilePath = apkPath,
            )
        }
    }

    fun markPermissionGrantedAndReady() {
        val current = _state.value
        if (current is AppUpdateState.NeedsInstallPermission) {
            _state.value = AppUpdateState.ReadyToInstall(
                update = current.update,
                apkFilePath = current.apkFilePath,
            )
        }
    }

    fun clearTransientError() {
        val current = _state.value
        if (current is AppUpdateState.Error) {
            val update = current.update ?: lastDiscoveredUpdate
            _state.value = if (update != null) {
                AppUpdateState.Available(
                    update = update,
                    currentVersionName = currentVersionName,
                    showDialog = false,
                )
            } else {
                AppUpdateState.Idle
            }
        }
    }

    private suspend fun handleVerificationFailure(
        invalid: ApkVerificationResult.Invalid,
        update: AvailableUpdate,
        apkFile: File,
    ) {
        preferenceStore.pendingUpdateInstallJson = null
        if (invalid.kind in PURGEABLE_VERIFICATION_ERRORS) {
            withContext(ioDispatcher) {
                runCatching { apkFile.delete() }
            }
        }
        _state.value = invalid.toErrorState(update)
    }

    private fun clearActiveInstallTracking() {
        synchronized(trackingLock) {
            clearActiveInstallTrackingLocked()
        }
    }

    private fun clearActiveInstallTrackingLocked() {
        installJob?.cancel()
        installJob = null
        activeInstallToken = null
        activeInstallSessionId = -1
        activeInstallUpdate = null
        activeInstallApkPath = null
        _pendingConfirmIntent.value = null
    }

    companion object {
        val DEFAULT_AUTO_CHECK_INTERVAL_MILLIS: Long = TimeUnit.HOURS.toMillis(6)

        private val PURGEABLE_VERIFICATION_ERRORS = setOf(
            UpdateErrorKind.CORRUPT_APK,
            UpdateErrorKind.SIGNATURE_MISMATCH,
            UpdateErrorKind.PACKAGE_MISMATCH,
            UpdateErrorKind.VERSION_DOWNGRADE,
            UpdateErrorKind.INCOMPATIBLE_DEVICE,
        )
    }
}
