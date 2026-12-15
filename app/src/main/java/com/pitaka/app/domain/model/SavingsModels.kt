package com.pitaka.app.domain.model

import java.time.YearMonth

data class SavingsGoal(
    val id: String,
    val walletId: String,
    val name: String,
    val targetCentavos: Long?,
    val deadlineEpochDay: Long?,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
)

data class SavingsGoalAllocation(
    val id: String,
    val goalId: String,
    val amountCentavos: Long,
    val direction: GoalAllocationDirection,
    val linkedTransferGroupId: String?,
    val note: String,
    val occurredAtMillis: Long,
)

data class SavingsGoalProgress(
    val goal: SavingsGoal,
    val allocatedCentavos: Long,
) {
    val progressFraction: Float?
        get() = goal.targetCentavos?.takeIf { it > 0L }?.let { target ->
            (allocatedCentavos.toFloat() / target.toFloat()).coerceAtLeast(0f)
        }
}

data class SavingsWalletBreakdown(
    val wallet: Wallet,
    val walletBalanceCentavos: Long,
    val goals: List<SavingsGoalProgress>,
) {
    val allocatedTotalCentavos: Long = goals.sumOf { it.allocatedCentavos }
    val unallocatedCentavos: Long = walletBalanceCentavos - allocatedTotalCentavos
}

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
