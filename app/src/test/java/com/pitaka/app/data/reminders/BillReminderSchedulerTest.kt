package com.pitaka.app.data.reminders

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class BillReminderSchedulerTest {

    @Test
    fun computeInitialDelayMillis_beforeTargetHour_schedulesSameDay() {
        val now = ZonedDateTime.of(2026, 12, 14, 6, 30, 0, 0, ZoneOffset.UTC)
        val delay = BillReminderScheduler.computeInitialDelayMillis(now, targetHour = 8)
        assertEquals(TimeUnit.MINUTES.toMillis(90), delay)
    }

    @Test
    fun computeInitialDelayMillis_atOrAfterTargetHour_schedulesTomorrow() {
        val now = ZonedDateTime.of(2026, 12, 14, 8, 0, 0, 0, ZoneOffset.UTC)
        val delay = BillReminderScheduler.computeInitialDelayMillis(now, targetHour = 8)
        assertEquals(TimeUnit.HOURS.toMillis(24), delay)

        val afternoon = ZonedDateTime.of(2026, 12, 14, 15, 0, 0, 0, ZoneOffset.UTC)
        val afternoonDelay = BillReminderScheduler.computeInitialDelayMillis(afternoon, targetHour = 8)
        assertEquals(TimeUnit.HOURS.toMillis(17), afternoonDelay)
    }

    @Test
    fun computeInitialDelayMillis_lessThanOneMinuteAway_clampsToMinimumOneMinute() {
        val now = ZonedDateTime.of(2026, 12, 14, 7, 59, 45, 0, ZoneOffset.UTC)
        val delay = BillReminderScheduler.computeInitialDelayMillis(now, targetHour = 8)
        assertEquals(TimeUnit.MINUTES.toMillis(1), delay)
    }
}
