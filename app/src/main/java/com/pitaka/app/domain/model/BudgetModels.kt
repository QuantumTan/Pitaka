package com.pitaka.app.domain.model

data class CategoryBudget(
    val categoryId: String,
    val monthlyLimitCentavos: Long,
    val updatedAtMillis: Long,
    val periodType: BudgetPeriod = BudgetPeriod.MONTHLY,
    val rolloverEnabled: Boolean = false,
)

data class CategoryBudgetProgress(
    val category: Category,
    val limitCentavos: Long,
    val spentCentavos: Long,
    val periodType: BudgetPeriod = BudgetPeriod.MONTHLY,
    val rolloverEnabled: Boolean = false,
    val rolloverCentavos: Long = 0L,
) {
    val effectiveLimitCentavos: Long = limitCentavos + rolloverCentavos
    val remainingCentavos: Long = effectiveLimitCentavos - spentCentavos
    val isOverPlan: Boolean = spentCentavos > effectiveLimitCentavos
    val progressFraction: Float = if (effectiveLimitCentavos > 0L) {
        (spentCentavos.toFloat() / effectiveLimitCentavos.toFloat()).coerceIn(0f, 1.5f)
    } else {
        0f
    }
}

data class UnbudgetedCategorySpend(
    val category: Category,
    val spentCentavos: Long,
)

data class BudgetOverview(
    val totalPlannedCentavos: Long = 0L,
    val totalBudgetedSpentCentavos: Long = 0L,
    val budgetedCategories: List<CategoryBudgetProgress> = emptyList(),
    val unbudgetedCategories: List<UnbudgetedCategorySpend> = emptyList(),
    val overallCapCentavos: Long? = null,
    val totalPeriodExpenseCentavos: Long = 0L,
) {
    val totalRemainingCentavos: Long = totalPlannedCentavos - totalBudgetedSpentCentavos
    val isOverPlan: Boolean = totalPlannedCentavos > 0L && totalBudgetedSpentCentavos > totalPlannedCentavos
}
