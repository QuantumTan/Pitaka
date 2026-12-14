package com.pitaka.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.model.CategoryDirection
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(categories: List<CategoryEntity>)

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: String): CategoryEntity?

    @Query("SELECT * FROM categories WHERE direction = :direction ORDER BY sortOrder ASC, name ASC")
    fun observeByDirection(direction: CategoryDirection): Flow<List<CategoryEntity>>
}
