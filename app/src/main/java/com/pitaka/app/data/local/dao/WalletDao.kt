package com.pitaka.app.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.pitaka.app.data.local.entity.WalletEntity
import kotlinx.coroutines.flow.Flow

data class WalletBalanceRow(
    @Embedded val wallet: WalletEntity,
    val balanceCentavos: Long,
)

@Dao
interface WalletDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(wallet: WalletEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(wallets: List<WalletEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(wallets: List<WalletEntity>)

    @Upsert
    suspend fun upsert(wallet: WalletEntity)

    @Query("DELETE FROM wallets WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM wallets ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<WalletEntity>

    @Query("DELETE FROM wallets")
    suspend fun deleteAll()

    @Query("UPDATE wallets SET openingBalanceCentavos = :openingBalanceCentavos WHERE id = :walletId")
    suspend fun updateOpeningBalance(walletId: String, openingBalanceCentavos: Long)

    @Query(
        """
        UPDATE wallets
        SET name = :name,
            kind = :kind,
            excludeFromTotal = :excludeFromTotal,
            creditLimitCentavos = :creditLimitCentavos,
            statementDayOfMonth = :statementDayOfMonth,
            dueDayOfMonth = :dueDayOfMonth
        WHERE id = :walletId
        """,
    )
    suspend fun updateDetails(
        walletId: String,
        name: String,
        kind: com.pitaka.app.domain.model.WalletKind,
        excludeFromTotal: Boolean = false,
        creditLimitCentavos: Long? = null,
        statementDayOfMonth: Int? = null,
        dueDayOfMonth: Int? = null,
    )

    @Query("UPDATE wallets SET isArchived = :isArchived WHERE id = :walletId")
    suspend fun setArchived(walletId: String, isArchived: Boolean)

    @Query("SELECT COUNT(*) FROM wallets WHERE isArchived = 0")
    suspend fun countActive(): Int

    @Query("SELECT * FROM wallets WHERE id = :walletId")
    suspend fun getById(walletId: String): WalletEntity?

    @Query("SELECT * FROM wallets WHERE isArchived = 0 ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllActive(): List<WalletEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM wallets")
    suspend fun getMaxSortOrder(): Int

    @Query(
        """
        SELECT w.*,
            w.openingBalanceCentavos + COALESCE(SUM(
                CASE
                    WHEN t.type IN ('INCOME', 'TRANSFER_IN', 'DEBT_BORROWED', 'DEBT_REPAYMENT_IN', 'ADJUSTMENT_IN')
                        THEN t.amountCentavos
                    WHEN t.type IN ('EXPENSE', 'TRANSFER_OUT', 'DEBT_LENT', 'DEBT_REPAYMENT_OUT', 'ADJUSTMENT_OUT')
                        THEN -t.amountCentavos
                    ELSE 0
                END
            ), 0) AS balanceCentavos
        FROM wallets w
        LEFT JOIN transactions t ON t.walletId = w.id AND t.isArchived = 0
        WHERE w.isArchived = 0
        GROUP BY w.id
        ORDER BY w.sortOrder ASC, w.name ASC
        """,
    )
    fun observeActiveWalletsWithBalance(): Flow<List<WalletBalanceRow>>

    @Query(
        """
        SELECT w.*,
            w.openingBalanceCentavos + COALESCE(SUM(
                CASE
                    WHEN t.type IN ('INCOME', 'TRANSFER_IN', 'DEBT_BORROWED', 'DEBT_REPAYMENT_IN', 'ADJUSTMENT_IN')
                        THEN t.amountCentavos
                    WHEN t.type IN ('EXPENSE', 'TRANSFER_OUT', 'DEBT_LENT', 'DEBT_REPAYMENT_OUT', 'ADJUSTMENT_OUT')
                        THEN -t.amountCentavos
                    ELSE 0
                END
            ), 0) AS balanceCentavos
        FROM wallets w
        LEFT JOIN transactions t ON t.walletId = w.id AND t.isArchived = 0
        WHERE w.isArchived = 1
        GROUP BY w.id
        ORDER BY w.sortOrder ASC, w.name ASC
        """,
    )
    fun observeArchivedWalletsWithBalance(): Flow<List<WalletBalanceRow>>

    @Query(
        """
        SELECT w.openingBalanceCentavos + COALESCE(SUM(
            CASE
                WHEN t.type IN ('INCOME', 'TRANSFER_IN', 'DEBT_BORROWED', 'DEBT_REPAYMENT_IN', 'ADJUSTMENT_IN')
                    THEN t.amountCentavos
                WHEN t.type IN ('EXPENSE', 'TRANSFER_OUT', 'DEBT_LENT', 'DEBT_REPAYMENT_OUT', 'ADJUSTMENT_OUT')
                    THEN -t.amountCentavos
                ELSE 0
            END
        ), 0)
        FROM wallets w
        LEFT JOIN transactions t ON t.walletId = w.id AND t.isArchived = 0
        WHERE w.id = :walletId
        GROUP BY w.id
        """,
    )
    suspend fun getBalanceCentavos(walletId: String): Long?
}
