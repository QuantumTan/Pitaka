package com.pitaka.app.ui.history

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryFilter
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.TransactionType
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

        // Ledger rows are immediately visible above the fold; expand month breakdown to filter.
        composeRule.onNodeWithText("From GCash to Cash").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Transfer fee (GCash)").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Month breakdown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Show").performClick()
        composeRule.onNodeWithText("Food").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(StarterIds.CAT_EXPENSE_FOOD_ID, toggledCategory)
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

        composeRule.onNodeWithContentDescription("Open insights").performClick()
        assertEquals(1, insightsOpened)
        composeRule.onNodeWithText("Month breakdown").assertIsDisplayed()
        composeRule.onNodeWithText("Show").performClick()
        composeRule.onNodeWithText("Spent ₱1,750.00").assertIsDisplayed()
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
}
