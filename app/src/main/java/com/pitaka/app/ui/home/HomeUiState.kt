package com.pitaka.app.ui.home

import com.pitaka.app.domain.calculator.LoggingStreakSummary
import com.pitaka.app.domain.model.BudgetOverview
import com.pitaka.app.domain.model.ChallengeHomeSummary
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.HomeLayoutPreferences
import com.pitaka.app.domain.model.LedgerOverview
import com.pitaka.app.domain.model.MonthlyCashFlowPoint
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.PaydayForecast
import com.pitaka.app.domain.model.PendingRoutineItem
import com.pitaka.app.domain.model.RecentTransaction
import com.pitaka.app.domain.model.RoutineSuggestion
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.TodaySummary
import com.pitaka.app.domain.model.UpcomingDueItem
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import java.time.LocalDate
import java.time.YearMonth

data class HomeUiState(
    val currentMonth: YearMonth = YearMonth.now(),
    val todayEpochDay: Long = LocalDate.now().toEpochDay(),
    val overview: LedgerOverview = LedgerOverview(
        totalMoneyCentavos = 0L,
        everydayTotalCentavos = 0L,
        totalSavingsCentavos = 0L,
        monthlySummary = MonthlySummary(0L, 0L, emptyList()),
    ),
    val wallets: List<WalletWithBalance> = emptyList(),
    val recentTransactions: List<RecentTransaction> = emptyList(),
    val upcomingItems: List<UpcomingDueItem> = emptyList(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val showBackupReminder: Boolean = false,
    val monthlyTrend: List<MonthlyCashFlowPoint> = emptyList(),
    val todaySummary: TodaySummary = TodaySummary(epochDay = todayEpochDay),
    val loggingStreak: LoggingStreakSummary = LoggingStreakSummary(),
    val showLoggingStreak: Boolean = true,
    val paydayForecast: PaydayForecast? = null,
    val last7DaysSpend: List<DailySpendPoint> = emptyList(),
    val budgetOverview: BudgetOverview = BudgetOverview(),
    val profileDisplayName: String = "",
    val profileAvatarToneIndex: Int = 0,
    val pendingRoutines: List<PendingRoutineItem> = emptyList(),
    val topRoutineSuggestion: RoutineSuggestion? = null,
    val activeRoutineCount: Int = 0,
    val defaultWalletId: String? = null,
    val homeLayout: HomeLayoutPreferences = HomeLayoutPreferences(),
    val activeChallenge: ChallengeHomeSummary? = null,
    val isLoading: Boolean = false,
) {
    val everydayWallets: List<WalletWithBalance>
        get() = wallets.filter {
            !it.wallet.excludeFromTotal &&
                it.wallet.kind != WalletKind.SAVINGS &&
                it.wallet.kind != WalletKind.CREDIT_CARD
        }

    val isFirstTimeEmpty: Boolean
        get() = !isLoading && overview.totalMoneyCentavos == 0L && recentTransactions.isEmpty()
}
