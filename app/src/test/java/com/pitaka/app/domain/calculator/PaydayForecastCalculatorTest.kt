package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.BillOccurrence
import com.pitaka.app.domain.model.BillOccurrenceItem
import com.pitaka.app.domain.model.BillOccurrenceStatus
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.BillRule
import com.pitaka.app.domain.model.Debt
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.DebtStatus
import com.pitaka.app.domain.model.DebtWithBalance
import com.pitaka.app.domain.model.PlannedFlowDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PaydayForecastCalculatorTest {

    @Test
    fun usesPlannedIncomeAsPaydayAndSubtractsDueBillsAndIOweUtang() {
        val today = LocalDate.of(2026, 12, 16).toEpochDay()
        val payday = LocalDate.of(2026, 12, 30).toEpochDay()
        val billDue = LocalDate.of(2026, 12, 20).toEpochDay()
        val debtDue = LocalDate.of(2026, 12, 22).toEpochDay()

        val bills = listOf(
            BillOccurrenceItem(
                occurrence = BillOccurrence("occ_bill", "r_bill", billDue, 210_000L, BillOccurrenceStatus.UNPAID, null, null),
                rule = BillRule("r_bill", "Meralco", 210_000L, "c_bills", null, BillRecurrence.MONTHLY, 20, null, 2, true, PlannedFlowDirection.EXPENSE),
                categoryName = "Bills & utilities",
            ),
            BillOccurrenceItem(
                occurrence = BillOccurrence("occ_inc", "r_inc", payday, 1_500_000L, BillOccurrenceStatus.UNPAID, null, null),
                rule = BillRule("r_inc", "Sweldo", 1_500_000L, "c_salary", null, BillRecurrence.SEMI_MONTHLY, 15, 30, 1, true, PlannedFlowDirection.INCOME),
                categoryName = "Salary",
            ),
        )
        val debts = listOf(
            DebtWithBalance(
                debt = Debt("d1", "p1", DebtDirection.I_OWE, 80_000L, debtDue, null, "Lunch", DebtStatus.OPEN, 0L),
                personName = "Maya",
                paidCentavos = 0L,
            ),
        )

        val forecast = PaydayForecastCalculator.compute(
            everydayBalanceCentavos = 1_125_000L,
            bills = bills,
            debts = debts,
            todayEpochDay = today,
        )

        assertTrue(forecast.isFromPlannedIncome)
        assertEquals(payday, forecast.nextPaydayEpochDay)
        assertEquals("Sweldo", forecast.nextPaydayTitle)
        assertEquals(210_000L, forecast.billsDueBeforePaydayCentavos)
        assertEquals(80_000L, forecast.iOweDueBeforePaydayCentavos)
        assertEquals(835_000L, forecast.projectedLeftBeforePaydayCentavos)
        assertEquals(1_500_000L, forecast.expectedIncomeOnPaydayCentavos)
        assertEquals(2, forecast.dueItemCount)
    }

    @Test
    fun fallsBackToSemiMonthly15And30Payday() {
        assertEquals(
            LocalDate.of(2026, 12, 30),
            PaydayForecastCalculator.fallbackNextSemiMonthlyPayday(LocalDate.of(2026, 12, 16)),
        )
        assertEquals(
            LocalDate.of(2026, 2, 28),
            PaydayForecastCalculator.fallbackNextSemiMonthlyPayday(LocalDate.of(2026, 2, 20)),
        )
    }
}
