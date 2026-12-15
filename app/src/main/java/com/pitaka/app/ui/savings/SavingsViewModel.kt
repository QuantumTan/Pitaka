package com.pitaka.app.ui.savings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.usecase.ObserveSavingsOverviewUseCase
import com.pitaka.app.domain.usecase.UndoAction
import com.pitaka.app.ui.app.PrintedReceiptSlip
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import java.time.ZoneId

class SavingsViewModel(
    observeSavingsOverview: ObserveSavingsOverviewUseCase,
    private val savingsRepository: SavingsRepository,
    walletRepository: WalletRepository,
    private val transactionRepository: TransactionRepository,
    private val feedbackBus: UiFeedbackBus,
    currentMonth: YearMonth = YearMonth.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    val uiState: StateFlow<SavingsUiState> = combine(
        observeSavingsOverview(currentMonth, zoneId),
        walletRepository.observeWalletBalances(),
    ) { overview, wallets ->
        SavingsUiState(
            currentMonth = currentMonth,
            savingsOverview = overview,
            allWallets = wallets,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SavingsUiState(currentMonth = currentMonth),
    )

    suspend fun createSavingsGoal(
        walletId: String,
        name: String,
        targetCentavos: Long?,
        deadlineEpochDay: Long?,
    ): Result<Unit> = runCatching {
        savingsRepository.createSavingsGoal(
            walletId = walletId,
            name = name,
            targetCentavos = targetCentavos,
            deadlineEpochDay = deadlineEpochDay,
        )
        feedbackBus.emit("Created goal ${name.trim()}")
    }

    suspend fun updateSavingsGoal(
        goalId: String,
        name: String,
        targetCentavos: Long?,
        deadlineEpochDay: Long?,
    ): Result<Unit> = runCatching {
        savingsRepository.updateSavingsGoal(
            goalId = goalId,
            name = name,
            targetCentavos = targetCentavos,
            deadlineEpochDay = deadlineEpochDay,
        )
        feedbackBus.emit("Updated goal ${name.trim()}")
    }

    suspend fun deleteSavingsGoal(
        goalId: String,
        goalName: String,
    ): Result<Unit> = runCatching {
        savingsRepository.deleteSavingsGoal(goalId)
        feedbackBus.emit("Deleted $goalName. Balance returned to unallocated savings.")
    }

    suspend fun allocateWithinSavings(
        goalId: String,
        amountCentavos: Long,
        direction: GoalAllocationDirection,
        note: String,
        occurredAtMillis: Long = System.currentTimeMillis(),
    ): Result<Unit> = runCatching {
        savingsRepository.allocateWithinSavings(
            goalId = goalId,
            amountCentavos = amountCentavos,
            direction = direction,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        val verb = if (direction == GoalAllocationDirection.ALLOCATE) "Set aside" else "Released"
        feedbackBus.emit("$verb ${Money.formatPhp(amountCentavos)}")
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
        val groupId = transactionRepository.recordTransfer(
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
        val wallets = uiState.value.allWallets
        val fromName = wallets.firstOrNull { it.wallet.id == fromWalletId }?.wallet?.name ?: "From"
        val toName = wallets.firstOrNull { it.wallet.id == toWalletId }?.wallet?.name ?: "To"
        feedbackBus.emit(
            message = "$label ${Money.formatPhp(amountCentavos)}$feeSuffix",
            undoAction = UndoAction.DeleteTransferGroup(groupId),
            receiptSlip = PrintedReceiptSlip(
                id = System.nanoTime(),
                title = if (sourceGoalId != null) "Savings withdrawal" else "Savings deposit",
                subtitle = "$fromName -> $toName$feeSuffix",
                amountText = Money.formatPhp(amountCentavos),
                isPositive = sourceGoalId == null,
            ),
        )
    }
}
