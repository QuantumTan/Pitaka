package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.BillRecurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class BillRecurrenceCalculatorTest {

    @Test
    fun oneTimeReturnsNull() {
        val next = BillRecurrenceCalculator.nextDueDate(
            currentDueDate = LocalDate.of(2026, 3, 15),
            recurrence = BillRecurrence.ONE_TIME,
        )
        assertNull(next)
    }

    @Test
    fun weeklyAddsSevenDays() {
        val next = BillRecurrenceCalculator.nextDueDate(
            currentDueDate = LocalDate.of(2026, 3, 15),
            recurrence = BillRecurrence.WEEKLY,
        )
        assertEquals(LocalDate.of(2026, 3, 22), next)
    }

    @Test
    fun monthlyClampsMonthEndAndPreservesAnchorDay() {
        val jan31 = LocalDate.of(2026, 1, 31)
        val feb = BillRecurrenceCalculator.nextDueDate(
            currentDueDate = jan31,
            recurrence = BillRecurrence.MONTHLY,
            dayOfMonth = 31,
        )
        assertEquals(LocalDate.of(2026, 2, 28), feb)

        val mar = BillRecurrenceCalculator.nextDueDate(
            currentDueDate = feb!!,
            recurrence = BillRecurrence.MONTHLY,
            dayOfMonth = 31,
        )
        assertEquals(LocalDate.of(2026, 3, 31), mar)

        // Leap year February clamps to 29th
        val leapFeb = BillRecurrenceCalculator.nextDueDate(
            currentDueDate = LocalDate.of(2028, 1, 31),
            recurrence = BillRecurrence.MONTHLY,
            dayOfMonth = 31,
        )
        assertEquals(LocalDate.of(2028, 2, 29), leapFeb)
    }

    @Test
    fun semiMonthlyAlternates15thAnd30thWithFebClamp() {
        val feb15 = LocalDate.of(2026, 2, 15)
        val febEnd = BillRecurrenceCalculator.nextDueDate(
            currentDueDate = feb15,
            recurrence = BillRecurrence.SEMI_MONTHLY,
            dayOfMonth = 15,
            secondDayOfMonth = 30,
        )
        assertEquals(LocalDate.of(2026, 2, 28), febEnd)

        val mar15 = BillRecurrenceCalculator.nextDueDate(
            currentDueDate = febEnd!!,
            recurrence = BillRecurrence.SEMI_MONTHLY,
            dayOfMonth = 15,
            secondDayOfMonth = 30,
        )
        assertEquals(LocalDate.of(2026, 3, 15), mar15)

        val mar30 = BillRecurrenceCalculator.nextDueDate(
            currentDueDate = mar15!!,
            recurrence = BillRecurrence.SEMI_MONTHLY,
            dayOfMonth = 15,
            secondDayOfMonth = 30,
        )
        assertEquals(LocalDate.of(2026, 3, 30), mar30)
    }

    @Test
    fun yearlyClampsLeapDayToFeb28InNonLeapYear() {
        val next = BillRecurrenceCalculator.nextDueDate(
            currentDueDate = LocalDate.of(2028, 2, 29),
            recurrence = BillRecurrence.YEARLY,
            dayOfMonth = 29,
        )
        assertEquals(LocalDate.of(2029, 2, 28), next)
    }
}
