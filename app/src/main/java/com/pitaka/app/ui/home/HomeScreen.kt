package com.pitaka.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.data.local.dao.RecentTransactionRow
import com.pitaka.app.data.local.model.TransactionType
import com.pitaka.app.data.preferences.ThemeMode
import com.pitaka.app.domain.Money
import com.pitaka.app.ui.PitakaUiState
import com.pitaka.app.ui.components.ResiboDashedDivider
import com.pitaka.app.ui.components.ResiboDottedLeaderRow
import com.pitaka.app.ui.components.ResiboReceiptEdge
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaLedgerMonoFamily
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(
    state: PitakaUiState,
    contentPadding: PaddingValues,
    onOpenWallets: () -> Unit,
    onOpenSavingsTab: () -> Unit,
    onOpenBillsUtangTab: () -> Unit,
    onOpenHistoryTab: () -> Unit,
    onOpenSetupBalances: () -> Unit,
    onOpenQuickAddExpense: () -> Unit,
    onOpenThemeDialog: () -> Unit,
    onDeleteTransaction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val monthLabel = state.currentMonth.month.getDisplayName(TextStyle.FULL, Locale.US)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 6.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp,
            start = 18.dp,
            end = 18.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "home_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Pitaka",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                IconButton(
                    onClick = onOpenThemeDialog,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    val icon = when (state.themeMode) {
                        ThemeMode.DARK -> Icons.Outlined.DarkMode
                        ThemeMode.LIGHT -> Icons.Outlined.LightMode
                        ThemeMode.SYSTEM -> Icons.Outlined.Tune
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = "Change appearance theme",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "itemized_receipt_hero") {
            HomeReceiptSlip(
                monthLabel = monthLabel,
                year = state.currentMonth.year,
                everydayCentavos = state.overview.everydayTotalCentavos,
                savingsCentavos = state.overview.totalSavingsCentavos,
                totalMoneyCentavos = state.overview.totalMoneyCentavos,
                monthIncomeCentavos = state.overview.monthlySummary.incomeCentavos,
                monthExpenseCentavos = state.overview.monthlySummary.expenseCentavos,
                monthNetCentavos = state.overview.monthlySummary.netCentavos,
                onOpenWallets = onOpenWallets,
                onOpenSavingsTab = onOpenSavingsTab,
                onOpenHistoryTab = onOpenHistoryTab,
            )
        }

        if (state.isFirstTimeEmpty) {
            item(key = "first_time_setup") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.hairlineRule),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Starting balances",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Not counted as income",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onOpenSetupBalances,
                                modifier = Modifier
                                    .weight(1f)
                                    .sizeIn(minHeight = 48.dp),
                            ) {
                                Text("Set balances")
                            }
                            OutlinedButton(
                                onClick = onOpenQuickAddExpense,
                                modifier = Modifier
                                    .weight(1f)
                                    .sizeIn(minHeight = 48.dp),
                            ) {
                                Text("Log expense")
                            }
                        }
                    }
                }
            }
        }

        item(key = "upcoming_bills_utang") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onOpenBillsUtangTab),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extended.hairlineRule),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 52.dp)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Bills & Utang",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Nothing due soon",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = "Open Bills and Utang",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "recent_block") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(
                    title = "Recent",
                    actionLabel = if (state.recentTransactions.isNotEmpty()) "See all" else null,
                    onActionClick = onOpenHistoryTab,
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.hairlineRule),
                ) {
                    if (state.recentTransactions.isEmpty()) {
                        Text(
                            text = "No entries yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            state.recentTransactions.forEachIndexed { index, row ->
                                RecentActivityRow(
                                    row = row,
                                    onDelete = { onDeleteTransaction(row.id) },
                                )
                                if (index < state.recentTransactions.lastIndex) {
                                    ResiboDashedDivider(
                                        color = extended.hairlineRule,
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                    )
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
private fun HomeReceiptSlip(
    monthLabel: String,
    year: Int,
    everydayCentavos: Long,
    savingsCentavos: Long,
    totalMoneyCentavos: Long,
    monthIncomeCentavos: Long,
    monthExpenseCentavos: Long,
    monthNetCentavos: Long,
    onOpenWallets: () -> Unit,
    onOpenSavingsTab: () -> Unit,
    onOpenHistoryTab: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val receiptSurface = MaterialTheme.colorScheme.surface

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp),
            color = receiptSurface,
            border = BorderStroke(1.dp, extended.hairlineRule),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "PITAKA · ${monthLabel.uppercase(Locale.US)} $year",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = PitakaLedgerMonoFamily,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clickable(role = Role.Button, onClick = onOpenWallets)
                            .semantics(mergeDescendants = true) {}
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalanceWallet,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Wallets",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ResiboDottedLeaderRow(
                        label = "Everyday wallets",
                        value = Money.formatPhp(everydayCentavos),
                        modifier = Modifier
                            .clickable(role = Role.Button, onClick = onOpenWallets)
                            .padding(vertical = 2.dp),
                    )
                    ResiboDottedLeaderRow(
                        label = "Savings (Alkansya)",
                        value = Money.formatPhp(savingsCentavos),
                        valueColor = extended.savingsAccent,
                        modifier = Modifier
                            .clickable(role = Role.Button, onClick = onOpenSavingsTab)
                            .padding(vertical = 2.dp),
                    )

                    ResiboDashedDivider(modifier = Modifier.padding(vertical = 2.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button, onClick = onOpenWallets)
                            .semantics(mergeDescendants = true) {}
                            .padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "TOTAL MONEY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = PitakaLedgerMonoFamily,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = Money.formatPhp(totalMoneyCentavos),
                            style = PitakaAmountStyles.hero,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                HorizontalDivider(color = extended.hairlineRule)

                // Compact 3-column month summary band
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extended.receiptBand)
                        .clickable(role = Role.Button, onClick = onOpenHistoryTab)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    CompactStatColumn(
                        label = "In",
                        value = Money.formatPhp(monthIncomeCentavos, showSign = true),
                        valueColor = extended.savingsAccent,
                        alignment = Alignment.Start,
                        modifier = Modifier.weight(1f),
                    )
                    CompactStatColumn(
                        label = "Out",
                        value = if (monthExpenseCentavos > 0L) {
                            Money.formatPhp(-monthExpenseCentavos)
                        } else {
                            Money.formatPhp(0L)
                        },
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        alignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    )
                    CompactStatColumn(
                        label = "Month net",
                        value = Money.formatPhp(monthNetCentavos, showSign = true),
                        valueColor = if (monthNetCentavos >= 0L) extended.savingsAccent else extended.overdueAlert,
                        alignment = Alignment.End,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        ResiboReceiptEdge(
            fillColor = extended.receiptBand,
            borderColor = extended.hairlineRule,
        )
    }
}

@Composable
private fun CompactStatColumn(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    alignment: Alignment.Horizontal,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = value,
            style = PitakaAmountStyles.row,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RecentActivityRow(
    row: RecentTransactionRow,
    onDelete: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val title = when (row.type) {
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

    val signedAmount = when (row.type) {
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

    val amountColor = when (row.type) {
        TransactionType.INCOME -> extended.savingsAccent
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
        else -> extended.neutralTransfer
    }

    val subtitle = buildString {
        append(row.walletName)
        append(" · ")
        append(formatShortDate(row.occurredAtMillis))
        if (row.note.isNotBlank()) {
            append(" · ")
            append(row.note)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 52.dp)
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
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
            text = Money.formatPhp(signedAmount, showSign = row.type == TransactionType.INCOME),
            style = PitakaAmountStyles.row,
            color = amountColor,
            maxLines = 1,
        )

        IconButton(
            onClick = onDelete,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Delete $title entry",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun formatShortDate(epochMillis: Long): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))
    }
}
