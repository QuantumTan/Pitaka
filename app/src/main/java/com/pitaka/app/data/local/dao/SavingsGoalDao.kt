package com.pitaka.app.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.pitaka.app.data.local.entity.SavingsGoalAllocationEntity
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import kotlinx.coroutines.flow.Flow

data class SavingsGoalBalanceRow(
    @Embedded val goal: SavingsGoalEntity,
    val allocatedCentavos: Long,
)

@Dao
interface SavingsGoalDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(goal: SavingsGoalEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAllocation(allocation: SavingsGoalAllocationEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGoals(goals: List<SavingsGoalEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAllocations(allocations: List<SavingsGoalAllocationEntity>)

    @Upsert
    suspend fun upsertGoal(goal: SavingsGoalEntity)

    @Upsert
    suspend fun upsertAllocation(allocation: SavingsGoalAllocationEntity)

    @Query("SELECT * FROM savings_goal_allocations WHERE id = :id")
    suspend fun getAllocationById(id: String): SavingsGoalAllocationEntity?

    @Query("SELECT id FROM savings_goal_allocations WHERE goalId = :goalId")
    suspend fun getAllocationIdsForGoal(goalId: String): List<String>

    @Query("DELETE FROM savings_goal_allocations WHERE id = :id")
    suspend fun deleteAllocationById(id: String)

    @Query("SELECT * FROM savings_goals ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllGoals(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goal_allocations ORDER BY occurredAtMillis ASC")
    suspend fun getAllAllocations(): List<SavingsGoalAllocationEntity>

    @Query("DELETE FROM savings_goal_allocations")
    suspend fun deleteAllAllocations()

    @Query("DELETE FROM savings_goals")
    suspend fun deleteAllGoals()

    @Query("SELECT * FROM savings_goals WHERE id = :goalId")
    suspend fun getGoalById(goalId: String): SavingsGoalEntity?

    @Query(
        """
        UPDATE savings_goals
        SET name = :name, targetCentavos = :targetCentavos, deadlineEpochDay = :deadlineEpochDay
        WHERE id = :goalId
        """,
    )
    suspend fun updateGoal(
        goalId: String,
        name: String,
        targetCentavos: Long?,
        deadlineEpochDay: Long?,
    )

    @Query("DELETE FROM savings_goals WHERE id = :goalId")
    suspend fun deleteGoalById(goalId: String)

    @Query("UPDATE savings_goals SET isArchived = 1 WHERE walletId = :walletId AND isArchived = 0")
    suspend fun archiveActiveGoalsForWallet(walletId: String)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM savings_goals WHERE walletId = :walletId")
    suspend fun getMaxSortOrder(walletId: String): Int

    @Query("SELECT * FROM savings_goal_allocations WHERE goalId = :goalId ORDER BY occurredAtMillis DESC")
    fun observeAllocationsForGoal(goalId: String): Flow<List<SavingsGoalAllocationEntity>>

    @Query("SELECT * FROM savings_goal_allocations WHERE linkedTransferGroupId = :transferGroupId")
    suspend fun getAllocationsByTransferGroup(transferGroupId: String): List<SavingsGoalAllocationEntity>

    @Query(
        """
        UPDATE savings_goal_allocations
        SET amountCentavos = :amountCentavos,
            note = :note,
            occurredAtMillis = :occurredAtMillis
        WHERE linkedTransferGroupId = :transferGroupId
        """,
    )
    suspend fun updateAllocationsByTransferGroup(
        transferGroupId: String,
        amountCentavos: Long,
        note: String,
        occurredAtMillis: Long,
    )

    @Query("DELETE FROM savings_goal_allocations WHERE linkedTransferGroupId = :transferGroupId")
    suspend fun deleteAllocationsByTransferGroup(transferGroupId: String)

    @Query(
        """
        SELECT g.*,
            COALESCE(SUM(
                CASE
                    WHEN a.direction = 'ALLOCATE' THEN a.amountCentavos
                    WHEN a.direction = 'RELEASE' THEN -a.amountCentavos
                    ELSE 0
                END
            ), 0) AS allocatedCentavos
        FROM savings_goals g
        INNER JOIN wallets w ON w.id = g.walletId
        LEFT JOIN savings_goal_allocations a ON a.goalId = g.id
        WHERE g.isArchived = 0
          AND w.isArchived = 0
          AND w.kind = 'SAVINGS'
        GROUP BY g.id
        ORDER BY g.sortOrder ASC, g.name ASC
        """,
    )
    fun observeActiveGoalsWithBalance(): Flow<List<SavingsGoalBalanceRow>>

    @Query(
        """
        SELECT g.*,
            COALESCE(SUM(
                CASE
                    WHEN a.direction = 'ALLOCATE' THEN a.amountCentavos
                    WHEN a.direction = 'RELEASE' THEN -a.amountCentavos
                    ELSE 0
                END
            ), 0) AS allocatedCentavos
        FROM savings_goals g
        INNER JOIN wallets w ON w.id = g.walletId
        LEFT JOIN savings_goal_allocations a ON a.goalId = g.id
        WHERE g.isArchived = 0
          AND w.isArchived = 0
          AND w.kind = 'SAVINGS'
          AND g.deadlineEpochDay IS NOT NULL
          AND g.deadlineEpochDay <= :maxEpochDay
        GROUP BY g.id
        ORDER BY g.deadlineEpochDay ASC, g.sortOrder ASC
        """,
    )
    suspend fun getActiveGoalsWithDeadlineBy(maxEpochDay: Long): List<SavingsGoalBalanceRow>

    @Query(
        """
        SELECT COALESCE(SUM(
            CASE
                WHEN a.direction = 'ALLOCATE' THEN a.amountCentavos
                WHEN a.direction = 'RELEASE' THEN -a.amountCentavos
                ELSE 0
            END
        ), 0)
        FROM savings_goal_allocations a
        WHERE a.goalId = :goalId
        """,
    )
    suspend fun getGoalAllocatedCentavos(goalId: String): Long

    @Query(
        """
        SELECT COALESCE(SUM(
            CASE
                WHEN a.direction = 'ALLOCATE' THEN a.amountCentavos
                WHEN a.direction = 'RELEASE' THEN -a.amountCentavos
                ELSE 0
            END
        ), 0)
        FROM savings_goals g
        LEFT JOIN savings_goal_allocations a ON a.goalId = g.id
        WHERE g.walletId = :walletId AND g.isArchived = 0
        """,
    )
    suspend fun getTotalAllocatedInWalletCentavos(walletId: String): Long
}
