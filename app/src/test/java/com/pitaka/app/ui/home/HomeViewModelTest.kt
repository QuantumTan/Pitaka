package com.pitaka.app.ui.home

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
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
import com.pitaka.app.domain.usecase.PerformUndoUseCase
import com.pitaka.app.domain.usecase.UndoAction
import com.pitaka.app.ui.app.FeedbackEvent
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class HomeViewModelTest {

    private lateinit var database: PitakaDatabase
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var feedbackBus: UiFeedbackBus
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
        feedbackBus = UiFeedbackBus()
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
                    feedbackBus = feedbackBus,
                    currentMonth = dec2026,
                    todayEpochDay = dec14.toEpochDay(),
                    zoneId = ZoneOffset.UTC,
                ) as T
            },
        )[HomeViewModel::class.java]
    }

    @After
    fun tearDown() {
        val scopeJob = viewModel.viewModelScope.coroutineContext[Job]
        viewModelStore.clear()
        runBlocking { scopeJob?.join() }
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

        val before = viewModel.uiState.first {
            it.recentTransactions.isNotEmpty() && it.overview.monthlySummary.expenseCentavos == 15_000L
        }
        assertEquals(15_000L, before.overview.monthlySummary.expenseCentavos)

        assertTrue(viewModel.deleteTransaction(txId).isSuccess)

        val after = viewModel.uiState.first {
            it.recentTransactions.isEmpty() && it.overview.monthlySummary.expenseCentavos == 0L
        }
        assertEquals(0L, after.overview.monthlySummary.expenseCentavos)
    }

    @Test
    fun deleteTransaction_emitsUndoAction_andPerformUndoRestoresEntryAndBalance() = runBlocking {
        val txId = transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 15_000L,
            note = "Dinner",
            occurredAtMillis = dec14.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )

        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            feedbackBus.events.first()
        }

        val before = viewModel.uiState.first {
            it.recentTransactions.isNotEmpty() && it.overview.monthlySummary.expenseCentavos == 15_000L
        }
        assertEquals(15_000L, before.overview.monthlySummary.expenseCentavos)

        assertTrue(viewModel.deleteTransaction(txId).isSuccess)
        val afterDelete = viewModel.uiState.first {
            it.recentTransactions.isEmpty() && it.overview.monthlySummary.expenseCentavos == 0L
        }
        assertEquals(0L, afterDelete.overview.monthlySummary.expenseCentavos)

        val messageEvent = eventDeferred.await() as FeedbackEvent.ShowMessage
        val undoAction = messageEvent.undoAction as UndoAction.RestoreDeletedEntry

        PerformUndoUseCase(transactionRepository).invoke(undoAction)

        val restored = viewModel.uiState.first {
            it.recentTransactions.isNotEmpty() && it.overview.monthlySummary.expenseCentavos == 15_000L
        }
        assertEquals(15_000L, restored.overview.monthlySummary.expenseCentavos)
        assertEquals(txId, restored.recentTransactions.single().id)
    }

    @Test
    fun archiveTransaction_emitsUndoAction_andPerformUndoRestoresEntryAndBalance() = runBlocking {
        val txId = transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 15_000L,
            note = "Dinner",
            occurredAtMillis = dec14.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )

        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            feedbackBus.events.first()
        }

        val before = viewModel.uiState.first {
            it.recentTransactions.isNotEmpty() && it.overview.monthlySummary.expenseCentavos == 15_000L
        }
        assertEquals(15_000L, before.overview.monthlySummary.expenseCentavos)

        assertTrue(viewModel.archiveTransaction(txId).isSuccess)
        val afterArchive = viewModel.uiState.first {
            it.recentTransactions.isEmpty() && it.overview.monthlySummary.expenseCentavos == 0L
        }
        assertEquals(0L, afterArchive.overview.monthlySummary.expenseCentavos)

        val messageEvent = eventDeferred.await() as FeedbackEvent.ShowMessage
        assertEquals("Entry archived", messageEvent.message)
        val undoAction = messageEvent.undoAction as UndoAction.RestoreArchivedTransaction
        assertEquals(txId, undoAction.transactionId)

        PerformUndoUseCase(transactionRepository).invoke(undoAction)

        val restored = viewModel.uiState.first {
            it.recentTransactions.isNotEmpty() && it.overview.monthlySummary.expenseCentavos == 15_000L
        }
        assertEquals(15_000L, restored.overview.monthlySummary.expenseCentavos)
        assertEquals(txId, restored.recentTransactions.single().id)
    }

    @Test
    fun refreshDate_acrossMidnightAndMonthRollover_updatesCurrentMonthTodayEpochDayAndSummary() = runBlocking {
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 15_000L,
            note = "Dec dinner",
            occurredAtMillis = dec14.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        val jan1 = LocalDate.of(2027, 1, 1)
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 4_500L,
            note = "New Year coffee",
            occurredAtMillis = jan1.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )

        val decState = viewModel.uiState.first {
            it.currentMonth == dec2026 && it.overview.monthlySummary.expenseCentavos == 15_000L
        }
        assertEquals(dec14.toEpochDay(), decState.todayEpochDay)

        viewModel.refreshDate(jan1)

        val janState = viewModel.uiState.first {
            it.currentMonth == YearMonth.of(2027, 1) &&
                it.todayEpochDay == jan1.toEpochDay() &&
                it.overview.monthlySummary.expenseCentavos == 4_500L
        }
        assertEquals(YearMonth.of(2027, 1), janState.currentMonth)
        assertEquals(jan1.toEpochDay(), janState.todayEpochDay)
        assertEquals(4_500L, janState.overview.monthlySummary.expenseCentavos)
    }

    @Test
    fun confirmRoutine_returnsFailureWithoutEmittingDuplicateFeedbackEvent() = runBlocking {
        // routineRepository is null in default test ViewModel -> triggers failure cleanly.
        val unexpectedEvent = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeoutOrNull(100L) { feedbackBus.events.first() }
        }

        val result = viewModel.confirmRoutine(
            occurrenceId = "occ_missing",
            actualAmountCentavos = 10_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
        )
        assertTrue(result.isFailure)
        assertNull(
            "Direct suspend confirmRoutine must let callers render inline error without duplicating feedbackBus toast",
            unexpectedEvent.await(),
        )
    }

    @Test
    fun submitQuickConfirmRoutine_runsInViewModelScopeAndEmitsSingleFeedbackErrorOnFailure() = runBlocking {
        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            feedbackBus.events.first()
        }

        viewModel.submitQuickConfirmRoutine(
            occurrenceId = "occ_missing",
            actualAmountCentavos = 10_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
        )

        val event = eventDeferred.await() as FeedbackEvent.ShowMessage
        assertEquals("Routines are unavailable", event.message)
        assertFalse(viewModel.isRoutineActionBusy.value)
    }

    @Test
    fun routineActions_rethrowCancellationException() = runBlocking {
        val cancelledJob = Job().apply { cancel(CancellationException("cancelled")) }
        var caught = false
        try {
            withContext(cancelledJob) {
                viewModel.confirmAllPendingRoutines()
            }
        } catch (_: CancellationException) {
            caught = true
        }
        assertTrue("Expected CancellationException to propagate", caught)
    }
}
