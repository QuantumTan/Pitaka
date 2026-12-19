package com.pitaka.app.data.repository

import androidx.room.withTransaction
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.entity.TransactionEntity
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.data.local.mapper.toDomain
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class WalletRepository(
    private val database: PitakaDatabase,
) {
    private val walletDao = database.walletDao()
    private val categoryDao = database.categoryDao()
    private val transactionDao = database.transactionDao()
    private val billDao = database.billDao()
    private val templateDao = database.entryTemplateDao()
    private val budgetDao = database.categoryBudgetDao()
    private val routineDao = database.routineDao()
    private val savingsGoalDao = database.savingsGoalDao()
    private val savingsGuard = SavingsAllocationGuard(walletDao, savingsGoalDao)

    fun observeWalletBalances(): Flow<List<WalletWithBalance>> {
        return walletDao.observeActiveWalletsWithBalance().map { rows ->
            rows.map { WalletWithBalance(wallet = it.wallet.toDomain(), balanceCentavos = it.balanceCentavos) }
        }
    }

    fun observeArchivedWalletBalances(): Flow<List<WalletWithBalance>> {
        return walletDao.observeArchivedWalletsWithBalance().map { rows ->
            rows.map { WalletWithBalance(wallet = it.wallet.toDomain(), balanceCentavos = it.balanceCentavos) }
        }
    }

    fun observeCategories(direction: CategoryDirection): Flow<List<Category>> {
        return categoryDao.observeByDirection(direction).map { rows ->
            rows.map { it.toDomain() }
        }
    }

    suspend fun createWallet(
        name: String,
        kind: WalletKind,
        openingBalanceCentavos: Long = 0L,
        excludeFromTotal: Boolean = false,
        creditLimitCentavos: Long? = null,
        statementDayOfMonth: Int? = null,
        dueDayOfMonth: Int? = null,
    ): String {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Wallet name is required" }
        if (kind != WalletKind.CREDIT_CARD) {
            require(openingBalanceCentavos >= 0L) { "Opening balance cannot be negative" }
        }
        val cleanCreditLimit = if (kind == WalletKind.CREDIT_CARD) {
            creditLimitCentavos?.also { require(it > 0L) { "Credit limit must be above ₱0" } }
        } else {
            null
        }
        val cleanStatementDay = if (kind == WalletKind.CREDIT_CARD) statementDayOfMonth?.coerceIn(1, 31) else null
        val cleanDueDay = if (kind == WalletKind.CREDIT_CARD) dueDayOfMonth?.coerceIn(1, 31) else null

        val id = UUID.randomUUID().toString()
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
                    excludeFromTotal = excludeFromTotal,
                    creditLimitCentavos = cleanCreditLimit,
                    statementDayOfMonth = cleanStatementDay,
                    dueDayOfMonth = cleanDueDay,
                ),
            )
        }
        return id
    }

    suspend fun updateWalletDetails(
        walletId: String,
        name: String,
        kind: WalletKind,
        excludeFromTotal: Boolean = false,
        creditLimitCentavos: Long? = null,
        statementDayOfMonth: Int? = null,
        dueDayOfMonth: Int? = null,
    ) {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Wallet name is required" }
        val cleanCreditLimit = if (kind == WalletKind.CREDIT_CARD) {
            creditLimitCentavos?.also { require(it > 0L) { "Credit limit must be above ₱0" } }
        } else {
            null
        }
        val cleanStatementDay = if (kind == WalletKind.CREDIT_CARD) statementDayOfMonth?.coerceIn(1, 31) else null
        val cleanDueDay = if (kind == WalletKind.CREDIT_CARD) dueDayOfMonth?.coerceIn(1, 31) else null

        database.withTransaction {
            val existing = requireNotNull(walletDao.getById(walletId)) { "Wallet not found" }
            if (existing.kind == WalletKind.CREDIT_CARD &&
                kind != WalletKind.CREDIT_CARD &&
                existing.openingBalanceCentavos < 0L
            ) {
                throw IllegalArgumentException(
                    "Clear the credit card's negative starting balance before changing wallet type",
                )
            }
            if (existing.kind == WalletKind.SAVINGS && kind != WalletKind.SAVINGS) {
                val allocated = savingsGoalDao.getTotalAllocatedInWalletCentavos(walletId)
                require(allocated <= 0L) {
                    "Release savings goal allocations before changing this wallet out of Savings"
                }
                savingsGoalDao.archiveActiveGoalsForWallet(walletId)
            }
            walletDao.updateDetails(
                walletId = walletId,
                name = cleaned,
                kind = kind,
                excludeFromTotal = excludeFromTotal,
                creditLimitCentavos = cleanCreditLimit,
                statementDayOfMonth = cleanStatementDay,
                dueDayOfMonth = cleanDueDay,
            )
        }
    }

    suspend fun setWalletArchived(
        walletId: String,
        archived: Boolean,
    ) {
        database.withTransaction {
            val existing = requireNotNull(walletDao.getById(walletId)) { "Wallet not found" }
            if (archived && !existing.isArchived) {
                require(walletDao.countActive() > 1) { "Keep at least one active wallet" }
                if (existing.kind == WalletKind.SAVINGS) {
                    val allocated = savingsGoalDao.getTotalAllocatedInWalletCentavos(walletId)
                    require(allocated <= 0L) {
                        "Release or withdraw savings goals in ${existing.name} before archiving"
                    }
                }
            }
            walletDao.setArchived(walletId = walletId, isArchived = archived)
        }
    }

    suspend fun updateOpeningBalance(
        walletId: String,
        openingBalanceCentavos: Long,
    ) {
        database.withTransaction {
            val wallet = requireNotNull(walletDao.getById(walletId)) { "Wallet not found" }
            if (wallet.kind != WalletKind.CREDIT_CARD) {
                require(openingBalanceCentavos >= 0L) { "Opening balance cannot be negative" }
            }
            walletDao.updateOpeningBalance(walletId, openingBalanceCentavos)
            savingsGuard.assertWithinBalance(walletId)
        }
    }

    suspend fun updateOpeningBalancesBatch(
        balancesByWalletId: Map<String, Long>,
    ) {
        database.withTransaction {
            balancesByWalletId.forEach { (walletId, centavos) ->
                val wallet = requireNotNull(walletDao.getById(walletId)) { "Wallet not found" }
                if (wallet.kind != WalletKind.CREDIT_CARD) {
                    require(centavos >= 0L) { "Opening balance cannot be negative" }
                }
                walletDao.updateOpeningBalance(walletId, centavos)
                savingsGuard.assertWithinBalance(walletId)
            }
        }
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

            val id = UUID.randomUUID().toString()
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
            savingsGuard.assertWithinBalance(walletId)
            id
        }
    }

    suspend fun createCategory(
        name: String,
        direction: CategoryDirection,
        iconKey: String,
    ): String {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Category name is required" }
        val cleanIcon = iconKey.trim().ifEmpty { "restaurant" }
        val id = "cat_custom_${UUID.randomUUID()}"
        database.withTransaction {
            require(categoryDao.countDuplicateName(cleaned, direction) == 0) {
                "A category named \"$cleaned\" already exists"
            }
            val nextSort = categoryDao.getMaxSortOrder(direction) + 1
            categoryDao.upsert(
                CategoryEntity(
                    id = id,
                    name = cleaned,
                    direction = direction,
                    iconKey = cleanIcon,
                    isSystem = false,
                    sortOrder = nextSort,
                ),
            )
        }
        return id
    }

    suspend fun updateCategory(
        categoryId: String,
        name: String,
        iconKey: String,
    ) {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Category name is required" }
        val cleanIcon = iconKey.trim().ifEmpty { "restaurant" }
        database.withTransaction {
            val existing = requireNotNull(categoryDao.getById(categoryId)) { "Category not found" }
            require(!existing.isSystem) { "System categories cannot be edited" }
            require(categoryDao.countDuplicateName(cleaned, existing.direction, excludeId = categoryId) == 0) {
                "A category named \"$cleaned\" already exists"
            }
            categoryDao.updateNameAndIcon(id = categoryId, name = cleaned, iconKey = cleanIcon)
        }
    }

    suspend fun deleteCategoryIfUnused(categoryId: String) {
        database.withTransaction {
            val existing = requireNotNull(categoryDao.getById(categoryId)) { "Category not found" }
            require(!existing.isSystem) { "System categories cannot be removed" }
            val txCount = transactionDao.countByCategoryId(categoryId)
            require(txCount == 0) {
                "\"${existing.name}\" is used by $txCount ${if (txCount == 1) "entry" else "entries"} in History. Reassign or delete them first."
            }
            val billCount = billDao.countRulesByCategoryId(categoryId)
            require(billCount == 0) {
                "\"${existing.name}\" is linked to $billCount bill ${if (billCount == 1) "schedule" else "schedules"}."
            }
            val tplCount = templateDao.countByCategoryId(categoryId)
            require(tplCount == 0) {
                "\"${existing.name}\" is used by $tplCount saved Quick Add ${if (tplCount == 1) "preset" else "presets"}."
            }
            val routineCount = routineDao.countRulesByCategoryId(categoryId)
            require(routineCount == 0) {
                "\"${existing.name}\" is linked to $routineCount ${if (routineCount == 1) "routine" else "routines"}."
            }
            budgetDao.deleteByCategoryId(categoryId)
            categoryDao.deleteById(categoryId)
        }
    }
}
