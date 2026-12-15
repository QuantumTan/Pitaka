package com.pitaka.app.ui.savings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.SavingsGoalProgress
import com.pitaka.app.domain.model.SavingsMonthPoint
import com.pitaka.app.domain.model.SavingsOverview
import com.pitaka.app.domain.model.SavingsWalletBreakdown
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SecondaryButton
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.WalletIcon
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private sealed interface SavingsSheetState {
    data class CreateGoal(val preselectedWalletId: String?) : SavingsSheetState
    data class EditGoal(val wallet: SavingsWalletBreakdown, val goal: SavingsGoalProgress) : SavingsSheetState
    data class AllocateGoal(val wallet: SavingsWalletBreakdown, val goal: SavingsGoalProgress) : SavingsSheetState
    data class TransferMoney(
        val wallet: SavingsWalletBreakdown,
        val goal: SavingsGoalProgress?,
        val isDeposit: Boolean,
        val allowPickSavingsWallet: Boolean = false,
    ) : SavingsSheetState
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavingsScreen(
    currentMonth: YearMonth,
    savingsOverview: SavingsOverview,
    everydayWallets: List<WalletWithBalance>,
    contentPadding: PaddingValues,
    onOpenWallets: () -> Unit,
    onCreateGoal: suspend (walletId: String, name: String, targetCentavos: Long?, deadlineEpochDay: Long?) -> Result<Unit>,
    onUpdateGoal: suspend (goalId: String, name: String, targetCentavos: Long?, deadlineEpochDay: Long?) -> Result<Unit>,
    onDeleteGoal: suspend (goalId: String, goalName: String) -> Result<Unit>,
    onAllocateWithinSavings: suspend (goalId: String, amountCentavos: Long, direction: GoalAllocationDirection, note: String) -> Result<Unit>,
    onTransferForSavings: suspend (
        fromWalletId: String,
        toWalletId: String,
        amountCentavos: Long,
        feeCentavos: Long,
        note: String,
        targetGoalId: String?,
        sourceGoalId: String?,
    ) -> Result<Unit>,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val monthLabel = currentMonth.month.getDisplayName(TextStyle.FULL, Locale.US)
    var activeSheet by remember { mutableStateOf<SavingsSheetState?>(null) }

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
        item(key = "savings_header", contentType = "header") {
            ScreenTitle(title = "Savings")
        }

        if (savingsOverview.walletBreakdowns.isEmpty()) {
            item(key = "savings_no_wallets_empty", contentType = "empty") {
                Spacer(modifier = Modifier.height(12.dp))
                EmptyState(
                    title = "No savings wallets yet",
                    body = "Create a Savings wallet in Wallets to organize your goals.",
                )
                Spacer(modifier = Modifier.height(8.dp))
                PrimaryButton(
                    text = "Open Wallets",
                    onClick = onOpenWallets,
                )
            }
        } else {
            item(key = "total_savings_hero", contentType = "hero") {
                val flow = savingsOverview.thisMonthFlow
                val firstWallet = savingsOverview.walletBreakdowns.first()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Total savings",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        RollingPesoText(
                            text = Money.formatPhp(savingsOverview.totalSavingsCentavos),
                            style = PitakaAmountStyles.hero,
                            color = MaterialTheme.colorScheme.onBackground,
                            reducedMotion = reducedMotion,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    LabelValueRow(
                        label = "In goals",
                        value = Money.formatPhp(savingsOverview.totalAllocatedCentavos),
                        valueColor = extended.positive,
                    )
                    PitakaDivider()
                    LabelValueRow(
                        label = "Unallocated",
                        value = Money.formatPhp(savingsOverview.totalUnallocatedCentavos),
                    )
                    if (flow.addedCentavos > 0L || flow.withdrawnCentavos > 0L) {
                        PitakaDivider()
                        LabelValueRow(
                            label = monthLabel,
                            value = "+${Money.formatPhp(flow.addedCentavos)} / -${Money.formatPhp(flow.withdrawnCentavos)}",
                            valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            valueStyle = PitakaAmountStyles.compact,
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    if (largeFont) {
                        PrimaryButton(
                            text = "Add goal",
                            onClick = {
                                activeSheet = SavingsSheetState.CreateGoal(firstWallet.wallet.id)
                            },
                        )
                        SecondaryButton(
                            text = "Deposit",
                            onClick = {
                                activeSheet = SavingsSheetState.TransferMoney(
                                    wallet = firstWallet,
                                    goal = null,
                                    isDeposit = true,
                                    allowPickSavingsWallet = savingsOverview.walletBreakdowns.size > 1,
                                )
                            },
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PrimaryButton(
                                text = "Add goal",
                                onClick = {
                                    activeSheet = SavingsSheetState.CreateGoal(firstWallet.wallet.id)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                            SecondaryButton(
                                text = "Deposit",
                                onClick = {
                                    activeSheet = SavingsSheetState.TransferMoney(
                                        wallet = firstWallet,
                                        goal = null,
                                        isDeposit = true,
                                        allowPickSavingsWallet = savingsOverview.walletBreakdowns.size > 1,
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }
                PitakaDivider()
            }

            savingsOverview.walletBreakdowns.forEach { breakdown ->
                item(key = "wallet_header_${breakdown.wallet.id}", contentType = "wallet_header") {
                    Spacer(modifier = Modifier.height(16.dp))
                    PitakaListRow(
                        title = breakdown.wallet.name,
                        leading = { WalletIcon(WalletKind.SAVINGS) },
                        trailing = {
                            Text(
                                text = Money.formatPhp(breakdown.walletBalanceCentavos),
                                style = PitakaAmountStyles.section,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        },
                        contentPadding = PaddingValues(vertical = 6.dp),
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TextButton(
                            onClick = {
                                activeSheet = SavingsSheetState.TransferMoney(
                                    wallet = breakdown,
                                    goal = null,
                                    isDeposit = true,
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Deposit", color = MaterialTheme.colorScheme.primary)
                        }
                        TextButton(
                            onClick = {
                                activeSheet = SavingsSheetState.TransferMoney(
                                    wallet = breakdown,
                                    goal = null,
                                    isDeposit = false,
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Withdraw", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(
                            onClick = {
                                activeSheet = SavingsSheetState.CreateGoal(breakdown.wallet.id)
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("New goal", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    LabelValueRow(
                        label = "Unallocated savings",
                        value = Money.formatPhp(breakdown.unallocatedCentavos),
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                    PitakaDivider()
                }

                if (breakdown.goals.isEmpty()) {
                    item(key = "wallet_empty_goals_${breakdown.wallet.id}", contentType = "wallet_empty") {
                        TextButton(
                            onClick = {
                                activeSheet = SavingsSheetState.CreateGoal(breakdown.wallet.id)
                            },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("+ Create first goal in ${breakdown.wallet.name}")
                        }
                    }
                } else {
                    itemsIndexed(
                        items = breakdown.goals,
                        key = { _, goalProgress -> "goal_${goalProgress.goal.id}" },
                        contentType = { _, _ -> "goal_row" },
                    ) { index, goalProgress ->
                        GoalItemRow(
                            goalProgress = goalProgress,
                            parentWalletBalanceCentavos = breakdown.walletBalanceCentavos,
                            reducedMotion = reducedMotion,
                            onAllocate = {
                                activeSheet = SavingsSheetState.AllocateGoal(breakdown, goalProgress)
                            },
                            onAddMoney = {
                                activeSheet = SavingsSheetState.TransferMoney(
                                    wallet = breakdown,
                                    goal = goalProgress,
                                    isDeposit = true,
                                )
                            },
                            onWithdraw = {
                                activeSheet = SavingsSheetState.TransferMoney(
                                    wallet = breakdown,
                                    goal = goalProgress,
                                    isDeposit = false,
                                )
                            },
                            onEdit = {
                                activeSheet = SavingsSheetState.EditGoal(breakdown, goalProgress)
                            },
                        )
                        if (index < breakdown.goals.lastIndex) {
                            PitakaDivider()
                        }
                    }
                }
            }

            if (savingsOverview.growthHistory.isNotEmpty()) {
                item(key = "savings_growth_chart", contentType = "chart") {
                    Spacer(modifier = Modifier.height(24.dp))
                    PitakaDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    SavingsGrowthChart(
                        points = savingsOverview.growthHistory,
                        reducedMotion = reducedMotion,
                    )
                }
            }
        }
    }

    when (val sheet = activeSheet) {
        is SavingsSheetState.CreateGoal -> {
            GoalEditorSheet(
                savingsWallets = savingsOverview.walletBreakdowns,
                initialWalletId = sheet.preselectedWalletId,
                existingGoal = null,
                onDismiss = { activeSheet = null },
                onCreate = onCreateGoal,
                onUpdate = onUpdateGoal,
                onDelete = onDeleteGoal,
            )
        }

        is SavingsSheetState.EditGoal -> {
            GoalEditorSheet(
                savingsWallets = savingsOverview.walletBreakdowns,
                initialWalletId = sheet.wallet.wallet.id,
                existingGoal = sheet.goal,
                onDismiss = { activeSheet = null },
                onCreate = onCreateGoal,
                onUpdate = onUpdateGoal,
                onDelete = onDeleteGoal,
            )
        }

        is SavingsSheetState.AllocateGoal -> {
            AllocateWithinSavingsSheet(
                wallet = sheet.wallet,
                goal = sheet.goal,
                onDismiss = { activeSheet = null },
                onSave = onAllocateWithinSavings,
            )
        }

        is SavingsSheetState.TransferMoney -> {
            SavingsTransferSheet(
                savingsWallet = sheet.wallet,
                allSavingsWallets = if (sheet.allowPickSavingsWallet) savingsOverview.walletBreakdowns else listOf(sheet.wallet),
                goal = sheet.goal,
                isDeposit = sheet.isDeposit,
                everydayWallets = everydayWallets,
                onDismiss = { activeSheet = null },
                onSaveTransfer = onTransferForSavings,
            )
        }

        null -> Unit
    }
}

@Composable
private fun SavingsGrowthChart(
    points: List<SavingsMonthPoint>,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val maxVal = points.maxOfOrNull { it.balanceCentavos.coerceAtLeast(0L) } ?: 0L
    var selectedIdx by remember(points.size) { mutableIntStateOf(points.lastIndex.coerceAtLeast(0)) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionHeader(title = "Monthly balance")

        val activePoint = points.getOrNull(selectedIdx)
        if (activePoint != null) {
            val activeMonth = activePoint.yearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)
            LabelValueRow(
                label = "$activeMonth ${activePoint.yearMonth.year}",
                value = Money.formatPhp(activePoint.balanceCentavos),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            points.forEachIndexed { idx, point ->
                val targetFraction = when {
                    point.balanceCentavos <= 0L -> 0.08f
                    maxVal <= 0L -> 0.15f
                    else -> (point.balanceCentavos.toFloat() / maxVal.toFloat()).coerceIn(0.12f, 1f)
                }
                val animatedHeight by animateFloatAsState(
                    targetValue = targetFraction,
                    animationSpec = if (reducedMotion) snap() else tween(320, easing = PitakaMotion.EaseOutExpo),
                    label = "growthBar_$idx",
                )
                val isSelected = idx == selectedIdx
                val barColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    animationSpec = if (reducedMotion) snap() else tween(160),
                    label = "growthBarColor_$idx",
                )
                val monthShort = point.yearMonth.month.getDisplayName(TextStyle.SHORT, Locale.US)
                val fullLabel = "${point.yearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${point.yearMonth.year}: ${Money.formatPhp(point.balanceCentavos)}"

                Column(
                    modifier = Modifier
                        .widthIn(min = 52.dp)
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable(role = Role.Button) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedIdx = idx
                        }
                        .semantics(mergeDescendants = true) {
                            selected = isSelected
                            contentDescription = fullLabel
                        }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = formatCompactPesos(point.balanceCentavos),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 28.dp, height = 64.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(animatedHeight)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(barColor),
                        )
                    }
                    Text(
                        text = monthShort,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalItemRow(
    goalProgress: SavingsGoalProgress,
    parentWalletBalanceCentavos: Long,
    reducedMotion: Boolean,
    onAllocate: () -> Unit,
    onAddMoney: () -> Unit,
    onWithdraw: () -> Unit,
    onEdit: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val goal = goalProgress.goal
    val target = goal.targetCentavos
    val deadlineText = goal.deadlineEpochDay?.let { epochDay ->
        LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
    }

    val hasTarget = target != null && target > 0L
    val isReached = hasTarget && goalProgress.allocatedCentavos >= target!!
    val fillTargetFraction = when {
        hasTarget -> (goalProgress.progressFraction ?: 0f).coerceIn(0f, 1f)
        goalProgress.allocatedCentavos <= 0L -> 0f
        parentWalletBalanceCentavos > 0L ->
            (goalProgress.allocatedCentavos.toFloat() / parentWalletBalanceCentavos.toFloat()).coerceIn(0.15f, 0.9f)
        else -> 0.25f
    }
    val animatedBar by animateFloatAsState(
        targetValue = fillTargetFraction,
        animationSpec = if (reducedMotion) snap() else tween(360, easing = PitakaMotion.EaseOutExpo),
        label = "goalBarFill",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = goal.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            )
            Text(
                text = Money.formatPhp(goalProgress.allocatedCentavos),
                style = PitakaAmountStyles.row,
                color = if (isReached) extended.positive else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }

        if (hasTarget) {
            val rawPercent = ((goalProgress.allocatedCentavos.toDouble() / target!!.toDouble()) * 100.0).roundToInt()
            LinearProgressIndicator(
                progress = { animatedBar },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp),
                color = if (isReached) extended.positive else MaterialTheme.colorScheme.primary,
                trackColor = extended.control,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            val statusText = if (isReached) {
                "Goal reached ($rawPercent%) · ${Money.formatPhp(goalProgress.allocatedCentavos)} of ${Money.formatPhp(target)}"
            } else {
                "${Money.formatPhp(goalProgress.allocatedCentavos)} of ${Money.formatPhp(target)} ($rawPercent%)"
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = if (isReached) extended.positive else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (deadlineText != null) {
                Text(
                    text = "Target date: $deadlineText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Text(
                text = "No target set",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (deadlineText != null) {
                Text(
                    text = "Target date: $deadlineText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(
                onClick = onAllocate,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Set aside", color = MaterialTheme.colorScheme.primary)
            }
            TextButton(
                onClick = onAddMoney,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Add money", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(
                onClick = onWithdraw,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Withdraw", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(
                onClick = onEdit,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Edit", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Minimal solid ring progress indicator for a savings goal, preserving TalkBack semantics.
 */
@Composable
internal fun AlkansyaVessel(
    fillFraction: Float,
    hasTarget: Boolean,
    isReached: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val primaryColor = MaterialTheme.colorScheme.primary
    val animatedFill by animateFloatAsState(
        targetValue = fillFraction.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            tween(durationMillis = 360, easing = PitakaMotion.EaseOutExpo)
        },
        label = "alkansyaFill",
    )

    val percentText = "${(fillFraction.coerceIn(0f, 1f) * 100f).roundToInt()}%"
    val a11yLabel = when {
        isReached -> "Alkansya goal reached"
        hasTarget -> "Alkansya $percentText full"
        fillFraction > 0f -> "Open-ended alkansya with savings"
        else -> "Empty alkansya"
    }
    val ringColor = if (isReached) extended.positive else primaryColor
    val trackColor = extended.control

    Canvas(
        modifier = modifier
            .size(44.dp)
            .semantics { contentDescription = a11yLabel },
    ) {
        val strokePx = 4.dp.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(size.width - strokePx, size.height - strokePx)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx),
        )

        val sweep = if (isReached) 360f else (animatedFill * 360f).coerceIn(0f, 360f)
        if (sweep > 0f) {
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }

        if (isReached) {
            val check = Path().apply {
                moveTo(size.width * 0.30f, size.height * 0.52f)
                lineTo(size.width * 0.44f, size.height * 0.66f)
                lineTo(size.width * 0.72f, size.height * 0.36f)
            }
            drawPath(
                path = check,
                color = ringColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}


private fun formatCompactPesos(centavos: Long): String {
    val pesos = centavos / 100.0
    return when {
        pesos >= 1_000_000.0 -> String.format(Locale.US, "₱%.1fM", pesos / 1_000_000.0)
        pesos >= 1_000.0 -> {
            val k = pesos / 1_000.0
            if (k % 1.0 == 0.0) String.format(Locale.US, "₱%.0fk", k)
            else String.format(Locale.US, "₱%.1fk", k)
        }
        else -> String.format(Locale.US, "₱%.0f", pesos)
    }
}
