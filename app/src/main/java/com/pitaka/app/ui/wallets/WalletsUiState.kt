package com.pitaka.app.ui.wallets

import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance

data class WalletsUiState(
    val wallets: List<WalletWithBalance> = emptyList(),
    val archivedWallets: List<WalletWithBalance> = emptyList(),
    val defaultWalletId: String? = null,
    val isLoading: Boolean = false,
) {
    val everydayWallets: List<WalletWithBalance> =
        wallets.filter { it.wallet.kind != WalletKind.SAVINGS }

    val savingsWallets: List<WalletWithBalance> =
        wallets.filter { it.wallet.kind == WalletKind.SAVINGS }

    val everydayTotalCentavos: Long =
        everydayWallets.sumOf { it.balanceCentavos }

    val totalSavingsCentavos: Long =
        savingsWallets.sumOf { it.balanceCentavos }

    val totalMoneyCentavos: Long =
        everydayTotalCentavos + totalSavingsCentavos
}
