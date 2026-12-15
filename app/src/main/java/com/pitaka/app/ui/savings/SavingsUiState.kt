package com.pitaka.app.ui.savings

import com.pitaka.app.domain.model.SavingsOverview
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import java.time.YearMonth

data class SavingsUiState(
    val currentMonth: YearMonth = YearMonth.now(),
    val savingsOverview: SavingsOverview = SavingsOverview(),
    val allWallets: List<WalletWithBalance> = emptyList(),
) {
    val everydayWallets: List<WalletWithBalance>
        get() = allWallets.filter { it.wallet.kind != WalletKind.SAVINGS }
}
