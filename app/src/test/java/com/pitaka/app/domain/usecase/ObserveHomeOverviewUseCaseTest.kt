package com.pitaka.app.domain.usecase

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.DebtDirection
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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
class ObserveHomeOverviewUseCaseTest {

    private lateinit var database: PitakaDatabase
    private lateinit var billRepository: BillRepository
    private lateinit var debtRepository: DebtRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var observeHomeOverview: ObserveHomeOverviewUseCase

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        billRepository = BillRepository(database)
        debtRepository = DebtRepository(database)
        transactionRepository = TransactionRepository(database)
        observeHomeOverview = ObserveHomeOverviewUseCase(
            walletRepository = WalletRepository(database),
            transactionRepository = transactionRepository,
            billRepository = billRepository,
            debtRepository = debtRepository,
            settingsRepository = SettingsRepository(PitakaPreferences(context)),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun upcomingDueItemsIncludeOverdueAndDueWithinWindowAndExcludeUndatedUtang() = runTest {
        val today = LocalDate.of(2026, 4, 10)
        billRepository.createBill(
            title = "Meralco",
            amountCentavos = 250_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = null,
            recurrence = BillRecurrence.ONE_TIME,
            dueEpochDay = today.minusDays(3).toEpochDay(),
        )
        billRepository.createBill(
            title = "Annual Sub",
            amountCentavos = 100_000L,
            categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            defaultWalletId = null,
            recurrence = BillRecurrence.ONE_TIME,
            dueEpochDay = today.plusDays(30).toEpochDay(),
        )
        debtRepository.recordDebt(
            personName = "Mark",
            direction = DebtDirection.I_OWE,
            principalCentavos = 50_000L,
            dueEpochDay = today.plusDays(5).toEpochDay(),
            note = "Lunch",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        debtRepository.recordDebt(
            personName = "Tita Beth",
            direction = DebtDirection.I_OWE,
            principalCentavos = 100_000L,
            dueEpochDay = null,
            note = "No rush",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )

        val upcoming = observeHomeOverview.observeUpcomingDueItems(today.toEpochDay(), windowDays = 14).first()
        assertEquals(2, upcoming.size)
        assertEquals("Meralco", upcoming[0].title)
        assertEquals("Mark", upcoming[1].title)
    }

    @Test
    fun loggingStreak_doesNotTruncateBeyondSixMonthTrendWindowAndIgnoresFutureTransactions() = runTest {
        val today = LocalDate.of(2026, 12, 15)
        val totalStreakDays = 210
        val txns = (0 until totalStreakDays).map { offset ->
            val dayMillis = today.minusDays(offset.toLong())
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
            com.pitaka.app.data.local.entity.TransactionEntity(
                id = "tx_streak_$offset",
                type = com.pitaka.app.domain.model.TransactionType.EXPENSE,
                amountCentavos = 1_000L,
                walletId = StarterDataSeeder.WALLET_CASH_ID,
                categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                transferGroupId = null,
                billOccurrenceId = null,
                debtPaymentId = null,
                note = "Day $offset",
                occurredAtMillis = dayMillis,
                createdAtMillis = dayMillis,
            )
        } + com.pitaka.app.data.local.entity.TransactionEntity(
            id = "tx_future",
            type = com.pitaka.app.domain.model.TransactionType.EXPENSE,
            amountCentavos = 1_000L,
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Future entry",
            occurredAtMillis = today.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            createdAtMillis = today.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        database.transactionDao().insertAll(txns)

        val homeData = observeHomeOverview(
            currentMonth = YearMonth.of(2026, 12),
            todayEpochDay = today.toEpochDay(),
            zoneId = ZoneOffset.UTC,
        ).first()

        assertEquals(totalStreakDays, homeData.loggingStreak.currentStreakDays)
        assertEquals(totalStreakDays, homeData.loggingStreak.bestStreakDays)
    }
}
