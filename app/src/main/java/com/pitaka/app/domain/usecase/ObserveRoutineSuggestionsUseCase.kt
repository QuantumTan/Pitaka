package com.pitaka.app.domain.usecase

import com.pitaka.app.data.repository.RoutineRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.RoutineSuggestionEngine
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.RoutineSuggestion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.ZoneId

class ObserveRoutineSuggestionsUseCase(
    private val transactionRepository: TransactionRepository,
    private val routineRepository: RoutineRepository,
    private val walletRepository: WalletRepository,
    private val settingsRepository: SettingsRepository,
) {
    operator fun invoke(
        todayEpochDay: Long = LocalDate.now().toEpochDay(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        maxSuggestions: Int = RoutineSuggestionEngine.MAX_SUGGESTIONS,
    ): Flow<List<RoutineSuggestion>> {
        val today = LocalDate.ofEpochDay(todayEpochDay)
        val startMillis = today
            .minusDays(RoutineSuggestionEngine.LOOKBACK_DAYS)
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()
        val endExclusiveMillis = today
            .plusDays(1L)
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()

        val categoriesFlow = combine(
            walletRepository.observeCategories(CategoryDirection.EXPENSE),
            walletRepository.observeCategories(CategoryDirection.INCOME),
        ) { expenseCategories, incomeCategories ->
            expenseCategories + incomeCategories
        }

        return combine(
            transactionRepository.observeTransactionsInRange(startMillis, endExclusiveMillis),
            routineRepository.observeRoutineRules(),
            categoriesFlow,
            walletRepository.observeWalletBalances(),
            settingsRepository.dismissedRoutineSuggestions,
        ) { transactions, ruleItems, categories, wallets, dismissed ->
            RoutineSuggestionEngine.detect(
                transactions = transactions,
                existingRules = ruleItems.map { it.rule },
                categories = categories,
                wallets = wallets,
                dismissedSignatures = dismissed,
                todayEpochDay = todayEpochDay,
                zoneId = zoneId,
                maxSuggestions = maxSuggestions,
            )
        }
    }
}
