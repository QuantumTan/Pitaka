package com.pitaka.app.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.usecase.ObserveHomeOverviewUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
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
class SavingsRepositoryTest {

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var savingsRepository: SavingsRepository
    private lateinit var observeHomeOverview: ObserveHomeOverviewUseCase

    private val dec2026 = YearMonth.of(2026, 12)
    private fun utcMillis(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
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
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun multipleSavingsGoalsInOneAccount_neverDoubleCountWalletOrTotalSavings() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 1_000_000L)
        val dec14Millis = utcMillis(2026, 12, 14)

        database.savingsGoalDao().insert(
            SavingsGoalEntity(
                id = "goal_laptop",
                walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                name = "New Laptop",
                targetCentavos = 2_000_000L,
                deadlineEpochDay = null,
                isArchived = false,
                sortOrder = 0,
            ),
        )
        database.savingsGoalDao().insert(
            SavingsGoalEntity(
                id = "goal_emergency",
                walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                name = "Emergency Fund",
                targetCentavos = 500_000L,
                deadlineEpochDay = null,
                isArchived = false,
                sortOrder = 1,
            ),
        )

        savingsRepository.allocateWithinSavings(
            goalId = "goal_laptop",
            amountCentavos = 400_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Initial earmark",
            occurredAtMillis = dec14Millis,
        )
        savingsRepository.allocateWithinSavings(
            goalId = "goal_emergency",
            amountCentavos = 300_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Initial earmark",
            occurredAtMillis = dec14Millis,
        )

        val overview = observeHomeOverview.observeLedgerOverview(dec2026).first()
        assertEquals(1_000_000L, overview.totalSavingsCentavos)
        assertEquals(1_000_000L, overview.totalMoneyCentavos)

        val breakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(1_000_000L, breakdown.walletBalanceCentavos)
        assertEquals(300_000L, breakdown.unallocatedCentavos)
        assertEquals(400_000L, breakdown.goals.first { it.goal.id == "goal_laptop" }.allocatedCentavos)
        assertEquals(300_000L, breakdown.goals.first { it.goal.id == "goal_emergency" }.allocatedCentavos)

        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                savingsRepository.allocateWithinSavings(
                    goalId = "goal_laptop",
                    amountCentavos = 350_000L,
                    direction = GoalAllocationDirection.ALLOCATE,
                    note = "Over-allocate",
                    occurredAtMillis = dec14Millis,
                )
            }
        }
    }

    @Test
    fun createEditAndDeleteGoal_returnsAllocatedAmountToUnallocated_andDeletesNoRealMoney() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 500_000L)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 1_000_000L)

        val deadline = LocalDate.of(2027, 6, 30).toEpochDay()
        val goalId = savingsRepository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "New Laptop",
            targetCentavos = 2_000_000L,
            deadlineEpochDay = deadline,
        )

        savingsRepository.allocateWithinSavings(
            goalId = goalId,
            amountCentavos = 400_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Initial earmark",
            occurredAtMillis = utcMillis(2026, 12, 10),
        )

        savingsRepository.updateSavingsGoal(
            goalId = goalId,
            name = "MacBook Fund",
            targetCentavos = null,
            deadlineEpochDay = null,
        )

        val afterEdit = savingsRepository.observeSavingsBreakdown().first().single().goals.single()
        assertEquals("MacBook Fund", afterEdit.goal.name)
        assertNull(afterEdit.goal.targetCentavos)
        assertNull(afterEdit.goal.deadlineEpochDay)
        assertEquals(400_000L, afterEdit.allocatedCentavos)

        transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 150_000L,
            feeCentavos = 0L,
            note = "Extra ipon",
            occurredAtMillis = utcMillis(2026, 12, 12),
            targetGoalId = goalId,
        )

        val beforeDelete = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(1_150_000L, beforeDelete.walletBalanceCentavos)
        assertEquals(550_000L, beforeDelete.goals.single().allocatedCentavos)
        assertEquals(600_000L, beforeDelete.unallocatedCentavos)

        savingsRepository.deleteSavingsGoal(goalId)

        val afterDelete = savingsRepository.observeSavingsBreakdown().first().single()
        assertTrue(afterDelete.goals.isEmpty())
        assertEquals(1_150_000L, afterDelete.walletBalanceCentavos)
        assertEquals(1_150_000L, afterDelete.unallocatedCentavos)

        val wallets = walletRepository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(350_000L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        assertEquals(1_150_000L, wallets.getValue(StarterDataSeeder.WALLET_SAVINGS_ID).balanceCentavos)

        val monthly = transactionRepository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first()
        assertEquals(0L, monthly.incomeCentavos)
        assertEquals(0L, monthly.expenseCentavos)
    }

    @Test
    fun createGoal_rejectsNonSavingsWalletBlankNameOrNonPositiveTarget() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                savingsRepository.createSavingsGoal(
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    name = "Invalid",
                    targetCentavos = 100_000L,
                    deadlineEpochDay = null,
                )
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                savingsRepository.createSavingsGoal(
                    walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    name = "   ",
                    targetCentavos = null,
                    deadlineEpochDay = null,
                )
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                savingsRepository.createSavingsGoal(
                    walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    name = "Zero target",
                    targetCentavos = 0L,
                    deadlineEpochDay = null,
                )
            }
        }
    }

    @Test
    fun setAsideAndReleaseWithinSavings_neverChangesWalletBalanceOrMonthlyIncomeExpenses() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 1_000_000L)

        val emergencyId = savingsRepository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "Emergency Fund",
            targetCentavos = 500_000L,
            deadlineEpochDay = null,
        )
        val tuitionId = savingsRepository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "Tuition",
            targetCentavos = 600_000L,
            deadlineEpochDay = null,
        )

        savingsRepository.allocateWithinSavings(emergencyId, 300_000L, GoalAllocationDirection.ALLOCATE, "Set aside", utcMillis(2026, 12, 10))
        savingsRepository.allocateWithinSavings(tuitionId, 250_000L, GoalAllocationDirection.ALLOCATE, "Set aside", utcMillis(2026, 12, 11))
        savingsRepository.allocateWithinSavings(emergencyId, 100_000L, GoalAllocationDirection.RELEASE, "Rebalance", utcMillis(2026, 12, 12))

        val breakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(1_000_000L, breakdown.walletBalanceCentavos)
        assertEquals(450_000L, breakdown.allocatedTotalCentavos)
        assertEquals(550_000L, breakdown.unallocatedCentavos)
        assertEquals(200_000L, breakdown.goals.first { it.goal.id == emergencyId }.allocatedCentavos)
        assertEquals(250_000L, breakdown.goals.first { it.goal.id == tuitionId }.allocatedCentavos)

        val monthly = transactionRepository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first()
        assertEquals(0L, monthly.incomeCentavos)
        assertEquals(0L, monthly.expenseCentavos)

        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                savingsRepository.allocateWithinSavings(
                    emergencyId,
                    250_000L,
                    GoalAllocationDirection.RELEASE,
                    "Over-release",
                    utcMillis(2026, 12, 13),
                )
            }
        }
    }

    @Test
    fun addAndWithdrawRealMoneyForGoal_usesTransfersNotIncomeOrExpense() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 400_000L)

        val goalId = savingsRepository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "Alkansya",
            targetCentavos = 500_000L,
            deadlineEpochDay = null,
        )

        transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 200_000L,
            feeCentavos = 1_500L,
            note = "Deposit to Alkansya",
            occurredAtMillis = utcMillis(2026, 12, 10),
            targetGoalId = goalId,
        )
        transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 80_000L,
            feeCentavos = 0L,
            note = "Withdraw for books",
            occurredAtMillis = utcMillis(2026, 12, 12),
            sourceGoalId = goalId,
        )

        val wallets = walletRepository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(198_500L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        assertEquals(120_000L, wallets.getValue(StarterDataSeeder.WALLET_SAVINGS_ID).balanceCentavos)
        assertEquals(80_000L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)

        val breakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(120_000L, breakdown.goals.single().allocatedCentavos)
        assertEquals(0L, breakdown.unallocatedCentavos)

        val monthly = transactionRepository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first()
        assertEquals(0L, monthly.incomeCentavos)
        assertEquals(1_500L, monthly.expenseCentavos)
    }

    @Test
    fun activeGoalQueries_excludeGoalsBelongingToNonSavingsWallets() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        val deadline = LocalDate.of(2026, 12, 20).toEpochDay()
        // Simulate a legacy active goal left attached to a non-savings wallet
        database.savingsGoalDao().insert(
            SavingsGoalEntity(
                id = "ghost_goal",
                walletId = StarterDataSeeder.WALLET_CASH_ID,
                name = "Ghost Goal",
                targetCentavos = 100_000L,
                deadlineEpochDay = deadline,
                isArchived = false,
                sortOrder = 0,
            ),
        )
        database.savingsGoalDao().insert(
            SavingsGoalEntity(
                id = "real_goal",
                walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                name = "Real Goal",
                targetCentavos = 100_000L,
                deadlineEpochDay = deadline,
                isArchived = false,
                sortOrder = 0,
            ),
        )

        val activeGoals = database.savingsGoalDao().observeActiveGoalsWithBalance().first()
        assertEquals(listOf("real_goal"), activeGoals.map { it.goal.id })

        val reminders = savingsRepository.getDeadlinesDueForReminder(LocalDate.of(2026, 12, 18).toEpochDay())
        assertEquals(listOf("real_goal"), reminders.map { it.goal.id })
    }
}
