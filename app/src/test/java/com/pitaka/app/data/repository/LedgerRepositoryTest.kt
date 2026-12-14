package com.pitaka.app.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.entity.BillOccurrenceEntity
import com.pitaka.app.data.local.entity.BillRuleEntity
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.data.local.model.BillOccurrenceStatus
import com.pitaka.app.data.local.model.BillRecurrence
import com.pitaka.app.data.local.model.DebtDirection
import com.pitaka.app.data.local.model.DebtStatus
import com.pitaka.app.data.local.model.GoalAllocationDirection
import com.pitaka.app.data.local.model.WalletKind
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
class LedgerRepositoryTest {

    private lateinit var database: PitakaDatabase
    private lateinit var repository: LedgerRepository

    private val dec2026 = YearMonth.of(2026, 12)
    private val dec14Millis = LocalDate.of(2026, 12, 14)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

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

        val overview = repository.observeLedgerOverview(dec2026).first()
        assertEquals(600_000L, overview.totalMoneyCentavos)
        assertEquals(100_000L, overview.everydayTotalCentavos)
        assertEquals(500_000L, overview.totalSavingsCentavos)
        assertEquals(0L, overview.monthlySummary.incomeCentavos)
        assertEquals(0L, overview.monthlySummary.expenseCentavos)
    }

    @Test
    fun expenseAndIncome_updateBalancesAndMonthlySummaryAccurately() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        repository.recordIncome(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_INCOME_ALLOWANCE_ID,
            amountCentavos = 200_000L,
            note = "Weekly allowance",
            occurredAtMillis = dec14Millis,
        )
        repository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 8_500L,
            note = "Lunch",
            occurredAtMillis = dec14Millis,
        )

        val wallets = repository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(200_000L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        assertEquals(-8_500L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)

        val summary = repository.observeMonthlySummary(dec2026).first()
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

        repository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 1_500L,
            note = "Cash out",
            occurredAtMillis = dec14Millis,
        )

        val wallets = repository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(148_500L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        assertEquals(50_000L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)

        val overview = repository.observeLedgerOverview(dec2026).first()
        assertEquals(198_500L, overview.totalMoneyCentavos)
        assertEquals(0L, overview.monthlySummary.incomeCentavos)
        assertEquals(1_500L, overview.monthlySummary.expenseCentavos)
        assertEquals("Transfer fees", overview.monthlySummary.expensesByCategory.single().categoryName)
    }

    @Test
    fun transferIntoAndOutOfSavings_neverCountsAsExpenseOrIncome() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 300_000L)

        repository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 100_000L,
            feeCentavos = 0L,
            note = "Monthly ipon",
            occurredAtMillis = dec14Millis,
        )
        repository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 40_000L,
            feeCentavos = 0L,
            note = "Book purchase withdraw",
            occurredAtMillis = dec14Millis,
        )

        val overview = repository.observeLedgerOverview(dec2026).first()
        assertEquals(300_000L, overview.totalMoneyCentavos)
        assertEquals(60_000L, overview.totalSavingsCentavos)
        assertEquals(240_000L, overview.everydayTotalCentavos)
        assertEquals(0L, overview.monthlySummary.incomeCentavos)
        assertEquals(0L, overview.monthlySummary.expenseCentavos)
    }

    @Test
    fun multipleSavingsGoalsInOneAccount_neverDoubleCountWalletOrTotalSavings() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 1_000_000L)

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

        repository.allocateWithinSavings(
            goalId = "goal_laptop",
            amountCentavos = 400_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Initial earmark",
            occurredAtMillis = dec14Millis,
        )
        repository.allocateWithinSavings(
            goalId = "goal_emergency",
            amountCentavos = 300_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Initial earmark",
            occurredAtMillis = dec14Millis,
        )

        val overview = repository.observeLedgerOverview(dec2026).first()
        assertEquals(1_000_000L, overview.totalSavingsCentavos)
        assertEquals(1_000_000L, overview.totalMoneyCentavos)

        val breakdown = repository.observeSavingsBreakdown().first().single()
        assertEquals(1_000_000L, breakdown.walletBalanceCentavos)
        assertEquals(300_000L, breakdown.unallocatedCentavos)
        assertEquals(400_000L, breakdown.goals.first { it.goal.id == "goal_laptop" }.allocatedCentavos)
        assertEquals(300_000L, breakdown.goals.first { it.goal.id == "goal_emergency" }.allocatedCentavos)

        // Allocating more than the remaining 300,000 unallocated must be rejected
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.allocateWithinSavings(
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

        val transferGroupId = repository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 100_000L,
            feeCentavos = 1_500L,
            note = "Laptop deposit",
            occurredAtMillis = dec14Millis,
            targetGoalId = "goal_laptop",
        )

        val breakdown = repository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(100_000L, breakdown.goals.single().allocatedCentavos)
        assertEquals(0L, breakdown.unallocatedCentavos)
        assertEquals(1_500L, repository.observeMonthlySummary(dec2026).first().expenseCentavos)

        // Deleting any transaction in the group deletes all legs + fee + goal allocation
        val groupTxns = database.transactionDao().getByTransferGroup(transferGroupId)
        assertEquals(3, groupTxns.size)
        repository.deleteTransaction(groupTxns.first().id)

        val afterDeleteBreakdown = repository.observeSavingsBreakdown().first().single()
        assertEquals(0L, afterDeleteBreakdown.walletBalanceCentavos)
        assertEquals(0L, afterDeleteBreakdown.goals.single().allocatedCentavos)
        val afterDeleteOverview = repository.observeLedgerOverview(dec2026).first()
        assertEquals(200_000L, afterDeleteOverview.totalMoneyCentavos)
        assertEquals(0L, afterDeleteOverview.monthlySummary.expenseCentavos)
    }

    @Test
    fun preExistingUtang_doesNotChangeWalletBalancesOrMonthlyIncomeExpenses() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 100_000L)

        repository.recordDebt(
            personName = "Ana Santos",
            direction = DebtDirection.I_OWE,
            principalCentavos = 40_000L,
            dueEpochDay = LocalDate.of(2026, 12, 20).toEpochDay(),
            note = "Pre-existing utang",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = dec14Millis,
        )
        repository.recordDebt(
            personName = "Marco Cruz",
            direction = DebtDirection.OWED_TO_ME,
            principalCentavos = 65_000L,
            dueEpochDay = null,
            note = "Old lunch split",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = dec14Millis,
        )

        val overview = repository.observeLedgerOverview(dec2026).first()
        assertEquals(100_000L, overview.totalMoneyCentavos)
        assertEquals(0L, overview.monthlySummary.incomeCentavos)
        assertEquals(0L, overview.monthlySummary.expenseCentavos)

        val debts = repository.observeDebtsWithBalances().first().associateBy { it.personName }
        assertEquals(40_000L, debts.getValue("Ana Santos").remainingCentavos)
        assertEquals(65_000L, debts.getValue("Marco Cruz").remainingCentavos)
    }

    @Test
    fun borrowingLendingAndPartialRepayments_updateBalances_neverCountAsIncomeOrExpense() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 100_000L)

        val owedDebtId = repository.recordDebt(
            personName = "Ana Santos",
            direction = DebtDirection.I_OWE,
            principalCentavos = 50_000L,
            dueEpochDay = LocalDate.of(2026, 12, 20).toEpochDay(),
            note = "Borrowed for prints",
            updateWalletBalance = true,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            occurredAtMillis = dec14Millis,
        )
        val lentDebtId = repository.recordDebt(
            personName = "Marco Cruz",
            direction = DebtDirection.OWED_TO_ME,
            principalCentavos = 30_000L,
            dueEpochDay = null,
            note = "Lent cash",
            updateWalletBalance = true,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            occurredAtMillis = dec14Millis,
        )

        repository.recordDebtPayment(
            debtId = owedDebtId,
            amountCentavos = 20_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "First partial",
            paidAtMillis = dec14Millis,
        )
        repository.recordDebtPayment(
            debtId = lentDebtId,
            amountCentavos = 15_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            note = "Marco partial",
            paidAtMillis = dec14Millis,
        )

        val wallets = repository.observeWalletBalances().first().associateBy { it.wallet.id }
        // GCash: 0 + 50,000 borrowed + 15,000 collected = 65,000
        assertEquals(65_000L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        // Cash: 100,000 - 30,000 lent - 20,000 repaid = 50,000
        assertEquals(50_000L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)

        val summary = repository.observeMonthlySummary(dec2026).first()
        assertEquals(0L, summary.incomeCentavos)
        assertEquals(0L, summary.expenseCentavos)

        // Overpayment must fail
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.recordDebtPayment(
                    debtId = owedDebtId,
                    amountCentavos = 35_000L,
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    note = "Too much",
                    paidAtMillis = dec14Millis,
                )
            }
        }

        // Exact final payment settles the debt
        val finalPaymentId = repository.recordDebtPayment(
            debtId = owedDebtId,
            amountCentavos = 30_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Final payment",
            paidAtMillis = dec14Millis,
        )
        val settledDebt = repository.observeDebtsWithBalances().first().first { it.debt.id == owedDebtId }
        assertEquals(0L, settledDebt.remainingCentavos)
        assertEquals(DebtStatus.SETTLED, settledDebt.debt.status)

        // Deleting final payment reopens the debt and restores Cash balance
        repository.deleteDebtPayment(finalPaymentId)
        val reopenedDebt = repository.observeDebtsWithBalances().first().first { it.debt.id == owedDebtId }
        assertEquals(30_000L, reopenedDebt.remainingCentavos)
        assertEquals(DebtStatus.OPEN, reopenedDebt.debt.status)
        val cashAfterDelete = repository.observeWalletBalances().first()
            .first { it.wallet.id == StarterDataSeeder.WALLET_CASH_ID }.balanceCentavos
        assertEquals(50_000L, cashAfterDelete)
    }

    @Test
    fun payingBillOccurrence_recordsSingleExpenseAndMarksPaid() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 200_000L)

        database.billDao().insertRule(
            BillRuleEntity(
                id = "bill_internet",
                title = "Internet",
                defaultAmountCentavos = 129_900L,
                categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
                defaultWalletId = StarterDataSeeder.WALLET_GCASH_ID,
                recurrence = BillRecurrence.MONTHLY,
                dayOfMonth = 18,
                secondDayOfMonth = null,
                remindDaysBefore = 2,
                isActive = true,
            ),
        )
        database.billDao().insertOccurrence(
            BillOccurrenceEntity(
                id = "occ_dec",
                billRuleId = "bill_internet",
                dueEpochDay = LocalDate.of(2026, 12, 18).toEpochDay(),
                expectedAmountCentavos = 129_900L,
                status = BillOccurrenceStatus.UNPAID,
                paidAmountCentavos = null,
                paidAtMillis = null,
            ),
        )

        repository.payBillOccurrence(
            occurrenceId = "occ_dec",
            actualAmountCentavos = 135_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            paidAtMillis = dec14Millis,
        )

        val occ = database.billDao().getOccurrenceById("occ_dec")!!
        assertEquals(BillOccurrenceStatus.PAID, occ.status)
        assertEquals(135_000L, occ.paidAmountCentavos)

        val gcash = repository.observeWalletBalances().first()
            .first { it.wallet.id == StarterDataSeeder.WALLET_GCASH_ID }.balanceCentavos
        assertEquals(65_000L, gcash)
        assertEquals(135_000L, repository.observeMonthlySummary(dec2026).first().expenseCentavos)
    }

    @Test
    fun balanceAdjustment_fixesWalletRealityWithoutPollutingIncomeOrExpense() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 100_000L)

        repository.recordBalanceAdjustment(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            actualBalanceCentavos = 96_000L,
            note = "Wallet count check",
            occurredAtMillis = dec14Millis,
        )

        val cash = repository.observeWalletBalances().first()
            .first { it.wallet.id == StarterDataSeeder.WALLET_CASH_ID }.balanceCentavos
        assertEquals(96_000L, cash)
        val summary = repository.observeMonthlySummary(dec2026).first()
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
    fun payingPreExistingUtang_changesWalletBalance_withoutCountingAsIncomeOrExpense() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 100_000L)
        database.walletDao().updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 50_000L)

        val preExistingOwed = repository.recordDebt(
            personName = "Ana Santos",
            direction = DebtDirection.I_OWE,
            principalCentavos = 40_000L,
            dueEpochDay = LocalDate.of(2026, 12, 20).toEpochDay(),
            note = "Existed before install",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = dec14Millis,
        )
        val preExistingOwedToMe = repository.recordDebt(
            personName = "Marco Cruz",
            direction = DebtDirection.OWED_TO_ME,
            principalCentavos = 30_000L,
            dueEpochDay = null,
            note = "Existed before install",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = dec14Millis,
        )

        repository.recordDebtPayment(
            debtId = preExistingOwed,
            amountCentavos = 25_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            note = "Partial payback",
            paidAtMillis = dec14Millis,
        )
        repository.recordDebtPayment(
            debtId = preExistingOwedToMe,
            amountCentavos = 30_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            note = "Collected in full",
            paidAtMillis = dec14Millis,
        )

        val wallets = repository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(75_000L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)
        assertEquals(80_000L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)

        val summary = repository.observeMonthlySummary(dec2026).first()
        assertEquals(0L, summary.incomeCentavos)
        assertEquals(0L, summary.expenseCentavos)
    }

    @Test
    fun savingsGoalGuard_blocksExpenseDroppingBelowAllocatedGoals_withoutReducingGoal() = runTest {
        seedSavingsWithAllocatedGoal(openingCentavos = 100_000L, allocatedCentavos = 80_000L)

        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.recordExpense(
                    walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                    amountCentavos = 30_000L,
                    note = "Direct spend from savings",
                    occurredAtMillis = dec14Millis,
                )
            }
        }

        val breakdown = repository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(80_000L, breakdown.goals.single().allocatedCentavos)
    }

    @Test
    fun savingsGoalGuard_blocksTransferAndFeeDroppingBelowAllocatedGoals_withoutReducingGoal() = runTest {
        seedSavingsWithAllocatedGoal(openingCentavos = 100_000L, allocatedCentavos = 80_000L)

        // Unallocated is 20,000; transferring 19,500 + 1,500 fee = 21,000 exceeds unallocated
        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.recordTransfer(
                    fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    toWalletId = StarterDataSeeder.WALLET_CASH_ID,
                    amountCentavos = 19_500L,
                    feeCentavos = 1_500L,
                    note = "Transfer + fee",
                    occurredAtMillis = dec14Millis,
                )
            }
        }

        // Even withdrawing from a specific goal must block if the fee pushes total below remaining goals
        repository.allocateWithinSavings(
            goalId = "goal_laptop",
            amountCentavos = 20_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Now fully allocated 100,000",
            occurredAtMillis = dec14Millis,
        )
        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.recordTransfer(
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

        val breakdown = repository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(100_000L, breakdown.goals.single().allocatedCentavos)
    }

    @Test
    fun savingsGoalGuard_blocksUnallocatedWithdrawalExceedingUnallocatedBalance() = runTest {
        seedSavingsWithAllocatedGoal(openingCentavos = 100_000L, allocatedCentavos = 80_000L)

        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.recordTransfer(
                    fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    toWalletId = StarterDataSeeder.WALLET_CASH_ID,
                    amountCentavos = 25_000L,
                    feeCentavos = 0L,
                    note = "Withdrawal without choosing goal",
                    occurredAtMillis = dec14Millis,
                )
            }
        }

        val breakdown = repository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(80_000L, breakdown.goals.single().allocatedCentavos)
    }

    @Test
    fun savingsGoalGuard_blocksBalanceAdjustmentLoweringBelowAllocatedGoals() = runTest {
        seedSavingsWithAllocatedGoal(openingCentavos = 100_000L, allocatedCentavos = 80_000L)

        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.recordBalanceAdjustment(
                    walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    actualBalanceCentavos = 70_000L,
                    note = "Reconcile down",
                    occurredAtMillis = dec14Millis,
                )
            }
        }

        val breakdown = repository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(80_000L, breakdown.goals.single().allocatedCentavos)
    }

    @Test
    fun savingsGoalGuard_blocksEditingOrDeletingOldIncomeBelowAllocatedGoals() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        val incomeId = repository.recordIncome(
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
        repository.allocateWithinSavings(
            goalId = "goal_laptop",
            amountCentavos = 80_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Allocate gift",
            occurredAtMillis = dec14Millis,
        )

        // Deleting old income would drop Savings to 0 < 80,000
        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.deleteTransaction(incomeId)
            }
        }

        // Editing old income down to 50,000 would drop Savings to 50,000 < 80,000
        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.updateTransactionAmount(incomeId, 50_000L)
            }
        }

        val breakdown = repository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(80_000L, breakdown.goals.single().allocatedCentavos)
    }

    @Test
    fun savingsGoalGuard_blocksLoweringOpeningBalanceBelowAllocatedGoals() = runTest {
        seedSavingsWithAllocatedGoal(openingCentavos = 100_000L, allocatedCentavos = 80_000L)

        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.updateWalletOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 60_000L)
            }
        }

        val breakdown = repository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(80_000L, breakdown.goals.single().allocatedCentavos)
    }

    @Test
    fun observeCategories_ordersMostUsedCategoriesFirst_withSortOrderTieBreaker() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        // Log 3 Fare & transport expenses and 1 Load & data expense; 0 Food expenses
        repeat(3) {
            repository.recordExpense(
                walletId = StarterDataSeeder.WALLET_CASH_ID,
                categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
                amountCentavos = 1_500L,
                note = "Jeepney",
                occurredAtMillis = dec14Millis,
            )
        }
        repository.recordExpense(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_LOAD_ID,
            amountCentavos = 9_900L,
            note = "Promo",
            occurredAtMillis = dec14Millis,
        )

        val orderedIds = repository.observeCategories(com.pitaka.app.data.local.model.CategoryDirection.EXPENSE)
            .first()
            .filterNot { it.isSystem }
            .map { it.id }

        assertEquals(StarterDataSeeder.CAT_EXPENSE_FARE_ID, orderedIds[0])
        assertEquals(StarterDataSeeder.CAT_EXPENSE_LOAD_ID, orderedIds[1])
        // Tie-breaker among unused categories preserves original sortOrder (Food before School)
        assertEquals(StarterDataSeeder.CAT_EXPENSE_FOOD_ID, orderedIds[2])
        assertEquals(StarterDataSeeder.CAT_EXPENSE_SCHOOL_ID, orderedIds[3])
    }

    private suspend fun seedSavingsWithAllocatedGoal(
        openingCentavos: Long,
        allocatedCentavos: Long,
    ) {
        StarterDataSeeder.seedIfNeeded(database)
        repository.updateWalletOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, openingCentavos)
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
        repository.allocateWithinSavings(
            goalId = "goal_laptop",
            amountCentavos = allocatedCentavos,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Seed goal",
            occurredAtMillis = dec14Millis,
        )
    }
}
