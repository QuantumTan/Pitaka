package com.pitaka.app.ui.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.usecase.PerformUndoUseCase
import com.pitaka.app.domain.usecase.UndoAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class AppUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLockEnabled: Boolean = false,
    val hideInRecents: Boolean = false,
)

class AppViewModel(
    private val settingsRepository: SettingsRepository,
    private val performUndoUseCase: PerformUndoUseCase,
    private val feedbackBus: UiFeedbackBus,
) : ViewModel() {

    val uiState: StateFlow<AppUiState> = combine(
        settingsRepository.themeMode,
        settingsRepository.appLockEnabled,
        settingsRepository.hideInRecents,
    ) { themeMode, appLockEnabled, hideInRecents ->
        AppUiState(
            themeMode = themeMode,
            appLockEnabled = appLockEnabled,
            hideInRecents = hideInRecents,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppUiState(
            themeMode = settingsRepository.themeMode.value,
            appLockEnabled = settingsRepository.appLockEnabled.value,
            hideInRecents = settingsRepository.hideInRecents.value,
        ),
    )

    val feedbackEvents: Flow<FeedbackEvent> = feedbackBus.events

    val isAppLockEnabledNow: Boolean
        get() = settingsRepository.appLockEnabled.value

    fun setThemeMode(mode: ThemeMode) {
        settingsRepository.setThemeMode(mode)
    }

    fun setAppLockEnabled(enabled: Boolean) {
        settingsRepository.setAppLockEnabled(enabled)
    }

    suspend fun performUndo(action: UndoAction): Result<Unit> = runCatching {
        performUndoUseCase(action)
        feedbackBus.emit("Undone")
    }
}
