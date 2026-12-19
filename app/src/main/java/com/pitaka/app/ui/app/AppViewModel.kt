package com.pitaka.app.ui.app

import android.content.Intent
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.AppUpdateRepository
import com.pitaka.app.data.repository.AuthRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.sync.CloudSyncManager
import com.pitaka.app.data.sync.SyncTrigger
import com.pitaka.app.data.update.ApkPackageInstaller
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.SyncConflictResolution
import com.pitaka.app.domain.model.SyncStatus
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.ThemePalette
import com.pitaka.app.domain.usecase.PerformUndoUseCase
import com.pitaka.app.domain.usecase.UndoAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePalette: ThemePalette = ThemePalette.COBALT,
    val appLockEnabled: Boolean = false,
    val hideInRecents: Boolean = false,
    val onboardingCompleted: Boolean = true,
)

class AppViewModel(
    private val settingsRepository: SettingsRepository,
    private val performUndoUseCase: PerformUndoUseCase,
    private val feedbackBus: UiFeedbackBus,
    private val appUpdateRepository: AppUpdateRepository? = null,
    private val authRepository: AuthRepository? = null,
    private val cloudSyncManager: CloudSyncManager? = null,
    private val hasExistingUserData: (suspend () -> Boolean)? = null,
    private val elapsedRealtimeProvider: () -> Long = { SystemClock.elapsedRealtime() },
) : ViewModel() {

    val uiState: StateFlow<AppUiState> = combine(
        settingsRepository.themeMode,
        settingsRepository.themePalette,
        settingsRepository.appLockEnabled,
        settingsRepository.hideInRecents,
        settingsRepository.onboardingCompleted,
    ) { themeMode, themePalette, appLockEnabled, hideInRecents, onboardingCompleted ->
        AppUiState(
            themeMode = themeMode,
            themePalette = themePalette,
            appLockEnabled = appLockEnabled,
            hideInRecents = hideInRecents,
            onboardingCompleted = onboardingCompleted,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppUiState(
            themeMode = settingsRepository.themeMode.value,
            themePalette = settingsRepository.themePalette.value,
            appLockEnabled = settingsRepository.appLockEnabled.value,
            hideInRecents = settingsRepository.hideInRecents.value,
            onboardingCompleted = settingsRepository.onboardingCompleted.value,
        ),
    )

    init {
        if (!settingsRepository.onboardingCompleted.value) {
            if (authRepository?.sessionState?.value is AuthSessionState.SignedIn) {
                settingsRepository.markOnboardingCompleted()
            } else if (hasExistingUserData != null) {
                viewModelScope.launch(Dispatchers.IO) {
                    val hasData = runCatching { hasExistingUserData.invoke() }.getOrDefault(false)
                    if (hasData) {
                        settingsRepository.markOnboardingCompleted()
                    }
                }
            }
        }
    }

    fun completeOnboardingAsGuest() {
        settingsRepository.markOnboardingCompleted()
    }

    val feedbackEvents: Flow<FeedbackEvent> = feedbackBus.events

    val updateState: StateFlow<AppUpdateState> =
        appUpdateRepository?.state ?: MutableStateFlow(AppUpdateState.Idle)

    val pendingInstallConfirmIntent: StateFlow<Intent?> =
        appUpdateRepository?.pendingConfirmIntent ?: MutableStateFlow(null)

    val syncStatus: StateFlow<SyncStatus> =
        cloudSyncManager?.status ?: MutableStateFlow(SyncStatus.SignedOut)

    private val _isResolvingSyncConflict = MutableStateFlow(false)
    val isResolvingSyncConflict: StateFlow<Boolean> = _isResolvingSyncConflict.asStateFlow()

    private val _syncConflictDismissed = MutableStateFlow(false)
    val syncConflictDismissed: StateFlow<Boolean> = _syncConflictDismissed.asStateFlow()

    fun dismissSyncConflictDialog() {
        _syncConflictDismissed.value = true
    }

    fun reopenSyncConflictDialog() {
        _syncConflictDismissed.value = false
    }

    fun resolveSyncConflict(resolution: SyncConflictResolution) {
        val manager = cloudSyncManager ?: return
        if (_isResolvingSyncConflict.value) return
        viewModelScope.launch {
            _isResolvingSyncConflict.value = true
            val result = manager.resolveConflict(resolution)
            _isResolvingSyncConflict.value = false
            result.onSuccess {
                _syncConflictDismissed.value = false
                val message = when (resolution) {
                    SyncConflictResolution.MERGE_BOTH -> "Merged local and cloud data"
                    SyncConflictResolution.USE_CLOUD -> "Restored cloud data"
                    SyncConflictResolution.KEEP_LOCAL -> "Kept this phone's data and synced"
                }
                feedbackBus.emit(message)
            }.onFailure { error ->
                feedbackBus.emit(
                    error.message?.takeIf { it.isNotBlank() } ?: "Could not complete sync right now",
                )
            }
        }
    }

    fun triggerManualSync() {
        val manager = cloudSyncManager ?: return
        viewModelScope.launch {
            manager.syncNow(SyncTrigger.MANUAL)
        }
    }

    val isAppLockEnabledNow: Boolean
        get() = settingsRepository.appLockEnabled.value

    private val _isSessionUnlocked = MutableStateFlow(!settingsRepository.appLockEnabled.value)
    val isSessionUnlocked: StateFlow<Boolean> = _isSessionUnlocked.asStateFlow()

    @Volatile
    private var autoLockSuppressedUntilElapsedMs: Long? = null

    @Volatile
    private var deferredAutoLockDeadlineElapsedMs: Long? = null

    fun unlockSession() {
        autoLockSuppressedUntilElapsedMs = null
        deferredAutoLockDeadlineElapsedMs = null
        _isSessionUnlocked.value = true
    }

    fun suppressNextAutoLock() {
        autoLockSuppressedUntilElapsedMs = elapsedRealtimeProvider() + AUTO_LOCK_SUPPRESSION_WINDOW_MS
        deferredAutoLockDeadlineElapsedMs = null
    }

    fun checkDeferredAutoLock() {
        val deferredDeadline = deferredAutoLockDeadlineElapsedMs ?: return
        if (elapsedRealtimeProvider() > deferredDeadline) {
            autoLockSuppressedUntilElapsedMs = null
            deferredAutoLockDeadlineElapsedMs = null
            if (settingsRepository.appLockEnabled.value) {
                _isSessionUnlocked.value = false
            }
        }
    }

    fun clearAutoLockSuppression() {
        val deferredDeadline = deferredAutoLockDeadlineElapsedMs
        autoLockSuppressedUntilElapsedMs = null
        deferredAutoLockDeadlineElapsedMs = null
        if (deferredDeadline != null &&
            elapsedRealtimeProvider() > deferredDeadline &&
            settingsRepository.appLockEnabled.value
        ) {
            _isSessionUnlocked.value = false
        }
    }

    fun lockSessionIfEnabled() {
        val now = elapsedRealtimeProvider()
        val suppressedUntil = autoLockSuppressedUntilElapsedMs
        autoLockSuppressedUntilElapsedMs = null
        if (suppressedUntil != null && now <= suppressedUntil) {
            deferredAutoLockDeadlineElapsedMs = suppressedUntil
            return
        }
        deferredAutoLockDeadlineElapsedMs = null
        if (settingsRepository.appLockEnabled.value) {
            _isSessionUnlocked.value = false
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        settingsRepository.setThemeMode(mode)
    }

    fun setThemePalette(palette: ThemePalette) {
        settingsRepository.setThemePalette(palette)
    }

    fun setAppLockEnabled(enabled: Boolean) {
        settingsRepository.setAppLockEnabled(enabled)
        if (!enabled) {
            autoLockSuppressedUntilElapsedMs = null
            deferredAutoLockDeadlineElapsedMs = null
            _isSessionUnlocked.value = true
        }
    }

    suspend fun performUndo(action: UndoAction): Result<Unit> = runCatching {
        performUndoUseCase(action)
        feedbackBus.emit("Undone")
    }.onFailure { error ->
        feedbackBus.emit(error.message?.takeIf { it.isNotBlank() } ?: "Could not undo this action")
    }

    fun checkForUpdatesIfDue(canInstallPackages: () -> Boolean = { true }) {
        val repo = appUpdateRepository ?: return
        viewModelScope.launch {
            if (!repo.resumePendingInstallIfAny(canInstallPackages)) {
                repo.checkForUpdates(manual = false)
            }
        }
    }

    fun checkForUpdatesManually() {
        val repo = appUpdateRepository ?: return
        viewModelScope.launch {
            repo.checkForUpdates(manual = true)
            if (repo.state.value is AppUpdateState.UpToDate) {
                feedbackBus.emit("Pitaka v${repo.currentVersionName} is up to date")
            }
        }
    }

    fun startUpdateDownload(canInstallPackages: () -> Boolean) {
        appUpdateRepository?.startDownload(
            scope = viewModelScope,
            canInstallPackages = canInstallPackages,
        )
    }

    fun cancelUpdateDownload() {
        appUpdateRepository?.cancelDownload()
    }

    fun dismissUpdatePrompt(versionName: String) {
        appUpdateRepository?.dismissPromptForVersion(versionName)
    }

    fun onInstallPermissionGranted() {
        appUpdateRepository?.markPermissionGrantedAndReady()
    }

    fun installReadyUpdate(apkInstaller: ApkPackageInstaller) {
        appUpdateRepository?.startInstall(
            scope = viewModelScope,
            apkInstaller = apkInstaller,
        )
    }

    fun cancelInstallingUpdate(apkInstaller: ApkPackageInstaller? = null) {
        appUpdateRepository?.cancelInstalling(apkInstaller)
    }

    fun consumePendingInstallConfirmIntent() {
        appUpdateRepository?.consumePendingConfirmIntent()
    }

    fun reportInstallLaunchFailure(error: Throwable) {
        appUpdateRepository?.reportInstallLaunchFailure(error)
    }

    fun dismissUpdateError() {
        appUpdateRepository?.clearTransientError()
    }

    fun postMessage(message: String) {
        viewModelScope.launch {
            feedbackBus.emit(message)
        }
    }

    companion object {
        const val AUTO_LOCK_SUPPRESSION_WINDOW_MS = 60_000L
    }
}
