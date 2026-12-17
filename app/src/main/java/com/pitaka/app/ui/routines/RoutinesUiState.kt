package com.pitaka.app.ui.routines

import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.PendingRoutineItem
import com.pitaka.app.domain.model.RoutineRuleItem
import com.pitaka.app.domain.model.RoutineSuggestion
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import java.time.LocalDate

data class RoutinesUiState(
    val todayEpochDay: Long = LocalDate.now().toEpochDay(),
    val pendingOccurrences: List<PendingRoutineItem> = emptyList(),
    val routines: List<RoutineRuleItem> = emptyList(),
    val suggestions: List<RoutineSuggestion> = emptyList(),
    val starterPresets: List<RoutineSuggestion> = emptyList(),
    val wallets: List<WalletWithBalance> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val defaultWalletId: String? = null,
    val isLoading: Boolean = false,
) {
    val activeRoutines: List<RoutineRuleItem> =
        routines.filter { it.rule.isActive }

    val pausedRoutines: List<RoutineRuleItem> =
        routines.filter { !it.rule.isActive }

    val everydayWallets: List<WalletWithBalance> =
        wallets.filter { it.wallet.kind != WalletKind.SAVINGS }

    val missedPendingCount: Int =
        pendingOccurrences.count { it.isMissedFromPreviousDay(todayEpochDay) }

    val showStarterPresets: Boolean =
        routines.isEmpty() && suggestions.isEmpty() && starterPresets.isNotEmpty()
}
