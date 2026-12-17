package com.pitaka.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.PendingRoutineItem
import com.pitaka.app.domain.model.PlannedFlowDirection
import com.pitaka.app.domain.model.RoutineSuggestion
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.routines.PendingRoutineQueueRow
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults

@Composable
internal fun HomePendingRoutinesSection(
    pendingRoutines: List<PendingRoutineItem>,
    todayEpochDay: Long,
    defaultWalletId: String?,
    onQuickConfirm: (PendingRoutineItem, String) -> Unit,
    onEditAndConfirm: (PendingRoutineItem) -> Unit,
    onSkip: (String) -> Unit,
    onConfirmAll: () -> Unit,
    onSkipOld: () -> Unit,
    onOpenRoutines: () -> Unit,
    modifier: Modifier = Modifier,
    actionsEnabled: Boolean = true,
) {
    if (pendingRoutines.isEmpty()) return
    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val missedCount = remember(pendingRoutines, todayEpochDay) {
        pendingRoutines.count { it.isMissedFromPreviousDay(todayEpochDay) }
    }
    val showAllActions = pendingRoutines.size >= 2 || missedCount > 0

    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(
            title = if (pendingRoutines.size == 1) {
                "Routine to confirm"
            } else {
                "Routines to confirm (${pendingRoutines.size})"
            },
            actionLabel = "Manage",
            onActionClick = onOpenRoutines,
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
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                pendingRoutines.forEachIndexed { index, item ->
                    key(item.occurrence.id) {
                        val resolvedWalletId = item.rule.defaultWalletId ?: defaultWalletId
                        PendingRoutineQueueRow(
                            item = item,
                            todayEpochDay = todayEpochDay,
                            onTapEdit = { onEditAndConfirm(item) },
                            onQuickConfirm = {
                                if (resolvedWalletId != null) {
                                    onQuickConfirm(item, resolvedWalletId)
                                } else {
                                    onEditAndConfirm(item)
                                }
                            },
                            onSkip = { onSkip(item.occurrence.id) },
                        )
                        if (index < pendingRoutines.lastIndex) {
                            PitakaDivider(startIndent = 54.dp)
                        }
                    }
                }

                if (showAllActions) {
                    PitakaDivider()
                    if (largeFont) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (pendingRoutines.size >= 2) {
                                FilledTonalButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onConfirmAll()
                                    },
                                    enabled = actionsEnabled,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                ) {
                                    Text("Confirm all (${pendingRoutines.size})")
                                }
                            }
                            if (missedCount > 0) {
                                TextButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSkipOld()
                                    },
                                    enabled = actionsEnabled,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        text = "Skip old ($missedCount)",
                                        color = extended.warning,
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (missedCount > 0) {
                                TextButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSkipOld()
                                    },
                                    enabled = actionsEnabled,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        text = "Skip old ($missedCount)",
                                        color = extended.warning,
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }

                            if (pendingRoutines.size >= 2) {
                                FilledTonalButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onConfirmAll()
                                    },
                                    enabled = actionsEnabled,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                ) {
                                    Text("Confirm all (${pendingRoutines.size})")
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
internal fun HomeRoutineSuggestionStrip(
    suggestion: RoutineSuggestion,
    onSetUp: (RoutineSuggestion) -> Unit,
    onDismiss: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val isIncome = suggestion.direction == PlannedFlowDirection.INCOME
    val amountText = (if (isIncome) "+" else "") + Money.formatPhp(suggestion.suggestedAmountCentavos)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = extended.fill,
        border = BorderStroke(1.dp, extended.divider),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CategoryIcon(
                    categoryName = suggestion.categoryName,
                    transactionType = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE,
                    iconHint = suggestion.categoryIconKey,
                    size = 36.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "${suggestion.title} · Suggested routine",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = if (largeFont) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    Text(
                        text = suggestion.reasonSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDismiss(suggestion.signature)
                }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss routine suggestion",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (largeFont) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = amountText,
                        style = PitakaAmountStyles.row,
                        color = if (isIncome) extended.positive else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FilledTonalButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetUp(suggestion)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Text("Set up routine")
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = amountText,
                        style = PitakaAmountStyles.row,
                        color = if (isIncome) extended.positive else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(end = 8.dp),
                    )
                    FilledTonalButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetUp(suggestion)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Text("Set up routine")
                    }
                }
            }
        }
    }
}
