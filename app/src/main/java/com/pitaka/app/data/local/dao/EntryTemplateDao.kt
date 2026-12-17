package com.pitaka.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.pitaka.app.data.local.entity.EntryTemplateEntity
import com.pitaka.app.domain.model.CategoryDirection
import kotlinx.coroutines.flow.Flow

@Dao
interface EntryTemplateDao {
    @Query("SELECT * FROM entry_templates ORDER BY useCount DESC, sortOrder ASC, title ASC")
    fun observeAll(): Flow<List<EntryTemplateEntity>>

    @Query("SELECT * FROM entry_templates WHERE direction = :direction ORDER BY useCount DESC, sortOrder ASC, title ASC")
    fun observeByDirection(direction: CategoryDirection): Flow<List<EntryTemplateEntity>>

    @Query("SELECT * FROM entry_templates ORDER BY sortOrder ASC, title ASC")
    suspend fun getAll(): List<EntryTemplateEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM entry_templates")
    suspend fun getMaxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(template: EntryTemplateEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(templates: List<EntryTemplateEntity>)

    @Query("UPDATE entry_templates SET useCount = useCount + 1 WHERE id = :id")
    suspend fun incrementUseCount(id: String)

    @Query("DELETE FROM entry_templates WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM entry_templates WHERE categoryId = :categoryId")
    suspend fun countByCategoryId(categoryId: String): Int

    @Query("DELETE FROM entry_templates")
    suspend fun deleteAll()
}
