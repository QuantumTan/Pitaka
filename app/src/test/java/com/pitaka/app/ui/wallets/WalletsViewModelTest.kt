package com.pitaka.app.ui.wallets

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.SavingsGoalOverAllocatedException
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.usecase.ObserveHomeOverviewUseCase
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
class WalletsViewModelTest {

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var savingsRepository: SavingsRepository
    private lateinit var observeHomeOverview: ObserveHomeOverviewUseCase
    private lateinit var viewModel: WalletsViewModel

    private val dec2026 = YearMonth.of(2026, 12)
    private val dec14Millis = LocalDate.of(2026, 12, 14)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        walletRepository = WalletRepository(database)
        transactionRepository = TransactionRepository(database)
        savingsRepository = SavingsRepository(database)
        observeHomeOverview = ObserveHomeOverviewUseCase(
            walletRepository = walletRepository,
            transactionRepository = transactionRepository,
            billRepository = BillRepository(database),
            debtRepository = DebtRepository(database),
            settingsRepository = SettingsRepository(PitakaPreferences(context)),
        )
        viewModel = WalletsViewModel(
            walletRepository = walletRepository,
            feedbackBus = UiFeedbackBus(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun batchOpeningBalances_updatesHomeOverviewWithoutCountingAsIncome() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        val result = viewModel.saveOpeningBalancesBatch(
            mapOf(
                StarterDataSeeder.WALLET_CASH_ID to 120_000L,
                StarterDataSeeder.WALLET_GCASH_ID to 250_000L,
                StarterDataSeeder.WALLET_SAVINGS_ID to 500_000L,
            ),
        )
        assertTrue(result.isSuccess)

        val overview = observeHomeOverview.observeLedgerOverview(dec2026, ZoneOffset.UTC).first()
        assertEquals(870_000L, overview.totalMoneyCentavos)
        assertEquals(370_000L, overview.everydayTotalCentavos)
        assertEquals(500_000L, overview.totalSavingsCentavos)
        assertEquals(0L, overview.monthlySummary.incomeCentavos)
        assertEquals(0L, overview.monthlySummary.expenseCentavos)
    }

    @Test
    fun createWallet_addsWalletWithOpeningBalanceWithoutCountingAsIncome() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        val createResult = viewModel.createWallet(
            name = "Maya",
            kind = WalletKind.EWALLET,
            openingBalanceCentavos = 75_000L,
        )
        assertTrue(createResult.isSuccess)
        val wallets = walletRepository.observeWalletBalances().first()
        assertTrue(wallets.any { it.wallet.name == "Maya" && it.balanceCentavos == 75_000L })
        assertEquals(0L, transactionRepository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().incomeCentavos)
    }

    @Test
    fun adjustWalletBalance_returnsClearErrorWhenSavingsGoalsWouldBeOverAllocated() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 100_000L)
        database.savingsGoalDao().insert(
            SavingsGoalEntity(
                id = "goal_1",
                walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                name = "Laptop",
                targetCentavos = 200_000L,
                deadlineEpochDay = null,
                isArchived = false,
                sortOrder = 0,
            ),
        )
        savingsRepository.allocateWithinSavings(
            goalId = "goal_1",
            amountCentavos = 90_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Initial",
            occurredAtMillis = dec14Millis,
        )

        val result = viewModel.adjustWalletBalance(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            actualBalanceCentavos = 80_000L,
            note = "Lower check",
            occurredAtMillis = dec14Millis,
        )
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is SavingsGoalOverAllocatedException)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("Reduce a goal first"))
    }
}
