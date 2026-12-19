package com.pitaka.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import com.pitaka.app.domain.model.BudgetPeriod

@Entity(
    tableName = "category_budgets",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class CategoryBudgetEntity(
    @PrimaryKey val categoryId: String,
    val monthlyLimitCentavos: Long,
    val updatedAtMillis: Long,
    @ColumnInfo(defaultValue = "'MONTHLY'")
    val periodType: BudgetPeriod = BudgetPeriod.MONTHLY,
    @ColumnInfo(defaultValue = "0")
    val rolloverEnabled: Boolean = false,
)
