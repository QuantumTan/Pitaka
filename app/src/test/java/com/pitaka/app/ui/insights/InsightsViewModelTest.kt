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
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.InsightsRange
import com.pitaka.app.domain.usecase.ObserveInsightsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
}
