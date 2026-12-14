package com.pitaka.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pitaka.app.ui.components.PrintedReceiptSlip
import com.pitaka.app.ui.components.ReceiptPrintToast
import com.pitaka.app.ui.components.ThemeModeDialog
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.history.HistoryScreen
import com.pitaka.app.ui.home.HomeScreen
import com.pitaka.app.ui.quickadd.QuickAddMode
import com.pitaka.app.ui.quickadd.QuickAddSheet
import com.pitaka.app.ui.savings.SavingsScreen
import com.pitaka.app.ui.wallets.OpeningBalancesSheet
import com.pitaka.app.ui.wallets.WalletsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PitakaTab(
    val label: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
) {
    HOME("Home", Icons.Outlined.Home, Icons.Filled.Home),
    HISTORY("History", Icons.Outlined.History, Icons.Outlined.History),
    BILLS_UTANG("Bills & Utang", Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
    SAVINGS("Savings", Icons.Outlined.Savings, Icons.Filled.Savings),
}

@Composable
fun PitakaApp(
    viewModel: PitakaViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyUiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val reducedMotion = rememberReducedMotionEnabled()
    val scope = rememberCoroutineScope()

    var selectedTab by rememberSaveable { mutableStateOf(PitakaTab.HOME) }
    var showWalletsScreen by rememberSaveable { mutableStateOf(false) }
    var quickAddInitialMode by rememberSaveable { mutableStateOf<QuickAddMode?>(null) }
    var showOpeningBalancesSheet by rememberSaveable { mutableStateOf(false) }
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }

    var activeReceiptSlip by remember { mutableStateOf<PrintedReceiptSlip?>(null) }
    var activeReceiptUndo by remember { mutableStateOf<UndoAction?>(null) }

    LaunchedEffect(activeReceiptSlip?.id) {
        val currentId = activeReceiptSlip?.id ?: return@LaunchedEffect
        delay(3_500L)
        if (activeReceiptSlip?.id == currentId) {
            activeReceiptSlip = null
            activeReceiptUndo = null
        }
    }

    LaunchedEffect(viewModel) {
        withContext(Dispatchers.Main.immediate) {
            viewModel.events.collect { event ->
                when (event) {
                    is PitakaEvent.ShowMessage -> {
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
                                viewModel.performUndo(event.undoAction)
                            }
                        }
                    }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (showWalletsScreen) {
            WalletsScreen(
                state = state,
                onBack = { showWalletsScreen = false },
                onOpenTransfer = {
                    activeReceiptSlip = null
                    quickAddInitialMode = QuickAddMode.TRANSFER
                },
                onOpenBatchOpeningBalances = { showOpeningBalancesSheet = true },
                onCreateWallet = viewModel::createWallet,
                onUpdateOpeningBalance = viewModel::updateOpeningBalance,
                onAdjustBalance = viewModel::adjustWalletBalance,
            )
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    if (selectedTab == PitakaTab.HOME || selectedTab == PitakaTab.HISTORY) {
                        ExtendedFloatingActionButton(
                            onClick = {
                                activeReceiptSlip = null
                                quickAddInitialMode = QuickAddMode.EXPENSE
                            },
                            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                            text = { Text("Add") },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                },
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        PitakaTab.entries.forEach { tab ->
                            val isSelected = selectedTab == tab
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) tab.filledIcon else tab.outlinedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                            )
                        }
                    }
                },
            ) { innerPadding ->
                when (selectedTab) {
                    PitakaTab.HOME -> HomeScreen(
                        state = state,
                        contentPadding = innerPadding,
                        onOpenWallets = { showWalletsScreen = true },
                        onOpenSavingsTab = { selectedTab = PitakaTab.SAVINGS },
                        onOpenBillsUtangTab = { selectedTab = PitakaTab.BILLS_UTANG },
                        onOpenHistoryTab = { selectedTab = PitakaTab.HISTORY },
                        onOpenSetupBalances = { showOpeningBalancesSheet = true },
                        onOpenQuickAddExpense = {
                            activeReceiptSlip = null
                            quickAddInitialMode = QuickAddMode.EXPENSE
                        },
                        onOpenThemeDialog = { showThemeDialog = true },
                        onDeleteTransaction = { id ->
                            scope.launch { viewModel.deleteTransaction(id) }
                        },
                        modifier = Modifier.consumeWindowInsets(innerPadding),
                    )

                    PitakaTab.HISTORY -> HistoryScreen(
                        historyState = historyState,
                        wallets = state.wallets,
                        expenseCategories = state.expenseCategories,
                        incomeCategories = state.incomeCategories,
                        contentPadding = innerPadding,
                        onPreviousMonth = viewModel::previousHistoryMonth,
                        onNextMonth = viewModel::nextHistoryMonth,
                        onQueryChange = viewModel::setHistoryQuery,
                        onTypeFilterChange = viewModel::setHistoryTypeFilter,
                        onWalletFilterChange = viewModel::setHistoryWalletFilter,
                        onToggleCategoryFilter = viewModel::toggleHistoryCategoryFilter,
                        onClearFilters = viewModel::clearHistoryFilters,
                        onUpdateTransaction = viewModel::updateTransaction,
                        onDeleteTransaction = viewModel::deleteTransaction,
                        onUpdateTransferGroup = viewModel::updateTransferGroup,
                        onDeleteTransferGroup = viewModel::deleteTransferGroup,
                        modifier = Modifier.consumeWindowInsets(innerPadding),
                    )

                    PitakaTab.BILLS_UTANG -> MilestonePlaceholderScreen(
                        title = "Bills & Utang",
                        message = "Recurring bills, reminders, and the Kwaderno per-person utang ledger with the Bayad stamp will be built in Milestone 5.",
                        contentPadding = innerPadding,
                    )

                    PitakaTab.SAVINGS -> SavingsScreen(
                        currentMonth = state.currentMonth,
                        savingsOverview = state.savingsOverview,
                        everydayWallets = state.everydayWallets,
                        contentPadding = innerPadding,
                        onOpenWallets = { showWalletsScreen = true },
                        onCreateGoal = viewModel::createSavingsGoal,
                        onUpdateGoal = viewModel::updateSavingsGoal,
                        onDeleteGoal = viewModel::deleteSavingsGoal,
                        onAllocateWithinSavings = { goalId, amount, direction, note ->
                            viewModel.allocateWithinSavings(goalId, amount, direction, note)
                        },
                        onTransferForSavings = { fromId, toId, amount, fee, note, targetGoalId, sourceGoalId ->
                            viewModel.transferForSavingsGoal(
                                fromWalletId = fromId,
                                toWalletId = toId,
                                amountCentavos = amount,
                                feeCentavos = fee,
                                note = note,
                                targetGoalId = targetGoalId,
                                sourceGoalId = sourceGoalId,
                            )
                        },
                        modifier = Modifier.consumeWindowInsets(innerPadding),
                    )
                }
            }
        }

        // Non-blocking printed receipt toast docked cleanly at the top under status bar;
        // never blocks the FAB or bottom navigation so rapid multi-item entry stays instant.
        ReceiptPrintToast(
            slip = activeReceiptSlip,
            reducedMotion = reducedMotion,
            hasUndo = activeReceiptUndo != null,
            onUndo = {
                val undo = activeReceiptUndo
                activeReceiptSlip = null
                activeReceiptUndo = null
                if (undo != null) {
                    scope.launch { viewModel.performUndo(undo) }
                }
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp),
        )
    }

    val quickAddMode = quickAddInitialMode
    if (quickAddMode != null) {
        QuickAddSheet(
            initialMode = quickAddMode,
            wallets = state.wallets,
            defaultWalletId = state.defaultQuickAddWalletId,
            expenseCategories = state.expenseCategories,
            incomeCategories = state.incomeCategories,
            onDismiss = { quickAddInitialMode = null },
            onSaveExpense = viewModel::saveExpense,
            onSaveIncome = viewModel::saveIncome,
            onSaveTransfer = viewModel::saveTransfer,
        )
    }

    if (showOpeningBalancesSheet) {
        OpeningBalancesSheet(
            wallets = state.wallets,
            onDismiss = { showOpeningBalancesSheet = false },
            onSaveAll = viewModel::saveOpeningBalancesBatch,
        )
    }

    if (showThemeDialog) {
        ThemeModeDialog(
            currentMode = state.themeMode,
            onSelect = viewModel::setThemeMode,
            onDismiss = { showThemeDialog = false },
        )
    }
}

@Composable
private fun MilestonePlaceholderScreen(
    title: String,
    message: String,
    contentPadding: PaddingValues,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .consumeWindowInsets(contentPadding)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
