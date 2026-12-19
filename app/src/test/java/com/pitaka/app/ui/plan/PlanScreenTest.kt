package com.pitaka.app.ui.plan

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.pitaka.app.domain.model.BudgetOverview
import com.pitaka.app.domain.model.BudgetPeriod
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryBudgetProgress
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.Debt
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.DebtStatus
import com.pitaka.app.domain.model.DebtWithBalance
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.UnbudgetedCategorySpend
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.dues.DuesUiState
import com.pitaka.app.ui.routines.RoutinesUiState
import com.pitaka.app.ui.savings.SavingsUiState
import com.pitaka.app.ui.theme.LightPitakaExtendedColors
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class PlanScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun planScreen_switchesAcrossPlannedBudgetsUtangAndAlkansyaAndDrillsDownToLedger() {
        var openedLedgerCategory: Pair<YearMonth, String>? = null
        val food = Category(
            id = "cat_food",
            name = "Food",
            direction = CategoryDirection.EXPENSE,
            iconKey = "food",
            isSystem = false,
            sortOrder = 0,
        )
        val budgetOverview = BudgetOverview(
            totalPlannedCentavos = 500_000L,
            totalBudgetedSpentCentavos = 250_000L,
            budgetedCategories = listOf(
                CategoryBudgetProgress(
                    category = food,
                    limitCentavos = 500_000L,
                    spentCentavos = 250_000L,
                ),
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PlanScreen(
                    duesState = DuesUiState(isLoading = false),
                    routinesState = RoutinesUiState(isLoading = false),
                    savingsState = SavingsUiState(isLoading = false),
                    budgetOverview = budgetOverview,
                    budgetMonth = YearMonth.of(2026, 12),
                    budgetIsLoading = false,
                    todayEpochDay = 20_804L,
                    contentPadding = PaddingValues(),
                    onInspectDebtIds = {},
                    onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onCreatePlannedIncome = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onPayBill = { _, _, _ -> Result.success(Unit) },
                    onSkipBill = { Result.success(Unit) },
                    onDeleteBillRule = { Result.success(Unit) },
                    onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                    onDeleteDebtPayment = { Result.success(Unit) },
                    onDeleteDebt = { Result.success(Unit) },
                    onNotify = {},
                    onCreateRoutine = { _, _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateRoutine = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onSetRoutineActive = { _, _ -> Result.success(Unit) },
                    onDeleteRoutine = { Result.success(Unit) },
                    onConfirmRoutine = { _, _, _, _ -> Result.success(Unit) },
                    onConfirmAllRoutines = { Result.success(Unit) },
                    onSkipRoutine = { Result.success(Unit) },
                    onSkipOlderRoutines = { Result.success(Unit) },
                    onDismissRoutineSuggestion = {},
                    onSelectBudgetMonth = {},
                    onSetCategoryBudget = { _, _ -> Result.success(Unit) },
                    onRemoveCategoryBudget = { Result.success(Unit) },
                    onOpenBudgetCategoryInLedger = { ym, catId -> openedLedgerCategory = ym to catId },
                    onOpenWallets = {},
                    onCreateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteGoal = { _, _ -> Result.success(Unit) },
                    onAllocateWithinSavings = { _, _, _, _ -> Result.success(Unit) },
                    onTransferForSavings = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Plan").assertIsDisplayed()
        composeRule.onNodeWithText("Timeline").assertIsDisplayed()
        composeRule.onNodeWithText("Bills").assertIsDisplayed()
        composeRule.onNodeWithText("Routines").assertIsDisplayed()

        // Switch to Routines sub-tab inside Planned
        composeRule.onNodeWithText("Routines").performClick()
        composeRule.onNodeWithText("Add routine").assertIsDisplayed()

        // Switch to Budgets segment and drill down to Ledger
        composeRule.onNodeWithText("Budgets").performClick()
        composeRule.onNodeWithText("Food").assertIsDisplayed()
        composeRule.onNodeWithText("View entries").performClick()
        assertEquals(YearMonth.of(2026, 12) to "cat_food", openedLedgerCategory)

        // Switch to Utang & Alkansya segments
        composeRule.onNodeWithText("Utang").performClick()
        composeRule.onNodeWithText("Nothing owed").assertIsDisplayed()

        composeRule.onNodeWithText("Alkansya").performClick()
        composeRule.onNodeWithText("No savings wallets yet").assertIsDisplayed()
    }

    @Test
    fun planScreen_budgetsSectionUsesPeriodAgnosticSpendingLimitHeader() {
        val transport = Category(
            id = "cat_transport",
            name = "Transport",
            direction = CategoryDirection.EXPENSE,
            iconKey = "transport",
            isSystem = false,
            sortOrder = 1,
        )
        val budgetOverview = BudgetOverview(
            unbudgetedCategories = listOf(
                UnbudgetedCategorySpend(
                    category = transport,
                    spentCentavos = 50_000L,
                ),
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PlanScreen(
                    duesState = DuesUiState(isLoading = false),
                    routinesState = RoutinesUiState(isLoading = false),
                    savingsState = SavingsUiState(isLoading = false),
                    budgetOverview = budgetOverview,
                    budgetMonth = YearMonth.of(2026, 12),
                    budgetIsLoading = false,
                    todayEpochDay = 20_804L,
                    contentPadding = PaddingValues(),
                    onInspectDebtIds = {},
                    onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onCreatePlannedIncome = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onPayBill = { _, _, _ -> Result.success(Unit) },
                    onSkipBill = { Result.success(Unit) },
                    onDeleteBillRule = { Result.success(Unit) },
                    onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                    onDeleteDebtPayment = { Result.success(Unit) },
                    onDeleteDebt = { Result.success(Unit) },
                    onNotify = {},
                    onCreateRoutine = { _, _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateRoutine = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onSetRoutineActive = { _, _ -> Result.success(Unit) },
                    onDeleteRoutine = { Result.success(Unit) },
                    onConfirmRoutine = { _, _, _, _ -> Result.success(Unit) },
                    onConfirmAllRoutines = { Result.success(Unit) },
                    onSkipRoutine = { Result.success(Unit) },
                    onSkipOlderRoutines = { Result.success(Unit) },
                    onDismissRoutineSuggestion = {},
                    onSelectBudgetMonth = {},
                    onSetCategoryBudget = { _, _ -> Result.success(Unit) },
                    onRemoveCategoryBudget = { Result.success(Unit) },
                    onOpenBudgetCategoryInLedger = { _, _ -> },
                    onOpenWallets = {},
                    onCreateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteGoal = { _, _ -> Result.success(Unit) },
                    onAllocateWithinSavings = { _, _, _, _ -> Result.success(Unit) },
                    onTransferForSavings = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Budgets").performClick()
        composeRule.onNodeWithText("Set a spending limit").assertIsDisplayed()
    }

    @Test
    fun planScreen_removeCategoryBudget_requiresConfirmation_cancelDoesNotMutate_confirmRemoves() {
        var removedCategoryId: String? = null
        var removeCalls = 0
        val food = Category(
            id = "cat_food",
            name = "Food",
            direction = CategoryDirection.EXPENSE,
            iconKey = "food",
            isSystem = false,
            sortOrder = 0,
        )
        val budgetOverview = BudgetOverview(
            totalPlannedCentavos = 500_000L,
            totalBudgetedSpentCentavos = 250_000L,
            budgetedCategories = listOf(
                CategoryBudgetProgress(
                    category = food,
                    limitCentavos = 500_000L,
                    spentCentavos = 250_000L,
                ),
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                // Robolectric 4.16 + Compose 1.10 hits an infinite DialogLayout remeasure loop when
                // AlertDialog hosts a TextField with usePlatformDefaultWidth = true.
                CompositionLocalProvider(
                    LocalPlanEditBudgetDialogProperties provides DialogProperties(usePlatformDefaultWidth = false),
                ) {
                    PlanScreen(
                        duesState = DuesUiState(isLoading = false),
                        routinesState = RoutinesUiState(isLoading = false),
                        savingsState = SavingsUiState(isLoading = false),
                        budgetOverview = budgetOverview,
                        budgetMonth = YearMonth.of(2026, 12),
                        budgetIsLoading = false,
                        todayEpochDay = 20_804L,
                        contentPadding = PaddingValues(),
                        onInspectDebtIds = {},
                        onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onCreatePlannedIncome = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onPayBill = { _, _, _ -> Result.success(Unit) },
                        onSkipBill = { Result.success(Unit) },
                        onDeleteBillRule = { Result.success(Unit) },
                        onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                        onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                        onDeleteDebtPayment = { Result.success(Unit) },
                        onDeleteDebt = { Result.success(Unit) },
                        onNotify = {},
                        onCreateRoutine = { _, _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onUpdateRoutine = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onSetRoutineActive = { _, _ -> Result.success(Unit) },
                        onDeleteRoutine = { Result.success(Unit) },
                        onConfirmRoutine = { _, _, _, _ -> Result.success(Unit) },
                        onConfirmAllRoutines = { Result.success(Unit) },
                        onSkipRoutine = { Result.success(Unit) },
                        onSkipOlderRoutines = { Result.success(Unit) },
                        onDismissRoutineSuggestion = {},
                        onSelectBudgetMonth = {},
                        onSetCategoryBudget = { _, _ -> Result.success(Unit) },
                        onRemoveCategoryBudget = { catId ->
                            removeCalls++
                            removedCategoryId = catId
                            Result.success(Unit)
                        },
                        onOpenBudgetCategoryInLedger = { _, _ -> },
                        onOpenWallets = {},
                        onCreateGoal = { _, _, _, _ -> Result.success(Unit) },
                        onUpdateGoal = { _, _, _, _ -> Result.success(Unit) },
                        onDeleteGoal = { _, _ -> Result.success(Unit) },
                        onAllocateWithinSavings = { _, _, _, _ -> Result.success(Unit) },
                        onTransferForSavings = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    )
                }
            }
        }

        composeRule.onNodeWithText("Budgets").performClick()
        composeRule.onNodeWithText("Food").performClick()
        composeRule.onNodeWithText("Food limit").assertIsDisplayed()

        // Tapping Remove must open a confirmation dialog; Cancel must NOT remove.
        composeRule.onNodeWithText("Remove").performClick()
        composeRule.onNodeWithText("Remove Food limit?").assertIsDisplayed()
        composeRule.onAllNodes(hasText("Cancel") and hasAnyAncestor(isDialog())).onLast().performClick()
        composeRule.onNodeWithText("Remove Food limit?").assertDoesNotExist()
        assertEquals(0, removeCalls)
        assertNull(removedCategoryId)

        // Confirming in the dialog removes the budget.
        composeRule.onNodeWithText("Remove").performClick()
        composeRule.onNodeWithText("Remove Food limit?").assertIsDisplayed()
        composeRule.onAllNodes(hasText("Remove") and hasAnyAncestor(isDialog())).onLast().performClick()
        assertEquals(1, removeCalls)
        assertEquals("cat_food", removedCategoryId)
    }

    @Test
    fun planScreen_addRoutineFromTimeline_resetsSignalAndDoesNotReopenOnLaterVisit() {
        val food = Category(
            id = StarterIds.CAT_EXPENSE_FOOD_ID,
            name = "Food",
            direction = CategoryDirection.EXPENSE,
            iconKey = "restaurant",
            isSystem = false,
            sortOrder = 0,
        )
        val cash = WalletWithBalance(
            wallet = Wallet(StarterIds.WALLET_CASH_ID, "Cash", WalletKind.CASH, 0L),
            balanceCentavos = 100_000L,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PlanScreen(
                    duesState = DuesUiState(isLoading = false),
                    routinesState = RoutinesUiState(
                        isLoading = false,
                        wallets = listOf(cash),
                        expenseCategories = listOf(food),
                        defaultWalletId = StarterIds.WALLET_CASH_ID,
                    ),
                    savingsState = SavingsUiState(isLoading = false),
                    budgetOverview = BudgetOverview(),
                    budgetMonth = YearMonth.of(2026, 12),
                    budgetIsLoading = false,
                    todayEpochDay = 20_804L,
                    contentPadding = PaddingValues(),
                    onInspectDebtIds = {},
                    onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onCreatePlannedIncome = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onPayBill = { _, _, _ -> Result.success(Unit) },
                    onSkipBill = { Result.success(Unit) },
                    onDeleteBillRule = { Result.success(Unit) },
                    onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                    onDeleteDebtPayment = { Result.success(Unit) },
                    onDeleteDebt = { Result.success(Unit) },
                    onNotify = {},
                    onCreateRoutine = { _, _, _, _, _, _, _, _, _, _ -> Result.success("r_new") },
                    onUpdateRoutine = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onSetRoutineActive = { _, _ -> Result.success(Unit) },
                    onDeleteRoutine = { Result.success(Unit) },
                    onConfirmRoutine = { _, _, _, _ -> Result.success(Unit) },
                    onConfirmAllRoutines = { Result.success(Unit) },
                    onSkipRoutine = { Result.success(Unit) },
                    onSkipOlderRoutines = { Result.success(Unit) },
                    onDismissRoutineSuggestion = {},
                    onSelectBudgetMonth = {},
                    onSetCategoryBudget = { _, _ -> Result.success(Unit) },
                    onRemoveCategoryBudget = { Result.success(Unit) },
                    onOpenBudgetCategoryInLedger = { _, _ -> },
                    onOpenWallets = {},
                    onCreateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteGoal = { _, _ -> Result.success(Unit) },
                    onAllocateWithinSavings = { _, _, _, _ -> Result.success(Unit) },
                    onTransferForSavings = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        // Open New routine from Timeline's Schedule menu.
        composeRule.onNodeWithText("Schedule").performClick()
        composeRule.onNodeWithText("Add routine").performClick()
        composeRule.onNodeWithText("New routine").assertIsDisplayed()

        // Complete and dismiss the editor sheet.
        composeRule.onNodeWithText("Routine name").performTextInput("Lunch")
        composeRule.onNodeWithText("Expected amount").performTextInput("100")
        composeRule.onNodeWithText("Save routine").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("New routine").assertDoesNotExist()

        // Navigate away to Timeline and back to Routines: New routine must NOT auto-open again!
        composeRule.onNodeWithText("Timeline").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Routines").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Add routine").assertIsDisplayed()
        composeRule.onNodeWithText("New routine").assertDoesNotExist()
    }

    @Test
    fun planScreen_deepLinkToUtangWithDebtDirection_consumesDirectionOnlyAfterUtangMounts() {
        val today = 20_804L
        val owedToMeDebt = DebtWithBalance(
            debt = Debt(
                id = "d_owed_to_me",
                personId = "p_marco",
                direction = DebtDirection.OWED_TO_ME,
                principalCentavos = 75_000L,
                dueEpochDay = today + 2L,
                originTransactionId = null,
                note = "Samgyup",
                status = DebtStatus.OPEN,
                createdAtMillis = 1_000L,
            ),
            personName = "Marco",
            paidCentavos = 0L,
        )
        var requestedSection by mutableStateOf<PlanSection?>(PlanSection.UTANG)
        var requestedDirection by mutableStateOf<DebtDirection?>(DebtDirection.OWED_TO_ME)
        var navConsumedCalls = 0
        var debtDirConsumedCalls = 0

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PlanScreen(
                    duesState = DuesUiState(
                        isLoading = false,
                        debts = listOf(owedToMeDebt),
                    ),
                    routinesState = RoutinesUiState(isLoading = false),
                    savingsState = SavingsUiState(isLoading = false),
                    budgetOverview = BudgetOverview(),
                    budgetMonth = YearMonth.of(2026, 12),
                    budgetIsLoading = false,
                    todayEpochDay = today,
                    contentPadding = PaddingValues(),
                    requestedSection = requestedSection,
                    requestedDebtDirection = requestedDirection,
                    onNavigationRequestConsumed = {
                        navConsumedCalls++
                        requestedSection = null
                    },
                    onDebtDirectionConsumed = {
                        debtDirConsumedCalls++
                        requestedDirection = null
                    },
                    onInspectDebtIds = {},
                    onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onCreatePlannedIncome = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onPayBill = { _, _, _ -> Result.success(Unit) },
                    onSkipBill = { Result.success(Unit) },
                    onDeleteBillRule = { Result.success(Unit) },
                    onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                    onDeleteDebtPayment = { Result.success(Unit) },
                    onDeleteDebt = { Result.success(Unit) },
                    onNotify = {},
                    onCreateRoutine = { _, _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateRoutine = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onSetRoutineActive = { _, _ -> Result.success(Unit) },
                    onDeleteRoutine = { Result.success(Unit) },
                    onConfirmRoutine = { _, _, _, _ -> Result.success(Unit) },
                    onConfirmAllRoutines = { Result.success(Unit) },
                    onSkipRoutine = { Result.success(Unit) },
                    onSkipOlderRoutines = { Result.success(Unit) },
                    onDismissRoutineSuggestion = {},
                    onSelectBudgetMonth = {},
                    onSetCategoryBudget = { _, _ -> Result.success(Unit) },
                    onRemoveCategoryBudget = { Result.success(Unit) },
                    onOpenBudgetCategoryInLedger = { _, _ -> },
                    onOpenWallets = {},
                    onCreateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteGoal = { _, _ -> Result.success(Unit) },
                    onAllocateWithinSavings = { _, _, _, _ -> Result.success(Unit) },
                    onTransferForSavings = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.waitForIdle()
        assertEquals(1, navConsumedCalls)
        assertEquals(1, debtDirConsumedCalls)
        assertNull(requestedSection)
        assertNull(requestedDirection)
        // Marco is under "Owed to me", proving requestedDebtDirection was applied after Utang mounted.
        composeRule.onNodeWithText("Marco").assertIsDisplayed()
    }

    @Test
    fun planEditBudgetDialog_rolloverRowIsToggleableWithSwitchRoleAndNoUnlabeledSwitch() {
        var savedRollover: Boolean? = null
        val food = Category(
            id = "cat_food",
            name = "Food",
            direction = CategoryDirection.EXPENSE,
            iconKey = "food",
            isSystem = false,
            sortOrder = 0,
        )
        val budgetOverview = BudgetOverview(
            totalPlannedCentavos = 500_000L,
            totalBudgetedSpentCentavos = 250_000L,
            budgetedCategories = listOf(
                CategoryBudgetProgress(
                    category = food,
                    limitCentavos = 500_000L,
                    spentCentavos = 250_000L,
                ),
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalPlanEditBudgetDialogProperties provides DialogProperties(usePlatformDefaultWidth = false),
                ) {
                    PlanScreen(
                        duesState = DuesUiState(isLoading = false),
                        routinesState = RoutinesUiState(isLoading = false),
                        savingsState = SavingsUiState(isLoading = false),
                        budgetOverview = budgetOverview,
                        budgetMonth = YearMonth.of(2026, 12),
                        budgetIsLoading = false,
                        todayEpochDay = 20_804L,
                        contentPadding = PaddingValues(),
                        onInspectDebtIds = {},
                        onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onCreatePlannedIncome = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onPayBill = { _, _, _ -> Result.success(Unit) },
                        onSkipBill = { Result.success(Unit) },
                        onDeleteBillRule = { Result.success(Unit) },
                        onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                        onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                        onDeleteDebtPayment = { Result.success(Unit) },
                        onDeleteDebt = { Result.success(Unit) },
                        onNotify = {},
                        onCreateRoutine = { _, _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onUpdateRoutine = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onSetRoutineActive = { _, _ -> Result.success(Unit) },
                        onDeleteRoutine = { Result.success(Unit) },
                        onConfirmRoutine = { _, _, _, _ -> Result.success(Unit) },
                        onConfirmAllRoutines = { Result.success(Unit) },
                        onSkipRoutine = { Result.success(Unit) },
                        onSkipOlderRoutines = { Result.success(Unit) },
                        onDismissRoutineSuggestion = {},
                        onSelectBudgetMonth = {},
                        onSetCategoryBudget = { _, _ -> Result.success(Unit) },
                        onSetCategoryBudgetExtended = { _, _, _, rollover ->
                            savedRollover = rollover
                            Result.success(Unit)
                        },
                        onRemoveCategoryBudget = { Result.success(Unit) },
                        onOpenBudgetCategoryInLedger = { _, _ -> },
                        onOpenWallets = {},
                        onCreateGoal = { _, _, _, _ -> Result.success(Unit) },
                        onUpdateGoal = { _, _, _, _ -> Result.success(Unit) },
                        onDeleteGoal = { _, _ -> Result.success(Unit) },
                        onAllocateWithinSavings = { _, _, _, _ -> Result.success(Unit) },
                        onTransferForSavings = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    )
                }
            }
        }

        composeRule.onNodeWithText("Budgets").performClick()
        composeRule.onNodeWithText("Food").performClick()
        composeRule.onNodeWithText("Food limit").assertIsDisplayed()

        // Single switch node merged with the "Rollover unused budget" row label (no unlabeled Switch).
        val switchMatcher = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)
        composeRule.onAllNodes(switchMatcher).assertCountEquals(1)
        val rolloverRow = composeRule.onNode(switchMatcher and hasText("Rollover unused budget"))
        rolloverRow.assertIsDisplayed().assertIsOff().performClick()
        rolloverRow.assertIsOn()

        composeRule.onNodeWithText("Save").performClick()
        assertEquals(true, savedRollover)
    }

    @Test
    fun planBudgetProgressRow_largeFontShowsEffectiveLimitWithRolloverAndOverPlanColor() {
        val food = Category(
            id = "cat_food",
            name = "Food",
            direction = CategoryDirection.EXPENSE,
            iconKey = "food",
            isSystem = false,
            sortOrder = 0,
        )
        val budgetOverview = BudgetOverview(
            totalPlannedCentavos = 600_000L,
            totalBudgetedSpentCentavos = 650_000L,
            budgetedCategories = listOf(
                CategoryBudgetProgress(
                    category = food,
                    limitCentavos = 500_000L,
                    spentCentavos = 650_000L,
                    periodType = BudgetPeriod.MONTHLY,
                    rolloverEnabled = true,
                    rolloverCentavos = 100_000L,
                ),
            ),
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2.0f)) {
                PitakaTheme(darkTheme = false) {
                    PlanScreen(
                        duesState = DuesUiState(isLoading = false),
                        routinesState = RoutinesUiState(isLoading = false),
                        savingsState = SavingsUiState(isLoading = false),
                        budgetOverview = budgetOverview,
                        budgetMonth = YearMonth.of(2026, 12),
                        budgetIsLoading = false,
                        todayEpochDay = 20_804L,
                        contentPadding = PaddingValues(),
                        requestedSection = PlanSection.BUDGETS,
                        onInspectDebtIds = {},
                        onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onCreatePlannedIncome = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onPayBill = { _, _, _ -> Result.success(Unit) },
                        onSkipBill = { Result.success(Unit) },
                        onDeleteBillRule = { Result.success(Unit) },
                        onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                        onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                        onDeleteDebtPayment = { Result.success(Unit) },
                        onDeleteDebt = { Result.success(Unit) },
                        onNotify = {},
                        onCreateRoutine = { _, _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onUpdateRoutine = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onSetRoutineActive = { _, _ -> Result.success(Unit) },
                        onDeleteRoutine = { Result.success(Unit) },
                        onConfirmRoutine = { _, _, _, _ -> Result.success(Unit) },
                        onConfirmAllRoutines = { Result.success(Unit) },
                        onSkipRoutine = { Result.success(Unit) },
                        onSkipOlderRoutines = { Result.success(Unit) },
                        onDismissRoutineSuggestion = {},
                        onSelectBudgetMonth = {},
                        onSetCategoryBudget = { _, _ -> Result.success(Unit) },
                        onRemoveCategoryBudget = { Result.success(Unit) },
                        onOpenBudgetCategoryInLedger = { _, _ -> },
                        onOpenWallets = {},
                        onCreateGoal = { _, _, _, _ -> Result.success(Unit) },
                        onUpdateGoal = { _, _, _, _ -> Result.success(Unit) },
                        onDeleteGoal = { _, _ -> Result.success(Unit) },
                        onAllocateWithinSavings = { _, _, _, _ -> Result.success(Unit) },
                        onTransferForSavings = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    )
                }
            }
        }

        val amountNode = composeRule.onNodeWithText("₱6,500.00 of ₱6,000.00", useUnmergedTree = true)
        amountNode.performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        amountNode.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        assertTrue("Expected text layout result for budget amount", layouts.isNotEmpty())
        assertEquals(LightPitakaExtendedColors.negative, layouts.first().layoutInput.style.color)
    }

    @Test
    fun planScreen_scrollToTopSignalScrollsActiveSubPageAndBudgetMonthIsIndependent() {
        var scrollSignal by mutableIntStateOf(0)
        var budgetMonth by mutableStateOf(YearMonth.of(2026, 9))
        val selectedBudgetMonths = mutableListOf<YearMonth>()
        val timelineListState = LazyListState()

        val categories = (1..20).map { idx ->
            Category(
                id = "cat_$idx",
                name = "Budget Category $idx",
                direction = CategoryDirection.EXPENSE,
                iconKey = "food",
                isSystem = false,
                sortOrder = idx,
            )
        }
        val budgetOverview = BudgetOverview(
            totalPlannedCentavos = 2_000_000L,
            totalBudgetedSpentCentavos = 500_000L,
            budgetedCategories = categories.map { cat ->
                CategoryBudgetProgress(
                    category = cat,
                    limitCentavos = 100_000L,
                    spentCentavos = 25_000L,
                )
            },
        )
        val manyDebts = (1..20).map { idx ->
            DebtWithBalance(
                debt = Debt(
                    id = "d_$idx",
                    personId = "p_$idx",
                    direction = DebtDirection.I_OWE,
                    principalCentavos = 50_000L,
                    dueEpochDay = 20_804L + idx,
                    originTransactionId = null,
                    note = "Item $idx",
                    status = DebtStatus.OPEN,
                    createdAtMillis = 1_000L + idx,
                ),
                personName = "Person $idx",
                paidCentavos = 0L,
            )
        }

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PlanScreen(
                    duesState = DuesUiState(debts = manyDebts, isLoading = false),
                    routinesState = RoutinesUiState(isLoading = false),
                    savingsState = SavingsUiState(isLoading = false),
                    budgetOverview = budgetOverview,
                    budgetMonth = budgetMonth,
                    budgetIsLoading = false,
                    todayEpochDay = 20_804L,
                    contentPadding = PaddingValues(),
                    onInspectDebtIds = {},
                    onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onCreatePlannedIncome = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onPayBill = { _, _, _ -> Result.success(Unit) },
                    onSkipBill = { Result.success(Unit) },
                    onDeleteBillRule = { Result.success(Unit) },
                    onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                    onDeleteDebtPayment = { Result.success(Unit) },
                    onDeleteDebt = { Result.success(Unit) },
                    onNotify = {},
                    onCreateRoutine = { _, _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateRoutine = { _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onSetRoutineActive = { _, _ -> Result.success(Unit) },
                    onDeleteRoutine = { Result.success(Unit) },
                    onConfirmRoutine = { _, _, _, _ -> Result.success(Unit) },
                    onConfirmAllRoutines = { Result.success(Unit) },
                    onSkipRoutine = { Result.success(Unit) },
                    onSkipOlderRoutines = { Result.success(Unit) },
                    onDismissRoutineSuggestion = {},
                    onSelectBudgetMonth = { ym ->
                        selectedBudgetMonths += ym
                        budgetMonth = ym
                    },
                    onSetCategoryBudget = { _, _ -> Result.success(Unit) },
                    onRemoveCategoryBudget = { Result.success(Unit) },
                    onOpenBudgetCategoryInLedger = { _, _ -> },
                    onOpenWallets = {},
                    onCreateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteGoal = { _, _ -> Result.success(Unit) },
                    onAllocateWithinSavings = { _, _, _, _ -> Result.success(Unit) },
                    onTransferForSavings = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    listState = timelineListState,
                    scrollToTopSignal = scrollSignal,
                )
            }
        }

        // Scroll Timeline down then trigger scrollToTopSignal
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(10)
        composeRule.waitForIdle()
        assertTrue(timelineListState.firstVisibleItemIndex > 0)

        scrollSignal = 1
        composeRule.waitForIdle()
        assertEquals(0, timelineListState.firstVisibleItemIndex)

        // Switch to Budgets, verify independent month navigation + scrollToTopSignal on budgetsListState
        composeRule.onNodeWithText("Budgets").performClick()
        composeRule.onNodeWithText("September 2026").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Previous month").performClick()
        assertEquals(listOf(YearMonth.of(2026, 8)), selectedBudgetMonths)
        composeRule.onNodeWithText("August 2026").assertIsDisplayed()

        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(15)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("August 2026").assertDoesNotExist()

        scrollSignal = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithText("August 2026").assertIsDisplayed()
    }
}
