package com.pitaka.app.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.model.GoalAllocationDirection
import com.pitaka.app.domain.HistoryEntry
import com.pitaka.app.domain.HistoryFilter
import com.pitaka.app.domain.HistoryTypeFilter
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
class HistoryRepositoryTest {

    private lateinit var database: PitakaDatabase
    private lateinit var repository: LedgerRepository

    private val dec2026 = YearMonth.of(2026, 12)
    private val nov2026 = YearMonth.of(2026, 11)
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
    fun updateTransaction_editsAmountCategoryWalletNoteAndDate_andRecomputesBalancesAndSummary() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        val expenseId = repository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 8_500L,
            note = "Lunch",
            occurredAtMillis = utcMillis(2026, 12, 10),
        )

        repository.updateTransaction(
            transactionId = expenseId,
            amountCentavos = 12_000L,
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            note = "Bus ticket",
            occurredAtMillis = utcMillis(2026, 12, 12),
        )

        val wallets = repository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(0L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)
        assertEquals(-12_000L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)

        val summary = repository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first()
        assertEquals(12_000L, summary.expenseCentavos)
        assertEquals(1, summary.expensesByCategory.size)
        assertEquals("Fare & transport", summary.expensesByCategory.single().categoryName)
        assertEquals(12_000L, summary.expensesByCategory.single().totalCentavos)
    }

    @Test
    fun updateTransaction_blocksMovingOrReducingSavingsIncomeBelowAllocatedGoals() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        val incomeId = repository.recordIncome(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            categoryId = StarterDataSeeder.CAT_INCOME_GIFT_ID,
            amountCentavos = 100_000L,
            note = "Gift",
            occurredAtMillis = utcMillis(2026, 12, 5),
        )
        val goalId = repository.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "Laptop",
            targetCentavos = 200_000L,
            deadlineEpochDay = null,
        )
        repository.allocateWithinSavings(
            goalId = goalId,
            amountCentavos = 80_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Earmark",
            occurredAtMillis = utcMillis(2026, 12, 6),
        )

        // Moving income out of Savings drops Savings to 0 < 80,000
        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.updateTransaction(
                    transactionId = incomeId,
                    amountCentavos = 100_000L,
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    categoryId = StarterDataSeeder.CAT_INCOME_GIFT_ID,
                    note = "Moved",
                    occurredAtMillis = utcMillis(2026, 12, 5),
                )
            }
        }

        // Reducing income on Savings to 60,000 < 80,000
        assertThrows(SavingsGoalOverAllocatedException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.updateTransaction(
                    transactionId = incomeId,
                    amountCentavos = 60_000L,
                    walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    categoryId = StarterDataSeeder.CAT_INCOME_GIFT_ID,
                    note = "Lowered",
                    occurredAtMillis = utcMillis(2026, 12, 5),
                )
            }
        }

        val breakdown = repository.observeSavingsBreakdown().first().single()
        assertEquals(100_000L, breakdown.walletBalanceCentavos)
        assertEquals(80_000L, breakdown.goals.single().allocatedCentavos)
    }

    @Test
    fun updateTransferGroup_updatesAmountFeeAndNoteAtomically_andRemovesFeeWhenZero() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        repository.updateWalletOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 200_000L)

        val groupId = repository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 0L,
            note = "Cash out",
            occurredAtMillis = utcMillis(2026, 12, 10),
        )

        // Increase principal to 60,000 and add 1,500 fee
        repository.updateTransferGroup(
            transferGroupId = groupId,
            amountCentavos = 60_000L,
            feeCentavos = 1_500L,
            note = "Cash out with fee",
            occurredAtMillis = utcMillis(2026, 12, 11),
        )

        var wallets = repository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(138_500L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        assertEquals(60_000L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)
        assertEquals(1_500L, repository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)

        // Update principal to 40,000 and remove fee back to 0
        repository.updateTransferGroup(
            transferGroupId = groupId,
            amountCentavos = 40_000L,
            feeCentavos = 0L,
            note = "No fee transfer",
            occurredAtMillis = utcMillis(2026, 12, 11),
        )

        wallets = repository.observeWalletBalances().first().associateBy { it.wallet.id }
        assertEquals(160_000L, wallets.getValue(StarterDataSeeder.WALLET_GCASH_ID).balanceCentavos)
        assertEquals(40_000L, wallets.getValue(StarterDataSeeder.WALLET_CASH_ID).balanceCentavos)
        assertEquals(0L, repository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)
        assertEquals(2, database.transactionDao().getByTransferGroup(groupId).size)
    }

    @Test
    fun observeHistory_collapsesTransfersAndFiltersBySearchTypeWalletCategoryAndMonth() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        repository.updateWalletOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 200_000L)

        repository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 12_500L,
            note = "Milk tea",
            occurredAtMillis = utcMillis(2026, 12, 14),
        )
        repository.recordIncome(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_INCOME_ALLOWANCE_ID,
            amountCentavos = 150_000L,
            note = "Weekly baon",
            occurredAtMillis = utcMillis(2026, 12, 10),
        )
        repository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 1_500L,
            note = "ATM withdraw",
            occurredAtMillis = utcMillis(2026, 12, 12),
        )
        repository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 9_000L,
            note = "Nov dinner",
            occurredAtMillis = utcMillis(2026, 11, 20),
        )

        // Full Dec history: 3 items (Expense, Collapsed Transfer with fee, Income)
        val decAll = repository.observeHistoryEntries(
            yearMonth = dec2026,
            filter = HistoryFilter(),
            zoneId = ZoneOffset.UTC,
        ).first()
        assertEquals(3, decAll.size)
        val transferItem = decAll.filterIsInstance<HistoryEntry.Transfer>().single()
        assertEquals(50_000L, transferItem.amountCentavos)
        assertEquals(1_500L, transferItem.feeCentavos)
        assertEquals("GCash", transferItem.fromWalletName)
        assertEquals("Cash", transferItem.toWalletName)

        // Search by note
        val milkSearch = repository.observeHistoryEntries(
            yearMonth = dec2026,
            filter = HistoryFilter(query = "milk"),
            zoneId = ZoneOffset.UTC,
        ).first()
        assertEquals(1, milkSearch.size)
        assertTrue(milkSearch.single() is HistoryEntry.Single)
        assertEquals("Milk tea", (milkSearch.single() as HistoryEntry.Single).note)

        // Filter by EXPENSE includes both Food and the Transfer fee (₱15)
        val decExpenses = repository.observeHistoryEntries(
            yearMonth = dec2026,
            filter = HistoryFilter(type = HistoryTypeFilter.EXPENSES),
            zoneId = ZoneOffset.UTC,
        ).first()
        assertEquals(2, decExpenses.size)

        // Filter by category Food
        val decFood = repository.observeHistoryEntries(
            yearMonth = dec2026,
            filter = HistoryFilter(categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID),
            zoneId = ZoneOffset.UTC,
        ).first()
        assertEquals(1, decFood.size)

        // Switching to Nov shows only the Nov entry
        val novAll = repository.observeHistoryEntries(
            yearMonth = nov2026,
            filter = HistoryFilter(),
            zoneId = ZoneOffset.UTC,
        ).first()
        assertEquals(1, novAll.size)
    }
}
