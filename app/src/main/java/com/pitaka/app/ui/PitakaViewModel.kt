package com.pitaka.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.dao.RecentTransactionRow
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.model.CategoryDirection
import com.pitaka.app.data.local.model.WalletKind
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.preferences.ThemeMode
import com.pitaka.app.data.repository.LedgerRepository
import com.pitaka.app.domain.LedgerOverview
import com.pitaka.app.domain.Money
import com.pitaka.app.domain.MonthlySummary
import com.pitaka.app.domain.WalletWithBalance
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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

sealed interface PitakaEvent {
    data class ShowMessage(
        val message: String,
        val undoAction: UndoAction? = null,
    ) : PitakaEvent
}

sealed interface UndoAction {
    data class DeleteTransaction(val transactionId: String) : UndoAction
    data class DeleteTransferGroup(val transferGroupId: String) : UndoAction
}

class PitakaViewModel(
    private val repository: LedgerRepository,
    private val preferences: PitakaPreferences,
    private val currentMonth: YearMonth = YearMonth.now(),
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    private val _events = Channel<PitakaEvent>(Channel.BUFFERED)
    val events: Flow<PitakaEvent> = _events.receiveAsFlow()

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
        preferences.themeMode,
        preferences.lastUsedWalletId,
    ) { core, themeMode, lastWalletId ->
        PitakaUiState(
            currentMonth = currentMonth,
            overview = core.overview,
            wallets = core.wallets,
            expenseCategories = core.expenseCategories,
            incomeCategories = core.incomeCategories,
            recentTransactions = core.recentTransactions,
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
        _events.send(
            PitakaEvent.ShowMessage(
                message = "Saved expense ${Money.formatPhp(amountCentavos)}",
                undoAction = UndoAction.DeleteTransaction(id),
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
        _events.send(
            PitakaEvent.ShowMessage(
                message = "Saved income ${Money.formatPhp(amountCentavos)}",
                undoAction = UndoAction.DeleteTransaction(id),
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
        _events.send(
            PitakaEvent.ShowMessage(
                message = "Transferred ${Money.formatPhp(amountCentavos)}$feeSuffix",
                undoAction = UndoAction.DeleteTransferGroup(groupId),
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
