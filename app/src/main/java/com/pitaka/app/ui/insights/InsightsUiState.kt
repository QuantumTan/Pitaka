package com.pitaka.app.ui.insights

import com.pitaka.app.domain.calculator.BalanceTrendPoint
import com.pitaka.app.domain.model.BudgetOverview
import com.pitaka.app.domain.model.InsightsOverview
import com.pitaka.app.domain.model.InsightsRange
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.WalletWithBalance
import java.time.YearMonth

data class InsightsUiState(
    val range: InsightsRange = InsightsRange.SIX_MONTHS,
    val anchorMonth: YearMonth = YearMonth.now(),
    val selectedMonth: YearMonth = YearMonth.now(),
    val budgetMonth: YearMonth = selectedMonth,
    val selectedWalletId: String? = null,
    val wallets: List<WalletWithBalance> = emptyList(),
    val overview: InsightsOverview = InsightsOverview(
        range = InsightsRange.SIX_MONTHS,
        anchorMonth = YearMonth.now(),
        selectedMonth = YearMonth.now(),
        monthlySeries = emptyList(),
        averageMonthlyExpenseCentavos = 0L,
        totalIncomeCentavos = 0L,
        totalExpenseCentavos = 0L,
        selectedMonthSummary = MonthlySummary(0L, 0L, emptyList()),
        selectedMonthDailySpend = emptyList(),
    ),
    val budgetOverview: BudgetOverview = BudgetOverview(),
    val balanceTrend: List<BalanceTrendPoint> = emptyList(),
    val isLoading: Boolean = false,
) {
    val hasAnyData: Boolean =
        overview.monthlySeries.any { it.incomeCentavos > 0L || it.expenseCentavos > 0L }
}
