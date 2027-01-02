package com.pitaka.app.ui.plan

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.BillRecurrence
import com.pitaka.app.domain.model.BudgetOverview
import com.pitaka.app.domain.model.BudgetPeriod
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryBudgetProgress
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineDraft
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaLoadingState
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.clearFocusOnDone
import com.pitaka.app.ui.components.pitakaScreenContentPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.dues.BillsUtangScreen
import com.pitaka.app.ui.dues.BillsUtangSection
import com.pitaka.app.ui.dues.DuesUiState
import com.pitaka.app.ui.routines.RoutinesScreen
import com.pitaka.app.ui.routines.RoutinesUiState
import com.pitaka.app.ui.savings.SavingsScreen
import com.pitaka.app.ui.savings.SavingsUiState
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaExtendedColors
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

enum class PlanSection(val label: String) {
    PLANNED("Planned"),
    BUDGETS("Budgets"),
    UTANG("Utang"),
    ALKANSYA("Alkansya"),
}

enum class PlannedSubTab(val label: String) {
    TIMELINE("Timeline"),
    BILLS("Bills"),
    ROUTINES("Routines"),
}

@Composable
fun PlanScreen(
    duesState: DuesUiState,
    routinesState: RoutinesUiState,
    savingsState: SavingsUiState,
    budgetOverview: BudgetOverview,
    budgetMonth: YearMonth,
    budgetIsLoading: Boolean,
    todayEpochDay: Long,
    contentPadding: PaddingValues,
    requestedSection: PlanSection? = null,
    requestedPlannedSubTab: PlannedSubTab? = null,
    requestedDebtDirection: DebtDirection? = null,
    pendingRoutineDraft: RoutineDraft? = null,
    onPendingRoutineDraftConsumed: () -> Unit = {},
    onNavigationRequestConsumed: () -> Unit = {},
    onDebtDirectionConsumed: () -> Unit = onNavigationRequestConsumed,
    // Dues callbacks
    onInspectDebtIds: (List<String>) -> Unit,
    onCreateBill: suspend (String, Long, String, String?, BillRecurrence, Long, Int) -> Result<Unit>,
    onCreatePlannedIncome: suspend (String, Long, String, String?, BillRecurrence, Long, Int) -> Result<Unit>,
    onUpdateBillRule: suspend (String, String, Long, String, String?, BillRecurrence, Int, Long?) -> Result<Unit>,
    onPayBill: suspend (String, Long, String) -> Result<Unit>,
    onSkipBill: suspend (String) -> Result<Unit>,
    onDeleteBillRule: suspend (String) -> Result<Unit>,
    onRecordDebt: suspend (String, DebtDirection, Long, Long?, String, Boolean, String?) -> Result<Unit>,
    onRecordDebtPayment: suspend (String, Long, String, String) -> Result<Unit>,
    onUpdateDebtDueDate: suspend (String, Long?) -> Result<Unit>,
    onUpdateDebtNote: suspend (String, String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onDeleteDebtPayment: suspend (String) -> Result<Unit>,
    onDeleteDebt: suspend (String) -> Result<Unit>,
    onNotify: (String) -> Unit,
    // Routines callbacks
    onCreateRoutine: suspend (String, PlannedFlowDirection, Long, String, String?, String, Int, Int, Boolean, String?) -> Result<*>,
    onUpdateRoutine: suspend (String, String, PlannedFlowDirection, Long, String, String?, String, Int, Int) -> Result<*>,
    onSetRoutineActive: suspend (String, Boolean) -> Result<*>,
    onDeleteRoutine: suspend (String) -> Result<*>,
    onConfirmRoutine: suspend (String, Long, String, String?) -> Result<*>,
    onConfirmAllRoutines: suspend () -> Result<*>,
    onSkipRoutine: suspend (String) -> Result<*>,
    onSkipOlderRoutines: suspend () -> Result<*>,
    onDismissRoutineSuggestion: (String) -> Unit,
    // Budgets callbacks
    onSelectBudgetMonth: (YearMonth) -> Unit,
    onSetCategoryBudget: suspend (categoryId: String, monthlyLimitCentavos: Long) -> Result<Unit>,
    onSetCategoryBudgetExtended: (suspend (categoryId: String, monthlyLimitCentavos: Long, periodType: BudgetPeriod, rolloverEnabled: Boolean) -> Result<Unit>)? = null,
    onRemoveCategoryBudget: suspend (categoryId: String) -> Result<Unit>,
    onOpenBudgetCategoryInLedger: ((YearMonth, String) -> Unit)? = null,
    // Savings callbacks
    onOpenWallets: () -> Unit,
    onOpenChallenge: () -> Unit = {},
    onCreateGoal: suspend (String, String, Long?, Long?) -> Result<Unit>,
    onUpdateGoal: suspend (String, String, Long?, Long?) -> Result<Unit>,
    onDeleteGoal: suspend (String, String) -> Result<Unit>,
    onAllocateWithinSavings: suspend (String, Long, GoalAllocationDirection, String) -> Result<Unit>,
    onTransferForSavings: suspend (String, String, Long, Long, String, String?, String?) -> Result<Unit>,
    listState: LazyListState = rememberLazyListState(),
    scrollToTopSignal: Int = 0,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val layoutDirection = LocalLayoutDirection.current

    var activeSection by rememberSaveable { mutableStateOf(PlanSection.PLANNED) }
    var plannedSubTab by rememberSaveable { mutableStateOf(PlannedSubTab.TIMELINE) }
    var openRoutineEditorSignal by remember { mutableIntStateOf(0) }

    val duesListState = rememberLazyListState()
    val routinesListState = rememberLazyListState()
    val budgetsListState = rememberLazyListState()
    val utangListState = rememberLazyListState()
    val savingsListState = rememberLazyListState()

    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal <= 0) return@LaunchedEffect
        val targetListState = when (activeSection) {
            PlanSection.PLANNED -> when (plannedSubTab) {
                PlannedSubTab.TIMELINE -> listState
                PlannedSubTab.BILLS -> duesListState
                PlannedSubTab.ROUTINES -> routinesListState
            }
            PlanSection.BUDGETS -> budgetsListState
            PlanSection.UTANG -> utangListState
            PlanSection.ALKANSYA -> savingsListState
        }
        if (reducedMotion) {
            targetListState.scrollToItem(0)
        } else {
            targetListState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(requestedSection, requestedPlannedSubTab, pendingRoutineDraft) {
        if (pendingRoutineDraft != null) {
            activeSection = PlanSection.PLANNED
            plannedSubTab = PlannedSubTab.ROUTINES
        }
        requestedSection?.let { activeSection = it }
        requestedPlannedSubTab?.let { plannedSubTab = it }
        if (requestedSection != null || requestedPlannedSubTab != null) {
            onNavigationRequestConsumed()
        }
    }

    val headerPadding = pitakaScreenContentPadding(
        basePadding = PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection),
            top = contentPadding.calculateTopPadding(),
            end = contentPadding.calculateEndPadding(layoutDirection),
            bottom = 0.dp,
        ),
        topExtra = 8.dp,
        bottomExtra = 0.dp,
    )

    val childContentPadding = PaddingValues(
        start = contentPadding.calculateStartPadding(layoutDirection),
        top = 0.dp,
        end = contentPadding.calculateEndPadding(layoutDirection),
        bottom = contentPadding.calculateBottomPadding(),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(headerPadding),
        ) {
            ScreenTitle(title = "Plan")
            Spacer(modifier = Modifier.height(8.dp))
            PitakaSlidingSegmentBar(
                options = PlanSection.entries,
                selectedOption = activeSection,
                labelFor = { it.label },
                onSelect = { activeSection = it },
                reducedMotion = reducedMotion,
            )

            if (activeSection == PlanSection.PLANNED) {
                Spacer(modifier = Modifier.height(10.dp))
                val pendingRoutineCount = routinesState.pendingOccurrences.size
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlannedSubTab.entries.forEach { subTab ->
                        val chipLabel = if (subTab == PlannedSubTab.ROUTINES && pendingRoutineCount > 0) {
                            "${subTab.label} ($pendingRoutineCount)"
                        } else {
                            subTab.label
                        }
                        PitakaChip(
                            label = chipLabel,
                            selected = plannedSubTab == subTab,
                            onClick = { plannedSubTab = subTab },
                            reducedMotion = reducedMotion,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        AnimatedContent(
            targetState = activeSection to (if (activeSection == PlanSection.PLANNED) plannedSubTab else null),
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(tween(150)) togetherWith fadeOut(tween(100))
                }
            },
            label = "planSectionContent",
            modifier = Modifier.weight(1f),
        ) { (section, subTab) ->
            when (section) {
                PlanSection.PLANNED -> when (subTab ?: PlannedSubTab.TIMELINE) {
                    PlannedSubTab.TIMELINE, PlannedSubTab.BILLS -> {
                        val forced = if (subTab == PlannedSubTab.BILLS) {
                            BillsUtangSection.BILLS
                        } else {
                            BillsUtangSection.TIMELINE
                        }
                        BillsUtangScreen(
                            billOccurrences = duesState.billOccurrences,
                            debts = duesState.debts,
                            people = duesState.people,
                            wallets = duesState.wallets,
                            expenseCategories = duesState.expenseCategories,
                            incomeCategories = duesState.incomeCategories,
                            defaultWalletId = duesState.defaultWalletId,
                            contentPadding = childContentPadding,
                            paymentsByDebtId = duesState.paymentsByDebtId,
                            onInspectDebtIds = onInspectDebtIds,
                            onCreateBill = onCreateBill,
                            onCreatePlannedIncome = onCreatePlannedIncome,
                            onUpdateBillRule = onUpdateBillRule,
                            onPayBill = onPayBill,
                            onSkipBill = onSkipBill,
                            onDeleteBillRule = onDeleteBillRule,
                            onRecordDebt = onRecordDebt,
                            onRecordDebtPayment = onRecordDebtPayment,
                            onUpdateDebtDueDate = onUpdateDebtDueDate,
                            onUpdateDebtNote = onUpdateDebtNote,
                            onDeleteDebtPayment = onDeleteDebtPayment,
                            onDeleteDebt = onDeleteDebt,
                            onNotify = onNotify,
                            todayEpochDay = todayEpochDay,
                            isLoading = duesState.isLoading,
                            precomputed = duesState.derived,
                            listState = if (subTab == PlannedSubTab.TIMELINE) listState else duesListState,
                            embedded = true,
                            forcedSection = forced,
                            onOpenAddRoutine = {
                                plannedSubTab = PlannedSubTab.ROUTINES
                                openRoutineEditorSignal++
                            },
                        )
                    }

                    PlannedSubTab.ROUTINES -> {
                        RoutinesScreen(
                            state = routinesState,
                            initialDraft = pendingRoutineDraft,
                            onInitialDraftConsumed = onPendingRoutineDraftConsumed,
                            onBack = { plannedSubTab = PlannedSubTab.TIMELINE },
                            onCreateRoutine = onCreateRoutine,
                            onUpdateRoutine = onUpdateRoutine,
                            onSetRoutineActive = onSetRoutineActive,
                            onDeleteRoutine = onDeleteRoutine,
                            onConfirmOccurrence = onConfirmRoutine,
                            onConfirmAllPending = onConfirmAllRoutines,
                            onSkipOccurrence = onSkipRoutine,
                            onSkipOlderPending = onSkipOlderRoutines,
                            onDismissSuggestion = onDismissRoutineSuggestion,
                            embedded = true,
                            contentPadding = childContentPadding,
                            listState = routinesListState,
                            openEditorSignal = openRoutineEditorSignal,
                            onOpenEditorSignalConsumed = { openRoutineEditorSignal = 0 },
                        )
                    }
                }

                PlanSection.BUDGETS -> {
                    PlanBudgetsContent(
                        selectedMonth = budgetMonth,
                        overview = budgetOverview,
                        isLoading = budgetIsLoading,
                        todayEpochDay = todayEpochDay,
                        contentPadding = childContentPadding,
                        onSelectMonth = onSelectBudgetMonth,
                        onSetCategoryBudget = { catId, limit, period, rollover ->
                            if (onSetCategoryBudgetExtended != null) {
                                onSetCategoryBudgetExtended(catId, limit, period, rollover)
                            } else {
                                onSetCategoryBudget(catId, limit)
                            }
                        },
                        onRemoveCategoryBudget = onRemoveCategoryBudget,
                        onOpenCategoryInLedger = onOpenBudgetCategoryInLedger,
                        listState = budgetsListState,
                    )
                }

                PlanSection.UTANG -> {
                    BillsUtangScreen(
                        billOccurrences = duesState.billOccurrences,
                        debts = duesState.debts,
                        people = duesState.people,
                        wallets = duesState.wallets,
                        expenseCategories = duesState.expenseCategories,
                        incomeCategories = duesState.incomeCategories,
                        defaultWalletId = duesState.defaultWalletId,
                        contentPadding = childContentPadding,
                        paymentsByDebtId = duesState.paymentsByDebtId,
                        onInspectDebtIds = onInspectDebtIds,
                        onCreateBill = onCreateBill,
                        onCreatePlannedIncome = onCreatePlannedIncome,
                        onUpdateBillRule = onUpdateBillRule,
                        onPayBill = onPayBill,
                        onSkipBill = onSkipBill,
                        onDeleteBillRule = onDeleteBillRule,
                        onRecordDebt = onRecordDebt,
                        onRecordDebtPayment = onRecordDebtPayment,
                        onUpdateDebtDueDate = onUpdateDebtDueDate,
                        onUpdateDebtNote = onUpdateDebtNote,
                        onDeleteDebtPayment = onDeleteDebtPayment,
                        onDeleteDebt = onDeleteDebt,
                        onNotify = onNotify,
                        todayEpochDay = todayEpochDay,
                        requestedDebtDirection = requestedDebtDirection,
                        onNavigationRequestConsumed = onDebtDirectionConsumed,
                        isLoading = duesState.isLoading,
                        precomputed = duesState.derived,
                        listState = utangListState,
                        embedded = true,
                        forcedSection = BillsUtangSection.UTANG,
                    )
                }

                PlanSection.ALKANSYA -> {
                    SavingsScreen(
                        currentMonth = savingsState.currentMonth,
                        savingsOverview = savingsState.savingsOverview,
                        everydayWallets = savingsState.everydayWallets,
                        contentPadding = childContentPadding,
                        onOpenWallets = onOpenWallets,
                        onCreateGoal = onCreateGoal,
                        onUpdateGoal = onUpdateGoal,
                        onDeleteGoal = onDeleteGoal,
                        onAllocateWithinSavings = onAllocateWithinSavings,
                        onTransferForSavings = onTransferForSavings,
                        activeChallenge = savingsState.activeChallenge,
                        onOpenChallenge = onOpenChallenge,
                        isLoading = savingsState.isLoading,
                        listState = savingsListState,
                        embedded = true,
                    )
                }
            }
        }
    }
}

private data class BudgetEditTarget(
    val category: Category,
    val existingLimitCentavos: Long?,
    val periodType: BudgetPeriod = BudgetPeriod.MONTHLY,
    val rolloverEnabled: Boolean = false,
)

@Composable
private fun PlanBudgetsContent(
    selectedMonth: YearMonth,
    overview: BudgetOverview,
    isLoading: Boolean,
    todayEpochDay: Long,
    contentPadding: PaddingValues,
    onSelectMonth: (YearMonth) -> Unit,
    onSetCategoryBudget: suspend (categoryId: String, monthlyLimitCentavos: Long, periodType: BudgetPeriod, rolloverEnabled: Boolean) -> Result<Unit>,
    onRemoveCategoryBudget: suspend (categoryId: String) -> Result<Unit>,
    onOpenCategoryInLedger: ((YearMonth, String) -> Unit)?,
    listState: LazyListState = rememberLazyListState(),
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val haptics = LocalHapticFeedback.current

    var editingBudgetCategoryId by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedMonthFull = remember(selectedMonth) {
        "${selectedMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${selectedMonth.year}"
    }
    val today = remember(todayEpochDay) { LocalDate.ofEpochDay(todayEpochDay) }
    val isCurrentMonth = YearMonth.from(today) == selectedMonth
    fun paceFractionFor(periodType: BudgetPeriod): Float? {
        if (!isCurrentMonth) return null
        val fraction = when (periodType) {
            BudgetPeriod.MONTHLY -> today.dayOfMonth.toFloat() / selectedMonth.lengthOfMonth().toFloat()
            BudgetPeriod.SEMI_MONTHLY -> if (today.dayOfMonth <= 15) {
                today.dayOfMonth.toFloat() / 15f
            } else {
                (today.dayOfMonth - 15).toFloat() / (selectedMonth.lengthOfMonth() - 15).coerceAtLeast(1).toFloat()
            }
            BudgetPeriod.WEEKLY -> today.dayOfWeek.value.toFloat() / 7f
        }
        return fraction.coerceIn(0.03f, 0.97f)
    }
    val editingBudgetTarget = remember(editingBudgetCategoryId, overview) {
        val id = editingBudgetCategoryId ?: return@remember null
        overview.budgetedCategories
            .firstOrNull { it.category.id == id }
            ?.let { BudgetEditTarget(it.category, it.limitCentavos, it.periodType, it.rolloverEnabled) }
            ?: overview.unbudgetedCategories
                .firstOrNull { it.category.id == id }
                ?.let { BudgetEditTarget(it.category, null) }
    }

    val screenPadding = pitakaScreenContentPadding(
        basePadding = contentPadding,
        topExtra = 4.dp,
        bottomExtra = 16.dp,
    )

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = screenPadding,
    ) {
        item(key = "plan_budgets_month_nav", contentType = "month_nav") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectMonth(selectedMonth.minusMonths(1))
                    },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous month",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = selectedMonthFull,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectMonth(selectedMonth.plusMonths(1))
                    },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Next month",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            PitakaDivider()
        }

        if (isLoading) {
            item(key = "plan_budgets_loading", contentType = "loading") {
                PitakaLoadingState("Loading budgets…")
            }
            return@LazyColumn
        }

        if (overview.budgetedCategories.isEmpty()) {
            item(key = "plan_budgets_empty", contentType = "empty") {
                val firstUnbudgeted = overview.unbudgetedCategories.firstOrNull()
                Spacer(modifier = Modifier.height(12.dp))
                EmptyState(
                    title = "No spending limits yet",
                    body = "Set spending limits on any category below. Budgets track your pace without changing wallet balances.",
                    icon = Icons.Rounded.Tune,
                    actionLabel = if (firstUnbudgeted != null) "Set first limit" else null,
                    onAction = if (firstUnbudgeted != null) {
                        { editingBudgetCategoryId = firstUnbudgeted.category.id }
                    } else null,
                )
            }
        } else {
            item(key = "plan_budgets_hero", contentType = "hero") {
                val totalProgress = if (overview.totalPlannedCentavos > 0L) {
                    (overview.totalBudgetedSpentCentavos.toFloat() / overview.totalPlannedCentavos.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val totalProgressPct = (totalProgress * 100f).roundToInt()
                val animatedTotalProgress by animateFloatAsState(
                    targetValue = totalProgress,
                    animationSpec = if (reducedMotion) snap() else tween(360, easing = PitakaMotion.EaseOutExpo),
                    label = "planBudgetsHeroProgress",
                )
                val statusText = if (overview.isOverPlan) {
                    "${Money.formatPhp(-overview.totalRemainingCentavos)} over plan"
                } else {
                    "${Money.formatPhp(overview.totalRemainingCentavos)} left"
                }
                val hero = extended.brandHero
                val barColor = if (overview.isOverPlan) hero.negativeAccent else hero.positiveAccent

                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = hero.surface,
                    border = BorderStroke(1.dp, hero.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (largeFont) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "$selectedMonthFull plan",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = hero.onSurfaceMuted,
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = barColor,
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.extraSmall)
                                        .background(hero.badgeSurface)
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "$selectedMonthFull plan",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = hero.onSurfaceMuted,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = barColor,
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.extraSmall)
                                        .background(hero.badgeSurface)
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                        RollingPesoText(
                            text = Money.formatPhp(overview.totalBudgetedSpentCentavos),
                            style = PitakaAmountStyles.hero,
                            color = hero.onSurface,
                            reducedMotion = reducedMotion,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "of ${Money.formatPhp(overview.totalPlannedCentavos)} planned",
                            style = MaterialTheme.typography.bodySmall,
                            color = hero.onSurfaceMuted,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(hero.track)
                                .semantics {
                                    progressBarRangeInfo = ProgressBarRangeInfo(totalProgress, 0f..1f)
                                    contentDescription = "$totalProgressPct percent of monthly plan spent, $statusText"
                                }
                                .drawBehind {
                                    val fillW = size.width * animatedTotalProgress
                                    if (fillW > 0.5f) {
                                        val r = CornerRadius(size.height / 2f, size.height / 2f)
                                        drawRoundRect(
                                            color = barColor,
                                            topLeft = Offset.Zero,
                                            size = Size(fillW, size.height),
                                            cornerRadius = r,
                                        )
                                    }
                                },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            itemsIndexed(
                items = overview.budgetedCategories,
                key = { _, item -> "plan_budgeted_${item.category.id}" },
                contentType = { _, _ -> "budget_progress_row" },
            ) { index, item ->
                PlanBudgetProgressRow(
                    item = item,
                    paceFraction = paceFractionFor(item.periodType),
                    reducedMotion = reducedMotion,
                    largeFont = largeFont,
                    extended = extended,
                    onClick = { editingBudgetCategoryId = item.category.id },
                    onViewInLedger = onOpenCategoryInLedger?.let { cb ->
                        { cb(selectedMonth, item.category.id) }
                    },
                )
                if (index < overview.budgetedCategories.lastIndex) {
                    PitakaDivider(startIndent = 52.dp)
                }
            }
        }

        if (overview.unbudgetedCategories.isNotEmpty()) {
            item(key = "plan_unbudgeted_header", contentType = "section_header") {
                Spacer(modifier = Modifier.height(16.dp))
                SectionHeader(title = "Set a spending limit")
            }
            itemsIndexed(
                items = overview.unbudgetedCategories,
                key = { _, item -> "plan_unbudgeted_${item.category.id}" },
                contentType = { _, _ -> "unbudgeted_category_row" },
            ) { index, item ->
                PitakaListRow(
                    title = item.category.name,
                    subtitle = if (item.spentCentavos > 0L) {
                        "${Money.formatPhp(item.spentCentavos)} spent this month"
                    } else {
                        "No limit set"
                    },
                    leading = {
                        CategoryIcon(
                            categoryName = item.category.name,
                            transactionType = TransactionType.EXPENSE,
                            iconHint = item.category.iconKey,
                        )
                    },
                    trailing = {
                        Text(
                            text = "Set",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    onClick = { editingBudgetCategoryId = item.category.id },
                    onClickLabel = "Set budget for ${item.category.name}",
                )
                if (index < overview.unbudgetedCategories.lastIndex) {
                    PitakaDivider(startIndent = 54.dp)
                }
            }
        }
    }

    editingBudgetTarget?.let { target ->
        PlanEditBudgetDialog(
            category = target.category,
            existingLimitCentavos = target.existingLimitCentavos,
            existingPeriodType = target.periodType,
            existingRolloverEnabled = target.rolloverEnabled,
            onDismiss = { editingBudgetCategoryId = null },
            onSave = { limitCentavos, periodType, rollover ->
                onSetCategoryBudget(target.category.id, limitCentavos, periodType, rollover)
            },
            onRemove = if (target.existingLimitCentavos != null) {
                { onRemoveCategoryBudget(target.category.id) }
            } else null,
            onOpenInLedger = onOpenCategoryInLedger?.let { cb ->
                {
                    editingBudgetCategoryId = null
                    cb(selectedMonth, target.category.id)
                }
            },
        )
    }
}

@Composable
private fun PlanBudgetProgressRow(
    item: CategoryBudgetProgress,
    paceFraction: Float?,
    reducedMotion: Boolean,
    largeFont: Boolean,
    extended: PitakaExtendedColors,
    onClick: () -> Unit,
    onViewInLedger: (() -> Unit)? = null,
) {
    val barFraction = item.progressFraction.coerceIn(0f, 1f)
    val animatedBar by animateFloatAsState(
        targetValue = barFraction,
        animationSpec = if (reducedMotion) snap() else tween(360, easing = PitakaMotion.EaseOutExpo),
        label = "planBudgetRow_${item.category.id}",
    )
    val isNearLimit = !item.isOverPlan && item.progressFraction >= 0.80f
    val barColor = when {
        item.isOverPlan -> extended.negative
        isNearLimit -> extended.warning
        else -> MaterialTheme.colorScheme.primary
    }
    val statusColor = when {
        item.isOverPlan -> extended.negative
        isNearLimit -> extended.warning
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val baseStatusText = when {
        item.isOverPlan -> "${Money.formatPhp(-item.remainingCentavos)} over plan"
        isNearLimit -> "Near limit, ${Money.formatPhp(item.remainingCentavos)} left"
        else -> "${Money.formatPhp(item.remainingCentavos)} left"
    }
    val metaBadges = buildList {
        if (item.periodType != BudgetPeriod.MONTHLY) add(item.periodType.label)
        if (item.rolloverCentavos > 0L) add("+${Money.formatPhp(item.rolloverCentavos)} rollover")
    }
    val statusText = if (metaBadges.isEmpty()) baseStatusText else "$baseStatusText · ${metaBadges.joinToString(" · ")}"
    val paceTickColor = MaterialTheme.colorScheme.onSurface

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(
                role = Role.Button,
                onClickLabel = "Edit ${item.category.name} budget",
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo(barFraction, 0f..1f)
            }
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (largeFont) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                CategoryIcon(
                    categoryName = item.category.name,
                    transactionType = TransactionType.EXPENSE,
                    iconHint = item.category.iconKey,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.category.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${Money.formatPhp(item.spentCentavos)} of ${Money.formatPhp(item.effectiveLimitCentavos)}",
                        style = PitakaAmountStyles.row,
                        color = if (item.isOverPlan) extended.negative else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryIcon(
                    categoryName = item.category.name,
                    transactionType = TransactionType.EXPENSE,
                    iconHint = item.category.iconKey,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.category.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Money.formatPhp(item.spentCentavos),
                        style = PitakaAmountStyles.row,
                        color = if (item.isOverPlan) extended.negative else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        text = "of ${Money.formatPhp(item.effectiveLimitCentavos)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 52.dp)
                .height(10.dp)
                .drawBehind {
                    val trackH = 6.dp.toPx()
                    val trackTop = (size.height - trackH) / 2f
                    val r = CornerRadius(trackH / 2f, trackH / 2f)
                    drawRoundRect(
                        color = extended.control,
                        topLeft = Offset(0f, trackTop),
                        size = Size(size.width, trackH),
                        cornerRadius = r,
                    )
                    val fillW = size.width * animatedBar
                    if (fillW > 0.5f) {
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(0f, trackTop),
                            size = Size(fillW, trackH),
                            cornerRadius = r,
                        )
                    }
                    if (paceFraction != null) {
                        val paceX = (size.width * paceFraction).coerceIn(1.dp.toPx(), size.width - 1.dp.toPx())
                        drawLine(
                            color = paceTickColor,
                            start = Offset(paceX, 0f),
                            end = Offset(paceX, size.height),
                            strokeWidth = 2.dp.toPx(),
                        )
                    }
                },
        )
        if (onViewInLedger != null && item.spentCentavos > 0L) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 52.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onViewInLedger,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "View entries",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

internal val LocalPlanEditBudgetDialogProperties = staticCompositionLocalOf { DialogProperties() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanEditBudgetDialog(
    category: Category,
    existingLimitCentavos: Long?,
    existingPeriodType: BudgetPeriod = BudgetPeriod.MONTHLY,
    existingRolloverEnabled: Boolean = false,
    onDismiss: () -> Unit,
    onSave: suspend (Long, BudgetPeriod, Boolean) -> Result<Unit>,
    onRemove: (suspend () -> Result<Unit>)?,
    onOpenInLedger: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()
    var input by rememberSaveable(category.id) {
        mutableStateOf(
            existingLimitCentavos?.let {
                val pesos = it / 100L
                val rem = it % 100L
                if (rem == 0L) pesos.toString() else "$pesos.${rem.toString().padStart(2, '0')}"
            }.orEmpty(),
        )
    }
    var periodType by rememberSaveable(category.id) { mutableStateOf(existingPeriodType) }
    var rolloverEnabled by rememberSaveable(category.id) { mutableStateOf(existingRolloverEnabled) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var showRemoveConfirm by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = LocalPlanEditBudgetDialogProperties.current,
        shape = MaterialTheme.shapes.large,
        title = { Text("${category.name} limit", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Spending plan for ${category.name}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        errorMessage = null
                    },
                    label = { Text("Limit amount") },
                    prefix = { Text("₱ ") },
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { err ->
                        {
                            Text(
                                text = err,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = clearFocusOnDone(),
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BudgetPeriod.entries.forEach { option ->
                        PitakaChip(
                            label = option.label,
                            selected = periodType == option,
                            onClick = { periodType = option },
                            reducedMotion = reducedMotion,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .toggleable(
                            value = rolloverEnabled,
                            role = Role.Switch,
                            onValueChange = { rolloverEnabled = it },
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Rollover unused budget",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Carry previous surplus forward",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = rolloverEnabled,
                        onCheckedChange = null,
                    )
                }
                if (onOpenInLedger != null) {
                    TextButton(
                        onClick = onOpenInLedger,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("View ${category.name} in Ledger")
                    }
                }
            }
        },
        dismissButton = {
            if (onRemove != null) {
                TextButton(
                    enabled = !isSaving,
                    onClick = { showRemoveConfirm = true },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            }
            TextButton(
                enabled = !isSaving,
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    if (isSaving) return@TextButton
                    val parsed = Money.parsePesosToCentavos(input)
                    if (parsed == null || parsed <= 0L) {
                        errorMessage = "Enter a limit above ₱0."
                        return@TextButton
                    }
                    isSaving = true
                    errorMessage = null
                    scope.launch {
                        try {
                            onSave(parsed, periodType, rolloverEnabled)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not save budget."
                                }
                        } finally {
                            isSaving = false
                        }
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(if (isSaving) "Saving…" else "Save")
            }
        },
    )

    if (showRemoveConfirm && onRemove != null) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) showRemoveConfirm = false },
            shape = MaterialTheme.shapes.large,
            title = { Text("Remove ${category.name} limit?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = "Removes the spending limit for ${category.name}. Your transactions stay in History.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = { showRemoveConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        if (isSaving) return@TextButton
                        isSaving = true
                        showRemoveConfirm = false
                        errorMessage = null
                        scope.launch {
                            try {
                                onRemove()
                                    .onSuccess { onDismiss() }
                                    .onFailure { err ->
                                        errorMessage = err.message ?: "Could not remove budget."
                                    }
                            } finally {
                                isSaving = false
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}
