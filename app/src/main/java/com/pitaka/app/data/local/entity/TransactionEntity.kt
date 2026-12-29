package com.pitaka.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pitaka.app.domain.model.TransactionType

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = BillOccurrenceEntity::class,
            parentColumns = ["id"],
            childColumns = ["billOccurrenceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = DebtPaymentEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtPaymentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["walletId", "type"]),
        Index(value = ["categoryId"]),
        Index(value = ["transferGroupId"]),
        Index(value = ["billOccurrenceId"]),
        Index(value = ["debtPaymentId"]),
        Index(value = ["occurredAtMillis"]),
        Index(value = ["isArchived", "occurredAtMillis"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val type: TransactionType,
    val amountCentavos: Long,
    val walletId: String,
    val categoryId: String?,
    val transferGroupId: String?,
    val billOccurrenceId: String?,
    val debtPaymentId: String?,
    val note: String,
    val occurredAtMillis: Long,
    val createdAtMillis: Long,
    val receiptFileName: String? = null,
    @ColumnInfo(defaultValue = "0")
    val isArchived: Boolean = false,
)
