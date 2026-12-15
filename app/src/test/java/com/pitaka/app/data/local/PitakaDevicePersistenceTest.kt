package com.pitaka.app.data.local

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.usecase.ObserveHomeOverviewUseCase
import com.pitaka.app.domain.usecase.ObserveSavingsOverviewUseCase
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

/**
 * Verifies real file-backed on-device persistence: closing and reopening the SQLite database file
 * and preferences preserves all wallets, transactions, transfers, savings goals, and settings.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PitakaDevicePersistenceTest {

    private lateinit var context: Context
    private val testDbName = "pitaka_device_persist_test.db"
    private val dec2026 = YearMonth.of(2026, 12)
    private val dec14Millis = LocalDate.of(2026, 12, 14)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(testDbName)
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        context.deleteDatabase(testDbName)
    }

    @Test
    fun ledgerAndPreferences_surviveDatabaseCloseAndReopenOnDeviceStorage() = runTest {
        // Session 1: write real records to disk-backed SQLite file + SharedPreferences
        val dbSession1 = Room.databaseBuilder(context, PitakaDatabase::class.java, testDbName)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .allowMainThreadQueries()
            .addMigrations(*PitakaMigrations.ALL)
            .build()
        val walletRepo1 = WalletRepository(dbSession1)
        val txnRepo1 = TransactionRepository(dbSession1)
        val savingsRepo1 = SavingsRepository(dbSession1)
        val prefs1 = PitakaPreferences(context)

        StarterDataSeeder.seedIfNeeded(dbSession1)
        walletRepo1.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 150_000L)
        walletRepo1.updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 500_000L)
        txnRepo1.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 12_500L,
            note = "Persisted lunch",
            occurredAtMillis = dec14Millis,
        )
        val goalId = savingsRepo1.createSavingsGoal(
            walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            name = "New Laptop",
            targetCentavos = 2_000_000L,
            deadlineEpochDay = null,
        )
        savingsRepo1.allocateWithinSavings(
            goalId = goalId,
            amountCentavos = 250_000L,
            direction = GoalAllocationDirection.ALLOCATE,
            note = "Persisted earmark",
            occurredAtMillis = dec14Millis,
        )
        prefs1.setThemeMode(ThemeMode.DARK)
        prefs1.setLastUsedWalletId(StarterDataSeeder.WALLET_CASH_ID)

        // Simulate app process termination: close SQLite database cleanly
        dbSession1.close()
        assertTrue(context.getDatabasePath(testDbName).exists())

        // Session 2: reopen the exact same database file and preferences from device storage
        val dbSession2 = Room.databaseBuilder(context, PitakaDatabase::class.java, testDbName)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .allowMainThreadQueries()
            .addMigrations(*PitakaMigrations.ALL)
            .build()
        try {
            val prefs2 = PitakaPreferences(context)
            val walletRepo2 = WalletRepository(dbSession2)
            val txnRepo2 = TransactionRepository(dbSession2)
            val savingsRepo2 = SavingsRepository(dbSession2)
            val observeHomeOverview = ObserveHomeOverviewUseCase(
                walletRepository = walletRepo2,
                transactionRepository = txnRepo2,
                billRepository = BillRepository(dbSession2),
                debtRepository = DebtRepository(dbSession2),
                settingsRepository = SettingsRepository(prefs2),
            )
            val observeSavingsOverview = ObserveSavingsOverviewUseCase(
                savingsRepository = savingsRepo2,
                transactionRepository = txnRepo2,
            )

            val overview = observeHomeOverview.observeLedgerOverview(dec2026, ZoneOffset.UTC).first()
            assertEquals(637_500L, overview.totalMoneyCentavos)
            assertEquals(137_500L, overview.everydayTotalCentavos)
            assertEquals(500_000L, overview.totalSavingsCentavos)
            assertEquals(12_500L, overview.monthlySummary.expenseCentavos)

            val savings = observeSavingsOverview(dec2026, ZoneOffset.UTC).first()
            assertEquals(250_000L, savings.totalAllocatedCentavos)
            assertEquals(250_000L, savings.totalUnallocatedCentavos)
            assertEquals("New Laptop", savings.walletBreakdowns.single().goals.single().goal.name)

            assertEquals(ThemeMode.DARK, prefs2.themeMode.value)
            assertEquals(StarterDataSeeder.WALLET_CASH_ID, prefs2.lastUsedWalletId.value)
        } finally {
            dbSession2.close()
        }
    }
}
