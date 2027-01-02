package com.pitaka.app.ui.savings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.ChallengeRepository
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.calculator.suspendRunCatching
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.usecase.ObserveSavingsOverviewUseCase
import com.pitaka.app.domain.usecase.UndoAction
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
import java.time.YearMonth
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class SavingsViewModel(
    observeSavingsOverview: ObserveSavingsOverviewUseCase,
    private val savingsRepository: SavingsRepository,
    private val walletRepository: WalletRepository,
    private val transactionRepository: TransactionRepository,
    private val feedbackBus: UiFeedbackBus,
    currentMonth: YearMonth = YearMonth.now(),
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val challengeRepository: ChallengeRepository? = null,
) : ViewModel() {

    private val activeMonth = MutableStateFlow(currentMonth)

    val uiState: StateFlow<SavingsUiState> = activeMonth
        .flatMapLatest { month ->
            combine(
                observeSavingsOverview(month, zoneId),
                walletRepository.observeWalletBalances(),
                challengeRepository?.observePrimaryChallengeHomeSummary() ?: flowOf(null),
            ) { overview, wallets, activeChallenge ->
                SavingsUiState(
                    currentMonth = month,
                    savingsOverview = overview,
                    allWallets = wallets,
                    activeChallenge = activeChallenge,
                    isLoading = false,
                )
            }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SavingsUiState(currentMonth = currentMonth, isLoading = true),
        )

    fun refreshMonth(nowMonth: YearMonth = YearMonth.now(zoneId)) {
        if (activeMonth.value != nowMonth) {
            activeMonth.value = nowMonth
        }
    }

    suspend fun createSavingsGoal(
        walletId: String,
        name: String,
        targetCentavos: Long?,
        deadlineEpochDay: Long?,
    ): Result<Unit> = suspendRunCatching {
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
    ): Result<Unit> = suspendRunCatching {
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
    ): Result<Unit> = suspendRunCatching {
        savingsRepository.deleteSavingsGoal(goalId)
        feedbackBus.emit("Deleted $goalName. Balance returned to unallocated savings.")
    }

    suspend fun allocateWithinSavings(
        goalId: String,
        amountCentavos: Long,
        direction: GoalAllocationDirection,
        note: String,
        occurredAtMillis: Long = System.currentTimeMillis(),
    ): Result<Unit> = suspendRunCatching {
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
    ): Result<Unit> = suspendRunCatching {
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
        val wallets = uiState.value.allWallets.ifEmpty {
            walletRepository.observeWalletBalances().first()
        }
        val fromWallet = wallets.firstOrNull { it.wallet.id == fromWalletId }?.wallet
        val toWallet = wallets.firstOrNull { it.wallet.id == toWalletId }?.wallet
        val isWithdrawal = sourceGoalId != null ||
            (fromWallet?.kind == WalletKind.SAVINGS && toWallet?.kind != WalletKind.SAVINGS)
        val feeSuffix = if (feeCentavos > 0L) " (+${Money.formatPhp(feeCentavos)} fee)" else ""
        val label = if (isWithdrawal) "Withdrew" else "Added"
        val fromName = fromWallet?.name ?: "From"
        val toName = toWallet?.name ?: "To"
        feedbackBus.emit(
            message = "$label ${Money.formatPhp(amountCentavos)}$feeSuffix",
            undoAction = UndoAction.DeleteTransferGroup(groupId),
            receiptSlip = PrintedReceiptSlip(
                id = System.nanoTime(),
                title = if (isWithdrawal) "Savings withdrawal" else "Savings deposit",
                subtitle = "$fromName to $toName$feeSuffix",
                amountText = Money.formatPhp(amountCentavos),
                isPositive = !isWithdrawal,
            ),
        )
    }
}
