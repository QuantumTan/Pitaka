package com.pitaka.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pitaka.app.data.local.model.BillOccurrenceStatus

@Entity(
    tableName = "bill_occurrences",
    foreignKeys = [
        ForeignKey(
            entity = BillRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["billRuleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["billRuleId"]),
        Index(value = ["dueEpochDay", "status"]),
    ],
)
data class BillOccurrenceEntity(
    @PrimaryKey val id: String,
    val billRuleId: String,
    val dueEpochDay: Long,
    val expectedAmountCentavos: Long,
    val status: BillOccurrenceStatus,
    val paidAmountCentavos: Long?,
    val paidAtMillis: Long?,
)
