package com.pitaka.app.domain.usecase

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.repository.BudgetRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.BudgetPeriod
import com.pitaka.app.domain.model.StarterIds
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
class ObserveBudgetOverviewUseCaseTest {

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var budgetRepository: BudgetRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var useCase: ObserveBudgetOverviewUseCase

    private val zone = ZoneOffset.UTC

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository = WalletRepository(database)
        budgetRepository = BudgetRepository(database)
        transactionRepository = TransactionRepository(database)
        useCase = ObserveBudgetOverviewUseCase(walletRepository, budgetRepository, transactionRepository)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun millis(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(zone).toInstant().toEpochMilli()

    @Test
    fun weeklyBudget_scopesSpentAndRolloverToMondayThroughSundayWeek() = runTest {
        // today = Wed Dec 16, 2026 -> current week = [Dec 14, Dec 21), prev week = [Dec 7, Dec 14)
        // Dec 2 is earlier in the same month and MUST be excluded from both current & prior week.
        transactionRepository.recordExpense(
            walletId = StarterIds.WALLET_CASH_ID,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 50_000L,
            note = "Early Dec meal",
            occurredAtMillis = millis(2026, 12, 2),
        )
        transactionRepository.recordExpense(
            walletId = StarterIds.WALLET_CASH_ID,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 30_000L,
            note = "Last week meal",
            occurredAtMillis = millis(2026, 12, 10),
        )
        transactionRepository.recordExpense(
            walletId = StarterIds.WALLET_CASH_ID,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 20_000L,
            note = "This week meal",
            occurredAtMillis = millis(2026, 12, 15),
        )

        budgetRepository.setMonthlyLimit(
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            monthlyLimitCentavos = 100_000L,
            periodType = BudgetPeriod.WEEKLY,
            rolloverEnabled = true,
        )

        val overview = useCase(
            yearMonth = YearMonth.of(2026, 12),
            zoneId = zone,
            today = LocalDate.of(2026, 12, 16),
        ).first()

        val food = overview.budgetedCategories.first { it.category.id == StarterIds.CAT_EXPENSE_FOOD_ID }
        assertEquals(BudgetPeriod.WEEKLY, food.periodType)
        assertEquals(20_000L, food.spentCentavos)
        assertEquals(70_000L, food.rolloverCentavos)
        assertEquals(170_000L, food.effectiveLimitCentavos)
        assertEquals(150_000L, food.remainingCentavos)
    }

    @Test
    fun weeklyBudget_crossingMonthBoundary_includesPriorMonthDaysInCurrentWeek() = runTest {
        // today = Wed Dec 2, 2026 -> Monday of that week is Nov 30, 2026!
        transactionRepository.recordExpense(
            walletId = StarterIds.WALLET_CASH_ID,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 15_000L,
            note = "Mon Nov 30 meal",
            occurredAtMillis = millis(2026, 11, 30),
        )
        transactionRepository.recordExpense(
            walletId = StarterIds.WALLET_CASH_ID,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 10_000L,
            note = "Wed Dec 2 meal",
            occurredAtMillis = millis(2026, 12, 2),
        )
        budgetRepository.setMonthlyLimit(
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            monthlyLimitCentavos = 50_000L,
            periodType = BudgetPeriod.WEEKLY,
            rolloverEnabled = false,
        )

        val overview = useCase(
            yearMonth = YearMonth.of(2026, 12),
            zoneId = zone,
            today = LocalDate.of(2026, 12, 2),
        ).first()

        val food = overview.budgetedCategories.first { it.category.id == StarterIds.CAT_EXPENSE_FOOD_ID }
        assertEquals(25_000L, food.spentCentavos)
        assertEquals(0L, food.rolloverCentavos)
        assertEquals(25_000L, food.remainingCentavos)
    }

    @Test
    fun semiMonthlyKinsenasBudget_splitsFirstHalfAndSecondHalfProperly() = runTest {
        transactionRepository.recordExpense(
            walletId = StarterIds.WALLET_CASH_ID,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 40_000L,
            note = "Nov 1st half",
            occurredAtMillis = millis(2026, 11, 10),
        )
        transactionRepository.recordExpense(
            walletId = StarterIds.WALLET_CASH_ID,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 30_000L,
            note = "Nov 2nd half",
            occurredAtMillis = millis(2026, 11, 20),
        )
        transactionRepository.recordExpense(
            walletId = StarterIds.WALLET_CASH_ID,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 20_000L,
            note = "Dec 1st half",
            occurredAtMillis = millis(2026, 12, 5),
        )
        transactionRepository.recordExpense(
            walletId = StarterIds.WALLET_CASH_ID,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 15_000L,
            note = "Dec 2nd half",
            occurredAtMillis = millis(2026, 12, 18),
        )

        budgetRepository.setMonthlyLimit(
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            monthlyLimitCentavos = 100_000L,
            periodType = BudgetPeriod.SEMI_MONTHLY,
            rolloverEnabled = true,
        )

        // Viewing Dec 2026 on Dec 10 (1st half: [Dec 1, Dec 16), prev: [Nov 16, Dec 1))
        val firstHalf = useCase(
            yearMonth = YearMonth.of(2026, 12),
            zoneId = zone,
            today = LocalDate.of(2026, 12, 10),
        ).first().budgetedCategories.first { it.category.id == StarterIds.CAT_EXPENSE_FOOD_ID }

        assertEquals(20_000L, firstHalf.spentCentavos)
        assertEquals(70_000L, firstHalf.rolloverCentavos)
        assertEquals(170_000L, firstHalf.effectiveLimitCentavos)
        assertEquals(150_000L, firstHalf.remainingCentavos)

        // Viewing Dec 2026 on Dec 20 (2nd half: [Dec 16, Jan 1), prev: [Dec 1, Dec 16))
        val secondHalf = useCase(
            yearMonth = YearMonth.of(2026, 12),
            zoneId = zone,
            today = LocalDate.of(2026, 12, 20),
        ).first().budgetedCategories.first { it.category.id == StarterIds.CAT_EXPENSE_FOOD_ID }

        assertEquals(15_000L, secondHalf.spentCentavos)
        assertEquals(80_000L, secondHalf.rolloverCentavos)
        assertEquals(180_000L, secondHalf.effectiveLimitCentavos)
        assertEquals(165_000L, secondHalf.remainingCentavos)

        // Viewing past month Nov 2026 when today is Dec 20 -> uses end of Nov (2nd half: [Nov 16, Dec 1), prev: [Nov 1, Nov 16))
        val pastMonth = useCase(
            yearMonth = YearMonth.of(2026, 11),
            zoneId = zone,
            today = LocalDate.of(2026, 12, 20),
        ).first().budgetedCategories.first { it.category.id == StarterIds.CAT_EXPENSE_FOOD_ID }

        assertEquals(30_000L, pastMonth.spentCentavos)
        assertEquals(60_000L, pastMonth.rolloverCentavos)
        assertEquals(160_000L, pastMonth.effectiveLimitCentavos)
        assertEquals(130_000L, pastMonth.remainingCentavos)
    }

    @Test
    fun rolloverEnabled_withZeroPriorPeriodActivity_doesNotFabricatePhantomRollover() = runTest {
        // Fresh user with zero expenses in November, spends ₱100 in December
        transactionRepository.recordExpense(
            walletId = StarterIds.WALLET_CASH_ID,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 10_000L,
            note = "First ever meal",
            occurredAtMillis = millis(2026, 12, 5),
        )
        budgetRepository.setMonthlyLimit(
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            monthlyLimitCentavos = 100_000L,
            periodType = BudgetPeriod.MONTHLY,
            rolloverEnabled = true,
        )

        val overview = useCase(
            yearMonth = YearMonth.of(2026, 12),
            zoneId = zone,
            today = LocalDate.of(2026, 12, 10),
        ).first()

        val food = overview.budgetedCategories.first { it.category.id == StarterIds.CAT_EXPENSE_FOOD_ID }
        assertEquals(0L, food.rolloverCentavos)
        assertEquals(100_000L, food.effectiveLimitCentavos)
        assertEquals(90_000L, food.remainingCentavos)
    }

    @Test
    fun rolloverEnabled_withPriorLedgerActivityInAnotherCategory_grantsFullSurplus() = runTest {
        // User actively tracked Fare in November, spent ₱0 on Food in November
        transactionRepository.recordExpense(
            walletId = StarterIds.WALLET_CASH_ID,
            categoryId = StarterIds.CAT_EXPENSE_FARE_ID,
            amountCentavos = 20_000L,
            note = "Nov jeepney",
            occurredAtMillis = millis(2026, 11, 12),
        )
        budgetRepository.setMonthlyLimit(
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            monthlyLimitCentavos = 100_000L,
            periodType = BudgetPeriod.MONTHLY,
            rolloverEnabled = true,
        )

        val overview = useCase(
            yearMonth = YearMonth.of(2026, 12),
            zoneId = zone,
            today = LocalDate.of(2026, 12, 10),
        ).first()

        val food = overview.budgetedCategories.first { it.category.id == StarterIds.CAT_EXPENSE_FOOD_ID }
        assertEquals(100_000L, food.rolloverCentavos)
        assertEquals(200_000L, food.effectiveLimitCentavos)
    }
}
