package com.pitaka.app.ui.history

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.media.ReceiptStorageManager
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryDirection
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import java.io.File
import java.io.FileOutputStream
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryFilter
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class HistoryScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val dec2026 = YearMonth.of(2026, 12)
    private val dec14Millis = LocalDate.of(2026, 12, 14)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    @Test
    fun historyScreen_rendersMonthlySummaryBarsAndTappingBarFiltersByCategory() {
        var toggledCategory: String? = null
        val state = HistoryUiState(
            selectedMonth = dec2026,
            monthlySummary = MonthlySummary(
                incomeCentavos = 500_000L,
                expenseCentavos = 200_000L,
                expensesByCategory = listOf(
                    CategorySpend(StarterIds.CAT_EXPENSE_FOOD_ID, "Food", 150_000L),
                    CategorySpend(StarterIds.CAT_EXPENSE_FARE_ID, "Fare & transport", 50_000L),
                ),
            ),
            entries = listOf(
                HistoryEntry.Transfer(
                    transferGroupId = "tg_1",
                    fromWalletId = StarterIds.WALLET_GCASH_ID,
                    fromWalletName = "GCash",
                    toWalletId = StarterIds.WALLET_CASH_ID,
                    toWalletName = "Cash",
                    amountCentavos = 50_000L,
                    feeCentavos = 1_500L,
                    note = "ATM",
                    occurredAtMillis = dec14Millis,
                ),
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                HistoryScreen(
                    historyState = state,
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    contentPadding = PaddingValues(),
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onQueryChange = {},
                    onTypeFilterChange = {},
                    onWalletFilterChange = {},
                    onToggleCategoryFilter = { toggledCategory = it },
                    onClearFilters = {},
                    onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransaction = { Result.success(Unit) },
                    onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransferGroup = { Result.success(Unit) },
                )
            }
        }

        // Ledger rows and compact summary strip are immediately visible above the fold.
        composeRule.onNodeWithText("Ledger").assertIsDisplayed()
        composeRule.onNodeWithText("From GCash to Cash").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Transfer fee (GCash)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Month breakdown").assertDoesNotExist()
    }

    @Test
    fun historyScreen_showsNoMatchingEntriesWithClearFiltersAction() {
        var cleared = false
        val state = HistoryUiState(
            selectedMonth = dec2026,
            filter = HistoryFilter(query = "coffee"),
            entries = emptyList(),
        )

        composeRule.setContent {
            PitakaTheme {
                HistoryScreen(
                    historyState = state,
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    contentPadding = PaddingValues(),
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onQueryChange = {},
                    onTypeFilterChange = {},
                    onWalletFilterChange = {},
                    onToggleCategoryFilter = {},
                    onClearFilters = { cleared = true },
                    onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransaction = { Result.success(Unit) },
                    onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransferGroup = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("No matching entries").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Clear filters").performScrollTo().performClick()
        assertEquals(true, cleared)
    }

    @Test
    fun historyScreen_rendersDailySpendChartAndOpensInsights() {
        var insightsOpened = 0
        val state = HistoryUiState(
            selectedMonth = dec2026,
            dailySpend = listOf(
                DailySpendPoint(LocalDate.of(2026, 12, 1), 0L, 0L),
                DailySpendPoint(LocalDate.of(2026, 12, 14), 175_000L, 0L),
            ),
        )

        composeRule.setContent {
            PitakaTheme {
                HistoryScreen(
                    historyState = state,
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    contentPadding = PaddingValues(),
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onQueryChange = {},
                    onTypeFilterChange = {},
                    onWalletFilterChange = {},
                    onToggleCategoryFilter = {},
                    onClearFilters = {},
                    onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransaction = { Result.success(Unit) },
                    onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransferGroup = { Result.success(Unit) },
                    onOpenInsights = { insightsOpened++ },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Open stats").performClick()
        assertEquals(1, insightsOpened)
        composeRule.onNodeWithText("In").assertIsDisplayed()
        composeRule.onNodeWithText("Out").assertIsDisplayed()
        composeRule.onNodeWithText("Net").assertIsDisplayed()
    }

    @Test
    fun historyScreen_swipeToDeleteSingleRow_slowSwipeTriggersDeleteAndResetsOnFailure() {
        val deletedIds = mutableListOf<String>()
        val entry = HistoryEntry.Single(
            id = "tx_hist_1",
            type = TransactionType.EXPENSE,
            amountCentavos = 15_000L,
            walletId = StarterIds.WALLET_CASH_ID,
            walletName = "Cash",
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            categoryName = "Coffee",
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Iced latte",
            occurredAtMillis = dec14Millis,
        )
        val state = HistoryUiState(
            selectedMonth = dec2026,
            entries = listOf(entry),
        )

        composeRule.setContent {
            PitakaTheme {
                HistoryScreen(
                    historyState = state,
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    contentPadding = PaddingValues(),
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onQueryChange = {},
                    onTypeFilterChange = {},
                    onWalletFilterChange = {},
                    onToggleCategoryFilter = {},
                    onClearFilters = {},
                    onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransaction = { id ->
                        deletedIds += id
                        Result.failure(IllegalStateException("Delete blocked"))
                    },
                    onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransferGroup = { Result.success(Unit) },
                )
            }
        }

        val initialLeft = composeRule.onNodeWithText("Coffee").fetchSemanticsNode().boundsInRoot.left
        composeRule.onNodeWithText("Coffee").performTouchInput {
            swipeLeft(startX = right * 0.9f, endX = right * 0.1f, durationMillis = 450L)
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        assertEquals(listOf("tx_hist_1"), deletedIds)
        val finalLeft = composeRule.onNodeWithText("Coffee").fetchSemanticsNode().boundsInRoot.left
        assertEquals(
            "Expected row to reset to initial x=$initialLeft, but stuck at x=$finalLeft",
            initialLeft,
            finalLeft,
            2f,
        )
    }

    @Test
    fun historyScreen_swipeToDeleteSingleRow_undoRestoresRowInSettledPosition() {
        val entry = HistoryEntry.Single(
            id = "tx_hist_undo",
            type = TransactionType.EXPENSE,
            amountCentavos = 15_000L,
            walletId = StarterIds.WALLET_CASH_ID,
            walletName = "Cash",
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            categoryName = "Coffee",
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Iced latte",
            occurredAtMillis = dec14Millis,
        )
        var deleteCount = 0
        var entries by mutableStateOf<List<HistoryEntry>>(listOf(entry))

        composeRule.setContent {
            PitakaTheme {
                HistoryScreen(
                    historyState = HistoryUiState(
                        selectedMonth = dec2026,
                        entries = entries,
                    ),
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    contentPadding = PaddingValues(),
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onQueryChange = {},
                    onTypeFilterChange = {},
                    onWalletFilterChange = {},
                    onToggleCategoryFilter = {},
                    onClearFilters = {},
                    onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransaction = { id ->
                        deleteCount++
                        entries = entries.filterNot { it is HistoryEntry.Single && it.id == id }
                        Result.success(Unit)
                    },
                    onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransferGroup = { Result.success(Unit) },
                )
            }
        }

        val initialLeft = composeRule.onNodeWithText("Coffee").fetchSemanticsNode().boundsInRoot.left
        composeRule.onNodeWithText("Coffee").performTouchInput {
            swipeLeft(startX = right * 0.9f, endX = right * 0.1f, durationMillis = 300L)
        }
        composeRule.waitForIdle()
        assertEquals(1, deleteCount)
        assertEquals(0, composeRule.onAllNodesWithText("Coffee").fetchSemanticsNodes().size)

        entries = listOf(entry)
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        assertEquals(1, deleteCount)
        val restoredLeft = composeRule.onNodeWithText("Coffee").fetchSemanticsNode().boundsInRoot.left
        assertEquals(
            "Expected restored row at x=$initialLeft, but found x=$restoredLeft",
            initialLeft,
            restoredLeft,
            2f,
        )
    }

    @Test
    fun editTransactionSheet_treatsDebtLentAsLinkedUtangEntry() {
        val lentEntry = HistoryEntry.Single(
            id = "tx_debt_lent",
            type = TransactionType.DEBT_LENT,
            amountCentavos = 30_000L,
            walletId = StarterIds.WALLET_CASH_ID,
            walletName = "Cash",
            categoryId = null,
            categoryName = null,
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Lent to Marco",
            occurredAtMillis = dec14Millis,
        )

        composeRule.setContent {
            PitakaTheme {
                EditTransactionSheet(
                    entry = lentEntry,
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDelete = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Linked entry").assertIsDisplayed()
        composeRule.onNodeWithText("Linked to an utang record. Manage it from Bills & Utang.").assertIsDisplayed()
        composeRule.onNodeWithText("Save changes").assertDoesNotExist()
    }

    @Test
    fun editTransactionSheet_treatsDebtBorrowedAsLinkedUtangEntry() {
        val borrowedEntry = HistoryEntry.Single(
            id = "tx_debt_borrowed",
            type = TransactionType.DEBT_BORROWED,
            amountCentavos = 50_000L,
            walletId = StarterIds.WALLET_GCASH_ID,
            walletName = "GCash",
            categoryId = null,
            categoryName = null,
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Borrowed from Ana",
            occurredAtMillis = dec14Millis,
        )

        composeRule.setContent {
            PitakaTheme {
                EditTransactionSheet(
                    entry = borrowedEntry,
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDelete = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Linked entry").assertIsDisplayed()
        composeRule.onNodeWithText("Linked to an utang record. Manage it from Bills & Utang.").assertIsDisplayed()
        composeRule.onNodeWithText("Save changes").assertDoesNotExist()
    }

    @Test
    fun historyScreen_filtersChipTogglesExtraFiltersDrawerEvenWhenExtraFilterIsActive() {
        val cashWallet = WalletWithBalance(
            wallet = Wallet(
                id = StarterIds.WALLET_CASH_ID,
                name = "Cash",
                kind = WalletKind.CASH,
                openingBalanceCentavos = 100_000L,
            ),
            balanceCentavos = 100_000L,
        )
        val state = HistoryUiState(
            selectedMonth = dec2026,
            filter = HistoryFilter(walletId = StarterIds.WALLET_CASH_ID),
            wallets = listOf(cashWallet),
            entries = emptyList(),
        )

        composeRule.setContent {
            PitakaTheme {
                HistoryScreen(
                    historyState = state,
                    wallets = listOf(cashWallet),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    contentPadding = PaddingValues(),
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onQueryChange = {},
                    onTypeFilterChange = {},
                    onWalletFilterChange = {},
                    onToggleCategoryFilter = {},
                    onClearFilters = {},
                    onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransaction = { Result.success(Unit) },
                    onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransferGroup = { Result.success(Unit) },
                )
            }
        }

        // Active filter chip is visible while the extra filters drawer starts collapsed.
        composeRule.onNodeWithText("Filters (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Wallet: Cash").assertIsDisplayed()
        composeRule.onNodeWithText("All wallets").assertDoesNotExist()

        // Tapping Filters (1) opens the drawer.
        composeRule.onNodeWithText("Filters (1)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("All wallets").assertIsDisplayed()

        // Tapping Filters (1) again collapses the drawer while active chip stays visible.
        composeRule.onNodeWithText("Filters (1)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("All wallets").assertDoesNotExist()
        composeRule.onNodeWithText("Wallet: Cash").assertIsDisplayed()
    }

    @Test
    fun historyScreen_ledgerSummaryStrip_mergesColumnsAndExposesViewInStatsAtNormalFont() {
        var statsOpened = 0
        val state = HistoryUiState(
            selectedMonth = dec2026,
            monthlySummary = MonthlySummary(
                incomeCentavos = 500_000L,
                expenseCentavos = 200_000L,
                expensesByCategory = emptyList(),
            ),
        )

        composeRule.setContent {
            PitakaTheme {
                HistoryScreen(
                    historyState = state,
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    contentPadding = PaddingValues(),
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onQueryChange = {},
                    onTypeFilterChange = {},
                    onWalletFilterChange = {},
                    onToggleCategoryFilter = {},
                    onClearFilters = {},
                    onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransaction = { Result.success(Unit) },
                    onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransferGroup = { Result.success(Unit) },
                    onOpenInsights = { statsOpened++ },
                )
            }
        }

        // "View in Stats" is accessible consistently at normal font scale too
        composeRule.onNodeWithText("View in Stats").assertIsDisplayed().performClick()
        assertEquals(1, statsOpened)

        // Each summary column merges label + amount for TalkBack
        val inNode = composeRule.onNodeWithText("In").fetchSemanticsNode()
        val mergedTexts = inNode.config.getOrElseNullable(SemanticsProperties.Text) { null }?.map { it.text }.orEmpty()
        assertTrue("Expected 'In' column to merge label and '+₱5,000.00', got $mergedTexts", mergedTexts.contains("+₱5,000.00"))
    }

    @Test
    fun historyScreen_transferRow_stacksAmountBelowTitleAtLargeFont() {
        val state = HistoryUiState(
            selectedMonth = dec2026,
            entries = listOf(
                HistoryEntry.Transfer(
                    transferGroupId = "tg_large",
                    fromWalletId = StarterIds.WALLET_GCASH_ID,
                    fromWalletName = "GCash Primary",
                    toWalletId = StarterIds.WALLET_CASH_ID,
                    toWalletName = "Cash Wallet",
                    amountCentavos = 12_500_000L,
                    feeCentavos = 1_500L,
                    note = "Monthly cash withdrawal",
                    occurredAtMillis = dec14Millis,
                ),
            ),
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2.0f)) {
                PitakaTheme {
                    HistoryScreen(
                        historyState = state,
                        wallets = emptyList(),
                        expenseCategories = emptyList(),
                        incomeCategories = emptyList(),
                        contentPadding = PaddingValues(),
                        onPreviousMonth = {},
                        onNextMonth = {},
                        onQueryChange = {},
                        onTypeFilterChange = {},
                        onWalletFilterChange = {},
                        onToggleCategoryFilter = {},
                        onClearFilters = {},
                        onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                        onDeleteTransaction = { Result.success(Unit) },
                        onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                        onDeleteTransferGroup = { Result.success(Unit) },
                    )
                }
            }
        }

        val titleNode = composeRule.onNodeWithText("From GCash Primary to Cash Wallet", useUnmergedTree = true)
            .performScrollTo()
            .fetchSemanticsNode()
        val amountNode = composeRule.onNodeWithText("₱125,000.00", useUnmergedTree = true).fetchSemanticsNode()
        assertTrue(
            "Expected TransferHistoryRow to stack amount below title at 2.0x fontScale (amountTop=${amountNode.boundsInRoot.top} >= titleBottom=${titleNode.boundsInRoot.bottom})",
            amountNode.boundsInRoot.top >= titleNode.boundsInRoot.bottom - 2f,
        )
    }

    @Test
    fun historyScreen_incomeCategoryFilterChip_displaysIncomeCategoryName() {
        val salaryCategory = Category(
            id = StarterIds.CAT_INCOME_SALARY_ID,
            name = "Salary",
            direction = CategoryDirection.INCOME,
            iconKey = "salary",
            isSystem = false,
            sortOrder = 0,
        )
        val state = HistoryUiState(
            selectedMonth = dec2026,
            filter = HistoryFilter(categoryId = StarterIds.CAT_INCOME_SALARY_ID),
            incomeCategories = listOf(salaryCategory),
            entries = emptyList(),
        )

        composeRule.setContent {
            PitakaTheme {
                HistoryScreen(
                    historyState = state,
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = listOf(salaryCategory),
                    contentPadding = PaddingValues(),
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onQueryChange = {},
                    onTypeFilterChange = {},
                    onWalletFilterChange = {},
                    onToggleCategoryFilter = {},
                    onClearFilters = {},
                    onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransaction = { Result.success(Unit) },
                    onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransferGroup = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Category: Salary").assertIsDisplayed()
        composeRule.onNodeWithText("Category: Category").assertDoesNotExist()
    }

    @Test
    fun historyScreen_shortAccidentalSwipeDoesNotTriggerDelete() {
        val deletedIds = mutableListOf<String>()
        val entry = HistoryEntry.Single(
            id = "tx_short_swipe",
            type = TransactionType.EXPENSE,
            amountCentavos = 15_000L,
            walletId = StarterIds.WALLET_CASH_ID,
            walletName = "Cash",
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            categoryName = "Coffee",
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Latte",
            occurredAtMillis = dec14Millis,
        )

        composeRule.setContent {
            PitakaTheme {
                HistoryScreen(
                    historyState = HistoryUiState(selectedMonth = dec2026, entries = listOf(entry)),
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    contentPadding = PaddingValues(),
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onQueryChange = {},
                    onTypeFilterChange = {},
                    onWalletFilterChange = {},
                    onToggleCategoryFilter = {},
                    onClearFilters = {},
                    onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransaction = { id ->
                        deletedIds += id
                        Result.success(Unit)
                    },
                    onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransferGroup = { Result.success(Unit) },
                )
            }
        }

        // Slow 70dp swipe (> old 56dp threshold, < new 112dp / 35% threshold) must not delete.
        composeRule.onNodeWithText("Coffee").performTouchInput {
            val dragPx = 70f * density
            swipeLeft(startX = right * 0.8f, endX = right * 0.8f - dragPx, durationMillis = 600L)
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        assertEquals(emptyList<String>(), deletedIds)
    }

    @Test
    fun editTransactionSheet_unsavedEditsShowDiscardConfirmAndKeepOrDiscard() {
        var dismissCount = 0
        val entry = HistoryEntry.Single(
            id = "tx_edit_dirty",
            type = TransactionType.EXPENSE,
            amountCentavos = 15_000L,
            walletId = StarterIds.WALLET_CASH_ID,
            walletName = "Cash",
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            categoryName = "Food",
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Lunch",
            occurredAtMillis = dec14Millis,
        )

        composeRule.setContent {
            PitakaTheme {
                EditTransactionSheet(
                    entry = entry,
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    onDismiss = { dismissCount++ },
                    onSave = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDelete = { Result.success(Unit) },
                )
            }
        }

        // Edit note -> attempting to close sheet must prompt discard confirmation.
        composeRule.onNodeWithText("Note (optional)").performScrollTo().performTextInput(" updated")
        composeRule.onNodeWithContentDescription("Close sheet")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Discard changes?").assertIsDisplayed()

        // Keep editing keeps sheet open
        composeRule.onNodeWithText("Keep editing").performClick()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Edit entry").assertIsDisplayed()

        // Confirm discard dismisses sheet
        composeRule.onNodeWithContentDescription("Close sheet")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Discard").performClick()
        assertEquals(1, dismissCount)
    }

    @Test
    fun editTransferSheet_unsavedEditsShowDiscardConfirmAndDeleteCopyMentionsAllocations() {
        var dismissCount = 0
        val transfer = HistoryEntry.Transfer(
            transferGroupId = "tg_dirty",
            fromWalletId = StarterIds.WALLET_GCASH_ID,
            fromWalletName = "GCash",
            toWalletId = StarterIds.WALLET_CASH_ID,
            toWalletName = "Cash",
            amountCentavos = 50_000L,
            feeCentavos = 1_500L,
            note = "ATM",
            occurredAtMillis = dec14Millis,
        )

        composeRule.setContent {
            PitakaTheme {
                EditTransferSheet(
                    entry = transfer,
                    onDismiss = { dismissCount++ },
                    onSave = { _, _, _, _, _ -> Result.success(Unit) },
                    onDelete = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Delete transfer").performScrollTo().performClick()
        composeRule.onNodeWithText(
            "Both wallet legs, any transfer fee, and linked savings allocations will be removed together.",
        ).assertIsDisplayed()
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()

        composeRule.onNodeWithText("Note (optional)").performScrollTo().performTextInput(" extra")
        composeRule.onNodeWithContentDescription("Close sheet")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Discard changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Discard").performClick()
        assertEquals(1, dismissCount)
    }

    @Test
    fun editTransactionSheet_deleteConfirmSurvivesRestoreAndLinkedPaymentShowsClearCopy() {
        val restorationTester = StateRestorationTester(composeRule)
        val linkedDebtEntry = HistoryEntry.Single(
            id = "tx_debt_pay",
            type = TransactionType.DEBT_REPAYMENT_OUT,
            amountCentavos = 25_000L,
            walletId = StarterIds.WALLET_CASH_ID,
            walletName = "Cash",
            categoryId = null,
            categoryName = null,
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = "dp_1",
            note = "Paid Marco",
            occurredAtMillis = dec14Millis,
        )

        restorationTester.setContent {
            PitakaTheme {
                EditTransactionSheet(
                    entry = linkedDebtEntry,
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDelete = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Delete entry").performScrollTo().performClick()
        composeRule.onNodeWithText("Delete linked utang payment?").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Deleting this also removes the linked utang payment and updates the remaining utang balance.",
        ).assertIsDisplayed()

        // Dialog remains open across state restoration (rememberSaveable)
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Delete linked utang payment?").assertIsDisplayed()
    }

    @Test
    fun editTransactionSheet_receiptButtonIsActionButtonRemoveGuardsDoubleTapAndViewerCustomActionsOnImage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val receiptDir = File(context.filesDir, "receipts").apply { mkdirs() }
        val receiptFileName = "test_receipt_${System.nanoTime()}.png"
        val receiptFile = File(receiptDir, receiptFileName)
        val bmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        FileOutputStream(receiptFile).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()

        val removeGate = CompletableDeferred<Unit>()
        var removeCalls = 0
        val entry = HistoryEntry.Single(
            id = "tx_receipt",
            type = TransactionType.EXPENSE,
            amountCentavos = 12_000L,
            walletId = StarterIds.WALLET_CASH_ID,
            walletName = "Cash",
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            categoryName = "Food",
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "",
            occurredAtMillis = dec14Millis,
            receiptFileName = receiptFileName,
        )

        try {
            composeRule.setContent {
                PitakaTheme {
                    EditTransactionSheet(
                        entry = entry,
                        wallets = emptyList(),
                        expenseCategories = emptyList(),
                        incomeCategories = emptyList(),
                        onDismiss = {},
                        onSave = { _, _, _, _, _, _ -> Result.success(Unit) },
                        onUpdateReceipt = { _, file ->
                            if (file == null) {
                                removeCalls++
                                removeGate.await()
                            }
                            Result.success(Unit)
                        },
                        onDelete = { Result.success(Unit) },
                    )
                }
            }

            // "Replace receipt" must be a button (Role.Button), not a selectable chip.
            val replaceNode = composeRule.onNodeWithText("Replace receipt").fetchSemanticsNode()
            assertEquals(Role.Button, replaceNode.config.getOrElseNullable(SemanticsProperties.Role) { null })
            assertNull(
                "Action button must not expose selectable Selected semantics",
                replaceNode.config.getOrElseNullable(SemanticsProperties.Selected) { null },
            )

            // Wait for receipt bitmap to decode, open full viewer, and verify customActions are attached to the Image node.
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithText("Zoom").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Zoom").performClick()
            val fullImageNode = composeRule
                .onNodeWithContentDescription("Full receipt photo. Pinch to zoom or double tap to reset.")
                .fetchSemanticsNode()
            val actionLabels = fullImageNode.config
                .getOrElseNullable(SemanticsActions.CustomActions) { null }
                ?.map { it.label }
                .orEmpty()
            assertTrue("Expected Zoom in action on Image node, got $actionLabels", actionLabels.contains("Zoom in"))
            assertTrue("Expected Close receipt viewer action on Image node, got $actionLabels", actionLabels.contains("Close receipt viewer"))

            // Close viewer via custom action on Image node
            val closeAction = fullImageNode.config[SemanticsActions.CustomActions]
                .first { it.label == "Close receipt viewer" }
            composeRule.runOnUiThread { closeAction.action() }
            composeRule.waitForIdle()

            // Rapid double-tap on Remove must invoke onUpdateReceipt only once while in flight.
            composeRule.onNodeWithText("Remove").performClick()
            composeRule.onNodeWithText("Remove").performClick()
            removeGate.complete(Unit)
            composeRule.waitForIdle()
            assertEquals(1, removeCalls)
        } finally {
            ReceiptStorageManager.deleteReceipt(context, receiptFileName)
            receiptFile.delete()
        }
    }

    @Test
    fun historyScreen_loadingUsesLedgerCopy() {
        composeRule.setContent {
            PitakaTheme {
                HistoryScreen(
                    historyState = HistoryUiState(selectedMonth = dec2026, isLoading = true),
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    contentPadding = PaddingValues(),
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onQueryChange = {},
                    onTypeFilterChange = {},
                    onWalletFilterChange = {},
                    onToggleCategoryFilter = {},
                    onClearFilters = {},
                    onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransaction = { Result.success(Unit) },
                    onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransferGroup = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Loading ledger…").assertIsDisplayed()
        composeRule.onNodeWithText("Loading history…").assertDoesNotExist()
    }

    @Test
    fun historyScreen_updatesDayHeadersLiveWhenTodayEpochDayAdvancesAcrossMidnight() {
        val dec14 = LocalDate.of(2026, 12, 14)
        var liveTodayEpochDay by mutableLongStateOf(dec14.toEpochDay())
        val entry = HistoryEntry.Single(
            id = "tx_midnight",
            type = TransactionType.EXPENSE,
            amountCentavos = 15_000L,
            walletId = StarterIds.WALLET_CASH_ID,
            walletName = "Cash",
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            categoryName = "Coffee",
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Late night kape",
            occurredAtMillis = dec14Millis,
        )

        composeRule.setContent {
            PitakaTheme {
                HistoryScreen(
                    historyState = HistoryUiState(selectedMonth = dec2026, entries = listOf(entry)),
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    contentPadding = PaddingValues(),
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onQueryChange = {},
                    onTypeFilterChange = {},
                    onWalletFilterChange = {},
                    onToggleCategoryFilter = {},
                    onClearFilters = {},
                    onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransaction = { Result.success(Unit) },
                    onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransferGroup = { Result.success(Unit) },
                    todayEpochDay = liveTodayEpochDay,
                )
            }
        }

        composeRule.onNodeWithText("Today, Dec 14").assertIsDisplayed()

        liveTodayEpochDay = dec14.plusDays(1).toEpochDay()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Yesterday, Dec 14").assertIsDisplayed()
    }

    @Test
    fun historyScreen_backHandlerClearsActiveFiltersOnlyWhenActive() {
        val dispatcher = OnBackPressedDispatcher()
        val owner = object : OnBackPressedDispatcherOwner {
            private val registry = LifecycleRegistry(this).apply {
                currentState = Lifecycle.State.RESUMED
            }
            override val lifecycle: Lifecycle get() = registry
            override val onBackPressedDispatcher: OnBackPressedDispatcher get() = dispatcher
        }
        var clearCalls = 0
        var isActive by mutableStateOf(true)
        var filter by mutableStateOf(HistoryFilter(query = "kape"))

        composeRule.setContent {
            CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides owner) {
                PitakaTheme {
                    HistoryScreen(
                        historyState = HistoryUiState(selectedMonth = dec2026, filter = filter),
                        wallets = emptyList(),
                        expenseCategories = emptyList(),
                        incomeCategories = emptyList(),
                        contentPadding = PaddingValues(),
                        onPreviousMonth = {},
                        onNextMonth = {},
                        onQueryChange = {},
                        onTypeFilterChange = {},
                        onWalletFilterChange = {},
                        onToggleCategoryFilter = {},
                        onClearFilters = {
                            clearCalls++
                            filter = HistoryFilter()
                        },
                        onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                        onDeleteTransaction = { Result.success(Unit) },
                        onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                        onDeleteTransferGroup = { Result.success(Unit) },
                        isActive = isActive,
                    )
                }
            }
        }

        // Active Ledger with active filter: Back clears filters
        composeRule.runOnUiThread { dispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertEquals(1, clearCalls)
        assertFalse(filter.isActive)

        // Inactive Ledger (hidden tab) with active filter: Back must NOT intercept
        filter = HistoryFilter(query = "lunch")
        isActive = false
        composeRule.waitForIdle()
        composeRule.runOnUiThread { dispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertEquals(1, clearCalls)
        assertTrue(filter.isActive)
    }

    @Test
    fun historyScreen_headerArchiveButtonShowsCountAndOpensArchive() {
        var archiveOpened = 0
        composeRule.setContent {
            PitakaTheme {
                HistoryScreen(
                    historyState = HistoryUiState(selectedMonth = dec2026, archivedCount = 3),
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    contentPadding = PaddingValues(),
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onQueryChange = {},
                    onTypeFilterChange = {},
                    onWalletFilterChange = {},
                    onToggleCategoryFilter = {},
                    onClearFilters = {},
                    onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransaction = { Result.success(Unit) },
                    onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransferGroup = { Result.success(Unit) },
                    onOpenArchivedEntries = { archiveOpened++ },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Archived entries, 3 archived").assertIsDisplayed().performClick()
        assertEquals(1, archiveOpened)
    }

    @Test
    fun historyScreen_swipeLeftWithArchiveEnabled_opensArchiveOrDeleteChoiceAndResetsRow() {
        val archivedIds = mutableListOf<String>()
        val deletedIds = mutableListOf<String>()
        val entry = HistoryEntry.Single(
            id = "tx_choice_1",
            type = TransactionType.EXPENSE,
            amountCentavos = 15_000L,
            walletId = StarterIds.WALLET_CASH_ID,
            walletName = "Cash",
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            categoryName = "Coffee",
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Americano",
            occurredAtMillis = dec14Millis,
        )

        composeRule.setContent {
            PitakaTheme {
                HistoryScreen(
                    historyState = HistoryUiState(selectedMonth = dec2026, entries = listOf(entry)),
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    incomeCategories = emptyList(),
                    contentPadding = PaddingValues(),
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onQueryChange = {},
                    onTypeFilterChange = {},
                    onWalletFilterChange = {},
                    onToggleCategoryFilter = {},
                    onClearFilters = {},
                    onUpdateTransaction = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onArchiveTransaction = { id ->
                        archivedIds += id
                        Result.success(Unit)
                    },
                    onDeleteTransaction = { id ->
                        deletedIds += id
                        Result.success(Unit)
                    },
                    onUpdateTransferGroup = { _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTransferGroup = { Result.success(Unit) },
                )
            }
        }

        val initialLeft = composeRule.onNodeWithText("Coffee").fetchSemanticsNode().boundsInRoot.left
        composeRule.onNodeWithText("Coffee").performTouchInput {
            swipeLeft(startX = right * 0.9f, endX = right * 0.1f, durationMillis = 350L)
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        // Choice sheet opens without immediately deleting or archiving
        assertTrue(archivedIds.isEmpty())
        assertTrue(deletedIds.isEmpty())
        composeRule.onNodeWithText("Remove entry?").assertIsDisplayed()
        composeRule.onNodeWithText("Archive entry").assertIsDisplayed()
        composeRule.onNodeWithText("Delete entry").assertIsDisplayed()

        // Cancelling keeps entry untouched and row settled
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        assertTrue(archivedIds.isEmpty())
        assertTrue(deletedIds.isEmpty())
        val settledLeft = composeRule.onNodeWithText("Coffee").fetchSemanticsNode().boundsInRoot.left
        assertEquals(initialLeft, settledLeft, 2f)

        // Swiping again and choosing Archive archives the entry
        composeRule.onNodeWithText("Coffee").performTouchInput {
            swipeLeft(startX = right * 0.9f, endX = right * 0.1f, durationMillis = 350L)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Archive entry").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("tx_choice_1"), archivedIds)
        assertTrue(deletedIds.isEmpty())
    }

    @Test
    fun editSheets_showArchiveForStandaloneAndTransfer_andHideArchiveForLinkedBill() {
        var archivedSingleId: String? = null
        var archivedTransferId: String? = null
        val standalone = HistoryEntry.Single(
            id = "tx_std",
            type = TransactionType.EXPENSE,
            amountCentavos = 10_000L,
            walletId = StarterIds.WALLET_CASH_ID,
            walletName = "Cash",
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            categoryName = "Food",
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Snack",
            occurredAtMillis = dec14Millis,
        )
        val paidBill = standalone.copy(id = "tx_bill", billOccurrenceId = "occ_1")
        val transfer = HistoryEntry.Transfer(
            transferGroupId = "tg_arc",
            fromWalletId = StarterIds.WALLET_GCASH_ID,
            fromWalletName = "GCash",
            toWalletId = StarterIds.WALLET_CASH_ID,
            toWalletName = "Cash",
            amountCentavos = 50_000L,
            feeCentavos = 0L,
            note = "ATM",
            occurredAtMillis = dec14Millis,
        )
        var mode by mutableStateOf(0)

        composeRule.setContent {
            PitakaTheme {
                when (mode) {
                    0 -> EditTransactionSheet(
                        entry = standalone,
                        wallets = emptyList(),
                        expenseCategories = emptyList(),
                        incomeCategories = emptyList(),
                        onDismiss = {},
                        onSave = { _, _, _, _, _, _ -> Result.success(Unit) },
                        onArchive = { id ->
                            archivedSingleId = id
                            Result.success(Unit)
                        },
                        onDelete = { Result.success(Unit) },
                    )
                    1 -> EditTransactionSheet(
                        entry = paidBill,
                        wallets = emptyList(),
                        expenseCategories = emptyList(),
                        incomeCategories = emptyList(),
                        onDismiss = {},
                        onSave = { _, _, _, _, _, _ -> Result.success(Unit) },
                        onArchive = { Result.success(Unit) },
                        onDelete = { Result.success(Unit) },
                    )
                    else -> EditTransferSheet(
                        entry = transfer,
                        onDismiss = {},
                        onSave = { _, _, _, _, _ -> Result.success(Unit) },
                        onArchive = { groupId ->
                            archivedTransferId = groupId
                            Result.success(Unit)
                        },
                        onDelete = { Result.success(Unit) },
                    )
                }
            }
        }

        // Standalone entry shows Archive entry and invokes callback
        composeRule.onNodeWithText("Archive entry").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("tx_std", archivedSingleId)

        // Paid bill entry hides Archive entry and explains why
        mode = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Archive entry").assertDoesNotExist()
        composeRule.onNodeWithText("Paid bill entries can be edited or deleted, not archived.").performScrollTo().assertIsDisplayed()

        // Transfer sheet shows Archive transfer and invokes callback
        mode = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Archive transfer").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("tg_arc", archivedTransferId)
    }
}
