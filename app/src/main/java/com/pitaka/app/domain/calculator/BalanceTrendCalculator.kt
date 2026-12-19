package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.TransactionRecord
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

data class BalanceTrendPoint(
    val yearMonth: YearMonth,
    val assetsCentavos: Long,
    val liabilitiesCentavos: Long,
    val netWorthCentavos: Long,
)

/**
 * Reconstructs exact month-end Assets, Credit Liabilities, and Net Worth points
 * by rolling back real ledger deltas from each included wallet's current balance.
 */
object BalanceTrendCalculator {

    fun computeMonthlyTrend(
        wallets: List<WalletWithBalance>,
        recordsSinceStart: List<TransactionRecord>,
        anchorMonth: YearMonth,
        monthCount: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<BalanceTrendPoint> {
        if (monthCount <= 0) return emptyList()
        val includedWallets = wallets.filter { !it.wallet.isArchived && !it.wallet.excludeFromTotal }
        if (includedWallets.isEmpty()) return emptyList()

        val includedIds = includedWallets.mapTo(hashSetOf()) { it.wallet.id }
        val walletKindById = includedWallets.associate { it.wallet.id to it.wallet.kind }
        val runningBalances = includedWallets.associate { it.wallet.id to it.balanceCentavos }.toMutableMap()

        val monthsDesc = (0 until monthCount).map { offset -> anchorMonth.minusMonths(offset.toLong()) }
        val recordsByMonth = recordsSinceStart
            .filter { it.walletId in includedIds }
            .groupBy { YearMonth.from(Instant.ofEpochMilli(it.occurredAtMillis).atZone(zoneId).toLocalDate()) }

        // First roll back any transactions occurring strictly AFTER anchorMonth
        for ((recordMonth, monthRecords) in recordsByMonth) {
            if (recordMonth > anchorMonth) {
                for (rec in monthRecords) {
                    val prev = runningBalances[rec.walletId] ?: 0L
                    runningBalances[rec.walletId] = prev - signedDelta(rec)
                }
            }
        }

        val pointsReversed = ArrayList<BalanceTrendPoint>(monthCount)
        for (month in monthsDesc) {
            var assets = 0L
            var liabilities = 0L
            for ((walletId, bal) in runningBalances) {
                if (walletKindById[walletId] == WalletKind.CREDIT_CARD) {
                    if (bal > 0L) {
                        assets += bal
                    } else if (bal < 0L) {
                        liabilities += -bal
                    }
                } else {
                    assets += bal
                }
            }
            pointsReversed.add(
                BalanceTrendPoint(
                    yearMonth = month,
                    assetsCentavos = assets,
                    liabilitiesCentavos = liabilities,
                    netWorthCentavos = assets - liabilities,
                ),
            )
            // Roll back this month's records to arrive at the end of the previous month
            val monthRecords = recordsByMonth[month].orEmpty()
            for (rec in monthRecords) {
                val prev = runningBalances[rec.walletId] ?: 0L
                runningBalances[rec.walletId] = prev - signedDelta(rec)
            }
        }

        return pointsReversed.asReversed()
    }

    private fun signedDelta(record: TransactionRecord): Long = when (record.type) {
        TransactionType.INCOME,
        TransactionType.TRANSFER_IN,
        TransactionType.DEBT_BORROWED,
        TransactionType.DEBT_REPAYMENT_IN,
        TransactionType.ADJUSTMENT_IN -> record.amountCentavos

        TransactionType.EXPENSE,
        TransactionType.TRANSFER_OUT,
        TransactionType.DEBT_LENT,
        TransactionType.DEBT_REPAYMENT_OUT,
        TransactionType.ADJUSTMENT_OUT -> -record.amountCentavos
    }
}
