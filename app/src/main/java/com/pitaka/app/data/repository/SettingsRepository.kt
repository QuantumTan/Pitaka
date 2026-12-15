package com.pitaka.app.data.repository

import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.StateFlow

class SettingsRepository(
    private val preferences: PitakaPreferences,
) {
    val themeMode: StateFlow<ThemeMode> get() = preferences.themeMode
    val lastUsedWalletId: StateFlow<String?> get() = preferences.lastUsedWalletId
    val appLockEnabled: StateFlow<Boolean> get() = preferences.appLockEnabled
    val hideInRecents: StateFlow<Boolean> get() = preferences.hideInRecents
    val lastBackupMillis: StateFlow<Long?> get() = preferences.lastBackupMillis
    val backupReminderDismissedAtMillis: StateFlow<Long?> get() = preferences.backupReminderDismissedAtMillis

    fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)

    fun setLastUsedWalletId(walletId: String) = preferences.setLastUsedWalletId(walletId)

    fun setAppLockEnabled(enabled: Boolean) = preferences.setAppLockEnabled(enabled)

    fun setHideInRecents(enabled: Boolean) = preferences.setHideInRecents(enabled)

    fun recordBackupCompleted(timestampMillis: Long = System.currentTimeMillis()) =
        preferences.recordBackupCompleted(timestampMillis)

    fun dismissBackupReminder(nowMillis: Long = System.currentTimeMillis()) =
        preferences.dismissBackupReminder(nowMillis)

    fun isBackupReminderDue(
        hasUserData: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean = preferences.isBackupReminderDue(nowMillis = nowMillis, hasUserData = hasUserData)
}
