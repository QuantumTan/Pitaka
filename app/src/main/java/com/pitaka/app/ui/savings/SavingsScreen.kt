package com.pitaka.app.ui.savings

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.data.local.model.GoalAllocationDirection
import com.pitaka.app.domain.Money
import com.pitaka.app.domain.SavingsGoalProgress
import com.pitaka.app.domain.SavingsMonthPoint
import com.pitaka.app.domain.SavingsOverview
import com.pitaka.app.domain.SavingsWalletBreakdown
import com.pitaka.app.domain.WalletWithBalance
import com.pitaka.app.ui.components.ResiboDashedDivider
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
    ) : SavingsSheetState
}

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
    val monthLabel = currentMonth.month.getDisplayName(TextStyle.FULL, Locale.US)
    var activeSheet by remember { mutableStateOf<SavingsSheetState?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 32.dp,
            start = 20.dp,
            end = 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "savings_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Savings",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (savingsOverview.walletBreakdowns.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            activeSheet = SavingsSheetState.CreateGoal(
                                preselectedWalletId = savingsOverview.walletBreakdowns.firstOrNull()?.wallet?.id,
                            )
                        },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text("+ New goal")
                    }
                }
            }
        }

        if (savingsOverview.walletBreakdowns.isEmpty()) {
            item(key = "savings_no_wallets_empty") {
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
                        Text(
                            text = "No savings wallets yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Create a savings wallet in Wallets to track your ipon and set optional alkansya goals.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = onOpenWallets,
                            modifier = Modifier.sizeIn(minHeight = 48.dp),
                        ) {
                            Text("Open Wallets")
                        }
                    }
                }
            }
        } else {
            item(key = "total_savings_hero") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Total savings",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Money.formatPhp(savingsOverview.totalSavingsCentavos),
                        style = PitakaAmountStyles.hero,
                        color = extended.savingsAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "In goals ${Money.formatPhp(savingsOverview.totalAllocatedCentavos)} · Unallocated ${Money.formatPhp(savingsOverview.totalUnallocatedCentavos)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val flow = savingsOverview.thisMonthFlow
                    Text(
                        text = "$monthLabel transfers: +${Money.formatPhp(flow.addedCentavos)} added · -${Money.formatPhp(flow.withdrawnCentavos)} withdrawn",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (savingsOverview.growthHistory.isNotEmpty()) {
                item(key = "savings_growth_chart") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(color = extended.hairlineRule)
                        Text(
                            text = "Savings growth (6 months)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SavingsGrowthChart(points = savingsOverview.growthHistory)
                    }
                }
            }

            item(key = "savings_divider") {
                ResiboDashedDivider()
            }

            savingsOverview.walletBreakdowns.forEach { breakdown ->
                item(key = "wallet_${breakdown.wallet.id}") {
                    SavingsWalletSection(
                        breakdown = breakdown,
                        onNewGoal = {
                            activeSheet = SavingsSheetState.CreateGoal(breakdown.wallet.id)
                        },
                        onDepositWallet = {
                            activeSheet = SavingsSheetState.TransferMoney(
                                wallet = breakdown,
                                goal = null,
                                isDeposit = true,
                            )
                        },
                        onWithdrawWallet = {
                            activeSheet = SavingsSheetState.TransferMoney(
                                wallet = breakdown,
                                goal = null,
                                isDeposit = false,
                            )
                        },
                        onAllocateGoal = { goal ->
                            activeSheet = SavingsSheetState.AllocateGoal(breakdown, goal)
                        },
                        onAddMoneyToGoal = { goal ->
                            activeSheet = SavingsSheetState.TransferMoney(
                                wallet = breakdown,
                                goal = goal,
                                isDeposit = true,
                            )
                        },
                        onWithdrawFromGoal = { goal ->
                            activeSheet = SavingsSheetState.TransferMoney(
                                wallet = breakdown,
                                goal = goal,
                                isDeposit = false,
                            )
                        },
                        onEditGoal = { goal ->
                            activeSheet = SavingsSheetState.EditGoal(breakdown, goal)
                        },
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
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val maxVal = points.maxOfOrNull { it.balanceCentavos.coerceAtLeast(0L) } ?: 0L
    val totalSegments = 7

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        points.forEach { point ->
            val filledSegments = when {
                point.balanceCentavos <= 0L -> 0
                maxVal <= 0L -> 1
                else -> ((point.balanceCentavos.toFloat() / maxVal.toFloat()) * totalSegments)
                    .roundToInt()
                    .coerceIn(1, totalSegments)
            }
            val monthShort = point.yearMonth.month.getDisplayName(TextStyle.SHORT, Locale.US)
            val fullLabel = "${point.yearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${point.yearMonth.year}: ${Money.formatPhp(point.balanceCentavos)}"

            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {
                        contentDescription = fullLabel
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = formatCompactPesos(point.balanceCentavos),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(78.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.Bottom),
                ) {
                    for (segIndex in totalSegments downTo 1) {
                        val isFilled = segIndex <= filledSegments
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (isFilled) {
                                        extended.savingsAccent
                                    } else {
                                        extended.hairlineRule.copy(alpha = 0.45f)
                                    },
                                ),
                        )
                    }
                }
                Text(
                    text = monthShort,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SavingsWalletSection(
    breakdown: SavingsWalletBreakdown,
    onNewGoal: () -> Unit,
    onDepositWallet: () -> Unit,
    onWithdrawWallet: () -> Unit,
    onAllocateGoal: (SavingsGoalProgress) -> Unit,
    onAddMoneyToGoal: (SavingsGoalProgress) -> Unit,
    onWithdrawFromGoal: (SavingsGoalProgress) -> Unit,
    onEditGoal: (SavingsGoalProgress) -> Unit,
) {
    val extended = PitakaThemeDefaults.colors

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = breakdown.wallet.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Real wallet balance",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = Money.formatPhp(breakdown.walletBalanceCentavos),
                style = PitakaAmountStyles.section,
                color = extended.savingsAccent,
            )
        }

        // Wallet-level transfer actions (real money in/out without needing a goal)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onDepositWallet,
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minHeight = 48.dp),
            ) {
                Text("Add money")
            }
            OutlinedButton(
                onClick = onWithdrawWallet,
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minHeight = 48.dp),
            ) {
                Text("Withdraw")
            }
        }

        // Always show Unallocated savings so real wallet balance == sum(goals) + unallocated
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.hairlineRule),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Unallocated savings",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (breakdown.goals.isEmpty()) {
                            "Not assigned to any goal yet. Create an alkansya goal to set part aside."
                        } else {
                            "Available to set aside for goals or withdraw"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = Money.formatPhp(breakdown.unallocatedCentavos),
                    style = PitakaAmountStyles.row,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        if (breakdown.goals.isEmpty()) {
            TextButton(
                onClick = onNewGoal,
                modifier = Modifier.sizeIn(minHeight = 48.dp),
            ) {
                Text("+ Create first goal in ${breakdown.wallet.name}")
            }
        } else {
            breakdown.goals.forEach { goalProgress ->
                GoalItemRow(
                    goalProgress = goalProgress,
                    parentWalletBalanceCentavos = breakdown.walletBalanceCentavos,
                    onAllocate = { onAllocateGoal(goalProgress) },
                    onAddMoney = { onAddMoneyToGoal(goalProgress) },
                    onWithdraw = { onWithdrawFromGoal(goalProgress) },
                    onEdit = { onEditGoal(goalProgress) },
                )
                HorizontalDivider(color = extended.hairlineRule)
            }
        }
    }
}

@Composable
private fun GoalItemRow(
    goalProgress: SavingsGoalProgress,
    parentWalletBalanceCentavos: Long,
    onAllocate: () -> Unit,
    onAddMoney: () -> Unit,
    onWithdraw: () -> Unit,
    onEdit: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlkansyaVessel(
                fillFraction = fillTargetFraction,
                hasTarget = hasTarget,
                isReached = isReached,
                reducedMotion = reducedMotion,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = goal.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = Money.formatPhp(goalProgress.allocatedCentavos),
                        style = PitakaAmountStyles.row,
                        color = extended.savingsAccent,
                    )
                }

                if (hasTarget) {
                    val rawPercent = ((goalProgress.allocatedCentavos.toDouble() / target!!.toDouble()) * 100.0).roundToInt()
                    val clampedProgress = (goalProgress.progressFraction ?: 0f).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { clampedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = extended.savingsAccent,
                        trackColor = extended.hairlineRule,
                    )
                    val statusText = if (isReached) {
                        "Goal reached ($rawPercent%) · Target ${Money.formatPhp(target)}"
                    } else {
                        "$rawPercent% of ${Money.formatPhp(target)}"
                    }
                    Text(
                        text = if (deadlineText != null) "$statusText · By $deadlineText" else statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = if (deadlineText != null) "No target amount · By $deadlineText" else "No target set",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(onClick = onAllocate, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                Text("Set aside")
            }
            TextButton(onClick = onAddMoney, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                Text("Add money")
            }
            TextButton(onClick = onWithdraw, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                Text("Withdraw")
            }
            TextButton(onClick = onEdit, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                Text("Edit")
            }
        }
    }
}

/**
 * Custom minimalist Alkansya (bamboo/coin vessel) visual that fills upward as savings grow.
 * Uses subtle coin-band strata, gauge ticks, and respects reduced-motion settings.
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
    val surfaceColor = MaterialTheme.colorScheme.surface
    val animatedFill by animateFloatAsState(
        targetValue = fillFraction.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            tween(durationMillis = 360, easing = FastOutSlowInEasing)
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

    Canvas(
        modifier = modifier
            .size(width = 48.dp, height = 60.dp)
            .semantics { contentDescription = a11yLabel },
    ) {
        val strokePx = 1.5.dp.toPx()
        val bodyLeft = 4.dp.toPx()
        val bodyTop = 10.dp.toPx()
        val bodyWidth = size.width - 8.dp.toPx()
        val bodyHeight = size.height - 14.dp.toPx()
        val corner = CornerRadius(10.dp.toPx(), 10.dp.toPx())

        // Base vessel interior
        drawRoundRect(
            color = surfaceColor,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = corner,
        )

        // Animated upward fill with subtle horizontal coin-stack strata
        val fillHeight = bodyHeight * animatedFill
        if (fillHeight > 0.5f) {
            val fillTop = bodyTop + (bodyHeight - fillHeight)
            clipRect(
                left = bodyLeft + strokePx,
                top = fillTop,
                right = bodyLeft + bodyWidth - strokePx,
                bottom = bodyTop + bodyHeight - strokePx,
            ) {
                drawRoundRect(
                    color = extended.savingsAccent.copy(alpha = if (isReached) 0.92f else 0.78f),
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyWidth, bodyHeight),
                    cornerRadius = corner,
                )
                // Horizontal coin-band strata lines
                val bandStep = 8.dp.toPx()
                var y = bodyTop + bodyHeight - bandStep
                while (y > fillTop + 2.dp.toPx()) {
                    drawLine(
                        color = surfaceColor.copy(alpha = 0.28f),
                        start = Offset(bodyLeft + 3.dp.toPx(), y),
                        end = Offset(bodyLeft + bodyWidth - 3.dp.toPx(), y),
                        strokeWidth = 1.dp.toPx(),
                    )
                    y -= bandStep
                }
            }
        }

        // Subtle gauge ticks on left wall (25%, 50%, 75%)
        listOf(0.25f, 0.5f, 0.75f).forEach { tick ->
            val tickY = bodyTop + bodyHeight * (1f - tick)
            drawLine(
                color = extended.hairlineRule,
                start = Offset(bodyLeft + 2.dp.toPx(), tickY),
                end = Offset(bodyLeft + 7.dp.toPx(), tickY),
                strokeWidth = 1.dp.toPx(),
            )
        }

        // Vessel outline (dashed when open-ended with no target, solid/accent when targeted)
        val outlineColor = if (isReached) extended.savingsAccent else extended.hairlineRule
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = corner,
            style = Stroke(
                width = strokePx,
                pathEffect = if (!hasTarget) {
                    PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx()), 0f)
                } else {
                    null
                },
            ),
        )

        // Coin slot centered above the vessel rim
        val slotWidth = 16.dp.toPx()
        val slotX = (size.width - slotWidth) / 2f
        val slotY = 4.dp.toPx()
        drawLine(
            color = if (isReached) extended.savingsAccent else extended.dotLeader,
            start = Offset(slotX, slotY),
            end = Offset(slotX + slotWidth, slotY),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoalEditorSheet(
    savingsWallets: List<SavingsWalletBreakdown>,
    initialWalletId: String?,
    existingGoal: SavingsGoalProgress?,
    onDismiss: () -> Unit,
    onCreate: suspend (walletId: String, name: String, targetCentavos: Long?, deadlineEpochDay: Long?) -> Result<Unit>,
    onUpdate: suspend (goalId: String, name: String, targetCentavos: Long?, deadlineEpochDay: Long?) -> Result<Unit>,
    onDelete: suspend (goalId: String, goalName: String) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val isEdit = existingGoal != null

    var selectedWalletId by rememberSaveable {
        mutableStateOf(initialWalletId ?: savingsWallets.firstOrNull()?.wallet?.id)
    }
    var name by rememberSaveable { mutableStateOf(existingGoal?.goal?.name.orEmpty()) }
    var targetInput by rememberSaveable {
        mutableStateOf(existingGoal?.goal?.targetCentavos?.let(::formatCentavosInput).orEmpty())
    }
    var dateInput by rememberSaveable {
        mutableStateOf(
            existingGoal?.goal?.deadlineEpochDay?.let { LocalDate.ofEpochDay(it).toString() }.orEmpty(),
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
                text = if (isEdit) "Edit goal" else "New savings goal",
                style = MaterialTheme.typography.titleLarge,
            )

            if (!isEdit && savingsWallets.size > 1) {
                Text(
                    text = "Savings wallet",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    savingsWallets.forEach { item ->
                        FilterChip(
                            selected = item.wallet.id == selectedWalletId,
                            onClick = { selectedWalletId = item.wallet.id },
                            label = { Text("${item.wallet.name} (${Money.formatPhp(item.walletBalanceCentavos)})") },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMessage = null
                },
                label = { Text("Goal name") },
                placeholder = { Text("e.g., Emergency fund, New laptop") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = targetInput,
                onValueChange = {
                    targetInput = it
                    errorMessage = null
                },
                label = { Text("Target amount (optional)") },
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
                label = { Text("Target date (optional, YYYY-MM-DD)") },
                placeholder = { Text("2027-06-30") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val today = remember { LocalDate.now() }
                FilterChip(
                    selected = dateInput.isBlank(),
                    onClick = {
                        dateInput = ""
                        errorMessage = null
                    },
                    label = { Text("No date") },
                )
                FilterChip(
                    selected = dateInput == today.plusMonths(3).toString(),
                    onClick = {
                        dateInput = today.plusMonths(3).toString()
                        errorMessage = null
                    },
                    label = { Text("+3 months") },
                )
                FilterChip(
                    selected = dateInput == today.plusMonths(6).toString(),
                    onClick = {
                        dateInput = today.plusMonths(6).toString()
                        errorMessage = null
                    },
                    label = { Text("+6 months") },
                )
                FilterChip(
                    selected = dateInput == today.plusYears(1).toString(),
                    onClick = {
                        dateInput = today.plusYears(1).toString()
                        errorMessage = null
                    },
                    label = { Text("+1 year") },
                )
            }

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
                    val trimmedName = name.trim()
                    if (trimmedName.isEmpty()) {
                        errorMessage = "Enter a goal name."
                        return@Button
                    }
                    val targetCentavos = if (targetInput.trim().isEmpty()) {
                        null
                    } else {
                        val parsed = Money.parsePesosToCentavos(targetInput)
                        if (parsed == null || parsed <= 0L) {
                            errorMessage = "Target amount must be greater than ₱0.00, or leave it blank."
                            return@Button
                        }
                        parsed
                    }
                    val deadlineEpochDay = if (dateInput.trim().isEmpty()) {
                        null
                    } else {
                        runCatching { LocalDate.parse(dateInput.trim()).toEpochDay() }.getOrElse {
                            errorMessage = "Use YYYY-MM-DD for the target date, or tap No date."
                            return@Button
                        }
                    }

                    isSaving = true
                    scope.launch {
                        val result = if (existingGoal != null) {
                            onUpdate(existingGoal.goal.id, trimmedName, targetCentavos, deadlineEpochDay)
                        } else {
                            val walletId = selectedWalletId
                            if (walletId == null) {
                                Result.failure(IllegalStateException("Select a savings wallet first."))
                            } else {
                                onCreate(walletId, trimmedName, targetCentavos, deadlineEpochDay)
                            }
                        }
                        result
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not save goal."
                                isSaving = false
                            }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp),
            ) {
                Text(if (isEdit) "Save changes" else "Create goal")
            }

            if (existingGoal != null) {
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 48.dp),
                ) {
                    Text(
                        text = "Delete goal",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showDeleteConfirm && existingGoal != null) {
        val parentName = savingsWallets.firstOrNull { it.wallet.id == existingGoal.goal.walletId }?.wallet?.name ?: "your savings wallet"
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${existingGoal.goal.name}?") },
            text = {
                Text(
                    "Its ${Money.formatPhp(existingGoal.allocatedCentavos)} will return to unallocated savings in $parentName. No real money or transaction history will be deleted.",
                )
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            onDelete(existingGoal.goal.id, existingGoal.goal.name)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not delete goal."
                                }
                        }
                    },
                ) {
                    Text("Delete goal", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllocateWithinSavingsSheet(
    wallet: SavingsWalletBreakdown,
    goal: SavingsGoalProgress,
    onDismiss: () -> Unit,
    onSave: suspend (goalId: String, amountCentavos: Long, direction: GoalAllocationDirection, note: String) -> Result<Unit>,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        AllocateWithinSavingsContent(
            wallet = wallet,
            goal = goal,
            onDismiss = onDismiss,
            onSave = onSave,
        )
    }
}

@Composable
internal fun AllocateWithinSavingsContent(
    wallet: SavingsWalletBreakdown,
    goal: SavingsGoalProgress,
    onDismiss: () -> Unit,
    onSave: suspend (goalId: String, amountCentavos: Long, direction: GoalAllocationDirection, note: String) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    var direction by rememberSaveable { mutableStateOf(GoalAllocationDirection.ALLOCATE) }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val availableCentavos = if (direction == GoalAllocationDirection.ALLOCATE) {
        wallet.unallocatedCentavos
    } else {
        goal.allocatedCentavos
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = goal.goal.name,
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = "Organizes money already in ${wallet.wallet.name}. Does not change your wallet balance or count as income or expense.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = direction == GoalAllocationDirection.ALLOCATE,
                onClick = {
                    direction = GoalAllocationDirection.ALLOCATE
                    errorMessage = null
                },
                label = { Text("Set aside") },
            )
            FilterChip(
                selected = direction == GoalAllocationDirection.RELEASE,
                onClick = {
                    direction = GoalAllocationDirection.RELEASE
                    errorMessage = null
                },
                label = { Text("Release") },
            )
        }

        Text(
            text = if (direction == GoalAllocationDirection.ALLOCATE) {
                "Unallocated available: ${Money.formatPhp(availableCentavos)}"
            } else {
                "In ${goal.goal.name}: ${Money.formatPhp(availableCentavos)}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minHeight = 48.dp),
            ) {
                Text("Cancel")
            }
            Button(
                enabled = !isSaving,
                onClick = {
                    val centavos = Money.parsePesosToCentavos(amountInput)
                    if (centavos == null || centavos <= 0L) {
                        errorMessage = "Enter an amount greater than ₱0.00."
                        return@Button
                    }
                    if (centavos > availableCentavos) {
                        errorMessage = if (direction == GoalAllocationDirection.ALLOCATE) {
                            "Only ${Money.formatPhp(availableCentavos)} unallocated in ${wallet.wallet.name}."
                        } else {
                            "Only ${Money.formatPhp(availableCentavos)} currently in ${goal.goal.name}."
                        }
                        return@Button
                    }
                    isSaving = true
                    scope.launch {
                        onSave(goal.goal.id, centavos, direction, note)
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not update goal allocation."
                                isSaving = false
                            }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minHeight = 48.dp),
            ) {
                Text("Save")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavingsTransferSheet(
    savingsWallet: SavingsWalletBreakdown,
    goal: SavingsGoalProgress?,
    isDeposit: Boolean,
    everydayWallets: List<WalletWithBalance>,
    onDismiss: () -> Unit,
    onSaveTransfer: suspend (
        fromWalletId: String,
        toWalletId: String,
        amountCentavos: Long,
        feeCentavos: Long,
        note: String,
        targetGoalId: String?,
        sourceGoalId: String?,
    ) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val extended = PitakaThemeDefaults.colors

    var counterpartWalletId by rememberSaveable {
        mutableStateOf(everydayWallets.firstOrNull()?.wallet?.id)
    }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var feeInput by rememberSaveable { mutableStateOf("0") }
    var note by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showLowBalanceWarning by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val counterpartWallet = everydayWallets.firstOrNull { it.wallet.id == counterpartWalletId }
    val parsedAmount = Money.parsePesosToCentavos(amountInput)
    val parsedFee = if (feeInput.trim().isEmpty()) 0L else Money.parsePesosToCentavos(feeInput)

    val title = when {
        isDeposit && goal != null -> "Add money to ${goal.goal.name}"
        isDeposit -> "Add money to ${savingsWallet.wallet.name}"
        goal != null -> "Withdraw from ${goal.goal.name}"
        else -> "Withdraw from ${savingsWallet.wallet.name}"
    }

    fun submit(ignoreLowBalanceWarning: Boolean) {
        val otherWallet = counterpartWallet
        if (otherWallet == null) {
            errorMessage = "Add an everyday wallet (like Cash or GCash) first to transfer real money."
            return
        }
        val amount = parsedAmount
        if (amount == null || amount <= 0L) {
            errorMessage = "Enter an amount greater than ₱0.00."
            return
        }
        val fee = parsedFee
        if (fee == null || fee < 0L) {
            errorMessage = "Enter a valid non-negative transfer fee."
            return
        }

        val sendingBalance = if (isDeposit) otherWallet.balanceCentavos else savingsWallet.walletBalanceCentavos
        val totalOut = amount + fee
        if (!ignoreLowBalanceWarning && totalOut > sendingBalance) {
            showLowBalanceWarning = true
            return
        }

        val fromId = if (isDeposit) otherWallet.wallet.id else savingsWallet.wallet.id
        val toId = if (isDeposit) savingsWallet.wallet.id else otherWallet.wallet.id
        val targetGoalId = if (isDeposit) goal?.goal?.id else null
        val sourceGoalId = if (!isDeposit) goal?.goal?.id else null

        isSaving = true
        scope.launch {
            onSaveTransfer(fromId, toId, amount, fee, note, targetGoalId, sourceGoalId)
                .onSuccess { onDismiss() }
                .onFailure { err ->
                    errorMessage = err.message ?: "Could not complete transfer."
                    showLowBalanceWarning = false
                    isSaving = false
                }
        }
    }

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
            Text(text = title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Recorded as a transfer, never as an expense or income (optional transfer fee is recorded under Transfer fees).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (everydayWallets.isEmpty()) {
                Text(
                    text = "No everyday wallet found. Add Cash or GCash in Wallets first.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                Text(
                    text = if (isDeposit) "From wallet" else "To wallet",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    everydayWallets.forEach { item ->
                        FilterChip(
                            selected = item.wallet.id == counterpartWalletId,
                            onClick = {
                                counterpartWalletId = item.wallet.id
                                showLowBalanceWarning = false
                                errorMessage = null
                            },
                            label = { Text("${item.wallet.name} (${Money.formatPhp(item.balanceCentavos)})") },
                        )
                    }
                }

                if (!isDeposit) {
                    val available = goal?.allocatedCentavos ?: savingsWallet.unallocatedCentavos
                    val label = if (goal != null) {
                        "Available in ${goal.goal.name}: ${Money.formatPhp(available)}"
                    } else {
                        "Unallocated available in ${savingsWallet.wallet.name}: ${Money.formatPhp(available)}"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        showLowBalanceWarning = false
                        errorMessage = null
                    },
                    label = { Text("Amount") },
                    prefix = { Text("₱ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = feeInput,
                    onValueChange = {
                        feeInput = it
                        showLowBalanceWarning = false
                        errorMessage = null
                    },
                    label = { Text("Transfer fee (optional)") },
                    prefix = { Text("₱ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("0" to "₱0", "15" to "₱15", "25" to "₱25").forEach { (value, label) ->
                        FilterChip(
                            selected = feeInput.trim() == value,
                            onClick = {
                                feeInput = value
                                showLowBalanceWarning = false
                                errorMessage = null
                            },
                            label = { Text(label) },
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (showLowBalanceWarning && parsedAmount != null && parsedFee != null && counterpartWallet != null) {
                    val senderName = if (isDeposit) counterpartWallet.wallet.name else savingsWallet.wallet.name
                    val senderBal = if (isDeposit) counterpartWallet.balanceCentavos else savingsWallet.walletBalanceCentavos
                    val totalOut = parsedAmount + parsedFee
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, extended.dueSoonWarning),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Total (${Money.formatPhp(totalOut)}) exceeds $senderName's current balance (${Money.formatPhp(senderBal)}).",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { showLowBalanceWarning = false },
                                    modifier = Modifier
                                        .weight(1f)
                                        .sizeIn(minHeight = 48.dp),
                                ) {
                                    Text("Edit amount")
                                }
                                Button(
                                    enabled = !isSaving,
                                    onClick = { submit(ignoreLowBalanceWarning = true) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .sizeIn(minHeight = 48.dp),
                                ) {
                                    Text("Save anyway")
                                }
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (!showLowBalanceWarning) {
                    Button(
                        enabled = !isSaving,
                        onClick = { submit(ignoreLowBalanceWarning = false) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 48.dp),
                    ) {
                        Text(if (isDeposit) "Confirm deposit" else "Confirm withdrawal")
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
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

private fun formatCentavosInput(centavos: Long): String {
    val pesos = centavos / 100L
    val cents = centavos % 100L
    return if (cents == 0L) pesos.toString() else "$pesos.${cents.toString().padStart(2, '0')}"
}
