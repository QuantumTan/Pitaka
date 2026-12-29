package com.pitaka.app.ui.dues

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.compose.ui.window.DialogProperties
import com.pitaka.app.domain.model.BillOccurrence
import com.pitaka.app.domain.model.BillOccurrenceItem
import com.pitaka.app.domain.model.BillOccurrenceStatus
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.BillRule
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.Debt
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.DebtPayment
import com.pitaka.app.domain.model.DebtStatus
import com.pitaka.app.domain.model.DebtWithBalance
import com.pitaka.app.domain.model.PersonUtangGroup
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.theme.DarkPitakaExtendedColors
import com.pitaka.app.ui.theme.LightPitakaExtendedColors
import com.pitaka.app.ui.theme.PitakaDarkColorScheme
import com.pitaka.app.ui.theme.PitakaLightColorScheme
import com.pitaka.app.ui.theme.PitakaTheme
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class DuesScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun billsSectionShowsOverdueAndUpcomingWithInlineActions() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val overdueBill = BillOccurrenceItem(
            occurrence = BillOccurrence(
                id = "occ_1",
                billRuleId = "rule_1",
                dueEpochDay = today - 2L,
                expectedAmountCentavos = 250_000L,
                status = BillOccurrenceStatus.UNPAID,
                paidAmountCentavos = null,
                paidAtMillis = null,
            ),
            rule = BillRule(
                id = "rule_1",
                title = "Meralco",
                defaultAmountCentavos = 250_000L,
                categoryId = "cat_bills",
                defaultWalletId = null,
                recurrence = BillRecurrence.MONTHLY,
                dayOfMonth = 8,
                secondDayOfMonth = null,
            ),
            categoryName = "Bills",
        )
        val upcomingBill = BillOccurrenceItem(
            occurrence = BillOccurrence(
                id = "occ_2",
                billRuleId = "rule_2",
                dueEpochDay = today + 3L,
                expectedAmountCentavos = 169_900L,
                status = BillOccurrenceStatus.UNPAID,
                paidAmountCentavos = null,
                paidAtMillis = null,
            ),
            rule = BillRule(
                id = "rule_2",
                title = "Fiber Internet",
                defaultAmountCentavos = 169_900L,
                categoryId = "cat_bills",
                defaultWalletId = null,
                recurrence = BillRecurrence.MONTHLY,
                dayOfMonth = 13,
                secondDayOfMonth = null,
            ),
            categoryName = "Bills",
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                BillsUtangScreen(
                    billOccurrences = listOf(overdueBill, upcomingBill),
                    debts = emptyList(),
                    people = emptyList(),
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    defaultWalletId = null,
                    contentPadding = PaddingValues(),
                    paymentsByDebtId = emptyMap(),
                    onInspectDebtIds = {},
                    onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onPayBill = { _, _, _ -> Result.success(Unit) },
                    onSkipBill = { Result.success(Unit) },
                    onDeleteBillRule = { Result.success(Unit) },
                    onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                    onDeleteDebtPayment = { Result.success(Unit) },
                    onDeleteDebt = { Result.success(Unit) },
                    todayEpochDay = today,
                )
            }
        }

        composeRule.onNodeWithText("Overdue (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Meralco").assertIsDisplayed()
        composeRule.onNodeWithText("Pay ₱2,500.00").assertIsDisplayed()
        composeRule.onNodeWithText("Upcoming (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Fiber Internet").assertIsDisplayed()
        composeRule.onNodeWithText("Pay ₱1,699.00").assertIsDisplayed()
    }

    @Test
    fun utangSectionShowsKwadernoRowsAndBayadStampForSettledPerson() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val openDebt = DebtWithBalance(
            debt = Debt(
                id = "d1",
                personId = "p1",
                direction = DebtDirection.I_OWE,
                principalCentavos = 50_000L,
                dueEpochDay = today + 4L,
                originTransactionId = null,
                note = "Lunch",
                status = DebtStatus.OPEN,
                createdAtMillis = 1_000L,
            ),
            personName = "Mark",
            paidCentavos = 10_000L,
        )
        val settledDebt = DebtWithBalance(
            debt = Debt(
                id = "d2",
                personId = "p2",
                direction = DebtDirection.I_OWE,
                principalCentavos = 100_000L,
                dueEpochDay = null,
                originTransactionId = null,
                note = "Books",
                status = DebtStatus.SETTLED,
                createdAtMillis = 1_000L,
            ),
            personName = "Ana",
            paidCentavos = 100_000L,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                BillsUtangScreen(
                    billOccurrences = emptyList(),
                    debts = listOf(openDebt, settledDebt),
                    people = emptyList(),
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    defaultWalletId = null,
                    contentPadding = PaddingValues(),
                    paymentsByDebtId = emptyMap(),
                    onInspectDebtIds = {},
                    onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onPayBill = { _, _, _ -> Result.success(Unit) },
                    onSkipBill = { Result.success(Unit) },
                    onDeleteBillRule = { Result.success(Unit) },
                    onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                    onDeleteDebtPayment = { Result.success(Unit) },
                    onDeleteDebt = { Result.success(Unit) },
                    todayEpochDay = today,
                    initialSection = BillsUtangSection.UTANG,
                )
            }
        }

        composeRule.onNode(hasText("Mark") and hasText("₱400.00")).assertIsDisplayed()
        composeRule.onAllNodesWithText("₱400.00").assertCountEquals(2)

        composeRule.onNodeWithText("Settled (1)").performClick()
        composeRule.onNodeWithText("Ana").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Paid in full").assertIsDisplayed()
    }

    @Test
    fun emptyStatesDisplayCleanlyInBothSections() {
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                BillsUtangScreen(
                    billOccurrences = emptyList(),
                    debts = emptyList(),
                    people = emptyList(),
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    defaultWalletId = null,
                    contentPadding = PaddingValues(),
                    paymentsByDebtId = emptyMap(),
                    onInspectDebtIds = {},
                    onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onPayBill = { _, _, _ -> Result.success(Unit) },
                    onSkipBill = { Result.success(Unit) },
                    onDeleteBillRule = { Result.success(Unit) },
                    onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                    onDeleteDebtPayment = { Result.success(Unit) },
                    onDeleteDebt = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("No bills yet").assertIsDisplayed()
        composeRule.onNodeWithText("Utang").performClick()
        composeRule.onNodeWithText("Nothing owed").assertIsDisplayed()
    }

    @Test
    fun formatUtangSummaryForClipboard_formatsOpenAndSettledGroups() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val openDebt = DebtWithBalance(
            debt = Debt(
                id = "d1",
                personId = "p1",
                direction = DebtDirection.OWED_TO_ME,
                principalCentavos = 50_000L,
                dueEpochDay = today + 2L,
                originTransactionId = null,
                note = "Samgyup KKB",
                status = DebtStatus.OPEN,
                createdAtMillis = 1_000L,
            ),
            personName = "Marco",
            paidCentavos = 10_000L,
        )
        val openGroup = PersonUtangGroup(
            personId = "p1",
            personName = "Marco",
            direction = DebtDirection.OWED_TO_ME,
            debts = listOf(openDebt),
        )
        val openSummary = formatUtangSummaryForClipboard(openGroup, today)
        assertTrue(openSummary.contains("Marco"))
        assertTrue(openSummary.contains("Samgyup KKB"))
        assertTrue(openSummary.contains("₱400.00"))

        val settledGroup = openGroup.copy(
            debts = listOf(openDebt.copy(paidCentavos = 50_000L)),
        )
        val settledSummary = formatUtangSummaryForClipboard(settledGroup, today)
        assertTrue(settledSummary.contains("BAYAD in full"))
    }

    @Test
    fun timelineRendersDatedUtangAndPlannedIncomeUsesReceiveCopy() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val plannedSalary = BillOccurrenceItem(
            occurrence = BillOccurrence(
                id = "occ_inc_1",
                billRuleId = "rule_inc_1",
                dueEpochDay = today + 5L,
                expectedAmountCentavos = 2_000_000L,
                status = BillOccurrenceStatus.UNPAID,
                paidAmountCentavos = null,
                paidAtMillis = null,
            ),
            rule = BillRule(
                id = "rule_inc_1",
                title = "Sweldo",
                defaultAmountCentavos = 2_000_000L,
                categoryId = "cat_salary",
                defaultWalletId = "w_bpi",
                recurrence = BillRecurrence.SEMI_MONTHLY,
                dayOfMonth = 15,
                secondDayOfMonth = 30,
                direction = PlannedFlowDirection.INCOME,
            ),
            categoryName = "Salary",
        )
        val datedUtang = DebtWithBalance(
            debt = Debt(
                id = "d_tl_1",
                personId = "p_tl_1",
                direction = DebtDirection.I_OWE,
                principalCentavos = 75_000L,
                dueEpochDay = today + 2L,
                originTransactionId = null,
                note = "Grocery split",
                status = DebtStatus.OPEN,
                createdAtMillis = 1_000L,
            ),
            personName = "Carlo",
            paidCentavos = 0L,
        )
        val wallets = listOf(
            WalletWithBalance(Wallet("w_bpi", "BPI", WalletKind.BANK, 0L), 500_000L),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                BillsUtangScreen(
                    billOccurrences = listOf(plannedSalary),
                    debts = listOf(datedUtang),
                    people = emptyList(),
                    wallets = wallets,
                    expenseCategories = emptyList(),
                    defaultWalletId = "w_bpi",
                    contentPadding = PaddingValues(),
                    paymentsByDebtId = emptyMap(),
                    onInspectDebtIds = {},
                    onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onPayBill = { _, _, _ -> Result.success(Unit) },
                    onSkipBill = { Result.success(Unit) },
                    onDeleteBillRule = { Result.success(Unit) },
                    onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                    onDeleteDebtPayment = { Result.success(Unit) },
                    onDeleteDebt = { Result.success(Unit) },
                    todayEpochDay = today,
                    initialSection = BillsUtangSection.TIMELINE,
                )
            }
        }

        // Dated utang appears right on Timeline alongside planned income, without redundant Details button.
        composeRule.onNodeWithText("Carlo").assertIsDisplayed()
        composeRule.onNodeWithText("Sweldo").assertIsDisplayed()
        composeRule.onNodeWithText("Details").assertDoesNotExist()
        composeRule.onNodeWithText("Schedule").assertIsDisplayed()

        // Tapping Receive opens income-worded sheet (not Pay / Pay from / Mark paid).
        composeRule.onNodeWithText("Receive").performClick()
        composeRule.onNodeWithText("Receive Sweldo").assertIsDisplayed()
        composeRule.onNodeWithText("Deposit to").assertIsDisplayed()
        composeRule.onNodeWithText("Mark received").assertIsDisplayed()
    }

    @Test
    fun loadingStateHidesEmptyPromptAndPaidPlannedIncomeExcludedFromPaidBills() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val receivedIncome = BillOccurrenceItem(
            occurrence = BillOccurrence(
                id = "occ_inc_paid",
                billRuleId = "rule_inc_1",
                dueEpochDay = today,
                expectedAmountCentavos = 2_000_000L,
                status = BillOccurrenceStatus.PAID,
                paidAmountCentavos = 2_000_000L,
                paidAtMillis = 1_000L,
            ),
            rule = BillRule(
                id = "rule_inc_1",
                title = "Sweldo",
                defaultAmountCentavos = 2_000_000L,
                categoryId = "cat_salary",
                defaultWalletId = "w_bpi",
                recurrence = BillRecurrence.MONTHLY,
                dayOfMonth = 10,
                secondDayOfMonth = null,
                direction = PlannedFlowDirection.INCOME,
            ),
            categoryName = "Salary",
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                BillsUtangScreen(
                    billOccurrences = listOf(receivedIncome),
                    debts = emptyList(),
                    people = emptyList(),
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    defaultWalletId = null,
                    contentPadding = PaddingValues(),
                    onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onPayBill = { _, _, _ -> Result.success(Unit) },
                    onSkipBill = { Result.success(Unit) },
                    onDeleteBillRule = { Result.success(Unit) },
                    onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                    onDeleteDebtPayment = { Result.success(Unit) },
                    onDeleteDebt = { Result.success(Unit) },
                    todayEpochDay = today,
                    isLoading = false,
                )
            }
        }

        // Paid planned income must not pollute the Paid bills list.
        composeRule.onNodeWithText("No bills yet").assertIsDisplayed()
        composeRule.onNodeWithText("Paid (1)").assertDoesNotExist()
    }

    @Test
    fun loadingFlagDisplaysLoadingStateInsteadOfEmptyPrompt() {
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                BillsUtangScreen(
                    billOccurrences = emptyList(),
                    debts = emptyList(),
                    people = emptyList(),
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    defaultWalletId = null,
                    contentPadding = PaddingValues(),
                    onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onPayBill = { _, _, _ -> Result.success(Unit) },
                    onSkipBill = { Result.success(Unit) },
                    onDeleteBillRule = { Result.success(Unit) },
                    onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                    onDeleteDebtPayment = { Result.success(Unit) },
                    onDeleteDebt = { Result.success(Unit) },
                    isLoading = true,
                )
            }
        }

        composeRule.onNodeWithText("Loading bills & utang…").assertIsDisplayed()
        composeRule.onNodeWithText("No bills yet").assertDoesNotExist()
    }

    @Test
    fun paidBillRow_receivedIncomeShowsReceivedInsteadOfBayadStamp() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val receivedIncome = BillOccurrenceItem(
            occurrence = BillOccurrence(
                id = "occ_inc_paid",
                billRuleId = "rule_inc_1",
                dueEpochDay = today,
                expectedAmountCentavos = 2_000_000L,
                status = BillOccurrenceStatus.PAID,
                paidAmountCentavos = 2_000_000L,
                paidAtMillis = 1_700_000_000_000L,
            ),
            rule = BillRule(
                id = "rule_inc_1",
                title = "Sweldo",
                defaultAmountCentavos = 2_000_000L,
                categoryId = "cat_salary",
                defaultWalletId = "w_bpi",
                recurrence = BillRecurrence.MONTHLY,
                dayOfMonth = 10,
                secondDayOfMonth = null,
                direction = PlannedFlowDirection.INCOME,
            ),
            categoryName = "Salary",
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PaidBillRow(item = receivedIncome, onClick = {})
            }
        }

        composeRule.onNodeWithText("Sweldo").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Received").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Paid in full").assertDoesNotExist()
        composeRule.onNodeWithText("BAYAD").assertDoesNotExist()
    }

    @Test
    fun paidBillRow_paidExpenseBillShowsBayadStamp() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val paidExpense = BillOccurrenceItem(
            occurrence = BillOccurrence(
                id = "occ_exp_paid",
                billRuleId = "rule_exp_1",
                dueEpochDay = today,
                expectedAmountCentavos = 180_000L,
                status = BillOccurrenceStatus.PAID,
                paidAmountCentavos = 180_000L,
                paidAtMillis = 1_700_000_000_000L,
            ),
            rule = BillRule(
                id = "rule_exp_1",
                title = "Meralco",
                defaultAmountCentavos = 180_000L,
                categoryId = "cat_bills",
                defaultWalletId = "w_bpi",
                recurrence = BillRecurrence.MONTHLY,
                dayOfMonth = 10,
                secondDayOfMonth = null,
                direction = PlannedFlowDirection.EXPENSE,
            ),
            categoryName = "Bills",
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PaidBillRow(item = paidExpense, onClick = {})
            }
        }

        composeRule.onNodeWithText("Meralco").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Paid in full").assertIsDisplayed()
    }

    @Test
    fun billEditorSheet_doubleTapSaveAndCancelReset_guardPreventsDuplicateAndFinallyResets() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val categories = listOf(
            Category("cat_bills", "Bills", CategoryDirection.EXPENSE, "receipt", false, 0),
        )
        val wallets = listOf(
            WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 0L), 500_000L),
        )
        var saveCalls = 0
        var gate = CompletableDeferred<Result<Unit>>()

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                BillEditorSheet(
                    existing = null,
                    wallets = wallets,
                    expenseCategories = categories,
                    defaultWalletId = "w_cash",
                    todayEpochDay = today,
                    onDismiss = {},
                    onSaveNew = { _, _, _, _, _, _, _ ->
                        saveCalls++
                        gate.await()
                    },
                    onSaveEdit = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onDelete = null,
                )
            }
        }

        composeRule.onNodeWithText("Bill name").performTextInput("Meralco")
        composeRule.onNodeWithText("Amount").performTextInput("1500")
        composeRule.waitForIdle()

        // Pause clock so double-tap occurs before coroutine starts; synchronous guard must block 2nd tap.
        composeRule.onNodeWithText("Save bill").performScrollTo()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithText("Save bill").performTouchInput {
            click()
            click()
        }
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(1, saveCalls)

        // Cancel in-flight coroutine; try/finally must reset isSaving so button re-enables.
        gate.cancel()
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save bill").assertIsEnabled()
    }

    @Test
    fun billEditorSheet_doubleTapDelete_invokesOnDeleteOnlyOnce() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val existing = BillOccurrenceItem(
            occurrence = BillOccurrence(
                id = "occ_1",
                billRuleId = "rule_1",
                dueEpochDay = today + 3L,
                expectedAmountCentavos = 150_000L,
                status = BillOccurrenceStatus.UNPAID,
                paidAmountCentavos = null,
                paidAtMillis = null,
            ),
            rule = BillRule(
                id = "rule_1",
                title = "Meralco",
                defaultAmountCentavos = 150_000L,
                categoryId = "cat_bills",
                defaultWalletId = "w_cash",
                recurrence = BillRecurrence.MONTHLY,
                dayOfMonth = 13,
                secondDayOfMonth = null,
            ),
            categoryName = "Bills",
        )
        var deleteCalls = 0
        val gate = CompletableDeferred<Result<Unit>>()

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                BillEditorSheet(
                    existing = existing,
                    wallets = listOf(WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 0L), 500_000L)),
                    expenseCategories = listOf(Category("cat_bills", "Bills", CategoryDirection.EXPENSE, "receipt", false, 0)),
                    defaultWalletId = "w_cash",
                    todayEpochDay = today,
                    onDismiss = {},
                    onSaveNew = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onSaveEdit = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onDelete = {
                        deleteCalls++
                        gate.await()
                    },
                )
            }
        }

        composeRule.onNodeWithText("Delete bill").performScrollTo().performClick()
        composeRule.onNodeWithText("Delete Meralco?").assertIsDisplayed()

        composeRule.mainClock.autoAdvance = false
        val confirmDelete = composeRule.onNode(hasText("Delete") and hasAnyAncestor(isDialog()))
        confirmDelete.performTouchInput {
            click()
            click()
        }
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(1, deleteCalls)

        gate.complete(Result.success(Unit))
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    @Test
    fun payBillSheet_doubleTapMarkPaid_invokesOnConfirmPayOnlyOnce() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val item = BillOccurrenceItem(
            occurrence = BillOccurrence(
                id = "occ_pay",
                billRuleId = "rule_pay",
                dueEpochDay = today,
                expectedAmountCentavos = 100_000L,
                status = BillOccurrenceStatus.UNPAID,
                paidAmountCentavos = null,
                paidAtMillis = null,
            ),
            rule = BillRule(
                id = "rule_pay",
                title = "Water",
                defaultAmountCentavos = 100_000L,
                categoryId = "cat_bills",
                defaultWalletId = "w_cash",
                recurrence = BillRecurrence.MONTHLY,
                dayOfMonth = 10,
                secondDayOfMonth = null,
            ),
            categoryName = "Bills",
        )
        var payCalls = 0
        val gate = CompletableDeferred<Result<Unit>>()

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PayBillSheet(
                    item = item,
                    wallets = listOf(WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 0L), 500_000L)),
                    fallbackWalletId = "w_cash",
                    onDismiss = {},
                    onConfirmPay = { _, _ ->
                        payCalls++
                        gate.await()
                    },
                )
            }
        }

        composeRule.onNodeWithText("Mark paid").performScrollTo()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithText("Mark paid").performTouchInput {
            click()
            click()
        }
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(1, payCalls)

        gate.cancel()
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Mark paid").assertIsEnabled()
    }

    @Test
    fun addUtangSheet_doubleTapSaveUtang_invokesOnSaveOnlyOnce() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        var saveCalls = 0
        val gate = CompletableDeferred<Result<Unit>>()

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                AddUtangSheet(
                    initialDirection = DebtDirection.I_OWE,
                    initialPersonName = "Mark",
                    people = emptyList(),
                    wallets = listOf(WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 0L), 500_000L)),
                    defaultWalletId = "w_cash",
                    todayEpochDay = today,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _ ->
                        saveCalls++
                        gate.await()
                    },
                )
            }
        }

        composeRule.onNodeWithText("Amount").performTextInput("500")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Save utang").performScrollTo()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithText("Save utang").performTouchInput {
            click()
            click()
        }
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(1, saveCalls)

        gate.cancel()
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save utang").assertIsEnabled()
    }

    @Test
    fun recordDebtPaymentSheet_doubleTapSavePayment_invokesOnConfirmPaymentOnlyOnce() {
        val debt = DebtWithBalance(
            debt = Debt(
                id = "d_pay",
                personId = "p1",
                direction = DebtDirection.I_OWE,
                principalCentavos = 50_000L,
                dueEpochDay = null,
                originTransactionId = null,
                note = "Lunch",
                status = DebtStatus.OPEN,
                createdAtMillis = 1_000L,
            ),
            personName = "Mark",
            paidCentavos = 0L,
        )
        var paymentCalls = 0
        val gate = CompletableDeferred<Result<Unit>>()

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                RecordDebtPaymentSheet(
                    debt = debt,
                    wallets = listOf(WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 0L), 500_000L)),
                    defaultWalletId = "w_cash",
                    onDismiss = {},
                    onConfirmPayment = { _, _, _ ->
                        paymentCalls++
                        gate.await()
                    },
                )
            }
        }

        composeRule.onNodeWithText("Save payment").performScrollTo()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithText("Save payment").performTouchInput {
            click()
            click()
        }
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(1, paymentCalls)

        gate.cancel()
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save payment").assertIsEnabled()
    }

    @Test
    fun personUtangSheet_clearDueDate_requiresConfirmation_cancelDoesNotMutate_confirmClears() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val debt = DebtWithBalance(
            debt = Debt(
                id = "d_due",
                personId = "p1",
                direction = DebtDirection.I_OWE,
                principalCentavos = 50_000L,
                dueEpochDay = today + 3L,
                originTransactionId = null,
                note = "Lunch",
                status = DebtStatus.OPEN,
                createdAtMillis = 1_000L,
            ),
            personName = "Mark",
            paidCentavos = 0L,
        )
        val group = PersonUtangGroup(
            personId = "p1",
            personName = "Mark",
            direction = DebtDirection.I_OWE,
            debts = listOf(debt),
        )
        var clearedDebtId: String? = null
        var clearCalls = 0

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PersonUtangSheet(
                    group = group,
                    todayEpochDay = today,
                    paymentsByDebtId = emptyMap(),
                    defaultWalletId = "w_cash",
                    defaultWalletName = "Cash",
                    onDismiss = {},
                    onAddAnotherForPerson = {},
                    onStartPayment = {},
                    onUpdateDueDate = { id, due ->
                        clearCalls++
                        if (due == null) clearedDebtId = id
                        Result.success(Unit)
                    },
                    onDeletePayment = { Result.success(Unit) },
                    onDeleteDebt = { Result.success(Unit) },
                )
            }
        }

        // First tap opens confirmation dialog; Cancel must NOT mutate.
        composeRule.onNodeWithContentDescription("Clear due date").performClick()
        composeRule.onNodeWithText("Clear due date?").assertIsDisplayed()
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(0, clearCalls)
        assertNull(clearedDebtId)

        // Second tap + Clear confirms and mutates.
        composeRule.onNodeWithContentDescription("Clear due date").performClick()
        composeRule.onNode(hasText("Clear") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1, clearCalls)
        assertEquals("d_due", clearedDebtId)
    }

    @Test
    fun personUtangSheet_quickSettleAndDeleteMutations_preventDoubleTapAndConcurrentDelete() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val debt = DebtWithBalance(
            debt = Debt(
                id = "d_busy",
                personId = "p1",
                direction = DebtDirection.I_OWE,
                principalCentavos = 50_000L,
                dueEpochDay = today + 3L,
                originTransactionId = null,
                note = "Lunch",
                status = DebtStatus.OPEN,
                createdAtMillis = 1_000L,
            ),
            personName = "Mark",
            paidCentavos = 10_000L,
        )
        val payment = DebtPayment(
            id = "pay_1",
            debtId = "d_busy",
            amountCentavos = 10_000L,
            paidAtMillis = 1_700_000_000_000L,
            note = "Partial",
        )
        val group = PersonUtangGroup(
            personId = "p1",
            personName = "Mark",
            direction = DebtDirection.I_OWE,
            debts = listOf(debt),
        )
        var settleCalls = 0
        val settleGate = CompletableDeferred<Result<Unit>>()
        var deleteDebtCalls = 0
        val deleteDebtGate = CompletableDeferred<Result<Unit>>()
        var deletePaymentCalls = 0
        val deletePaymentGate = CompletableDeferred<Result<Unit>>()

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PersonUtangSheet(
                    group = group,
                    todayEpochDay = today,
                    paymentsByDebtId = mapOf("d_busy" to listOf(payment)),
                    defaultWalletId = "w_cash",
                    defaultWalletName = "Cash",
                    onDismiss = {},
                    onAddAnotherForPerson = {},
                    onStartPayment = {},
                    onQuickSettleFull = { _, _ ->
                        settleCalls++
                        settleGate.await()
                    },
                    onUpdateDueDate = { _, _ -> Result.success(Unit) },
                    onDeletePayment = {
                        deletePaymentCalls++
                        deletePaymentGate.await()
                    },
                    onDeleteDebt = {
                        deleteDebtCalls++
                        deleteDebtGate.await()
                    },
                )
            }
        }

        // Quick settle double-tap guard
        composeRule.onNodeWithText("Mark BAYAD").performClick()
        composeRule.onNodeWithText("Mark BAYAD in full?").assertIsDisplayed()
        composeRule.mainClock.autoAdvance = false
        composeRule.onAllNodes(hasText("Mark BAYAD") and hasAnyAncestor(isDialog())).onLast().performTouchInput {
            click()
            click()
        }
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(1, settleCalls)
        settleGate.complete(Result.success(Unit))
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        // Delete debt double-tap guard
        composeRule.onNodeWithContentDescription("Delete Lunch").performClick()
        composeRule.onNodeWithText("Delete this utang?").assertIsDisplayed()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNode(hasText("Delete") and hasAnyAncestor(isDialog())).performTouchInput {
            click()
            click()
        }
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(1, deleteDebtCalls)
        deleteDebtGate.complete(Result.success(Unit))
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        // Delete payment double-tap guard
        composeRule.onNodeWithContentDescription("Delete ₱100.00 payment").performClick()
        composeRule.onNodeWithText("Delete this payment?").assertIsDisplayed()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNode(hasText("Delete") and hasAnyAncestor(isDialog())).performTouchInput {
            click()
            click()
        }
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(1, deletePaymentCalls)
        deletePaymentGate.complete(Result.success(Unit))
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    @Test
    fun timelineHeader_stacksVerticallyAt200PercentFontScale() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val bill = BillOccurrenceItem(
            occurrence = BillOccurrence(
                id = "occ_tl_1",
                billRuleId = "rule_tl_1",
                dueEpochDay = today + 2L,
                expectedAmountCentavos = 150_000L,
                status = BillOccurrenceStatus.UNPAID,
                paidAmountCentavos = null,
                paidAtMillis = null,
            ),
            rule = BillRule(
                id = "rule_tl_1",
                title = "Internet",
                defaultAmountCentavos = 150_000L,
                categoryId = "cat_bills",
                defaultWalletId = null,
                recurrence = BillRecurrence.MONTHLY,
                dayOfMonth = 12,
                secondDayOfMonth = null,
            ),
            categoryName = "Bills",
        )
        val utang = DebtWithBalance(
            debt = Debt(
                id = "d_tl_2",
                personId = "p_tl_2",
                direction = DebtDirection.I_OWE,
                principalCentavos = 50_000L,
                dueEpochDay = today + 3L,
                originTransactionId = null,
                note = "Coffee",
                status = DebtStatus.OPEN,
                createdAtMillis = 1_000L,
            ),
            personName = "Carlo",
            paidCentavos = 0L,
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2.0f)) {
                PitakaTheme(darkTheme = false) {
                    BillsUtangScreen(
                        billOccurrences = listOf(bill),
                        debts = listOf(utang),
                        people = emptyList(),
                        wallets = emptyList(),
                        expenseCategories = emptyList(),
                        defaultWalletId = null,
                        contentPadding = PaddingValues(),
                        onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onPayBill = { _, _, _ -> Result.success(Unit) },
                        onSkipBill = { Result.success(Unit) },
                        onDeleteBillRule = { Result.success(Unit) },
                        onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                        onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                        onDeleteDebtPayment = { Result.success(Unit) },
                        onDeleteDebt = { Result.success(Unit) },
                        todayEpochDay = today,
                        initialSection = BillsUtangSection.TIMELINE,
                    )
                }
            }
        }

        val scheduleNode = composeRule.onNodeWithText("Schedule")
        val countNode = composeRule.onNodeWithText("2 upcoming items")
        scheduleNode.assertIsDisplayed()
        countNode.assertIsDisplayed()

        val scheduleBounds = scheduleNode.getUnclippedBoundsInRoot()
        val countBounds = countNode.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected upcoming items label (top=${countBounds.top}) to stack below Schedule button (bottom=${scheduleBounds.bottom}) at 200% fontScale",
            countBounds.top >= scheduleBounds.bottom,
        )
    }

    @Test
    fun personUtangSheet_largeFontStacksDebtHeaderAndDueDatePillMeets48dpHeightWithoutClippingClearButton() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val debt = DebtWithBalance(
            debt = Debt(
                id = "d_pill",
                personId = "p1",
                direction = DebtDirection.I_OWE,
                principalCentavos = 50_000L,
                dueEpochDay = today - 5L,
                originTransactionId = null,
                note = "Shared internet bill",
                status = DebtStatus.OPEN,
                createdAtMillis = 1_000L,
            ),
            personName = "Mark",
            paidCentavos = 10_000L,
        )
        val group = PersonUtangGroup(
            personId = "p1",
            personName = "Mark",
            direction = DebtDirection.I_OWE,
            debts = listOf(debt),
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2.0f)) {
                PitakaTheme(darkTheme = false) {
                    PersonUtangSheet(
                        group = group,
                        todayEpochDay = today,
                        paymentsByDebtId = emptyMap(),
                        defaultWalletId = "w_cash",
                        defaultWalletName = "Cash",
                        onDismiss = {},
                        onAddAnotherForPerson = {},
                        onStartPayment = {},
                        onUpdateDueDate = { _, _ -> Result.success(Unit) },
                        onDeletePayment = { Result.success(Unit) },
                        onDeleteDebt = { Result.success(Unit) },
                    )
                }
            }
        }

        val principalNode = composeRule.onNodeWithText("Principal ₱500.00")
        principalNode.performScrollTo().assertIsDisplayed()
        val amountNode = composeRule.onAllNodesWithText("₱400.00").onLast()
        amountNode.performScrollTo().assertIsDisplayed()
        val principalBounds = principalNode.getUnclippedBoundsInRoot()
        val amountBounds = amountNode.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected per-debt amount (top=${amountBounds.top}) to stack below principal line (bottom=${principalBounds.bottom}) at 200% fontScale",
            amountBounds.top >= principalBounds.bottom,
        )

        val dueDatePill = composeRule.onNode(
            SemanticsMatcher("has onClickLabel Change due date") { node ->
                node.config.getOrNull(SemanticsActions.OnClick)?.label == "Change due date"
            },
        )
        dueDatePill.performScrollTo().assertIsDisplayed()
        val clearButton = composeRule.onNodeWithContentDescription("Clear due date")
        clearButton.performScrollTo().assertIsDisplayed()

        val pillBounds = dueDatePill.getUnclippedBoundsInRoot()
        val clearBounds = clearButton.getUnclippedBoundsInRoot()
        val sheetRootBounds = composeRule.onAllNodes(isRoot())[1].getUnclippedBoundsInRoot()
        assertTrue(
            "Expected due-date pill height (${pillBounds.height}) to be >= 48.dp",
            pillBounds.height >= 48.dp,
        )
        assertTrue(
            "Expected Clear due date button (left=${clearBounds.left}, right=${clearBounds.right}) to remain on-screen (root right=${sheetRootBounds.right}) after due-date pill (right=${pillBounds.right})",
            clearBounds.left >= pillBounds.right && clearBounds.right <= sheetRootBounds.right,
        )
    }

    @Test
    fun utangHeroTabs_haveDistinctTonalSeparationInDarkAndLightMode() {
        val darkSelected = utangTabContainerColor(
            isSelected = true,
            isDark = true,
            resiboPaper = DarkPitakaExtendedColors.resiboPaper,
            surfaceContainerLowest = PitakaDarkColorScheme.surfaceContainerLowest,
            control = DarkPitakaExtendedColors.control,
        )
        val darkInactive = utangTabContainerColor(
            isSelected = false,
            isDark = true,
            resiboPaper = DarkPitakaExtendedColors.resiboPaper,
            surfaceContainerLowest = PitakaDarkColorScheme.surfaceContainerLowest,
            control = DarkPitakaExtendedColors.control,
        )
        assertEquals(DarkPitakaExtendedColors.resiboPaper, darkSelected)
        assertEquals(PitakaDarkColorScheme.surfaceContainerLowest, darkInactive)
        assertNotEquals(darkSelected, darkInactive)
        assertTrue(
            "Expected selected dark resibo tab (${darkSelected.luminance()}) to lift clearly above inactive dark tab (${darkInactive.luminance()})",
            darkSelected.luminance() > darkInactive.luminance(),
        )

        val lightSelected = utangTabContainerColor(
            isSelected = true,
            isDark = false,
            resiboPaper = LightPitakaExtendedColors.resiboPaper,
            surfaceContainerLowest = PitakaLightColorScheme.surfaceContainerLowest,
            control = LightPitakaExtendedColors.control,
        )
        val lightInactive = utangTabContainerColor(
            isSelected = false,
            isDark = false,
            resiboPaper = LightPitakaExtendedColors.resiboPaper,
            surfaceContainerLowest = PitakaLightColorScheme.surfaceContainerLowest,
            control = LightPitakaExtendedColors.control,
        )
        assertEquals(LightPitakaExtendedColors.resiboPaper, lightSelected)
        assertEquals(LightPitakaExtendedColors.control, lightInactive)
        assertNotEquals(lightSelected, lightInactive)
    }

    @Test
    fun settledUtangSlamRow_avatarGrowsWithoutClippingAt200PercentFontScale() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val settledDebt = DebtWithBalance(
            debt = Debt(
                id = "d_settled",
                personId = "p_ana",
                direction = DebtDirection.I_OWE,
                principalCentavos = 100_000L,
                dueEpochDay = null,
                originTransactionId = null,
                note = "Books",
                status = DebtStatus.SETTLED,
                createdAtMillis = 1_000L,
            ),
            personName = "Ana",
            paidCentavos = 100_000L,
        )
        val group = PersonUtangGroup(
            personId = "p_ana",
            personName = "Ana",
            direction = DebtDirection.I_OWE,
            debts = listOf(settledDebt),
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2.0f)) {
                PitakaTheme(darkTheme = true) {
                    UtangGroupRow(
                        group = group,
                        todayEpochDay = today,
                        animateSettledSlam = true,
                        onClick = {},
                    )
                }
            }
        }

        val avatarBounds = composeRule.onNodeWithTag("utang_settled_avatar", useUnmergedTree = true)
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val titleBounds = composeRule.onNodeWithText("Ana", useUnmergedTree = true)
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        composeRule.onNodeWithText("Paid ₱1,000.00", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Paid in full", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(
            "Expected settled-slam avatar to be at least 40dp x 40dp (was ${avatarBounds.width} x ${avatarBounds.height})",
            avatarBounds.width >= 40.dp && avatarBounds.height >= 40.dp,
        )
        assertTrue(
            "Expected title Ana (left=${titleBounds.left}) not to overlap avatar (right=${avatarBounds.right})",
            titleBounds.left >= avatarBounds.right,
        )
    }

    @Test
    fun billsUtangScreen_clearsInspectedDebtIdsOnDispose() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val debt = DebtWithBalance(
            debt = Debt(
                id = "d_dispose",
                personId = "p_mark",
                direction = DebtDirection.I_OWE,
                principalCentavos = 50_000L,
                dueEpochDay = today + 2L,
                originTransactionId = null,
                note = "Lunch",
                status = DebtStatus.OPEN,
                createdAtMillis = 1_000L,
            ),
            personName = "Mark",
            paidCentavos = 0L,
        )
        val inspectedHistory = mutableListOf<List<String>>()
        var showScreen by mutableStateOf(true)

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                if (showScreen) {
                    BillsUtangScreen(
                        billOccurrences = emptyList(),
                        debts = listOf(debt),
                        people = emptyList(),
                        wallets = emptyList(),
                        expenseCategories = emptyList(),
                        defaultWalletId = null,
                        contentPadding = PaddingValues(),
                        paymentsByDebtId = emptyMap(),
                        onInspectDebtIds = { inspectedHistory += it },
                        onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onPayBill = { _, _, _ -> Result.success(Unit) },
                        onSkipBill = { Result.success(Unit) },
                        onDeleteBillRule = { Result.success(Unit) },
                        onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                        onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                        onDeleteDebtPayment = { Result.success(Unit) },
                        onDeleteDebt = { Result.success(Unit) },
                        todayEpochDay = today,
                        initialSection = BillsUtangSection.UTANG,
                    )
                }
            }
        }

        composeRule.onNode(hasText("Mark") and hasText("₱500.00")).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("d_dispose"), inspectedHistory.last())

        showScreen = false
        composeRule.waitForIdle()
        assertEquals(emptyList<String>(), inspectedHistory.last())
    }

    @Test
    fun timelineRailRows_mergeDatePillSemanticsWithFullMonthAndDay() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val bill = BillOccurrenceItem(
            occurrence = BillOccurrence(
                id = "occ_tl",
                billRuleId = "rule_tl",
                dueEpochDay = today + 3L, // June 13
                expectedAmountCentavos = 120_000L,
                status = BillOccurrenceStatus.UNPAID,
                paidAmountCentavos = null,
                paidAtMillis = null,
            ),
            rule = BillRule(
                id = "rule_tl",
                title = "Water Bill",
                defaultAmountCentavos = 120_000L,
                categoryId = "cat_bills",
                defaultWalletId = null,
                recurrence = BillRecurrence.MONTHLY,
                dayOfMonth = 13,
                secondDayOfMonth = null,
            ),
            categoryName = "Bills",
        )
        val debt = DebtWithBalance(
            debt = Debt(
                id = "d_tl",
                personId = "p_tl",
                direction = DebtDirection.I_OWE,
                principalCentavos = 50_000L,
                dueEpochDay = today + 4L, // June 14
                originTransactionId = null,
                note = "Dinner",
                status = DebtStatus.OPEN,
                createdAtMillis = 1_000L,
            ),
            personName = "Carlo",
            paidCentavos = 0L,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                BillsUtangScreen(
                    billOccurrences = listOf(bill),
                    debts = listOf(debt),
                    people = emptyList(),
                    wallets = emptyList(),
                    expenseCategories = emptyList(),
                    defaultWalletId = null,
                    contentPadding = PaddingValues(),
                    paymentsByDebtId = emptyMap(),
                    onInspectDebtIds = {},
                    onCreateBill = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onUpdateBillRule = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onPayBill = { _, _, _ -> Result.success(Unit) },
                    onSkipBill = { Result.success(Unit) },
                    onDeleteBillRule = { Result.success(Unit) },
                    onRecordDebt = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onRecordDebtPayment = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateDebtDueDate = { _, _ -> Result.success(Unit) },
                    onDeleteDebtPayment = { Result.success(Unit) },
                    onDeleteDebt = { Result.success(Unit) },
                    todayEpochDay = today,
                    initialSection = BillsUtangSection.TIMELINE,
                )
            }
        }

        composeRule.onNodeWithContentDescription("Due June 13").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Due June 14").assertIsDisplayed()
    }

    @Test
    fun personUtangSheet_persistsDeleteConfirmationAcrossStateRestoration() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val debt = DebtWithBalance(
            debt = Debt(
                id = "d_saveable",
                personId = "p_saveable",
                direction = DebtDirection.I_OWE,
                principalCentavos = 50_000L,
                dueEpochDay = today + 5L,
                originTransactionId = null,
                note = "Concert ticket",
                status = DebtStatus.OPEN,
                createdAtMillis = 1_000L,
            ),
            personName = "Liza",
            paidCentavos = 0L,
        )
        val group = PersonUtangGroup(
            personId = "p_saveable",
            personName = "Liza",
            direction = DebtDirection.I_OWE,
            debts = listOf(debt),
        )
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            PitakaTheme(darkTheme = false) {
                PersonUtangSheet(
                    group = group,
                    todayEpochDay = today,
                    paymentsByDebtId = emptyMap(),
                    onDismiss = {},
                    onAddAnotherForPerson = {},
                    onStartPayment = {},
                    onUpdateDueDate = { _, _ -> Result.success(Unit) },
                    onDeletePayment = { Result.success(Unit) },
                    onDeleteDebt = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Delete Concert ticket").performClick()
        composeRule.onNodeWithText("Delete this utang?").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Delete this utang?").assertIsDisplayed()
    }

    @Test
    fun utangGroupRow_displaysOpenNotePreviewAndKeepsSettledSubtitleUnchanged() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val openDebtWithNote = DebtWithBalance(
            debt = Debt(
                id = "d_note_1",
                personId = "p_marco",
                direction = DebtDirection.OWED_TO_ME,
                principalCentavos = 35_000L,
                dueEpochDay = null,
                originTransactionId = null,
                note = "Samgyup KKB",
                status = DebtStatus.OPEN,
                createdAtMillis = 1_000L,
            ),
            personName = "Marco",
            paidCentavos = 0L,
        )
        val group = PersonUtangGroup(
            personId = "p_marco",
            personName = "Marco",
            direction = DebtDirection.OWED_TO_ME,
            debts = listOf(openDebtWithNote),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                UtangGroupRow(
                    group = group,
                    todayEpochDay = today,
                    animateSettledSlam = false,
                    onClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Marco", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Samgyup KKB, No due date", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun personUtangSheet_addAndEditNoteDialogSavesTrimmedNoteAndSurvivesStateRestoration() {
        val today = LocalDate.of(2026, 6, 10).toEpochDay()
        val blankNoteDebt = DebtWithBalance(
            debt = Debt(
                id = "d_blank_note",
                personId = "p_marco",
                direction = DebtDirection.OWED_TO_ME,
                principalCentavos = 25_000L,
                dueEpochDay = null,
                originTransactionId = null,
                note = "",
                status = DebtStatus.OPEN,
                createdAtMillis = 1_000L,
            ),
            personName = "Marco",
            paidCentavos = 0L,
        )
        val group = PersonUtangGroup(
            personId = "p_marco",
            personName = "Marco",
            direction = DebtDirection.OWED_TO_ME,
            debts = listOf(blankNoteDebt),
        )
        var savedDebtId: String? = null
        var savedNote: String? = null
        val restorationTester = StateRestorationTester(composeRule)

        restorationTester.setContent {
            PitakaTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalUtangNoteDialogProperties provides DialogProperties(usePlatformDefaultWidth = false),
                ) {
                    PersonUtangSheet(
                        group = group,
                        todayEpochDay = today,
                        paymentsByDebtId = emptyMap(),
                        onDismiss = {},
                        onAddAnotherForPerson = {},
                        onStartPayment = {},
                        onUpdateDueDate = { _, _ -> Result.success(Unit) },
                        onUpdateNote = { id, note ->
                            savedDebtId = id
                            savedNote = note
                            Result.success(Unit)
                        },
                        onDeletePayment = { Result.success(Unit) },
                        onDeleteDebt = { Result.success(Unit) },
                    )
                }
            }
        }

        // Opens Add utang note dialog, preserves draft across state restoration, and saves trimmed note
        composeRule.onNodeWithText("Add note").performScrollTo().performClick()
        composeRule.onNodeWithText("Add utang note").assertIsDisplayed()
        composeRule.onNode(hasText("Note") and hasAnyAncestor(isDialog())).performTextInput("  Grab share  ")

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Add utang note").assertIsDisplayed()

        composeRule.onNode(hasText("Save") and hasAnyAncestor(isDialog())).performClick()
        composeRule.waitForIdle()

        assertEquals("d_blank_note", savedDebtId)
        assertEquals("Grab share", savedNote)
    }
}
