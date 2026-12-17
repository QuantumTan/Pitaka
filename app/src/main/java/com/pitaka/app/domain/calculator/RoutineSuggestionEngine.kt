package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineDraft
import com.pitaka.app.domain.model.RoutineRule
import com.pitaka.app.domain.model.RoutineSuggestion
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.TransactionRecord
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object RoutineSuggestionEngine {
    const val LOOKBACK_DAYS: Long = 45L
    const val RECENCY_CUTOFF_DAYS: Long = 21L
    const val MIN_DISTINCT_DAYS: Int = 3
    const val MAX_SUGGESTIONS: Int = 5

    private data class CandidateEntry(
        val record: TransactionRecord,
        val direction: PlannedFlowDirection,
        val categoryId: String,
        val normalizedNote: String,
        val epochDay: Long,
        val dayOfWeek: DayOfWeek,
        val minuteOfDay: Int,
    )

    /**
     * Detects repeating everyday spending and income patterns from real transaction history.
     * Excludes transfers, bill payments, debt payments, already-configured routines, and
     * signatures the user has explicitly dismissed.
     */
    fun detect(
        transactions: List<TransactionRecord>,
        existingRules: List<RoutineRule>,
        categories: List<Category>,
        wallets: List<WalletWithBalance>,
        dismissedSignatures: Set<String>,
        todayEpochDay: Long,
        zoneId: ZoneId,
        maxSuggestions: Int = MAX_SUGGESTIONS,
    ): List<RoutineSuggestion> {
        val windowStartDay = todayEpochDay - LOOKBACK_DAYS
        val recencyCutoffDay = todayEpochDay - RECENCY_CUTOFF_DAYS
        val categoryById = categories.associateBy { it.id }
        val activeWalletsById = wallets
            .filter { !it.wallet.isArchived }
            .associateBy { it.wallet.id }

        val entries = transactions.mapNotNull { record ->
            if (record.transferGroupId != null || record.billOccurrenceId != null || record.debtPaymentId != null) {
                return@mapNotNull null
            }
            val direction = when (record.type) {
                TransactionType.EXPENSE -> PlannedFlowDirection.EXPENSE
                TransactionType.INCOME -> PlannedFlowDirection.INCOME
                else -> return@mapNotNull null
            }
            val categoryId = record.categoryId ?: return@mapNotNull null
            if (categoryId !in categoryById) return@mapNotNull null
            if (record.amountCentavos <= 0L) return@mapNotNull null

            val zoned = Instant.ofEpochMilli(record.occurredAtMillis).atZone(zoneId)
            val epochDay = zoned.toLocalDate().toEpochDay()
            if (epochDay < windowStartDay || epochDay > todayEpochDay) return@mapNotNull null

            CandidateEntry(
                record = record,
                direction = direction,
                categoryId = categoryId,
                normalizedNote = normalizeText(record.note),
                epochDay = epochDay,
                dayOfWeek = zoned.dayOfWeek,
                minuteOfDay = zoned.hour * 60 + zoned.minute,
            )
        }

        if (entries.isEmpty()) return emptyList()

        // Primary clusters: group by (direction, category, note) when noted, or (direction, category, amount bucket) when blank
        val primaryClusters = entries.groupBy { entry ->
            if (entry.normalizedNote.isNotEmpty()) {
                "${entry.direction.name}|${entry.categoryId}|note:${entry.normalizedNote}"
            } else {
                "${entry.direction.name}|${entry.categoryId}|amt:${bucketAmountCentavos(entry.record.amountCentavos)}"
            }
        }

        val suggestions = mutableListOf<RoutineSuggestion>()
        val coveredCategoryDirections = mutableSetOf<Pair<PlannedFlowDirection, String>>()
        val dismissedEntryIds = mutableSetOf<String>()

        for ((signature, cluster) in primaryClusters) {
            if (signature in dismissedSignatures) {
                cluster.forEach { dismissedEntryIds.add(it.record.id) }
                continue
            }
            val suggestion = evaluateCluster(
                signature = signature,
                cluster = cluster,
                existingRules = existingRules,
                categoryById = categoryById,
                activeWalletsById = activeWalletsById,
                dismissedSignatures = dismissedSignatures,
                todayEpochDay = todayEpochDay,
                recencyCutoffDay = recencyCutoffDay,
                useCategoryTitleFallback = false,
            )
            if (suggestion != null) {
                suggestions.add(suggestion)
                coveredCategoryDirections.add(suggestion.direction to suggestion.categoryId)
            }
        }

        // Secondary fallback: if a category had consistent repeated amounts across slightly varying notes
        // (e.g., "jeep", "jeepney", "") without producing a primary suggestion, detect it at category level.
        // Exclude entries belonging to already-dismissed primary clusters so dismissed habits stay dismissed.
        val fallbackClusters = entries
            .filter { it.record.id !in dismissedEntryIds }
            .groupBy { entry -> entry.direction to entry.categoryId }
        for ((key, cluster) in fallbackClusters) {
            if (key in coveredCategoryDirections) continue
            val (direction, categoryId) = key
            val medianBucket = bucketAmountCentavos(medianOf(cluster.map { it.record.amountCentavos }))
            val signature = "${direction.name}|$categoryId|cat_amt:$medianBucket"
            val suggestion = evaluateCluster(
                signature = signature,
                cluster = cluster,
                existingRules = existingRules,
                categoryById = categoryById,
                activeWalletsById = activeWalletsById,
                dismissedSignatures = dismissedSignatures,
                todayEpochDay = todayEpochDay,
                recencyCutoffDay = recencyCutoffDay,
                useCategoryTitleFallback = true,
            )
            if (suggestion != null) {
                suggestions.add(suggestion)
            }
        }

        return suggestions
            .sortedWith(
                compareByDescending<RoutineSuggestion> { it.confidenceScore }
                    .thenByDescending { it.matchedDaysCount }
                    .thenBy { it.title.lowercase(Locale.US) },
            )
            .take(maxSuggestions.coerceAtLeast(1))
    }

    private fun evaluateCluster(
        signature: String,
        cluster: List<CandidateEntry>,
        existingRules: List<RoutineRule>,
        categoryById: Map<String, Category>,
        activeWalletsById: Map<String, WalletWithBalance>,
        dismissedSignatures: Set<String>,
        todayEpochDay: Long,
        recencyCutoffDay: Long,
        useCategoryTitleFallback: Boolean,
    ): RoutineSuggestion? {
        if (signature in dismissedSignatures) return null

        val distinctDays = cluster.map { it.epochDay }.distinct()
        if (distinctDays.size < MIN_DISTINCT_DAYS) return null

        val latestDay = distinctDays.max()
        if (latestDay < recencyCutoffDay) return null

        val amounts = cluster.map { it.record.amountCentavos }
        val medianAmount = medianOf(amounts)
        if (medianAmount <= 0L) return null

        val consistentCount = amounts.count { amount ->
            abs(amount - medianAmount).toDouble() / medianAmount.toDouble() <= 0.35
        }
        val amountConsistency = consistentCount.toFloat() / amounts.size.toFloat()
        if (amountConsistency < 0.60f) return null

        val suggestedAmount = inferAmountCentavos(amounts, medianAmount)
        val inferredMask = inferDaysOfWeekMask(cluster)
        val inferredMinute = inferTriggerMinuteOfDay(cluster)

        val sample = cluster.first()
        val category = categoryById[sample.categoryId] ?: return null
        val title = inferTitle(
            cluster = cluster,
            categoryName = category.name,
            useCategoryTitleFallback = useCategoryTitleFallback,
        )

        if (isCoveredByExistingRule(
                existingRules = existingRules,
                direction = sample.direction,
                categoryId = sample.categoryId,
                title = title,
                suggestedAmountCentavos = suggestedAmount,
                suggestedMask = inferredMask,
            )
        ) {
            return null
        }

        val modeWalletId = cluster
            .map { it.record.walletId }
            .filter { it in activeWalletsById }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
        val walletName = modeWalletId?.let { activeWalletsById[it]?.wallet?.name }

        val daysAgo = (todayEpochDay - latestDay).coerceAtLeast(0L)
        val frequencyScore = (distinctDays.size.toFloat() / 10f).coerceAtMost(1f)
        val recencyScore = (1f - (daysAgo.toFloat() / RECENCY_CUTOFF_DAYS.toFloat())).coerceIn(0.1f, 1f)
        val confidence = (0.45f * frequencyScore + 0.35f * amountConsistency + 0.20f * recencyScore)
            .coerceIn(0f, 1f)

        val daysLabel = RoutineScheduleCalculator.formatDaysSummary(inferredMask).lowercase(Locale.US)
        val timeLabel = RoutineScheduleCalculator.formatTimeOfDay(inferredMinute)
        val amountLabel = Money.formatPhp(suggestedAmount)
        val exactMode = amounts.all { it == suggestedAmount }
        val amountPhrase = if (exactMode) amountLabel else "usually $amountLabel"
        val schedulePhrase = when (daysLabel) {
            "every day" -> "every day"
            "weekdays" -> "on weekdays"
            "weekends" -> "on weekends"
            else -> "on ${RoutineScheduleCalculator.formatDaysSummary(inferredMask)}"
        }
        val reason = "Logged ${distinctDays.size} days $schedulePhrase around $timeLabel · $amountPhrase"

        return RoutineSuggestion(
            signature = signature,
            title = title,
            direction = sample.direction,
            suggestedAmountCentavos = suggestedAmount,
            categoryId = category.id,
            categoryName = category.name,
            categoryIconKey = category.iconKey,
            suggestedWalletId = modeWalletId,
            suggestedWalletName = walletName,
            suggestedDaysOfWeekMask = inferredMask,
            suggestedTriggerMinuteOfDay = inferredMinute,
            matchedDaysCount = distinctDays.size,
            confidenceScore = confidence,
            reasonSummary = reason,
            isPreset = false,
        )
    }

    private fun inferAmountCentavos(amounts: List<Long>, medianAmount: Long): Long {
        val counts = amounts.groupingBy { it }.eachCount()
        val top = counts.maxByOrNull { it.value }
        if (top != null && top.value * 2 >= amounts.size) {
            return top.key
        }
        val allWholePesos = amounts.all { it % 100L == 0L }
        return if (allWholePesos) {
            ((medianAmount.toDouble() / 100.0).roundToLong()).coerceAtLeast(1L) * 100L
        } else {
            medianAmount
        }
    }

    private fun inferDaysOfWeekMask(cluster: List<CandidateEntry>): Int {
        // Count unique days (epochDay) per DayOfWeek so multiple entries on one day don't skew the pattern
        val uniqueDays = cluster.distinctBy { it.epochDay }
        val weekdayCount = uniqueDays.count {
            RoutineScheduleCalculator.matchesDay(RoutineScheduleCalculator.DAYS_WEEKDAYS, it.dayOfWeek)
        }
        val distinctWeekdaySlots = uniqueDays
            .filter { RoutineScheduleCalculator.matchesDay(RoutineScheduleCalculator.DAYS_WEEKDAYS, it.dayOfWeek) }
            .map { it.dayOfWeek }
            .distinct()
            .size
        val distinctDayOfWeekSlots = uniqueDays.map { it.dayOfWeek }.distinct()
        val hasWeekend = distinctDayOfWeekSlots.any { it == DayOfWeek.SATURDAY || it == DayOfWeek.SUNDAY }

        return when {
            distinctDayOfWeekSlots.size >= 5 && hasWeekend -> RoutineScheduleCalculator.DAYS_EVERY_DAY
            weekdayCount.toFloat() / uniqueDays.size.toFloat() >= 0.80f && distinctWeekdaySlots >= 3 ->
                RoutineScheduleCalculator.DAYS_WEEKDAYS
            else -> RoutineScheduleCalculator.maskOf(distinctDayOfWeekSlots)
        }
    }

    private fun inferTriggerMinuteOfDay(cluster: List<CandidateEntry>): Int {
        val sortedMinutes = cluster.map { it.minuteOfDay }.sorted()
        val medianMinute = sortedMinutes[sortedMinutes.size / 2]
        val snapped = ((medianMinute.toDouble() / 15.0).roundToInt() * 15)
        return snapped.coerceIn(0, RoutineScheduleCalculator.MAX_MINUTE_OF_DAY)
    }

    private fun inferTitle(
        cluster: List<CandidateEntry>,
        categoryName: String,
        useCategoryTitleFallback: Boolean,
    ): String {
        if (useCategoryTitleFallback) return categoryName
        val noted = cluster.mapNotNull { entry ->
            entry.record.note.trim().takeIf { it.isNotEmpty() }
        }
        if (noted.isEmpty()) return categoryName
        val bestNote = noted.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: return categoryName
        return bestNote.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
        }
    }

    private fun isCoveredByExistingRule(
        existingRules: List<RoutineRule>,
        direction: PlannedFlowDirection,
        categoryId: String,
        title: String,
        suggestedAmountCentavos: Long,
        suggestedMask: Int,
    ): Boolean {
        val normalizedTitle = normalizeText(title)
        return existingRules.any { rule ->
            if (rule.direction != direction || rule.categoryId != categoryId) return@any false
            val ruleTitle = normalizeText(rule.title)
            val ruleNote = normalizeText(rule.note)
            val titleMatch = normalizedTitle.isNotEmpty() && (
                ruleTitle == normalizedTitle ||
                    ruleNote == normalizedTitle ||
                    ruleTitle.contains(normalizedTitle) ||
                    normalizedTitle.contains(ruleTitle)
                )
            val amountRatio = abs(rule.defaultAmountCentavos - suggestedAmountCentavos).toDouble() /
                maxOf(rule.defaultAmountCentavos, suggestedAmountCentavos, 1L).toDouble()
            val amountAndDayMatch = amountRatio <= 0.20 &&
                RoutineScheduleCalculator.hasOverlap(rule.daysOfWeekMask, suggestedMask)
            titleMatch || amountAndDayMatch
        }
    }

    fun normalizeText(value: String): String = value
        .trim()
        .lowercase(Locale.US)
        .replace(Regex("\\s+"), " ")

    internal fun bucketAmountCentavos(amountCentavos: Long): Long {
        val step = if (amountCentavos <= 10_000L) 500L else 1_000L
        return ((amountCentavos + step / 2L) / step) * step
    }

    private fun medianOf(values: List<Long>): Long {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[mid]
        } else {
            (sorted[mid - 1] + sorted[mid]) / 2L
        }
    }

    /**
     * Quick-start onboarding templates shown only when a user has no routines and no detected
     * history-based recommendations yet. These never create transactions on their own; tapping
     * one opens the Create Routine sheet pre-filled for the user to customize.
     */
    fun starterPresets(
        categories: List<Category>,
        wallets: List<WalletWithBalance>,
    ): List<RoutineSuggestion> {
        val categoryById = categories.associateBy { it.id }
        val defaultWallet = wallets
            .filter { !it.wallet.isArchived && it.wallet.kind != WalletKind.SAVINGS }
            .firstOrNull { it.wallet.id == StarterIds.WALLET_CASH_ID }
            ?: wallets.firstOrNull { !it.wallet.isArchived && it.wallet.kind != WalletKind.SAVINGS }

        data class PresetSpec(
            val id: String,
            val title: String,
            val direction: PlannedFlowDirection,
            val amountCentavos: Long,
            val categoryId: String,
            val daysMask: Int,
            val triggerMinute: Int,
            val reason: String,
        )

        val specs = listOf(
            PresetSpec(
                id = "preset_morning_fare",
                title = "Morning fare",
                direction = PlannedFlowDirection.EXPENSE,
                amountCentavos = 15_00L,
                categoryId = StarterIds.CAT_EXPENSE_FARE_ID,
                daysMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
                triggerMinute = 7 * 60,
                reason = "Quick-start template · Weekdays at 7:00 AM",
            ),
            PresetSpec(
                id = "preset_afternoon_fare",
                title = "Going home fare",
                direction = PlannedFlowDirection.EXPENSE,
                amountCentavos = 15_00L,
                categoryId = StarterIds.CAT_EXPENSE_FARE_ID,
                daysMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
                triggerMinute = 17 * 60,
                reason = "Quick-start template · Weekdays at 5:00 PM",
            ),
            PresetSpec(
                id = "preset_daily_lunch",
                title = "Lunch / merienda",
                direction = PlannedFlowDirection.EXPENSE,
                amountCentavos = 80_00L,
                categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
                daysMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
                triggerMinute = 12 * 60,
                reason = "Quick-start template · Weekdays at 12:00 PM",
            ),
            PresetSpec(
                id = "preset_daily_baon",
                title = "Daily baon",
                direction = PlannedFlowDirection.INCOME,
                amountCentavos = 150_00L,
                categoryId = StarterIds.CAT_INCOME_ALLOWANCE_ID,
                daysMask = RoutineScheduleCalculator.DAYS_WEEKDAYS,
                triggerMinute = 7 * 60,
                reason = "Quick-start template · Weekdays at 7:00 AM",
            ),
        )

        return specs.mapNotNull { spec ->
            val category = categoryById[spec.categoryId] ?: return@mapNotNull null
            RoutineSuggestion(
                signature = spec.id,
                title = spec.title,
                direction = spec.direction,
                suggestedAmountCentavos = spec.amountCentavos,
                categoryId = category.id,
                categoryName = category.name,
                categoryIconKey = category.iconKey,
                suggestedWalletId = defaultWallet?.wallet?.id,
                suggestedWalletName = defaultWallet?.wallet?.name,
                suggestedDaysOfWeekMask = spec.daysMask,
                suggestedTriggerMinuteOfDay = spec.triggerMinute,
                matchedDaysCount = 0,
                confidenceScore = 0f,
                reasonSummary = spec.reason,
                isPreset = true,
            )
        }
    }
}

fun RoutineSuggestion.toDraft(): RoutineDraft = RoutineDraft(
    title = title,
    direction = direction,
    amountCentavos = suggestedAmountCentavos,
    categoryId = categoryId,
    walletId = suggestedWalletId,
    note = if (isPreset) "" else title,
    daysOfWeekMask = suggestedDaysOfWeekMask,
    triggerMinuteOfDay = suggestedTriggerMinuteOfDay,
    sourceSuggestionSignature = if (isPreset) null else signature,
)
