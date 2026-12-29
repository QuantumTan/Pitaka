package com.pitaka.app.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.entity.LabelEntity
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import com.pitaka.app.data.local.entity.TransactionLabelCrossRef
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.domain.model.DebtDirection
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

    @Test
    fun updateTransaction_andUpdateAmount_rejectDebtOriginTransactions() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 100_000L)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 50_000L)
        val debtRepository = DebtRepository(database)

        val lentDebtId = debtRepository.recordDebt(
            personName = "Marco Cruz",
            direction = DebtDirection.OWED_TO_ME,
            principalCentavos = 30_000L,
            dueEpochDay = null,
            note = "Lent cash",
            updateWalletBalance = true,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            occurredAtMillis = dec14Millis,
        )
        val borrowedDebtId = debtRepository.recordDebt(
            personName = "Ana Santos",
            direction = DebtDirection.I_OWE,
            principalCentavos = 25_000L,
            dueEpochDay = null,
            note = "Borrowed GCash",
            updateWalletBalance = true,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            occurredAtMillis = dec14Millis,
        )

        val lentTxId = requireNotNull(database.debtDao().getDebtById(lentDebtId)?.originTransactionId)
        val borrowedTxId = requireNotNull(database.debtDao().getDebtById(borrowedDebtId)?.originTransactionId)

        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.updateTransactionAmount(lentTxId, 10_000L)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.updateTransaction(
                    transactionId = lentTxId,
                    amountCentavos = 10_000L,
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    categoryId = null,
                    note = "Edited",
                    occurredAtMillis = dec14Millis,
                )
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.updateTransactionAmount(borrowedTxId, 10_000L)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.updateTransaction(
                    transactionId = borrowedTxId,
                    amountCentavos = 10_000L,
                    walletId = StarterDataSeeder.WALLET_GCASH_ID,
                    categoryId = null,
                    note = "Edited",
                    occurredAtMillis = dec14Millis,
                )
            }
        }

        assertEquals(30_000L, database.transactionDao().getById(lentTxId)?.amountCentavos)
        assertEquals(25_000L, database.transactionDao().getById(borrowedTxId)?.amountCentavos)
        val wallets = walletRepository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(70_000L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)
        assertEquals(75_000L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
    }

    @Test
    fun deleteWithUndo_andRestore_preservesTransactionLabelsAndSkipsDeletedLabels() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 200_000L)

        val tripLabel = LabelEntity(id = "lbl_trip", name = "Trip", toneIndex = 1, createdAtMillis = dec14Millis)
        val workLabel = LabelEntity(id = "lbl_work", name = "Work", toneIndex = 2, createdAtMillis = dec14Millis)
        database.labelDao().insertAllLabels(listOf(tripLabel, workLabel))

        // 1) Single expense with two labels; one label gets deleted before Undo.
        val expenseId = transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 15_000L,
            note = "Airport meal",
            occurredAtMillis = dec14Millis,
        )
        database.labelDao().insertCrossRefs(
            listOf(
                TransactionLabelCrossRef(transactionId = expenseId, labelId = tripLabel.id),
                TransactionLabelCrossRef(transactionId = expenseId, labelId = workLabel.id),
            ),
        )

        val expenseUndoId = requireNotNull(transactionRepository.deleteTransactionWithUndo(expenseId).undoSnapshotId)
        assertTrue(database.labelDao().getLabelsForTransaction(expenseId).isEmpty())

        // Delete "Work" label before restoring the transaction; restore must succeed for surviving labels.
        database.labelDao().deleteById(workLabel.id)
        transactionRepository.restoreDeletedEntry(expenseUndoId)

        val restoredExpenseLabels = database.labelDao().getLabelsForTransaction(expenseId)
        assertEquals(listOf(tripLabel.id), restoredExpenseLabels.map { it.id })

        // 2) Transfer group with label on a transfer leg.
        val transferGroupId = transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 1_500L,
            note = "Trip cashout",
            occurredAtMillis = dec14Millis,
        )
        val transferTxns = database.transactionDao().getByTransferGroup(transferGroupId)
        val taggedLegId = transferTxns.first().id
        database.labelDao().insertCrossRefs(
            listOf(TransactionLabelCrossRef(transactionId = taggedLegId, labelId = tripLabel.id)),
        )

        val transferUndoId = requireNotNull(transactionRepository.deleteTransactionWithUndo(taggedLegId).undoSnapshotId)
        assertTrue(database.labelDao().getLabelsForTransaction(taggedLegId).isEmpty())

        transactionRepository.restoreDeletedEntry(transferUndoId)
        assertEquals(listOf(tripLabel.id), database.labelDao().getLabelsForTransaction(taggedLegId).map { it.id })

        // 3) Debt payment transaction with label.
        val debtRepository = DebtRepository(database)
        val debtId = debtRepository.recordDebt(
            personName = "Ana",
            direction = DebtDirection.I_OWE,
            principalCentavos = 20_000L,
            dueEpochDay = null,
            note = "Split",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = dec14Millis,
        )
        val paymentId = debtRepository.recordDebtPayment(
            debtId = debtId,
            amountCentavos = 10_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Partial",
            paidAtMillis = dec14Millis,
        )
        val paymentTxnId = database.transactionDao().getByDebtPaymentId(paymentId).single().id
        database.labelDao().insertCrossRefs(
            listOf(TransactionLabelCrossRef(transactionId = paymentTxnId, labelId = tripLabel.id)),
        )

        val paymentUndoId = requireNotNull(transactionRepository.deleteTransactionWithUndo(paymentTxnId).undoSnapshotId)
        assertTrue(database.labelDao().getLabelsForTransaction(paymentTxnId).isEmpty())

        transactionRepository.restoreDeletedEntry(paymentUndoId)
        assertEquals(listOf(tripLabel.id), database.labelDao().getLabelsForTransaction(paymentTxnId).map { it.id })
    }

    @Test
    fun restoreDeletedEntry_doubleTapIsIdempotent_andRetriesAfterSavingsGoalOverAllocation() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 100_000L)
        val goalId = savingsRepository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "Emergency",
            targetCentavos = 200_000L,
            deadlineEpochDay = null,
        )

        // 1) Double-tap restore on a normal expense does not crash with SQLiteConstraintException
        val expenseId = transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 5_000L,
            note = "Snack",
            occurredAtMillis = dec14Millis,
        )
        val snapshotId = requireNotNull(transactionRepository.deleteTransactionWithUndo(expenseId).undoSnapshotId)
        transactionRepository.restoreDeletedEntry(snapshotId)
        transactionRepository.restoreDeletedEntry(snapshotId)
        assertEquals(5_000L, database.transactionDao().getById(expenseId)?.amountCentavos)

        // 2) Retryable SavingsGoalOverAllocatedException keeps the snapshot available for retry
        val savingsExpenseId = transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 40_000L,
            note = "Savings spend",
            occurredAtMillis = dec14Millis,
        )
        val savingsSnapshotId = requireNotNull(transactionRepository.deleteTransactionWithUndo(savingsExpenseId).undoSnapshotId)
        // Allocate full 100k while the expense is deleted
        savingsRepository.allocateWithinSavings(
            goalId = goalId,
            amountCentavos = 100_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Full earmark",
            occurredAtMillis = dec14Millis,
        )
        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.restoreDeletedEntry(savingsSnapshotId)
            }
        }
        // Release 40k and retry Undo -> must succeed!
        savingsRepository.allocateWithinSavings(
            goalId = goalId,
            amountCentavos = 40_000L,
            direction = GoalAllocationDirection.RELEASE,
            note = "Free space",
            occurredAtMillis = dec14Millis,
        )
        transactionRepository.restoreDeletedEntry(savingsSnapshotId)
        assertEquals(40_000L, database.transactionDao().getById(savingsExpenseId)?.amountCentavos)
    }

    @Test
    fun restoreDeletedEntry_validatesDebtPaymentStatusAndPreventsOverpayOrMissingParent() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        val debtRepository = DebtRepository(database)
        val debtId = debtRepository.recordDebt(
            personName = "Carlo",
            direction = DebtDirection.I_OWE,
            principalCentavos = 50_000L,
            dueEpochDay = null,
            note = "Tools",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = dec14Millis,
        )
        val p1Id = debtRepository.recordDebtPayment(
            debtId = debtId,
            amountCentavos = 20_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "First",
            paidAtMillis = dec14Millis,
        )
        val p1TxnId = database.transactionDao().getByDebtPaymentId(p1Id).single().id
        val p1UndoId = requireNotNull(transactionRepository.deleteTransactionWithUndo(p1TxnId).undoSnapshotId)

        // While p1 is deleted, record a 30k payment -> debt is still OPEN (30k/50k paid)
        debtRepository.recordDebtPayment(
            debtId = debtId,
            amountCentavos = 30_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Second",
            paidAtMillis = dec14Millis + 1_000L,
        )
        // Restoring p1 (20k) brings total to 50k -> must compute DebtStatus.SETTLED dynamically!
        transactionRepository.restoreDeletedEntry(p1UndoId)
        assertEquals(com.pitaka.app.domain.model.DebtStatus.SETTLED, database.debtDao().getDebtById(debtId)?.status)

        // Now delete p1 again, pay 25k (Wait: debt was settled with 50k; deleting p1 leaves 30k paid, remaining 20k)
        val p1UndoAgain = requireNotNull(transactionRepository.deleteTransactionWithUndo(p1TxnId).undoSnapshotId)
        debtRepository.recordDebtPayment(
            debtId = debtId,
            amountCentavos = 20_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Replacement final",
            paidAtMillis = dec14Millis + 2_000L,
        )
        // Now debt is already fully paid (50k/50k); undoing p1 must fail with IllegalStateException instead of overpaying
        assertThrows(IllegalStateException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.restoreDeletedEntry(p1UndoAgain)
            }
        }
        assertEquals(50_000L, database.debtDao().getTotalPaidCentavos(debtId))

        // Deleting parent debt before Undo must also fail cleanly with IllegalStateException
        val debt2Id = debtRepository.recordDebt(
            personName = "Dina",
            direction = DebtDirection.I_OWE,
            principalCentavos = 10_000L,
            dueEpochDay = null,
            note = "Coffee",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = dec14Millis,
        )
        val p2Id = debtRepository.recordDebtPayment(
            debtId = debt2Id,
            amountCentavos = 10_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Paid",
            paidAtMillis = dec14Millis,
        )
        val p2TxnId = database.transactionDao().getByDebtPaymentId(p2Id).single().id
        val p2UndoId = requireNotNull(transactionRepository.deleteTransactionWithUndo(p2TxnId).undoSnapshotId)
        debtRepository.deleteDebt(debt2Id)
        assertThrows(IllegalStateException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.restoreDeletedEntry(p2UndoId)
            }
        }
    }

    @Test
    fun restoreDeletedEntry_rejectsDoublePayingAlreadyRepaidBillOrRoutineOccurrence() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 500_000L)

        // 1) Bill occurrence re-paid before Undo
        val billRepository = BillRepository(database)
        billRepository.createBill(
            title = "Water",
            amountCentavos = 50_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            recurrence = com.pitaka.app.domain.model.BillRecurrence.ONE_TIME,
            dueEpochDay = LocalDate.of(2026, 12, 14).toEpochDay(),
        )
        val occId = billRepository.observeBillOccurrences().first().single().occurrence.id
        val firstBillTxn = billRepository.payBillOccurrence(
            occurrenceId = occId,
            actualAmountCentavos = 50_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            paidAtMillis = dec14Millis,
        )
        val billUndoId = requireNotNull(transactionRepository.deleteTransactionWithUndo(firstBillTxn).undoSnapshotId)
        // User pays the bill occurrence again
        billRepository.payBillOccurrence(
            occurrenceId = occId,
            actualAmountCentavos = 50_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            paidAtMillis = dec14Millis + 1_000L,
        )
        assertThrows(IllegalStateException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.restoreDeletedEntry(billUndoId)
            }
        }
        assertEquals(1, database.transactionDao().countByBillOccurrenceId(occId))

        // 2) Routine occurrence re-confirmed before Undo
        val routineRepository = RoutineRepository(database)
        val monday = java.time.ZonedDateTime.of(2026, 12, 14, 8, 0, 0, 0, ZoneOffset.UTC)
        routineRepository.createRoutine(
            title = "Commute",
            direction = com.pitaka.app.domain.model.PlannedFlowDirection.EXPENSE,
            amountCentavos = 2_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            note = "",
            daysOfWeekMask = com.pitaka.app.domain.calculator.RoutineScheduleCalculator.DAYS_EVERY_DAY,
            triggerMinuteOfDay = 7 * 60,
            includeTodayIfPassed = true,
            now = monday,
        )
        val routineOccId = routineRepository.observePendingOccurrences().first().single().occurrence.id
        val firstRoutineTxn = routineRepository.confirmOccurrence(
            occurrenceId = routineOccId,
            actualAmountCentavos = 2_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            nowMillis = monday.toInstant().toEpochMilli(),
            zoneId = ZoneOffset.UTC,
        )
        val routineUndoId = requireNotNull(transactionRepository.deleteTransactionWithUndo(firstRoutineTxn).undoSnapshotId)
        // Re-confirm the routine occurrence
        val secondRoutineTxn = routineRepository.confirmOccurrence(
            occurrenceId = routineOccId,
            actualAmountCentavos = 2_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            nowMillis = monday.toInstant().toEpochMilli() + 1_000L,
            zoneId = ZoneOffset.UTC,
        )
        assertThrows(IllegalStateException::class.java) {
            kotlinx.coroutines.runBlocking {
                transactionRepository.restoreDeletedEntry(routineUndoId)
            }
        }
        assertEquals(secondRoutineTxn, database.routineDao().getOccurrenceById(routineOccId)?.transactionId)
    }

    @Test
    fun savingsAllocationGuard_allowsSpendingFromSavingsWalletWithZeroAllocatedGoals() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        // Savings wallet starts at ₱0 with 0 allocated goals
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 10_000L,
            note = "Emergency snack",
            occurredAtMillis = dec14Millis,
        )

        val savingsWallet = walletRepository.observeWalletBalances().first()
            .first { it.wallet.id == StarterDataSeeder.WALLET_SAVINGS_ID }
        assertEquals(-10_000L, savingsWallet.balanceCentavos)
    }

    @Test
    fun observeLoggedEpochDaysThrough_includesHistoricalDaysAndExcludesFutureDays() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        val today = LocalDate.of(2026, 12, 14)
        val oldDay = today.minusDays(250)
        val futureDay = today.plusDays(1)

        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 1_000L,
            note = "Old",
            occurredAtMillis = oldDay.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 1_000L,
            note = "Today",
            occurredAtMillis = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 1_000L,
            note = "Future",
            occurredAtMillis = futureDay.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )

        val loggedDays = transactionRepository.observeLoggedEpochDaysThrough(
            todayEpochDay = today.toEpochDay(),
            zoneId = ZoneOffset.UTC,
        ).first()

        assertEquals(setOf(oldDay.toEpochDay(), today.toEpochDay()), loggedDays)
    }

    @Test
    fun archiveAndRestoreSingleTransaction_excludesFromBalancesTotalsRecentAndRestoresCleanly() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 100_000L)
        val deletedReceipts = mutableListOf<String>()
        val repo = TransactionRepository(database, onDeleteReceiptFile = { deletedReceipts += it })

        val txId = repo.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 25_000L,
            note = "Ramen",
            occurredAtMillis = dec14Millis,
            receiptFileName = "receipt_ramen.jpg",
        )
        assertEquals(75_000L, database.walletDao().getBalanceCentavos(StarterDataSeeder.WALLET_CASH_ID))

        assertTrue(repo.archiveTransaction(txId))
        // Archiving must not delete receipt files
        assertTrue(deletedReceipts.isEmpty())
        // Excluded from balances, active month list, monthly totals, recent, and logged streak days
        assertEquals(100_000L, database.walletDao().getBalanceCentavos(StarterDataSeeder.WALLET_CASH_ID))
        assertEquals(0, repo.observeTransactionsInMonth(dec2026, ZoneOffset.UTC).first().size)
        assertEquals(0L, repo.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)
        assertEquals(0, repo.observeRecentTransactions(10).first().size)
        assertEquals(
            emptySet<Long>(),
            repo.observeLoggedEpochDaysThrough(LocalDate.of(2026, 12, 14).toEpochDay(), ZoneOffset.UTC).first(),
        )
        // Present in archived stream
        val archived = repo.observeArchivedTransactions().first()
        assertEquals(1, archived.size)
        assertEquals(txId, archived.first().id)

        // Restore brings it back completely
        assertTrue(repo.restoreArchivedTransaction(txId))
        assertEquals(75_000L, database.walletDao().getBalanceCentavos(StarterDataSeeder.WALLET_CASH_ID))
        assertEquals(1, repo.observeTransactionsInMonth(dec2026, ZoneOffset.UTC).first().size)
        assertEquals(25_000L, repo.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)
        assertEquals(1, repo.observeRecentTransactions(10).first().size)
        assertEquals(0, repo.observeArchivedTransactions().first().size)
    }

    @Test
    fun archiveAndRestoreTransferGroup_archivesBothLegsAndFeeAtomically() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 200_000L)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 50_000L)

        val groupId = transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 1_500L,
            note = "Cash out",
            occurredAtMillis = dec14Millis,
        )
        assertEquals(148_500L, database.walletDao().getBalanceCentavos(StarterDataSeeder.WALLET_GCASH_ID))
        assertEquals(100_000L, database.walletDao().getBalanceCentavos(StarterDataSeeder.WALLET_CASH_ID))

        assertTrue(transactionRepository.archiveTransferGroup(groupId))
        assertEquals(200_000L, database.walletDao().getBalanceCentavos(StarterDataSeeder.WALLET_GCASH_ID))
        assertEquals(50_000L, database.walletDao().getBalanceCentavos(StarterDataSeeder.WALLET_CASH_ID))
        assertEquals(0L, transactionRepository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)
        assertEquals(3, transactionRepository.observeArchivedTransactions().first().size)

        assertTrue(transactionRepository.restoreArchivedTransferGroup(groupId))
        assertEquals(148_500L, database.walletDao().getBalanceCentavos(StarterDataSeeder.WALLET_GCASH_ID))
        assertEquals(100_000L, database.walletDao().getBalanceCentavos(StarterDataSeeder.WALLET_CASH_ID))
        assertEquals(1_500L, transactionRepository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)
        assertEquals(0, transactionRepository.observeArchivedTransactions().first().size)
    }

    @Test
    fun archiveTransaction_rejectsLinkedBillUtangRoutineAndAllocatedTransfer() = runTest {
        seedSavingsWithAllocatedGoal(openingCentavos = 100_000L, allocatedCentavos = 50_000L)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 200_000L)
        val billRepository = BillRepository(database)
        val debtRepository = DebtRepository(database)
        val routineRepository = RoutineRepository(database)

        // 1. Paid bill transaction
        billRepository.createBill(
            title = "Internet",
            amountCentavos = 150_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
            recurrence = com.pitaka.app.domain.model.BillRecurrence.ONE_TIME,
            dueEpochDay = LocalDate.of(2026, 12, 14).toEpochDay(),
        )
        val billOccId = billRepository.observeBillOccurrences().first().single().occurrence.id
        val billTxId = billRepository.payBillOccurrence(
            occurrenceId = billOccId,
            actualAmountCentavos = 150_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            paidAtMillis = dec14Millis,
        )
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { transactionRepository.archiveTransaction(billTxId) }
        }
        assertEquals(false, database.transactionDao().getById(billTxId)!!.isArchived)

        // 2. Utang origin & payment transactions
        val debtId = debtRepository.recordDebt(
            personName = "Marco",
            direction = DebtDirection.OWED_TO_ME,
            principalCentavos = 30_000L,
            dueEpochDay = null,
            note = "Dinner",
            updateWalletBalance = true,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            occurredAtMillis = dec14Millis,
        )
        val debtOriginTxId = database.debtDao().getDebtById(debtId)!!.originTransactionId!!
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { transactionRepository.archiveTransaction(debtOriginTxId) }
        }
        val paymentId = debtRepository.recordDebtPayment(
            debtId = debtId,
            amountCentavos = 10_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Partial",
            paidAtMillis = dec14Millis + 1_000L,
        )
        val paymentTxId = database.transactionDao().getByDebtPaymentId(paymentId).first().id
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { transactionRepository.archiveTransaction(paymentTxId) }
        }

        // 3. Routine occurrence transaction
        val monday = java.time.ZonedDateTime.of(2026, 12, 14, 8, 0, 0, 0, ZoneOffset.UTC)
        routineRepository.createRoutine(
            title = "Commute",
            direction = com.pitaka.app.domain.model.PlannedFlowDirection.EXPENSE,
            amountCentavos = 2_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Jeep",
            daysOfWeekMask = com.pitaka.app.domain.calculator.RoutineScheduleCalculator.DAYS_EVERY_DAY,
            triggerMinuteOfDay = 7 * 60,
            includeTodayIfPassed = true,
            now = monday,
        )
        val routineOccId = routineRepository.observePendingOccurrences().first().single().occurrence.id
        val routineTxId = routineRepository.confirmOccurrence(
            occurrenceId = routineOccId,
            actualAmountCentavos = 2_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            nowMillis = dec14Millis + 2_000L,
            zoneId = ZoneOffset.UTC,
        )
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { transactionRepository.archiveTransaction(routineTxId) }
        }

        // 4. Transfer linked to savings goal allocation
        val allocatedTransferGroupId = transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_CASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 20_000L,
            feeCentavos = 0L,
            note = "Top up laptop",
            occurredAtMillis = dec14Millis + 3_000L,
            targetGoalId = "goal_laptop",
        )
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { transactionRepository.archiveTransferGroup(allocatedTransferGroupId) }
        }
    }

    @Test
    fun archiveAndRestore_enforcesSavingsAllocationGuard() = runTest {
        // Savings wallet starts at ₱500, plus ₱500 income = ₱1,000 balance, ₱800 allocated to Laptop
        seedSavingsWithAllocatedGoal(openingCentavos = 50_000L, allocatedCentavos = 50_000L)
        val savingsIncomeId = transactionRepository.recordIncome(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            categoryId = StarterDataSeeder.CAT_INCOME_GIFT_ID,
            amountCentavos = 50_000L,
            note = "Bonus",
            occurredAtMillis = dec14Millis,
        )
        savingsRepository.allocateWithinSavings(
            goalId = "goal_laptop",
            amountCentavos = 30_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Allocate bonus",
            occurredAtMillis = dec14Millis + 1_000L,
        )
        // Archiving ₱500 income would drop Savings balance to ₱500 < ₱800 allocated -> rejected
        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking { transactionRepository.archiveTransaction(savingsIncomeId) }
        }
        assertEquals(false, database.transactionDao().getById(savingsIncomeId)!!.isArchived)

        // Now record a ₱200 expense from Savings (balance ₱1,000 -> ₱800), archive it (balance ₱1,000),
        // allocate the extra ₱200 (allocated ₱1,000), then try to restore the ₱200 expense -> rejected
        val savingsExpenseId = transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_OTHER_ID,
            amountCentavos = 20_000L,
            note = "Small withdrawal",
            occurredAtMillis = dec14Millis + 2_000L,
        )
        assertTrue(transactionRepository.archiveTransaction(savingsExpenseId))
        savingsRepository.allocateWithinSavings(
            goalId = "goal_laptop",
            amountCentavos = 20_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Use full balance",
            occurredAtMillis = dec14Millis + 3_000L,
        )
        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking { transactionRepository.restoreArchivedTransaction(savingsExpenseId) }
        }
        assertEquals(true, database.transactionDao().getById(savingsExpenseId)!!.isArchived)
    }

    @Test
    fun permanentlyDeleteArchivedTransactionAndAll_deletesOnlyArchivedRowsAndReceiptsWithoutUndo() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        val deletedReceipts = mutableListOf<String>()
        val repo = TransactionRepository(database, onDeleteReceiptFile = { deletedReceipts += it })

        val activeId = repo.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 10_000L,
            note = "Active meal",
            occurredAtMillis = dec14Millis,
            receiptFileName = "active_receipt.jpg",
        )
        val archivedSingleId = repo.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 15_000L,
            note = "Archived meal",
            occurredAtMillis = dec14Millis + 1_000L,
            receiptFileName = "archived_receipt.jpg",
        )
        val archivedSingle2Id = repo.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            amountCentavos = 5_000L,
            note = "Archived fare",
            occurredAtMillis = dec14Millis + 2_000L,
            receiptFileName = "archived_fare.jpg",
        )
        val archivedGroupId = repo.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 30_000L,
            feeCentavos = 1_500L,
            note = "Archived transfer",
            occurredAtMillis = dec14Millis + 3_000L,
        )

        // Permanently deleting an active transaction must refuse and leave it untouched
        assertEquals(false, repo.permanentlyDeleteArchivedTransaction(activeId))
        assertTrue(database.transactionDao().getById(activeId) != null)
        assertTrue(deletedReceipts.isEmpty())

        // Archive single + transfer + single2
        assertTrue(repo.archiveTransaction(archivedSingleId))
        assertTrue(repo.archiveTransaction(archivedSingle2Id))
        assertTrue(repo.archiveTransferGroup(archivedGroupId))

        // Permanently delete single archived entry -> removes row + its receipt only
        assertTrue(repo.permanentlyDeleteArchivedTransaction(archivedSingleId))
        assertEquals(null, database.transactionDao().getById(archivedSingleId))
        assertEquals(listOf("archived_receipt.jpg"), deletedReceipts)

        // Permanently delete all remaining archived entries -> counts 1 single + 1 transfer = 2 entries
        val deletedEntryCount = repo.permanentlyDeleteAllArchived()
        assertEquals(2, deletedEntryCount)
        assertEquals(0, repo.observeArchivedTransactions().first().size)
        assertEquals(listOf("archived_receipt.jpg", "archived_fare.jpg"), deletedReceipts)
        // Active transaction and its receipt remain intact
        assertTrue(database.transactionDao().getById(activeId) != null)
        assertEquals(1, repo.observeAllTransactions().first().size)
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
