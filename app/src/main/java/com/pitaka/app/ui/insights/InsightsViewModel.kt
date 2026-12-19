package com.pitaka.app.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.BudgetRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.BalanceTrendCalculator
import com.pitaka.app.domain.calculator.suspendRunCatching
import com.pitaka.app.domain.model.BudgetOverview
import com.pitaka.app.domain.model.BudgetPeriod
import com.pitaka.app.domain.model.InsightsOverview
import com.pitaka.app.domain.model.InsightsRange
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.usecase.ObserveBudgetOverviewUseCase
import com.pitaka.app.domain.usecase.ObserveInsightsUseCase
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class InsightsViewModel(
    private val observeInsights: ObserveInsightsUseCase,
    walletRepository: WalletRepository,
    initialAnchorMonth: YearMonth = YearMonth.now(),
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val observeBudgetOverview: ObserveBudgetOverviewUseCase? = null,
    private val budgetRepository: BudgetRepository? = null,
    private val feedbackBus: UiFeedbackBus? = null,
) : ViewModel() {

    private val balanceAnchorMonth: YearMonth = initialAnchorMonth
    private val range = MutableStateFlow(InsightsRange.SIX_MONTHS)
    private val anchorMonth = MutableStateFlow(initialAnchorMonth)
    private val selectedMonth = MutableStateFlow(initialAnchorMonth)
    private val budgetMonth = MutableStateFlow(initialAnchorMonth)
    private val selectedWalletId = MutableStateFlow<String?>(null)

    private val windowRecordsFlow = combine(anchorMonth, range) { anchor, activeRange ->
        anchor to activeRange
    }.flatMapLatest { (anchor, activeRange) ->
        val overviewFetchStart = anchor.minusMonths(activeRange.monthCount.toLong())
        val balanceFetchStart = balanceAnchorMonth.minusMonths((activeRange.monthCount - 1).toLong())
        observeInsights.observeRecordsFrom(
            startMonth = minOf(overviewFetchStart, balanceFetchStart),
            zoneId = zoneId,
        )
    }

    private val budgetOverviewFlow = budgetMonth.flatMapLatest { month ->
        observeBudgetOverview?.invoke(yearMonth = month, zoneId = zoneId) ?: flowOf(BudgetOverview())
    }

    val uiState: StateFlow<InsightsUiState> = combine(
        combine(anchorMonth, range, selectedMonth, selectedWalletId, budgetMonth) { anchor, activeRange, selected, walletId, activeBudgetMonth ->
            SelectionSnapshot(anchor, activeRange, selected, walletId, activeBudgetMonth)
        },
        windowRecordsFlow,
        walletRepository.observeWalletBalances(),
        budgetOverviewFlow,
    ) { sel, records, wallets, budgetOverview ->
        val overview = ObserveInsightsUseCase.computeInsightsOverview(
            records = records,
            anchorMonth = sel.anchorMonth,
            selectedMonth = sel.selectedMonth,
            range = sel.range,
            zoneId = zoneId,
            walletId = sel.walletId,
        )
        val balanceTrend = BalanceTrendCalculator.computeMonthlyTrend(
            wallets = wallets,
            recordsSinceStart = records,
            anchorMonth = balanceAnchorMonth,
            monthCount = sel.range.monthCount,
            zoneId = zoneId,
        )
        InsightsUiState(
            range = sel.range,
            anchorMonth = sel.anchorMonth,
            selectedMonth = overview.selectedMonth,
            budgetMonth = sel.budgetMonth,
            selectedWalletId = sel.walletId,
            wallets = wallets,
            overview = overview,
            budgetOverview = budgetOverview,
            balanceTrend = balanceTrend,
            isLoading = false,
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = InsightsUiState(
                anchorMonth = initialAnchorMonth,
                selectedMonth = initialAnchorMonth,
                budgetMonth = initialAnchorMonth,
                overview = InsightsOverview(
                    range = InsightsRange.SIX_MONTHS,
                    anchorMonth = initialAnchorMonth,
                    selectedMonth = initialAnchorMonth,
                    monthlySeries = emptyList(),
                    averageMonthlyExpenseCentavos = 0L,
                    totalIncomeCentavos = 0L,
                    totalExpenseCentavos = 0L,
                    selectedMonthSummary = MonthlySummary(0L, 0L, emptyList()),
                    selectedMonthDailySpend = emptyList(),
                ),
                isLoading = true,
            ),
        )

    fun setRange(newRange: InsightsRange) {
        range.value = newRange
        selectedMonth.value = clampToWindow(selectedMonth.value, anchorMonth.value, newRange)
    }

    fun selectMonth(month: YearMonth) {
        val anchor = anchorMonth.value
        val activeRange = range.value
        val start = anchor.minusMonths((activeRange.monthCount - 1).toLong())
        when {
            month > anchor -> anchorMonth.value = month
            month < start -> anchorMonth.value = month.plusMonths((activeRange.monthCount - 1).toLong())
        }
        selectedMonth.value = month
    }

    fun selectBudgetMonth(month: YearMonth) {
        budgetMonth.value = month
    }

    fun previousAnchorMonth() {
        val nextAnchor = anchorMonth.value.minusMonths(1)
        anchorMonth.value = nextAnchor
        selectedMonth.value = clampToWindow(selectedMonth.value.minusMonths(1), nextAnchor, range.value)
    }

    fun nextAnchorMonth() {
        val nextAnchor = anchorMonth.value.plusMonths(1)
        anchorMonth.value = nextAnchor
        selectedMonth.value = clampToWindow(selectedMonth.value.plusMonths(1), nextAnchor, range.value)
    }

    fun setWalletFilter(walletId: String?) {
        selectedWalletId.value = if (selectedWalletId.value == walletId) null else walletId
    }

    suspend fun setCategoryBudget(
        categoryId: String,
        monthlyLimitCentavos: Long,
        periodType: BudgetPeriod = BudgetPeriod.MONTHLY,
        rolloverEnabled: Boolean = false,
    ): Result<Unit> = suspendRunCatching {
        val repo = budgetRepository ?: error("Budgets unavailable")
        repo.setMonthlyLimit(
            categoryId = categoryId,
            monthlyLimitCentavos = monthlyLimitCentavos,
            periodType = periodType,
            rolloverEnabled = rolloverEnabled,
        )
        feedbackBus?.emit("Budget limit saved")
    }

    suspend fun removeCategoryBudget(categoryId: String): Result<Unit> = suspendRunCatching {
        budgetRepository?.removeMonthlyLimit(categoryId)
        feedbackBus?.emit("Budget limit removed")
    }

    private fun clampToWindow(
        target: YearMonth,
        anchor: YearMonth,
        activeRange: InsightsRange,
    ): YearMonth {
        val start = anchor.minusMonths((activeRange.monthCount - 1).toLong())
        return when {
            target < start -> start
            target > anchor -> anchor
            else -> target
        }
    }

    private data class SelectionSnapshot(
        val anchorMonth: YearMonth,
        val range: InsightsRange,
        val selectedMonth: YearMonth,
        val walletId: String?,
        val budgetMonth: YearMonth,
    )
}
