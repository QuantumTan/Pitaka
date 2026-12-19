package com.pitaka.app.domain.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoggingStreakCalculatorTest {

    @Test
    fun countsConsecutiveDaysIncludingToday() {
        val today = 20_000L
        val summary = LoggingStreakCalculator.compute(
            loggedEpochDays = setOf(today - 2, today - 1, today),
            noSpendEpochDays = emptySet(),
            todayEpochDay = today,
        )
        assertEquals(3, summary.currentStreakDays)
        assertEquals(3, summary.activeDaysLast7)
        assertTrue(summary.loggedToday)
        assertFalse(summary.markedNoSpendToday)
        assertTrue(summary.checkedInToday)
    }

    @Test
    fun preservesYesterdayStreakBeforeTodayIsLogged() {
        val today = 20_000L
        val summary = LoggingStreakCalculator.compute(
            loggedEpochDays = setOf(today - 3, today - 2, today - 1),
            noSpendEpochDays = emptySet(),
            todayEpochDay = today,
        )
        assertEquals(3, summary.currentStreakDays)
        assertEquals(3, summary.activeDaysLast7)
        assertFalse(summary.loggedToday)
        assertFalse(summary.checkedInToday)
    }

    @Test
    fun noSpendCheckInCountsWithoutTransactions() {
        val today = 20_000L
        val summary = LoggingStreakCalculator.compute(
            loggedEpochDays = setOf(today - 2, today - 1),
            noSpendEpochDays = setOf(today),
            todayEpochDay = today,
        )
        assertEquals(3, summary.currentStreakDays)
        assertEquals(3, summary.activeDaysLast7)
        assertFalse(summary.loggedToday)
        assertTrue(summary.markedNoSpendToday)
        assertTrue(summary.checkedInToday)
    }

    @Test
    fun resetsStreakAfterGapButStillCountsLast7Days() {
        val today = 20_000L
        val summary = LoggingStreakCalculator.compute(
            loggedEpochDays = setOf(today - 5, today - 4, today - 2),
            noSpendEpochDays = emptySet(),
            todayEpochDay = today,
        )
        assertEquals(0, summary.currentStreakDays)
        assertEquals(2, summary.bestStreakDays)
        assertEquals(3, summary.activeDaysLast7)
    }

    @Test
    fun computesBestStreakAcrossLongerHistoricalRun() {
        val today = 20_000L
        val summary = LoggingStreakCalculator.compute(
            loggedEpochDays = setOf(today - 20, today - 19, today - 18, today - 17, today - 16, today),
            noSpendEpochDays = setOf(today - 15),
            todayEpochDay = today,
        )
        assertEquals(1, summary.currentStreakDays)
        assertEquals(6, summary.bestStreakDays)
        assertEquals(1, summary.activeDaysLast7)
    }

    @Test
    fun buildsLast7DaysPunchcardWithLoggedPrecedenceOverNoSpend() {
        val today = 20_000L
        val summary = LoggingStreakCalculator.compute(
            loggedEpochDays = setOf(today - 6, today - 1, today),
            noSpendEpochDays = setOf(today - 3, today),
            todayEpochDay = today,
        )
        assertEquals(7, summary.last7Days.size)
        assertEquals(today - 6, summary.last7Days.first().epochDay)
        assertEquals(today, summary.last7Days.last().epochDay)
        assertTrue(summary.last7Days.last().isToday)
        assertFalse(summary.last7Days.first().isToday)

        val statuses = summary.last7Days.map { it.status }
        assertEquals(
            listOf(
                CheckInDayStatus.LOGGED,
                CheckInDayStatus.OPEN,
                CheckInDayStatus.OPEN,
                CheckInDayStatus.NO_SPEND,
                CheckInDayStatus.OPEN,
                CheckInDayStatus.LOGGED,
                CheckInDayStatus.LOGGED,
            ),
            statuses,
        )
    }

    @Test
    fun ignoresFutureDatedLoggedAndNoSpendDays() {
        val today = 20_000L
        val summary = LoggingStreakCalculator.compute(
            loggedEpochDays = setOf(today - 1, today, today + 1, today + 2, today + 3, today + 4),
            noSpendEpochDays = setOf(today + 5, today + 6),
            todayEpochDay = today,
        )
        assertEquals(2, summary.currentStreakDays)
        assertEquals(2, summary.bestStreakDays)
        assertEquals(2, summary.activeDaysLast7)
        assertTrue(summary.loggedToday)
    }

    @Test
    fun suspendRunCatching_rethrowsCancellationExceptionAndWrapsOtherErrors() {
        val failure = suspendRunCatching<Int> { throw IllegalStateException("boom") }
        assertTrue(failure.isFailure)
        assertEquals("boom", failure.exceptionOrNull()?.message)

        var rethrown = false
        try {
            suspendRunCatching<Int> { throw kotlin.coroutines.cancellation.CancellationException("cancelled") }
        } catch (_: kotlin.coroutines.cancellation.CancellationException) {
            rethrown = true
        }
        assertTrue(rethrown)
    }
}
