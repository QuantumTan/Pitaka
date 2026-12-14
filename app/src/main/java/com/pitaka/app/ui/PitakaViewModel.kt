package com.pitaka.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.dao.RecentTransactionRow
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.model.CategoryDirection
import com.pitaka.app.data.local.model.GoalAllocationDirection
import com.pitaka.app.data.local.model.WalletKind
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.preferences.ThemeMode
import com.pitaka.app.data.repository.LedgerRepository
import com.pitaka.app.domain.HistoryEntry
import com.pitaka.app.domain.HistoryFilter
import com.pitaka.app.domain.HistoryTypeFilter
import com.pitaka.app.domain.LedgerOverview
import com.pitaka.app.domain.Money
import com.pitaka.app.domain.MonthlySummary
import com.pitaka.app.domain.SavingsOverview
import com.pitaka.app.domain.WalletWithBalance
import com.pitaka.app.ui.components.PrintedReceiptSlip
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import java.time.ZoneId

data class PitakaUiState(
    val currentMonth: YearMonth = YearMonth.now(),
    val overview: LedgerOverview = LedgerOverview(
        totalMoneyCentavos = 0L,
        everydayTotalCentavos = 0L,
        totalSavingsCentavos = 0L,
        monthlySummary = MonthlySummary(0L, 0L, emptyList()),
    ),
    val wallets: List<WalletWithBalance> = emptyList(),
    val expenseCategories: List<CategoryEntity> = emptyList(),
    val incomeCategories: List<CategoryEntity> = emptyList(),
    val recentTransactions: List<RecentTransactionRow> = emptyList(),
    val savingsOverview: SavingsOverview = SavingsOverview(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val lastUsedWalletId: String? = null,
) {
    val everydayWallets: List<WalletWithBalance>
        get() = wallets.filter { it.wallet.kind != WalletKind.SAVINGS }

    val savingsWallets: List<WalletWithBalance>
        get() = wallets.filter { it.wallet.kind == WalletKind.SAVINGS }

    val isFirstTimeEmpty: Boolean
        get() = overview.totalMoneyCentavos == 0L && recentTransactions.isEmpty()

    val defaultQuickAddWalletId: String?
        get() = lastUsedWalletId?.takeIf { id -> wallets.any { it.wallet.id == id } }
            ?: wallets.firstOrNull { it.wallet.id == StarterDataSeeder.WALLET_CASH_ID }?.wallet?.id
            ?: everydayWallets.firstOrNull()?.wallet?.id
            ?: wallets.firstOrNull()?.wallet?.id
}

data class HistoryUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val filter: HistoryFilter = HistoryFilter(),
    val monthlySummary: MonthlySummary = MonthlySummary(0L, 0L, emptyList()),
    val entries: List<HistoryEntry> = emptyList(),
)

sealed interface PitakaEvent {
    data class ShowMessage(
        val message: String,
        val undoAction: UndoAction? = null,
        val receiptSlip: PrintedReceiptSlip? = null,
    ) : PitakaEvent
}

sealed interface UndoAction {
    data class DeleteTransaction(val transactionId: String) : UndoAction
    data class DeleteTransferGroup(val transferGroupId: String) : UndoAction
}

@OptIn(ExperimentalCoroutinesApi::class)
class PitakaViewModel(
    private val repository: LedgerRepository,
    private val preferences: PitakaPreferences,
    private val currentMonth: YearMonth = YearMonth.now(),
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    private val _events = Channel<PitakaEvent>(Channel.BUFFERED)
    val events: Flow<PitakaEvent> = _events.receiveAsFlow()

    private val selectedHistoryMonth = MutableStateFlow(currentMonth)
    private val historyFilter = MutableStateFlow(HistoryFilter())

    val historyUiState: StateFlow<HistoryUiState> = combine(
        selectedHistoryMonth,
        historyFilter,
    ) { month, filter -> month to filter }
        .flatMapLatest { (month, filter) ->
            combine(
                repository.observeMonthlySummary(month, zoneId),
                repository.observeHistoryEntries(month, filter, zoneId),
            ) { summary, entries ->
                HistoryUiState(
                    selectedMonth = month,
                    filter = filter,
                    monthlySummary = summary,
                    entries = entries,
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HistoryUiState(selectedMonth = currentMonth),
        )

    private val coreDataFlow = combine(
        repository.observeLedgerOverview(currentMonth, zoneId),
        repository.observeWalletBalances(),
        repository.observeCategories(CategoryDirection.EXPENSE),
        repository.observeCategories(CategoryDirection.INCOME),
        repository.observeRecentTransactions(limit = 12),
    ) { overview, wallets, expCats, incCats, recent ->
        CoreSnapshot(
            overview = overview,
            wallets = wallets,
            expenseCategories = expCats.filterNot { it.isSystem },
            incomeCategories = incCats,
            recentTransactions = recent,
        )
    }

    val uiState: StateFlow<PitakaUiState> = combine(
        coreDataFlow,
        repository.observeSavingsOverview(currentMonth, zoneId),
        preferences.themeMode,
        preferences.lastUsedWalletId,
    ) { core, savingsOverview, themeMode, lastWalletId ->
        PitakaUiState(
            currentMonth = currentMonth,
            overview = core.overview,
            wallets = core.wallets,
            expenseCategories = core.expenseCategories,
            incomeCategories = core.incomeCategories,
            recentTransactions = core.recentTransactions,
            savingsOverview = savingsOverview,
            themeMode = themeMode,
            lastUsedWalletId = lastWalletId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PitakaUiState(currentMonth = currentMonth),
    )

    fun setThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
    }

    fun previousHistoryMonth() {
        selectedHistoryMonth.value = selectedHistoryMonth.value.minusMonths(1)
    }

    fun nextHistoryMonth() {
        selectedHistoryMonth.value = selectedHistoryMonth.value.plusMonths(1)
    }

    fun setHistoryQuery(query: String) {
        historyFilter.value = historyFilter.value.copy(query = query)
    }

    fun setHistoryTypeFilter(type: HistoryTypeFilter) {
        historyFilter.value = historyFilter.value.copy(type = type)
    }

    fun setHistoryWalletFilter(walletId: String?) {
        historyFilter.value = historyFilter.value.copy(walletId = walletId)
    }

    fun toggleHistoryCategoryFilter(categoryId: String) {
        val current = historyFilter.value.categoryId
        historyFilter.value = historyFilter.value.copy(
            categoryId = if (current == categoryId) null else categoryId,
        )
    }

    fun clearHistoryFilters() {
        historyFilter.value = HistoryFilter()
    }

    suspend fun updateTransaction(
        transactionId: String,
        amountCentavos: Long,
        walletId: String,
        categoryId: String?,
        note: String,
        occurredAtMillis: Long,
    ): Result<Unit> = runCatching {
        repository.updateTransaction(
            transactionId = transactionId,
            amountCentavos = amountCentavos,
            walletId = walletId,
            categoryId = categoryId,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        _events.send(PitakaEvent.ShowMessage("Entry updated"))
    }

    suspend fun updateTransferGroup(
        transferGroupId: String,
        amountCentavos: Long,
        feeCentavos: Long,
        note: String,
        occurredAtMillis: Long,
    ): Result<Unit> = runCatching {
        repository.updateTransferGroup(
            transferGroupId = transferGroupId,
            amountCentavos = amountCentavos,
            feeCentavos = feeCentavos,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        _events.send(PitakaEvent.ShowMessage("Transfer updated"))
    }

    suspend fun deleteTransferGroup(transferGroupId: String): Result<Unit> = runCatching {
        repository.deleteTransferGroup(transferGroupId)
        _events.send(PitakaEvent.ShowMessage("Transfer deleted"))
    }.onFailure { err ->
        _events.send(PitakaEvent.ShowMessage(err.message ?: "Could not delete transfer"))
    }

    suspend fun saveExpense(
        walletId: String,
        categoryId: String,
        amountCentavos: Long,
        note: String,
        occurredAtMillis: Long,
    ): Result<Unit> = runCatching {
        val id = repository.recordExpense(
            walletId = walletId,
            categoryId = categoryId,
            amountCentavos = amountCentavos,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        preferences.setLastUsedWalletId(walletId)
        val catName = uiState.value.expenseCategories.firstOrNull { it.id == categoryId }?.name ?: "Expense"
        val walletName = uiState.value.wallets.firstOrNull { it.wallet.id == walletId }?.wallet?.name ?: "Wallet"
        val formatted = Money.formatPhp(-amountCentavos)
        _events.send(
            PitakaEvent.ShowMessage(
                message = "Saved expense ${Money.formatPhp(amountCentavos)}",
                undoAction = UndoAction.DeleteTransaction(id),
                receiptSlip = PrintedReceiptSlip(
                    id = System.nanoTime(),
                    title = catName,
                    subtitle = if (note.isNotBlank()) "$walletName · ${note.trim()}" else walletName,
                    amountText = formatted,
                    isPositive = false,
                ),
            ),
        )
    }

    suspend fun saveIncome(
        walletId: String,
        categoryId: String,
        amountCentavos: Long,
        note: String,
        occurredAtMillis: Long,
    ): Result<Unit> = runCatching {
        val id = repository.recordIncome(
            walletId = walletId,
            categoryId = categoryId,
            amountCentavos = amountCentavos,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        preferences.setLastUsedWalletId(walletId)
        val catName = uiState.value.incomeCategories.firstOrNull { it.id == categoryId }?.name ?: "Income"
        val walletName = uiState.value.wallets.firstOrNull { it.wallet.id == walletId }?.wallet?.name ?: "Wallet"
        val formatted = Money.formatPhp(amountCentavos, showSign = true)
        _events.send(
            PitakaEvent.ShowMessage(
                message = "Saved income ${Money.formatPhp(amountCentavos)}",
                undoAction = UndoAction.DeleteTransaction(id),
                receiptSlip = PrintedReceiptSlip(
                    id = System.nanoTime(),
                    title = catName,
                    subtitle = if (note.isNotBlank()) "$walletName · ${note.trim()}" else walletName,
                    amountText = formatted,
                    isPositive = true,
                ),
            ),
        )
    }

    suspend fun saveTransfer(
        fromWalletId: String,
        toWalletId: String,
        amountCentavos: Long,
        feeCentavos: Long,
        note: String,
        occurredAtMillis: Long,
    ): Result<Unit> = runCatching {
        val groupId = repository.recordTransfer(
            fromWalletId = fromWalletId,
            toWalletId = toWalletId,
            amountCentavos = amountCentavos,
            feeCentavos = feeCentavos,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        val feeSuffix = if (feeCentavos > 0L) " (+${Money.formatPhp(feeCentavos)} fee)" else ""
        val fromName = uiState.value.wallets.firstOrNull { it.wallet.id == fromWalletId }?.wallet?.name ?: "From"
        val toName = uiState.value.wallets.firstOrNull { it.wallet.id == toWalletId }?.wallet?.name ?: "To"
        _events.send(
            PitakaEvent.ShowMessage(
                message = "Transferred ${Money.formatPhp(amountCentavos)}$feeSuffix",
                undoAction = UndoAction.DeleteTransferGroup(groupId),
                receiptSlip = PrintedReceiptSlip(
                    id = System.nanoTime(),
                    title = "Transfer",
                    subtitle = "$fromName -> $toName$feeSuffix",
                    amountText = Money.formatPhp(amountCentavos),
                    isPositive = false,
                ),
            ),
        )
    }

    suspend fun performUndo(action: UndoAction): Result<Unit> = runCatching {
        when (action) {
            is UndoAction.DeleteTransaction -> repository.deleteTransaction(action.transactionId)
            is UndoAction.DeleteTransferGroup -> repository.deleteTransferGroup(action.transferGroupId)
        }
        _events.send(PitakaEvent.ShowMessage("Undone"))
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> = runCatching {
        repository.deleteTransaction(transactionId)
        _events.send(PitakaEvent.ShowMessage("Entry deleted"))
    }.onFailure { error ->
        _events.send(PitakaEvent.ShowMessage(error.message ?: "Could not delete entry"))
    }

    suspend fun createWallet(
        name: String,
        kind: WalletKind,
        openingBalanceCentavos: Long,
    ): Result<Unit> = runCatching {
        repository.createWallet(
            name = name,
            kind = kind,
            openingBalanceCentavos = openingBalanceCentavos,
        )
        _events.send(PitakaEvent.ShowMessage("Added wallet ${name.trim()}"))
    }

    suspend fun updateOpeningBalance(
        walletId: String,
        openingBalanceCentavos: Long,
    ): Result<Unit> = runCatching {
        repository.updateWalletOpeningBalance(walletId, openingBalanceCentavos)
        _events.send(PitakaEvent.ShowMessage("Opening balance updated"))
    }

    suspend fun saveOpeningBalancesBatch(
        balancesByWalletId: Map<String, Long>,
    ): Result<Unit> = runCatching {
        balancesByWalletId.forEach { (walletId, centavos) ->
            repository.updateWalletOpeningBalance(walletId, centavos)
        }
        _events.send(PitakaEvent.ShowMessage("Starting balances saved"))
    }

    suspend fun adjustWalletBalance(
        walletId: String,
        actualBalanceCentavos: Long,
        note: String,
        occurredAtMillis: Long,
    ): Result<Unit> = runCatching {
        val adjustmentId = repository.recordBalanceAdjustment(
            walletId = walletId,
            actualBalanceCentavos = actualBalanceCentavos,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        if (adjustmentId != null) {
            _events.send(
                PitakaEvent.ShowMessage(
                    message = "Balance adjusted to ${Money.formatPhp(actualBalanceCentavos)}",
                    undoAction = UndoAction.DeleteTransaction(adjustmentId),
                ),
            )
        } else {
            _events.send(PitakaEvent.ShowMessage("Balance already matches"))
        }
    }

    suspend fun createSavingsGoal(
        walletId: String,
        name: String,
        targetCentavos: Long?,
        deadlineEpochDay: Long?,
    ): Result<Unit> = runCatching {
        repository.createSavingsGoal(
            walletId = walletId,
            name = name,
            targetCentavos = targetCentavos,
            deadlineEpochDay = deadlineEpochDay,
        )
        _events.send(PitakaEvent.ShowMessage("Created goal ${name.trim()}"))
    }

    suspend fun updateSavingsGoal(
        goalId: String,
        name: String,
        targetCentavos: Long?,
        deadlineEpochDay: Long?,
    ): Result<Unit> = runCatching {
        repository.updateSavingsGoal(
            goalId = goalId,
            name = name,
            targetCentavos = targetCentavos,
            deadlineEpochDay = deadlineEpochDay,
        )
        _events.send(PitakaEvent.ShowMessage("Updated goal ${name.trim()}"))
    }

    suspend fun deleteSavingsGoal(
        goalId: String,
        goalName: String,
    ): Result<Unit> = runCatching {
        repository.deleteSavingsGoal(goalId)
        _events.send(PitakaEvent.ShowMessage("Deleted $goalName. Balance returned to unallocated savings."))
    }

    suspend fun allocateWithinSavings(
        goalId: String,
        amountCentavos: Long,
        direction: GoalAllocationDirection,
        note: String,
        occurredAtMillis: Long = System.currentTimeMillis(),
    ): Result<Unit> = runCatching {
        repository.allocateWithinSavings(
            goalId = goalId,
            amountCentavos = amountCentavos,
            direction = direction,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        val verb = if (direction == GoalAllocationDirection.ALLOCATE) "Set aside" else "Released"
        _events.send(PitakaEvent.ShowMessage("$verb ${Money.formatPhp(amountCentavos)}"))
    }

    suspend fun transferForSavingsGoal(
        fromWalletId: String,
        toWalletId: String,
        amountCentavos: Long,
        feeCentavos: Long,
        note: String,
        targetGoalId: String? = null,
        sourceGoalId: String? = null,
        occurredAtMillis: Long = System.currentTimeMillis(),
    ): Result<Unit> = runCatching {
        val groupId = repository.recordTransfer(
            fromWalletId = fromWalletId,
            toWalletId = toWalletId,
            amountCentavos = amountCentavos,
            feeCentavos = feeCentavos,
            note = note,
            occurredAtMillis = occurredAtMillis,
            targetGoalId = targetGoalId,
            sourceGoalId = sourceGoalId,
        )
        val feeSuffix = if (feeCentavos > 0L) " (+${Money.formatPhp(feeCentavos)} fee)" else ""
        val label = if (sourceGoalId != null) "Withdrew" else "Added"
        val fromName = uiState.value.wallets.firstOrNull { it.wallet.id == fromWalletId }?.wallet?.name ?: "From"
        val toName = uiState.value.wallets.firstOrNull { it.wallet.id == toWalletId }?.wallet?.name ?: "To"
        _events.send(
            PitakaEvent.ShowMessage(
                message = "$label ${Money.formatPhp(amountCentavos)}$feeSuffix",
                undoAction = UndoAction.DeleteTransferGroup(groupId),
                receiptSlip = PrintedReceiptSlip(
                    id = System.nanoTime(),
                    title = if (sourceGoalId != null) "Savings withdrawal" else "Savings deposit",
                    subtitle = "$fromName -> $toName$feeSuffix",
                    amountText = Money.formatPhp(amountCentavos),
                    isPositive = sourceGoalId == null,
                ),
            ),
        )
    }

    private data class CoreSnapshot(
        val overview: LedgerOverview,
        val wallets: List<WalletWithBalance>,
        val expenseCategories: List<CategoryEntity>,
        val incomeCategories: List<CategoryEntity>,
        val recentTransactions: List<RecentTransactionRow>,
    )

    companion object {
        fun factory(
            repository: LedgerRepository,
            preferences: PitakaPreferences,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PitakaViewModel(repository = repository, preferences = preferences) as T
            }
        }
    }
}
