package com.pitaka.app.domain.usecase

import com.pitaka.app.data.repository.BudgetRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.BudgetOverview
import com.pitaka.app.domain.model.BudgetPeriod
import com.pitaka.app.domain.model.CategoryBudgetProgress
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.UnbudgetedCategorySpend
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

class ObserveBudgetOverviewUseCase(
    private val walletRepository: WalletRepository,
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository? = null,
) {
    private data class PeriodWindow(
        val currentStartMillis: Long,
        val currentEndExclusiveMillis: Long,
        val prevStartMillis: Long,
        val prevEndExclusiveMillis: Long,
    )

    operator fun invoke(
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zoneId),
    ): Flow<BudgetOverview> {
        val prevMonth = yearMonth.minusMonths(1)
        val nextMonth = yearMonth.plusMonths(1)
        val refDate = if (YearMonth.from(today) == yearMonth) today else yearMonth.atEndOfMonth()

        val monthStart = yearMonth.atDay(1)
        val nextMonthStart = nextMonth.atDay(1)
        val prevMonthStart = prevMonth.atDay(1)

        val weekStart = refDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekEndExclusive = weekStart.plusDays(7)
        val prevWeekStart = weekStart.minusDays(7)

        val windowStartMillis = minOf(prevMonthStart, prevWeekStart).toEpochStartMillis(zoneId)
        val windowEndExclusiveMillis = maxOf(nextMonthStart, weekEndExclusive).toEpochStartMillis(zoneId)

        val monthlyWindow = PeriodWindow(
            currentStartMillis = monthStart.toEpochStartMillis(zoneId),
            currentEndExclusiveMillis = nextMonthStart.toEpochStartMillis(zoneId),
            prevStartMillis = prevMonthStart.toEpochStartMillis(zoneId),
            prevEndExclusiveMillis = monthStart.toEpochStartMillis(zoneId),
        )
        val semiMonthlyWindow = if (refDate.dayOfMonth <= 15) {
            val midMonth = yearMonth.atDay(16)
            val prevMidMonth = prevMonth.atDay(16)
            PeriodWindow(
                currentStartMillis = monthStart.toEpochStartMillis(zoneId),
                currentEndExclusiveMillis = midMonth.toEpochStartMillis(zoneId),
                prevStartMillis = prevMidMonth.toEpochStartMillis(zoneId),
                prevEndExclusiveMillis = monthStart.toEpochStartMillis(zoneId),
            )
        } else {
            val midMonth = yearMonth.atDay(16)
            PeriodWindow(
                currentStartMillis = midMonth.toEpochStartMillis(zoneId),
                currentEndExclusiveMillis = nextMonthStart.toEpochStartMillis(zoneId),
                prevStartMillis = monthStart.toEpochStartMillis(zoneId),
                prevEndExclusiveMillis = midMonth.toEpochStartMillis(zoneId),
            )
        }
        val weeklyWindow = PeriodWindow(
            currentStartMillis = weekStart.toEpochStartMillis(zoneId),
            currentEndExclusiveMillis = weekEndExclusive.toEpochStartMillis(zoneId),
            prevStartMillis = prevWeekStart.toEpochStartMillis(zoneId),
            prevEndExclusiveMillis = weekStart.toEpochStartMillis(zoneId),
        )

        fun windowFor(periodType: BudgetPeriod): PeriodWindow = when (periodType) {
            BudgetPeriod.MONTHLY -> monthlyWindow
            BudgetPeriod.SEMI_MONTHLY -> semiMonthlyWindow
            BudgetPeriod.WEEKLY -> weeklyWindow
        }

        return combine(
            walletRepository.observeCategories(CategoryDirection.EXPENSE),
            budgetRepository.observeBudgets(),
            transactionRepository.observeTransactionsInRange(windowStartMillis, windowEndExclusiveMillis),
            settingsRepository?.overallMonthlyBudgetCapCentavos ?: flowOf(null),
        ) { categories, budgets, records, overallCap ->
            val expenseRecords = records.filter { it.type == TransactionType.EXPENSE }

            val currentSpendByPeriod = HashMap<BudgetPeriod, Map<String, Long>>(BudgetPeriod.entries.size)
            val prevSpendByPeriod = HashMap<BudgetPeriod, Map<String, Long>>(BudgetPeriod.entries.size)
            val hasPriorActivityByPeriod = HashMap<BudgetPeriod, Boolean>(BudgetPeriod.entries.size)

            for (period in BudgetPeriod.entries) {
                val win = windowFor(period)
                val currMap = HashMap<String, Long>()
                val prevMap = HashMap<String, Long>()
                var hasPrior = false
                for (rec in expenseRecords) {
                    val t = rec.occurredAtMillis
                    if (t >= win.currentStartMillis && t < win.currentEndExclusiveMillis) {
                        val catId = rec.categoryId
                        if (catId != null) {
                            currMap[catId] = (currMap[catId] ?: 0L) + rec.amountCentavos
                        }
                    } else if (t >= win.prevStartMillis && t < win.prevEndExclusiveMillis) {
                        hasPrior = true
                        val catId = rec.categoryId
                        if (catId != null) {
                            prevMap[catId] = (prevMap[catId] ?: 0L) + rec.amountCentavos
                        }
                    }
                }
                currentSpendByPeriod[period] = currMap
                prevSpendByPeriod[period] = prevMap
                hasPriorActivityByPeriod[period] = hasPrior
            }

            val monthlySpentByCatId = currentSpendByPeriod[BudgetPeriod.MONTHLY].orEmpty()
            val totalMonthlyExpense = expenseRecords
                .asSequence()
                .filter { it.occurredAtMillis >= monthlyWindow.currentStartMillis && it.occurredAtMillis < monthlyWindow.currentEndExclusiveMillis }
                .sumOf { it.amountCentavos }

            val userCategories = categories.filterNot { it.isSystem }
            val limitByCatId = budgets.associateBy { it.categoryId }

            val budgeted = userCategories.mapNotNull { cat ->
                val budget = limitByCatId[cat.id] ?: return@mapNotNull null
                val spent = currentSpendByPeriod[budget.periodType]?.get(cat.id) ?: 0L
                val hasPriorActivity = hasPriorActivityByPeriod[budget.periodType] == true
                val rollover = if (budget.rolloverEnabled && hasPriorActivity) {
                    val prevSpent = prevSpendByPeriod[budget.periodType]?.get(cat.id) ?: 0L
                    (budget.monthlyLimitCentavos - prevSpent).coerceAtLeast(0L)
                } else {
                    0L
                }
                CategoryBudgetProgress(
                    category = cat,
                    limitCentavos = budget.monthlyLimitCentavos,
                    spentCentavos = spent,
                    periodType = budget.periodType,
                    rolloverEnabled = budget.rolloverEnabled,
                    rolloverCentavos = rollover,
                )
            }.sortedWith(compareByDescending<CategoryBudgetProgress> { it.progressFraction }.thenBy { it.category.sortOrder })

            val unbudgeted = userCategories
                .filter { it.id !in limitByCatId }
                .map { cat ->
                    UnbudgetedCategorySpend(
                        category = cat,
                        spentCentavos = monthlySpentByCatId[cat.id] ?: 0L,
                    )
                }
                .sortedWith(compareByDescending<UnbudgetedCategorySpend> { it.spentCentavos }.thenBy { it.category.sortOrder })

            BudgetOverview(
                totalPlannedCentavos = budgeted.sumOf { it.effectiveLimitCentavos },
                totalBudgetedSpentCentavos = budgeted.sumOf { it.spentCentavos },
                budgetedCategories = budgeted,
                unbudgetedCategories = unbudgeted,
                overallCapCentavos = overallCap,
                totalPeriodExpenseCentavos = totalMonthlyExpense,
            )
        }
    }

    private fun LocalDate.toEpochStartMillis(zoneId: ZoneId): Long =
        atStartOfDay(zoneId).toInstant().toEpochMilli()
}
