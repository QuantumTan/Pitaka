package com.pitaka.app.ui.stats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.InsightsRange
import com.pitaka.app.domain.model.PaydayForecast
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.BalanceTrendLineChart
import com.pitaka.app.ui.components.CategoryDonutChart
import com.pitaka.app.ui.components.CategoryProportionRibbon
import com.pitaka.app.ui.components.CategorySpendBarList
import com.pitaka.app.ui.components.DailySpendBarChart
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.IncomeExpenseBarChart
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaLoadingState
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.WalletIcon
import com.pitaka.app.ui.components.displayLabel
import com.pitaka.app.ui.components.pitakaScreenContentPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.insights.InsightsUiState
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val StatsDayShortFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

enum class StatsSection(val label: String) {
    CASHFLOW("Cash Flow"),
    SPENDING("Spending"),
    BALANCE("Balance"),
    OUTLOOK("Outlook"),
}

data class StatsOutlookSnapshot(
    val paydayForecast: PaydayForecast? = null,
    val unpaidBillsTotalCentavos: Long = 0L,
    val overdueBillsCount: Int = 0,
    val iOweTotalCentavos: Long = 0L,
    val owedToMeTotalCentavos: Long = 0L,
    val activeRoutineCount: Int = 0,
    val todayEpochDay: Long = LocalDate.now().toEpochDay(),
)

@Composable
fun StatsScreen(
    state: InsightsUiState,
    outlook: StatsOutlookSnapshot,
    contentPadding: PaddingValues,
    onSelectRange: (InsightsRange) -> Unit,
    onSelectMonth: (YearMonth) -> Unit,
    onPreviousAnchorMonth: () -> Unit,
    onNextAnchorMonth: () -> Unit,
    onSelectWalletFilter: (String?) -> Unit,
    onOpenMonthInLedger: (YearMonth) -> Unit,
    onOpenCategoryInLedger: ((YearMonth, String) -> Unit)? = null,
    onOpenDayInLedger: ((Long) -> Unit)? = null,
    onOpenWallets: () -> Unit = {},
    onOpenWalletDetail: ((String) -> Unit)? = null,
    onOpenPlanTimeline: () -> Unit = {},
    onOpenPlanUtang: () -> Unit = {},
    requestedSection: StatsSection? = null,
    onSectionRequestConsumed: () -> Unit = {},
    requestedMonth: YearMonth? = null,
    onMonthRequestConsumed: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val haptics = LocalHapticFeedback.current

    var section by rememberSaveable { mutableStateOf(StatsSection.CASHFLOW) }
    val currentOnSelectMonth by rememberUpdatedState(onSelectMonth)
    val currentOnSectionRequestConsumed by rememberUpdatedState(onSectionRequestConsumed)
    val currentOnMonthRequestConsumed by rememberUpdatedState(onMonthRequestConsumed)

    LaunchedEffect(requestedSection) {
        if (requestedSection != null) {
            section = requestedSection
            currentOnSectionRequestConsumed()
        }
    }

    LaunchedEffect(requestedMonth) {
        if (requestedMonth != null) {
            currentOnSelectMonth(requestedMonth)
            currentOnMonthRequestConsumed()
        }
    }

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

    val selectedPoint = remember(state.overview.monthlySeries, state.selectedMonth) {
        state.overview.monthlySeries.firstOrNull { it.yearMonth == state.selectedMonth }
    }
    val selectedSummary = state.overview.selectedMonthSummary
    val netCentavos = selectedPoint?.netCentavos ?: selectedSummary.netCentavos
    val incomeCentavos = selectedPoint?.incomeCentavos ?: selectedSummary.incomeCentavos
    val expenseCentavos = selectedPoint?.expenseCentavos ?: selectedSummary.expenseCentavos
    val hasDailySpend = remember(state.overview.selectedMonthDailySpend) {
        state.overview.selectedMonthDailySpend.any { it.expenseCentavos > 0L || it.incomeCentavos > 0L }
    }
    val balanceSnapshot = remember(state.wallets, outlook.iOweTotalCentavos) {
        val activeWallets = state.wallets.filter { !it.wallet.isArchived }
        val included = activeWallets.filter { !it.wallet.excludeFromTotal }
        val everydayTotal = included
            .filter { it.wallet.kind != WalletKind.SAVINGS && it.wallet.kind != WalletKind.CREDIT_CARD }
            .sumOf { it.balanceCentavos }
        val savingsTotal = included
            .filter { it.wallet.kind == WalletKind.SAVINGS }
            .sumOf { it.balanceCentavos }
        val creditOwedTotal = included
            .filter { it.wallet.kind == WalletKind.CREDIT_CARD }
            .sumOf { it.creditOwedCentavos }
        val totalAssets = everydayTotal + savingsTotal
        val netWorth = totalAssets - creditOwedTotal
        val netAfterUtang = netWorth - outlook.iOweTotalCentavos
        val sortedWallets = activeWallets.sortedByDescending { it.balanceCentavos }
        StatsBalanceSnapshot(
            activeWallets = activeWallets,
            sortedWallets = sortedWallets,
            everydayTotal = everydayTotal,
            savingsTotal = savingsTotal,
            creditOwedTotal = creditOwedTotal,
            totalAssets = totalAssets,
            netWorth = netWorth,
            netAfterUtang = netAfterUtang,
        )
    }
    val creditCardHealth = remember(state.wallets) {
        val creditCards = state.wallets.filter { !it.wallet.isArchived && it.isCreditCard }
        val totalOwed = creditCards.sumOf { it.creditOwedCentavos }
        val totalLimit = creditCards.mapNotNull { it.wallet.creditLimitCentavos }.sum()
        val utilPct = if (totalLimit > 0L) {
            ((totalOwed.toFloat() / totalLimit.toFloat()) * 100f).toInt()
        } else {
            null
        }
        StatsCreditCardHealth(
            creditCards = creditCards,
            totalOwed = totalOwed,
            totalLimit = totalLimit,
            utilPct = utilPct,
        )
    }

    val screenPadding = pitakaScreenContentPadding(
        basePadding = contentPadding,
        topExtra = 8.dp,
        bottomExtra = 16.dp,
    )

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = screenPadding,
    ) {
        item(key = "stats_header", contentType = "header") {
            ScreenTitle(title = "Stats")
            Spacer(modifier = Modifier.height(10.dp))
            PitakaSlidingSegmentBar(
                options = StatsSection.entries,
                selectedOption = section,
                labelFor = { it.label },
                onSelect = { section = it },
                reducedMotion = reducedMotion,
            )

            if (section == StatsSection.CASHFLOW || section == StatsSection.SPENDING) {
                Spacer(modifier = Modifier.height(8.dp))
                val isSingleMonthNav = section == StatsSection.SPENDING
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
                            if (isSingleMonthNav) {
                                onSelectMonth(state.selectedMonth.minusMonths(1))
                            } else {
                                onPreviousAnchorMonth()
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = if (isSingleMonthNav) "Previous month" else "Previous period",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = if (isSingleMonthNav) selectedMonthFull else windowLabel,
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
                            if (isSingleMonthNav) {
                                onSelectMonth(state.selectedMonth.plusMonths(1))
                            } else {
                                onNextAnchorMonth()
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = if (isSingleMonthNav) "Next month" else "Next period",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 10.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (section == StatsSection.CASHFLOW) {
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
                        }
                    }
                    if (state.wallets.isNotEmpty()) {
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
                PitakaDivider()
            } else if (section == StatsSection.BALANCE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 10.dp)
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
                }
                PitakaDivider()
            } else {
                Spacer(modifier = Modifier.height(10.dp))
                PitakaDivider()
            }
        }

        if (state.isLoading) {
            item(key = "stats_loading", contentType = "loading") {
                PitakaLoadingState("Loading stats…")
            }
            return@LazyColumn
        }

        when (section) {
            StatsSection.CASHFLOW -> {
                if (!state.hasAnyData) {
                    item(key = "stats_cashflow_empty", contentType = "empty") {
                        Spacer(modifier = Modifier.height(14.dp))
                        EmptyState(
                            title = "No cashflow data yet",
                            body = "Log income or expenses to compare months and see trends.",
                            icon = Icons.Rounded.BarChart,
                            actionLabel = "Open Ledger",
                            onAction = { onOpenMonthInLedger(state.selectedMonth) },
                        )
                    }
                } else {
                    item(key = "stats_cashflow_content", contentType = "cashflow") {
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
                                        LabelValueRow(
                                            label = "Income",
                                            value = Money.formatPhp(incomeCentavos, showSign = true),
                                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            valueColor = extended.positive,
                                        )
                                        LabelValueRow(
                                            label = "Expenses",
                                            value = expenseText,
                                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            valueColor = MaterialTheme.colorScheme.onSurface,
                                        )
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
                                SectionHeader(title = "Income vs spending")
                                IncomeExpenseBarChart(
                                    points = state.overview.monthlySeries,
                                    selectedMonth = state.selectedMonth,
                                    onSelectMonth = onSelectMonth,
                                    averageExpenseCentavos = state.overview.averageMonthlyExpenseCentavos,
                                    reducedMotion = reducedMotion,
                                )

                                if (largeFont) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "${state.range.label} net ${Money.formatPhp(state.overview.totalNetCentavos, showSign = true)}",
                                            style = PitakaAmountStyles.compact,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        TextButton(
                                            onClick = { onOpenMonthInLedger(state.selectedMonth) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text("Open $selectedMonthShort in Ledger")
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
                                            onClick = { onOpenMonthInLedger(state.selectedMonth) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text("Open $selectedMonthShort in Ledger")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            StatsSection.SPENDING -> {
                if (selectedSummary.expensesByCategory.isEmpty()) {
                    item(key = "stats_spending_empty", contentType = "empty") {
                        Spacer(modifier = Modifier.height(14.dp))
                        EmptyState(
                            title = "No spending in $selectedMonthFull",
                            body = "Expenses you log in $selectedMonthName will break down by category and day here.",
                            icon = Icons.Rounded.BarChart,
                            actionLabel = "Open Ledger",
                            onAction = { onOpenMonthInLedger(state.selectedMonth) },
                        )
                    }
                } else {
                    item(key = "stats_spending_categories", contentType = "categories") {
                        Spacer(modifier = Modifier.height(14.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SectionHeader(title = "Where $selectedMonthName's spending went")
                            CategoryDonutChart(
                                categories = selectedSummary.expensesByCategory,
                                totalExpenseCentavos = selectedSummary.expenseCentavos,
                                selectedCategoryId = inspectedCategoryId,
                                reducedMotion = reducedMotion,
                                onToggleCategory = { catId ->
                                    inspectedCategoryId = if (inspectedCategoryId == catId) null else catId
                                },
                            )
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
                                visible = inspectedCategory != null && onOpenCategoryInLedger != null,
                                enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(200, easing = PitakaMotion.EaseOutExpo)) + fadeIn(tween(150)),
                                exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(140)) + fadeOut(tween(100)),
                            ) {
                                if (inspectedCategory != null && onOpenCategoryInLedger != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        TextButton(
                                            onClick = {
                                                onOpenCategoryInLedger(state.selectedMonth, inspectedCategory.categoryId)
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text("View ${inspectedCategory.categoryName} in $selectedMonthShort Ledger")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (hasDailySpend) {
                        item(key = "stats_spending_daily", contentType = "daily") {
                            Spacer(modifier = Modifier.height(14.dp))
                            PitakaDivider()
                            Spacer(modifier = Modifier.height(14.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SectionHeader(title = "Daily spending in $selectedMonthName")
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
                                    visible = activeDay != null && onOpenDayInLedger != null,
                                    enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(200, easing = PitakaMotion.EaseOutExpo)) + fadeIn(tween(150)),
                                    exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(140)) + fadeOut(tween(100)),
                                ) {
                                    if (activeDay != null && onOpenDayInLedger != null) {
                                        val dayShort = remember(activeDay) {
                                            LocalDate.ofEpochDay(activeDay).format(StatsDayShortFormatter)
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp),
                                            horizontalArrangement = Arrangement.End,
                                        ) {
                                            TextButton(
                                                onClick = { onOpenDayInLedger(activeDay) },
                                                modifier = Modifier.heightIn(min = 48.dp),
                                            ) {
                                                Text("View $dayShort in Ledger")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            StatsSection.BALANCE -> {
                val activeWallets = balanceSnapshot.activeWallets
                val everydayTotal = balanceSnapshot.everydayTotal
                val savingsTotal = balanceSnapshot.savingsTotal
                val creditOwedTotal = balanceSnapshot.creditOwedTotal
                val totalAssets = balanceSnapshot.totalAssets
                val netWorth = balanceSnapshot.netWorth
                val netAfterUtang = balanceSnapshot.netAfterUtang
                val sortedWallets = balanceSnapshot.sortedWallets

                item(key = "stats_balance_hero", contentType = "balance_hero") {
                    val hero = extended.vaultHero
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = hero.surface,
                        border = BorderStroke(1.dp, hero.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = if (creditOwedTotal > 0L) "Net worth" else "Total wallet balance",
                                style = MaterialTheme.typography.bodyMedium,
                                color = hero.onSurfaceMuted,
                            )
                            RollingPesoText(
                                text = Money.formatPhp(netWorth),
                                style = PitakaAmountStyles.hero,
                                color = hero.onSurface,
                                reducedMotion = reducedMotion,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            LabelValueRow(
                                label = "Everyday liquid",
                                value = Money.formatPhp(everydayTotal),
                                labelColor = hero.onSurfaceMuted,
                                valueColor = hero.onSurface,
                            )
                            LabelValueRow(
                                label = "Alkansya savings",
                                value = Money.formatPhp(savingsTotal),
                                labelColor = hero.onSurfaceMuted,
                                valueColor = hero.positiveAccent,
                            )
                            if (creditOwedTotal > 0L) {
                                LabelValueRow(
                                    label = "Credit cards owed",
                                    value = Money.formatPhp(-creditOwedTotal),
                                    labelColor = hero.onSurfaceMuted,
                                    valueColor = hero.negativeAccent,
                                )
                            }
                            if (outlook.iOweTotalCentavos > 0L) {
                                LabelValueRow(
                                    label = "Net after utang I owe",
                                    value = Money.formatPhp(netAfterUtang),
                                    labelColor = hero.onSurfaceMuted,
                                    valueColor = if (netAfterUtang < 0L) hero.negativeAccent else hero.onSurface,
                                )
                            }
                        }
                    }
                }

                if (state.balanceTrend.size >= 2) {
                    item(key = "stats_balance_trend_chart", contentType = "balance_trend") {
                        Spacer(modifier = Modifier.height(18.dp))
                        SectionHeader(title = "Net worth trend (${state.range.label})")
                        Spacer(modifier = Modifier.height(8.dp))
                        BalanceTrendLineChart(points = state.balanceTrend)
                        PitakaDivider()
                    }
                }

                if (activeWallets.isEmpty()) {
                    item(key = "stats_balance_empty", contentType = "empty") {
                        Spacer(modifier = Modifier.height(12.dp))
                        EmptyState(
                            title = "No active wallets",
                            body = "Add a Cash, E-Wallet, Bank, Credit Card, or Savings wallet to see your balance breakdown.",
                            icon = Icons.Rounded.AccountBalanceWallet,
                            actionLabel = "Open Wallets",
                            onAction = onOpenWallets,
                        )
                    }
                } else {
                    item(key = "stats_balance_wallets_header", contentType = "section_header") {
                        Spacer(modifier = Modifier.height(18.dp))
                        SectionHeader(
                            title = "By wallet (${activeWallets.size})",
                            actionLabel = "Manage",
                            onActionClick = onOpenWallets,
                        )
                    }
                    itemsIndexed(
                        items = sortedWallets,
                        key = { _, item -> "stats_wallet_${item.wallet.id}" },
                        contentType = { _, _ -> "wallet_row" },
                    ) { index, item ->
                        val shareText = when {
                            item.wallet.excludeFromTotal -> "${item.wallet.kind.displayLabel()} · Excluded"
                            item.isCreditCard -> "Credit card · Owed"
                            totalAssets > 0L && item.balanceCentavos > 0L -> {
                                val pct = ((item.balanceCentavos.toFloat() / totalAssets.toFloat()) * 100f).toInt()
                                "${item.wallet.kind.displayLabel()} · $pct%"
                            }
                            else -> item.wallet.kind.displayLabel()
                        }
                        PitakaListRow(
                            title = item.wallet.name,
                            subtitle = shareText,
                            leading = { WalletIcon(kind = item.wallet.kind) },
                            trailing = {
                                Text(
                                    text = if (item.isCreditCard) {
                                        Money.formatPhp(-item.creditOwedCentavos)
                                    } else {
                                        Money.formatPhp(item.balanceCentavos)
                                    },
                                    style = PitakaAmountStyles.row,
                                    color = if (item.balanceCentavos < 0L) extended.negative else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            },
                            onClick = {
                                if (onOpenWalletDetail != null) {
                                    onOpenWalletDetail(item.wallet.id)
                                } else {
                                    onOpenWallets()
                                }
                            },
                        )
                        if (index < sortedWallets.lastIndex) {
                            PitakaDivider(startIndent = 54.dp)
                        }
                    }
                }
            }

            StatsSection.OUTLOOK -> {
                item(key = "stats_outlook_content", contentType = "outlook") {
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        val forecast = outlook.paydayForecast
                        if (forecast != null) {
                            val paydayLabel = remember(forecast.nextPaydayEpochDay) {
                                LocalDate.ofEpochDay(forecast.nextPaydayEpochDay).format(StatsDayShortFormatter)
                            }
                            val isShortfall = forecast.projectedLeftBeforePaydayCentavos < 0L
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = extended.fill,
                                border = BorderStroke(1.dp, extended.divider),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Projected before $paydayLabel ${forecast.nextPaydayTitle.lowercase(Locale.US)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    RollingPesoText(
                                        text = Money.formatPhp(forecast.projectedLeftBeforePaydayCentavos),
                                        style = PitakaAmountStyles.hero,
                                        color = if (isShortfall) extended.negative else MaterialTheme.colorScheme.onSurface,
                                        reducedMotion = reducedMotion,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    PitakaDivider()
                                    LabelValueRow(
                                        label = "Everyday wallets",
                                        value = Money.formatPhp(forecast.everydayBalanceCentavos),
                                    )
                                    LabelValueRow(
                                        label = "Bills due before $paydayLabel",
                                        value = Money.formatPhp(-forecast.billsDueBeforePaydayCentavos),
                                    )
                                    if (forecast.iOweDueBeforePaydayCentavos > 0L) {
                                        LabelValueRow(
                                            label = "Utang due before $paydayLabel",
                                            value = Money.formatPhp(-forecast.iOweDueBeforePaydayCentavos),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        TextButton(
                                            onClick = onOpenPlanTimeline,
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text("Open Planned timeline")
                                        }
                                    }
                                }
                            }
                        }

                        SectionHeader(
                            title = "Utang position",
                            actionLabel = "Open Utang",
                            onActionClick = onOpenPlanUtang,
                        )
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = extended.fill,
                            border = BorderStroke(1.dp, extended.divider),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LabelValueRow(
                                    label = "Owed to me",
                                    value = Money.formatPhp(outlook.owedToMeTotalCentavos),
                                    valueColor = if (outlook.owedToMeTotalCentavos > 0L) extended.positive else MaterialTheme.colorScheme.onSurface,
                                )
                                PitakaDivider()
                                LabelValueRow(
                                    label = "I owe",
                                    value = Money.formatPhp(outlook.iOweTotalCentavos),
                                    valueColor = if (outlook.iOweTotalCentavos > 0L) extended.negative else MaterialTheme.colorScheme.onSurface,
                                )
                                PitakaDivider()
                                val netUtang = outlook.owedToMeTotalCentavos - outlook.iOweTotalCentavos
                                LabelValueRow(
                                    label = "Net utang",
                                    value = Money.formatPhp(netUtang, showSign = true),
                                    valueColor = when {
                                        netUtang > 0L -> extended.positive
                                        netUtang < 0L -> extended.negative
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }

                        if (creditCardHealth.creditCards.isNotEmpty()) {
                            val totalOwed = creditCardHealth.totalOwed
                            val totalLimit = creditCardHealth.totalLimit
                            val utilPct = creditCardHealth.utilPct
                            SectionHeader(
                                title = "Credit card health",
                                actionLabel = "Wallets",
                                onActionClick = onOpenWallets,
                            )
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = extended.fill,
                                border = BorderStroke(1.dp, extended.divider),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LabelValueRow(
                                        label = "Total credit owed",
                                        value = Money.formatPhp(totalOwed),
                                        valueColor = if (totalOwed > 0L) extended.negative else extended.positive,
                                    )
                                    if (totalLimit > 0L) {
                                        PitakaDivider()
                                        LabelValueRow(
                                            label = "Combined limit",
                                            value = Money.formatPhp(totalLimit),
                                        )
                                        PitakaDivider()
                                        LabelValueRow(
                                            label = "Utilization",
                                            value = "${utilPct ?: 0}%",
                                            valueColor = when {
                                                (utilPct ?: 0) >= 80 -> extended.negative
                                                (utilPct ?: 0) >= 50 -> extended.warning
                                                else -> extended.positive
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        SectionHeader(title = "Upcoming obligations")
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = extended.fill,
                            border = BorderStroke(1.dp, extended.divider),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LabelValueRow(
                                    label = "Unpaid bills",
                                    value = Money.formatPhp(outlook.unpaidBillsTotalCentavos),
                                )
                                PitakaDivider()
                                LabelValueRow(
                                    label = "Overdue bills",
                                    value = outlook.overdueBillsCount.toString(),
                                    valueColor = if (outlook.overdueBillsCount > 0) extended.negative else MaterialTheme.colorScheme.onSurface,
                                )
                                PitakaDivider()
                                LabelValueRow(
                                    label = "Active routines",
                                    value = outlook.activeRoutineCount.toString(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class StatsBalanceSnapshot(
    val activeWallets: List<WalletWithBalance>,
    val sortedWallets: List<WalletWithBalance>,
    val everydayTotal: Long,
    val savingsTotal: Long,
    val creditOwedTotal: Long,
    val totalAssets: Long,
    val netWorth: Long,
    val netAfterUtang: Long,
)

private data class StatsCreditCardHealth(
    val creditCards: List<WalletWithBalance>,
    val totalOwed: Long,
    val totalLimit: Long,
    val utilPct: Int?,
)

private fun formatMonthShortYear(ym: YearMonth): String {
    val short = ym.month.getDisplayName(TextStyle.SHORT, Locale.US)
    return "$short ${ym.year}"
}
