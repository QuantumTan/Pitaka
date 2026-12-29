package com.pitaka.app.domain.model

data class RecentTransaction(
    val id: String,
    val type: TransactionType,
    val amountCentavos: Long,
    val walletId: String,
    val walletName: String,
    val categoryName: String?,
    val transferGroupId: String?,
    val note: String,
    val occurredAtMillis: Long,
    val categoryIconKey: String? = null,
    val billOccurrenceId: String? = null,
    val debtPaymentId: String? = null,
)

data class TransactionRecord(
    val id: String,
    val type: TransactionType,
    val amountCentavos: Long,
    val walletId: String,
    val walletName: String,
    val categoryId: String?,
    val categoryName: String?,
    val transferGroupId: String?,
    val billOccurrenceId: String?,
    val debtPaymentId: String?,
    val note: String,
    val occurredAtMillis: Long,
    val createdAtMillis: Long,
    val receiptFileName: String? = null,
)

data class WalletCashFlowPoint(
    val type: TransactionType,
    val amountCentavos: Long,
    val occurredAtMillis: Long,
    val transferGroupId: String? = null,
)

data class CategorySpend(
    val categoryId: String,
    val categoryName: String,
    val totalCentavos: Long,
)

data class TodaySummary(
    val epochDay: Long,
    val expenseCentavos: Long = 0L,
    val incomeCentavos: Long = 0L,
    val entryCount: Int = 0,
)

data class MonthlySummary(
    val incomeCentavos: Long,
    val expenseCentavos: Long,
    val expensesByCategory: List<CategorySpend>,
) {
    val netCentavos: Long = incomeCentavos - expenseCentavos
}

data class LedgerOverview(
    val totalMoneyCentavos: Long,
    val everydayTotalCentavos: Long,
    val totalSavingsCentavos: Long,
    val monthlySummary: MonthlySummary,
    val totalCreditOwedCentavos: Long = 0L,
) {
    val netWorthCentavos: Long
        get() = everydayTotalCentavos + totalSavingsCentavos - totalCreditOwedCentavos
}

enum class HistoryTypeFilter(val label: String) {
    ALL("All"),
    EXPENSES("Expenses"),
    INCOME("Income"),
    TRANSFERS("Transfers"),
    UTANG("Utang"),
    ADJUSTMENTS("Adjustments"),
}

enum class LedgerPeriodMode(val label: String) {
    FULL_MONTH("Full month"),
    KINSENAS_FIRST("1–15"),
    KINSENAS_SECOND("16–end"),
}

data class HistoryFilter(
    val query: String = "",
    val type: HistoryTypeFilter = HistoryTypeFilter.ALL,
    val walletId: String? = null,
    val categoryId: String? = null,
    val labelId: String? = null,
    val selectedEpochDay: Long? = null,
    val searchAllMonths: Boolean = false,
    val periodMode: LedgerPeriodMode = LedgerPeriodMode.FULL_MONTH,
) {
    val isActive: Boolean
        get() = query.isNotBlank() ||
            type != HistoryTypeFilter.ALL ||
            walletId != null ||
            categoryId != null ||
            labelId != null ||
            selectedEpochDay != null ||
            searchAllMonths ||
            periodMode != LedgerPeriodMode.FULL_MONTH
}

sealed interface HistoryEntry {
    val stableKey: String
    val occurredAtMillis: Long

    data class Single(
        val id: String,
        val type: TransactionType,
        val amountCentavos: Long,
        val walletId: String,
        val walletName: String,
        val categoryId: String?,
        val categoryName: String?,
        val note: String,
        override val occurredAtMillis: Long,
        val billOccurrenceId: String?,
        val debtPaymentId: String?,
        val transferGroupId: String?,
        val receiptFileName: String? = null,
        val labels: List<Label> = emptyList(),
    ) : HistoryEntry {
        override val stableKey: String = "single_$id"
    }

    data class Transfer(
        val transferGroupId: String,
        val fromWalletId: String,
        val fromWalletName: String,
        val toWalletId: String,
        val toWalletName: String,
        val amountCentavos: Long,
        val feeCentavos: Long,
        val note: String,
        override val occurredAtMillis: Long,
    ) : HistoryEntry {
        override val stableKey: String = "transfer_$transferGroupId"
    }
}
