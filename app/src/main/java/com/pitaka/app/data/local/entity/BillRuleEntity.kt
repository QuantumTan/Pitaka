package com.pitaka.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.PlannedFlowDirection

@Entity(
    tableName = "bill_rules",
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
    ],
)
data class BillRuleEntity(
    @PrimaryKey val id: String,
    val title: String,
    val defaultAmountCentavos: Long,
    val categoryId: String,
    val defaultWalletId: String?,
    val recurrence: BillRecurrence,
    val dayOfMonth: Int?,
    val secondDayOfMonth: Int?,
    val remindDaysBefore: Int = 2,
    val isActive: Boolean = true,
    val direction: PlannedFlowDirection = PlannedFlowDirection.EXPENSE,
)
