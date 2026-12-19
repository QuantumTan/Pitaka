package com.pitaka.app.ui.stats

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.pitaka.app.domain.calculator.BalanceTrendPoint
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.InsightsOverview
import com.pitaka.app.domain.model.InsightsRange
import com.pitaka.app.domain.model.MonthlyCashFlowPoint
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.insights.InsightsUiState
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class StatsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun statsScreen_switchesAcrossCashFlowSpendingBalanceAndOutlook() {
        var openedMonthInLedger: YearMonth? = null
        val ym = YearMonth.of(2026, 12)
        val state = InsightsUiState(
            range = InsightsRange.SIX_MONTHS,
            anchorMonth = ym,
            selectedMonth = ym,
            wallets = listOf(
                WalletWithBalance(
                    wallet = Wallet("w_cash", "Cash", WalletKind.CASH, 100_000L, false, 0),
                    balanceCentavos = 150_000L,
                ),
                WalletWithBalance(
                    wallet = Wallet("w_sav", "Alkansya", WalletKind.SAVINGS, 200_000L, false, 1),
                    balanceCentavos = 250_000L,
                ),
            ),
            overview = InsightsOverview(
                range = InsightsRange.SIX_MONTHS,
                anchorMonth = ym,
                selectedMonth = ym,
                monthlySeries = listOf(
                    MonthlyCashFlowPoint(ym, 500_000L, 200_000L),
                ),
                averageMonthlyExpenseCentavos = 200_000L,
                totalIncomeCentavos = 500_000L,
                totalExpenseCentavos = 200_000L,
                selectedMonthSummary = MonthlySummary(
                    incomeCentavos = 500_000L,
                    expenseCentavos = 200_000L,
                    expensesByCategory = listOf(
                        CategorySpend("cat_food", "Food", 200_000L),
                    ),
                ),
                selectedMonthDailySpend = emptyList(),
            ),
            isLoading = false,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                StatsScreen(
                    state = state,
                    outlook = StatsOutlookSnapshot(
                        unpaidBillsTotalCentavos = 50_000L,
                        overdueBillsCount = 1,
                        iOweTotalCentavos = 30_000L,
                        owedToMeTotalCentavos = 80_000L,
                        activeRoutineCount = 2,
                    ),
                    contentPadding = PaddingValues(),
                    onSelectRange = {},
                    onSelectMonth = {},
                    onPreviousAnchorMonth = {},
                    onNextAnchorMonth = {},
                    onSelectWalletFilter = {},
                    onOpenMonthInLedger = { openedMonthInLedger = it },
                )
            }
        }

        composeRule.onNodeWithText("Stats").assertIsDisplayed()
        composeRule.onNodeWithText("Open Dec in Ledger").performClick()
        assertEquals(ym, openedMonthInLedger)

        composeRule.onNodeWithText("Spending").performClick()
        composeRule.onNodeWithText("Where December's spending went").assertIsDisplayed()

        composeRule.onNodeWithText("Balance").performClick()
        composeRule.onNodeWithText("Total wallet balance").assertIsDisplayed()
        composeRule.onNodeWithText("By wallet (2)").assertIsDisplayed()

        composeRule.onNodeWithText("Outlook").performClick()
        composeRule.onNodeWithText("Utang position").assertIsDisplayed()
        composeRule.onNodeWithText("Upcoming obligations").assertIsDisplayed()
    }

    @Test
    fun statsScreen_balanceShowsNetWorthTrendAndCreditCardHealthInOutlook() {
        var openedWalletId: String? = null
        val ym = YearMonth.of(2026, 12)
        val state = InsightsUiState(
            range = InsightsRange.SIX_MONTHS,
            anchorMonth = ym,
            selectedMonth = ym,
            wallets = listOf(
                WalletWithBalance(
                    wallet = Wallet("w_cash", "Cash", WalletKind.CASH, 100_000L, false, 0),
                    balanceCentavos = 150_000L,
                ),
                WalletWithBalance(
                    wallet = Wallet(
                        id = "w_cc",
                        name = "BPI Amore",
                        kind = WalletKind.CREDIT_CARD,
                        openingBalanceCentavos = 0L,
                        isArchived = false,
                        sortOrder = 1,
                        creditLimitCentavos = 500_000L,
                        statementDayOfMonth = 15,
                        dueDayOfMonth = 5,
                    ),
                    balanceCentavos = -50_000L,
                ),
            ),
            balanceTrend = listOf(
                BalanceTrendPoint(YearMonth.of(2026, 11), 130_000L, 50_000L, 80_000L),
                BalanceTrendPoint(YearMonth.of(2026, 12), 150_000L, 50_000L, 100_000L),
            ),
            overview = InsightsOverview(
                range = InsightsRange.SIX_MONTHS,
                anchorMonth = ym,
                selectedMonth = ym,
                monthlySeries = listOf(
                    MonthlyCashFlowPoint(ym, 200_000L, 100_000L),
                ),
                averageMonthlyExpenseCentavos = 100_000L,
                totalIncomeCentavos = 200_000L,
                totalExpenseCentavos = 100_000L,
                selectedMonthSummary = MonthlySummary(
                    incomeCentavos = 200_000L,
                    expenseCentavos = 100_000L,
                    expensesByCategory = listOf(CategorySpend("cat_food", "Food", 100_000L)),
                ),
                selectedMonthDailySpend = emptyList(),
            ),
            isLoading = false,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                StatsScreen(
                    state = state,
                    outlook = StatsOutlookSnapshot(),
                    contentPadding = PaddingValues(),
                    onSelectRange = {},
                    onSelectMonth = {},
                    onPreviousAnchorMonth = {},
                    onNextAnchorMonth = {},
                    onSelectWalletFilter = {},
                    onOpenMonthInLedger = {},
                    onOpenWalletDetail = { openedWalletId = it },
                )
            }
        }

        composeRule.onNodeWithText("Balance").performClick()
        composeRule.onNodeWithText("Net worth").assertIsDisplayed()
        composeRule.onNodeWithText("Net worth trend (6M)").assertIsDisplayed()
        composeRule.onNodeWithText("BPI Amore").performClick()
        assertEquals("w_cc", openedWalletId)

        composeRule.onNodeWithText("Outlook").performClick()
        composeRule.onNodeWithText("Credit card health").assertIsDisplayed()
    }

    @Test
    fun statsScreen_balanceSectionShowsRangeChipsAndAllowsSwitchingTrendWindow() {
        var selectedRange: InsightsRange? = null
        val ym = YearMonth.of(2026, 12)
        val state = InsightsUiState(
            range = InsightsRange.SIX_MONTHS,
            anchorMonth = ym,
            selectedMonth = ym,
            wallets = listOf(
                WalletWithBalance(
                    wallet = Wallet("w_cash", "Cash", WalletKind.CASH, 100_000L, false, 0),
                    balanceCentavos = 150_000L,
                ),
            ),
            balanceTrend = listOf(
                BalanceTrendPoint(YearMonth.of(2026, 11), 130_000L, 0L, 130_000L),
                BalanceTrendPoint(YearMonth.of(2026, 12), 150_000L, 0L, 150_000L),
            ),
            overview = InsightsOverview(
                range = InsightsRange.SIX_MONTHS,
                anchorMonth = ym,
                selectedMonth = ym,
                monthlySeries = listOf(MonthlyCashFlowPoint(ym, 200_000L, 100_000L)),
                averageMonthlyExpenseCentavos = 100_000L,
                totalIncomeCentavos = 200_000L,
                totalExpenseCentavos = 100_000L,
                selectedMonthSummary = MonthlySummary(200_000L, 100_000L, emptyList()),
                selectedMonthDailySpend = emptyList(),
            ),
            isLoading = false,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                StatsScreen(
                    state = state,
                    outlook = StatsOutlookSnapshot(),
                    contentPadding = PaddingValues(),
                    onSelectRange = { selectedRange = it },
                    onSelectMonth = {},
                    onPreviousAnchorMonth = {},
                    onNextAnchorMonth = {},
                    onSelectWalletFilter = {},
                    onOpenMonthInLedger = {},
                )
            }
        }

        composeRule.onNodeWithText("Balance").performClick()
        composeRule.onNodeWithText("6M").assertIsDisplayed()
        composeRule.onNodeWithText("12M").assertIsDisplayed()
        composeRule.onNodeWithText("12M").performClick()
        assertEquals(InsightsRange.TWELVE_MONTHS, selectedRange)
    }

    @Test
    fun statsScreen_requestedSectionAndMonthConsumeIndependently() {
        val ym = YearMonth.of(2026, 12)
        val oct = YearMonth.of(2026, 10)
        val state = InsightsUiState(
            range = InsightsRange.SIX_MONTHS,
            anchorMonth = ym,
            selectedMonth = ym,
            wallets = emptyList(),
            overview = InsightsOverview(
                range = InsightsRange.SIX_MONTHS,
                anchorMonth = ym,
                selectedMonth = ym,
                monthlySeries = listOf(MonthlyCashFlowPoint(ym, 200_000L, 100_000L)),
                averageMonthlyExpenseCentavos = 100_000L,
                totalIncomeCentavos = 200_000L,
                totalExpenseCentavos = 100_000L,
                selectedMonthSummary = MonthlySummary(200_000L, 100_000L, emptyList()),
                selectedMonthDailySpend = emptyList(),
            ),
            isLoading = false,
        )
        var requestedSection: StatsSection? = StatsSection.OUTLOOK
        var requestedMonth: YearMonth? = oct
        val selectedMonths = mutableListOf<YearMonth>()
        var sectionConsumedCount = 0
        var monthConsumedCount = 0

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                StatsScreen(
                    state = state,
                    outlook = StatsOutlookSnapshot(),
                    contentPadding = PaddingValues(),
                    onSelectRange = {},
                    onSelectMonth = { selectedMonths += it },
                    onPreviousAnchorMonth = {},
                    onNextAnchorMonth = {},
                    onSelectWalletFilter = {},
                    onOpenMonthInLedger = {},
                    requestedSection = requestedSection,
                    onSectionRequestConsumed = {
                        sectionConsumedCount++
                        requestedSection = null
                    },
                    requestedMonth = requestedMonth,
                    onMonthRequestConsumed = {
                        monthConsumedCount++
                        requestedMonth = null
                    },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Utang position").assertIsDisplayed()
        assertEquals(listOf(oct), selectedMonths)
        assertEquals(1, sectionConsumedCount)
        assertEquals(1, monthConsumedCount)
        assertEquals(null, requestedSection)
        assertEquals(null, requestedMonth)
    }

    @Test
    fun statsScreen_cashFlowFooterStacksVerticallyAt200PercentFontScale() {
        val ym = YearMonth.of(2026, 12)
        val state = InsightsUiState(
            range = InsightsRange.SIX_MONTHS,
            anchorMonth = ym,
            selectedMonth = ym,
            wallets = emptyList(),
            overview = InsightsOverview(
                range = InsightsRange.SIX_MONTHS,
                anchorMonth = ym,
                selectedMonth = ym,
                monthlySeries = listOf(MonthlyCashFlowPoint(ym, 500_000L, 200_000L)),
                averageMonthlyExpenseCentavos = 200_000L,
                totalIncomeCentavos = 500_000L,
                totalExpenseCentavos = 200_000L,
                selectedMonthSummary = MonthlySummary(500_000L, 200_000L, emptyList()),
                selectedMonthDailySpend = emptyList(),
            ),
            isLoading = false,
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2.0f)) {
                PitakaTheme(darkTheme = false) {
                    StatsScreen(
                        state = state,
                        outlook = StatsOutlookSnapshot(),
                        contentPadding = PaddingValues(),
                        onSelectRange = {},
                        onSelectMonth = {},
                        onPreviousAnchorMonth = {},
                        onNextAnchorMonth = {},
                        onSelectWalletFilter = {},
                        onOpenMonthInLedger = {},
                    )
                }
            }
        }

        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Open Dec in Ledger"))
        val netNode = composeRule.onNodeWithText("6M net +₱3,000.00")
        val ledgerButton = composeRule.onNodeWithText("Open Dec in Ledger")
        netNode.assertIsDisplayed()
        ledgerButton.assertIsDisplayed()

        val netBounds = netNode.getUnclippedBoundsInRoot()
        val buttonBounds = ledgerButton.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected ledger button (top=${buttonBounds.top}) to stack below net label (bottom=${netBounds.bottom}) at 200% fontScale",
            buttonBounds.top >= netBounds.bottom,
        )
    }

    @Test
    fun statsScreen_balanceMemoizedSnapshotSortsWalletsExcludesArchivedAndUpdatesOnStateChange() {
        val ym = YearMonth.of(2026, 12)
        val initialWallets = listOf(
            WalletWithBalance(
                wallet = Wallet("w_small", "Coin Purse", WalletKind.CASH, 10_000L, false, 0),
                balanceCentavos = 10_000L,
            ),
            WalletWithBalance(
                wallet = Wallet("w_big", "Main Bank", WalletKind.BANK, 500_000L, false, 1),
                balanceCentavos = 500_000L,
            ),
            WalletWithBalance(
                wallet = Wallet("w_arch", "Archived Old", WalletKind.CASH, 900_000L, isArchived = true, sortOrder = 2),
                balanceCentavos = 900_000L,
            ),
        )
        var walletsState by mutableStateOf(initialWallets)
        var iOweState by mutableStateOf(100_000L)

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                StatsScreen(
                    state = InsightsUiState(
                        range = InsightsRange.SIX_MONTHS,
                        anchorMonth = ym,
                        selectedMonth = ym,
                        wallets = walletsState,
                        overview = InsightsOverview(
                            range = InsightsRange.SIX_MONTHS,
                            anchorMonth = ym,
                            selectedMonth = ym,
                            monthlySeries = listOf(MonthlyCashFlowPoint(ym, 500_000L, 200_000L)),
                            averageMonthlyExpenseCentavos = 200_000L,
                            totalIncomeCentavos = 500_000L,
                            totalExpenseCentavos = 200_000L,
                            selectedMonthSummary = MonthlySummary(500_000L, 200_000L, emptyList()),
                            selectedMonthDailySpend = emptyList(),
                        ),
                        isLoading = false,
                    ),
                    outlook = StatsOutlookSnapshot(iOweTotalCentavos = iOweState),
                    contentPadding = PaddingValues(),
                    onSelectRange = {},
                    onSelectMonth = {},
                    onPreviousAnchorMonth = {},
                    onNextAnchorMonth = {},
                    onSelectWalletFilter = {},
                    onOpenMonthInLedger = {},
                )
            }
        }

        composeRule.onNodeWithText("Balance").performClick()
        composeRule.onNodeWithText("By wallet (2)").assertIsDisplayed()
        composeRule.onNodeWithText("Archived Old").assertDoesNotExist()
        val bankBounds = composeRule.onNodeWithText("Main Bank").getUnclippedBoundsInRoot()
        val coinBounds = composeRule.onNodeWithText("Coin Purse").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Main Bank (₱5,000) to sort above Coin Purse (₱100)",
            bankBounds.top < coinBounds.top,
        )
        composeRule.onNodeWithText("₱4,100.00").assertIsDisplayed()

        // Mutate state and verify remembered snapshot recomputes accurately
        iOweState = 200_000L
        composeRule.waitForIdle()
        composeRule.onNodeWithText("₱3,100.00").assertIsDisplayed()
    }
}
