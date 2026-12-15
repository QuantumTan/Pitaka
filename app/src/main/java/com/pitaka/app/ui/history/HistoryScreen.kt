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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.HistoryTypeFilter
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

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
    onTypeFilterChange: (HistoryTypeFilter) -> Unit,
    onWalletFilterChange: (String?) -> Unit,
    onToggleCategoryFilter: (String) -> Unit,
    onClearFilters: () -> Unit,
    onUpdateTransaction: suspend (id: String, amountCentavos: Long, walletId: String, categoryId: String?, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onDeleteTransaction: suspend (id: String) -> Result<Unit>,
    onUpdateTransferGroup: suspend (groupId: String, amountCentavos: Long, feeCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onDeleteTransferGroup: suspend (groupId: String) -> Result<Unit>,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val monthTitle = "${historyState.selectedMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${historyState.selectedMonth.year}"

    var showCategoryBreakdown by rememberSaveable { mutableStateOf(true) }
    var editingSingle by remember { mutableStateOf<HistoryEntry.Single?>(null) }
    var editingTransfer by remember { mutableStateOf<HistoryEntry.Transfer?>(null) }

    val categoryIconsById = remember(expenseCategories, incomeCategories) {
        (expenseCategories + incomeCategories).associate { it.id to it.iconKey }
    }

    val zone = ZoneId.systemDefault()
    val groupedByDate = remember(historyState.entries) {
        historyState.entries.groupBy { entry ->
            Instant.ofEpochMilli(entry.occurredAtMillis).atZone(zone).toLocalDate()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
            start = ScreenPadding,
            end = ScreenPadding,
        ),
    ) {
        item(key = "history_header", contentType = "header") {
            ScreenTitle(title = "History")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onPreviousMonth) {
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
                    modifier = Modifier.weight(1f),
                ) { title ->
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onNextMonth) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Next month",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        item(key = "monthly_summary", contentType = "summary") {
            MonthlySummaryHero(
                summary = historyState.monthlySummary,
                selectedCategoryId = historyState.filter.categoryId,
                expanded = showCategoryBreakdown,
                reducedMotion = reducedMotion,
                onToggleExpanded = { showCategoryBreakdown = !showCategoryBreakdown },
                onToggleCategory = onToggleCategoryFilter,
            )
        }

        item(key = "history_search_and_filters", contentType = "filters") {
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
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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

                if (historyState.filter.categoryId != null) {
                    val catName = historyState.monthlySummary.expensesByCategory
                        .firstOrNull { it.categoryId == historyState.filter.categoryId }
                        ?.categoryName
                        ?: expenseCategories.firstOrNull { it.id == historyState.filter.categoryId }?.name
                        ?: "Selected category"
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
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = "Clear",
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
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
                        body = "Tap Add to log an expense, income, or transfer.",
                    )
                }
            }
        } else {
            groupedByDate.forEach { (date, dayEntries) ->
                item(key = "date_header_$date", contentType = "date_header") {
                    Text(
                        text = formatDayHeader(date),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 16.dp, bottom = 4.dp)
                            .semantics { heading() },
                    )
                }
                itemsIndexed(
                    items = dayEntries,
                    key = { _, entry -> entry.stableKey },
                    contentType = { _, entry -> if (entry is HistoryEntry.Transfer) "transfer" else "single" },
                ) { index, entry ->
                    when (entry) {
                        is HistoryEntry.Single -> SingleHistoryRow(
                            entry = entry,
                            iconHint = entry.categoryId?.let { categoryIconsById[it] },
                            onClick = { editingSingle = entry },
                        )

                        is HistoryEntry.Transfer -> TransferHistoryRow(
                            entry = entry,
                            onClick = { editingTransfer = entry },
                        )
                    }
                    if (index < dayEntries.lastIndex) {
                        PitakaDivider(startIndent = 54.dp)
                    }
                }
            }
        }
    }

    val singleToEdit = editingSingle
    if (singleToEdit != null) {
        EditTransactionSheet(
            entry = singleToEdit,
            wallets = wallets,
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories,
            onDismiss = { editingSingle = null },
            onSave = onUpdateTransaction,
            onDelete = onDeleteTransaction,
        )
    }

    val transferToEdit = editingTransfer
    if (transferToEdit != null) {
        EditTransferSheet(
            entry = transferToEdit,
            onDismiss = { editingTransfer = null },
            onSave = onUpdateTransferGroup,
            onDelete = onDeleteTransferGroup,
        )
    }
}

@Composable
private fun MonthlySummaryHero(
    summary: MonthlySummary,
    selectedCategoryId: String?,
    expanded: Boolean,
    reducedMotion: Boolean,
    onToggleExpanded: () -> Unit,
    onToggleCategory: (String) -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val largeFont = LocalDensity.current.fontScale >= 1.35f

    val netColor = when {
        summary.netCentavos > 0L -> extended.positive
        summary.netCentavos < 0L -> extended.negative
        else -> MaterialTheme.colorScheme.onBackground
    }
    val expenseText = if (summary.expenseCentavos > 0L) {
        Money.formatPhp(-summary.expenseCentavos)
    } else {
        Money.formatPhp(0L)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Month net",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RollingPesoText(
                text = Money.formatPhp(summary.netCentavos, showSign = true),
                style = PitakaAmountStyles.hero,
                color = netColor,
                reducedMotion = reducedMotion,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (largeFont) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(extended.fill)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LabelValueRow(
                    label = "Income",
                    value = Money.formatPhp(summary.incomeCentavos, showSign = true),
                    valueColor = extended.positive,
                )
                LabelValueRow(
                    label = "Expenses",
                    value = expenseText,
                    valueColor = MaterialTheme.colorScheme.onSurface,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(extended.fill)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Income",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Money.formatPhp(summary.incomeCentavos, showSign = true),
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

        if (summary.expensesByCategory.isNotEmpty()) {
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

@Composable
private fun CategorySpendBarList(
    categories: List<CategorySpend>,
    totalExpenseCentavos: Long,
    selectedCategoryId: String?,
    reducedMotion: Boolean,
    onToggleCategory: (String) -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val maxCategory = categories.maxOfOrNull { it.totalCentavos } ?: 1L

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        categories.forEach { item ->
            val pctOfTotal = if (totalExpenseCentavos > 0L) {
                ((item.totalCentavos.toDouble() / totalExpenseCentavos.toDouble()) * 100.0).roundToInt()
            } else {
                0
            }
            val barTarget = (item.totalCentavos.toFloat() / maxCategory.toFloat()).coerceIn(0.05f, 1f)
            val animatedBar by animateFloatAsState(
                targetValue = barTarget,
                animationSpec = if (reducedMotion) snap() else tween(320, easing = PitakaMotion.EaseOutExpo),
                label = "catBar_${item.categoryId}",
            )
            val isSelected = selectedCategoryId == item.categoryId
            val barHue = extended.categoryToneFor(item.categoryName).content
            val rowBg = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
            val textColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            val trackColor = if (isSelected) MaterialTheme.colorScheme.surface else extended.control

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(rowBg)
                    .clickable(role = Role.Button) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleCategory(item.categoryId)
                    }
                    .semantics(mergeDescendants = true) {
                        selected = isSelected
                        contentDescription = "${item.categoryName}: ${Money.formatPhp(item.totalCentavos)}, $pctOfTotal percent of monthly expenses"
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(barHue),
                        )
                        Text(
                            text = item.categoryName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "${Money.formatPhp(item.totalCentavos)} · $pctOfTotal%",
                        style = PitakaAmountStyles.row,
                        color = textColor,
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(trackColor),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedBar)
                            .fillMaxHeight()
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(barHue),
                    )
                }
            }
        }
    }
}

@Composable
private fun SingleHistoryRow(
    entry: HistoryEntry.Single,
    iconHint: String?,
    onClick: () -> Unit,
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
        leading = {
            CategoryIcon(
                categoryName = entry.categoryName ?: title,
                transactionType = entry.type,
                iconHint = iconHint,
                size = 40.dp,
            )
        },
        trailing = {
            Text(
                text = Money.formatPhp(signedAmount, showSign = entry.type == TransactionType.INCOME),
                style = PitakaAmountStyles.row,
                color = amountColor,
                maxLines = 1,
            )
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
                    text = "Transfer · ${entry.fromWalletName} -> ${entry.toWalletName}",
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
                )
            }
        }
    }
}


private fun formatDayHeader(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "Today, ${date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))}"
        today.minusDays(1) -> "Yesterday, ${date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))}"
        else -> date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US))
    }
}
