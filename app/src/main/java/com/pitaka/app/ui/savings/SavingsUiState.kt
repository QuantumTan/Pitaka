package com.pitaka.app.ui.savings

import com.pitaka.app.domain.model.SavingsOverview
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import java.time.YearMonth

data class SavingsUiState(
    val currentMonth: YearMonth = YearMonth.now(),
    val savingsOverview: SavingsOverview = SavingsOverview(),
    val allWallets: List<WalletWithBalance> = emptyList(),
    val isLoading: Boolean = false,
) {
    val everydayWallets: List<WalletWithBalance> =
        allWallets.filter { it.wallet.kind != WalletKind.SAVINGS }
}
