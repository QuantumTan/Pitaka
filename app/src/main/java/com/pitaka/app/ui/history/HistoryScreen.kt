package com.pitaka.app.ui.history

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.ui.components.PitakaLoadingState
import com.pitaka.app.ui.components.pitakaScreenContentPadding
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryFilter
import com.pitaka.app.domain.model.HistoryTypeFilter
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.CategoryDonutChart
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.CategorySpendBarList
import com.pitaka.app.ui.components.DailySpendBarChart
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HistoryScreen(
    historyState: HistoryUiState,
    wallets: List<WalletWithBalance>,
    expenseCategories: List<Category>,
    incomeCategories: List<Category>,
    contentPadding: PaddingValues,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSearchAllMonthsChange: (Boolean) -> Unit = {},
    onTypeFilterChange: (HistoryTypeFilter) -> Unit,
    onWalletFilterChange: (String?) -> Unit,
    onToggleCategoryFilter: (String) -> Unit,
    onToggleDayFilter: (Long) -> Unit = {},
    onClearFilters: () -> Unit,
    onUpdateTransaction: suspend (id: String, amountCentavos: Long, walletId: String, categoryId: String?, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onUpdateTransactionReceipt: suspend (id: String, receiptFileName: String?) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onDeleteTransaction: suspend (id: String) -> Result<Unit>,
    onUpdateTransferGroup: suspend (groupId: String, amountCentavos: Long, feeCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onDeleteTransferGroup: suspend (groupId: String) -> Result<Unit>,
    onOpenInsights: () -> Unit = {},
    onOpenQuickAdd: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val today = remember { LocalDate.now() }
    val monthTitle = remember(historyState.selectedMonth) {
        "${historyState.selectedMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${historyState.selectedMonth.year}"
    }

    // Default collapsed so the actual ledger entries sit immediately above the fold.
    var showCategoryBreakdown by rememberSaveable { mutableStateOf(false) }
    var showDailySpend by rememberSaveable { mutableStateOf(false) }
    var showExtraFilters by rememberSaveable { mutableStateOf(false) }
    var editingSingleId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingTransferGroupId by rememberSaveable { mutableStateOf<String?>(null) }

    val categoryIconsById = remember(expenseCategories, incomeCategories) {
        (expenseCategories + incomeCategories).associate { it.id to it.iconKey }
    }

    val dateGroups = remember(historyState.dateGroups, historyState.entries) {
        if (historyState.dateGroups.isNotEmpty() || historyState.entries.isEmpty()) {
            historyState.dateGroups
        } else {
            buildHistoryDateGroups(historyState.entries, ZoneId.systemDefault())
        }
    }

    val listContentPadding = pitakaScreenContentPadding(
        basePadding = contentPadding,
        topExtra = 8.dp,
        bottomExtra = 16.dp,
    )

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = listContentPadding,
    ) {
        item(key = "history_header", contentType = "header") {
            ScreenTitle(
                title = "History",
                actions = {
                    IconButton(onClick = onOpenInsights) {
                        Icon(
                            imageVector = Icons.Outlined.BarChart,
                            contentDescription = "Open insights",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (historyState.filter.searchAllMonths) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (largeFont) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "All recorded months",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            TextButton(
                                onClick = { onSearchAllMonthsChange(false) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(
                                    text = "Back to $monthTitle",
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "All recorded months",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { onSearchAllMonthsChange(false) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(
                                    text = "Back to $monthTitle",
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPreviousMonth()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous month",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    AnimatedContent(
                        targetState = monthTitle,
                        transitionSpec = {
                            if (reducedMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                            }
                        },
                        contentAlignment = Alignment.Center,
                        label = "monthTitleSwap",
                        modifier = Modifier
                            .weight(1f)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    ) { title ->
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNextMonth()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next month",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        if (historyState.isLoading) {
            item(key = "history_loading", contentType = "loading") {
                PitakaLoadingState("Loading history…")
            }
            return@LazyColumn
        }

        if (!historyState.filter.searchAllMonths) {
            item(key = "monthly_summary", contentType = "summary") {
                MonthlySummaryHero(
                    summary = historyState.monthlySummary,
                    dailySpend = historyState.dailySpend,
                    selectedCategoryId = historyState.filter.categoryId,
                    selectedEpochDay = historyState.filter.selectedEpochDay,
                    expanded = showCategoryBreakdown,
                    dailySpendExpanded = showDailySpend,
                    reducedMotion = reducedMotion,
                    onToggleExpanded = { showCategoryBreakdown = !showCategoryBreakdown },
                    onToggleDailySpend = { showDailySpend = !showDailySpend },
                    onToggleCategory = onToggleCategoryFilter,
                    onToggleDay = onToggleDayFilter,
                )
            }
        }

        item(key = "history_search_and_filters", contentType = "filters") {
            val extraFilterCount = (if (historyState.filter.searchAllMonths) 1 else 0) +
                (if (historyState.filter.walletId != null) 1 else 0)
            val extraFiltersVisible = showExtraFilters || extraFilterCount > 0
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = historyState.filter.query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search notes or categories") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                        )
                    },
                    trailingIcon = if (historyState.filter.query.isNotEmpty()) {
                        {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = extended.fill,
                        unfocusedContainerColor = extended.fill,
                        unfocusedBorderColor = extended.divider,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PitakaChip(
                        label = if (extraFilterCount > 0) "Filters ($extraFilterCount)" else "Filters",
                        selected = extraFiltersVisible,
                        leadingIcon = Icons.Rounded.Tune,
                        onClick = { showExtraFilters = !showExtraFilters },
                        reducedMotion = reducedMotion,
                    )
                    HistoryTypeFilter.entries.forEach { typeOption ->
                        PitakaChip(
                            label = typeOption.label,
                            selected = historyState.filter.type == typeOption,
                            onClick = { onTypeFilterChange(typeOption) },
                            reducedMotion = reducedMotion,
                        )
                    }
                    if (historyState.filter.isActive && historyState.entries.isNotEmpty()) {
                        TextButton(
                            onClick = onClearFilters,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Clear filters")
                        }
                    }
                }

                AnimatedVisibility(
                    visible = extraFiltersVisible,
                    enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(180, easing = PitakaMotion.EaseOutExpo)) + fadeIn(tween(130)),
                    exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(130)) + fadeOut(tween(90)),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PitakaChip(
                                label = "This month",
                                selected = !historyState.filter.searchAllMonths,
                                onClick = { onSearchAllMonthsChange(false) },
                                reducedMotion = reducedMotion,
                            )
                            PitakaChip(
                                label = "All months",
                                selected = historyState.filter.searchAllMonths,
                                onClick = { onSearchAllMonthsChange(true) },
                                reducedMotion = reducedMotion,
                            )
                        }

                        if (wallets.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PitakaChip(
                                    label = "All wallets",
                                    selected = historyState.filter.walletId == null,
                                    onClick = { onWalletFilterChange(null) },
                                    reducedMotion = reducedMotion,
                                )
                                wallets.forEach { item ->
                                    PitakaChip(
                                        label = item.wallet.name,
                                        selected = historyState.filter.walletId == item.wallet.id,
                                        onClick = {
                                            onWalletFilterChange(
                                                if (historyState.filter.walletId == item.wallet.id) null else item.wallet.id,
                                            )
                                        },
                                        reducedMotion = reducedMotion,
                                    )
                                }
                            }
                        }
                    }
                }

                val filteredEpochDay = historyState.filter.selectedEpochDay
                if (filteredEpochDay != null) {
                    val dayLabel = formatDayHeader(LocalDate.ofEpochDay(filteredEpochDay), today)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(start = 14.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Day: $dayLabel",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { onToggleDayFilter(filteredEpochDay) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = "Clear day filter" },
                        ) {
                            Text(
                                text = "Clear",
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.clearAndSetSemantics {},
                            )
                        }
                    }
                }

                if (historyState.filter.categoryId != null) {
                    val catName = remember(historyState.filter.categoryId, historyState.monthlySummary, expenseCategories) {
                        historyState.monthlySummary.expensesByCategory
                            .firstOrNull { it.categoryId == historyState.filter.categoryId }
                            ?.categoryName
                            ?: expenseCategories.firstOrNull { it.id == historyState.filter.categoryId }?.name
                            ?: "Selected category"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(start = 14.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Category: $catName",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { onToggleCategoryFilter(historyState.filter.categoryId) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = "Clear category filter" },
                        ) {
                            Text(
                                text = "Clear",
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.clearAndSetSemantics {},
                            )
                        }
                    }
                }
            }
        }

        if (historyState.entries.isEmpty()) {
            item(key = "history_empty_state", contentType = "empty") {
                if (historyState.filter.isActive) {
                    EmptyState(
                        title = "No matching entries",
                        body = "Try adjusting your search or active filters.",
                        actionLabel = "Clear filters",
                        onAction = onClearFilters,
                    )
                } else {
                    EmptyState(
                        title = "No entries in $monthTitle",
                        body = "Tap + below to record an expense, income, or transfer.",
                        actionLabel = if (onOpenQuickAdd != null) "Log entry" else null,
                        onAction = onOpenQuickAdd,
                    )
                }
            }
        } else {
            // Open RHYTHM 3 ledger list: date strip headers + keyed individual LazyColumn items for smooth recycling and swipe safety.
            dateGroups.forEach { group ->
                val date = group.date
                val dayEntries = group.entries
                val dayNet = group.dayNetCentavos
                val dayLabel = formatDayHeader(date, today)
                val countLabel = if (dayEntries.size == 1) "1 entry" else "${dayEntries.size} entries"

                item(key = "date_header_$date", contentType = "date_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (largeFont) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = dayLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .semantics { heading() },
                                    )
                                    Text(
                                        text = "${dayEntries.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.extraSmall)
                                            .background(extended.control)
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                            .semantics { contentDescription = countLabel },
                                    )
                                }
                                if (dayNet != 0L) {
                                    Text(
                                        text = Money.formatPhp(dayNet, showSign = true),
                                        style = PitakaAmountStyles.compact,
                                        color = if (dayNet > 0L) extended.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.extraSmall)
                                            .background(if (dayNet > 0L) extended.positiveContainer else extended.control)
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = dayLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .semantics { heading() },
                                    )
                                    Text(
                                        text = "${dayEntries.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.extraSmall)
                                            .background(extended.control)
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                            .semantics { contentDescription = countLabel },
                                    )
                                }
                                if (dayNet != 0L) {
                                    Text(
                                        text = Money.formatPhp(dayNet, showSign = true),
                                        style = PitakaAmountStyles.compact,
                                        color = if (dayNet > 0L) extended.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.extraSmall)
                                            .background(if (dayNet > 0L) extended.positiveContainer else extended.control)
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                        PitakaDivider()
                    }
                }

                itemsIndexed(
                    items = dayEntries,
                    key = { _, entry ->
                        when (entry) {
                            is HistoryEntry.Single -> "single_${entry.id}"
                            is HistoryEntry.Transfer -> "transfer_${entry.transferGroupId}"
                        }
                    },
                    contentType = { _, entry ->
                        when (entry) {
                            is HistoryEntry.Single -> "history_single"
                            is HistoryEntry.Transfer -> "history_transfer"
                        }
                    },
                ) { index, entry ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        when (entry) {
                            is HistoryEntry.Single -> SwipeableSingleHistoryRow(
                                entry = entry,
                                iconHint = entry.categoryId?.let { categoryIconsById[it] },
                                onClick = { editingSingleId = entry.id },
                                onDelete = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    scope.launch { onDeleteTransaction(entry.id) }
                                },
                            )

                            is HistoryEntry.Transfer -> TransferHistoryRow(
                                entry = entry,
                                onClick = { editingTransferGroupId = entry.transferGroupId },
                            )
                        }
                        if (index < dayEntries.lastIndex) {
                            PitakaDivider(startIndent = 54.dp)
                        }
                    }
                }
            }
        }
    }

    val singleToEdit = editingSingleId?.let { id ->
        historyState.entries.filterIsInstance<HistoryEntry.Single>().firstOrNull { it.id == id }
    }
    if (singleToEdit != null) {
        EditTransactionSheet(
            entry = singleToEdit,
            wallets = wallets,
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories,
            onDismiss = { editingSingleId = null },
            onSave = onUpdateTransaction,
            onUpdateReceipt = onUpdateTransactionReceipt,
            onDelete = onDeleteTransaction,
        )
    }

    val transferToEdit = editingTransferGroupId?.let { groupId ->
        historyState.entries.filterIsInstance<HistoryEntry.Transfer>().firstOrNull { it.transferGroupId == groupId }
    }
    if (transferToEdit != null) {
        EditTransferSheet(
            entry = transferToEdit,
            onDismiss = { editingTransferGroupId = null },
            onSave = onUpdateTransferGroup,
            onDelete = onDeleteTransferGroup,
        )
    }
}

@Composable
private fun MonthlySummaryHero(
    summary: MonthlySummary,
    dailySpend: List<DailySpendPoint>,
    selectedCategoryId: String?,
    selectedEpochDay: Long?,
    expanded: Boolean,
    dailySpendExpanded: Boolean,
    reducedMotion: Boolean,
    onToggleExpanded: () -> Unit,
    onToggleDailySpend: () -> Unit,
    onToggleCategory: (String) -> Unit,
    onToggleDay: (Long) -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val largeFont = LocalDensity.current.fontScale >= 1.35f

    val hero = extended.vaultHero
    val mintOnVault = hero.positiveAccent
    val coralOnVault = hero.negativeAccent
    val subtleRule = hero.onSurface.copy(alpha = 0.14f)
    val netColor = when {
        summary.netCentavos > 0L -> mintOnVault
        summary.netCentavos < 0L -> coralOnVault
        else -> hero.onSurface
    }
    val expenseText = if (summary.expenseCentavos > 0L) {
        Money.formatPhp(-summary.expenseCentavos)
    } else {
        Money.formatPhp(0L)
    }
    val totalFlow = (summary.incomeCentavos + summary.expenseCentavos).coerceAtLeast(1L)
    val incomeRatio = if (summary.incomeCentavos + summary.expenseCentavos > 0L) {
        (summary.incomeCentavos.toFloat() / totalFlow.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animatedIncomeRatioState = animateFloatAsState(
        targetValue = incomeRatio,
        animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo),
        label = "historyIncomeRatio",
    )
    val incomeSharePct = (incomeRatio * 100f).roundToInt()
    val hasDailyActivity = remember(dailySpend) {
        dailySpend.any { it.expenseCentavos > 0L || it.incomeCentavos > 0L }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = hero.surface,
            border = BorderStroke(1.dp, hero.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Month net",
                        style = MaterialTheme.typography.bodyMedium,
                        color = hero.onSurfaceMuted,
                    )
                    RollingPesoText(
                        text = Money.formatPhp(summary.netCentavos, showSign = true),
                        style = PitakaAmountStyles.hero,
                        color = netColor,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .semantics {
                                contentDescription = if (summary.incomeCentavos + summary.expenseCentavos > 0L) {
                                    "Monthly flow ratio: $incomeSharePct percent income"
                                } else {
                                    "No cashflow recorded yet"
                                }
                            }
                            .drawBehind {
                                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                                drawRoundRect(color = hero.track, cornerRadius = corner)
                                val fillW = size.width * animatedIncomeRatioState.value.coerceIn(0f, 1f)
                                if (fillW > 0.5f) {
                                    drawRoundRect(
                                        color = mintOnVault,
                                        size = Size(fillW, size.height),
                                        cornerRadius = corner,
                                    )
                                }
                            },
                    )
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
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LabelValueRow(
                            label = "Income",
                            value = Money.formatPhp(summary.incomeCentavos, showSign = true),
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
                            .height(IntrinsicSize.Min)
                            .background(hero.footerSurface),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Income",
                                style = MaterialTheme.typography.labelSmall,
                                color = hero.onSurfaceMuted,
                            )
                            Text(
                                text = Money.formatPhp(summary.incomeCentavos, showSign = true),
                                style = PitakaAmountStyles.row,
                                color = mintOnVault,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(subtleRule),
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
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

        if (summary.expensesByCategory.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SectionHeader(
                    title = "Spending by category",
                    actionLabel = if (expanded) "Hide" else "Show",
                    onActionClick = onToggleExpanded,
                )
                AnimatedVisibility(
                    visible = expanded,
                    enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(220, easing = PitakaMotion.EaseOutExpo)) + fadeIn(tween(160)),
                    exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(150)) + fadeOut(tween(110)),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CategoryDonutChart(
                            categories = summary.expensesByCategory,
                            totalExpenseCentavos = summary.expenseCentavos,
                            selectedCategoryId = selectedCategoryId,
                            onToggleCategory = onToggleCategory,
                            reducedMotion = reducedMotion,
                        )
                        CategorySpendBarList(
                            categories = summary.expensesByCategory,
                            totalExpenseCentavos = summary.expenseCentavos,
                            selectedCategoryId = selectedCategoryId,
                            reducedMotion = reducedMotion,
                            onToggleCategory = onToggleCategory,
                        )
                    }
                }
                PitakaDivider()
            }
        }

        if (hasDailyActivity) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SectionHeader(
                    title = "Daily spending",
                    actionLabel = if (dailySpendExpanded) "Hide" else "Show",
                    onActionClick = onToggleDailySpend,
                )
                AnimatedVisibility(
                    visible = dailySpendExpanded,
                    enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(220, easing = PitakaMotion.EaseOutExpo)) + fadeIn(tween(160)),
                    exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(150)) + fadeOut(tween(110)),
                ) {
                    DailySpendBarChart(
                        points = dailySpend,
                        selectedEpochDay = selectedEpochDay,
                        onToggleDay = onToggleDay,
                        reducedMotion = reducedMotion,
                    )
                }
                PitakaDivider()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableSingleHistoryRow(
    entry: HistoryEntry.Single,
    iconHint: String?,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val dismissState = rememberSwipeToDismissBoxState()

    if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
        LaunchedEffect(dismissState) {
            dismissState.reset()
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        onDismiss = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
            }
        },
        backgroundContent = {
            val isRevealed = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart ||
                dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.small)
                    .background(if (isRevealed) extended.negativeContainer else Color.Transparent)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (isRevealed) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = extended.negative,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Delete",
                            style = MaterialTheme.typography.labelLarge,
                            color = extended.negative,
                        )
                    }
                }
            }
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
        ) {
            SingleHistoryRow(
                entry = entry,
                iconHint = iconHint,
                onClick = onClick,
                onDelete = onDelete,
            )
        }
    }
}

@Composable
private fun SingleHistoryRow(
    entry: HistoryEntry.Single,
    iconHint: String?,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val title = when (entry.type) {
        TransactionType.EXPENSE -> entry.categoryName ?: "Expense"
        TransactionType.INCOME -> entry.categoryName ?: "Income"
        TransactionType.TRANSFER_OUT -> "Transfer out"
        TransactionType.TRANSFER_IN -> "Transfer in"
        TransactionType.DEBT_BORROWED -> "Borrowed utang"
        TransactionType.DEBT_LENT -> "Lent utang"
        TransactionType.DEBT_REPAYMENT_OUT -> "Utang paid"
        TransactionType.DEBT_REPAYMENT_IN -> "Utang collected"
        TransactionType.ADJUSTMENT_IN, TransactionType.ADJUSTMENT_OUT -> "Balance adjustment"
    }

    val signedAmount = when (entry.type) {
        TransactionType.INCOME,
        TransactionType.TRANSFER_IN,
        TransactionType.DEBT_BORROWED,
        TransactionType.DEBT_REPAYMENT_IN,
        TransactionType.ADJUSTMENT_IN -> entry.amountCentavos

        TransactionType.EXPENSE,
        TransactionType.TRANSFER_OUT,
        TransactionType.DEBT_LENT,
        TransactionType.DEBT_REPAYMENT_OUT,
        TransactionType.ADJUSTMENT_OUT -> -entry.amountCentavos
    }

    val amountColor = when (entry.type) {
        TransactionType.INCOME -> extended.positive
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val subtitle = if (entry.note.isNotBlank()) "${entry.walletName} · ${entry.note}" else entry.walletName

    PitakaListRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        modifier = Modifier.semantics {
            customActions = listOf(
                CustomAccessibilityAction(label = "Delete $title entry") {
                    onDelete()
                    true
                },
            )
        },
        leading = {
            CategoryIcon(
                categoryName = entry.categoryName ?: title,
                transactionType = entry.type,
                iconHint = iconHint,
                size = 40.dp,
            )
        },
        trailing = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!entry.receiptFileName.isNullOrBlank()) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = "Has receipt photo",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = Money.formatPhp(signedAmount, showSign = entry.type == TransactionType.INCOME),
                    style = PitakaAmountStyles.row,
                    color = amountColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    )
}

@Composable
private fun TransferHistoryRow(
    entry: HistoryEntry.Transfer,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 64.dp)
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryIcon(
                categoryName = null,
                transactionType = TransactionType.TRANSFER_OUT,
                size = 40.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Transfer · ${entry.fromWalletName} → ${entry.toWalletName}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry.note.isNotBlank()) {
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = Money.formatPhp(entry.amountCentavos),
                style = PitakaAmountStyles.row,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (entry.feeCentavos > 0L) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 54.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Transfer fee · ${entry.fromWalletName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = Money.formatPhp(-entry.feeCentavos),
                    style = PitakaAmountStyles.compact,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private val HistoryShortDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)
private val HistoryFullDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)

private fun formatDayHeader(date: LocalDate, today: LocalDate = LocalDate.now()): String {
    return when (date) {
        today -> "Today, ${date.format(HistoryShortDateFormatter)}"
        today.minusDays(1) -> "Yesterday, ${date.format(HistoryShortDateFormatter)}"
        else -> date.format(HistoryFullDateFormatter)
    }
}
