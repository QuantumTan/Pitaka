package com.pitaka.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryFilter
import com.pitaka.app.domain.model.HistoryTypeFilter
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.usecase.ObserveHistoryUseCase
import com.pitaka.app.domain.usecase.ObserveInsightsUseCase
import com.pitaka.app.domain.usecase.UndoAction
import com.pitaka.app.ui.app.UiFeedbackBus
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
import java.time.Instant
import java.time.LocalDate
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
            val recordsFlow = if (currentFilter.searchAllMonths) {
                transactionRepository.observeAllTransactions()
            } else {
                transactionRepository.observeTransactionsInMonth(month, zoneId)
            }
            combine(
                transactionRepository.observeMonthlySummary(month, zoneId),
                recordsFlow,
            ) { summary, rawRecords ->
                val entries = ObserveHistoryUseCase.transformAndFilter(rawRecords, currentFilter, zoneId)
                val dateGroups = buildHistoryDateGroups(entries, zoneId)
                val dailySpend = ObserveInsightsUseCase.computeDailySpendForMonth(
                    records = rawRecords,
                    yearMonth = month,
                    zoneId = zoneId,
                    walletId = currentFilter.walletId,
                )
                MonthSnapshot(month, currentFilter, summary, dailySpend, entries, dateGroups)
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
            dailySpend = snapshot.dailySpend,
            entries = snapshot.entries,
            dateGroups = snapshot.dateGroups,
            wallets = wallets,
            expenseCategories = expCats,
            incomeCategories = incCats,
            isLoading = false,
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HistoryUiState(selectedMonth = initialMonth, isLoading = true),
        )

    fun selectMonth(month: YearMonth) {
        selectedMonth.value = month
        if (filter.value.selectedEpochDay != null || filter.value.searchAllMonths) {
            filter.value = filter.value.copy(selectedEpochDay = null, searchAllMonths = false)
        }
    }

    fun selectMonthAndCategory(month: YearMonth, categoryId: String?) {
        selectedMonth.value = month
        filter.value = HistoryFilter(categoryId = categoryId)
    }

    fun setSearchAllMonths(enabled: Boolean) {
        filter.value = filter.value.copy(
            searchAllMonths = enabled,
            selectedEpochDay = if (enabled) null else filter.value.selectedEpochDay,
        )
    }

    fun selectDay(epochDay: Long) {
        val date = LocalDate.ofEpochDay(epochDay)
        selectedMonth.value = YearMonth.from(date)
        filter.value = HistoryFilter(selectedEpochDay = epochDay)
    }

    fun previousMonth() {
        selectedMonth.value = selectedMonth.value.minusMonths(1)
        if (filter.value.selectedEpochDay != null) {
            filter.value = filter.value.copy(selectedEpochDay = null)
        }
    }

    fun nextMonth() {
        selectedMonth.value = selectedMonth.value.plusMonths(1)
        if (filter.value.selectedEpochDay != null) {
            filter.value = filter.value.copy(selectedEpochDay = null)
        }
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

    fun toggleDayFilter(epochDay: Long) {
        val current = filter.value.selectedEpochDay
        filter.value = filter.value.copy(
            selectedEpochDay = if (current == epochDay) null else epochDay,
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

    suspend fun updateTransactionReceipt(
        transactionId: String,
        receiptFileName: String?,
    ): Result<Unit> = runCatching {
        transactionRepository.updateReceiptFileName(transactionId, receiptFileName)
        feedbackBus.emit(if (receiptFileName != null) "Receipt attached" else "Receipt removed")
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> = runCatching {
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
        val dailySpend: List<DailySpendPoint>,
        val entries: List<HistoryEntry>,
        val dateGroups: List<HistoryDateGroup>,
    )
}

internal fun buildHistoryDateGroups(
    entries: List<HistoryEntry>,
    zoneId: ZoneId,
): List<HistoryDateGroup> {
    if (entries.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<LocalDate, MutableList<HistoryEntry>>()
    for (entry in entries) {
        val date = Instant.ofEpochMilli(entry.occurredAtMillis).atZone(zoneId).toLocalDate()
        grouped.getOrPut(date) { ArrayList() }.add(entry)
    }
    return grouped.entries.map { (date, dayEntries) ->
        var dayNet = 0L
        for (entry in dayEntries) {
            if (entry is HistoryEntry.Single) {
                when (entry.type) {
                    TransactionType.INCOME -> dayNet += entry.amountCentavos
                    TransactionType.EXPENSE -> dayNet -= entry.amountCentavos
                    else -> Unit
                }
            }
        }
        HistoryDateGroup(
            date = date,
            entries = dayEntries,
            dayNetCentavos = dayNet,
        )
    }
}
