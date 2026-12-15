package com.pitaka.app.data.preferences

import android.content.Context
import com.pitaka.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.TimeUnit

class PitakaPreferences(
    context: Context,
    nowProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val firstLaunchMillis: Long = run {
        val existing = prefs.getLong(KEY_FIRST_LAUNCH_MILLIS, -1L)
        if (existing > 0L) {
            existing
        } else {
            val now = nowProvider()
            prefs.edit().putLong(KEY_FIRST_LAUNCH_MILLIS, now).apply()
            now
        }
    }

    private val _themeMode = MutableStateFlow(readThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _lastUsedWalletId = MutableStateFlow(prefs.getString(KEY_LAST_WALLET_ID, null))
    val lastUsedWalletId: StateFlow<String?> = _lastUsedWalletId.asStateFlow()

    private val _appLockEnabled = MutableStateFlow(prefs.getBoolean(KEY_APP_LOCK_ENABLED, false))
    val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()

    private val _hideInRecents = MutableStateFlow(prefs.getBoolean(KEY_HIDE_IN_RECENTS, false))
    val hideInRecents: StateFlow<Boolean> = _hideInRecents.asStateFlow()

    private val _lastBackupMillis = MutableStateFlow(readOptionalLong(KEY_LAST_BACKUP_MILLIS))
    val lastBackupMillis: StateFlow<Long?> = _lastBackupMillis.asStateFlow()

    private val _backupReminderDismissedAtMillis =
        MutableStateFlow(readOptionalLong(KEY_BACKUP_REMINDER_DISMISSED_MILLIS))
    val backupReminderDismissedAtMillis: StateFlow<Long?> =
        _backupReminderDismissedAtMillis.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun setLastUsedWalletId(walletId: String) {
        prefs.edit().putString(KEY_LAST_WALLET_ID, walletId).apply()
        _lastUsedWalletId.value = walletId
    }

    fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APP_LOCK_ENABLED, enabled).apply()
        _appLockEnabled.value = enabled
    }

    fun setHideInRecents(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_IN_RECENTS, enabled).apply()
        _hideInRecents.value = enabled
    }

    fun recordBackupCompleted(timestampMillis: Long = System.currentTimeMillis()) {
        prefs.edit()
            .putLong(KEY_LAST_BACKUP_MILLIS, timestampMillis)
            .remove(KEY_BACKUP_REMINDER_DISMISSED_MILLIS)
            .apply()
        _lastBackupMillis.value = timestampMillis
        _backupReminderDismissedAtMillis.value = null
    }

    fun dismissBackupReminder(nowMillis: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_BACKUP_REMINDER_DISMISSED_MILLIS, nowMillis).apply()
        _backupReminderDismissedAtMillis.value = nowMillis
    }

    fun isBackupReminderDue(
        nowMillis: Long = System.currentTimeMillis(),
        hasUserData: Boolean,
    ): Boolean {
        if (!hasUserData) return false
        val anchor = _lastBackupMillis.value ?: firstLaunchMillis
        val elapsed = nowMillis - anchor
        if (elapsed < BACKUP_REMINDER_INTERVAL_MILLIS) return false
        val dismissedAt = _backupReminderDismissedAtMillis.value
        if (dismissedAt != null && (nowMillis - dismissedAt) < BACKUP_REMINDER_SNOOZE_MILLIS) {
            return false
        }
        return true
    }

    private fun readOptionalLong(key: String): Long? {
        val raw = prefs.getLong(key, -1L)
        return if (raw > 0L) raw else null
    }

    private fun readThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return runCatching { ThemeMode.valueOf(raw ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    companion object {
        private const val PREFS_NAME = "pitaka_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LAST_WALLET_ID = "last_used_wallet_id"
        private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
        private const val KEY_HIDE_IN_RECENTS = "hide_in_recents"
        private const val KEY_LAST_BACKUP_MILLIS = "last_backup_millis"
        private const val KEY_BACKUP_REMINDER_DISMISSED_MILLIS = "backup_reminder_dismissed_millis"
        private const val KEY_FIRST_LAUNCH_MILLIS = "first_launch_millis"

        val BACKUP_REMINDER_INTERVAL_MILLIS: Long = TimeUnit.DAYS.toMillis(14)
        val BACKUP_REMINDER_SNOOZE_MILLIS: Long = TimeUnit.DAYS.toMillis(3)
    }
}
