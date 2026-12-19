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

    @Test
    fun walletManagement_renameChangeKindAndArchiveWithSafetyGuards() = runTest {
        seedSavingsWithAllocatedGoal(openingCentavos = 100_000L, allocatedCentavos = 40_000L)

        // Rename Cash and change its kind to BANK
        walletRepository.updateWalletDetails(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            name = "BPI Payroll",
            kind = WalletKind.BANK,
        )
        val updated = walletRepository.observeWalletBalances().first()
            .first { it.wallet.id == StarterDataSeeder.WALLET_CASH_ID }.wallet
        assertEquals("BPI Payroll", updated.name)
        assertEquals(WalletKind.BANK, updated.kind)

        // Cannot change Savings wallet kind while goals are allocated
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                walletRepository.updateWalletDetails(
                    walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    name = "Savings",
                    kind = WalletKind.BANK,
                )
            }
        }

        // Cannot archive Savings wallet while goals are allocated
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                walletRepository.setWalletArchived(StarterDataSeeder.WALLET_SAVINGS_ID, true)
            }
        }

        // Archive GCash and verify it moves to archived list, then restore it
        walletRepository.setWalletArchived(StarterDataSeeder.WALLET_GCASH_ID, true)
        assertEquals(1, walletRepository.observeArchivedWalletBalances().first().size)
        walletRepository.setWalletArchived(StarterDataSeeder.WALLET_GCASH_ID, false)
        assertEquals(0, walletRepository.observeArchivedWalletBalances().first().size)

        // Guard archiving the last active wallet
        walletRepository.setWalletArchived(StarterDataSeeder.WALLET_GCASH_ID, true)
        walletRepository.setWalletArchived(StarterDataSeeder.WALLET_CASH_ID, true)
        // Savings is now the only active wallet; even without goals, countActive <= 1 blocks archiving
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                walletRepository.setWalletArchived(StarterDataSeeder.WALLET_SAVINGS_ID, true)
            }
        }
    }

    @Test
    fun categoryCrud_createRenameDeleteAndProtectReferencedCategories() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        val createdId = walletRepository.createCategory(
            name = "Coffee",
            direction = CategoryDirection.EXPENSE,
            iconKey = "coffee",
        )
        val created = walletRepository.observeCategories(CategoryDirection.EXPENSE).first()
            .first { it.id == createdId }
        assertEquals("Coffee", created.name)
        assertEquals("coffee", created.iconKey)

        // Duplicate name rejected (case-insensitive)
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                walletRepository.createCategory("coffee", CategoryDirection.EXPENSE, "coffee")
            }
        }

        // Rename & update icon
        walletRepository.updateCategory(createdId, "Milk Tea", "food")
        val renamed = walletRepository.observeCategories(CategoryDirection.EXPENSE).first()
            .first { it.id == createdId }
        assertEquals("Milk Tea", renamed.name)
        assertEquals("food", renamed.iconKey)

        // Unused category can be deleted
        walletRepository.deleteCategoryIfUnused(createdId)
        val remainingIds = walletRepository.observeCategories(CategoryDirection.EXPENSE).first().map { it.id }
        assertEquals(false, remainingIds.contains(createdId))

        // Category referenced by a transaction cannot be deleted (ForeignKey.RESTRICT protection)
        val usedId = walletRepository.createCategory("Pets", CategoryDirection.EXPENSE, "pets")
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = usedId,
            amountCentavos = 25_000L,
            note = "Dog food",
            occurredAtMillis = dec14Millis,
        )
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                walletRepository.deleteCategoryIfUnused(usedId)
            }
        }
    }

    @Test
    fun creditCard_updateOpeningBalance_allowsNegativeOwedAndRejectsNegativeForCash() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        val ccId = walletRepository.createWallet(
            name = "BPI Amore",
            kind = WalletKind.CREDIT_CARD,
            openingBalanceCentavos = -40_000L,
            creditLimitCentavos = 500_000L,
        )

        walletRepository.updateOpeningBalance(ccId, -75_000L)

        val cc = walletRepository.observeWalletBalances().first().first { it.wallet.id == ccId }
        assertEquals(-75_000L, cc.wallet.openingBalanceCentavos)
        assertEquals(-75_000L, cc.balanceCentavos)
        assertEquals(75_000L, cc.creditOwedCentavos)

        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, -10_000L)
            }
        }
    }

    @Test
    fun creditCard_updateOpeningBalancesBatch_preservesNegativeCreditCardAndRejectsNegativeCash() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        val ccId = walletRepository.createWallet(
            name = "BPI Amore",
            kind = WalletKind.CREDIT_CARD,
            openingBalanceCentavos = -40_000L,
            creditLimitCentavos = 500_000L,
        )

        walletRepository.updateOpeningBalancesBatch(
            mapOf(
                StarterDataSeeder.WALLET_CASH_ID to 150_000L,
                ccId to -60_000L,
            ),
        )

        val balances = walletRepository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(150_000L, balances.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)
        assertEquals(-60_000L, balances.getValue(ccId).balanceCentavos)

        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                walletRepository.updateOpeningBalancesBatch(
                    mapOf(
                        ccId to -80_000L,
                        StarterDataSeeder.WALLET_CASH_ID to -5_000L,
                    ),
                )
            }
        }

        // Batch failure must roll back the credit card update atomically
        val afterFailedBatch = walletRepository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(-60_000L, afterFailedBatch.getValue(ccId).balanceCentavos)
    }

    @Test
    fun creditCard_recordBalanceAdjustment_reconcilesNegativeOwedBalanceAccurately() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        val ccId = walletRepository.createWallet(
            name = "BPI Amore",
            kind = WalletKind.CREDIT_CARD,
            openingBalanceCentavos = -200_000L,
            creditLimitCentavos = 1_000_000L,
        )

        walletRepository.recordBalanceAdjustment(
            walletId = ccId,
            actualBalanceCentavos = -500_000L,
            note = "Statement reconcile up",
            occurredAtMillis = dec14Millis,
        )
        var cc = walletRepository.observeWalletBalances().first().first { it.wallet.id == ccId }
        assertEquals(-500_000L, cc.balanceCentavos)
        assertEquals(500_000L, cc.creditOwedCentavos)

        walletRepository.recordBalanceAdjustment(
            walletId = ccId,
            actualBalanceCentavos = -100_000L,
            note = "Statement reconcile down",
            occurredAtMillis = dec14Millis,
        )
        cc = walletRepository.observeWalletBalances().first().first { it.wallet.id == ccId }
        assertEquals(-100_000L, cc.balanceCentavos)
        assertEquals(100_000L, cc.creditOwedCentavos)

        walletRepository.recordBalanceAdjustment(
            walletId = ccId,
            actualBalanceCentavos = 0L,
            note = "Paid in full reconcile",
            occurredAtMillis = dec14Millis,
        )
        cc = walletRepository.observeWalletBalances().first().first { it.wallet.id == ccId }
        assertEquals(0L, cc.balanceCentavos)
        assertEquals(0L, cc.creditOwedCentavos)

        val summary = transactionRepository.observeMonthlySummary(dec2026).first()
        assertEquals(0L, summary.incomeCentavos)
        assertEquals(0L, summary.expenseCentavos)
    }

    @Test
    fun updateWalletDetails_archivesZeroAllocatedGoalsWhenLeavingSavings_andRejectsNegativeCreditCardTypeChange() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        val goalId = savingsRepository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "Zero Goal",
            targetCentavos = 100_000L,
            deadlineEpochDay = LocalDate.of(2026, 12, 20).toEpochDay(),
        )

        walletRepository.updateWalletDetails(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "BDO Checking",
            kind = WalletKind.BANK,
        )

        val goalAfter = requireNotNull(database.savingsGoalDao().getGoalById(goalId))
        assertEquals(true, goalAfter.isArchived)
        assertEquals(
            0,
            savingsRepository.getDeadlinesDueForReminder(LocalDate.of(2026, 12, 18).toEpochDay()).size,
        )

        val negativeCcId = walletRepository.createWallet(
            name = "BPI Card",
            kind = WalletKind.CREDIT_CARD,
            openingBalanceCentavos = -50_000L,
            creditLimitCentavos = 500_000L,
        )
        val error = assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                walletRepository.updateWalletDetails(
                    walletId = negativeCcId,
                    name = "BPI Debit",
                    kind = WalletKind.BANK,
                )
            }
        }
        assertEquals(
            "Clear the credit card's negative starting balance before changing wallet type",
            error.message,
        )

        // Clearing negative starting balance allows changing kind cleanly
        walletRepository.updateOpeningBalance(negativeCcId, 0L)
        walletRepository.updateWalletDetails(
            walletId = negativeCcId,
            name = "BPI Debit",
            kind = WalletKind.BANK,
        )
        val converted = walletRepository.observeWalletBalances().first().first { it.wallet.id == negativeCcId }
        assertEquals(WalletKind.BANK, converted.wallet.kind)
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
