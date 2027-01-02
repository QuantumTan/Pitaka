package com.pitaka.app.ui.settings

import android.content.ContentResolver
import android.net.Uri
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
import com.pitaka.app.data.sync.CloudSyncManager
import com.pitaka.app.data.sync.SyncRunOutcome
import com.pitaka.app.data.sync.SyncTrigger
import com.pitaka.app.domain.calculator.LoggingStreakCalculator
import com.pitaka.app.domain.calculator.suspendRunCatching
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.ReminderKind
import com.pitaka.app.domain.model.ReminderPreferences
import com.pitaka.app.domain.model.SyncStatus
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.ThemePalette
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean

internal const val MAX_BACKUP_FILE_BYTES: Int = 25 * 1024 * 1024
internal const val BACKUP_FILE_TOO_LARGE_MESSAGE: String = "Backup file is too large (max 25 MB)"

internal class BackupFileTooLargeException(
    message: String = BACKUP_FILE_TOO_LARGE_MESSAGE,
) : IllegalArgumentException(message)

internal fun readBoundedUtf8Text(
    inputStream: InputStream,
    maxBytes: Int = MAX_BACKUP_FILE_BYTES,
): String {
    require(maxBytes >= 0) { "maxBytes must be non-negative" }
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    val output = ByteArrayOutputStream()
    var totalRead = 0L
    while (true) {
        val count = inputStream.read(buffer)
        if (count < 0) break
        totalRead += count.toLong()
        if (totalRead > maxBytes.toLong()) {
            throw BackupFileTooLargeException()
        }
        output.write(buffer, 0, count)
    }
    return output.toString(Charsets.UTF_8.name())
}

@OptIn(ExperimentalCoroutinesApi::class)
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
    private val cloudSyncManager: CloudSyncManager? = null,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val maxBackupFileBytes: Int = MAX_BACKUP_FILE_BYTES,
    todayEpochDay: Long = LocalDate.now(zoneId).toEpochDay(),
) : ViewModel() {

    private val dayAnchor = MutableStateFlow(todayEpochDay)
    private val backupInFlight = AtomicBoolean(false)
    private val backupUiState = MutableStateFlow(BackupUiPart())

    val isBackupBusy: Boolean
        get() = backupInFlight.get()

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
        combine(
            settingsRepository.savingsRemindersEnabled,
            settingsRepository.savingsReminderHour,
            settingsRepository.challengeRemindersEnabled,
            settingsRepository.challengeReminderHour,
        ) { savingsEnabled, savingsHour, challengeEnabled, challengeHour ->
            ReminderPartC(savingsEnabled, savingsHour, challengeEnabled, challengeHour)
        },
    ) { partA, partB, partC ->
        ReminderPreferences(
            billRemindersEnabled = partA.billEnabled,
            billReminderHour = partA.billHour,
            utangRemindersEnabled = partA.utangEnabled,
            utangReminderHour = partA.utangHour,
            dailyNudgeEnabled = partB.dailyEnabled,
            dailyNudgeHour = partB.dailyHour,
            weeklyRecapEnabled = partB.weeklyEnabled,
            weeklyRecapHour = partB.weeklyHour,
            savingsRemindersEnabled = partC.savingsEnabled,
            savingsReminderHour = partC.savingsHour,
            challengeRemindersEnabled = partC.challengeEnabled,
            challengeReminderHour = partC.challengeHour,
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

    private val streakDaysFlow: StateFlow<Int> = dayAnchor
        .flatMapLatest { today ->
            combine(
                transactionRepository?.observeLoggedEpochDaysThrough(today, zoneId)
                    ?: flowOf(emptySet<Long>()),
                settingsRepository.noSpendEpochDays,
            ) { loggedDays, noSpendDays ->
                LoggingStreakCalculator.compute(
                    loggedEpochDays = loggedDays,
                    noSpendEpochDays = noSpendDays,
                    todayEpochDay = today,
                ).currentStreakDays
            }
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
            cloudSyncManager?.status ?: flowOf(SyncStatus.SignedOut),
            backupUiState,
        ) { updateState, authSessionState, syncStatus, backupPart ->
            UpdateAuthSyncBackupPart(updateState, authSessionState, syncStatus, backupPart)
        },
    ) { general, reminders, extra, profile, updateAuthSyncBackup ->
        val (showLoggingStreak, streakDays, cats) = extra
        val backupPart = updateAuthSyncBackup.backupPart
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
            updateState = updateAuthSyncBackup.updateState,
            authSessionState = updateAuthSyncBackup.authSessionState,
            isAuthAvailable = authRepository?.isAvailable ?: false,
            syncStatus = updateAuthSyncBackup.syncStatus,
            isBackupBusy = backupPart.isBackupBusy,
            backupStatusError = backupPart.backupStatusError,
            pendingRestoreJson = backupPart.pendingRestoreJson,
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
                syncStatus = cloudSyncManager?.status?.value ?: SyncStatus.SignedOut,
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
        challengeRemindersEnabled = settingsRepository.challengeRemindersEnabled.value,
        challengeReminderHour = settingsRepository.challengeReminderHour.value,
    )

    fun refreshToday(nowDate: LocalDate = LocalDate.now(zoneId)) {
        val epochDay = nowDate.toEpochDay()
        if (dayAnchor.value != epochDay) {
            dayAnchor.value = epochDay
        }
    }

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
            ReminderKind.CHALLENGE_JAR -> settingsRepository.setChallengeRemindersEnabled(enabled)
        }
    }

    fun setReminderHour(kind: ReminderKind, hour: Int) {
        when (kind) {
            ReminderKind.BILLS -> settingsRepository.setBillReminderHour(hour)
            ReminderKind.UTANG -> settingsRepository.setUtangReminderHour(hour)
            ReminderKind.DAILY_NUDGE -> settingsRepository.setDailyNudgeHour(hour)
            ReminderKind.WEEKLY_RECAP -> settingsRepository.setWeeklyRecapHour(hour)
            ReminderKind.SAVINGS_DEADLINE -> settingsRepository.setSavingsReminderHour(hour)
            ReminderKind.CHALLENGE_JAR -> settingsRepository.setChallengeReminderHour(hour)
        }
    }

    fun checkDueRemindersNow() {
        val runner = reminderCheckRunner ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val result = runner.checkDueRemindersNow()
            val message = when {
                result.permissionMissing -> "Allow notifications in Settings to receive reminders"
                result.postedKinds.isEmpty() -> "No due bills, utang, Alkansya deadlines, or Challenge deposits right now"
                else -> {
                    val labels = result.postedKinds.joinToString(", ") { kind ->
                        when (kind) {
                            ReminderKind.BILLS -> "Bills"
                            ReminderKind.UTANG -> "Utang"
                            ReminderKind.SAVINGS_DEADLINE -> "Alkansya"
                            ReminderKind.DAILY_NUDGE -> "Daily check-in"
                            ReminderKind.WEEKLY_RECAP -> "Weekly recap"
                            ReminderKind.CHALLENGE_JAR -> "Challenge Jar"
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

    suspend fun buildBackupJson(): Result<String> = suspendRunCatching {
        backupRepository.exportBackupJson()
    }

    fun markBackupSaved() {
        backupRepository.markBackupCompleted()
    }

    suspend fun restoreBackupJson(rawJson: String): Result<Unit> = suspendRunCatching {
        backupRepository.restoreBackupJson(rawJson)
    }

    suspend fun buildCsvExport(): Result<String> = suspendRunCatching {
        backupRepository.exportTransactionsCsv(zoneId)
    }

    fun saveBackupJsonToUri(contentResolver: ContentResolver, uri: Uri) {
        if (!backupInFlight.compareAndSet(false, true)) return
        backupUiState.update { it.copy(isBackupBusy = true, backupStatusError = null) }
        viewModelScope.launch {
            try {
                val jsonResult = buildBackupJson()
                if (jsonResult.isFailure) {
                    backupUiState.update {
                        it.copy(backupStatusError = jsonResult.exceptionOrNull()?.message ?: "Backup failed")
                    }
                    return@launch
                }
                val writeResult = withContext(Dispatchers.IO) {
                    suspendRunCatching {
                        openTruncatedOutputStream(contentResolver, uri)?.use { stream ->
                            stream.write(jsonResult.getOrThrow().toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open file for writing")
                    }
                }
                if (writeResult.isSuccess) {
                    markBackupSaved()
                    feedbackBus.emit("JSON backup saved")
                } else {
                    backupUiState.update {
                        it.copy(backupStatusError = writeResult.exceptionOrNull()?.message ?: "Could not save file")
                    }
                }
            } finally {
                backupInFlight.set(false)
                backupUiState.update { it.copy(isBackupBusy = false) }
            }
        }
    }

    fun loadBackupForRestoreFromUri(contentResolver: ContentResolver, uri: Uri) {
        if (!backupInFlight.compareAndSet(false, true)) return
        backupUiState.update { it.copy(isBackupBusy = true, backupStatusError = null) }
        viewModelScope.launch {
            try {
                val readResult = withContext(Dispatchers.IO) {
                    suspendRunCatching {
                        contentResolver.openInputStream(uri)?.use { stream ->
                            readBoundedUtf8Text(stream, maxBytes = maxBackupFileBytes)
                        } ?: error("Could not read selected file")
                    }
                }
                if (readResult.isSuccess) {
                    backupUiState.update {
                        it.copy(
                            pendingRestoreJson = readResult.getOrThrow(),
                            backupStatusError = null,
                        )
                    }
                } else {
                    backupUiState.update {
                        it.copy(
                            backupStatusError = readResult.exceptionOrNull()?.message ?: "Could not read file",
                        )
                    }
                }
            } finally {
                backupInFlight.set(false)
                backupUiState.update { it.copy(isBackupBusy = false) }
            }
        }
    }

    fun confirmPendingRestore() {
        val rawJson = backupUiState.value.pendingRestoreJson ?: return
        if (!backupInFlight.compareAndSet(false, true)) return
        backupUiState.update { it.copy(isBackupBusy = true, backupStatusError = null) }
        viewModelScope.launch {
            try {
                val res = restoreBackupJson(rawJson)
                if (res.isSuccess) {
                    backupUiState.update {
                        it.copy(pendingRestoreJson = null, backupStatusError = null)
                    }
                    feedbackBus.emit("Backup restored")
                } else {
                    backupUiState.update {
                        it.copy(
                            pendingRestoreJson = null,
                            backupStatusError = res.exceptionOrNull()?.message ?: "Restore failed",
                        )
                    }
                }
            } finally {
                backupInFlight.set(false)
                backupUiState.update { it.copy(isBackupBusy = false) }
            }
        }
    }

    fun dismissPendingRestore() {
        if (backupInFlight.get()) return
        backupUiState.update { it.copy(pendingRestoreJson = null) }
    }

    fun exportTransactionsCsvToUri(contentResolver: ContentResolver, uri: Uri) {
        if (!backupInFlight.compareAndSet(false, true)) return
        backupUiState.update { it.copy(isBackupBusy = true, backupStatusError = null) }
        viewModelScope.launch {
            try {
                val csvResult = buildCsvExport()
                if (csvResult.isFailure) {
                    backupUiState.update {
                        it.copy(backupStatusError = csvResult.exceptionOrNull()?.message ?: "CSV export failed")
                    }
                    return@launch
                }
                val writeResult = withContext(Dispatchers.IO) {
                    suspendRunCatching {
                        openTruncatedOutputStream(contentResolver, uri)?.use { stream ->
                            stream.write(csvResult.getOrThrow().toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open file for writing")
                    }
                }
                if (writeResult.isSuccess) {
                    feedbackBus.emit("CSV exported")
                } else {
                    backupUiState.update {
                        it.copy(backupStatusError = writeResult.exceptionOrNull()?.message ?: "Could not write CSV")
                    }
                }
            } finally {
                backupInFlight.set(false)
                backupUiState.update { it.copy(isBackupBusy = false) }
            }
        }
    }

    suspend fun createCategory(
        name: String,
        direction: CategoryDirection,
        iconKey: String,
    ): Result<Unit> = suspendRunCatching {
        val repo = walletRepository ?: error("Categories unavailable")
        repo.createCategory(name = name, direction = direction, iconKey = iconKey)
        feedbackBus.emit("Added category ${name.trim()}")
    }

    suspend fun updateCategory(
        categoryId: String,
        name: String,
        iconKey: String,
    ): Result<Unit> = suspendRunCatching {
        val repo = walletRepository ?: error("Categories unavailable")
        repo.updateCategory(categoryId = categoryId, name = name, iconKey = iconKey)
        feedbackBus.emit("Updated category ${name.trim()}")
    }

    suspend fun deleteCategory(categoryId: String, categoryName: String): Result<Unit> = suspendRunCatching {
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

    fun syncNow() {
        val manager = cloudSyncManager ?: return
        viewModelScope.launch {
            when (manager.syncNow(SyncTrigger.MANUAL)) {
                SyncRunOutcome.SYNCED -> feedbackBus.emit("Ledger synced to cloud")
                SyncRunOutcome.NO_OP -> feedbackBus.emit("Already up to date")
                SyncRunOutcome.OFFLINE -> feedbackBus.emit("You're offline. Changes will sync automatically when connected.")
                SyncRunOutcome.CONFLICT_AWAITING_USER -> Unit
                SyncRunOutcome.SIGNED_OUT -> feedbackBus.emit("Sign in to enable cloud sync")
                SyncRunOutcome.UNAVAILABLE -> feedbackBus.emit("Cloud sync is not configured in this build")
                SyncRunOutcome.RETRYABLE_ERROR,
                SyncRunOutcome.PERMANENT_ERROR -> {
                    val errorMsg = (manager.status.value as? SyncStatus.Error)?.message
                        ?: "Could not sync right now. Will retry automatically."
                    feedbackBus.emit(errorMsg)
                }
            }
        }
    }

    fun signOut() {
        val repo = authRepository ?: return
        viewModelScope.launch {
            suspendRunCatching { cloudSyncManager?.flushBeforeSignOut() }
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

private data class ReminderPartC(
    val savingsEnabled: Boolean,
    val savingsHour: Int,
    val challengeEnabled: Boolean,
    val challengeHour: Int,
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

private data class BackupUiPart(
    val isBackupBusy: Boolean = false,
    val backupStatusError: String? = null,
    val pendingRestoreJson: String? = null,
)

private data class UpdateAuthSyncBackupPart(
    val updateState: AppUpdateState,
    val authSessionState: AuthSessionState,
    val syncStatus: SyncStatus,
    val backupPart: BackupUiPart,
)
