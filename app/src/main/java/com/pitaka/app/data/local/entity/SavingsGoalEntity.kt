package com.pitaka.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "savings_goals",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["walletId"])],
)
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val walletId: String,
    val name: String,
    val targetCentavos: Long?,
    val deadlineEpochDay: Long?,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
)
