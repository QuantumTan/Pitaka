package com.pitaka.app.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.pitaka.app.data.local.entity.BillOccurrenceEntity
import com.pitaka.app.data.local.entity.BillRuleEntity
import com.pitaka.app.domain.model.BillOccurrenceStatus
import com.pitaka.app.domain.model.BillRecurrence
import kotlinx.coroutines.flow.Flow

data class BillOccurrenceWithRuleRow(
    @Embedded(prefix = "occ_") val occurrence: BillOccurrenceEntity,
    @Embedded(prefix = "rule_") val rule: BillRuleEntity,
    val categoryName: String,
)

@Dao
interface BillDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRule(rule: BillRuleEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRules(rules: List<BillRuleEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOccurrence(occurrence: BillOccurrenceEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOccurrences(occurrences: List<BillOccurrenceEntity>)

    @Upsert
    suspend fun upsertRule(rule: BillRuleEntity)

    @Upsert
    suspend fun upsertOccurrence(occurrence: BillOccurrenceEntity)

    @Query("SELECT id FROM bill_occurrences WHERE billRuleId = :ruleId")
    suspend fun getOccurrenceIdsForRule(ruleId: String): List<String>

    @Query("SELECT id FROM bill_occurrences WHERE billRuleId = :ruleId AND status = 'UNPAID'")
    suspend fun getUnpaidOccurrenceIdsForRule(ruleId: String): List<String>

    @Query("SELECT * FROM bill_rules ORDER BY title ASC")
    suspend fun getAllRules(): List<BillRuleEntity>

    @Query("SELECT * FROM bill_occurrences ORDER BY dueEpochDay ASC")
    suspend fun getAllOccurrences(): List<BillOccurrenceEntity>

    @Query("DELETE FROM bill_occurrences")
    suspend fun deleteAllOccurrences()

    @Query("DELETE FROM bill_rules")
    suspend fun deleteAllRules()

    @Query("SELECT * FROM bill_rules WHERE id = :id")
    suspend fun getRuleById(id: String): BillRuleEntity?

    @Query("SELECT * FROM bill_occurrences WHERE id = :id")
    suspend fun getOccurrenceById(id: String): BillOccurrenceEntity?

    @Query(
        """
        UPDATE bill_rules
        SET title = :title,
            defaultAmountCentavos = :defaultAmountCentavos,
            categoryId = :categoryId,
            defaultWalletId = :defaultWalletId,
            recurrence = :recurrence,
            dayOfMonth = :dayOfMonth,
            secondDayOfMonth = :secondDayOfMonth,
            remindDaysBefore = :remindDaysBefore
        WHERE id = :ruleId
        """,
    )
    suspend fun updateRule(
        ruleId: String,
        title: String,
        defaultAmountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        recurrence: BillRecurrence,
        dayOfMonth: Int?,
        secondDayOfMonth: Int?,
        remindDaysBefore: Int,
    )

    @Query(
        """
        UPDATE bill_occurrences
        SET expectedAmountCentavos = :expectedAmountCentavos
        WHERE billRuleId = :ruleId AND status = 'UNPAID'
        """,
    )
    suspend fun updateUnpaidOccurrenceAmounts(ruleId: String, expectedAmountCentavos: Long)

    @Query(
        """
        UPDATE bill_occurrences
        SET dueEpochDay = :dueEpochDay
        WHERE id = :occurrenceId
        """,
    )
    suspend fun updateOccurrenceDueDate(occurrenceId: String, dueEpochDay: Long)

    @Query(
        """
        SELECT * FROM bill_occurrences
        WHERE billRuleId = :ruleId AND status = 'UNPAID'
        ORDER BY dueEpochDay ASC
        LIMIT 1
        """,
    )
    suspend fun getEarliestUnpaidOccurrenceForRule(ruleId: String): BillOccurrenceEntity?

    @Query("DELETE FROM bill_rules WHERE id = :ruleId")
    suspend fun deleteRuleById(ruleId: String)

    @Query("SELECT COUNT(*) FROM bill_rules WHERE categoryId = :categoryId")
    suspend fun countRulesByCategoryId(categoryId: String): Int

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

    @Query("UPDATE bill_occurrences SET status = :status WHERE id = :occurrenceId")
    suspend fun updateOccurrenceStatus(occurrenceId: String, status: BillOccurrenceStatus)

    @Query(
        """
        UPDATE bill_occurrences
        SET status = 'UNPAID', paidAmountCentavos = NULL, paidAtMillis = NULL
        WHERE id = :occurrenceId
        """,
    )
    suspend fun markOccurrenceUnpaid(occurrenceId: String)

    @Query(
        """
        UPDATE bill_occurrences
        SET status = :status, paidAmountCentavos = :paidAmountCentavos, paidAtMillis = :paidAtMillis
        WHERE id = :occurrenceId
        """,
    )
    suspend fun updateOccurrenceStatusAndPayment(
        occurrenceId: String,
        status: BillOccurrenceStatus,
        paidAmountCentavos: Long?,
        paidAtMillis: Long?,
    )

    @Query(
        """
        SELECT * FROM bill_occurrences
        WHERE billRuleId = :ruleId AND dueEpochDay = :dueEpochDay
        LIMIT 1
        """,
    )
    suspend fun getOccurrenceByRuleAndDate(ruleId: String, dueEpochDay: Long): BillOccurrenceEntity?

    @Query("DELETE FROM bill_occurrences WHERE id = :occurrenceId")
    suspend fun deleteOccurrenceById(occurrenceId: String)

    @Query(
        """
        SELECT COUNT(*) FROM bill_occurrences
        WHERE billRuleId = :ruleId AND dueEpochDay = :dueEpochDay
        """,
    )
    suspend fun countOccurrenceForDate(ruleId: String, dueEpochDay: Long): Int

    @Query(
        """
        SELECT
            o.id AS occ_id,
            o.billRuleId AS occ_billRuleId,
            o.dueEpochDay AS occ_dueEpochDay,
            o.expectedAmountCentavos AS occ_expectedAmountCentavos,
            o.status AS occ_status,
            o.paidAmountCentavos AS occ_paidAmountCentavos,
            o.paidAtMillis AS occ_paidAtMillis,
            r.id AS rule_id,
            r.title AS rule_title,
            r.defaultAmountCentavos AS rule_defaultAmountCentavos,
            r.categoryId AS rule_categoryId,
            r.defaultWalletId AS rule_defaultWalletId,
            r.recurrence AS rule_recurrence,
            r.dayOfMonth AS rule_dayOfMonth,
            r.secondDayOfMonth AS rule_secondDayOfMonth,
            r.remindDaysBefore AS rule_remindDaysBefore,
            r.isActive AS rule_isActive,
            r.direction AS rule_direction,
            c.name AS categoryName
        FROM bill_occurrences o
        INNER JOIN bill_rules r ON r.id = o.billRuleId
        INNER JOIN categories c ON c.id = r.categoryId
        ORDER BY
            CASE o.status WHEN 'UNPAID' THEN 0 WHEN 'PAID' THEN 1 ELSE 2 END ASC,
            o.dueEpochDay ASC
        """,
    )
    fun observeOccurrencesWithRule(): Flow<List<BillOccurrenceWithRuleRow>>

    @Query(
        """
        SELECT
            o.id AS occ_id,
            o.billRuleId AS occ_billRuleId,
            o.dueEpochDay AS occ_dueEpochDay,
            o.expectedAmountCentavos AS occ_expectedAmountCentavos,
            o.status AS occ_status,
            o.paidAmountCentavos AS occ_paidAmountCentavos,
            o.paidAtMillis AS occ_paidAtMillis,
            r.id AS rule_id,
            r.title AS rule_title,
            r.defaultAmountCentavos AS rule_defaultAmountCentavos,
            r.categoryId AS rule_categoryId,
            r.defaultWalletId AS rule_defaultWalletId,
            r.recurrence AS rule_recurrence,
            r.dayOfMonth AS rule_dayOfMonth,
            r.secondDayOfMonth AS rule_secondDayOfMonth,
            r.remindDaysBefore AS rule_remindDaysBefore,
            r.isActive AS rule_isActive,
            r.direction AS rule_direction,
            c.name AS categoryName
        FROM bill_occurrences o
        INNER JOIN bill_rules r ON r.id = o.billRuleId
        INNER JOIN categories c ON c.id = r.categoryId
        WHERE o.status = 'UNPAID'
          AND r.isActive = 1
          AND r.direction = 'EXPENSE'
          AND (o.dueEpochDay - r.remindDaysBefore) <= :todayEpochDay
        ORDER BY o.dueEpochDay ASC
        """,
    )
    suspend fun getDueForReminder(todayEpochDay: Long): List<BillOccurrenceWithRuleRow>
}
