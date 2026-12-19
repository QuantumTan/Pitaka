package com.pitaka.app.ui.insights

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.BudgetRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.InsightsRange
import com.pitaka.app.domain.usecase.ObserveBudgetOverviewUseCase
import com.pitaka.app.domain.usecase.ObserveInsightsUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class InsightsViewModelTest {

    private lateinit var database: PitakaDatabase
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: InsightsViewModel

    private val dec2026 = YearMonth.of(2026, 12)

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        transactionRepository = TransactionRepository(database)
        viewModelStore = ViewModelStore()
        viewModel = ViewModelProvider(
            viewModelStore,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = InsightsViewModel(
                    observeInsights = ObserveInsightsUseCase(transactionRepository),
                    walletRepository = WalletRepository(database),
                    initialAnchorMonth = dec2026,
                    zoneId = ZoneOffset.UTC,
                ) as T
            },
        )[InsightsViewModel::class.java]
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun rangePeriodWalletFilterAndReactiveTransactionsUpdateStateCleanly() = runBlocking {
        val dec12Millis = LocalDate.of(2026, 12, 12)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 45_000L,
            note = "Lunch",
            occurredAtMillis = dec12Millis,
        )

        val populated = viewModel.uiState.first { it.hasAnyData }
        assertEquals(6, populated.overview.monthlySeries.size)
        assertEquals(45_000L, populated.overview.selectedMonthSummary.expenseCentavos)

        viewModel.setRange(InsightsRange.TWELVE_MONTHS)
        val twelveMonth = viewModel.uiState.first { it.range == InsightsRange.TWELVE_MONTHS }
        assertEquals(12, twelveMonth.overview.monthlySeries.size)

        // Clamping when selecting a month older than 6M and switching back to 6M
        viewModel.selectMonth(YearMonth.of(2026, 2))
        assertEquals(YearMonth.of(2026, 2), viewModel.uiState.first { it.selectedMonth == YearMonth.of(2026, 2) }.selectedMonth)
        viewModel.setRange(InsightsRange.SIX_MONTHS)
        assertEquals(
            YearMonth.of(2026, 7),
            viewModel.uiState.first { it.range == InsightsRange.SIX_MONTHS }.selectedMonth,
        )

        // Wallet filter toggle
        viewModel.setWalletFilter(StarterDataSeeder.WALLET_GCASH_ID)
        val gcashFiltered = viewModel.uiState.first { it.selectedWalletId == StarterDataSeeder.WALLET_GCASH_ID }
        assertEquals(0L, gcashFiltered.overview.totalExpenseCentavos)

        viewModel.setWalletFilter(StarterDataSeeder.WALLET_GCASH_ID)
        val clearedWallet = viewModel.uiState.first { it.selectedWalletId == null }
        assertNull(clearedWallet.selectedWalletId)
        assertTrue(clearedWallet.hasAnyData)

        // Anchor stepping
        viewModel.previousAnchorMonth()
        assertEquals(YearMonth.of(2026, 11), viewModel.uiState.first { it.anchorMonth == YearMonth.of(2026, 11) }.anchorMonth)
        viewModel.nextAnchorMonth()
        assertEquals(dec2026, viewModel.uiState.first { it.anchorMonth == dec2026 }.anchorMonth)
    }

    @Test
    fun balanceTrend_staysAnchoredToCurrentMonthAndRollsBackFutureTransactionsWhenCashFlowPages() = runBlocking {
        val zone = ZoneOffset.UTC
        val walletRepo = WalletRepository(database)
        walletRepo.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 1_000_000L)

        // Nov 2026: +500,000 -> end of Nov = 1,500,000
        transactionRepository.recordIncome(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_INCOME_SALARY_ID,
            amountCentavos = 500_000L,
            note = "Nov salary",
            occurredAtMillis = LocalDate.of(2026, 11, 15).atStartOfDay(zone).toInstant().toEpochMilli(),
        )
        // Dec 2026 (initialAnchorMonth): -200,000 -> end of Dec = 1,300,000
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 200_000L,
            note = "Dec groceries",
            occurredAtMillis = LocalDate.of(2026, 12, 10).atStartOfDay(zone).toInstant().toEpochMilli(),
        )
        // Jan 2027 (future-dated): +300,000 -> live wallet balance = 1,600,000
        transactionRepository.recordIncome(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_INCOME_SALARY_ID,
            amountCentavos = 300_000L,
            note = "Jan bonus",
            occurredAtMillis = LocalDate.of(2027, 1, 5).atStartOfDay(zone).toInstant().toEpochMilli(),
        )

        val initial = viewModel.uiState.first { !it.isLoading && it.balanceTrend.size == 6 }
        assertEquals(dec2026, initial.balanceTrend.last().yearMonth)
        assertEquals(1_300_000L, initial.balanceTrend.last().netWorthCentavos)
        assertEquals(1_500_000L, initial.balanceTrend[4].netWorthCentavos)
        assertEquals(1_000_000L, initial.balanceTrend[3].netWorthCentavos)

        // Page Cash Flow back 2 months -> Balance trend must stay anchored to Dec 2026 with exact balances
        viewModel.previousAnchorMonth()
        viewModel.previousAnchorMonth()
        val pagedBack = viewModel.uiState.first { it.anchorMonth == YearMonth.of(2026, 10) }
        assertEquals(dec2026, pagedBack.balanceTrend.last().yearMonth)
        assertEquals(1_300_000L, pagedBack.balanceTrend.last().netWorthCentavos)
        assertEquals(1_500_000L, pagedBack.balanceTrend[4].netWorthCentavos)

        // Page Cash Flow forward into 2027 (8 months ahead of Oct 2026 -> Jun 2027) -> Balance trend must still cover Jul..Dec 2026 accurately
        repeat(8) { viewModel.nextAnchorMonth() }
        val pagedForward = viewModel.uiState.first {
            it.anchorMonth == YearMonth.of(2027, 6) && it.balanceTrend.size == 6
        }
        assertEquals(YearMonth.of(2026, 7), pagedForward.balanceTrend[0].yearMonth)
        assertEquals(1_000_000L, pagedForward.balanceTrend[0].netWorthCentavos)
        assertEquals(YearMonth.of(2026, 11), pagedForward.balanceTrend[4].yearMonth)
        assertEquals(1_500_000L, pagedForward.balanceTrend[4].netWorthCentavos)
        assertEquals(dec2026, pagedForward.balanceTrend[5].yearMonth)
        assertEquals(1_300_000L, pagedForward.balanceTrend[5].netWorthCentavos)
    }

    @Test
    fun selectBudgetMonth_staysIndependentFromStatsSelectedMonthAndUpdatesBudgetOverview() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val walletRepo = WalletRepository(database)
        val budgetRepo = BudgetRepository(database)
        val settingsRepo = SettingsRepository(PitakaPreferences(context))
        val observeBudgets = ObserveBudgetOverviewUseCase(
            walletRepository = walletRepo,
            budgetRepository = budgetRepo,
            transactionRepository = transactionRepository,
            settingsRepository = settingsRepo,
        )
        budgetRepo.setMonthlyLimit(StarterDataSeeder.CAT_EXPENSE_FOOD_ID, 100_000L)

        // Seed different spending in Nov vs Dec 2026
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 30_000L,
            note = "Nov food",
            occurredAtMillis = LocalDate.of(2026, 11, 10).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 70_000L,
            note = "Dec food",
            occurredAtMillis = LocalDate.of(2026, 12, 10).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )

        val store = ViewModelStore()
        try {
            val vm = ViewModelProvider(
                store,
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T = InsightsViewModel(
                        observeInsights = ObserveInsightsUseCase(transactionRepository),
                        walletRepository = walletRepo,
                        initialAnchorMonth = dec2026,
                        zoneId = ZoneOffset.UTC,
                        observeBudgetOverview = observeBudgets,
                        budgetRepository = budgetRepo,
                    ) as T
                },
            )[InsightsViewModel::class.java]

            val initial = vm.uiState.first {
                !it.isLoading && it.budgetOverview.totalBudgetedSpentCentavos == 70_000L
            }
            assertEquals(dec2026, initial.selectedMonth)
            assertEquals(dec2026, initial.budgetMonth)

            // Changing budgetMonth in Plan > Budgets must NOT mutate Stats selectedMonth/anchorMonth.
            val nov2026 = YearMonth.of(2026, 11)
            vm.selectBudgetMonth(nov2026)
            val afterBudgetSwitch = vm.uiState.first {
                it.budgetMonth == nov2026 && it.budgetOverview.totalBudgetedSpentCentavos == 30_000L
            }
            assertEquals(nov2026, afterBudgetSwitch.budgetMonth)
            assertEquals(dec2026, afterBudgetSwitch.selectedMonth)
            assertEquals(dec2026, afterBudgetSwitch.anchorMonth)
            assertEquals(70_000L, afterBudgetSwitch.overview.selectedMonthSummary.expenseCentavos)

            // Changing Stats selectedMonth must NOT mutate budgetMonth.
            val oct2026 = YearMonth.of(2026, 10)
            vm.selectMonth(oct2026)
            val afterStatsSwitch = vm.uiState.first { it.selectedMonth == oct2026 }
            assertEquals(oct2026, afterStatsSwitch.selectedMonth)
            assertEquals(nov2026, afterStatsSwitch.budgetMonth)
            assertEquals(30_000L, afterStatsSwitch.budgetOverview.totalBudgetedSpentCentavos)
        } finally {
            store.clear()
        }
    }

    @Test
    fun setCategoryBudget_rethrowsCancellationExceptionInsteadOfSwallowing() = runBlocking {
        val cancelledJob = Job().apply { cancel(CancellationException("cancelled by caller")) }
        var caughtCancellation = false
        try {
            withContext(cancelledJob) {
                viewModel.setCategoryBudget(StarterDataSeeder.CAT_EXPENSE_FOOD_ID, 50_000L)
            }
        } catch (_: CancellationException) {
            caughtCancellation = true
        }
        assertTrue("Expected CancellationException to propagate", caughtCancellation)
    }
}
