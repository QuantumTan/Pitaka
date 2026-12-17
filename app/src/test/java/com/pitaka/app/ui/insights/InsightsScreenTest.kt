package com.pitaka.app.ui.insights

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.InsightsOverview
import com.pitaka.app.domain.model.InsightsRange
import com.pitaka.app.domain.model.MonthlyCashFlowPoint
import com.pitaka.app.domain.model.MonthlySummary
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class InsightsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val dec2026 = YearMonth.of(2026, 12)

    @Test
    fun insightsScreen_populatedStateHandlesRangeWalletAndHistoryActions() {
        var selectedRange: InsightsRange? = null
        var selectedWallet: String? = null
        var openedHistoryMonth: YearMonth? = null

        val series = listOf(
            MonthlyCashFlowPoint(YearMonth.of(2026, 11), 500_000L, 250_000L),
            MonthlyCashFlowPoint(dec2026, 800_000L, 300_000L),
        )
        val state = InsightsUiState(
            range = InsightsRange.SIX_MONTHS,
            anchorMonth = dec2026,
            selectedMonth = dec2026,
            wallets = listOf(
                WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 0L), 500_000L),
            ),
            overview = InsightsOverview(
                range = InsightsRange.SIX_MONTHS,
                anchorMonth = dec2026,
                selectedMonth = dec2026,
                monthlySeries = series,
                averageMonthlyExpenseCentavos = 275_000L,
                totalIncomeCentavos = 1_300_000L,
                totalExpenseCentavos = 550_000L,
                selectedMonthSummary = MonthlySummary(
                    incomeCentavos = 800_000L,
                    expenseCentavos = 300_000L,
                    expensesByCategory = listOf(
                        CategorySpend("cat_food", "Food", 300_000L),
                    ),
                ),
                selectedMonthDailySpend = listOf(
                    DailySpendPoint(LocalDate.of(2026, 12, 14), 300_000L, 0L),
                ),
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                InsightsScreen(
                    state = state,
                    onBack = {},
                    onSelectRange = { selectedRange = it },
                    onSelectMonth = {},
                    onPreviousAnchorMonth = {},
                    onNextAnchorMonth = {},
                    onSelectWalletFilter = { selectedWallet = it },
                    onOpenMonthInHistory = { openedHistoryMonth = it },
                )
            }
        }

        composeRule.onNodeWithText("Insights").assertIsDisplayed()
        composeRule.onNodeWithText("12M").assertIsDisplayed().performClick()
        assertEquals(InsightsRange.TWELVE_MONTHS, selectedRange)

        composeRule.onNodeWithText("Cash").assertIsDisplayed().performClick()
        assertEquals("w_cash", selectedWallet)

        composeRule.onNodeWithText("Open Dec in History").performScrollTo().performClick()
        assertEquals(dec2026, openedHistoryMonth)

        composeRule.onNodeWithText("Food").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun insightsScreen_emptyStateDisplaysPrompt() {
        val emptyState = InsightsUiState(
            anchorMonth = dec2026,
            selectedMonth = dec2026,
        )

        composeRule.setContent {
            PitakaTheme {
                InsightsScreen(
                    state = emptyState,
                    onBack = {},
                    onSelectRange = {},
                    onSelectMonth = {},
                    onPreviousAnchorMonth = {},
                    onNextAnchorMonth = {},
                    onSelectWalletFilter = {},
                    onOpenMonthInHistory = {},
                )
            }
        }

        composeRule.onNodeWithText("No cashflow data yet").assertIsDisplayed()
    }

    @Test
    fun insightsScreen_budgetsSectionDisplaysSingleMonthHeaderInsteadOfMultiMonthRange() {
        val state = InsightsUiState(
            range = InsightsRange.SIX_MONTHS,
            anchorMonth = dec2026,
            selectedMonth = dec2026,
        )

        composeRule.setContent {
            PitakaTheme {
                InsightsScreen(
                    state = state,
                    onBack = {},
                    onSelectRange = {},
                    onSelectMonth = {},
                    onPreviousAnchorMonth = {},
                    onNextAnchorMonth = {},
                    onSelectWalletFilter = {},
                    onOpenMonthInHistory = {},
                    initialSection = InsightsSection.BUDGETS,
                )
            }
        }

        composeRule.onNodeWithText("December 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Jul 2026 – Dec 2026").assertDoesNotExist()
    }
}
