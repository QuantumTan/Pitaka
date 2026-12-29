package com.pitaka.app.ui.history

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Inventory2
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
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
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
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryTypeFilter
import com.pitaka.app.domain.model.LedgerPeriodMode
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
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
    onLabelFilterChange: (String?) -> Unit = {},
    onPeriodModeChange: (LedgerPeriodMode) -> Unit = {},
    onClearFilters: () -> Unit,
    onUpdateTransaction: suspend (id: String, amountCentavos: Long, walletId: String, categoryId: String?, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onUpdateTransactionReceipt: suspend (id: String, receiptFileName: String?) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onArchiveTransaction: (suspend (id: String) -> Result<Unit>)? = null,
    onDeleteTransaction: suspend (id: String) -> Result<Unit>,
    onUpdateTransferGroup: suspend (groupId: String, amountCentavos: Long, feeCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onArchiveTransferGroup: (suspend (groupId: String) -> Result<Unit>)? = null,
    onDeleteTransferGroup: suspend (groupId: String) -> Result<Unit>,
    onOpenArchivedEntries: (() -> Unit)? = null,
    onOpenInsights: () -> Unit = {},
    onOpenQuickAdd: (() -> Unit)? = null,
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
    isActive: Boolean = true,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val today = remember(todayEpochDay) { LocalDate.ofEpochDay(todayEpochDay) }
    val monthTitle = remember(historyState.selectedMonth) {
        "${historyState.selectedMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${historyState.selectedMonth.year}"
    }

    BackHandler(enabled = isActive && historyState.filter.isActive) {
        onClearFilters()
    }

    var showExtraFilters by rememberSaveable { mutableStateOf(false) }
    var editingSingleId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingTransferGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var removingSingleId by rememberSaveable { mutableStateOf<String?>(null) }
    var removingTransferGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteError by remember { mutableStateOf<String?>(null) }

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
                title = "Ledger",
                actions = {
                    if (onOpenArchivedEntries != null) {
                        val archivedCount = historyState.archivedCount
                        val archiveDesc = if (archivedCount > 0) {
                            "Archived entries, $archivedCount archived"
                        } else {
                            "Archived entries"
                        }
                        IconButton(onClick = onOpenArchivedEntries) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Inventory2,
                                    contentDescription = archiveDesc,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                                if (archivedCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(start = 12.dp)
                                            .widthIn(min = 16.dp)
                                            .heightIn(min = 16.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .padding(horizontal = 4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = if (archivedCount > 99) "99+" else archivedCount.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    IconButton(onClick = onOpenInsights) {
                        Icon(
                            imageVector = Icons.Outlined.BarChart,
                            contentDescription = "Open stats",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (historyState.filter.searchAllMonths) {
                if (largeFont) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "All recorded months",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        TextButton(
                            onClick = { onSearchAllMonthsChange(false) },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(text = "Back to $monthTitle")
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
                        Text(
                            text = "All recorded months",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { onSearchAllMonthsChange(false) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(text = "Back to $monthTitle")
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
                PitakaLoadingState("Loading ledger…")
            }
            return@LazyColumn
        }

        if (!historyState.filter.searchAllMonths) {
            item(key = "monthly_summary", contentType = "summary") {
                LedgerSummaryStrip(
                    summary = historyState.monthlySummary,
                    largeFont = largeFont,
                    onOpenStats = onOpenInsights,
                )
            }
        }

        item(key = "history_search_and_filters", contentType = "filters") {
            val extraFilterCount = (if (historyState.filter.searchAllMonths) 1 else 0) +
                (if (historyState.filter.walletId != null) 1 else 0) +
                (if (historyState.filter.labelId != null) 1 else 0) +
                (if (historyState.filter.periodMode != LedgerPeriodMode.FULL_MONTH) 1 else 0)
            val extraFiltersVisible = showExtraFilters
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
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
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
                            LedgerPeriodMode.entries.forEach { mode ->
                                PitakaChip(
                                    label = mode.label,
                                    selected = !historyState.filter.searchAllMonths && historyState.filter.periodMode == mode,
                                    onClick = {
                                        onSearchAllMonthsChange(false)
                                        onPeriodModeChange(mode)
                                    },
                                    reducedMotion = reducedMotion,
                                )
                            }
                            PitakaChip(
                                label = "All months",
                                selected = historyState.filter.searchAllMonths,
                                onClick = { onSearchAllMonthsChange(true) },
                                reducedMotion = reducedMotion,
                            )
                        }

                        if (historyState.labels.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PitakaChip(
                                    label = "All labels",
                                    selected = historyState.filter.labelId == null,
                                    onClick = { onLabelFilterChange(null) },
                                    reducedMotion = reducedMotion,
                                )
                                historyState.labels.forEach { labelItem ->
                                    PitakaChip(
                                        label = "#${labelItem.label.name}",
                                        selected = historyState.filter.labelId == labelItem.label.id,
                                        onClick = { onLabelFilterChange(labelItem.label.id) },
                                        reducedMotion = reducedMotion,
                                    )
                                }
                            }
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

                if (historyState.filter.isActive) {
                    val matchCount = historyState.entries.size
                    val matchLabel = if (matchCount == 1) "1 entry" else "$matchCount entries"
                    val filteredEpochDay = historyState.filter.selectedEpochDay
                    val filteredCategoryId = historyState.filter.categoryId
                    val filteredWalletId = historyState.filter.walletId
                    val filteredLabelId = historyState.filter.labelId
                    val activeChips = buildList<Triple<String, String, () -> Unit>> {
                        if (historyState.filter.searchAllMonths) {
                            add(Triple("All months", "Remove all months filter") { onSearchAllMonthsChange(false) })
                        }
                        if (!historyState.filter.searchAllMonths && historyState.filter.periodMode != LedgerPeriodMode.FULL_MONTH) {
                            add(
                                Triple(
                                    "Kinsenas: ${historyState.filter.periodMode.label}",
                                    "Clear kinsenas filter",
                                ) { onPeriodModeChange(LedgerPeriodMode.FULL_MONTH) },
                            )
                        }
                        if (filteredLabelId != null) {
                            val labelName = historyState.labels.firstOrNull { it.label.id == filteredLabelId }?.label?.name ?: "label"
                            add(Triple("#$labelName", "Clear label filter") { onLabelFilterChange(null) })
                        }
                        if (filteredEpochDay != null) {
                            val dayLabel = formatDayHeader(LocalDate.ofEpochDay(filteredEpochDay), today)
                            add(Triple("Day: $dayLabel", "Clear day filter") { onToggleDayFilter(filteredEpochDay) })
                        }
                        if (filteredCategoryId != null) {
                            val catName = historyState.monthlySummary.expensesByCategory
                                .firstOrNull { it.categoryId == filteredCategoryId }
                                ?.categoryName
                                ?: expenseCategories.firstOrNull { it.id == filteredCategoryId }?.name
                                ?: incomeCategories.firstOrNull { it.id == filteredCategoryId }?.name
                                ?: "Category"
                            add(Triple("Category: $catName", "Clear category filter") { onToggleCategoryFilter(filteredCategoryId) })
                        }
                        if (filteredWalletId != null) {
                            val walletName = wallets.firstOrNull { it.wallet.id == filteredWalletId }?.wallet?.name ?: "Wallet"
                            add(Triple("Wallet: $walletName", "Clear wallet filter") { onWalletFilterChange(null) })
                        }
                        if (historyState.filter.type != HistoryTypeFilter.ALL) {
                            add(Triple(historyState.filter.type.label, "Clear type filter") { onTypeFilterChange(HistoryTypeFilter.ALL) })
                        }
                        if (historyState.filter.query.isNotBlank()) {
                            add(Triple("\"${historyState.filter.query.trim()}\"", "Clear search query") { onQueryChange("") })
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = matchLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                            if (historyState.entries.isNotEmpty()) {
                                TextButton(
                                    onClick = onClearFilters,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Clear filters")
                                }
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            activeChips.forEach { (chipLabel, removeDesc, onRemove) ->
                                ActiveFilterChip(
                                    label = chipLabel,
                                    removeDescription = removeDesc,
                                    onRemove = onRemove,
                                )
                            }
                        }
                    }
                }

                deleteError?.let { err ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = extended.negativeContainer,
                        border = BorderStroke(1.dp, extended.negative.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.negative,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { deleteError = null },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Dismiss", color = extended.negative)
                            }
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
                        icon = Icons.Rounded.Search,
                    )
                } else {
                    EmptyState(
                        title = "No entries in $monthTitle",
                        body = "Tap + below to record an expense, income, or transfer.",
                        actionLabel = if (onOpenQuickAdd != null) "Log entry" else null,
                        onAction = onOpenQuickAdd,
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    )
                }
            }
        } else {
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
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = dayLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.semantics { heading() },
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = countLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (dayNet != 0L) {
                                        Text(
                                            text = Money.formatPhp(dayNet, showSign = true),
                                            style = PitakaAmountStyles.compact,
                                            color = if (dayNet > 0L) extended.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = dayLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .semantics { heading() },
                                    )
                                    Text(
                                        text = countLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                if (dayNet != 0L) {
                                    Text(
                                        text = Money.formatPhp(dayNet, showSign = true),
                                        style = PitakaAmountStyles.compact,
                                        color = if (dayNet > 0L) extended.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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
                            is HistoryEntry.Single -> {
                                val canArchiveRow = onArchiveTransaction != null && isSingleEntryArchivable(entry)
                                SwipeableSingleHistoryRow(
                                    entry = entry,
                                    iconHint = entry.categoryId?.let { categoryIconsById[it] },
                                    showArchiveChoiceOnSwipe = onArchiveTransaction != null,
                                    canArchive = canArchiveRow,
                                    onClick = { editingSingleId = entry.id },
                                    onArchive = if (canArchiveRow) {
                                        {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            deleteError = null
                                            scope.launch {
                                                onArchiveTransaction.invoke(entry.id).onFailure { err ->
                                                    deleteError = err.message ?: "Could not archive entry."
                                                }
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    onDelete = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        deleteError = null
                                        scope.launch {
                                            onDeleteTransaction(entry.id).onFailure { err ->
                                                deleteError = err.message ?: "Could not delete entry."
                                            }
                                        }
                                    },
                                    onSwipeAction = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        deleteError = null
                                        if (onArchiveTransaction != null) {
                                            removingSingleId = entry.id
                                            Result.success(Unit)
                                        } else {
                                            onDeleteTransaction(entry.id).onFailure { err ->
                                                deleteError = err.message ?: "Could not delete entry."
                                            }
                                        }
                                    },
                                )
                            }

                            is HistoryEntry.Transfer -> {
                                if (onArchiveTransferGroup != null) {
                                    SwipeableTransferHistoryRow(
                                        entry = entry,
                                        onClick = { editingTransferGroupId = entry.transferGroupId },
                                        onArchive = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            deleteError = null
                                            scope.launch {
                                                onArchiveTransferGroup.invoke(entry.transferGroupId).onFailure { err ->
                                                    deleteError = err.message ?: "Could not archive transfer."
                                                }
                                            }
                                        },
                                        onDelete = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            deleteError = null
                                            scope.launch {
                                                onDeleteTransferGroup(entry.transferGroupId).onFailure { err ->
                                                    deleteError = err.message ?: "Could not delete transfer."
                                                }
                                            }
                                        },
                                        onSwipeChoose = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            deleteError = null
                                            removingTransferGroupId = entry.transferGroupId
                                        },
                                    )
                                } else {
                                    TransferHistoryRow(
                                        entry = entry,
                                        onClick = { editingTransferGroupId = entry.transferGroupId },
                                    )
                                }
                            }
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
            onArchive = onArchiveTransaction,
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
            onArchive = onArchiveTransferGroup,
            onDelete = onDeleteTransferGroup,
        )
    }

    val singleToRemove = removingSingleId?.let { id ->
        historyState.entries.filterIsInstance<HistoryEntry.Single>().firstOrNull { it.id == id }
    }
    if (singleToRemove != null && onArchiveTransaction != null) {
        val entryTitle = singleEntryDisplayTitle(singleToRemove)
        val canArchive = isSingleEntryArchivable(singleToRemove)
        val nonArchivableReason = when {
            singleToRemove.billOccurrenceId != null ->
                "Paid bill entries cannot be archived. Delete it to reopen the bill."
            singleToRemove.debtPaymentId != null ||
                singleToRemove.type == TransactionType.DEBT_LENT ||
                singleToRemove.type == TransactionType.DEBT_BORROWED ->
                "Entries linked to Bills & Utang cannot be archived. Delete it to update the linked record."
            else ->
                "Part of a wallet transfer. Manage it from the transfer entry."
        }
        EntryRemoveChoiceSheet(
            title = "Remove entry?",
            summary = "$entryTitle, ${Money.formatPhp(singleToRemove.amountCentavos)}, ${singleToRemove.walletName}",
            canArchive = canArchive,
            nonArchivableReason = nonArchivableReason,
            onDismiss = { removingSingleId = null },
            onArchive = {
                val id = singleToRemove.id
                removingSingleId = null
                deleteError = null
                scope.launch {
                    onArchiveTransaction.invoke(id).onFailure { err ->
                        deleteError = err.message ?: "Could not archive entry."
                    }
                }
            },
            onDelete = {
                val id = singleToRemove.id
                removingSingleId = null
                deleteError = null
                scope.launch {
                    onDeleteTransaction(id).onFailure { err ->
                        deleteError = err.message ?: "Could not delete entry."
                    }
                }
            },
        )
    }

    val transferToRemove = removingTransferGroupId?.let { groupId ->
        historyState.entries.filterIsInstance<HistoryEntry.Transfer>().firstOrNull { it.transferGroupId == groupId }
    }
    if (transferToRemove != null && onArchiveTransferGroup != null) {
        EntryRemoveChoiceSheet(
            title = "Remove transfer?",
            summary = "From ${transferToRemove.fromWalletName} to ${transferToRemove.toWalletName}, ${Money.formatPhp(transferToRemove.amountCentavos)}",
            canArchive = true,
            archiveLabel = "Archive transfer",
            deleteLabel = "Delete transfer",
            onDismiss = { removingTransferGroupId = null },
            onArchive = {
                val groupId = transferToRemove.transferGroupId
                removingTransferGroupId = null
                deleteError = null
                scope.launch {
                    onArchiveTransferGroup.invoke(groupId).onFailure { err ->
                        deleteError = err.message ?: "Could not archive transfer."
                    }
                }
            },
            onDelete = {
                val groupId = transferToRemove.transferGroupId
                removingTransferGroupId = null
                deleteError = null
                scope.launch {
                    onDeleteTransferGroup(groupId).onFailure { err ->
                        deleteError = err.message ?: "Could not delete transfer."
                    }
                }
            },
        )
    }
}

@Composable
private fun ActiveFilterChip(
    label: String,
    removeDescription: String,
    onRemove: () -> Unit,
) {
    Surface(
        onClick = onRemove,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$label, $removeDescription"
            },
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun LedgerSummaryStrip(
    summary: MonthlySummary,
    largeFont: Boolean,
    onOpenStats: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val expenseText = if (summary.expenseCentavos > 0L) {
        Money.formatPhp(-summary.expenseCentavos)
    } else {
        Money.formatPhp(0L)
    }
    val netColor = when {
        summary.netCentavos > 0L -> extended.positive
        summary.netCentavos < 0L -> extended.negative
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = extended.fill,
        border = BorderStroke(1.dp, extended.divider),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (largeFont) {
                LabelValueRow(
                    label = "Month net",
                    value = Money.formatPhp(summary.netCentavos, showSign = true),
                    valueColor = netColor,
                )
                LabelValueRow(
                    label = "Income",
                    value = Money.formatPhp(summary.incomeCentavos, showSign = true),
                    valueColor = extended.positive,
                )
                LabelValueRow(
                    label = "Expenses",
                    value = expenseText,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {},
                    ) {
                        Text(
                            text = "In",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = Money.formatPhp(summary.incomeCentavos, showSign = true),
                            style = PitakaAmountStyles.compact,
                            color = extended.positive,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {},
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Out",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = expenseText,
                            style = PitakaAmountStyles.compact,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {},
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            text = "Net",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = Money.formatPhp(summary.netCentavos, showSign = true),
                            style = PitakaAmountStyles.compact,
                            color = netColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            TextButton(
                onClick = onOpenStats,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("View in Stats")
            }
        }
    }
}

private fun isSingleEntryArchivable(entry: HistoryEntry.Single): Boolean {
    return entry.transferGroupId == null &&
        entry.billOccurrenceId == null &&
        entry.debtPaymentId == null &&
        entry.type != TransactionType.DEBT_LENT &&
        entry.type != TransactionType.DEBT_BORROWED
}

internal fun singleEntryDisplayTitle(entry: HistoryEntry.Single): String = when (entry.type) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableSingleHistoryRow(
    entry: HistoryEntry.Single,
    iconHint: String?,
    showArchiveChoiceOnSwipe: Boolean,
    canArchive: Boolean,
    onClick: () -> Unit,
    onArchive: (() -> Unit)?,
    onDelete: () -> Unit,
    onSwipeAction: suspend () -> Result<Unit>,
) {
    val extended = PitakaThemeDefaults.colors
    val density = LocalDensity.current
    val dismissState = remember(entry.id, density) {
        SwipeToDismissBoxState(
            initialValue = SwipeToDismissBoxValue.Settled,
            positionalThreshold = { totalDistance ->
                maxOf(totalDistance * 0.35f, with(density) { 112.dp.toPx() })
            },
        )
    }
    val currentOnSwipeAction by rememberUpdatedState(onSwipeAction)

    LaunchedEffect(dismissState, dismissState.settledValue) {
        when (dismissState.settledValue) {
            SwipeToDismissBoxValue.EndToStart -> {
                currentOnSwipeAction()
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
            val isRevealed = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart ||
                dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
            val showNeutralChoice = showArchiveChoiceOnSwipe && canArchive
            val bgColor = when {
                !isRevealed -> Color.Transparent
                showNeutralChoice -> extended.control
                else -> extended.negativeContainer
            }
            val fgColor = if (showNeutralChoice) MaterialTheme.colorScheme.onSurface else extended.negative
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.small)
                    .background(bgColor)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (isRevealed) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (showNeutralChoice) Icons.Outlined.Inventory2 else Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (showNeutralChoice) "Archive or delete" else "Delete",
                            style = MaterialTheme.typography.labelLarge,
                            color = fgColor,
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
                onArchive = onArchive,
                onDelete = onDelete,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableTransferHistoryRow(
    entry: HistoryEntry.Transfer,
    onClick: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    onSwipeChoose: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val density = LocalDensity.current
    val dismissState = remember(entry.transferGroupId, density) {
        SwipeToDismissBoxState(
            initialValue = SwipeToDismissBoxValue.Settled,
            positionalThreshold = { totalDistance ->
                maxOf(totalDistance * 0.35f, with(density) { 112.dp.toPx() })
            },
        )
    }
    val currentOnSwipeChoose by rememberUpdatedState(onSwipeChoose)

    LaunchedEffect(dismissState, dismissState.settledValue) {
        when (dismissState.settledValue) {
            SwipeToDismissBoxValue.EndToStart -> {
                currentOnSwipeChoose()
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
            val isRevealed = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart ||
                dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.small)
                    .background(if (isRevealed) extended.control else Color.Transparent)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (isRevealed) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Archive or delete",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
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
            TransferHistoryRow(
                entry = entry,
                onClick = onClick,
                onArchive = onArchive,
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
    onArchive: (() -> Unit)? = null,
    onDelete: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val title = singleEntryDisplayTitle(entry)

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

    val tagsSuffix = if (entry.labels.isNotEmpty()) {
        entry.labels.joinToString(" ") { "#${it.name}" }
    } else ""
    val subtitle = listOfNotNull(
        entry.walletName,
        entry.note.takeIf { it.isNotBlank() },
        tagsSuffix.takeIf { it.isNotBlank() },
    ).joinToString(", ")

    PitakaListRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        modifier = Modifier.semantics {
            customActions = buildList {
                if (onArchive != null) {
                    add(
                        CustomAccessibilityAction(label = "Archive $title entry") {
                            onArchive()
                            true
                        },
                    )
                }
                add(
                    CustomAccessibilityAction(label = "Delete $title entry") {
                        onDelete()
                        true
                    },
                )
            }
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
    onArchive: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val transferSpoken = buildString {
        append("Transfer from ${entry.fromWalletName} to ${entry.toWalletName}, ${Money.formatPhp(entry.amountCentavos)}")
        if (entry.feeCentavos > 0L) {
            append(", transfer fee ${Money.formatPhp(entry.feeCentavos)} from ${entry.fromWalletName}")
        }
        if (entry.note.isNotBlank()) {
            append(", ${entry.note}")
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Edit transfer", onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = transferSpoken
                val actions = buildList {
                    if (onArchive != null) {
                        add(
                            CustomAccessibilityAction(label = "Archive transfer") {
                                onArchive()
                                true
                            },
                        )
                    }
                    if (onDelete != null) {
                        add(
                            CustomAccessibilityAction(label = "Delete transfer") {
                                onDelete()
                                true
                            },
                        )
                    }
                }
                if (actions.isNotEmpty()) {
                    customActions = actions
                }
            }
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
                    text = "From ${entry.fromWalletName} to ${entry.toWalletName}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (entry.note.isNotBlank()) "Transfer, ${entry.note}" else "Transfer",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (largeFont) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = Money.formatPhp(entry.amountCentavos),
                        style = PitakaAmountStyles.row,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!largeFont) {
                Text(
                    text = Money.formatPhp(entry.amountCentavos),
                    style = PitakaAmountStyles.row,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (entry.feeCentavos > 0L) {
            if (largeFont) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 54.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Transfer fee (${entry.fromWalletName})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Money.formatPhp(-entry.feeCentavos),
                        style = PitakaAmountStyles.compact,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 54.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Transfer fee (${entry.fromWalletName})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
}

private val HistoryShortDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)
private val HistoryFullDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)

internal fun formatDayHeader(date: LocalDate, today: LocalDate = LocalDate.now()): String {
    return when (date) {
        today -> "Today, ${date.format(HistoryShortDateFormatter)}"
        today.minusDays(1) -> "Yesterday, ${date.format(HistoryShortDateFormatter)}"
        else -> date.format(HistoryFullDateFormatter)
    }
}
