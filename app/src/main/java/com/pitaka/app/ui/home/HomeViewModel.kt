package com.pitaka.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.domain.usecase.ObserveHomeOverviewUseCase
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class HomeViewModel(
    observeHomeOverview: ObserveHomeOverviewUseCase,
    private val transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val feedbackBus: UiFeedbackBus,
    currentMonth: YearMonth = YearMonth.now(),
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
    zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        observeHomeOverview(
            currentMonth = currentMonth,
            todayEpochDay = todayEpochDay,
            zoneId = zoneId,
        ),
        settingsRepository.themeMode,
    ) { overviewData, themeMode ->
        HomeUiState(
            currentMonth = currentMonth,
            overview = overviewData.overview,
            wallets = overviewData.wallets,
            recentTransactions = overviewData.recentTransactions,
            upcomingItems = overviewData.upcomingItems,
            themeMode = themeMode,
            showBackupReminder = overviewData.showBackupReminder,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(currentMonth = currentMonth),
    )

    fun dismissBackupReminder() {
        settingsRepository.dismissBackupReminder()
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> = runCatching {
        transactionRepository.deleteTransaction(transactionId)
        feedbackBus.emit("Entry deleted")
    }.onFailure { error ->
        feedbackBus.emit(error.message ?: "Could not delete entry")
    }
}
