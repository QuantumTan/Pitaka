package com.pitaka.app.ui.history

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryFilter
import com.pitaka.app.domain.model.MonthlySummary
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

        // Ledger rows are immediately visible above the fold; expand category breakdown to filter.
        composeRule.onNodeWithText("Transfer · GCash → Cash").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Transfer fee · GCash").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Spending by category").performScrollTo().assertIsDisplayed()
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
        composeRule.onNodeWithText("Daily spending").assertIsDisplayed()
        composeRule.onNodeWithText("Show").performClick()
        composeRule.onNodeWithText("Out ₱1,750.00").assertIsDisplayed()
    }
}
