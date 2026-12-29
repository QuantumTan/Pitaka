package com.pitaka.app.ui.dues

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.calculator.suspendRunCatching
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.ui.app.PrintedReceiptSlip
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class DuesViewModel(
    private val billRepository: BillRepository,
    private val debtRepository: DebtRepository,
    walletRepository: WalletRepository,
    settingsRepository: SettingsRepository,
    private val feedbackBus: UiFeedbackBus,
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    private val todayEpochDayAnchor = MutableStateFlow(todayEpochDay)
    private val inspectedDebtIds = MutableStateFlow<List<String>>(emptyList())

    private val inspectedDebtPaymentsFlow = inspectedDebtIds.flatMapLatest { debtIds ->
        if (debtIds.isEmpty()) {
            flowOf(emptyMap())
        } else {
            debtRepository.observePaymentsForDebts(debtIds)
        }
    }

    private val duesDataFlow = combine(
        billRepository.observeBillOccurrences(),
        debtRepository.observeDebtsWithBalances(),
        debtRepository.observePeople(),
    ) { bills, debts, people ->
        Triple(bills, debts, people)
    }

    private val lookupFlow = combine(
        walletRepository.observeWalletBalances(),
        walletRepository.observeCategories(CategoryDirection.EXPENSE),
        walletRepository.observeCategories(CategoryDirection.INCOME),
        settingsRepository.lastUsedWalletId,
    ) { wallets, expCats, incCats, lastWalletId ->
        DuesLookup(wallets, expCats.filterNot { it.isSystem }, incCats, lastWalletId)
    }

    val uiState: StateFlow<DuesUiState> = combine(
        duesDataFlow,
        lookupFlow,
        inspectedDebtPaymentsFlow,
        todayEpochDayAnchor,
    ) { (bills, debts, people), lookup, paymentsByDebtId, currentEpochDay ->
        val derived = computeDuesDerivedSnapshot(
            billOccurrences = bills,
            debts = debts,
            wallets = lookup.wallets,
            todayEpochDay = currentEpochDay,
        )
        DuesUiState(
            billOccurrences = bills,
            debts = debts,
            people = people,
            wallets = lookup.wallets,
            expenseCategories = lookup.expenseCategories,
            incomeCategories = lookup.incomeCategories,
            lastUsedWalletId = lookup.lastUsedWalletId,
            paymentsByDebtId = paymentsByDebtId,
            derived = derived,
            isLoading = false,
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DuesUiState(isLoading = true),
        )

    fun refreshDate(nowDate: LocalDate = LocalDate.now(zoneId)) {
        val epochDay = nowDate.toEpochDay()
        if (todayEpochDayAnchor.value != epochDay) {
            todayEpochDayAnchor.value = epochDay
        }
    }

    fun inspectDebtIds(debtIds: List<String>) {
        inspectedDebtIds.value = debtIds
    }

    suspend fun createBill(
        title: String,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        recurrence: BillRecurrence,
        dueEpochDay: Long,
        remindDaysBefore: Int,
        direction: PlannedFlowDirection = PlannedFlowDirection.EXPENSE,
    ): Result<Unit> = suspendRunCatching {
        billRepository.createBill(
            title = title,
            amountCentavos = amountCentavos,
            categoryId = categoryId,
            defaultWalletId = defaultWalletId,
            recurrence = recurrence,
            dueEpochDay = dueEpochDay,
            remindDaysBefore = remindDaysBefore,
            direction = direction,
        )
        val kindLabel = if (direction == PlannedFlowDirection.INCOME) "planned income" else "bill"
        feedbackBus.emit("Added $kindLabel ${title.trim()}")
    }

    private suspend fun isPlannedIncomeRule(ruleId: String): Boolean {
        val fromState = uiState.value.billOccurrences.firstOrNull { it.rule.id == ruleId }
        if (fromState != null) return fromState.rule.direction == PlannedFlowDirection.INCOME
        return billRepository.observeBillOccurrences().first()
            .firstOrNull { it.rule.id == ruleId }
            ?.rule?.direction == PlannedFlowDirection.INCOME
    }

    private suspend fun isPlannedIncomeOccurrence(occurrenceId: String): Boolean {
        val fromState = uiState.value.billOccurrences.firstOrNull { it.occurrence.id == occurrenceId }
        if (fromState != null) return fromState.rule.direction == PlannedFlowDirection.INCOME
        return billRepository.observeBillOccurrences().first()
            .firstOrNull { it.occurrence.id == occurrenceId }
            ?.rule?.direction == PlannedFlowDirection.INCOME
    }

    suspend fun updateBillRule(
        ruleId: String,
        title: String,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        recurrence: BillRecurrence,
        remindDaysBefore: Int,
        anchorDueEpochDay: Long?,
    ): Result<Unit> = suspendRunCatching {
        val isIncome = isPlannedIncomeRule(ruleId)
        billRepository.updateBillRule(
            ruleId = ruleId,
            title = title,
            amountCentavos = amountCentavos,
            categoryId = categoryId,
            defaultWalletId = defaultWalletId,
            recurrence = recurrence,
            remindDaysBefore = remindDaysBefore,
            anchorDueEpochDay = anchorDueEpochDay,
        )
        feedbackBus.emit(if (isIncome) "Planned income updated" else "Bill updated")
    }

    suspend fun payBillOccurrence(
        occurrenceId: String,
        actualAmountCentavos: Long,
        walletId: String,
        paidAtMillis: Long = System.currentTimeMillis(),
    ): Result<Unit> = suspendRunCatching {
        val state = uiState.value
        val item = state.billOccurrences.firstOrNull { it.occurrence.id == occurrenceId }
        val isIncome = item?.rule?.direction == PlannedFlowDirection.INCOME
        val billTitle = item?.rule?.title ?: if (isIncome) "Planned income" else "Bill"
        val walletName = state.wallets.firstOrNull { it.wallet.id == walletId }?.wallet?.name ?: "Wallet"
        billRepository.payBillOccurrence(
            occurrenceId = occurrenceId,
            actualAmountCentavos = actualAmountCentavos,
            walletId = walletId,
            paidAtMillis = paidAtMillis,
        )
        feedbackBus.emit(
            message = if (isIncome) {
                "Received $billTitle ${Money.formatPhp(actualAmountCentavos)}"
            } else {
                "Paid $billTitle ${Money.formatPhp(actualAmountCentavos)}"
            },
            receiptSlip = PrintedReceiptSlip(
                id = System.nanoTime(),
                title = billTitle,
                subtitle = if (isIncome) "$walletName, income received" else "$walletName, bill paid",
                amountText = if (isIncome) {
                    Money.formatPhp(actualAmountCentavos, showSign = true)
                } else {
                    Money.formatPhp(-actualAmountCentavos)
                },
                isPositive = isIncome,
            ),
        )
    }

    suspend fun skipBillOccurrence(occurrenceId: String): Result<Unit> = suspendRunCatching {
        val isIncome = isPlannedIncomeOccurrence(occurrenceId)
        billRepository.skipBillOccurrence(occurrenceId)
        feedbackBus.emit(if (isIncome) "Planned income skipped" else "Bill skipped")
    }

    suspend fun deleteBillRule(ruleId: String): Result<Unit> = suspendRunCatching {
        val isIncome = isPlannedIncomeRule(ruleId)
        billRepository.deleteBillRule(ruleId)
        feedbackBus.emit(if (isIncome) "Planned income deleted" else "Bill deleted")
    }

    suspend fun recordDebt(
        personName: String,
        direction: DebtDirection,
        principalCentavos: Long,
        dueEpochDay: Long?,
        note: String,
        updateWalletBalance: Boolean,
        walletId: String?,
        occurredAtMillis: Long = System.currentTimeMillis(),
    ): Result<Unit> = suspendRunCatching {
        debtRepository.recordDebt(
            personName = personName,
            direction = direction,
            principalCentavos = principalCentavos,
            dueEpochDay = dueEpochDay,
            note = note,
            updateWalletBalance = updateWalletBalance,
            walletId = walletId,
            occurredAtMillis = occurredAtMillis,
        )
        feedbackBus.emit("Saved utang with ${personName.trim()}")
    }

    suspend fun recordDebtPayment(
        debtId: String,
        amountCentavos: Long,
        walletId: String,
        note: String,
        paidAtMillis: Long = System.currentTimeMillis(),
    ): Result<Unit> = suspendRunCatching {
        val state = uiState.value
        val debt = state.debts.firstOrNull { it.debt.id == debtId }
        val personName = debt?.personName ?: "Utang"
        val isCollecting = debt?.debt?.direction == DebtDirection.OWED_TO_ME
        val walletName = state.wallets.firstOrNull { it.wallet.id == walletId }?.wallet?.name ?: "Wallet"
        debtRepository.recordDebtPayment(
            debtId = debtId,
            amountCentavos = amountCentavos,
            walletId = walletId,
            note = note,
            paidAtMillis = paidAtMillis,
        )
        feedbackBus.emit(
            message = "Saved payment ${Money.formatPhp(amountCentavos)}",
            receiptSlip = PrintedReceiptSlip(
                id = System.nanoTime(),
                title = if (isCollecting) "Collected from $personName" else "Paid $personName",
                subtitle = walletName,
                amountText = if (isCollecting) {
                    Money.formatPhp(amountCentavos, showSign = true)
                } else {
                    Money.formatPhp(-amountCentavos)
                },
                isPositive = isCollecting,
            ),
        )
    }

    suspend fun updateDebtDueDate(debtId: String, dueEpochDay: Long?): Result<Unit> = suspendRunCatching {
        debtRepository.updateDebtDueDate(debtId, dueEpochDay)
        feedbackBus.emit(if (dueEpochDay == null) "Due date cleared" else "Due date updated")
    }

    suspend fun updateDebtNote(debtId: String, note: String): Result<Unit> = suspendRunCatching {
        val cleaned = note.trim()
        debtRepository.updateDebtNote(debtId, cleaned)
        feedbackBus.emit(if (cleaned.isEmpty()) "Note cleared" else "Note updated")
    }

    suspend fun deleteDebtPayment(paymentId: String): Result<Unit> = suspendRunCatching {
        debtRepository.deleteDebtPayment(paymentId)
        feedbackBus.emit("Payment deleted")
    }

    suspend fun deleteDebt(debtId: String): Result<Unit> = suspendRunCatching {
        debtRepository.deleteDebt(debtId)
        feedbackBus.emit("Utang deleted")
    }
}

private data class DuesLookup(
    val wallets: List<com.pitaka.app.domain.model.WalletWithBalance>,
    val expenseCategories: List<com.pitaka.app.domain.model.Category>,
    val incomeCategories: List<com.pitaka.app.domain.model.Category>,
    val lastUsedWalletId: String?,
)
