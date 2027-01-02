package com.pitaka.app.ui.app

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pitaka.app.data.reminders.PitakaReminderScheduler
import com.pitaka.app.data.security.AppLockHelper
import com.pitaka.app.di.AppContainer
import com.pitaka.app.domain.calculator.toDraft
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.ReminderKind
import com.pitaka.app.domain.model.RoutineDraft
import com.pitaka.app.domain.model.RoutineSuggestion
import com.pitaka.app.domain.model.SyncStatus
import com.pitaka.app.domain.usecase.UndoAction
import com.pitaka.app.ui.auth.AuthScreen
import com.pitaka.app.ui.auth.AuthViewModel
import com.pitaka.app.ui.challenge.ChallengeQuickLaunchAction
import com.pitaka.app.ui.challenge.ChallengeScreen
import com.pitaka.app.ui.challenge.ChallengeViewModel
import com.pitaka.app.ui.sync.SyncConflictDialog
import com.pitaka.app.ui.components.AdaptiveMaxContentWidth
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PitakaStatusBarProtection
import com.pitaka.app.ui.components.SavedEntryBar
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.tactilePress
import com.pitaka.app.ui.dues.BillsUtangSection
import com.pitaka.app.ui.dues.DuesViewModel
import com.pitaka.app.ui.history.ArchivedEntriesScreen
import com.pitaka.app.ui.history.HistoryScreen
import com.pitaka.app.ui.history.HistoryViewModel
import com.pitaka.app.ui.home.HomeScreen
import com.pitaka.app.ui.home.HomeViewModel
import com.pitaka.app.ui.insights.InsightsViewModel
import com.pitaka.app.ui.plan.PlanScreen
import com.pitaka.app.ui.plan.PlanSection
import com.pitaka.app.ui.plan.PlannedSubTab
import com.pitaka.app.ui.quickadd.QuickAddMode
import com.pitaka.app.ui.quickadd.QuickAddSheet
import com.pitaka.app.ui.quickadd.QuickAddViewModel
import com.pitaka.app.ui.routines.RoutinesViewModel
import com.pitaka.app.ui.savings.SavingsViewModel
import com.pitaka.app.ui.settings.SettingsScreen
import com.pitaka.app.ui.settings.SettingsViewModel
import com.pitaka.app.ui.stats.StatsOutlookSnapshot
import com.pitaka.app.ui.stats.StatsScreen
import com.pitaka.app.ui.stats.StatsSection
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import com.pitaka.app.ui.wallets.OpeningBalancesSheet
import com.pitaka.app.ui.wallets.WalletDetailScreen
import com.pitaka.app.ui.wallets.WalletDetailViewModel
import com.pitaka.app.ui.wallets.WalletsScreen
import com.pitaka.app.ui.wallets.WalletsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import kotlin.math.roundToInt

val LocalSuppressNextAppLock = staticCompositionLocalOf<() -> Unit> { {} }

enum class PitakaTab(
    val label: String,
    val dockLabel: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
) {
    HOME("Home", "Home", Icons.Outlined.Home, Icons.Filled.Home),
    LEDGER("Ledger", "Ledger", Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
    PLAN("Plan", "Plan", Icons.AutoMirrored.Outlined.EventNote, Icons.AutoMirrored.Filled.EventNote),
    STATS("Stats", "Stats", Icons.Outlined.BarChart, Icons.Filled.BarChart),
}

private enum class RootDestination {
    MAIN,
    WALLETS,
    WALLET_DETAIL,
    ARCHIVED_ENTRIES,
    CHALLENGE_JAR,
    SETTINGS,
    AUTH,
}

private data class RootNavState(
    val destination: RootDestination,
    val depth: Int,
)

@Composable
fun PitakaApp(
    container: AppContainer,
    appViewModel: AppViewModel,
    requestedTab: PitakaTab? = null,
    onTabRequestConsumed: () -> Unit = {},
    requestedNavTarget: NotificationNavTarget? = null,
    onNavTargetConsumed: () -> Unit = {},
    isLocked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val factory = container.viewModelFactory
    val snackbarHostState = remember { SnackbarHostState() }
    val reducedMotion = rememberReducedMotionEnabled()
    val context = LocalContext.current
    val accessibilityManager = LocalAccessibilityManager.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val saveableStateHolder = rememberSaveableStateHolder()

    val homeViewModel: HomeViewModel = viewModel(factory = factory)
    val historyViewModel: HistoryViewModel = viewModel(factory = factory)
    val duesViewModel: DuesViewModel = viewModel(factory = factory)
    val routinesViewModel: RoutinesViewModel = viewModel(factory = factory)
    val savingsViewModel: SavingsViewModel = viewModel(factory = factory)
    val insightsViewModel: InsightsViewModel = viewModel(factory = factory)

    val homeListState = rememberLazyListState()
    val ledgerListState = rememberLazyListState()
    val planListState = rememberLazyListState()
    val statsListState = rememberLazyListState()

    var canUseLock by remember(context) { mutableStateOf(false) }
    var lockCheckNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(context, lockCheckNonce) {
        canUseLock = withContext(Dispatchers.Default) {
            AppLockHelper.canAuthenticate(context)
        }
    }

    val updateState by appViewModel.updateState.collectAsStateWithLifecycle()
    val pendingInstallConfirmIntent by appViewModel.pendingInstallConfirmIntent.collectAsStateWithLifecycle()
    val syncStatus by appViewModel.syncStatus.collectAsStateWithLifecycle()
    val isResolvingSyncConflict by appViewModel.isResolvingSyncConflict.collectAsStateWithLifecycle()
    val syncConflictDismissed by appViewModel.syncConflictDismissed.collectAsStateWithLifecycle()

    LaunchedEffect(appViewModel) {
        appViewModel.checkForUpdatesIfDue(
            canInstallPackages = container.apkInstaller::canRequestPackageInstalls,
        )
    }

    AutoLaunchReadyUpdateEffect(
        updateState = updateState,
        onAutoLaunchInstall = {
            appViewModel.installReadyUpdate(container.apkInstaller)
        },
    )

    LaunchedEffect(pendingInstallConfirmIntent, isLocked) {
        if (isLocked) return@LaunchedEffect
        val confirmIntent = pendingInstallConfirmIntent ?: return@LaunchedEffect
        appViewModel.consumePendingInstallConfirmIntent()
        appViewModel.suppressNextAutoLock()
        val launchIntent = Intent(confirmIntent).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching {
            context.startActivity(launchIntent)
        }.onFailure { error ->
            appViewModel.clearAutoLockSuppression()
            appViewModel.reportInstallLaunchFailure(error)
        }
    }

    LifecycleResumeEffect(Unit) {
        lockCheckNonce++
        homeViewModel.refreshDate()
        duesViewModel.refreshDate()
        routinesViewModel.refreshRoutines()
        savingsViewModel.refreshMonth()
        if (appViewModel.updateState.value is AppUpdateState.NeedsInstallPermission &&
            container.apkInstaller.canRequestPackageInstalls()
        ) {
            appViewModel.onInstallPermissionGranted()
        }
        onPauseOrDispose {}
    }

    LaunchedEffect(lifecycleOwner, homeViewModel, historyViewModel, duesViewModel, savingsViewModel) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { homeViewModel.uiState.collect {} }
            // Let Home claim the initial frame, then keep sibling tab flows warm off the main thread.
            delay(150L)
            launch { historyViewModel.uiState.collect {} }
            launch { duesViewModel.uiState.collect {} }
            launch { savingsViewModel.uiState.collect {} }
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(PitakaTab.HOME) }
    var pushedStackNames by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var requestedStatsSection by remember { mutableStateOf<StatsSection?>(null) }
    var requestedStatsMonth by remember { mutableStateOf<YearMonth?>(null) }
    var requestedHistoryMonth by remember { mutableStateOf<YearMonth?>(null) }
    var requestedHistoryCategoryId by remember { mutableStateOf<String?>(null) }
    var requestedHistoryEpochDay by remember { mutableStateOf<Long?>(null) }
    var requestedPlanSection by remember { mutableStateOf<PlanSection?>(null) }
    var requestedPlannedSubTab by remember { mutableStateOf<PlannedSubTab?>(null) }
    var requestedDebtDirection by remember { mutableStateOf<DebtDirection?>(null) }
    var quickAddInitialMode by rememberSaveable { mutableStateOf<QuickAddMode?>(null) }
    var quickAddWalletIdOverride by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedWalletDetailId by rememberSaveable { mutableStateOf<String?>(null) }
    var requestedHistoryWalletId by remember { mutableStateOf<String?>(null) }
    var requestedHistoryWalletMonth by remember { mutableStateOf<YearMonth?>(null) }
    var showOpeningBalancesSheet by rememberSaveable { mutableStateOf(false) }
    var pendingRoutineDraft by remember { mutableStateOf<RoutineDraft?>(null) }
    var pendingChallengeQuickAction by remember { mutableStateOf<ChallengeQuickLaunchAction?>(null) }
    var pendingChallengeTargetId by remember { mutableStateOf<String?>(null) }

    var activeReceiptSlip by remember { mutableStateOf<PrintedReceiptSlip?>(null) }
    var activeReceiptUndo by remember { mutableStateOf<UndoAction?>(null) }
    var isDraggingReceiptSlip by remember(activeReceiptSlip?.id) { mutableStateOf(false) }
    var mainBottomBarHeight by remember { mutableStateOf<Dp?>(null) }

    fun pushDestination(destination: RootDestination) {
        if (destination == RootDestination.MAIN) {
            pushedStackNames = emptyList()
        } else if (pushedStackNames.lastOrNull() != destination.name) {
            pushedStackNames = pushedStackNames + destination.name
        }
    }

    fun openOrPopToDestination(destination: RootDestination) {
        val existingIndex = pushedStackNames.lastIndexOf(destination.name)
        if (existingIndex >= 0) {
            pushedStackNames = pushedStackNames.take(existingIndex + 1)
        } else {
            pushDestination(destination)
        }
    }

    fun popDestination() {
        if (pushedStackNames.isNotEmpty()) {
            pushedStackNames = pushedStackNames.dropLast(1)
        } else if (selectedTab != PitakaTab.HOME) {
            selectedTab = PitakaTab.HOME
        }
    }

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            selectedTab = requestedTab
            pushedStackNames = emptyList()
            onTabRequestConsumed()
        }
    }

    LaunchedEffect(requestedNavTarget) {
        val target = requestedNavTarget ?: return@LaunchedEffect
        pushedStackNames = emptyList()
        if (target.openChallengeJar) {
            pendingChallengeTargetId = target.challengeId
            pushDestination(RootDestination.CHALLENGE_JAR)
        } else if (target.openInsights) {
            requestedStatsSection = StatsSection.CASHFLOW
            requestedStatsMonth = YearMonth.now()
            selectedTab = PitakaTab.STATS
        } else {
            target.tab?.let { selectedTab = it }
            if (target.planSection != null) {
                selectedTab = PitakaTab.PLAN
                requestedPlanSection = target.planSection
                requestedPlannedSubTab = target.plannedSubTab
                requestedDebtDirection = target.debtDirection
            } else if (target.duesSection != null) {
                selectedTab = PitakaTab.PLAN
                requestedPlanSection = when (target.duesSection) {
                    BillsUtangSection.UTANG -> PlanSection.UTANG
                    BillsUtangSection.BILLS, BillsUtangSection.TIMELINE -> PlanSection.PLANNED
                }
                requestedPlannedSubTab = when (target.duesSection) {
                    BillsUtangSection.BILLS -> PlannedSubTab.BILLS
                    BillsUtangSection.TIMELINE -> PlannedSubTab.TIMELINE
                    BillsUtangSection.UTANG -> null
                }
                requestedDebtDirection = target.debtDirection
            }
            if (target.openQuickAdd) {
                selectedTab = PitakaTab.HOME
                activeReceiptSlip = null
                quickAddInitialMode = QuickAddMode.EXPENSE
            }
        }
        onNavTargetConsumed()
    }

    LaunchedEffect(activeReceiptSlip?.id, activeReceiptUndo != null, isDraggingReceiptSlip) {
        val currentId = activeReceiptSlip?.id ?: return@LaunchedEffect
        if (isDraggingReceiptSlip) return@LaunchedEffect
        val baseDwellMs = if (activeReceiptUndo != null) 4_500L else 3_600L
        val dwellMs = accessibilityManager?.calculateRecommendedTimeoutMillis(
            originalTimeoutMillis = baseDwellMs,
            containsIcons = true,
            containsText = true,
            containsControls = activeReceiptUndo != null,
        ) ?: baseDwellMs
        delay(dwellMs)
        if (activeReceiptSlip?.id == currentId && !isDraggingReceiptSlip) {
            activeReceiptSlip = null
            activeReceiptUndo = null
        }
    }

    LaunchedEffect(appViewModel) {
        var snackbarJob: Job? = null
        withContext(Dispatchers.Main.immediate) {
            appViewModel.feedbackEvents.collect { event ->
                when (event) {
                    is FeedbackEvent.ShowMessage -> {
                        if (event.receiptSlip != null) {
                            snackbarJob?.cancel()
                            snackbarHostState.currentSnackbarData?.dismiss()
                            activeReceiptSlip = event.receiptSlip
                            activeReceiptUndo = event.undoAction
                        } else {
                            activeReceiptSlip = null
                            activeReceiptUndo = null
                            snackbarJob?.cancel()
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarJob = launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = event.message,
                                    actionLabel = if (event.undoAction != null) "Undo" else null,
                                    duration = SnackbarDuration.Short,
                                )
                                if (result == SnackbarResult.ActionPerformed && event.undoAction != null) {
                                    appViewModel.performUndo(event.undoAction)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val rootDestination = pushedStackNames.lastOrNull()
        ?.let { name -> runCatching { RootDestination.valueOf(name) }.getOrNull() }
        ?: RootDestination.MAIN
    val rootNavState = RootNavState(
        destination = rootDestination,
        depth = pushedStackNames.size,
    )

    BackHandler(enabled = !isLocked && (pushedStackNames.isNotEmpty() || selectedTab != PitakaTab.HOME)) {
        popDestination()
    }

    CompositionLocalProvider(
        LocalSuppressNextAppLock provides appViewModel::suppressNextAutoLock,
    ) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        AnimatedContent(
            targetState = rootNavState,
            contentKey = { it.destination },
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val isForward = targetState.depth >= initialState.depth
                    val enter = slideInHorizontally(
                        animationSpec = tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo),
                        initialOffsetX = { full ->
                            if (isForward) (full * 0.08f).roundToInt() else -(full * 0.04f).roundToInt()
                        },
                    ) + fadeIn(tween(140, easing = PitakaMotion.EaseOutExpo))
                    val exit = slideOutHorizontally(
                        animationSpec = tween(PitakaMotion.ExitMs, easing = PitakaMotion.EaseOutExpo),
                        targetOffsetX = { full ->
                            if (isForward) -(full * 0.04f).roundToInt() else (full * 0.08f).roundToInt()
                        },
                    ) + fadeOut(tween(110, easing = PitakaMotion.EaseOutExpo))
                    enter togetherWith exit
                }
            },
            label = "rootDestinationTransition",
        ) { navState ->
            when (navState.destination) {
                RootDestination.SETTINGS -> {
                    val settingsViewModel: SettingsViewModel = viewModel(factory = factory)
                    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
                    SettingsScreen(
                        themeMode = settingsState.themeMode,
                        themePalette = settingsState.themePalette,
                        appLockEnabled = settingsState.appLockEnabled,
                        canUseAppLock = canUseLock,
                        hideInRecents = settingsState.hideInRecents,
                        lastBackupMillis = settingsState.lastBackupMillis,
                        reminders = settingsState.reminders,
                        onBack = ::popDestination,
                        onSelectThemeMode = settingsViewModel::setThemeMode,
                        onSelectThemePalette = settingsViewModel::setThemePalette,
                        onToggleAppLock = settingsViewModel::setAppLockEnabled,
                        onToggleHideInRecents = settingsViewModel::setHideInRecents,
                        onToggleReminder = { kind, enabled ->
                            settingsViewModel.setReminderEnabled(kind, enabled)
                            scheduleReminder(
                                context = context,
                                kind = kind,
                                enabled = enabled,
                                hour = when (kind) {
                                    ReminderKind.BILLS -> settingsState.reminders.billReminderHour
                                    ReminderKind.UTANG -> settingsState.reminders.utangReminderHour
                                    ReminderKind.DAILY_NUDGE -> settingsState.reminders.dailyNudgeHour
                                    ReminderKind.WEEKLY_RECAP -> settingsState.reminders.weeklyRecapHour
                                    ReminderKind.SAVINGS_DEADLINE -> settingsState.reminders.savingsReminderHour
                                    ReminderKind.CHALLENGE_JAR -> settingsState.reminders.challengeReminderHour
                                },
                            )
                        },
                        onSelectReminderHour = { kind, hour ->
                            settingsViewModel.setReminderHour(kind, hour)
                            val enabled = when (kind) {
                                ReminderKind.BILLS -> settingsState.reminders.billRemindersEnabled
                                ReminderKind.UTANG -> settingsState.reminders.utangRemindersEnabled
                                ReminderKind.DAILY_NUDGE -> settingsState.reminders.dailyNudgeEnabled
                                ReminderKind.WEEKLY_RECAP -> settingsState.reminders.weeklyRecapEnabled
                                ReminderKind.SAVINGS_DEADLINE -> settingsState.reminders.savingsRemindersEnabled
                                ReminderKind.CHALLENGE_JAR -> settingsState.reminders.challengeRemindersEnabled
                            }
                            scheduleReminder(
                                context = context,
                                kind = kind,
                                enabled = enabled,
                                hour = hour,
                            )
                        },
                        onCheckRemindersNow = settingsViewModel::checkDueRemindersNow,
                        onSendTestNotification = settingsViewModel::sendTestNotification,
                        showLoggingStreak = settingsState.showLoggingStreak,
                        onToggleShowLoggingStreak = settingsViewModel::setShowLoggingStreak,
                        profileDisplayName = settingsState.profileDisplayName,
                        profileTagline = settingsState.profileTagline,
                        profileAvatarToneIndex = settingsState.profileAvatarToneIndex,
                        memberSinceMillis = settingsState.memberSinceMillis,
                        walletCount = settingsState.walletCount,
                        goalsCount = settingsState.goalsCount,
                        loggingStreakDays = settingsState.loggingStreakDays,
                        expenseCategories = settingsState.expenseCategories,
                        incomeCategories = settingsState.incomeCategories,
                        onCreateCategory = settingsViewModel::createCategory,
                        onUpdateCategory = settingsViewModel::updateCategory,
                        onDeleteCategory = settingsViewModel::deleteCategory,
                        onUpdateProfile = settingsViewModel::updateProfile,
                        onOpenWallets = { pushDestination(RootDestination.WALLETS) },
                        onOpenSavings = {
                            pushedStackNames = emptyList()
                            requestedPlanSection = PlanSection.ALKANSYA
                            selectedTab = PitakaTab.PLAN
                        },
                        onBuildBackupJson = settingsViewModel::buildBackupJson,
                        onMarkBackupSaved = settingsViewModel::markBackupSaved,
                        onRestoreBackupJson = settingsViewModel::restoreBackupJson,
                        onBuildCsvExport = settingsViewModel::buildCsvExport,
                        onNotify = settingsViewModel::postMessage,
                        isBackupBusy = settingsState.isBackupBusy,
                        backupStatusError = settingsState.backupStatusError,
                        pendingRestoreJson = settingsState.pendingRestoreJson,
                        onSaveBackupJsonToUri = settingsViewModel::saveBackupJsonToUri,
                        onLoadBackupForRestoreFromUri = settingsViewModel::loadBackupForRestoreFromUri,
                        onExportTransactionsCsvToUri = settingsViewModel::exportTransactionsCsvToUri,
                        onConfirmPendingRestore = settingsViewModel::confirmPendingRestore,
                        onDismissPendingRestore = settingsViewModel::dismissPendingRestore,
                        appVersionName = settingsState.appVersionName,
                        updateState = settingsState.updateState,
                        onCheckForUpdates = settingsViewModel::checkForUpdates,
                        authSessionState = settingsState.authSessionState,
                        isAuthAvailable = settingsState.isAuthAvailable,
                        onOpenAuth = { pushDestination(RootDestination.AUTH) },
                        onSignOut = settingsViewModel::signOut,
                        syncStatus = settingsState.syncStatus,
                        onSyncNow = settingsViewModel::syncNow,
                        onResolveSyncConflict = appViewModel::reopenSyncConflictDialog,
                        onRefreshToday = settingsViewModel::refreshToday,
                    )
                }

                RootDestination.AUTH -> {
                    val authViewModel: AuthViewModel = viewModel(factory = factory)
                    AuthScreen(
                        viewModel = authViewModel,
                        showContinueOffline = false,
                        onBack = ::popDestination,
                        onAuthSuccess = ::popDestination,
                    )
                }

                RootDestination.WALLETS -> {
                    val walletsViewModel: WalletsViewModel = viewModel(factory = factory)
                    val walletsState by walletsViewModel.uiState.collectAsStateWithLifecycle()
                    WalletsScreen(
                        state = walletsState,
                        onBack = ::popDestination,
                        onOpenTransfer = {
                            activeReceiptSlip = null
                            quickAddWalletIdOverride = null
                            quickAddInitialMode = QuickAddMode.TRANSFER
                        },
                        onOpenBatchOpeningBalances = { showOpeningBalancesSheet = true },
                        onCreateWallet = walletsViewModel::createWallet,
                        onCreateWalletExtended = walletsViewModel::createWallet,
                        onUpdateWalletDetails = walletsViewModel::updateWalletDetails,
                        onUpdateWalletDetailsExtended = walletsViewModel::updateWalletDetails,
                        onSetWalletArchived = walletsViewModel::setWalletArchived,
                        onSetDefaultWallet = walletsViewModel::setDefaultWallet,
                        onUpdateOpeningBalance = walletsViewModel::updateOpeningBalance,
                        onAdjustBalance = walletsViewModel::adjustWalletBalance,
                        onOpenWalletDetail = { walletId ->
                            selectedWalletDetailId = walletId
                            pushDestination(RootDestination.WALLET_DETAIL)
                        },
                    )
                }

                RootDestination.WALLET_DETAIL -> {
                    val walletDetailViewModel: WalletDetailViewModel = viewModel(factory = factory)
                    val targetWalletId = selectedWalletDetailId
                    LaunchedEffect(targetWalletId) {
                        if (targetWalletId != null) {
                            walletDetailViewModel.setWalletId(targetWalletId)
                        }
                    }
                    val detailState by walletDetailViewModel.uiState.collectAsStateWithLifecycle()
                    WalletDetailScreen(
                        state = detailState,
                        onBack = ::popDestination,
                        onPreviousMonth = walletDetailViewModel::previousMonth,
                        onNextMonth = walletDetailViewModel::nextMonth,
                        onAddEntry = { walletId ->
                            activeReceiptSlip = null
                            quickAddWalletIdOverride = walletId
                            quickAddInitialMode = QuickAddMode.EXPENSE
                        },
                        onOpenTransfer = {
                            activeReceiptSlip = null
                            quickAddWalletIdOverride = null
                            quickAddInitialMode = QuickAddMode.TRANSFER
                        },
                        onManageWallets = { openOrPopToDestination(RootDestination.WALLETS) },
                        onOpenInLedger = { walletId, month ->
                            requestedHistoryMonth = null
                            requestedHistoryCategoryId = null
                            requestedHistoryEpochDay = null
                            requestedHistoryWalletId = walletId
                            requestedHistoryWalletMonth = month
                            pushedStackNames = emptyList()
                            selectedTab = PitakaTab.LEDGER
                        },
                    )
                }

                RootDestination.ARCHIVED_ENTRIES -> {
                    val archivedState by historyViewModel.archivedUiState.collectAsStateWithLifecycle()
                    val todayEpochDay by homeViewModel.todayEpochDay.collectAsStateWithLifecycle()
                    ArchivedEntriesScreen(
                        state = archivedState,
                        onBack = ::popDestination,
                        onRestoreTransaction = historyViewModel::restoreArchivedTransaction,
                        onRestoreTransferGroup = historyViewModel::restoreArchivedTransferGroup,
                        onPermanentlyDeleteTransaction = historyViewModel::permanentlyDeleteArchivedTransaction,
                        onPermanentlyDeleteTransferGroup = historyViewModel::permanentlyDeleteArchivedTransferGroup,
                        onPermanentlyDeleteAll = historyViewModel::permanentlyDeleteAllArchived,
                        todayEpochDay = todayEpochDay,
                    )
                }

                RootDestination.CHALLENGE_JAR -> {
                    val challengeViewModel: ChallengeViewModel = viewModel(factory = factory)
                    val targetChallengeId = pendingChallengeTargetId
                    LaunchedEffect(targetChallengeId) {
                        if (!targetChallengeId.isNullOrBlank()) {
                            challengeViewModel.selectChallenge(targetChallengeId)
                            pendingChallengeTargetId = null
                        }
                    }
                    val challengeState by challengeViewModel.uiState.collectAsStateWithLifecycle()
                    ChallengeScreen(
                        state = challengeState,
                        onBack = ::popDestination,
                        onOpenAuth = { pushDestination(RootDestination.AUTH) },
                        onSelectChallenge = challengeViewModel::selectChallenge,
                        onSelectFilter = challengeViewModel::selectFilter,
                        onSyncNow = challengeViewModel::syncNow,
                        onRetryProofDownload = challengeViewModel::retryProofDownload,
                        onCreateChallenge = challengeViewModel::createChallenge,
                        onJoinChallengeByCode = challengeViewModel::joinChallengeByCode,
                        onEnableSharing = challengeViewModel::enableSharing,
                        onLogSlip = challengeViewModel::logSlip,
                        onSettlePendingSlips = challengeViewModel::settlePendingSlips,
                        onDeleteSlip = challengeViewModel::deleteSlip,
                        onUpsertRule = challengeViewModel::upsertRule,
                        onDeleteRule = challengeViewModel::deleteRule,
                        onUpdateChallengeSettings = challengeViewModel::updateChallengeSettings,
                        onArchiveChallenge = challengeViewModel::archiveChallenge,
                        onNotify = challengeViewModel::notifyMessage,
                        onScreenVisible = challengeViewModel::onScreenVisible,
                        initialQuickAction = pendingChallengeQuickAction,
                        onQuickActionConsumed = { pendingChallengeQuickAction = null },
                    )
                }

                RootDestination.MAIN -> {
                    saveableStateHolder.SaveableStateProvider("root_main") {
                        MainTabShell(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it },
                            onBottomBarHeightChanged = { mainBottomBarHeight = it },
                            homeViewModel = homeViewModel,
                            historyViewModel = historyViewModel,
                            duesViewModel = duesViewModel,
                            routinesViewModel = routinesViewModel,
                            savingsViewModel = savingsViewModel,
                            insightsViewModel = insightsViewModel,
                            homeListState = homeListState,
                            ledgerListState = ledgerListState,
                            planListState = planListState,
                            statsListState = statsListState,
                            saveableStateHolder = saveableStateHolder,
                            requestedHistoryMonth = requestedHistoryMonth,
                            requestedHistoryCategoryId = requestedHistoryCategoryId,
                            onHistoryMonthConsumed = {
                                requestedHistoryMonth = null
                                requestedHistoryCategoryId = null
                            },
                            requestedHistoryEpochDay = requestedHistoryEpochDay,
                            onHistoryDayConsumed = { requestedHistoryEpochDay = null },
                            requestedHistoryWalletId = requestedHistoryWalletId,
                            requestedHistoryWalletMonth = requestedHistoryWalletMonth,
                            onHistoryWalletConsumed = {
                                requestedHistoryWalletId = null
                                requestedHistoryWalletMonth = null
                            },
                            onOpenHistoryForDay = { epochDay ->
                                requestedHistoryEpochDay = epochDay
                                selectedTab = PitakaTab.LEDGER
                            },
                            onOpenHistoryForCategory = { month, categoryId ->
                                requestedHistoryMonth = month
                                requestedHistoryCategoryId = categoryId
                                selectedTab = PitakaTab.LEDGER
                            },
                            onOpenHistoryForMonth = { month ->
                                requestedHistoryMonth = month
                                requestedHistoryCategoryId = null
                                selectedTab = PitakaTab.LEDGER
                            },
                            onOpenPlan = { section, subTab ->
                                requestedPlanSection = section
                                requestedPlannedSubTab = subTab
                                selectedTab = PitakaTab.PLAN
                            },
                            requestedPlanSection = requestedPlanSection,
                            requestedPlannedSubTab = requestedPlannedSubTab,
                            requestedDebtDirection = requestedDebtDirection,
                            onPlanNavConsumed = {
                                requestedPlanSection = null
                                requestedPlannedSubTab = null
                            },
                            onDebtDirectionConsumed = {
                                requestedDebtDirection = null
                            },
                            pendingRoutineDraft = pendingRoutineDraft,
                            onPendingRoutineDraftConsumed = { pendingRoutineDraft = null },
                            requestedStatsSection = requestedStatsSection,
                            requestedStatsMonth = requestedStatsMonth,
                            onStatsSectionConsumed = {
                                requestedStatsSection = null
                            },
                            onStatsMonthConsumed = {
                                requestedStatsMonth = null
                            },
                            container = container,
                            reducedMotion = reducedMotion,
                            onOpenQuickAdd = {
                                activeReceiptSlip = null
                                quickAddInitialMode = QuickAddMode.EXPENSE
                            },
                            onOpenQuickTransfer = {
                                activeReceiptSlip = null
                                quickAddInitialMode = QuickAddMode.TRANSFER
                            },
                            onOpenWallets = { pushDestination(RootDestination.WALLETS) },
                            onOpenWalletDetail = { walletId ->
                                selectedWalletDetailId = walletId
                                pushDestination(RootDestination.WALLET_DETAIL)
                            },
                            onOpenArchivedEntries = { pushDestination(RootDestination.ARCHIVED_ENTRIES) },
                            onOpenChallenge = { action ->
                                pendingChallengeQuickAction = action
                                pushDestination(RootDestination.CHALLENGE_JAR)
                            },
                            onOpenSettings = { pushDestination(RootDestination.SETTINGS) },
                            onOpenStats = { initialMonth, section ->
                                requestedStatsSection = section
                                requestedStatsMonth = initialMonth
                                selectedTab = PitakaTab.STATS
                            },
                            onSetUpRoutineSuggestion = { suggestion ->
                                pendingRoutineDraft = suggestion.toDraft()
                                requestedPlanSection = PlanSection.PLANNED
                                requestedPlannedSubTab = PlannedSubTab.ROUTINES
                                selectedTab = PitakaTab.PLAN
                            },
                            onOpenSetupBalances = { showOpeningBalancesSheet = true },
                            syncNeedsAttention = syncStatus is SyncStatus.NeedsConflictResolution ||
                                syncStatus is SyncStatus.Error,
                        )
                    }
                }
            }
        }

        PitakaStatusBarProtection(
            modifier = Modifier.align(Alignment.TopCenter),
        )

        RootFeedbackOverlay(
            isMainDestination = rootDestination == RootDestination.MAIN,
            bottomBarHeightProvider = { mainBottomBarHeight },
            snackbarHostState = snackbarHostState,
            activeReceiptSlip = activeReceiptSlip,
            hasUndo = activeReceiptUndo != null,
            reducedMotion = reducedMotion,
            onUndo = {
                val undo = activeReceiptUndo
                activeReceiptSlip = null
                activeReceiptUndo = null
                isDraggingReceiptSlip = false
                if (undo != null) {
                    scope.launch { appViewModel.performUndo(undo) }
                }
            },
            onDismiss = {
                activeReceiptSlip = null
                activeReceiptUndo = null
                isDraggingReceiptSlip = false
            },
            onDragStateChange = { dragging ->
                isDraggingReceiptSlip = dragging
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    val quickAddMode = quickAddInitialMode
    if (!isLocked && quickAddMode != null) {
        val quickAddViewModel: QuickAddViewModel = viewModel(factory = factory)
        LaunchedEffect(quickAddMode) {
            quickAddViewModel.refreshMonth()
        }
        val quickAddState by quickAddViewModel.uiState.collectAsStateWithLifecycle()
        val liveTodayEpochDay by homeViewModel.todayEpochDay.collectAsStateWithLifecycle()
        QuickAddSheet(
            initialMode = quickAddMode,
            wallets = quickAddState.wallets,
            defaultWalletId = quickAddWalletIdOverride ?: quickAddState.defaultWalletId,
            expenseCategories = quickAddState.expenseCategories,
            incomeCategories = quickAddState.incomeCategories,
            expenseTemplates = quickAddState.expenseTemplates,
            incomeTemplates = quickAddState.incomeTemplates,
            budgetsByCategoryId = quickAddState.budgetsByCategoryId,
            todayEpochDay = liveTodayEpochDay,
            onDismiss = {
                quickAddViewModel.discardPendingReceipt(context)
                quickAddWalletIdOverride = null
                quickAddInitialMode = null
            },
            onSaveExpense = quickAddViewModel::saveExpense,
            onSaveExpenseWithKkbSplit = quickAddViewModel::saveExpenseWithKkbSplit,
            onSaveIncome = quickAddViewModel::saveIncome,
            onSaveTransfer = quickAddViewModel::saveTransfer,
            onCreateCategory = quickAddViewModel::createCategory,
            onSaveTemplate = quickAddViewModel::saveTemplate,
            onDeleteTemplate = quickAddViewModel::deleteTemplate,
            onTemplateUsed = quickAddViewModel::markTemplateUsed,
            onPendingReceiptChanged = quickAddViewModel::setPendingReceiptFileName,
        )
    }

    if (!isLocked && showOpeningBalancesSheet) {
        val walletsViewModel: WalletsViewModel = viewModel(factory = factory)
        val walletsState by walletsViewModel.uiState.collectAsStateWithLifecycle()
        OpeningBalancesSheet(
            wallets = walletsState.wallets,
            isLoading = walletsState.isLoading,
            onDismiss = { showOpeningBalancesSheet = false },
            onSaveAll = walletsViewModel::saveOpeningBalancesBatch,
        )
    }

    val activeSyncConflict = (syncStatus as? SyncStatus.NeedsConflictResolution)?.conflict
    if (!isLocked && activeSyncConflict != null && !syncConflictDismissed) {
        SyncConflictDialog(
            conflict = activeSyncConflict,
            isResolving = isResolvingSyncConflict,
            onResolve = appViewModel::resolveSyncConflict,
            onDismiss = appViewModel::dismissSyncConflictDialog,
        )
    }

    if (!isLocked) {
        AppUpdateDialog(
            state = updateState,
            onUpdateNow = {
                appViewModel.startUpdateDownload(
                    canInstallPackages = container.apkInstaller::canRequestPackageInstalls,
                )
            },
            onLater = {
                val versionToDismiss = when (val current = updateState) {
                    is AppUpdateState.Available -> current.update.versionName
                    is AppUpdateState.NeedsInstallPermission -> current.update.versionName
                    is AppUpdateState.ReadyToInstall -> current.update.versionName
                    is AppUpdateState.Installing -> current.update.versionName
                    else -> null
                }
                if (versionToDismiss != null) {
                    appViewModel.dismissUpdatePrompt(versionToDismiss)
                }
            },
            onCancelDownload = appViewModel::cancelUpdateDownload,
            onOpenInstallPermissionSettings = {
                appViewModel.suppressNextAutoLock()
                runCatching {
                    context.startActivity(container.apkInstaller.createUnknownSourcesSettingsIntent())
                }.onFailure {
                    appViewModel.clearAutoLockSuppression()
                    appViewModel.postMessage("Open Android settings to allow installing updates for Pitaka")
                }
            },
            onInstallNow = {
                appViewModel.installReadyUpdate(container.apkInstaller)
            },
            onCancelInstall = {
                appViewModel.cancelInstallingUpdate(container.apkInstaller)
            },
            onRetryInstall = {
                appViewModel.installReadyUpdate(container.apkInstaller)
            },
            onOpenBackup = {
                appViewModel.dismissUpdateError()
                pushDestination(RootDestination.SETTINGS)
            },
            onRetry = {
                val err = updateState as? AppUpdateState.Error
                if (err?.canRetryDownload == true) {
                    appViewModel.startUpdateDownload(
                        canInstallPackages = container.apkInstaller::canRequestPackageInstalls,
                    )
                } else {
                    appViewModel.checkForUpdatesManually()
                }
            },
            onDismissError = appViewModel::dismissUpdateError,
        )
    }
    }
}

@Composable
private fun RootFeedbackOverlay(
    isMainDestination: Boolean,
    bottomBarHeightProvider: () -> Dp?,
    snackbarHostState: SnackbarHostState,
    activeReceiptSlip: PrintedReceiptSlip?,
    hasUndo: Boolean,
    reducedMotion: Boolean,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    onDragStateChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val baseBottomPadding = if (isMainDestination) {
        (bottomBarHeightProvider() ?: (navInset + 76.dp)) + 12.dp
    } else {
        navInset + 16.dp
    }
    val overlayBottomPadding = maxOf(baseBottomPadding, imeBottom + 12.dp)

    Box(
        modifier = modifier
            .widthIn(max = AdaptiveMaxContentWidth)
            .fillMaxWidth()
            .padding(bottom = overlayBottomPadding, start = ScreenPadding, end = ScreenPadding),
        contentAlignment = Alignment.BottomCenter,
    ) {
        SnackbarHost(hostState = snackbarHostState)

        SavedEntryBar(
            slip = activeReceiptSlip,
            reducedMotion = reducedMotion,
            hasUndo = hasUndo,
            onUndo = onUndo,
            onDismiss = onDismiss,
            onDragStateChange = onDragStateChange,
        )
    }
}

@Composable
private fun MainTabShell(
    selectedTab: PitakaTab,
    onSelectTab: (PitakaTab) -> Unit,
    onBottomBarHeightChanged: (Dp) -> Unit,
    homeViewModel: HomeViewModel,
    historyViewModel: HistoryViewModel,
    duesViewModel: DuesViewModel,
    routinesViewModel: RoutinesViewModel,
    savingsViewModel: SavingsViewModel,
    insightsViewModel: InsightsViewModel,
    homeListState: LazyListState,
    ledgerListState: LazyListState,
    planListState: LazyListState,
    statsListState: LazyListState,
    saveableStateHolder: SaveableStateHolder,
    requestedHistoryMonth: YearMonth?,
    requestedHistoryCategoryId: String?,
    onHistoryMonthConsumed: () -> Unit,
    requestedHistoryEpochDay: Long?,
    onHistoryDayConsumed: () -> Unit,
    requestedHistoryWalletId: String?,
    requestedHistoryWalletMonth: YearMonth?,
    onHistoryWalletConsumed: () -> Unit,
    onOpenHistoryForDay: (Long) -> Unit,
    onOpenHistoryForCategory: (YearMonth, String) -> Unit,
    onOpenHistoryForMonth: (YearMonth) -> Unit,
    onOpenPlan: (PlanSection, PlannedSubTab?) -> Unit,
    requestedPlanSection: PlanSection?,
    requestedPlannedSubTab: PlannedSubTab?,
    requestedDebtDirection: DebtDirection?,
    onPlanNavConsumed: () -> Unit,
    onDebtDirectionConsumed: () -> Unit,
    pendingRoutineDraft: RoutineDraft?,
    onPendingRoutineDraftConsumed: () -> Unit,
    requestedStatsSection: StatsSection?,
    requestedStatsMonth: YearMonth?,
    onStatsSectionConsumed: () -> Unit,
    onStatsMonthConsumed: () -> Unit,
    container: AppContainer,
    reducedMotion: Boolean,
    onOpenQuickAdd: () -> Unit,
    onOpenQuickTransfer: () -> Unit,
    onOpenWallets: () -> Unit,
    onOpenWalletDetail: (String) -> Unit,
    onOpenArchivedEntries: () -> Unit,
    onOpenChallenge: (ChallengeQuickLaunchAction?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStats: (YearMonth?, StatsSection) -> Unit,
    onSetUpRoutineSuggestion: (RoutineSuggestion) -> Unit,
    onOpenSetupBalances: () -> Unit,
    syncNeedsAttention: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val overdueDuesCount by homeViewModel.overdueDuesCount.collectAsStateWithLifecycle()
    var planScrollToTopSignal by remember { mutableIntStateOf(0) }

    fun scrollTabToTop(tab: PitakaTab) {
        if (tab == PitakaTab.PLAN) {
            planScrollToTopSignal++
            return
        }
        val listState = when (tab) {
            PitakaTab.HOME -> homeListState
            PitakaTab.LEDGER -> ledgerListState
            PitakaTab.PLAN -> planListState
            PitakaTab.STATS -> statsListState
        }
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            scope.launch {
                if (reducedMotion) {
                    listState.scrollToItem(0)
                } else {
                    listState.animateScrollToItem(0)
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        bottomBar = {
            PitakaBottomBar(
                selectedTab = selectedTab,
                reducedMotion = reducedMotion,
                overdueCount = overdueDuesCount,
                onSelectTab = onSelectTab,
                onReselectTab = ::scrollTabToTop,
                onOpenQuickAdd = onOpenQuickAdd,
                onOpenQuickTransfer = onOpenQuickTransfer,
                modifier = Modifier.onSizeChanged { size ->
                    onBottomBarHeightChanged(with(density) { size.height.toDp() })
                },
            )
        },
    ) { tabContentPadding ->
        KeepAliveTabHost(
            selectedTab = selectedTab,
            modifier = Modifier.fillMaxSize(),
        ) { tab, isActive ->
            saveableStateHolder.SaveableStateProvider("tab_${tab.name}") {
                when (tab) {
                    PitakaTab.HOME -> {
                        val homeState = homeViewModel.uiState.collectAsStateWhenActive(isActive)
                        val isRoutineActionBusy = homeViewModel.isRoutineActionBusy.collectAsStateWhenActive(isActive)
                        HomeScreen(
                            state = homeState,
                            contentPadding = tabContentPadding,
                            onOpenWallets = onOpenWallets,
                            onOpenSavingsTab = { onOpenPlan(PlanSection.ALKANSYA, null) },
                            onOpenBillsUtangTab = { onOpenPlan(PlanSection.PLANNED, PlannedSubTab.TIMELINE) },
                            onOpenHistoryTab = { onSelectTab(PitakaTab.LEDGER) },
                            onOpenSetupBalances = onOpenSetupBalances,
                            onOpenQuickAddExpense = onOpenQuickAdd,
                            onOpenSettings = onOpenSettings,
                            onOpenBudgets = { onOpenPlan(PlanSection.BUDGETS, null) },
                            onOpenTodayInHistory = { onOpenHistoryForDay(homeState.todayEpochDay) },
                            onOpenDayInHistory = onOpenHistoryForDay,
                            onOpenTimeline = { onOpenPlan(PlanSection.PLANNED, PlannedSubTab.TIMELINE) },
                            onToggleNoSpendToday = homeViewModel::toggleNoSpendToday,
                            onDismissBackupReminder = homeViewModel::dismissBackupReminder,
                            onOpenRoutines = { onOpenPlan(PlanSection.PLANNED, PlannedSubTab.ROUTINES) },
                            onSetUpRoutineSuggestion = onSetUpRoutineSuggestion,
                            onDismissRoutineSuggestion = homeViewModel::dismissRoutineSuggestion,
                            onConfirmRoutine = homeViewModel::confirmRoutine,
                            onConfirmAllRoutines = homeViewModel::confirmAllPendingRoutines,
                            onSkipRoutine = homeViewModel::skipRoutine,
                            onSkipOldRoutines = homeViewModel::skipOldPendingRoutines,
                            isRoutineActionBusy = isRoutineActionBusy,
                            onQuickConfirmRoutine = homeViewModel::submitQuickConfirmRoutine,
                            onSubmitSkipRoutine = homeViewModel::submitSkipRoutine,
                            onSubmitConfirmAllRoutines = homeViewModel::submitConfirmAllPendingRoutines,
                            onSubmitSkipOldRoutines = homeViewModel::submitSkipOldPendingRoutines,
                            onArchiveTransaction = { id ->
                                scope.launch { homeViewModel.archiveTransaction(id) }
                            },
                            onDeleteTransaction = { id ->
                                scope.launch { homeViewModel.deleteTransaction(id) }
                            },
                            todayEpochDay = homeState.todayEpochDay,
                            listState = homeListState,
                            syncNeedsAttention = syncNeedsAttention,
                            onUpdateHomeLayout = homeViewModel::updateHomeLayout,
                            onToggleShowLoggingStreak = homeViewModel::setShowLoggingStreak,
                            onOpenWalletDetail = onOpenWalletDetail,
                            onOpenChallenge = { onOpenChallenge(null) },
                            onQuickLogChallengeSlip = { action -> onOpenChallenge(action) },
                        )
                    }

                    PitakaTab.LEDGER -> {
                        val historyState = historyViewModel.uiState.collectAsStateWhenActive(isActive)
                        val todayEpochDay = homeViewModel.todayEpochDay.collectAsStateWhenActive(isActive)
                        if (isActive && requestedHistoryMonth != null) {
                            LaunchedEffect(requestedHistoryMonth, requestedHistoryCategoryId) {
                                if (requestedHistoryCategoryId != null) {
                                    historyViewModel.selectMonthAndCategory(requestedHistoryMonth, requestedHistoryCategoryId)
                                } else {
                                    historyViewModel.selectMonth(requestedHistoryMonth)
                                }
                                onHistoryMonthConsumed()
                            }
                        }
                        if (isActive && requestedHistoryEpochDay != null) {
                            LaunchedEffect(requestedHistoryEpochDay) {
                                historyViewModel.selectDay(requestedHistoryEpochDay)
                                onHistoryDayConsumed()
                            }
                        }
                        if (isActive && requestedHistoryWalletId != null) {
                            LaunchedEffect(requestedHistoryWalletId, requestedHistoryWalletMonth) {
                                val targetMonth = requestedHistoryWalletMonth ?: historyViewModel.uiState.value.selectedMonth
                                historyViewModel.selectMonthAndWallet(targetMonth, requestedHistoryWalletId)
                                onHistoryWalletConsumed()
                            }
                        }
                        HistoryScreen(
                            historyState = historyState,
                            wallets = historyState.wallets,
                            expenseCategories = historyState.expenseCategories,
                            incomeCategories = historyState.incomeCategories,
                            contentPadding = tabContentPadding,
                            onPreviousMonth = historyViewModel::previousMonth,
                            onNextMonth = historyViewModel::nextMonth,
                            onQueryChange = historyViewModel::setQuery,
                            onSearchAllMonthsChange = historyViewModel::setSearchAllMonths,
                            onTypeFilterChange = historyViewModel::setTypeFilter,
                            onWalletFilterChange = historyViewModel::setWalletFilter,
                            onToggleCategoryFilter = historyViewModel::toggleCategoryFilter,
                            onToggleDayFilter = historyViewModel::toggleDayFilter,
                            onLabelFilterChange = historyViewModel::setLabelFilter,
                            onPeriodModeChange = historyViewModel::setPeriodMode,
                            onClearFilters = historyViewModel::clearFilters,
                            onUpdateTransaction = historyViewModel::updateTransaction,
                            onUpdateTransactionReceipt = historyViewModel::updateTransactionReceipt,
                            onArchiveTransaction = historyViewModel::archiveTransaction,
                            onDeleteTransaction = historyViewModel::deleteTransaction,
                            onUpdateTransferGroup = historyViewModel::updateTransferGroup,
                            onArchiveTransferGroup = historyViewModel::archiveTransferGroup,
                            onDeleteTransferGroup = historyViewModel::deleteTransferGroup,
                            onOpenArchivedEntries = onOpenArchivedEntries,
                            onOpenInsights = { onOpenStats(historyState.selectedMonth, StatsSection.CASHFLOW) },
                            onOpenQuickAdd = onOpenQuickAdd,
                            todayEpochDay = todayEpochDay,
                            isActive = isActive,
                            listState = ledgerListState,
                        )
                    }

                    PitakaTab.PLAN -> {
                        val duesState = duesViewModel.uiState.collectAsStateWhenActive(isActive)
                        val routinesState = routinesViewModel.uiState.collectAsStateWhenActive(isActive)
                        val savingsState = savingsViewModel.uiState.collectAsStateWhenActive(isActive)
                        val insightsState = insightsViewModel.uiState.collectAsStateWhenActive(isActive)
                        val todayEpochDay = homeViewModel.todayEpochDay.collectAsStateWhenActive(isActive)
                        PlanScreen(
                            duesState = duesState,
                            routinesState = routinesState,
                            savingsState = savingsState,
                            budgetOverview = insightsState.budgetOverview,
                            budgetMonth = insightsState.budgetMonth,
                            budgetIsLoading = insightsState.isLoading,
                            todayEpochDay = todayEpochDay,
                            contentPadding = tabContentPadding,
                            requestedSection = requestedPlanSection,
                            requestedPlannedSubTab = requestedPlannedSubTab,
                            requestedDebtDirection = requestedDebtDirection,
                            pendingRoutineDraft = pendingRoutineDraft,
                            onPendingRoutineDraftConsumed = onPendingRoutineDraftConsumed,
                            onNavigationRequestConsumed = onPlanNavConsumed,
                            onDebtDirectionConsumed = onDebtDirectionConsumed,
                            onInspectDebtIds = duesViewModel::inspectDebtIds,
                            onCreateBill = { title, amount, catId, walletId, rec, due, remind ->
                                duesViewModel.createBill(title, amount, catId, walletId, rec, due, remind, PlannedFlowDirection.EXPENSE)
                            },
                            onCreatePlannedIncome = { title, amount, catId, walletId, rec, due, remind ->
                                duesViewModel.createBill(title, amount, catId, walletId, rec, due, remind, PlannedFlowDirection.INCOME)
                            },
                            onUpdateBillRule = duesViewModel::updateBillRule,
                            onPayBill = { occId, amount, walletId ->
                                duesViewModel.payBillOccurrence(occId, amount, walletId)
                            },
                            onSkipBill = duesViewModel::skipBillOccurrence,
                            onDeleteBillRule = duesViewModel::deleteBillRule,
                            onRecordDebt = { person, dir, principal, due, note, updateWallet, walletId ->
                                duesViewModel.recordDebt(person, dir, principal, due, note, updateWallet, walletId)
                            },
                            onRecordDebtPayment = { debtId, amount, walletId, note ->
                                duesViewModel.recordDebtPayment(debtId, amount, walletId, note)
                            },
                            onUpdateDebtDueDate = duesViewModel::updateDebtDueDate,
                            onUpdateDebtNote = duesViewModel::updateDebtNote,
                            onDeleteDebtPayment = duesViewModel::deleteDebtPayment,
                            onDeleteDebt = duesViewModel::deleteDebt,
                            onNotify = { msg -> scope.launch { container.feedbackBus.emit(msg) } },
                            onCreateRoutine = routinesViewModel::createRoutine,
                            onUpdateRoutine = routinesViewModel::updateRoutine,
                            onSetRoutineActive = routinesViewModel::setRoutineActive,
                            onDeleteRoutine = routinesViewModel::deleteRoutine,
                            onConfirmRoutine = routinesViewModel::confirmOccurrence,
                            onConfirmAllRoutines = routinesViewModel::confirmAllPending,
                            onSkipRoutine = routinesViewModel::skipOccurrence,
                            onSkipOlderRoutines = routinesViewModel::skipOlderPending,
                            onDismissRoutineSuggestion = routinesViewModel::dismissSuggestion,
                            onSelectBudgetMonth = insightsViewModel::selectBudgetMonth,
                            onSetCategoryBudget = { catId, limit -> insightsViewModel.setCategoryBudget(catId, limit) },
                            onSetCategoryBudgetExtended = insightsViewModel::setCategoryBudget,
                            onRemoveCategoryBudget = insightsViewModel::removeCategoryBudget,
                            onOpenBudgetCategoryInLedger = onOpenHistoryForCategory,
                            onOpenWallets = onOpenWallets,
                            onOpenChallenge = { onOpenChallenge(null) },
                            onCreateGoal = savingsViewModel::createSavingsGoal,
                            onUpdateGoal = savingsViewModel::updateSavingsGoal,
                            onDeleteGoal = savingsViewModel::deleteSavingsGoal,
                            onAllocateWithinSavings = { goalId, amount, direction, note ->
                                savingsViewModel.allocateWithinSavings(goalId, amount, direction, note)
                            },
                            onTransferForSavings = { fromId, toId, amount, fee, note, targetGoalId, sourceGoalId ->
                                savingsViewModel.transferForSavingsGoal(
                                    fromWalletId = fromId,
                                    toWalletId = toId,
                                    amountCentavos = amount,
                                    feeCentavos = fee,
                                    note = note,
                                    targetGoalId = targetGoalId,
                                    sourceGoalId = sourceGoalId,
                                )
                            },
                            listState = planListState,
                            scrollToTopSignal = planScrollToTopSignal,
                        )
                    }

                    PitakaTab.STATS -> {
                        val insightsState = insightsViewModel.uiState.collectAsStateWhenActive(isActive)
                        val duesState = duesViewModel.uiState.collectAsStateWhenActive(isActive)
                        val homeState = homeViewModel.uiState.collectAsStateWhenActive(isActive)
                        val derived = duesState.derived
                        val outlook = StatsOutlookSnapshot(
                            paydayForecast = derived?.paydayForecast ?: homeState.paydayForecast,
                            unpaidBillsTotalCentavos = derived?.unpaidBillsTotal ?: 0L,
                            overdueBillsCount = derived?.overdueBills?.size ?: 0,
                            iOweTotalCentavos = derived?.iOweTotal ?: 0L,
                            owedToMeTotalCentavos = derived?.owedToMeTotal ?: 0L,
                            activeRoutineCount = homeState.activeRoutineCount,
                            todayEpochDay = homeState.todayEpochDay,
                        )
                        StatsScreen(
                            state = insightsState,
                            outlook = outlook,
                            contentPadding = tabContentPadding,
                            onSelectRange = insightsViewModel::setRange,
                            onSelectMonth = insightsViewModel::selectMonth,
                            onPreviousAnchorMonth = insightsViewModel::previousAnchorMonth,
                            onNextAnchorMonth = insightsViewModel::nextAnchorMonth,
                            onSelectWalletFilter = insightsViewModel::setWalletFilter,
                            onOpenMonthInLedger = onOpenHistoryForMonth,
                            onOpenCategoryInLedger = onOpenHistoryForCategory,
                            onOpenDayInLedger = onOpenHistoryForDay,
                            onOpenWallets = onOpenWallets,
                            onOpenWalletDetail = onOpenWalletDetail,
                            onOpenPlanTimeline = { onOpenPlan(PlanSection.PLANNED, PlannedSubTab.TIMELINE) },
                            onOpenPlanUtang = { onOpenPlan(PlanSection.UTANG, null) },
                            requestedSection = if (isActive) requestedStatsSection else null,
                            onSectionRequestConsumed = onStatsSectionConsumed,
                            requestedMonth = if (isActive) requestedStatsMonth else null,
                            onMonthRequestConsumed = onStatsMonthConsumed,
                            listState = statsListState,
                        )
                    }
                }
            }
        }
    }
}

private class TabRef(var value: PitakaTab)

/**
 * Lazy-mounts each tab on first visit and keeps its Compose subtree alive across tab switches.
 * Inactive tabs are skipped during measure/layout/draw and stripped of focus and semantics
 * so they incur zero runtime cost and never leak into TalkBack or UI tests.
 */
@Composable
private fun KeepAliveTabHost(
    selectedTab: PitakaTab,
    modifier: Modifier = Modifier,
    tabContent: @Composable (tab: PitakaTab, isActive: Boolean) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val mountedTabs = remember { LinkedHashSet<PitakaTab>(PitakaTab.entries.size) }
    mountedTabs.add(selectedTab)

    val lastTabRef = remember { TabRef(selectedTab) }
    if (lastTabRef.value != selectedTab) {
        SideEffect {
            lastTabRef.value = selectedTab
            focusManager.clearFocus(force = false)
        }
    }

    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            PitakaTab.entries.forEach { tab ->
                if (tab in mountedTabs) {
                    key(tab) {
                        val isActive = tab == selectedTab
                        Box(
                            modifier = Modifier
                                .layoutId(tab)
                                .fillMaxSize()
                                .then(
                                    if (isActive) {
                                        Modifier
                                    } else {
                                        Modifier
                                            .focusProperties { canFocus = false }
                                            .clearAndSetSemantics {}
                                    },
                                ),
                        ) {
                            tabContent(tab, isActive)
                        }
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val activeMeasurable = measurables.firstOrNull { it.layoutId == selectedTab }
        val placeable = activeMeasurable?.measure(constraints)
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable?.placeRelative(0, 0)
        }
    }
}

/**
 * Observes a hot [StateFlow] only while its host tab is active.
 * Hidden tabs skip background recompositions; upon returning, the latest snapshot is returned
 * synchronously on the first frame without triggering a backwards write.
 */
@Suppress("StateFlowValueCalledInComposition")
@Composable
internal fun <T> StateFlow<T>.collectAsStateWhenActive(isActive: Boolean): T {
    val lifecycleOwner = LocalLifecycleOwner.current
    var latest by remember(this) { mutableStateOf(value) }
    LaunchedEffect(this, isActive, lifecycleOwner) {
        if (isActive) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                collect { latest = it }
            }
        }
    }
    return if (isActive) {
        val snapshot = value
        if (snapshot !== latest) snapshot else latest
    } else {
        latest
    }
}

/**
 * Tactile bottom dock with 4 labeled destinations, a per-item active indicator centered
 * cleanly behind each icon, scroll-to-top re-tap support, and a center squircle Add button
 * (tap for Expense/Income, long-press for instant Transfer).
 */
@Composable
internal fun PitakaBottomBar(
    selectedTab: PitakaTab,
    reducedMotion: Boolean,
    onSelectTab: (PitakaTab) -> Unit,
    onOpenQuickAdd: () -> Unit,
    onOpenQuickTransfer: () -> Unit,
    modifier: Modifier = Modifier,
    hasOverdueDues: Boolean = false,
    overdueCount: Int = if (hasOverdueDues) 1 else 0,
    onReselectTab: (PitakaTab) -> Unit = {},
) {
    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val leftTabs = remember { listOf(PitakaTab.HOME, PitakaTab.LEDGER) }
    val rightTabs = remember { listOf(PitakaTab.PLAN, PitakaTab.STATS) }
    val dockInsets = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal),
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            PitakaDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(dockInsets)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .heightIn(min = 60.dp)
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leftTabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    PitakaNavBarItem(
                        tab = tab,
                        isSelected = isSelected,
                        reducedMotion = reducedMotion,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (isSelected) {
                                onReselectTab(tab)
                            } else {
                                onSelectTab(tab)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(0.92f)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    PitakaDockAddButton(
                        isDark = extended.isDark,
                        reducedMotion = reducedMotion,
                        onOpenQuickAdd = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenQuickAdd()
                        },
                        onOpenQuickTransfer = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onOpenQuickTransfer()
                        },
                    )
                }

                rightTabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    PitakaNavBarItem(
                        tab = tab,
                        isSelected = isSelected,
                        reducedMotion = reducedMotion,
                        overdueCount = if (tab == PitakaTab.PLAN) overdueCount.coerceAtLeast(0) else 0,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (isSelected) {
                                onReselectTab(tab)
                            } else {
                                onSelectTab(tab)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PitakaDockAddButton(
    isDark: Boolean,
    reducedMotion: Boolean,
    onOpenQuickAdd: () -> Unit,
    onOpenQuickTransfer: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = onPrimary,
        shadowElevation = if (isDark) 0.dp else 3.dp,
        border = if (isFocused) BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface) else null,
        modifier = Modifier
            .width(52.dp)
            .height(48.dp)
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.91f,
                reducedMotion = reducedMotion,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = ripple(color = onPrimary),
                    role = Role.Button,
                    onClickLabel = "Add expense or income",
                    onLongClickLabel = "Quick transfer",
                    onClick = onOpenQuickAdd,
                    onLongClick = onOpenQuickTransfer,
                )
                .semantics {
                    contentDescription = "Add entry"
                    customActions = listOf(
                        CustomAccessibilityAction("Quick transfer") {
                            onOpenQuickTransfer()
                            true
                        },
                    )
                }
                .drawBehind {
                    val inset = 3.5.dp.toPx()
                    val corner = 12.5.dp.toPx()
                    val dash = 3.dp.toPx()
                    drawRoundRect(
                        color = onPrimary.copy(alpha = 0.28f),
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2f, size.height - inset * 2f),
                        cornerRadius = CornerRadius(corner, corner),
                        style = Stroke(
                            width = 0.85.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash), 0f),
                        ),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = onPrimary,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun PitakaNavBarItem(
    tab: PitakaTab,
    isSelected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    overdueCount: Int = 0,
) {
    val extended = PitakaThemeDefaults.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val indicatorColor = MaterialTheme.colorScheme.secondaryContainer
    val transition = updateTransition(targetState = isSelected, label = "navTabSelection")

    val indicatorScaleX by transition.animateFloat(
        transitionSpec = {
            when {
                reducedMotion -> snap()
                targetState -> PitakaMotion.MorphSpring
                else -> tween(PitakaMotion.ExitMs, easing = PitakaMotion.EaseOutExpo)
            }
        },
        label = "navIndicatorScaleX",
    ) { selected ->
        if (selected) 1f else 0.35f
    }

    val indicatorAlpha by transition.animateFloat(
        transitionSpec = {
            when {
                reducedMotion -> snap()
                targetState -> tween(140)
                else -> tween(100)
            }
        },
        label = "navIndicatorAlpha",
    ) { selected ->
        if (selected) 1f else 0f
    }

    val iconColor by transition.animateColor(
        transitionSpec = {
            if (reducedMotion) snap() else tween(160)
        },
        label = "navIconColor",
    ) { selected ->
        if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    val labelColor by transition.animateColor(
        transitionSpec = {
            if (reducedMotion) snap() else tween(160)
        },
        label = "navLabelColor",
    ) { selected ->
        if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    val itemShape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(itemShape)
            .then(
                if (isFocused) {
                    Modifier.border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = itemShape,
                    )
                } else {
                    Modifier
                },
            )
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.96f,
                reducedMotion = reducedMotion,
            )
            .selectable(
                selected = isSelected,
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = ripple(color = MaterialTheme.colorScheme.primary),
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = if (overdueCount > 0) {
                    "${tab.label}, $overdueCount overdue ${if (overdueCount == 1) "item" else "items"}"
                } else {
                    tab.label
                }
            }
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 56.dp)
                .fillMaxWidth()
                .height(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        scaleX = indicatorScaleX
                        alpha = indicatorAlpha
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .background(indicatorColor),
            )
            Icon(
                imageVector = if (isSelected) tab.filledIcon else tab.outlinedIcon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(22.dp),
            )
            if (overdueCount > 0) {
                val badgeText = if (overdueCount > 9) "9+" else overdueCount.toString()
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 0.dp, y = (-2).dp)
                        .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                        .testTag("pitaka_overdue_badge")
                        .clip(CircleShape)
                        .background(extended.negative)
                        .border(
                            width = 1.5.dp,
                            color = if (isSelected) indicatorColor else MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = CircleShape,
                        )
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onError,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        Text(
            text = tab.dockLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun AutoLaunchReadyUpdateEffect(
    updateState: AppUpdateState,
    onAutoLaunchInstall: (apkFilePath: String) -> Unit,
) {
    var lastAutoLaunchedApkPath by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(updateState) {
        when (val current = updateState) {
            is AppUpdateState.ReadyToInstall -> {
                if (lastAutoLaunchedApkPath != current.apkFilePath) {
                    lastAutoLaunchedApkPath = current.apkFilePath
                    onAutoLaunchInstall(current.apkFilePath)
                }
            }
            is AppUpdateState.Downloading,
            AppUpdateState.Idle -> {
                lastAutoLaunchedApkPath = null
            }
            else -> Unit
        }
    }
}

private fun scheduleReminder(
    context: android.content.Context,
    kind: ReminderKind,
    enabled: Boolean,
    hour: Int,
) {
    runCatching {
        when (kind) {
            ReminderKind.BILLS -> PitakaReminderScheduler.scheduleBillReminders(
                context = context,
                enabled = enabled,
                hourOfDay = hour,
                replaceExisting = true,
            )
            ReminderKind.UTANG -> PitakaReminderScheduler.scheduleUtangReminders(
                context = context,
                enabled = enabled,
                hourOfDay = hour,
                replaceExisting = true,
            )
            ReminderKind.DAILY_NUDGE -> PitakaReminderScheduler.scheduleDailyNudge(
                context = context,
                enabled = enabled,
                hourOfDay = hour,
                replaceExisting = true,
            )
            ReminderKind.WEEKLY_RECAP -> PitakaReminderScheduler.scheduleWeeklyRecap(
                context = context,
                enabled = enabled,
                hourOfDay = hour,
                replaceExisting = true,
            )
            ReminderKind.SAVINGS_DEADLINE -> PitakaReminderScheduler.scheduleSavingsReminders(
                context = context,
                enabled = enabled,
                hourOfDay = hour,
                replaceExisting = true,
            )
            ReminderKind.CHALLENGE_JAR -> PitakaReminderScheduler.scheduleChallengeReminders(
                context = context,
                enabled = enabled,
                hourOfDay = hour,
                replaceExisting = true,
            )
        }
    }
}
