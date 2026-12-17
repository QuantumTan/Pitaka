package com.pitaka.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pitaka.app.domain.model.CategoryDirection

@Entity(
    tableName = "entry_templates",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["walletId"]),
        Index(value = ["categoryId"]),
        Index(value = ["direction"]),
    ],
)
data class EntryTemplateEntity(
    @PrimaryKey val id: String,
    val title: String,
    val direction: CategoryDirection,
    val amountCentavos: Long,
    val walletId: String?,
    val categoryId: String,
    val note: String,
    val sortOrder: Int = 0,
    val useCount: Int = 0,
)
