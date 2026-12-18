package com.pitaka.app.data.preferences

import android.content.Context
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.ThemePalette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import java.util.concurrent.TimeUnit

class PitakaPreferences(
    context: Context,
    nowProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Capture whether this install already existed BEFORE firstLaunchMillis writes its key.
    private val hadExistingInstallBeforeInit: Boolean =
        prefs.contains(KEY_FIRST_LAUNCH_MILLIS) || prefs.contains(KEY_STARTER_DATA_SEEDED)

    private val _onboardingCompleted = MutableStateFlow(readInitialOnboardingCompleted())
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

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

    private val _themePalette = MutableStateFlow(readThemePalette())
    val themePalette: StateFlow<ThemePalette> = _themePalette.asStateFlow()

    private val _lastUsedWalletId = MutableStateFlow(prefs.getString(KEY_LAST_WALLET_ID, null))
    val lastUsedWalletId: StateFlow<String?> = _lastUsedWalletId.asStateFlow()

    private val _appLockEnabled = MutableStateFlow(prefs.getBoolean(KEY_APP_LOCK_ENABLED, false))
    val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()

    private val _hideInRecents = MutableStateFlow(prefs.getBoolean(KEY_HIDE_IN_RECENTS, false))
    val hideInRecents: StateFlow<Boolean> = _hideInRecents.asStateFlow()

    private val _billRemindersEnabled = MutableStateFlow(prefs.getBoolean(KEY_BILL_REMINDERS_ENABLED, true))
    val billRemindersEnabled: StateFlow<Boolean> = _billRemindersEnabled.asStateFlow()

    private val _billReminderHour = MutableStateFlow(prefs.getInt(KEY_BILL_REMINDER_HOUR, DEFAULT_BILL_REMINDER_HOUR).coerceIn(0, 23))
    val billReminderHour: StateFlow<Int> = _billReminderHour.asStateFlow()

    private val _utangRemindersEnabled = MutableStateFlow(prefs.getBoolean(KEY_UTANG_REMINDERS_ENABLED, true))
    val utangRemindersEnabled: StateFlow<Boolean> = _utangRemindersEnabled.asStateFlow()

    private val _utangReminderHour = MutableStateFlow(prefs.getInt(KEY_UTANG_REMINDER_HOUR, DEFAULT_UTANG_REMINDER_HOUR).coerceIn(0, 23))
    val utangReminderHour: StateFlow<Int> = _utangReminderHour.asStateFlow()

    private val _dailyNudgeEnabled = MutableStateFlow(prefs.getBoolean(KEY_DAILY_NUDGE_ENABLED, false))
    val dailyNudgeEnabled: StateFlow<Boolean> = _dailyNudgeEnabled.asStateFlow()

    private val _dailyNudgeHour = MutableStateFlow(prefs.getInt(KEY_DAILY_NUDGE_HOUR, DEFAULT_DAILY_NUDGE_HOUR).coerceIn(0, 23))
    val dailyNudgeHour: StateFlow<Int> = _dailyNudgeHour.asStateFlow()

    private val _weeklyRecapEnabled = MutableStateFlow(prefs.getBoolean(KEY_WEEKLY_RECAP_ENABLED, true))
    val weeklyRecapEnabled: StateFlow<Boolean> = _weeklyRecapEnabled.asStateFlow()

    private val _weeklyRecapHour = MutableStateFlow(prefs.getInt(KEY_WEEKLY_RECAP_HOUR, DEFAULT_WEEKLY_RECAP_HOUR).coerceIn(0, 23))
    val weeklyRecapHour: StateFlow<Int> = _weeklyRecapHour.asStateFlow()

    private val _savingsRemindersEnabled = MutableStateFlow(prefs.getBoolean(KEY_SAVINGS_REMINDERS_ENABLED, true))
    val savingsRemindersEnabled: StateFlow<Boolean> = _savingsRemindersEnabled.asStateFlow()

    private val _savingsReminderHour = MutableStateFlow(prefs.getInt(KEY_SAVINGS_REMINDER_HOUR, DEFAULT_SAVINGS_REMINDER_HOUR).coerceIn(0, 23))
    val savingsReminderHour: StateFlow<Int> = _savingsReminderHour.asStateFlow()

    private val _lastBackupMillis = MutableStateFlow(readOptionalLong(KEY_LAST_BACKUP_MILLIS))
    val lastBackupMillis: StateFlow<Long?> = _lastBackupMillis.asStateFlow()

    private val _backupReminderDismissedAtMillis =
        MutableStateFlow(readOptionalLong(KEY_BACKUP_REMINDER_DISMISSED_MILLIS))
    val backupReminderDismissedAtMillis: StateFlow<Long?> =
        _backupReminderDismissedAtMillis.asStateFlow()

    private val _showLoggingStreak =
        MutableStateFlow(prefs.getBoolean(KEY_SHOW_LOGGING_STREAK, true))
    val showLoggingStreak: StateFlow<Boolean> = _showLoggingStreak.asStateFlow()

    private val _noSpendEpochDays =
        MutableStateFlow(readEpochDaySet(KEY_NO_SPEND_EPOCH_DAYS))
    val noSpendEpochDays: StateFlow<Set<Long>> = _noSpendEpochDays.asStateFlow()

    private val _profileDisplayName =
        MutableStateFlow(prefs.getString(KEY_PROFILE_DISPLAY_NAME, "").orEmpty())
    val profileDisplayName: StateFlow<String> = _profileDisplayName.asStateFlow()

    private val _profileTagline =
        MutableStateFlow(prefs.getString(KEY_PROFILE_TAGLINE, "").orEmpty())
    val profileTagline: StateFlow<String> = _profileTagline.asStateFlow()

    private val _profileAvatarToneIndex =
        MutableStateFlow(prefs.getInt(KEY_PROFILE_AVATAR_TONE_INDEX, 0).coerceIn(0, 7))
    val profileAvatarToneIndex: StateFlow<Int> = _profileAvatarToneIndex.asStateFlow()

    private val _dismissedRoutineSuggestions =
        MutableStateFlow(readStringSet(KEY_DISMISSED_ROUTINE_SUGGESTIONS))
    val dismissedRoutineSuggestions: StateFlow<Set<String>> = _dismissedRoutineSuggestions.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun setThemePalette(palette: ThemePalette) {
        prefs.edit().putString(KEY_THEME_PALETTE, palette.name).apply()
        _themePalette.value = palette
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

    fun setBillRemindersEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BILL_REMINDERS_ENABLED, enabled).apply()
        _billRemindersEnabled.value = enabled
    }

    fun setBillReminderHour(hour: Int) {
        val clamped = hour.coerceIn(0, 23)
        prefs.edit().putInt(KEY_BILL_REMINDER_HOUR, clamped).apply()
        _billReminderHour.value = clamped
    }

    fun setUtangRemindersEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_UTANG_REMINDERS_ENABLED, enabled).apply()
        _utangRemindersEnabled.value = enabled
    }

    fun setUtangReminderHour(hour: Int) {
        val clamped = hour.coerceIn(0, 23)
        prefs.edit().putInt(KEY_UTANG_REMINDER_HOUR, clamped).apply()
        _utangReminderHour.value = clamped
    }

    fun setDailyNudgeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DAILY_NUDGE_ENABLED, enabled).apply()
        _dailyNudgeEnabled.value = enabled
    }

    fun setDailyNudgeHour(hour: Int) {
        val clamped = hour.coerceIn(0, 23)
        prefs.edit().putInt(KEY_DAILY_NUDGE_HOUR, clamped).apply()
        _dailyNudgeHour.value = clamped
    }

    fun setWeeklyRecapEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WEEKLY_RECAP_ENABLED, enabled).apply()
        _weeklyRecapEnabled.value = enabled
    }

    fun setWeeklyRecapHour(hour: Int) {
        val clamped = hour.coerceIn(0, 23)
        prefs.edit().putInt(KEY_WEEKLY_RECAP_HOUR, clamped).apply()
        _weeklyRecapHour.value = clamped
    }

    fun setSavingsRemindersEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SAVINGS_REMINDERS_ENABLED, enabled).apply()
        _savingsRemindersEnabled.value = enabled
    }

    fun setSavingsReminderHour(hour: Int) {
        val clamped = hour.coerceIn(0, 23)
        prefs.edit().putInt(KEY_SAVINGS_REMINDER_HOUR, clamped).apply()
        _savingsReminderHour.value = clamped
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

    fun setShowLoggingStreak(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_LOGGING_STREAK, enabled).apply()
        _showLoggingStreak.value = enabled
    }

    fun toggleNoSpendDay(epochDay: Long) {
        val updated = _noSpendEpochDays.value.toMutableSet()
        if (!updated.add(epochDay)) {
            updated.remove(epochDay)
        }
        // Keep only recent 90 days so SharedPreferences stays tiny
        val pruned = updated.filter { it >= epochDay - 90L }.toSet()
        prefs.edit().putStringSet(KEY_NO_SPEND_EPOCH_DAYS, pruned.map(Long::toString).toSet()).apply()
        _noSpendEpochDays.value = pruned
    }

    fun setProfile(displayName: String, tagline: String, avatarToneIndex: Int) {
        val cleanName = displayName.trim().take(32)
        val cleanTagline = tagline.trim().take(48)
        val cleanTone = avatarToneIndex.coerceIn(0, 7)
        prefs.edit()
            .putString(KEY_PROFILE_DISPLAY_NAME, cleanName)
            .putString(KEY_PROFILE_TAGLINE, cleanTagline)
            .putInt(KEY_PROFILE_AVATAR_TONE_INDEX, cleanTone)
            .apply()
        _profileDisplayName.value = cleanName
        _profileTagline.value = cleanTagline
        _profileAvatarToneIndex.value = cleanTone
    }

    fun dismissRoutineSuggestion(signature: String) {
        val clean = signature.trim()
        if (clean.isEmpty()) return
        val updated = (_dismissedRoutineSuggestions.value + clean).toList().takeLast(120).toSet()
        prefs.edit().putStringSet(KEY_DISMISSED_ROUTINE_SUGGESTIONS, updated).apply()
        _dismissedRoutineSuggestions.value = updated
    }

    fun clearDismissedRoutineSuggestions() {
        prefs.edit().remove(KEY_DISMISSED_ROUTINE_SUGGESTIONS).apply()
        _dismissedRoutineSuggestions.value = emptySet()
    }

    fun getLastUpdateCheckMillis(): Long? = readOptionalLong(KEY_LAST_UPDATE_CHECK_MILLIS)

    fun setLastUpdateCheckMillis(timestampMillis: Long?) {
        prefs.edit().apply {
            if (timestampMillis == null) remove(KEY_LAST_UPDATE_CHECK_MILLIS)
            else putLong(KEY_LAST_UPDATE_CHECK_MILLIS, timestampMillis)
        }.apply()
    }

    fun getDismissedUpdateVersion(): String? =
        prefs.getString(KEY_DISMISSED_UPDATE_VERSION, null)?.takeIf { it.isNotBlank() }

    fun setDismissedUpdateVersion(versionName: String?) {
        prefs.edit().apply {
            if (versionName.isNullOrBlank()) remove(KEY_DISMISSED_UPDATE_VERSION)
            else putString(KEY_DISMISSED_UPDATE_VERSION, versionName.trim())
        }.apply()
    }

    fun getPendingUpdateInstallJson(): String? =
        prefs.getString(KEY_PENDING_UPDATE_INSTALL_JSON, null)?.takeIf { it.isNotBlank() }

    fun setPendingUpdateInstallJson(rawJson: String?) {
        prefs.edit().apply {
            if (rawJson.isNullOrBlank()) remove(KEY_PENDING_UPDATE_INSTALL_JSON)
            else putString(KEY_PENDING_UPDATE_INSTALL_JSON, rawJson)
        }.apply()
    }

    fun isStarterDataSeeded(): Boolean = prefs.getBoolean(KEY_STARTER_DATA_SEEDED, false)

    fun markStarterDataSeeded() {
        prefs.edit().putBoolean(KEY_STARTER_DATA_SEEDED, true).apply()
    }

    fun markOnboardingCompleted() {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, true).apply()
        _onboardingCompleted.value = true
    }

    private fun readInitialOnboardingCompleted(): Boolean {
        if (prefs.contains(KEY_ONBOARDING_COMPLETED)) {
            return prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
        }
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, hadExistingInstallBeforeInit).apply()
        return hadExistingInstallBeforeInit
    }

    private fun readStringSet(key: String): Set<String> =
        prefs.getStringSet(key, emptySet())
            ?.toSet()
            .orEmpty()

    private fun readEpochDaySet(key: String): Set<Long> =
        prefs.getStringSet(key, emptySet())
            ?.mapNotNull { it.toLongOrNull() }
            ?.toSet()
            .orEmpty()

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

    private fun readThemePalette(): ThemePalette {
        val raw = prefs.getString(KEY_THEME_PALETTE, ThemePalette.COBALT.name)
        return runCatching { ThemePalette.valueOf(raw ?: ThemePalette.COBALT.name) }
            .getOrDefault(ThemePalette.COBALT)
    }

    companion object {
        private const val PREFS_NAME = "pitaka_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_THEME_PALETTE = "theme_palette"
        private const val KEY_LAST_WALLET_ID = "last_used_wallet_id"
        private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
        private const val KEY_HIDE_IN_RECENTS = "hide_in_recents"
        private const val KEY_BILL_REMINDERS_ENABLED = "bill_reminders_enabled"
        private const val KEY_BILL_REMINDER_HOUR = "bill_reminder_hour"
        private const val DEFAULT_BILL_REMINDER_HOUR = 8
        private const val KEY_UTANG_REMINDERS_ENABLED = "utang_reminders_enabled"
        private const val KEY_UTANG_REMINDER_HOUR = "utang_reminder_hour"
        private const val DEFAULT_UTANG_REMINDER_HOUR = 9
        private const val KEY_DAILY_NUDGE_ENABLED = "daily_nudge_enabled"
        private const val KEY_DAILY_NUDGE_HOUR = "daily_nudge_hour"
        private const val DEFAULT_DAILY_NUDGE_HOUR = 20
        private const val KEY_WEEKLY_RECAP_ENABLED = "weekly_recap_enabled"
        private const val KEY_WEEKLY_RECAP_HOUR = "weekly_recap_hour"
        private const val DEFAULT_WEEKLY_RECAP_HOUR = 18
        private const val KEY_SAVINGS_REMINDERS_ENABLED = "savings_reminders_enabled"
        private const val KEY_SAVINGS_REMINDER_HOUR = "savings_reminder_hour"
        private const val DEFAULT_SAVINGS_REMINDER_HOUR = 9
        private const val KEY_LAST_BACKUP_MILLIS = "last_backup_millis"
        private const val KEY_BACKUP_REMINDER_DISMISSED_MILLIS = "backup_reminder_dismissed_millis"
        private const val KEY_FIRST_LAUNCH_MILLIS = "first_launch_millis"
        private const val KEY_SHOW_LOGGING_STREAK = "show_logging_streak"
        private const val KEY_NO_SPEND_EPOCH_DAYS = "no_spend_epoch_days"
        private const val KEY_PROFILE_DISPLAY_NAME = "profile_display_name"
        private const val KEY_PROFILE_TAGLINE = "profile_tagline"
        private const val KEY_PROFILE_AVATAR_TONE_INDEX = "profile_avatar_tone_index"
        private const val KEY_DISMISSED_ROUTINE_SUGGESTIONS = "dismissed_routine_suggestions"
        private const val KEY_LAST_UPDATE_CHECK_MILLIS = "last_update_check_millis"
        private const val KEY_DISMISSED_UPDATE_VERSION = "dismissed_update_version"
        private const val KEY_PENDING_UPDATE_INSTALL_JSON = "pending_update_install_json"
        private const val KEY_STARTER_DATA_SEEDED = "starter_data_seeded"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"

        val BACKUP_REMINDER_INTERVAL_MILLIS: Long = TimeUnit.DAYS.toMillis(14)
        val BACKUP_REMINDER_SNOOZE_MILLIS: Long = TimeUnit.DAYS.toMillis(3)
    }
}
