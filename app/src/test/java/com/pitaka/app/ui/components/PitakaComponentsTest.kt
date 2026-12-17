package com.pitaka.app.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pitaka.app.ui.app.PrintedReceiptSlip
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun bayadStamp_preservesPaidInFullAccessibilityInBothMotionModes() {
        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                Column {
                    BayadStamp(animateSlam = true, reducedMotion = false)
                }
            }
        }
        composeRule.onNodeWithContentDescription("Paid in full").assertIsDisplayed()
    }

    @Test
    fun rollingPesoText_updatesAccessibleAmountTextWhenValueChanges() {
        var amountText by mutableStateOf("₱4,250.50")
        composeRule.setContent {
            PitakaTheme {
                RollingPesoText(
                    text = amountText,
                    style = PitakaAmountStyles.hero,
                    color = Color.Black,
                    reducedMotion = false,
                )
            }
        }

        composeRule.onNodeWithText("₱4,250.50").assertIsDisplayed()
        composeRule.runOnIdle { amountText = "₱9,876.50" }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("₱9,876.50").assertIsDisplayed()
    }

    @Test
    fun primaryButton_whenLoadingExposesLoadingSemanticsAndIgnoresClicks() {
        var clicks = 0
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PrimaryButton(
                    text = "Save entry",
                    isLoading = true,
                    onClick = { clicks++ },
                )
            }
        }

        val node = composeRule.onNodeWithContentDescription("Loading, Save entry")
        node.assertIsDisplayed()
        node.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Loading"))
        node.performClick()
        assertEquals(0, clicks)
    }

    @Test
    fun savedEntryBar_exposesLiveRegionAndNonGestureDismissAction() {
        var dismissed = 0
        val slip = PrintedReceiptSlip(
            id = 2L,
            title = "Fare",
            subtitle = "Cash · Jeepney",
            amountText = "-₱15.00",
            isPositive = false,
        )

        composeRule.setContent {
            PitakaTheme {
                SavedEntryBar(
                    slip = slip,
                    reducedMotion = true,
                    hasUndo = false,
                    onUndo = {},
                    onDismiss = { dismissed++ },
                )
            }
        }

        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Dismiss receipt").performClick()
        assertEquals(1, dismissed)
    }

    @Test
    fun slidingSegmentBar_exposesSelectableGroupAndBayadStampDoesNotDuplicateText() {
        composeRule.setContent {
            PitakaTheme {
                Column {
                    PitakaSlidingSegmentBar(
                        options = listOf("Bills", "Utang"),
                        selectedOption = "Bills",
                        labelFor = { it },
                        onSelect = {},
                    )
                    BayadStamp(animateSlam = false, reducedMotion = true)
                }
            }
        }

        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Paid in full").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("BAYAD").fetchSemanticsNodes().isEmpty())
    }
}
