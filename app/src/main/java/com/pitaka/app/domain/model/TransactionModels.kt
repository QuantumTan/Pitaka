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
)

enum class HistoryTypeFilter(val label: String) {
    ALL("All"),
    EXPENSES("Expenses"),
    INCOME("Income"),
    TRANSFERS("Transfers"),
    UTANG("Utang"),
    ADJUSTMENTS("Adjustments"),
}

data class HistoryFilter(
    val query: String = "",
    val type: HistoryTypeFilter = HistoryTypeFilter.ALL,
    val walletId: String? = null,
    val categoryId: String? = null,
    val selectedEpochDay: Long? = null,
    val searchAllMonths: Boolean = false,
) {
    val isActive: Boolean
        get() = query.isNotBlank() ||
            type != HistoryTypeFilter.ALL ||
            walletId != null ||
            categoryId != null ||
            selectedEpochDay != null ||
            searchAllMonths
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
