package com.pitaka.app.ui.wallets

import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance

data class WalletsUiState(
    val wallets: List<WalletWithBalance> = emptyList(),
) {
    val everydayWallets: List<WalletWithBalance>
        get() = wallets.filter { it.wallet.kind != WalletKind.SAVINGS }

    val savingsWallets: List<WalletWithBalance>
        get() = wallets.filter { it.wallet.kind == WalletKind.SAVINGS }

    val everydayTotalCentavos: Long
        get() = everydayWallets.sumOf { it.balanceCentavos }

    val totalSavingsCentavos: Long
        get() = savingsWallets.sumOf { it.balanceCentavos }

    val totalMoneyCentavos: Long
        get() = everydayTotalCentavos + totalSavingsCentavos
}
