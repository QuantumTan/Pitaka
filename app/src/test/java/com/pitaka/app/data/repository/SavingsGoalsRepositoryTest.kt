package com.pitaka.app.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.model.GoalAllocationDirection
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
class SavingsGoalsRepositoryTest {

    private lateinit var database: PitakaDatabase
    private lateinit var repository: LedgerRepository

    private val dec2026 = YearMonth.of(2026, 12)
    private fun utcMillis(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            PitakaDatabase::class.java,
        )
            .allowMainThreadQueries()
            .build()
        repository = LedgerRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun createEditAndDeleteGoal_returnsAllocatedAmountToUnallocated_andDeletesNoRealMoney() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        repository.updateWalletOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 500_000L)
        repository.updateWalletOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 1_000_000L)

        val deadline = LocalDate.of(2027, 6, 30).toEpochDay()
        val goalId = repository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "New Laptop",
            targetCentavos = 2_000_000L,
            deadlineEpochDay = deadline,
        )

        repository.allocateWithinSavings(
            goalId = goalId,
            amountCentavos = 400_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Initial earmark",
            occurredAtMillis = utcMillis(2026, 12, 10),
        )

        // Edit name and clear optional target + deadline
        repository.updateSavingsGoal(
            goalId = goalId,
            name = "MacBook Fund",
            targetCentavos = null,
            deadlineEpochDay = null,
        )

        val afterEdit = repository.observeSavingsBreakdown().first().single().goals.single()
        assertEquals("MacBook Fund", afterEdit.goal.name)
        assertNull(afterEdit.goal.targetCentavos)
        assertNull(afterEdit.goal.deadlineEpochDay)
        assertEquals(400_000L, afterEdit.allocatedCentavos)

        // Add real money via transfer into this goal
        repository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 150_000L,
            feeCentavos = 0L,
            note = "Extra ipon",
            occurredAtMillis = utcMillis(2026, 12, 12),
            targetGoalId = goalId,
        )

        val beforeDelete = repository.observeSavingsBreakdown().first().single()
        assertEquals(1_150_000L, beforeDelete.walletBalanceCentavos)
        assertEquals(550_000L, beforeDelete.goals.single().allocatedCentavos)
        assertEquals(600_000L, beforeDelete.unallocatedCentavos)

        // Delete the goal: all ₱5,500 returns to unallocated, ZERO real money deleted
        repository.deleteSavingsGoal(goalId)

        val afterDelete = repository.observeSavingsBreakdown().first().single()
        assertTrue(afterDelete.goals.isEmpty())
        assertEquals(1_150_000L, afterDelete.walletBalanceCentavos)
        assertEquals(1_150_000L, afterDelete.unallocatedCentavos)

        val wallets = repository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(350_000L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        assertEquals(1_150_000L, wallets.getValue(StarterDataSeeder.WALLET_SAVINGS_ID).balanceCentavos)

        val monthly = repository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first()
        assertEquals(0L, monthly.incomeCentavos)
        assertEquals(0L, monthly.expenseCentavos)
    }

    @Test
    fun createGoal_rejectsNonSavingsWalletBlankNameOrNonPositiveTarget() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.createSavingsGoal(
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    name = "Invalid",
                    targetCentavos = 100_000L,
                    deadlineEpochDay = null,
                )
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.createSavingsGoal(
                    walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    name = "   ",
                    targetCentavos = null,
                    deadlineEpochDay = null,
                )
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.createSavingsGoal(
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
        repository.updateWalletOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 1_000_000L)

        val emergencyId = repository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "Emergency Fund",
            targetCentavos = 500_000L,
            deadlineEpochDay = null,
        )
        val tuitionId = repository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "Tuition",
            targetCentavos = 600_000L,
            deadlineEpochDay = null,
        )

        repository.allocateWithinSavings(emergencyId, 300_000L, GoalAllocationDirection.ALLOCATE, "Set aside", utcMillis(2026, 12, 10))
        repository.allocateWithinSavings(tuitionId, 250_000L, GoalAllocationDirection.ALLOCATE, "Set aside", utcMillis(2026, 12, 11))
        repository.allocateWithinSavings(emergencyId, 100_000L, GoalAllocationDirection.RELEASE, "Rebalance", utcMillis(2026, 12, 12))

        val breakdown = repository.observeSavingsBreakdown().first().single()
        assertEquals(1_000_000L, breakdown.walletBalanceCentavos)
        assertEquals(450_000L, breakdown.allocatedTotalCentavos)
        assertEquals(550_000L, breakdown.unallocatedCentavos)
        assertEquals(200_000L, breakdown.goals.first { it.goal.id == emergencyId }.allocatedCentavos)
        assertEquals(250_000L, breakdown.goals.first { it.goal.id == tuitionId }.allocatedCentavos)

        val monthly = repository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first()
        assertEquals(0L, monthly.incomeCentavos)
        assertEquals(0L, monthly.expenseCentavos)

        // Releasing more than the goal currently holds fails
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.allocateWithinSavings(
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
        repository.updateWalletOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 400_000L)

        val goalId = repository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "Alkansya",
            targetCentavos = 500_000L,
            deadlineEpochDay = null,
        )

        // Add real money from GCash with ₱15 transfer fee
        repository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 200_000L,
            feeCentavos = 1_500L,
            note = "Deposit to Alkansya",
            occurredAtMillis = utcMillis(2026, 12, 10),
            targetGoalId = goalId,
        )
        // Withdraw real money from Alkansya goal to Cash (₱0 fee)
        repository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 80_000L,
            feeCentavos = 0L,
            note = "Withdraw for books",
            occurredAtMillis = utcMillis(2026, 12, 12),
            sourceGoalId = goalId,
        )

        val wallets = repository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(198_500L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        assertEquals(120_000L, wallets.getValue(StarterDataSeeder.WALLET_SAVINGS_ID).balanceCentavos)
        assertEquals(80_000L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)

        val breakdown = repository.observeSavingsBreakdown().first().single()
        assertEquals(120_000L, breakdown.goals.single().allocatedCentavos)
        assertEquals(0L, breakdown.unallocatedCentavos)

        val monthly = repository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first()
        assertEquals(0L, monthly.incomeCentavos)
        assertEquals(1_500L, monthly.expenseCentavos)
    }

    @Test
    fun observeSavingsOverview_computesSixMonthGrowthAndCurrentMonthFlowAccurately() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        repository.updateWalletOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 1_000_000L)
        repository.updateWalletOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 300_000L)

        repository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 100_000L,
            feeCentavos = 0L,
            note = "Oct deposit",
            occurredAtMillis = utcMillis(2026, 10, 15),
        )
        repository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 200_000L,
            feeCentavos = 0L,
            note = "Nov deposit",
            occurredAtMillis = utcMillis(2026, 11, 20),
        )
        repository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 150_000L,
            feeCentavos = 0L,
            note = "Dec deposit",
            occurredAtMillis = utcMillis(2026, 12, 5),
        )
        repository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 0L,
            note = "Dec withdraw",
            occurredAtMillis = utcMillis(2026, 12, 10),
        )

        val overview = repository.observeSavingsOverview(dec2026, ZoneOffset.UTC).first()
        assertEquals(700_000L, overview.totalSavingsCentavos)
        assertEquals(150_000L, overview.thisMonthFlow.addedCentavos)
        assertEquals(50_000L, overview.thisMonthFlow.withdrawnCentavos)
        assertEquals(
            listOf(300_000L, 300_000L, 300_000L, 400_000L, 600_000L, 700_000L),
            overview.growthHistory.map { it.balanceCentavos },
        )
        assertEquals(
            listOf(
                YearMonth.of(2026, 7),
                YearMonth.of(2026, 8),
                YearMonth.of(2026, 9),
                YearMonth.of(2026, 10),
                YearMonth.of(2026, 11),
                YearMonth.of(2026, 12),
            ),
            overview.growthHistory.map { it.yearMonth },
        )
    }
}
