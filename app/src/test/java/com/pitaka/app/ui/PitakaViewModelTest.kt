package com.pitaka.app.ui

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import com.pitaka.app.data.local.model.GoalAllocationDirection
import com.pitaka.app.data.local.model.WalletKind
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.preferences.ThemeMode
import com.pitaka.app.data.repository.LedgerRepository
import com.pitaka.app.data.repository.SavingsGoalOverAllocatedException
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
class PitakaViewModelTest {

    private lateinit var context: Context
    private lateinit var database: PitakaDatabase
    private lateinit var repository: LedgerRepository
    private lateinit var preferences: PitakaPreferences
    private lateinit var viewModel: PitakaViewModel

    private val dec2026 = YearMonth.of(2026, 12)
    private val dec14Millis = LocalDate.of(2026, 12, 14)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LedgerRepository(database)
        preferences = PitakaPreferences(context)
        viewModel = PitakaViewModel(
            repository = repository,
            preferences = preferences,
            currentMonth = dec2026,
            zoneId = ZoneOffset.UTC,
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

        val overview = repository.observeLedgerOverview(dec2026, ZoneOffset.UTC).first()
        assertEquals(870_000L, overview.totalMoneyCentavos)
        assertEquals(370_000L, overview.everydayTotalCentavos)
        assertEquals(500_000L, overview.totalSavingsCentavos)
        assertEquals(0L, overview.monthlySummary.incomeCentavos)
        assertEquals(0L, overview.monthlySummary.expenseCentavos)
    }

    @Test
    fun quickAddExpense_remembersLastWallet_emitsUndoEvent_andUndoReverts() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        val saveResult = viewModel.saveExpense(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 8_500L,
            note = "Lunch",
            occurredAtMillis = dec14Millis,
        )
        assertTrue(saveResult.isSuccess)
        assertEquals(StarterDataSeeder.WALLET_GCASH_ID, preferences.lastUsedWalletId.value)

        val event = viewModel.events.first() as PitakaEvent.ShowMessage
        assertTrue(event.message.contains("₱85.00"))
        val undoAction = event.undoAction!!

        assertEquals(8_500L, repository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)

        val undoResult = viewModel.performUndo(undoAction)
        assertTrue(undoResult.isSuccess)
        assertEquals(0L, repository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)
    }

    @Test
    fun transferWithFee_emitsUndoThatRevertsTransferAndFee() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        repository.updateWalletOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 200_000L)

        val result = viewModel.saveTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 1_500L,
            note = "Cash out",
            occurredAtMillis = dec14Millis,
        )
        assertTrue(result.isSuccess)

        val event = viewModel.events.first() as PitakaEvent.ShowMessage
        assertEquals(1_500L, repository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)

        viewModel.performUndo(event.undoAction!!)
        assertEquals(0L, repository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)
        assertEquals(200_000L, repository.observeLedgerOverview(dec2026, ZoneOffset.UTC).first().totalMoneyCentavos)
    }

    @Test
    fun createWallet_addsWalletWithOpeningBalanceAndSetsThemeMode() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        val createResult = viewModel.createWallet(
            name = "Maya",
            kind = WalletKind.EWALLET,
            openingBalanceCentavos = 75_000L,
        )
        assertTrue(createResult.isSuccess)
        val wallets = repository.observeWalletBalances().first()
        assertTrue(wallets.any { it.wallet.name == "Maya" && it.balanceCentavos == 75_000L })
        assertEquals(0L, repository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().incomeCentavos)

        viewModel.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, preferences.themeMode.value)
        viewModel.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, preferences.themeMode.value)
    }

    @Test
    fun adjustWalletBalance_returnsClearErrorWhenSavingsGoalsWouldBeOverAllocated() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        repository.updateWalletOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 100_000L)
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
        repository.allocateWithinSavings(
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

    @Test
    fun savingsGoalLifecycle_inViewModel_deletesGoalWithoutDeletingRealMoney() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        repository.updateWalletOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 300_000L)
        repository.updateWalletOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 500_000L)

        assertTrue(
            viewModel.createSavingsGoal(
                walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                name = "Alkansya",
                targetCentavos = 1_000_000L,
                deadlineEpochDay = null,
            ).isSuccess,
        )
        val goalId = repository.observeSavingsBreakdown().first().single().goals.single().goal.id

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

        val savingsOverview = repository.observeSavingsOverview(dec2026, ZoneOffset.UTC).first()
        assertEquals(600_000L, savingsOverview.totalSavingsCentavos)
        assertEquals(600_000L, savingsOverview.totalUnallocatedCentavos)
        assertEquals(0L, savingsOverview.totalAllocatedCentavos)
        assertTrue(savingsOverview.walletBreakdowns.single().goals.isEmpty())
    }
}
