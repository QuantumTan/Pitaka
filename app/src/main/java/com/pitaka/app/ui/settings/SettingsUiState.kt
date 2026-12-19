package com.pitaka.app.ui.settings

import com.pitaka.app.BuildConfig
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.ReminderPreferences
import com.pitaka.app.domain.model.SyncStatus
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.ThemePalette

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePalette: ThemePalette = ThemePalette.COBALT,
    val appLockEnabled: Boolean = false,
    val hideInRecents: Boolean = false,
    val reminders: ReminderPreferences = ReminderPreferences(),
    val lastBackupMillis: Long? = null,
    val showLoggingStreak: Boolean = true,
    val profileDisplayName: String = "",
    val profileTagline: String = "",
    val profileAvatarToneIndex: Int = 0,
    val memberSinceMillis: Long = 0L,
    val walletCount: Int = 0,
    val goalsCount: Int = 0,
    val loggingStreakDays: Int = 0,
    val expenseCategories: List<Category> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val appVersionName: String = BuildConfig.VERSION_NAME,
    val updateState: AppUpdateState = AppUpdateState.Idle,
    val authSessionState: AuthSessionState = AuthSessionState.SignedOut,
    val isAuthAvailable: Boolean = true,
    val syncStatus: SyncStatus = SyncStatus.SignedOut,
    val isBackupBusy: Boolean = false,
    val backupStatusError: String? = null,
    val pendingRestoreJson: String? = null,
) {
    val billRemindersEnabled: Boolean get() = reminders.billRemindersEnabled
    val billReminderHour: Int get() = reminders.billReminderHour
}
