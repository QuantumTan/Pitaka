package com.pitaka.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pitaka.app.ui.components.ThemeModeDialog
import com.pitaka.app.ui.home.HomeScreen
import com.pitaka.app.ui.quickadd.QuickAddMode
import com.pitaka.app.ui.quickadd.QuickAddSheet
import com.pitaka.app.ui.wallets.OpeningBalancesSheet
import com.pitaka.app.ui.wallets.WalletsScreen
import kotlinx.coroutines.Dispatchers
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
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedTab by rememberSaveable { mutableStateOf(PitakaTab.HOME) }
    var showWalletsScreen by rememberSaveable { mutableStateOf(false) }
    var quickAddInitialMode by rememberSaveable { mutableStateOf<QuickAddMode?>(null) }
    var showOpeningBalancesSheet by rememberSaveable { mutableStateOf(false) }
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        withContext(Dispatchers.Main.immediate) {
            viewModel.events.collect { event ->
                when (event) {
                    is PitakaEvent.ShowMessage -> {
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

    if (showWalletsScreen) {
        WalletsScreen(
            state = state,
            onBack = { showWalletsScreen = false },
            onOpenTransfer = { quickAddInitialMode = QuickAddMode.TRANSFER },
            onOpenBatchOpeningBalances = { showOpeningBalancesSheet = true },
            onCreateWallet = viewModel::createWallet,
            onUpdateOpeningBalance = viewModel::updateOpeningBalance,
            onAdjustBalance = viewModel::adjustWalletBalance,
            modifier = modifier,
        )
    } else {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (selectedTab == PitakaTab.HOME || selectedTab == PitakaTab.HISTORY) {
                    ExtendedFloatingActionButton(
                        onClick = { quickAddInitialMode = QuickAddMode.EXPENSE },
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
                    onOpenQuickAddExpense = { quickAddInitialMode = QuickAddMode.EXPENSE },
                    onOpenThemeDialog = { showThemeDialog = true },
                    onDeleteTransaction = { id ->
                        scope.launch { viewModel.deleteTransaction(id) }
                    },
                    modifier = Modifier.consumeWindowInsets(innerPadding),
                )

                PitakaTab.HISTORY -> MilestonePlaceholderScreen(
                    title = "History & Monthly Summary",
                    message = "Searchable transaction history, filters, and monthly category bars will be built in Milestone 4.",
                    contentPadding = innerPadding,
                )

                PitakaTab.BILLS_UTANG -> MilestonePlaceholderScreen(
                    title = "Bills & Utang",
                    message = "Recurring bills, reminders, and the Kwaderno per-person utang ledger will be built in Milestone 5.",
                    contentPadding = innerPadding,
                )

                PitakaTab.SAVINGS -> MilestonePlaceholderScreen(
                    title = "Savings & Alkansya Goals",
                    message = "Savings wallet goals, allocations, and 6-month growth progress will be built in Milestone 3.",
                    contentPadding = innerPadding,
                )
            }
        }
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
