package com.pitaka.app.data.repository

import androidx.room.withTransaction
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.SavingsGoalAllocationEntity
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import com.pitaka.app.data.local.mapper.toDomain
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.SavingsGoalAllocation
import com.pitaka.app.domain.model.SavingsGoalProgress
import com.pitaka.app.domain.model.SavingsWalletBreakdown
import com.pitaka.app.domain.model.WalletKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class SavingsRepository(
    private val database: PitakaDatabase,
) {
    private val walletDao = database.walletDao()
    private val savingsGoalDao = database.savingsGoalDao()

    fun observeSavingsBreakdown(): Flow<List<SavingsWalletBreakdown>> {
        return combine(
            walletDao.observeActiveWalletsWithBalance(),
            savingsGoalDao.observeActiveGoalsWithBalance(),
        ) { walletRows, goalRows ->
            val goalsByWallet = goalRows
                .map { SavingsGoalProgress(goal = it.goal.toDomain(), allocatedCentavos = it.allocatedCentavos) }
                .groupBy { it.goal.walletId }

            walletRows
                .filter { it.wallet.kind == WalletKind.SAVINGS }
                .map { row ->
                    SavingsWalletBreakdown(
                        wallet = row.wallet.toDomain(),
                        walletBalanceCentavos = row.balanceCentavos,
                        goals = goalsByWallet[row.wallet.id].orEmpty(),
                    )
                }
        }
    }

    fun observeGoalAllocations(goalId: String): Flow<List<SavingsGoalAllocation>> {
        return savingsGoalDao.observeAllocationsForGoal(goalId).map { rows ->
            rows.map { it.toDomain() }
        }
    }

    suspend fun getDeadlinesDueForReminder(
        todayEpochDay: Long,
        remindDaysBefore: Int = 7,
    ): List<SavingsGoalProgress> {
        val maxEpochDay = todayEpochDay + remindDaysBefore.coerceAtLeast(0)
        return savingsGoalDao.getActiveGoalsWithDeadlineBy(maxEpochDay)
            .map { row ->
                SavingsGoalProgress(
                    goal = row.goal.toDomain(),
                    allocatedCentavos = row.allocatedCentavos,
                )
            }
            .filter { progress ->
                val target = progress.goal.targetCentavos
                target == null || progress.allocatedCentavos < target
            }
    }

    suspend fun createSavingsGoal(
        walletId: String,
        name: String,
        targetCentavos: Long?,
        deadlineEpochDay: Long?,
    ): String {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Goal name is required" }
        if (targetCentavos != null) {
            require(targetCentavos > 0L) { "Target amount must be greater than zero" }
        }
        val id = UUID.randomUUID().toString()
        database.withTransaction {
            val wallet = requireNotNull(walletDao.getById(walletId)) { "Savings wallet not found" }
            require(wallet.kind == WalletKind.SAVINGS) { "Goals can only be created inside a savings wallet" }
            val nextSort = savingsGoalDao.getMaxSortOrder(walletId) + 1
            savingsGoalDao.insert(
                SavingsGoalEntity(
                    id = id,
                    walletId = walletId,
                    name = cleaned,
                    targetCentavos = targetCentavos,
                    deadlineEpochDay = deadlineEpochDay,
                    isArchived = false,
                    sortOrder = nextSort,
                ),
            )
        }
        return id
    }

    suspend fun updateSavingsGoal(
        goalId: String,
        name: String,
        targetCentavos: Long?,
        deadlineEpochDay: Long?,
    ) {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Goal name is required" }
        if (targetCentavos != null) {
            require(targetCentavos > 0L) { "Target amount must be greater than zero" }
        }
        database.withTransaction {
            requireNotNull(savingsGoalDao.getGoalById(goalId)) { "Savings goal not found" }
            savingsGoalDao.updateGoal(
                goalId = goalId,
                name = cleaned,
                targetCentavos = targetCentavos,
                deadlineEpochDay = deadlineEpochDay,
            )
        }
    }

    /**
     * Deletes a savings goal and its virtual earmarks only.
     * Allocated funds return to unallocated savings in the parent wallet; no real money or transactions are deleted.
     */
    suspend fun deleteSavingsGoal(goalId: String) {
        database.withTransaction {
            requireNotNull(savingsGoalDao.getGoalById(goalId)) { "Savings goal not found" }
            val allocationIds = savingsGoalDao.getAllocationIdsForGoal(goalId)
            savingsGoalDao.deleteGoalById(goalId)
        }
    }

    suspend fun allocateWithinSavings(
        goalId: String,
        amountCentavos: Long,
        direction: GoalAllocationDirection,
        note: String,
        occurredAtMillis: Long,
    ): String {
        require(amountCentavos > 0L) { "Allocation amount must be greater than zero" }
        val allocationId = UUID.randomUUID().toString()
        database.withTransaction {
            val goal = requireNotNull(savingsGoalDao.getGoalById(goalId)) { "Savings goal not found" }
            val wallet = requireNotNull(walletDao.getById(goal.walletId)) { "Parent wallet not found" }
            require(wallet.kind == WalletKind.SAVINGS) { "Goals can only belong to savings wallets" }

            when (direction) {
                GoalAllocationDirection.ALLOCATE -> {
                    val walletBalance = walletDao.getBalanceCentavos(wallet.id) ?: 0L
                    val totalAllocated = savingsGoalDao.getTotalAllocatedInWalletCentavos(wallet.id)
                    val unallocated = walletBalance - totalAllocated
                    require(amountCentavos <= unallocated) {
                        "Cannot allocate more than unallocated savings in ${wallet.name}"
                    }
                }
                GoalAllocationDirection.RELEASE -> {
                    val goalAllocated = savingsGoalDao.getGoalAllocatedCentavos(goalId)
                    require(amountCentavos <= goalAllocated) {
                        "Cannot release more than currently allocated to ${goal.name}"
                    }
                }
            }

            savingsGoalDao.insertAllocation(
                SavingsGoalAllocationEntity(
                    id = allocationId,
                    goalId = goalId,
                    amountCentavos = amountCentavos,
                    direction = direction,
                    linkedTransferGroupId = null,
                    note = note.trim(),
                    occurredAtMillis = occurredAtMillis,
                ),
            )
        }
        return allocationId
    }
}
