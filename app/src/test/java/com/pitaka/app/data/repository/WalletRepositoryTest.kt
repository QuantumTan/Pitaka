package com.pitaka.app.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.SavingsGoalOverAllocatedException
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.usecase.ObserveHomeOverviewUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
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
class WalletRepositoryTest {

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var savingsRepository: SavingsRepository
    private lateinit var observeHomeOverview: ObserveHomeOverviewUseCase

    private val dec2026 = YearMonth.of(2026, 12)
    private val dec14Millis = LocalDate.of(2026, 12, 14)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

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
    fun openingWalletBalances_increaseTotalMoneyAndSavings_withoutCountingAsIncome() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        database.walletDao().insert(
            WalletEntity(
                id = "w_cash_setup",
                name = "Cash Pocket",
                kind = WalletKind.CASH,
                openingBalanceCentavos = 100_000L,
                isArchived = false,
                sortOrder = 10,
            ),
        )
        database.walletDao().insert(
            WalletEntity(
                id = "w_maya_savings",
                name = "Maya Savings",
                kind = WalletKind.SAVINGS,
                openingBalanceCentavos = 500_000L,
                isArchived = false,
                sortOrder = 11,
            ),
        )

        val overview = observeHomeOverview.observeLedgerOverview(dec2026).first()
        assertEquals(600_000L, overview.totalMoneyCentavos)
        assertEquals(100_000L, overview.everydayTotalCentavos)
        assertEquals(500_000L, overview.totalSavingsCentavos)
        assertEquals(0L, overview.monthlySummary.incomeCentavos)
        assertEquals(0L, overview.monthlySummary.expenseCentavos)
    }

    @Test
    fun balanceAdjustment_fixesWalletRealityWithoutPollutingIncomeOrExpense() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 100_000L)

        walletRepository.recordBalanceAdjustment(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            actualBalanceCentavos = 96_000L,
            note = "Wallet count check",
            occurredAtMillis = dec14Millis,
        )

        val cash = walletRepository.observeWalletBalances().first()
            .first { it.wallet.id == StarterDataSeeder.WALLET_CASH_ID }.balanceCentavos
        assertEquals(96_000L, cash)
        val summary = transactionRepository.observeMonthlySummary(dec2026).first()
        assertEquals(0L, summary.incomeCentavos)
        assertEquals(0L, summary.expenseCentavos)
    }

    @Test
    fun starterDataSeeder_isIdempotent_andSeedsZeroOpeningBalancesAndTransferFeeCategory() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        StarterDataSeeder.seedIfNeeded(database)

        val wallets = database.walletDao().getAllActive()
        assertEquals(3, wallets.size)
        assertEquals(listOf(0L, 0L, 0L), wallets.map { it.openingBalanceCentavos })

        val transferFeeCat = database.categoryDao().getById(StarterDataSeeder.CAT_EXPENSE_TRANSFER_FEES_ID)!!
        assertEquals("Transfer fees", transferFeeCat.name)
        assertEquals(true, transferFeeCat.isSystem)
    }

    @Test
    fun savingsGoalGuard_blocksBalanceAdjustmentLoweringBelowAllocatedGoals() = runTest {
        seedSavingsWithAllocatedGoal(openingCentavos = 100_000L, allocatedCentavos = 80_000L)

        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                walletRepository.recordBalanceAdjustment(
                    walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    actualBalanceCentavos = 70_000L,
                    note = "Reconcile down",
                    occurredAtMillis = dec14Millis,
                )
            }
        }

        val breakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(80_000L, breakdown.goals.single().allocatedCentavos)
    }

    @Test
    fun savingsGoalGuard_blocksLoweringOpeningBalanceBelowAllocatedGoals() = runTest {
        seedSavingsWithAllocatedGoal(openingCentavos = 100_000L, allocatedCentavos = 80_000L)

        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 60_000L)
            }
        }

        val breakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(80_000L, breakdown.goals.single().allocatedCentavos)
    }

    @Test
    fun observeCategories_ordersMostUsedCategoriesFirst_withSortOrderTieBreaker() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        repeat(3) {
            transactionRepository.recordExpense(
                walletId = StarterDataSeeder.WALLET_CASH_ID,
                categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
                amountCentavos = 1_500L,
                note = "Jeepney",
                occurredAtMillis = dec14Millis,
            )
        }
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_LOAD_ID,
            amountCentavos = 9_900L,
            note = "Promo",
            occurredAtMillis = dec14Millis,
        )

        val orderedIds = walletRepository.observeCategories(CategoryDirection.EXPENSE)
            .first()
            .filterNot { it.isSystem }
            .map { it.id }

        assertEquals(StarterDataSeeder.CAT_EXPENSE_FARE_ID, orderedIds[0])
        assertEquals(StarterDataSeeder.CAT_EXPENSE_LOAD_ID, orderedIds[1])
        assertEquals(StarterDataSeeder.CAT_EXPENSE_FOOD_ID, orderedIds[2])
        assertEquals(StarterDataSeeder.CAT_EXPENSE_SCHOOL_ID, orderedIds[3])
    }

    private suspend fun seedSavingsWithAllocatedGoal(
        openingCentavos: Long,
        allocatedCentavos: Long,
    ) {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, openingCentavos)
        database.savingsGoalDao().insert(
            SavingsGoalEntity(
                id = "goal_laptop",
                walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                name = "New Laptop",
                targetCentavos = 200_000L,
                deadlineEpochDay = null,
                isArchived = false,
                sortOrder = 0,
            ),
        )
        savingsRepository.allocateWithinSavings(
            goalId = "goal_laptop",
            amountCentavos = allocatedCentavos,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Seed goal",
            occurredAtMillis = dec14Millis,
        )
    }
}
