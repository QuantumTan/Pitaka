package com.pitaka.app.domain.model

enum class ReminderKind {
    BILLS,
    UTANG,
    DAILY_NUDGE,
    WEEKLY_RECAP,
    SAVINGS_DEADLINE,
    CHALLENGE_JAR,
}

data class ReminderPreferences(
    val billRemindersEnabled: Boolean = true,
    val billReminderHour: Int = 8,
    val utangRemindersEnabled: Boolean = true,
    val utangReminderHour: Int = 9,
    val dailyNudgeEnabled: Boolean = false,
    val dailyNudgeHour: Int = 20,
    val weeklyRecapEnabled: Boolean = true,
    val weeklyRecapHour: Int = 18,
    val savingsRemindersEnabled: Boolean = true,
    val savingsReminderHour: Int = 9,
    val challengeRemindersEnabled: Boolean = true,
    val challengeReminderHour: Int = 19,
) {
    val anyEnabled: Boolean
        get() = billRemindersEnabled ||
            utangRemindersEnabled ||
            dailyNudgeEnabled ||
            weeklyRecapEnabled ||
            savingsRemindersEnabled ||
            challengeRemindersEnabled
}

data class WeeklySpendingSnapshot(
    val expenseCentavos: Long,
    val incomeCentavos: Long,
    val expenseCount: Int,
    val totalCount: Int,
    val topCategories: List<CategorySpend>,
)

data class ReminderCheckResult(
    val permissionMissing: Boolean,
    val postedKinds: List<ReminderKind>,
)
