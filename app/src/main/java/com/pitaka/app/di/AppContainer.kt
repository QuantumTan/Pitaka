package com.pitaka.app.di

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.pitaka.app.BuildConfig
import com.pitaka.app.data.auth.AuthDataSource
import com.pitaka.app.data.auth.FirebaseAuthDataSource
import com.pitaka.app.data.auth.NoOpAuthDataSource
import com.pitaka.app.data.backup.PitakaBackupManager
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.media.ReceiptStorageManager
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.reminders.ReminderCheckRunner
import com.pitaka.app.data.repository.AppUpdateRepository
import com.pitaka.app.data.repository.AuthRepository
import com.pitaka.app.data.repository.BackupRepository
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.BudgetRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.PreferencesUpdateStore
import com.pitaka.app.data.repository.RoutineRepository
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TemplateRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.data.update.AndroidApkVerifier
import com.pitaka.app.data.update.ApkDownloader
import com.pitaka.app.data.update.ApkInstaller
import com.pitaka.app.data.update.GitHubReleaseUpdateSource
import com.pitaka.app.data.update.UpdateReleaseSource
import java.io.File
import com.pitaka.app.domain.usecase.ObserveBudgetOverviewUseCase
import com.pitaka.app.domain.usecase.ObserveHistoryUseCase
import com.pitaka.app.domain.usecase.ObserveHomeOverviewUseCase
import com.pitaka.app.domain.usecase.ObserveInsightsUseCase
import com.pitaka.app.domain.usecase.ObserveRoutineSuggestionsUseCase
import com.pitaka.app.domain.usecase.ObserveSavingsOverviewUseCase
import com.pitaka.app.domain.usecase.PerformUndoUseCase
import com.pitaka.app.ui.app.AppViewModel
import com.pitaka.app.ui.app.UiFeedbackBus
import com.pitaka.app.ui.auth.AuthViewModel
import com.pitaka.app.ui.dues.DuesViewModel
import com.pitaka.app.ui.history.HistoryViewModel
import com.pitaka.app.ui.home.HomeViewModel
import com.pitaka.app.ui.insights.InsightsViewModel
import com.pitaka.app.ui.quickadd.QuickAddViewModel
import com.pitaka.app.ui.routines.RoutinesViewModel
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
    val backupManager: PitakaBackupManager by lazy { PitakaBackupManager(database = database) }

    val walletRepository: WalletRepository by lazy { WalletRepository(database) }
    val transactionRepository: TransactionRepository by lazy {
        TransactionRepository(
            database = database,
            onDeleteReceiptFile = { fileName ->
                ReceiptStorageManager.deleteReceipt(appContext, fileName)
            },
        )
    }
    val savingsRepository: SavingsRepository by lazy { SavingsRepository(database) }
    val billRepository: BillRepository by lazy { BillRepository(database) }
    val debtRepository: DebtRepository by lazy { DebtRepository(database) }
    val templateRepository: TemplateRepository by lazy { TemplateRepository(database) }
    val budgetRepository: BudgetRepository by lazy { BudgetRepository(database) }
    val routineRepository: RoutineRepository by lazy { RoutineRepository(database) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(preferences) }
    val authDataSource: AuthDataSource by lazy {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            NoOpAuthDataSource()
        } else {
            FirebaseAuthDataSource(appContext)
        }
    }
    val authRepository: AuthRepository by lazy {
        AuthRepository(
            dataSource = authDataSource,
            settingsRepository = settingsRepository,
        )
    }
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

    val observeInsights: ObserveInsightsUseCase by lazy {
        ObserveInsightsUseCase(transactionRepository = transactionRepository)
    }

    val observeBudgetOverview: ObserveBudgetOverviewUseCase by lazy {
        ObserveBudgetOverviewUseCase(
            walletRepository = walletRepository,
            budgetRepository = budgetRepository,
            transactionRepository = transactionRepository,
        )
    }

    val observeRoutineSuggestions: ObserveRoutineSuggestionsUseCase by lazy {
        ObserveRoutineSuggestionsUseCase(
            transactionRepository = transactionRepository,
            routineRepository = routineRepository,
            walletRepository = walletRepository,
            settingsRepository = settingsRepository,
        )
    }

    val performUndo: PerformUndoUseCase by lazy {
        PerformUndoUseCase(transactionRepository = transactionRepository)
    }

    val feedbackBus: UiFeedbackBus by lazy { UiFeedbackBus() }

    val apkInstaller: ApkInstaller by lazy { ApkInstaller(appContext) }

    val appUpdateRepository: AppUpdateRepository by lazy {
        val releaseSource: UpdateReleaseSource = if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            object : UpdateReleaseSource {
                override suspend fun fetchLatestRelease() = Result.success(null)
            }
        } else {
            GitHubReleaseUpdateSource(repositorySlug = BuildConfig.UPDATE_GITHUB_REPO)
        }
        AppUpdateRepository(
            currentVersionName = BuildConfig.VERSION_NAME,
            releaseSource = releaseSource,
            apkDownloader = ApkDownloader(File(appContext.cacheDir, "updates")),
            preferenceStore = PreferencesUpdateStore(preferences),
            apkVerifier = AndroidApkVerifier(appContext),
            autoCheckIntervalMillis = if (BuildConfig.DEBUG) 0L else AppUpdateRepository.DEFAULT_AUTO_CHECK_INTERVAL_MILLIS,
        )
    }

    val reminderCheckRunner: ReminderCheckRunner by lazy {
        ReminderCheckRunner(
            context = appContext,
            billRepository = billRepository,
            debtRepository = debtRepository,
            savingsRepository = savingsRepository,
            settingsRepository = settingsRepository,
        )
    }

    suspend fun hasExistingUserData(): Boolean {
        if (database.transactionDao().countAll() > 0) return true
        if (database.walletDao().getAll().any { it.openingBalanceCentavos != 0L }) return true
        if (database.billDao().getAllRules().isNotEmpty()) return true
        if (database.debtDao().getAllPeople().isNotEmpty()) return true
        if (database.savingsGoalDao().getAllGoals().isNotEmpty()) return true
        return false
    }

    val viewModelFactory: ViewModelProvider.Factory by lazy {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
                modelClass.isAssignableFrom(AppViewModel::class.java) -> AppViewModel(
                    settingsRepository = settingsRepository,
                    performUndoUseCase = performUndo,
                    feedbackBus = feedbackBus,
                    appUpdateRepository = appUpdateRepository,
                    authRepository = authRepository,
                    hasExistingUserData = ::hasExistingUserData,
                ) as T

                modelClass.isAssignableFrom(AuthViewModel::class.java) -> AuthViewModel(
                    authRepository = authRepository,
                    feedbackBus = feedbackBus,
                ) as T

                modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(
                    observeHomeOverview = observeHomeOverview,
                    transactionRepository = transactionRepository,
                    settingsRepository = settingsRepository,
                    feedbackBus = feedbackBus,
                    observeBudgetOverview = observeBudgetOverview,
                    routineRepository = routineRepository,
                    observeRoutineSuggestions = observeRoutineSuggestions,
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
                    settingsRepository = settingsRepository,
                ) as T

                modelClass.isAssignableFrom(QuickAddViewModel::class.java) -> QuickAddViewModel(
                    walletRepository = walletRepository,
                    transactionRepository = transactionRepository,
                    settingsRepository = settingsRepository,
                    feedbackBus = feedbackBus,
                    templateRepository = templateRepository,
                    observeBudgetOverview = observeBudgetOverview,
                    debtRepository = debtRepository,
                ) as T

                modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(
                    settingsRepository = settingsRepository,
                    backupRepository = backupRepository,
                    feedbackBus = feedbackBus,
                    reminderCheckRunner = reminderCheckRunner,
                    walletRepository = walletRepository,
                    savingsRepository = savingsRepository,
                    transactionRepository = transactionRepository,
                    appUpdateRepository = appUpdateRepository,
                    authRepository = authRepository,
                ) as T

                modelClass.isAssignableFrom(InsightsViewModel::class.java) -> InsightsViewModel(
                    observeInsights = observeInsights,
                    walletRepository = walletRepository,
                    observeBudgetOverview = observeBudgetOverview,
                    budgetRepository = budgetRepository,
                    feedbackBus = feedbackBus,
                ) as T

                modelClass.isAssignableFrom(RoutinesViewModel::class.java) -> RoutinesViewModel(
                    routineRepository = routineRepository,
                    walletRepository = walletRepository,
                    settingsRepository = settingsRepository,
                    observeRoutineSuggestions = observeRoutineSuggestions,
                    feedbackBus = feedbackBus,
                ) as T

                else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
