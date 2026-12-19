package com.pitaka.app.ui.savings

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.usecase.ObserveSavingsOverviewUseCase
import com.pitaka.app.ui.app.FeedbackEvent
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class SavingsViewModelTest {

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var savingsRepository: SavingsRepository
    private lateinit var observeSavingsOverview: ObserveSavingsOverviewUseCase
    private lateinit var feedbackBus: UiFeedbackBus
    private lateinit var viewModel: SavingsViewModel

    private val dec2026 = YearMonth.of(2026, 12)
    private val dec14Millis = LocalDate.of(2026, 12, 14)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        walletRepository = WalletRepository(database)
        savingsRepository = SavingsRepository(database)
        val transactionRepository = TransactionRepository(database)
        observeSavingsOverview = ObserveSavingsOverviewUseCase(
            savingsRepository = savingsRepository,
            transactionRepository = transactionRepository,
        )
        feedbackBus = UiFeedbackBus()
        viewModel = SavingsViewModel(
            observeSavingsOverview = observeSavingsOverview,
            savingsRepository = savingsRepository,
            walletRepository = walletRepository,
            transactionRepository = transactionRepository,
            feedbackBus = feedbackBus,
            currentMonth = dec2026,
            zoneId = ZoneOffset.UTC,
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun savingsGoalLifecycle_inViewModel_deletesGoalWithoutDeletingRealMoney() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 300_000L)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 500_000L)

        assertTrue(
            viewModel.createSavingsGoal(
                walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                name = "Alkansya",
                targetCentavos = 1_000_000L,
                deadlineEpochDay = null,
            ).isSuccess,
        )
        val goalId = savingsRepository.observeSavingsBreakdown().first().single().goals.single().goal.id

        assertTrue(
            viewModel.allocateWithinSavings(
                goalId = goalId,
                amountCentavos = 200_000L,
                direction = GoalAllocationDirection.ALLOCATE,
                note = "Set aside",
                occurredAtMillis = dec14Millis,
            ).isSuccess,
        )
        assertTrue(
            viewModel.transferForSavingsGoal(
                fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
                toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                amountCentavos = 100_000L,
                feeCentavos = 0L,
                note = "Top up",
                targetGoalId = goalId,
                occurredAtMillis = dec14Millis,
            ).isSuccess,
        )

        assertTrue(viewModel.deleteSavingsGoal(goalId, "Alkansya").isSuccess)

        val savingsOverview = observeSavingsOverview(dec2026, ZoneOffset.UTC).first()
        assertEquals(600_000L, savingsOverview.totalSavingsCentavos)
        assertEquals(600_000L, savingsOverview.totalUnallocatedCentavos)
        assertEquals(0L, savingsOverview.totalAllocatedCentavos)
        assertTrue(savingsOverview.walletBreakdowns.single().goals.isEmpty())
    }

    @Test
    fun withdrawUnallocatedSavings_emitsWithdrawalMessageAndNegativeReceiptSlip() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 200_000L)

        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            feedbackBus.events.first()
        }

        assertTrue(
            viewModel.transferForSavingsGoal(
                fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                toWalletId = StarterDataSeeder.WALLET_CASH_ID,
                amountCentavos = 50_000L,
                feeCentavos = 0L,
                note = "Emergency cash",
                targetGoalId = null,
                sourceGoalId = null,
                occurredAtMillis = dec14Millis,
            ).isSuccess,
        )

        val event = eventDeferred.await() as FeedbackEvent.ShowMessage
        assertTrue(event.message.startsWith("Withdrew "))
        val slip = event.receiptSlip
        assertNotNull(slip)
        assertEquals("Savings withdrawal", slip!!.title)
        assertFalse(slip.isPositive)
    }

    @Test
    fun depositToUnallocatedSavings_emitsDepositMessageAndPositiveReceiptSlip() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 200_000L)

        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            feedbackBus.events.first()
        }

        assertTrue(
            viewModel.transferForSavingsGoal(
                fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
                toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                amountCentavos = 50_000L,
                feeCentavos = 0L,
                note = "Monthly ipon",
                targetGoalId = null,
                sourceGoalId = null,
                occurredAtMillis = dec14Millis,
            ).isSuccess,
        )

        val event = eventDeferred.await() as FeedbackEvent.ShowMessage
        assertTrue(event.message.startsWith("Added "))
        val slip = event.receiptSlip
        assertNotNull(slip)
        assertEquals("Savings deposit", slip!!.title)
        assertTrue(slip.isPositive)
    }

    @Test
    fun refreshMonth_acrossMonthBoundary_updatesCurrentMonthAndMonthlyFlow() = runBlocking {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 500_000L)

        viewModel.transferForSavingsGoal(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 100_000L,
            feeCentavos = 0L,
            note = "Dec ipon",
            occurredAtMillis = dec14Millis,
        )
        val jan5Millis = LocalDate.of(2027, 1, 5)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        viewModel.transferForSavingsGoal(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 35_000L,
            feeCentavos = 0L,
            note = "Jan ipon",
            occurredAtMillis = jan5Millis,
        )

        val decState = viewModel.uiState.first {
            it.currentMonth == dec2026 && it.savingsOverview.thisMonthFlow.addedCentavos == 100_000L
        }
        assertEquals(100_000L, decState.savingsOverview.thisMonthFlow.addedCentavos)

        val jan2027 = YearMonth.of(2027, 1)
        viewModel.refreshMonth(jan2027)

        val janState = viewModel.uiState.first {
            it.currentMonth == jan2027 && it.savingsOverview.thisMonthFlow.addedCentavos == 35_000L
        }
        assertEquals(jan2027, janState.currentMonth)
        assertEquals(35_000L, janState.savingsOverview.thisMonthFlow.addedCentavos)
    }

    @Test
    fun createSavingsGoal_rethrowsCancellationExceptionInsteadOfSwallowing() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        var caughtCancellation = false
        var returnedResult: Result<Unit>? = null
        val job = launch {
            currentCoroutineContext().cancel()
            try {
                returnedResult = viewModel.createSavingsGoal(
                    walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    name = "Laptop",
                    targetCentavos = 500_000L,
                    deadlineEpochDay = null,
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
