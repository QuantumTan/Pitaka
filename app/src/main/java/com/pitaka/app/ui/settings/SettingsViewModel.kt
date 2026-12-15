package com.pitaka.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.BackupRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val backupRepository: BackupRepository,
    private val feedbackBus: UiFeedbackBus,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.themeMode,
        settingsRepository.appLockEnabled,
        settingsRepository.hideInRecents,
        settingsRepository.lastBackupMillis,
    ) { themeMode, appLockEnabled, hideInRecents, lastBackupMillis ->
        SettingsUiState(
            themeMode = themeMode,
            appLockEnabled = appLockEnabled,
            hideInRecents = hideInRecents,
            lastBackupMillis = lastBackupMillis,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(
            themeMode = settingsRepository.themeMode.value,
            appLockEnabled = settingsRepository.appLockEnabled.value,
            hideInRecents = settingsRepository.hideInRecents.value,
            lastBackupMillis = settingsRepository.lastBackupMillis.value,
        ),
    )

    fun setThemeMode(mode: ThemeMode) {
        settingsRepository.setThemeMode(mode)
    }

    fun setAppLockEnabled(enabled: Boolean) {
        settingsRepository.setAppLockEnabled(enabled)
    }

    fun setHideInRecents(enabled: Boolean) {
        settingsRepository.setHideInRecents(enabled)
    }

    fun postMessage(message: String) {
        viewModelScope.launch {
            feedbackBus.emit(message)
        }
    }

    suspend fun buildBackupJson(): Result<String> = runCatching {
        backupRepository.exportBackupJson()
    }

    suspend fun restoreBackupJson(rawJson: String): Result<Unit> = runCatching {
        backupRepository.restoreBackupJson(rawJson)
    }

    suspend fun buildCsvExport(): Result<String> = runCatching {
        backupRepository.exportTransactionsCsv(zoneId)
    }
}
