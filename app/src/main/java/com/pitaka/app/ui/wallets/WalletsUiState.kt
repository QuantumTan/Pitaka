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
        wallets.filter { it.wallet.kind != WalletKind.SAVINGS && it.wallet.kind != WalletKind.CREDIT_CARD }

    val creditCardWallets: List<WalletWithBalance> =
        wallets.filter { it.wallet.kind == WalletKind.CREDIT_CARD }

    val savingsWallets: List<WalletWithBalance> =
        wallets.filter { it.wallet.kind == WalletKind.SAVINGS }

    val everydayTotalCentavos: Long =
        everydayWallets
            .filter { !it.wallet.excludeFromTotal }
            .sumOf { it.balanceCentavos }

    val totalSavingsCentavos: Long =
        savingsWallets
            .filter { !it.wallet.excludeFromTotal }
            .sumOf { it.balanceCentavos }

    val totalCreditOwedCentavos: Long =
        creditCardWallets
            .filter { !it.wallet.excludeFromTotal }
            .sumOf { it.creditOwedCentavos }

    val totalMoneyCentavos: Long =
        everydayTotalCentavos + totalSavingsCentavos

    val netWorthCentavos: Long =
        totalMoneyCentavos - totalCreditOwedCentavos
}
