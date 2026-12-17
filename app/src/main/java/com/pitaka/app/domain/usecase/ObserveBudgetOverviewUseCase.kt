package com.pitaka.app.domain.usecase

import com.pitaka.app.data.repository.BudgetRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.BudgetOverview
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.CategoryBudgetProgress
import com.pitaka.app.domain.model.UnbudgetedCategorySpend
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.YearMonth
import java.time.ZoneId

class ObserveBudgetOverviewUseCase(
    private val walletRepository: WalletRepository,
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
) {
    operator fun invoke(
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Flow<BudgetOverview> {
        return combine(
            walletRepository.observeCategories(CategoryDirection.EXPENSE),
            budgetRepository.observeBudgets(),
            transactionRepository.observeMonthlySummary(yearMonth, zoneId),
        ) { categories, budgets, summary ->
            val userCategories = categories.filterNot { it.isSystem }
            val limitByCatId = budgets.associateBy { it.categoryId }
            val spentByCatId = summary.expensesByCategory.associate { it.categoryId to it.totalCentavos }

            val budgeted = userCategories.mapNotNull { cat ->
                val budget = limitByCatId[cat.id] ?: return@mapNotNull null
                CategoryBudgetProgress(
                    category = cat,
                    limitCentavos = budget.monthlyLimitCentavos,
                    spentCentavos = spentByCatId[cat.id] ?: 0L,
                )
            }.sortedWith(compareByDescending<CategoryBudgetProgress> { it.progressFraction }.thenBy { it.category.sortOrder })

            val unbudgeted = userCategories
                .filter { it.id !in limitByCatId }
                .map { cat ->
                    UnbudgetedCategorySpend(
                        category = cat,
                        spentCentavos = spentByCatId[cat.id] ?: 0L,
                    )
                }
                .sortedWith(compareByDescending<UnbudgetedCategorySpend> { it.spentCentavos }.thenBy { it.category.sortOrder })

            BudgetOverview(
                totalPlannedCentavos = budgeted.sumOf { it.limitCentavos },
                totalBudgetedSpentCentavos = budgeted.sumOf { it.spentCentavos },
                budgetedCategories = budgeted,
                unbudgetedCategories = unbudgeted,
            )
        }
    }
}
