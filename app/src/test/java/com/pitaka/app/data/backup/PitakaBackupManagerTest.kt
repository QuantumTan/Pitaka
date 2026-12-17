package com.pitaka.app.data.backup

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.RoutineRepository
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.RoutineScheduleCalculator
import com.pitaka.app.domain.model.PlannedFlowDirection
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PitakaBackupManagerTest {

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var savingsRepository: SavingsRepository
    private lateinit var billRepository: BillRepository
    private lateinit var debtRepository: DebtRepository
    private lateinit var backupManager: PitakaBackupManager

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository = WalletRepository(database)
        transactionRepository = TransactionRepository(database)
        savingsRepository = SavingsRepository(database)
        billRepository = BillRepository(database)
        debtRepository = DebtRepository(database)
        backupManager = PitakaBackupManager(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun fullBackupExportAndRestorePreservesEveryEntityAndBalance() = runTest {
        val t0 = LocalDate.of(2026, 5, 10).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 200_000L)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 500_000L)
        transactionRepository.recordIncome(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_INCOME_SALARY_ID,
            amountCentavos = 1_500_000L,
            note = "Allowance",
            occurredAtMillis = t0,
        )
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 12_550L,
            note = "Siomai, rice & \"gulaman\"",
            occurredAtMillis = t0 + 1_000L,
        )
        transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 100_000L,
            feeCentavos = 1_500L,
            note = "Monthly ipon",
            occurredAtMillis = t0 + 2_000L,
        )
        val goalId = savingsRepository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "Laptop",
            targetCentavos = 2_500_000L,
            deadlineEpochDay = LocalDate.of(2026, 12, 1).toEpochDay(),
        )
        savingsRepository.allocateWithinSavings(
            goalId = goalId,
            amountCentavos = 75_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "First cut",
            occurredAtMillis = t0 + 3_000L,
        )
        billRepository.createBill(
            title = "Globe Fiber",
            amountCentavos = 169_900L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.MONTHLY,
            dueEpochDay = LocalDate.of(2026, 5, 25).toEpochDay(),
        )
        val debtId = debtRepository.recordDebt(
            personName = "Kuya Ben",
            direction = DebtDirection.I_OWE,
            principalCentavos = 80_000L,
            dueEpochDay = LocalDate.of(2026, 5, 30).toEpochDay(),
            note = "Book share",
            updateWalletBalance = true,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            occurredAtMillis = t0 + 4_000L,
        )
        debtRepository.recordDebtPayment(
            debtId = debtId,
            amountCentavos = 30_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Partial",
            paidAtMillis = t0 + 5_000L,
        )

        val balancesBefore = walletRepository.observeWalletBalances().first().associate { it.wallet.id to it.balanceCentavos }
        val goalsBefore = savingsRepository.observeSavingsBreakdown().first()
        val billsBefore = billRepository.observeBillOccurrences().first()
        val debtsBefore = debtRepository.observeDebtsWithBalances().first()

        val exportedJson = backupManager.exportJson(exportedAtMillis = t0 + 10_000L)

        // Wipe the database completely
        database.savingsGoalDao().deleteAllAllocations()
        database.savingsGoalDao().deleteAllGoals()
        database.transactionDao().deleteAll()
        database.debtDao().deleteAllPayments()
        database.debtDao().deleteAllDebts()
        database.debtDao().deleteAllPeople()
        database.billDao().deleteAllOccurrences()
        database.billDao().deleteAllRules()
        database.categoryDao().deleteAll()
        database.walletDao().deleteAll()
        assertTrue(walletRepository.observeWalletBalances().first().isEmpty())

        // Restore and assert exact match
        backupManager.restoreFromJson(exportedJson)

        val balancesAfter = walletRepository.observeWalletBalances().first().associate { it.wallet.id to it.balanceCentavos }
        val goalsAfter = savingsRepository.observeSavingsBreakdown().first()
        val billsAfter = billRepository.observeBillOccurrences().first()
        val debtsAfter = debtRepository.observeDebtsWithBalances().first()

        assertEquals(balancesBefore, balancesAfter)
        assertEquals(goalsBefore.first().allocatedTotalCentavos, goalsAfter.first().allocatedTotalCentavos)
        assertEquals(billsBefore.size, billsAfter.size)
        assertEquals(debtsBefore.first().remainingCentavos, debtsAfter.first().remainingCentavos)

        // CSV export escapes commas and quotes properly
        val csv = backupManager.exportTransactionsCsv(ZoneOffset.UTC)
        assertTrue(csv.startsWith("Date,Type,Category,Wallet,Amount (PHP),Note,Transfer Group"))
        assertTrue(csv.contains("\"Siomai, rice & \"\"gulaman\"\"\""))
        assertTrue(csv.contains("-125.50"))
    }

    @Test
    fun corruptOrTamperedBackupThrowsAndLeavesLiveDataUntouched() = runTest {
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 333_300L)
        val validJson = backupManager.exportJson()

        // 1. Tampered payload (checksum mismatch)
        val tampered = validJson.replace("333300", "999900")
        assertThrows(BackupValidationException::class.java) {
            kotlinx.coroutines.runBlocking { backupManager.restoreFromJson(tampered) }
        }

        // 2. Truncated / invalid JSON
        assertThrows(BackupValidationException::class.java) {
            kotlinx.coroutines.runBlocking { backupManager.restoreFromJson(validJson.take(40)) }
        }

        // 3. Unsupported schema version
        val futureVersion = validJson.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99")
        assertThrows(BackupValidationException::class.java) {
            kotlinx.coroutines.runBlocking { backupManager.restoreFromJson(futureVersion) }
        }

        // Live database remained completely intact
        val cashBalance = walletRepository.observeWalletBalances().first()
            .first { it.wallet.id == StarterDataSeeder.WALLET_CASH_ID }
            .balanceCentavos
        assertEquals(333_300L, cashBalance)
    }

    @Test
    fun backupReminderTriggersAfterFourteenDaysAndResetsAfterBackupOrSnooze() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        context.getSharedPreferences("pitaka_prefs", Application.MODE_PRIVATE).edit().clear().commit()

        val day0 = 1_700_000_000_000L
        val prefs = PitakaPreferences(context, nowProvider = { day0 })

        // No data -> never nag
        assertFalse(prefs.isBackupReminderDue(nowMillis = day0 + TimeUnit.DAYS.toMillis(20), hasUserData = false))
        // Day 13 -> not due yet
        assertFalse(prefs.isBackupReminderDue(nowMillis = day0 + TimeUnit.DAYS.toMillis(13), hasUserData = true))
        // Day 14 -> due!
        val day14 = day0 + TimeUnit.DAYS.toMillis(14)
        assertTrue(prefs.isBackupReminderDue(nowMillis = day14, hasUserData = true))

        // Snooze hides for 3 days
        prefs.dismissBackupReminder(day14)
        assertFalse(prefs.isBackupReminderDue(nowMillis = day14 + TimeUnit.DAYS.toMillis(2), hasUserData = true))
        assertTrue(prefs.isBackupReminderDue(nowMillis = day14 + TimeUnit.DAYS.toMillis(3), hasUserData = true))

        // Completing a backup resets the 14-day clock
        val day18 = day0 + TimeUnit.DAYS.toMillis(18)
        prefs.recordBackupCompleted(day18)
        assertFalse(prefs.isBackupReminderDue(nowMillis = day18 + TimeUnit.DAYS.toMillis(10), hasUserData = true))
        assertTrue(prefs.isBackupReminderDue(nowMillis = day18 + TimeUnit.DAYS.toMillis(14), hasUserData = true))
    }

    @Test
    fun backupExportAndRestore_preservesRoutineRulesAndOccurrences() = runTest {
        val routineRepo = RoutineRepository(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 25_000L)
        val monday8am = ZonedDateTime.of(2026, 12, 14, 8, 0, 0, 0, ZoneOffset.UTC)

        val ruleId = routineRepo.createRoutine(
            title = "Morning fare",
            direction = PlannedFlowDirection.EXPENSE,
            amountCentavos = 15_00L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Jeepney",
            daysOfWeekMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
            triggerMinuteOfDay = 7 * 60,
            includeTodayIfPassed = true,
            now = monday8am,
        )

        val json = backupManager.exportJson(exportedAtMillis = monday8am.toInstant().toEpochMilli())

        // Wipe routines and restore from JSON
        routineRepo.deleteRoutine(ruleId)
        assertTrue(routineRepo.observeRoutineRules().first().isEmpty())
        assertTrue(routineRepo.observePendingOccurrences().first().isEmpty())

        backupManager.restoreFromJson(json)

        val restoredRules = routineRepo.observeRoutineRules().first()
        val restoredPending = routineRepo.observePendingOccurrences().first()
        assertEquals(1, restoredRules.size)
        assertEquals("Morning fare", restoredRules.first().rule.title)
        assertEquals(1, restoredPending.size)
        assertEquals(15_00L, restoredPending.first().occurrence.expectedAmountCentavos)
    }

    @Test
    fun legacyBackupWithoutNewerOptionalFieldsPassesSha256VerificationEvenWithExpenseCategories() = runTest {
        val legacyDataJson = """{"wallets":[{"id":"wallet_cash","name":"Cash","kind":"CASH","openingBalanceCentavos":50000,"isArchived":false,"sortOrder":0}],"categories":[{"id":"cat_expense_food","name":"Food","direction":"EXPENSE","iconKey":"restaurant","isSystem":false,"sortOrder":0}],"savingsGoals":[],"savingsGoalAllocations":[],"billRules":[{"id":"b1","title":"Rent","defaultAmountCentavos":100000,"categoryId":"cat_expense_food","defaultWalletId":"wallet_cash","recurrence":"MONTHLY","dayOfMonth":1,"secondDayOfMonth":null,"remindDaysBefore":2,"isActive":true}],"billOccurrences":[],"people":[],"debts":[],"debtPayments":[],"transactions":[{"id":"t1","type":"EXPENSE","amountCentavos":12000,"walletId":"wallet_cash","categoryId":"cat_expense_food","transferGroupId":null,"billOccurrenceId":null,"debtPaymentId":null,"note":"Kape","occurredAtMillis":1700000000000,"createdAtMillis":1700000000000}]}"""
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(legacyDataJson.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val legacyBackupJson = """
            {
              "schemaVersion": 1,
              "exportedAtMillis": 1700000000000,
              "sha256": "$digest",
              "data": $legacyDataJson
            }
        """.trimIndent()

        backupManager.restoreFromJson(legacyBackupJson)

        val wallets = walletRepository.observeWalletBalances().first()
        assertEquals(1, wallets.size)
        assertEquals(38_000L, wallets.single().balanceCentavos)

        val tamperedLegacy = legacyBackupJson.replace("50000", "99999")
        assertThrows(BackupValidationException::class.java) {
            kotlinx.coroutines.runBlocking { backupManager.restoreFromJson(tamperedLegacy) }
        }
    }
}
