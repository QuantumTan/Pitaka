package com.pitaka.app.ui.home

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pitaka.app.domain.model.LedgerOverview
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.RecentTransaction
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
                    onOpenThemeDialog = {},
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
        var themeOpened = 0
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
                    onOpenThemeDialog = { themeOpened++ },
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

        composeRule.onNodeWithContentDescription("Change appearance theme").performClick()
        composeRule.onNodeWithContentDescription("Open settings").performClick()
        assertEquals(1, themeOpened)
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
                    onOpenThemeDialog = {},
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
                    onOpenThemeDialog = {},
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
}
