package com.pitaka.app.data.repository

import androidx.room.withTransaction
import com.pitaka.app.data.local.PitakaDatabase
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
    private val savingsGuard = SavingsAllocationGuard(walletDao, database.savingsGoalDao())

    fun observeWalletBalances(): Flow<List<WalletWithBalance>> {
        return walletDao.observeActiveWalletsWithBalance().map { rows ->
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
    ): String {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Wallet name is required" }
        require(openingBalanceCentavos >= 0L) { "Opening balance cannot be negative" }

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
                ),
            )
        }
        return id
    }

    suspend fun updateOpeningBalance(
        walletId: String,
        openingBalanceCentavos: Long,
    ) {
        require(openingBalanceCentavos >= 0L) { "Opening balance cannot be negative" }
        database.withTransaction {
            requireNotNull(walletDao.getById(walletId)) { "Wallet not found" }
            walletDao.updateOpeningBalance(walletId, openingBalanceCentavos)
            savingsGuard.assertWithinBalance(walletId)
        }
    }

    suspend fun updateOpeningBalancesBatch(
        balancesByWalletId: Map<String, Long>,
    ) {
        balancesByWalletId.values.forEach { centavos ->
            require(centavos >= 0L) { "Opening balance cannot be negative" }
        }
        database.withTransaction {
            balancesByWalletId.forEach { (walletId, centavos) ->
                requireNotNull(walletDao.getById(walletId)) { "Wallet not found" }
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
}
