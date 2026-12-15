package com.pitaka.app.ui.quickadd

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.usecase.UndoAction
import com.pitaka.app.ui.app.PrintedReceiptSlip
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class QuickAddViewModel(
    walletRepository: WalletRepository,
    private val transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val feedbackBus: UiFeedbackBus,
) : ViewModel() {

    val uiState: StateFlow<QuickAddUiState> = combine(
        walletRepository.observeWalletBalances(),
        settingsRepository.lastUsedWalletId,
        walletRepository.observeCategories(CategoryDirection.EXPENSE),
        walletRepository.observeCategories(CategoryDirection.INCOME),
    ) { wallets, lastWalletId, expCats, incCats ->
        QuickAddUiState(
            wallets = wallets,
            lastUsedWalletId = lastWalletId,
            expenseCategories = expCats.filterNot { it.isSystem },
            incomeCategories = incCats,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = QuickAddUiState(),
    )

    suspend fun saveExpense(
        walletId: String,
        categoryId: String,
        amountCentavos: Long,
        note: String,
        occurredAtMillis: Long,
    ): Result<Unit> = runCatching {
        val id = transactionRepository.recordExpense(
            walletId = walletId,
            categoryId = categoryId,
            amountCentavos = amountCentavos,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        settingsRepository.setLastUsedWalletId(walletId)
        val state = uiState.value
        val catName = state.expenseCategories.firstOrNull { it.id == categoryId }?.name ?: "Expense"
        val walletName = state.wallets.firstOrNull { it.wallet.id == walletId }?.wallet?.name ?: "Wallet"
        val formatted = Money.formatPhp(-amountCentavos)
        feedbackBus.emit(
            message = "Saved expense ${Money.formatPhp(amountCentavos)}",
            undoAction = UndoAction.DeleteTransaction(id),
            receiptSlip = PrintedReceiptSlip(
                id = System.nanoTime(),
                title = catName,
                subtitle = if (note.isNotBlank()) "$walletName · ${note.trim()}" else walletName,
                amountText = formatted,
                isPositive = false,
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
        val id = transactionRepository.recordIncome(
            walletId = walletId,
            categoryId = categoryId,
            amountCentavos = amountCentavos,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        settingsRepository.setLastUsedWalletId(walletId)
        val state = uiState.value
        val catName = state.incomeCategories.firstOrNull { it.id == categoryId }?.name ?: "Income"
        val walletName = state.wallets.firstOrNull { it.wallet.id == walletId }?.wallet?.name ?: "Wallet"
        val formatted = Money.formatPhp(amountCentavos, showSign = true)
        feedbackBus.emit(
            message = "Saved income ${Money.formatPhp(amountCentavos)}",
            undoAction = UndoAction.DeleteTransaction(id),
            receiptSlip = PrintedReceiptSlip(
                id = System.nanoTime(),
                title = catName,
                subtitle = if (note.isNotBlank()) "$walletName · ${note.trim()}" else walletName,
                amountText = formatted,
                isPositive = true,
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
        val groupId = transactionRepository.recordTransfer(
            fromWalletId = fromWalletId,
            toWalletId = toWalletId,
            amountCentavos = amountCentavos,
            feeCentavos = feeCentavos,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        val feeSuffix = if (feeCentavos > 0L) " (+${Money.formatPhp(feeCentavos)} fee)" else ""
        val state = uiState.value
        val fromName = state.wallets.firstOrNull { it.wallet.id == fromWalletId }?.wallet?.name ?: "From"
        val toName = state.wallets.firstOrNull { it.wallet.id == toWalletId }?.wallet?.name ?: "To"
        feedbackBus.emit(
            message = "Transferred ${Money.formatPhp(amountCentavos)}$feeSuffix",
            undoAction = UndoAction.DeleteTransferGroup(groupId),
            receiptSlip = PrintedReceiptSlip(
                id = System.nanoTime(),
                title = "Transfer",
                subtitle = "$fromName -> $toName$feeSuffix",
                amountText = Money.formatPhp(amountCentavos),
                isPositive = false,
            ),
        )
    }
}
