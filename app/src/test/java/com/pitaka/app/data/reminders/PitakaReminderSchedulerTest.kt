package com.pitaka.app.data.reminders

import androidx.work.ListenableWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class PitakaReminderSchedulerTest {

    @Test
    fun computeWeeklyInitialDelayMillis_midWeek_schedulesUpcomingSunday() {
        // 2026-12-16 is Wednesday -> next Sunday is 2026-12-20 (4 days ahead)
        val wednesday = ZonedDateTime.of(2026, 12, 16, 18, 0, 0, 0, ZoneOffset.UTC)
        val delay = PitakaReminderScheduler.computeWeeklyInitialDelayMillis(
            now = wednesday,
            targetDay = DayOfWeek.SUNDAY,
            targetHour = 18,
        )
        assertEquals(TimeUnit.DAYS.toMillis(4), delay)
    }

    @Test
    fun computeWeeklyInitialDelayMillis_saturday_schedulesNextDaySunday() {
        // 2026-12-19 is Saturday 12:00 -> Sunday 18:00 is 30 hours away
        val saturday = ZonedDateTime.of(2026, 12, 19, 12, 0, 0, 0, ZoneOffset.UTC)
        val delay = PitakaReminderScheduler.computeWeeklyInitialDelayMillis(
            now = saturday,
            targetDay = DayOfWeek.SUNDAY,
            targetHour = 18,
        )
        assertEquals(TimeUnit.HOURS.toMillis(30), delay)
    }

    @Test
    fun computeWeeklyInitialDelayMillis_sundayBeforeTargetHour_schedulesSameDay() {
        // 2026-12-20 is Sunday 15:30 -> Sunday 18:00 is 150 minutes away
        val sundayAfternoon = ZonedDateTime.of(2026, 12, 20, 15, 30, 0, 0, ZoneOffset.UTC)
        val delay = PitakaReminderScheduler.computeWeeklyInitialDelayMillis(
            now = sundayAfternoon,
            targetDay = DayOfWeek.SUNDAY,
            targetHour = 18,
        )
        assertEquals(TimeUnit.MINUTES.toMillis(150), delay)
    }

    @Test
    fun computeWeeklyInitialDelayMillis_sundayAtOrAfterTargetHour_schedulesNextWeek() {
        val sundayAtHour = ZonedDateTime.of(2026, 12, 20, 18, 0, 0, 0, ZoneOffset.UTC)
        assertEquals(
            TimeUnit.DAYS.toMillis(7),
            PitakaReminderScheduler.computeWeeklyInitialDelayMillis(
                now = sundayAtHour,
                targetDay = DayOfWeek.SUNDAY,
                targetHour = 18,
            ),
        )

        val sundayAfterHour = ZonedDateTime.of(2026, 12, 20, 20, 0, 0, 0, ZoneOffset.UTC)
        assertEquals(
            TimeUnit.DAYS.toMillis(7) - TimeUnit.HOURS.toMillis(2),
            PitakaReminderScheduler.computeWeeklyInitialDelayMillis(
                now = sundayAfterHour,
                targetDay = DayOfWeek.SUNDAY,
                targetHour = 18,
            ),
        )
    }

    @Test
    fun computeWeeklyInitialDelayMillis_lessThanOneMinuteAway_clampsToMinimumOneMinute() {
        val sundayAlmost = ZonedDateTime.of(2026, 12, 20, 17, 59, 45, 0, ZoneOffset.UTC)
        val delay = PitakaReminderScheduler.computeWeeklyInitialDelayMillis(
            now = sundayAlmost,
            targetDay = DayOfWeek.SUNDAY,
            targetHour = 18,
        )
        assertEquals(TimeUnit.MINUTES.toMillis(1), delay)
    }

    @Test
    fun runReminderWork_retriesTransientErrorsUpToMaxAttemptsThenFailsAndRethrowsCancellation() = runTest {
        assertEquals(
            ListenableWorker.Result.success(),
            PitakaReminderScheduler.runReminderWork(runAttemptCount = 0) { },
        )
        assertEquals(
            ListenableWorker.Result.retry(),
            PitakaReminderScheduler.runReminderWork(runAttemptCount = 0) {
                throw IllegalStateException("Transient SQLite busy")
            },
        )
        assertEquals(
            ListenableWorker.Result.retry(),
            PitakaReminderScheduler.runReminderWork(runAttemptCount = 2) {
                throw IllegalStateException("Transient SQLite busy")
            },
        )
        assertEquals(
            ListenableWorker.Result.failure(),
            PitakaReminderScheduler.runReminderWork(runAttemptCount = 3) {
                throw IllegalStateException("Persistent error")
            },
        )
        assertThrows(CancellationException::class.java) {
            kotlinx.coroutines.runBlocking {
                PitakaReminderScheduler.runReminderWork(runAttemptCount = 0) {
                    throw CancellationException("Worker cancelled")
                }
            }
        }
    }
}
