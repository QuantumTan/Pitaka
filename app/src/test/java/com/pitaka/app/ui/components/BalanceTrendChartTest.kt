package com.pitaka.app.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.calculator.BalanceTrendPoint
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
class BalanceTrendChartTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun computeBalanceTrendNormalizedY_handlesFlatSeriesAndLargeLongValues() {
        assertEquals(0.5f, computeBalanceTrendNormalizedY(500_000L, 500_000L, 500_000L), 0.0001f)
        assertEquals(0.0f, computeBalanceTrendNormalizedY(-2_000_000_000_000L, -2_000_000_000_000L, 2_000_000_000_000L), 0.0001f)
        assertEquals(0.5f, computeBalanceTrendNormalizedY(0L, -2_000_000_000_000L, 2_000_000_000_000L), 0.0001f)
        assertEquals(1.0f, computeBalanceTrendNormalizedY(2_000_000_000_000L, -2_000_000_000_000L, 2_000_000_000_000L), 0.0001f)
    }

    @Test
    fun balanceTrendLineChart_exposesSelectableTabsCustomActionsLiveRegionAndCanvasScrub() {
        val points = (1..12).map { month ->
            val net = (month - 4) * 100_000L
            BalanceTrendPoint(
                yearMonth = YearMonth.of(2026, month),
                assetsCentavos = net.coerceAtLeast(0L),
                liabilitiesCentavos = (-net).coerceAtLeast(0L),
                netWorthCentavos = net,
            )
        }

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                BalanceTrendLineChart(points = points)
            }
        }

        // Header has polite LiveRegion and starts on the latest month (December 2026)
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)).assertIsDisplayed()
        composeRule.onNodeWithText("December 2026").assertIsDisplayed()

        // Canvas exposes chartDesc and CustomAccessibilityActions (not duplicated on outer column)
        val canvasNode = composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
        canvasNode.assertIsDisplayed()
        val actions = canvasNode.fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        assertEquals(12, actions.size)
        val marchAction = actions.first { it.label.contains("March 2026") }
        composeRule.runOnIdle { marchAction.action() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("March 2026").assertIsDisplayed()

        // Month tabs use SelectableGroup, Role.Tab, full month+year description, and >= 48dp targets
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)).assertIsDisplayed()
        val janTab = composeRule.onNodeWithContentDescription("January 2026")
        janTab.assertIsDisplayed()
        janTab.assertWidthIsAtLeast(48.dp)
        janTab.assertHeightIsAtLeast(48.dp)
        janTab.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        janTab.performClick()
        composeRule.onNodeWithText("January 2026").assertIsDisplayed()

        // Tap on the right edge of the canvas scrubs back to December 2026
        canvasNode.performTouchInput {
            click(Offset(right - 4f, centerY))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("December 2026").assertIsDisplayed()
    }

    @Test
    fun balanceTrendLineChart_stacksHeaderAndScrollsTabsAtLargeFontScale() {
        val points = listOf(
            BalanceTrendPoint(YearMonth.of(2026, 10), 100_000L, 0L, 100_000L),
            BalanceTrendPoint(YearMonth.of(2026, 11), 250_000L, 0L, 250_000L),
            BalanceTrendPoint(YearMonth.of(2026, 12), 400_000L, 0L, 400_000L),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(baseDensity.density, fontScale = 1.5f),
                ) {
                    Box(modifier = Modifier.width(360.dp)) {
                        BalanceTrendLineChart(points = points)
                    }
                }
            }
        }

        val amountBounds = composeRule.onNodeWithText("₱4,000.00", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val deltaBounds = composeRule.onNodeWithText("+₱3,000.00 period", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(
            "Expected period delta (${deltaBounds.top}) to stack below value (${amountBounds.bottom}) at 1.5x font scale",
            deltaBounds.top >= amountBounds.bottom - 1.dp,
        )
        composeRule.onNodeWithContentDescription("October 2026")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun balanceTrendLineChart_keepsChronologicalLtrOrderUnderRtlLocale() {
        val points = listOf(
            BalanceTrendPoint(YearMonth.of(2026, 10), 100_000L, 0L, 100_000L),
            BalanceTrendPoint(YearMonth.of(2026, 11), 250_000L, 0L, 250_000L),
            BalanceTrendPoint(YearMonth.of(2026, 12), 400_000L, 0L, 400_000L),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(modifier = Modifier.width(360.dp)) {
                        BalanceTrendLineChart(points = points)
                    }
                }
            }
        }

        val octBounds = composeRule.onNodeWithContentDescription("October 2026").getUnclippedBoundsInRoot()
        val novBounds = composeRule.onNodeWithContentDescription("November 2026").getUnclippedBoundsInRoot()
        val decBounds = composeRule.onNodeWithContentDescription("December 2026").getUnclippedBoundsInRoot()
        assertTrue("Expected Oct (${octBounds.left}) left of Nov (${novBounds.left}) in RTL", octBounds.left < novBounds.left)
        assertTrue("Expected Nov (${novBounds.left}) left of Dec (${decBounds.left}) in RTL", novBounds.left < decBounds.left)

        // Left edge of canvas aligns with October (oldest) even under RTL parent.
        val canvasNode = composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
        canvasNode.performTouchInput {
            click(Offset(left + 4f, centerY))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("October 2026").assertIsDisplayed()
    }
}
