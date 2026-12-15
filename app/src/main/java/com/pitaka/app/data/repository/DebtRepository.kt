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
            val person = debtDao.getPersonByNormalizedName(normalizedName) ?: PersonEntity(
                id = newId(),
                name = cleanedName,
                normalizedName = normalizedName,
            ).also { debtDao.insertPerson(it) }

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
            transactionDao.insert(
                TransactionEntity(
                    id = newId(),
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
            val affectedWallets = transactionDao.getByDebtPaymentId(paymentId)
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

    suspend fun deleteDebt(debtId: String) {
        database.withTransaction {
            val debt = debtDao.getDebtById(debtId) ?: return@withTransaction
            val payments = debtDao.getPaymentsForDebt(debtId)
            val paymentIds = payments.map { it.id }

            val affectedWallets = buildList {
                debt.originTransactionId?.let { originId ->
                    transactionDao.getById(originId)?.walletId?.let { add(it) }
                }
                if (paymentIds.isNotEmpty()) {
                    transactionDao.getByDebtPaymentIds(paymentIds).forEach { add(it.walletId) }
                }
            }.distinct()

            // Deleting debt cascades to debt_payments -> linked repayment transactions.
            debtDao.deleteDebtById(debtId)
            // Also remove origin transaction if this utang updated a wallet balance.
            debt.originTransactionId?.let { transactionDao.deleteById(it) }

            affectedWallets.forEach { savingsGuard.assertWithinBalance(it) }
        }
    }

    private fun newId(): String = UUID.randomUUID().toString()
}
