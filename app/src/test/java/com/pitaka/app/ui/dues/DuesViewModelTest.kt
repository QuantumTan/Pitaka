package com.pitaka.app.ui.dues

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.app.FeedbackEvent
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import java.time.LocalDate
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DuesViewModelTest {

    private lateinit var database: PitakaDatabase
    private lateinit var debtRepository: DebtRepository
    private lateinit var feedbackBus: UiFeedbackBus
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: DuesViewModel

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        debtRepository = DebtRepository(database)
        feedbackBus = UiFeedbackBus()
        viewModelStore = ViewModelStore()
        viewModel = ViewModelProvider(
            viewModelStore,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = DuesViewModel(
                    billRepository = BillRepository(database),
                    debtRepository = debtRepository,
                    walletRepository = WalletRepository(database),
                    settingsRepository = SettingsRepository(PitakaPreferences(context)),
                    feedbackBus = feedbackBus,
                ) as T
            },
        )[DuesViewModel::class.java]
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun inspectDebtIds_exposesRecordedPaymentsInUiState() = runBlocking {
        val debtId = debtRepository.recordDebt(
            personName = "Mark",
            direction = DebtDirection.I_OWE,
            principalCentavos = 50_000L,
            dueEpochDay = null,
            note = "Lunch",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = 1_700_000_000_000L,
        )
        assertTrue(
            viewModel.recordDebtPayment(
                debtId = debtId,
                amountCentavos = 20_000L,
                walletId = StarterDataSeeder.WALLET_CASH_ID,
                note = "First partial",
                paidAtMillis = 1_700_000_100_000L,
            ).isSuccess,
        )

        viewModel.inspectDebtIds(listOf(debtId))
        val state = viewModel.uiState.first { it.paymentsByDebtId[debtId]?.isNotEmpty() == true }
        assertEquals(1, state.paymentsByDebtId[debtId]?.size)
        assertEquals(20_000L, state.paymentsByDebtId[debtId]?.single()?.amountCentavos)
    }

    @Test
    fun derivedSnapshot_precomputesOverdueUpcomingTimelineAndTotals() = runBlocking {
        val today = LocalDate.now().toEpochDay()
        assertTrue(
            viewModel.createBill(
                title = "Meralco",
                amountCentavos = 250_000L,
                categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
                defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
                recurrence = BillRecurrence.ONE_TIME,
                dueEpochDay = today - 2L,
                remindDaysBefore = 1,
                direction = PlannedFlowDirection.EXPENSE,
            ).isSuccess,
        )
        assertTrue(
            viewModel.createBill(
                title = "Internet",
                amountCentavos = 169_900L,
                categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
                defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
                recurrence = BillRecurrence.ONE_TIME,
                dueEpochDay = today + 3L,
                remindDaysBefore = 1,
                direction = PlannedFlowDirection.EXPENSE,
            ).isSuccess,
        )
        assertTrue(
            viewModel.recordDebt(
                personName = "Ana",
                direction = DebtDirection.I_OWE,
                principalCentavos = 80_000L,
                dueEpochDay = today + 1L,
                note = "Coffee",
                updateWalletBalance = false,
                walletId = null,
            ).isSuccess,
        )

        val state = viewModel.uiState.first {
            !it.isLoading && it.billOccurrences.size == 2 && it.debts.size == 1
        }
        val derived = state.derived
        assertNotNull("Expected DuesDerivedSnapshot to be precomputed off main thread", derived)
        derived!!
        assertEquals(1, derived.overdueBills.size)
        assertEquals("Meralco", derived.overdueBills.single().rule.title)
        assertEquals(1, derived.upcomingBills.size)
        assertEquals("Internet", derived.upcomingBills.single().rule.title)
        assertEquals(419_900L, derived.unpaidBillsTotal)
        assertEquals(250_000L, derived.overdueBillsTotal)
        assertEquals(80_000L, derived.iOweTotal)
        assertEquals(3, derived.timelineItems.size)
        assertEquals(1, derived.iOweGroups.openWithDate.size)
    }

    @Test
    fun computeDuesDerivedSnapshot_excludesCreditCardSavingsExcludedAndArchivedFromEverydayBalance() {
        val today = LocalDate.of(2026, 12, 10).toEpochDay()
        val wallets = listOf(
            WalletWithBalance(
                wallet = Wallet("w_cash", "Cash", WalletKind.CASH, 100_000L),
                balanceCentavos = 100_000L,
            ),
            WalletWithBalance(
                wallet = Wallet("w_gcash", "GCash", WalletKind.EWALLET, 50_000L),
                balanceCentavos = 50_000L,
            ),
            WalletWithBalance(
                wallet = Wallet("w_petty", "Office Petty", WalletKind.CASH, 80_000L, excludeFromTotal = true),
                balanceCentavos = 80_000L,
            ),
            WalletWithBalance(
                wallet = Wallet("w_sav", "Alkansya", WalletKind.SAVINGS, 200_000L),
                balanceCentavos = 200_000L,
            ),
            WalletWithBalance(
                wallet = Wallet("w_cc", "BPI Amore", WalletKind.CREDIT_CARD, -40_000L, creditLimitCentavos = 500_000L),
                balanceCentavos = -40_000L,
            ),
            WalletWithBalance(
                wallet = Wallet("w_arch", "Old Wallet", WalletKind.BANK, 30_000L, isArchived = true),
                balanceCentavos = 30_000L,
            ),
        )

        val snapshot = computeDuesDerivedSnapshot(
            billOccurrences = emptyList(),
            debts = emptyList(),
            wallets = wallets,
            todayEpochDay = today,
        )

        assertEquals(150_000L, snapshot.paydayForecast.everydayBalanceCentavos)
    }

    @Test
    fun duesViewModel_everydayForecastExcludesCreditCardAndExcludedWallets() = runBlocking {
        val walletRepository = WalletRepository(database)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_CASH_ID, 100_000L)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_GCASH_ID, 50_000L)
        walletRepository.updateOpeningBalance(StarterDataSeeder.WALLET_SAVINGS_ID, 200_000L)
        walletRepository.createWallet(
            name = "Office Petty",
            kind = WalletKind.CASH,
            openingBalanceCentavos = 70_000L,
            excludeFromTotal = true,
        )
        walletRepository.createWallet(
            name = "BPI Amore",
            kind = WalletKind.CREDIT_CARD,
            openingBalanceCentavos = -40_000L,
            creditLimitCentavos = 500_000L,
        )

        val state = viewModel.uiState.first {
            !it.isLoading && it.wallets.size == 5 && it.derived != null
        }

        assertEquals(150_000L, state.derived!!.paydayForecast.everydayBalanceCentavos)
    }

    @Test
    fun inspectDebtIds_batchesMultipleDebtsAndClearsWhenEmpty() = runBlocking {
        val debt1 = debtRepository.recordDebt(
            personName = "Mark",
            direction = DebtDirection.I_OWE,
            principalCentavos = 50_000L,
            dueEpochDay = null,
            note = "Lunch",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = 1_700_000_000_000L,
        )
        val debt2 = debtRepository.recordDebt(
            personName = "Mark",
            direction = DebtDirection.I_OWE,
            principalCentavos = 30_000L,
            dueEpochDay = null,
            note = "Coffee",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = 1_700_000_050_000L,
        )
        assertTrue(
            viewModel.recordDebtPayment(
                debtId = debt1,
                amountCentavos = 10_000L,
                walletId = StarterDataSeeder.WALLET_CASH_ID,
                note = "P1",
                paidAtMillis = 1_700_000_100_000L,
            ).isSuccess,
        )
        assertTrue(
            viewModel.recordDebtPayment(
                debtId = debt2,
                amountCentavos = 15_000L,
                walletId = StarterDataSeeder.WALLET_CASH_ID,
                note = "P2",
                paidAtMillis = 1_700_000_200_000L,
            ).isSuccess,
        )

        viewModel.inspectDebtIds(listOf(debt1, debt2))
        val batched = viewModel.uiState.first {
            it.paymentsByDebtId[debt1]?.size == 1 && it.paymentsByDebtId[debt2]?.size == 1
        }
        assertEquals(10_000L, batched.paymentsByDebtId[debt1]?.single()?.amountCentavos)
        assertEquals(15_000L, batched.paymentsByDebtId[debt2]?.single()?.amountCentavos)

        viewModel.inspectDebtIds(emptyList())
        val cleared = viewModel.uiState.first { it.paymentsByDebtId.isEmpty() }
        assertTrue(cleared.paymentsByDebtId.isEmpty())
    }

    @Test
    fun skipBillOccurrence_failureDoesNotEmitDuplicateFeedbackToast() = runBlocking {
        val events = mutableListOf<FeedbackEvent>()
        val collectJob = launch(UnconfinedTestDispatcher()) {
            feedbackBus.events.collect { events.add(it) }
        }
        try {
            val result = viewModel.skipBillOccurrence("non_existent_occurrence")
            assertTrue(result.isFailure)
            assertTrue("Expected caller to own error notification without duplicate toast", events.isEmpty())
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun createBill_rethrowsCancellationExceptionInsteadOfSwallowing() = runBlocking {
        var caughtCancellation = false
        var returnedResult: Result<Unit>? = null
        val job = launch {
            currentCoroutineContext().cancel()
            try {
                returnedResult = viewModel.createBill(
                    title = "Rent",
                    amountCentavos = 100_000L,
                    categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
                    defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
                    recurrence = BillRecurrence.MONTHLY,
                    dueEpochDay = LocalDate.now().toEpochDay(),
                    remindDaysBefore = 1,
                )
            } catch (_: CancellationException) {
                caughtCancellation = true
            }
        }
        job.join()
        assertTrue("Expected CancellationException to be rethrown", caughtCancellation)
        assertEquals(null, returnedResult)
    }

    @Test
    fun updateSkipDelete_emitPlannedIncomeCopyForIncomeAndBillCopyForExpense() = runBlocking {
        val today = LocalDate.now().toEpochDay()
        assertTrue(
            viewModel.createBill(
                title = "Freelance retainer",
                amountCentavos = 150_000L,
                categoryId = StarterDataSeeder.CAT_INCOME_SALARY_ID,
                defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
                recurrence = BillRecurrence.MONTHLY,
                dueEpochDay = today + 2L,
                remindDaysBefore = 1,
                direction = PlannedFlowDirection.INCOME,
            ).isSuccess,
        )
        assertTrue(
            viewModel.createBill(
                title = "Water utility",
                amountCentavos = 45_000L,
                categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
                defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
                recurrence = BillRecurrence.MONTHLY,
                dueEpochDay = today + 2L,
                remindDaysBefore = 1,
                direction = PlannedFlowDirection.EXPENSE,
            ).isSuccess,
        )

        val state = viewModel.uiState.first { it.billOccurrences.size == 2 }
        val incomeItem = state.billOccurrences.first { it.rule.direction == PlannedFlowDirection.INCOME }
        val expenseItem = state.billOccurrences.first { it.rule.direction == PlannedFlowDirection.EXPENSE }

        val messages = mutableListOf<String>()
        val collectJob = launch(UnconfinedTestDispatcher()) {
            feedbackBus.events.collect { event ->
                if (event is FeedbackEvent.ShowMessage) {
                    messages.add(event.message)
                }
            }
        }
        try {
            assertTrue(
                viewModel.updateBillRule(
                    ruleId = incomeItem.rule.id,
                    title = "Freelance retainer updated",
                    amountCentavos = 160_000L,
                    categoryId = StarterDataSeeder.CAT_INCOME_SALARY_ID,
                    defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
                    recurrence = BillRecurrence.MONTHLY,
                    remindDaysBefore = 1,
                    anchorDueEpochDay = today + 2L,
                ).isSuccess,
            )
            assertTrue(viewModel.skipBillOccurrence(incomeItem.occurrence.id).isSuccess)
            assertTrue(viewModel.deleteBillRule(incomeItem.rule.id).isSuccess)

            assertTrue(
                viewModel.updateBillRule(
                    ruleId = expenseItem.rule.id,
                    title = "Water utility updated",
                    amountCentavos = 50_000L,
                    categoryId = StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
                    defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
                    recurrence = BillRecurrence.MONTHLY,
                    remindDaysBefore = 1,
                    anchorDueEpochDay = today + 2L,
                ).isSuccess,
            )
            assertTrue(viewModel.skipBillOccurrence(expenseItem.occurrence.id).isSuccess)
            assertTrue(viewModel.deleteBillRule(expenseItem.rule.id).isSuccess)

            assertEquals(
                listOf(
                    "Added planned income Freelance retainer",
                    "Added bill Water utility",
                    "Planned income updated",
                    "Planned income skipped",
                    "Planned income deleted",
                    "Bill updated",
                    "Bill skipped",
                    "Bill deleted",
                ),
                messages,
            )
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun updateDebtNote_persistsTrimmedNoteAndEmitsFeedbackMessages() = runBlocking {
        val debtId = debtRepository.recordDebt(
            personName = "Mark",
            direction = DebtDirection.I_OWE,
            principalCentavos = 40_000L,
            dueEpochDay = null,
            note = "",
            updateWalletBalance = false,
            walletId = null,
            occurredAtMillis = 1_700_000_000_000L,
        )

        val messages = mutableListOf<String>()
        val collectJob = launch(UnconfinedTestDispatcher()) {
            feedbackBus.events.collect { event ->
                if (event is FeedbackEvent.ShowMessage) {
                    messages.add(event.message)
                }
            }
        }
        try {
            assertTrue(viewModel.updateDebtNote(debtId, "  Shared ramen  ").isSuccess)
            assertEquals("Shared ramen", database.debtDao().getDebtById(debtId)?.note)

            assertTrue(viewModel.updateDebtNote(debtId, "   ").isSuccess)
            assertEquals("", database.debtDao().getDebtById(debtId)?.note)

            assertEquals(listOf("Note updated", "Note cleared"), messages)
        } finally {
            collectJob.cancel()
        }
    }
}
