package com.pitaka.app.data.repository

import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.sync.SyncedPreferencesDto
import com.pitaka.app.domain.model.HomeLayoutPreferences
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.ThemePalette
import kotlinx.coroutines.flow.StateFlow

class SettingsRepository(
    private val preferences: PitakaPreferences,
) {
    val themeMode: StateFlow<ThemeMode> get() = preferences.themeMode
    val themePalette: StateFlow<ThemePalette> get() = preferences.themePalette
    val lastUsedWalletId: StateFlow<String?> get() = preferences.lastUsedWalletId
    val appLockEnabled: StateFlow<Boolean> get() = preferences.appLockEnabled
    val hideInRecents: StateFlow<Boolean> get() = preferences.hideInRecents
    val billRemindersEnabled: StateFlow<Boolean> get() = preferences.billRemindersEnabled
    val billReminderHour: StateFlow<Int> get() = preferences.billReminderHour
    val utangRemindersEnabled: StateFlow<Boolean> get() = preferences.utangRemindersEnabled
    val utangReminderHour: StateFlow<Int> get() = preferences.utangReminderHour
    val dailyNudgeEnabled: StateFlow<Boolean> get() = preferences.dailyNudgeEnabled
    val dailyNudgeHour: StateFlow<Int> get() = preferences.dailyNudgeHour
    val weeklyRecapEnabled: StateFlow<Boolean> get() = preferences.weeklyRecapEnabled
    val weeklyRecapHour: StateFlow<Int> get() = preferences.weeklyRecapHour
    val savingsRemindersEnabled: StateFlow<Boolean> get() = preferences.savingsRemindersEnabled
    val savingsReminderHour: StateFlow<Int> get() = preferences.savingsReminderHour
    val challengeRemindersEnabled: StateFlow<Boolean> get() = preferences.challengeRemindersEnabled
    val challengeReminderHour: StateFlow<Int> get() = preferences.challengeReminderHour
    val lastBackupMillis: StateFlow<Long?> get() = preferences.lastBackupMillis
    val backupReminderDismissedAtMillis: StateFlow<Long?> get() = preferences.backupReminderDismissedAtMillis
    val showLoggingStreak: StateFlow<Boolean> get() = preferences.showLoggingStreak
    val noSpendEpochDays: StateFlow<Set<Long>> get() = preferences.noSpendEpochDays
    val profileDisplayName: StateFlow<String> get() = preferences.profileDisplayName
    val profileTagline: StateFlow<String> get() = preferences.profileTagline
    val profileAvatarToneIndex: StateFlow<Int> get() = preferences.profileAvatarToneIndex
    val dismissedRoutineSuggestions: StateFlow<Set<String>> get() = preferences.dismissedRoutineSuggestions
    val homeLayoutPreferences: StateFlow<HomeLayoutPreferences> get() = preferences.homeLayoutPreferences
    val overallMonthlyBudgetCapCentavos: StateFlow<Long?> get() = preferences.overallMonthlyBudgetCapCentavos
    val onboardingCompleted: StateFlow<Boolean> get() = preferences.onboardingCompleted
    val lastSyncedAtMillis: StateFlow<Long?> get() = preferences.lastSyncedAtMillis
    val firstLaunchMillis: Long get() = preferences.firstLaunchMillis

    fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)

    fun setThemePalette(palette: ThemePalette) = preferences.setThemePalette(palette)

    fun setLastUsedWalletId(walletId: String) = preferences.setLastUsedWalletId(walletId)

    fun setAppLockEnabled(enabled: Boolean) = preferences.setAppLockEnabled(enabled)

    fun setHideInRecents(enabled: Boolean) = preferences.setHideInRecents(enabled)

    fun setBillRemindersEnabled(enabled: Boolean) = preferences.setBillRemindersEnabled(enabled)

    fun setBillReminderHour(hour: Int) = preferences.setBillReminderHour(hour)

    fun setUtangRemindersEnabled(enabled: Boolean) = preferences.setUtangRemindersEnabled(enabled)

    fun setUtangReminderHour(hour: Int) = preferences.setUtangReminderHour(hour)

    fun setDailyNudgeEnabled(enabled: Boolean) = preferences.setDailyNudgeEnabled(enabled)

    fun setDailyNudgeHour(hour: Int) = preferences.setDailyNudgeHour(hour)

    fun setWeeklyRecapEnabled(enabled: Boolean) = preferences.setWeeklyRecapEnabled(enabled)

    fun setWeeklyRecapHour(hour: Int) = preferences.setWeeklyRecapHour(hour)

    fun setSavingsRemindersEnabled(enabled: Boolean) = preferences.setSavingsRemindersEnabled(enabled)

    fun setSavingsReminderHour(hour: Int) = preferences.setSavingsReminderHour(hour)

    fun setChallengeRemindersEnabled(enabled: Boolean) = preferences.setChallengeRemindersEnabled(enabled)

    fun setChallengeReminderHour(hour: Int) = preferences.setChallengeReminderHour(hour)

    fun recordBackupCompleted(timestampMillis: Long = System.currentTimeMillis()) =
        preferences.recordBackupCompleted(timestampMillis)

    fun dismissBackupReminder(nowMillis: Long = System.currentTimeMillis()) =
        preferences.dismissBackupReminder(nowMillis)

    fun setShowLoggingStreak(enabled: Boolean) = preferences.setShowLoggingStreak(enabled)

    fun setHomeLayoutPreferences(layout: HomeLayoutPreferences) = preferences.setHomeLayoutPreferences(layout)

    fun setOverallMonthlyBudgetCapCentavos(limitCentavos: Long?) =
        preferences.setOverallMonthlyBudgetCapCentavos(limitCentavos)

    fun toggleNoSpendDay(epochDay: Long) = preferences.toggleNoSpendDay(epochDay)

    fun setProfile(displayName: String, tagline: String, avatarToneIndex: Int) =
        preferences.setProfile(displayName, tagline, avatarToneIndex)

    fun dismissRoutineSuggestion(signature: String) = preferences.dismissRoutineSuggestion(signature)

    fun clearDismissedRoutineSuggestions() = preferences.clearDismissedRoutineSuggestions()

    fun isBackupReminderDue(
        hasUserData: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean = preferences.isBackupReminderDue(nowMillis = nowMillis, hasUserData = hasUserData)

    fun markStarterDataSeeded() = preferences.markStarterDataSeeded()

    fun markOnboardingCompleted() = preferences.markOnboardingCompleted()

    fun exportSyncedPreferences(): SyncedPreferencesDto = preferences.exportSyncedPreferences()

    fun applySyncedPreferences(dto: SyncedPreferencesDto) = preferences.applySyncedPreferences(dto)
}
