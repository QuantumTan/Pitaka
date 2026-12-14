package com.pitaka.app.data.repository

import androidx.room.withTransaction
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.dao.RecentTransactionRow
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.entity.DebtEntity
import com.pitaka.app.data.local.entity.DebtPaymentEntity
import com.pitaka.app.data.local.entity.PersonEntity
import com.pitaka.app.data.local.entity.SavingsGoalAllocationEntity
import com.pitaka.app.data.local.entity.TransactionEntity
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.data.local.model.BillOccurrenceStatus
import com.pitaka.app.data.local.model.CategoryDirection
import com.pitaka.app.data.local.model.DebtDirection
import com.pitaka.app.data.local.model.DebtStatus
import com.pitaka.app.data.local.model.GoalAllocationDirection
import com.pitaka.app.data.local.model.TransactionType
import com.pitaka.app.data.local.model.WalletKind
import com.pitaka.app.domain.CategorySpend
import com.pitaka.app.domain.DebtWithBalance
import com.pitaka.app.domain.HistoryEntry
import com.pitaka.app.domain.HistoryFilter
import com.pitaka.app.domain.HistoryTypeFilter
import com.pitaka.app.domain.LedgerOverview
import com.pitaka.app.domain.Money
import com.pitaka.app.domain.MonthlySummary
import com.pitaka.app.domain.SavingsGoalProgress
import com.pitaka.app.domain.SavingsMonthPoint
import com.pitaka.app.domain.SavingsMonthlyFlow
import com.pitaka.app.domain.SavingsOverview
import com.pitaka.app.domain.SavingsWalletBreakdown
import com.pitaka.app.domain.WalletWithBalance
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import java.util.UUID

class SavingsGoalOverAllocatedException(
    val walletName: String,
    val walletBalanceCentavos: Long,
    val totalAllocatedCentavos: Long,
) : IllegalStateException(
    "This change would leave $walletName (${Money.formatPhp(walletBalanceCentavos)}) below its allocated goals " +
        "(${Money.formatPhp(totalAllocatedCentavos)}) by " +
        "${Money.formatPhp(totalAllocatedCentavos - walletBalanceCentavos)}. " +
        "Reduce a goal first or choose a goal to withdraw from.",
) {
    val shortfallCentavos: Long = totalAllocatedCentavos - walletBalanceCentavos
}

class LedgerRepository(
    private val database: PitakaDatabase,
) {
    private val walletDao = database.walletDao()
    private val savingsGoalDao = database.savingsGoalDao()
    private val categoryDao = database.categoryDao()
    private val transactionDao = database.transactionDao()
    private val billDao = database.billDao()
    private val debtDao = database.debtDao()

    fun observeWalletBalances(): Flow<List<WalletWithBalance>> {
        return walletDao.observeActiveWalletsWithBalance().map { rows ->
            rows.map { WalletWithBalance(wallet = it.wallet, balanceCentavos = it.balanceCentavos) }
        }
    }

    fun observeCategories(direction: CategoryDirection): Flow<List<CategoryEntity>> {
        return categoryDao.observeByDirection(direction)
    }

    fun observeRecentTransactions(limit: Int = 10): Flow<List<RecentTransactionRow>> {
        return transactionDao.observeRecent(limit)
    }

    fun observeHistoryEntries(
        yearMonth: YearMonth,
        filter: HistoryFilter = HistoryFilter(),
        zoneId: ZoneId = ZoneId.of("UTC"),
    ): Flow<List<HistoryEntry>> {
        val startMillis = yearMonth.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endExclusiveMillis = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return transactionDao.observeInRange(startMillis, endExclusiveMillis).map { rows ->
            val rawEntries: List<HistoryEntry> =
                if (filter.type == HistoryTypeFilter.EXPENSES || filter.categoryId != null) {
                    rows.map { row ->
                        HistoryEntry.Single(
                            id = row.id,
                            type = row.type,
                            amountCentavos = row.amountCentavos,
                            walletId = row.walletId,
                            walletName = row.walletName,
                            categoryId = row.categoryId,
                            categoryName = row.categoryName,
                            note = row.note,
                            occurredAtMillis = row.occurredAtMillis,
                            billOccurrenceId = row.billOccurrenceId,
                            debtPaymentId = row.debtPaymentId,
                            transferGroupId = row.transferGroupId,
                        )
                    }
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
                                    legs.forEach { leg ->
                                        add(
                                            HistoryEntry.Single(
                                                id = leg.id,
                                                type = leg.type,
                                                amountCentavos = leg.amountCentavos,
                                                walletId = leg.walletId,
                                                walletName = leg.walletName,
                                                categoryId = leg.categoryId,
                                                categoryName = leg.categoryName,
                                                note = leg.note,
                                                occurredAtMillis = leg.occurredAtMillis,
                                                billOccurrenceId = leg.billOccurrenceId,
                                                debtPaymentId = leg.debtPaymentId,
                                                transferGroupId = leg.transferGroupId,
                                            ),
                                        )
                                    }
                                }
                            } else {
                                add(
                                    HistoryEntry.Single(
                                        id = row.id,
                                        type = row.type,
                                        amountCentavos = row.amountCentavos,
                                        walletId = row.walletId,
                                        walletName = row.walletName,
                                        categoryId = row.categoryId,
                                        categoryName = row.categoryName,
                                        note = row.note,
                                        occurredAtMillis = row.occurredAtMillis,
                                        billOccurrenceId = row.billOccurrenceId,
                                        debtPaymentId = row.debtPaymentId,
                                        transferGroupId = null,
                                    ),
                                )
                            }
                        }
                    }
                }

            val query = filter.query.trim().lowercase(Locale.US)
            rawEntries.filter { entry ->
                matchesHistoryFilter(entry, filter, query)
            }
        }
    }

    private fun matchesHistoryFilter(
        entry: HistoryEntry,
        filter: HistoryFilter,
        normalizedQuery: String,
    ): Boolean {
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

        if (normalizedQuery.isNotEmpty()) {
            val searchable = when (entry) {
                is HistoryEntry.Single -> listOfNotNull(
                    entry.categoryName,
                    entry.walletName,
                    entry.note,
                    entry.type.name.replace('_', ' '),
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

    fun observeSavingsBreakdown(): Flow<List<SavingsWalletBreakdown>> {
        return combine(
            walletDao.observeActiveWalletsWithBalance(),
            savingsGoalDao.observeActiveGoalsWithBalance(),
        ) { walletRows, goalRows ->
            val goalsByWallet = goalRows
                .map { SavingsGoalProgress(goal = it.goal, allocatedCentavos = it.allocatedCentavos) }
                .groupBy { it.goal.walletId }

            walletRows
                .filter { it.wallet.kind == WalletKind.SAVINGS }
                .map { row ->
                    SavingsWalletBreakdown(
                        wallet = row.wallet,
                        walletBalanceCentavos = row.balanceCentavos,
                        goals = goalsByWallet[row.wallet.id].orEmpty(),
                    )
                }
        }
    }

    fun observeSavingsOverview(
        currentMonth: YearMonth,
        zoneId: ZoneId = ZoneId.of("UTC"),
    ): Flow<SavingsOverview> {
        return combine(
            observeSavingsBreakdown(),
            transactionDao.observeSavingsWalletTransactions(),
        ) { breakdowns, savingsTxns ->
            val totalOpening = breakdowns.sumOf { it.wallet.openingBalanceCentavos }
            val totalSavings = breakdowns.sumOf { it.walletBalanceCentavos }
            val totalAllocated = breakdowns.sumOf { it.allocatedTotalCentavos }
            val totalUnallocated = breakdowns.sumOf { it.unallocatedCentavos }

            val monthStartMillis = currentMonth.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val monthEndExclusiveMillis = currentMonth.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

            var monthAdded = 0L
            var monthWithdrawn = 0L
            for (txn in savingsTxns) {
                if (txn.occurredAtMillis in monthStartMillis until monthEndExclusiveMillis) {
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

            SavingsOverview(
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
    }

    fun observeGoalAllocations(goalId: String): Flow<List<SavingsGoalAllocationEntity>> {
        return savingsGoalDao.observeAllocationsForGoal(goalId)
    }

    suspend fun createSavingsGoal(
        walletId: String,
        name: String,
        targetCentavos: Long?,
        deadlineEpochDay: Long?,
    ): String {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Goal name is required" }
        if (targetCentavos != null) {
            require(targetCentavos > 0L) { "Target amount must be greater than zero" }
        }
        val id = newId()
        database.withTransaction {
            val wallet = requireNotNull(walletDao.getById(walletId)) { "Savings wallet not found" }
            require(wallet.kind == WalletKind.SAVINGS) { "Goals can only be created inside a savings wallet" }
            val nextSort = savingsGoalDao.getMaxSortOrder(walletId) + 1
            savingsGoalDao.insert(
                SavingsGoalEntity(
                    id = id,
                    walletId = walletId,
                    name = cleaned,
                    targetCentavos = targetCentavos,
                    deadlineEpochDay = deadlineEpochDay,
                    isArchived = false,
                    sortOrder = nextSort,
                ),
            )
        }
        return id
    }

    suspend fun updateSavingsGoal(
        goalId: String,
        name: String,
        targetCentavos: Long?,
        deadlineEpochDay: Long?,
    ) {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Goal name is required" }
        if (targetCentavos != null) {
            require(targetCentavos > 0L) { "Target amount must be greater than zero" }
        }
        database.withTransaction {
            requireNotNull(savingsGoalDao.getGoalById(goalId)) { "Savings goal not found" }
            savingsGoalDao.updateGoal(
                goalId = goalId,
                name = cleaned,
                targetCentavos = targetCentavos,
                deadlineEpochDay = deadlineEpochDay,
            )
        }
    }

    /**
     * Deletes a savings goal and its virtual earmarks only.
     * Allocated funds return to unallocated savings in the parent wallet; no real money or transactions are deleted.
     */
    suspend fun deleteSavingsGoal(goalId: String) {
        database.withTransaction {
            requireNotNull(savingsGoalDao.getGoalById(goalId)) { "Savings goal not found" }
            savingsGoalDao.deleteGoalById(goalId)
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

    fun observeLedgerOverview(
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.of("UTC"),
    ): Flow<LedgerOverview> {
        return combine(
            observeWalletBalances(),
            observeMonthlySummary(yearMonth, zoneId),
        ) { wallets, monthly ->
            val totalSavings = wallets
                .filter { it.wallet.kind == WalletKind.SAVINGS }
                .sumOf { it.balanceCentavos }
            val everydayTotal = wallets
                .filter { it.wallet.kind != WalletKind.SAVINGS }
                .sumOf { it.balanceCentavos }
            LedgerOverview(
                totalMoneyCentavos = everydayTotal + totalSavings,
                everydayTotalCentavos = everydayTotal,
                totalSavingsCentavos = totalSavings,
                monthlySummary = monthly,
            )
        }
    }

    fun observeDebtsWithBalances(): Flow<List<DebtWithBalance>> {
        return debtDao.observeDebtsWithBalances().map { rows ->
            rows.map {
                DebtWithBalance(
                    debt = it.debt,
                    personName = it.personName,
                    paidCentavos = it.paidCentavos,
                )
            }
        }
    }

    suspend fun createWallet(
        name: String,
        kind: WalletKind,
        openingBalanceCentavos: Long = 0L,
    ): String {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Wallet name is required" }
        require(openingBalanceCentavos >= 0L) { "Opening balance cannot be negative" }

        val id = newId()
        database.withTransaction {
            val nextSort = walletDao.getMaxSortOrder() + 1
            walletDao.insert(
                WalletEntity(
                    id = id,
                    name = cleaned,
                    kind = kind,
                    openingBalanceCentavos = openingBalanceCentavos,
                    isArchived = false,
                    sortOrder = nextSort,
                ),
            )
        }
        return id
    }

    suspend fun updateWalletOpeningBalance(
        walletId: String,
        openingBalanceCentavos: Long,
    ) {
        require(openingBalanceCentavos >= 0L) { "Opening balance cannot be negative" }
        database.withTransaction {
            requireNotNull(walletDao.getById(walletId)) { "Wallet not found" }
            walletDao.updateOpeningBalance(walletId, openingBalanceCentavos)
            assertSavingsGoalsWithinBalance(walletId)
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
            assertSavingsGoalsWithinBalance(walletId)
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
            assertSavingsGoalsWithinBalance(existing.walletId)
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
            assertSavingsGoalsWithinBalance(existing.walletId)
            if (walletId != existing.walletId) {
                assertSavingsGoalsWithinBalance(walletId)
            }
        }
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
                        categoryId = StarterDataSeeder.CAT_EXPENSE_TRANSFER_FEES_ID,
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
                            categoryId = StarterDataSeeder.CAT_EXPENSE_TRANSFER_FEES_ID,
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

            assertSavingsGoalsWithinBalance(outLeg.walletId)
            assertSavingsGoalsWithinBalance(inLeg.walletId)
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
                            categoryId = StarterDataSeeder.CAT_EXPENSE_TRANSFER_FEES_ID,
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

            assertSavingsGoalsWithinBalance(fromWalletId)
            assertSavingsGoalsWithinBalance(toWalletId)
        }
        return groupId
    }

    suspend fun allocateWithinSavings(
        goalId: String,
        amountCentavos: Long,
        direction: GoalAllocationDirection,
        note: String,
        occurredAtMillis: Long,
    ): String {
        require(amountCentavos > 0L) { "Allocation amount must be greater than zero" }
        val allocationId = newId()
        database.withTransaction {
            val goal = requireNotNull(savingsGoalDao.getGoalById(goalId)) { "Savings goal not found" }
            val wallet = requireNotNull(walletDao.getById(goal.walletId)) { "Parent wallet not found" }
            require(wallet.kind == WalletKind.SAVINGS) { "Goals can only belong to savings wallets" }

            when (direction) {
                GoalAllocationDirection.ALLOCATE -> {
                    val walletBalance = walletDao.getBalanceCentavos(wallet.id) ?: 0L
                    val totalAllocated = savingsGoalDao.getTotalAllocatedInWalletCentavos(wallet.id)
                    val unallocated = walletBalance - totalAllocated
                    require(amountCentavos <= unallocated) {
                        "Cannot allocate more than unallocated savings in ${wallet.name}"
                    }
                }
                GoalAllocationDirection.RELEASE -> {
                    val goalAllocated = savingsGoalDao.getGoalAllocatedCentavos(goalId)
                    require(amountCentavos <= goalAllocated) {
                        "Cannot release more than currently allocated to ${goal.name}"
                    }
                }
            }

            savingsGoalDao.insertAllocation(
                SavingsGoalAllocationEntity(
                    id = allocationId,
                    goalId = goalId,
                    amountCentavos = amountCentavos,
                    direction = direction,
                    linkedTransferGroupId = null,
                    note = note.trim(),
                    occurredAtMillis = occurredAtMillis,
                ),
            )
        }
        return allocationId
    }

    suspend fun recordBalanceAdjustment(
        walletId: String,
        actualBalanceCentavos: Long,
        note: String,
        occurredAtMillis: Long,
        nowMillis: Long = occurredAtMillis,
    ): String? {
        return database.withTransaction {
            val currentBalance = requireNotNull(walletDao.getBalanceCentavos(walletId)) {
                "Wallet not found"
            }
            val delta = actualBalanceCentavos - currentBalance
            if (delta == 0L) return@withTransaction null

            val id = newId()
            val (type, amount) = if (delta > 0L) {
                TransactionType.ADJUSTMENT_IN to delta
            } else {
                TransactionType.ADJUSTMENT_OUT to -delta
            }
            transactionDao.insert(
                TransactionEntity(
                    id = id,
                    type = type,
                    amountCentavos = amount,
                    walletId = walletId,
                    categoryId = null,
                    transferGroupId = null,
                    billOccurrenceId = null,
                    debtPaymentId = null,
                    note = note.trim().ifEmpty { "Balance adjustment" },
                    occurredAtMillis = occurredAtMillis,
                    createdAtMillis = nowMillis,
                ),
            )
            assertSavingsGoalsWithinBalance(walletId)
            id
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
                    affectedWallets.forEach { assertSavingsGoalsWithinBalance(it) }
                }
                debtPaymentId != null -> {
                    deleteDebtPaymentInternal(debtPaymentId)
                    assertSavingsGoalsWithinBalance(existing.walletId)
                }
                else -> {
                    transactionDao.deleteById(transactionId)
                    assertSavingsGoalsWithinBalance(existing.walletId)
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
            affectedWallets.forEach { assertSavingsGoalsWithinBalance(it) }
        }
    }

    suspend fun recordDebt(
        personName: String,
        direction: DebtDirection,
        principalCentavos: Long,
        dueEpochDay: Long?,
        note: String,
        updateWalletBalance: Boolean,
        walletId: String?,
        occurredAtMillis: Long,
        nowMillis: Long = occurredAtMillis,
    ): String {
        val cleanedName = personName.trim()
        require(cleanedName.isNotEmpty()) { "Person name is required" }
        require(principalCentavos > 0L) { "Debt amount must be greater than zero" }
        if (updateWalletBalance) {
            require(!walletId.isNullOrBlank()) { "Wallet is required when updating wallet balance" }
        }

        val debtId = newId()
        database.withTransaction {
            val normalizedName = cleanedName.lowercase(Locale.US)
            val person = debtDao.getPersonByNormalizedName(normalizedName) ?: PersonEntity(
                id = newId(),
                name = cleanedName,
                normalizedName = normalizedName,
            ).also { debtDao.insertPerson(it) }

            val originTxnId = if (updateWalletBalance && walletId != null) {
                val txnId = newId()
                val txnType = when (direction) {
                    DebtDirection.I_OWE -> TransactionType.DEBT_BORROWED
                    DebtDirection.OWED_TO_ME -> TransactionType.DEBT_LENT
                }
                transactionDao.insert(
                    TransactionEntity(
                        id = txnId,
                        type = txnType,
                        amountCentavos = principalCentavos,
                        walletId = walletId,
                        categoryId = null,
                        transferGroupId = null,
                        billOccurrenceId = null,
                        debtPaymentId = null,
                        note = note.trim(),
                        occurredAtMillis = occurredAtMillis,
                        createdAtMillis = nowMillis,
                    ),
                )
                assertSavingsGoalsWithinBalance(walletId)
                txnId
            } else {
                null
            }

            debtDao.insertDebt(
                DebtEntity(
                    id = debtId,
                    personId = person.id,
                    direction = direction,
                    principalCentavos = principalCentavos,
                    dueEpochDay = dueEpochDay,
                    originTransactionId = originTxnId,
                    note = note.trim(),
                    status = DebtStatus.OPEN,
                    createdAtMillis = nowMillis,
                ),
            )
        }
        return debtId
    }

    suspend fun recordDebtPayment(
        debtId: String,
        amountCentavos: Long,
        walletId: String,
        note: String,
        paidAtMillis: Long,
        nowMillis: Long = paidAtMillis,
    ): String {
        require(amountCentavos > 0L) { "Payment amount must be greater than zero" }
        val paymentId = newId()
        database.withTransaction {
            val debt = requireNotNull(debtDao.getDebtById(debtId)) { "Debt not found" }
            val alreadyPaid = debtDao.getTotalPaidCentavos(debtId)
            val remaining = debt.principalCentavos - alreadyPaid
            require(amountCentavos <= remaining) {
                "Payment exceeds remaining utang balance"
            }

            debtDao.insertPayment(
                DebtPaymentEntity(
                    id = paymentId,
                    debtId = debtId,
                    amountCentavos = amountCentavos,
                    paidAtMillis = paidAtMillis,
                    note = note.trim(),
                ),
            )

            val txnType = when (debt.direction) {
                DebtDirection.I_OWE -> TransactionType.DEBT_REPAYMENT_OUT
                DebtDirection.OWED_TO_ME -> TransactionType.DEBT_REPAYMENT_IN
            }
            transactionDao.insert(
                TransactionEntity(
                    id = newId(),
                    type = txnType,
                    amountCentavos = amountCentavos,
                    walletId = walletId,
                    categoryId = null,
                    transferGroupId = null,
                    billOccurrenceId = null,
                    debtPaymentId = paymentId,
                    note = note.trim(),
                    occurredAtMillis = paidAtMillis,
                    createdAtMillis = nowMillis,
                ),
            )
            assertSavingsGoalsWithinBalance(walletId)

            if (remaining - amountCentavos == 0L) {
                debtDao.updateDebtStatus(debtId, DebtStatus.SETTLED)
            }
        }
        return paymentId
    }

    suspend fun deleteDebtPayment(paymentId: String) {
        database.withTransaction {
            deleteDebtPaymentInternal(paymentId)
        }
    }

    private suspend fun deleteDebtPaymentInternal(paymentId: String) {
        val payment = debtDao.getPaymentById(paymentId) ?: return
        debtDao.deletePaymentById(paymentId)
        val debt = debtDao.getDebtById(payment.debtId) ?: return
        val remaining = debt.principalCentavos - debtDao.getTotalPaidCentavos(debt.id)
        val updatedStatus = if (remaining <= 0L) DebtStatus.SETTLED else DebtStatus.OPEN
        debtDao.updateDebtStatus(debt.id, updatedStatus)
    }

    suspend fun payBillOccurrence(
        occurrenceId: String,
        actualAmountCentavos: Long,
        walletId: String,
        paidAtMillis: Long,
        nowMillis: Long = paidAtMillis,
    ): String {
        require(actualAmountCentavos > 0L) { "Bill payment amount must be greater than zero" }
        val txnId = newId()
        database.withTransaction {
            val occurrence = requireNotNull(billDao.getOccurrenceById(occurrenceId)) {
                "Bill occurrence not found"
            }
            require(occurrence.status == BillOccurrenceStatus.UNPAID) {
                "Bill occurrence is already ${occurrence.status.name.lowercase(Locale.US)}"
            }
            val rule = requireNotNull(billDao.getRuleById(occurrence.billRuleId)) {
                "Bill rule not found"
            }

            transactionDao.insert(
                TransactionEntity(
                    id = txnId,
                    type = TransactionType.EXPENSE,
                    amountCentavos = actualAmountCentavos,
                    walletId = walletId,
                    categoryId = rule.categoryId,
                    transferGroupId = null,
                    billOccurrenceId = occurrenceId,
                    debtPaymentId = null,
                    note = rule.title,
                    occurredAtMillis = paidAtMillis,
                    createdAtMillis = nowMillis,
                ),
            )
            assertSavingsGoalsWithinBalance(walletId)
            billDao.markOccurrencePaid(
                occurrenceId = occurrenceId,
                status = BillOccurrenceStatus.PAID,
                paidAmountCentavos = actualAmountCentavos,
                paidAtMillis = paidAtMillis,
            )
        }
        return txnId
    }

    private suspend fun assertSavingsGoalsWithinBalance(walletId: String) {
        val wallet = walletDao.getById(walletId) ?: return
        if (wallet.kind != WalletKind.SAVINGS) return
        val balance = walletDao.getBalanceCentavos(walletId) ?: 0L
        val totalAllocated = savingsGoalDao.getTotalAllocatedInWalletCentavos(walletId)
        if (totalAllocated > balance) {
            throw SavingsGoalOverAllocatedException(
                walletName = wallet.name,
                walletBalanceCentavos = balance,
                totalAllocatedCentavos = totalAllocated,
            )
        }
    }

    private fun signedAmountForWallet(txn: TransactionEntity): Long = when (txn.type) {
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

    private fun newId(): String = UUID.randomUUID().toString()
}
