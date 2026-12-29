package com.pitaka.app.ui.quickadd

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.LabelRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.usecase.ObserveHomeOverviewUseCase
import com.pitaka.app.domain.usecase.PerformUndoUseCase
import com.pitaka.app.ui.app.AppViewModel
import com.pitaka.app.ui.app.FeedbackEvent
import com.pitaka.app.ui.app.UiFeedbackBus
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
class QuickAddViewModelTest {

    private lateinit var database: PitakaDatabase
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var debtRepository: DebtRepository
    private lateinit var labelRepository: LabelRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var observeHomeOverview: ObserveHomeOverviewUseCase
    private lateinit var feedbackBus: UiFeedbackBus
    private lateinit var appViewModel: AppViewModel
    private lateinit var quickAddViewModel: QuickAddViewModel

    private val dec2026 = YearMonth.of(2026, 12)
    private val dec14Millis = LocalDate.of(2026, 12, 14)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        walletRepository = WalletRepository(database)
        transactionRepository = TransactionRepository(database)
        debtRepository = DebtRepository(database)
        labelRepository = LabelRepository(database)
        settingsRepository = SettingsRepository(PitakaPreferences(context))
        observeHomeOverview = ObserveHomeOverviewUseCase(
            walletRepository = walletRepository,
            transactionRepository = transactionRepository,
            billRepository = BillRepository(database),
            debtRepository = debtRepository,
            settingsRepository = settingsRepository,
        )
        feedbackBus = UiFeedbackBus()
        appViewModel = AppViewModel(
            settingsRepository = settingsRepository,
            performUndoUseCase = PerformUndoUseCase(transactionRepository),
            feedbackBus = feedbackBus,
        )
        quickAddViewModel = QuickAddViewModel(
            walletRepository = walletRepository,
            transactionRepository = transactionRepository,
            settingsRepository = settingsRepository,
            feedbackBus = feedbackBus,
            debtRepository = debtRepository,
            labelRepository = labelRepository,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun quickAddExpense_remembersLastWallet_emitsUndoEvent_andUndoReverts() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        val saveResult = quickAddViewModel.saveExpense(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 8_500L,
            note = "Lunch",
            occurredAtMillis = dec14Millis,
        )
        assertTrue(saveResult.isSuccess)
        assertEquals(StarterDataSeeder.WALLET_GCASH_ID, settingsRepository.lastUsedWalletId.value)

        val event = appViewModel.feedbackEvents.first() as FeedbackEvent.ShowMessage
        assertTrue(event.message.contains("₱85.00"))
        val undoAction = event.undoAction!!

        assertEquals(8_500L, transactionRepository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)

        val undoResult = appViewModel.performUndo(undoAction)
        assertTrue(undoResult.isSuccess)
        assertEquals(0L, transactionRepository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)
    }

    @Test
    fun transferWithFee_emitsUndoThatRevertsTransferAndFee() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 200_000L)

        val result = quickAddViewModel.saveTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 1_500L,
            note = "Cash out",
            occurredAtMillis = dec14Millis,
        )
        assertTrue(result.isSuccess)

        val event = appViewModel.feedbackEvents.first() as FeedbackEvent.ShowMessage
        assertEquals(1_500L, transactionRepository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)

        appViewModel.performUndo(event.undoAction!!)
        assertEquals(0L, transactionRepository.observeMonthlySummary(dec2026, ZoneOffset.UTC).first().expenseCentavos)
        assertEquals(200_000L, observeHomeOverview.observeLedgerOverview(dec2026, ZoneOffset.UTC).first().totalMoneyCentavos)
    }

    @Test
    fun saveExpenseWithKkbSplit_recordsExpenseAndOwedToMeDebtWithoutDoubleDebitingWallet() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 100_000L)

        val result = quickAddViewModel.saveExpenseWithKkbSplit(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 60_000L,
            note = "Samgyup",
            occurredAtMillis = dec14Millis,
            splitPersonName = "Marco",
            splitShareCentavos = 30_000L,
        )
        assertTrue(result.isSuccess)

        // Wallet debited ONCE for the full ₱600 paid at the counter (1000 - 600 = 400)
        val gcashBalance = walletRepository.observeWalletBalances().first()
            .first { it.wallet.id == StarterDataSeeder.WALLET_GCASH_ID }.balanceCentavos
        assertEquals(40_000L, gcashBalance)

        // OWED_TO_ME debt recorded for Marco's ₱300 share
        val debts = debtRepository.observeDebtsWithBalances().first()
        assertEquals(1, debts.size)
        assertEquals("Marco", debts.single().personName)
        assertEquals(DebtDirection.OWED_TO_ME, debts.single().debt.direction)
        assertEquals(30_000L, debts.single().remainingCentavos)
    }

    @Test
    fun createCategory_fromQuickAddPersistsCustomCategory() = runTest {
        StarterDataSeeder.seedIfNeeded(database)

        val res = quickAddViewModel.createCategory("Grab", CategoryDirection.EXPENSE, "fare")
        assertTrue(res.isSuccess)
        val createdId = res.getOrThrow()
        val created = walletRepository.observeCategories(CategoryDirection.EXPENSE).first()
            .first { it.id == createdId }
        assertEquals("Grab", created.name)
    }

    @Test
    fun saveExpenseWithKkbSplit_extractsHashtagsCleansNotesAndAttachesLabels() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 100_000L)

        val result = quickAddViewModel.saveExpenseWithKkbSplit(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 60_000L,
            note = "Samgyup #barkada #friday",
            occurredAtMillis = dec14Millis,
            splitPersonName = "Marco",
            splitShareCentavos = 30_000L,
        )
        assertTrue(result.isSuccess)

        val txns = transactionRepository.observeAllTransactions().first()
        val savedTx = txns.single()
        assertEquals("Samgyup", savedTx.note)

        val debt = debtRepository.observeDebtsWithBalances().first().single()
        assertEquals("KKB: Samgyup", debt.debt.note)

        val labelsByTx = labelRepository.observeLabelsByTransactionId().first()
        val attachedNames = labelsByTx[savedTx.id].orEmpty().map { it.name }.toSet()
        assertEquals(setOf("barkada", "friday"), attachedNames)
    }

    @Test
    fun saveExpenseWithKkbSplit_tagOnlyNoteFallsBackDebtNoteWithoutHashtags() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 100_000L)

        val result = quickAddViewModel.saveExpenseWithKkbSplit(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 40_000L,
            note = "#barkada",
            occurredAtMillis = dec14Millis,
            splitPersonName = "Marco",
            splitShareCentavos = 20_000L,
        )
        assertTrue(result.isSuccess)

        val savedTx = transactionRepository.observeAllTransactions().first().single()
        assertEquals("", savedTx.note)

        val debt = debtRepository.observeDebtsWithBalances().first().single()
        assertTrue("Debt note should not retain hashtag: ${debt.debt.note}", !debt.debt.note.contains("#"))
        assertTrue("Debt note should start with KKB: ${debt.debt.note}", debt.debt.note.startsWith("KKB: "))

        val attachedNames = labelRepository.observeLabelsByTransactionId().first()[savedTx.id].orEmpty().map { it.name }.toSet()
        assertEquals(setOf("barkada"), attachedNames)
    }

    @Test
    fun saveExpenseWithKkbSplit_usesDedicatedSplitNoteWhenProvided() = runTest {
        StarterDataSeeder.seedIfNeeded(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 100_000L)

        val result = quickAddViewModel.saveExpenseWithKkbSplit(
            walletId = StarterDataSeeder.WALLET_GCASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 60_000L,
            note = "Team dinner",
            occurredAtMillis = dec14Millis,
            splitPersonName = "Marco",
            splitShareCentavos = 25_000L,
            splitNote = "Marco's ramen + iced tea",
        )
        assertTrue(result.isSuccess)

        val savedTx = transactionRepository.observeAllTransactions().first().single()
        assertEquals("Team dinner", savedTx.note)

        val debt = debtRepository.observeDebtsWithBalances().first().single()
        assertEquals("Marco's ramen + iced tea", debt.debt.note)
    }
}
