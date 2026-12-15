package com.pitaka.app.ui.history

import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryFilter
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.WalletWithBalance
import java.time.YearMonth

data class HistoryUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val filter: HistoryFilter = HistoryFilter(),
    val monthlySummary: MonthlySummary = MonthlySummary(0L, 0L, emptyList()),
    val entries: List<HistoryEntry> = emptyList(),
    val wallets: List<WalletWithBalance> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
)
