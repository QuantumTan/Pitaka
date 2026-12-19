package com.pitaka.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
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
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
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
    clearedOccurrenceIds: Set<String> = emptySet(),
    reducedMotion: Boolean = rememberReducedMotionEnabled(),
    errorMessage: String? = null,
    onDismissError: (() -> Unit)? = null,
) {
    if (pendingRoutines.isEmpty()) return
    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val missedCount = remember(pendingRoutines, todayEpochDay) {
        pendingRoutines.count { it.isMissedFromPreviousDay(todayEpochDay) }
    }
    val showAllActions = pendingRoutines.size >= 2 || missedCount > 0
    var confirmSkipItem by remember { mutableStateOf<PendingRoutineItem?>(null) }
    var showConfirmSkipMissed by remember { mutableStateOf(false) }
    var showConfirmAllDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(
            title = if (pendingRoutines.size == 1) {
                "Due routines"
            } else {
                "Due routines (${pendingRoutines.size})"
            },
            actionLabel = "Manage",
            onActionClick = onOpenRoutines,
        )

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = extended.resiboPaper,
            border = BorderStroke(1.dp, extended.resiboBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                if (errorMessage != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(extended.negativeContainer)
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.negative,
                            modifier = Modifier.weight(1f),
                        )
                        if (onDismissError != null) {
                            IconButton(onClick = onDismissError) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss error",
                                    tint = extended.negative,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                pendingRoutines.forEachIndexed { index, item ->
                    key(item.occurrence.id) {
                        val resolvedWalletId = item.rule.defaultWalletId ?: defaultWalletId
                        AnimatedVisibility(
                            visible = item.occurrence.id !in clearedOccurrenceIds,
                            exit = if (reducedMotion) {
                                ExitTransition.None
                            } else {
                                shrinkVertically(tween(PitakaMotion.ExitMs, easing = PitakaMotion.EaseOutExpo)) +
                                    fadeOut(tween(140))
                            },
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                PendingRoutineQueueRow(
                                    item = item,
                                    todayEpochDay = todayEpochDay,
                                    actionsEnabled = actionsEnabled,
                                    onTapEdit = { onEditAndConfirm(item) },
                                    onQuickConfirm = {
                                        if (resolvedWalletId != null) {
                                            onQuickConfirm(item, resolvedWalletId)
                                        } else {
                                            onEditAndConfirm(item)
                                        }
                                    },
                                    onSkip = {
                                        if (actionsEnabled) confirmSkipItem = item
                                    },
                                )
                                if (index < pendingRoutines.lastIndex) {
                                    PitakaDivider(startIndent = 54.dp)
                                }
                            }
                        }
                    }
                }

                if (showAllActions) {
                    DashedSlipDivider(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                    )
                    if (largeFont) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (pendingRoutines.size >= 2) {
                                FilledTonalButton(
                                    onClick = { showConfirmAllDialog = true },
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
                                    onClick = { showConfirmSkipMissed = true },
                                    enabled = actionsEnabled,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        text = "Skip missed ($missedCount)",
                                        color = extended.warning,
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (missedCount > 0) {
                                TextButton(
                                    onClick = { showConfirmSkipMissed = true },
                                    enabled = actionsEnabled,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        text = "Skip missed ($missedCount)",
                                        color = extended.warning,
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }

                            if (pendingRoutines.size >= 2) {
                                FilledTonalButton(
                                    onClick = { showConfirmAllDialog = true },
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

    confirmSkipItem?.let { item ->
        AlertDialog(
            onDismissRequest = { confirmSkipItem = null },
            shape = MaterialTheme.shapes.large,
            title = { Text("Skip ${item.rule.title}?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = "Skips this routine check-in without logging a transaction.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmSkipItem = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = actionsEnabled,
                    onClick = {
                        confirmSkipItem = null
                        onSkip(item.occurrence.id)
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Skip", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }

    if (showConfirmSkipMissed && missedCount > 0) {
        AlertDialog(
            onDismissRequest = { showConfirmSkipMissed = false },
            shape = MaterialTheme.shapes.large,
            title = {
                Text(
                    text = if (missedCount == 1) "Skip 1 missed routine?" else "Skip $missedCount missed routines?",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = "Skips all missed check-ins from earlier days without logging transactions.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmSkipMissed = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = actionsEnabled,
                    onClick = {
                        showConfirmSkipMissed = false
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipOld()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Skip", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }

    if (showConfirmAllDialog && pendingRoutines.size >= 2) {
        val pendingCount = pendingRoutines.size
        AlertDialog(
            onDismissRequest = { showConfirmAllDialog = false },
            shape = MaterialTheme.shapes.large,
            title = {
                Text(
                    text = "Confirm all $pendingCount routines?",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = "Logs all $pendingCount due routines using their default amounts and wallets.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmAllDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = actionsEnabled,
                    onClick = {
                        showConfirmAllDialog = false
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onConfirmAll()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Confirm")
                }
            },
        )
    }
}

@Composable
internal fun DashedSlipDivider(modifier: Modifier = Modifier) {
    val dashColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    Canvas(modifier = modifier.height(1.dp)) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
        drawLine(
            color = dashColor,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dash,
        )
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(extended.control)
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
                Text(
                    text = suggestion.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (largeFont) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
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
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetUp(suggestion)
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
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
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetUp(suggestion)
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Set up routine")
                }
            }
        }
    }
}
