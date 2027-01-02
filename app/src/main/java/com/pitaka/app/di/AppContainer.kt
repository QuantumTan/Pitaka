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
import com.pitaka.app.data.media.ChallengeProofStorageManager
import com.pitaka.app.data.media.ReceiptStorageManager
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.reminders.ChallengeNotificationHelper
import com.pitaka.app.data.reminders.PitakaReminderScheduler
import com.pitaka.app.data.reminders.ReminderCheckRunner
import com.pitaka.app.data.repository.AppUpdateRepository
import com.pitaka.app.data.repository.AuthRepository
import com.pitaka.app.data.repository.BackupRepository
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.BudgetRepository
import com.pitaka.app.data.repository.ChallengeRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.LabelRepository
import com.pitaka.app.data.repository.PreferencesUpdateStore
import com.pitaka.app.data.repository.RoutineRepository
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TemplateRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.data.sync.AndroidConnectivityMonitor
import com.pitaka.app.data.sync.ChallengeRemoteDataSource
import com.pitaka.app.data.sync.ChallengeSyncManager
import com.pitaka.app.data.sync.CloudSyncManager
import com.pitaka.app.data.sync.CloudSyncWorkScheduler
import com.pitaka.app.data.sync.ConnectivityMonitor
import com.pitaka.app.data.sync.FileSyncBaseSnapshotStore
import com.pitaka.app.data.sync.FirestoreChallengeRemoteDataSource
import com.pitaka.app.data.sync.FirestoreSyncRemoteDataSource
import com.pitaka.app.data.sync.NoOpChallengeRemoteDataSource
import com.pitaka.app.data.sync.NoOpCloudSyncWorkScheduler
import com.pitaka.app.data.sync.NoOpSyncRemoteDataSource
import com.pitaka.app.data.sync.StaticConnectivityMonitor
import com.pitaka.app.data.sync.SyncBaseSnapshotStore
import com.pitaka.app.data.sync.SyncRemoteDataSource
import com.pitaka.app.data.sync.WorkManagerCloudSyncScheduler
import com.pitaka.app.ui.widget.PitakaQuickWidgetProvider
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
import com.pitaka.app.ui.challenge.ChallengeViewModel
import com.pitaka.app.ui.dues.DuesViewModel
import com.pitaka.app.ui.history.HistoryViewModel
import com.pitaka.app.ui.home.HomeViewModel
import com.pitaka.app.ui.insights.InsightsViewModel
import com.pitaka.app.ui.quickadd.QuickAddViewModel
import com.pitaka.app.ui.routines.RoutinesViewModel
import com.pitaka.app.ui.savings.SavingsViewModel
import com.pitaka.app.ui.settings.SettingsViewModel
import com.pitaka.app.ui.wallets.WalletDetailViewModel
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
    val labelRepository: LabelRepository by lazy { LabelRepository(database) }
    val challengeRepository: ChallengeRepository by lazy {
        ChallengeRepository(
            database = database,
            transactionRepository = transactionRepository,
            onDeleteProofFile = { fileName ->
                ChallengeProofStorageManager.deleteProof(appContext, fileName)
            },
        )
    }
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
    val connectivityMonitor: ConnectivityMonitor by lazy {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            StaticConnectivityMonitor(initialOnline = true)
        } else {
            AndroidConnectivityMonitor(appContext)
        }
    }
    val syncRemoteDataSource: SyncRemoteDataSource by lazy {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            NoOpSyncRemoteDataSource()
        } else {
            FirestoreSyncRemoteDataSource(appContext)
        }
    }
    val challengeRemoteDataSource: ChallengeRemoteDataSource by lazy {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            NoOpChallengeRemoteDataSource()
        } else {
            FirestoreChallengeRemoteDataSource(appContext)
        }
    }
    val challengeSyncManager: ChallengeSyncManager by lazy {
        ChallengeSyncManager(
            context = appContext,
            database = database,
            authRepository = authRepository,
            remoteDataSource = challengeRemoteDataSource,
            connectivityMonitor = connectivityMonitor,
            onPartnerActivity = { alert ->
                if (settingsRepository.challengeRemindersEnabled.value) {
                    ChallengeNotificationHelper.postActivityAlert(appContext, alert)
                }
            },
        )
    }
    val syncBaseSnapshotStore: SyncBaseSnapshotStore by lazy {
        FileSyncBaseSnapshotStore(File(appContext.filesDir, "sync"))
    }
    val cloudSyncWorkScheduler: CloudSyncWorkScheduler by lazy {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            NoOpCloudSyncWorkScheduler
        } else {
            WorkManagerCloudSyncScheduler(appContext)
        }
    }
    val cloudSyncManager: CloudSyncManager by lazy {
        CloudSyncManager(
            database = database,
            backupManager = backupManager,
            preferences = preferences,
            authRepository = authRepository,
            remoteDataSource = syncRemoteDataSource,
            baseSnapshotStore = syncBaseSnapshotStore,
            connectivityMonitor = connectivityMonitor,
            workScheduler = cloudSyncWorkScheduler,
            hasExistingUserData = ::hasExistingUserData,
            onRemoteSnapshotApplied = {
                runCatching { PitakaQuickWidgetProvider.requestUpdate(appContext) }
                runCatching {
                    PitakaReminderScheduler.syncAll(
                        context = appContext,
                        settings = settingsRepository,
                        replaceExisting = true,
                    )
                }
            },
            appVersion = BuildConfig.VERSION_NAME,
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
            settingsRepository = settingsRepository,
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
        PerformUndoUseCase(
            transactionRepository = transactionRepository,
            challengeRepository = challengeRepository,
            onChallengeSlipReverted = { challengeSyncManager.requestSyncAsync() },
        )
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
            challengeRepository = challengeRepository,
        )
    }

    suspend fun hasExistingUserData(): Boolean {
        if (database.transactionDao().countAll() > 0) return true
        val starterWalletIds = setOf(
            com.pitaka.app.data.local.StarterDataSeeder.WALLET_CASH_ID,
            com.pitaka.app.data.local.StarterDataSeeder.WALLET_GCASH_ID,
            com.pitaka.app.data.local.StarterDataSeeder.WALLET_SAVINGS_ID,
        )
        if (
            database.walletDao().getAll().any { wallet ->
                wallet.id !in starterWalletIds ||
                    wallet.openingBalanceCentavos != 0L ||
                    wallet.isArchived ||
                    wallet.excludeFromTotal ||
                    wallet.kind == com.pitaka.app.domain.model.WalletKind.CREDIT_CARD ||
                    wallet.creditLimitCentavos != null ||
                    wallet.statementDayOfMonth != null ||
                    wallet.dueDayOfMonth != null
            }
        ) {
            return true
        }
        val starterCategoryIds = setOf(
            com.pitaka.app.data.local.StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
            com.pitaka.app.data.local.StarterDataSeeder.CAT_EXPENSE_FARE_ID,
            com.pitaka.app.data.local.StarterDataSeeder.CAT_EXPENSE_SCHOOL_ID,
            com.pitaka.app.data.local.StarterDataSeeder.CAT_EXPENSE_LOAD_ID,
            com.pitaka.app.data.local.StarterDataSeeder.CAT_EXPENSE_BILLS_ID,
            com.pitaka.app.data.local.StarterDataSeeder.CAT_EXPENSE_PERSONAL_ID,
            com.pitaka.app.data.local.StarterDataSeeder.CAT_EXPENSE_OTHER_ID,
            com.pitaka.app.data.local.StarterDataSeeder.CAT_EXPENSE_TRANSFER_FEES_ID,
            com.pitaka.app.data.local.StarterDataSeeder.CAT_INCOME_ALLOWANCE_ID,
            com.pitaka.app.data.local.StarterDataSeeder.CAT_INCOME_SALARY_ID,
            com.pitaka.app.data.local.StarterDataSeeder.CAT_INCOME_SIDELINE_ID,
            com.pitaka.app.data.local.StarterDataSeeder.CAT_INCOME_GIFT_ID,
            com.pitaka.app.data.local.StarterDataSeeder.CAT_INCOME_OTHER_ID,
        )
        if (database.categoryDao().getAll().any { !it.isSystem && it.id !in starterCategoryIds }) return true
        if (database.billDao().getAllRules().isNotEmpty()) return true
        if (database.debtDao().getAllPeople().isNotEmpty()) return true
        if (database.savingsGoalDao().getAllGoals().isNotEmpty()) return true
        if (database.routineDao().getAllRules().isNotEmpty()) return true
        if (database.entryTemplateDao().getAll().isNotEmpty()) return true
        if (database.categoryBudgetDao().getAll().isNotEmpty()) return true
        if (database.labelDao().getAllLabels().isNotEmpty()) return true
        if (database.challengeDao().getAllChallenges().isNotEmpty()) return true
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
                    cloudSyncManager = cloudSyncManager,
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
                    challengeRepository = challengeRepository,
                ) as T

                modelClass.isAssignableFrom(HistoryViewModel::class.java) -> HistoryViewModel(
                    observeHistory = observeHistory,
                    transactionRepository = transactionRepository,
                    walletRepository = walletRepository,
                    feedbackBus = feedbackBus,
                    labelRepository = labelRepository,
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
                    challengeRepository = challengeRepository,
                ) as T

                modelClass.isAssignableFrom(ChallengeViewModel::class.java) -> ChallengeViewModel(
                    challengeRepository = challengeRepository,
                    walletRepository = walletRepository,
                    savingsRepository = savingsRepository,
                    settingsRepository = settingsRepository,
                    authRepository = authRepository,
                    connectivityMonitor = connectivityMonitor,
                    challengeSyncManager = challengeSyncManager,
                    feedbackBus = feedbackBus,
                ) as T

                modelClass.isAssignableFrom(WalletsViewModel::class.java) -> WalletsViewModel(
                    walletRepository = walletRepository,
                    feedbackBus = feedbackBus,
                    settingsRepository = settingsRepository,
                ) as T

                modelClass.isAssignableFrom(WalletDetailViewModel::class.java) -> WalletDetailViewModel(
                    walletRepository = walletRepository,
                    observeHistory = observeHistory,
                ) as T

                modelClass.isAssignableFrom(QuickAddViewModel::class.java) -> QuickAddViewModel(
                    walletRepository = walletRepository,
                    transactionRepository = transactionRepository,
                    settingsRepository = settingsRepository,
                    feedbackBus = feedbackBus,
                    templateRepository = templateRepository,
                    observeBudgetOverview = observeBudgetOverview,
                    debtRepository = debtRepository,
                    labelRepository = labelRepository,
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
                    cloudSyncManager = cloudSyncManager,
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
