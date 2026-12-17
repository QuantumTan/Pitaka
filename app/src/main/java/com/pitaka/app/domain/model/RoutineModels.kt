package com.pitaka.app.domain.model

data class RoutineRule(
    val id: String,
    val title: String,
    val direction: PlannedFlowDirection,
    val defaultAmountCentavos: Long,
    val categoryId: String,
    val defaultWalletId: String?,
    val note: String,
    val daysOfWeekMask: Int,
    val triggerMinuteOfDay: Int,
    val isActive: Boolean,
    val startEpochDay: Long,
    val createdAtMillis: Long,
)

data class RoutineOccurrence(
    val id: String,
    val routineRuleId: String,
    val scheduledEpochDay: Long,
    val triggerMinuteOfDay: Int,
    val expectedAmountCentavos: Long,
    val status: RoutineOccurrenceStatus,
    val confirmedAmountCentavos: Long?,
    val confirmedAtMillis: Long?,
    val transactionId: String?,
)

data class RoutineRuleItem(
    val rule: RoutineRule,
    val categoryName: String,
    val categoryIconKey: String,
    val defaultWalletName: String?,
    val confirmedCount: Int,
    val skippedCount: Int,
)

data class PendingRoutineItem(
    val occurrence: RoutineOccurrence,
    val rule: RoutineRule,
    val categoryName: String,
    val categoryIconKey: String,
    val defaultWalletName: String?,
) {
    fun isMissedFromPreviousDay(todayEpochDay: Long): Boolean =
        occurrence.scheduledEpochDay < todayEpochDay
}

data class RoutineSuggestion(
    val signature: String,
    val title: String,
    val direction: PlannedFlowDirection,
    val suggestedAmountCentavos: Long,
    val categoryId: String,
    val categoryName: String,
    val categoryIconKey: String,
    val suggestedWalletId: String?,
    val suggestedWalletName: String?,
    val suggestedDaysOfWeekMask: Int,
    val suggestedTriggerMinuteOfDay: Int,
    val matchedDaysCount: Int,
    val confidenceScore: Float,
    val reasonSummary: String,
    val isPreset: Boolean = false,
)

data class RoutineDraft(
    val title: String,
    val direction: PlannedFlowDirection,
    val amountCentavos: Long,
    val categoryId: String,
    val walletId: String?,
    val note: String,
    val daysOfWeekMask: Int,
    val triggerMinuteOfDay: Int,
    val sourceSuggestionSignature: String? = null,
)
