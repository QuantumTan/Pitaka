package com.pitaka.app.domain

import com.pitaka.app.data.local.entity.DebtEntity
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import com.pitaka.app.data.local.entity.WalletEntity
import java.time.YearMonth

data class WalletWithBalance(
    val wallet: WalletEntity,
    val balanceCentavos: Long,
)

data class SavingsGoalProgress(
    val goal: SavingsGoalEntity,
    val allocatedCentavos: Long,
) {
    val progressFraction: Float?
        get() = goal.targetCentavos?.takeIf { it > 0L }?.let { target ->
            (allocatedCentavos.toFloat() / target.toFloat()).coerceAtLeast(0f)
        }
}

data class SavingsWalletBreakdown(
    val wallet: WalletEntity,
    val walletBalanceCentavos: Long,
    val goals: List<SavingsGoalProgress>,
) {
    val allocatedTotalCentavos: Long = goals.sumOf { it.allocatedCentavos }
    val unallocatedCentavos: Long = walletBalanceCentavos - allocatedTotalCentavos
}

data class CategorySpend(
    val categoryId: String,
    val categoryName: String,
    val totalCentavos: Long,
)

data class MonthlySummary(
    val incomeCentavos: Long,
    val expenseCentavos: Long,
    val expensesByCategory: List<CategorySpend>,
) {
    val netCentavos: Long = incomeCentavos - expenseCentavos
}

data class DebtWithBalance(
    val debt: DebtEntity,
    val personName: String,
    val paidCentavos: Long,
) {
    val remainingCentavos: Long = (debt.principalCentavos - paidCentavos).coerceAtLeast(0L)
}

data class LedgerOverview(
    val totalMoneyCentavos: Long,
    val everydayTotalCentavos: Long,
    val totalSavingsCentavos: Long,
    val monthlySummary: MonthlySummary,
)

data class SavingsMonthPoint(
    val yearMonth: YearMonth,
    val balanceCentavos: Long,
)

data class SavingsMonthlyFlow(
    val addedCentavos: Long,
    val withdrawnCentavos: Long,
)

data class SavingsOverview(
    val totalSavingsCentavos: Long = 0L,
    val totalAllocatedCentavos: Long = 0L,
    val totalUnallocatedCentavos: Long = 0L,
    val thisMonthFlow: SavingsMonthlyFlow = SavingsMonthlyFlow(0L, 0L),
    val growthHistory: List<SavingsMonthPoint> = emptyList(),
    val walletBreakdowns: List<SavingsWalletBreakdown> = emptyList(),
)
