package com.pitaka.app.ui.routines

import android.app.Application
import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test
    fun routinesScreen_singleSkip_skipMissed_andConfirmAll_requireConfirmationDialog() {
        val skippedIds = mutableListOf<String>()
        var skipMissedCalls = 0
        var confirmAllCalls = 0

        val todayItem = PendingRoutineItem(
            occurrence = RoutineOccurrence(
                id = "occ_today",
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
        val lunchRule = sampleRule.copy(
            id = "r_lunch",
            title = "Lunch",
            defaultAmountCentavos = 85_00L,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            triggerMinuteOfDay = 12 * 60,
        )
        val missedItem = PendingRoutineItem(
            occurrence = RoutineOccurrence(
                id = "occ_missed",
                routineRuleId = lunchRule.id,
                scheduledEpochDay = today - 1L,
                triggerMinuteOfDay = 12 * 60,
                expectedAmountCentavos = 85_00L,
                status = RoutineOccurrenceStatus.PENDING,
                confirmedAmountCentavos = null,
                confirmedAtMillis = null,
                transactionId = null,
            ),
            rule = lunchRule,
            categoryName = "Food",
            categoryIconKey = "restaurant",
            defaultWalletName = "Cash",
        )

        val state = RoutinesUiState(
            todayEpochDay = today,
            pendingOccurrences = listOf(missedItem, todayItem),
            routines = listOf(
                RoutineRuleItem(sampleRule, "Fare & transport", "directions_bus", "Cash", 0, 0),
                RoutineRuleItem(lunchRule, "Food", "restaurant", "Cash", 0, 0),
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
                    onConfirmOccurrence = { _, _, _, _ -> Result.success("txn_1") },
                    onConfirmAllPending = {
                        confirmAllCalls++
                        Result.success(Unit)
                    },
                    onSkipOccurrence = { occId ->
                        skippedIds.add(occId)
                        Result.success(Unit)
                    },
                    onSkipOlderPending = {
                        skipMissedCalls++
                        Result.success(Unit)
                    },
                    onDismissSuggestion = {},
                )
            }
        }

        // 1. Single X skip: Cancel does not skip; Confirm skips.
        composeRule.onNodeWithContentDescription("Skip Morning fare").performClick()
        composeRule.onNodeWithText("Skip Morning fare?").assertIsDisplayed()
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(emptyList<String>(), skippedIds)

        composeRule.onNodeWithContentDescription("Skip Morning fare").performClick()
        composeRule.onNode(hasText("Skip") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(listOf("occ_today"), skippedIds)

        // 2. Skip missed: Cancel does not skip; Confirm skips.
        composeRule.onNodeWithText("Skip missed").performClick()
        composeRule.onNodeWithText("Skip 1 missed routine?").assertIsDisplayed()
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(0, skipMissedCalls)

        composeRule.onNodeWithText("Skip missed").performClick()
        composeRule.onNode(hasText("Skip") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1, skipMissedCalls)

        // 3. Batch Confirm all (pending >= 2): Cancel does not confirm; Confirm executes.
        composeRule.onNodeWithText("Confirm all").performClick()
        composeRule.onNodeWithText("Confirm all 2 routines?").assertIsDisplayed()
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(0, confirmAllCalls)

        composeRule.onNodeWithText("Confirm all").performClick()
        composeRule.onNode(hasText("Confirm") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1, confirmAllCalls)
    }

    @Test
    fun routinesScreen_embeddedHeaderStacksAndMiniStripGrowsAt200PercentFontScale() {
        val state = RoutinesUiState(
            todayEpochDay = today,
            routines = listOf(
                RoutineRuleItem(
                    rule = sampleRule,
                    categoryName = "Fare & transport",
                    categoryIconKey = "directions_bus",
                    defaultWalletName = "Cash",
                    confirmedCount = 2,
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
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2.0f)) {
                PitakaTheme(darkTheme = false) {
                    RoutinesScreen(
                        state = state,
                        embedded = true,
                        onBack = {},
                        onCreateRoutine = { _, _, _, _, _, _, _, _, _, _ -> Result.success("new_id") },
                        onUpdateRoutine = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onSetRoutineActive = { _, _ -> Result.success(Unit) },
                        onDeleteRoutine = { Result.success(Unit) },
                        onConfirmOccurrence = { _, _, _, _ -> Result.success("txn_1") },
                        onConfirmAllPending = { Result.success(Unit) },
                        onSkipOccurrence = { Result.success(Unit) },
                        onSkipOlderPending = { Result.success(Unit) },
                        onDismissSuggestion = {},
                    )
                }
            }
        }

        val titleNode = composeRule.onNodeWithText("Daily & weekly check-ins")
        val addButton = composeRule.onNodeWithText("Add routine")
        titleNode.assertIsDisplayed()
        addButton.assertIsDisplayed()

        val titleBounds = titleNode.getUnclippedBoundsInRoot()
        val addBounds = addButton.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Add routine button (top=${addBounds.top}) to stack below embedded header title (bottom=${titleBounds.bottom}) at 200% fontScale",
            addBounds.top >= titleBounds.bottom,
        )

        val miniStrip = composeRule.onNodeWithContentDescription("Weekdays")
        miniStrip.performScrollTo().assertIsDisplayed()
        val stripBounds = miniStrip.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected RoutineDaysMiniStrip height (${stripBounds.height}) to expand above 18.dp at 200% fontScale without clipping",
            stripBounds.height > 20.dp,
        )
    }

    @Test
    fun routineEditorSheet_wrapsDayTogglesAtNarrowWidthAndStacksDaysSummaryAt200PercentFont() {
        val nonContiguousMask = RoutineScheduleCalculator.maskOf(
            java.time.DayOfWeek.MONDAY,
            java.time.DayOfWeek.TUESDAY,
            java.time.DayOfWeek.THURSDAY,
            java.time.DayOfWeek.SATURDAY,
            java.time.DayOfWeek.SUNDAY,
        )
        val editingItem = RoutineRuleItem(
            rule = sampleRule.copy(daysOfWeekMask = nonContiguousMask),
            categoryName = "Fare & transport",
            categoryIconKey = "directions_bus",
            defaultWalletName = "Cash",
            confirmedCount = 1,
            skippedCount = 0,
        )
        val wallets = listOf(
            WalletWithBalance(
                wallet = Wallet(StarterIds.WALLET_CASH_ID, "Cash", WalletKind.CASH, 0L),
                balanceCentavos = 50_000L,
            ),
        )
        val expenseCategories = listOf(
            Category(StarterIds.CAT_EXPENSE_FARE_ID, "Fare & transport", CategoryDirection.EXPENSE, "directions_bus", false, 1),
        )

        // Part 1: Narrow 320dp screen at normal fontScale must wrap into 4+3 rows so each toggle >= 48dp wide.
        composeRule.setContent {
            val narrowConfig = Configuration(LocalConfiguration.current).apply {
                screenWidthDp = 320
            }
            CompositionLocalProvider(LocalConfiguration provides narrowConfig) {
                PitakaTheme(darkTheme = false) {
                    Box(modifier = Modifier.width(320.dp)) {
                        RoutineEditorSheet(
                            editingItem = editingItem,
                            initialDraft = null,
                            wallets = wallets,
                            expenseCategories = expenseCategories,
                            incomeCategories = emptyList(),
                            defaultWalletId = StarterIds.WALLET_CASH_ID,
                            onDismiss = {},
                            onCreate = { _, _, _, _, _, _, _, _, _, _ -> Result.success("id") },
                            onUpdate = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        )
                    }
                }
            }
        }

        val monNode = composeRule.onNodeWithContentDescription("Mon")
        val friNode = composeRule.onNodeWithContentDescription("Fri")
        monNode.performScrollTo().assertIsDisplayed()
        friNode.performScrollTo().assertIsDisplayed()

        val monBounds = monNode.getUnclippedBoundsInRoot()
        val friBounds = friNode.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Fri toggle (top=${friBounds.top}) to wrap onto second row below Mon (bottom=${monBounds.bottom}) at 320dp width",
            friBounds.top >= monBounds.bottom,
        )
        assertTrue(
            "Expected Mon toggle width (${monBounds.width}) to be >= 48.dp in 4+3 layout at 320dp width",
            monBounds.width >= 48.dp,
        )
    }

    @Test
    fun routineEditorSheet_stacksDaysHeaderAndSummaryAt200PercentFontScale() {
        val nonContiguousMask = RoutineScheduleCalculator.maskOf(
            java.time.DayOfWeek.MONDAY,
            java.time.DayOfWeek.TUESDAY,
            java.time.DayOfWeek.THURSDAY,
            java.time.DayOfWeek.SATURDAY,
            java.time.DayOfWeek.SUNDAY,
        )
        val expectedSummary = RoutineScheduleCalculator.formatDaysSummary(nonContiguousMask)
        val editingItem = RoutineRuleItem(
            rule = sampleRule.copy(daysOfWeekMask = nonContiguousMask),
            categoryName = "Fare & transport",
            categoryIconKey = "directions_bus",
            defaultWalletName = "Cash",
            confirmedCount = 1,
            skippedCount = 0,
        )
        val wallets = listOf(
            WalletWithBalance(
                wallet = Wallet(StarterIds.WALLET_CASH_ID, "Cash", WalletKind.CASH, 0L),
                balanceCentavos = 50_000L,
            ),
        )
        val expenseCategories = listOf(
            Category(StarterIds.CAT_EXPENSE_FARE_ID, "Fare & transport", CategoryDirection.EXPENSE, "directions_bus", false, 1),
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2.0f)) {
                PitakaTheme(darkTheme = false) {
                    RoutineEditorSheet(
                        editingItem = editingItem,
                        initialDraft = null,
                        wallets = wallets,
                        expenseCategories = expenseCategories,
                        incomeCategories = emptyList(),
                        defaultWalletId = StarterIds.WALLET_CASH_ID,
                        onDismiss = {},
                        onCreate = { _, _, _, _, _, _, _, _, _, _ -> Result.success("id") },
                        onUpdate = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    )
                }
            }
        }

        val daysLabel = composeRule.onNodeWithText("Days")
        val summaryNode = composeRule.onNodeWithText(expectedSummary)
        daysLabel.performScrollTo().assertIsDisplayed()
        summaryNode.performScrollTo().assertIsDisplayed()

        val daysBounds = daysLabel.getUnclippedBoundsInRoot()
        val summaryBounds = summaryNode.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected days summary (top=${summaryBounds.top}) to stack below Days label (bottom=${daysBounds.bottom}) at 200% fontScale",
            summaryBounds.top >= daysBounds.bottom,
        )
    }

    @Test
    fun routineEditorSheet_persistsDeleteConfirmAcrossStateRestoration() {
        val editingItem = RoutineRuleItem(
            rule = sampleRule,
            categoryName = "Fare & transport",
            categoryIconKey = "directions_bus",
            defaultWalletName = "Cash",
            confirmedCount = 1,
            skippedCount = 0,
        )
        val wallets = listOf(
            WalletWithBalance(
                wallet = Wallet(StarterIds.WALLET_CASH_ID, "Cash", WalletKind.CASH, 0L),
                balanceCentavos = 50_000L,
            ),
        )
        val expenseCategories = listOf(
            Category(StarterIds.CAT_EXPENSE_FARE_ID, "Fare & transport", CategoryDirection.EXPENSE, "directions_bus", false, 1),
        )
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            PitakaTheme(darkTheme = false) {
                RoutineEditorSheet(
                    editingItem = editingItem,
                    initialDraft = null,
                    wallets = wallets,
                    expenseCategories = expenseCategories,
                    incomeCategories = emptyList(),
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    onDismiss = {},
                    onCreate = { _, _, _, _, _, _, _, _, _, _ -> Result.success("id") },
                    onUpdate = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onDelete = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Delete routine").performScrollTo().performClick()
        composeRule.onNodeWithText("Delete \"Morning fare\"?").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Delete \"Morning fare\"?").assertIsDisplayed()
    }

    @Test
    fun routineRows_keepTrailingControlsAsSiblingsNotNestedInsideClickable() {
        val pendingItem = PendingRoutineItem(
            occurrence = RoutineOccurrence(
                id = "occ_sib",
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
                    confirmedCount = 2,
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
                    onCreateRoutine = { _, _, _, _, _, _, _, _, _, _ -> Result.success("id") },
                    onUpdateRoutine = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onSetRoutineActive = { _, _ -> Result.success(Unit) },
                    onDeleteRoutine = { Result.success(Unit) },
                    onConfirmOccurrence = { _, _, _, _ -> Result.success("t1") },
                    onConfirmAllPending = { Result.success(Unit) },
                    onSkipOccurrence = { Result.success(Unit) },
                    onSkipOlderPending = { Result.success(Unit) },
                    onDismissSuggestion = {},
                )
            }
        }

        listOf(
            "Confirm Morning fare",
            "Skip Morning fare",
            "Enable Morning fare",
        ).forEach { desc ->
            val node = composeRule.onNodeWithContentDescription(desc).fetchSemanticsNode()
            var ancestor = node.parent
            while (ancestor != null) {
                assertFalse(
                    "Control '$desc' must not be nested inside a clickable ancestor",
                    SemanticsActions.OnClick in ancestor.config,
                )
                ancestor = ancestor.parent
            }
        }
    }

    @Test
    fun routineEditorSheet_tracksLiveTodayAndCurrentMinuteForIncludeTodayOption() {
        // 2026-12-13 is Sunday (not in default DAYS_WEEKDAYS); 2026-12-14 is Monday (in DAYS_WEEKDAYS)
        val sunday = LocalDate.of(2026, 12, 13).toEpochDay()
        val monday = LocalDate.of(2026, 12, 14).toEpochDay()
        var liveTodayEpochDay by mutableLongStateOf(sunday)
        var liveMinuteOfDay by mutableIntStateOf(6 * 60 + 30) // 6:30 AM (before default 7:00 AM trigger)

        val wallets = listOf(
            WalletWithBalance(
                wallet = Wallet(StarterIds.WALLET_CASH_ID, "Cash", WalletKind.CASH, 0L),
                balanceCentavos = 50_000L,
            ),
        )
        val expenseCategories = listOf(
            Category(StarterIds.CAT_EXPENSE_FARE_ID, "Fare & transport", CategoryDirection.EXPENSE, "directions_bus", false, 1),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                RoutineEditorSheet(
                    editingItem = null,
                    initialDraft = null,
                    wallets = wallets,
                    expenseCategories = expenseCategories,
                    incomeCategories = emptyList(),
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    onDismiss = {},
                    onCreate = { _, _, _, _, _, _, _, _, _, _ -> Result.success("id") },
                    onUpdate = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    todayEpochDay = liveTodayEpochDay,
                    currentMinuteOfDay = liveMinuteOfDay,
                )
            }
        }

        // Sunday at 6:30 AM -> not shown
        composeRule.onNodeWithText("Include today's check-in").assertDoesNotExist()

        // Rolls over midnight to Monday 6:30 AM (still before 7:00 AM trigger) -> still not shown
        liveTodayEpochDay = monday
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Include today's check-in").assertDoesNotExist()

        // Advances to Monday 8:00 AM (past 7:00 AM trigger) -> shown live
        liveMinuteOfDay = 8 * 60
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Include today's check-in").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun confirmRoutineSheet_amountImeNextFocusesNoteField() {
        val pendingItem = PendingRoutineItem(
            occurrence = RoutineOccurrence(
                id = "occ_focus",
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
        val wallets = listOf(
            WalletWithBalance(
                wallet = Wallet(StarterIds.WALLET_CASH_ID, "Cash", WalletKind.CASH, 0L),
                balanceCentavos = 50_000L,
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                ConfirmRoutineSheet(
                    item = pendingItem,
                    wallets = wallets,
                    fallbackWalletId = StarterIds.WALLET_CASH_ID,
                    todayEpochDay = today,
                    onDismiss = {},
                    onConfirm = { _, _, _, _ -> Result.success("t1") },
                    onSkip = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Actual amount").performScrollTo().performClick()
        composeRule.onNodeWithText("Actual amount").performImeAction()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Note").assertIsFocused()
    }

    @Test
    fun routineEditorSheet_amountImeNextFocusesNoteField() {
        val wallets = listOf(
            WalletWithBalance(
                wallet = Wallet(StarterIds.WALLET_CASH_ID, "Cash", WalletKind.CASH, 0L),
                balanceCentavos = 50_000L,
            ),
        )
        val expenseCategories = listOf(
            Category(StarterIds.CAT_EXPENSE_FARE_ID, "Fare & transport", CategoryDirection.EXPENSE, "directions_bus", false, 1),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                RoutineEditorSheet(
                    editingItem = null,
                    initialDraft = null,
                    wallets = wallets,
                    expenseCategories = expenseCategories,
                    incomeCategories = emptyList(),
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    onDismiss = {},
                    onCreate = { _, _, _, _, _, _, _, _, _, _ -> Result.success("id") },
                    onUpdate = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Expected amount").performScrollTo().performClick()
        composeRule.onNodeWithText("Expected amount").performImeAction()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Default note (optional)").performScrollTo().assertIsFocused()
    }
}
