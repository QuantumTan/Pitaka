package com.pitaka.app.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.pitaka.app.data.local.entity.RoutineOccurrenceEntity
import com.pitaka.app.data.local.entity.RoutineRuleEntity
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineOccurrenceStatus
import kotlinx.coroutines.flow.Flow

data class RoutineRuleWithDetailsRow(
    @Embedded val rule: RoutineRuleEntity,
    val categoryName: String,
    val categoryIconKey: String,
    val defaultWalletName: String?,
    val confirmedCount: Int,
    val skippedCount: Int,
)

data class PendingRoutineRow(
    @Embedded(prefix = "occ_") val occurrence: RoutineOccurrenceEntity,
    @Embedded(prefix = "rule_") val rule: RoutineRuleEntity,
    val categoryName: String,
    val categoryIconKey: String,
    val defaultWalletName: String?,
)

@Dao
interface RoutineDao {
    @Query(
        """
        SELECT
            r.*,
            c.name AS categoryName,
            c.iconKey AS categoryIconKey,
            w.name AS defaultWalletName,
            COALESCE(SUM(CASE WHEN o.status = 'CONFIRMED' THEN 1 ELSE 0 END), 0) AS confirmedCount,
            COALESCE(SUM(CASE WHEN o.status = 'SKIPPED' THEN 1 ELSE 0 END), 0) AS skippedCount
        FROM routine_rules r
        INNER JOIN categories c ON c.id = r.categoryId
        LEFT JOIN wallets w ON w.id = r.defaultWalletId
        LEFT JOIN routine_occurrences o ON o.routineRuleId = r.id
        GROUP BY r.id
        ORDER BY r.isActive DESC, r.triggerMinuteOfDay ASC, r.createdAtMillis ASC
        """,
    )
    fun observeRulesWithDetails(): Flow<List<RoutineRuleWithDetailsRow>>

    @Query(
        """
        SELECT
            o.id AS occ_id,
            o.routineRuleId AS occ_routineRuleId,
            o.scheduledEpochDay AS occ_scheduledEpochDay,
            o.triggerMinuteOfDay AS occ_triggerMinuteOfDay,
            o.expectedAmountCentavos AS occ_expectedAmountCentavos,
            o.status AS occ_status,
            o.confirmedAmountCentavos AS occ_confirmedAmountCentavos,
            o.confirmedAtMillis AS occ_confirmedAtMillis,
            o.transactionId AS occ_transactionId,
            r.id AS rule_id,
            r.title AS rule_title,
            r.direction AS rule_direction,
            r.defaultAmountCentavos AS rule_defaultAmountCentavos,
            r.categoryId AS rule_categoryId,
            r.defaultWalletId AS rule_defaultWalletId,
            r.note AS rule_note,
            r.daysOfWeekMask AS rule_daysOfWeekMask,
            r.triggerMinuteOfDay AS rule_triggerMinuteOfDay,
            r.isActive AS rule_isActive,
            r.startEpochDay AS rule_startEpochDay,
            r.createdAtMillis AS rule_createdAtMillis,
            c.name AS categoryName,
            c.iconKey AS categoryIconKey,
            w.name AS defaultWalletName
        FROM routine_occurrences o
        INNER JOIN routine_rules r ON r.id = o.routineRuleId
        INNER JOIN categories c ON c.id = r.categoryId
        LEFT JOIN wallets w ON w.id = r.defaultWalletId
        WHERE o.status = 'PENDING' AND r.isActive = 1
        ORDER BY o.scheduledEpochDay DESC, o.triggerMinuteOfDay ASC, r.title ASC
        """,
    )
    fun observePendingWithDetails(): Flow<List<PendingRoutineRow>>

    @Query("SELECT * FROM routine_rules WHERE isActive = 1")
    suspend fun getActiveRules(): List<RoutineRuleEntity>

    @Query("SELECT COUNT(*) FROM routine_rules WHERE categoryId = :categoryId")
    suspend fun countRulesByCategoryId(categoryId: String): Int

    @Query("SELECT * FROM routine_rules WHERE id = :ruleId")
    suspend fun getRuleById(ruleId: String): RoutineRuleEntity?

    @Query("SELECT * FROM routine_occurrences WHERE id = :occurrenceId")
    suspend fun getOccurrenceById(occurrenceId: String): RoutineOccurrenceEntity?

    @Query("SELECT * FROM routine_occurrences WHERE transactionId = :transactionId LIMIT 1")
    suspend fun getOccurrenceByTransactionId(transactionId: String): RoutineOccurrenceEntity?

    @Query(
        """
        SELECT o.* FROM routine_occurrences o
        INNER JOIN routine_rules r ON r.id = o.routineRuleId
        WHERE o.status = 'PENDING' AND r.isActive = 1
        ORDER BY o.scheduledEpochDay ASC, o.triggerMinuteOfDay ASC
        """,
    )
    suspend fun getPendingOccurrences(): List<RoutineOccurrenceEntity>

    @Query(
        """
        SELECT * FROM routine_occurrences
        WHERE routineRuleId = :ruleId AND status = 'PENDING'
        """,
    )
    suspend fun getPendingOccurrencesForRule(ruleId: String): List<RoutineOccurrenceEntity>

    @Query("DELETE FROM routine_occurrences WHERE id = :occurrenceId")
    suspend fun deleteOccurrenceById(occurrenceId: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRule(rule: RoutineRuleEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRules(rules: List<RoutineRuleEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOccurrenceIgnore(occurrence: RoutineOccurrenceEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOccurrences(occurrences: List<RoutineOccurrenceEntity>)

    @Query(
        """
        UPDATE routine_rules
        SET title = :title,
            direction = :direction,
            defaultAmountCentavos = :defaultAmountCentavos,
            categoryId = :categoryId,
            defaultWalletId = :defaultWalletId,
            note = :note,
            daysOfWeekMask = :daysOfWeekMask,
            triggerMinuteOfDay = :triggerMinuteOfDay
        WHERE id = :ruleId
        """,
    )
    suspend fun updateRule(
        ruleId: String,
        title: String,
        direction: PlannedFlowDirection,
        defaultAmountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        note: String,
        daysOfWeekMask: Int,
        triggerMinuteOfDay: Int,
    )

    @Query(
        """
        UPDATE routine_occurrences
        SET expectedAmountCentavos = :expectedAmountCentavos,
            triggerMinuteOfDay = :triggerMinuteOfDay
        WHERE routineRuleId = :ruleId AND status = 'PENDING'
        """,
    )
    suspend fun updatePendingOccurrencesForRule(
        ruleId: String,
        expectedAmountCentavos: Long,
        triggerMinuteOfDay: Int,
    )

    @Query("UPDATE routine_rules SET isActive = :isActive WHERE id = :ruleId")
    suspend fun setRuleActive(ruleId: String, isActive: Boolean)

    @Query("DELETE FROM routine_rules WHERE id = :ruleId")
    suspend fun deleteRuleById(ruleId: String)

    @Query(
        """
        UPDATE routine_occurrences
        SET status = :status,
            confirmedAmountCentavos = :confirmedAmountCentavos,
            confirmedAtMillis = :confirmedAtMillis,
            transactionId = :transactionId
        WHERE id = :occurrenceId
        """,
    )
    suspend fun updateOccurrenceResolution(
        occurrenceId: String,
        status: RoutineOccurrenceStatus,
        confirmedAmountCentavos: Long?,
        confirmedAtMillis: Long?,
        transactionId: String?,
    )

    @Query("UPDATE routine_occurrences SET status = :status WHERE id = :occurrenceId")
    suspend fun updateOccurrenceStatus(occurrenceId: String, status: RoutineOccurrenceStatus)

    @Query(
        """
        UPDATE routine_occurrences
        SET status = 'SKIPPED'
        WHERE status = 'PENDING' AND scheduledEpochDay < :beforeEpochDay
        """,
    )
    suspend fun skipPendingBefore(beforeEpochDay: Long): Int

    @Query(
        """
        UPDATE routine_occurrences
        SET status = 'EXPIRED'
        WHERE status = 'PENDING' AND scheduledEpochDay < :cutoffEpochDay
        """,
    )
    suspend fun expirePendingBefore(cutoffEpochDay: Long): Int

    @Query("SELECT * FROM routine_rules")
    suspend fun getAllRules(): List<RoutineRuleEntity>

    @Query("SELECT * FROM routine_occurrences")
    suspend fun getAllOccurrences(): List<RoutineOccurrenceEntity>

    @Query("DELETE FROM routine_occurrences")
    suspend fun deleteAllOccurrences()

    @Query("DELETE FROM routine_rules")
    suspend fun deleteAllRules()
}
