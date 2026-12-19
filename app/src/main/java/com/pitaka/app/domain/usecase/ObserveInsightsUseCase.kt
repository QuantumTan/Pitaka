package com.pitaka.app.domain.usecase

import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.InsightsOverview
import com.pitaka.app.domain.model.InsightsRange
import com.pitaka.app.domain.model.MonthlyCashFlowPoint
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.TransactionRecord
import com.pitaka.app.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Aggregates real ledger transactions into multi-month cash-flow trends,
 * per-category expense totals, and day-by-day spending pace.
 */
class ObserveInsightsUseCase(
    private val transactionRepository: TransactionRepository,
) {
    operator fun invoke(
        anchorMonth: YearMonth,
        selectedMonth: YearMonth,
        range: InsightsRange = InsightsRange.SIX_MONTHS,
        walletId: String? = null,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Flow<InsightsOverview> {
        return observeWindowRecords(anchorMonth = anchorMonth, range = range, zoneId = zoneId)
            .map { records ->
                computeInsightsOverview(
                    records = records,
                    anchorMonth = anchorMonth,
                    selectedMonth = selectedMonth,
                    range = range,
                    zoneId = zoneId,
                    walletId = walletId,
                )
            }
    }

    /**
     * Streams raw transactions from the start of [startMonth] through [Long.MAX_VALUE],
     * ensuring balance-trend rollbacks see all transactions after any historical anchor month
     * (including transactions up to today and future-dated entries).
     */
    fun observeRecordsFrom(
        startMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Flow<List<TransactionRecord>> {
        val startMillis = startMonth.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return transactionRepository.observeTransactionsInRange(startMillis, Long.MAX_VALUE)
    }

    /**
     * Streams raw transactions covering the full rolling [range] ending at [anchorMonth]
     * (and all subsequent transactions for accurate balance rollbacks), allowing UI interactions
     * like month scrubbing or wallet filtering without re-querying Room.
     */
    fun observeWindowRecords(
        anchorMonth: YearMonth,
        range: InsightsRange,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Flow<List<TransactionRecord>> {
        // Fetch one extra prior month so the earliest month in the window can compute real MoM delta.
        val fetchStartMonth = anchorMonth.minusMonths(range.monthCount.toLong())
        return observeRecordsFrom(startMonth = fetchStartMonth, zoneId = zoneId)
    }

    companion object {
        fun computeInsightsOverview(
            records: List<TransactionRecord>,
            anchorMonth: YearMonth,
            selectedMonth: YearMonth,
            range: InsightsRange,
            zoneId: ZoneId,
            walletId: String? = null,
        ): InsightsOverview {
            val startMonth = anchorMonth.minusMonths((range.monthCount - 1).toLong())
            val effectiveSelected = when {
                selectedMonth < startMonth -> startMonth
                selectedMonth > anchorMonth -> anchorMonth
                else -> selectedMonth
            }

            val series = computeMonthlySeries(
                records = records,
                anchorMonth = anchorMonth,
                monthCount = range.monthCount,
                zoneId = zoneId,
                walletId = walletId,
            )

            // Average across months that have recorded income or expense so new users are not skewed by empty prior months.
            val activeMonths = series.filter { it.incomeCentavos > 0L || it.expenseCentavos > 0L }
            val averageExpense = if (activeMonths.isNotEmpty()) {
                activeMonths.sumOf { it.expenseCentavos } / activeMonths.size
            } else {
                0L
            }

            val selectedSummary = computeMonthlySummary(
                records = records,
                yearMonth = effectiveSelected,
                zoneId = zoneId,
                walletId = walletId,
            )
            val prevMonth = effectiveSelected.minusMonths(1)
            val prevSummary = computeMonthlySummary(
                records = records,
                yearMonth = prevMonth,
                zoneId = zoneId,
                walletId = walletId,
            )
            val hasPrevActivity = prevSummary.expenseCentavos > 0L || prevSummary.incomeCentavos > 0L

            return InsightsOverview(
                range = range,
                anchorMonth = anchorMonth,
                selectedMonth = effectiveSelected,
                monthlySeries = series,
                averageMonthlyExpenseCentavos = averageExpense,
                totalIncomeCentavos = series.sumOf { it.incomeCentavos },
                totalExpenseCentavos = series.sumOf { it.expenseCentavos },
                selectedMonthSummary = selectedSummary,
                selectedMonthDailySpend = computeDailySpendForMonth(
                    records = records,
                    yearMonth = effectiveSelected,
                    zoneId = zoneId,
                    walletId = walletId,
                ),
                previousMonth = if (hasPrevActivity) prevMonth else null,
                previousMonthExpenseCentavos = if (prevSummary.expenseCentavos > 0L) prevSummary.expenseCentavos else null,
                previousMonthIncomeCentavos = if (prevSummary.incomeCentavos > 0L) prevSummary.incomeCentavos else null,
            )
        }

        fun computeMonthlySeries(
            records: List<TransactionRecord>,
            anchorMonth: YearMonth,
            monthCount: Int,
            zoneId: ZoneId,
            walletId: String? = null,
        ): List<MonthlyCashFlowPoint> {
            require(monthCount > 0) { "monthCount must be positive" }
            val months = ((monthCount - 1) downTo 0).map { offset ->
                anchorMonth.minusMonths(offset.toLong())
            }
            val startMonth = months.first()
            val incomeByMonth = HashMap<YearMonth, Long>(monthCount)
            val expenseByMonth = HashMap<YearMonth, Long>(monthCount)

            for (record in records) {
                if (walletId != null && record.walletId != walletId) continue
                if (record.type != TransactionType.INCOME && record.type != TransactionType.EXPENSE) continue

                val ym = YearMonth.from(Instant.ofEpochMilli(record.occurredAtMillis).atZone(zoneId))
                if (ym < startMonth || ym > anchorMonth) continue

                when (record.type) {
                    TransactionType.INCOME -> {
                        incomeByMonth[ym] = (incomeByMonth[ym] ?: 0L) + record.amountCentavos
                    }
                    TransactionType.EXPENSE -> {
                        expenseByMonth[ym] = (expenseByMonth[ym] ?: 0L) + record.amountCentavos
                    }
                    else -> Unit
                }
            }

            return months.map { ym ->
                MonthlyCashFlowPoint(
                    yearMonth = ym,
                    incomeCentavos = incomeByMonth[ym] ?: 0L,
                    expenseCentavos = expenseByMonth[ym] ?: 0L,
                )
            }
        }

        fun computeMonthlySummary(
            records: List<TransactionRecord>,
            yearMonth: YearMonth,
            zoneId: ZoneId,
            walletId: String? = null,
        ): MonthlySummary {
            var incomeTotal = 0L
            var expenseTotal = 0L
            val categoryTotals = LinkedHashMap<String, Pair<String, Long>>()

            for (record in records) {
                if (walletId != null && record.walletId != walletId) continue
                if (record.type != TransactionType.INCOME && record.type != TransactionType.EXPENSE) continue

                val ym = YearMonth.from(Instant.ofEpochMilli(record.occurredAtMillis).atZone(zoneId))
                if (ym != yearMonth) continue

                when (record.type) {
                    TransactionType.INCOME -> incomeTotal += record.amountCentavos
                    TransactionType.EXPENSE -> {
                        expenseTotal += record.amountCentavos
                        val catId = record.categoryId
                        if (catId != null) {
                            val current = categoryTotals[catId]
                            val catName = record.categoryName ?: current?.first ?: "Uncategorized"
                            categoryTotals[catId] = catName to ((current?.second ?: 0L) + record.amountCentavos)
                        }
                    }
                    else -> Unit
                }
            }

            val categories = categoryTotals.entries
                .map { (catId, nameAndTotal) ->
                    CategorySpend(
                        categoryId = catId,
                        categoryName = nameAndTotal.first,
                        totalCentavos = nameAndTotal.second,
                    )
                }
                .sortedWith(compareByDescending<CategorySpend> { it.totalCentavos }.thenBy { it.categoryName })

            return MonthlySummary(
                incomeCentavos = incomeTotal,
                expenseCentavos = expenseTotal,
                expensesByCategory = categories,
            )
        }

        fun computeDailySpendForMonth(
            records: List<TransactionRecord>,
            yearMonth: YearMonth,
            zoneId: ZoneId,
            walletId: String? = null,
        ): List<DailySpendPoint> {
            val daysInMonth = yearMonth.lengthOfMonth()
            val expensesByDay = LongArray(daysInMonth)
            val incomeByDay = LongArray(daysInMonth)

            for (record in records) {
                if (walletId != null && record.walletId != walletId) continue
                if (record.type != TransactionType.INCOME && record.type != TransactionType.EXPENSE) continue

                val localDate = Instant.ofEpochMilli(record.occurredAtMillis).atZone(zoneId).toLocalDate()
                if (YearMonth.from(localDate) != yearMonth) continue

                val idx = localDate.dayOfMonth - 1
                when (record.type) {
                    TransactionType.EXPENSE -> expensesByDay[idx] += record.amountCentavos
                    TransactionType.INCOME -> incomeByDay[idx] += record.amountCentavos
                    else -> Unit
                }
            }

            return (1..daysInMonth).map { day ->
                val date: LocalDate = yearMonth.atDay(day)
                val idx = day - 1
                DailySpendPoint(
                    date = date,
                    expenseCentavos = expensesByDay[idx],
                    incomeCentavos = incomeByDay[idx],
                )
            }
        }
    }
}
