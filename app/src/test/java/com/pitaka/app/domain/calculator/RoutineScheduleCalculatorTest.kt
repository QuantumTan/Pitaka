package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime

class RoutineScheduleCalculatorTest {

    private fun sampleRule(
        daysMask: Int = RoutineScheduleCalculator.DAYS_WEEKDAYS,
        triggerMinuteOfDay: Int = 7 * 60,
        startEpochDay: Long = LocalDate.of(2026, 12, 1).toEpochDay(),
        isActive: Boolean = true,
    ): RoutineRule = RoutineRule(
        id = "r_fare",
        title = "Morning fare",
        direction = PlannedFlowDirection.EXPENSE,
        defaultAmountCentavos = 15_00L,
        categoryId = "cat_expense_fare",
        defaultWalletId = "wallet_cash",
        note = "Jeepney",
        daysOfWeekMask = daysMask,
        triggerMinuteOfDay = triggerMinuteOfDay,
        isActive = isActive,
        startEpochDay = startEpochDay,
        createdAtMillis = 1_700_000_000_000L,
    )

    @Test
    fun formatDaysSummary_formatsPresetsAndCustomDayMasks() {
        assertEquals("Every day", RoutineScheduleCalculator.formatDaysSummary(RoutineScheduleCalculator.DAYS_EVERY_DAY))
        assertEquals("Weekdays", RoutineScheduleCalculator.formatDaysSummary(RoutineScheduleCalculator.DAYS_WEEKDAYS))
        assertEquals("Mon–Sat", RoutineScheduleCalculator.formatDaysSummary(RoutineScheduleCalculator.DAYS_MON_SAT))
        assertEquals("Weekends", RoutineScheduleCalculator.formatDaysSummary(RoutineScheduleCalculator.DAYS_WEEKENDS))
        val mwf = RoutineScheduleCalculator.maskOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
        assertEquals("Mon, Wed, Fri", RoutineScheduleCalculator.formatDaysSummary(mwf))
    }

    @Test
    fun formatTimeOfDay_formatsMidnightNoonAndAfternoons() {
        assertEquals("12:00 AM", RoutineScheduleCalculator.formatTimeOfDay(0))
        assertEquals("7:30 AM", RoutineScheduleCalculator.formatTimeOfDay(7 * 60 + 30))
        assertEquals("12:00 PM", RoutineScheduleCalculator.formatTimeOfDay(12 * 60))
        assertEquals("5:45 PM", RoutineScheduleCalculator.formatTimeOfDay(17 * 60 + 45))
    }

    @Test
    fun dueOccurrenceDates_respectsTriggerTimeTodayAndStartEpochDayBoundary() {
        // 2026-12-16 is Wednesday
        val wednesday = LocalDate.of(2026, 12, 16)
        val rule = sampleRule(
            daysMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
            triggerMinuteOfDay = 7 * 60 + 30,
            startEpochDay = LocalDate.of(2026, 12, 14).toEpochDay(), // Monday
        )

        // Before 7:30 AM on Wednesday -> Mon & Tue only
        val beforeTrigger = RoutineScheduleCalculator.dueOccurrenceDates(
            rule = rule,
            nowDate = wednesday,
            nowMinuteOfDay = 7 * 60 + 29,
        )
        assertEquals(
            listOf(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 15)),
            beforeTrigger,
        )

        // At 7:30 AM on Wednesday -> Mon, Tue, Wed
        val atTrigger = RoutineScheduleCalculator.dueOccurrenceDates(
            rule = rule,
            nowDate = wednesday,
            nowMinuteOfDay = 7 * 60 + 30,
        )
        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 15),
                LocalDate.of(2026, 12, 16),
            ),
            atTrigger,
        )
    }

    @Test
    fun dueOccurrenceDates_capsLookbackAtSevenDaysAndSkipsWeekends() {
        // 2026-12-17 is Thursday; 7-day lookback starts 2026-12-10 (Thursday)
        val thursday = LocalDate.of(2026, 12, 17)
        val rule = sampleRule(
            daysMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
            triggerMinuteOfDay = 7 * 60,
            startEpochDay = LocalDate.of(2026, 11, 1).toEpochDay(),
        )

        val due = RoutineScheduleCalculator.dueOccurrenceDates(
            rule = rule,
            nowDate = thursday,
            nowMinuteOfDay = 8 * 60,
            lookbackDays = 7,
        )
        // Expected weekdays in [Dec 10..Dec 17]: Dec 10 (Thu), 11 (Fri), 14 (Mon), 15 (Tue), 16 (Wed), 17 (Thu)
        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 11),
                LocalDate.of(2026, 12, 14),
                LocalDate.of(2026, 12, 15),
                LocalDate.of(2026, 12, 16),
                LocalDate.of(2026, 12, 17),
            ),
            due,
        )
        assertFalse(due.any { it.dayOfWeek == DayOfWeek.SATURDAY || it.dayOfWeek == DayOfWeek.SUNDAY })
    }

    @Test
    fun pausedRuleProducesNoDueDatesOrNextTrigger() {
        val paused = sampleRule(isActive = false)
        assertTrue(
            RoutineScheduleCalculator.dueOccurrenceDates(
                rule = paused,
                nowDate = LocalDate.of(2026, 12, 17),
                nowMinuteOfDay = 9 * 60,
            ).isEmpty(),
        )
        assertNull(
            RoutineScheduleCalculator.nextScheduledTrigger(
                rule = paused,
                now = ZonedDateTime.of(2026, 12, 17, 6, 0, 0, 0, ZoneOffset.UTC),
            ),
        )
    }

    @Test
    fun nextScheduledTrigger_skipsWeekendForWeekdayRoutine() {
        val rule = sampleRule(
            daysMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
            triggerMinuteOfDay = 7 * 60,
        )
        // Friday 2026-12-18 at 8:00 AM -> next is Monday 2026-12-21 at 7:00 AM
        val next = RoutineScheduleCalculator.nextScheduledTrigger(
            rule = rule,
            now = ZonedDateTime.of(2026, 12, 18, 8, 0, 0, 0, ZoneOffset.UTC),
        )
        assertNotNull(next)
        assertEquals(LocalDate.of(2026, 12, 21), next!!.toLocalDate())
        assertEquals(7, next.hour)
        assertEquals(0, next.minute)
    }
}
