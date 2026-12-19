package com.pitaka.app.ui.routines

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.RoutineRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.RoutineScheduleCalculator
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.usecase.ObserveRoutineSuggestionsUseCase
import com.pitaka.app.ui.app.FeedbackEvent
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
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
import java.time.ZoneOffset
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class RoutinesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val zone = ZoneOffset.UTC
    private val fixedNow = ZonedDateTime.of(2026, 12, 17, 8, 30, 0, 0, zone) // Thursday 8:30 AM

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var routineRepository: RoutineRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var feedbackBus: UiFeedbackBus
    private lateinit var viewModel: RoutinesViewModel

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Application>()
        context.getSharedPreferences("pitaka_prefs", Application.MODE_PRIVATE).edit().clear().commit()

        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)

        walletRepository = WalletRepository(database)
        transactionRepository = TransactionRepository(database)
        routineRepository = RoutineRepository(database)
        settingsRepository = SettingsRepository(PitakaPreferences(context))
        feedbackBus = UiFeedbackBus()

        val observeSuggestions = ObserveRoutineSuggestionsUseCase(
            transactionRepository = transactionRepository,
            routineRepository = routineRepository,
            walletRepository = walletRepository,
            settingsRepository = settingsRepository,
        )

        viewModel = RoutinesViewModel(
            routineRepository = routineRepository,
            walletRepository = walletRepository,
            settingsRepository = settingsRepository,
            observeRoutineSuggestions = observeSuggestions,
            feedbackBus = feedbackBus,
            todayEpochDay = fixedNow.toLocalDate().toEpochDay(),
            zoneId = zone,
            nowProvider = { fixedNow },
            computationDispatcher = testDispatcher,
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun detectsSuggestionFromHistoryAndDismissPersists() = runTest {
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 50_000L)
        listOf(
            LocalDate.of(2026, 12, 10),
            LocalDate.of(2026, 12, 11),
            LocalDate.of(2026, 12, 14),
            LocalDate.of(2026, 12, 15),
        ).forEach { day ->
            val millis = day.atTime(7, 30).atZone(zone).toInstant().toEpochMilli()
            transactionRepository.recordExpense(
                walletId = StarterDataSeeder.WALLET_CASH_ID,
                categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
                amountCentavos = 15_00L,
                note = "Jeepney",
                occurredAtMillis = millis,
            )
        }

        val collectJob = backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        val stateWithSuggestion = viewModel.uiState.first { it.suggestions.isNotEmpty() }
        assertEquals("Jeepney", stateWithSuggestion.suggestions.first().title)

        val sig = stateWithSuggestion.suggestions.first().signature
        viewModel.dismissSuggestion(sig)
        advanceUntilIdle()

        val afterDismiss = viewModel.uiState.first { it.suggestions.isEmpty() }
        assertTrue(afterDismiss.suggestions.isEmpty())
        collectJob.cancel()
    }

    @Test
    fun createConfirmAndSkipRoutineUpdatesUiStateAndBalances() = runTest {
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 30_000L)
        val collectJob = backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        val createResult = viewModel.createRoutine(
            title = "Morning fare",
            direction = PlannedFlowDirection.EXPENSE,
            amountCentavos = 15_00L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Jeepney",
            daysOfWeekMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
            triggerMinuteOfDay = 7 * 60,
            includeTodayIfPassed = true,
        )
        assertTrue(createResult.isSuccess)
        advanceUntilIdle()

        val pendingState = viewModel.uiState.first { it.pendingOccurrences.size == 1 }
        val occId = pendingState.pendingOccurrences.first().occurrence.id

        val confirmResult = viewModel.confirmOccurrence(
            occurrenceId = occId,
            actualAmountCentavos = 20_00L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
        )
        assertTrue(confirmResult.isSuccess)
        advanceUntilIdle()

        val clearedState = viewModel.uiState.first { state ->
            state.pendingOccurrences.isEmpty() &&
                state.wallets.any { it.wallet.id == StarterDataSeeder.WALLET_CASH_ID && it.balanceCentavos == 28_000L }
        }
        assertEquals(1, clearedState.routines.size)
        assertEquals(1, clearedState.routines.first().confirmedCount)
        val cashBalance = clearedState.wallets.first { it.wallet.id == StarterDataSeeder.WALLET_CASH_ID }.balanceCentavos
        assertEquals(28_000L, cashBalance)
        collectJob.cancel()
    }

    @Test
    fun failingRoutineActions_returnFailureWithoutEmittingDuplicateFeedbackToast() = runTest {
        val events = mutableListOf<FeedbackEvent>()
        val eventJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            feedbackBus.events.collect { events.add(it) }
        }

        val createErr = viewModel.createRoutine(
            title = "   ",
            direction = PlannedFlowDirection.EXPENSE,
            amountCentavos = 15_00L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "",
            daysOfWeekMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
            triggerMinuteOfDay = 7 * 60,
        )
        assertTrue(createErr.isFailure)

        val confirmErr = viewModel.confirmOccurrence(
            occurrenceId = "missing_occurrence",
            actualAmountCentavos = 15_00L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
        )
        assertTrue(confirmErr.isFailure)

        val updateErr = viewModel.updateRoutine(
            ruleId = "missing_rule",
            title = "Test",
            direction = PlannedFlowDirection.EXPENSE,
            amountCentavos = 15_00L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "",
            daysOfWeekMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
            triggerMinuteOfDay = 7 * 60,
        )
        assertTrue(updateErr.isFailure)

        advanceUntilIdle()
        assertTrue(
            "Expected zero feedbackBus error toasts when Result.failure is returned to UI callers, got: $events",
            events.isEmpty(),
        )
        eventJob.cancel()
    }

    @Test
    fun createRoutine_rethrowsCancellationExceptionInsteadOfSwallowing() = runTest {
        var caughtCancellation = false
        var returnedResult: Result<String>? = null
        val job = launch {
            currentCoroutineContext().cancel()
            try {
                returnedResult = viewModel.createRoutine(
                    title = "Commute",
                    direction = PlannedFlowDirection.EXPENSE,
                    amountCentavos = 15_00L,
                    categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
                    defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
                    note = "",
                    daysOfWeekMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
                    triggerMinuteOfDay = 7 * 60,
                )
            } catch (_: CancellationException) {
                caughtCancellation = true
            }
        }
        job.join()
        assertTrue("Expected CancellationException to be rethrown", caughtCancellation)
        assertEquals(null, returnedResult)
    }
}
