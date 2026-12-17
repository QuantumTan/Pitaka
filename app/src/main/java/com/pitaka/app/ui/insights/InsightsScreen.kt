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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import com.pitaka.app.ui.components.CategoryDonutChart
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.CategorySpendBarList
import com.pitaka.app.ui.components.DailySpendBarChart
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.IncomeExpenseBarChart
import com.pitaka.app.ui.components.LabelValueRow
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
import com.pitaka.app.ui.components.passbookSpineCraft
import com.pitaka.app.ui.components.pitakaScreenContentPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaExtendedColors
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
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
        "${formatMonthShortYear(startMonth)} – ${formatMonthShortYear(state.anchorMonth)}"
    }
    val selectedMonthFull = remember(state.selectedMonth) {
        "${state.selectedMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${state.selectedMonth.year}"
    }
    val selectedMonthShort = remember(state.selectedMonth) {
        state.selectedMonth.month.getDisplayName(TextStyle.SHORT, Locale.US)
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
            if (section == InsightsSection.CASHFLOW) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InsightsRange.entries.forEach { rangeOption ->
                        PitakaChip(
                            label = rangeOption.label,
                            selected = state.range == rangeOption,
                            onClick = { onSelectRange(rangeOption) },
                            reducedMotion = reducedMotion,
                        )
                    }
                }
            }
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
                    Spacer(modifier = Modifier.height(12.dp))
                    EmptyState(
                        title = "No monthly limits yet",
                        body = "Set calm monthly spending plans on any category below. Budgets never change your wallet balances.",
                    )
                }
            } else {
                item(key = "budgets_hero", contentType = "hero") {
                    val totalProgress = if (overview.totalPlannedCentavos > 0L) {
                        (overview.totalBudgetedSpentCentavos.toFloat() / overview.totalPlannedCentavos.toFloat()).coerceIn(0f, 1f)
                    } else 0f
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
                    val amberOnBlue = hero.warningAccent
                    val barColor = if (overview.isOverPlan) amberOnBlue else mintOnBlue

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
                                .passbookSpineCraft()
                                .padding(start = 24.dp, end = 20.dp, top = 20.dp, bottom = 20.dp),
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
                                            .background(hero.chipSurface)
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
                                            .background(hero.chipSurface)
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
        } else if (state.wallets.isNotEmpty()) {
            item(key = "insights_wallet_filter", contentType = "filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 12.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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

        if (section == InsightsSection.CASHFLOW && !state.hasAnyData) {
            item(key = "insights_empty", contentType = "empty") {
                EmptyState(
                    title = "No cashflow data yet",
                    body = "Log income or expenses to compare months and see spending trends.",
                )
            }
        } else if (section == InsightsSection.CASHFLOW) {
            item(key = "insights_cashflow_section", contentType = "cashflow") {
                val hero = extended.vaultHero
                val mintOnVault = hero.positiveAccent
                val coralOnVault = hero.negativeAccent
                val heroNetColor = when {
                    netCentavos > 0L -> mintOnVault
                    netCentavos < 0L -> coralOnVault
                    else -> hero.onSurface
                }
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
                        deltaPct == 0 -> "Same spend as $prevShort"
                        deltaPct < 0 -> "${-deltaPct}% less spend vs $prevShort"
                        else -> "$deltaPct% more spend vs $prevShort"
                    }
                } else null
                val deltaColor = when {
                    deltaPct != null && deltaPct < 0 -> mintOnVault
                    deltaPct != null && deltaPct > 0 -> coralOnVault
                    else -> hero.onSurfaceMuted
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = hero.surface,
                        border = BorderStroke(1.dp, hero.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().passbookSpineCraft()) {
                            if (largeFont) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 24.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "$selectedMonthFull net",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = hero.onSurfaceMuted,
                                    )
                                    RollingPesoText(
                                        text = Money.formatPhp(netCentavos, showSign = true),
                                        style = PitakaAmountStyles.hero,
                                        color = heroNetColor,
                                        reducedMotion = reducedMotion,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (savingsRate != null) {
                                        Text(
                                            text = if (savingsRate >= 0) "Kept $savingsRate%" else "Over ${-savingsRate}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (savingsRate >= 0) mintOnVault else coralOnVault,
                                            modifier = Modifier
                                                .clip(MaterialTheme.shapes.extraSmall)
                                                .background(hero.chipSurface)
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                    if (deltaLabel != null) {
                                        Text(
                                            text = deltaLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = deltaColor,
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 24.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "$selectedMonthFull net",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = hero.onSurfaceMuted,
                                        )
                                        RollingPesoText(
                                            text = Money.formatPhp(netCentavos, showSign = true),
                                            style = PitakaAmountStyles.hero,
                                            color = heroNetColor,
                                            reducedMotion = reducedMotion,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        if (deltaLabel != null) {
                                            Text(
                                                text = deltaLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = deltaColor,
                                                modifier = Modifier.padding(top = 4.dp),
                                            )
                                        }
                                    }
                                    if (savingsRate != null) {
                                        Text(
                                            text = if (savingsRate >= 0) "Kept $savingsRate%" else "Over ${-savingsRate}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (savingsRate >= 0) mintOnVault else coralOnVault,
                                            modifier = Modifier
                                                .clip(MaterialTheme.shapes.extraSmall)
                                                .background(hero.chipSurface)
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(hero.onSurface.copy(alpha = 0.14f)),
                            )

                            if (largeFont) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(hero.footerSurface)
                                        .padding(start = 24.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LabelValueRow(
                                        label = "Income",
                                        value = Money.formatPhp(incomeCentavos, showSign = true),
                                        labelColor = hero.onSurfaceMuted,
                                        valueColor = mintOnVault,
                                    )
                                    LabelValueRow(
                                        label = "Expenses",
                                        value = expenseText,
                                        labelColor = hero.onSurfaceMuted,
                                        valueColor = hero.onSurface,
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(hero.footerSurface)
                                        .padding(start = 24.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Income",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = hero.onSurfaceMuted,
                                        )
                                        Text(
                                            text = Money.formatPhp(incomeCentavos, showSign = true),
                                            style = PitakaAmountStyles.row,
                                            color = mintOnVault,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "Expenses",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = hero.onSurfaceMuted,
                                        )
                                        Text(
                                            text = expenseText,
                                            style = PitakaAmountStyles.row,
                                            color = hero.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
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
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionHeader(title = "Spending by category · $selectedMonthShort")

                    if (selectedSummary.expensesByCategory.isEmpty()) {
                        Text(
                            text = "No expenses recorded in $selectedMonthFull.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        CategoryDonutChart(
                            categories = selectedSummary.expensesByCategory,
                            totalExpenseCentavos = selectedSummary.expenseCentavos,
                            selectedCategoryId = inspectedCategoryId,
                            onToggleCategory = { catId ->
                                inspectedCategoryId = if (inspectedCategoryId == catId) null else catId
                            },
                            reducedMotion = reducedMotion,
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
                        SectionHeader(title = "Daily spending · $selectedMonthShort")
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
        item.isOverPlan || isNearLimit -> extended.warning
        else -> MaterialTheme.colorScheme.primary
    }
    val statusText = when {
        item.isOverPlan -> "${Money.formatPhp(-item.remainingCentavos)} over plan"
        isNearLimit -> "Near limit · ${Money.formatPhp(item.remainingCentavos)} left"
        else -> "${Money.formatPhp(item.remainingCentavos)} left"
    }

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
                        color = if (item.isOverPlan || isNearLimit) extended.warning else MaterialTheme.colorScheme.onSurfaceVariant,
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
                        color = if (item.isOverPlan || isNearLimit) extended.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Money.formatPhp(item.spentCentavos),
                        style = PitakaAmountStyles.row,
                        color = MaterialTheme.colorScheme.onSurface,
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
                .height(6.dp)
                .clip(CircleShape)
                .background(extended.control)
                .drawBehind {
                    val fillW = size.width * animatedBar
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
