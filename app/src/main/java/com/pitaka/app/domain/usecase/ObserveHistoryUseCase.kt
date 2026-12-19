package com.pitaka.app.domain.usecase

import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryFilter
import com.pitaka.app.domain.model.HistoryTypeFilter
import com.pitaka.app.domain.model.Label
import com.pitaka.app.domain.model.LedgerPeriodMode
import com.pitaka.app.domain.model.TransactionRecord
import com.pitaka.app.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

class ObserveHistoryUseCase(
    private val transactionRepository: TransactionRepository,
) {
    operator fun invoke(
        yearMonth: YearMonth,
        filter: HistoryFilter = HistoryFilter(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Flow<List<HistoryEntry>> {
        return transactionRepository.observeTransactionsInMonth(yearMonth, zoneId).map { rows ->
            transformAndFilter(rows, filter, zoneId)
        }
    }

    companion object {
        fun transformAndFilter(
            rows: List<TransactionRecord>,
            filter: HistoryFilter,
            zoneId: ZoneId = ZoneId.systemDefault(),
            labelsByTransactionId: Map<String, List<Label>> = emptyMap(),
        ): List<HistoryEntry> {
            val rawEntries: List<HistoryEntry> =
                if (filter.type == HistoryTypeFilter.EXPENSES || filter.categoryId != null || filter.labelId != null) {
                    rows.map { it.toSingleEntry(labelsByTransactionId[it.id].orEmpty()) }
                } else {
                    val groupedTransfers = rows
                        .filter { it.transferGroupId != null }
                        .groupBy { it.transferGroupId!! }
                    val emittedGroups = hashSetOf<String>()

                    buildList {
                        for (row in rows) {
                            val groupId = row.transferGroupId
                            if (groupId != null) {
                                if (!emittedGroups.add(groupId)) continue
                                val legs = groupedTransfers[groupId].orEmpty()
                                val outLeg = legs.firstOrNull { it.type == TransactionType.TRANSFER_OUT }
                                val inLeg = legs.firstOrNull { it.type == TransactionType.TRANSFER_IN }
                                val feeLeg = legs.firstOrNull { it.type == TransactionType.EXPENSE }
                                if (outLeg != null && inLeg != null) {
                                    add(
                                        HistoryEntry.Transfer(
                                            transferGroupId = groupId,
                                            fromWalletId = outLeg.walletId,
                                            fromWalletName = outLeg.walletName,
                                            toWalletId = inLeg.walletId,
                                            toWalletName = inLeg.walletName,
                                            amountCentavos = outLeg.amountCentavos,
                                            feeCentavos = feeLeg?.amountCentavos ?: 0L,
                                            note = outLeg.note,
                                            occurredAtMillis = outLeg.occurredAtMillis,
                                        ),
                                    )
                                } else {
                                    legs.forEach { add(it.toSingleEntry(labelsByTransactionId[it.id].orEmpty())) }
                                }
                            } else {
                                add(row.toSingleEntry(labelsByTransactionId[row.id].orEmpty()))
                            }
                        }
                    }
                }

            val query = filter.query.trim().lowercase(Locale.US)
            return rawEntries.filter { entry ->
                matchesHistoryFilter(entry, filter, query, zoneId)
            }
        }

        private fun TransactionRecord.toSingleEntry(labels: List<Label> = emptyList()): HistoryEntry.Single = HistoryEntry.Single(
            id = id,
            type = type,
            amountCentavos = amountCentavos,
            walletId = walletId,
            walletName = walletName,
            categoryId = categoryId,
            categoryName = categoryName,
            note = note,
            occurredAtMillis = occurredAtMillis,
            billOccurrenceId = billOccurrenceId,
            debtPaymentId = debtPaymentId,
            transferGroupId = transferGroupId,
            receiptFileName = receiptFileName,
            labels = labels,
        )

        private fun matchesHistoryFilter(
            entry: HistoryEntry,
            filter: HistoryFilter,
            normalizedQuery: String,
            zoneId: ZoneId,
        ): Boolean {
            val targetDay = filter.selectedEpochDay
            if (targetDay != null) {
                val entryDay = Instant.ofEpochMilli(entry.occurredAtMillis).atZone(zoneId).toLocalDate().toEpochDay()
                if (entryDay != targetDay) return false
            }

            if (!filter.searchAllMonths && filter.periodMode != LedgerPeriodMode.FULL_MONTH) {
                val dayOfMonth = Instant.ofEpochMilli(entry.occurredAtMillis).atZone(zoneId).toLocalDate().dayOfMonth
                when (filter.periodMode) {
                    LedgerPeriodMode.KINSENAS_FIRST -> if (dayOfMonth > 15) return false
                    LedgerPeriodMode.KINSENAS_SECOND -> if (dayOfMonth <= 15) return false
                    LedgerPeriodMode.FULL_MONTH -> Unit
                }
            }

            val typeMatches = when (filter.type) {
                HistoryTypeFilter.ALL -> true
                HistoryTypeFilter.EXPENSES -> entry is HistoryEntry.Single && entry.type == TransactionType.EXPENSE
                HistoryTypeFilter.INCOME -> entry is HistoryEntry.Single && entry.type == TransactionType.INCOME
                HistoryTypeFilter.TRANSFERS -> entry is HistoryEntry.Transfer ||
                    (entry is HistoryEntry.Single && (entry.type == TransactionType.TRANSFER_OUT || entry.type == TransactionType.TRANSFER_IN))
                HistoryTypeFilter.UTANG -> entry is HistoryEntry.Single && (
                    entry.type == TransactionType.DEBT_BORROWED ||
                        entry.type == TransactionType.DEBT_LENT ||
                        entry.type == TransactionType.DEBT_REPAYMENT_IN ||
                        entry.type == TransactionType.DEBT_REPAYMENT_OUT
                    )
                HistoryTypeFilter.ADJUSTMENTS -> entry is HistoryEntry.Single && (
                    entry.type == TransactionType.ADJUSTMENT_IN ||
                        entry.type == TransactionType.ADJUSTMENT_OUT
                    )
            }
            if (!typeMatches) return false

            if (filter.walletId != null) {
                val walletMatches = when (entry) {
                    is HistoryEntry.Single -> entry.walletId == filter.walletId
                    is HistoryEntry.Transfer ->
                        entry.fromWalletId == filter.walletId || entry.toWalletId == filter.walletId
                }
                if (!walletMatches) return false
            }

            if (filter.categoryId != null) {
                val catMatches = entry is HistoryEntry.Single && entry.categoryId == filter.categoryId
                if (!catMatches) return false
            }

            if (filter.labelId != null) {
                val labelMatches = entry is HistoryEntry.Single && entry.labels.any { it.id == filter.labelId }
                if (!labelMatches) return false
            }

            if (normalizedQuery.isNotEmpty()) {
                val searchable = when (entry) {
                    is HistoryEntry.Single -> listOfNotNull(
                        entry.categoryName,
                        entry.walletName,
                        entry.note,
                        entry.type.name.replace('_', ' '),
                        entry.labels.joinToString(" ") { "#${it.name} ${it.name}" }.takeIf { it.isNotBlank() },
                    ).joinToString(" ").lowercase(Locale.US)

                    is HistoryEntry.Transfer -> listOf(
                        "transfer",
                        entry.fromWalletName,
                        entry.toWalletName,
                        entry.note,
                    ).joinToString(" ").lowercase(Locale.US)
                }
                if (!searchable.contains(normalizedQuery)) return false
            }

            return true
        }
    }
}
