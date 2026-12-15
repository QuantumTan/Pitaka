package com.pitaka.app.ui.history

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
import com.pitaka.app.domain.model.HistoryTypeFilter
import com.pitaka.app.domain.usecase.ObserveHistoryUseCase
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.YearMonth
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class HistoryViewModelTest {

    private lateinit var database: PitakaDatabase
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: HistoryViewModel

    private val dec2026 = YearMonth.of(2026, 12)

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        val transactionRepository = TransactionRepository(database)
        viewModelStore = ViewModelStore()
        viewModel = ViewModelProvider(
            viewModelStore,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = HistoryViewModel(
                    observeHistory = ObserveHistoryUseCase(transactionRepository),
                    transactionRepository = transactionRepository,
                    walletRepository = WalletRepository(database),
                    feedbackBus = UiFeedbackBus(),
                    initialMonth = dec2026,
                    zoneId = ZoneOffset.UTC,
                ) as T
            },
        )[HistoryViewModel::class.java]
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun monthNavigationAndFilters_updateUiStateCleanly() = runBlocking {
        viewModel.previousMonth()
        assertEquals(
            YearMonth.of(2026, 11),
            viewModel.uiState.first { it.selectedMonth == YearMonth.of(2026, 11) }.selectedMonth,
        )

        viewModel.nextMonth()
        assertEquals(
            dec2026,
            viewModel.uiState.first { it.selectedMonth == dec2026 }.selectedMonth,
        )

        viewModel.setQuery("lunch")
        viewModel.setTypeFilter(HistoryTypeFilter.EXPENSES)
        viewModel.setWalletFilter(StarterDataSeeder.WALLET_CASH_ID)
        viewModel.toggleCategoryFilter(StarterDataSeeder.CAT_EXPENSE_FOOD_ID)

        val filtered = viewModel.uiState.first { it.filter.categoryId == StarterDataSeeder.CAT_EXPENSE_FOOD_ID }
        assertEquals("lunch", filtered.filter.query)
        assertEquals(HistoryTypeFilter.EXPENSES, filtered.filter.type)
        assertEquals(StarterDataSeeder.WALLET_CASH_ID, filtered.filter.walletId)

        viewModel.clearFilters()
        val cleared = viewModel.uiState.first { !it.filter.isActive }
        assertEquals("", cleared.filter.query)
        assertEquals(HistoryTypeFilter.ALL, cleared.filter.type)
        assertNull(cleared.filter.walletId)
        assertNull(cleared.filter.categoryId)
    }
}
