package com.pitaka.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pitaka.app.data.local.model.DebtDirection
import com.pitaka.app.data.local.model.DebtStatus

@Entity(
    tableName = "debts",
    foreignKeys = [
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["originTransactionId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["personId"]),
        Index(value = ["originTransactionId"]),
        Index(value = ["direction", "status"]),
    ],
)
data class DebtEntity(
    @PrimaryKey val id: String,
    val personId: String,
    val direction: DebtDirection,
    val principalCentavos: Long,
    val dueEpochDay: Long?,
    val originTransactionId: String?,
    val note: String,
    val status: DebtStatus,
    val createdAtMillis: Long,
)
