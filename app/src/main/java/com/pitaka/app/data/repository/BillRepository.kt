package com.pitaka.app.data.repository

import androidx.room.withTransaction
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.BillOccurrenceEntity
import com.pitaka.app.data.local.entity.BillRuleEntity
import com.pitaka.app.data.local.entity.TransactionEntity
import com.pitaka.app.data.local.mapper.toDomain
import com.pitaka.app.domain.calculator.BillRecurrenceCalculator
import com.pitaka.app.domain.model.BillOccurrenceItem
import com.pitaka.app.domain.model.BillOccurrenceStatus
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

class BillRepository(
    private val database: PitakaDatabase,
) {
    private val billDao = database.billDao()
    private val transactionDao = database.transactionDao()
    private val savingsGuard = SavingsAllocationGuard(database.walletDao(), database.savingsGoalDao())

    fun observeBillOccurrences(): Flow<List<BillOccurrenceItem>> {
        return billDao.observeOccurrencesWithRule().map { rows ->
            rows.map { row ->
                BillOccurrenceItem(
                    occurrence = row.occurrence.toDomain(),
                    rule = row.rule.toDomain(),
                    categoryName = row.categoryName,
                )
            }
        }
    }

    suspend fun getDueForReminder(todayEpochDay: Long): List<BillOccurrenceItem> {
        return billDao.getDueForReminder(todayEpochDay).map { row ->
            BillOccurrenceItem(
                occurrence = row.occurrence.toDomain(),
                rule = row.rule.toDomain(),
                categoryName = row.categoryName,
            )
        }
    }

    suspend fun createBill(
        title: String,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        recurrence: BillRecurrence,
        dueEpochDay: Long,
        remindDaysBefore: Int = 2,
        direction: PlannedFlowDirection = PlannedFlowDirection.EXPENSE,
    ): String {
        val cleaned = title.trim()
        require(cleaned.isNotEmpty()) { "Title is required" }
        require(amountCentavos > 0L) { "Amount must be greater than zero" }
        require(remindDaysBefore in 0..30) { "Reminder days must be between 0 and 30" }

        val dueDate = LocalDate.ofEpochDay(dueEpochDay)
        val (dayOfMonth, secondDayOfMonth) = when (recurrence) {
            BillRecurrence.MONTHLY, BillRecurrence.YEARLY -> dueDate.dayOfMonth to null
            BillRecurrence.SEMI_MONTHLY -> 15 to 30
            BillRecurrence.ONE_TIME, BillRecurrence.WEEKLY -> null to null
        }

        val ruleId = newId()
        val occurrenceId = newId()
        database.withTransaction {
            billDao.insertRule(
                BillRuleEntity(
                    id = ruleId,
                    title = cleaned,
                    defaultAmountCentavos = amountCentavos,
                    categoryId = categoryId,
                    defaultWalletId = defaultWalletId,
                    recurrence = recurrence,
                    dayOfMonth = dayOfMonth,
                    secondDayOfMonth = secondDayOfMonth,
                    remindDaysBefore = remindDaysBefore,
                    isActive = true,
                    direction = direction,
                ),
            )
            billDao.insertOccurrence(
                BillOccurrenceEntity(
                    id = occurrenceId,
                    billRuleId = ruleId,
                    dueEpochDay = dueEpochDay,
                    expectedAmountCentavos = amountCentavos,
                    status = BillOccurrenceStatus.UNPAID,
                    paidAmountCentavos = null,
                    paidAtMillis = null,
                ),
            )
        }
        return ruleId
    }

    /**
     * Updates a bill rule and its UNPAID occurrences only; past paid history is never rewritten.
     */
    suspend fun updateBillRule(
        ruleId: String,
        title: String,
        amountCentavos: Long,
        categoryId: String,
        defaultWalletId: String?,
        recurrence: BillRecurrence,
        remindDaysBefore: Int,
        anchorDueEpochDay: Long? = null,
    ) {
        val cleaned = title.trim()
        require(cleaned.isNotEmpty()) { "Bill name is required" }
        require(amountCentavos > 0L) { "Bill amount must be greater than zero" }
        require(remindDaysBefore in 0..30) { "Reminder days must be between 0 and 30" }

        database.withTransaction {
            val existing = requireNotNull(billDao.getRuleById(ruleId)) { "Bill not found" }
            val anchorDate = anchorDueEpochDay?.let { LocalDate.ofEpochDay(it) }
            val (dayOfMonth, secondDayOfMonth) = when (recurrence) {
                BillRecurrence.MONTHLY, BillRecurrence.YEARLY ->
                    (anchorDate?.dayOfMonth ?: existing.dayOfMonth) to null
                BillRecurrence.SEMI_MONTHLY -> 15 to 30
                BillRecurrence.ONE_TIME, BillRecurrence.WEEKLY -> null to null
            }

            billDao.updateRule(
                ruleId = ruleId,
                title = cleaned,
                defaultAmountCentavos = amountCentavos,
                categoryId = categoryId,
                defaultWalletId = defaultWalletId,
                recurrence = recurrence,
                dayOfMonth = dayOfMonth,
                secondDayOfMonth = secondDayOfMonth,
                remindDaysBefore = remindDaysBefore,
            )
            billDao.updateUnpaidOccurrenceAmounts(ruleId, amountCentavos)
            if (anchorDueEpochDay != null) {
                val earliestUnpaid = billDao.getEarliestUnpaidOccurrenceForRule(ruleId)
                if (earliestUnpaid != null && earliestUnpaid.dueEpochDay != anchorDueEpochDay) {
                    val collision = billDao.getOccurrenceByRuleAndDate(ruleId, anchorDueEpochDay)
                    if (collision == null || collision.id == earliestUnpaid.id) {
                        billDao.updateOccurrenceDueDate(earliestUnpaid.id, anchorDueEpochDay)
                    }
                }
            }
        }
    }

    suspend fun skipBillOccurrence(occurrenceId: String) {
        database.withTransaction {
            val occurrence = requireNotNull(billDao.getOccurrenceById(occurrenceId)) {
                "Bill occurrence not found"
            }
            require(occurrence.status == BillOccurrenceStatus.UNPAID) {
                "Bill occurrence is already ${occurrence.status.name.lowercase(Locale.US)}"
            }
            val rule = requireNotNull(billDao.getRuleById(occurrence.billRuleId)) {
                "Bill rule not found"
            }
            billDao.updateOccurrenceStatus(occurrenceId, BillOccurrenceStatus.SKIPPED)
            generateNextOccurrenceIfRecurring(rule, occurrence.dueEpochDay)
        }
    }

    suspend fun deleteBillRule(ruleId: String) {
        database.withTransaction {
            val occurrenceIds = billDao.getOccurrenceIdsForRule(ruleId)
            billDao.deleteRuleById(ruleId)
        }
    }

    suspend fun payBillOccurrence(
        occurrenceId: String,
        actualAmountCentavos: Long,
        walletId: String,
        paidAtMillis: Long,
        nowMillis: Long = paidAtMillis,
    ): String {
        require(actualAmountCentavos > 0L) { "Bill payment amount must be greater than zero" }
        val txnId = newId()
        database.withTransaction {
            val occurrence = requireNotNull(billDao.getOccurrenceById(occurrenceId)) {
                "Bill occurrence not found"
            }
            require(occurrence.status == BillOccurrenceStatus.UNPAID) {
                "Bill occurrence is already ${occurrence.status.name.lowercase(Locale.US)}"
            }
            val rule = requireNotNull(billDao.getRuleById(occurrence.billRuleId)) {
                "Bill rule not found"
            }

            val txnType = if (rule.direction == PlannedFlowDirection.INCOME) {
                TransactionType.INCOME
            } else {
                TransactionType.EXPENSE
            }
            transactionDao.insert(
                TransactionEntity(
                    id = txnId,
                    type = txnType,
                    amountCentavos = actualAmountCentavos,
                    walletId = walletId,
                    categoryId = rule.categoryId,
                    transferGroupId = null,
                    billOccurrenceId = occurrenceId,
                    debtPaymentId = null,
                    note = rule.title,
                    occurredAtMillis = paidAtMillis,
                    createdAtMillis = nowMillis,
                ),
            )
            savingsGuard.assertWithinBalance(walletId)
            billDao.markOccurrencePaid(
                occurrenceId = occurrenceId,
                status = BillOccurrenceStatus.PAID,
                paidAmountCentavos = actualAmountCentavos,
                paidAtMillis = paidAtMillis,
            )
            generateNextOccurrenceIfRecurring(rule, occurrence.dueEpochDay)
        }
        return txnId
    }

    private suspend fun generateNextOccurrenceIfRecurring(
        rule: BillRuleEntity,
        currentDueEpochDay: Long,
    ) {
        if (!rule.isActive || rule.recurrence == BillRecurrence.ONE_TIME) return
        val nextDate = BillRecurrenceCalculator.nextDueDate(
            currentDueDate = LocalDate.ofEpochDay(currentDueEpochDay),
            recurrence = rule.recurrence,
            dayOfMonth = rule.dayOfMonth,
            secondDayOfMonth = rule.secondDayOfMonth,
        ) ?: return
        val nextEpochDay = nextDate.toEpochDay()
        if (billDao.countOccurrenceForDate(rule.id, nextEpochDay) == 0) {
            val nextId = newId()
            billDao.insertOccurrence(
                BillOccurrenceEntity(
                    id = nextId,
                    billRuleId = rule.id,
                    dueEpochDay = nextEpochDay,
                    expectedAmountCentavos = rule.defaultAmountCentavos,
                    status = BillOccurrenceStatus.UNPAID,
                    paidAmountCentavos = null,
                    paidAtMillis = null,
                ),
            )
        }
    }

    private fun newId(): String = UUID.randomUUID().toString()
}
