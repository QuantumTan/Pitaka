package com.pitaka.app.data.repository

import androidx.room.withTransaction
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.RoutineOccurrenceEntity
import com.pitaka.app.data.local.entity.RoutineRuleEntity
import com.pitaka.app.data.local.entity.TransactionEntity
import com.pitaka.app.data.local.mapper.toDomain
import com.pitaka.app.domain.calculator.RoutineScheduleCalculator
import com.pitaka.app.domain.model.PendingRoutineItem
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineOccurrenceStatus
import com.pitaka.app.domain.model.RoutineRuleItem
import com.pitaka.app.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import java.util.UUID

data class ConfirmAllRoutinesResult(
    val confirmedCount: Int,
    val skippedDueToMissingWalletCount: Int = 0,
    val failedCount: Int = 0,
)

class RoutineRepository(
    private val database: PitakaDatabase,
) {
    private val routineDao = database.routineDao()
    private val transactionDao = database.transactionDao()
    private val walletDao = database.walletDao()
    private val savingsGuard = SavingsAllocationGuard(walletDao, database.savingsGoalDao())

    fun observeRoutineRules(): Flow<List<RoutineRuleItem>> =
        routineDao.observeRulesWithDetails().map { rows -> rows.map { it.toDomain() } }

    fun observePendingOccurrences(): Flow<List<PendingRoutineItem>> =
        routineDao.observePendingWithDetails().map { rows -> rows.map { it.toDomain() } }

    /**
     * Idempotently expires stale pending occurrences older than [lookbackDays] and materializes
     * all due occurrences for active routine rules up to [now].
     *
     * Returns the number of newly created PENDING occurrences.
     */
    suspend fun materializeDueOccurrences(
        now: ZonedDateTime = ZonedDateTime.now(),
        lookbackDays: Int = RoutineScheduleCalculator.DEFAULT_LOOKBACK_DAYS,
    ): Int {
        val nowDate = now.toLocalDate()
        val todayEpochDay = nowDate.toEpochDay()
        val nowMinuteOfDay = now.hour * 60 + now.minute
        val expireCutoff = RoutineScheduleCalculator.expireBeforeEpochDay(todayEpochDay, lookbackDays)

        var insertedCount = 0
        database.withTransaction {
            routineDao.expirePendingBefore(expireCutoff)
            val activeRules = routineDao.getActiveRules()
            for (entity in activeRules) {
                val rule = entity.toDomain()
                val dueDates = RoutineScheduleCalculator.dueOccurrenceDates(
                    rule = rule,
                    nowDate = nowDate,
                    nowMinuteOfDay = nowMinuteOfDay,
                    lookbackDays = lookbackDays,
                )
                for (date in dueDates) {
                    val insertedRowId = routineDao.insertOccurrenceIgnore(
                        RoutineOccurrenceEntity(
                            id = newId(),
                            routineRuleId = rule.id,
                            scheduledEpochDay = date.toEpochDay(),
                            triggerMinuteOfDay = rule.triggerMinuteOfDay,
                            expectedAmountCentavos = rule.defaultAmountCentavos,
                            status = RoutineOccurrenceStatus.PENDING,
                            confirmedAmountCentavos = null,
                            confirmedAtMillis = null,
                            transactionId = null,
                        ),
                    )
                    if (insertedRowId != -1L) {
                        insertedCount++
                    }
                }
            }
        }
        return insertedCount
    }

    suspend fun createRoutine(
        title: String,
        direction: PlannedFlowDirection,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        note: String,
        daysOfWeekMask: Int,
        triggerMinuteOfDay: Int,
        includeTodayIfPassed: Boolean = true,
        now: ZonedDateTime = ZonedDateTime.now(),
    ): String {
        val cleanedTitle = title.trim()
        val cleanMask = daysOfWeekMask and RoutineScheduleCalculator.VALID_MASK_MAX
        require(cleanedTitle.isNotEmpty()) { "Routine name is required" }
        require(amountCentavos > 0L) { "Amount must be greater than zero" }
        require(cleanMask != 0) { "Select at least one day of the week" }
        require(triggerMinuteOfDay in 0..RoutineScheduleCalculator.MAX_MINUTE_OF_DAY) {
            "Trigger time is out of range"
        }

        val todayEpochDay = now.toLocalDate().toEpochDay()
        val nowMinuteOfDay = now.hour * 60 + now.minute
        val startEpochDay = if (!includeTodayIfPassed && nowMinuteOfDay >= triggerMinuteOfDay) {
            todayEpochDay + 1L
        } else {
            todayEpochDay
        }

        val ruleId = newId()
        val entity = RoutineRuleEntity(
            id = ruleId,
            title = cleanedTitle,
            direction = direction,
            defaultAmountCentavos = amountCentavos,
            categoryId = categoryId,
            defaultWalletId = defaultWalletId,
            note = note.trim(),
            daysOfWeekMask = cleanMask,
            triggerMinuteOfDay = triggerMinuteOfDay,
            isActive = true,
            startEpochDay = startEpochDay,
            createdAtMillis = now.toInstant().toEpochMilli(),
        )

        database.withTransaction {
            routineDao.insertRule(entity)
            val dueDates = RoutineScheduleCalculator.dueOccurrenceDates(
                rule = entity.toDomain(),
                nowDate = now.toLocalDate(),
                nowMinuteOfDay = nowMinuteOfDay,
            )
            for (date in dueDates) {
                routineDao.insertOccurrenceIgnore(
                    RoutineOccurrenceEntity(
                        id = newId(),
                        routineRuleId = ruleId,
                        scheduledEpochDay = date.toEpochDay(),
                        triggerMinuteOfDay = triggerMinuteOfDay,
                        expectedAmountCentavos = amountCentavos,
                        status = RoutineOccurrenceStatus.PENDING,
                        confirmedAmountCentavos = null,
                        confirmedAtMillis = null,
                        transactionId = null,
                    ),
                )
            }
        }
        return ruleId
    }

    /**
     * Updates a routine rule and refreshes still-PENDING occurrences only; past confirmed history
     * is never rewritten.
     */
    suspend fun updateRoutine(
        ruleId: String,
        title: String,
        direction: PlannedFlowDirection,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        note: String,
        daysOfWeekMask: Int,
        triggerMinuteOfDay: Int,
        now: ZonedDateTime = ZonedDateTime.now(),
    ) {
        val cleanedTitle = title.trim()
        val cleanMask = daysOfWeekMask and RoutineScheduleCalculator.VALID_MASK_MAX
        require(cleanedTitle.isNotEmpty()) { "Routine name is required" }
        require(amountCentavos > 0L) { "Amount must be greater than zero" }
        require(cleanMask != 0) { "Select at least one day of the week" }
        require(triggerMinuteOfDay in 0..RoutineScheduleCalculator.MAX_MINUTE_OF_DAY) {
            "Trigger time is out of range"
        }

        database.withTransaction {
            val existing = requireNotNull(routineDao.getRuleById(ruleId)) { "Routine not found" }
            routineDao.updateRule(
                ruleId = ruleId,
                title = cleanedTitle,
                direction = direction,
                defaultAmountCentavos = amountCentavos,
                categoryId = categoryId,
                defaultWalletId = defaultWalletId,
                note = note.trim(),
                daysOfWeekMask = cleanMask,
                triggerMinuteOfDay = triggerMinuteOfDay,
            )
            routineDao.updatePendingOccurrencesForRule(
                ruleId = ruleId,
                expectedAmountCentavos = amountCentavos,
                triggerMinuteOfDay = triggerMinuteOfDay,
            )
            val nowDate = now.toLocalDate()
            val todayEpochDay = nowDate.toEpochDay()
            val nowMinuteOfDay = now.hour * 60 + now.minute
            val existingPending = routineDao.getPendingOccurrencesForRule(ruleId)
            for (occ in existingPending) {
                val occDate = LocalDate.ofEpochDay(occ.scheduledEpochDay)
                val dayAllowed = RoutineScheduleCalculator.matchesDay(cleanMask, occDate.dayOfWeek)
                val futureToday = occ.scheduledEpochDay == todayEpochDay && triggerMinuteOfDay > nowMinuteOfDay
                if (!dayAllowed || futureToday) {
                    routineDao.deleteOccurrenceById(occ.id)
                }
            }
            if (existing.isActive) {
                val updatedRule = existing.copy(
                    title = cleanedTitle,
                    direction = direction,
                    defaultAmountCentavos = amountCentavos,
                    categoryId = categoryId,
                    defaultWalletId = defaultWalletId,
                    note = note.trim(),
                    daysOfWeekMask = cleanMask,
                    triggerMinuteOfDay = triggerMinuteOfDay,
                ).toDomain()
                val dueDates = RoutineScheduleCalculator.dueOccurrenceDates(
                    rule = updatedRule,
                    nowDate = nowDate,
                    nowMinuteOfDay = nowMinuteOfDay,
                )
                for (date in dueDates) {
                    routineDao.insertOccurrenceIgnore(
                        RoutineOccurrenceEntity(
                            id = newId(),
                            routineRuleId = ruleId,
                            scheduledEpochDay = date.toEpochDay(),
                            triggerMinuteOfDay = triggerMinuteOfDay,
                            expectedAmountCentavos = amountCentavos,
                            status = RoutineOccurrenceStatus.PENDING,
                            confirmedAmountCentavos = null,
                            confirmedAtMillis = null,
                            transactionId = null,
                        ),
                    )
                }
            }
        }
    }

    suspend fun setRoutineActive(
        ruleId: String,
        isActive: Boolean,
        now: ZonedDateTime = ZonedDateTime.now(),
    ) {
        database.withTransaction {
            val existing = routineDao.getRuleById(ruleId) ?: return@withTransaction
            if (isActive && !existing.isActive) {
                val todayEpochDay = now.toLocalDate().toEpochDay()
                val resumedStartEpochDay = maxOf(existing.startEpochDay, todayEpochDay)
                if (resumedStartEpochDay != existing.startEpochDay) {
                    database.openHelper.writableDatabase.execSQL(
                        "UPDATE routine_rules SET startEpochDay = ? WHERE id = ?",
                        arrayOf<Any>(resumedStartEpochDay, ruleId),
                    )
                }
            }
            routineDao.setRuleActive(ruleId, isActive)
        }
        if (isActive) {
            materializeDueOccurrences(now = now)
        }
    }

    suspend fun deleteRoutine(ruleId: String) {
        database.withTransaction {
            routineDao.deleteRuleById(ruleId)
        }
    }

    suspend fun confirmOccurrence(
        occurrenceId: String,
        actualAmountCentavos: Long,
        walletId: String,
        noteOverride: String? = null,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        require(actualAmountCentavos > 0L) { "Amount must be greater than zero" }
        val txnId = newId()
        val todayEpochDay = ZonedDateTime.ofInstant(
            java.time.Instant.ofEpochMilli(nowMillis),
            zoneId,
        ).toLocalDate().toEpochDay()

        database.withTransaction {
            val occurrence = requireNotNull(routineDao.getOccurrenceById(occurrenceId)) {
                "Routine check-in not found"
            }
            require(occurrence.status == RoutineOccurrenceStatus.PENDING) {
                "Routine check-in is already ${occurrence.status.name.lowercase(Locale.US)}"
            }
            val rule = requireNotNull(routineDao.getRuleById(occurrence.routineRuleId)) {
                "Routine rule not found"
            }
            val wallet = requireNotNull(walletDao.getById(walletId)) {
                "Wallet not found"
            }
            require(!wallet.isArchived) { "Selected wallet is archived" }

            val txnType = if (rule.direction == PlannedFlowDirection.INCOME) {
                TransactionType.INCOME
            } else {
                TransactionType.EXPENSE
            }
            val resolvedNote = (noteOverride ?: rule.note.ifBlank { rule.title }).trim()
            val occurredAtMillis = RoutineScheduleCalculator.scheduledOccurredAtMillis(
                scheduledEpochDay = occurrence.scheduledEpochDay,
                triggerMinuteOfDay = occurrence.triggerMinuteOfDay,
                todayEpochDay = todayEpochDay,
                nowMillis = nowMillis,
                zoneId = zoneId,
            )

            transactionDao.insert(
                TransactionEntity(
                    id = txnId,
                    type = txnType,
                    amountCentavos = actualAmountCentavos,
                    walletId = walletId,
                    categoryId = rule.categoryId,
                    transferGroupId = null,
                    billOccurrenceId = null,
                    debtPaymentId = null,
                    note = resolvedNote,
                    occurredAtMillis = occurredAtMillis,
                    createdAtMillis = nowMillis,
                ),
            )
            savingsGuard.assertWithinBalance(walletId)
            routineDao.updateOccurrenceResolution(
                occurrenceId = occurrenceId,
                status = RoutineOccurrenceStatus.CONFIRMED,
                confirmedAmountCentavos = actualAmountCentavos,
                confirmedAtMillis = nowMillis,
                transactionId = txnId,
            )
        }
        return txnId
    }

    suspend fun confirmAllPending(
        fallbackWalletId: String?,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ConfirmAllRoutinesResult {
        val pending = routineDao.getPendingOccurrences()
        if (pending.isEmpty()) return ConfirmAllRoutinesResult(confirmedCount = 0)

        val activeWalletIds = walletDao.getAll()
            .filter { !it.isArchived }
            .map { it.id }
            .toSet()

        var confirmed = 0
        var missingWallet = 0
        var failed = 0

        for (occurrence in pending) {
            val rule = routineDao.getRuleById(occurrence.routineRuleId) ?: continue
            val candidateWalletId = rule.defaultWalletId?.takeIf { it in activeWalletIds }
                ?: fallbackWalletId?.takeIf { it in activeWalletIds }
            if (candidateWalletId == null) {
                missingWallet++
                continue
            }
            val result = runCatching {
                confirmOccurrence(
                    occurrenceId = occurrence.id,
                    actualAmountCentavos = occurrence.expectedAmountCentavos,
                    walletId = candidateWalletId,
                    noteOverride = null,
                    nowMillis = nowMillis,
                    zoneId = zoneId,
                )
            }
            if (result.isSuccess) {
                confirmed++
            } else {
                failed++
            }
        }
        return ConfirmAllRoutinesResult(
            confirmedCount = confirmed,
            skippedDueToMissingWalletCount = missingWallet,
            failedCount = failed,
        )
    }

    suspend fun skipOccurrence(occurrenceId: String) {
        database.withTransaction {
            val occurrence = requireNotNull(routineDao.getOccurrenceById(occurrenceId)) {
                "Routine check-in not found"
            }
            require(occurrence.status == RoutineOccurrenceStatus.PENDING) {
                "Routine check-in is already ${occurrence.status.name.lowercase(Locale.US)}"
            }
            routineDao.updateOccurrenceStatus(occurrenceId, RoutineOccurrenceStatus.SKIPPED)
        }
    }

    suspend fun skipOlderPending(todayEpochDay: Long): Int =
        database.withTransaction {
            routineDao.skipPendingBefore(todayEpochDay)
        }

    private fun newId(): String = UUID.randomUUID().toString()
}
