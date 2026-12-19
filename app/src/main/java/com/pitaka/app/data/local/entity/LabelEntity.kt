package com.pitaka.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "labels",
    indices = [
        Index(value = ["name"], unique = true),
    ],
)
data class LabelEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(defaultValue = "0")
    val toneIndex: Int = 0,
    val createdAtMillis: Long,
)

@Entity(
    tableName = "transaction_labels",
    primaryKeys = ["transactionId", "labelId"],
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = LabelEntity::class,
            parentColumns = ["id"],
            childColumns = ["labelId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["labelId"]),
    ],
)
data class TransactionLabelCrossRef(
    val transactionId: String,
    val labelId: String,
)
