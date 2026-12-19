package com.pitaka.app.data.repository

import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.CategoryBudgetEntity
import com.pitaka.app.domain.model.BudgetPeriod
import com.pitaka.app.domain.model.CategoryBudget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class BudgetRepository(
    private val database: PitakaDatabase,
) {
    private val dao get() = database.categoryBudgetDao()

    fun observeBudgets(): Flow<List<CategoryBudget>> =
        dao.observeAll().map { rows ->
            rows.map {
                CategoryBudget(
                    categoryId = it.categoryId,
                    monthlyLimitCentavos = it.monthlyLimitCentavos,
                    updatedAtMillis = it.updatedAtMillis,
                    periodType = it.periodType,
                    rolloverEnabled = it.rolloverEnabled,
                )
            }
        }

    suspend fun setMonthlyLimit(
        categoryId: String,
        monthlyLimitCentavos: Long,
        periodType: BudgetPeriod = BudgetPeriod.MONTHLY,
        rolloverEnabled: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        require(monthlyLimitCentavos > 0L) { "Limit must be greater than ₱0.00" }
        dao.upsert(
            CategoryBudgetEntity(
                categoryId = categoryId,
                monthlyLimitCentavos = monthlyLimitCentavos,
                updatedAtMillis = nowMillis,
                periodType = periodType,
                rolloverEnabled = rolloverEnabled,
            ),
        )
    }

    suspend fun removeMonthlyLimit(categoryId: String) {
        dao.deleteByCategoryId(categoryId)
    }
}
