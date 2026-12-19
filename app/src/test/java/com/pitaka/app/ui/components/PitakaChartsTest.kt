package com.pitaka.app.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.MonthlyCashFlowPoint
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class PitakaChartsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun incomeExpenseBarChart_rendersAndSelectsMonthOnLabelClick() {
        var selectedMonth = YearMonth.of(2026, 12)
        val points = listOf(
            MonthlyCashFlowPoint(YearMonth.of(2026, 10), 400_000L, 250_000L),
            MonthlyCashFlowPoint(YearMonth.of(2026, 11), 500_000L, 300_000L),
            MonthlyCashFlowPoint(YearMonth.of(2026, 12), 600_000L, 350_000L),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                IncomeExpenseBarChart(
                    points = points,
                    selectedMonth = selectedMonth,
                    onSelectMonth = { selectedMonth = it },
                    averageExpenseCentavos = 300_000L,
                    reducedMotion = true,
                )
            }
        }

        composeRule.onNodeWithText("Income").assertIsDisplayed()
        composeRule.onNodeWithText("Expenses").assertIsDisplayed()
        composeRule.onNodeWithText("Avg out ₱3k").assertIsDisplayed()
        composeRule.onNodeWithText("Nov").assertIsDisplayed().performClick()

        assertEquals(YearMonth.of(2026, 11), selectedMonth)
    }

    @Test
    fun categoryDonutChart_rendersTotalAndSelectedCategoryReadout() {
        val categories = listOf(
            CategorySpend("cat_food", "Food", 150_000L),
            CategorySpend("cat_fare", "Fare", 50_000L),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                CategoryDonutChart(
                    categories = categories,
                    totalExpenseCentavos = 200_000L,
                    selectedCategoryId = "cat_food",
                    onToggleCategory = {},
                    reducedMotion = true,
                )
            }
        }

        composeRule.onNodeWithText("75% of expenses").assertIsDisplayed()
        composeRule.onNodeWithText("₱1,500.00").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(
            "Category donut chart. Filtering Food, ₱1,500.00, 75 percent.",
        ).assertIsDisplayed()
    }

    @Test
    fun categoryPieChart_rendersTotalSelectsSliceAndMasksBalances() {
        var selectedId by mutableStateOf<String?>(null)
        var masked by mutableStateOf(false)
        val categories = listOf(
            CategorySpend("cat_food", "Food", 150_000L),
            CategorySpend("cat_fare", "Fare", 50_000L),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                CategoryPieChart(
                    categories = categories,
                    totalExpenseCentavos = 200_000L,
                    selectedCategoryId = selectedId,
                    onToggleCategory = { id -> selectedId = if (selectedId == id) null else id },
                    maskBalances = masked,
                    reducedMotion = true,
                )
            }
        }

        composeRule.onNodeWithText("Total expenses").assertIsDisplayed()
        composeRule.onNodeWithText("₱2,000.00").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(
            "Spending pie chart. Total expenses ₱2,000.00 across 2 slices.",
        ).assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Food: ₱1,500.00, 75 percent").performClick()
        assertEquals("cat_food", selectedId)
        composeRule.onNodeWithText("Food (75%)").assertIsDisplayed()
        composeRule.onNodeWithText("₱1,500.00").assertIsDisplayed()

        masked = true
        composeRule.onNodeWithText("Food (75%)").assertIsDisplayed()
        composeRule.onAllNodesWithText("••••").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("₱1,500.00").assertDoesNotExist()
    }

    @Test
    fun categoryPieChart_consolidatesTailCategoriesIntoOtherBucket() {
        var toggledId: String? = null
        val categories = listOf(
            CategorySpend("c1", "Food", 50_000L),
            CategorySpend("c2", "Rent", 40_000L),
            CategorySpend("c3", "Fare", 30_000L),
            CategorySpend("c4", "Bills", 20_000L),
            CategorySpend("c5", "Load", 15_000L),
            CategorySpend("c6", "Coffee", 10_000L),
            CategorySpend("c7", "Snacks", 5_000L),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                CategoryPieChart(
                    categories = categories,
                    totalExpenseCentavos = 170_000L,
                    selectedCategoryId = null,
                    onToggleCategory = { toggledId = it },
                    reducedMotion = true,
                )
            }
        }

        composeRule.onNodeWithText("Other (2)").assertIsDisplayed().performClick()
        assertEquals(PIE_OTHER_CATEGORY_ID, toggledId)
    }

    @Test
    fun dailySpendBarChart_defaultsToPeakDayReadout() {
        val points = listOf(
            DailySpendPoint(LocalDate.of(2026, 12, 1), 0L, 500_000L),
            DailySpendPoint(LocalDate.of(2026, 12, 2), 125_000L, 0L),
            DailySpendPoint(LocalDate.of(2026, 12, 3), 25_000L, 0L),
        )

        composeRule.setContent {
            PitakaTheme {
                DailySpendBarChart(
                    points = points,
                    reducedMotion = true,
                )
            }
        }

        composeRule.onNodeWithText("Dec 2").assertIsDisplayed()
        composeRule.onNodeWithText("Spent ₱1,250.00").assertIsDisplayed()
    }

    @Test
    fun formatCompactPesoAxis_formatsScalesCleanly() {
        assertEquals("₱0", formatCompactPesoAxis(0L))
        assertEquals("₱850", formatCompactPesoAxis(85_000L))
        assertEquals("₱1.5k", formatCompactPesoAxis(150_000L))
        assertEquals("₱3k", formatCompactPesoAxis(300_000L))
        assertEquals("₱24k", formatCompactPesoAxis(2_400_000L))
        assertEquals("₱1.2M", formatCompactPesoAxis(120_000_000L))
    }

    @Test
    fun dailySpendBarChart_exposesTalkBackCustomActionsAndSelectsDayWhileFiltered() {
        val day1 = LocalDate.of(2026, 12, 1)
        val day2 = LocalDate.of(2026, 12, 2)
        val day3 = LocalDate.of(2026, 12, 3)
        var selectedDay by mutableStateOf<Long?>(day2.toEpochDay())
        val points = listOf(
            DailySpendPoint(day1, 0L, 500_000L),
            DailySpendPoint(day2, 125_000L, 0L),
            DailySpendPoint(day3, 25_000L, 0L),
        )

        composeRule.setContent {
            PitakaTheme {
                DailySpendBarChart(
                    points = points,
                    selectedEpochDay = selectedDay,
                    onToggleDay = { selectedDay = it },
                    reducedMotion = true,
                )
            }
        }

        val chartNode = composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
        val actions = chartNode.fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        assertTrue("Expected Next day / Previous day actions", actions.any { it.label.contains("Next day") })
        val nextAction = actions.first { it.label.contains("Next day") }
        composeRule.runOnIdle { nextAction.action() }
        composeRule.waitForIdle()
        assertEquals(day3.toEpochDay(), selectedDay)
    }

    @Test
    fun incomeExpenseBarChart_denseModeUsesFullMonthDescriptionsAndAccessibleTargets() {
        var selectedMonth = YearMonth.of(2026, 12)
        val points = (1..12).map { m ->
            MonthlyCashFlowPoint(YearMonth.of(2026, m), 300_000L, 150_000L)
        }

        composeRule.setContent {
            PitakaTheme {
                IncomeExpenseBarChart(
                    points = points,
                    selectedMonth = selectedMonth,
                    onSelectMonth = { selectedMonth = it },
                    averageExpenseCentavos = 150_000L,
                    reducedMotion = true,
                )
            }
        }

        val marchNode = composeRule.onNodeWithContentDescription(
            "March 2026",
            substring = true,
        )
        marchNode.assertIsDisplayed()
        marchNode.assertWidthIsAtLeast(48.dp)
        marchNode.assertHeightIsAtLeast(48.dp)
        marchNode.performClick()
        assertEquals(YearMonth.of(2026, 3), selectedMonth)
    }

    @Test
    fun buildDonutSlices_clampsTinySliceDrawSweepAndHitTestsByRawSweep() {
        val categories = listOf(
            CategorySpend("tiny", "Tiny", 50L), // 0.05% -> rawSweep ~0.18 deg
            CategorySpend("major", "Major", 99_950L),
        )
        val slices = buildDonutSlices(categories) { Color.Blue }
        val tiny = slices[0]
        val major = slices[1]

        assertTrue("drawSweep (${tiny.sweepAngle}) must never exceed rawSweep (${tiny.rawSweep})", tiny.sweepAngle <= tiny.rawSweep)
        assertEquals(360f, tiny.rawSweep + major.rawSweep, 0.01f)

        // Tap at 0.1 deg hits tiny; tap at 1.0 deg hits major (tiny does NOT steal neighbor's tap)
        assertEquals("tiny", hitTestDonutSlice(slices, 0.1f)?.category?.categoryId)
        assertEquals("major", hitTestDonutSlice(slices, 1.0f)?.category?.categoryId)
    }

    @Test
    fun shouldDrawPieSliceLabel_hidesLabelWhenMeasuredWidthExceedsChord() {
        // 42 deg slice at labelDist = 40px -> chord = 2 * 40 * sin(21 deg) ~= 28.67px
        assertTrue(
            shouldDrawPieSliceLabel(
                sliceCount = 3,
                sweepAngleDeg = 42f,
                labelDistPx = 40f,
                labelWidthPx = 20f,
                labelHeightPx = 12f,
                radiusPx = 66f,
                horizontalMarginPx = 6f,
            ),
        )
        assertFalse(
            shouldDrawPieSliceLabel(
                sliceCount = 3,
                sweepAngleDeg = 42f,
                labelDistPx = 40f,
                labelWidthPx = 30f,
                labelHeightPx = 12f,
                radiusPx = 66f,
                horizontalMarginPx = 6f,
            ),
        )
        // Single 360 deg slice always centers inside the pie
        assertTrue(
            shouldDrawPieSliceLabel(
                sliceCount = 1,
                sweepAngleDeg = 360f,
                labelDistPx = 0f,
                labelWidthPx = 40f,
                labelHeightPx = 18f,
                radiusPx = 66f,
                horizontalMarginPx = 6f,
            ),
        )
    }

    @Test
    fun incomeExpenseBarChart_stacksLegendHeaderAtLargeFontScale() {
        val points = (1..12).map { m ->
            MonthlyCashFlowPoint(YearMonth.of(2026, m), 300_000L, 150_000L)
        }

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(baseDensity.density, fontScale = 1.5f),
                ) {
                    Box(modifier = Modifier.width(360.dp)) {
                        IncomeExpenseBarChart(
                            points = points,
                            selectedMonth = YearMonth.of(2026, 12),
                            onSelectMonth = {},
                            averageExpenseCentavos = 150_000L,
                            reducedMotion = true,
                        )
                    }
                }
            }
        }

        val incomeBounds = composeRule.onNodeWithText("Income").getUnclippedBoundsInRoot()
        val avgBounds = composeRule.onNodeWithText("Avg out ₱1.5k").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Avg out (${avgBounds.top}) to stack below Income legend (${incomeBounds.bottom}) at 1.5x font scale",
            avgBounds.top >= incomeBounds.bottom - 1.dp,
        )
    }

    @Test
    fun buildDailyAxisTicks_filtersToPresentDaysWithoutStackingAtZero() {
        val partialStart = listOf(
            DailySpendPoint(LocalDate.of(2026, 12, 1), 10_000L, 0L),
            DailySpendPoint(LocalDate.of(2026, 12, 2), 20_000L, 0L),
            DailySpendPoint(LocalDate.of(2026, 12, 3), 5_000L, 0L),
        )
        val startTicks = buildDailyAxisTicks(partialStart)
        assertEquals(listOf(0 to 1, 1 to 2, 2 to 3), startTicks)

        val partialMid = (11..18).map { day ->
            DailySpendPoint(LocalDate.of(2026, 12, day), 10_000L, 0L)
        }
        val midTicks = buildDailyAxisTicks(partialMid)
        assertEquals(midTicks.map { it.first }.distinct().size, midTicks.size)
        assertTrue(midTicks.all { (idx, day) -> idx in partialMid.indices && partialMid[idx].date.dayOfMonth == day })

        val fullMonth = (1..31).map { day ->
            DailySpendPoint(LocalDate.of(2026, 12, day), 10_000L, 0L)
        }
        val fullTicks = buildDailyAxisTicks(fullMonth)
        assertEquals(listOf(0 to 1, 9 to 10, 19 to 20, 30 to 31), fullTicks)
    }

    @Test
    fun formatCompactPesoAxis_rollsOverBefore1000kAndFormatsBillions() {
        assertEquals("₱999k", formatCompactPesoAxis(99_940_000L))
        assertEquals("₱1.0M", formatCompactPesoAxis(99_950_000L))
        assertEquals("₱1.0M", formatCompactPesoAxis(99_960_000L))
        assertEquals("-₱1.0M", formatCompactPesoAxis(-99_960_000L))
        assertEquals("₱999.4M", formatCompactPesoAxis(99_940_000_000L))
        assertEquals("₱1.0B", formatCompactPesoAxis(99_950_000_000L))
        assertEquals("₱1.2B", formatCompactPesoAxis(120_000_000_000L))
        assertEquals("-₱2.5B", formatCompactPesoAxis(-250_000_000_000L))
    }

    @Test
    fun incomeExpenseBarChart_keepsChronologicalLtrOrderUnderRtlLocale() {
        val points = listOf(
            MonthlyCashFlowPoint(YearMonth.of(2026, 10), 400_000L, 250_000L),
            MonthlyCashFlowPoint(YearMonth.of(2026, 11), 500_000L, 300_000L),
            MonthlyCashFlowPoint(YearMonth.of(2026, 12), 600_000L, 350_000L),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(modifier = Modifier.width(360.dp)) {
                        IncomeExpenseBarChart(
                            points = points,
                            selectedMonth = YearMonth.of(2026, 12),
                            onSelectMonth = {},
                            reducedMotion = true,
                        )
                    }
                }
            }
        }

        val octBounds = composeRule.onNodeWithText("Oct").getUnclippedBoundsInRoot()
        val novBounds = composeRule.onNodeWithText("Nov").getUnclippedBoundsInRoot()
        val decBounds = composeRule.onNodeWithText("Dec").getUnclippedBoundsInRoot()
        assertTrue("Expected Oct (${octBounds.left}) left of Nov (${novBounds.left}) in RTL", octBounds.left < novBounds.left)
        assertTrue("Expected Nov (${novBounds.left}) left of Dec (${decBounds.left}) in RTL", novBounds.left < decBounds.left)
    }

    @Test
    fun dailySpendBarChart_keepsChronologicalAxisTicksUnderRtlLocale() {
        val points = (1..31).map { day ->
            DailySpendPoint(LocalDate.of(2026, 12, day), day * 1_000L, 0L)
        }

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(modifier = Modifier.width(360.dp)) {
                        DailySpendBarChart(
                            points = points,
                            reducedMotion = true,
                        )
                    }
                }
            }
        }

        val day1Bounds = composeRule.onNodeWithText("1").getUnclippedBoundsInRoot()
        val day10Bounds = composeRule.onNodeWithText("10").getUnclippedBoundsInRoot()
        val day20Bounds = composeRule.onNodeWithText("20").getUnclippedBoundsInRoot()
        val day31Bounds = composeRule.onNodeWithText("31").getUnclippedBoundsInRoot()
        assertTrue("Expected tick 1 left of 10 in RTL", day1Bounds.left < day10Bounds.left)
        assertTrue("Expected tick 10 left of 20 in RTL", day10Bounds.left < day20Bounds.left)
        assertTrue("Expected tick 20 left of 31 in RTL", day20Bounds.left < day31Bounds.left)
    }

    @Test
    fun computeProportionRibbonLayout_normalizesWidthsSoTrailingSegmentsNeverClampToZero() {
        val amounts = listOf(1_000_000L) + List(20) { 1L }
        val layout = computeProportionRibbonLayout(
            amounts = amounts,
            totalWidthPx = 200f,
            gapPx = 4f,
            minSegmentPx = 4f,
        )

        assertEquals(amounts.size, layout.segmentWidthsPx.size)
        assertTrue("All ribbon segments must stay visible (> 0px)", layout.segmentWidthsPx.all { it > 0f })
        val totalSpan = layout.segmentWidthsPx.sum() + layout.gapPx * (amounts.size - 1)
        assertEquals(200f, totalSpan, 0.05f)

        // Extreme density where gaps alone exceed total width still keeps every category visible.
        val denseAmounts = List(60) { 100L }
        val denseLayout = computeProportionRibbonLayout(
            amounts = denseAmounts,
            totalWidthPx = 100f,
            gapPx = 4f,
            minSegmentPx = 4f,
        )
        assertEquals(60, denseLayout.segmentWidthsPx.size)
        assertTrue("All dense ribbon segments must stay visible (> 0px)", denseLayout.segmentWidthsPx.all { it > 0f })
        val denseTotal = denseLayout.segmentWidthsPx.sum() + denseLayout.gapPx * (denseAmounts.size - 1)
        assertEquals(100f, denseTotal, 0.05f)
    }

    @Test
    fun categoryProportionRibbon_clearsSemanticsAsDecorative() {
        val categories = listOf(
            CategorySpend("c1", "Food", 150_000L),
            CategorySpend("c2", "Fare", 50_000L),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                Box(modifier = Modifier.testTag("ribbonHost")) {
                    CategoryProportionRibbon(
                        categories = categories,
                        totalExpenseCentavos = 200_000L,
                        selectedCategoryId = null,
                    )
                }
            }
        }

        val hostNode = composeRule.onNodeWithTag("ribbonHost", useUnmergedTree = true).fetchSemanticsNode()
        val ribbonNode = hostNode.children.single()
        assertTrue("Expected decorative ribbon to clear semantics", ribbonNode.config.isClearingSemantics)
        assertEquals(null, ribbonNode.config.getOrNull(SemanticsProperties.ContentDescription))
    }
}
