package com.pitaka.app.di

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.pitaka.app.data.backup.PitakaBackupManager
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.BackupRepository
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.usecase.ObserveHistoryUseCase
import com.pitaka.app.domain.usecase.ObserveHomeOverviewUseCase
import com.pitaka.app.domain.usecase.ObserveSavingsOverviewUseCase
import com.pitaka.app.domain.usecase.PerformUndoUseCase
import com.pitaka.app.ui.app.AppViewModel
import com.pitaka.app.ui.app.UiFeedbackBus
import com.pitaka.app.ui.dues.DuesViewModel
import com.pitaka.app.ui.history.HistoryViewModel
import com.pitaka.app.ui.home.HomeViewModel
import com.pitaka.app.ui.quickadd.QuickAddViewModel
import com.pitaka.app.ui.savings.SavingsViewModel
import com.pitaka.app.ui.settings.SettingsViewModel
import com.pitaka.app.ui.wallets.WalletsViewModel

/**
 * Manual dependency container created once in [com.pitaka.app.PitakaApplication].
 * Keeps object wiring explicit and tests lightweight without annotation-processor overhead.
 */
class AppContainer(
    context: Context,
) {
    private val appContext = context.applicationContext

    val database: PitakaDatabase by lazy { PitakaDatabase.create(appContext) }
    val preferences: PitakaPreferences by lazy { PitakaPreferences(appContext) }
    val backupManager: PitakaBackupManager by lazy { PitakaBackupManager(database) }

    val walletRepository: WalletRepository by lazy { WalletRepository(database) }
    val transactionRepository: TransactionRepository by lazy { TransactionRepository(database) }
    val savingsRepository: SavingsRepository by lazy { SavingsRepository(database) }
    val billRepository: BillRepository by lazy { BillRepository(database) }
    val debtRepository: DebtRepository by lazy { DebtRepository(database) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(preferences) }
    val backupRepository: BackupRepository by lazy {
        BackupRepository(
            backupManager = backupManager,
            settingsRepository = settingsRepository,
        )
    }

    val observeHomeOverview: ObserveHomeOverviewUseCase by lazy {
        ObserveHomeOverviewUseCase(
            walletRepository = walletRepository,
            transactionRepository = transactionRepository,
            billRepository = billRepository,
            debtRepository = debtRepository,
            settingsRepository = settingsRepository,
        )
    }

    val observeHistory: ObserveHistoryUseCase by lazy {
        ObserveHistoryUseCase(transactionRepository = transactionRepository)
    }

    val observeSavingsOverview: ObserveSavingsOverviewUseCase by lazy {
        ObserveSavingsOverviewUseCase(
            savingsRepository = savingsRepository,
            transactionRepository = transactionRepository,
        )
    }

    val performUndo: PerformUndoUseCase by lazy {
        PerformUndoUseCase(transactionRepository = transactionRepository)
    }

    val feedbackBus: UiFeedbackBus by lazy { UiFeedbackBus() }

    val viewModelFactory: ViewModelProvider.Factory by lazy {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
                modelClass.isAssignableFrom(AppViewModel::class.java) -> AppViewModel(
                    settingsRepository = settingsRepository,
                    performUndoUseCase = performUndo,
                    feedbackBus = feedbackBus,
                ) as T

                modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(
                    observeHomeOverview = observeHomeOverview,
                    transactionRepository = transactionRepository,
                    settingsRepository = settingsRepository,
                    feedbackBus = feedbackBus,
                ) as T

                modelClass.isAssignableFrom(HistoryViewModel::class.java) -> HistoryViewModel(
                    observeHistory = observeHistory,
                    transactionRepository = transactionRepository,
                    walletRepository = walletRepository,
                    feedbackBus = feedbackBus,
                ) as T

                modelClass.isAssignableFrom(DuesViewModel::class.java) -> DuesViewModel(
                    billRepository = billRepository,
                    debtRepository = debtRepository,
                    walletRepository = walletRepository,
                    settingsRepository = settingsRepository,
                    feedbackBus = feedbackBus,
                ) as T

                modelClass.isAssignableFrom(SavingsViewModel::class.java) -> SavingsViewModel(
                    observeSavingsOverview = observeSavingsOverview,
                    savingsRepository = savingsRepository,
                    walletRepository = walletRepository,
                    transactionRepository = transactionRepository,
                    feedbackBus = feedbackBus,
                ) as T

                modelClass.isAssignableFrom(WalletsViewModel::class.java) -> WalletsViewModel(
                    walletRepository = walletRepository,
                    feedbackBus = feedbackBus,
                ) as T

                modelClass.isAssignableFrom(QuickAddViewModel::class.java) -> QuickAddViewModel(
                    walletRepository = walletRepository,
                    transactionRepository = transactionRepository,
                    settingsRepository = settingsRepository,
                    feedbackBus = feedbackBus,
                ) as T

                modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(
                    settingsRepository = settingsRepository,
                    backupRepository = backupRepository,
                    feedbackBus = feedbackBus,
                ) as T

                else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
