package com.pitaka.app.data.repository

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.backup.PitakaBackupManager
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.usecase.ObserveBudgetOverviewUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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
class BudgetAndPlannedIncomeTest {

    private lateinit var database: PitakaDatabase
    private lateinit var budgetRepository: BudgetRepository
    private lateinit var billRepository: BillRepository
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        budgetRepository = BudgetRepository(database)
        billRepository = BillRepository(database)
        walletRepository = WalletRepository(database)
        transactionRepository = TransactionRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun categoryBudgetProgressAndBackupRoundTrip_neverAltersWalletBalance() = runTest {
        val month = YearMonth.of(2026, 12)
        val occurredAt = LocalDate.of(2026, 12, 10).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 1_000_000L)
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 150_000L,
            note = "Groceries",
            occurredAtMillis = occurredAt,
        )
        budgetRepository.setMonthlyLimit(StarterDataSeeder.CAT_EXPENSE_FOOD_ID, 500_000L)

        val useCase = ObserveBudgetOverviewUseCase(walletRepository, budgetRepository, transactionRepository)
        val overview = useCase(month, ZoneOffset.UTC).first()
        assertEquals(500_000L, overview.totalPlannedCentavos)
        assertEquals(150_000L, overview.totalBudgetedSpentCentavos)
        assertEquals(350_000L, overview.totalRemainingCentavos)

        // Wallet balance unchanged by budget
        assertEquals(850_000L, database.walletDao().getBalanceCentavos(StarterDataSeeder.WALLET_CASH_ID))

        // Backup round-trip preserves category budgets
        val backup = PitakaBackupManager(database)
        val json = backup.exportJson()
        budgetRepository.removeMonthlyLimit(StarterDataSeeder.CAT_EXPENSE_FOOD_ID)
        assertEquals(0L, useCase(month, ZoneOffset.UTC).first().totalPlannedCentavos)

        backup.restoreFromJson(json)
        assertEquals(500_000L, useCase(month, ZoneOffset.UTC).first().totalPlannedCentavos)
    }

    @Test
    fun receivingPlannedIncomeCreditsWalletAndSchedulesNextCycle() = runTest {
        val due = LocalDate.of(2026, 12, 15).toEpochDay()
        billRepository.createBill(
            title = "Sweldo",
            amountCentavos = 1_500_000L,
            categoryId = StarterDataSeeder.CAT_INCOME_SALARY_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = BillRecurrence.SEMI_MONTHLY,
            dueEpochDay = due,
            remindDaysBefore = 1,
            direction = PlannedFlowDirection.INCOME,
        )
        val initialBalance = database.walletDao().getBalanceCentavos(StarterDataSeeder.WALLET_GCASH_ID)
        assertEquals(0L, initialBalance) // Unreceived planned income does NOT change balance

        val occ = billRepository.observeBillOccurrences().first().first()
        billRepository.payBillOccurrence(
            occurrenceId = occ.occurrence.id,
            actualAmountCentavos = 1_500_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            paidAtMillis = LocalDate.of(2026, 12, 15).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )

        assertEquals(1_500_000L, database.walletDao().getBalanceCentavos(StarterDataSeeder.WALLET_GCASH_ID))
        val allOccurrences = billRepository.observeBillOccurrences().first()
        assertEquals(2, allOccurrences.size) // 1 paid + 1 next semi-monthly occurrence
    }
}
