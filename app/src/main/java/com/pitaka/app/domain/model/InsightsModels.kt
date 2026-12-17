package com.pitaka.app.domain.model

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

/**
 * Aggregated monthly income and expense cash-flow point for multi-month trend graphs.
 * Excludes wallet transfers, debt movements, and balance adjustments.
 */
data class MonthlyCashFlowPoint(
    val yearMonth: YearMonth,
    val incomeCentavos: Long,
    val expenseCentavos: Long,
) {
    val netCentavos: Long
        get() = incomeCentavos - expenseCentavos

    /** Percentage of monthly income kept after expenses, or null when income is zero. */
    val savingsRatePercent: Int?
        get() = if (incomeCentavos > 0L) {
            ((netCentavos.toDouble() / incomeCentavos.toDouble()) * 100.0).roundToInt()
        } else {
            null
        }
}

/**
 * Single calendar day's expense and income totals inside a month.
 */
data class DailySpendPoint(
    val date: LocalDate,
    val expenseCentavos: Long,
    val incomeCentavos: Long,
)

/**
 * Supported rolling month windows on the Insights screen.
 */
enum class InsightsRange(
    val monthCount: Int,
    val label: String,
) {
    SIX_MONTHS(6, "6M"),
    TWELVE_MONTHS(12, "12M"),
}

/**
 * Complete analytics snapshot for a rolling window and selected focus month.
 */
data class InsightsOverview(
    val range: InsightsRange,
    val anchorMonth: YearMonth,
    val selectedMonth: YearMonth,
    val monthlySeries: List<MonthlyCashFlowPoint>,
    val averageMonthlyExpenseCentavos: Long,
    val totalIncomeCentavos: Long,
    val totalExpenseCentavos: Long,
    val selectedMonthSummary: MonthlySummary,
    val selectedMonthDailySpend: List<DailySpendPoint>,
    val previousMonth: YearMonth? = null,
    val previousMonthExpenseCentavos: Long? = null,
    val previousMonthIncomeCentavos: Long? = null,
) {
    val totalNetCentavos: Long
        get() = totalIncomeCentavos - totalExpenseCentavos

    /** Real month-over-month expense change in centavos, or null when prior month had no expenses. */
    val expenseDeltaCentavos: Long?
        get() {
            val prev = previousMonthExpenseCentavos ?: return null
            if (prev <= 0L) return null
            return selectedMonthSummary.expenseCentavos - prev
        }

    /** Real month-over-month expense percentage change, or null when prior month had no expenses. */
    val expenseDeltaPercent: Int?
        get() {
            val prev = previousMonthExpenseCentavos ?: return null
            if (prev <= 0L) return null
            val diff = selectedMonthSummary.expenseCentavos - prev
            return ((diff.toDouble() / prev.toDouble()) * 100.0).roundToInt()
        }
}
