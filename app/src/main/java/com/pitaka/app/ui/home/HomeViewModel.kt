package com.pitaka.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.ChallengeRepository
import com.pitaka.app.data.repository.RoutineRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.calculator.suspendRunCatching
import com.pitaka.app.domain.model.BudgetOverview
import com.pitaka.app.domain.model.ChallengeHomeSummary
import com.pitaka.app.domain.model.HomeLayoutPreferences
import com.pitaka.app.domain.model.PendingRoutineItem
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineSuggestion
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.usecase.ObserveBudgetOverviewUseCase
import com.pitaka.app.domain.usecase.ObserveHomeOverviewUseCase
import com.pitaka.app.domain.usecase.ObserveRoutineSuggestionsUseCase
import com.pitaka.app.domain.usecase.UndoAction
import com.pitaka.app.ui.app.PrintedReceiptSlip
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.atomic.AtomicLong

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    observeHomeOverview: ObserveHomeOverviewUseCase,
    private val transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val feedbackBus: UiFeedbackBus,
    currentMonth: YearMonth = YearMonth.now(),
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val observeBudgetOverview: ObserveBudgetOverviewUseCase? = null,
    private val routineRepository: RoutineRepository? = null,
    private val observeRoutineSuggestions: ObserveRoutineSuggestionsUseCase? = null,
    private val challengeRepository: ChallengeRepository? = null,
) : ViewModel() {

    private val receiptIdSeq = AtomicLong(10_000L)
    private val dateAnchor = MutableStateFlow(currentMonth to todayEpochDay)
    private val _isRoutineActionBusy = MutableStateFlow(false)
    val isRoutineActionBusy: StateFlow<Boolean> = _isRoutineActionBusy.asStateFlow()

    init {
        materializeRoutinesIfAvailable()
    }

    private data class RoutineHomeSnapshot(
        val pending: List<PendingRoutineItem> = emptyList(),
        val topSuggestion: RoutineSuggestion? = null,
        val activeRuleCount: Int = 0,
        val lastUsedWalletId: String? = null,
    )

    private data class ProfileHomeSnapshot(
        val displayName: String,
        val avatarTone: Int,
        val routineSnap: RoutineHomeSnapshot,
        val homeLayout: HomeLayoutPreferences,
        val activeChallenge: ChallengeHomeSummary? = null,
    )

    val uiState: StateFlow<HomeUiState> = dateAnchor
        .flatMapLatest { (month, epochDay) ->
            val routineHomeFlow = combine(
                routineRepository?.observePendingOccurrences() ?: flowOf(emptyList()),
                observeRoutineSuggestions?.invoke(todayEpochDay = epochDay, zoneId = zoneId, maxSuggestions = 1)
                    ?: flowOf(emptyList()),
                routineRepository?.observeRoutineRules() ?: flowOf(emptyList()),
                settingsRepository.lastUsedWalletId,
            ) { pending, suggestions, rules, lastWalletId ->
                RoutineHomeSnapshot(
                    pending = pending,
                    topSuggestion = suggestions.firstOrNull(),
                    activeRuleCount = rules.count { it.rule.isActive },
                    lastUsedWalletId = lastWalletId,
                )
            }

            val profileAndRoutineFlow = combine(
                settingsRepository.profileDisplayName,
                settingsRepository.profileAvatarToneIndex,
                routineHomeFlow,
                settingsRepository.homeLayoutPreferences,
                challengeRepository?.observePrimaryChallengeHomeSummary() ?: flowOf(null),
            ) { name, tone, routineSnap, homeLayout, activeChallenge ->
                ProfileHomeSnapshot(name, tone, routineSnap, homeLayout, activeChallenge)
            }

            combine(
                observeHomeOverview(
                    currentMonth = month,
                    todayEpochDay = epochDay,
                    zoneId = zoneId,
                ),
                settingsRepository.themeMode,
                settingsRepository.showLoggingStreak,
                observeBudgetOverview?.invoke(yearMonth = month, zoneId = zoneId) ?: flowOf(BudgetOverview()),
                profileAndRoutineFlow,
            ) { overviewData, themeMode, showStreak, budgetOverview, profileSnap ->
                val displayName = profileSnap.displayName
                val avatarTone = profileSnap.avatarTone
                val routineSnap = profileSnap.routineSnap
                val activeWallets = overviewData.wallets.filter { !it.wallet.isArchived }
                val defaultWalletId = routineSnap.lastUsedWalletId
                    ?.takeIf { id -> activeWallets.any { it.wallet.id == id } }
                    ?: activeWallets.firstOrNull { it.wallet.kind != WalletKind.SAVINGS }?.wallet?.id
                    ?: activeWallets.firstOrNull()?.wallet?.id

                HomeUiState(
                    currentMonth = month,
                    todayEpochDay = epochDay,
                    overview = overviewData.overview,
                    wallets = overviewData.wallets,
                    recentTransactions = overviewData.recentTransactions,
                    upcomingItems = overviewData.upcomingItems,
                    themeMode = themeMode,
                    showBackupReminder = overviewData.showBackupReminder,
                    monthlyTrend = overviewData.monthlyTrend,
                    todaySummary = overviewData.todaySummary,
                    loggingStreak = overviewData.loggingStreak,
                    showLoggingStreak = showStreak,
                    paydayForecast = overviewData.paydayForecast,
                    last7DaysSpend = overviewData.last7DaysSpend,
                    budgetOverview = budgetOverview,
                    profileDisplayName = displayName,
                    profileAvatarToneIndex = avatarTone,
                    pendingRoutines = routineSnap.pending,
                    topRoutineSuggestion = routineSnap.topSuggestion,
                    activeRoutineCount = routineSnap.activeRuleCount,
                    defaultWalletId = defaultWalletId,
                    homeLayout = profileSnap.homeLayout,
                    activeChallenge = profileSnap.activeChallenge,
                    isLoading = false,
                )
            }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(
                currentMonth = currentMonth,
                todayEpochDay = todayEpochDay,
                isLoading = true,
            ),
        )

    val todayEpochDay: StateFlow<Long> = dateAnchor
        .map { (_, epochDay) -> epochDay }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = todayEpochDay,
        )

    val overdueDuesCount: StateFlow<Int> = uiState
        .map { state ->
            state.upcomingItems.count { !it.isIncome && it.dueEpochDay < state.todayEpochDay }
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0,
        )

    val hasOverdueDues: StateFlow<Boolean> = overdueDuesCount
        .map { it > 0 }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )

    fun refreshDate(nowDate: LocalDate = LocalDate.now(zoneId)) {
        val updated = YearMonth.from(nowDate) to nowDate.toEpochDay()
        if (dateAnchor.value != updated) {
            dateAnchor.value = updated
        }
        materializeRoutinesIfAvailable()
    }

    private fun materializeRoutinesIfAvailable(now: ZonedDateTime = ZonedDateTime.now(zoneId)) {
        val repo = routineRepository ?: return
        viewModelScope.launch {
            suspendRunCatching {
                repo.materializeDueOccurrences(now = now)
            }
        }
    }

    fun submitQuickConfirmRoutine(
        occurrenceId: String,
        actualAmountCentavos: Long,
        walletId: String,
    ) {
        if (_isRoutineActionBusy.value) return
        viewModelScope.launch {
            _isRoutineActionBusy.value = true
            try {
                confirmRoutine(
                    occurrenceId = occurrenceId,
                    actualAmountCentavos = actualAmountCentavos,
                    walletId = walletId,
                    noteOverride = null,
                ).onFailure { error ->
                    feedbackBus.emit(error.message ?: "Could not confirm routine")
                }
            } finally {
                _isRoutineActionBusy.value = false
            }
        }
    }

    fun submitSkipRoutine(occurrenceId: String) {
        if (_isRoutineActionBusy.value) return
        viewModelScope.launch {
            _isRoutineActionBusy.value = true
            try {
                skipRoutine(occurrenceId).onFailure { error ->
                    feedbackBus.emit(error.message ?: "Could not skip routine")
                }
            } finally {
                _isRoutineActionBusy.value = false
            }
        }
    }

    fun submitConfirmAllPendingRoutines() {
        if (_isRoutineActionBusy.value) return
        viewModelScope.launch {
            _isRoutineActionBusy.value = true
            try {
                confirmAllPendingRoutines().onFailure { error ->
                    feedbackBus.emit(error.message ?: "Could not confirm routines")
                }
            } finally {
                _isRoutineActionBusy.value = false
            }
        }
    }

    fun submitSkipOldPendingRoutines() {
        if (_isRoutineActionBusy.value) return
        viewModelScope.launch {
            _isRoutineActionBusy.value = true
            try {
                skipOldPendingRoutines().onFailure { error ->
                    feedbackBus.emit(error.message ?: "Could not skip old check-ins")
                }
            } finally {
                _isRoutineActionBusy.value = false
            }
        }
    }

    suspend fun confirmRoutine(
        occurrenceId: String,
        actualAmountCentavos: Long,
        walletId: String,
        noteOverride: String? = null,
    ): Result<String> = suspendRunCatching {
        val repo = requireNotNull(routineRepository) { "Routines are unavailable" }
        val currentState = uiState.value
        val item = currentState.pendingRoutines.firstOrNull { it.occurrence.id == occurrenceId }
        val walletName = currentState.wallets.firstOrNull { it.wallet.id == walletId }?.wallet?.name
            ?: item?.defaultWalletName
            ?: "Wallet"
        val txnId = repo.confirmOccurrence(
            occurrenceId = occurrenceId,
            actualAmountCentavos = actualAmountCentavos,
            walletId = walletId,
            noteOverride = noteOverride,
            zoneId = zoneId,
        )
        val isIncome = item?.rule?.direction == PlannedFlowDirection.INCOME
        val amountText = (if (isIncome) "+" else "-") + Money.formatPhp(actualAmountCentavos)
        val title = item?.rule?.title ?: "Routine confirmed"
        feedbackBus.emit(
            message = "$title logged",
            receiptSlip = PrintedReceiptSlip(
                id = receiptIdSeq.getAndIncrement(),
                title = title,
                subtitle = "${item?.categoryName ?: "Routine"}, $walletName",
                amountText = amountText,
                isPositive = isIncome,
            ),
        )
        txnId
    }

    suspend fun confirmAllPendingRoutines(): Result<Unit> = suspendRunCatching {
        val repo = requireNotNull(routineRepository) { "Routines are unavailable" }
        val result = repo.confirmAllPending(
            fallbackWalletId = uiState.value.defaultWalletId,
            zoneId = zoneId,
        )
        val message = when {
            result.confirmedCount == 0 && result.skippedDueToMissingWalletCount > 0 ->
                "Choose a wallet to confirm pending routines"
            result.confirmedCount == 0 ->
                "Could not confirm pending routines"
            result.failedCount > 0 || result.skippedDueToMissingWalletCount > 0 ->
                "Confirmed ${result.confirmedCount} routine(s); some need review"
            else ->
                "Confirmed ${result.confirmedCount} ${if (result.confirmedCount == 1) "routine" else "routines"}"
        }
        feedbackBus.emit(message)
    }

    suspend fun skipRoutine(occurrenceId: String): Result<Unit> = suspendRunCatching {
        val repo = requireNotNull(routineRepository) { "Routines are unavailable" }
        repo.skipOccurrence(occurrenceId)
        feedbackBus.emit("Routine skipped")
    }

    suspend fun skipOldPendingRoutines(): Result<Unit> = suspendRunCatching {
        val repo = requireNotNull(routineRepository) { "Routines are unavailable" }
        val skipped = repo.skipOlderPending(dateAnchor.value.second)
        if (skipped > 0) {
            feedbackBus.emit("Skipped $skipped missed ${if (skipped == 1) "check-in" else "check-ins"}")
        }
    }

    fun dismissRoutineSuggestion(signature: String) {
        settingsRepository.dismissRoutineSuggestion(signature)
    }

    fun dismissBackupReminder() {
        settingsRepository.dismissBackupReminder()
    }

    fun toggleNoSpendToday() {
        settingsRepository.toggleNoSpendDay(dateAnchor.value.second)
    }

    fun updateHomeLayout(layout: HomeLayoutPreferences) {
        settingsRepository.setHomeLayoutPreferences(layout)
    }

    fun setShowLoggingStreak(enabled: Boolean) {
        settingsRepository.setShowLoggingStreak(enabled)
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> = suspendRunCatching {
        val result = transactionRepository.deleteTransactionWithUndo(transactionId)
        val message = if (result.keptNextBillCycle) {
            "Entry deleted. Next bill cycle was kept because it was already edited or paid."
        } else {
            "Entry deleted"
        }
        feedbackBus.emit(
            message = message,
            undoAction = result.undoSnapshotId?.let { UndoAction.RestoreDeletedEntry(it) },
        )
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not delete entry")
    }

    suspend fun archiveTransaction(transactionId: String): Result<Unit> = suspendRunCatching {
        val archived = transactionRepository.archiveTransaction(transactionId)
        if (archived) {
            feedbackBus.emit(
                message = "Entry archived",
                undoAction = UndoAction.RestoreArchivedTransaction(transactionId),
            )
        }
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not archive entry")
    }
}
