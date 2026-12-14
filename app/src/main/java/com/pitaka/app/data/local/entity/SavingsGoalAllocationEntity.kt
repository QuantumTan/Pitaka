package com.pitaka.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pitaka.app.data.local.model.GoalAllocationDirection

@Entity(
    tableName = "savings_goal_allocations",
    foreignKeys = [
        ForeignKey(
            entity = SavingsGoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["goalId"]),
        Index(value = ["linkedTransferGroupId"]),
    ],
)
data class SavingsGoalAllocationEntity(
    @PrimaryKey val id: String,
    val goalId: String,
    val amountCentavos: Long,
    val direction: GoalAllocationDirection,
    val linkedTransferGroupId: String?,
    val note: String,
    val occurredAtMillis: Long,
)
