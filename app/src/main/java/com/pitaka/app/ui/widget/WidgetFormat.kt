package com.pitaka.app.ui.widget

import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.SavingsGoalProgress
import com.pitaka.app.domain.model.SavingsOverview
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class DueTagTone {
    OVERDUE,
    SOON,
}

data class DueTag(
    val label: String,
    val tone: DueTagTone,
)

enum class BudgetTone {
    CALM,
    WARNING,
    OVER,
}

object WidgetFormat {
    private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

    fun shortDate(date: LocalDate): String = date.format(shortDateFormatter)

    fun compactPeso(centavos: Long): String {
        val negative = centavos < 0L
        val absPesos = abs(centavos) / 100.0
        val prefix = if (negative) "-₱" else "₱"
        return when {
            absPesos >= 1_000_000.0 -> String.format(Locale.US, "%s%.1fM", prefix, absPesos / 1_000_000.0)
            absPesos >= 10_000.0 -> String.format(Locale.US, "%s%.1fk", prefix, absPesos / 1_000.0)
            else -> Money.formatPhp(centavos)
        }
    }

    fun wholePeso(centavos: Long): String {
        val negative = centavos < 0L
        val absCentavos = if (negative) -centavos else centavos
        if (absCentavos % 100L == 0L) {
            val pesos = absCentavos / 100L
            val formatted = String.format(Locale.US, "%,d", pesos)
            return if (negative) "-₱$formatted" else "₱$formatted"
        }
        return Money.formatPhp(centavos)
    }

    fun dueTag(dueEpochDay: Long, todayEpochDay: Long): DueTag {
        val delta = dueEpochDay - todayEpochDay
        return when {
            delta < 0L -> DueTag("Overdue", DueTagTone.OVERDUE)
            delta == 0L -> DueTag("Today", DueTagTone.OVERDUE)
            delta == 1L -> DueTag("Tomorrow", DueTagTone.SOON)
            else -> DueTag("In $delta days", DueTagTone.SOON)
        }
    }

    fun paydayHeadline(daysUntil: Long): String = when {
        daysUntil <= 0L -> "Sweldo today"
        daysUntil == 1L -> "1 day"
        else -> "$daysUntil days"
    }

    fun budgetTone(fraction: Float): BudgetTone = when {
        fraction > 1f -> BudgetTone.OVER
        fraction >= 0.8f -> BudgetTone.WARNING
        else -> BudgetTone.CALM
    }

    fun percentText(fraction: Float): String {
        val pct = (fraction.coerceAtLeast(0f) * 100f).roundToInt()
        return "$pct%"
    }

    fun dayInitial(date: LocalDate): String = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "M"
        DayOfWeek.TUESDAY -> "T"
        DayOfWeek.WEDNESDAY -> "W"
        DayOfWeek.THURSDAY -> "T"
        DayOfWeek.FRIDAY -> "F"
        DayOfWeek.SATURDAY -> "S"
        DayOfWeek.SUNDAY -> "S"
    }

    fun topSavingsGoal(overview: SavingsOverview): SavingsGoalProgress? {
        val goals = overview.walletBreakdowns.flatMap { it.goals }.filter { !it.goal.isArchived }
        if (goals.isEmpty()) return null
        val withDeadline = goals.filter { it.goal.targetCentavos != null && it.goal.deadlineEpochDay != null }
        if (withDeadline.isNotEmpty()) {
            return withDeadline.minByOrNull { it.goal.deadlineEpochDay!! }
        }
        val withTarget = goals.filter { it.goal.targetCentavos != null }
        if (withTarget.isNotEmpty()) {
            return withTarget.maxByOrNull { it.progressFraction ?: 0f }
        }
        return goals.maxByOrNull { it.allocatedCentavos }
    }
}
