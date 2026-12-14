package com.pitaka.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "debt_payments",
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["debtId"])],
)
data class DebtPaymentEntity(
    @PrimaryKey val id: String,
    val debtId: String,
    val amountCentavos: Long,
    val paidAtMillis: Long,
    val note: String,
)
