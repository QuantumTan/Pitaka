package com.pitaka.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.pitaka.app.data.local.entity.BillOccurrenceEntity
import com.pitaka.app.data.local.entity.BillRuleEntity
import com.pitaka.app.data.local.model.BillOccurrenceStatus

@Dao
interface BillDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRule(rule: BillRuleEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOccurrence(occurrence: BillOccurrenceEntity)

    @Query("SELECT * FROM bill_rules WHERE id = :id")
    suspend fun getRuleById(id: String): BillRuleEntity?

    @Query("SELECT * FROM bill_occurrences WHERE id = :id")
    suspend fun getOccurrenceById(id: String): BillOccurrenceEntity?

    @Query(
        """
        UPDATE bill_occurrences
        SET status = :status, paidAmountCentavos = :paidAmountCentavos, paidAtMillis = :paidAtMillis
        WHERE id = :occurrenceId
        """,
    )
    suspend fun markOccurrencePaid(
        occurrenceId: String,
        status: BillOccurrenceStatus,
        paidAmountCentavos: Long,
        paidAtMillis: Long,
    )
}
