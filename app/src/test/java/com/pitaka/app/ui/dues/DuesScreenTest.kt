package com.pitaka.app.ui.dues

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pitaka.app.domain.model.BillOccurrence
import com.pitaka.app.domain.model.BillOccurrenceItem
import com.pitaka.app.domain.model.BillOccurrenceStatus
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.BillRule
import com.pitaka.app.domain.model.Debt
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.DebtStatus
import com.pitaka.app.domain.model.DebtWithBalance
import com.pitaka.app.domain.model.PersonUtangGroup
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.theme.PitakaTheme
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
}
