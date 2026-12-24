package com.pitaka.app.ui.wallets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaLoadingState
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.displayLabel
import com.pitaka.app.ui.components.pitakaScreenContentPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.walletMaterialCraft
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private val WalletEntryDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

@Composable
fun WalletDetailScreen(
    state: WalletDetailUiState,
    onBack: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddEntry: (walletId: String) -> Unit,
    onOpenTransfer: () -> Unit,
    onManageWallets: () -> Unit,
    onOpenInLedger: (walletId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    WalletDetailScreen(
        state = state,
        onBack = onBack,
        onPreviousMonth = onPreviousMonth,
        onNextMonth = onNextMonth,
        onAddEntry = onAddEntry,
        onOpenTransfer = onOpenTransfer,
        onManageWallets = onManageWallets,
        onOpenInLedger = { walletId, _ -> onOpenInLedger(walletId) },
        modifier = modifier,
    )
}

@Composable
fun WalletDetailScreen(
    state: WalletDetailUiState,
    onBack: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddEntry: (walletId: String) -> Unit,
    onOpenTransfer: () -> Unit,
    onManageWallets: () -> Unit,
    onOpenInLedger: (walletId: String, month: YearMonth) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val haptics = LocalHapticFeedback.current
    val walletItem = state.walletItem

    val monthTitle = remember(state.selectedMonth) {
        "${state.selectedMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${state.selectedMonth.year}"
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
        item(key = "wallet_detail_header", contentType = "header") {
            ScreenTitle(
                title = walletItem?.wallet?.name ?: "Wallet",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onManageWallets) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Manage wallets",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
            )
        }

        if (state.isLoading) {
            item(key = "wallet_detail_loading", contentType = "loading") {
                PitakaLoadingState("Loading wallet…")
            }
            return@LazyColumn
        }

        if (walletItem == null) {
            item(key = "wallet_detail_missing", contentType = "empty") {
                Spacer(modifier = Modifier.height(14.dp))
                EmptyState(
                    title = "Wallet not found",
                    body = "This wallet may have been removed or restored from another backup.",
                    actionLabel = "Back",
                    onAction = onBack,
                )
            }
            return@LazyColumn
        }

        item(key = "wallet_detail_hero", contentType = "hero") {
            val wallet = walletItem.wallet
            val cardColors = extended.walletCardColors(wallet.kind)
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = MaterialTheme.shapes.large,
                color = cardColors.surface,
                border = BorderStroke(1.dp, cardColors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .walletMaterialCraft(wallet.kind, topOffset = 10.dp)
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val headerLabel = if (walletItem.isCreditCard) "Current owed" else wallet.kind.displayLabel()
                    val badgeText = when {
                        wallet.isArchived -> "Archived"
                        wallet.excludeFromTotal -> "Excluded from total"
                        else -> null
                    }
                    if (largeFont) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = headerLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = cardColors.onSurfaceMuted,
                            )
                            if (badgeText != null) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cardColors.warningAccent,
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.extraSmall)
                                        .background(cardColors.badgeSurface)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = headerLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = cardColors.onSurfaceMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (badgeText != null) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cardColors.warningAccent,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.extraSmall)
                                        .background(cardColors.badgeSurface)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }

                    val heroAmount = if (walletItem.isCreditCard) {
                        Money.formatPhp(walletItem.creditOwedCentavos)
                    } else {
                        Money.formatPhp(walletItem.balanceCentavos)
                    }
                    RollingPesoText(
                        text = heroAmount,
                        style = PitakaAmountStyles.hero,
                        color = cardColors.onSurface,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (walletItem.isCreditCard) {
                        val limit = wallet.creditLimitCentavos
                        val avail = walletItem.availableCreditCentavos
                        val util = walletItem.creditUtilizationFraction
                        if (limit != null && limit > 0L && avail != null && util != null) {
                            val clamped = util.coerceIn(0f, 1f)
                            val utilPct = (clamped * 100f).roundToInt()
                            val barColor = when {
                                util >= 0.85f -> cardColors.negativeAccent
                                util >= 0.60f -> cardColors.warningAccent
                                else -> cardColors.positiveAccent
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(cardColors.track)
                                    .semantics {
                                        progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
                                        contentDescription = "$utilPct percent of credit limit used"
                                    }
                                    .drawBehind {
                                        val w = size.width * clamped
                                        if (w > 0.5f) {
                                            drawRoundRect(
                                                color = barColor,
                                                topLeft = Offset.Zero,
                                                size = Size(w, size.height),
                                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                                            )
                                        }
                                    },
                            )
                            LabelValueRow(
                                label = "Available credit",
                                value = "${Money.formatPhp(avail)} of ${Money.formatPhp(limit)}",
                                labelColor = cardColors.onSurfaceMuted,
                                valueColor = cardColors.onSurface,
                            )
                        }
                        val billingMeta = buildList {
                            wallet.statementDayOfMonth?.let { add("Statement: Day $it") }
                            wallet.dueDayOfMonth?.let { add("Due: Day $it") }
                        }.joinToString(" · ")
                        if (billingMeta.isNotEmpty()) {
                            Text(
                                text = billingMeta,
                                style = MaterialTheme.typography.labelMedium,
                                color = cardColors.onSurfaceMuted,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            if (wallet.isArchived) {
                WalletQuickActionButton(
                    icon = Icons.Rounded.Tune,
                    label = "Manage",
                    onClick = onManageWallets,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (largeFont) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WalletQuickActionButton(
                        icon = Icons.Rounded.Add,
                        label = "Add",
                        onClick = { onAddEntry(wallet.id) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    WalletQuickActionButton(
                        icon = Icons.Rounded.SwapHoriz,
                        label = if (walletItem.isCreditCard) "Pay card" else "Transfer",
                        onClick = onOpenTransfer,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    WalletQuickActionButton(
                        icon = Icons.Rounded.Tune,
                        label = "Manage",
                        onClick = onManageWallets,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WalletQuickActionButton(
                        icon = Icons.Rounded.Add,
                        label = "Add",
                        onClick = { onAddEntry(wallet.id) },
                        modifier = Modifier.weight(1f),
                    )
                    WalletQuickActionButton(
                        icon = Icons.Rounded.SwapHoriz,
                        label = if (walletItem.isCreditCard) "Pay card" else "Transfer",
                        onClick = onOpenTransfer,
                        modifier = Modifier.weight(1f),
                    )
                    WalletQuickActionButton(
                        icon = Icons.Rounded.Tune,
                        label = "Manage",
                        onClick = onManageWallets,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item(key = "wallet_detail_month_nav", contentType = "month_nav") {
            Spacer(modifier = Modifier.height(14.dp))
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
                        onPreviousMonth()
                    },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous month",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNextMonth()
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
            Spacer(modifier = Modifier.height(10.dp))
            SectionHeader(
                title = "Entries (${state.entries.size})",
                actionLabel = if (state.entries.isNotEmpty()) "Filter in Ledger" else null,
                onActionClick = { onOpenInLedger(walletItem.wallet.id, state.selectedMonth) },
            )
        }

        if (state.entries.isEmpty()) {
            item(key = "wallet_detail_empty", contentType = "empty") {
                val isArchived = walletItem.wallet.isArchived
                EmptyState(
                    title = "No entries in $monthTitle",
                    body = if (isArchived) {
                        "This wallet is archived. Restore it in Wallets to log new entries."
                    } else {
                        "Log an expense, income, or transfer with ${walletItem.wallet.name} to see activity here."
                    },
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    actionLabel = if (isArchived) null else "Log entry",
                    onAction = if (isArchived) null else ({ onAddEntry(walletItem.wallet.id) }),
                )
            }
        } else {
            itemsIndexed(
                items = state.entries,
                key = { _, entry -> "wd_${entry.stableKey}" },
                contentType = { _, _ -> "wallet_entry_row" },
            ) { index, entry ->
                val dateLabel = remember(entry.occurredAtMillis) {
                    Instant.ofEpochMilli(entry.occurredAtMillis)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate()
                        .format(WalletEntryDateFormatter)
                }
                when (entry) {
                    is HistoryEntry.Single -> {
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
                        val signed = when (entry.type) {
                            TransactionType.INCOME,
                            TransactionType.TRANSFER_IN,
                            TransactionType.DEBT_BORROWED,
                            TransactionType.DEBT_REPAYMENT_IN,
                            TransactionType.ADJUSTMENT_IN -> entry.amountCentavos
                            else -> -entry.amountCentavos
                        }
                        PitakaListRow(
                            title = title,
                            subtitle = if (entry.note.isNotBlank()) "$dateLabel · ${entry.note}" else dateLabel,
                            leading = {
                                CategoryIcon(
                                    categoryName = entry.categoryName ?: title,
                                    transactionType = entry.type,
                                    iconHint = entry.categoryId?.let { state.categoryIconsById[it] },
                                    size = 40.dp,
                                )
                            },
                            trailing = {
                                Text(
                                    text = Money.formatPhp(signed, showSign = signed > 0L),
                                    style = PitakaAmountStyles.row,
                                    color = if (signed > 0L) extended.positive else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            onClick = { onOpenInLedger(walletItem.wallet.id, state.selectedMonth) },
                        )
                    }

                    is HistoryEntry.Transfer -> {
                        PitakaListRow(
                            title = "From ${entry.fromWalletName} to ${entry.toWalletName}",
                            subtitle = if (entry.note.isNotBlank()) "$dateLabel · ${entry.note}" else "$dateLabel · Transfer",
                            leading = {
                                CategoryIcon(
                                    categoryName = null,
                                    transactionType = TransactionType.TRANSFER_OUT,
                                    size = 40.dp,
                                )
                            },
                            trailing = {
                                Text(
                                    text = Money.formatPhp(entry.amountCentavos),
                                    style = PitakaAmountStyles.row,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            onClick = { onOpenInLedger(walletItem.wallet.id, state.selectedMonth) },
                        )
                    }
                }
                if (index < state.entries.lastIndex) {
                    PitakaDivider(startIndent = 54.dp)
                }
            }
        }
    }
}

@Composable
private fun WalletQuickActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
