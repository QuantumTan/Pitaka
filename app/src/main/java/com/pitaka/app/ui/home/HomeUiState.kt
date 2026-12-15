package com.pitaka.app.ui.home

import com.pitaka.app.domain.model.LedgerOverview
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.RecentTransaction
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.UpcomingDueItem
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import java.time.YearMonth

data class HomeUiState(
    val currentMonth: YearMonth = YearMonth.now(),
    val overview: LedgerOverview = LedgerOverview(
        totalMoneyCentavos = 0L,
        everydayTotalCentavos = 0L,
        totalSavingsCentavos = 0L,
        monthlySummary = MonthlySummary(0L, 0L, emptyList()),
    ),
    val wallets: List<WalletWithBalance> = emptyList(),
    val recentTransactions: List<RecentTransaction> = emptyList(),
    val upcomingItems: List<UpcomingDueItem> = emptyList(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val showBackupReminder: Boolean = false,
) {
    val everydayWallets: List<WalletWithBalance>
        get() = wallets.filter { it.wallet.kind != WalletKind.SAVINGS }

    val isFirstTimeEmpty: Boolean
        get() = overview.totalMoneyCentavos == 0L && recentTransactions.isEmpty()
}
