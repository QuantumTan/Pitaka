package com.pitaka.app.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.pitaka.app.data.local.entity.DebtEntity
import com.pitaka.app.data.local.entity.DebtPaymentEntity
import com.pitaka.app.data.local.entity.PersonEntity
import com.pitaka.app.domain.model.DebtStatus
import kotlinx.coroutines.flow.Flow

data class DebtWithBalanceRow(
    @Embedded val debt: DebtEntity,
    val personName: String,
    val paidCentavos: Long,
)

@Dao
interface DebtDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPerson(person: PersonEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPeople(people: List<PersonEntity>)

    @Upsert
    suspend fun upsertPerson(person: PersonEntity)

    @Upsert
    suspend fun upsertDebt(debt: DebtEntity)

    @Upsert
    suspend fun upsertPayment(payment: DebtPaymentEntity)

    @Query("SELECT * FROM people WHERE id = :id")
    suspend fun getPersonById(id: String): PersonEntity?

    @Query("DELETE FROM people WHERE id = :id")
    suspend fun deletePersonById(id: String)

    @Query("UPDATE debts SET personId = :newPersonId WHERE personId = :oldPersonId")
    suspend fun remapDebtPersonId(oldPersonId: String, newPersonId: String)

    @Query("SELECT id FROM debts WHERE personId = :personId")
    suspend fun getDebtIdsByPersonId(personId: String): List<String>

    @Query("SELECT * FROM people ORDER BY name ASC")
    fun observeAllPeople(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people ORDER BY name ASC")
    suspend fun getAllPeople(): List<PersonEntity>

    @Query("SELECT * FROM people WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun getPersonByNormalizedName(normalizedName: String): PersonEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDebt(debt: DebtEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDebts(debts: List<DebtEntity>)

    @Query("SELECT * FROM debts ORDER BY createdAtMillis ASC")
    suspend fun getAllDebts(): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :debtId")
    suspend fun getDebtById(debtId: String): DebtEntity?

    @Query("UPDATE debts SET status = :status WHERE id = :debtId")
    suspend fun updateDebtStatus(debtId: String, status: DebtStatus)

    @Query("UPDATE debts SET dueEpochDay = :dueEpochDay WHERE id = :debtId")
    suspend fun updateDebtDueDate(debtId: String, dueEpochDay: Long?)

    @Query("UPDATE debts SET note = :note WHERE id = :debtId")
    suspend fun updateDebtNote(debtId: String, note: String)

    @Query("SELECT id FROM debts WHERE originTransactionId = :transactionId")
    suspend fun getDebtIdsByOriginTransactionId(transactionId: String): List<String>

    @Query("UPDATE debts SET originTransactionId = :originTransactionId WHERE id = :debtId")
    suspend fun updateOriginTransactionId(debtId: String, originTransactionId: String?)

    @Query("DELETE FROM debts WHERE id = :debtId")
    suspend fun deleteDebtById(debtId: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: DebtPaymentEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayments(payments: List<DebtPaymentEntity>)

    @Query("SELECT * FROM debt_payments ORDER BY paidAtMillis ASC")
    suspend fun getAllPayments(): List<DebtPaymentEntity>

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId ORDER BY paidAtMillis DESC")
    fun observePaymentsForDebt(debtId: String): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debt_payments WHERE debtId IN (:debtIds) ORDER BY paidAtMillis DESC")
    fun observePaymentsForDebts(debtIds: List<String>): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId")
    suspend fun getPaymentsForDebt(debtId: String): List<DebtPaymentEntity>

    @Query("SELECT * FROM debt_payments WHERE id = :paymentId")
    suspend fun getPaymentById(paymentId: String): DebtPaymentEntity?

    @Query("DELETE FROM debt_payments WHERE id = :paymentId")
    suspend fun deletePaymentById(paymentId: String)

    @Query("DELETE FROM debt_payments")
    suspend fun deleteAllPayments()

    @Query("DELETE FROM debts")
    suspend fun deleteAllDebts()

    @Query("DELETE FROM people")
    suspend fun deleteAllPeople()

    @Query("SELECT COALESCE(SUM(amountCentavos), 0) FROM debt_payments WHERE debtId = :debtId")
    suspend fun getTotalPaidCentavos(debtId: String): Long

    @Query(
        """
        SELECT d.*,
            p.name AS personName,
            COALESCE(SUM(dp.amountCentavos), 0) AS paidCentavos
        FROM debts d
        INNER JOIN people p ON p.id = d.personId
        LEFT JOIN debt_payments dp ON dp.debtId = d.id
        GROUP BY d.id
        ORDER BY d.status ASC, d.dueEpochDay IS NULL ASC, d.dueEpochDay ASC, d.createdAtMillis DESC
        """,
    )
    fun observeDebtsWithBalances(): Flow<List<DebtWithBalanceRow>>

    @Query(
        """
        SELECT d.*,
            p.name AS personName,
            COALESCE(SUM(dp.amountCentavos), 0) AS paidCentavos
        FROM debts d
        INNER JOIN people p ON p.id = d.personId
        LEFT JOIN debt_payments dp ON dp.debtId = d.id
        WHERE d.status = 'OPEN'
          AND d.dueEpochDay IS NOT NULL
          AND d.dueEpochDay <= :maxEpochDay
        GROUP BY d.id
        HAVING (d.principalCentavos - COALESCE(SUM(dp.amountCentavos), 0)) > 0
        ORDER BY d.dueEpochDay ASC, d.createdAtMillis ASC
        """,
    )
    suspend fun getOpenDebtsWithBalancesDueBy(maxEpochDay: Long): List<DebtWithBalanceRow>
}
