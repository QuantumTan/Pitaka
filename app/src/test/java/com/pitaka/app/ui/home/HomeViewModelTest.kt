package com.pitaka.app.ui.home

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
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.usecase.ObserveHomeOverviewUseCase
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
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
class HomeViewModelTest {

    private lateinit var database: PitakaDatabase
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: HomeViewModel

    private val dec2026 = YearMonth.of(2026, 12)
    private val dec14 = LocalDate.of(2026, 12, 14)

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        transactionRepository = TransactionRepository(database)
        val settingsRepository = SettingsRepository(PitakaPreferences(context))
        viewModelStore = ViewModelStore()
        viewModel = ViewModelProvider(
            viewModelStore,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(
                    observeHomeOverview = ObserveHomeOverviewUseCase(
                        walletRepository = WalletRepository(database),
                        transactionRepository = transactionRepository,
                        billRepository = BillRepository(database),
                        debtRepository = DebtRepository(database),
                        settingsRepository = settingsRepository,
                    ),
                    transactionRepository = transactionRepository,
                    settingsRepository = settingsRepository,
                    feedbackBus = UiFeedbackBus(),
                    currentMonth = dec2026,
                    todayEpochDay = dec14.toEpochDay(),
                    zoneId = ZoneOffset.UTC,
                ) as T
            },
        )[HomeViewModel::class.java]
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun deleteTransaction_removesEntryAndUpdatesOverview() = runBlocking {
        val txId = transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 15_000L,
            note = "Dinner",
            occurredAtMillis = dec14.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )

        val before = viewModel.uiState.first { it.recentTransactions.isNotEmpty() }
        assertEquals(15_000L, before.overview.monthlySummary.expenseCentavos)

        assertTrue(viewModel.deleteTransaction(txId).isSuccess)

        val after = viewModel.uiState.first { it.recentTransactions.isEmpty() }
        assertEquals(0L, after.overview.monthlySummary.expenseCentavos)
    }
}
