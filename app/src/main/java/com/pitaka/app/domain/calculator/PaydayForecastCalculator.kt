package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.BillOccurrenceItem
import com.pitaka.app.domain.model.BillOccurrenceStatus
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.DebtWithBalance
import com.pitaka.app.domain.model.PaydayForecast
import com.pitaka.app.domain.model.PlannedFlowDirection
import java.time.LocalDate
import java.time.YearMonth

object PaydayForecastCalculator {

    /**
     * Projects how much of the user's Everyday wallet balance remains after paying unpaid bills
     * and dated "I owe" utang due before the next payday.
     *
     * Never mutates wallet balances and never mixes future expected income into current balance.
     */
    fun compute(
        everydayBalanceCentavos: Long,
        bills: List<BillOccurrenceItem>,
        debts: List<DebtWithBalance>,
        todayEpochDay: Long,
    ): PaydayForecast {
        val nextPlannedIncome = bills
            .filter {
                it.occurrence.status == BillOccurrenceStatus.UNPAID &&
                    it.rule.direction == PlannedFlowDirection.INCOME &&
                    it.occurrence.dueEpochDay >= todayEpochDay
            }
            .minByOrNull { it.occurrence.dueEpochDay }

        val nextPaydayEpochDay = nextPlannedIncome?.occurrence?.dueEpochDay
            ?: fallbackNextSemiMonthlyPayday(LocalDate.ofEpochDay(todayEpochDay)).toEpochDay()
        val nextPaydayTitle = nextPlannedIncome?.rule?.title ?: "Payday"

        // Include overdue + items due strictly before payday (or on payday if unpaid expense)
        val billsDue = bills.filter {
            it.occurrence.status == BillOccurrenceStatus.UNPAID &&
                it.rule.direction == PlannedFlowDirection.EXPENSE &&
                it.occurrence.dueEpochDay <= nextPaydayEpochDay
        }
        val billsTotal = billsDue.sumOf { it.occurrence.expectedAmountCentavos }

        val debtsDue = debts.filter {
            it.debt.direction == DebtDirection.I_OWE &&
                it.remainingCentavos > 0L &&
                it.debt.dueEpochDay != null &&
                it.debt.dueEpochDay <= nextPaydayEpochDay
        }
        val debtsTotal = debtsDue.sumOf { it.remainingCentavos }

        val expectedIncomeTotal = bills
            .filter {
                it.occurrence.status == BillOccurrenceStatus.UNPAID &&
                    it.rule.direction == PlannedFlowDirection.INCOME &&
                    it.occurrence.dueEpochDay == nextPaydayEpochDay
            }
            .sumOf { it.occurrence.expectedAmountCentavos }

        return PaydayForecast(
            nextPaydayEpochDay = nextPaydayEpochDay,
            nextPaydayTitle = nextPaydayTitle,
            isFromPlannedIncome = nextPlannedIncome != null,
            everydayBalanceCentavos = everydayBalanceCentavos,
            billsDueBeforePaydayCentavos = billsTotal,
            iOweDueBeforePaydayCentavos = debtsTotal,
            expectedIncomeOnPaydayCentavos = expectedIncomeTotal,
            dueItemCount = billsDue.size + debtsDue.size,
        )
    }

    /**
     * Standard Philippine 15th / 30th (or month-end in Feb) semi-monthly payday fallback
     * when the user has not scheduled a planned income rule yet.
     */
    fun fallbackNextSemiMonthlyPayday(today: LocalDate): LocalDate {
        val ym = YearMonth.from(today)
        val fifteenth = ym.atDay(15)
        val thirtieth = ym.atDay(30.coerceAtMost(ym.lengthOfMonth()))
        return when {
            today.isBefore(fifteenth) -> fifteenth
            today.isBefore(thirtieth) -> thirtieth
            else -> ym.plusMonths(1).atDay(15)
        }
    }
}
