package com.pitaka.app.ui.dues

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.DebtPayment
import com.pitaka.app.ui.app.PrintedReceiptSlip
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class DuesViewModel(
    private val billRepository: BillRepository,
    private val debtRepository: DebtRepository,
    walletRepository: WalletRepository,
    settingsRepository: SettingsRepository,
    private val feedbackBus: UiFeedbackBus,
) : ViewModel() {

    private val inspectedDebtIds = MutableStateFlow<List<String>>(emptyList())

    private val inspectedDebtPaymentsFlow = inspectedDebtIds.flatMapLatest { debtIds ->
        if (debtIds.isEmpty()) {
            flowOf(emptyMap())
        } else {
            combine(
                debtIds.map { id ->
                    debtRepository.observePaymentsForDebt(id)
                },
            ) { lists ->
                debtIds.zip(lists).toMap()
            }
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
        settingsRepository.lastUsedWalletId,
    ) { wallets, expCats, lastWalletId ->
        Triple(wallets, expCats.filterNot { it.isSystem }, lastWalletId)
    }

    val uiState: StateFlow<DuesUiState> = combine(
        duesDataFlow,
        lookupFlow,
        inspectedDebtPaymentsFlow,
    ) { (bills, debts, people), (wallets, expCats, lastWalletId), paymentsByDebtId ->
        DuesUiState(
            billOccurrences = bills,
            debts = debts,
            people = people,
            wallets = wallets,
            expenseCategories = expCats,
            lastUsedWalletId = lastWalletId,
            paymentsByDebtId = paymentsByDebtId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DuesUiState(),
    )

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
    ): Result<Unit> = runCatching {
        billRepository.createBill(
            title = title,
            amountCentavos = amountCentavos,
            categoryId = categoryId,
            defaultWalletId = defaultWalletId,
            recurrence = recurrence,
            dueEpochDay = dueEpochDay,
            remindDaysBefore = remindDaysBefore,
        )
        feedbackBus.emit("Added bill ${title.trim()}")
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
    ): Result<Unit> = runCatching {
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
        feedbackBus.emit("Bill updated")
    }

    suspend fun payBillOccurrence(
        occurrenceId: String,
        actualAmountCentavos: Long,
        walletId: String,
        paidAtMillis: Long = System.currentTimeMillis(),
    ): Result<Unit> = runCatching {
        val state = uiState.value
        val billTitle = state.billOccurrences
            .firstOrNull { it.occurrence.id == occurrenceId }
            ?.rule?.title ?: "Bill"
        val walletName = state.wallets.firstOrNull { it.wallet.id == walletId }?.wallet?.name ?: "Wallet"
        billRepository.payBillOccurrence(
            occurrenceId = occurrenceId,
            actualAmountCentavos = actualAmountCentavos,
            walletId = walletId,
            paidAtMillis = paidAtMillis,
        )
        feedbackBus.emit(
            message = "Paid $billTitle ${Money.formatPhp(actualAmountCentavos)}",
            receiptSlip = PrintedReceiptSlip(
                id = System.nanoTime(),
                title = billTitle,
                subtitle = "$walletName · Bill paid",
                amountText = Money.formatPhp(-actualAmountCentavos),
                isPositive = false,
            ),
        )
    }

    suspend fun skipBillOccurrence(occurrenceId: String): Result<Unit> = runCatching {
        billRepository.skipBillOccurrence(occurrenceId)
        feedbackBus.emit("Bill skipped")
    }.onFailure { err ->
        feedbackBus.emit(err.message ?: "Could not skip bill")
    }

    suspend fun deleteBillRule(ruleId: String): Result<Unit> = runCatching {
        billRepository.deleteBillRule(ruleId)
        feedbackBus.emit("Bill deleted")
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
    ): Result<Unit> = runCatching {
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
    ): Result<Unit> = runCatching {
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
                title = if (isCollecting) "Collected · $personName" else "Paid · $personName",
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

    suspend fun updateDebtDueDate(debtId: String, dueEpochDay: Long?): Result<Unit> = runCatching {
        debtRepository.updateDebtDueDate(debtId, dueEpochDay)
        feedbackBus.emit(if (dueEpochDay == null) "Due date cleared" else "Due date updated")
    }

    suspend fun deleteDebtPayment(paymentId: String): Result<Unit> = runCatching {
        debtRepository.deleteDebtPayment(paymentId)
        feedbackBus.emit("Payment deleted")
    }

    suspend fun deleteDebt(debtId: String): Result<Unit> = runCatching {
        debtRepository.deleteDebt(debtId)
        feedbackBus.emit("Utang deleted")
    }
}
