package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.RoutineRule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

object RoutineScheduleCalculator {
    const val BIT_MONDAY: Int = 1 shl 0
    const val BIT_TUESDAY: Int = 1 shl 1
    const val BIT_WEDNESDAY: Int = 1 shl 2
    const val BIT_THURSDAY: Int = 1 shl 3
    const val BIT_FRIDAY: Int = 1 shl 4
    const val BIT_SATURDAY: Int = 1 shl 5
    const val BIT_SUNDAY: Int = 1 shl 6

    const val DAYS_WEEKDAYS: Int = BIT_MONDAY or BIT_TUESDAY or BIT_WEDNESDAY or BIT_THURSDAY or BIT_FRIDAY
    const val DAYS_MON_SAT: Int = DAYS_WEEKDAYS or BIT_SATURDAY
    const val DAYS_WEEKENDS: Int = BIT_SATURDAY or BIT_SUNDAY
    const val DAYS_EVERY_DAY: Int = DAYS_WEEKDAYS or DAYS_WEEKENDS
    const val VALID_MASK_MAX: Int = DAYS_EVERY_DAY

    const val DEFAULT_LOOKBACK_DAYS: Int = 7
    const val MAX_MINUTE_OF_DAY: Int = 23 * 60 + 59

    val ORDERED_DAYS: List<DayOfWeek> = listOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
        DayOfWeek.SATURDAY,
        DayOfWeek.SUNDAY,
    )

    fun bitFor(dayOfWeek: DayOfWeek): Int = 1 shl (dayOfWeek.value - 1)

    fun maskOf(vararg days: DayOfWeek): Int = days.fold(0) { acc, day -> acc or bitFor(day) }

    fun maskOf(days: Collection<DayOfWeek>): Int = days.fold(0) { acc, day -> acc or bitFor(day) }

    fun matchesDay(mask: Int, dayOfWeek: DayOfWeek): Boolean = (mask and bitFor(dayOfWeek)) != 0

    fun toggleDay(mask: Int, dayOfWeek: DayOfWeek): Int = mask xor bitFor(dayOfWeek)

    fun hasOverlap(maskA: Int, maskB: Int): Boolean = (maskA and maskB) != 0

    fun formatDaysSummary(mask: Int): String {
        val clean = mask and VALID_MASK_MAX
        return when (clean) {
            0 -> "No days"
            DAYS_EVERY_DAY -> "Every day"
            DAYS_WEEKDAYS -> "Weekdays"
            DAYS_MON_SAT -> "Mon–Sat"
            DAYS_WEEKENDS -> "Weekends"
            else -> ORDERED_DAYS
                .filter { matchesDay(clean, it) }
                .joinToString(", ") { shortDayName(it) }
        }
    }

    fun shortDayName(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Mon"
        DayOfWeek.TUESDAY -> "Tue"
        DayOfWeek.WEDNESDAY -> "Wed"
        DayOfWeek.THURSDAY -> "Thu"
        DayOfWeek.FRIDAY -> "Fri"
        DayOfWeek.SATURDAY -> "Sat"
        DayOfWeek.SUNDAY -> "Sun"
    }

    fun singleLetterDay(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "M"
        DayOfWeek.TUESDAY -> "T"
        DayOfWeek.WEDNESDAY -> "W"
        DayOfWeek.THURSDAY -> "T"
        DayOfWeek.FRIDAY -> "F"
        DayOfWeek.SATURDAY -> "S"
        DayOfWeek.SUNDAY -> "S"
    }

    fun formatTimeOfDay(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, MAX_MINUTE_OF_DAY)
        val hour24 = clamped / 60
        val minute = clamped % 60
        val period = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, minute, period)
    }

    fun expireBeforeEpochDay(
        todayEpochDay: Long,
        lookbackDays: Int = DEFAULT_LOOKBACK_DAYS,
    ): Long = todayEpochDay - lookbackDays.coerceAtLeast(0).toLong()

    /**
     * Computes all dates within the active catch-up window that should have a routine occurrence
     * materialized as of [nowDate] and [nowMinuteOfDay].
     *
     * Dates strictly before [RoutineRule.startEpochDay] are never backfilled.
     * Today is included only once [nowMinuteOfDay] reaches [RoutineRule.triggerMinuteOfDay].
     */
    fun dueOccurrenceDates(
        rule: RoutineRule,
        nowDate: LocalDate,
        nowMinuteOfDay: Int,
        lookbackDays: Int = DEFAULT_LOOKBACK_DAYS,
    ): List<LocalDate> {
        if (!rule.isActive) return emptyList()
        val mask = rule.daysOfWeekMask and VALID_MASK_MAX
        if (mask == 0) return emptyList()

        val todayEpochDay = nowDate.toEpochDay()
        val windowStart = maxOf(
            rule.startEpochDay,
            expireBeforeEpochDay(todayEpochDay, lookbackDays),
        )
        if (windowStart > todayEpochDay) return emptyList()

        val triggerMinute = rule.triggerMinuteOfDay.coerceIn(0, MAX_MINUTE_OF_DAY)
        val currentMinute = nowMinuteOfDay.coerceIn(0, MAX_MINUTE_OF_DAY)

        val dueDates = mutableListOf<LocalDate>()
        var day = windowStart
        while (day <= todayEpochDay) {
            val date = LocalDate.ofEpochDay(day)
            if (matchesDay(mask, date.dayOfWeek)) {
                if (day < todayEpochDay || currentMinute >= triggerMinute) {
                    dueDates.add(date)
                }
            }
            day++
        }
        return dueDates
    }

    /**
     * Finds the next future trigger date/time for display on the Routines screen.
     */
    fun nextScheduledTrigger(
        rule: RoutineRule,
        now: ZonedDateTime,
    ): ZonedDateTime? {
        if (!rule.isActive) return null
        val mask = rule.daysOfWeekMask and VALID_MASK_MAX
        if (mask == 0) return null

        val clampedMinute = rule.triggerMinuteOfDay.coerceIn(0, MAX_MINUTE_OF_DAY)
        val hour = clampedMinute / 60
        val minute = clampedMinute % 60
        val baseDate = maxOf(now.toLocalDate(), LocalDate.ofEpochDay(rule.startEpochDay))

        for (offset in 0L..7L) {
            val candidateDate = baseDate.plusDays(offset)
            if (!matchesDay(mask, candidateDate.dayOfWeek)) continue
            val candidate = candidateDate.atTime(hour, minute).atZone(now.zone)
            if (candidate.isAfter(now)) {
                return candidate
            }
        }
        return null
    }

    /**
     * Resolves the timestamp to record on the ledger when confirming a routine occurrence:
     * - Today's occurrence uses [nowMillis] so chronological ordering with today's logs is natural.
     * - Past missed occurrences use their scheduled date at [triggerMinuteOfDay] so daily charts
     *   and History stay accurate to the day the expense/income actually happened.
     */
    fun scheduledOccurredAtMillis(
        scheduledEpochDay: Long,
        triggerMinuteOfDay: Int,
        todayEpochDay: Long,
        nowMillis: Long,
        zoneId: ZoneId,
    ): Long {
        if (scheduledEpochDay == todayEpochDay) return nowMillis
        val clamped = triggerMinuteOfDay.coerceIn(0, MAX_MINUTE_OF_DAY)
        return LocalDate.ofEpochDay(scheduledEpochDay)
            .atTime(clamped / 60, clamped % 60)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
    }
}
