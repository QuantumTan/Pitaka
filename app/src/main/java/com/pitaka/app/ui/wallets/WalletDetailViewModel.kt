package com.pitaka.app.ui.wallets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryFilter
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.domain.usecase.ObserveHistoryUseCase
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

data class WalletDetailUiState(
    val walletItem: WalletWithBalance? = null,
    val selectedMonth: YearMonth = YearMonth.now(),
    val entries: List<HistoryEntry> = emptyList(),
    val isLoading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
class WalletDetailViewModel(
    private val walletRepository: WalletRepository,
    private val observeHistory: ObserveHistoryUseCase,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    private val walletIdFlow = MutableStateFlow<String?>(null)
    private val selectedMonthFlow = MutableStateFlow(YearMonth.now())

    val uiState: StateFlow<WalletDetailUiState> = combine(
        walletIdFlow,
        selectedMonthFlow,
    ) { walletId, month ->
        walletId to month
    }.flatMapLatest { (walletId, month) ->
        if (walletId == null) {
            flowOf(WalletDetailUiState(selectedMonth = month, isLoading = false))
        } else {
            combine(
                walletRepository.observeWalletBalances(),
                walletRepository.observeArchivedWalletBalances(),
                observeHistory(
                    yearMonth = month,
                    filter = HistoryFilter(walletId = walletId),
                    zoneId = zoneId,
                ),
            ) { active, archived, entries ->
                val wallet = active.firstOrNull { it.wallet.id == walletId }
                    ?: archived.firstOrNull { it.wallet.id == walletId }
                WalletDetailUiState(
                    walletItem = wallet,
                    selectedMonth = month,
                    entries = entries,
                    isLoading = false,
                )
            }
        }
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = WalletDetailUiState(isLoading = true),
        )

    fun setWalletId(walletId: String) {
        if (walletIdFlow.value != walletId) {
            walletIdFlow.value = walletId
            selectedMonthFlow.value = YearMonth.now()
        }
    }

    fun previousMonth() {
        selectedMonthFlow.value = selectedMonthFlow.value.minusMonths(1)
    }

    fun nextMonth() {
        selectedMonthFlow.value = selectedMonthFlow.value.plusMonths(1)
    }
}
