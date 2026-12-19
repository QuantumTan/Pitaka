package com.pitaka.app.domain.calculator

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.BudgetRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.LabelRepository
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.BudgetPeriod
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryFilter
import com.pitaka.app.domain.model.Label
import com.pitaka.app.domain.model.LedgerPeriodMode
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.TransactionRecord
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.domain.usecase.ObserveBudgetOverviewUseCase
import com.pitaka.app.domain.usecase.ObserveHistoryUseCase
import com.pitaka.app.domain.usecase.ObserveHomeOverviewUseCase
import com.pitaka.app.domain.usecase.ObserveSavingsOverviewUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class Phase3And4CoreTest {

    @Test
    fun offlineParser_extractsHashtagsAndStripsThemFromNote() {
        val wallets = listOf(
            WalletWithBalance(Wallet("w_gcash", "GCash", WalletKind.EWALLET, 0L), 50_000L),
        )
        val food = Category("cat_food", "Food", CategoryDirection.EXPENSE, "food")
        val parsed = OfflineEntryParser.parse(
            input = "kape 150 gcash #work #reimburse",
            wallets = wallets,
            expenseCategories = listOf(food),
            incomeCategories = emptyList(),
            today = LocalDate.of(2026, 12, 15),
        )

        assertEquals(15_000L, parsed.amountCentavos)
        assertEquals("w_gcash", parsed.walletId)
        assertEquals("cat_food", parsed.categoryId)
        assertEquals("kape", parsed.note)
        assertEquals(listOf("work", "reimburse"), parsed.labelNames)
    }

    @Test
    fun historyFilter_filtersByLabelAndKinsenasHalf() {
        val zone = ZoneOffset.UTC
        val day5Millis = LocalDate.of(2026, 12, 5).atStartOfDay(zone).toInstant().toEpochMilli()
        val day20Millis = LocalDate.of(2026, 12, 20).atStartOfDay(zone).toInstant().toEpochMilli()
        val tx1 = TransactionRecord(
            id = "tx_1",
            type = TransactionType.EXPENSE,
            amountCentavos = 10_000L,
            walletId = "w1",
            walletName = "Cash",
            categoryId = "cat_food",
            categoryName = "Food",
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Lunch",
            occurredAtMillis = day5Millis,
            createdAtMillis = day5Millis,
        )
        val tx2 = tx1.copy(id = "tx_2", occurredAtMillis = day20Millis, createdAtMillis = day20Millis, note = "Dinner")
        val workLabel = Label("lbl_work", "work", 1, 1L)
        val labelMap = mapOf("tx_1" to listOf(workLabel))

        val firstHalf = ObserveHistoryUseCase.transformAndFilter(
            rows = listOf(tx1, tx2),
            filter = HistoryFilter(periodMode = LedgerPeriodMode.KINSENAS_FIRST),
            zoneId = zone,
            labelsByTransactionId = labelMap,
        )
        assertEquals(1, firstHalf.size)
        assertEquals("tx_1", (firstHalf.first() as HistoryEntry.Single).id)

        val secondHalf = ObserveHistoryUseCase.transformAndFilter(
            rows = listOf(tx1, tx2),
            filter = HistoryFilter(periodMode = LedgerPeriodMode.KINSENAS_SECOND),
            zoneId = zone,
            labelsByTransactionId = labelMap,
        )
        assertEquals(1, secondHalf.size)
        assertEquals("tx_2", (secondHalf.first() as HistoryEntry.Single).id)

        val byLabel = ObserveHistoryUseCase.transformAndFilter(
            rows = listOf(tx1, tx2),
            filter = HistoryFilter(labelId = "lbl_work"),
            zoneId = zone,
            labelsByTransactionId = labelMap,
        )
        assertEquals(1, byLabel.size)
        assertEquals(listOf(workLabel), (byLabel.first() as HistoryEntry.Single).labels)
    }

    @Test
    fun labelRepositoryAndRolloverBudgets_persistAndCalculateSurplus() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            StarterDataSeeder.seedIfNeeded(db)
            val walletRepo = WalletRepository(db)
            val txRepo = TransactionRepository(db)
            val budgetRepo = BudgetRepository(db)
            val labelRepo = LabelRepository(db)

            // Nov 20 (2nd kinsenas of Nov) -> Dec 10 (1st kinsenas of Dec) are consecutive SEMI_MONTHLY periods
            val novMillis = LocalDate.of(2026, 11, 20).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            val decMillis = LocalDate.of(2026, 12, 10).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

            // Spend ₱300 in prior kinsenas (Nov 16-30) on Food (out of ₱1,000 limit -> ₱700 rollover surplus into Dec 1-15)
            val txNovId = txRepo.recordExpense(
                walletId = StarterIds.WALLET_CASH_ID,
                categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
                amountCentavos = 30_000L,
                note = "Nov meal",
                occurredAtMillis = novMillis,
            )
            txRepo.recordExpense(
                walletId = StarterIds.WALLET_CASH_ID,
                categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
                amountCentavos = 20_000L,
                note = "Dec meal",
                occurredAtMillis = decMillis,
            )

            // Attach #travel label
            val ids = labelRepo.resolveOrCreateLabelIds(listOf("travel", "#TRAVEL"))
            assertEquals(1, ids.size)
            labelRepo.setLabelsForTransaction(txNovId, ids)
            val labelsByTx = labelRepo.observeLabelsByTransactionId().first()
            assertEquals("travel", labelsByTx[txNovId]?.firstOrNull()?.name)

            budgetRepo.setMonthlyLimit(
                categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
                monthlyLimitCentavos = 100_000L,
                periodType = BudgetPeriod.SEMI_MONTHLY,
                rolloverEnabled = true,
            )

            val useCase = ObserveBudgetOverviewUseCase(walletRepo, budgetRepo, txRepo)
            val overview = useCase(YearMonth.of(2026, 12), ZoneOffset.UTC, today = LocalDate.of(2026, 12, 10)).first()
            val foodBudget = overview.budgetedCategories.first { it.category.id == StarterIds.CAT_EXPENSE_FOOD_ID }
            assertEquals(BudgetPeriod.SEMI_MONTHLY, foodBudget.periodType)
            assertTrue(foodBudget.rolloverEnabled)
            assertEquals(70_000L, foodBudget.rolloverCentavos)
            assertEquals(170_000L, foodBudget.effectiveLimitCentavos)
            assertEquals(150_000L, foodBudget.remainingCentavos)
        } finally {
            db.close()
        }
    }

    @Test
    fun balanceTrendCalculator_reconstructsExactMonthlyNetWorth() {
        val zone = ZoneOffset.UTC
        val wallets = listOf(
            WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 0L), balanceCentavos = 300_000L),
            WalletWithBalance(Wallet("w_cc", "BPI CC", WalletKind.CREDIT_CARD, 0L), balanceCentavos = -50_000L),
        )
        // Dec had +100,000 income on Cash and -50,000 expense on CC
        // So end of Nov should be: Cash = 200,000, CC = 0 -> Net Worth = 200,000
        // End of Dec should be: Cash = 300,000, CC owed = 50,000 -> Net Worth = 250,000
        val dec10 = LocalDate.of(2026, 12, 10).atStartOfDay(zone).toInstant().toEpochMilli()
        val records = listOf(
            TransactionRecord("t1", TransactionType.INCOME, 100_000L, "w_cash", "Cash", null, null, null, null, null, "", dec10, dec10),
            TransactionRecord("t2", TransactionType.EXPENSE, 50_000L, "w_cc", "BPI CC", null, null, null, null, null, "", dec10, dec10),
        )

        val trend = BalanceTrendCalculator.computeMonthlyTrend(
            wallets = wallets,
            recordsSinceStart = records,
            anchorMonth = YearMonth.of(2026, 12),
            monthCount = 2,
            zoneId = zone,
        )

        assertEquals(2, trend.size)
        assertEquals(YearMonth.of(2026, 11), trend[0].yearMonth)
        assertEquals(200_000L, trend[0].assetsCentavos)
        assertEquals(0L, trend[0].liabilitiesCentavos)
        assertEquals(200_000L, trend[0].netWorthCentavos)

        assertEquals(YearMonth.of(2026, 12), trend[1].yearMonth)
        assertEquals(300_000L, trend[1].assetsCentavos)
        assertEquals(50_000L, trend[1].liabilitiesCentavos)
        assertEquals(250_000L, trend[1].netWorthCentavos)
    }

    @Test
    fun creditCardPositiveSurplusIsIncludedInAssetsAndExactNetWorth() {
        val zone = ZoneOffset.UTC
        val wallets = listOf(
            WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 0L), balanceCentavos = 100_000L),
            WalletWithBalance(Wallet("w_sav", "Savings", WalletKind.SAVINGS, 0L), balanceCentavos = 50_000L),
            WalletWithBalance(Wallet("w_cc_pos", "BPI CC Refund", WalletKind.CREDIT_CARD, 0L), balanceCentavos = 20_000L),
            WalletWithBalance(Wallet("w_cc_neg", "BDO CC Debt", WalletKind.CREDIT_CARD, 0L), balanceCentavos = -30_000L),
        )
        val expectedNetWorth = wallets.sumOf { it.balanceCentavos } // 100k + 50k + 20k - 30k = 140k

        val overview = ObserveHomeOverviewUseCase.computeLedgerOverview(
            wallets = wallets,
            monthly = MonthlySummary(0L, 0L, emptyList()),
        )
        assertEquals(120_000L, overview.everydayTotalCentavos)
        assertEquals(50_000L, overview.totalSavingsCentavos)
        assertEquals(30_000L, overview.totalCreditOwedCentavos)
        assertEquals(expectedNetWorth, overview.netWorthCentavos)

        val trend = BalanceTrendCalculator.computeMonthlyTrend(
            wallets = wallets,
            recordsSinceStart = emptyList(),
            anchorMonth = YearMonth.of(2026, 12),
            monthCount = 1,
            zoneId = zone,
        )
        assertEquals(1, trend.size)
        assertEquals(170_000L, trend.single().assetsCentavos)
        assertEquals(30_000L, trend.single().liabilitiesCentavos)
        assertEquals(expectedNetWorth, trend.single().netWorthCentavos)
    }

    @Test
    fun defaultZoneId_usesSystemDefaultInsteadOfUtcAcrossReposAndUseCases() = runBlocking {
        val originalTz = TimeZone.getDefault()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Manila"))
            StarterDataSeeder.seedIfNeeded(db)
            val walletRepo = WalletRepository(db)
            val txRepo = TransactionRepository(db)
            val savingsRepo = SavingsRepository(db)
            val observeHistory = ObserveHistoryUseCase(txRepo)
            val observeSavings = ObserveSavingsOverviewUseCase(savingsRepo, txRepo)
            val observeHome = ObserveHomeOverviewUseCase(
                walletRepository = walletRepo,
                transactionRepository = txRepo,
                billRepository = BillRepository(db),
                debtRepository = DebtRepository(db),
                settingsRepository = SettingsRepository(PitakaPreferences(context)),
            )

            // 2026-11-30T17:00:00Z == 2026-12-01T01:00:00+08:00 (December in Asia/Manila, November in UTC!)
            val dec1ManilaMillis = Instant.parse("2026-11-30T17:00:00Z").toEpochMilli()
            val dec2026 = YearMonth.of(2026, 12)

            walletRepo.updateOpeningBalance(StarterIds.WALLET_CASH_ID, 200_000L)
            txRepo.recordExpense(
                walletId = StarterIds.WALLET_CASH_ID,
                categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
                amountCentavos = 15_000L,
                note = "Midnight snacks",
                occurredAtMillis = dec1ManilaMillis,
            )
            txRepo.recordTransfer(
                fromWalletId = StarterIds.WALLET_CASH_ID,
                toWalletId = StarterIds.WALLET_SAVINGS_ID,
                amountCentavos = 50_000L,
                feeCentavos = 0L,
                note = "Dec 1 Manila ipon",
                occurredAtMillis = dec1ManilaMillis,
            )

            // Calling without explicit zoneId must use ZoneId.systemDefault() (Asia/Manila -> Dec 2026)
            assertEquals(3, txRepo.observeTransactionsInMonth(dec2026).first().size)
            assertEquals(15_000L, txRepo.observeMonthlySummary(dec2026).first().expenseCentavos)
            assertEquals(2, observeHistory(dec2026).first().size) // 1 expense + 1 collapsed transfer
            assertEquals(50_000L, observeSavings(dec2026).first().thisMonthFlow.addedCentavos)
            assertEquals(15_000L, observeHome.observeLedgerOverview(dec2026).first().monthlySummary.expenseCentavos)
        } finally {
            db.close()
            TimeZone.setDefault(originalTz)
        }
    }
}
