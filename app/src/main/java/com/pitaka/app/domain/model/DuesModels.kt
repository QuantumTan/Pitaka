package com.pitaka.app.domain.model

data class BillRule(
    val id: String,
    val title: String,
    val defaultAmountCentavos: Long,
    val categoryId: String,
    val defaultWalletId: String?,
    val recurrence: BillRecurrence,
    val dayOfMonth: Int?,
    val secondDayOfMonth: Int?,
    val remindDaysBefore: Int = 2,
    val isActive: Boolean = true,
    val direction: PlannedFlowDirection = PlannedFlowDirection.EXPENSE,
)

data class BillOccurrence(
    val id: String,
    val billRuleId: String,
    val dueEpochDay: Long,
    val expectedAmountCentavos: Long,
    val status: BillOccurrenceStatus,
    val paidAmountCentavos: Long?,
    val paidAtMillis: Long?,
)

data class BillOccurrenceItem(
    val occurrence: BillOccurrence,
    val rule: BillRule,
    val categoryName: String,
)

data class Person(
    val id: String,
    val name: String,
    val normalizedName: String,
    val note: String = "",
)

data class Debt(
    val id: String,
    val personId: String,
    val direction: DebtDirection,
    val principalCentavos: Long,
    val dueEpochDay: Long?,
    val originTransactionId: String?,
    val note: String,
    val status: DebtStatus,
    val createdAtMillis: Long,
)

data class DebtPayment(
    val id: String,
    val debtId: String,
    val amountCentavos: Long,
    val paidAtMillis: Long,
    val note: String,
)

data class DebtWithBalance(
    val debt: Debt,
    val personName: String,
    val paidCentavos: Long,
) {
    val remainingCentavos: Long = (debt.principalCentavos - paidCentavos).coerceAtLeast(0L)
}

data class PersonUtangGroup(
    val personId: String,
    val personName: String,
    val direction: DebtDirection,
    val debts: List<DebtWithBalance>,
) {
    val totalRemainingCentavos: Long = debts.sumOf { it.remainingCentavos }
    val totalPrincipalCentavos: Long = debts.sumOf { it.debt.principalCentavos }
    val totalPaidCentavos: Long = debts.sumOf { it.paidCentavos }
    val allSettled: Boolean = debts.isNotEmpty() && totalRemainingCentavos == 0L
    val earliestOpenDueEpochDay: Long? = debts
        .filter { it.remainingCentavos > 0L }
        .mapNotNull { it.debt.dueEpochDay }
        .minOrNull()
}

data class UpcomingDueItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val amountCentavos: Long,
    val dueEpochDay: Long,
    val isBill: Boolean,
    val isIncome: Boolean = false,
)
