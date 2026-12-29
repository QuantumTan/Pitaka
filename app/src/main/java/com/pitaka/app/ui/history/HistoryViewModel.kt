package com.pitaka.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.LabelRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.suspendRunCatching
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryFilter
import com.pitaka.app.domain.model.HistoryTypeFilter
import com.pitaka.app.domain.model.Label
import com.pitaka.app.domain.model.LabelWithCount
import com.pitaka.app.domain.model.LedgerPeriodMode
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.TransactionRecord
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.usecase.ObserveHistoryUseCase
import com.pitaka.app.domain.usecase.UndoAction
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class HistoryViewModel(
    @Suppress("UNUSED_PARAMETER")
    observeHistory: ObserveHistoryUseCase? = null,
    private val transactionRepository: TransactionRepository,
    walletRepository: WalletRepository,
    private val feedbackBus: UiFeedbackBus,
    initialMonth: YearMonth = YearMonth.now(),
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val labelRepository: LabelRepository? = null,
    private val queryDebounceMs: Long = 150L,
    private val workDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val selectedMonth = MutableStateFlow(initialMonth)
    private val filter = MutableStateFlow(HistoryFilter())

    private data class LookupData(
        val wallets: List<com.pitaka.app.domain.model.WalletWithBalance>,
        val expCats: List<com.pitaka.app.domain.model.Category>,
        val incCats: List<com.pitaka.app.domain.model.Category>,
        val labels: List<LabelWithCount>,
    )

    private data class RawMonthData(
        val month: YearMonth,
        val summary: MonthlySummary,
        val rawRecords: List<TransactionRecord>,
        val labelsByTxId: Map<String, List<Label>>,
    )

    private val lookupFlow = combine(
        walletRepository.observeWalletBalances(),
        walletRepository.observeCategories(CategoryDirection.EXPENSE),
        walletRepository.observeCategories(CategoryDirection.INCOME),
        labelRepository?.observeLabelsWithCount() ?: flowOf(emptyList()),
    ) { wallets, expCats, incCats, labels ->
        LookupData(wallets, expCats.filterNot { it.isSystem }, incCats, labels)
    }

    private val txLabelsFlow = labelRepository?.observeLabelsByTransactionId() ?: flowOf(emptyMap())

    private val rawMonthDataFlow = combine(
        selectedMonth,
        filter.map { it.searchAllMonths }.distinctUntilChanged(),
    ) { month, searchAllMonths -> month to searchAllMonths }
        .distinctUntilChanged()
        .flatMapLatest { (month, searchAllMonths) ->
            val recordsFlow = if (searchAllMonths) {
                transactionRepository.observeAllTransactions()
            } else {
                transactionRepository.observeTransactionsInMonth(month, zoneId)
            }
            combine(
                transactionRepository.observeMonthlySummary(month, zoneId),
                recordsFlow,
                txLabelsFlow,
            ) { summary, rawRecords, labelsByTxId ->
                RawMonthData(
                    month = month,
                    summary = summary,
                    rawRecords = rawRecords,
                    labelsByTxId = labelsByTxId,
                )
            }
        }

    private val debouncedQueryFlow = filter
        .map { it.query }
        .distinctUntilChanged()
        .debounce { query ->
            if (queryDebounceMs <= 0L || query.isBlank()) 0L else queryDebounceMs
        }

    private val effectiveFilterFlow = combine(
        filter.map { it.copy(query = "") }.distinctUntilChanged(),
        debouncedQueryFlow,
    ) { nonQueryFilter, debouncedQuery ->
        nonQueryFilter.copy(query = debouncedQuery)
    }.distinctUntilChanged()

    private val monthDataFlow = combine(
        rawMonthDataFlow,
        effectiveFilterFlow,
    ) { rawData, effectiveFilter ->
        val entries = ObserveHistoryUseCase.transformAndFilter(
            rows = rawData.rawRecords,
            filter = effectiveFilter,
            zoneId = zoneId,
            labelsByTransactionId = rawData.labelsByTxId,
        )
        val dateGroups = buildHistoryDateGroups(entries, zoneId)
        MonthSnapshot(rawData.month, rawData.summary, entries, dateGroups)
    }

    private val archivedEntriesFlow = combine(
        transactionRepository.observeArchivedTransactions(),
        txLabelsFlow,
    ) { rawRecords, labelsByTxId ->
        ObserveHistoryUseCase.transformAndFilter(
            rows = rawRecords,
            filter = HistoryFilter(),
            zoneId = zoneId,
            labelsByTransactionId = labelsByTxId,
        )
    }

    private val archivedCountFlow = archivedEntriesFlow
        .map { it.size }
        .distinctUntilChanged()

    val uiState: StateFlow<HistoryUiState> = combine(
        monthDataFlow,
        filter,
        lookupFlow,
        archivedCountFlow,
    ) { snapshot, currentFilter, lookup, archivedCount ->
        HistoryUiState(
            selectedMonth = snapshot.month,
            filter = currentFilter,
            monthlySummary = snapshot.summary,
            dailySpend = emptyList(),
            entries = snapshot.entries,
            dateGroups = snapshot.dateGroups,
            wallets = lookup.wallets,
            expenseCategories = lookup.expCats,
            incomeCategories = lookup.incCats,
            labels = lookup.labels,
            archivedCount = archivedCount,
            isLoading = false,
        )
    }
        .distinctUntilChanged()
        .flowOn(workDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HistoryUiState(selectedMonth = initialMonth, isLoading = true),
        )

    val archivedUiState: StateFlow<ArchivedEntriesUiState> = combine(
        archivedEntriesFlow,
        lookupFlow,
    ) { archivedEntries, lookup ->
        ArchivedEntriesUiState(
            entries = archivedEntries,
            dateGroups = buildHistoryDateGroups(archivedEntries, zoneId),
            expenseCategories = lookup.expCats,
            incomeCategories = lookup.incCats,
            isLoading = false,
        )
    }
        .distinctUntilChanged()
        .flowOn(workDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ArchivedEntriesUiState(isLoading = true),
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

    fun selectMonthAndWallet(month: YearMonth, walletId: String) {
        selectedMonth.value = month
        filter.value = HistoryFilter(walletId = walletId)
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

    fun setLabelFilter(labelId: String?) {
        val current = filter.value.labelId
        filter.value = filter.value.copy(
            labelId = if (current == labelId) null else labelId,
        )
    }

    fun setPeriodMode(mode: LedgerPeriodMode) {
        filter.value = filter.value.copy(
            periodMode = mode,
            searchAllMonths = if (mode != LedgerPeriodMode.FULL_MONTH) false else filter.value.searchAllMonths,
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
    ): Result<Unit> = suspendRunCatching {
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
    ): Result<Unit> = suspendRunCatching {
        transactionRepository.updateReceiptFileName(transactionId, receiptFileName)
        feedbackBus.emit(if (receiptFileName != null) "Receipt attached" else "Receipt removed")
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

    suspend fun updateTransferGroup(
        transferGroupId: String,
        amountCentavos: Long,
        feeCentavos: Long,
        note: String,
        occurredAtMillis: Long,
    ): Result<Unit> = suspendRunCatching {
        transactionRepository.updateTransferGroup(
            transferGroupId = transferGroupId,
            amountCentavos = amountCentavos,
            feeCentavos = feeCentavos,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        feedbackBus.emit("Transfer updated")
    }

    suspend fun deleteTransferGroup(transferGroupId: String): Result<Unit> = suspendRunCatching {
        val legId = transactionRepository.observeTransactionsInMonth(selectedMonth.value, zoneId)
            .first()
            .firstOrNull { it.transferGroupId == transferGroupId }
            ?.id
            ?: transactionRepository.observeAllTransactions()
                .first()
                .firstOrNull { it.transferGroupId == transferGroupId }
                ?.id
        if (legId != null) {
            val result = transactionRepository.deleteTransactionWithUndo(legId)
            feedbackBus.emit(
                message = "Transfer deleted",
                undoAction = result.undoSnapshotId?.let { UndoAction.RestoreDeletedEntry(it) },
            )
        } else {
            transactionRepository.deleteTransferGroup(transferGroupId)
            feedbackBus.emit("Transfer deleted")
        }
    }.onFailure { err ->
        feedbackBus.emit(err.message ?: "Could not delete transfer")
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

    suspend fun archiveTransferGroup(transferGroupId: String): Result<Unit> = suspendRunCatching {
        val archived = transactionRepository.archiveTransferGroup(transferGroupId)
        if (archived) {
            feedbackBus.emit(
                message = "Transfer archived",
                undoAction = UndoAction.RestoreArchivedTransferGroup(transferGroupId),
            )
        }
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not archive transfer")
    }

    suspend fun restoreArchivedTransaction(transactionId: String): Result<Unit> = suspendRunCatching {
        val restored = transactionRepository.restoreArchivedTransaction(transactionId)
        if (restored) {
            feedbackBus.emit("Entry restored")
        }
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not restore entry")
    }

    suspend fun restoreArchivedTransferGroup(transferGroupId: String): Result<Unit> = suspendRunCatching {
        val restored = transactionRepository.restoreArchivedTransferGroup(transferGroupId)
        if (restored) {
            feedbackBus.emit("Transfer restored")
        }
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not restore transfer")
    }

    suspend fun permanentlyDeleteArchivedTransaction(transactionId: String): Result<Unit> = suspendRunCatching {
        val deleted = transactionRepository.permanentlyDeleteArchivedTransaction(transactionId)
        if (deleted) {
            feedbackBus.emit("Entry permanently deleted")
        }
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not permanently delete entry")
    }

    suspend fun permanentlyDeleteArchivedTransferGroup(transferGroupId: String): Result<Unit> = suspendRunCatching {
        val deleted = transactionRepository.permanentlyDeleteArchivedTransferGroup(transferGroupId)
        if (deleted) {
            feedbackBus.emit("Transfer permanently deleted")
        }
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not permanently delete transfer")
    }

    suspend fun permanentlyDeleteAllArchived(): Result<Unit> = suspendRunCatching {
        val count = transactionRepository.permanentlyDeleteAllArchived()
        if (count > 0) {
            val label = if (count == 1) "Deleted 1 archived entry" else "Deleted $count archived entries"
            feedbackBus.emit(label)
        }
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not clear archived entries")
    }

    private data class MonthSnapshot(
        val month: YearMonth,
        val summary: MonthlySummary,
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
            when (entry) {
                is HistoryEntry.Single -> {
                    when (entry.type) {
                        TransactionType.INCOME -> dayNet += entry.amountCentavos
                        TransactionType.EXPENSE -> dayNet -= entry.amountCentavos
                        else -> Unit
                    }
                }
                is HistoryEntry.Transfer -> {
                    dayNet -= entry.feeCentavos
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
