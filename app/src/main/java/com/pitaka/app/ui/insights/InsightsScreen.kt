package com.pitaka.app.ui.insights

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryBudgetProgress
import com.pitaka.app.domain.model.InsightsRange
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.CategoryProportionRibbon
import com.pitaka.app.ui.components.CategorySpendBarList
import com.pitaka.app.ui.components.DailySpendBarChart
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.IncomeExpenseBarChart
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaLoadingState
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.clearFocusOnDone
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.pitakaScreenContentPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaExtendedColors
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val InsightsDayShortFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

enum class InsightsSection(val label: String) {
    CASHFLOW("Cashflow"),
    BUDGETS("Budgets"),
}

@Composable
fun InsightsScreen(
    state: InsightsUiState,
    onBack: () -> Unit,
    onSelectRange: (InsightsRange) -> Unit,
    onSelectMonth: (YearMonth) -> Unit,
    onPreviousAnchorMonth: () -> Unit,
    onNextAnchorMonth: () -> Unit,
    onSelectWalletFilter: (String?) -> Unit,
    onOpenMonthInHistory: (YearMonth) -> Unit,
    onOpenCategoryInHistory: ((YearMonth, String) -> Unit)? = null,
    onOpenDayInHistory: ((Long) -> Unit)? = null,
    onSetCategoryBudget: suspend (categoryId: String, monthlyLimitCentavos: Long) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onRemoveCategoryBudget: suspend (categoryId: String) -> Result<Unit> = { Result.success(Unit) },
    initialSection: InsightsSection = InsightsSection.CASHFLOW,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var section by rememberSaveable { mutableStateOf(initialSection) }
    var editingBudgetCategoryId by rememberSaveable { mutableStateOf<String?>(null) }

    var inspectedCategoryId by rememberSaveable(state.selectedMonth.toString()) {
        mutableStateOf<String?>(null)
    }
    var inspectedEpochDay by rememberSaveable(state.selectedMonth.toString()) {
        mutableStateOf<Long?>(null)
    }

    val windowLabel = remember(state.anchorMonth, state.range) {
        val startMonth = state.anchorMonth.minusMonths((state.range.monthCount - 1).toLong())
        "${formatMonthShortYear(startMonth)} to ${formatMonthShortYear(state.anchorMonth)}"
    }
    val selectedMonthName = remember(state.selectedMonth) {
        state.selectedMonth.month.getDisplayName(TextStyle.FULL, Locale.US)
    }
    val selectedMonthFull = remember(state.selectedMonth) {
        "$selectedMonthName ${state.selectedMonth.year}"
    }
    val selectedMonthShort = remember(state.selectedMonth) {
        state.selectedMonth.month.getDisplayName(TextStyle.SHORT, Locale.US)
    }
    val budgetPaceFraction = remember(state.selectedMonth) {
        val today = LocalDate.now()
        if (YearMonth.from(today) == state.selectedMonth) {
            (today.dayOfMonth.toFloat() / state.selectedMonth.lengthOfMonth().toFloat()).coerceIn(0.03f, 0.97f)
        } else {
            null
        }
    }

    val selectedPoint = remember(state.overview.monthlySeries, state.selectedMonth) {
        state.overview.monthlySeries.firstOrNull { it.yearMonth == state.selectedMonth }
    }
    val selectedSummary = state.overview.selectedMonthSummary
    val netCentavos = selectedPoint?.netCentavos ?: selectedSummary.netCentavos
    val incomeCentavos = selectedPoint?.incomeCentavos ?: selectedSummary.incomeCentavos
    val expenseCentavos = selectedPoint?.expenseCentavos ?: selectedSummary.expenseCentavos

    val editingBudgetTarget = remember(editingBudgetCategoryId, state.budgetOverview) {
        val id = editingBudgetCategoryId ?: return@remember null
        state.budgetOverview.budgetedCategories
            .firstOrNull { it.category.id == id }
            ?.let { it.category to it.limitCentavos }
            ?: state.budgetOverview.unbudgetedCategories
                .firstOrNull { it.category.id == id }
                ?.let { it.category to null }
    }

    val screenPadding = pitakaScreenContentPadding(
        includeSystemBars = true,
        topExtra = 8.dp,
        bottomExtra = 28.dp,
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = screenPadding,
    ) {
        item(key = "insights_header", contentType = "header") {
            ScreenTitle(
                title = "Insights",
                onBack = onBack,
            )
            Spacer(modifier = Modifier.height(10.dp))
            PitakaSlidingSegmentBar(
                options = InsightsSection.entries,
                selectedOption = section,
                labelFor = { it.label },
                onSelect = { section = it },
                reducedMotion = reducedMotion,
            )
            Spacer(modifier = Modifier.height(8.dp))
            val isBudgetsSection = section == InsightsSection.BUDGETS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isBudgetsSection) {
                            onSelectMonth(state.selectedMonth.minusMonths(1))
                        } else {
                            onPreviousAnchorMonth()
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = if (isBudgetsSection) "Previous month" else "Previous period",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = if (isBudgetsSection) selectedMonthFull else windowLabel,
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
                        if (isBudgetsSection) {
                            onSelectMonth(state.selectedMonth.plusMonths(1))
                        } else {
                            onNextAnchorMonth()
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = if (isBudgetsSection) "Next month" else "Next period",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            if (!isBudgetsSection) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 10.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InsightsRange.entries.forEach { rangeOption ->
                        PitakaChip(
                            label = rangeOption.label,
                            selected = state.range == rangeOption,
                            onClick = { onSelectRange(rangeOption) },
                            reducedMotion = reducedMotion,
                        )
                    }
                    if (state.wallets.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 2.dp)
                                .width(1.dp)
                                .height(22.dp)
                                .background(extended.divider),
                        )
                        PitakaChip(
                            label = "All wallets",
                            selected = state.selectedWalletId == null,
                            onClick = { onSelectWalletFilter(null) },
                            reducedMotion = reducedMotion,
                        )
                        state.wallets.forEach { item ->
                            PitakaChip(
                                label = item.wallet.name,
                                selected = state.selectedWalletId == item.wallet.id,
                                onClick = { onSelectWalletFilter(item.wallet.id) },
                                reducedMotion = reducedMotion,
                            )
                        }
                    }
                }
            }
            PitakaDivider()
        }

        if (state.isLoading) {
            item(key = "insights_loading", contentType = "loading") {
                PitakaLoadingState("Loading insights…")
            }
            return@LazyColumn
        }

        if (section == InsightsSection.BUDGETS) {
            val overview = state.budgetOverview
            if (overview.budgetedCategories.isEmpty()) {
                item(key = "budgets_empty", contentType = "empty") {
                    val firstUnbudgeted = overview.unbudgetedCategories.firstOrNull()
                    Spacer(modifier = Modifier.height(12.dp))
                    EmptyState(
                        title = "No monthly limits yet",
                        body = "Set monthly spending limits on any category below. Budgets track spending without changing wallet balances.",
                        icon = Icons.Rounded.Tune,
                        actionLabel = if (firstUnbudgeted != null) "Set first limit" else null,
                        onAction = if (firstUnbudgeted != null) {
                            { editingBudgetCategoryId = firstUnbudgeted.category.id }
                        } else null,
                    )
                }
            } else {
                item(key = "budgets_hero", contentType = "hero") {
                    val totalProgress = if (overview.totalPlannedCentavos > 0L) {
                        (overview.totalBudgetedSpentCentavos.toFloat() / overview.totalPlannedCentavos.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val totalProgressPct = (totalProgress * 100f).roundToInt()
                    val animatedTotalProgress by animateFloatAsState(
                        targetValue = totalProgress,
                        animationSpec = if (reducedMotion) snap() else tween(360, easing = PitakaMotion.EaseOutExpo),
                        label = "budgetsHeroProgress",
                    )
                    val statusText = if (overview.isOverPlan) {
                        "${Money.formatPhp(-overview.totalRemainingCentavos)} over plan"
                    } else {
                        "${Money.formatPhp(overview.totalRemainingCentavos)} left"
                    }
                    val hero = extended.brandHero
                    val mintOnBlue = hero.positiveAccent
                    val coralOnBlue = hero.negativeAccent
                    val barColor = if (overview.isOverPlan) coralOnBlue else mintOnBlue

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
                    key = { _, item -> "budgeted_${item.category.id}" },
                    contentType = { _, _ -> "budget_progress_row" },
                ) { index, item ->
                    BudgetProgressRow(
                        item = item,
                        paceFraction = budgetPaceFraction,
                        reducedMotion = reducedMotion,
                        largeFont = largeFont,
                        extended = extended,
                        onClick = { editingBudgetCategoryId = item.category.id },
                    )
                    if (index < overview.budgetedCategories.lastIndex) {
                        PitakaDivider(startIndent = 52.dp)
                    }
                }
            }

            if (overview.unbudgetedCategories.isNotEmpty()) {
                item(key = "unbudgeted_header", contentType = "section_header") {
                    Spacer(modifier = Modifier.height(16.dp))
                    SectionHeader(title = "Set a monthly limit")
                }
                itemsIndexed(
                    items = overview.unbudgetedCategories,
                    key = { _, item -> "unbudgeted_${item.category.id}" },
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

        if (section == InsightsSection.CASHFLOW && !state.hasAnyData) {
            item(key = "insights_empty", contentType = "empty") {
                Spacer(modifier = Modifier.height(14.dp))
                EmptyState(
                    title = "No cashflow data yet",
                    body = "Log income or expenses to compare months and see spending trends.",
                    icon = Icons.Rounded.BarChart,
                    actionLabel = "Open History",
                    onAction = { onOpenMonthInHistory(state.selectedMonth) },
                )
            }
        } else if (section == InsightsSection.CASHFLOW) {
            item(key = "insights_cashflow_section", contentType = "cashflow") {
                val expenseText = if (expenseCentavos > 0L) {
                    Money.formatPhp(-expenseCentavos)
                } else {
                    Money.formatPhp(0L)
                }
                val savingsRate = selectedPoint?.savingsRatePercent
                val deltaPct = state.overview.expenseDeltaPercent
                val prevMonth = state.overview.previousMonth
                val deltaLabel = if (deltaPct != null && prevMonth != null) {
                    val prevShort = prevMonth.month.getDisplayName(TextStyle.SHORT, Locale.US)
                    when {
                        deltaPct == 0 -> "Same spending as $prevShort"
                        deltaPct < 0 -> "${-deltaPct}% less spending than $prevShort"
                        else -> "$deltaPct% more spending than $prevShort"
                    }
                } else null
                val deltaColor = when {
                    deltaPct != null && deltaPct < 0 -> extended.positive
                    deltaPct != null && deltaPct > 0 -> extended.negative
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val takeawayHeadline = when {
                    incomeCentavos > 0L && netCentavos > 0L -> {
                        val rateText = savingsRate?.let { " ($it%)" }.orEmpty()
                        "You kept ${Money.formatPhp(netCentavos)}$rateText in $selectedMonthName"
                    }
                    incomeCentavos > 0L && netCentavos == 0L -> {
                        "Income matched spending in $selectedMonthName"
                    }
                    incomeCentavos > 0L && netCentavos < 0L -> {
                        "Spent ${Money.formatPhp(-netCentavos)} over income in $selectedMonthName"
                    }
                    expenseCentavos > 0L -> {
                        "You spent ${Money.formatPhp(expenseCentavos)} in $selectedMonthName"
                    }
                    else -> {
                        "No entries recorded in $selectedMonthName"
                    }
                }
                val totalFlow = (incomeCentavos.coerceAtLeast(0L) + expenseCentavos.coerceAtLeast(0L)).coerceAtLeast(1L)
                val incomeShare = (incomeCentavos.coerceAtLeast(0L).toFloat() / totalFlow.toFloat()).coerceIn(0f, 1f)
                val expenseShare = (expenseCentavos.coerceAtLeast(0L).toFloat() / totalFlow.toFloat()).coerceIn(0f, 1f)
                val incomeBarColor = extended.positive
                val expenseBarColor = if (netCentavos < 0L) extended.negative else MaterialTheme.colorScheme.primary
                val trackColor = extended.control

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = selectedMonthFull,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = takeawayHeadline,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (deltaLabel != null) {
                            Text(
                                text = deltaLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = deltaColor,
                            )
                        }

                        if (incomeCentavos > 0L || expenseCentavos > 0L) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .semantics {
                                        contentDescription = "Income ${Money.formatPhp(incomeCentavos)}, Expenses ${Money.formatPhp(expenseCentavos)}"
                                    }
                                    .drawBehind {
                                        val r = CornerRadius(size.height / 2f, size.height / 2f)
                                        drawRoundRect(color = trackColor, cornerRadius = r)
                                        val gapPx = if (incomeShare > 0f && expenseShare > 0f) 3.dp.toPx() else 0f
                                        val usableW = (size.width - gapPx).coerceAtLeast(1f)
                                        val incW = usableW * incomeShare
                                        val expW = usableW * expenseShare
                                        if (incW > 0.5f) {
                                            drawRoundRect(
                                                color = incomeBarColor,
                                                topLeft = Offset.Zero,
                                                size = Size(incW, size.height),
                                                cornerRadius = r,
                                            )
                                        }
                                        if (expW > 0.5f) {
                                            drawRoundRect(
                                                color = expenseBarColor,
                                                topLeft = Offset(incW + gapPx, 0f),
                                                size = Size(expW, size.height),
                                                cornerRadius = r,
                                            )
                                        }
                                    },
                            )
                        }

                        if (largeFont) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Column {
                                    Text(
                                        text = "Income",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = Money.formatPhp(incomeCentavos, showSign = true),
                                        style = PitakaAmountStyles.row,
                                        color = extended.positive,
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Expenses",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = expenseText,
                                        style = PitakaAmountStyles.row,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Income",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = Money.formatPhp(incomeCentavos, showSign = true),
                                        style = PitakaAmountStyles.row,
                                        color = extended.positive,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Expenses",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = expenseText,
                                        style = PitakaAmountStyles.row,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    PitakaDivider()

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SectionHeader(title = "Did income cover spending?")
                        IncomeExpenseBarChart(
                            points = state.overview.monthlySeries,
                            selectedMonth = state.selectedMonth,
                            onSelectMonth = onSelectMonth,
                            averageExpenseCentavos = state.overview.averageMonthlyExpenseCentavos,
                            reducedMotion = reducedMotion,
                        )

                        if (largeFont) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${state.range.label} net ${Money.formatPhp(state.overview.totalNetCentavos, showSign = true)}",
                                    style = PitakaAmountStyles.compact,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(
                                    onClick = { onOpenMonthInHistory(state.selectedMonth) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Open $selectedMonthShort in History")
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${state.range.label} net ${Money.formatPhp(state.overview.totalNetCentavos, showSign = true)}",
                                    style = PitakaAmountStyles.compact,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = { onOpenMonthInHistory(state.selectedMonth) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Open $selectedMonthShort in History")
                                }
                            }
                        }
                    }
                }
            }

            item(key = "insights_categories_section", contentType = "categories") {
                Spacer(modifier = Modifier.height(14.dp))
                PitakaDivider()
                Spacer(modifier = Modifier.height(14.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionHeader(title = "Where did $selectedMonthName's spending go?")

                    if (selectedSummary.expensesByCategory.isEmpty()) {
                        Text(
                            text = "No expenses recorded in $selectedMonthFull.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        CategoryProportionRibbon(
                            categories = selectedSummary.expensesByCategory,
                            totalExpenseCentavos = selectedSummary.expenseCentavos,
                            selectedCategoryId = inspectedCategoryId,
                        )
                        CategorySpendBarList(
                            categories = selectedSummary.expensesByCategory,
                            totalExpenseCentavos = selectedSummary.expenseCentavos,
                            selectedCategoryId = inspectedCategoryId,
                            reducedMotion = reducedMotion,
                            onToggleCategory = { catId ->
                                inspectedCategoryId = if (inspectedCategoryId == catId) null else catId
                            },
                        )
                        val inspectedCategory = selectedSummary.expensesByCategory
                            .firstOrNull { it.categoryId == inspectedCategoryId }
                        AnimatedVisibility(
                            visible = inspectedCategory != null && onOpenCategoryInHistory != null,
                            enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(200, easing = PitakaMotion.EaseOutExpo)) + fadeIn(tween(150)),
                            exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(140)) + fadeOut(tween(100)),
                        ) {
                            if (inspectedCategory != null && onOpenCategoryInHistory != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(
                                        onClick = {
                                            onOpenCategoryInHistory(state.selectedMonth, inspectedCategory.categoryId)
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("View ${inspectedCategory.categoryName} in $selectedMonthShort History")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.overview.selectedMonthDailySpend.any { it.expenseCentavos > 0L || it.incomeCentavos > 0L }) {
                item(key = "insights_daily_section", contentType = "daily") {
                    Spacer(modifier = Modifier.height(14.dp))
                    PitakaDivider()
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SectionHeader(title = "Which days spiked in $selectedMonthName?")
                        DailySpendBarChart(
                            points = state.overview.selectedMonthDailySpend,
                            selectedEpochDay = inspectedEpochDay,
                            onToggleDay = { epochDay ->
                                inspectedEpochDay = if (inspectedEpochDay == epochDay) null else epochDay
                            },
                            reducedMotion = reducedMotion,
                        )
                        val activeDay = inspectedEpochDay
                        AnimatedVisibility(
                            visible = activeDay != null && onOpenDayInHistory != null,
                            enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(200, easing = PitakaMotion.EaseOutExpo)) + fadeIn(tween(150)),
                            exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(140)) + fadeOut(tween(100)),
                        ) {
                            if (activeDay != null && onOpenDayInHistory != null) {
                                val dayShort = remember(activeDay) {
                                    LocalDate.ofEpochDay(activeDay).format(InsightsDayShortFormatter)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(
                                        onClick = { onOpenDayInHistory(activeDay) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("View $dayShort in History")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingBudgetTarget?.let { (category, existingLimit) ->
        EditCategoryBudgetDialog(
            category = category,
            existingLimitCentavos = existingLimit,
            onDismiss = { editingBudgetCategoryId = null },
            onSave = { limitCentavos ->
                onSetCategoryBudget(category.id, limitCentavos)
            },
            onRemove = if (existingLimit != null) {
                { onRemoveCategoryBudget(category.id) }
            } else null,
        )
    }
}

@Composable
private fun BudgetProgressRow(
    item: CategoryBudgetProgress,
    paceFraction: Float?,
    reducedMotion: Boolean,
    largeFont: Boolean,
    extended: PitakaExtendedColors,
    onClick: () -> Unit,
) {
    val barFraction = item.progressFraction.coerceIn(0f, 1f)
    val animatedBar by animateFloatAsState(
        targetValue = barFraction,
        animationSpec = if (reducedMotion) snap() else tween(360, easing = PitakaMotion.EaseOutExpo),
        label = "budgetRowProgress_${item.category.id}",
    )
    val isNearLimit = !item.isOverPlan && item.progressFraction >= 0.85f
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
    val statusText = when {
        item.isOverPlan -> "${Money.formatPhp(-item.remainingCentavos)} over plan"
        isNearLimit -> "Near limit, ${Money.formatPhp(item.remainingCentavos)} left"
        else -> "${Money.formatPhp(item.remainingCentavos)} left"
    }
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
                        text = "${Money.formatPhp(item.spentCentavos)} of ${Money.formatPhp(item.limitCentavos)}",
                        style = PitakaAmountStyles.row,
                        color = MaterialTheme.colorScheme.onSurface,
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
                        text = "of ${Money.formatPhp(item.limitCentavos)}",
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditCategoryBudgetDialog(
    category: Category,
    existingLimitCentavos: Long?,
    onDismiss: () -> Unit,
    onSave: suspend (Long) -> Result<Unit>,
    onRemove: (suspend () -> Result<Unit>)?,
) {
    val scope = rememberCoroutineScope()
    var input by rememberSaveable(category.id) {
        mutableStateOf(
            existingLimitCentavos?.let {
                val pesos = it / 100L
                val rem = it % 100L
                if (rem == 0L) pesos.toString() else "$pesos.${rem.toString().padStart(2, '0')}"
            }.orEmpty(),
        )
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = MaterialTheme.shapes.large,
        title = { Text("${category.name} limit", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Monthly spending plan for ${category.name}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        errorMessage = null
                    },
                    label = { Text("Monthly limit") },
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
            }
        },
        confirmButton = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (onRemove != null) {
                    TextButton(
                        enabled = !isSaving,
                        onClick = {
                            isSaving = true
                            errorMessage = null
                            scope.launch {
                                onRemove()
                                    .onSuccess { onDismiss() }
                                    .onFailure { err ->
                                        errorMessage = err.message ?: "Could not remove budget."
                                        isSaving = false
                                    }
                            }
                        },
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
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        val parsed = Money.parsePesosToCentavos(input)
                        if (parsed == null || parsed <= 0L) {
                            errorMessage = "Enter a limit above ₱0."
                            return@TextButton
                        }
                        isSaving = true
                        errorMessage = null
                        scope.launch {
                            onSave(parsed)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not save budget."
                                    isSaving = false
                                }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(if (isSaving) "Saving…" else "Save")
                }
            }
        },
    )
}

private fun formatMonthShortYear(ym: YearMonth): String {
    val short = ym.month.getDisplayName(TextStyle.SHORT, Locale.US)
    return "$short ${ym.year}"
}
