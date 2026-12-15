package com.pitaka.app.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pitaka.app.ui.app.PrintedReceiptSlip
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class PitakaComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun savedEntryBar_displaysSavedEntryAndTriggersUndoUnderReducedMotion() {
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
                SavedEntryBar(
                    slip = slip,
                    reducedMotion = true,
                    hasUndo = true,
                    onUndo = { undoClicked++ },
                )
            }
        }

        composeRule.onNodeWithText("Food").assertIsDisplayed()
        composeRule.onNodeWithText("Cash · Lunch").assertIsDisplayed()
        composeRule.onNodeWithText("-₱85.00").assertIsDisplayed()
        composeRule.onNodeWithText("Undo").performClick()
        assertEquals(1, undoClicked)
    }

    @Test
    fun debtPersonRow_showsPaidLabelWhenSettledAndBalanceWhenOpen() {
        composeRule.setContent {
            PitakaTheme {
                Column {
                    DebtPersonRow(
                        leftTitle = "Ana Santos",
                        leftSubtitle = "Due Dec 20 · ₱200 paid",
                        rightAmount = "₱300.00",
                        isSettled = false,
                    )
                    DebtPersonRow(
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
    fun rollingPesoText_andSlidingSegmentBar_preserveAccessibleTextAndSelection() {
        var picked = "Bills"
        composeRule.setContent {
            PitakaTheme {
                Column {
                    RollingPesoText(
                        text = "₱4,250.50",
                        style = PitakaAmountStyles.hero,
                        color = Color.Black,
                        reducedMotion = false,
                    )
                    PitakaSlidingSegmentBar(
                        options = listOf("Bills", "Utang"),
                        selectedOption = picked,
                        labelFor = { it },
                        onSelect = { picked = it },
                    )
                }
            }
        }

        composeRule.onNodeWithText("₱4,250.50").assertIsDisplayed()
        composeRule.onNodeWithText("Utang").performClick()
        assertEquals("Utang", picked)
    }
}
