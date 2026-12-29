package com.pitaka.app.ui.history

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryTypeFilter
import com.pitaka.app.domain.model.LedgerPeriodMode
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.usecase.ObserveHistoryUseCase
import com.pitaka.app.domain.usecase.PerformUndoUseCase
import com.pitaka.app.domain.usecase.UndoAction
import com.pitaka.app.ui.app.FeedbackEvent
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class HistoryViewModelTest {

    private lateinit var database: PitakaDatabase
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var feedbackBus: UiFeedbackBus
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: HistoryViewModel

    private val dec2026 = YearMonth.of(2026, 12)

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        transactionRepository = TransactionRepository(database)
        feedbackBus = UiFeedbackBus()
        viewModelStore = ViewModelStore()
        viewModel = ViewModelProvider(
            viewModelStore,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = HistoryViewModel(
                    observeHistory = ObserveHistoryUseCase(transactionRepository),
                    transactionRepository = transactionRepository,
                    walletRepository = WalletRepository(database),
                    feedbackBus = feedbackBus,
                    initialMonth = dec2026,
                    zoneId = ZoneOffset.UTC,
                ) as T
            },
        )[HistoryViewModel::class.java]
    }

    @After
    fun tearDown() {
        val scopeJob = viewModel.viewModelScope.coroutineContext[Job]
        viewModelStore.clear()
        runBlocking { scopeJob?.join() }
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun monthNavigationAndFilters_updateUiStateCleanly() = runBlocking {
        viewModel.previousMonth()
        assertEquals(
            YearMonth.of(2026, 11),
            viewModel.uiState.first { it.selectedMonth == YearMonth.of(2026, 11) }.selectedMonth,
        )

        viewModel.nextMonth()
        assertEquals(
            dec2026,
            viewModel.uiState.first { it.selectedMonth == dec2026 }.selectedMonth,
        )

        viewModel.setQuery("lunch")
        viewModel.setTypeFilter(HistoryTypeFilter.EXPENSES)
        viewModel.setWalletFilter(StarterDataSeeder.WALLET_CASH_ID)
        viewModel.toggleCategoryFilter(StarterDataSeeder.CAT_EXPENSE_FOOD_ID)

        val filtered = viewModel.uiState.first { it.filter.categoryId == StarterDataSeeder.CAT_EXPENSE_FOOD_ID }
        assertEquals("lunch", filtered.filter.query)
        assertEquals(HistoryTypeFilter.EXPENSES, filtered.filter.type)
        assertEquals(StarterDataSeeder.WALLET_CASH_ID, filtered.filter.walletId)

        viewModel.clearFilters()
        val cleared = viewModel.uiState.first { !it.filter.isActive }
        assertEquals("", cleared.filter.query)
        assertEquals(HistoryTypeFilter.ALL, cleared.filter.type)
        assertNull(cleared.filter.walletId)
        assertNull(cleared.filter.categoryId)
    }

    @Test
    fun searchAllMonths_returnsMatchingTransactionsAcrossMultipleMonths() = runBlocking {
        val novMillis = LocalDate.of(2026, 11, 10).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val decMillis = LocalDate.of(2026, 12, 12).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 15_000L,
            note = "Jollibee Nov",
            occurredAtMillis = novMillis,
        )
        transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 18_000L,
            note = "Jollibee Dec",
            occurredAtMillis = decMillis,
        )

        viewModel.setQuery("Jollibee")
        val singleMonth = viewModel.uiState.first { it.filter.query == "Jollibee" && it.entries.size == 1 }
        assertEquals(1, singleMonth.entries.size)

        viewModel.setSearchAllMonths(true)
        val allMonths = viewModel.uiState.first { it.filter.searchAllMonths && it.entries.size == 2 }
        assertEquals(2, allMonths.entries.size)
    }

    @Test
    fun selectMonthAndCategory_setsBothMonthAndCategoryFilter() = runBlocking {
        val nov2026 = YearMonth.of(2026, 11)
        viewModel.selectMonthAndCategory(nov2026, StarterDataSeeder.CAT_EXPENSE_FARE_ID)

        val state = viewModel.uiState.first {
            it.selectedMonth == nov2026 && it.filter.categoryId == StarterDataSeeder.CAT_EXPENSE_FARE_ID
        }
        assertEquals(nov2026, state.selectedMonth)
        assertEquals(StarterDataSeeder.CAT_EXPENSE_FARE_ID, state.filter.categoryId)
        assertEquals(false, state.filter.searchAllMonths)
    }

    @Test
    fun inMemoryFilterAndSearchChanges_doNotResubscribeRoomQueriesAndSkipDailySpend() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val txQueryCount = AtomicInteger(0)
        val countedDb = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback(
                { sqlQuery, _ ->
                    if (sqlQuery.contains("FROM transactions", ignoreCase = true)) {
                        txQueryCount.incrementAndGet()
                    }
                },
                Runnable::run,
            )
            .build()
        val store = ViewModelStore()
        try {
            StarterDataSeeder.seedIfNeeded(countedDb)
            val txRepo = TransactionRepository(countedDb)
            val decMillis = LocalDate.of(2026, 12, 12).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            txRepo.recordExpense(
                walletId = StarterDataSeeder.WALLET_CASH_ID,
                categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                amountCentavos = 15_000L,
                note = "Jollibee lunch",
                occurredAtMillis = decMillis,
            )
            val vm = ViewModelProvider(
                store,
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T = HistoryViewModel(
                        observeHistory = ObserveHistoryUseCase(txRepo),
                        transactionRepository = txRepo,
                        walletRepository = WalletRepository(countedDb),
                        feedbackBus = UiFeedbackBus(),
                        initialMonth = dec2026,
                        zoneId = ZoneOffset.UTC,
                    ) as T
                },
            )[HistoryViewModel::class.java]

            val collector = launch { vm.uiState.collect {} }
            try {
                val initial = vm.uiState.first { !it.isLoading && it.entries.size == 1 }
                assertTrue(
                    "Unused dailySpend computation should be skipped in HistoryViewModel",
                    initial.dailySpend.isEmpty(),
                )

                val baselineQueries = txQueryCount.get()

                vm.setQuery("J")
                vm.setQuery("Jo")
                vm.setQuery("Jollibee")
                vm.setTypeFilter(HistoryTypeFilter.EXPENSES)
                vm.setWalletFilter(StarterDataSeeder.WALLET_CASH_ID)
                vm.toggleCategoryFilter(StarterDataSeeder.CAT_EXPENSE_FOOD_ID)
                vm.setPeriodMode(LedgerPeriodMode.KINSENAS_FIRST)

                val filtered = vm.uiState.first {
                    it.filter.query == "Jollibee" &&
                        it.filter.type == HistoryTypeFilter.EXPENSES &&
                        it.filter.walletId == StarterDataSeeder.WALLET_CASH_ID &&
                        it.filter.categoryId == StarterDataSeeder.CAT_EXPENSE_FOOD_ID &&
                        it.filter.periodMode == LedgerPeriodMode.KINSENAS_FIRST &&
                        it.entries.size == 1
                }
                assertEquals(1, filtered.entries.size)
                assertEquals(
                    "In-memory query/filter changes must not re-subscribe Room DB transaction queries",
                    baselineQueries,
                    txQueryCount.get(),
                )
            } finally {
                collector.cancel()
            }
        } finally {
            store.clear()
            countedDb.close()
        }
    }

    @Test
    fun selectMonthAndWallet_setsMonthAndWalletAndResetsStaleFilters() = runBlocking {
        val nov2026 = YearMonth.of(2026, 11)
        viewModel.setQuery("stale")
        viewModel.setTypeFilter(HistoryTypeFilter.EXPENSES)
        viewModel.toggleCategoryFilter(StarterDataSeeder.CAT_EXPENSE_FOOD_ID)
        viewModel.setLabelFilter("lbl_1")
        viewModel.toggleDayFilter(LocalDate.of(2026, 12, 10).toEpochDay())
        viewModel.setPeriodMode(LedgerPeriodMode.KINSENAS_FIRST)
        viewModel.setSearchAllMonths(true)

        viewModel.selectMonthAndWallet(nov2026, StarterDataSeeder.WALLET_GCASH_ID)

        val state = viewModel.uiState.first {
            it.selectedMonth == nov2026 &&
                it.filter.walletId == StarterDataSeeder.WALLET_GCASH_ID &&
                it.filter.query.isEmpty()
        }
        assertEquals(nov2026, state.selectedMonth)
        assertEquals(StarterDataSeeder.WALLET_GCASH_ID, state.filter.walletId)
        assertEquals("", state.filter.query)
        assertEquals(HistoryTypeFilter.ALL, state.filter.type)
        assertNull(state.filter.categoryId)
        assertNull(state.filter.labelId)
        assertNull(state.filter.selectedEpochDay)
        assertEquals(LedgerPeriodMode.FULL_MONTH, state.filter.periodMode)
        assertEquals(false, state.filter.searchAllMonths)
    }

    @Test
    fun buildHistoryDateGroups_includesTransferFeesInDailyNet() = runBlocking {
        val dec12Millis = LocalDate.of(2026, 12, 12).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val entries = listOf(
            HistoryEntry.Single(
                id = "inc_1",
                type = TransactionType.INCOME,
                amountCentavos = 100_000L,
                walletId = StarterDataSeeder.WALLET_CASH_ID,
                walletName = "Cash",
                categoryId = StarterDataSeeder.CAT_INCOME_SALARY_ID,
                categoryName = "Salary",
                note = "",
                occurredAtMillis = dec12Millis,
                billOccurrenceId = null,
                debtPaymentId = null,
                transferGroupId = null,
            ),
            HistoryEntry.Single(
                id = "exp_1",
                type = TransactionType.EXPENSE,
                amountCentavos = 25_000L,
                walletId = StarterDataSeeder.WALLET_CASH_ID,
                walletName = "Cash",
                categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                categoryName = "Food",
                note = "",
                occurredAtMillis = dec12Millis,
                billOccurrenceId = null,
                debtPaymentId = null,
                transferGroupId = null,
            ),
            HistoryEntry.Transfer(
                transferGroupId = "tg_fee",
                fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
                fromWalletName = "GCash",
                toWalletId = StarterDataSeeder.WALLET_CASH_ID,
                toWalletName = "Cash",
                amountCentavos = 50_000L,
                feeCentavos = 1_500L,
                note = "Cash out",
                occurredAtMillis = dec12Millis,
            ),
        )

        val groups = buildHistoryDateGroups(entries, ZoneOffset.UTC)
        assertEquals(1, groups.size)
        // +100_000 (income) - 25_000 (expense) - 1_500 (transfer fee) = 73_500
        assertEquals(73_500L, groups.single().dayNetCentavos)

        // End-to-end through HistoryViewModel matches monthlySummary.netCentavos
        transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 1_500L,
            note = "Cash out",
            occurredAtMillis = dec12Millis,
        )
        val state = viewModel.uiState.first { it.dateGroups.isNotEmpty() }
        assertEquals(-1_500L, state.dateGroups.single().dayNetCentavos)
        assertEquals(state.monthlySummary.netCentavos, state.dateGroups.single().dayNetCentavos)
    }

    @Test
    fun deleteTransferGroup_emitsRestoreUndoActionAndRestoresBothLegsAndFee() = runBlocking {
        val dec12Millis = LocalDate.of(2026, 12, 12).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val groupId = transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 50_000L,
            feeCentavos = 1_500L,
            note = "Instapay",
            occurredAtMillis = dec12Millis,
        )

        val before = viewModel.uiState.first { state ->
            state.entries.any { it is HistoryEntry.Transfer && it.transferGroupId == groupId }
        }
        assertEquals(1, before.entries.size)

        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            feedbackBus.events.first()
        }

        assertTrue(viewModel.deleteTransferGroup(groupId).isSuccess)
        val afterDelete = viewModel.uiState.first { it.entries.isEmpty() }
        assertTrue(afterDelete.entries.isEmpty())

        val event = eventDeferred.await() as FeedbackEvent.ShowMessage
        assertEquals("Transfer deleted", event.message)
        val undoAction = event.undoAction as UndoAction.RestoreDeletedEntry

        PerformUndoUseCase(transactionRepository).invoke(undoAction)

        val restored = viewModel.uiState.first { state ->
            state.entries.any { it is HistoryEntry.Transfer && it.transferGroupId == groupId }
        }
        val transfer = restored.entries.single() as HistoryEntry.Transfer
        assertEquals(50_000L, transfer.amountCentavos)
        assertEquals(1_500L, transfer.feeCentavos)
    }

    @Test
    fun archiveRestoreAndPermanentlyDelete_flowsUpdateCountArchiveUiStateAndEmitExpectedFeedback() = runBlocking {
        val dec12Millis = LocalDate.of(2026, 12, 12).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val txId = transactionRepository.recordExpense(
            walletId = StarterDataSeeder.WALLET_CASH_ID,
            categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            amountCentavos = 18_000L,
            note = "Sisig",
            occurredAtMillis = dec12Millis,
        )
        val groupId = transactionRepository.recordTransfer(
            fromWalletId = StarterDataSeeder.WALLET_GCASH_ID,
            toWalletId = StarterDataSeeder.WALLET_CASH_ID,
            amountCentavos = 40_000L,
            feeCentavos = 1_500L,
            note = "Withdraw",
            occurredAtMillis = dec12Millis + 1_000L,
        )

        val before = viewModel.uiState.first { it.entries.size == 2 }
        assertEquals(0, before.archivedCount)

        // Archive single entry -> emits UndoAction.RestoreArchivedTransaction
        val archiveSingleEvent = async(start = CoroutineStart.UNDISPATCHED) { feedbackBus.events.first() }
        assertTrue(viewModel.archiveTransaction(txId).isSuccess)
        val singleFeedback = archiveSingleEvent.await() as FeedbackEvent.ShowMessage
        assertEquals("Entry archived", singleFeedback.message)
        assertEquals(UndoAction.RestoreArchivedTransaction(txId), singleFeedback.undoAction)

        // Undo restores single entry back to Ledger
        PerformUndoUseCase(transactionRepository).invoke(singleFeedback.undoAction!!)
        assertEquals(2, viewModel.uiState.first { it.entries.size == 2 && it.archivedCount == 0 }.entries.size)

        // Archive both single entry and transfer group -> archivedCount == 2 (transfer counts as 1)
        val reArchiveSingleEvent = async(start = CoroutineStart.UNDISPATCHED) { feedbackBus.events.first() }
        assertTrue(viewModel.archiveTransaction(txId).isSuccess)
        reArchiveSingleEvent.await()
        val archiveTransferEvent = async(start = CoroutineStart.UNDISPATCHED) { feedbackBus.events.first() }
        assertTrue(viewModel.archiveTransferGroup(groupId).isSuccess)
        val transferFeedback = archiveTransferEvent.await() as FeedbackEvent.ShowMessage
        assertEquals("Transfer archived", transferFeedback.message)
        assertEquals(UndoAction.RestoreArchivedTransferGroup(groupId), transferFeedback.undoAction)

        val ledgerAfterArchive = viewModel.uiState.first { it.entries.isEmpty() && it.archivedCount == 2 }
        assertEquals(2, ledgerAfterArchive.archivedCount)
        val archivedState = viewModel.archivedUiState.first { it.entries.size == 2 }
        assertEquals(2, archivedState.entries.size)

        // Restore transfer from archive -> returns to Ledger, 1 entry left in Archive
        val restoreEvent = async(start = CoroutineStart.UNDISPATCHED) { feedbackBus.events.first() }
        assertTrue(viewModel.restoreArchivedTransferGroup(groupId).isSuccess)
        val restoredFeedback = restoreEvent.await() as FeedbackEvent.ShowMessage
        assertEquals("Transfer restored", restoredFeedback.message)
        assertNull(restoredFeedback.undoAction)
        assertEquals(1, viewModel.uiState.first { it.entries.size == 1 && it.archivedCount == 1 }.archivedCount)

        // Permanently delete remaining archived single entry -> no undo, gone from DB
        val permDeleteEvent = async(start = CoroutineStart.UNDISPATCHED) { feedbackBus.events.first() }
        assertTrue(viewModel.permanentlyDeleteArchivedTransaction(txId).isSuccess)
        val permFeedback = permDeleteEvent.await() as FeedbackEvent.ShowMessage
        assertEquals("Entry permanently deleted", permFeedback.message)
        assertNull(permFeedback.undoAction)
        assertEquals(0, viewModel.archivedUiState.first { it.entries.isEmpty() }.entries.size)
        assertNull(database.transactionDao().getById(txId))

        // Archive transfer again, then permanentlyDeleteAllArchived -> empties archive with no undo
        val reArchiveTransferEvent = async(start = CoroutineStart.UNDISPATCHED) { feedbackBus.events.first() }
        assertTrue(viewModel.archiveTransferGroup(groupId).isSuccess)
        reArchiveTransferEvent.await()
        assertEquals(1, viewModel.archivedUiState.first { it.entries.size == 1 }.entries.size)
        val deleteAllEvent = async(start = CoroutineStart.UNDISPATCHED) { feedbackBus.events.first() }
        assertTrue(viewModel.permanentlyDeleteAllArchived().isSuccess)
        val deleteAllFeedback = deleteAllEvent.await() as FeedbackEvent.ShowMessage
        assertEquals("Deleted 1 archived entry", deleteAllFeedback.message)
        assertNull(deleteAllFeedback.undoAction)
        assertEquals(0, viewModel.archivedUiState.first { it.entries.isEmpty() }.entries.size)
    }
}
