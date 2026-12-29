package com.pitaka.app.data.repository

import androidx.room.withTransaction
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.DebtEntity
import com.pitaka.app.data.local.entity.DebtPaymentEntity
import com.pitaka.app.data.local.entity.PersonEntity
import com.pitaka.app.data.local.entity.TransactionEntity
import com.pitaka.app.data.local.mapper.toDomain
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.DebtPayment
import com.pitaka.app.domain.model.DebtStatus
import com.pitaka.app.domain.model.DebtWithBalance
import com.pitaka.app.domain.model.Person
import com.pitaka.app.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.util.Locale
import java.util.UUID

class DebtRepository(
    private val database: PitakaDatabase,
) {
    private val debtDao = database.debtDao()
    private val transactionDao = database.transactionDao()
    private val savingsGuard = SavingsAllocationGuard(database.walletDao(), database.savingsGoalDao())

    fun observeDebtsWithBalances(): Flow<List<DebtWithBalance>> {
        return debtDao.observeDebtsWithBalances().map { rows ->
            rows.map {
                DebtWithBalance(
                    debt = it.debt.toDomain(),
                    personName = it.personName,
                    paidCentavos = it.paidCentavos,
                )
            }
        }
    }

    fun observePeople(): Flow<List<Person>> = debtDao.observeAllPeople().map { rows ->
        rows.map { it.toDomain() }
    }

    fun observePaymentsForDebt(debtId: String): Flow<List<DebtPayment>> =
        debtDao.observePaymentsForDebt(debtId).map { rows ->
            rows.map { it.toDomain() }
        }

    fun observePaymentsForDebts(debtIds: List<String>): Flow<Map<String, List<DebtPayment>>> {
        val distinctIds = debtIds.distinct()
        if (distinctIds.isEmpty()) return flowOf(emptyMap())
        if (distinctIds.size <= 900) {
            return debtDao.observePaymentsForDebts(distinctIds).map { rows ->
                val grouped = rows.map { it.toDomain() }.groupBy { it.debtId }
                distinctIds.associateWith { grouped[it].orEmpty() }
            }
        }
        val chunkFlows = distinctIds.chunked(900).map { chunk ->
            debtDao.observePaymentsForDebts(chunk).map { rows ->
                rows.map { it.toDomain() }
            }
        }
        return combine(chunkFlows) { lists ->
            val grouped = lists.asSequence().flatten().groupBy { it.debtId }
            distinctIds.associateWith { grouped[it].orEmpty() }
        }
    }

    suspend fun getDueForReminder(
        todayEpochDay: Long,
        remindDaysBefore: Int = 2,
    ): List<DebtWithBalance> {
        val maxEpochDay = todayEpochDay + remindDaysBefore.coerceAtLeast(0)
        return debtDao.getOpenDebtsWithBalancesDueBy(maxEpochDay).map { row ->
            DebtWithBalance(
                debt = row.debt.toDomain(),
                personName = row.personName,
                paidCentavos = row.paidCentavos,
            )
        }
    }

    suspend fun recordDebt(
        personName: String,
        direction: DebtDirection,
        principalCentavos: Long,
        dueEpochDay: Long?,
        note: String,
        updateWalletBalance: Boolean,
        walletId: String?,
        occurredAtMillis: Long,
        nowMillis: Long = occurredAtMillis,
    ): String {
        val cleanedName = personName.trim()
        require(cleanedName.isNotEmpty()) { "Person name is required" }
        require(principalCentavos > 0L) { "Debt amount must be greater than zero" }
        if (updateWalletBalance) {
            require(!walletId.isNullOrBlank()) { "Wallet is required when updating wallet balance" }
        }

        val debtId = newId()
        database.withTransaction {
            val normalizedName = cleanedName.lowercase(Locale.US)
            val existingPerson = debtDao.getPersonByNormalizedName(normalizedName)
            val person = existingPerson ?: PersonEntity(
                id = newId(),
                name = cleanedName,
                normalizedName = normalizedName,
            ).also {
                debtDao.insertPerson(it)
            }

            val originTxnId = if (updateWalletBalance && walletId != null) {
                val txnId = newId()
                val txnType = when (direction) {
                    DebtDirection.I_OWE -> TransactionType.DEBT_BORROWED
                    DebtDirection.OWED_TO_ME -> TransactionType.DEBT_LENT
                }
                transactionDao.insert(
                    TransactionEntity(
                        id = txnId,
                        type = txnType,
                        amountCentavos = principalCentavos,
                        walletId = walletId,
                        categoryId = null,
                        transferGroupId = null,
                        billOccurrenceId = null,
                        debtPaymentId = null,
                        note = note.trim(),
                        occurredAtMillis = occurredAtMillis,
                        createdAtMillis = nowMillis,
                    ),
                )
                savingsGuard.assertWithinBalance(walletId)
                txnId
            } else {
                null
            }

            debtDao.insertDebt(
                DebtEntity(
                    id = debtId,
                    personId = person.id,
                    direction = direction,
                    principalCentavos = principalCentavos,
                    dueEpochDay = dueEpochDay,
                    originTransactionId = originTxnId,
                    note = note.trim(),
                    status = DebtStatus.OPEN,
                    createdAtMillis = nowMillis,
                ),
            )
        }
        return debtId
    }

    suspend fun recordDebtPayment(
        debtId: String,
        amountCentavos: Long,
        walletId: String,
        note: String,
        paidAtMillis: Long,
        nowMillis: Long = paidAtMillis,
    ): String {
        require(amountCentavos > 0L) { "Payment amount must be greater than zero" }
        val paymentId = newId()
        database.withTransaction {
            val debt = requireNotNull(debtDao.getDebtById(debtId)) { "Debt not found" }
            val alreadyPaid = debtDao.getTotalPaidCentavos(debtId)
            val remaining = debt.principalCentavos - alreadyPaid
            require(amountCentavos <= remaining) {
                "Payment exceeds remaining utang balance"
            }

            debtDao.insertPayment(
                DebtPaymentEntity(
                    id = paymentId,
                    debtId = debtId,
                    amountCentavos = amountCentavos,
                    paidAtMillis = paidAtMillis,
                    note = note.trim(),
                ),
            )

            val txnType = when (debt.direction) {
                DebtDirection.I_OWE -> TransactionType.DEBT_REPAYMENT_OUT
                DebtDirection.OWED_TO_ME -> TransactionType.DEBT_REPAYMENT_IN
            }
            val repaymentTxnId = newId()
            transactionDao.insert(
                TransactionEntity(
                    id = repaymentTxnId,
                    type = txnType,
                    amountCentavos = amountCentavos,
                    walletId = walletId,
                    categoryId = null,
                    transferGroupId = null,
                    billOccurrenceId = null,
                    debtPaymentId = paymentId,
                    note = note.trim(),
                    occurredAtMillis = paidAtMillis,
                    createdAtMillis = nowMillis,
                ),
            )
            savingsGuard.assertWithinBalance(walletId)

            if (remaining - amountCentavos == 0L) {
                debtDao.updateDebtStatus(debtId, DebtStatus.SETTLED)
            }
        }
        return paymentId
    }

    suspend fun deleteDebtPayment(paymentId: String) {
        database.withTransaction {
            val linkedTxns = transactionDao.getByDebtPaymentId(paymentId)
            val affectedWallets = linkedTxns
                .map { it.walletId }
                .distinct()
            deleteDebtPaymentInTransaction(debtDao, paymentId)
            affectedWallets.forEach { savingsGuard.assertWithinBalance(it) }
        }
    }

    suspend fun updateDebtDueDate(debtId: String, dueEpochDay: Long?) {
        database.withTransaction {
            requireNotNull(debtDao.getDebtById(debtId)) { "Debt not found" }
            debtDao.updateDebtDueDate(debtId, dueEpochDay)
        }
    }

    suspend fun updateDebtNote(debtId: String, note: String) {
        val cleanedNote = note.trim()
        database.withTransaction {
            val debt = requireNotNull(debtDao.getDebtById(debtId)) { "Debt not found" }
            debtDao.updateDebtNote(debtId, cleanedNote)
            val originTxn = debt.originTransactionId?.let { transactionDao.getById(it) }
            if (originTxn != null &&
                (originTxn.type == TransactionType.DEBT_LENT || originTxn.type == TransactionType.DEBT_BORROWED)
            ) {
                transactionDao.updateNote(originTxn.id, cleanedNote)
            }
        }
    }

    suspend fun deleteDebt(debtId: String) {
        database.withTransaction {
            val debt = debtDao.getDebtById(debtId) ?: return@withTransaction
            val originTxn = debt.originTransactionId?.let { transactionDao.getById(it) }
            val originTxnToDelete = originTxn?.takeIf {
                it.type == TransactionType.DEBT_LENT || it.type == TransactionType.DEBT_BORROWED
            }
            val payments = debtDao.getPaymentsForDebt(debtId)
            val paymentIds = payments.map { it.id }
            val repaymentTxns = if (paymentIds.isNotEmpty()) {
                paymentIds.chunked(900).flatMap { transactionDao.getByDebtPaymentIds(it) }
            } else {
                emptyList()
            }

            val affectedWallets = buildList {
                originTxnToDelete?.walletId?.let { add(it) }
                repaymentTxns.forEach { add(it.walletId) }
            }.distinct()

            // Deleting debt cascades to debt_payments -> linked repayment transactions.
            debtDao.deleteDebtById(debtId)
            // Only remove origin transaction when it is a dedicated debt-origin entry;
            // keep KKB split EXPENSE transactions intact.
            originTxnToDelete?.let { transactionDao.deleteById(it.id) }

            affectedWallets.forEach { savingsGuard.assertWithinBalance(it) }
        }
    }

    private fun newId(): String = UUID.randomUUID().toString()
}
