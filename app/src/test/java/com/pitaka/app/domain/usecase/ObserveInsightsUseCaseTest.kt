package com.pitaka.app.domain.usecase

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.BalanceTrendCalculator
import com.pitaka.app.domain.model.InsightsRange
import com.pitaka.app.domain.model.TransactionRecord
import com.pitaka.app.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ObserveInsightsUseCaseTest {

    private lateinit var database: PitakaDatabase
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var observeInsights: ObserveInsightsUseCase

    private val dec2026 = YearMonth.of(2026, 12)
    private val nov2026 = YearMonth.of(2026, 11)

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        transactionRepository = TransactionRepository(database)
        observeInsights = ObserveInsightsUseCase(transactionRepository)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun computeInsightsOverview_aggregatesWindowExcludesNonCashflowAndFiltersByWallet() {
        val zone = ZoneOffset.UTC
        fun millis(year: Int, month: Int, day: Int): Long =
            LocalDate.of(year, month, day).atStartOfDay(zone).toInstant().toEpochMilli()

        val records = listOf(
            // Nov 2026: Income 5000, Expense 2000 (Cash)
            tx("1", TransactionType.INCOME, 500_000L, "w_cash", null, null, millis(2026, 11, 5)),
            tx("2", TransactionType.EXPENSE, 200_000L, "w_cash", "cat_food", "Food", millis(2026, 11, 10)),
            // Dec 2026: Income 10000 (GCash), Expense 3000 Food (Cash) + 1000 Fare (GCash)
            tx("3", TransactionType.INCOME, 1_000_000L, "w_gcash", null, null, millis(2026, 12, 1)),
            tx("4", TransactionType.EXPENSE, 300_000L, "w_cash", "cat_food", "Food", millis(2026, 12, 14)),
            tx("5", TransactionType.EXPENSE, 100_000L, "w_gcash", "cat_fare", "Fare", millis(2026, 12, 14)),
            // Non-cashflow types that must be ignored
            tx("6", TransactionType.TRANSFER_OUT, 250_000L, "w_gcash", null, null, millis(2026, 12, 15)),
            tx("7", TransactionType.TRANSFER_IN, 250_000L, "w_cash", null, null, millis(2026, 12, 15)),
            tx("8", TransactionType.DEBT_BORROWED, 150_000L, "w_cash", null, null, millis(2026, 12, 16)),
            tx("9", TransactionType.ADJUSTMENT_IN, 50_000L, "w_cash", null, null, millis(2026, 12, 16)),
        )

        val allWallets = ObserveInsightsUseCase.computeInsightsOverview(
            records = records,
            anchorMonth = dec2026,
            selectedMonth = dec2026,
            range = InsightsRange.SIX_MONTHS,
            zoneId = zone,
            walletId = null,
        )

        assertEquals(6, allWallets.monthlySeries.size)
        assertEquals(YearMonth.of(2026, 7), allWallets.monthlySeries.first().yearMonth)
        assertEquals(dec2026, allWallets.monthlySeries.last().yearMonth)

        val novPoint = allWallets.monthlySeries.first { it.yearMonth == nov2026 }
        assertEquals(500_000L, novPoint.incomeCentavos)
        assertEquals(200_000L, novPoint.expenseCentavos)
        assertEquals(300_000L, novPoint.netCentavos)
        assertEquals(60, novPoint.savingsRatePercent)

        val decPoint = allWallets.monthlySeries.first { it.yearMonth == dec2026 }
        assertEquals(1_000_000L, decPoint.incomeCentavos)
        assertEquals(400_000L, decPoint.expenseCentavos)
        assertEquals(600_000L, decPoint.netCentavos)

        // Average across 2 active months: (200k + 400k) / 2 = 300k
        assertEquals(300_000L, allWallets.averageMonthlyExpenseCentavos)
        assertEquals(1_500_000L, allWallets.totalIncomeCentavos)
        assertEquals(600_000L, allWallets.totalExpenseCentavos)

        // Categories sorted descending
        assertEquals(2, allWallets.selectedMonthSummary.expensesByCategory.size)
        assertEquals("Food", allWallets.selectedMonthSummary.expensesByCategory[0].categoryName)
        assertEquals(300_000L, allWallets.selectedMonthSummary.expensesByCategory[0].totalCentavos)
        assertEquals("Fare", allWallets.selectedMonthSummary.expensesByCategory[1].categoryName)

        // Daily spend for Dec 2026 has 31 days; day 14 has 400_000 expense, day 1 has 1_000_000 income
        assertEquals(31, allWallets.selectedMonthDailySpend.size)
        assertEquals(1_000_000L, allWallets.selectedMonthDailySpend[0].incomeCentavos)
        assertEquals(400_000L, allWallets.selectedMonthDailySpend[13].expenseCentavos)

        // Wallet filter: Cash only
        val cashOnly = ObserveInsightsUseCase.computeInsightsOverview(
            records = records,
            anchorMonth = dec2026,
            selectedMonth = dec2026,
            range = InsightsRange.SIX_MONTHS,
            zoneId = zone,
            walletId = "w_cash",
        )
        assertEquals(0L, cashOnly.selectedMonthSummary.incomeCentavos)
        assertEquals(300_000L, cashOnly.selectedMonthSummary.expenseCentavos)
        assertEquals(1, cashOnly.selectedMonthSummary.expensesByCategory.size)
        assertNull(cashOnly.monthlySeries.last().savingsRatePercent)
    }

    @Test
    fun computeMonthlySeries_respectsLocalTimezoneMonthBoundaries() {
        val manila = ZoneId.of("Asia/Manila")
        // 2026-11-30 16:30 UTC is 2026-12-01 00:30 Asia/Manila
        val dec1ManilaMillis = LocalDate.of(2026, 12, 1)
            .atTime(0, 30)
            .atZone(manila)
            .toInstant()
            .toEpochMilli()

        val series = ObserveInsightsUseCase.computeMonthlySeries(
            records = listOf(tx("tz1", TransactionType.EXPENSE, 75_000L, "w_cash", "cat_food", "Food", dec1ManilaMillis)),
            anchorMonth = dec2026,
            monthCount = 12,
            zoneId = manila,
        )

        assertEquals(12, series.size)
        assertEquals(0L, series.first { it.yearMonth == nov2026 }.expenseCentavos)
        assertEquals(75_000L, series.first { it.yearMonth == dec2026 }.expenseCentavos)
    }

    @Test
    fun invoke_streamsLiveRoomDataAcrossRange() = runTest {
        val zone = ZoneOffset.UTC
        val dec10 = LocalDate.of(2026, 12, 10).atStartOfDay(zone).toInstant().toEpochMilli()
        val nov10 = LocalDate.of(2026, 11, 10).atStartOfDay(zone).toInstant().toEpochMilli()

        transactionRepository.recordIncome(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_INCOME_SALARY_ID,
            amountCentavos = 800_000L,
            note = "Payday",
            occurredAtMillis = dec10,
        )
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 120_000L,
            note = "Groceries",
            occurredAtMillis = nov10,
        )

        val overview = observeInsights(
            anchorMonth = dec2026,
            selectedMonth = dec2026,
            range = InsightsRange.SIX_MONTHS,
            zoneId = zone,
        ).first()

        assertEquals(800_000L, overview.totalIncomeCentavos)
        assertEquals(120_000L, overview.totalExpenseCentavos)
        assertEquals(800_000L, overview.selectedMonthSummary.incomeCentavos)
    }

    @Test
    fun computeInsightsOverview_computesRealMonthOverMonthDeltaAndNullWhenPriorIsZero() {
        val zone = ZoneOffset.UTC
        fun millis(year: Int, month: Int, day: Int): Long =
            LocalDate.of(year, month, day).atStartOfDay(zone).toInstant().toEpochMilli()

        // Nov spend 200k, Dec spend 150k -> -25% (-50k)
        val records = listOf(
            tx("1", TransactionType.EXPENSE, 200_000L, "w_cash", "cat_food", "Food", millis(2026, 11, 8)),
            tx("2", TransactionType.EXPENSE, 150_000L, "w_cash", "cat_food", "Food", millis(2026, 12, 8)),
        )
        val withPrior = ObserveInsightsUseCase.computeInsightsOverview(
            records = records,
            anchorMonth = dec2026,
            selectedMonth = dec2026,
            range = InsightsRange.SIX_MONTHS,
            zoneId = zone,
        )
        assertEquals(nov2026, withPrior.previousMonth)
        assertEquals(200_000L, withPrior.previousMonthExpenseCentavos)
        assertEquals(-50_000L, withPrior.expenseDeltaCentavos)
        assertEquals(-25, withPrior.expenseDeltaPercent)

        // When selected month is Nov (Oct had 0 spend), previousMonth and expenseDeltaPercent must be null
        val noPrior = ObserveInsightsUseCase.computeInsightsOverview(
            records = records,
            anchorMonth = dec2026,
            selectedMonth = nov2026,
            range = InsightsRange.SIX_MONTHS,
            zoneId = zone,
        )
        assertNull(noPrior.previousMonth)
        assertNull(noPrior.previousMonthExpenseCentavos)
        assertNull(noPrior.expenseDeltaPercent)
    }

    @Test
    fun observeWindowRecords_includesPostAnchorTransactionsForBalanceRollbackWithoutPollutingOverview() = runTest {
        val zone = ZoneOffset.UTC
        val walletRepo = WalletRepository(database)
        walletRepo.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 1_000_000L)

        // Oct 2026: -100,000 -> end of Oct balance = 900,000
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 100_000L,
            note = "Oct expense",
            occurredAtMillis = LocalDate.of(2026, 10, 10).atStartOfDay(zone).toInstant().toEpochMilli(),
        )
        // Nov 2026: +400,000 -> end of Nov balance = 1,300,000
        transactionRepository.recordIncome(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_INCOME_SALARY_ID,
            amountCentavos = 400_000L,
            note = "Nov income",
            occurredAtMillis = LocalDate.of(2026, 11, 10).atStartOfDay(zone).toInstant().toEpochMilli(),
        )
        // Dec 2026: -200,000 -> current live balance = 1,100,000
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 200_000L,
            note = "Dec expense",
            occurredAtMillis = LocalDate.of(2026, 12, 10).atStartOfDay(zone).toInstant().toEpochMilli(),
        )

        val oct2026 = YearMonth.of(2026, 10)
        val wallets = walletRepo.observeWalletBalances().first()
        val windowRecords = observeInsights.observeWindowRecords(
            anchorMonth = oct2026,
            range = InsightsRange.SIX_MONTHS,
            zoneId = zone,
        ).first()

        val trend = BalanceTrendCalculator.computeMonthlyTrend(
            wallets = wallets,
            recordsSinceStart = windowRecords,
            anchorMonth = oct2026,
            monthCount = 3,
            zoneId = zone,
        )
        assertEquals(3, trend.size)
        assertEquals(YearMonth.of(2026, 8), trend[0].yearMonth)
        assertEquals(1_000_000L, trend[0].netWorthCentavos)
        assertEquals(YearMonth.of(2026, 9), trend[1].yearMonth)
        assertEquals(1_000_000L, trend[1].netWorthCentavos)
        assertEquals(oct2026, trend[2].yearMonth)
        assertEquals(900_000L, trend[2].netWorthCentavos)

        // Post-anchor Nov & Dec transactions must NOT leak into the Oct Cash Flow overview
        val octOverview = observeInsights(
            anchorMonth = oct2026,
            selectedMonth = oct2026,
            range = InsightsRange.SIX_MONTHS,
            zoneId = zone,
        ).first()
        assertEquals(0L, octOverview.totalIncomeCentavos)
        assertEquals(100_000L, octOverview.totalExpenseCentavos)
    }

    private fun tx(
        id: String,
        type: TransactionType,
        amountCentavos: Long,
        walletId: String,
        categoryId: String?,
        categoryName: String?,
        occurredAtMillis: Long,
    ): TransactionRecord = TransactionRecord(
        id = id,
        type = type,
        amountCentavos = amountCentavos,
        walletId = walletId,
        walletName = walletId,
        categoryId = categoryId,
        categoryName = categoryName,
        transferGroupId = null,
        billOccurrenceId = null,
        debtPaymentId = null,
        note = "",
        occurredAtMillis = occurredAtMillis,
        createdAtMillis = occurredAtMillis,
    )
}
