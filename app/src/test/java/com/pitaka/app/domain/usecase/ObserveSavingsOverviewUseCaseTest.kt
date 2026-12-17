package com.pitaka.app.domain.usecase

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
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
class ObserveSavingsOverviewUseCaseTest {

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var observeSavingsOverview: ObserveSavingsOverviewUseCase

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
        walletRepository = WalletRepository(database)
        transactionRepository = TransactionRepository(database)
        observeSavingsOverview = ObserveSavingsOverviewUseCase(
            savingsRepository = SavingsRepository(database),
            transactionRepository = transactionRepository,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun observeSavingsOverview_computesSixMonthGrowthAndCurrentMonthFlowAccurately() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 1_000_000L)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 300_000L)

        transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 100_000L,
            feeCentavos = 0L,
            note = "Oct deposit",
            occurredAtMillis = utcMillis(2026, 10, 15),
        )
        transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 200_000L,
            feeCentavos = 0L,
            note = "Nov deposit",
            occurredAtMillis = utcMillis(2026, 11, 20),
        )
        transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            amountCentavos = 150_000L,
            feeCentavos = 0L,
            note = "Dec deposit",
            occurredAtMillis = utcMillis(2026, 12, 5),
        )
        transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 0L,
            note = "Dec withdraw",
            occurredAtMillis = utcMillis(2026, 12, 10),
        )

        val overview = observeSavingsOverview(dec2026, ZoneOffset.UTC).first()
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

    @Test
    fun observeSavingsOverview_excludesInternalSavingsToSavingsTransfersFromMonthlyFlow() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 500_000L)
        val secondSavingsId = walletRepository.createWallet(
            name = "MP2",
            kind = com.pitaka.app.domain.model.WalletKind.SAVINGS,
            openingBalanceCentavos = 100_000L,
        )

        transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_SAVINGS_ID,
            toWalletId = secondSavingsId,
            amountCentavos = 200_000L,
            feeCentavos = 0L,
            note = "Move to MP2",
            occurredAtMillis = utcMillis(2026, 12, 8),
        )

        val overview = observeSavingsOverview(dec2026, ZoneOffset.UTC).first()
        assertEquals(600_000L, overview.totalSavingsCentavos)
        assertEquals(0L, overview.thisMonthFlow.addedCentavos)
        assertEquals(0L, overview.thisMonthFlow.withdrawnCentavos)
    }
}
