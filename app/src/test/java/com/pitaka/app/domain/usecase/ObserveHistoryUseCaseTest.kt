package com.pitaka.app.domain.usecase

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryFilter
import com.pitaka.app.domain.model.HistoryTypeFilter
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
class ObserveHistoryUseCaseTest {

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var observeHistory: ObserveHistoryUseCase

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
        walletRepository = WalletRepository(database)
        transactionRepository = TransactionRepository(database)
        observeHistory = ObserveHistoryUseCase(transactionRepository)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun observeHistory_collapsesTransfersAndFiltersBySearchTypeWalletCategoryAndMonth() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 200_000L)

        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 12_500L,
            note = "Milk tea",
            occurredAtMillis = utcMillis(2026, 12, 14),
        )
        transactionRepository.recordIncome(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_INCOME_ALLOWANCE_ID,
            amountCentavos = 150_000L,
            note = "Weekly baon",
            occurredAtMillis = utcMillis(2026, 12, 10),
        )
        transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 1_500L,
            note = "ATM withdraw",
            occurredAtMillis = utcMillis(2026, 12, 12),
        )
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 9_000L,
            note = "Nov dinner",
            occurredAtMillis = utcMillis(2026, 11, 20),
        )

        val decAll = observeHistory(dec2026, HistoryFilter(), ZoneOffset.UTC).first()
        assertEquals(3, decAll.size)
        val transferItem = decAll.filterIsInstance<HistoryEntry.Transfer>().single()
        assertEquals(50_000L, transferItem.amountCentavos)
        assertEquals(1_500L, transferItem.feeCentavos)
        assertEquals("GCash", transferItem.fromWalletName)
        assertEquals("Cash", transferItem.toWalletName)

        val milkSearch = observeHistory(dec2026, HistoryFilter(query = "milk"), ZoneOffset.UTC).first()
        assertEquals(1, milkSearch.size)
        assertTrue(milkSearch.single() is HistoryEntry.Single)
        assertEquals("Milk tea", (milkSearch.single() as HistoryEntry.Single).note)

        val decExpenses = observeHistory(dec2026, HistoryFilter(type = HistoryTypeFilter.EXPENSES), ZoneOffset.UTC).first()
        assertEquals(2, decExpenses.size)

        val decFood = observeHistory(dec2026, HistoryFilter(categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID), ZoneOffset.UTC).first()
        assertEquals(1, decFood.size)

        val novAll = observeHistory(nov2026, HistoryFilter(), ZoneOffset.UTC).first()
        assertEquals(1, novAll.size)
    }
}
