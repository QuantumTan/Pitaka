package com.pitaka.app.ui.components

import android.app.Application
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.MonthlyCashFlowPoint
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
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
        marchNode.assertHeightIsAtLeast(48.dp)
        marchNode.performClick()
        assertEquals(YearMonth.of(2026, 3), selectedMonth)
    }
}
