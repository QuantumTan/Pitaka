package com.pitaka.app.ui.widget

import android.content.Context
import com.pitaka.app.PitakaApplication
import com.pitaka.app.di.AppContainer
import com.pitaka.app.domain.model.BudgetOverview
import com.pitaka.app.domain.model.DebtWithBalance
import com.pitaka.app.domain.model.SavingsOverview
import com.pitaka.app.domain.usecase.HomeOverviewData
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class WidgetDataLoader private constructor(
    private val container: AppContainer,
    val zoneId: ZoneId = ZoneId.systemDefault(),
    val today: LocalDate = LocalDate.now(zoneId),
) {
    val currentMonth: YearMonth = YearMonth.from(today)
    val todayEpochDay: Long = today.toEpochDay()

    fun isLocked(): Boolean = container.settingsRepository.appLockEnabled.value

    suspend fun loadHomeOverview(recentLimit: Int = 12): HomeOverviewData =
        container.observeHomeOverview(
            currentMonth = currentMonth,
            todayEpochDay = todayEpochDay,
            zoneId = zoneId,
            recentLimit = recentLimit,
            upcomingWindowDays = 14,
        ).first()

    suspend fun loadSavingsOverview(): SavingsOverview =
        container.observeSavingsOverview(
            currentMonth = currentMonth,
            zoneId = zoneId,
        ).first()

    suspend fun loadBudgetOverview(): BudgetOverview =
        container.observeBudgetOverview(
            yearMonth = currentMonth,
            zoneId = zoneId,
            today = today,
        ).first()

    suspend fun loadDebts(): List<DebtWithBalance> =
        container.debtRepository.observeDebtsWithBalances().first()

    companion object {
        fun from(context: Context): WidgetDataLoader? {
            val app = context.applicationContext as? PitakaApplication ?: return null
            return WidgetDataLoader(app.container)
        }
    }
}
