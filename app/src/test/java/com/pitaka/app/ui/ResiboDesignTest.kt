package com.pitaka.app.ui

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pitaka.app.domain.LedgerOverview
import com.pitaka.app.domain.MonthlySummary
import com.pitaka.app.ui.components.KwadernoLedgerRow
import com.pitaka.app.ui.components.PrintedReceiptSlip
import com.pitaka.app.ui.components.ReceiptPrintToast
import com.pitaka.app.ui.home.HomeScreen
import com.pitaka.app.ui.savings.AlkansyaVessel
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
class ResiboDesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeScreen_rendersItemizedReceiptSlipInDarkMode() {
        val sampleState = PitakaUiState(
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

        composeRule.onNodeWithText("PITAKA · DECEMBER 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Everyday wallets").assertIsDisplayed()
        composeRule.onNodeWithText("Savings (Alkansya)").assertIsDisplayed()
        composeRule.onNodeWithText("TOTAL MONEY").assertIsDisplayed()
        composeRule.onNodeWithText("₱11,500.00").assertIsDisplayed()
        composeRule.onNodeWithText("Month net").assertIsDisplayed()
    }

    @Test
    fun receiptPrintToast_displaysPrintedSlipAndTriggersUndoUnderReducedMotion() {
        var undoClicked = 0
        val slip = PrintedReceiptSlip(
            id = 1L,
            title = "Food",
            subtitle = "Cash · Lunch",
            amountText = "-₱85.00",
            isPositive = false,
        )

        composeRule.setContent {
            PitakaTheme {
                ReceiptPrintToast(
                    slip = slip,
                    reducedMotion = true,
                    hasUndo = true,
                    onUndo = { undoClicked++ },
                )
            }
        }

        composeRule.onNodeWithText("PRINTED · FOOD").assertIsDisplayed()
        composeRule.onNodeWithText("Cash · Lunch").assertIsDisplayed()
        composeRule.onNodeWithText("-₱85.00").assertIsDisplayed()
        composeRule.onNodeWithText("Undo").performClick()
        assertEquals(1, undoClicked)
    }

    @Test
    fun kwadernoLedgerRow_showsBayadStampWhenSettledAndBalanceWhenOpen() {
        composeRule.setContent {
            PitakaTheme {
                androidx.compose.foundation.layout.Column {
                    KwadernoLedgerRow(
                        leftTitle = "Ana Santos",
                        leftSubtitle = "Due Dec 20 · ₱200 paid",
                        rightAmount = "₱300.00",
                        isSettled = false,
                    )
                    KwadernoLedgerRow(
                        leftTitle = "Marco Cruz",
                        leftSubtitle = "Settled Dec 14",
                        rightAmount = "₱0.00",
                        isSettled = true,
                    )
                }
            }
        }

        composeRule.onNodeWithText("Ana Santos").assertIsDisplayed()
        composeRule.onNodeWithText("₱300.00").assertIsDisplayed()
        composeRule.onNodeWithText("Marco Cruz").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Paid in full").assertIsDisplayed()
    }

    @Test
    fun alkansyaVessel_exposesFillSemanticsForTargetedAndOpenEndedGoals() {
        composeRule.setContent {
            PitakaTheme {
                androidx.compose.foundation.layout.Row {
                    AlkansyaVessel(fillFraction = 0.5f, hasTarget = true, isReached = false, reducedMotion = true)
                    AlkansyaVessel(fillFraction = 1f, hasTarget = true, isReached = true, reducedMotion = true)
                    AlkansyaVessel(fillFraction = 0.4f, hasTarget = false, isReached = false, reducedMotion = true)
                }
            }
        }

        composeRule.onNodeWithContentDescription("Alkansya 50% full").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Alkansya goal reached").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Open-ended alkansya with savings").assertIsDisplayed()
    }
}
