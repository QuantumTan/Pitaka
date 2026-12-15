package com.pitaka.app.data.repository

import androidx.room.withTransaction
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.SavingsGoalAllocationEntity
import com.pitaka.app.data.local.entity.TransactionEntity
import com.pitaka.app.data.local.mapper.toCashFlowPoint
import com.pitaka.app.data.local.mapper.toDomain
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.RecentTransaction
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.TransactionRecord
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletCashFlowPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

class TransactionRepository(
    private val database: PitakaDatabase,
) {
    private val walletDao = database.walletDao()
    private val savingsGoalDao = database.savingsGoalDao()
    private val transactionDao = database.transactionDao()
    private val debtDao = database.debtDao()
    private val savingsGuard = SavingsAllocationGuard(walletDao, savingsGoalDao)

    fun observeRecentTransactions(limit: Int = 10): Flow<List<RecentTransaction>> {
        return transactionDao.observeRecent(limit).map { rows ->
            rows.map { it.toDomain() }
        }
    }

    fun observeTransactionsInMonth(
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.of("UTC"),
    ): Flow<List<TransactionRecord>> {
        val startMillis = yearMonth.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endExclusiveMillis = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return transactionDao.observeInRange(startMillis, endExclusiveMillis).map { rows ->
            rows.map { it.toDomain() }
        }
    }

    fun observeSavingsWalletCashFlows(): Flow<List<WalletCashFlowPoint>> {
        return transactionDao.observeSavingsWalletTransactions().map { rows ->
            rows.map { it.toCashFlowPoint() }
        }
    }

    fun observeMonthlySummary(
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.of("UTC"),
    ): Flow<MonthlySummary> {
        val startMillis = yearMonth.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endExclusiveMillis = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return combine(
            transactionDao.observeMonthlyTotals(startMillis, endExclusiveMillis),
            transactionDao.observeCategoryExpenses(startMillis, endExclusiveMillis),
        ) { totals, categories ->
            MonthlySummary(
                incomeCentavos = totals.incomeCentavos,
                expenseCentavos = totals.expenseCentavos,
                expensesByCategory = categories.map {
                    CategorySpend(
                        categoryId = it.categoryId,
                        categoryName = it.categoryName,
                        totalCentavos = it.totalCentavos,
                    )
                },
            )
        }
    }

    suspend fun recordExpense(
        walletId: String,
        categoryId: String,
        amountCentavos: Long,
        note: String,
        occurredAtMillis: Long,
        nowMillis: Long = occurredAtMillis,
    ): String {
        require(amountCentavos > 0L) { "Expense amount must be greater than zero" }
        val id = newId()
        database.withTransaction {
            transactionDao.insert(
                TransactionEntity(
                    id = id,
                    type = TransactionType.EXPENSE,
                    amountCentavos = amountCentavos,
                    walletId = walletId,
                    categoryId = categoryId,
                    transferGroupId = null,
                    billOccurrenceId = null,
                    debtPaymentId = null,
                    note = note.trim(),
                    occurredAtMillis = occurredAtMillis,
                    createdAtMillis = nowMillis,
                ),
            )
            savingsGuard.assertWithinBalance(walletId)
        }
        return id
    }

    suspend fun recordIncome(
        walletId: String,
        categoryId: String,
        amountCentavos: Long,
        note: String,
        occurredAtMillis: Long,
        nowMillis: Long = occurredAtMillis,
    ): String {
        require(amountCentavos > 0L) { "Income amount must be greater than zero" }
        val id = newId()
        transactionDao.insert(
            TransactionEntity(
                id = id,
                type = TransactionType.INCOME,
                amountCentavos = amountCentavos,
                walletId = walletId,
                categoryId = categoryId,
                transferGroupId = null,
                billOccurrenceId = null,
                debtPaymentId = null,
                note = note.trim(),
                occurredAtMillis = occurredAtMillis,
                createdAtMillis = nowMillis,
            ),
        )
        return id
    }

    suspend fun updateTransactionAmount(
        transactionId: String,
        newAmountCentavos: Long,
    ) {
        require(newAmountCentavos > 0L) { "Amount must be greater than zero" }
        database.withTransaction {
            val existing = requireNotNull(transactionDao.getById(transactionId)) {
                "Transaction not found"
            }
            require(existing.transferGroupId == null && existing.debtPaymentId == null) {
                "Linked transfer or utang payment amounts must be edited via their dedicated flow"
            }
            transactionDao.updateAmount(transactionId, newAmountCentavos)
            savingsGuard.assertWithinBalance(existing.walletId)
        }
    }

    suspend fun updateTransaction(
        transactionId: String,
        amountCentavos: Long,
        walletId: String,
        categoryId: String?,
        note: String,
        occurredAtMillis: Long,
    ) {
        require(amountCentavos > 0L) { "Amount must be greater than zero" }
        database.withTransaction {
            val existing = requireNotNull(transactionDao.getById(transactionId)) {
                "Transaction not found"
            }
            require(existing.transferGroupId == null && existing.debtPaymentId == null) {
                "Linked transfers and utang payments must be edited through their dedicated view"
            }
            if (existing.type == TransactionType.EXPENSE || existing.type == TransactionType.INCOME) {
                require(!categoryId.isNullOrBlank()) { "Category is required" }
            }
            requireNotNull(walletDao.getById(walletId)) { "Wallet not found" }

            transactionDao.updateFull(
                id = transactionId,
                amountCentavos = amountCentavos,
                walletId = walletId,
                categoryId = categoryId,
                note = note.trim(),
                occurredAtMillis = occurredAtMillis,
            )
            savingsGuard.assertWithinBalance(existing.walletId)
            if (walletId != existing.walletId) {
                savingsGuard.assertWithinBalance(walletId)
            }
        }
    }

    suspend fun recordTransfer(
        fromWalletId: String,
        toWalletId: String,
        amountCentavos: Long,
        feeCentavos: Long = 0L,
        note: String,
        occurredAtMillis: Long,
        targetGoalId: String? = null,
        sourceGoalId: String? = null,
        nowMillis: Long = occurredAtMillis,
    ): String {
        require(fromWalletId != toWalletId) { "Source and destination wallets must differ" }
        require(amountCentavos > 0L) { "Transfer amount must be greater than zero" }
        require(feeCentavos >= 0L) { "Transfer fee cannot be negative" }

        val groupId = newId()
        val trimmedNote = note.trim()

        database.withTransaction {
            if (targetGoalId != null) {
                val targetGoal = requireNotNull(savingsGoalDao.getGoalById(targetGoalId)) {
                    "Target savings goal not found"
                }
                require(targetGoal.walletId == toWalletId) {
                    "Target savings goal does not belong to destination wallet"
                }
            }
            if (sourceGoalId != null) {
                val sourceGoal = requireNotNull(savingsGoalDao.getGoalById(sourceGoalId)) {
                    "Source savings goal not found"
                }
                require(sourceGoal.walletId == fromWalletId) {
                    "Source savings goal does not belong to sending wallet"
                }
                val currentGoalAllocated = savingsGoalDao.getGoalAllocatedCentavos(sourceGoalId)
                require(amountCentavos <= currentGoalAllocated) {
                    "Withdrawal exceeds this goal's allocated balance"
                }
            }

            val txns = buildList {
                add(
                    TransactionEntity(
                        id = newId(),
                        type = TransactionType.TRANSFER_OUT,
                        amountCentavos = amountCentavos,
                        walletId = fromWalletId,
                        categoryId = null,
                        transferGroupId = groupId,
                        billOccurrenceId = null,
                        debtPaymentId = null,
                        note = trimmedNote,
                        occurredAtMillis = occurredAtMillis,
                        createdAtMillis = nowMillis,
                    ),
                )
                add(
                    TransactionEntity(
                        id = newId(),
                        type = TransactionType.TRANSFER_IN,
                        amountCentavos = amountCentavos,
                        walletId = toWalletId,
                        categoryId = null,
                        transferGroupId = groupId,
                        billOccurrenceId = null,
                        debtPaymentId = null,
                        note = trimmedNote,
                        occurredAtMillis = occurredAtMillis,
                        createdAtMillis = nowMillis,
                    ),
                )
                if (feeCentavos > 0L) {
                    add(
                        TransactionEntity(
                            id = newId(),
                            type = TransactionType.EXPENSE,
                            amountCentavos = feeCentavos,
                            walletId = fromWalletId,
                            categoryId = StarterIds.CAT_EXPENSE_TRANSFER_FEES_ID,
                            transferGroupId = groupId,
                            billOccurrenceId = null,
                            debtPaymentId = null,
                            note = trimmedNote.ifEmpty { "Transfer fee" },
                            occurredAtMillis = occurredAtMillis,
                            createdAtMillis = nowMillis,
                        ),
                    )
                }
            }
            transactionDao.insertAll(txns)

            if (targetGoalId != null) {
                savingsGoalDao.insertAllocation(
                    SavingsGoalAllocationEntity(
                        id = newId(),
                        goalId = targetGoalId,
                        amountCentavos = amountCentavos,
                        direction = GoalAllocationDirection.ALLOCATE,
                        linkedTransferGroupId = groupId,
                        note = trimmedNote,
                        occurredAtMillis = occurredAtMillis,
                    ),
                )
            }
            if (sourceGoalId != null) {
                savingsGoalDao.insertAllocation(
                    SavingsGoalAllocationEntity(
                        id = newId(),
                        goalId = sourceGoalId,
                        amountCentavos = amountCentavos,
                        direction = GoalAllocationDirection.RELEASE,
                        linkedTransferGroupId = groupId,
                        note = trimmedNote,
                        occurredAtMillis = occurredAtMillis,
                    ),
                )
            }

            savingsGuard.assertWithinBalance(fromWalletId)
            savingsGuard.assertWithinBalance(toWalletId)
        }
        return groupId
    }

    suspend fun updateTransferGroup(
        transferGroupId: String,
        amountCentavos: Long,
        feeCentavos: Long,
        note: String,
        occurredAtMillis: Long,
    ) {
        require(amountCentavos > 0L) { "Transfer amount must be greater than zero" }
        require(feeCentavos >= 0L) { "Transfer fee cannot be negative" }
        val trimmedNote = note.trim()

        database.withTransaction {
            val legs = transactionDao.getByTransferGroup(transferGroupId)
            val outLeg = requireNotNull(legs.firstOrNull { it.type == TransactionType.TRANSFER_OUT }) {
                "Transfer not found"
            }
            val inLeg = requireNotNull(legs.firstOrNull { it.type == TransactionType.TRANSFER_IN }) {
                "Transfer destination leg not found"
            }
            val feeLeg = legs.firstOrNull { it.type == TransactionType.EXPENSE }

            transactionDao.updateFull(
                id = outLeg.id,
                amountCentavos = amountCentavos,
                walletId = outLeg.walletId,
                categoryId = null,
                note = trimmedNote,
                occurredAtMillis = occurredAtMillis,
            )
            transactionDao.updateFull(
                id = inLeg.id,
                amountCentavos = amountCentavos,
                walletId = inLeg.walletId,
                categoryId = null,
                note = trimmedNote,
                occurredAtMillis = occurredAtMillis,
            )

            when {
                feeCentavos > 0L && feeLeg != null -> {
                    transactionDao.updateFull(
                        id = feeLeg.id,
                        amountCentavos = feeCentavos,
                        walletId = outLeg.walletId,
                        categoryId = StarterIds.CAT_EXPENSE_TRANSFER_FEES_ID,
                        note = trimmedNote.ifEmpty { "Transfer fee" },
                        occurredAtMillis = occurredAtMillis,
                    )
                }
                feeCentavos > 0L && feeLeg == null -> {
                    transactionDao.insert(
                        TransactionEntity(
                            id = newId(),
                            type = TransactionType.EXPENSE,
                            amountCentavos = feeCentavos,
                            walletId = outLeg.walletId,
                            categoryId = StarterIds.CAT_EXPENSE_TRANSFER_FEES_ID,
                            transferGroupId = transferGroupId,
                            billOccurrenceId = null,
                            debtPaymentId = null,
                            note = trimmedNote.ifEmpty { "Transfer fee" },
                            occurredAtMillis = occurredAtMillis,
                            createdAtMillis = outLeg.createdAtMillis,
                        ),
                    )
                }
                feeCentavos == 0L && feeLeg != null -> {
                    transactionDao.deleteById(feeLeg.id)
                }
            }

            savingsGuard.assertWithinBalance(outLeg.walletId)
            savingsGuard.assertWithinBalance(inLeg.walletId)
        }
    }

    suspend fun deleteTransaction(transactionId: String) {
        database.withTransaction {
            val existing = transactionDao.getById(transactionId) ?: return@withTransaction
            val transferGroupId = existing.transferGroupId
            val debtPaymentId = existing.debtPaymentId

            when {
                transferGroupId != null -> {
                    val affectedWallets = transactionDao.getByTransferGroup(transferGroupId)
                        .map { it.walletId }
                        .distinct()
                    savingsGoalDao.deleteAllocationsByTransferGroup(transferGroupId)
                    transactionDao.deleteByTransferGroup(transferGroupId)
                    affectedWallets.forEach { savingsGuard.assertWithinBalance(it) }
                }
                debtPaymentId != null -> {
                    deleteDebtPaymentInTransaction(debtDao, debtPaymentId)
                    savingsGuard.assertWithinBalance(existing.walletId)
                }
                else -> {
                    transactionDao.deleteById(transactionId)
                    savingsGuard.assertWithinBalance(existing.walletId)
                }
            }
        }
    }

    suspend fun deleteTransferGroup(transferGroupId: String) {
        database.withTransaction {
            val affectedWallets = transactionDao.getByTransferGroup(transferGroupId)
                .map { it.walletId }
                .distinct()
            savingsGoalDao.deleteAllocationsByTransferGroup(transferGroupId)
            transactionDao.deleteByTransferGroup(transferGroupId)
            affectedWallets.forEach { savingsGuard.assertWithinBalance(it) }
        }
    }

    private fun newId(): String = UUID.randomUUID().toString()
}
