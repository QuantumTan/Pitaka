package com.pitaka.app.ui.history

import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryFilter
import com.pitaka.app.domain.model.LabelWithCount
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.WalletWithBalance
import java.time.LocalDate
import java.time.YearMonth

data class HistoryDateGroup(
    val date: LocalDate,
    val entries: List<HistoryEntry>,
    val dayNetCentavos: Long,
)

data class HistoryUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val filter: HistoryFilter = HistoryFilter(),
    val monthlySummary: MonthlySummary = MonthlySummary(0L, 0L, emptyList()),
    val dailySpend: List<DailySpendPoint> = emptyList(),
    val entries: List<HistoryEntry> = emptyList(),
    val dateGroups: List<HistoryDateGroup> = emptyList(),
    val wallets: List<WalletWithBalance> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val labels: List<LabelWithCount> = emptyList(),
    val archivedCount: Int = 0,
    val isLoading: Boolean = false,
)

data class ArchivedEntriesUiState(
    val entries: List<HistoryEntry> = emptyList(),
    val dateGroups: List<HistoryDateGroup> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val isLoading: Boolean = false,
)
