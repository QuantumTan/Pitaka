package com.pitaka.app.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.pitaka.app.data.local.entity.LabelEntity
import com.pitaka.app.data.local.entity.TransactionLabelCrossRef
import kotlinx.coroutines.flow.Flow

data class LabelWithCountRow(
    @Embedded val label: LabelEntity,
    val usageCount: Int,
)

data class TransactionLabelRow(
    val transactionId: String,
    val labelId: String,
    val labelName: String,
    val toneIndex: Int,
)

@Dao
interface LabelDao {
    @Upsert
    suspend fun upsert(label: LabelEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAllLabels(labels: List<LabelEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRefs(crossRefs: List<TransactionLabelCrossRef>)

    @Query("SELECT * FROM labels ORDER BY LOWER(name) ASC")
    suspend fun getAllLabels(): List<LabelEntity>

    @Query("SELECT * FROM transaction_labels")
    suspend fun getAllCrossRefs(): List<TransactionLabelCrossRef>

    @Query("SELECT * FROM transaction_labels WHERE transactionId IN (:transactionIds)")
    suspend fun getCrossRefsForTransactions(transactionIds: List<String>): List<TransactionLabelCrossRef>

    @Query("SELECT id FROM labels WHERE id IN (:labelIds)")
    suspend fun getExistingLabelIds(labelIds: List<String>): List<String>

    @Query("SELECT * FROM labels WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findByNameIgnoreCase(name: String): LabelEntity?

    @Query("SELECT * FROM labels WHERE id = :id")
    suspend fun getById(id: String): LabelEntity?

    @Query("UPDATE labels SET name = :name, toneIndex = :toneIndex WHERE id = :id")
    suspend fun updateLabel(id: String, name: String, toneIndex: Int)

    @Query("DELETE FROM labels WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM transaction_labels WHERE transactionId = :transactionId")
    suspend fun deleteLinksForTransaction(transactionId: String)

    @Query("DELETE FROM transaction_labels")
    suspend fun deleteAllCrossRefs()

    @Query("DELETE FROM labels")
    suspend fun deleteAllLabels()

    @Query(
        """
        SELECT l.*, COUNT(t.id) AS usageCount
        FROM labels l
        LEFT JOIN transaction_labels tl ON tl.labelId = l.id
        LEFT JOIN transactions t ON t.id = tl.transactionId AND t.isArchived = 0
        GROUP BY l.id
        ORDER BY usageCount DESC, LOWER(l.name) ASC
        """,
    )
    fun observeLabelsWithUsageCount(): Flow<List<LabelWithCountRow>>

    @Query(
        """
        SELECT tl.transactionId AS transactionId,
               l.id AS labelId,
               l.name AS labelName,
               l.toneIndex AS toneIndex
        FROM transaction_labels tl
        INNER JOIN labels l ON l.id = tl.labelId
        ORDER BY LOWER(l.name) ASC
        """,
    )
    fun observeAllTransactionLabels(): Flow<List<TransactionLabelRow>>

    @Query(
        """
        SELECT l.*
        FROM labels l
        INNER JOIN transaction_labels tl ON tl.labelId = l.id
        WHERE tl.transactionId = :transactionId
        ORDER BY LOWER(l.name) ASC
        """,
    )
    suspend fun getLabelsForTransaction(transactionId: String): List<LabelEntity>
}
