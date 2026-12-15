package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.BillRecurrence
import java.time.LocalDate
import java.time.YearMonth

object BillRecurrenceCalculator {

    /**
     * Computes the next due date for a recurring bill after [currentDueDate],
     * clamping month-end anchor days (e.g., 30th or 31st -> Feb 28/29) without losing the anchor.
     * Returns null for ONE_TIME bills.
     */
    fun nextDueDate(
        currentDueDate: LocalDate,
        recurrence: BillRecurrence,
        dayOfMonth: Int? = null,
        secondDayOfMonth: Int? = null,
    ): LocalDate? = when (recurrence) {
        BillRecurrence.ONE_TIME -> null
        BillRecurrence.WEEKLY -> currentDueDate.plusWeeks(1)
        BillRecurrence.MONTHLY -> {
            val anchorDay = (dayOfMonth ?: currentDueDate.dayOfMonth).coerceIn(1, 31)
            val nextMonth = YearMonth.from(currentDueDate).plusMonths(1)
            nextMonth.atDay(anchorDay.coerceAtMost(nextMonth.lengthOfMonth()))
        }
        BillRecurrence.SEMI_MONTHLY -> {
            val d1 = (dayOfMonth ?: 15).coerceIn(1, 28)
            val d2 = (secondDayOfMonth ?: 30).coerceIn(d1 + 1, 31)
            val ym = YearMonth.from(currentDueDate)
            val firstInCurrent = ym.atDay(d1.coerceAtMost(ym.lengthOfMonth()))
            val secondInCurrent = ym.atDay(d2.coerceAtMost(ym.lengthOfMonth()))
            when {
                currentDueDate.isBefore(firstInCurrent) -> firstInCurrent
                currentDueDate.isBefore(secondInCurrent) -> secondInCurrent
                else -> {
                    val nextYm = ym.plusMonths(1)
                    nextYm.atDay(d1.coerceAtMost(nextYm.lengthOfMonth()))
                }
            }
        }
        BillRecurrence.YEARLY -> {
            val nextYear = currentDueDate.year + 1
            val ym = YearMonth.of(nextYear, currentDueDate.monthValue)
            val anchorDay = (dayOfMonth ?: currentDueDate.dayOfMonth).coerceIn(1, 31)
            ym.atDay(anchorDay.coerceAtMost(ym.lengthOfMonth()))
        }
    }
}
