package com.pitaka.app.domain.usecase

import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.BillOccurrenceItem
import com.pitaka.app.domain.model.BillOccurrenceStatus
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.DebtWithBalance
import com.pitaka.app.domain.model.LedgerOverview
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.RecentTransaction
import com.pitaka.app.domain.model.UpcomingDueItem
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.YearMonth
import java.time.ZoneId

data class HomeOverviewData(
    val overview: LedgerOverview,
    val wallets: List<WalletWithBalance>,
    val recentTransactions: List<RecentTransaction>,
    val upcomingItems: List<UpcomingDueItem>,
    val showBackupReminder: Boolean,
)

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
        val coreFlow = combine(
            walletRepository.observeWalletBalances(),
            transactionRepository.observeMonthlySummary(currentMonth, zoneId),
            transactionRepository.observeRecentTransactions(limit = recentLimit),
        ) { wallets, monthly, recent ->
            Triple(wallets, monthly, recent)
        }

        val duesFlow = combine(
            billRepository.observeBillOccurrences(),
            debtRepository.observeDebtsWithBalances(),
        ) { bills, debts ->
            bills to debts
        }

        val backupPrefsFlow = combine(
            settingsRepository.lastBackupMillis,
            settingsRepository.backupReminderDismissedAtMillis,
        ) { lastBackup, dismissedAt ->
            lastBackup to dismissedAt
        }

        return combine(coreFlow, duesFlow, backupPrefsFlow) { (wallets, monthly, recent), (bills, debts), _ ->
            val overview = computeLedgerOverview(wallets, monthly)
            val upcoming = computeUpcomingDueItems(
                bills = bills,
                debts = debts,
                todayEpochDay = todayEpochDay,
                windowDays = upcomingWindowDays,
            )
            val hasUserData = recent.isNotEmpty() ||
                overview.totalMoneyCentavos != 0L ||
                bills.isNotEmpty() ||
                debts.isNotEmpty()
            val showBackupReminder = settingsRepository.isBackupReminderDue(hasUserData = hasUserData)

            HomeOverviewData(
                overview = overview,
                wallets = wallets,
                recentTransactions = recent,
                upcomingItems = upcoming,
                showBackupReminder = showBackupReminder,
            )
        }
    }

    fun observeLedgerOverview(
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.of("UTC"),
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
            val totalSavings = wallets
                .filter { it.wallet.kind == WalletKind.SAVINGS }
                .sumOf { it.balanceCentavos }
            val everydayTotal = wallets
                .filter { it.wallet.kind != WalletKind.SAVINGS }
                .sumOf { it.balanceCentavos }
            return LedgerOverview(
                totalMoneyCentavos = everydayTotal + totalSavings,
                everydayTotalCentavos = everydayTotal,
                totalSavingsCentavos = totalSavings,
                monthlySummary = monthly,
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
                    UpcomingDueItem(
                        id = "bill_${item.occurrence.id}",
                        title = item.rule.title,
                        subtitle = item.categoryName,
                        amountCentavos = item.occurrence.expectedAmountCentavos,
                        dueEpochDay = item.occurrence.dueEpochDay,
                        isBill = true,
                    )
                }

            val dueDebts = debts
                .filter { it.remainingCentavos > 0L && it.debt.dueEpochDay != null && it.debt.dueEpochDay <= horizon }
                .map { item ->
                    val label = if (item.debt.direction == DebtDirection.I_OWE) "I owe" else "Owed to me"
                    UpcomingDueItem(
                        id = "debt_${item.debt.id}",
                        title = item.personName,
                        subtitle = if (item.debt.note.isNotBlank()) "$label · ${item.debt.note}" else label,
                        amountCentavos = item.remainingCentavos,
                        dueEpochDay = item.debt.dueEpochDay!!,
                        isBill = false,
                    )
                }

            return (dueBills + dueDebts).sortedBy { it.dueEpochDay }
        }
    }
}
