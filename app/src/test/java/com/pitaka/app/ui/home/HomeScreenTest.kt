package com.pitaka.app.ui.home

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.pitaka.app.domain.calculator.LoggingStreakCalculator
import com.pitaka.app.domain.calculator.RoutineScheduleCalculator
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.LedgerOverview
import com.pitaka.app.domain.model.MonthlyCashFlowPoint
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.PendingRoutineItem
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RecentTransaction
import com.pitaka.app.domain.model.RoutineOccurrence
import com.pitaka.app.domain.model.RoutineOccurrenceStatus
import com.pitaka.app.domain.model.RoutineRule
import com.pitaka.app.domain.model.RoutineSuggestion
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.UpcomingDueItem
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
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class HomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeScreen_rendersBalanceOverviewInDarkMode() {
        var walletsOpened = 0
        var savingsOpened = 0
        var historyOpened = 0
        val sampleState = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            overview = LedgerOverview(
                totalMoneyCentavos = 1_150_000L,
                everydayTotalCentavos = 300_000L,
                totalSavingsCentavos = 850_000L,
                monthlySummary = MonthlySummary(
                    incomeCentavos = 650_000L,
                    expenseCentavos = 384_000L,
                    expensesByCategory = emptyList(),
                ),
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                HomeScreen(
                    state = sampleState,
                    contentPadding = PaddingValues(),
                    onOpenWallets = { walletsOpened++ },
                    onOpenSavingsTab = { savingsOpened++ },
                    onOpenBillsUtangTab = {},
                    onOpenHistoryTab = { historyOpened++ },
                    onOpenSetupBalances = {},
                    onOpenQuickAddExpense = {},
                    onDeleteTransaction = {},
                )
            }
        }

        composeRule.onNodeWithText("December 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Everyday wallets").assertIsDisplayed()
        composeRule.onNodeWithText("Savings (Alkansya)").assertIsDisplayed()
        composeRule.onNodeWithText("Total balance").assertIsDisplayed()
        composeRule.onNodeWithText("₱11,500.00").assertIsDisplayed()
        composeRule.onNodeWithText("Month net").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Balance split: 26% everyday wallets, 74% savings").assertIsDisplayed()

        composeRule.onNodeWithText("Everyday wallets").performClick()
        composeRule.onNodeWithText("Savings (Alkansya)").performClick()
        composeRule.onNodeWithText("Month net").performClick()

        assertEquals(1, walletsOpened)
        assertEquals(1, savingsOpened)
        assertEquals(1, historyOpened)
    }

    @Test
    fun homeScreen_firstTimeEmptyState_removesRedundantActionsAndZeroWalletDeck() {
        var setupOpened = 0
        var duesOpened = 0
        var settingsOpened = 0

        val emptyState = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            wallets = listOf(
                WalletWithBalance(
                    wallet = Wallet("w_cash", "Cash", WalletKind.CASH, 0L),
                    balanceCentavos = 0L,
                ),
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                HomeScreen(
                    state = emptyState,
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onOpenSavingsTab = {},
                    onOpenBillsUtangTab = { duesOpened++ },
                    onOpenHistoryTab = {},
                    onOpenSetupBalances = { setupOpened++ },
                    onOpenQuickAddExpense = {},
                    onOpenSettings = { settingsOpened++ },
                    onDeleteTransaction = {},
                )
            }
        }

        composeRule.onNodeWithText("Starting balances").assertIsDisplayed()
        composeRule.onNodeWithText("Set balances").performClick()
        assertEquals(1, setupOpened)

        composeRule.onNodeWithText("Log expense").assertDoesNotExist()
        composeRule.onNodeWithText("Manage").assertDoesNotExist()
        composeRule.onNodeWithText("Upcoming").assertDoesNotExist()

        composeRule.onNodeWithText("No bills or utang due soon").assertIsDisplayed()
        composeRule.onNodeWithText("Bills & Utang").performClick()
        assertEquals(1, duesOpened)

        composeRule.onNodeWithContentDescription("Change appearance theme").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Open insights").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Profile").performClick()
        assertEquals(1, settingsOpened)
    }

    @Test
    fun homeScreen_populatedState_filtersSavingsFromWalletStripCapsRecentAndDeletesViaSheet() {
        var deletedId: String? = null
        val nowMillis = 1_765_000_000_000L
        val recentRows = (1..7).map { idx ->
            RecentTransaction(
                id = "tx_$idx",
                type = TransactionType.EXPENSE,
                amountCentavos = idx * 10_000L,
                walletId = "w_cash",
                walletName = "Cash",
                categoryName = "Meal $idx",
                transferGroupId = null,
                note = "Note $idx",
                occurredAtMillis = nowMillis - idx * 60_000L,
            )
        }
        val populatedState = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            overview = LedgerOverview(
                totalMoneyCentavos = 950_000L,
                everydayTotalCentavos = 450_000L,
                totalSavingsCentavos = 500_000L,
                monthlySummary = MonthlySummary(500_000L, 120_000L, emptyList()),
            ),
            wallets = listOf(
                WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 200_000L), 200_000L),
                WalletWithBalance(Wallet("w_gcash", "GCash", WalletKind.EWALLET, 250_000L), 250_000L),
                WalletWithBalance(Wallet("w_alkansya", "Alkansya Vault", WalletKind.SAVINGS, 500_000L), 500_000L),
            ),
            upcomingItems = listOf(
                UpcomingDueItem(
                    id = "due_1",
                    title = "Meralco",
                    subtitle = "Bill",
                    amountCentavos = 245_000L,
                    dueEpochDay = 20_805L,
                    isBill = true,
                ),
            ),
            recentTransactions = recentRows,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                HomeScreen(
                    state = populatedState,
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onOpenSavingsTab = {},
                    onOpenBillsUtangTab = {},
                    onOpenHistoryTab = {},
                    onOpenSetupBalances = {},
                    onOpenQuickAddExpense = {},
                    onDeleteTransaction = { deletedId = it },
                    todayEpochDay = 20_804L,
                )
            }
        }

        composeRule.onNodeWithText("Cash").assertIsDisplayed()
        composeRule.onNodeWithText("GCash").assertIsDisplayed()
        composeRule.onNodeWithText("Alkansya Vault").assertDoesNotExist()

        composeRule.onNodeWithText("Upcoming (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Meralco").assertIsDisplayed()

        composeRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Meal 1"))
        composeRule.onNodeWithText("Meal 1").assertIsDisplayed()
        composeRule.onNodeWithText("Meal 6").assertDoesNotExist()

        composeRule.onNodeWithText("Meal 1").performClick()
        composeRule.onNodeWithText("View in History").assertIsDisplayed()
        composeRule.onNodeWithText("Delete entry").performClick()
        assertEquals("tx_1", deletedId)
    }

    @Test
    fun homeScreen_privacyMaskToggleHidesAndRevealsTotalBalance() {
        val sampleState = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            overview = LedgerOverview(
                totalMoneyCentavos = 1_150_000L,
                everydayTotalCentavos = 300_000L,
                totalSavingsCentavos = 850_000L,
                monthlySummary = MonthlySummary(0L, 0L, emptyList()),
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                HomeScreen(
                    state = sampleState,
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onOpenSavingsTab = {},
                    onOpenBillsUtangTab = {},
                    onOpenHistoryTab = {},
                    onOpenSetupBalances = {},
                    onOpenQuickAddExpense = {},
                    onDeleteTransaction = {},
                )
            }
        }

        composeRule.onNodeWithText("₱11,500.00").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Hide balances").performClick()
        composeRule.onNodeWithText("₱ ••••••").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Show balances").performClick()
        composeRule.onNodeWithText("₱11,500.00").assertIsDisplayed()
    }

    @Test
    fun homeScreen_swipeToDeleteRecentRow_invokesCallbackAndResetsWhenRowRemains() {
        var deletedId: String? = null
        val row = RecentTransaction(
            id = "tx_swipe_1",
            type = TransactionType.EXPENSE,
            amountCentavos = 10_000L,
            walletId = "w_cash",
            walletName = "Cash",
            categoryName = "Coffee",
            transferGroupId = null,
            note = "Latte",
            occurredAtMillis = 1_765_000_000_000L,
        )
        val state = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            overview = LedgerOverview(
                totalMoneyCentavos = 100_000L,
                everydayTotalCentavos = 100_000L,
                totalSavingsCentavos = 0L,
                monthlySummary = MonthlySummary(0L, 10_000L, emptyList()),
            ),
            wallets = listOf(
                WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 100_000L), 100_000L),
            ),
            recentTransactions = listOf(row),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                HomeScreen(
                    state = state,
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onOpenSavingsTab = {},
                    onOpenBillsUtangTab = {},
                    onOpenHistoryTab = {},
                    onOpenSetupBalances = {},
                    onOpenQuickAddExpense = {},
                    onDeleteTransaction = { deletedId = it },
                )
            }
        }

        composeRule.onNodeWithText("Coffee").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        assertEquals("tx_swipe_1", deletedId)
        // Row remains in state (simulating a failed delete), so it should reset back to Settled and stay visible.
        composeRule.onNodeWithText("Coffee").assertIsDisplayed()
    }

    @Test
    fun homeScreen_swipeToDeleteRecentRow_slowSwipeTriggersDeleteAndResetsFully() {
        var deletedId: String? = null
        val row = RecentTransaction(
            id = "tx_swipe_slow",
            type = TransactionType.EXPENSE,
            amountCentavos = 10_000L,
            walletId = "w_cash",
            walletName = "Cash",
            categoryName = "Coffee",
            transferGroupId = null,
            note = "Latte",
            occurredAtMillis = 1_765_000_000_000L,
        )
        val state = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            overview = LedgerOverview(
                totalMoneyCentavos = 100_000L,
                everydayTotalCentavos = 100_000L,
                totalSavingsCentavos = 0L,
                monthlySummary = MonthlySummary(0L, 10_000L, emptyList()),
            ),
            wallets = listOf(
                WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 100_000L), 100_000L),
            ),
            recentTransactions = listOf(row),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                HomeScreen(
                    state = state,
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onOpenSavingsTab = {},
                    onOpenBillsUtangTab = {},
                    onOpenHistoryTab = {},
                    onOpenSetupBalances = {},
                    onOpenQuickAddExpense = {},
                    onDeleteTransaction = { deletedId = it },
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

        assertEquals("tx_swipe_slow", deletedId)
        val finalLeft = composeRule.onNodeWithText("Coffee").fetchSemanticsNode().boundsInRoot.left
        assertEquals(
            "Expected row to reset to initial x=$initialLeft, but stuck at x=$finalLeft",
            initialLeft,
            finalLeft,
            2f,
        )
    }

    @Test
    fun homeScreen_swipeToDeleteRecentRow_mediumFlingTriggersDeleteWithoutSticking() {
        var deletedId: String? = null
        val row = RecentTransaction(
            id = "tx_swipe_fling",
            type = TransactionType.EXPENSE,
            amountCentavos = 10_000L,
            walletId = "w_cash",
            walletName = "Cash",
            categoryName = "Coffee",
            transferGroupId = null,
            note = "Latte",
            occurredAtMillis = 1_765_000_000_000L,
        )
        val state = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            overview = LedgerOverview(
                totalMoneyCentavos = 100_000L,
                everydayTotalCentavos = 100_000L,
                totalSavingsCentavos = 0L,
                monthlySummary = MonthlySummary(0L, 10_000L, emptyList()),
            ),
            wallets = listOf(
                WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 100_000L), 100_000L),
            ),
            recentTransactions = listOf(row),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                HomeScreen(
                    state = state,
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onOpenSavingsTab = {},
                    onOpenBillsUtangTab = {},
                    onOpenHistoryTab = {},
                    onOpenSetupBalances = {},
                    onOpenQuickAddExpense = {},
                    onDeleteTransaction = { deletedId = it },
                )
            }
        }

        val initialLeft = composeRule.onNodeWithText("Coffee").fetchSemanticsNode().boundsInRoot.left
        composeRule.onNodeWithText("Coffee").performTouchInput {
            swipeLeft(startX = right * 0.85f, endX = right * 0.50f, durationMillis = 120L)
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        assertEquals("tx_swipe_fling", deletedId)
        val finalLeft = composeRule.onNodeWithText("Coffee").fetchSemanticsNode().boundsInRoot.left
        assertEquals(
            "Expected row to reset to initial x=$initialLeft, but stuck at x=$finalLeft",
            initialLeft,
            finalLeft,
            2f,
        )
    }

    @Test
    fun homeScreen_swipeToDeleteRecentRow_undoRestoresRowInSettledPosition() {
        val row = RecentTransaction(
            id = "tx_swipe_undo",
            type = TransactionType.EXPENSE,
            amountCentavos = 10_000L,
            walletId = "w_cash",
            walletName = "Cash",
            categoryName = "Coffee",
            transferGroupId = null,
            note = "Latte",
            occurredAtMillis = 1_765_000_000_000L,
        )
        var deleteCount = 0
        var rows by mutableStateOf(listOf(row))

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                HomeScreen(
                    state = HomeUiState(
                        currentMonth = YearMonth.of(2026, 12),
                        overview = LedgerOverview(
                            totalMoneyCentavos = 100_000L,
                            everydayTotalCentavos = 100_000L,
                            totalSavingsCentavos = 0L,
                            monthlySummary = MonthlySummary(0L, 10_000L, emptyList()),
                        ),
                        wallets = listOf(
                            WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 100_000L), 100_000L),
                        ),
                        recentTransactions = rows,
                    ),
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onOpenSavingsTab = {},
                    onOpenBillsUtangTab = {},
                    onOpenHistoryTab = {},
                    onOpenSetupBalances = {},
                    onOpenQuickAddExpense = {},
                    onDeleteTransaction = { id ->
                        deleteCount++
                        rows = rows.filterNot { it.id == id }
                    },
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

        // Simulate Undo restoring the exact same transaction ID back into the list.
        rows = listOf(row)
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
    fun homeScreen_rendersCashflowPreviewAndInsightsActions() {
        var insightsOpened = 0
        val state = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            overview = LedgerOverview(
                totalMoneyCentavos = 500_000L,
                everydayTotalCentavos = 500_000L,
                totalSavingsCentavos = 0L,
                monthlySummary = MonthlySummary(500_000L, 200_000L, emptyList()),
            ),
            monthlyTrend = listOf(
                MonthlyCashFlowPoint(YearMonth.of(2026, 11), 400_000L, 150_000L),
                MonthlyCashFlowPoint(YearMonth.of(2026, 12), 500_000L, 200_000L),
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                HomeScreen(
                    state = state,
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onOpenSavingsTab = {},
                    onOpenBillsUtangTab = {},
                    onOpenHistoryTab = {},
                    onOpenSetupBalances = {},
                    onOpenQuickAddExpense = {},
                    onOpenInsights = { insightsOpened++ },
                    onDeleteTransaction = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Open insights").assertDoesNotExist()
        composeRule.onNodeWithText("Month snapshot").assertIsDisplayed()
        composeRule.onNodeWithText("Insights").performClick()
        assertEquals(1, insightsOpened)
    }

    @Test
    fun homeScreen_tappingStreakBadgeOpensCheckInPassbookAndActionsWork() {
        var quickAddOpened = 0
        var noSpendToggled = 0
        var settingsOpened = 0
        val todayEpoch = 20_804L
        var noSpendDays by mutableStateOf(setOf(todayEpoch - 4))
        val loggedDays = setOf(todayEpoch - 10, todayEpoch - 9, todayEpoch - 8, todayEpoch - 7, todayEpoch - 2, todayEpoch - 1)

        composeRule.setContent {
            val streak = LoggingStreakCalculator.compute(
                loggedEpochDays = loggedDays,
                noSpendEpochDays = noSpendDays,
                todayEpochDay = todayEpoch,
            )
            val state = HomeUiState(
                currentMonth = YearMonth.of(2026, 12),
                todayEpochDay = todayEpoch,
                overview = LedgerOverview(
                    totalMoneyCentavos = 500_000L,
                    everydayTotalCentavos = 500_000L,
                    totalSavingsCentavos = 0L,
                    monthlySummary = MonthlySummary(500_000L, 120_000L, emptyList()),
                ),
                loggingStreak = streak,
                showLoggingStreak = true,
            )
            PitakaTheme(darkTheme = false) {
                HomeScreen(
                    state = state,
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onOpenSavingsTab = {},
                    onOpenBillsUtangTab = {},
                    onOpenHistoryTab = {},
                    onOpenSetupBalances = {},
                    onOpenQuickAddExpense = { quickAddOpened++ },
                    onOpenSettings = { settingsOpened++ },
                    onToggleNoSpendToday = {
                        noSpendToggled++
                        noSpendDays = if (todayEpoch in noSpendDays) {
                            noSpendDays - todayEpoch
                        } else {
                            noSpendDays + todayEpoch
                        }
                    },
                    onDeleteTransaction = {},
                    todayEpochDay = todayEpoch,
                )
            }
        }

        composeRule.onNodeWithContentDescription(
            "Logging streak: 2 days, not checked in yet today. Open check-in passbook",
        ).assertIsDisplayed().performClick()

        composeRule.onNodeWithText("Check-in passbook").assertIsDisplayed()
        composeRule.onNodeWithText("2 days").assertIsDisplayed()
        composeRule.onNodeWithText("Best: 4d").assertIsDisplayed()
        composeRule.onNodeWithText("3 / 7").assertIsDisplayed()
        composeRule.onNodeWithText("Unstamped").assertIsDisplayed()

        // Toggle No-Gastos inside the open sheet and verify live stamp + counter update.
        composeRule.onNode(
            hasText("Mark no gastos today") and hasAnyAncestor(isDialog()),
        ).performClick()
        assertEquals(1, noSpendToggled)
        composeRule.onNodeWithText("NO GASTOS").assertIsDisplayed()
        composeRule.onNodeWithText("3 days").assertIsDisplayed()
        composeRule.onNodeWithText("4 / 7").assertIsDisplayed()
        composeRule.onNodeWithText("Recorded as a no-spend day.").assertIsDisplayed()
        composeRule.onNodeWithText("Undo no gastos check-in").assertIsDisplayed()

        composeRule.onNodeWithText("Log today's gastos").performClick()
        assertEquals(1, quickAddOpened)

        // Reopen and verify updated topbar badge + Profile settings shortcut.
        composeRule.onNodeWithContentDescription(
            "Logging streak: 3 days, no gastos checked in today. Open check-in passbook",
        ).assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Streak settings in Profile").performClick()
        assertEquals(1, settingsOpened)
    }

    @Test
    fun homeScreen_hidesStreakBadgeWhenDisabledInSettingsOrFirstTimeEmpty() {
        val state = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            overview = LedgerOverview(
                totalMoneyCentavos = 250_000L,
                everydayTotalCentavos = 250_000L,
                totalSavingsCentavos = 0L,
                monthlySummary = MonthlySummary(0L, 0L, emptyList()),
            ),
            showLoggingStreak = false,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                HomeScreen(
                    state = state,
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onOpenSavingsTab = {},
                    onOpenBillsUtangTab = {},
                    onOpenHistoryTab = {},
                    onOpenSetupBalances = {},
                    onOpenQuickAddExpense = {},
                    onDeleteTransaction = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription(
            "Logging streak: 0 days, not checked in yet today. Open check-in passbook",
        ).assertDoesNotExist()
    }

    @Test
    fun homeScreen_rendersSpendingPieChartAndDrillsDownToCategoryHistory() {
        var openedMonth: YearMonth? = null
        var openedCategoryId: String? = null
        val sampleState = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            overview = LedgerOverview(
                totalMoneyCentavos = 950_000L,
                everydayTotalCentavos = 450_000L,
                totalSavingsCentavos = 500_000L,
                monthlySummary = MonthlySummary(
                    incomeCentavos = 600_000L,
                    expenseCentavos = 200_000L,
                    expensesByCategory = listOf(
                        CategorySpend("cat_food", "Food", 140_000L),
                        CategorySpend("cat_fare", "Fare", 60_000L),
                    ),
                ),
            ),
            monthlyTrend = listOf(
                MonthlyCashFlowPoint(YearMonth.of(2026, 12), 600_000L, 200_000L),
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                HomeScreen(
                    state = sampleState,
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onOpenSavingsTab = {},
                    onOpenBillsUtangTab = {},
                    onOpenHistoryTab = {},
                    onOpenSetupBalances = {},
                    onOpenQuickAddExpense = {},
                    onOpenCategoryInHistory = { month, catId ->
                        openedMonth = month
                        openedCategoryId = catId
                    },
                    onDeleteTransaction = {},
                )
            }
        }

        val list = composeRule.onNode(hasScrollAction())
        list.performScrollToNode(hasText("Month snapshot"))
        composeRule.onNodeWithText("Month snapshot").assertIsDisplayed()
        composeRule.onNodeWithText("Spending").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription(
            "Spending pie chart. Total expenses ₱2,000.00 across 2 slices.",
        ).assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Food: ₱1,400.00, 70 percent").performClick()
        list.performScrollToNode(hasText("View Food in Dec History"))
        composeRule.onNodeWithText("View Food in Dec History").assertIsDisplayed().performClick()

        assertEquals(YearMonth.of(2026, 12), openedMonth)
        assertEquals("cat_food", openedCategoryId)
    }

    @Test
    fun homeScreen_rendersPendingRoutinesAndSuggestionActions() {
        val today = java.time.LocalDate.of(2026, 12, 17).toEpochDay()
        var confirmedId: String? = null
        var confirmAllClicked = 0
        var skipOldClicked = 0
        var setupSuggestionTitle: String? = null

        val fareRule = RoutineRule(
            id = "r_fare",
            title = "Morning fare",
            direction = PlannedFlowDirection.EXPENSE,
            defaultAmountCentavos = 15_00L,
            categoryId = StarterIds.CAT_EXPENSE_FARE_ID,
            defaultWalletId = StarterIds.WALLET_CASH_ID,
            note = "Jeepney",
            daysOfWeekMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
            triggerMinuteOfDay = 7 * 60,
            isActive = true,
            startEpochDay = today - 1L,
            createdAtMillis = 1L,
        )
        val pendingToday = PendingRoutineItem(
            occurrence = RoutineOccurrence(
                id = "occ_today",
                routineRuleId = fareRule.id,
                scheduledEpochDay = today,
                triggerMinuteOfDay = 7 * 60,
                expectedAmountCentavos = 15_00L,
                status = RoutineOccurrenceStatus.PENDING,
                confirmedAmountCentavos = null,
                confirmedAtMillis = null,
                transactionId = null,
            ),
            rule = fareRule,
            categoryName = "Fare & transport",
            categoryIconKey = "directions_bus",
            defaultWalletName = "Cash",
        )
        val pendingYesterday = pendingToday.copy(
            occurrence = pendingToday.occurrence.copy(
                id = "occ_yesterday",
                scheduledEpochDay = today - 1L,
            ),
        )
        val suggestion = RoutineSuggestion(
            signature = "EXPENSE|cat_expense_food|note:lunch",
            title = "Lunch",
            direction = PlannedFlowDirection.EXPENSE,
            suggestedAmountCentavos = 80_00L,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            categoryName = "Food",
            categoryIconKey = "restaurant",
            suggestedWalletId = StarterIds.WALLET_CASH_ID,
            suggestedWalletName = "Cash",
            suggestedDaysOfWeekMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
            suggestedTriggerMinuteOfDay = 12 * 60,
            matchedDaysCount = 4,
            confidenceScore = 0.8f,
            reasonSummary = "Logged 4 days on weekdays around 12:00 PM (₱80.00)",
        )

        val state = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            todayEpochDay = today,
            overview = LedgerOverview(
                totalMoneyCentavos = 100_000L,
                everydayTotalCentavos = 100_000L,
                totalSavingsCentavos = 0L,
                monthlySummary = MonthlySummary(0L, 0L, emptyList()),
            ),
            wallets = listOf(
                WalletWithBalance(Wallet(StarterIds.WALLET_CASH_ID, "Cash", WalletKind.CASH, 100_000L), 100_000L),
            ),
            pendingRoutines = listOf(pendingToday, pendingYesterday),
            topRoutineSuggestion = suggestion,
            defaultWalletId = StarterIds.WALLET_CASH_ID,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                HomeScreen(
                    state = state,
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onOpenSavingsTab = {},
                    onOpenBillsUtangTab = {},
                    onOpenHistoryTab = {},
                    onOpenSetupBalances = {},
                    onOpenQuickAddExpense = {},
                    onDeleteTransaction = {},
                    onConfirmRoutine = { occId, _, _, _ ->
                        confirmedId = occId
                        Result.success("txn_1")
                    },
                    onConfirmAllRoutines = {
                        confirmAllClicked++
                        Result.success(Unit)
                    },
                    onSkipOldRoutines = {
                        skipOldClicked++
                        Result.success(Unit)
                    },
                    onSetUpRoutineSuggestion = { setupSuggestionTitle = it.title },
                    todayEpochDay = today,
                )
            }
        }

        val list = composeRule.onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasText("Due routines (2)"))
        composeRule.onNodeWithText("Due routines (2)").assertIsDisplayed()
        composeRule.onNodeWithText("Skip missed (1)").performClick()
        assertEquals(1, skipOldClicked)

        composeRule.onNodeWithText("Confirm all (2)").performClick()
        assertEquals(1, confirmAllClicked)

        composeRule.onAllNodesWithText("Morning fare").onFirst().assertIsDisplayed()
        list.performScrollToNode(hasText("Set up routine"))
        composeRule.onNodeWithText("Lunch").assertIsDisplayed()
        composeRule.onAllNodesWithText("Set up routine").onFirst().performClick()
        assertEquals("Lunch", setupSuggestionTitle)
    }
}
