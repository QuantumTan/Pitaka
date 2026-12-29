package com.pitaka.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.pitaka.app.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

data class MonthlyTotalsRow(
    val incomeCentavos: Long,
    val expenseCentavos: Long,
)

data class PeriodActivityRow(
    val incomeCentavos: Long,
    val expenseCentavos: Long,
    val expenseCount: Int,
    val totalCount: Int,
)

data class CategorySpendRow(
    val categoryId: String,
    val categoryName: String,
    val totalCentavos: Long,
)

data class RecentTransactionRow(
    val id: String,
    val type: com.pitaka.app.domain.model.TransactionType,
    val amountCentavos: Long,
    val walletId: String,
    val walletName: String,
    val categoryName: String?,
    val transferGroupId: String?,
    val note: String,
    val occurredAtMillis: Long,
    val categoryIconKey: String? = null,
    val billOccurrenceId: String? = null,
    val debtPaymentId: String? = null,
)

data class HistoryTransactionRow(
    val id: String,
    val type: com.pitaka.app.domain.model.TransactionType,
    val amountCentavos: Long,
    val walletId: String,
    val walletName: String,
    val categoryId: String?,
    val categoryName: String?,
    val transferGroupId: String?,
    val billOccurrenceId: String?,
    val debtPaymentId: String?,
    val note: String,
    val occurredAtMillis: Long,
    val createdAtMillis: Long,
    val receiptFileName: String? = null,
)

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Upsert
    suspend fun upsert(transaction: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: String): TransactionEntity?

    @Query("UPDATE transactions SET amountCentavos = :amountCentavos WHERE id = :id")
    suspend fun updateAmount(id: String, amountCentavos: Long)

    @Query("UPDATE transactions SET note = :note WHERE id = :id")
    suspend fun updateNote(id: String, note: String)

    @Query(
        """
        UPDATE transactions
        SET amountCentavos = :amountCentavos,
            walletId = :walletId,
            categoryId = :categoryId,
            note = :note,
            occurredAtMillis = :occurredAtMillis
        WHERE id = :id
        """,
    )
    suspend fun updateFull(
        id: String,
        amountCentavos: Long,
        walletId: String,
        categoryId: String?,
        note: String,
        occurredAtMillis: Long,
    )

    @Query("UPDATE transactions SET receiptFileName = :receiptFileName WHERE id = :id")
    suspend fun updateReceiptFileName(id: String, receiptFileName: String?)

    @Query(
        """
        SELECT
            t.id AS id,
            t.type AS type,
            t.amountCentavos AS amountCentavos,
            t.walletId AS walletId,
            w.name AS walletName,
            t.categoryId AS categoryId,
            c.name AS categoryName,
            t.transferGroupId AS transferGroupId,
            t.billOccurrenceId AS billOccurrenceId,
            t.debtPaymentId AS debtPaymentId,
            t.note AS note,
            t.occurredAtMillis AS occurredAtMillis,
            t.createdAtMillis AS createdAtMillis,
            t.receiptFileName AS receiptFileName
        FROM transactions t
        INNER JOIN wallets w ON w.id = t.walletId
        LEFT JOIN categories c ON c.id = t.categoryId
        WHERE t.isArchived = 0
          AND t.occurredAtMillis >= :startMillis
          AND t.occurredAtMillis < :endExclusiveMillis
        ORDER BY t.occurredAtMillis DESC, t.createdAtMillis DESC
        """,
    )
    fun observeInRange(startMillis: Long, endExclusiveMillis: Long): Flow<List<HistoryTransactionRow>>

    @Query(
        """
        SELECT
            t.id AS id,
            t.type AS type,
            t.amountCentavos AS amountCentavos,
            t.walletId AS walletId,
            w.name AS walletName,
            t.categoryId AS categoryId,
            c.name AS categoryName,
            t.transferGroupId AS transferGroupId,
            t.billOccurrenceId AS billOccurrenceId,
            t.debtPaymentId AS debtPaymentId,
            t.note AS note,
            t.occurredAtMillis AS occurredAtMillis,
            t.createdAtMillis AS createdAtMillis,
            t.receiptFileName AS receiptFileName
        FROM transactions t
        INNER JOIN wallets w ON w.id = t.walletId
        LEFT JOIN categories c ON c.id = t.categoryId
        WHERE t.isArchived = 0
        ORDER BY t.occurredAtMillis DESC, t.createdAtMillis DESC
        """,
    )
    fun observeAll(): Flow<List<HistoryTransactionRow>>

    @Query(
        """
        SELECT
            t.id AS id,
            t.type AS type,
            t.amountCentavos AS amountCentavos,
            t.walletId AS walletId,
            w.name AS walletName,
            t.categoryId AS categoryId,
            c.name AS categoryName,
            t.transferGroupId AS transferGroupId,
            t.billOccurrenceId AS billOccurrenceId,
            t.debtPaymentId AS debtPaymentId,
            t.note AS note,
            t.occurredAtMillis AS occurredAtMillis,
            t.createdAtMillis AS createdAtMillis,
            t.receiptFileName AS receiptFileName
        FROM transactions t
        INNER JOIN wallets w ON w.id = t.walletId
        LEFT JOIN categories c ON c.id = t.categoryId
        WHERE t.isArchived = 1
        ORDER BY t.occurredAtMillis DESC, t.createdAtMillis DESC
        """,
    )
    fun observeArchived(): Flow<List<HistoryTransactionRow>>

    @Query("UPDATE transactions SET isArchived = :isArchived WHERE id = :id")
    suspend fun setArchivedById(id: String, isArchived: Boolean)

    @Query("UPDATE transactions SET isArchived = :isArchived WHERE transferGroupId = :transferGroupId")
    suspend fun setArchivedByTransferGroup(transferGroupId: String, isArchived: Boolean)

    @Query("SELECT * FROM transactions WHERE isArchived = 1 ORDER BY occurredAtMillis DESC, createdAtMillis DESC")
    suspend fun getAllArchived(): List<TransactionEntity>

    @Query("DELETE FROM transactions WHERE isArchived = 1")
    suspend fun deleteAllArchived()

    @Query("SELECT occurredAtMillis FROM transactions WHERE isArchived = 0 AND occurredAtMillis < :endExclusiveMillis")
    fun observeOccurredAtMillisBefore(endExclusiveMillis: Long): Flow<List<Long>>

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :categoryId")
    suspend fun countByCategoryId(categoryId: String): Int

    @Query("SELECT * FROM transactions WHERE transferGroupId = :transferGroupId")
    suspend fun getByTransferGroup(transferGroupId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE debtPaymentId = :debtPaymentId")
    suspend fun getByDebtPaymentId(debtPaymentId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE debtPaymentId IN (:debtPaymentIds)")
    suspend fun getByDebtPaymentIds(debtPaymentIds: List<String>): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE billOccurrenceId = :billOccurrenceId")
    suspend fun countByBillOccurrenceId(billOccurrenceId: String): Int

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM transactions WHERE transferGroupId = :transferGroupId")
    suspend fun deleteByTransferGroup(transferGroupId: String)

    @Query("SELECT * FROM transactions ORDER BY occurredAtMillis ASC, createdAtMillis ASC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun countAll(): Int

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Query(
        """
        SELECT
            t.id AS id,
            t.type AS type,
            t.amountCentavos AS amountCentavos,
            t.walletId AS walletId,
            w.name AS walletName,
            t.categoryId AS categoryId,
            c.name AS categoryName,
            t.transferGroupId AS transferGroupId,
            t.billOccurrenceId AS billOccurrenceId,
            t.debtPaymentId AS debtPaymentId,
            t.note AS note,
            t.occurredAtMillis AS occurredAtMillis,
            t.createdAtMillis AS createdAtMillis,
            t.receiptFileName AS receiptFileName
        FROM transactions t
        INNER JOIN wallets w ON w.id = t.walletId
        LEFT JOIN categories c ON c.id = t.categoryId
        WHERE t.isArchived = 0
        ORDER BY t.occurredAtMillis DESC, t.createdAtMillis DESC
        """,
    )
    suspend fun getAllForCsv(): List<HistoryTransactionRow>

    @Query(
        """
        SELECT t.*
        FROM transactions t
        INNER JOIN wallets w ON w.id = t.walletId
        WHERE w.kind = 'SAVINGS' AND w.isArchived = 0 AND t.isArchived = 0
        ORDER BY t.occurredAtMillis ASC
        """,
    )
    fun observeSavingsWalletTransactions(): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT
            t.id AS id,
            t.type AS type,
            t.amountCentavos AS amountCentavos,
            t.walletId AS walletId,
            w.name AS walletName,
            c.name AS categoryName,
            c.iconKey AS categoryIconKey,
            t.transferGroupId AS transferGroupId,
            t.note AS note,
            t.occurredAtMillis AS occurredAtMillis,
            t.billOccurrenceId AS billOccurrenceId,
            t.debtPaymentId AS debtPaymentId
        FROM transactions t
        INNER JOIN wallets w ON w.id = t.walletId
        LEFT JOIN categories c ON c.id = t.categoryId
        WHERE t.isArchived = 0
        ORDER BY t.occurredAtMillis DESC, t.createdAtMillis DESC
        LIMIT :limit
        """,
    )
    fun observeRecent(limit: Int): Flow<List<RecentTransactionRow>>

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountCentavos ELSE 0 END), 0) AS incomeCentavos,
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountCentavos ELSE 0 END), 0) AS expenseCentavos
        FROM transactions
        WHERE isArchived = 0
          AND occurredAtMillis >= :startMillis
          AND occurredAtMillis < :endExclusiveMillis
        """,
    )
    fun observeMonthlyTotals(startMillis: Long, endExclusiveMillis: Long): Flow<MonthlyTotalsRow>

    @Query(
        """
        SELECT
            c.id AS categoryId,
            c.name AS categoryName,
            COALESCE(SUM(t.amountCentavos), 0) AS totalCentavos
        FROM transactions t
        INNER JOIN categories c ON c.id = t.categoryId
        WHERE t.isArchived = 0
          AND t.type = 'EXPENSE'
          AND t.occurredAtMillis >= :startMillis
          AND t.occurredAtMillis < :endExclusiveMillis
        GROUP BY c.id
        ORDER BY totalCentavos DESC, c.name ASC
        """,
    )
    fun observeCategoryExpenses(startMillis: Long, endExclusiveMillis: Long): Flow<List<CategorySpendRow>>

    @Query(
        """
        SELECT COUNT(*) FROM transactions
        WHERE isArchived = 0
          AND occurredAtMillis >= :startMillis
          AND occurredAtMillis < :endExclusiveMillis
        """,
    )
    suspend fun countInRange(startMillis: Long, endExclusiveMillis: Long): Int

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountCentavos ELSE 0 END), 0) AS incomeCentavos,
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountCentavos ELSE 0 END), 0) AS expenseCentavos,
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN 1 ELSE 0 END), 0) AS expenseCount,
            COUNT(*) AS totalCount
        FROM transactions
        WHERE isArchived = 0
          AND occurredAtMillis >= :startMillis
          AND occurredAtMillis < :endExclusiveMillis
        """,
    )
    suspend fun getPeriodActivity(startMillis: Long, endExclusiveMillis: Long): PeriodActivityRow

    @Query(
        """
        SELECT
            c.id AS categoryId,
            c.name AS categoryName,
            COALESCE(SUM(t.amountCentavos), 0) AS totalCentavos
        FROM transactions t
        INNER JOIN categories c ON c.id = t.categoryId
        WHERE t.isArchived = 0
          AND t.type = 'EXPENSE'
          AND t.occurredAtMillis >= :startMillis
          AND t.occurredAtMillis < :endExclusiveMillis
        GROUP BY c.id
        ORDER BY totalCentavos DESC, c.name ASC
        """,
    )
    suspend fun getCategoryExpensesInRange(startMillis: Long, endExclusiveMillis: Long): List<CategorySpendRow>
}
