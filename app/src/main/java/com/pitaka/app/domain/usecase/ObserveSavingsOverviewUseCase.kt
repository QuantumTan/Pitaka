package com.pitaka.app.domain.usecase

import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.domain.model.SavingsMonthPoint
import com.pitaka.app.domain.model.SavingsMonthlyFlow
import com.pitaka.app.domain.model.SavingsOverview
import com.pitaka.app.domain.model.SavingsWalletBreakdown
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletCashFlowPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.YearMonth
import java.time.ZoneId

class ObserveSavingsOverviewUseCase(
    private val savingsRepository: SavingsRepository,
    private val transactionRepository: TransactionRepository,
) {
    operator fun invoke(
        currentMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Flow<SavingsOverview> {
        return combine(
            savingsRepository.observeSavingsBreakdown(),
            transactionRepository.observeSavingsWalletCashFlows(),
        ) { breakdowns, savingsTxns ->
            computeSavingsOverview(
                breakdowns = breakdowns,
                savingsTxns = savingsTxns,
                currentMonth = currentMonth,
                zoneId = zoneId,
            )
        }
    }

    companion object {
        fun computeSavingsOverview(
            breakdowns: List<SavingsWalletBreakdown>,
            savingsTxns: List<WalletCashFlowPoint>,
            currentMonth: YearMonth,
            zoneId: ZoneId = ZoneId.systemDefault(),
        ): SavingsOverview {
            val totalOpening = breakdowns.sumOf { it.wallet.openingBalanceCentavos }
            val totalSavings = breakdowns.sumOf { it.walletBalanceCentavos }
            val totalAllocated = breakdowns.sumOf { it.allocatedTotalCentavos }
            val totalUnallocated = breakdowns.sumOf { it.unallocatedCentavos }

            val monthStartMillis = currentMonth.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val monthEndExclusiveMillis = currentMonth.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

            val internalSavingsTransferGroups = savingsTxns
                .asSequence()
                .filter {
                    it.transferGroupId != null &&
                        (it.type == TransactionType.TRANSFER_IN || it.type == TransactionType.TRANSFER_OUT)
                }
                .groupBy { it.transferGroupId!! }
                .filterValues { group ->
                    group.any { it.type == TransactionType.TRANSFER_IN } &&
                        group.any { it.type == TransactionType.TRANSFER_OUT }
                }
                .keys

            var monthAdded = 0L
            var monthWithdrawn = 0L
            for (txn in savingsTxns) {
                if (txn.occurredAtMillis in monthStartMillis until monthEndExclusiveMillis) {
                    val isInternalSavingsTransfer = txn.transferGroupId != null &&
                        txn.transferGroupId in internalSavingsTransferGroups &&
                        (txn.type == TransactionType.TRANSFER_IN || txn.type == TransactionType.TRANSFER_OUT)
                    if (isInternalSavingsTransfer) continue
                    val signed = signedAmountForWallet(txn)
                    if (signed > 0L) monthAdded += signed else monthWithdrawn += -signed
                }
            }

            val months = (5 downTo 0).map { offset -> currentMonth.minusMonths(offset.toLong()) }
            val growthPoints = months.map { ym ->
                val endExclusive = ym.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                val delta = savingsTxns
                    .asSequence()
                    .filter { it.occurredAtMillis < endExclusive }
                    .sumOf { signedAmountForWallet(it) }
                SavingsMonthPoint(
                    yearMonth = ym,
                    balanceCentavos = totalOpening + delta,
                )
            }

            return SavingsOverview(
                totalSavingsCentavos = totalSavings,
                totalAllocatedCentavos = totalAllocated,
                totalUnallocatedCentavos = totalUnallocated,
                thisMonthFlow = SavingsMonthlyFlow(
                    addedCentavos = monthAdded,
                    withdrawnCentavos = monthWithdrawn,
                ),
                growthHistory = growthPoints,
                walletBreakdowns = breakdowns,
            )
        }

        private fun signedAmountForWallet(txn: WalletCashFlowPoint): Long = when (txn.type) {
            TransactionType.INCOME,
            TransactionType.TRANSFER_IN,
            TransactionType.DEBT_BORROWED,
            TransactionType.DEBT_REPAYMENT_IN,
            TransactionType.ADJUSTMENT_IN -> txn.amountCentavos

            TransactionType.EXPENSE,
            TransactionType.TRANSFER_OUT,
            TransactionType.DEBT_LENT,
            TransactionType.DEBT_REPAYMENT_OUT,
            TransactionType.ADJUSTMENT_OUT -> -txn.amountCentavos
        }
    }
}
