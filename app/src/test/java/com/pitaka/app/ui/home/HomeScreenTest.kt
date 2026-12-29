package com.pitaka.app.ui.home

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.calculator.LoggingStreakCalculator
import com.pitaka.app.domain.calculator.RoutineScheduleCalculator
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.HomeLayoutPreferences
import com.pitaka.app.domain.model.LedgerOverview
import org.junit.Assert.assertTrue
import java.time.LocalDate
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
import com.pitaka.app.ui.components.categoryVectorFor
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
        composeRule.onNodeWithText("No bills or utang due soon").assertDoesNotExist()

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
        composeRule.onNodeWithText("View in Ledger").assertIsDisplayed()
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
    fun homeScreen_focusHomeOmitsDuplicateChartsAndOpensCustomizeSheet() {
        var updatedLayout: com.pitaka.app.domain.model.HomeLayoutPreferences? = null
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
                    onUpdateHomeLayout = { updatedLayout = it },
                    onDeleteTransaction = {},
                )
            }
        }

        // Duplicate charts no longer clutter Home; they live in Stats.
        composeRule.onNodeWithText("Month snapshot").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Customize Home").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Customize Home").assertIsDisplayed()
        composeRule.onNodeWithText("Monthly budgets glance").performClick()
        assertEquals(true, updatedLayout?.showBudgetsCard)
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
        composeRule.onNodeWithText("Recorded as a no gastos day.").assertIsDisplayed()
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
    fun homeScreen_optionalAlkansyaStripAppearsWhenEnabledInHomeLayout() {
        var savingsOpened = 0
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
            homeLayout = com.pitaka.app.domain.model.HomeLayoutPreferences(
                showAlkansyaCard = true,
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                HomeScreen(
                    state = sampleState,
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onOpenSavingsTab = { savingsOpened++ },
                    onOpenBillsUtangTab = {},
                    onOpenHistoryTab = {},
                    onOpenSetupBalances = {},
                    onOpenQuickAddExpense = {},
                    onDeleteTransaction = {},
                )
            }
        }

        val list = composeRule.onNode(hasScrollAction())
        list.performScrollToNode(hasText("Alkansya savings"))
        composeRule.onNodeWithText("Alkansya savings").assertIsDisplayed().performClick()
        assertEquals(1, savingsOpened)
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
        composeRule.onNode(hasText("Skip") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1, skipOldClicked)

        composeRule.onNodeWithText("Confirm all (2)").performClick()
        composeRule.onNode(hasText("Confirm") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1, confirmAllClicked)

        composeRule.onAllNodesWithText("Morning fare").onFirst().assertIsDisplayed()
        list.performScrollToNode(hasText("Set up routine"))
        composeRule.onNodeWithText("Lunch").assertIsDisplayed()
        composeRule.onAllNodesWithText("Set up routine").onFirst().performClick()
        assertEquals("Lunch", setupSuggestionTitle)
    }

    @Test
    fun homeScreen_pendingRoutines_confirmDialogsCancelDoesNotMutateAndConfirmExecutes() {
        val today = java.time.LocalDate.of(2026, 12, 17).toEpochDay()
        val skippedIds = mutableListOf<String>()
        var confirmAllClicked = 0
        var skipOldClicked = 0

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
        val lunchRule = fareRule.copy(
            id = "r_lunch",
            title = "Lunch",
            defaultAmountCentavos = 85_00L,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            triggerMinuteOfDay = 12 * 60,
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
        val pendingYesterday = PendingRoutineItem(
            occurrence = RoutineOccurrence(
                id = "occ_yesterday",
                routineRuleId = lunchRule.id,
                scheduledEpochDay = today - 1L,
                triggerMinuteOfDay = 12 * 60,
                expectedAmountCentavos = 85_00L,
                status = RoutineOccurrenceStatus.PENDING,
                confirmedAmountCentavos = null,
                confirmedAtMillis = null,
                transactionId = null,
            ),
            rule = lunchRule,
            categoryName = "Food",
            categoryIconKey = "restaurant",
            defaultWalletName = "Cash",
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
                    onConfirmRoutine = { _, _, _, _ -> Result.success("txn_1") },
                    onSkipRoutine = { occId ->
                        skippedIds.add(occId)
                        Result.success(Unit)
                    },
                    onConfirmAllRoutines = {
                        confirmAllClicked++
                        Result.success(Unit)
                    },
                    onSkipOldRoutines = {
                        skipOldClicked++
                        Result.success(Unit)
                    },
                    todayEpochDay = today,
                )
            }
        }

        val list = composeRule.onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasText("Due routines (2)"))

        // 1. Single X skip requires confirmation
        composeRule.onNodeWithContentDescription("Skip Morning fare").performClick()
        composeRule.onNodeWithText("Skip Morning fare?").assertIsDisplayed()
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(emptyList<String>(), skippedIds)

        composeRule.onNodeWithContentDescription("Skip Morning fare").performClick()
        composeRule.onNode(hasText("Skip") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(listOf("occ_today"), skippedIds)

        // 2. Skip missed requires confirmation
        composeRule.onNodeWithText("Skip missed (1)").performClick()
        composeRule.onNodeWithText("Skip 1 missed routine?").assertIsDisplayed()
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(0, skipOldClicked)

        composeRule.onNodeWithText("Skip missed (1)").performClick()
        composeRule.onNode(hasText("Skip") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1, skipOldClicked)

        // 3. Confirm all requires confirmation
        composeRule.onNodeWithText("Confirm all (2)").performClick()
        composeRule.onNodeWithText("Confirm all 2 routines?").assertIsDisplayed()
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(0, confirmAllClicked)

        composeRule.onNodeWithText("Confirm all (2)").performClick()
        composeRule.onNode(hasText("Confirm") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1, confirmAllClicked)
    }

    @Test
    fun homeUiState_everydayWalletsExcludesCreditCardsAndExcludedWallets() {
        val state = HomeUiState(
            wallets = listOf(
                WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 100_000L), 100_000L),
                WalletWithBalance(Wallet("w_petty", "Petty", WalletKind.CASH, 50_000L, excludeFromTotal = true), 50_000L),
                WalletWithBalance(Wallet("w_sav", "Alkansya", WalletKind.SAVINGS, 200_000L), 200_000L),
                WalletWithBalance(Wallet("w_cc", "BPI Card", WalletKind.CREDIT_CARD, -40_000L), -40_000L),
            ),
        )

        assertEquals(listOf("w_cash"), state.everydayWallets.map { it.wallet.id })
    }

    @Test
    fun homeScreen_customizeSheet_isScrollableAndHasHeadingSemantics() {
        val state = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            overview = LedgerOverview(
                totalMoneyCentavos = 500_000L,
                everydayTotalCentavos = 500_000L,
                totalSavingsCentavos = 0L,
                monthlySummary = MonthlySummary(500_000L, 200_000L, emptyList()),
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
                    onDeleteTransaction = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Customize Home").performClick()
        composeRule.onNode(hasText("Customize Home") and isHeading()).assertIsDisplayed()
        composeRule.onNode(hasScrollAction() and hasAnyAncestor(isDialog())).assertExists()
    }

    @Test
    fun homeScreen_sparkline_fullWidthFirstTapTodayOpensLedgerAndExposesSelectedSemantics() {
        val today = LocalDate.of(2026, 12, 17)
        val last7 = (6L downTo 0L).map { offset ->
            DailySpendPoint(
                date = today.minusDays(offset),
                expenseCentavos = if (offset == 0L) 25_000L else 10_000L * (offset + 1L),
                incomeCentavos = 0L,
            )
        }
        val openedDays = mutableListOf<Long>()
        val state = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            todayEpochDay = today.toEpochDay(),
            overview = LedgerOverview(
                totalMoneyCentavos = 500_000L,
                everydayTotalCentavos = 500_000L,
                totalSavingsCentavos = 0L,
                monthlySummary = MonthlySummary(500_000L, 200_000L, emptyList()),
            ),
            last7DaysSpend = last7,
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
                    onOpenDayInHistory = { openedDays += it },
                    onOpenSetupBalances = {},
                    onOpenQuickAddExpense = {},
                    onDeleteTransaction = {},
                    todayEpochDay = today.toEpochDay(),
                )
            }
        }

        val todayBar = composeRule.onNode(hasContentDescription("Thu 17, today", substring = true))
        val pastBar = composeRule.onNode(hasContentDescription("Wed 16:", substring = true))

        // Full-width sparkline gives bars wider than 35dp (> 105px at xxhdpi 3x density)
        val todayWidth = todayBar.fetchSemanticsNode().boundsInRoot.width
        assertTrue("Expected Today bar width ($todayWidth px) >= 105px (35dp at xxhdpi)", todayWidth >= 105f)

        // Selected and stateDescription semantics
        todayBar.assertIsSelected()
        todayBar.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Selected"))
        pastBar.assertIsNotSelected()
        pastBar.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Not selected"))

        // Tapping Today on first tap opens Today in Ledger immediately
        todayBar.performClick()
        assertEquals(listOf(today.toEpochDay()), openedDays)

        // Tapping a past day selects it first, second tap opens it
        pastBar.performClick()
        assertEquals(listOf(today.toEpochDay()), openedDays)
        pastBar.assertIsSelected()
        pastBar.performClick()
        assertEquals(listOf(today.toEpochDay(), today.minusDays(1).toEpochDay()), openedDays)
    }

    @Test
    fun homeScreen_alkansyaStrip_has48dpMinHeightAndAmountHiddenSemanticsWhenMasked() {
        val state = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            overview = LedgerOverview(
                totalMoneyCentavos = 950_000L,
                everydayTotalCentavos = 450_000L,
                totalSavingsCentavos = 500_000L,
                monthlySummary = MonthlySummary(600_000L, 200_000L, emptyList()),
            ),
            homeLayout = HomeLayoutPreferences(showAlkansyaCard = true),
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 1.0f)) {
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
        }

        composeRule.onNodeWithContentDescription("Hide balances").performClick()
        val list = composeRule.onNode(hasScrollAction())
        list.performScrollToNode(hasText("Alkansya savings"))
        val alkansyaBounds = composeRule.onNodeWithText("Alkansya savings").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected Alkansya strip height (${alkansyaBounds.height}px) >= 96px (48dp at 2x)",
            alkansyaBounds.height >= 96f,
        )
        // Alkansya strip should expose "Amount hidden" semantics when masked
        val alkansyaNode = composeRule.onNodeWithText("Alkansya savings").fetchSemanticsNode()
        val hasHiddenDesc = alkansyaNode.config
            .getOrElseNullable(SemanticsProperties.ContentDescription) { null }
            ?.any { it.contains("Amount hidden") } == true
        assertTrue("Expected Alkansya strip to expose 'Amount hidden' semantics when masked", hasHiddenDesc)
    }

    @Test
    fun homeScreen_passbookHeroFooterStacksAt125PercentFontScaleAndRecentRowStacksAt200Percent() {
        val row = RecentTransaction(
            id = "tx_1",
            type = TransactionType.EXPENSE,
            amountCentavos = 12_500_000L,
            walletId = "w_cash",
            walletName = "Cash",
            categoryName = "Groceries and household essentials",
            transferGroupId = null,
            note = "Monthly bulk restock",
            occurredAtMillis = 1_765_000_000_000L,
        )
        val state = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            overview = LedgerOverview(
                totalMoneyCentavos = 15_000_000L,
                everydayTotalCentavos = 10_000_000L,
                totalSavingsCentavos = 5_000_000L,
                monthlySummary = MonthlySummary(12_500_000L, 4_250_000L, emptyList()),
            ),
            wallets = listOf(WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 10_000_000L), 10_000_000L)),
            recentTransactions = listOf(row),
        )

        var fontScale by mutableStateOf(1.25f)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = fontScale)) {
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
        }

        val inBounds = composeRule.onNodeWithText("In", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val netBounds = composeRule.onNodeWithText("Month net", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected Passbook hero footer to stack at 1.25x fontScale (netTop=${netBounds.top} > inTop=${inBounds.top})",
            netBounds.top > inBounds.top + 4f,
        )

        fontScale = 2.0f
        composeRule.waitForIdle()
        val list = composeRule.onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasText("Groceries and household essentials"))
        val titleBounds = composeRule.onNodeWithText("Groceries and household essentials", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val amountBounds = composeRule.onNodeWithText("-₱125,000.00", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected RecentActivityRow to stack amount below title at 2.0x fontScale (amountTop=${amountBounds.top} >= titleBottom=${titleBounds.bottom})",
            amountBounds.top >= titleBounds.bottom - 2f,
        )
    }

    @Test
    fun checkInPassbook_usesTwoRowGridAt120PercentFontScale() {
        val todayEpoch = LocalDate.of(2026, 12, 17).toEpochDay()
        val streak = LoggingStreakCalculator.compute(
            loggedEpochDays = setOf(todayEpoch - 1L),
            noSpendEpochDays = setOf(todayEpoch - 2L),
            todayEpochDay = todayEpoch,
        )
        val state = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            todayEpochDay = todayEpoch,
            overview = LedgerOverview(
                totalMoneyCentavos = 100_000L,
                everydayTotalCentavos = 100_000L,
                totalSavingsCentavos = 0L,
                monthlySummary = MonthlySummary(0L, 0L, emptyList()),
            ),
            loggingStreak = streak,
            showLoggingStreak = true,
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 1.2f)) {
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
                        todayEpochDay = todayEpoch,
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription(
            "Logging streak: 2 days, not checked in yet today. Open check-in passbook",
        ).performClick()

        val firstDayBounds = composeRule.onNodeWithText("11", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val fifthDayBounds = composeRule.onNodeWithText("15", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected 4+3 two-row punchcard grid at 1.2x fontScale (day5Top=${fifthDayBounds.top} > day1Bottom=${firstDayBounds.bottom})",
            fifthDayBounds.top > firstDayBounds.bottom,
        )
    }

    @Test
    fun homeScreen_shortAccidentalSwipeDoesNotTriggerDelete() {
        var deletedId: String? = null
        val row = RecentTransaction(
            id = "tx_short_swipe_home",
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

        // Slow 70dp drag (> old 56dp, < new 112dp / 35% threshold) must not delete.
        composeRule.onNodeWithText("Coffee").performTouchInput {
            val dragPx = 70f * density
            swipeLeft(startX = right * 0.8f, endX = right * 0.8f - dragPx, durationMillis = 600L)
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        assertEquals(null, deletedId)
    }

    @Test
    fun homeScreen_recentSheetAndSwipeOfferArchiveOrDeleteChoice() {
        val archivedIds = mutableListOf<String>()
        val deletedIds = mutableListOf<String>()
        val row = RecentTransaction(
            id = "tx_home_arc",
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
                    onArchiveTransaction = { archivedIds += it },
                    onDeleteTransaction = { deletedIds += it },
                )
            }
        }

        // Tapping row opens RecentEntryActionSheet with Archive entry and Delete entry
        composeRule.onNodeWithText("Coffee").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Archive entry").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("tx_home_arc"), archivedIds)
        assertTrue(deletedIds.isEmpty())

        // Swiping left opens Remove entry? choice sheet -> Delete entry deletes
        composeRule.onNodeWithText("Coffee").performTouchInput {
            swipeLeft(startX = right * 0.9f, endX = right * 0.1f, durationMillis = 350L)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Remove entry?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete entry").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("tx_home_arc"), deletedIds)
    }

    @Test
    fun homeScreen_pendingRoutines_delegatesToViewModelCallbacksAndRespectsBusyFlag() {
        val today = LocalDate.of(2026, 12, 17).toEpochDay()
        var confirmAllCalls = 0
        var busy by mutableStateOf(true)
        val fareRule = RoutineRule(
            id = "r_fare_vm",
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
        val p1 = PendingRoutineItem(
            occurrence = RoutineOccurrence("occ_1", fareRule.id, today, 7 * 60, 15_00L, RoutineOccurrenceStatus.PENDING, null, null, null),
            rule = fareRule,
            categoryName = "Fare & transport",
            categoryIconKey = "directions_bus",
            defaultWalletName = "Cash",
        )
        val p2 = p1.copy(occurrence = p1.occurrence.copy(id = "occ_2", scheduledEpochDay = today - 1L))
        val state = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            todayEpochDay = today,
            overview = LedgerOverview(100_000L, 100_000L, 0L, MonthlySummary(0L, 0L, emptyList())),
            wallets = listOf(WalletWithBalance(Wallet(StarterIds.WALLET_CASH_ID, "Cash", WalletKind.CASH, 100_000L), 100_000L)),
            pendingRoutines = listOf(p1, p2),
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
                    isRoutineActionBusy = busy,
                    onSubmitConfirmAllRoutines = { confirmAllCalls++ },
                    todayEpochDay = today,
                )
            }
        }

        val list = composeRule.onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasText("Confirm all (2)"))
        composeRule.onNodeWithText("Confirm all (2)").assertIsNotEnabled()

        busy = false
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Confirm all (2)").performClick()
        composeRule.onNode(hasText("Confirm") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1, confirmAllCalls)
    }

    @Test
    fun homeScreen_usesLedgerCopyAndForwardsCustomCategoryIconKey() {
        val dec14 = LocalDate.of(2026, 12, 14)
        val dec13 = dec14.minusDays(1)
        val customRow = RecentTransaction(
            id = "tx_custom_pet",
            type = TransactionType.EXPENSE,
            amountCentavos = 45_000L,
            walletId = StarterIds.WALLET_CASH_ID,
            walletName = "Cash",
            categoryName = "Bantay",
            categoryIconKey = "pets",
            transferGroupId = null,
            note = "Vet visit",
            occurredAtMillis = dec14.atTime(10, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
        )
        assertEquals(
            Icons.Rounded.Pets,
            categoryVectorFor(customRow.categoryIconKey, customRow.categoryName!!),
        )

        val state = HomeUiState(
            currentMonth = YearMonth.of(2026, 12),
            todayEpochDay = dec14.toEpochDay(),
            overview = LedgerOverview(100_000L, 100_000L, 0L, MonthlySummary(0L, 45_000L, emptyList())),
            wallets = listOf(
                WalletWithBalance(
                    Wallet(StarterIds.WALLET_CASH_ID, "Cash", WalletKind.CASH, 100_000L),
                    100_000L,
                ),
            ),
            recentTransactions = listOf(customRow),
            last7DaysSpend = (6L downTo 0L).map { offset ->
                DailySpendPoint(
                    date = dec14.minusDays(offset),
                    expenseCentavos = if (offset == 1L) 12_000L else if (offset == 0L) 45_000L else 5_000L,
                    incomeCentavos = 0L,
                )
            },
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
                    todayEpochDay = dec14.toEpochDay(),
                )
            }
        }

        // Inspecting a past sparkline bar shows Ledger wording (not History)
        composeRule.onNode(hasContentDescription("Sun 13:", substring = true)).performClick()
        composeRule.onNodeWithText("Tap to view in Ledger").assertIsDisplayed()

        // Recent row & action sheet render custom category and use "View in Ledger"
        composeRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Bantay"))
        composeRule.onNodeWithText("Bantay").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("View in Ledger").assertIsDisplayed()
        composeRule.onNodeWithText("View in History").assertDoesNotExist()
    }
}
