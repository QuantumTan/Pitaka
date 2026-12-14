package com.pitaka.app.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.model.TransactionType
import com.pitaka.app.domain.CategorySpend
import com.pitaka.app.domain.HistoryEntry
import com.pitaka.app.domain.HistoryTypeFilter
import com.pitaka.app.domain.Money
import com.pitaka.app.domain.MonthlySummary
import com.pitaka.app.domain.WalletWithBalance
import com.pitaka.app.ui.HistoryUiState
import com.pitaka.app.ui.components.ResiboDashedDivider
import com.pitaka.app.ui.components.ResiboDottedLeaderRow
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaLedgerMonoFamily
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
    expenseCategories: List<CategoryEntity>,
    incomeCategories: List<CategoryEntity>,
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
    val monthTitle = "${historyState.selectedMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${historyState.selectedMonth.year}"

    var showCategoryBreakdown by rememberSaveable { mutableStateOf(true) }
    var editingSingle by remember { mutableStateOf<HistoryEntry.Single?>(null) }
    var editingTransfer by remember { mutableStateOf<HistoryEntry.Transfer?>(null) }

    val zone = ZoneId.systemDefault()
    val groupedByDate = remember(historyState.entries) {
        historyState.entries.groupBy { entry ->
            Instant.ofEpochMilli(entry.occurredAtMillis).atZone(zone).toLocalDate()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp,
            start = 20.dp,
            end = 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "history_month_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "History",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPreviousMonth,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = "Previous month",
                        )
                    }
                    Text(
                        text = monthTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    IconButton(
                        onClick = onNextMonth,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Next month",
                        )
                    }
                }
            }
        }

        item(key = "monthly_summary_card") {
            MonthlySummaryBlock(
                monthTitle = monthTitle,
                summary = historyState.monthlySummary,
                selectedCategoryId = historyState.filter.categoryId,
                expanded = showCategoryBreakdown,
                onToggleExpanded = { showCategoryBreakdown = !showCategoryBreakdown },
                onToggleCategory = onToggleCategoryFilter,
            )
        }

        item(key = "history_search_and_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = historyState.filter.query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                        )
                    },
                    trailingIcon = if (historyState.filter.query.isNotEmpty()) {
                        {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear search",
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Type filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HistoryTypeFilter.entries.forEach { typeOption ->
                        FilterChip(
                            selected = historyState.filter.type == typeOption,
                            onClick = { onTypeFilterChange(typeOption) },
                            label = { Text(typeOption.label) },
                        )
                    }
                }

                // Wallet filter chips + optional Clear chip
                if (wallets.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = historyState.filter.walletId == null,
                            onClick = { onWalletFilterChange(null) },
                            label = { Text("All wallets") },
                        )
                        wallets.forEach { item ->
                            FilterChip(
                                selected = historyState.filter.walletId == item.wallet.id,
                                onClick = {
                                    onWalletFilterChange(
                                        if (historyState.filter.walletId == item.wallet.id) null else item.wallet.id,
                                    )
                                },
                                label = { Text(item.wallet.name) },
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
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Filtered by category: $catName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        TextButton(
                            onClick = { onToggleCategoryFilter(historyState.filter.categoryId) },
                            modifier = Modifier.sizeIn(minHeight = 48.dp),
                        ) {
                            Text("Clear")
                        }
                    }
                }
            }
        }

        if (historyState.entries.isEmpty()) {
            item(key = "history_empty_state") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.hairlineRule),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (historyState.filter.isActive) {
                            Text(
                                text = "No matching entries",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            OutlinedButton(
                                onClick = onClearFilters,
                                modifier = Modifier.sizeIn(minHeight = 48.dp),
                            ) {
                                Text("Clear filters")
                            }
                        } else {
                            Text(
                                text = "No entries in $monthTitle",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else {
            groupedByDate.forEach { (date, dayEntries) ->
                item(key = "date_header_$date") {
                    Text(
                        text = formatDayHeader(date),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = PitakaLedgerMonoFamily,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                items(
                    items = dayEntries,
                    key = { it.stableKey },
                ) { entry ->
                    when (entry) {
                        is HistoryEntry.Single -> SingleHistoryRow(
                            entry = entry,
                            onClick = { editingSingle = entry },
                        )

                        is HistoryEntry.Transfer -> TransferHistoryRow(
                            entry = entry,
                            onClick = { editingTransfer = entry },
                        )
                    }
                    ResiboDashedDivider(color = extended.hairlineRule)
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
private fun MonthlySummaryBlock(
    monthTitle: String,
    summary: MonthlySummary,
    selectedCategoryId: String?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onToggleCategory: (String) -> Unit,
) {
    val extended = PitakaThemeDefaults.colors

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.hairlineRule),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "MONTHLY SUMMARY · ${monthTitle.uppercase(Locale.US)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = PitakaLedgerMonoFamily,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (summary.expensesByCategory.isNotEmpty()) {
                    TextButton(
                        onClick = onToggleExpanded,
                        modifier = Modifier.sizeIn(minHeight = 48.dp),
                    ) {
                        Text(if (expanded) "Hide bars" else "Show bars")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("In", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = Money.formatPhp(summary.incomeCentavos, showSign = true),
                        style = PitakaAmountStyles.row,
                        color = extended.savingsAccent,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text("Out", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = if (summary.expenseCentavos > 0L) Money.formatPhp(-summary.expenseCentavos) else Money.formatPhp(0L),
                        style = PitakaAmountStyles.row,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text("Net", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = Money.formatPhp(summary.netCentavos, showSign = true),
                        style = PitakaAmountStyles.row,
                        color = if (summary.netCentavos >= 0L) extended.savingsAccent else extended.overdueAlert,
                    )
                }
            }

            if (expanded && summary.expensesByCategory.isNotEmpty()) {
                HorizontalDivider(color = extended.hairlineRule)
                CategorySpendBarList(
                    categories = summary.expensesByCategory,
                    totalExpenseCentavos = summary.expenseCentavos,
                    selectedCategoryId = selectedCategoryId,
                    onToggleCategory = onToggleCategory,
                )
            }
        }
    }
}

@Composable
private fun CategorySpendBarList(
    categories: List<CategorySpend>,
    totalExpenseCentavos: Long,
    selectedCategoryId: String?,
    onToggleCategory: (String) -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val maxCategory = categories.maxOfOrNull { it.totalCentavos } ?: 1L

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        categories.forEach { item ->
            val pctOfTotal = if (totalExpenseCentavos > 0L) {
                ((item.totalCentavos.toDouble() / totalExpenseCentavos.toDouble()) * 100.0).roundToInt()
            } else {
                0
            }
            val barFraction = (item.totalCentavos.toFloat() / maxCategory.toFloat()).coerceIn(0.05f, 1f)
            val isSelected = selectedCategoryId == item.categoryId

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surface,
                    )
                    .clickable(role = Role.Button) { onToggleCategory(item.categoryId) }
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${item.categoryName}: ${Money.formatPhp(item.totalCentavos)}, $pctOfTotal percent of monthly expenses"
                    }
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.categoryName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${Money.formatPhp(item.totalCentavos)} · $pctOfTotal%",
                        style = PitakaAmountStyles.row,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(extended.hairlineRule.copy(alpha = 0.5f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(barFraction)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (isSelected) extended.savingsAccent
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SingleHistoryRow(
    entry: HistoryEntry.Single,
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
        TransactionType.INCOME -> extended.savingsAccent
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onBackground
        else -> extended.neutralTransfer
    }

    val subtitle = if (entry.note.isNotBlank()) "${entry.walletName} · ${entry.note}" else entry.walletName

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = Money.formatPhp(signedAmount, showSign = entry.type == TransactionType.INCOME),
            style = PitakaAmountStyles.row,
            color = amountColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun TransferHistoryRow(
    entry: HistoryEntry.Transfer,
    onClick: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Transfer · ${entry.fromWalletName} -> ${entry.toWalletName}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry.note.isNotBlank()) {
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = Money.formatPhp(entry.amountCentavos),
                style = PitakaAmountStyles.row,
                color = extended.neutralTransfer,
                maxLines = 1,
            )
        }
        if (entry.feeCentavos > 0L) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Transfer fee · ${entry.fromWalletName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = Money.formatPhp(-entry.feeCentavos),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = PitakaLedgerMonoFamily),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditTransactionSheet(
    entry: HistoryEntry.Single,
    wallets: List<WalletWithBalance>,
    expenseCategories: List<CategoryEntity>,
    incomeCategories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: suspend (id: String, amountCentavos: Long, walletId: String, categoryId: String?, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onDelete: suspend (id: String) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val isLinked = entry.transferGroupId != null || entry.debtPaymentId != null
    val categories = when (entry.type) {
        TransactionType.EXPENSE -> expenseCategories
        TransactionType.INCOME -> incomeCategories
        else -> emptyList()
    }

    var amountInput by rememberSaveable(entry.id) { mutableStateOf(formatCentavosForEdit(entry.amountCentavos)) }
    var selectedWalletId by rememberSaveable(entry.id) { mutableStateOf(entry.walletId) }
    var selectedCategoryId by rememberSaveable(entry.id) { mutableStateOf(entry.categoryId) }
    var note by rememberSaveable(entry.id) { mutableStateOf(entry.note) }
    var dateInput by rememberSaveable(entry.id) {
        mutableStateOf(
            Instant.ofEpochMilli(entry.occurredAtMillis).atZone(ZoneId.systemDefault()).toLocalDate().toString(),
        )
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (isLinked) "Linked entry" else "Edit entry",
                style = MaterialTheme.typography.titleLarge,
            )

            if (isLinked) {
                Text(
                    text = "This entry is linked to a transfer or utang payment. You can view it here or delete the linked record cleanly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ResiboDottedLeaderRow(label = "Amount", value = Money.formatPhp(entry.amountCentavos))
                ResiboDottedLeaderRow(label = "Wallet", value = entry.walletName)
            } else {
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        errorMessage = null
                    },
                    label = { Text("Amount") },
                    prefix = { Text("₱ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = "Wallet",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    wallets.forEach { item ->
                        FilterChip(
                            selected = item.wallet.id == selectedWalletId,
                            onClick = {
                                selectedWalletId = item.wallet.id
                                errorMessage = null
                            },
                            label = { Text(item.wallet.name) },
                        )
                    }
                }

                if (categories.isNotEmpty()) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = cat.id == selectedCategoryId,
                                onClick = {
                                    selectedCategoryId = cat.id
                                    errorMessage = null
                                },
                                label = { Text(cat.name) },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = dateInput,
                    onValueChange = {
                        dateInput = it
                        errorMessage = null
                    },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Button(
                    enabled = !isSaving,
                    onClick = {
                        val centavos = Money.parsePesosToCentavos(amountInput)
                        if (centavos == null || centavos <= 0L) {
                            errorMessage = "Enter an amount greater than ₱0.00."
                            return@Button
                        }
                        if (categories.isNotEmpty() && selectedCategoryId == null) {
                            errorMessage = "Pick a category."
                            return@Button
                        }
                        val millis = runCatching {
                            LocalDate.parse(dateInput.trim())
                                .atTime(12, 0)
                                .atZone(ZoneId.systemDefault())
                                .toInstant()
                                .toEpochMilli()
                        }.getOrElse {
                            errorMessage = "Use YYYY-MM-DD for the date."
                            return@Button
                        }

                        isSaving = true
                        scope.launch {
                            onSave(entry.id, centavos, selectedWalletId, selectedCategoryId, note, millis)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not save changes."
                                    isSaving = false
                                }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 48.dp),
                ) {
                    Text("Save changes")
                }
            }

            TextButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp),
            ) {
                Text("Delete entry", color = MaterialTheme.colorScheme.error)
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this entry?") },
            text = { Text("Wallet balances and monthly totals will recompute automatically.") },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            onDelete(entry.id)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not delete entry."
                                }
                        }
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditTransferSheet(
    entry: HistoryEntry.Transfer,
    onDismiss: () -> Unit,
    onSave: suspend (groupId: String, amountCentavos: Long, feeCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onDelete: suspend (groupId: String) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    var amountInput by rememberSaveable(entry.transferGroupId) {
        mutableStateOf(formatCentavosForEdit(entry.amountCentavos))
    }
    var feeInput by rememberSaveable(entry.transferGroupId) {
        mutableStateOf(formatCentavosForEdit(entry.feeCentavos))
    }
    var note by rememberSaveable(entry.transferGroupId) { mutableStateOf(entry.note) }
    var dateInput by rememberSaveable(entry.transferGroupId) {
        mutableStateOf(
            Instant.ofEpochMilli(entry.occurredAtMillis).atZone(ZoneId.systemDefault()).toLocalDate().toString(),
        )
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Edit transfer", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "${entry.fromWalletName} -> ${entry.toWalletName}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = amountInput,
                onValueChange = {
                    amountInput = it
                    errorMessage = null
                },
                label = { Text("Transfer amount") },
                prefix = { Text("₱ ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = feeInput,
                onValueChange = {
                    feeInput = it
                    errorMessage = null
                },
                label = { Text("Transfer fee (optional)") },
                prefix = { Text("₱ ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = dateInput,
                onValueChange = {
                    dateInput = it
                    errorMessage = null
                },
                label = { Text("Date (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                enabled = !isSaving,
                onClick = {
                    val amount = Money.parsePesosToCentavos(amountInput)
                    if (amount == null || amount <= 0L) {
                        errorMessage = "Enter a transfer amount greater than ₱0.00."
                        return@Button
                    }
                    val fee = if (feeInput.trim().isEmpty()) 0L else Money.parsePesosToCentavos(feeInput)
                    if (fee == null || fee < 0L) {
                        errorMessage = "Enter a valid non-negative transfer fee."
                        return@Button
                    }
                    val millis = runCatching {
                        LocalDate.parse(dateInput.trim())
                            .atTime(12, 0)
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                    }.getOrElse {
                        errorMessage = "Use YYYY-MM-DD for the date."
                        return@Button
                    }

                    isSaving = true
                    scope.launch {
                        onSave(entry.transferGroupId, amount, fee, note, millis)
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not update transfer."
                                isSaving = false
                            }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp),
            ) {
                Text("Save transfer")
            }

            TextButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp),
            ) {
                Text("Delete transfer", color = MaterialTheme.colorScheme.error)
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this transfer?") },
            text = { Text("Both wallet legs and any linked transfer fee will be removed together.") },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            onDelete(entry.transferGroupId)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not delete transfer."
                                }
                        }
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

private fun formatDayHeader(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "TODAY · ${date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)).uppercase(Locale.US)}"
        today.minusDays(1) -> "YESTERDAY · ${date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)).uppercase(Locale.US)}"
        else -> date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)).uppercase(Locale.US)
    }
}

private fun formatCentavosForEdit(centavos: Long): String {
    if (centavos == 0L) return "0"
    val pesos = centavos / 100L
    val cents = centavos % 100L
    return if (cents == 0L) pesos.toString() else "$pesos.${cents.toString().padStart(2, '0')}"
}
