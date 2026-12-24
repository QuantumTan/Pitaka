package com.pitaka.app.ui.components

import android.app.Application
import android.content.Context
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.R
import com.pitaka.app.ui.app.PrintedReceiptSlip
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.xmlpull.v1.XmlPullParser
import java.time.LocalDate
import java.time.ZoneOffset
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
            subtitle = "Cash, Lunch",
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
        composeRule.onNodeWithText("Cash, Lunch").assertIsDisplayed()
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
                        leftSubtitle = "Due Dec 20, ₱200 paid",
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
            subtitle = "Cash, Jeepney",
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

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun pitakaModalSheet_usesDarkerScrimInDarkModeAndRendersContent() {
        assertEquals(0.60f, pitakaModalSheetScrimColor(isDark = true).alpha, 0.001f)
        assertEquals(0.36f, pitakaModalSheetScrimColor(isDark = false).alpha, 0.001f)

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                PitakaModalSheet(onDismissRequest = {}) {
                    Text("Dark modal content")
                }
            }
        }

        composeRule.onNodeWithText("Dark modal content").assertIsDisplayed()
    }

    @Test
    fun slidingSegmentBar_switchesToScrollableStripOnNarrow4TabsAndLargeFont() {
        var selected by mutableStateOf("Planned")
        val tabs = listOf("Planned", "Budgets", "Utang", "Alkansya")

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(baseDensity.density, fontScale = 1.5f),
                ) {
                    Box(modifier = Modifier.width(360.dp)) {
                        PitakaSlidingSegmentBar(
                            options = tabs,
                            selectedOption = selected,
                            labelFor = { it },
                            onSelect = { selected = it },
                            reducedMotion = true,
                        )
                    }
                }
            }
        }

        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)).assertIsDisplayed()
        val alkansya = composeRule.onNodeWithText("Alkansya")
        alkansya.performScrollTo()
        alkansya.assertIsDisplayed()
        alkansya.assertHeightIsAtLeast(48.dp)
        alkansya.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        alkansya.performClick()
        assertEquals("Alkansya", selected)
    }

    @Test
    fun quickWidgetLayout_usesStringResourcesNoFontPaddingAndAdequateHeight() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = LayoutInflater.from(context).inflate(R.layout.widget_pitaka_quick, null) as LinearLayout
        val density = context.resources.displayMetrics.density
        val expectedPadPx = (6f * density + 0.5f).toInt()
        assertEquals(expectedPadPx, root.paddingTop)
        assertEquals(expectedPadPx, root.paddingBottom)

        val everydayLabel = root.findViewById<TextView>(R.id.widget_everyday_label)
        val balanceView = root.findViewById<TextView>(R.id.widget_everyday_balance)
        val summaryView = root.findViewById<TextView>(R.id.widget_today_summary)
        val addButton = root.findViewById<TextView>(R.id.widget_add_button)

        assertFalse(everydayLabel.includeFontPadding)
        assertFalse(balanceView.includeFontPadding)
        assertFalse(summaryView.includeFontPadding)

        assertEquals(context.getString(R.string.widget_everyday_label), everydayLabel.text.toString())
        assertEquals(context.getString(R.string.widget_default_balance), balanceView.text.toString())
        assertEquals(context.getString(R.string.widget_empty_today), summaryView.text.toString())
        assertEquals(context.getString(R.string.widget_add_button), addButton.text.toString())

        val parser = context.resources.getXml(R.xml.pitaka_widget_info)
        var minHeightAttr: String? = null
        var minResizeHeightAttr: String? = null
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "appwidget-provider") {
                minHeightAttr = parser.getAttributeValue("http://schemas.android.com/apk/res/android", "minHeight")
                minResizeHeightAttr = parser.getAttributeValue("http://schemas.android.com/apk/res/android", "minResizeHeight")
                break
            }
            parser.next()
        }
        val minHeightDp = minHeightAttr?.replace("dp", "")?.replace("dip", "")?.toFloatOrNull() ?: 0f
        val minResizeHeightDp = minResizeHeightAttr?.replace("dp", "")?.replace("dip", "")?.toFloatOrNull() ?: 0f
        assertTrue("Expected minHeight >= 84dp, got $minHeightAttr", minHeightDp >= 84f)
        assertTrue("Expected minResizeHeight >= 72dp, got $minResizeHeightAttr", minResizeHeightDp >= 72f)
    }

    @Test
    fun savedEntryBar_showsDismissButtonAlongsideUndoAndExposesExplicitLiveRegionAnnouncement() {
        var undoClicked = 0
        var dismissed = 0
        val slip = PrintedReceiptSlip(
            id = 3L,
            title = "Grocery",
            subtitle = "GCash, Market",
            amountText = "-₱450.00",
            isPositive = false,
        )

        composeRule.setContent {
            PitakaTheme {
                SavedEntryBar(
                    slip = slip,
                    reducedMotion = true,
                    hasUndo = true,
                    onUndo = { undoClicked++ },
                    onDismiss = { dismissed++ },
                )
            }
        }

        val liveNode = composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        liveNode.assertIsDisplayed()
        val liveDesc = liveNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)
            ?.joinToString(" ")
            .orEmpty()
        assertTrue("Expected explicit liveRegion announcement, got: $liveDesc", liveDesc.contains("Grocery"))
        assertTrue("Expected amount in liveRegion announcement, got: $liveDesc", liveDesc.contains("-₱450.00"))

        val dismissButton = composeRule.onNodeWithContentDescription("Dismiss receipt")
        dismissButton.assertIsDisplayed()
        dismissButton.assertWidthIsAtLeast(48.dp)
        dismissButton.assertHeightIsAtLeast(48.dp)
        dismissButton.performClick()
        assertEquals(1, dismissed)

        composeRule.onNodeWithText("Undo").assertIsDisplayed().performClick()
        assertEquals(1, undoClicked)
    }

    @Test
    fun savedEntryBar_swipeDownPastThresholdDismissesCleanly() {
        var dismissed = 0
        val slip = PrintedReceiptSlip(
            id = 4L,
            title = "Coffee",
            subtitle = "Cash, Cafe",
            amountText = "-₱140.00",
            isPositive = false,
        )

        composeRule.setContent {
            PitakaTheme {
                SavedEntryBar(
                    slip = slip,
                    reducedMotion = true,
                    hasUndo = true,
                    onUndo = {},
                    onDismiss = { dismissed++ },
                )
            }
        }

        composeRule.onNodeWithText("Coffee").performTouchInput {
            swipeDown(startY = 0f, endY = 260f)
        }
        composeRule.waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test
    fun datePickerDialog_rendersInDarkModeAndInvokesDismiss() {
        var dismissed = 0
        val initialMillis = LocalDate.of(2026, 12, 19)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                PitakaDatePickerDialog(
                    initialSelectedMillis = initialMillis,
                    onConfirmDate = {},
                    onDismiss = { dismissed++ },
                )
            }
        }

        composeRule.onNodeWithText("Cancel").assertIsDisplayed().performClick()
        assertEquals(1, dismissed)
    }

    @Test
    fun pitakaListRow_stacksTrailingBelowTitleAtLargeFontScale() {
        var clicked = 0
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(baseDensity.density, fontScale = 2.0f),
                ) {
                    Box(modifier = Modifier.width(360.dp)) {
                        PitakaListRow(
                            title = "Meralco Monthly Electricity Bill",
                            subtitle = "Due every 15th of the month",
                            trailing = { Text("₱4,850.00") },
                            onClick = { clicked++ },
                        )
                    }
                }
            }
        }

        val titleNode = composeRule.onNodeWithText("Meralco Monthly Electricity Bill", useUnmergedTree = true)
        val amountNode = composeRule.onNodeWithText("₱4,850.00", useUnmergedTree = true)
        val titleBounds = titleNode.getUnclippedBoundsInRoot()
        val amountBounds = amountNode.getUnclippedBoundsInRoot()

        assertTrue(
            "Expected trailing amount (${amountBounds.top}) to stack below title (${titleBounds.bottom}) at 2.0x font scale",
            amountBounds.top >= titleBounds.bottom - 1.dp,
        )
        composeRule.onNodeWithText("Meralco Monthly Electricity Bill").performClick()
        assertEquals(1, clicked)
    }

    @Test
    fun pitakaLogoMark_rendersOverloadsWithoutInvokingUnusedSheenProvider() {
        var sheenCalls = 0
        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                Column {
                    PitakaLogoMark(contentDescription = "Pitaka static mark")
                    PitakaLogoMark(
                        flapProgressProvider = { 1f },
                        dotScaleProvider = { 1f },
                        billPeekProgressProvider = { 0f },
                        sheenProgressProvider = {
                            sheenCalls++
                            0f
                        },
                        contentDescription = "Pitaka animated mark",
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription("Pitaka static mark").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Pitaka animated mark").assertIsDisplayed()
        assertEquals(0, sheenCalls)
    }

    @Test
    fun categoryVectorFor_doesNotMatchPawIconForCatPrefixedIdsOrSubstrings() {
        assertEquals(
            Icons.Rounded.AccountBalanceWallet,
            categoryVectorFor("cat_inc_allowance", "Allowance"),
        )
        assertEquals(
            Icons.Rounded.AccountBalanceWallet,
            categoryVectorFor("account_balance_wallet", "Allowance"),
        )
        assertEquals(
            Icons.Rounded.Work,
            categoryVectorFor("cat_inc_salary", "Salary"),
        )
        assertEquals(
            PitakaPesoIcon,
            categoryVectorFor("cat_exp_other", "Other expense"),
        )
        assertEquals(
            PitakaPesoIcon,
            categoryVectorFor(null, "Vacation"),
        )
        assertEquals(
            PitakaPesoIcon,
            categoryVectorFor(null, "Catering"),
        )
        assertEquals(
            Icons.Rounded.Pets,
            categoryVectorFor("pets", "Pets"),
        )
        assertEquals(
            Icons.Rounded.Pets,
            categoryVectorFor(null, "My Cat"),
        )
    }
}
