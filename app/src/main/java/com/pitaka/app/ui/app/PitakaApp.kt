package com.pitaka.app.ui.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pitaka.app.data.security.AppLockHelper
import com.pitaka.app.di.AppContainer
import com.pitaka.app.domain.usecase.UndoAction
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.SavedEntryBar
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.ThemeModeDialog
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.dues.BillsUtangScreen
import com.pitaka.app.ui.dues.DuesViewModel
import com.pitaka.app.ui.history.HistoryScreen
import com.pitaka.app.ui.history.HistoryViewModel
import com.pitaka.app.ui.home.HomeScreen
import com.pitaka.app.ui.home.HomeViewModel
import com.pitaka.app.ui.quickadd.QuickAddMode
import com.pitaka.app.ui.quickadd.QuickAddSheet
import com.pitaka.app.ui.quickadd.QuickAddViewModel
import com.pitaka.app.ui.savings.SavingsScreen
import com.pitaka.app.ui.savings.SavingsViewModel
import com.pitaka.app.ui.settings.SettingsScreen
import com.pitaka.app.ui.settings.SettingsViewModel
import com.pitaka.app.ui.wallets.OpeningBalancesSheet
import com.pitaka.app.ui.wallets.WalletsScreen
import com.pitaka.app.ui.wallets.WalletsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class PitakaTab(
    val label: String,
    val dockLabel: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
) {
    HOME("Home", "Home", Icons.Outlined.Home, Icons.Filled.Home),
    HISTORY("History", "History", Icons.Outlined.History, Icons.Rounded.History),
    BILLS_UTANG("Bills & Utang", "Dues", Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
    SAVINGS("Savings", "Savings", Icons.Outlined.Savings, Icons.Filled.Savings),
}

private enum class RootDestination {
    MAIN,
    WALLETS,
    SETTINGS,
}

@Composable
fun PitakaApp(
    container: AppContainer,
    appViewModel: AppViewModel,
    modifier: Modifier = Modifier,
) {
    val factory = container.viewModelFactory
    val appState by appViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val reducedMotion = rememberReducedMotionEnabled()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by rememberSaveable { mutableStateOf(PitakaTab.HOME) }
    var showWalletsScreen by rememberSaveable { mutableStateOf(false) }
    var showSettingsScreen by rememberSaveable { mutableStateOf(false) }
    var quickAddInitialMode by rememberSaveable { mutableStateOf<QuickAddMode?>(null) }
    var showOpeningBalancesSheet by rememberSaveable { mutableStateOf(false) }
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }

    var activeReceiptSlip by remember { mutableStateOf<PrintedReceiptSlip?>(null) }
    var activeReceiptUndo by remember { mutableStateOf<UndoAction?>(null) }

    LaunchedEffect(activeReceiptSlip?.id) {
        val currentId = activeReceiptSlip?.id ?: return@LaunchedEffect
        delay(3_600L)
        if (activeReceiptSlip?.id == currentId) {
            activeReceiptSlip = null
            activeReceiptUndo = null
        }
    }

    LaunchedEffect(appViewModel) {
        withContext(Dispatchers.Main.immediate) {
            appViewModel.feedbackEvents.collect { event ->
                when (event) {
                    is FeedbackEvent.ShowMessage -> {
                        if (event.receiptSlip != null) {
                            activeReceiptSlip = event.receiptSlip
                            activeReceiptUndo = event.undoAction
                        } else {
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

    val rootDestination = when {
        showSettingsScreen -> RootDestination.SETTINGS
        showWalletsScreen -> RootDestination.WALLETS
        else -> RootDestination.MAIN
    }
    val showAddButton = rootDestination == RootDestination.MAIN &&
        (selectedTab == PitakaTab.HOME || selectedTab == PitakaTab.HISTORY)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        AnimatedContent(
            targetState = rootDestination,
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val enteringOverlay = targetState != RootDestination.MAIN
                    val enter = slideInHorizontally(
                        animationSpec = tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo),
                        initialOffsetX = { full ->
                            if (enteringOverlay) (full * 0.14f).roundToInt() else -(full * 0.06f).roundToInt()
                        },
                    ) + fadeIn(tween(180))
                    val exit = slideOutHorizontally(
                        animationSpec = tween(PitakaMotion.ExitMs, easing = PitakaMotion.EaseOutExpo),
                        targetOffsetX = { full ->
                            if (enteringOverlay) -(full * 0.06f).roundToInt() else (full * 0.14f).roundToInt()
                        },
                    ) + fadeOut(tween(140))
                    enter togetherWith exit
                }
            },
            label = "rootDestinationTransition",
        ) { destination ->
            when (destination) {
                RootDestination.SETTINGS -> {
                    val settingsViewModel: SettingsViewModel = viewModel(factory = factory)
                    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
                    val canUseLock = remember(context) { AppLockHelper.canAuthenticate(context) }
                    SettingsScreen(
                        themeMode = settingsState.themeMode,
                        appLockEnabled = settingsState.appLockEnabled,
                        canUseAppLock = canUseLock,
                        hideInRecents = settingsState.hideInRecents,
                        lastBackupMillis = settingsState.lastBackupMillis,
                        onBack = { showSettingsScreen = false },
                        onSelectThemeMode = settingsViewModel::setThemeMode,
                        onToggleAppLock = settingsViewModel::setAppLockEnabled,
                        onToggleHideInRecents = settingsViewModel::setHideInRecents,
                        onBuildBackupJson = settingsViewModel::buildBackupJson,
                        onRestoreBackupJson = settingsViewModel::restoreBackupJson,
                        onBuildCsvExport = settingsViewModel::buildCsvExport,
                        onNotify = settingsViewModel::postMessage,
                    )
                }

                RootDestination.WALLETS -> {
                    val walletsViewModel: WalletsViewModel = viewModel(factory = factory)
                    val walletsState by walletsViewModel.uiState.collectAsStateWithLifecycle()
                    WalletsScreen(
                        state = walletsState,
                        onBack = { showWalletsScreen = false },
                        onOpenTransfer = {
                            activeReceiptSlip = null
                            quickAddInitialMode = QuickAddMode.TRANSFER
                        },
                        onOpenBatchOpeningBalances = { showOpeningBalancesSheet = true },
                        onCreateWallet = walletsViewModel::createWallet,
                        onUpdateOpeningBalance = walletsViewModel::updateOpeningBalance,
                        onAdjustBalance = walletsViewModel::adjustWalletBalance,
                    )
                }

                RootDestination.MAIN -> {
                    MainTabShell(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it },
                        container = container,
                        reducedMotion = reducedMotion,
                        onOpenQuickAdd = {
                            activeReceiptSlip = null
                            quickAddInitialMode = QuickAddMode.EXPENSE
                        },
                        onOpenWallets = { showWalletsScreen = true },
                        onOpenSettings = { showSettingsScreen = true },
                        onOpenSetupBalances = { showOpeningBalancesSheet = true },
                        onOpenThemeDialog = { showThemeDialog = true },
                    )
                }
            }
        }

        val largeFontExtra = if (LocalDensity.current.fontScale >= 1.35f) 28.dp else 0.dp
        val overlayBottomClearance = when {
            rootDestination != RootDestination.MAIN -> 16.dp
            showAddButton -> 144.dp + largeFontExtra
            else -> 80.dp + largeFontExtra
        }

        // Root-level snackbar so pushed screens (Wallets, Settings) display notifications immediately.
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = overlayBottomClearance, start = ScreenPadding, end = ScreenPadding),
        )

        // Thumb-zone confirmation bar after saving an entry, stacked above the Add button.
        SavedEntryBar(
            slip = activeReceiptSlip,
            reducedMotion = reducedMotion,
            hasUndo = activeReceiptUndo != null,
            onUndo = {
                val undo = activeReceiptUndo
                activeReceiptSlip = null
                activeReceiptUndo = null
                if (undo != null) {
                    scope.launch { appViewModel.performUndo(undo) }
                }
            },
            onDismiss = {
                activeReceiptSlip = null
                activeReceiptUndo = null
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = overlayBottomClearance, start = ScreenPadding, end = ScreenPadding),
        )
    }

    val quickAddMode = quickAddInitialMode
    if (quickAddMode != null) {
        val quickAddViewModel: QuickAddViewModel = viewModel(factory = factory)
        val quickAddState by quickAddViewModel.uiState.collectAsStateWithLifecycle()
        QuickAddSheet(
            initialMode = quickAddMode,
            wallets = quickAddState.wallets,
            defaultWalletId = quickAddState.defaultWalletId,
            expenseCategories = quickAddState.expenseCategories,
            incomeCategories = quickAddState.incomeCategories,
            onDismiss = { quickAddInitialMode = null },
            onSaveExpense = quickAddViewModel::saveExpense,
            onSaveIncome = quickAddViewModel::saveIncome,
            onSaveTransfer = quickAddViewModel::saveTransfer,
        )
    }

    if (showOpeningBalancesSheet) {
        val walletsViewModel: WalletsViewModel = viewModel(factory = factory)
        val walletsState by walletsViewModel.uiState.collectAsStateWithLifecycle()
        OpeningBalancesSheet(
            wallets = walletsState.wallets,
            onDismiss = { showOpeningBalancesSheet = false },
            onSaveAll = walletsViewModel::saveOpeningBalancesBatch,
        )
    }

    if (showThemeDialog) {
        ThemeModeDialog(
            currentMode = appState.themeMode,
            onSelect = appViewModel::setThemeMode,
            onDismiss = { showThemeDialog = false },
        )
    }
}

@Composable
private fun MainTabShell(
    selectedTab: PitakaTab,
    onSelectTab: (PitakaTab) -> Unit,
    container: AppContainer,
    reducedMotion: Boolean,
    onOpenQuickAdd: () -> Unit,
    onOpenWallets: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSetupBalances: () -> Unit,
    onOpenThemeDialog: () -> Unit,
) {
    val factory = container.viewModelFactory
    val scope = rememberCoroutineScope()
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val showAddButton = selectedTab == PitakaTab.HOME || selectedTab == PitakaTab.HISTORY

    // Reserve clean bottom clearance for the bottom bar (plus Add button on Home/History).
    val largeFontExtra = if (LocalDensity.current.fontScale >= 1.35f) 28.dp else 0.dp
    val tabContentPadding = PaddingValues(
        top = topInset,
        bottom = navInset + if (showAddButton) 144.dp + largeFontExtra else 88.dp + largeFontExtra,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val enter = slideInHorizontally(
                        animationSpec = tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo),
                        initialOffsetX = { full ->
                            val shift = (full * 0.06f).roundToInt()
                            if (forward) shift else -shift
                        },
                    ) + fadeIn(tween(180))
                    val exit = slideOutHorizontally(
                        animationSpec = tween(PitakaMotion.ExitMs, easing = PitakaMotion.EaseOutExpo),
                        targetOffsetX = { full ->
                            val shift = (full * 0.04f).roundToInt()
                            if (forward) -shift else shift
                        },
                    ) + fadeOut(tween(130))
                    enter togetherWith exit
                }
            },
            label = "pitakaTabTransition",
            modifier = Modifier.fillMaxSize(),
        ) { tab ->
            when (tab) {
                PitakaTab.HOME -> {
                    val homeViewModel: HomeViewModel = viewModel(factory = factory)
                    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
                    HomeScreen(
                        state = homeState,
                        contentPadding = tabContentPadding,
                        onOpenWallets = onOpenWallets,
                        onOpenSavingsTab = { onSelectTab(PitakaTab.SAVINGS) },
                        onOpenBillsUtangTab = { onSelectTab(PitakaTab.BILLS_UTANG) },
                        onOpenHistoryTab = { onSelectTab(PitakaTab.HISTORY) },
                        onOpenSetupBalances = onOpenSetupBalances,
                        onOpenQuickAddExpense = onOpenQuickAdd,
                        onOpenThemeDialog = onOpenThemeDialog,
                        onOpenSettings = onOpenSettings,
                        onDismissBackupReminder = homeViewModel::dismissBackupReminder,
                        onDeleteTransaction = { id ->
                            scope.launch { homeViewModel.deleteTransaction(id) }
                        },
                    )
                }

                PitakaTab.HISTORY -> {
                    val historyViewModel: HistoryViewModel = viewModel(factory = factory)
                    val historyState by historyViewModel.uiState.collectAsStateWithLifecycle()
                    HistoryScreen(
                        historyState = historyState,
                        wallets = historyState.wallets,
                        expenseCategories = historyState.expenseCategories,
                        incomeCategories = historyState.incomeCategories,
                        contentPadding = tabContentPadding,
                        onPreviousMonth = historyViewModel::previousMonth,
                        onNextMonth = historyViewModel::nextMonth,
                        onQueryChange = historyViewModel::setQuery,
                        onTypeFilterChange = historyViewModel::setTypeFilter,
                        onWalletFilterChange = historyViewModel::setWalletFilter,
                        onToggleCategoryFilter = historyViewModel::toggleCategoryFilter,
                        onClearFilters = historyViewModel::clearFilters,
                        onUpdateTransaction = historyViewModel::updateTransaction,
                        onDeleteTransaction = historyViewModel::deleteTransaction,
                        onUpdateTransferGroup = historyViewModel::updateTransferGroup,
                        onDeleteTransferGroup = historyViewModel::deleteTransferGroup,
                    )
                }

                PitakaTab.BILLS_UTANG -> {
                    val duesViewModel: DuesViewModel = viewModel(factory = factory)
                    val duesState by duesViewModel.uiState.collectAsStateWithLifecycle()
                    BillsUtangScreen(
                        billOccurrences = duesState.billOccurrences,
                        debts = duesState.debts,
                        people = duesState.people,
                        wallets = duesState.wallets,
                        expenseCategories = duesState.expenseCategories,
                        defaultWalletId = duesState.defaultWalletId,
                        contentPadding = tabContentPadding,
                        paymentsByDebtId = duesState.paymentsByDebtId,
                        onInspectDebtIds = duesViewModel::inspectDebtIds,
                        onCreateBill = duesViewModel::createBill,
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
                        onDeleteDebtPayment = duesViewModel::deleteDebtPayment,
                        onDeleteDebt = duesViewModel::deleteDebt,
                    )
                }

                PitakaTab.SAVINGS -> {
                    val savingsViewModel: SavingsViewModel = viewModel(factory = factory)
                    val savingsState by savingsViewModel.uiState.collectAsStateWithLifecycle()
                    SavingsScreen(
                        currentMonth = savingsState.currentMonth,
                        savingsOverview = savingsState.savingsOverview,
                        everydayWallets = savingsState.everydayWallets,
                        contentPadding = tabContentPadding,
                        onOpenWallets = onOpenWallets,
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
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.End,
        ) {
            AnimatedVisibility(
                visible = showAddButton,
                enter = if (reducedMotion) {
                    EnterTransition.None
                } else {
                    scaleIn(initialScale = 0.9f, animationSpec = tween(180)) + fadeIn(tween(150))
                },
                exit = if (reducedMotion) {
                    ExitTransition.None
                } else {
                    scaleOut(targetScale = 0.9f, animationSpec = tween(120)) + fadeOut(tween(100))
                },
                modifier = Modifier.padding(end = ScreenPadding, bottom = 14.dp),
            ) {
                PitakaAddButton(onClick = onOpenQuickAdd)
            }

            PitakaBottomBar(
                selectedTab = selectedTab,
                onSelectTab = onSelectTab,
            )
        }
    }
}

@Composable
private fun PitakaAddButton(
    onClick: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Button(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = Modifier.heightIn(min = 52.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = "Add",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Composable
private fun PitakaBottomBar(
    selectedTab: PitakaTab,
    onSelectTab: (PitakaTab) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
        PitakaDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(min = 64.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PitakaTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val itemColor = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = {
                                if (!isSelected) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(tab)
                                }
                            },
                        )
                        .semantics(mergeDescendants = true) {
                            contentDescription = tab.label
                        }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                ) {
                    Icon(
                        imageVector = if (isSelected) tab.filledIcon else tab.outlinedIcon,
                        contentDescription = null,
                        tint = itemColor,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = tab.dockLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = itemColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
