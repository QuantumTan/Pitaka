package com.pitaka.app.ui.wallets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.usecase.UndoAction
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class WalletsViewModel(
    private val walletRepository: WalletRepository,
    private val feedbackBus: UiFeedbackBus,
) : ViewModel() {

    val uiState: StateFlow<WalletsUiState> = walletRepository.observeWalletBalances()
        .map { wallets -> WalletsUiState(wallets = wallets) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = WalletsUiState(),
        )

    suspend fun createWallet(
        name: String,
        kind: WalletKind,
        openingBalanceCentavos: Long,
    ): Result<Unit> = runCatching {
        walletRepository.createWallet(
            name = name,
            kind = kind,
            openingBalanceCentavos = openingBalanceCentavos,
        )
        feedbackBus.emit("Added wallet ${name.trim()}")
    }

    suspend fun updateOpeningBalance(
        walletId: String,
        openingBalanceCentavos: Long,
    ): Result<Unit> = runCatching {
        walletRepository.updateOpeningBalance(walletId, openingBalanceCentavos)
        feedbackBus.emit("Opening balance updated")
    }

    suspend fun saveOpeningBalancesBatch(
        balancesByWalletId: Map<String, Long>,
    ): Result<Unit> = runCatching {
        walletRepository.updateOpeningBalancesBatch(balancesByWalletId)
        feedbackBus.emit("Starting balances saved")
    }

    suspend fun adjustWalletBalance(
        walletId: String,
        actualBalanceCentavos: Long,
        note: String,
        occurredAtMillis: Long,
    ): Result<Unit> = runCatching {
        val adjustmentId = walletRepository.recordBalanceAdjustment(
            walletId = walletId,
            actualBalanceCentavos = actualBalanceCentavos,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        if (adjustmentId != null) {
            feedbackBus.emit(
                message = "Balance adjusted to ${Money.formatPhp(actualBalanceCentavos)}",
                undoAction = UndoAction.DeleteTransaction(adjustmentId),
            )
        } else {
            feedbackBus.emit("Balance already matches")
        }
    }
}
