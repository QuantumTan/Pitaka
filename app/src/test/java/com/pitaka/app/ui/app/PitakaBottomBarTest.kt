package com.pitaka.app.ui.app

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h800dp-xxhdpi")
class PitakaBottomBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tabsExposeAccessibleLabelsSelectionStateAndMinimumTouchTargets() {
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PitakaBottomBar(
                    selectedTab = PitakaTab.HOME,
                    reducedMotion = true,
                    onSelectTab = {},
                    onOpenQuickAdd = {},
                    onOpenQuickTransfer = {},
                )
            }
        }

        assertEquals("Plan", PitakaTab.PLAN.dockLabel)
        assertEquals("Plan", PitakaTab.PLAN.label)
        assertEquals("Ledger", PitakaTab.LEDGER.label)
        assertEquals("Stats", PitakaTab.STATS.label)

        PitakaTab.entries.forEach { tab ->
            val node = composeRule.onNodeWithContentDescription(tab.label)
            node.assertIsDisplayed()
            node.assertWidthIsAtLeast(48.dp)
            node.assertHeightIsAtLeast(48.dp)
            if (tab == PitakaTab.HOME) {
                node.assertIsSelected()
            } else {
                node.assertIsNotSelected()
            }
            composeRule.onNodeWithText(tab.dockLabel).assertIsDisplayed()
        }

        val addButton = composeRule.onNodeWithContentDescription("Add entry")
        addButton.assertIsDisplayed()
        addButton.assertWidthIsAtLeast(48.dp)
        addButton.assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun selectingAndReselectingTabsTriggerDistinctCallbacks() {
        var selected by mutableStateOf(PitakaTab.HOME)
        val reselected = mutableListOf<PitakaTab>()

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PitakaBottomBar(
                    selectedTab = selected,
                    reducedMotion = true,
                    onSelectTab = { selected = it },
                    onReselectTab = { reselected += it },
                    onOpenQuickAdd = {},
                    onOpenQuickTransfer = {},
                )
            }
        }

        // Re-tap already selected Home -> reselect callback
        composeRule.onNodeWithContentDescription("Home").performClick()
        composeRule.waitForIdle()
        assertEquals(PitakaTab.HOME, selected)
        assertEquals(listOf(PitakaTab.HOME), reselected)

        // Tap Ledger -> switches tab, does not fire reselect
        composeRule.onNodeWithContentDescription("Ledger").performClick()
        composeRule.waitForIdle()
        assertEquals(PitakaTab.LEDGER, selected)
        assertEquals(listOf(PitakaTab.HOME), reselected)
        composeRule.onNodeWithContentDescription("Ledger").assertIsSelected()
        composeRule.onNodeWithContentDescription("Home").assertIsNotSelected()

        // Re-tap Ledger -> fires reselect
        composeRule.onNodeWithContentDescription("Ledger").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(PitakaTab.HOME, PitakaTab.LEDGER), reselected)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun centerAddButtonSupportsTapLongPressAndAccessibilityQuickTransfer() {
        var quickAddCount = 0
        var quickTransferCount = 0

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                PitakaBottomBar(
                    selectedTab = PitakaTab.PLAN,
                    reducedMotion = true,
                    onSelectTab = {},
                    onOpenQuickAdd = { quickAddCount++ },
                    onOpenQuickTransfer = { quickTransferCount++ },
                )
            }
        }

        val addNode = composeRule.onNodeWithContentDescription("Add entry")
        addNode.performClick()
        composeRule.waitForIdle()
        assertEquals(1, quickAddCount)
        assertEquals(0, quickTransferCount)

        addNode.performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals(1, quickAddCount)
        assertEquals(1, quickTransferCount)

        val customActions = addNode.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        val transferAction = customActions.firstOrNull { it.label == "Quick transfer" }
        assertTrue("Expected Quick transfer custom accessibility action", transferAction != null)
        composeRule.runOnIdle {
            transferAction!!.action()
        }
        assertEquals(2, quickTransferCount)
    }

    @Test
    fun largeFontScaleRendersAllFiveDockSlotsWithoutHorizontalOverlap() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.5f),
            ) {
                PitakaTheme(darkTheme = false) {
                    PitakaBottomBar(
                        selectedTab = PitakaTab.STATS,
                        reducedMotion = true,
                        onSelectTab = {},
                        onOpenQuickAdd = {},
                        onOpenQuickTransfer = {},
                    )
                }
            }
        }

        val orderedDescriptions = listOf("Home", "Ledger", "Add entry", "Plan", "Stats")
        val bounds = orderedDescriptions.map { desc ->
            composeRule.onNodeWithContentDescription(desc).apply {
                assertIsDisplayed()
            }.getUnclippedBoundsInRoot()
        }

        for (index in 0 until bounds.lastIndex) {
            assertTrue(
                "Slot ${orderedDescriptions[index]} (${bounds[index].right}) overlaps ${orderedDescriptions[index + 1]} (${bounds[index + 1].left})",
                bounds[index].right <= bounds[index + 1].left + 1.dp,
            )
        }
    }

    @Test
    fun overdueCountBadgeDisplaysCountAndTalkBackAnnouncement() {
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PitakaBottomBar(
                    selectedTab = PitakaTab.HOME,
                    reducedMotion = true,
                    overdueCount = 3,
                    onSelectTab = {},
                    onOpenQuickAdd = {},
                    onOpenQuickTransfer = {},
                )
            }
        }

        composeRule.onNodeWithTag("pitaka_overdue_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("3").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Plan, 3 overdue items").assertIsDisplayed()
    }

    @Test
    fun overdueCountBadgeCapsVisualLabelAtNinePlusWhileAnnouncingExactCount() {
        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                PitakaBottomBar(
                    selectedTab = PitakaTab.PLAN,
                    reducedMotion = true,
                    overdueCount = 12,
                    onSelectTab = {},
                    onOpenQuickAdd = {},
                    onOpenQuickTransfer = {},
                )
            }
        }

        composeRule.onNodeWithText("9+").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Plan, 12 overdue items").assertIsDisplayed()
    }

    @Test
    fun legacyHasOverdueDuesFlagMapsToSingularOverdueAnnouncement() {
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PitakaBottomBar(
                    selectedTab = PitakaTab.HOME,
                    reducedMotion = true,
                    hasOverdueDues = true,
                    onSelectTab = {},
                    onOpenQuickAdd = {},
                    onOpenQuickTransfer = {},
                )
            }
        }

        composeRule.onNodeWithText("1").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Plan, 1 overdue item").assertIsDisplayed()
    }
}
