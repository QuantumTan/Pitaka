package com.pitaka.app.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.SavingsGoalOverAllocatedException
import com.pitaka.app.domain.usecase.ObserveHomeOverviewUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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
class TransactionRepositoryTest {

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var savingsRepository: SavingsRepository
    private lateinit var observeHomeOverview: ObserveHomeOverviewUseCase

    private val dec2026 = YearMonth.of(2026, 12)
    private val dec14Millis = utcMillis(2026, 12, 14)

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
    fun expenseAndIncome_updateBalancesAndMonthlySummaryAccurately() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        transactionRepository.recordIncome(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_INCOME_ALLOWANCE_ID,
            amountCentavos = 200_000L,
            note = "Weekly allowance",
            occurredAtMillis = dec14Millis,
        )
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 8_500L,
            note = "Lunch",
            occurredAtMillis = dec14Millis,
        )

        val wallets = walletRepository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(200_000L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        assertEquals(-8_500L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)

        val summary = transactionRepository.observeMonthlySummary(dec2026).first()
        assertEquals(200_000L, summary.incomeCentavos)
        assertEquals(8_500L, summary.expenseCentavos)
        assertEquals(191_500L, summary.netCentavos)
        assertEquals(1, summary.expensesByCategory.size)
        assertEquals("Food", summary.expensesByCategory.first().categoryName)
        assertEquals(8_500L, summary.expensesByCategory.first().totalCentavos)
    }

    @Test
    fun transferWithFee_deductsPrincipalPlusFeeFromSender_andCountsOnlyFeeAsExpense() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 200_000L)

        transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 1_500L,
            note = "Cash out",
            occurredAtMillis = dec14Millis,
        )

        val wallets = walletRepository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(148_500L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        assertEquals(50_000L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)

        val overview = observeHomeOverview.observeLedgerOverview(dec2026).first()
        assertEquals(198_500L, overview.totalMoneyCentavos)
        assertEquals(0L, overview.monthlySummary.incomeCentavos)
        assertEquals(1_500L, overview.monthlySummary.expenseCentavos)
        assertEquals("Transfer fees", overview.monthlySummary.expensesByCategory.single().categoryName)
    }

    @Test
    fun transferIntoAndOutOfSavings_neverCountsAsExpenseOrIncome() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 300_000L)

        transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 100_000L,
            feeCentavos = 0L,
            note = "Monthly ipon",
            occurredAtMillis = dec14Millis,
        )
        transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 40_000L,
            feeCentavos = 0L,
            note = "Book purchase withdraw",
            occurredAtMillis = dec14Millis,
        )

        val overview = observeHomeOverview.observeLedgerOverview(dec2026).first()
        assertEquals(300_000L, overview.totalMoneyCentavos)
        assertEquals(60_000L, overview.totalSavingsCentavos)
        assertEquals(240_000L, overview.everydayTotalCentavos)
        assertEquals(0L, overview.monthlySummary.incomeCentavos)
        assertEquals(0L, overview.monthlySummary.expenseCentavos)
    }

    @Test
    fun transferIntoSavingsGoal_updatesWalletAndGoalAtomically_andDeleteRevertsAll() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 200_000L)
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

        val transferGroupId = transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 100_000L,
            feeCentavos = 1_500L,
            note = "Laptop deposit",
            occurredAtMillis = dec14Millis,
            targetGoalId = "goal_laptop",
        )

        val breakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(100_000L, breakdown.goals.single().allocatedCentavos)
        assertEquals(0L, breakdown.unallocatedCentavos)
        assertEquals(1_500L, transactionRepository.observeMonthlySummary(dec2026).first().expenseCentavos)

        val groupTxns = database.transactionDao().getByTransferGroup(transferGroupId)
        assertEquals(3, groupTxns.size)
        transactionRepository.deleteTransaction(groupTxns.first().id)

        val afterDeleteBreakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(0L, afterDeleteBreakdown.walletBalanceCentavos)
        assertEquals(0L, afterDeleteBreakdown.goals.single().allocatedCentavos)
        val afterDeleteOverview = observeHomeOverview.observeLedgerOverview(dec2026).first()
        assertEquals(200_000L, afterDeleteOverview.totalMoneyCentavos)
        assertEquals(0L, afterDeleteOverview.monthlySummary.expenseCentavos)
    }

    @Test
    fun updateTransaction_editsAmountCategoryWalletNoteAndDate_andRecomputesBalancesAndSummary() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        val expenseId = transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 8_500L,
            note = "Lunch",
            occurredAtMillis = utcMillis(2026, 12, 10),
        )

        transactionRepository.updateTransaction(
            transactionId = expenseId,
            amountCentavos = 12_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            note = "Bus ticket",
            occurredAtMillis = utcMillis(2026, 12, 12),
        )

        val wallets = walletRepository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(0L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)
        assertEquals(-12_000L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)

        val summary = transactionRepository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first()
        assertEquals(12_000L, summary.expenseCentavos)
        assertEquals(1, summary.expensesByCategory.size)
        assertEquals("Fare & transport", summary.expensesByCategory.single().categoryName)
        assertEquals(12_000L, summary.expensesByCategory.single().totalCentavos)
    }

    @Test
    fun updateTransaction_blocksMovingOrReducingSavingsIncomeBelowAllocatedGoals() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        val incomeId = transactionRepository.recordIncome(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            categoryId = StarterDataSeeder.CAT_INCOME_GIFT_ID,
            amountCentavos = 100_000L,
            note = "Gift",
            occurredAtMillis = utcMillis(2026, 12, 5),
        )
        val goalId = savingsRepository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "Laptop",
            targetCentavos = 200_000L,
            deadlineEpochDay = null,
        )
        savingsRepository.allocateWithinSavings(
            goalId = goalId,
            amountCentavos = 80_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Earmark",
            occurredAtMillis = utcMillis(2026, 12, 6),
        )

        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.updateTransaction(
                    transactionId = incomeId,
                    amountCentavos = 100_000L,
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    categoryId = StarterDataSeeder.CAT_INCOME_GIFT_ID,
                    note = "Moved",
                    occurredAtMillis = utcMillis(2026, 12, 5),
                )
            }
        }

        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.updateTransaction(
                    transactionId = incomeId,
                    amountCentavos = 60_000L,
                    walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    categoryId = StarterDataSeeder.CAT_INCOME_GIFT_ID,
                    note = "Lowered",
                    occurredAtMillis = utcMillis(2026, 12, 5),
                )
            }
        }

        val breakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(80_000L, breakdown.goals.single().allocatedCentavos)
    }

    @Test
    fun updateTransferGroup_updatesAmountFeeAndNoteAtomically_andRemovesFeeWhenZero() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 200_000L)

        val groupId = transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 0L,
            note = "Cash out",
            occurredAtMillis = utcMillis(2026, 12, 10),
        )

        transactionRepository.updateTransferGroup(
            transferGroupId = groupId,
            amountCentavos = 60_000L,
            feeCentavos = 1_500L,
            note = "Cash out with fee",
            occurredAtMillis = utcMillis(2026, 12, 11),
        )

        var wallets = walletRepository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(138_500L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        assertEquals(60_000L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)
        assertEquals(1_500L, transactionRepository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)

        transactionRepository.updateTransferGroup(
            transferGroupId = groupId,
            amountCentavos = 40_000L,
            feeCentavos = 0L,
            note = "No fee transfer",
            occurredAtMillis = utcMillis(2026, 12, 11),
        )

        wallets = walletRepository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(160_000L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        assertEquals(40_000L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)
        assertEquals(0L, transactionRepository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)
        assertEquals(2, database.transactionDao().getByTransferGroup(groupId).size)
    }

    @Test
    fun savingsGoalGuard_blocksExpenseDroppingBelowAllocatedGoals_withoutReducingGoal() = runTest {
        seedSavingsWithAllocatedGoal(openingCentavos = 100_000L, allocatedCentavos = 80_000L)

        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.recordExpense(
                    walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                    amountCentavos = 30_000L,
                    note = "Direct spend from savings",
                    occurredAtMillis = dec14Millis,
                )
            }
        }

        val breakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(80_000L, breakdown.goals.single().allocatedCentavos)
    }

    @Test
    fun savingsGoalGuard_blocksTransferAndFeeDroppingBelowAllocatedGoals_withoutReducingGoal() = runTest {
        seedSavingsWithAllocatedGoal(openingCentavos = 100_000L, allocatedCentavos = 80_000L)

        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.recordTransfer(
                    fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    toWalletId = StarterDataSeeder.WALLET_CASH_ID,
                    amountCentavos = 19_500L,
                    feeCentavos = 1_500L,
                    note = "Transfer + fee",
                    occurredAtMillis = dec14Millis,
                )
            }
        }

        savingsRepository.allocateWithinSavings(
            goalId = "goal_laptop",
            amountCentavos = 20_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Now fully allocated 100,000",
            occurredAtMillis = dec14Millis,
        )
        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.recordTransfer(
                    fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    toWalletId = StarterDataSeeder.WALLET_CASH_ID,
                    amountCentavos = 10_000L,
                    feeCentavos = 1_500L,
                    note = "Goal withdrawal with fee",
                    occurredAtMillis = dec14Millis,
                    sourceGoalId = "goal_laptop",
                )
            }
        }

        val breakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(100_000L, breakdown.goals.single().allocatedCentavos)
    }

    @Test
    fun savingsGoalGuard_blocksUnallocatedWithdrawalExceedingUnallocatedBalance() = runTest {
        seedSavingsWithAllocatedGoal(openingCentavos = 100_000L, allocatedCentavos = 80_000L)

        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.recordTransfer(
                    fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    toWalletId = StarterDataSeeder.WALLET_CASH_ID,
                    amountCentavos = 25_000L,
                    feeCentavos = 0L,
                    note = "Withdrawal without choosing goal",
                    occurredAtMillis = dec14Millis,
                )
            }
        }

        val breakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(80_000L, breakdown.goals.single().allocatedCentavos)
    }

    @Test
    fun savingsGoalGuard_blocksEditingOrDeletingOldIncomeBelowAllocatedGoals() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        val incomeId = transactionRepository.recordIncome(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            categoryId = StarterDataSeeder.CAT_INCOME_GIFT_ID,
            amountCentavos = 100_000L,
            note = "Birthday gift",
            occurredAtMillis = dec14Millis,
        )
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
            amountCentavos = 80_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Allocate gift",
            occurredAtMillis = dec14Millis,
        )

        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.deleteTransaction(incomeId)
            }
        }

        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.updateTransactionAmount(incomeId, 50_000L)
            }
        }

        val breakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(80_000L, breakdown.goals.single().allocatedCentavos)
    }

    @Test
    fun deleteWithUndo_andRestore_restoresExpenseTransferAndGoalAllocationsExactly() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 200_000L)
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

        val expenseId = transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 12_500L,
            note = "Lunch",
            occurredAtMillis = dec14Millis,
        )
        val transferGroupId = transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 100_000L,
            feeCentavos = 1_500L,
            note = "Laptop deposit",
            occurredAtMillis = dec14Millis,
            targetGoalId = "goal_laptop",
        )

        val expenseDeleteResult = transactionRepository.deleteTransactionWithUndo(expenseId)
        val expenseSnapshotId = requireNotNull(expenseDeleteResult.undoSnapshotId)
        assertEquals(null, database.transactionDao().getById(expenseId))

        transactionRepository.restoreDeletedEntry(expenseSnapshotId)
        val restoredExpense = requireNotNull(database.transactionDao().getById(expenseId))
        assertEquals(12_500L, restoredExpense.amountCentavos)
        assertEquals("Lunch", restoredExpense.note)

        val groupTxnsBefore = database.transactionDao().getByTransferGroup(transferGroupId)
        assertEquals(3, groupTxnsBefore.size)
        val transferDeleteResult = transactionRepository.deleteTransactionWithUndo(groupTxnsBefore.first().id)
        val transferSnapshotId = requireNotNull(transferDeleteResult.undoSnapshotId)
        assertEquals(0, database.transactionDao().getByTransferGroup(transferGroupId).size)
        assertEquals(0L, savingsRepository.observeSavingsBreakdown().first().single().goals.single().allocatedCentavos)

        transactionRepository.restoreDeletedEntry(transferSnapshotId)

        assertEquals(3, database.transactionDao().getByTransferGroup(transferGroupId).size)
        val restoredBreakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, restoredBreakdown.walletBalanceCentavos)
        assertEquals(100_000L, restoredBreakdown.goals.single().allocatedCentavos)
        val wallets = walletRepository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(86_000L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        assertEquals(14_000L, transactionRepository.observeMonthlySummary(dec2026).first().expenseCentavos)
    }

    @Test
    fun updateTransferGroup_syncsGoalDepositAllocation() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 300_000L)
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

        val groupId = transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 100_000L,
            feeCentavos = 0L,
            note = "Initial deposit",
            occurredAtMillis = dec14Millis,
            targetGoalId = "goal_laptop",
        )

        val editedMillis = utcMillis(2026, 12, 15)
        transactionRepository.updateTransferGroup(
            transferGroupId = groupId,
            amountCentavos = 150_000L,
            feeCentavos = 0L,
            note = "Adjusted deposit",
            occurredAtMillis = editedMillis,
        )

        val breakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(150_000L, breakdown.walletBalanceCentavos)
        assertEquals(150_000L, breakdown.goals.single().allocatedCentavos)
        assertEquals(0L, breakdown.unallocatedCentavos)
        val alloc = database.savingsGoalDao().getAllocationsByTransferGroup(groupId).single()
        assertEquals("Adjusted deposit", alloc.note)
        assertEquals(editedMillis, alloc.occurredAtMillis)
    }

    @Test
    fun updateTransferGroup_syncsGoalWithdrawalAllocation() = runTest {
        seedSavingsWithAllocatedGoal(openingCentavos = 200_000L, allocatedCentavos = 150_000L)

        val groupId = transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 0L,
            note = "Withdraw from goal",
            occurredAtMillis = dec14Millis,
            sourceGoalId = "goal_laptop",
        )

        transactionRepository.updateTransferGroup(
            transferGroupId = groupId,
            amountCentavos = 80_000L,
            feeCentavos = 0L,
            note = "Increased withdrawal",
            occurredAtMillis = dec14Millis,
        )

        val breakdown = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(120_000L, breakdown.walletBalanceCentavos)
        assertEquals(70_000L, breakdown.goals.single().allocatedCentavos)
        assertEquals(50_000L, breakdown.unallocatedCentavos)
    }

    @Test
    fun updateTransferGroup_rejectsNegativeGoalBalanceOrOverAllocation_withoutCorruptingData() = runTest {
        seedSavingsWithAllocatedGoal(openingCentavos = 100_000L, allocatedCentavos = 80_000L)

        val withdrawGroupId = transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 20_000L,
            feeCentavos = 0L,
            note = "Small withdraw",
            occurredAtMillis = dec14Millis,
            sourceGoalId = "goal_laptop",
        )

        // Increasing withdrawal to 90_000 exceeds the goal's 80_000 total allocated -> negative goal balance.
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.updateTransferGroup(
                    transferGroupId = withdrawGroupId,
                    amountCentavos = 90_000L,
                    feeCentavos = 0L,
                    note = "Too big",
                    occurredAtMillis = dec14Millis,
                )
            }
        }

        val breakdownAfter = savingsRepository.observeSavingsBreakdown().first().single()
        assertEquals(80_000L, breakdownAfter.walletBalanceCentavos)
        assertEquals(60_000L, breakdownAfter.goals.single().allocatedCentavos)
    }

    @Test
    fun deletingSavingsLinkedTransfer_blocksIfGoalWouldBecomeNegative() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 500_000L)
        database.savingsGoalDao().insert(
            SavingsGoalEntity(
                id = "goal_trip",
                walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                name = "Trip",
                targetCentavos = 500_000L,
                deadlineEpochDay = null,
                isArchived = false,
                sortOrder = 0,
            ),
        )
        val transferGroupId = transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_CASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 500_000L,
            note = "Seed trip",
            occurredAtMillis = dec14Millis,
            targetGoalId = "goal_trip",
        )
        savingsRepository.allocateWithinSavings(
            goalId = "goal_trip",
            amountCentavos = 300_000L,
            direction = GoalAllocationDirection.RELEASE,
            note = "Released part of trip",
            occurredAtMillis = dec14Millis + 1_000L,
        )

        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.deleteTransferGroup(transferGroupId)
            }
        }
        assertEquals(200_000L, database.savingsGoalDao().getGoalAllocatedCentavos("goal_trip"))
    }

    @Test
    fun kkbSplit_recordsAtomicallyAndUndoDeletesBothExpenseAndDebt() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 100_000L)

        val (txId, debtId) = transactionRepository.recordExpenseWithKkbSplit(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 40_000L,
            note = "Samgyup",
            occurredAtMillis = dec14Millis,
            splitPersonName = "Juan",
            splitShareCentavos = 20_000L,
            debtNote = "KKB: Samgyup",
        )

        assertEquals(60_000L, walletRepository.observeWalletBalances().first().first { it.wallet.id == StarterDataSeeder.WALLET_CASH_ID }.balanceCentavos)
        assertEquals(1, database.debtDao().getAllDebts().size)

        val undo = com.pitaka.app.domain.usecase.PerformUndoUseCase(transactionRepository)
        undo(com.pitaka.app.domain.usecase.UndoAction.DeleteKkbExpense(txId, debtId))

        assertEquals(100_000L, walletRepository.observeWalletBalances().first().first { it.wallet.id == StarterDataSeeder.WALLET_CASH_ID }.balanceCentavos)
        assertTrue(database.debtDao().getAllDebts().isEmpty())
    }

    @Test
    fun starterDataSeeder_doesNotResurrectDeletedStarterCategoryOnReSeed() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.deleteCategoryIfUnused(StarterDataSeeder.CAT_EXPENSE_SCHOOL_ID)

        StarterDataSeeder.seedIfNeeded(database)

        val expenseCats = walletRepository.observeCategories(com.pitaka.app.domain.model.CategoryDirection.EXPENSE).first()
        assertTrue(expenseCats.none { it.id == StarterDataSeeder.CAT_EXPENSE_SCHOOL_ID })
        assertTrue(expenseCats.any { it.id == StarterDataSeeder.CAT_EXPENSE_TRANSFER_FEES_ID })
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
