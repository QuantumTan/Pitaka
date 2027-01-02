package com.pitaka.app.data.preferences

import android.content.Context
import com.pitaka.app.data.sync.SyncedHomeLayoutDto
import com.pitaka.app.data.sync.SyncedPreferencesDto
import com.pitaka.app.domain.model.HomeLayoutPreferences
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

    private val _challengeRemindersEnabled = MutableStateFlow(prefs.getBoolean(KEY_CHALLENGE_REMINDERS_ENABLED, true))
    val challengeRemindersEnabled: StateFlow<Boolean> = _challengeRemindersEnabled.asStateFlow()

    private val _challengeReminderHour = MutableStateFlow(prefs.getInt(KEY_CHALLENGE_REMINDER_HOUR, DEFAULT_CHALLENGE_REMINDER_HOUR).coerceIn(0, 23))
    val challengeReminderHour: StateFlow<Int> = _challengeReminderHour.asStateFlow()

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

    private val _homeLayoutPreferences = MutableStateFlow(readHomeLayoutPreferences())
    val homeLayoutPreferences: StateFlow<HomeLayoutPreferences> = _homeLayoutPreferences.asStateFlow()

    private val _overallMonthlyBudgetCapCentavos =
        MutableStateFlow(readOptionalLong(KEY_OVERALL_MONTHLY_BUDGET_CAP))
    val overallMonthlyBudgetCapCentavos: StateFlow<Long?> = _overallMonthlyBudgetCapCentavos.asStateFlow()

    val syncDeviceId: String = run {
        val existing = prefs.getString(KEY_SYNC_DEVICE_ID, null)?.takeIf { it.isNotBlank() }
        if (existing != null) {
            existing
        } else {
            val generated = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_SYNC_DEVICE_ID, generated).apply()
            generated
        }
    }

    private val _lastSyncedAtMillis = MutableStateFlow(readOptionalLong(KEY_LAST_SYNCED_AT_MILLIS))
    val lastSyncedAtMillis: StateFlow<Long?> = _lastSyncedAtMillis.asStateFlow()

    private val _hasPendingLocalChanges =
        MutableStateFlow(prefs.getBoolean(KEY_SYNC_HAS_PENDING_CHANGES, false))
    val hasPendingLocalChanges: StateFlow<Boolean> = _hasPendingLocalChanges.asStateFlow()

    private val _syncedPreferencesVersion = MutableStateFlow(0L)
    val syncedPreferencesVersion: StateFlow<Long> = _syncedPreferencesVersion.asStateFlow()

    private fun bumpSyncedPreferencesVersion() {
        _syncedPreferencesVersion.value = _syncedPreferencesVersion.value + 1L
    }

    fun setThemeMode(mode: ThemeMode) {
        if (_themeMode.value == mode) return
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
        bumpSyncedPreferencesVersion()
    }

    fun setThemePalette(palette: ThemePalette) {
        if (_themePalette.value == palette) return
        prefs.edit().putString(KEY_THEME_PALETTE, palette.name).apply()
        _themePalette.value = palette
        bumpSyncedPreferencesVersion()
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
        if (_billRemindersEnabled.value == enabled) return
        prefs.edit().putBoolean(KEY_BILL_REMINDERS_ENABLED, enabled).apply()
        _billRemindersEnabled.value = enabled
        bumpSyncedPreferencesVersion()
    }

    fun setBillReminderHour(hour: Int) {
        val clamped = hour.coerceIn(0, 23)
        if (_billReminderHour.value == clamped) return
        prefs.edit().putInt(KEY_BILL_REMINDER_HOUR, clamped).apply()
        _billReminderHour.value = clamped
        bumpSyncedPreferencesVersion()
    }

    fun setUtangRemindersEnabled(enabled: Boolean) {
        if (_utangRemindersEnabled.value == enabled) return
        prefs.edit().putBoolean(KEY_UTANG_REMINDERS_ENABLED, enabled).apply()
        _utangRemindersEnabled.value = enabled
        bumpSyncedPreferencesVersion()
    }

    fun setUtangReminderHour(hour: Int) {
        val clamped = hour.coerceIn(0, 23)
        if (_utangReminderHour.value == clamped) return
        prefs.edit().putInt(KEY_UTANG_REMINDER_HOUR, clamped).apply()
        _utangReminderHour.value = clamped
        bumpSyncedPreferencesVersion()
    }

    fun setDailyNudgeEnabled(enabled: Boolean) {
        if (_dailyNudgeEnabled.value == enabled) return
        prefs.edit().putBoolean(KEY_DAILY_NUDGE_ENABLED, enabled).apply()
        _dailyNudgeEnabled.value = enabled
        bumpSyncedPreferencesVersion()
    }

    fun setDailyNudgeHour(hour: Int) {
        val clamped = hour.coerceIn(0, 23)
        if (_dailyNudgeHour.value == clamped) return
        prefs.edit().putInt(KEY_DAILY_NUDGE_HOUR, clamped).apply()
        _dailyNudgeHour.value = clamped
        bumpSyncedPreferencesVersion()
    }

    fun setWeeklyRecapEnabled(enabled: Boolean) {
        if (_weeklyRecapEnabled.value == enabled) return
        prefs.edit().putBoolean(KEY_WEEKLY_RECAP_ENABLED, enabled).apply()
        _weeklyRecapEnabled.value = enabled
        bumpSyncedPreferencesVersion()
    }

    fun setWeeklyRecapHour(hour: Int) {
        val clamped = hour.coerceIn(0, 23)
        if (_weeklyRecapHour.value == clamped) return
        prefs.edit().putInt(KEY_WEEKLY_RECAP_HOUR, clamped).apply()
        _weeklyRecapHour.value = clamped
        bumpSyncedPreferencesVersion()
    }

    fun setSavingsRemindersEnabled(enabled: Boolean) {
        if (_savingsRemindersEnabled.value == enabled) return
        prefs.edit().putBoolean(KEY_SAVINGS_REMINDERS_ENABLED, enabled).apply()
        _savingsRemindersEnabled.value = enabled
        bumpSyncedPreferencesVersion()
    }

    fun setSavingsReminderHour(hour: Int) {
        val clamped = hour.coerceIn(0, 23)
        if (_savingsReminderHour.value == clamped) return
        prefs.edit().putInt(KEY_SAVINGS_REMINDER_HOUR, clamped).apply()
        _savingsReminderHour.value = clamped
        bumpSyncedPreferencesVersion()
    }

    fun setChallengeRemindersEnabled(enabled: Boolean) {
        if (_challengeRemindersEnabled.value == enabled) return
        prefs.edit().putBoolean(KEY_CHALLENGE_REMINDERS_ENABLED, enabled).apply()
        _challengeRemindersEnabled.value = enabled
        bumpSyncedPreferencesVersion()
    }

    fun setChallengeReminderHour(hour: Int) {
        val clamped = hour.coerceIn(0, 23)
        if (_challengeReminderHour.value == clamped) return
        prefs.edit().putInt(KEY_CHALLENGE_REMINDER_HOUR, clamped).apply()
        _challengeReminderHour.value = clamped
        bumpSyncedPreferencesVersion()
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
        if (_showLoggingStreak.value == enabled) return
        prefs.edit().putBoolean(KEY_SHOW_LOGGING_STREAK, enabled).apply()
        _showLoggingStreak.value = enabled
        bumpSyncedPreferencesVersion()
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
        bumpSyncedPreferencesVersion()
    }

    fun setProfile(displayName: String, tagline: String, avatarToneIndex: Int) {
        val cleanName = displayName.trim().take(32)
        val cleanTagline = tagline.trim().take(48)
        val cleanTone = avatarToneIndex.coerceIn(0, 7)
        if (
            _profileDisplayName.value == cleanName &&
            _profileTagline.value == cleanTagline &&
            _profileAvatarToneIndex.value == cleanTone
        ) {
            return
        }
        prefs.edit()
            .putString(KEY_PROFILE_DISPLAY_NAME, cleanName)
            .putString(KEY_PROFILE_TAGLINE, cleanTagline)
            .putInt(KEY_PROFILE_AVATAR_TONE_INDEX, cleanTone)
            .apply()
        _profileDisplayName.value = cleanName
        _profileTagline.value = cleanTagline
        _profileAvatarToneIndex.value = cleanTone
        bumpSyncedPreferencesVersion()
    }

    fun dismissRoutineSuggestion(signature: String) {
        val clean = signature.trim()
        if (clean.isEmpty() || clean in _dismissedRoutineSuggestions.value) return
        val updated = (_dismissedRoutineSuggestions.value + clean).toList().takeLast(120).toSet()
        prefs.edit().putStringSet(KEY_DISMISSED_ROUTINE_SUGGESTIONS, updated).apply()
        _dismissedRoutineSuggestions.value = updated
        bumpSyncedPreferencesVersion()
    }

    fun clearDismissedRoutineSuggestions() {
        if (_dismissedRoutineSuggestions.value.isEmpty()) return
        prefs.edit().remove(KEY_DISMISSED_ROUTINE_SUGGESTIONS).apply()
        _dismissedRoutineSuggestions.value = emptySet()
        bumpSyncedPreferencesVersion()
    }

    fun exportSyncedPreferences(): SyncedPreferencesDto = SyncedPreferencesDto(
        themeMode = _themeMode.value.name,
        themePalette = _themePalette.value.name,
        showLoggingStreak = _showLoggingStreak.value,
        noSpendEpochDays = _noSpendEpochDays.value.sorted(),
        profileDisplayName = _profileDisplayName.value,
        profileTagline = _profileTagline.value,
        profileAvatarToneIndex = _profileAvatarToneIndex.value,
        billRemindersEnabled = _billRemindersEnabled.value,
        billReminderHour = _billReminderHour.value,
        utangRemindersEnabled = _utangRemindersEnabled.value,
        utangReminderHour = _utangReminderHour.value,
        dailyNudgeEnabled = _dailyNudgeEnabled.value,
        dailyNudgeHour = _dailyNudgeHour.value,
        weeklyRecapEnabled = _weeklyRecapEnabled.value,
        weeklyRecapHour = _weeklyRecapHour.value,
        savingsRemindersEnabled = _savingsRemindersEnabled.value,
        savingsReminderHour = _savingsReminderHour.value,
        challengeRemindersEnabled = _challengeRemindersEnabled.value,
        challengeReminderHour = _challengeReminderHour.value,
        dismissedRoutineSuggestions = _dismissedRoutineSuggestions.value.sorted(),
        overallMonthlyBudgetCapCentavos = _overallMonthlyBudgetCapCentavos.value,
        homeLayoutPreferences = _homeLayoutPreferences.value.let { layout ->
            SyncedHomeLayoutDto(
                showUpcomingCard = layout.showUpcomingCard,
                showBudgetsCard = layout.showBudgetsCard,
                showAlkansyaCard = layout.showAlkansyaCard,
                showRoutineSuggestions = layout.showRoutineSuggestions,
                showChallengeCard = layout.showChallengeCard,
            )
        },
    )

    /**
     * Applies remote synced preferences atomically without incrementing [syncedPreferencesVersion]
     * so applying a cloud pull does not trigger an echo upload.
     */
    fun applySyncedPreferences(dto: SyncedPreferencesDto) {
        val themeMode = runCatching { ThemeMode.valueOf(dto.themeMode) }.getOrDefault(ThemeMode.SYSTEM)
        val themePalette = runCatching { ThemePalette.valueOf(dto.themePalette) }.getOrDefault(ThemePalette.COBALT)
        val cleanName = dto.profileDisplayName.trim().take(32)
        val cleanTagline = dto.profileTagline.trim().take(48)
        val cleanTone = dto.profileAvatarToneIndex.coerceIn(0, 7)
        val billHour = dto.billReminderHour.coerceIn(0, 23)
        val utangHour = dto.utangReminderHour.coerceIn(0, 23)
        val dailyHour = dto.dailyNudgeHour.coerceIn(0, 23)
        val weeklyHour = dto.weeklyRecapHour.coerceIn(0, 23)
        val savingsHour = dto.savingsReminderHour.coerceIn(0, 23)
        val challengeHour = dto.challengeReminderHour.coerceIn(0, 23)
        val noSpend = dto.noSpendEpochDays.toSet()
        val dismissedSuggestions = dto.dismissedRoutineSuggestions
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .takeLast(120)
            .toSet()
        val budgetCap = dto.overallMonthlyBudgetCapCentavos?.takeIf { it > 0L }
        val homeLayout = dto.homeLayoutPreferences?.let {
            HomeLayoutPreferences(
                showUpcomingCard = it.showUpcomingCard,
                showBudgetsCard = it.showBudgetsCard,
                showAlkansyaCard = it.showAlkansyaCard,
                showRoutineSuggestions = it.showRoutineSuggestions,
                showChallengeCard = it.showChallengeCard,
            )
        }

        prefs.edit().apply {
            putString(KEY_THEME_MODE, themeMode.name)
            putString(KEY_THEME_PALETTE, themePalette.name)
            putBoolean(KEY_SHOW_LOGGING_STREAK, dto.showLoggingStreak)
            putStringSet(KEY_NO_SPEND_EPOCH_DAYS, noSpend.map(Long::toString).toSet())
            putString(KEY_PROFILE_DISPLAY_NAME, cleanName)
            putString(KEY_PROFILE_TAGLINE, cleanTagline)
            putInt(KEY_PROFILE_AVATAR_TONE_INDEX, cleanTone)
            putBoolean(KEY_BILL_REMINDERS_ENABLED, dto.billRemindersEnabled)
            putInt(KEY_BILL_REMINDER_HOUR, billHour)
            putBoolean(KEY_UTANG_REMINDERS_ENABLED, dto.utangRemindersEnabled)
            putInt(KEY_UTANG_REMINDER_HOUR, utangHour)
            putBoolean(KEY_DAILY_NUDGE_ENABLED, dto.dailyNudgeEnabled)
            putInt(KEY_DAILY_NUDGE_HOUR, dailyHour)
            putBoolean(KEY_WEEKLY_RECAP_ENABLED, dto.weeklyRecapEnabled)
            putInt(KEY_WEEKLY_RECAP_HOUR, weeklyHour)
            putBoolean(KEY_SAVINGS_REMINDERS_ENABLED, dto.savingsRemindersEnabled)
            putInt(KEY_SAVINGS_REMINDER_HOUR, savingsHour)
            putBoolean(KEY_CHALLENGE_REMINDERS_ENABLED, dto.challengeRemindersEnabled)
            putInt(KEY_CHALLENGE_REMINDER_HOUR, challengeHour)
            putStringSet(KEY_DISMISSED_ROUTINE_SUGGESTIONS, dismissedSuggestions)
            if (budgetCap == null) remove(KEY_OVERALL_MONTHLY_BUDGET_CAP)
            else putLong(KEY_OVERALL_MONTHLY_BUDGET_CAP, budgetCap)
            if (homeLayout != null) {
                putBoolean(KEY_HOME_SHOW_UPCOMING, homeLayout.showUpcomingCard)
                putBoolean(KEY_HOME_SHOW_BUDGETS, homeLayout.showBudgetsCard)
                putBoolean(KEY_HOME_SHOW_ALKANSYA, homeLayout.showAlkansyaCard)
                putBoolean(KEY_HOME_SHOW_ROUTINE_SUGGESTIONS, homeLayout.showRoutineSuggestions)
                putBoolean(KEY_HOME_SHOW_CHALLENGE, homeLayout.showChallengeCard)
            }
        }.apply()

        _themeMode.value = themeMode
        _themePalette.value = themePalette
        _showLoggingStreak.value = dto.showLoggingStreak
        _noSpendEpochDays.value = noSpend
        _profileDisplayName.value = cleanName
        _profileTagline.value = cleanTagline
        _profileAvatarToneIndex.value = cleanTone
        _billRemindersEnabled.value = dto.billRemindersEnabled
        _billReminderHour.value = billHour
        _utangRemindersEnabled.value = dto.utangRemindersEnabled
        _utangReminderHour.value = utangHour
        _dailyNudgeEnabled.value = dto.dailyNudgeEnabled
        _dailyNudgeHour.value = dailyHour
        _weeklyRecapEnabled.value = dto.weeklyRecapEnabled
        _weeklyRecapHour.value = weeklyHour
        _savingsRemindersEnabled.value = dto.savingsRemindersEnabled
        _savingsReminderHour.value = savingsHour
        _challengeRemindersEnabled.value = dto.challengeRemindersEnabled
        _challengeReminderHour.value = challengeHour
        _dismissedRoutineSuggestions.value = dismissedSuggestions
        _overallMonthlyBudgetCapCentavos.value = budgetCap
        if (homeLayout != null) {
            _homeLayoutPreferences.value = homeLayout
        }
    }

    fun getSyncAccountUid(): String? =
        prefs.getString(KEY_SYNC_ACCOUNT_UID, null)?.takeIf { it.isNotBlank() }

    fun getLastSyncedRevision(): Long =
        prefs.getLong(KEY_LAST_SYNCED_REVISION, 0L).coerceAtLeast(0L)

    fun getLastSyncedContentHash(): String? =
        prefs.getString(KEY_LAST_SYNCED_CONTENT_HASH, null)?.takeIf { it.isNotBlank() }

    fun setHasPendingLocalChanges(pending: Boolean) {
        if (_hasPendingLocalChanges.value == pending) return
        prefs.edit().putBoolean(KEY_SYNC_HAS_PENDING_CHANGES, pending).apply()
        _hasPendingLocalChanges.value = pending
    }

    fun recordSyncCompleted(
        accountUid: String,
        revision: Long,
        contentHash: String,
        syncedAtMillis: Long = System.currentTimeMillis(),
    ) {
        prefs.edit()
            .putString(KEY_SYNC_ACCOUNT_UID, accountUid)
            .putLong(KEY_LAST_SYNCED_REVISION, revision)
            .putString(KEY_LAST_SYNCED_CONTENT_HASH, contentHash)
            .putLong(KEY_LAST_SYNCED_AT_MILLIS, syncedAtMillis)
            .putBoolean(KEY_SYNC_HAS_PENDING_CHANGES, false)
            .apply()
        _lastSyncedAtMillis.value = syncedAtMillis
        _hasPendingLocalChanges.value = false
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

    fun getLastScheduledReminderZoneId(): String? =
        prefs.getString(KEY_LAST_SCHEDULED_REMINDER_ZONE_ID, null)?.takeIf { it.isNotBlank() }

    fun setLastScheduledReminderZoneId(zoneId: String) {
        prefs.edit().putString(KEY_LAST_SCHEDULED_REMINDER_ZONE_ID, zoneId).apply()
    }

    fun setHomeLayoutPreferences(layout: HomeLayoutPreferences) {
        if (_homeLayoutPreferences.value == layout) return
        prefs.edit()
            .putBoolean(KEY_HOME_SHOW_UPCOMING, layout.showUpcomingCard)
            .putBoolean(KEY_HOME_SHOW_BUDGETS, layout.showBudgetsCard)
            .putBoolean(KEY_HOME_SHOW_ALKANSYA, layout.showAlkansyaCard)
            .putBoolean(KEY_HOME_SHOW_ROUTINE_SUGGESTIONS, layout.showRoutineSuggestions)
            .putBoolean(KEY_HOME_SHOW_CHALLENGE, layout.showChallengeCard)
            .apply()
        _homeLayoutPreferences.value = layout
        bumpSyncedPreferencesVersion()
    }

    fun setOverallMonthlyBudgetCapCentavos(limitCentavos: Long?) {
        val clean = limitCentavos?.takeIf { it > 0L }
        if (_overallMonthlyBudgetCapCentavos.value == clean) return
        prefs.edit().apply {
            if (clean == null) remove(KEY_OVERALL_MONTHLY_BUDGET_CAP)
            else putLong(KEY_OVERALL_MONTHLY_BUDGET_CAP, clean)
        }.apply()
        _overallMonthlyBudgetCapCentavos.value = clean
        bumpSyncedPreferencesVersion()
    }

    private fun readHomeLayoutPreferences(): HomeLayoutPreferences = HomeLayoutPreferences(
        showUpcomingCard = prefs.getBoolean(KEY_HOME_SHOW_UPCOMING, true),
        showBudgetsCard = prefs.getBoolean(KEY_HOME_SHOW_BUDGETS, false),
        showAlkansyaCard = prefs.getBoolean(KEY_HOME_SHOW_ALKANSYA, false),
        showRoutineSuggestions = prefs.getBoolean(KEY_HOME_SHOW_ROUTINE_SUGGESTIONS, true),
        showChallengeCard = prefs.getBoolean(KEY_HOME_SHOW_CHALLENGE, true),
    )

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
        val latestProtection = listOfNotNull(_lastBackupMillis.value, _lastSyncedAtMillis.value).maxOrNull()
        val anchor = latestProtection ?: firstLaunchMillis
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
        private const val KEY_CHALLENGE_REMINDERS_ENABLED = "challenge_reminders_enabled"
        private const val KEY_CHALLENGE_REMINDER_HOUR = "challenge_reminder_hour"
        private const val DEFAULT_CHALLENGE_REMINDER_HOUR = 19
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
        private const val KEY_SYNC_DEVICE_ID = "sync_device_id"
        private const val KEY_SYNC_ACCOUNT_UID = "sync_account_uid"
        private const val KEY_LAST_SYNCED_REVISION = "sync_last_revision"
        private const val KEY_LAST_SYNCED_CONTENT_HASH = "sync_last_content_hash"
        private const val KEY_LAST_SYNCED_AT_MILLIS = "sync_last_at_millis"
        private const val KEY_SYNC_HAS_PENDING_CHANGES = "sync_has_pending_changes"
        private const val KEY_HOME_SHOW_UPCOMING = "home_show_upcoming"
        private const val KEY_HOME_SHOW_BUDGETS = "home_show_budgets"
        private const val KEY_HOME_SHOW_ALKANSYA = "home_show_alkansya"
        private const val KEY_HOME_SHOW_ROUTINE_SUGGESTIONS = "home_show_routine_suggestions"
        private const val KEY_HOME_SHOW_CHALLENGE = "home_show_challenge"
        private const val KEY_OVERALL_MONTHLY_BUDGET_CAP = "overall_monthly_budget_cap"
        private const val KEY_LAST_SCHEDULED_REMINDER_ZONE_ID = "last_scheduled_reminder_zone_id"

        val BACKUP_REMINDER_INTERVAL_MILLIS: Long = TimeUnit.DAYS.toMillis(14)
        val BACKUP_REMINDER_SNOOZE_MILLIS: Long = TimeUnit.DAYS.toMillis(3)
    }
}
