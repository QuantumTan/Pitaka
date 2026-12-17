package com.pitaka.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pitaka.app.domain.model.RoutineOccurrenceStatus

@Entity(
    tableName = "routine_occurrences",
    foreignKeys = [
        ForeignKey(
            entity = RoutineRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineRuleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["routineRuleId", "scheduledEpochDay"], unique = true),
        Index(value = ["status", "scheduledEpochDay"]),
        Index(value = ["transactionId"]),
    ],
)
data class RoutineOccurrenceEntity(
    @PrimaryKey val id: String,
    val routineRuleId: String,
    val scheduledEpochDay: Long,
    val triggerMinuteOfDay: Int,
    val expectedAmountCentavos: Long,
    val status: RoutineOccurrenceStatus,
    val confirmedAmountCentavos: Long?,
    val confirmedAtMillis: Long?,
    val transactionId: String?,
)
