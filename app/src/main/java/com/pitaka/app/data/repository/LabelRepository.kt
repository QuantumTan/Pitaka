package com.pitaka.app.data.repository

import androidx.room.withTransaction
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.LabelEntity
import com.pitaka.app.data.local.entity.TransactionLabelCrossRef
import com.pitaka.app.domain.model.Label
import com.pitaka.app.domain.model.LabelWithCount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class LabelRepository(
    private val database: PitakaDatabase,
) {
    private val dao get() = database.labelDao()

    fun observeLabelsWithCount(): Flow<List<LabelWithCount>> =
        dao.observeLabelsWithUsageCount().map { rows ->
            rows.map { row ->
                LabelWithCount(
                    label = Label(
                        id = row.label.id,
                        name = row.label.name,
                        toneIndex = row.label.toneIndex,
                        createdAtMillis = row.label.createdAtMillis,
                    ),
                    usageCount = row.usageCount,
                )
            }
        }

    fun observeLabelsByTransactionId(): Flow<Map<String, List<Label>>> =
        dao.observeAllTransactionLabels().map { rows ->
            rows.groupBy { it.transactionId }.mapValues { (_, items) ->
                items.map { item ->
                    Label(
                        id = item.labelId,
                        name = item.labelName,
                        toneIndex = item.toneIndex,
                    )
                }
            }
        }

    suspend fun createLabel(
        name: String,
        toneIndex: Int = 0,
        nowMillis: Long = System.currentTimeMillis(),
    ): Label {
        val cleaned = normalizeLabelName(name)
        require(cleaned.isNotEmpty()) { "Label name is required" }
        return database.withTransaction {
            val existing = dao.findByNameIgnoreCase(cleaned)
            if (existing != null) {
                Label(existing.id, existing.name, existing.toneIndex, existing.createdAtMillis)
            } else {
                val id = "lbl_${UUID.randomUUID()}"
                val entity = LabelEntity(
                    id = id,
                    name = cleaned,
                    toneIndex = toneIndex.coerceIn(0, 7),
                    createdAtMillis = nowMillis,
                )
                dao.upsert(entity)
                Label(entity.id, entity.name, entity.toneIndex, entity.createdAtMillis)
            }
        }
    }

    suspend fun updateLabel(
        labelId: String,
        name: String,
        toneIndex: Int,
    ) {
        val cleaned = normalizeLabelName(name)
        require(cleaned.isNotEmpty()) { "Label name is required" }
        database.withTransaction {
            requireNotNull(dao.getById(labelId)) { "Label not found" }
            val duplicate = dao.findByNameIgnoreCase(cleaned)
            require(duplicate == null || duplicate.id == labelId) {
                "Label \"#$cleaned\" already exists"
            }
            dao.updateLabel(labelId, cleaned, toneIndex.coerceIn(0, 7))
        }
    }

    suspend fun deleteLabel(labelId: String) {
        dao.deleteById(labelId)
    }

    suspend fun setLabelsForTransaction(
        transactionId: String,
        labelIds: Collection<String>,
    ) {
        database.withTransaction {
            dao.deleteLinksForTransaction(transactionId)
            val refs = labelIds.distinct().map { labelId ->
                TransactionLabelCrossRef(transactionId = transactionId, labelId = labelId)
            }
            if (refs.isNotEmpty()) {
                dao.insertCrossRefs(refs)
            }
        }
    }

    suspend fun resolveOrCreateLabelIds(
        names: Collection<String>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<String> {
        val cleaned = names.map(::normalizeLabelName).filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        if (cleaned.isEmpty()) return emptyList()
        return database.withTransaction {
            cleaned.map { name ->
                val existing = dao.findByNameIgnoreCase(name)
                if (existing != null) {
                    existing.id
                } else {
                    val id = "lbl_${UUID.randomUUID()}"
                    dao.upsert(
                        LabelEntity(
                            id = id,
                            name = name,
                            toneIndex = (name.hashCode() and Int.MAX_VALUE) % LABEL_TONE_COUNT,
                            createdAtMillis = nowMillis,
                        ),
                    )
                    id
                }
            }
        }
    }

    companion object {
        private const val LABEL_TONE_COUNT = 8

        fun normalizeLabelName(raw: String): String =
            raw.trim().removePrefix("#").replace(Regex("\\s+"), "").take(24)
    }
}
