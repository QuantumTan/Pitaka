package com.pitaka.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pitaka.app.domain.model.PlannedFlowDirection

@Entity(
    tableName = "routine_rules",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["defaultWalletId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["defaultWalletId"]),
        Index(value = ["isActive"]),
    ],
)
data class RoutineRuleEntity(
    @PrimaryKey val id: String,
    val title: String,
    val direction: PlannedFlowDirection,
    val defaultAmountCentavos: Long,
    val categoryId: String,
    val defaultWalletId: String?,
    val note: String,
    val daysOfWeekMask: Int,
    val triggerMinuteOfDay: Int,
    val isActive: Boolean = true,
    val startEpochDay: Long,
    val createdAtMillis: Long,
)
