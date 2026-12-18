package com.pitaka.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.BuildConfig
import com.pitaka.app.data.reminders.ReminderCheckRunner
import com.pitaka.app.data.repository.AppUpdateRepository
import com.pitaka.app.data.repository.AuthRepository
import com.pitaka.app.data.repository.BackupRepository
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.LoggingStreakCalculator
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.RecentTransaction
import com.pitaka.app.domain.model.ReminderKind
import com.pitaka.app.domain.model.ReminderPreferences
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.ThemePalette
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val backupRepository: BackupRepository,
    private val feedbackBus: UiFeedbackBus,
    private val reminderCheckRunner: ReminderCheckRunner? = null,
    private val walletRepository: WalletRepository? = null,
    private val savingsRepository: SavingsRepository? = null,
    private val transactionRepository: TransactionRepository? = null,
    private val appUpdateRepository: AppUpdateRepository? = null,
    private val authRepository: AuthRepository? = null,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    private val remindersFlow: StateFlow<ReminderPreferences> = combine(
        combine(
            settingsRepository.billRemindersEnabled,
            settingsRepository.billReminderHour,
            settingsRepository.utangRemindersEnabled,
            settingsRepository.utangReminderHour,
        ) { billEnabled, billHour, utangEnabled, utangHour ->
            ReminderPartA(billEnabled, billHour, utangEnabled, utangHour)
        },
        combine(
            settingsRepository.dailyNudgeEnabled,
            settingsRepository.dailyNudgeHour,
            settingsRepository.weeklyRecapEnabled,
            settingsRepository.weeklyRecapHour,
        ) { dailyEnabled, dailyHour, weeklyEnabled, weeklyHour ->
            ReminderPartB(dailyEnabled, dailyHour, weeklyEnabled, weeklyHour)
        },
        settingsRepository.savingsRemindersEnabled,
        settingsRepository.savingsReminderHour,
    ) { partA, partB, savingsEnabled, savingsHour ->
        ReminderPreferences(
            billRemindersEnabled = partA.billEnabled,
            billReminderHour = partA.billHour,
            utangRemindersEnabled = partA.utangEnabled,
            utangReminderHour = partA.utangHour,
            dailyNudgeEnabled = partB.dailyEnabled,
            dailyNudgeHour = partB.dailyHour,
            weeklyRecapEnabled = partB.weeklyEnabled,
            weeklyRecapHour = partB.weeklyHour,
            savingsRemindersEnabled = savingsEnabled,
            savingsReminderHour = savingsHour,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = currentReminderPreferences(),
    )

    private val profilePartFlow: StateFlow<ProfileSettingsPart> = combine(
        settingsRepository.profileDisplayName,
        settingsRepository.profileTagline,
        settingsRepository.profileAvatarToneIndex,
        walletRepository?.observeWalletBalances()?.map { it.size } ?: flowOf(0),
        savingsRepository?.observeSavingsBreakdown()?.map { list -> list.sumOf { it.goals.size } } ?: flowOf(0),
    ) { displayName, tagline, toneIndex, walletCount, goalsCount ->
        ProfileSettingsPart(
            displayName = displayName,
            tagline = tagline,
            avatarToneIndex = toneIndex,
            walletCount = walletCount,
            goalsCount = goalsCount,
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ProfileSettingsPart(
                displayName = settingsRepository.profileDisplayName.value,
                tagline = settingsRepository.profileTagline.value,
                avatarToneIndex = settingsRepository.profileAvatarToneIndex.value,
                walletCount = 0,
                goalsCount = 0,
            ),
        )

    private val streakDaysFlow: StateFlow<Int> = combine(
        transactionRepository?.observeRecentTransactions(limit = 500) ?: flowOf(emptyList<RecentTransaction>()),
        settingsRepository.noSpendEpochDays,
    ) { recent, noSpendDays ->
        val today = LocalDate.now(zoneId).toEpochDay()
        val txDays = recent.map {
            Instant.ofEpochMilli(it.occurredAtMillis).atZone(zoneId).toLocalDate().toEpochDay()
        }.toSet()
        LoggingStreakCalculator.compute(
            loggedEpochDays = txDays,
            noSpendEpochDays = noSpendDays,
            todayEpochDay = today,
        ).currentStreakDays
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0,
        )

    private val categoriesFlow: StateFlow<Pair<List<Category>, List<Category>>> = combine(
        walletRepository?.observeCategories(CategoryDirection.EXPENSE) ?: flowOf(emptyList()),
        walletRepository?.observeCategories(CategoryDirection.INCOME) ?: flowOf(emptyList()),
    ) { expCats, incCats ->
        expCats.filterNot { it.isSystem } to incCats.filterNot { it.isSystem }
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList<Category>() to emptyList(),
        )

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(
            settingsRepository.themeMode,
            settingsRepository.themePalette,
            settingsRepository.appLockEnabled,
            settingsRepository.hideInRecents,
            settingsRepository.lastBackupMillis,
        ) { themeMode, themePalette, appLockEnabled, hideInRecents, lastBackupMillis ->
            GeneralSettingsPart(themeMode, themePalette, appLockEnabled, hideInRecents, lastBackupMillis)
        },
        remindersFlow,
        combine(
            settingsRepository.showLoggingStreak,
            streakDaysFlow,
            categoriesFlow,
        ) { showStreak, streakDays, cats ->
            Triple(showStreak, streakDays, cats)
        },
        profilePartFlow,
        combine(
            appUpdateRepository?.state ?: flowOf(AppUpdateState.Idle),
            authRepository?.sessionState ?: flowOf(AuthSessionState.SignedOut),
        ) { updateState, authSessionState ->
            updateState to authSessionState
        },
    ) { general, reminders, extra, profile, updateAndAuth ->
        val (showLoggingStreak, streakDays, cats) = extra
        val (updateState, authSessionState) = updateAndAuth
        SettingsUiState(
            themeMode = general.themeMode,
            themePalette = general.themePalette,
            appLockEnabled = general.appLockEnabled,
            hideInRecents = general.hideInRecents,
            reminders = reminders,
            lastBackupMillis = general.lastBackupMillis,
            showLoggingStreak = showLoggingStreak,
            profileDisplayName = profile.displayName,
            profileTagline = profile.tagline,
            profileAvatarToneIndex = profile.avatarToneIndex,
            memberSinceMillis = settingsRepository.firstLaunchMillis,
            walletCount = profile.walletCount,
            goalsCount = profile.goalsCount,
            loggingStreakDays = streakDays,
            expenseCategories = cats.first,
            incomeCategories = cats.second,
            appVersionName = appUpdateRepository?.currentVersionName ?: BuildConfig.VERSION_NAME,
            updateState = updateState,
            authSessionState = authSessionState,
            isAuthAvailable = authRepository?.isAvailable ?: false,
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState(
                themeMode = settingsRepository.themeMode.value,
                themePalette = settingsRepository.themePalette.value,
                appLockEnabled = settingsRepository.appLockEnabled.value,
                hideInRecents = settingsRepository.hideInRecents.value,
                reminders = currentReminderPreferences(),
                lastBackupMillis = settingsRepository.lastBackupMillis.value,
                showLoggingStreak = settingsRepository.showLoggingStreak.value,
                profileDisplayName = settingsRepository.profileDisplayName.value,
                profileTagline = settingsRepository.profileTagline.value,
                profileAvatarToneIndex = settingsRepository.profileAvatarToneIndex.value,
                memberSinceMillis = settingsRepository.firstLaunchMillis,
                authSessionState = authRepository?.sessionState?.value ?: AuthSessionState.SignedOut,
                isAuthAvailable = authRepository?.isAvailable ?: false,
            ),
        )

    private fun currentReminderPreferences(): ReminderPreferences = ReminderPreferences(
        billRemindersEnabled = settingsRepository.billRemindersEnabled.value,
        billReminderHour = settingsRepository.billReminderHour.value,
        utangRemindersEnabled = settingsRepository.utangRemindersEnabled.value,
        utangReminderHour = settingsRepository.utangReminderHour.value,
        dailyNudgeEnabled = settingsRepository.dailyNudgeEnabled.value,
        dailyNudgeHour = settingsRepository.dailyNudgeHour.value,
        weeklyRecapEnabled = settingsRepository.weeklyRecapEnabled.value,
        weeklyRecapHour = settingsRepository.weeklyRecapHour.value,
        savingsRemindersEnabled = settingsRepository.savingsRemindersEnabled.value,
        savingsReminderHour = settingsRepository.savingsReminderHour.value,
    )

    fun setThemeMode(mode: ThemeMode) {
        settingsRepository.setThemeMode(mode)
    }

    fun setThemePalette(palette: ThemePalette) {
        settingsRepository.setThemePalette(palette)
    }

    fun setAppLockEnabled(enabled: Boolean) {
        settingsRepository.setAppLockEnabled(enabled)
    }

    fun setHideInRecents(enabled: Boolean) {
        settingsRepository.setHideInRecents(enabled)
    }

    fun setShowLoggingStreak(enabled: Boolean) {
        settingsRepository.setShowLoggingStreak(enabled)
    }

    fun updateProfile(displayName: String, tagline: String, avatarToneIndex: Int) {
        settingsRepository.setProfile(displayName, tagline, avatarToneIndex)
        postMessage("Profile updated")
    }

    fun setBillRemindersEnabled(enabled: Boolean) {
        settingsRepository.setBillRemindersEnabled(enabled)
    }

    fun setBillReminderHour(hour: Int) {
        settingsRepository.setBillReminderHour(hour)
    }

    fun setReminderEnabled(kind: ReminderKind, enabled: Boolean) {
        when (kind) {
            ReminderKind.BILLS -> settingsRepository.setBillRemindersEnabled(enabled)
            ReminderKind.UTANG -> settingsRepository.setUtangRemindersEnabled(enabled)
            ReminderKind.DAILY_NUDGE -> settingsRepository.setDailyNudgeEnabled(enabled)
            ReminderKind.WEEKLY_RECAP -> settingsRepository.setWeeklyRecapEnabled(enabled)
            ReminderKind.SAVINGS_DEADLINE -> settingsRepository.setSavingsRemindersEnabled(enabled)
        }
    }

    fun setReminderHour(kind: ReminderKind, hour: Int) {
        when (kind) {
            ReminderKind.BILLS -> settingsRepository.setBillReminderHour(hour)
            ReminderKind.UTANG -> settingsRepository.setUtangReminderHour(hour)
            ReminderKind.DAILY_NUDGE -> settingsRepository.setDailyNudgeHour(hour)
            ReminderKind.WEEKLY_RECAP -> settingsRepository.setWeeklyRecapHour(hour)
            ReminderKind.SAVINGS_DEADLINE -> settingsRepository.setSavingsReminderHour(hour)
        }
    }

    fun checkDueRemindersNow() {
        val runner = reminderCheckRunner ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val result = runner.checkDueRemindersNow()
            val message = when {
                result.permissionMissing -> "Allow notifications in Settings to receive reminders"
                result.postedKinds.isEmpty() -> "No due bills, utang, or Alkansya deadlines right now"
                else -> {
                    val labels = result.postedKinds.joinToString(", ") { kind ->
                        when (kind) {
                            ReminderKind.BILLS -> "Bills"
                            ReminderKind.UTANG -> "Utang"
                            ReminderKind.SAVINGS_DEADLINE -> "Alkansya"
                            ReminderKind.DAILY_NUDGE -> "Daily check-in"
                            ReminderKind.WEEKLY_RECAP -> "Weekly recap"
                        }
                    }
                    "Sent reminders: $labels"
                }
            }
            feedbackBus.emit(message)
        }
    }

    fun sendTestNotification() {
        val runner = reminderCheckRunner ?: return
        viewModelScope.launch {
            val posted = runner.sendTestNotification()
            val message = if (posted) {
                "Test notification sent"
            } else {
                "Allow notifications first to send a test"
            }
            feedbackBus.emit(message)
        }
    }

    fun postMessage(message: String) {
        viewModelScope.launch {
            feedbackBus.emit(message)
        }
    }

    suspend fun buildBackupJson(): Result<String> = runCatching {
        backupRepository.exportBackupJson()
    }

    fun markBackupSaved() {
        backupRepository.markBackupCompleted()
    }

    suspend fun restoreBackupJson(rawJson: String): Result<Unit> = runCatching {
        backupRepository.restoreBackupJson(rawJson)
    }

    suspend fun buildCsvExport(): Result<String> = runCatching {
        backupRepository.exportTransactionsCsv(zoneId)
    }

    suspend fun createCategory(
        name: String,
        direction: CategoryDirection,
        iconKey: String,
    ): Result<Unit> = runCatching {
        val repo = walletRepository ?: error("Categories unavailable")
        repo.createCategory(name = name, direction = direction, iconKey = iconKey)
        feedbackBus.emit("Added category ${name.trim()}")
    }

    suspend fun updateCategory(
        categoryId: String,
        name: String,
        iconKey: String,
    ): Result<Unit> = runCatching {
        val repo = walletRepository ?: error("Categories unavailable")
        repo.updateCategory(categoryId = categoryId, name = name, iconKey = iconKey)
        feedbackBus.emit("Updated category ${name.trim()}")
    }

    suspend fun deleteCategory(categoryId: String, categoryName: String): Result<Unit> = runCatching {
        val repo = walletRepository ?: error("Categories unavailable")
        repo.deleteCategoryIfUnused(categoryId)
        feedbackBus.emit("Removed category $categoryName")
    }

    fun checkForUpdates() {
        val repo = appUpdateRepository ?: return
        val current = repo.state.value
        if (current is AppUpdateState.Available && !current.showDialog) {
            repo.openPromptForAvailableUpdate()
            return
        }
        viewModelScope.launch {
            repo.checkForUpdates(manual = true)
            if (repo.state.value is AppUpdateState.UpToDate) {
                feedbackBus.emit("Pitaka v${repo.currentVersionName} is up to date")
            }
        }
    }

    fun signOut() {
        val repo = authRepository ?: return
        viewModelScope.launch {
            repo.signOut()
                .onSuccess {
                    feedbackBus.emit("Signed out. Your ledger stays saved on this phone.")
                }
                .onFailure { error ->
                    feedbackBus.emit(error.message ?: "Could not sign out right now")
                }
        }
    }
}

private data class ReminderPartA(
    val billEnabled: Boolean,
    val billHour: Int,
    val utangEnabled: Boolean,
    val utangHour: Int,
)

private data class ReminderPartB(
    val dailyEnabled: Boolean,
    val dailyHour: Int,
    val weeklyEnabled: Boolean,
    val weeklyHour: Int,
)

private data class GeneralSettingsPart(
    val themeMode: ThemeMode,
    val themePalette: ThemePalette,
    val appLockEnabled: Boolean,
    val hideInRecents: Boolean,
    val lastBackupMillis: Long?,
)

private data class ProfileSettingsPart(
    val displayName: String,
    val tagline: String,
    val avatarToneIndex: Int,
    val walletCount: Int,
    val goalsCount: Int,
)
