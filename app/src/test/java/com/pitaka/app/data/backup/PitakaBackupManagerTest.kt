package com.pitaka.app.data.backup

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.entity.TransactionEntity
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.LabelRepository
import com.pitaka.app.data.repository.RoutineRepository
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.RoutineScheduleCalculator
import com.pitaka.app.domain.model.PlannedFlowDirection
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.CoroutineContext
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

        // CSV export prepends UTF-8 BOM, includes Labels column, and escapes commas/quotes properly
        val csv = backupManager.exportTransactionsCsv(ZoneOffset.UTC)
        assertTrue(csv.startsWith("\uFEFFDate,Type,Category,Wallet,Amount (PHP),Note,Transfer Group,Labels"))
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

    @Test
    fun exportTransactionsCsv_neutralizesFormulaInjectionInAllTextColumnsAndPreservesNumericAmounts() = runTest {
        val baseMillis = LocalDate.of(2026, 6, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        database.walletDao().insertAll(
            listOf(
                WalletEntity(
                    id = "w_evil",
                    name = "@SUM(A1:A2)",
                    kind = WalletKind.CASH,
                    openingBalanceCentavos = 0L,
                    sortOrder = 99,
                ),
            ),
        )
        database.categoryDao().insertAll(
            listOf(
                CategoryEntity(
                    id = "c_evil",
                    name = "+cmd|' /C calc'!A0",
                    direction = CategoryDirection.EXPENSE,
                    iconKey = "restaurant",
                    sortOrder = 99,
                ),
            ),
        )
        database.transactionDao().insertAll(
            listOf(
                TransactionEntity(
                    id = "tx_formula_all",
                    type = TransactionType.EXPENSE,
                    amountCentavos = 15_000L,
                    walletId = "w_evil",
                    categoryId = "c_evil",
                    transferGroupId = "=1+1",
                    billOccurrenceId = null,
                    debtPaymentId = null,
                    note = "=HYPERLINK(\"http://evil.example\",\"click\")",
                    occurredAtMillis = baseMillis + 7_000L,
                    createdAtMillis = baseMillis + 7_000L,
                ),
                TransactionEntity(
                    id = "tx_minus_comma",
                    type = TransactionType.EXPENSE,
                    amountCentavos = 5_000L,
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                    transferGroupId = null,
                    billOccurrenceId = null,
                    debtPaymentId = null,
                    note = "-2+3, lunch",
                    occurredAtMillis = baseMillis + 6_000L,
                    createdAtMillis = baseMillis + 6_000L,
                ),
                TransactionEntity(
                    id = "tx_tab",
                    type = TransactionType.INCOME,
                    amountCentavos = 20_000L,
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    categoryId = StarterDataSeeder.CAT_INCOME_SALARY_ID,
                    transferGroupId = null,
                    billOccurrenceId = null,
                    debtPaymentId = null,
                    note = "\t=IMPORTXML(\"http://evil\",\"//a\")",
                    occurredAtMillis = baseMillis + 5_000L,
                    createdAtMillis = baseMillis + 5_000L,
                ),
                TransactionEntity(
                    id = "tx_cr",
                    type = TransactionType.INCOME,
                    amountCentavos = 10_000L,
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    categoryId = StarterDataSeeder.CAT_INCOME_SALARY_ID,
                    transferGroupId = null,
                    billOccurrenceId = null,
                    debtPaymentId = null,
                    note = "\r=1+2",
                    occurredAtMillis = baseMillis + 4_000L,
                    createdAtMillis = baseMillis + 4_000L,
                ),
                TransactionEntity(
                    id = "tx_leading_spaces",
                    type = TransactionType.EXPENSE,
                    amountCentavos = 7_500L,
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                    transferGroupId = null,
                    billOccurrenceId = null,
                    debtPaymentId = null,
                    note = "   =SUM(B1:B9)",
                    occurredAtMillis = baseMillis + 3_000L,
                    createdAtMillis = baseMillis + 3_000L,
                ),
                TransactionEntity(
                    id = "tx_leading_newline",
                    type = TransactionType.EXPENSE,
                    amountCentavos = 3_000L,
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                    transferGroupId = null,
                    billOccurrenceId = null,
                    debtPaymentId = null,
                    note = "\n+1+1",
                    occurredAtMillis = baseMillis + 2_000L,
                    createdAtMillis = baseMillis + 2_000L,
                ),
                TransactionEntity(
                    id = "tx_benign",
                    type = TransactionType.EXPENSE,
                    amountCentavos = 4_000L,
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                    transferGroupId = null,
                    billOccurrenceId = null,
                    debtPaymentId = null,
                    note = "Normal note = ok - fine",
                    occurredAtMillis = baseMillis + 1_000L,
                    createdAtMillis = baseMillis + 1_000L,
                ),
            ),
        )

        val csv = backupManager.exportTransactionsCsv(ZoneOffset.UTC)
        val rows = parseCsvRows(csv)
        assertEquals(8, rows.size) // 1 header + 7 rows

        // Row 1: Category (+), Wallet (@), Note (= with quotes & comma), Transfer Group (=), negative Amount (-150.00)
        val r1 = rows[1]
        assertEquals("EXPENSE", r1[1])
        assertEquals("'+cmd|' /C calc'!A0", r1[2])
        assertEquals("'@SUM(A1:A2)", r1[3])
        assertEquals("-150.00", r1[4]) // numeric negative amount stays unprefixed
        assertEquals("'=HYPERLINK(\"http://evil.example\",\"click\")", r1[5])
        assertEquals("'=1+1", r1[6])

        // Verify RFC 4180 quoting puts the single quote INSIDE the CSV double-quotes
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"http://evil.example\"\",\"\"click\"\")\""))

        // Row 2: leading minus + comma
        val r2 = rows[2]
        assertEquals("-50.00", r2[4])
        assertEquals("'-2+3, lunch", r2[5])
        assertTrue(csv.contains("\"'-2+3, lunch\""))

        // Row 3: leading tab
        val r3 = rows[3]
        assertEquals("200.00", r3[4])
        assertEquals("'\t=IMPORTXML(\"http://evil\",\"//a\")", r3[5])

        // Row 4: leading carriage return
        val r4 = rows[4]
        assertEquals("100.00", r4[4])
        assertEquals("'\r=1+2", r4[5])

        // Row 5: leading spaces before '='
        val r5 = rows[5]
        assertEquals("-75.00", r5[4])
        assertEquals("'   =SUM(B1:B9)", r5[5])

        // Row 6: leading newline before '+'
        val r6 = rows[6]
        assertEquals("-30.00", r6[4])
        assertEquals("'\n+1+1", r6[5])

        // Row 7: benign note containing '=' and '-' in the middle is untouched
        val r7 = rows[7]
        assertEquals("-40.00", r7[4])
        assertEquals("Normal note = ok - fine", r7[5])
    }

    @Test
    fun defaultConstructor_usesDispatchersDefaultAsWorkDispatcher() {
        assertTrue(backupManager.workDispatcher === Dispatchers.Default)
    }

    @Test
    fun exportJson_restoreFromJson_andExportCsv_dispatchOffCallingThread() = runTest {
        val callerExecutor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "pitaka-test-main")
        }
        val callerDispatcher = callerExecutor.asCoroutineDispatcher()
        val dispatchCount = AtomicInteger(0)
        val workerThreadNames = CopyOnWriteArrayList<String>()
        val recordingDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatchCount.incrementAndGet()
                Dispatchers.Default.dispatch(
                    context,
                    Runnable {
                        workerThreadNames.add(Thread.currentThread().name)
                        block.run()
                    },
                )
            }
        }
        val trackedManager = PitakaBackupManager(database, workDispatcher = recordingDispatcher)

        try {
            withContext(callerDispatcher) {
                assertEquals("pitaka-test-main", Thread.currentThread().name)

                val beforeExport = dispatchCount.get()
                val json = trackedManager.exportJson()
                assertTrue(
                    "Expected exportJson to dispatch onto workDispatcher",
                    dispatchCount.get() > beforeExport,
                )

                val beforeRestore = dispatchCount.get()
                trackedManager.restoreFromJson(json)
                assertTrue(
                    "Expected restoreFromJson to dispatch onto workDispatcher",
                    dispatchCount.get() > beforeRestore,
                )

                val beforeCsv = dispatchCount.get()
                val csv = trackedManager.exportTransactionsCsv(ZoneOffset.UTC)
                assertTrue(csv.startsWith("\uFEFFDate,Type,Category,Wallet,Amount (PHP),Note,Transfer Group,Labels"))
                assertTrue(
                    "Expected exportTransactionsCsv to dispatch onto workDispatcher",
                    dispatchCount.get() > beforeCsv,
                )
            }
            assertTrue(workerThreadNames.isNotEmpty())
            assertTrue(
                "Expected backup operations to run off caller thread, saw: $workerThreadNames",
                workerThreadNames.none { it == "pitaka-test-main" },
            )
        } finally {
            callerDispatcher.close()
        }
    }

    @Test
    fun exportTransactionsCsv_prependsUtf8BomAndExportsSortedFormulaSafeLabelsColumn() = runTest {
        val labelRepository = LabelRepository(database)
        val t0 = LocalDate.of(2026, 6, 15).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        val txId = transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 25_000L,
            note = "Team lunch",
            occurredAtMillis = t0,
        )
        val labelWork = labelRepository.createLabel("work")
        val labelAlpha = labelRepository.createLabel("alpha")
        val labelFormula = labelRepository.createLabel("=CMD()")
        labelRepository.setLabelsForTransaction(txId, listOf(labelWork.id, labelAlpha.id, labelFormula.id))

        val csv = backupManager.exportTransactionsCsv(ZoneOffset.UTC)
        assertEquals('\uFEFF', csv.first())
        val rows = parseCsvRows(csv.removePrefix("\uFEFF"))
        assertEquals(2, rows.size)
        assertEquals(
            listOf("Date", "Type", "Category", "Wallet", "Amount (PHP)", "Note", "Transfer Group", "Labels"),
            rows[0],
        )
        // Sorted case-insensitively: "=CMD()", "alpha", "work" -> leading '=' sanitized with leading apostrophe
        assertEquals("'=CMD(); alpha; work", rows[1][7])
    }

    @Test
    fun formatPlainDecimal_handlesLongMinAndMaxValueWithoutOverflow() {
        assertEquals("-92233720368547758.08", backupManager.formatPlainDecimal(Long.MIN_VALUE))
        assertEquals("92233720368547758.07", backupManager.formatPlainDecimal(Long.MAX_VALUE))
        assertEquals("0.00", backupManager.formatPlainDecimal(0L))
        assertEquals("-125.50", backupManager.formatPlainDecimal(-12_550L))
    }

    @Test
    fun backupAndRestore_preservesArchivedTransactionsAndExcludesThemFromCsv() = runTest {
        val t0 = LocalDate.of(2026, 12, 14).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 100_000L)
        val activeId = transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 12_000L,
            note = "Active lunch",
            occurredAtMillis = t0,
        )
        val archivedId = transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 25_000L,
            note = "Archived dinner",
            occurredAtMillis = t0 + 1_000L,
        )
        assertTrue(transactionRepository.archiveTransaction(archivedId))

        // CSV must exclude archived transactions
        val csv = backupManager.exportTransactionsCsv(ZoneOffset.UTC)
        assertTrue(csv.contains("Active lunch"))
        assertFalse(csv.contains("Archived dinner"))

        // JSON backup must preserve archived flag across restore
        val json = backupManager.exportJson(exportedAtMillis = t0 + 2_000L)
        database.transactionDao().deleteAll()
        backupManager.restoreFromJson(json)

        assertEquals(88_000L, database.walletDao().getBalanceCentavos(StarterDataSeeder.WALLET_CASH_ID))
        assertFalse(database.transactionDao().getById(activeId)!!.isArchived)
        assertTrue(database.transactionDao().getById(archivedId)!!.isArchived)
        assertEquals(1, transactionRepository.observeAllTransactions().first().size)
        assertEquals(1, transactionRepository.observeArchivedTransactions().first().size)
    }

    private fun parseCsvRows(csv: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < csv.length) {
            val ch = csv[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < csv.length && csv[i + 1] == '"') {
                        field.append('"')
                        i += 2
                    } else {
                        inQuotes = false
                        i++
                    }
                } else {
                    field.append(ch)
                    i++
                }
            } else {
                when (ch) {
                    '"' -> {
                        inQuotes = true
                        i++
                    }
                    ',' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        i++
                    }
                    '\r' -> {
                        if (i + 1 < csv.length && csv[i + 1] == '\n') i++
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                        i++
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                        i++
                    }
                    else -> {
                        field.append(ch)
                        i++
                    }
                }
            }
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow.toList())
        }
        return rows
    }
}
