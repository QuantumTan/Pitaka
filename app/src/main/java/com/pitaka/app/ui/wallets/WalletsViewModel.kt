package com.pitaka.app.ui.wallets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.usecase.UndoAction
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

class WalletsViewModel(
    private val walletRepository: WalletRepository,
    private val feedbackBus: UiFeedbackBus,
    private val settingsRepository: SettingsRepository? = null,
) : ViewModel() {

    val uiState: StateFlow<WalletsUiState> = combine(
        walletRepository.observeWalletBalances(),
        walletRepository.observeArchivedWalletBalances(),
        settingsRepository?.lastUsedWalletId ?: flowOf(null),
    ) { wallets, archived, defaultId ->
        WalletsUiState(
            wallets = wallets,
            archivedWallets = archived,
            defaultWalletId = defaultId,
            isLoading = false,
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = WalletsUiState(isLoading = true),
        )

    suspend fun createWallet(
        name: String,
        kind: WalletKind,
        openingBalanceCentavos: Long,
        excludeFromTotal: Boolean = false,
        creditLimitCentavos: Long? = null,
        statementDayOfMonth: Int? = null,
        dueDayOfMonth: Int? = null,
    ): Result<Unit> = runCatching {
        walletRepository.createWallet(
            name = name,
            kind = kind,
            openingBalanceCentavos = openingBalanceCentavos,
            excludeFromTotal = excludeFromTotal,
            creditLimitCentavos = creditLimitCentavos,
            statementDayOfMonth = statementDayOfMonth,
            dueDayOfMonth = dueDayOfMonth,
        )
        feedbackBus.emit("Added wallet ${name.trim()}")
    }

    suspend fun updateWalletDetails(
        walletId: String,
        name: String,
        kind: WalletKind,
        excludeFromTotal: Boolean = false,
        creditLimitCentavos: Long? = null,
        statementDayOfMonth: Int? = null,
        dueDayOfMonth: Int? = null,
    ): Result<Unit> = runCatching {
        walletRepository.updateWalletDetails(
            walletId = walletId,
            name = name,
            kind = kind,
            excludeFromTotal = excludeFromTotal,
            creditLimitCentavos = creditLimitCentavos,
            statementDayOfMonth = statementDayOfMonth,
            dueDayOfMonth = dueDayOfMonth,
        )
        feedbackBus.emit("Updated wallet ${name.trim()}")
    }

    suspend fun setWalletArchived(
        walletId: String,
        walletName: String,
        archived: Boolean,
    ): Result<Unit> = runCatching {
        walletRepository.setWalletArchived(walletId = walletId, archived = archived)
        feedbackBus.emit(if (archived) "Archived $walletName" else "Restored $walletName")
    }

    suspend fun setDefaultWallet(walletId: String, walletName: String) {
        settingsRepository?.setLastUsedWalletId(walletId)
        feedbackBus.emit("$walletName set as default Quick Add wallet")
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
