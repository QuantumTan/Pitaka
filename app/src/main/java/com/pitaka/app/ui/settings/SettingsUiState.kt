package com.pitaka.app.ui.settings

import com.pitaka.app.domain.model.ThemeMode

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLockEnabled: Boolean = false,
    val hideInRecents: Boolean = false,
    val lastBackupMillis: Long? = null,
)
