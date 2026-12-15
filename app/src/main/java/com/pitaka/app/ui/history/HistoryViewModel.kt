package com.pitaka.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.HistoryFilter
import com.pitaka.app.domain.model.HistoryTypeFilter
import com.pitaka.app.domain.usecase.ObserveHistoryUseCase
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val observeHistory: ObserveHistoryUseCase,
    private val transactionRepository: TransactionRepository,
    walletRepository: WalletRepository,
    private val feedbackBus: UiFeedbackBus,
    initialMonth: YearMonth = YearMonth.now(),
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    private val selectedMonth = MutableStateFlow(initialMonth)
    private val filter = MutableStateFlow(HistoryFilter())

    private val lookupFlow = combine(
        walletRepository.observeWalletBalances(),
        walletRepository.observeCategories(CategoryDirection.EXPENSE),
        walletRepository.observeCategories(CategoryDirection.INCOME),
    ) { wallets, expCats, incCats ->
        Triple(wallets, expCats.filterNot { it.isSystem }, incCats)
    }

    private val monthDataFlow = combine(
        selectedMonth,
        filter,
    ) { month, currentFilter -> month to currentFilter }
        .flatMapLatest { (month, currentFilter) ->
            combine(
                transactionRepository.observeMonthlySummary(month, zoneId),
                observeHistory(month, currentFilter, zoneId),
            ) { summary, entries ->
                MonthSnapshot(month, currentFilter, summary, entries)
            }
        }

    val uiState: StateFlow<HistoryUiState> = combine(
        monthDataFlow,
        lookupFlow,
    ) { snapshot, (wallets, expCats, incCats) ->
        HistoryUiState(
            selectedMonth = snapshot.month,
            filter = snapshot.filter,
            monthlySummary = snapshot.summary,
            entries = snapshot.entries,
            wallets = wallets,
            expenseCategories = expCats,
            incomeCategories = incCats,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState(selectedMonth = initialMonth),
    )

    fun previousMonth() {
        selectedMonth.value = selectedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        selectedMonth.value = selectedMonth.value.plusMonths(1)
    }

    fun setQuery(query: String) {
        filter.value = filter.value.copy(query = query)
    }

    fun setTypeFilter(type: HistoryTypeFilter) {
        filter.value = filter.value.copy(type = type)
    }

    fun setWalletFilter(walletId: String?) {
        filter.value = filter.value.copy(walletId = walletId)
    }

    fun toggleCategoryFilter(categoryId: String) {
        val current = filter.value.categoryId
        filter.value = filter.value.copy(
            categoryId = if (current == categoryId) null else categoryId,
        )
    }

    fun clearFilters() {
        filter.value = HistoryFilter()
    }

    suspend fun updateTransaction(
        transactionId: String,
        amountCentavos: Long,
        walletId: String,
        categoryId: String?,
        note: String,
        occurredAtMillis: Long,
    ): Result<Unit> = runCatching {
        transactionRepository.updateTransaction(
            transactionId = transactionId,
            amountCentavos = amountCentavos,
            walletId = walletId,
            categoryId = categoryId,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        feedbackBus.emit("Entry updated")
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> = runCatching {
        transactionRepository.deleteTransaction(transactionId)
        feedbackBus.emit("Entry deleted")
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not delete entry")
    }

    suspend fun updateTransferGroup(
        transferGroupId: String,
        amountCentavos: Long,
        feeCentavos: Long,
        note: String,
        occurredAtMillis: Long,
    ): Result<Unit> = runCatching {
        transactionRepository.updateTransferGroup(
            transferGroupId = transferGroupId,
            amountCentavos = amountCentavos,
            feeCentavos = feeCentavos,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        feedbackBus.emit("Transfer updated")
    }

    suspend fun deleteTransferGroup(transferGroupId: String): Result<Unit> = runCatching {
        transactionRepository.deleteTransferGroup(transferGroupId)
        feedbackBus.emit("Transfer deleted")
    }.onFailure { err ->
        feedbackBus.emit(err.message ?: "Could not delete transfer")
    }

    private data class MonthSnapshot(
        val month: YearMonth,
        val filter: HistoryFilter,
        val summary: com.pitaka.app.domain.model.MonthlySummary,
        val entries: List<com.pitaka.app.domain.model.HistoryEntry>,
    )
}
