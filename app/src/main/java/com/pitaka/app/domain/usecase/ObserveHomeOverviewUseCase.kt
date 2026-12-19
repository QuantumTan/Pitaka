package com.pitaka.app.domain.usecase

import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.LoggingStreakCalculator
import com.pitaka.app.domain.calculator.LoggingStreakSummary
import com.pitaka.app.domain.calculator.PaydayForecastCalculator
import com.pitaka.app.domain.model.BillOccurrenceItem
import com.pitaka.app.domain.model.BillOccurrenceStatus
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.DebtWithBalance
import com.pitaka.app.domain.model.LedgerOverview
import com.pitaka.app.domain.model.MonthlyCashFlowPoint
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.PaydayForecast
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RecentTransaction
import com.pitaka.app.domain.model.TodaySummary
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.UpcomingDueItem
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class HomeOverviewData(
    val overview: LedgerOverview,
    val wallets: List<WalletWithBalance>,
    val recentTransactions: List<RecentTransaction>,
    val upcomingItems: List<UpcomingDueItem>,
    val showBackupReminder: Boolean,
    val monthlyTrend: List<MonthlyCashFlowPoint> = emptyList(),
    val todaySummary: TodaySummary = TodaySummary(epochDay = 0L),
    val loggingStreak: LoggingStreakSummary = LoggingStreakSummary(),
    val paydayForecast: PaydayForecast? = null,
    val last7DaysSpend: List<DailySpendPoint> = emptyList(),
)

private const val HOME_TREND_MONTHS = 6

class ObserveHomeOverviewUseCase(
    private val walletRepository: WalletRepository,
    private val transactionRepository: TransactionRepository,
    private val billRepository: BillRepository,
    private val debtRepository: DebtRepository,
    private val settingsRepository: SettingsRepository,
) {
    operator fun invoke(
        currentMonth: YearMonth,
        todayEpochDay: Long,
        zoneId: ZoneId,
        recentLimit: Int = 12,
        upcomingWindowDays: Int = 14,
    ): Flow<HomeOverviewData> {
        val startMonth = currentMonth.minusMonths((HOME_TREND_MONTHS - 1).toLong())
        val trendStartMillis = startMonth.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val trendEndMillis = currentMonth.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

        val coreFlow = combine(
            walletRepository.observeWalletBalances(),
            transactionRepository.observeMonthlySummary(currentMonth, zoneId),
            transactionRepository.observeRecentTransactions(limit = recentLimit),
            transactionRepository.observeTransactionsInRange(trendStartMillis, trendEndMillis),
            transactionRepository.observeLoggedEpochDaysThrough(todayEpochDay, zoneId),
        ) { wallets, monthly, recent, trendRecords, loggedDays ->
            CoreSnapshot(wallets, monthly, recent, trendRecords, loggedDays)
        }

        val duesFlow = combine(
            billRepository.observeBillOccurrences(),
            debtRepository.observeDebtsWithBalances(),
        ) { bills, debts ->
            bills to debts
        }

        val prefsFlow = combine(
            settingsRepository.lastBackupMillis,
            settingsRepository.backupReminderDismissedAtMillis,
            settingsRepository.noSpendEpochDays,
        ) { lastBackup, dismissedAt, noSpendDays ->
            Triple(lastBackup, dismissedAt, noSpendDays)
        }

        return combine(coreFlow, duesFlow, prefsFlow) { core, (bills, debts), (_, _, noSpendDays) ->
            val overview = computeLedgerOverview(core.wallets, core.monthly)
            val upcoming = computeUpcomingDueItems(
                bills = bills,
                debts = debts,
                todayEpochDay = todayEpochDay,
                windowDays = upcomingWindowDays,
            )
            val hasUserData = core.recent.isNotEmpty() ||
                overview.totalMoneyCentavos != 0L ||
                bills.isNotEmpty() ||
                debts.isNotEmpty()
            val showBackupReminder = settingsRepository.isBackupReminderDue(hasUserData = hasUserData)
            val monthlyTrend = ObserveInsightsUseCase.computeMonthlySeries(
                records = core.trendRecords,
                anchorMonth = currentMonth,
                monthCount = HOME_TREND_MONTHS,
                zoneId = zoneId,
            )
            val todaySummary = computeTodaySummary(
                records = core.trendRecords,
                todayEpochDay = todayEpochDay,
                zoneId = zoneId,
            )
            val loggingStreak = LoggingStreakCalculator.compute(
                loggedEpochDays = core.loggedDays,
                noSpendEpochDays = noSpendDays,
                todayEpochDay = todayEpochDay,
            )
            val paydayForecast = PaydayForecastCalculator.compute(
                everydayBalanceCentavos = overview.everydayTotalCentavos,
                bills = bills,
                debts = debts,
                todayEpochDay = todayEpochDay,
            )
            val last7DaysSpend = computeLast7DaysSpend(
                records = core.trendRecords,
                todayEpochDay = todayEpochDay,
                zoneId = zoneId,
            )

            HomeOverviewData(
                overview = overview,
                wallets = core.wallets,
                recentTransactions = core.recent,
                upcomingItems = upcoming,
                showBackupReminder = showBackupReminder,
                monthlyTrend = monthlyTrend,
                todaySummary = todaySummary,
                loggingStreak = loggingStreak,
                paydayForecast = paydayForecast,
                last7DaysSpend = last7DaysSpend,
            )
        }
    }

    private data class CoreSnapshot(
        val wallets: List<WalletWithBalance>,
        val monthly: MonthlySummary,
        val recent: List<RecentTransaction>,
        val trendRecords: List<com.pitaka.app.domain.model.TransactionRecord>,
        val loggedDays: Set<Long>,
    )

    fun observeLedgerOverview(
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Flow<LedgerOverview> {
        return combine(
            walletRepository.observeWalletBalances(),
            transactionRepository.observeMonthlySummary(yearMonth, zoneId),
        ) { wallets, monthly ->
            computeLedgerOverview(wallets, monthly)
        }
    }

    fun observeUpcomingDueItems(
        todayEpochDay: Long,
        windowDays: Int = 14,
    ): Flow<List<UpcomingDueItem>> {
        return combine(
            billRepository.observeBillOccurrences(),
            debtRepository.observeDebtsWithBalances(),
        ) { bills, debts ->
            computeUpcomingDueItems(bills, debts, todayEpochDay, windowDays)
        }
    }

    companion object {
        fun computeLedgerOverview(
            wallets: List<WalletWithBalance>,
            monthly: MonthlySummary,
        ): LedgerOverview {
            val included = wallets.filter { !it.wallet.excludeFromTotal }
            val totalSavings = included
                .filter { it.wallet.kind == WalletKind.SAVINGS }
                .sumOf { it.balanceCentavos }
            val creditCardWallets = included
                .filter { it.wallet.kind == WalletKind.CREDIT_CARD }
            val creditCardSurplus = creditCardWallets
                .filter { it.balanceCentavos > 0L }
                .sumOf { it.balanceCentavos }
            val everydayTotal = included
                .filter { it.wallet.kind != WalletKind.SAVINGS && it.wallet.kind != WalletKind.CREDIT_CARD }
                .sumOf { it.balanceCentavos } + creditCardSurplus
            val totalCreditOwed = creditCardWallets
                .sumOf { it.creditOwedCentavos }
            return LedgerOverview(
                totalMoneyCentavos = everydayTotal + totalSavings,
                everydayTotalCentavos = everydayTotal,
                totalSavingsCentavos = totalSavings,
                monthlySummary = monthly,
                totalCreditOwedCentavos = totalCreditOwed,
            )
        }

        /**
         * Combines unpaid bills and open utang that have due dates within [todayEpochDay + windowDays].
         * No lower bound so overdue items remain prominently visible until settled or skipped.
         */
        fun computeUpcomingDueItems(
            bills: List<BillOccurrenceItem>,
            debts: List<DebtWithBalance>,
            todayEpochDay: Long,
            windowDays: Int = 14,
        ): List<UpcomingDueItem> {
            val horizon = todayEpochDay + windowDays
            val dueBills = bills
                .filter { it.occurrence.status == BillOccurrenceStatus.UNPAID && it.occurrence.dueEpochDay <= horizon }
                .map { item ->
                    val isIncome = item.rule.direction == PlannedFlowDirection.INCOME
                    UpcomingDueItem(
                        id = "bill_${item.occurrence.id}",
                        title = item.rule.title,
                        subtitle = if (isIncome) "Planned income, ${item.categoryName}" else item.categoryName,
                        amountCentavos = item.occurrence.expectedAmountCentavos,
                        dueEpochDay = item.occurrence.dueEpochDay,
                        isBill = true,
                        isIncome = isIncome,
                    )
                }

            val dueDebts = debts
                .filter { it.remainingCentavos > 0L && it.debt.dueEpochDay != null && it.debt.dueEpochDay <= horizon }
                .map { item ->
                    val label = if (item.debt.direction == DebtDirection.I_OWE) "I owe" else "Owed to me"
                    UpcomingDueItem(
                        id = "debt_${item.debt.id}",
                        title = item.personName,
                        subtitle = if (item.debt.note.isNotBlank()) "$label, ${item.debt.note}" else label,
                        amountCentavos = item.remainingCentavos,
                        dueEpochDay = item.debt.dueEpochDay!!,
                        isBill = false,
                    )
                }

            return (dueBills + dueDebts).sortedBy { it.dueEpochDay }
        }

        fun computeTodaySummary(
            records: List<com.pitaka.app.domain.model.TransactionRecord>,
            todayEpochDay: Long,
            zoneId: ZoneId,
        ): TodaySummary {
            var expense = 0L
            var income = 0L
            var count = 0
            for (record in records) {
                val day = Instant.ofEpochMilli(record.occurredAtMillis).atZone(zoneId).toLocalDate().toEpochDay()
                if (day != todayEpochDay) continue
                when (record.type) {
                    TransactionType.EXPENSE -> {
                        expense += record.amountCentavos
                        count++
                    }
                    TransactionType.INCOME -> {
                        income += record.amountCentavos
                        count++
                    }
                    else -> Unit
                }
            }
            return TodaySummary(
                epochDay = todayEpochDay,
                expenseCentavos = expense,
                incomeCentavos = income,
                entryCount = count,
            )
        }

        fun computeLast7DaysSpend(
            records: List<com.pitaka.app.domain.model.TransactionRecord>,
            todayEpochDay: Long,
            zoneId: ZoneId,
        ): List<DailySpendPoint> {
            val startDay = todayEpochDay - 6L
            val expenseByDay = LongArray(7)
            val incomeByDay = LongArray(7)
            for (record in records) {
                val day = Instant.ofEpochMilli(record.occurredAtMillis).atZone(zoneId).toLocalDate().toEpochDay()
                if (day < startDay || day > todayEpochDay) continue
                val idx = (day - startDay).toInt()
                when (record.type) {
                    TransactionType.EXPENSE -> expenseByDay[idx] += record.amountCentavos
                    TransactionType.INCOME -> incomeByDay[idx] += record.amountCentavos
                    else -> Unit
                }
            }
            return (0..6).map { offset ->
                DailySpendPoint(
                    date = LocalDate.ofEpochDay(startDay + offset),
                    expenseCentavos = expenseByDay[offset],
                    incomeCentavos = incomeByDay[offset],
                )
            }
        }
    }
}
