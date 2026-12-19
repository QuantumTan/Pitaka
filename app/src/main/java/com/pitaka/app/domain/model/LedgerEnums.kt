package com.pitaka.app.domain.model

enum class WalletKind {
    CASH,
    BANK,
    EWALLET,
    SAVINGS,
    CREDIT_CARD,
}

enum class BudgetPeriod(val label: String) {
    MONTHLY("Monthly"),
    WEEKLY("Weekly"),
    SEMI_MONTHLY("Kinsenas"),
}

enum class CategoryDirection {
    EXPENSE,
    INCOME,
}

enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER_OUT,
    TRANSFER_IN,
    DEBT_LENT,
    DEBT_BORROWED,
    DEBT_REPAYMENT_OUT,
    DEBT_REPAYMENT_IN,
    ADJUSTMENT_IN,
    ADJUSTMENT_OUT,
}

enum class BillRecurrence {
    ONE_TIME,
    WEEKLY,
    SEMI_MONTHLY,
    MONTHLY,
    YEARLY,
}

enum class PlannedFlowDirection {
    EXPENSE,
    INCOME,
}

enum class BillOccurrenceStatus {
    UNPAID,
    PAID,
    SKIPPED,
}

enum class DebtDirection {
    I_OWE,
    OWED_TO_ME,
}

enum class DebtStatus {
    OPEN,
    SETTLED,
}

enum class GoalAllocationDirection {
    ALLOCATE,
    RELEASE,
}

enum class RoutineOccurrenceStatus {
    PENDING,
    CONFIRMED,
    SKIPPED,
    EXPIRED,
}
