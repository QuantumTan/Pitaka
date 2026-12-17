package com.pitaka.app.data.repository

import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.update.ApkFileDownloader
import com.pitaka.app.data.update.UpdateReleaseSource
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AppVersion
import com.pitaka.app.domain.model.AvailableUpdate
import com.pitaka.app.domain.model.PendingUpdateInstall
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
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
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val autoCheckIntervalMillis: Long = DEFAULT_AUTO_CHECK_INTERVAL_MILLIS,
) {
    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private var downloadJob: Job? = null
    private var activeDownloadToken: Any? = null
    private var lastDiscoveredUpdate: AvailableUpdate? = null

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
            currentState is AppUpdateState.NeedsInstallPermission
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
        val fileValid = withContext(Dispatchers.IO) { apkFile.isFile && apkFile.length() > 0L }

        if (!isNewer || !fileValid) {
            preferenceStore.pendingUpdateInstallJson = null
            if (!isNewer) {
                withContext(Dispatchers.IO) { apkDownloader.cleanupOldDownloads() }
            }
            return false
        }

        lastDiscoveredUpdate = pending.update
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
            currentState is AppUpdateState.NeedsInstallPermission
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
                val detail = result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                _state.value = AppUpdateState.Error(
                    message = detail?.let { "Could not check for updates ($it)" }
                        ?: "Could not check for updates. Check your internet connection.",
                    update = lastDiscoveredUpdate,
                    isDownloadError = false,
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
            withContext(Dispatchers.IO) {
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
        val current = _state.value
        if (current is AppUpdateState.Available && current.update.versionName == versionName) {
            _state.value = current.copy(showDialog = false)
        } else if (current is AppUpdateState.ReadyToInstall || current is AppUpdateState.NeedsInstallPermission) {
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
            else -> lastDiscoveredUpdate
        } ?: return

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
                    _state.value = AppUpdateState.Error(
                        message = downloadResult.exceptionOrNull()?.message
                            ?: "Download failed. Please try again.",
                        update = update,
                        isDownloadError = true,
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

    companion object {
        val DEFAULT_AUTO_CHECK_INTERVAL_MILLIS: Long = TimeUnit.HOURS.toMillis(6)
    }
}
