package com.pitaka.app.ui.widget

import com.pitaka.app.domain.model.SavingsGoal
import com.pitaka.app.domain.model.SavingsGoalProgress
import com.pitaka.app.domain.model.SavingsOverview
import com.pitaka.app.domain.model.SavingsWalletBreakdown
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.WalletKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class WidgetFormatTest {

    @Test
    fun compactPesoFormatsThresholdsCleanly() {
        assertEquals("₱450.00", WidgetFormat.compactPeso(45_000L))
        assertEquals("₱12.5k", WidgetFormat.compactPeso(1_250_000L))
        assertEquals("₱1.5M", WidgetFormat.compactPeso(150_000_000L))
        assertEquals("-₱10.0k", WidgetFormat.compactPeso(-1_000_000L))
    }

    @Test
    fun wholePesoOmitsZeroCentavosAndKeepsNonZeroCentavos() {
        assertEquals("₱2,140", WidgetFormat.wholePeso(214_000L))
        assertEquals("₱189.50", WidgetFormat.wholePeso(18_950L))
        assertEquals("-₱500", WidgetFormat.wholePeso(-50_000L))
    }

    @Test
    fun dueTagClassifiesOverdueTodayTomorrowAndFutureDays() {
        val today = 20_000L
        assertEquals(DueTag("Overdue", DueTagTone.OVERDUE), WidgetFormat.dueTag(today - 2, today))
        assertEquals(DueTag("Today", DueTagTone.OVERDUE), WidgetFormat.dueTag(today, today))
        assertEquals(DueTag("Tomorrow", DueTagTone.SOON), WidgetFormat.dueTag(today + 1, today))
        assertEquals(DueTag("In 5 days", DueTagTone.SOON), WidgetFormat.dueTag(today + 5, today))
    }

    @Test
    fun paydayHeadlineHandlesZeroOneAndManyDays() {
        assertEquals("Sweldo today", WidgetFormat.paydayHeadline(0L))
        assertEquals("1 day", WidgetFormat.paydayHeadline(1L))
        assertEquals("6 days", WidgetFormat.paydayHeadline(6L))
    }

    @Test
    fun budgetToneFollowsSemanticThresholds() {
        assertEquals(BudgetTone.CALM, WidgetFormat.budgetTone(0.65f))
        assertEquals(BudgetTone.WARNING, WidgetFormat.budgetTone(0.85f))
        assertEquals(BudgetTone.OVER, WidgetFormat.budgetTone(1.12f))
    }

    @Test
    fun topSavingsGoalPrefersClosestDeadlineWithTarget() {
        val wallet = Wallet(id = "w1", name = "Alkansya", kind = WalletKind.SAVINGS, openingBalanceCentavos = 0L)
        val farGoal = SavingsGoalProgress(
            goal = SavingsGoal("g1", "w1", "Travel", targetCentavos = 2_000_000L, deadlineEpochDay = 20_200L),
            allocatedCentavos = 1_500_000L,
        )
        val nearGoal = SavingsGoalProgress(
            goal = SavingsGoal("g2", "w1", "Tuition", targetCentavos = 1_000_000L, deadlineEpochDay = 20_050L),
            allocatedCentavos = 300_000L,
        )
        val overview = SavingsOverview(
            walletBreakdowns = listOf(
                SavingsWalletBreakdown(wallet = wallet, walletBalanceCentavos = 1_800_000L, goals = listOf(farGoal, nearGoal)),
            ),
        )
        assertEquals("Tuition", WidgetFormat.topSavingsGoal(overview)?.goal?.name)
        assertNull(WidgetFormat.topSavingsGoal(SavingsOverview()))
    }

    @Test
    fun dayInitialAndShortDateAreStable() {
        assertEquals("Dec 23", WidgetFormat.shortDate(LocalDate.of(2026, 12, 23)))
        assertEquals("W", WidgetFormat.dayInitial(LocalDate.of(2026, 12, 23)))
    }
}
