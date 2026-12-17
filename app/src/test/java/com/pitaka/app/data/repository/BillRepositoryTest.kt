package com.pitaka.app.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.entity.BillOccurrenceEntity
import com.pitaka.app.data.local.entity.BillRuleEntity
import com.pitaka.app.data.local.entity.TransactionEntity
import com.pitaka.app.domain.model.BillOccurrenceStatus
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BillRepositoryTest {

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var billRepository: BillRepository

    private val dec2026 = YearMonth.of(2026, 12)
    private val dec14Millis = LocalDate.of(2026, 12, 14)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository = WalletRepository(database)
        transactionRepository = TransactionRepository(database)
        billRepository = BillRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun payingBillOccurrence_recordsSingleExpenseAndMarksPaid() = runTest {
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 200_000L)

        database.billDao().insertRule(
            BillRuleEntity(
                id = "bill_internet",
                title = "Internet",
                defaultAmountCentavos = 129_900L,
                categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
                defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
                recurrence = BillRecurrence.MONTHLY,
                dayOfMonth = 18,
                secondDayOfMonth = null,
                remindDaysBefore = 2,
                isActive = true,
            ),
        )
        database.billDao().insertOccurrence(
            BillOccurrenceEntity(
                id = "occ_dec",
                billRuleId = "bill_internet",
                dueEpochDay = LocalDate.of(2026, 12, 18).toEpochDay(),
                expectedAmountCentavos = 129_900L,
                status = BillOccurrenceStatus.UNPAID,
                paidAmountCentavos = null,
                paidAtMillis = null,
            ),
        )

        billRepository.payBillOccurrence(
            occurrenceId = "occ_dec",
            actualAmountCentavos = 135_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            paidAtMillis = dec14Millis,
        )

        val occ = database.billDao().getOccurrenceById("occ_dec")!!
        assertEquals(BillOccurrenceStatus.PAID, occ.status)
        assertEquals(135_000L, occ.paidAmountCentavos)

        val gcash = walletRepository.observeWalletBalances().first()
            .first { it.wallet.id == StarterDataSeeder.WALLET_GCASH_ID }.balanceCentavos
        assertEquals(65_000L, gcash)
        assertEquals(135_000L, transactionRepository.observeMonthlySummary(dec2026).first().expenseCentavos)
    }

    @Test
    fun payingRecurringBillGeneratesNextCycleAndPreservesPaidHistoryWhenRuleEdited() = runTest {
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 500_000L)
        val jan31 = LocalDate.of(2026, 1, 31)
        val ruleId = billRepository.createBill(
            title = "Internet",
            amountCentavos = 150_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.MONTHLY,
            dueEpochDay = jan31.toEpochDay(),
            remindDaysBefore = 2,
        )

        val initialOccurrences = billRepository.observeBillOccurrences().first()
        assertEquals(1, initialOccurrences.size)
        val janOccurrence = initialOccurrences.first()

        val paidAt = jan31.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        billRepository.payBillOccurrence(
            occurrenceId = janOccurrence.occurrence.id,
            actualAmountCentavos = 155_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            paidAtMillis = paidAt,
        )

        val afterPay = billRepository.observeBillOccurrences().first()
        assertEquals(2, afterPay.size)
        val paidItem = afterPay.first { it.occurrence.status == BillOccurrenceStatus.PAID }
        val nextUnpaid = afterPay.first { it.occurrence.status == BillOccurrenceStatus.UNPAID }
        assertEquals(155_000L, paidItem.occurrence.paidAmountCentavos)
        assertEquals(LocalDate.of(2026, 2, 28).toEpochDay(), nextUnpaid.occurrence.dueEpochDay)

        val summary = transactionRepository.observeMonthlySummary(YearMonth.of(2026, 1), ZoneOffset.UTC).first()
        assertEquals(155_000L, summary.expenseCentavos)

        billRepository.updateBillRule(
            ruleId = ruleId,
            title = "Fiber Internet",
            amountCentavos = 169_900L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.MONTHLY,
            remindDaysBefore = 3,
        )

        val afterEdit = billRepository.observeBillOccurrences().first()
        val paidAfterEdit = afterEdit.first { it.occurrence.id == paidItem.occurrence.id }
        val unpaidAfterEdit = afterEdit.first { it.occurrence.id == nextUnpaid.occurrence.id }
        assertEquals(155_000L, paidAfterEdit.occurrence.paidAmountCentavos)
        assertEquals(169_900L, unpaidAfterEdit.occurrence.expectedAmountCentavos)
    }

    @Test
    fun skippingRecurringBillGeneratesNextOccurrenceWithoutRecordingExpense() = runTest {
        val mar15 = LocalDate.of(2026, 3, 15)
        billRepository.createBill(
            title = "Water",
            amountCentavos = 40_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
            recurrence = BillRecurrence.SEMI_MONTHLY,
            dueEpochDay = mar15.toEpochDay(),
        )

        val firstOcc = billRepository.observeBillOccurrences().first().first()
        billRepository.skipBillOccurrence(firstOcc.occurrence.id)

        val all = billRepository.observeBillOccurrences().first()
        assertEquals(2, all.size)
        assertTrue(all.any { it.occurrence.id == firstOcc.occurrence.id && it.occurrence.status == BillOccurrenceStatus.SKIPPED })
        assertTrue(
            all.any {
                it.occurrence.status == BillOccurrenceStatus.UNPAID &&
                    it.occurrence.dueEpochDay == LocalDate.of(2026, 3, 30).toEpochDay()
            },
        )

        val summary = transactionRepository.observeMonthlySummary(YearMonth.of(2026, 3), ZoneOffset.UTC).first()
        assertEquals(0L, summary.expenseCentavos)
    }

    @Test
    fun deletingBillPaymentExpense_revertsOccurrenceToUnpaid_andRemovesUneditedUnpaidNextOccurrence() = runTest {
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 500_000L)
        val jan15 = LocalDate.of(2026, 1, 15)
        billRepository.createBill(
            title = "Internet",
            amountCentavos = 150_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.MONTHLY,
            dueEpochDay = jan15.toEpochDay(),
        )
        val janOcc = billRepository.observeBillOccurrences().first().single()
        val txId = billRepository.payBillOccurrence(
            occurrenceId = janOcc.occurrence.id,
            actualAmountCentavos = 150_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            paidAtMillis = jan15.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        assertEquals(2, billRepository.observeBillOccurrences().first().size)

        val result = transactionRepository.deleteTransactionWithUndo(txId)
        assertFalse(result.keptNextBillCycle)

        val after = billRepository.observeBillOccurrences().first()
        assertEquals(1, after.size)
        val reverted = after.single().occurrence
        assertEquals(janOcc.occurrence.id, reverted.id)
        assertEquals(BillOccurrenceStatus.UNPAID, reverted.status)
        assertNull(reverted.paidAmountCentavos)
        assertNull(reverted.paidAtMillis)
    }

    @Test
    fun deletingBillPaymentExpense_keepsNextOccurrenceWhenAlreadyPaid_andReportsKeptFlag() = runTest {
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 500_000L)
        val jan15 = LocalDate.of(2026, 1, 15)
        billRepository.createBill(
            title = "Internet",
            amountCentavos = 150_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.MONTHLY,
            dueEpochDay = jan15.toEpochDay(),
        )
        val janOcc = billRepository.observeBillOccurrences().first().single()
        val janTxId = billRepository.payBillOccurrence(
            occurrenceId = janOcc.occurrence.id,
            actualAmountCentavos = 150_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            paidAtMillis = jan15.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        val febOcc = billRepository.observeBillOccurrences().first().first { it.occurrence.status == BillOccurrenceStatus.UNPAID }
        billRepository.payBillOccurrence(
            occurrenceId = febOcc.occurrence.id,
            actualAmountCentavos = 150_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            paidAtMillis = LocalDate.of(2026, 2, 15).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )

        val result = transactionRepository.deleteTransactionWithUndo(janTxId)
        assertTrue(result.keptNextBillCycle)

        val janAfter = database.billDao().getOccurrenceById(janOcc.occurrence.id)!!
        assertEquals(BillOccurrenceStatus.UNPAID, janAfter.status)
        val febAfter = database.billDao().getOccurrenceById(febOcc.occurrence.id)
        assertNotNull(febAfter)
        assertEquals(BillOccurrenceStatus.PAID, febAfter!!.status)
    }

    @Test
    fun deletingBillPaymentExpense_keepsNextOccurrenceWhenEdited_andReportsKeptFlag() = runTest {
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 500_000L)
        val jan15 = LocalDate.of(2026, 1, 15)
        val ruleId = billRepository.createBill(
            title = "Internet",
            amountCentavos = 150_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.MONTHLY,
            dueEpochDay = jan15.toEpochDay(),
        )
        val janOcc = billRepository.observeBillOccurrences().first().single()
        val janTxId = billRepository.payBillOccurrence(
            occurrenceId = janOcc.occurrence.id,
            actualAmountCentavos = 150_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            paidAtMillis = jan15.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        val febOcc = billRepository.observeBillOccurrences().first().first { it.occurrence.status == BillOccurrenceStatus.UNPAID }

        // Edit the rule so the next unpaid occurrence has a different expected amount.
        billRepository.updateBillRule(
            ruleId = ruleId,
            title = "Internet",
            amountCentavos = 180_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.MONTHLY,
            remindDaysBefore = 2,
        )

        val result = transactionRepository.deleteTransactionWithUndo(janTxId)
        assertTrue(result.keptNextBillCycle)

        val janAfter = database.billDao().getOccurrenceById(janOcc.occurrence.id)!!
        assertEquals(BillOccurrenceStatus.UNPAID, janAfter.status)
        val febAfter = database.billDao().getOccurrenceById(febOcc.occurrence.id)
        assertNotNull(febAfter)
        assertEquals(180_000L, febAfter!!.expectedAmountCentavos)
    }

    @Test
    fun deletingBillPaymentExpense_keepsNextOccurrenceWhenItHasLinkedRecord_andReportsKeptFlag() = runTest {
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 500_000L)
        val jan15 = LocalDate.of(2026, 1, 15)
        billRepository.createBill(
            title = "Internet",
            amountCentavos = 150_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.MONTHLY,
            dueEpochDay = jan15.toEpochDay(),
        )
        val janOcc = billRepository.observeBillOccurrences().first().single()
        val janTxId = billRepository.payBillOccurrence(
            occurrenceId = janOcc.occurrence.id,
            actualAmountCentavos = 150_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            paidAtMillis = jan15.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        val febOcc = billRepository.observeBillOccurrences().first().first { it.occurrence.status == BillOccurrenceStatus.UNPAID }

        // Link a transaction to the next occurrence directly.
        database.transactionDao().insert(
            TransactionEntity(
                id = "linked_feb_tx",
                type = TransactionType.EXPENSE,
                amountCentavos = 10_000L,
                walletId = StarterDataSeeder.WALLET_GCASH_ID,
                categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
                transferGroupId = null,
                billOccurrenceId = febOcc.occurrence.id,
                debtPaymentId = null,
                note = "Partial advance",
                occurredAtMillis = dec14Millis,
                createdAtMillis = dec14Millis,
            ),
        )

        val result = transactionRepository.deleteTransactionWithUndo(janTxId)
        assertTrue(result.keptNextBillCycle)
        assertNotNull(database.billDao().getOccurrenceById(febOcc.occurrence.id))
    }

    @Test
    fun undoingDeletedBillPayment_restoresPaidStatusAndAutoGeneratedNextOccurrence() = runTest {
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 500_000L)
        val jan15 = LocalDate.of(2026, 1, 15)
        billRepository.createBill(
            title = "Internet",
            amountCentavos = 150_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.MONTHLY,
            dueEpochDay = jan15.toEpochDay(),
        )
        val janOcc = billRepository.observeBillOccurrences().first().single()
        val paidAt = jan15.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val txId = billRepository.payBillOccurrence(
            occurrenceId = janOcc.occurrence.id,
            actualAmountCentavos = 155_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            paidAtMillis = paidAt,
        )

        val deleteResult = transactionRepository.deleteTransactionWithUndo(txId)
        val snapshotId = requireNotNull(deleteResult.undoSnapshotId)
        assertEquals(1, billRepository.observeBillOccurrences().first().size)

        transactionRepository.restoreDeletedEntry(snapshotId)

        val restoredAll = billRepository.observeBillOccurrences().first()
        assertEquals(2, restoredAll.size)
        val restoredJan = restoredAll.first { it.occurrence.id == janOcc.occurrence.id }.occurrence
        assertEquals(BillOccurrenceStatus.PAID, restoredJan.status)
        assertEquals(155_000L, restoredJan.paidAmountCentavos)
        assertEquals(paidAt, restoredJan.paidAtMillis)
        assertTrue(
            restoredAll.any {
                it.occurrence.status == BillOccurrenceStatus.UNPAID &&
                    it.occurrence.dueEpochDay == LocalDate.of(2026, 2, 15).toEpochDay()
            },
        )
        assertNotNull(database.transactionDao().getById(txId))
    }

    @Test
    fun updateBillRule_updatesUnpaidOccurrenceDueDate_andRemindersExcludePlannedIncome() = runTest {
        val jan10 = LocalDate.of(2026, 1, 10)
        val jan20 = LocalDate.of(2026, 1, 20)
        val billRuleId = billRepository.createBill(
            title = "Electricity",
            amountCentavos = 200_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.MONTHLY,
            dueEpochDay = jan10.toEpochDay(),
            remindDaysBefore = 2,
        )
        billRepository.createBill(
            title = "Sweldo",
            amountCentavos = 1_500_000L,
            categoryId = StarterDataSeeder.CAT_INCOME_SALARY_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.SEMI_MONTHLY,
            dueEpochDay = jan10.toEpochDay(),
            remindDaysBefore = 2,
            direction = com.pitaka.app.domain.model.PlannedFlowDirection.INCOME,
        )

        // Update bill due date from Jan 10 -> Jan 20
        billRepository.updateBillRule(
            ruleId = billRuleId,
            title = "Electricity",
            amountCentavos = 210_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.MONTHLY,
            remindDaysBefore = 2,
            anchorDueEpochDay = jan20.toEpochDay(),
        )

        val updatedBill = billRepository.observeBillOccurrences().first()
            .first { it.rule.id == billRuleId }
        assertEquals(jan20.toEpochDay(), updatedBill.occurrence.dueEpochDay)
        assertEquals(210_000L, updatedBill.occurrence.expectedAmountCentavos)

        // Reminders on Jan 10 must NOT include Planned Income ("Sweldo") and must NOT include Electricity (now due Jan 20)
        val remindersOnJan10 = billRepository.getDueForReminder(jan10.toEpochDay())
        assertTrue(remindersOnJan10.isEmpty())

        // Reminders on Jan 18 (2 days before Jan 20) include only Electricity
        val remindersOnJan18 = billRepository.getDueForReminder(LocalDate.of(2026, 1, 18).toEpochDay())
        assertEquals(1, remindersOnJan18.size)
        assertEquals("Electricity", remindersOnJan18.single().rule.title)
    }
}
