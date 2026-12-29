package com.pitaka.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.domain.model.CategoryDirection
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Upsert
    suspend fun upsert(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("DELETE FROM categories")
    suspend fun deleteAll()

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: String): CategoryEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM categories WHERE direction = :direction")
    suspend fun getMaxSortOrder(direction: CategoryDirection): Int

    @Query("UPDATE categories SET name = :name, iconKey = :iconKey WHERE id = :id")
    suspend fun updateNameAndIcon(id: String, name: String, iconKey: String)

    @Query("SELECT COUNT(*) FROM categories WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) AND direction = :direction AND id != :excludeId")
    suspend fun countDuplicateName(name: String, direction: CategoryDirection, excludeId: String = ""): Int

    @Query(
        """
        SELECT c.*
        FROM categories c
        LEFT JOIN transactions t
            ON t.categoryId = c.id
           AND t.isArchived = 0
           AND t.type = CASE WHEN :direction = 'EXPENSE' THEN 'EXPENSE' ELSE 'INCOME' END
        WHERE c.direction = :direction
        GROUP BY c.id
        ORDER BY COUNT(t.id) DESC, c.sortOrder ASC, c.name ASC
        """,
    )
    fun observeByDirection(direction: CategoryDirection): Flow<List<CategoryEntity>>
}
