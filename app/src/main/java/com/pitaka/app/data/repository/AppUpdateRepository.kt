package com.pitaka.app.data.repository

import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.update.ApkFileDownloader
import com.pitaka.app.data.update.UpdateReleaseSource
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AppVersion
import com.pitaka.app.domain.model.AvailableUpdate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

interface UpdatePreferenceStore {
    var lastUpdateCheckMillis: Long?
    var dismissedUpdateVersion: String?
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
    private var lastDiscoveredUpdate: AvailableUpdate? = null

    suspend fun checkForUpdates(manual: Boolean) {
        val currentState = _state.value
        if (currentState is AppUpdateState.Downloading || currentState is AppUpdateState.Checking) {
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
            apkDownloader.cleanupOldDownloads()
            _state.value = if (manual) {
                AppUpdateState.UpToDate(currentVersionName = currentVersionName)
            } else {
                AppUpdateState.Idle
            }
        }
    }

    fun dismissPromptForVersion(versionName: String) {
        preferenceStore.dismissedUpdateVersion = versionName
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

        downloadJob?.cancel()
        _state.value = AppUpdateState.Downloading(
            update = update,
            downloadedBytes = 0L,
            totalBytes = update.apkSizeBytes,
        )

        downloadJob = scope.launch {
            try {
                val downloadResult = apkDownloader.download(update) { downloaded, total ->
                    _state.value = AppUpdateState.Downloading(
                        update = update,
                        downloadedBytes = downloaded,
                        totalBytes = total,
                    )
                }
                if (downloadResult.isSuccess) {
                    val file = downloadResult.getOrThrow()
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
                    )
                }
            } catch (_: CancellationException) {
                _state.value = AppUpdateState.Available(
                    update = update,
                    currentVersionName = currentVersionName,
                    showDialog = false,
                )
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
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
