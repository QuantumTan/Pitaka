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
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SavingsViewModelTest {

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var savingsRepository: SavingsRepository
    private lateinit var observeSavingsOverview: ObserveSavingsOverviewUseCase
    private lateinit var viewModel: SavingsViewModel

    private val dec2026 = YearMonth.of(2026, 12)
    private val dec14Millis = LocalDate.of(2026, 12, 14)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    @Before
    fun setUp() {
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
        viewModel = SavingsViewModel(
            observeSavingsOverview = observeSavingsOverview,
            savingsRepository = savingsRepository,
            walletRepository = walletRepository,
            transactionRepository = transactionRepository,
            feedbackBus = UiFeedbackBus(),
            currentMonth = dec2026,
            zoneId = ZoneOffset.UTC,
        )
    }

    @After
    fun tearDown() {
        database.close()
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
}
