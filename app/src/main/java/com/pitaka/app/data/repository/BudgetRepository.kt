package com.pitaka.app.data.repository

import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.CategoryBudgetEntity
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
                )
            }
        }

    suspend fun setMonthlyLimit(
        categoryId: String,
        monthlyLimitCentavos: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        require(monthlyLimitCentavos > 0L) { "Monthly limit must be greater than ₱0.00" }
        dao.upsert(
            CategoryBudgetEntity(
                categoryId = categoryId,
                monthlyLimitCentavos = monthlyLimitCentavos,
                updatedAtMillis = nowMillis,
            ),
        )
    }

    suspend fun removeMonthlyLimit(categoryId: String) {
        dao.deleteByCategoryId(categoryId)
    }
}
