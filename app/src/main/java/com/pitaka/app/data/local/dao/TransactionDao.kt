package com.pitaka.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.pitaka.app.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

data class MonthlyTotalsRow(
    val incomeCentavos: Long,
    val expenseCentavos: Long,
)

data class CategorySpendRow(
    val categoryId: String,
    val categoryName: String,
    val totalCentavos: Long,
)

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE transferGroupId = :transferGroupId")
    suspend fun getByTransferGroup(transferGroupId: String): List<TransactionEntity>

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM transactions WHERE transferGroupId = :transferGroupId")
    suspend fun deleteByTransferGroup(transferGroupId: String)

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountCentavos ELSE 0 END), 0) AS incomeCentavos,
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountCentavos ELSE 0 END), 0) AS expenseCentavos
        FROM transactions
        WHERE occurredAtMillis >= :startMillis AND occurredAtMillis < :endExclusiveMillis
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
        WHERE t.type = 'EXPENSE'
          AND t.occurredAtMillis >= :startMillis
          AND t.occurredAtMillis < :endExclusiveMillis
        GROUP BY c.id
        ORDER BY totalCentavos DESC, c.name ASC
        """,
    )
    fun observeCategoryExpenses(startMillis: Long, endExclusiveMillis: Long): Flow<List<CategorySpendRow>>
}
