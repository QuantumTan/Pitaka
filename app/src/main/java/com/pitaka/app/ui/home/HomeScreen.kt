package com.pitaka.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.ui.components.AdaptiveMaxContentWidth
import com.pitaka.app.ui.components.PitakaLoadingState
import com.pitaka.app.domain.calculator.LoggingStreakSummary
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.BudgetOverview
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.MonthlyCashFlowPoint
import com.pitaka.app.domain.model.PaydayForecast
import com.pitaka.app.domain.model.PendingRoutineItem
import com.pitaka.app.domain.model.RecentTransaction
import com.pitaka.app.domain.model.RoutineSuggestion
import com.pitaka.app.domain.model.TodaySummary
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.UpcomingDueItem
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.CategoryPieChart
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.IncomeExpenseBarChart
import com.pitaka.app.ui.components.PIE_OTHER_CATEGORY_ID
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.ToneIcon
import com.pitaka.app.ui.components.billIcon
import com.pitaka.app.ui.components.passbookSpineCraft
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.tactilePress
import com.pitaka.app.ui.components.walletKindIcon
import com.pitaka.app.ui.components.walletMaterialCraft
import com.pitaka.app.ui.routines.ConfirmRoutineSheet
import com.pitaka.app.ui.theme.CategoryTone
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaExtendedColors
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val HOME_RECENT_LIMIT = 5
private val ShortDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

private enum class HomeSnapshotTab {
    CASHFLOW,
    SPENDING,
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    contentPadding: PaddingValues,
    onOpenWallets: () -> Unit,
    onOpenSavingsTab: () -> Unit,
    onOpenBillsUtangTab: () -> Unit,
    onOpenHistoryTab: () -> Unit,
    onOpenSetupBalances: () -> Unit,
    onOpenQuickAddExpense: () -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenInsights: () -> Unit = {},
    onOpenBudgets: () -> Unit = onOpenInsights,
    onOpenTodayInHistory: () -> Unit = onOpenHistoryTab,
    onOpenDayInHistory: ((Long) -> Unit)? = null,
    onOpenCategoryInHistory: ((YearMonth, String) -> Unit)? = null,
    onOpenTimeline: () -> Unit = onOpenBillsUtangTab,
    onToggleNoSpendToday: () -> Unit = {},
    onDismissBackupReminder: () -> Unit = {},
    onOpenRoutines: () -> Unit = {},
    onSetUpRoutineSuggestion: (RoutineSuggestion) -> Unit = { onOpenRoutines() },
    onDismissRoutineSuggestion: (String) -> Unit = {},
    onConfirmRoutine: suspend (occurrenceId: String, amountCentavos: Long, walletId: String, noteOverride: String?) -> Result<*> = { _, _, _, _ -> Result.success(Unit) },
    onConfirmAllRoutines: suspend () -> Result<*> = { Result.success(Unit) },
    onSkipRoutine: suspend (occurrenceId: String) -> Result<*> = { Result.success(Unit) },
    onSkipOldRoutines: suspend () -> Result<*> = { Result.success(Unit) },
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val haptics = LocalHapticFeedback.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val monthLabel = remember(state.currentMonth) {
        state.currentMonth.month.getDisplayName(TextStyle.FULL, Locale.US)
    }
    val monthShort = remember(state.currentMonth) {
        state.currentMonth.month.getDisplayName(TextStyle.SHORT, Locale.US)
    }

    var maskBalances by rememberSaveable { mutableStateOf(false) }
    var showStreakSheet by rememberSaveable { mutableStateOf(false) }
    var inspectingRowId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmingRoutineId by rememberSaveable { mutableStateOf<String?>(null) }
    var routineActionBusy by remember { mutableStateOf(false) }
    var routineActionError by remember { mutableStateOf<String?>(null) }
    var clearedRoutineIds by remember { mutableStateOf(emptySet<String>()) }
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    var snapshotTab by rememberSaveable { mutableStateOf(HomeSnapshotTab.CASHFLOW) }
    var previewMonthKey by rememberSaveable(state.currentMonth.toString()) {
        mutableStateOf(state.currentMonth.toString())
    }
    val previewMonth = remember(previewMonthKey, state.currentMonth) {
        runCatching { YearMonth.parse(previewMonthKey) }.getOrDefault(state.currentMonth)
    }
    var selectedPieCategoryId by rememberSaveable(state.currentMonth.toString()) {
        mutableStateOf<String?>(null)
    }
    val hasCashFlowTrend = remember(state.monthlyTrend) {
        state.monthlyTrend.any { it.incomeCentavos > 0L || it.expenseCentavos > 0L }
    }
    val hasSpendingCategories = remember(state.overview.monthlySummary) {
        state.overview.monthlySummary.expenseCentavos > 0L &&
            state.overview.monthlySummary.expensesByCategory.any { it.totalCentavos > 0L }
    }

    LaunchedEffect(state.pendingRoutines) {
        val currentIds = state.pendingRoutines.mapTo(hashSetOf()) { it.occurrence.id }
        clearedRoutineIds = clearedRoutineIds.intersect(currentIds)
    }

    val topUpcoming = remember(state.upcomingItems) { state.upcomingItems.take(3) }
    val recentPreview = remember(state.recentTransactions) {
        state.recentTransactions.take(HOME_RECENT_LIMIT)
    }
    val stripWallets = remember(state.wallets) {
        state.everydayWallets.ifEmpty { state.wallets }
    }
    val walletDeckState = rememberLazyListState()

    val layoutDirection = LocalLayoutDirection.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp
    val adaptiveSide = ((screenWidthDp - AdaptiveMaxContentWidth) / 2f).coerceAtLeast(0.dp)
    val horizontalInsets = WindowInsets.displayCutout
        .union(WindowInsets.systemBars)
        .only(WindowInsetsSides.Horizontal)
        .asPaddingValues()
    val startPad = maxOf(
        contentPadding.calculateStartPadding(layoutDirection),
        horizontalInsets.calculateStartPadding(layoutDirection),
    ) + ScreenPadding + adaptiveSide
    val endPad = maxOf(
        contentPadding.calculateEndPadding(layoutDirection),
        horizontalInsets.calculateEndPadding(layoutDirection),
    ) + ScreenPadding + adaptiveSide
    val sectionPadding = PaddingValues(start = startPad, end = endPad)

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 18.dp,
        ),
    ) {
        item(key = "home_header", contentType = "header") {
            Box(modifier = Modifier.padding(sectionPadding)) {
                HomeTopBar(
                    streak = state.loggingStreak,
                    showStreak = state.showLoggingStreak && !state.isFirstTimeEmpty && !state.isLoading,
                    profileDisplayName = state.profileDisplayName,
                    profileAvatarToneIndex = state.profileAvatarToneIndex,
                    reducedMotion = reducedMotion,
                    largeFont = largeFont,
                    extended = extended,
                    haptics = haptics,
                    onOpenStreakSheet = { showStreakSheet = true },
                    onOpenProfile = onOpenSettings,
                )
            }
        }

        if (state.isLoading) {
            item(key = "home_loading", contentType = "loading") {
                Box(modifier = Modifier.padding(sectionPadding)) {
                    PitakaLoadingState("Loading your Pitaka…")
                }
            }
            return@LazyColumn
        }

        if (state.showBackupReminder) {
            item(key = "backup_reminder_banner", contentType = "banner") {
                Column(modifier = Modifier.padding(sectionPadding)) {
                    Spacer(modifier = Modifier.height(10.dp))
                    BackupReminderBanner(
                        largeFont = largeFont,
                        extended = extended,
                        onOpenSettings = onOpenSettings,
                        onDismiss = onDismissBackupReminder,
                    )
                }
            }
        }

        item(key = "home_overview_card", contentType = "overview_card") {
            Column(modifier = Modifier.padding(sectionPadding)) {
                Spacer(modifier = Modifier.height(14.dp))
                PitakaPassbookHero(
                    monthLabel = monthLabel,
                    year = state.currentMonth.year,
                    everydayCentavos = state.overview.everydayTotalCentavos,
                    savingsCentavos = state.overview.totalSavingsCentavos,
                    totalMoneyCentavos = state.overview.totalMoneyCentavos,
                    monthIncomeCentavos = state.overview.monthlySummary.incomeCentavos,
                    monthExpenseCentavos = state.overview.monthlySummary.expenseCentavos,
                    monthNetCentavos = state.overview.monthlySummary.netCentavos,
                    maskBalances = maskBalances,
                    reducedMotion = reducedMotion,
                    largeFont = largeFont,
                    extended = extended,
                    haptics = haptics,
                    onToggleMask = { maskBalances = !maskBalances },
                    onOpenWallets = onOpenWallets,
                    onOpenSavingsTab = onOpenSavingsTab,
                    onOpenHistoryTab = onOpenHistoryTab,
                )
            }
        }

        if (state.pendingRoutines.isNotEmpty()) {
            item(key = "home_pending_routines", contentType = "pending_routines") {
                Column(modifier = Modifier.padding(sectionPadding)) {
                    Spacer(modifier = Modifier.height(18.dp))
                    HomePendingRoutinesSection(
                        pendingRoutines = state.pendingRoutines,
                        todayEpochDay = todayEpochDay,
                        defaultWalletId = state.defaultWalletId,
                        actionsEnabled = !routineActionBusy,
                        clearedOccurrenceIds = clearedRoutineIds,
                        reducedMotion = reducedMotion,
                        errorMessage = routineActionError,
                        onDismissError = { routineActionError = null },
                        onQuickConfirm = { item, walletId ->
                            if (!routineActionBusy) {
                                routineActionBusy = true
                                routineActionError = null
                                coroutineScope.launch {
                                    try {
                                        val result = onConfirmRoutine(
                                            item.occurrence.id,
                                            item.occurrence.expectedAmountCentavos,
                                            walletId,
                                            null,
                                        )
                                        if (result.isSuccess) {
                                            clearedRoutineIds = clearedRoutineIds + item.occurrence.id
                                        } else {
                                            routineActionError = result.exceptionOrNull()?.message
                                                ?: "Could not confirm routine"
                                        }
                                    } finally {
                                        routineActionBusy = false
                                    }
                                }
                            }
                        },
                        onEditAndConfirm = { item -> confirmingRoutineId = item.occurrence.id },
                        onSkip = { occurrenceId ->
                            if (!routineActionBusy) {
                                routineActionBusy = true
                                routineActionError = null
                                coroutineScope.launch {
                                    try {
                                        val result = onSkipRoutine(occurrenceId)
                                        if (result.isSuccess) {
                                            clearedRoutineIds = clearedRoutineIds + occurrenceId
                                        } else {
                                            routineActionError = result.exceptionOrNull()?.message
                                                ?: "Could not skip routine"
                                        }
                                    } finally {
                                        routineActionBusy = false
                                    }
                                }
                            }
                        },
                        onConfirmAll = {
                            if (!routineActionBusy) {
                                routineActionBusy = true
                                routineActionError = null
                                coroutineScope.launch {
                                    try {
                                        val result = onConfirmAllRoutines()
                                        if (result.isFailure) {
                                            routineActionError = result.exceptionOrNull()?.message
                                                ?: "Could not confirm routines"
                                        }
                                    } finally {
                                        routineActionBusy = false
                                    }
                                }
                            }
                        },
                        onSkipOld = {
                            if (!routineActionBusy) {
                                routineActionBusy = true
                                routineActionError = null
                                coroutineScope.launch {
                                    try {
                                        val result = onSkipOldRoutines()
                                        if (result.isFailure) {
                                            routineActionError = result.exceptionOrNull()?.message
                                                ?: "Could not skip missed check-ins"
                                        }
                                    } finally {
                                        routineActionBusy = false
                                    }
                                }
                            }
                        },
                        onOpenRoutines = onOpenRoutines,
                    )
                }
            }
        }

        val topSuggestion = state.topRoutineSuggestion
        if (topSuggestion != null) {
            item(key = "home_routine_suggestion", contentType = "routine_suggestion") {
                Column(modifier = Modifier.padding(sectionPadding)) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HomeRoutineSuggestionStrip(
                        suggestion = topSuggestion,
                        onSetUp = onSetUpRoutineSuggestion,
                        onDismiss = onDismissRoutineSuggestion,
                    )
                }
            }
        }

        if (!state.isFirstTimeEmpty) {
            item(key = "home_pulse_band", contentType = "pulse_band") {
                Column(modifier = Modifier.padding(sectionPadding)) {
                    Spacer(modifier = Modifier.height(22.dp))
                    HomeEditorialPulseBand(
                        todaySummary = state.todaySummary,
                        last7DaysSpend = state.last7DaysSpend,
                        streak = state.loggingStreak,
                        showStreak = state.showLoggingStreak,
                        forecast = state.paydayForecast,
                        maskBalances = maskBalances,
                        reducedMotion = reducedMotion,
                        largeFont = largeFont,
                        extended = extended,
                        haptics = haptics,
                        onOpenTodayInHistory = onOpenTodayInHistory,
                        onOpenDayInHistory = onOpenDayInHistory,
                        onToggleNoSpendToday = onToggleNoSpendToday,
                        onOpenTimeline = onOpenTimeline,
                    )
                }
            }

            if (state.budgetOverview.budgetedCategories.isNotEmpty()) {
                item(key = "home_budgets_glance", contentType = "budgets_glance") {
                    Column(modifier = Modifier.padding(sectionPadding)) {
                        Spacer(modifier = Modifier.height(20.dp))
                        PitakaDivider()
                        Spacer(modifier = Modifier.height(14.dp))
                        HomeBudgetsEditorialStrip(
                            overview = state.budgetOverview,
                            maskBalances = maskBalances,
                            reducedMotion = reducedMotion,
                            largeFont = largeFont,
                            extended = extended,
                            onOpenBudgets = onOpenBudgets,
                        )
                    }
                }
            }
        }

        if (state.isFirstTimeEmpty) {
            item(key = "first_time_setup", contentType = "setup") {
                Column(modifier = Modifier.padding(sectionPadding)) {
                    Spacer(modifier = Modifier.height(20.dp))
                    FirstTimeSetupCard(
                        extended = extended,
                        onOpenSetupBalances = onOpenSetupBalances,
                    )
                }
            }
        } else if (stripWallets.isNotEmpty()) {
            item(key = "home_wallets_strip", contentType = "wallet_deck") {
                Spacer(modifier = Modifier.height(24.dp))
                SectionHeader(
                    title = "Wallets",
                    actionLabel = "Manage",
                    onActionClick = onOpenWallets,
                    modifier = Modifier.padding(sectionPadding),
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    state = walletDeckState,
                    flingBehavior = rememberSnapFlingBehavior(walletDeckState),
                    contentPadding = sectionPadding,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(
                        items = stripWallets,
                        key = { _, it -> it.wallet.id },
                        contentType = { _, it -> it.wallet.kind },
                    ) { index, walletItem ->
                        HomeWalletSlip(
                            item = walletItem,
                            index = index,
                            deckState = walletDeckState,
                            maskBalances = maskBalances,
                            reducedMotion = reducedMotion,
                            largeFont = largeFont,
                            extended = extended,
                            onClick = onOpenWallets,
                        )
                    }
                }
            }
        }

        if ((hasCashFlowTrend || hasSpendingCategories) && !state.isFirstTimeEmpty) {
            val activeTab = when {
                hasCashFlowTrend && hasSpendingCategories -> snapshotTab
                hasCashFlowTrend -> HomeSnapshotTab.CASHFLOW
                else -> HomeSnapshotTab.SPENDING
            }
            item(key = "home_month_snapshot", contentType = "month_snapshot") {
                Column(modifier = Modifier.padding(sectionPadding)) {
                    Spacer(modifier = Modifier.height(26.dp))
                    HomeMonthSnapshotSection(
                        activeTab = activeTab,
                        showToggle = hasCashFlowTrend && hasSpendingCategories,
                        onSelectTab = { snapshotTab = it },
                        points = state.monthlyTrend,
                        selectedMonth = previewMonth,
                        onSelectMonth = { previewMonthKey = it.toString() },
                        monthShort = monthShort,
                        categories = state.overview.monthlySummary.expensesByCategory,
                        totalExpenseCentavos = state.overview.monthlySummary.expenseCentavos,
                        selectedCategoryId = selectedPieCategoryId,
                        onToggleCategory = { catId ->
                            selectedPieCategoryId = if (selectedPieCategoryId == catId) null else catId
                        },
                        onOpenCategoryInHistory = onOpenCategoryInHistory?.let { callback ->
                            { categoryId -> callback(state.currentMonth, categoryId) }
                        },
                        maskBalances = maskBalances,
                        reducedMotion = reducedMotion,
                        largeFont = largeFont,
                        extended = extended,
                        onOpenInsights = onOpenInsights,
                    )
                }
            }
        }

        if (topUpcoming.isEmpty()) {
            item(key = "upcoming_clear_strip", contentType = "upcoming_clear") {
                Column(modifier = Modifier.padding(sectionPadding)) {
                    Spacer(modifier = Modifier.height(22.dp))
                    UpcomingClearStrip(
                        largeFont = largeFont,
                        onOpenBillsUtangTab = onOpenBillsUtangTab,
                    )
                }
            }
        } else {
            item(key = "upcoming_list", contentType = "upcoming_list") {
                Column(modifier = Modifier.padding(sectionPadding)) {
                    Spacer(modifier = Modifier.height(24.dp))
                    SectionHeader(
                        title = "Upcoming (${state.upcomingItems.size})",
                        actionLabel = "Bills & Utang",
                        onActionClick = onOpenBillsUtangTab,
                    )
                    Column(modifier = Modifier.fillMaxWidth()) {
                        topUpcoming.forEachIndexed { index, item ->
                            UpcomingRow(
                                item = item,
                                todayEpochDay = todayEpochDay,
                                maskBalances = maskBalances,
                                extended = extended,
                                onClick = onOpenBillsUtangTab,
                            )
                            if (index < topUpcoming.lastIndex) {
                                PitakaDivider(startIndent = 54.dp)
                            }
                        }
                    }
                }
            }
        }

        item(key = "recent_header", contentType = "section_header") {
            Column(modifier = Modifier.padding(sectionPadding)) {
                Spacer(modifier = Modifier.height(24.dp))
                SectionHeader(
                    title = "Recent",
                    actionLabel = if (state.recentTransactions.isNotEmpty()) "History" else null,
                    onActionClick = onOpenHistoryTab,
                )
            }
        }

        if (recentPreview.isEmpty()) {
            item(key = "recent_empty", contentType = "recent_empty") {
                Box(modifier = Modifier.padding(sectionPadding)) {
                    EmptyState(
                        title = "No entries yet",
                        body = "Tap + below to record your first expense or income.",
                        actionLabel = if (!state.isFirstTimeEmpty) "Log expense" else null,
                        onAction = if (!state.isFirstTimeEmpty) onOpenQuickAddExpense else null,
                    )
                }
            }
        } else {
            itemsIndexed(
                items = recentPreview,
                key = { _, row -> "recent_${row.id}" },
                contentType = { _, _ -> "recent_row" },
            ) { index, row ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(sectionPadding),
                ) {
                    SwipeableRecentActivityRow(
                        row = row,
                        todayEpochDay = todayEpochDay,
                        maskBalances = maskBalances,
                        extended = extended,
                        haptics = haptics,
                        onInspect = { inspectingRowId = row.id },
                        onDelete = { onDeleteTransaction(row.id) },
                    )
                    if (index < recentPreview.lastIndex) {
                        PitakaDivider(startIndent = 54.dp)
                    }
                }
            }
        }
    }

    val selectedRow = inspectingRowId?.let { id ->
        state.recentTransactions.firstOrNull { it.id == id }
    }
    if (selectedRow != null) {
        RecentEntryActionSheet(
            row = selectedRow,
            todayEpochDay = todayEpochDay,
            maskBalances = maskBalances,
            extended = extended,
            onDismiss = { inspectingRowId = null },
            onOpenHistory = {
                inspectingRowId = null
                if (onOpenDayInHistory != null) {
                    val epochDay = Instant.ofEpochMilli(selectedRow.occurredAtMillis)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate()
                        .toEpochDay()
                    onOpenDayInHistory(epochDay)
                } else {
                    onOpenHistoryTab()
                }
            },
            onDelete = {
                inspectingRowId = null
                onDeleteTransaction(selectedRow.id)
            },
        )
    }

    val pendingRoutine = confirmingRoutineId?.let { id ->
        state.pendingRoutines.firstOrNull { it.occurrence.id == id }
    }
    if (pendingRoutine != null) {
        ConfirmRoutineSheet(
            item = pendingRoutine,
            wallets = state.wallets,
            fallbackWalletId = state.defaultWalletId,
            todayEpochDay = todayEpochDay,
            onDismiss = { confirmingRoutineId = null },
            onConfirm = onConfirmRoutine,
            onSkip = onSkipRoutine,
        )
    }

    if (showStreakSheet) {
        CheckInPassbookSheet(
            streak = state.loggingStreak,
            todayEpochDay = todayEpochDay,
            reducedMotion = reducedMotion,
            extended = extended,
            haptics = haptics,
            onDismiss = { showStreakSheet = false },
            onOpenQuickAddExpense = onOpenQuickAddExpense,
            onToggleNoSpendToday = onToggleNoSpendToday,
            onOpenSettings = onOpenSettings,
        )
    }
}

@Composable
private fun HomeEditorialPulseBand(
    todaySummary: TodaySummary,
    last7DaysSpend: List<DailySpendPoint>,
    streak: LoggingStreakSummary,
    showStreak: Boolean,
    forecast: PaydayForecast?,
    maskBalances: Boolean,
    reducedMotion: Boolean,
    largeFont: Boolean,
    extended: PitakaExtendedColors,
    haptics: HapticFeedback,
    onOpenTodayInHistory: () -> Unit,
    onOpenDayInHistory: ((Long) -> Unit)?,
    onToggleNoSpendToday: () -> Unit,
    onOpenTimeline: () -> Unit,
) {
    var inspectedEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val inspectedPoint = remember(last7DaysSpend, inspectedEpochDay) {
        inspectedEpochDay?.let { target ->
            last7DaysSpend.firstOrNull { it.date.toEpochDay() == target }
        }
    }
    val todayPoint = last7DaysSpend.lastOrNull()
    val activePastPoint = inspectedPoint?.takeIf { it.date != todayPoint?.date }

    val headerLabel = if (activePastPoint != null) {
        val dayShort = activePastPoint.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)
        "$dayShort, ${activePastPoint.date.format(ShortDateFormatter)}"
    } else {
        "Today"
    }
    val amountText = when {
        maskBalances -> "₱ ••••"
        activePastPoint != null -> Money.formatPhp(activePastPoint.expenseCentavos)
        todaySummary.expenseCentavos > 0L -> Money.formatPhp(todaySummary.expenseCentavos)
        todaySummary.incomeCentavos > 0L -> Money.formatPhp(todaySummary.incomeCentavos, showSign = true)
        else -> "₱0"
    }
    val subtitle = when {
        activePastPoint != null -> "Tap to view in History"
        todaySummary.entryCount > 0 -> {
            val word = if (todaySummary.entryCount == 1) "entry" else "entries"
            "${todaySummary.entryCount} $word today"
        }
        streak.markedNoSpendToday -> "No gastos day checked in"
        else -> "No gastos logged yet"
    }

    val sparkReveal = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(last7DaysSpend.size, reducedMotion) {
        if (reducedMotion) {
            sparkReveal.snapTo(1f)
        } else {
            sparkReveal.snapTo(0f)
            sparkReveal.animateTo(1f, tween(220, easing = PitakaMotion.EaseOutExpo))
        }
    }

    val sparkStats = remember(last7DaysSpend) {
        val maxSpend = (last7DaysSpend.maxOfOrNull { it.expenseCentavos } ?: 0L).coerceAtLeast(100L)
        val weekTotal = last7DaysSpend.sumOf { it.expenseCentavos }
        maxSpend to weekTotal
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val todayTextBlock: @Composable (Modifier) -> Unit = { colModifier ->
            Column(
                modifier = colModifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (activePastPoint != null) {
                            "Open $headerLabel in History"
                        } else {
                            "Open today in History"
                        },
                        onClick = {
                            if (activePastPoint != null && onOpenDayInHistory != null) {
                                onOpenDayInHistory(activePastPoint.date.toEpochDay())
                            } else {
                                onOpenTodayInHistory()
                            }
                        },
                    )
                    .semantics(mergeDescendants = true) {}
                    .heightIn(min = 48.dp)
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = headerLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (activePastPoint != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = amountText,
                    style = PitakaAmountStyles.section,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics {
                        if (maskBalances) contentDescription = "Daily amount hidden"
                    },
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        activePastPoint != null -> MaterialTheme.colorScheme.primary
                        streak.markedNoSpendToday -> extended.positive
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = if (largeFont) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val sparklineBlock: @Composable (Modifier) -> Unit = { sparkModifier ->
            val (maxSpend, _) = sparkStats
            val primaryColor = MaterialTheme.colorScheme.primary
            val activeBarColor = extended.chartMutedInk
            val idleBarColor = extended.control
            val outlineColor = MaterialTheme.colorScheme.outline
            val baselineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
            val reveal = sparkReveal.value

            Column(
                modifier = sparkModifier,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            val baselineY = size.height - 18.dp.toPx()
                            drawLine(
                                color = baselineColor,
                                start = Offset(0f, baselineY),
                                end = Offset(size.width, baselineY),
                                strokeWidth = 1.dp.toPx(),
                            )
                        },
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    last7DaysSpend.forEachIndexed { idx, pt ->
                        val epochDay = pt.date.toEpochDay()
                        val isToday = idx == last7DaysSpend.lastIndex
                        val isSelected = if (inspectedPoint != null) {
                            epochDay == inspectedPoint.date.toEpochDay()
                        } else {
                            isToday
                        }
                        val hasSpend = pt.expenseCentavos > 0L
                        val targetFraction = if (hasSpend) {
                            (pt.expenseCentavos.toFloat() / maxSpend.toFloat()).coerceIn(0.22f, 1f)
                        } else {
                            0.18f
                        }
                        val barFraction = (targetFraction * reveal).coerceAtLeast(0.12f)
                        val dayInitial = remember(pt.date) {
                            pt.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.US)
                        }
                        val dayShort = remember(pt.date) {
                            pt.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)
                        }
                        val barDesc = buildString {
                            append("$dayShort ${pt.date.dayOfMonth}")
                            if (isToday) append(", today")
                            append(": ")
                            append(if (maskBalances) "amount hidden" else Money.formatPhp(pt.expenseCentavos))
                        }
                        val fillColor = when {
                            isSelected -> primaryColor
                            hasSpend -> activeBarColor
                            else -> idleBarColor
                        }
                        val strokeColor = if (!hasSpend && !isSelected) outlineColor else Color.Transparent

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = "Inspect $dayShort ${pt.date.dayOfMonth}",
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (inspectedEpochDay == epochDay) {
                                            if (onOpenDayInHistory != null) {
                                                onOpenDayInHistory(epochDay)
                                            } else {
                                                onOpenTodayInHistory()
                                            }
                                        } else {
                                            inspectedEpochDay = epochDay
                                        }
                                    },
                                )
                                .clearAndSetSemantics {
                                    contentDescription = barDesc
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .padding(horizontal = 1.dp)
                                    .drawBehind {
                                        val barHeight = (size.height * barFraction).coerceAtLeast(4.dp.toPx())
                                        val top = size.height - barHeight
                                        val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                        drawRoundRect(
                                            color = fillColor,
                                            topLeft = Offset(0f, top),
                                            size = Size(size.width, barHeight),
                                            cornerRadius = corner,
                                        )
                                        if (strokeColor != Color.Transparent) {
                                            val strokeW = 1.dp.toPx()
                                            drawRoundRect(
                                                color = strokeColor,
                                                topLeft = Offset(strokeW / 2f, top + strokeW / 2f),
                                                size = Size(size.width - strokeW, (barHeight - strokeW).coerceAtLeast(1f)),
                                                cornerRadius = corner,
                                                style = Stroke(width = strokeW),
                                            )
                                        }
                                    },
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = dayInitial,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        if (largeFont) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                todayTextBlock(Modifier.fillMaxWidth())
                if (last7DaysSpend.size == 7) {
                    sparklineBlock(Modifier.fillMaxWidth())
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                todayTextBlock(Modifier.weight(1f))
                if (last7DaysSpend.size == 7) {
                    sparklineBlock(Modifier.width(142.dp))
                }
            }
        }

        if (todaySummary.entryCount == 0 && showStreak) {
            val isChecked = streak.markedNoSpendToday
            val pillBg by animateColorAsState(
                targetValue = if (isChecked) extended.positiveContainer else extended.control,
                animationSpec = if (reducedMotion) snap() else tween(200),
                label = "noGastosBg",
            )
            val pillFg by animateColorAsState(
                targetValue = if (isChecked) extended.positive else MaterialTheme.colorScheme.onSurface,
                animationSpec = if (reducedMotion) snap() else tween(200),
                label = "noGastosFg",
            )
            val checkInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .then(if (reducedMotion) Modifier else Modifier.animateContentSize())
                    .tactilePress(checkInteraction, pressedScale = 0.96f, reducedMotion = reducedMotion)
                    .clip(MaterialTheme.shapes.small)
                    .background(pillBg)
                    .border(1.dp, if (isChecked) extended.positive.copy(alpha = 0.35f) else extended.divider, MaterialTheme.shapes.small)
                    .toggleable(
                        value = isChecked,
                        interactionSource = checkInteraction,
                        indication = ripple(color = pillFg),
                        role = Role.Switch,
                        onValueChange = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleNoSpendToday()
                        },
                    )
                    .semantics(mergeDescendants = true) {}
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(
                    targetState = isChecked,
                    transitionSpec = {
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            (scaleIn(PitakaMotion.TactileSpring) + fadeIn(tween(140))) togetherWith
                                (scaleOut(tween(100)) + fadeOut(tween(100)))
                        }
                    },
                    label = "noGastosIcon",
                ) { checked ->
                    if (checked) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = pillFg,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = pillFg,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    text = if (isChecked) "No gastos checked in" else "Mark no gastos today",
                    style = MaterialTheme.typography.labelLarge,
                    color = pillFg,
                )
            }
        }

        if (forecast != null) {
            val paydayDate = remember(forecast.nextPaydayEpochDay) {
                LocalDate.ofEpochDay(forecast.nextPaydayEpochDay).format(ShortDateFormatter)
            }
            val projectedText = if (maskBalances) "₱ ••••" else Money.formatPhp(forecast.projectedLeftBeforePaydayCentavos)
            val isTight = !maskBalances && forecast.projectedLeftBeforePaydayCentavos < 0L
            val dueSummary = when {
                forecast.dueItemCount == 0 -> "All clear until $paydayDate"
                forecast.dueItemCount == 1 -> "1 item due before $paydayDate"
                else -> "${forecast.dueItemCount} items due before $paydayDate"
            }

            PitakaDivider()
            val runwayModifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Open bills timeline",
                    onClick = onOpenTimeline,
                )
                .semantics(mergeDescendants = true) {}
                .heightIn(min = 52.dp)
                .padding(vertical = 4.dp)

            if (largeFont) {
                Column(
                    modifier = runwayModifier,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Projected left before $paydayDate",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = projectedText,
                        style = PitakaAmountStyles.section,
                        color = if (isTight) extended.warning else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics {
                            if (maskBalances) contentDescription = "Projected amount hidden"
                        },
                    )
                    Text(
                        text = dueSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isTight) extended.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Row(
                    modifier = runwayModifier,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Projected left before $paydayDate",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = dueSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isTight) extended.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = projectedText,
                        style = PitakaAmountStyles.section,
                        color = if (isTight) extended.warning else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics {
                            if (maskBalances) contentDescription = "Projected amount hidden"
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeBudgetsEditorialStrip(
    overview: BudgetOverview,
    maskBalances: Boolean,
    reducedMotion: Boolean,
    largeFont: Boolean,
    extended: PitakaExtendedColors,
    onOpenBudgets: () -> Unit,
) {
    val targetProgress = if (overview.totalPlannedCentavos > 0L) {
        (overview.totalBudgetedSpentCentavos.toFloat() / overview.totalPlannedCentavos.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animatedProgressState = animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (reducedMotion) snap() else tween(360, easing = PitakaMotion.EaseOutExpo),
        label = "homeBudgetBar",
    )
    val statusText = when {
        maskBalances -> "••••"
        overview.isOverPlan -> "${Money.formatPhp(-overview.totalRemainingCentavos)} over plan"
        else -> "${Money.formatPhp(overview.totalRemainingCentavos)} left"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(
                role = Role.Button,
                onClickLabel = "Open monthly budgets",
                onClick = onOpenBudgets,
            )
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (largeFont) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Monthly budgets",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (overview.isOverPlan) extended.warning else extended.positive,
                    modifier = Modifier.semantics {
                        if (maskBalances) contentDescription = "Budget status hidden"
                    },
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Monthly budgets",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .semantics { heading() },
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (overview.isOverPlan) extended.warning else extended.positive,
                    modifier = Modifier.semantics {
                        if (maskBalances) contentDescription = "Budget status hidden"
                    },
                )
            }
        }
        val budgetFillColor = if (overview.isOverPlan) extended.warning else MaterialTheme.colorScheme.primary
        val budgetTrackColor = extended.control
        val budgetTrackBorder = MaterialTheme.colorScheme.outline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(3.5.dp))
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(targetProgress, 0f..1f)
                }
                .drawBehind {
                    val corner = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx())
                    val strokeW = 1.dp.toPx()
                    drawRoundRect(color = budgetTrackColor, cornerRadius = corner)
                    drawRoundRect(
                        color = budgetTrackBorder,
                        topLeft = Offset(strokeW / 2f, strokeW / 2f),
                        size = Size(size.width - strokeW, size.height - strokeW),
                        cornerRadius = corner,
                        style = Stroke(width = strokeW),
                    )
                    val width = size.width * animatedProgressState.value.coerceIn(0f, 1f)
                    if (width > 0.5f) {
                        drawRoundRect(
                            color = budgetFillColor,
                            topLeft = Offset.Zero,
                            size = Size(width, size.height),
                            cornerRadius = corner,
                        )
                    }
                },
        )
        overview.budgetedCategories.take(2).forEach { cat ->
            val catValueText = if (maskBalances) {
                "••••"
            } else {
                "${Money.formatPhp(cat.spentCentavos)} / ${Money.formatPhp(cat.limitCentavos)}"
            }
            if (largeFont) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = cat.category.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = catValueText,
                            style = PitakaAmountStyles.compact,
                            color = if (cat.isOverPlan) extended.warning else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (maskBalances) Modifier.semantics { contentDescription = "Amount hidden" } else Modifier,
                        )
                        if (cat.isOverPlan && !maskBalances) {
                            BudgetOverTag(extended = extended)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = cat.category.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = catValueText,
                            style = PitakaAmountStyles.compact,
                            color = if (cat.isOverPlan) extended.warning else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (maskBalances) Modifier.semantics { contentDescription = "Amount hidden" } else Modifier,
                        )
                        if (cat.isOverPlan && !maskBalances) {
                            BudgetOverTag(extended = extended)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetOverTag(extended: PitakaExtendedColors) {
    Box(
        modifier = Modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .background(extended.warningContainer)
            .border(1.dp, extended.warning.copy(alpha = 0.4f), MaterialTheme.shapes.extraSmall)
            .padding(horizontal = 6.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Over",
            style = MaterialTheme.typography.labelSmall,
            color = extended.warning,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeMonthSnapshotSection(
    activeTab: HomeSnapshotTab,
    showToggle: Boolean,
    onSelectTab: (HomeSnapshotTab) -> Unit,
    points: List<MonthlyCashFlowPoint>,
    selectedMonth: YearMonth,
    onSelectMonth: (YearMonth) -> Unit,
    monthShort: String,
    categories: List<CategorySpend>,
    totalExpenseCentavos: Long,
    selectedCategoryId: String?,
    onToggleCategory: (String) -> Unit,
    onOpenCategoryInHistory: ((String) -> Unit)?,
    maskBalances: Boolean,
    reducedMotion: Boolean,
    largeFont: Boolean,
    extended: PitakaExtendedColors,
    onOpenInsights: () -> Unit,
) {
    val activePoint = points.firstOrNull { it.yearMonth == selectedMonth } ?: points.lastOrNull()
    val inspectedCategory = remember(categories, selectedCategoryId) {
        categories.firstOrNull { it.categoryId == selectedCategoryId }
    }
    val isOtherSelected = selectedCategoryId == PIE_OTHER_CATEGORY_ID
    val showDrillDown = (inspectedCategory != null && onOpenCategoryInHistory != null) || isOtherSelected

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionHeader(
            title = "Month snapshot",
            actionLabel = "Insights",
            onActionClick = onOpenInsights,
        )

        if (showToggle) {
            PitakaSlidingSegmentBar(
                options = listOf(HomeSnapshotTab.CASHFLOW, HomeSnapshotTab.SPENDING),
                selectedOption = activeTab,
                labelFor = { if (it == HomeSnapshotTab.CASHFLOW) "Cashflow" else "Spending" },
                onSelect = onSelectTab,
                reducedMotion = reducedMotion,
            )
        }

        AnimatedContent(
            targetState = activeTab,
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                }
            },
            label = "homeMonthSnapshotContent",
        ) { tab ->
            when (tab) {
                HomeSnapshotTab.CASHFLOW -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (activePoint != null) {
                            val activeMonthLabel = "${activePoint.yearMonth.month.getDisplayName(TextStyle.SHORT, Locale.US)} ${activePoint.yearMonth.year}"
                            val inText = if (maskBalances) "••••" else Money.formatPhp(activePoint.incomeCentavos, showSign = true)
                            val outText = if (maskBalances) {
                                "••••"
                            } else if (activePoint.expenseCentavos > 0L) {
                                Money.formatPhp(-activePoint.expenseCentavos)
                            } else {
                                Money.formatPhp(0L)
                            }
                            val inMod = if (maskBalances) Modifier.semantics { contentDescription = "Income hidden" } else Modifier
                            val outMod = if (maskBalances) Modifier.semantics { contentDescription = "Expense hidden" } else Modifier
                            if (largeFont) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = activeMonthLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = inText,
                                            style = PitakaAmountStyles.compact,
                                            color = extended.positive,
                                            maxLines = 1,
                                            modifier = inMod,
                                        )
                                        Text(
                                            text = outText,
                                            style = PitakaAmountStyles.compact,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            modifier = outMod,
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = activeMonthLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f, fill = false),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = inText,
                                            style = PitakaAmountStyles.compact,
                                            color = extended.positive,
                                            maxLines = 1,
                                            modifier = inMod,
                                        )
                                        Text(
                                            text = outText,
                                            style = PitakaAmountStyles.compact,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            modifier = outMod,
                                        )
                                    }
                                }
                            }
                        }
                        IncomeExpenseBarChart(
                            points = points,
                            selectedMonth = selectedMonth,
                            onSelectMonth = onSelectMonth,
                            compact = true,
                            reducedMotion = reducedMotion,
                        )
                    }
                }

                HomeSnapshotTab.SPENDING -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CategoryPieChart(
                            categories = categories,
                            totalExpenseCentavos = totalExpenseCentavos,
                            selectedCategoryId = selectedCategoryId,
                            onToggleCategory = onToggleCategory,
                            maskBalances = maskBalances,
                            reducedMotion = reducedMotion,
                        )
                        AnimatedVisibility(
                            visible = showDrillDown,
                            enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(200, easing = PitakaMotion.EaseOutExpo)) + fadeIn(tween(150)),
                            exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(140)) + fadeOut(tween(100)),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                if (inspectedCategory != null && onOpenCategoryInHistory != null) {
                                    TextButton(
                                        onClick = { onOpenCategoryInHistory(inspectedCategory.categoryId) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("View ${inspectedCategory.categoryName} in $monthShort History")
                                    }
                                } else if (isOtherSelected) {
                                    TextButton(
                                        onClick = onOpenInsights,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("See all in Insights")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    streak: LoggingStreakSummary,
    showStreak: Boolean,
    profileDisplayName: String,
    profileAvatarToneIndex: Int,
    reducedMotion: Boolean,
    largeFont: Boolean,
    extended: PitakaExtendedColors,
    haptics: HapticFeedback,
    onOpenStreakSheet: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    val avatarTone = extended.categoryTone(profileAvatarToneIndex)
    val initials = remember(profileDisplayName) {
        profileDisplayName
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
    }

    val profileButton: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(
                    role = Role.Button,
                    onClick = onOpenProfile,
                )
                .clearAndSetSemantics {
                    contentDescription = "Profile"
                },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = avatarTone.container,
                border = BorderStroke(1.dp, avatarTone.content.copy(alpha = 0.25f)),
                modifier = Modifier.sizeIn(minWidth = 40.dp, minHeight = 40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (initials.isNotEmpty()) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.labelLarge,
                            color = avatarTone.content,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = avatarTone.content,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }

    if (largeFont) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Pitaka",
                    style = PitakaAmountStyles.brandWordmark,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                profileButton()
            }
            if (profileDisplayName.isNotBlank() || showStreak) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (profileDisplayName.isNotBlank()) {
                        Text(
                            text = "Hi, $profileDisplayName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    if (showStreak) {
                        CheckInStreakBadge(
                            streak = streak,
                            extended = extended,
                            reducedMotion = reducedMotion,
                            haptics = haptics,
                            onClick = onOpenStreakSheet,
                        )
                    }
                }
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pitaka",
                    style = PitakaAmountStyles.brandWordmark,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                if (profileDisplayName.isNotBlank()) {
                    Text(
                        text = "Hi, $profileDisplayName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showStreak) {
                    CheckInStreakBadge(
                        streak = streak,
                        extended = extended,
                        reducedMotion = reducedMotion,
                        haptics = haptics,
                        onClick = onOpenStreakSheet,
                    )
                }

                profileButton()
            }
        }
    }
}

@Composable
private fun PitakaPassbookHero(
    monthLabel: String,
    year: Int,
    everydayCentavos: Long,
    savingsCentavos: Long,
    totalMoneyCentavos: Long,
    monthIncomeCentavos: Long,
    monthExpenseCentavos: Long,
    monthNetCentavos: Long,
    maskBalances: Boolean,
    reducedMotion: Boolean,
    largeFont: Boolean,
    extended: PitakaExtendedColors,
    haptics: HapticFeedback,
    onToggleMask: () -> Unit,
    onOpenWallets: () -> Unit,
    onOpenSavingsTab: () -> Unit,
    onOpenHistoryTab: () -> Unit,
) {
    val hero = extended.brandHero
    val balanceInteraction = remember { MutableInteractionSource() }
    val incomeText = if (maskBalances) "••••" else Money.formatPhp(monthIncomeCentavos, showSign = true)
    val expenseText = if (maskBalances) {
        "••••"
    } else if (monthExpenseCentavos > 0L) {
        Money.formatPhp(-monthExpenseCentavos)
    } else {
        Money.formatPhp(0L)
    }
    val netText = if (maskBalances) "••••" else Money.formatPhp(monthNetCentavos, showSign = true)
    val mintOnBlue = hero.positiveAccent
    val coralOnBlue = hero.negativeAccent
    val subtleRule = hero.onSurface.copy(alpha = 0.16f)
    val netColor = when {
        monthNetCentavos > 0L -> mintOnBlue
        monthNetCentavos < 0L -> coralOnBlue
        else -> hero.onSurface
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = hero.surface,
        border = BorderStroke(1.dp, hero.border),
    ) {
        Column(modifier = Modifier.fillMaxWidth().passbookSpineCraft()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 12.dp, top = 16.dp, bottom = 18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (largeFont) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Total balance",
                                style = MaterialTheme.typography.bodyMedium,
                                color = hero.onSurfaceMuted,
                            )
                            Text(
                                text = "$monthLabel $year",
                                style = MaterialTheme.typography.labelMedium,
                                color = hero.onSurfaceMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Total balance",
                                style = MaterialTheme.typography.bodyMedium,
                                color = hero.onSurfaceMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$monthLabel $year",
                                style = MaterialTheme.typography.labelMedium,
                                color = hero.onSurfaceMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleMask()
                        },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(hero.chipSurface),
                            contentAlignment = Alignment.Center,
                        ) {
                            AnimatedContent(
                                targetState = maskBalances,
                                transitionSpec = {
                                    if (reducedMotion) {
                                        EnterTransition.None togetherWith ExitTransition.None
                                    } else {
                                        (scaleIn(PitakaMotion.TactileSpring) + fadeIn(tween(120))) togetherWith
                                            (scaleOut(tween(90)) + fadeOut(tween(90)))
                                    }
                                },
                                label = "maskEyeIcon",
                            ) { masked ->
                                Icon(
                                    imageVector = if (masked) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (masked) "Show balances" else "Hide balances",
                                    tint = hero.onSurface,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp, top = 4.dp, bottom = 16.dp)
                        .clip(MaterialTheme.shapes.small)
                        .tactilePress(
                            interactionSource = balanceInteraction,
                            pressedScale = 0.985f,
                            reducedMotion = reducedMotion,
                        )
                        .clickable(
                            interactionSource = balanceInteraction,
                            indication = ripple(color = hero.onSurface),
                            role = Role.Button,
                            onClickLabel = "Open wallets",
                            onClick = onOpenWallets,
                        ),
                ) {
                    RollingPesoText(
                        text = if (maskBalances) "₱ ••••••" else Money.formatPhp(totalMoneyCentavos),
                        style = PitakaAmountStyles.heroDisplay,
                        color = hero.onSurface,
                        reducedMotion = reducedMotion || maskBalances,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                if (maskBalances) contentDescription = "Total balance hidden"
                            },
                    )
                }

                Box(modifier = Modifier.padding(end = 8.dp)) {
                    EverydaySavingsSplitBar(
                        everydayCentavos = everydayCentavos,
                        savingsCentavos = savingsCentavos,
                        maskBalances = maskBalances,
                        reducedMotion = reducedMotion,
                        trackColor = hero.track,
                        everydayColor = hero.onSurface,
                        savingsColor = mintOnBlue,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(subtleRule),
            )

            if (largeFont) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OverviewSplitCell(
                        label = "Everyday wallets",
                        value = if (maskBalances) "₱ ••••" else Money.formatPhp(everydayCentavos),
                        masked = maskBalances,
                        labelColor = hero.onSurfaceMuted,
                        valueColor = hero.onSurface,
                        onClick = onOpenWallets,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(subtleRule))
                    OverviewSplitCell(
                        label = "Savings (Alkansya)",
                        value = if (maskBalances) "₱ ••••" else Money.formatPhp(savingsCentavos),
                        masked = maskBalances,
                        labelColor = hero.onSurfaceMuted,
                        valueColor = mintOnBlue,
                        onClick = onOpenSavingsTab,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                ) {
                    OverviewSplitCell(
                        label = "Everyday wallets",
                        value = if (maskBalances) "₱ ••••" else Money.formatPhp(everydayCentavos),
                        masked = maskBalances,
                        labelColor = hero.onSurfaceMuted,
                        valueColor = hero.onSurface,
                        onClick = onOpenWallets,
                        modifier = Modifier.weight(1f),
                    )
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(subtleRule))
                    OverviewSplitCell(
                        label = "Savings (Alkansya)",
                        value = if (maskBalances) "₱ ••••" else Money.formatPhp(savingsCentavos),
                        masked = maskBalances,
                        labelColor = hero.onSurfaceMuted,
                        valueColor = mintOnBlue,
                        onClick = onOpenSavingsTab,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(subtleRule),
            )

            if (largeFont) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(hero.footerSurface)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Open monthly history",
                            onClick = onOpenHistoryTab,
                        )
                        .padding(start = 24.dp, end = 20.dp, top = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HeroFlowRow("In", incomeText, hero.onSurfaceMuted, mintOnBlue, masked = maskBalances)
                    HeroFlowRow("Out", expenseText, hero.onSurfaceMuted, hero.onSurface, masked = maskBalances)
                    HeroFlowRow("Month net", netText, hero.onSurfaceMuted, netColor, masked = maskBalances)
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(hero.footerSurface)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Open monthly history",
                            onClick = onOpenHistoryTab,
                        )
                        .heightIn(min = 58.dp)
                        .padding(start = 24.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeroFlowColumn(
                        label = "In",
                        value = incomeText,
                        labelColor = hero.onSurfaceMuted,
                        valueColor = mintOnBlue,
                        alignment = Alignment.Start,
                        masked = maskBalances,
                        modifier = Modifier.weight(1f),
                    )
                    HeroFlowColumn(
                        label = "Out",
                        value = expenseText,
                        labelColor = hero.onSurfaceMuted,
                        valueColor = hero.onSurface,
                        alignment = Alignment.CenterHorizontally,
                        masked = maskBalances,
                        modifier = Modifier.weight(1f),
                    )
                    HeroFlowColumn(
                        label = "Month net",
                        value = netText,
                        labelColor = hero.onSurfaceMuted,
                        valueColor = netColor,
                        alignment = Alignment.End,
                        masked = maskBalances,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun EverydaySavingsSplitBar(
    everydayCentavos: Long,
    savingsCentavos: Long,
    maskBalances: Boolean,
    reducedMotion: Boolean,
    trackColor: Color,
    everydayColor: Color,
    savingsColor: Color,
) {
    val safeEveryday = everydayCentavos.coerceAtLeast(0L)
    val safeSavings = savingsCentavos.coerceAtLeast(0L)
    val combined = safeEveryday + safeSavings
    val targetEverydayRatio = if (combined > 0L && !maskBalances) {
        (safeEveryday.toFloat() / combined.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val targetSavingsRatio = if (combined > 0L && !maskBalances) {
        (safeSavings.toFloat() / combined.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val animatedEverydayState = animateFloatAsState(
        targetValue = targetEverydayRatio,
        animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo),
        label = "everydaySplitRatio",
    )
    val animatedSavingsState = animateFloatAsState(
        targetValue = targetSavingsRatio,
        animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo),
        label = "savingsSplitRatio",
    )

    val everydayPct = (targetEverydayRatio * 100f).roundToInt()
    val savingsPct = (targetSavingsRatio * 100f).roundToInt()
    val description = when {
        maskBalances -> "Balance allocation hidden"
        combined <= 0L -> "No balance allocated yet"
        else -> "Balance split: $everydayPct% everyday wallets, $savingsPct% savings"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape)
            .background(trackColor)
            .semantics { contentDescription = description }
            .drawBehind {
                val gapPx = 3.dp.toPx()
                val radius = CornerRadius(size.height / 2f)
                val everydayFrac = animatedEverydayState.value
                val savingsFrac = animatedSavingsState.value
                val hasBoth = everydayFrac > 0.01f && savingsFrac > 0.01f
                val availableWidth = if (hasBoth) (size.width - gapPx).coerceAtLeast(0f) else size.width
                val everydayWidth = availableWidth * everydayFrac
                val savingsWidth = availableWidth * savingsFrac

                if (everydayWidth > 0.5f) {
                    drawRoundRect(
                        color = everydayColor,
                        topLeft = Offset.Zero,
                        size = Size(everydayWidth, size.height),
                        cornerRadius = radius,
                    )
                }
                if (savingsWidth > 0.5f) {
                    val startX = if (hasBoth) everydayWidth + gapPx else 0f
                    drawRoundRect(
                        color = savingsColor,
                        topLeft = Offset(startX, 0f),
                        size = Size(savingsWidth, size.height),
                        cornerRadius = radius,
                    )
                }
            },
    )
}

@Composable
private fun OverviewSplitCell(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    masked: Boolean = false,
) {
    Column(
        modifier = modifier
            .heightIn(min = 60.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = PitakaAmountStyles.row,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (masked) Modifier.semantics { contentDescription = "Amount hidden" } else Modifier,
        )
    }
}

@Composable
private fun HeroFlowColumn(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    alignment: Alignment.Horizontal,
    modifier: Modifier = Modifier,
    masked: Boolean = false,
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = labelColor, maxLines = 1)
        Text(
            text = value,
            style = PitakaAmountStyles.row,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (masked) Modifier.semantics { contentDescription = "Amount hidden" } else Modifier,
        )
    }
}

@Composable
private fun HeroFlowRow(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    masked: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = labelColor, modifier = Modifier.weight(1f))
        Text(
            text = value,
            style = PitakaAmountStyles.row,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (masked) Modifier.semantics { contentDescription = "Amount hidden" } else Modifier,
        )
    }
}

@Composable
private fun FirstTimeSetupCard(
    extended: PitakaExtendedColors,
    onOpenSetupBalances: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = extended.fill,
        border = BorderStroke(1.dp, extended.divider),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Starting balances",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "Enter what is in your cash and e-wallets now. Not counted as income.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PrimaryButton(text = "Set balances", onClick = onOpenSetupBalances)
        }
    }
}

@Composable
private fun HomeWalletSlip(
    item: WalletWithBalance,
    index: Int,
    deckState: LazyListState,
    maskBalances: Boolean,
    reducedMotion: Boolean,
    largeFont: Boolean,
    extended: PitakaExtendedColors,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cardColors = extended.walletCardColors(item.wallet.kind)
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        color = cardColors.surface,
        border = BorderStroke(1.dp, cardColors.border),
        modifier = Modifier
            .widthIn(min = if (largeFont) 196.dp else 168.dp, max = if (largeFont) 280.dp else 216.dp)
            .graphicsLayer {
                if (!reducedMotion) {
                    val info = deckState.layoutInfo
                    val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == index }
                    if (itemInfo != null && info.viewportEndOffset > 0) {
                        val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) * 0.5f
                        val itemCenter = itemInfo.offset + itemInfo.size * 0.5f
                        val distance = ((itemCenter - viewportCenter) / info.viewportEndOffset.toFloat()).coerceIn(-1f, 1f)
                        val scale = 1f - abs(distance) * 0.035f
                        scaleX = scale
                        scaleY = scale
                    }
                }
            }
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.96f,
                reducedMotion = reducedMotion,
            )
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier
                .walletMaterialCraft(kind = item.wallet.kind, topOffset = 0.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(cardColors.chipSurface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = walletKindIcon(item.wallet.kind),
                    contentDescription = null,
                    tint = cardColors.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.wallet.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = cardColors.onSurfaceMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (maskBalances) "₱ ••••" else Money.formatPhp(item.balanceCentavos),
                    style = PitakaAmountStyles.section,
                    color = cardColors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (maskBalances) Modifier.semantics { contentDescription = "Amount hidden" } else Modifier,
                )
            }
        }
    }
}

@Composable
private fun UpcomingClearStrip(
    largeFont: Boolean,
    onOpenBillsUtangTab: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        PitakaDivider()
        val contentModifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClick = onOpenBillsUtangTab)
            .heightIn(min = 48.dp)
            .padding(vertical = 12.dp)

        if (largeFont) {
            Column(
                modifier = contentModifier.semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EventAvailable,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "No bills or utang due soon",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = "Open Bills & Utang",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        } else {
            Row(
                modifier = contentModifier.semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.EventAvailable,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "No bills or utang due soon",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Bills & Utang",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
        PitakaDivider()
    }
}

@Composable
private fun BackupReminderBanner(
    largeFont: Boolean,
    extended: PitakaExtendedColors,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (largeFont) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(extended.warningContainer)
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Backup due. Save a copy off this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onOpenSettings, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                    Text("Back up")
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss backup reminder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(extended.warningContainer)
                .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Backup due. Save a copy off this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOpenSettings, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                Text("Back up")
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Dismiss backup reminder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun UpcomingRow(
    item: UpcomingDueItem,
    todayEpochDay: Long,
    maskBalances: Boolean,
    extended: PitakaExtendedColors,
    onClick: () -> Unit,
) {
    val diff = item.dueEpochDay - todayEpochDay
    val isOverdue = diff < 0L
    val isSoon = diff in 0L..1L
    val dueLabel = when {
        diff < 0L -> {
            val days = -diff
            "Overdue by $days ${if (days == 1L) "day" else "days"}"
        }
        diff == 0L -> "Today"
        diff == 1L -> "Tomorrow"
        else -> "In $diff days"
    }
    val icon = if (item.isBill) billIcon() else Icons.Rounded.Handshake
    val tone = when {
        isOverdue -> CategoryTone(extended.negative, extended.negativeContainer)
        isSoon -> CategoryTone(extended.warning, extended.warningContainer)
        !item.isBill -> extended.categoryTone(6)
        else -> extended.categoryTone(0)
    }
    val subtitleColor = when {
        isOverdue -> extended.negative
        isSoon -> extended.warning
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    PitakaListRow(
        title = item.title,
        subtitle = "$dueLabel, ${item.subtitle}",
        subtitleColor = subtitleColor,
        onClick = onClick,
        leading = { ToneIcon(icon = icon, tone = tone) },
        trailing = {
            Text(
                text = if (maskBalances) "••••" else Money.formatPhp(item.amountCentavos),
                style = PitakaAmountStyles.row,
                color = if (isOverdue) extended.negative else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = if (maskBalances) Modifier.semantics { contentDescription = "Amount hidden" } else Modifier,
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableRecentActivityRow(
    row: RecentTransaction,
    todayEpochDay: Long,
    maskBalances: Boolean,
    extended: PitakaExtendedColors,
    haptics: HapticFeedback,
    onInspect: () -> Unit,
    onDelete: () -> Unit,
) {
    val density = LocalDensity.current
    val dismissState = remember(row.id, density) {
        SwipeToDismissBoxState(
            initialValue = SwipeToDismissBoxValue.Settled,
            positionalThreshold = { with(density) { 56.dp.toPx() } },
        )
    }
    val currentOnDelete by rememberUpdatedState(onDelete)

    LaunchedEffect(dismissState, dismissState.settledValue) {
        when (dismissState.settledValue) {
            SwipeToDismissBoxValue.EndToStart -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                currentOnDelete()
                dismissState.reset()
            }
            SwipeToDismissBoxValue.StartToEnd -> {
                dismissState.reset()
            }
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val showBg = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart ||
                dismissState.targetValue != SwipeToDismissBoxValue.Settled
            if (showBg) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(MaterialTheme.shapes.small)
                        .background(extended.negativeContainer)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Delete",
                            style = MaterialTheme.typography.labelLarge,
                            color = extended.negative,
                        )
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = extended.negative,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
    ) {
        RecentActivityRow(
            row = row,
            todayEpochDay = todayEpochDay,
            maskBalances = maskBalances,
            extended = extended,
            onInspect = onInspect,
            onDelete = onDelete,
        )
    }
}

@Composable
private fun RecentActivityRow(
    row: RecentTransaction,
    todayEpochDay: Long,
    maskBalances: Boolean,
    extended: PitakaExtendedColors,
    onInspect: () -> Unit,
    onDelete: () -> Unit,
) {
    val title = recentEntryTitle(row)
    val signedAmount = recentEntrySignedAmount(row)
    val amountColor = when (row.type) {
        TransactionType.INCOME -> extended.positive
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val subtitle = remember(row.walletName, row.occurredAtMillis, row.note, todayEpochDay) {
        buildString {
            append(row.walletName)
            append(", ")
            append(formatShortDate(row.occurredAtMillis, todayEpochDay))
            if (row.note.isNotBlank()) {
                append(", ")
                append(row.note)
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .clickable(role = Role.Button, onClick = onInspect)
            .semantics(mergeDescendants = true) {
                customActions = listOf(
                    CustomAccessibilityAction("Delete $title entry") {
                        onDelete()
                        true
                    },
                )
            }
            .heightIn(min = 64.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryIcon(
            categoryName = row.categoryName ?: title,
            transactionType = row.type,
            size = 40.dp,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Text(
            text = if (maskBalances) "••••" else Money.formatPhp(signedAmount, showSign = row.type == TransactionType.INCOME),
            style = PitakaAmountStyles.row,
            color = amountColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics {
                if (maskBalances) contentDescription = "Amount hidden"
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecentEntryActionSheet(
    row: RecentTransaction,
    todayEpochDay: Long,
    maskBalances: Boolean,
    extended: PitakaExtendedColors,
    onDismiss: () -> Unit,
    onOpenHistory: () -> Unit,
    onDelete: () -> Unit,
) {
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val title = recentEntryTitle(row)
    val signedAmount = recentEntrySignedAmount(row)
    val amountText = if (maskBalances) {
        "₱ ••••"
    } else {
        Money.formatPhp(signedAmount, showSign = row.type == TransactionType.INCOME)
    }
    val dateLabel = remember(row.occurredAtMillis, todayEpochDay) {
        formatShortDate(row.occurredAtMillis, todayEpochDay)
    }
    val amountColor = if (row.type == TransactionType.INCOME) {
        extended.positive
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val amountModifier = if (maskBalances) {
        Modifier.semantics { contentDescription = "Amount hidden" }
    } else {
        Modifier
    }

    PitakaModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (largeFont) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CategoryIcon(
                            categoryName = row.categoryName ?: title,
                            transactionType = row.type,
                            size = 44.dp,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.semantics { heading() },
                            )
                            Text(
                                text = "${row.walletName}, $dateLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        text = amountText,
                        style = PitakaAmountStyles.section,
                        color = amountColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = amountModifier,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CategoryIcon(
                        categoryName = row.categoryName ?: title,
                        transactionType = row.type,
                        size = 44.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = "${row.walletName}, $dateLabel",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = amountText,
                        style = PitakaAmountStyles.section,
                        color = amountColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = amountModifier,
                    )
                }
            }

            if (row.note.isNotBlank()) {
                Text(
                    text = row.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(text = "View in History", onClick = onOpenHistory)
                OutlinedButton(
                    onClick = onDelete,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, extended.negative),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.negative),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                ) {
                    Text(text = "Delete entry", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private fun recentEntryTitle(row: RecentTransaction): String = when (row.type) {
    TransactionType.EXPENSE -> row.categoryName ?: "Expense"
    TransactionType.INCOME -> row.categoryName ?: "Income"
    TransactionType.TRANSFER_OUT -> "Transfer out"
    TransactionType.TRANSFER_IN -> "Transfer in"
    TransactionType.DEBT_BORROWED -> "Borrowed"
    TransactionType.DEBT_LENT -> "Lent"
    TransactionType.DEBT_REPAYMENT_OUT -> "Utang paid"
    TransactionType.DEBT_REPAYMENT_IN -> "Utang collected"
    TransactionType.ADJUSTMENT_IN, TransactionType.ADJUSTMENT_OUT -> "Adjustment"
}

private fun recentEntrySignedAmount(row: RecentTransaction): Long = when (row.type) {
    TransactionType.INCOME,
    TransactionType.TRANSFER_IN,
    TransactionType.DEBT_BORROWED,
    TransactionType.DEBT_REPAYMENT_IN,
    TransactionType.ADJUSTMENT_IN -> row.amountCentavos

    TransactionType.EXPENSE,
    TransactionType.TRANSFER_OUT,
    TransactionType.DEBT_LENT,
    TransactionType.DEBT_REPAYMENT_OUT,
    TransactionType.ADJUSTMENT_OUT -> -row.amountCentavos
}

private fun formatShortDate(epochMillis: Long, todayEpochDay: Long = LocalDate.now().toEpochDay()): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
    val today = LocalDate.ofEpochDay(todayEpochDay)
    return when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(ShortDateFormatter)
    }
}
