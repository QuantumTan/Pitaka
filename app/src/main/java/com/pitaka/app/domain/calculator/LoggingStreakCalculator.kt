package com.pitaka.app.domain.calculator

enum class CheckInDayStatus {
    LOGGED,
    NO_SPEND,
    OPEN,
}

data class CheckInDaySlot(
    val epochDay: Long,
    val status: CheckInDayStatus,
    val isToday: Boolean,
)

data class LoggingStreakSummary(
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val activeDaysLast7: Int = 0,
    val loggedToday: Boolean = false,
    val markedNoSpendToday: Boolean = false,
    val last7Days: List<CheckInDaySlot> = emptyList(),
) {
    val checkedInToday: Boolean
        get() = loggedToday || markedNoSpendToday
}

object LoggingStreakCalculator {

    /**
     * Computes a gentle, non-shaming logging check-in summary from real transaction days
     * and optional user-marked no-spend days (never requiring fake ₱0 transactions).
     *
     * If today is not yet checked in, the streak counts backwards from yesterday so the user's
     * active streak isn't prematurely wiped out mid-day.
     */
    fun compute(
        loggedEpochDays: Set<Long>,
        noSpendEpochDays: Set<Long>,
        todayEpochDay: Long,
    ): LoggingStreakSummary {
        val validLoggedDays = loggedEpochDays.filterTo(HashSet()) { it <= todayEpochDay }
        val validNoSpendDays = noSpendEpochDays.filterTo(HashSet()) { it <= todayEpochDay }
        val checkedInDays = validLoggedDays + validNoSpendDays
        val loggedToday = todayEpochDay in validLoggedDays
        val markedNoSpendToday = todayEpochDay in validNoSpendDays

        var streak = 0
        var cursor = if (todayEpochDay in checkedInDays) todayEpochDay else todayEpochDay - 1L
        while (cursor in checkedInDays) {
            streak++
            cursor--
        }

        val bestStreak = computeBestStreak(checkedInDays).coerceAtLeast(streak)

        val last7Start = todayEpochDay - 6L
        val last7Days = (last7Start..todayEpochDay).map { day ->
            val status = when {
                day in validLoggedDays -> CheckInDayStatus.LOGGED
                day in validNoSpendDays -> CheckInDayStatus.NO_SPEND
                else -> CheckInDayStatus.OPEN
            }
            CheckInDaySlot(
                epochDay = day,
                status = status,
                isToday = day == todayEpochDay,
            )
        }
        val activeLast7 = last7Days.count { it.status != CheckInDayStatus.OPEN }

        return LoggingStreakSummary(
            currentStreakDays = streak,
            bestStreakDays = bestStreak,
            activeDaysLast7 = activeLast7,
            loggedToday = loggedToday,
            markedNoSpendToday = markedNoSpendToday,
            last7Days = last7Days,
        )
    }

    private fun computeBestStreak(checkedInDays: Set<Long>): Int {
        if (checkedInDays.isEmpty()) return 0
        val sorted = checkedInDays.sorted()
        var best = 1
        var run = 1
        for (i in 1 until sorted.size) {
            if (sorted[i] == sorted[i - 1] + 1L) {
                run++
                if (run > best) best = run
            } else {
                run = 1
            }
        }
        return best
    }
}
