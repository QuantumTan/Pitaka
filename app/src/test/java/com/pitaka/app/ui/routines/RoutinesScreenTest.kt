package com.pitaka.app.ui.routines

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pitaka.app.domain.calculator.RoutineScheduleCalculator
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.PendingRoutineItem
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineOccurrence
import com.pitaka.app.domain.model.RoutineOccurrenceStatus
import com.pitaka.app.domain.model.RoutineRule
import com.pitaka.app.domain.model.RoutineRuleItem
import com.pitaka.app.domain.model.RoutineSuggestion
import com.pitaka.app.domain.model.StarterIds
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
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class RoutinesScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 17).toEpochDay()

    private val sampleRule = RoutineRule(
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
        startEpochDay = today,
        createdAtMillis = 1_700_000_000_000L,
    )

    @Test
    fun routinesScreen_displaysPendingSuggestionAndConfiguredRoutineActions() {
        var confirmedOccurrenceId: String? = null
        var dismissedSignature: String? = null

        val pendingItem = PendingRoutineItem(
            occurrence = RoutineOccurrence(
                id = "occ_1",
                routineRuleId = sampleRule.id,
                scheduledEpochDay = today,
                triggerMinuteOfDay = 7 * 60,
                expectedAmountCentavos = 15_00L,
                status = RoutineOccurrenceStatus.PENDING,
                confirmedAmountCentavos = null,
                confirmedAtMillis = null,
                transactionId = null,
            ),
            rule = sampleRule,
            categoryName = "Fare & transport",
            categoryIconKey = "directions_bus",
            defaultWalletName = "Cash",
        )

        val suggestion = RoutineSuggestion(
            signature = "EXPENSE|cat_expense_food|note:lunch",
            title = "Lunch",
            direction = PlannedFlowDirection.EXPENSE,
            suggestedAmountCentavos = 85_00L,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            categoryName = "Food",
            categoryIconKey = "restaurant",
            suggestedWalletId = StarterIds.WALLET_CASH_ID,
            suggestedWalletName = "Cash",
            suggestedDaysOfWeekMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
            suggestedTriggerMinuteOfDay = 12 * 60,
            matchedDaysCount = 5,
            confidenceScore = 0.85f,
            reasonSummary = "Logged 5 days on weekdays around 12:00 PM (usually ₱85.00)",
        )

        val state = RoutinesUiState(
            todayEpochDay = today,
            pendingOccurrences = listOf(pendingItem),
            routines = listOf(
                RoutineRuleItem(
                    rule = sampleRule,
                    categoryName = "Fare & transport",
                    categoryIconKey = "directions_bus",
                    defaultWalletName = "Cash",
                    confirmedCount = 4,
                    skippedCount = 0,
                ),
            ),
            suggestions = listOf(suggestion),
            wallets = listOf(
                WalletWithBalance(
                    wallet = Wallet(StarterIds.WALLET_CASH_ID, "Cash", WalletKind.CASH, 0L),
                    balanceCentavos = 50_000L,
                ),
            ),
            expenseCategories = listOf(
                Category(StarterIds.CAT_EXPENSE_FARE_ID, "Fare & transport", CategoryDirection.EXPENSE, "directions_bus", false, 1),
                Category(StarterIds.CAT_EXPENSE_FOOD_ID, "Food", CategoryDirection.EXPENSE, "restaurant", false, 0),
            ),
            incomeCategories = listOf(
                Category(StarterIds.CAT_INCOME_ALLOWANCE_ID, "Allowance", CategoryDirection.INCOME, "account_balance_wallet", false, 0),
            ),
            defaultWalletId = StarterIds.WALLET_CASH_ID,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                RoutinesScreen(
                    state = state,
                    onBack = {},
                    onCreateRoutine = { _, _, _, _, _, _, _, _, _, _ -> Result.success("new_id") },
                    onUpdateRoutine = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onSetRoutineActive = { _, _ -> Result.success(Unit) },
                    onDeleteRoutine = { Result.success(Unit) },
                    onConfirmOccurrence = { occId, _, _, _ ->
                        confirmedOccurrenceId = occId
                        Result.success("txn_1")
                    },
                    onConfirmAllPending = { Result.success(Unit) },
                    onSkipOccurrence = { Result.success(Unit) },
                    onSkipOlderPending = { Result.success(Unit) },
                    onDismissSuggestion = { dismissedSignature = it },
                )
            }
        }

        composeRule.onNodeWithText("Routines").assertIsDisplayed()
        composeRule.onNodeWithText("Today's rhythm").assertIsDisplayed()
        composeRule.onNodeWithText("Due routines (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Recommended from your history").assertIsDisplayed()
        composeRule.onNodeWithText("Lunch").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Confirm Morning fare").performClick()
        assertEquals("occ_1", confirmedOccurrenceId)

        composeRule.onNodeWithText("Dismiss").performClick()
        assertEquals(suggestion.signature, dismissedSignature)
    }

    @Test
    fun routinesScreen_surfacesInlineErrorWhenRoutineActionFails() {
        val pendingItem = PendingRoutineItem(
            occurrence = RoutineOccurrence(
                id = "occ_fail",
                routineRuleId = sampleRule.id,
                scheduledEpochDay = today,
                triggerMinuteOfDay = 7 * 60,
                expectedAmountCentavos = 15_00L,
                status = RoutineOccurrenceStatus.PENDING,
                confirmedAmountCentavos = null,
                confirmedAtMillis = null,
                transactionId = null,
            ),
            rule = sampleRule,
            categoryName = "Fare & transport",
            categoryIconKey = "directions_bus",
            defaultWalletName = "Cash",
        )
        val state = RoutinesUiState(
            todayEpochDay = today,
            pendingOccurrences = listOf(pendingItem),
            routines = listOf(
                RoutineRuleItem(
                    rule = sampleRule,
                    categoryName = "Fare & transport",
                    categoryIconKey = "directions_bus",
                    defaultWalletName = "Cash",
                    confirmedCount = 0,
                    skippedCount = 0,
                ),
            ),
            wallets = listOf(
                WalletWithBalance(
                    wallet = Wallet(StarterIds.WALLET_CASH_ID, "Cash", WalletKind.CASH, 0L),
                    balanceCentavos = 50_000L,
                ),
            ),
            defaultWalletId = StarterIds.WALLET_CASH_ID,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                RoutinesScreen(
                    state = state,
                    onBack = {},
                    onCreateRoutine = { _, _, _, _, _, _, _, _, _, _ -> Result.success("new_id") },
                    onUpdateRoutine = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onSetRoutineActive = { _, _ -> Result.success(Unit) },
                    onDeleteRoutine = { Result.success(Unit) },
                    onConfirmOccurrence = { _, _, _, _ ->
                        Result.failure<String>(IllegalStateException("Wallet is archived"))
                    },
                    onConfirmAllPending = { Result.success(Unit) },
                    onSkipOccurrence = { Result.success(Unit) },
                    onSkipOlderPending = { Result.success(Unit) },
                    onDismissSuggestion = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Confirm Morning fare").performClick()
        composeRule.onNodeWithText("Wallet is archived").assertIsDisplayed()
    }
}
