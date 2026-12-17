package com.pitaka.app.data.repository

import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.EntryTemplateEntity
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.EntryTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class TemplateRepository(
    private val database: PitakaDatabase,
) {
    private val dao get() = database.entryTemplateDao()

    fun observeTemplates(direction: CategoryDirection): Flow<List<EntryTemplate>> =
        dao.observeByDirection(direction).map { rows -> rows.map { it.toDomain() } }

    fun observeAllTemplates(): Flow<List<EntryTemplate>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    suspend fun saveTemplate(
        title: String,
        direction: CategoryDirection,
        amountCentavos: Long,
        walletId: String?,
        categoryId: String,
        note: String,
    ): String {
        val trimmedTitle = title.trim()
        require(trimmedTitle.isNotEmpty()) { "Template name cannot be empty" }
        require(amountCentavos > 0L) { "Template amount must be greater than ₱0.00" }
        val id = UUID.randomUUID().toString()
        val nextSortOrder = dao.getMaxSortOrder() + 1
        dao.upsert(
            EntryTemplateEntity(
                id = id,
                title = trimmedTitle,
                direction = direction,
                amountCentavos = amountCentavos,
                walletId = walletId,
                categoryId = categoryId,
                note = note.trim(),
                sortOrder = nextSortOrder,
                useCount = 0,
            ),
        )
        return id
    }

    suspend fun recordTemplateUsed(templateId: String) {
        dao.incrementUseCount(templateId)
    }

    suspend fun deleteTemplate(templateId: String) {
        dao.deleteById(templateId)
    }

    private fun EntryTemplateEntity.toDomain(): EntryTemplate = EntryTemplate(
        id = id,
        title = title,
        direction = direction,
        amountCentavos = amountCentavos,
        walletId = walletId,
        categoryId = categoryId,
        note = note,
        sortOrder = sortOrder,
        useCount = useCount,
    )
}
