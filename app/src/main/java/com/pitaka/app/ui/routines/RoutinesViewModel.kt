package com.pitaka.app.ui.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.RoutineRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.calculator.RoutineSuggestionEngine
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.usecase.ObserveRoutineSuggestionsUseCase
import com.pitaka.app.ui.app.PrintedReceiptSlip
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.atomic.AtomicLong

@OptIn(ExperimentalCoroutinesApi::class)
class RoutinesViewModel(
    private val routineRepository: RoutineRepository,
    private val walletRepository: WalletRepository,
    private val settingsRepository: SettingsRepository,
    private val observeRoutineSuggestions: ObserveRoutineSuggestionsUseCase,
    private val feedbackBus: UiFeedbackBus,
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val nowProvider: () -> ZonedDateTime = { ZonedDateTime.now(zoneId) },
    computationDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val receiptIdSeq = AtomicLong(1L)
    private val dayAnchor = MutableStateFlow(todayEpochDay)

    init {
        refreshRoutines()
    }

    val uiState: StateFlow<RoutinesUiState> = dayAnchor
        .flatMapLatest { epochDay ->
            val categoriesFlow = combine(
                walletRepository.observeCategories(CategoryDirection.EXPENSE),
                walletRepository.observeCategories(CategoryDirection.INCOME),
            ) { expense, income -> expense to income }

            val routineFlow = combine(
                routineRepository.observePendingOccurrences(),
                routineRepository.observeRoutineRules(),
                observeRoutineSuggestions(todayEpochDay = epochDay, zoneId = zoneId),
            ) { pending, rules, suggestions ->
                Triple(pending, rules, suggestions)
            }

            combine(
                routineFlow,
                walletRepository.observeWalletBalances(),
                categoriesFlow,
                settingsRepository.lastUsedWalletId,
            ) { (pending, rules, suggestions), wallets, (expenseCats, incomeCats), lastWalletId ->
                val activeWallets = wallets.filter { !it.wallet.isArchived }
                val fallbackWalletId = lastWalletId?.takeIf { id -> activeWallets.any { it.wallet.id == id } }
                    ?: activeWallets.firstOrNull { it.wallet.kind != WalletKind.SAVINGS }?.wallet?.id
                    ?: activeWallets.firstOrNull()?.wallet?.id

                val presets = if (rules.isEmpty() && suggestions.isEmpty()) {
                    RoutineSuggestionEngine.starterPresets(
                        categories = expenseCats + incomeCats,
                        wallets = activeWallets,
                    )
                } else {
                    emptyList()
                }

                RoutinesUiState(
                    todayEpochDay = epochDay,
                    pendingOccurrences = pending,
                    routines = rules,
                    suggestions = suggestions,
                    starterPresets = presets,
                    wallets = activeWallets,
                    expenseCategories = expenseCats.filterNot { it.isSystem },
                    incomeCategories = incomeCats,
                    defaultWalletId = fallbackWalletId,
                    isLoading = false,
                )
            }
        }
        .distinctUntilChanged()
        .flowOn(computationDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RoutinesUiState(todayEpochDay = todayEpochDay, isLoading = true),
        )

    fun refreshRoutines(now: ZonedDateTime = nowProvider()) {
        val today = now.toLocalDate().toEpochDay()
        if (dayAnchor.value != today) {
            dayAnchor.value = today
        }
        viewModelScope.launch {
            runCatching {
                routineRepository.materializeDueOccurrences(now = now)
            }
        }
    }

    suspend fun createRoutine(
        title: String,
        direction: PlannedFlowDirection,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        note: String,
        daysOfWeekMask: Int,
        triggerMinuteOfDay: Int,
        includeTodayIfPassed: Boolean = true,
        sourceSuggestionSignature: String? = null,
    ): Result<String> = runCatching {
        val ruleId = routineRepository.createRoutine(
            title = title,
            direction = direction,
            amountCentavos = amountCentavos,
            categoryId = categoryId,
            defaultWalletId = defaultWalletId,
            note = note,
            daysOfWeekMask = daysOfWeekMask,
            triggerMinuteOfDay = triggerMinuteOfDay,
            includeTodayIfPassed = includeTodayIfPassed,
            now = nowProvider(),
        )
        sourceSuggestionSignature?.let { settingsRepository.dismissRoutineSuggestion(it) }
        feedbackBus.emit("Routine \"$title\" saved")
        ruleId
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not save routine")
    }

    suspend fun updateRoutine(
        ruleId: String,
        title: String,
        direction: PlannedFlowDirection,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        note: String,
        daysOfWeekMask: Int,
        triggerMinuteOfDay: Int,
    ): Result<Unit> = runCatching {
        routineRepository.updateRoutine(
            ruleId = ruleId,
            title = title,
            direction = direction,
            amountCentavos = amountCentavos,
            categoryId = categoryId,
            defaultWalletId = defaultWalletId,
            note = note,
            daysOfWeekMask = daysOfWeekMask,
            triggerMinuteOfDay = triggerMinuteOfDay,
            now = nowProvider(),
        )
        feedbackBus.emit("Routine updated")
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not update routine")
    }

    suspend fun setRoutineActive(ruleId: String, isActive: Boolean): Result<Unit> = runCatching {
        routineRepository.setRoutineActive(ruleId = ruleId, isActive = isActive, now = nowProvider())
        feedbackBus.emit(if (isActive) "Routine resumed" else "Routine paused")
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not update routine")
    }

    suspend fun deleteRoutine(ruleId: String): Result<Unit> = runCatching {
        routineRepository.deleteRoutine(ruleId)
        feedbackBus.emit("Routine deleted")
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not delete routine")
    }

    suspend fun confirmOccurrence(
        occurrenceId: String,
        actualAmountCentavos: Long,
        walletId: String,
        noteOverride: String? = null,
    ): Result<String> = runCatching {
        val currentState = uiState.value
        val item = currentState.pendingOccurrences.firstOrNull { it.occurrence.id == occurrenceId }
        val walletName = currentState.wallets.firstOrNull { it.wallet.id == walletId }?.wallet?.name
            ?: item?.defaultWalletName
            ?: "Wallet"
        val nowMillis = nowProvider().toInstant().toEpochMilli()

        val txnId = routineRepository.confirmOccurrence(
            occurrenceId = occurrenceId,
            actualAmountCentavos = actualAmountCentavos,
            walletId = walletId,
            noteOverride = noteOverride,
            nowMillis = nowMillis,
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
                subtitle = "${item?.categoryName ?: "Routine"} · $walletName",
                amountText = amountText,
                isPositive = isIncome,
            ),
        )
        txnId
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not confirm routine")
    }

    suspend fun confirmAllPending(): Result<Unit> = runCatching {
        val fallbackWalletId = uiState.value.defaultWalletId
        val result = routineRepository.confirmAllPending(
            fallbackWalletId = fallbackWalletId,
            nowMillis = nowProvider().toInstant().toEpochMilli(),
            zoneId = zoneId,
        )
        val message = when {
            result.confirmedCount == 0 && result.skippedDueToMissingWalletCount > 0 ->
                "Select a wallet first to confirm pending routines"
            result.confirmedCount == 0 && result.failedCount > 0 ->
                "Could not confirm pending routines"
            result.failedCount > 0 || result.skippedDueToMissingWalletCount > 0 ->
                "Confirmed ${result.confirmedCount} routine(s); some need review"
            else ->
                "Confirmed ${result.confirmedCount} ${if (result.confirmedCount == 1) "routine" else "routines"}"
        }
        feedbackBus.emit(message)
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not confirm routines")
    }

    suspend fun skipOccurrence(occurrenceId: String): Result<Unit> = runCatching {
        routineRepository.skipOccurrence(occurrenceId)
        feedbackBus.emit("Routine skipped")
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not skip routine")
    }

    suspend fun skipOlderPending(): Result<Unit> = runCatching {
        val skipped = routineRepository.skipOlderPending(dayAnchor.value)
        if (skipped > 0) {
            feedbackBus.emit("Skipped $skipped missed ${if (skipped == 1) "check-in" else "check-ins"}")
        }
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not skip old check-ins")
    }

    fun dismissSuggestion(signature: String) {
        settingsRepository.dismissRoutineSuggestion(signature)
        feedbackBus.tryEmit("Suggestion dismissed")
    }
}
