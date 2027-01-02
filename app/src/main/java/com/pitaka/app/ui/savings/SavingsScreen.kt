package com.pitaka.app.ui.savings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.content.ContextCompat
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.ChallengeHomeSummary
import com.pitaka.app.domain.model.GoalAllocationDirection
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.SavingsGoalProgress
import com.pitaka.app.domain.model.SavingsMonthPoint
import com.pitaka.app.domain.model.SavingsOverview
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.challenge.AlkansyaChallengeJarEntryCard
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaLoadingState
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SecondaryButton
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.WalletIcon
import com.pitaka.app.ui.components.pitakaScreenContentPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.walletMaterialCraft
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val GoalDeadlineFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

private enum class SavingsSheetKind {
    CREATE_GOAL,
    EDIT_GOAL,
    ALLOCATE_GOAL,
    TRANSFER_MONEY,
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
    activeChallenge: ChallengeHomeSummary? = null,
    onOpenChallenge: () -> Unit = {},
    isLoading: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
    embedded: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val context = LocalContext.current
    val monthLabel = remember(currentMonth) {
        currentMonth.month.getDisplayName(TextStyle.FULL, Locale.US)
    }
    var sheetKindName by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetWalletId by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetIsDeposit by rememberSaveable { mutableStateOf(true) }
    var sheetAllowPickSavingsWallet by rememberSaveable { mutableStateOf(false) }

    fun closeSheet() {
        sheetKindName = null
        sheetWalletId = null
        sheetGoalId = null
        sheetAllowPickSavingsWallet = false
    }

    fun openCreateGoal(walletId: String?) {
        sheetKindName = SavingsSheetKind.CREATE_GOAL.name
        sheetWalletId = walletId
        sheetGoalId = null
    }

    fun openEditGoal(walletId: String, goalId: String) {
        sheetKindName = SavingsSheetKind.EDIT_GOAL.name
        sheetWalletId = walletId
        sheetGoalId = goalId
    }

    fun openAllocateGoal(walletId: String, goalId: String) {
        sheetKindName = SavingsSheetKind.ALLOCATE_GOAL.name
        sheetWalletId = walletId
        sheetGoalId = goalId
    }

    fun openTransfer(walletId: String, goalId: String?, isDeposit: Boolean, allowPickSavingsWallet: Boolean = false) {
        sheetKindName = SavingsSheetKind.TRANSFER_MONEY.name
        sheetWalletId = walletId
        sheetGoalId = goalId
        sheetIsDeposit = isDeposit
        sheetAllowPickSavingsWallet = allowPickSavingsWallet
    }

    var promptedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* non-blocking one-time request */ }

    fun requestNotificationPermissionIfNeeded() {
        if (
            !promptedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            promptedNotificationPermission = true
            runCatching {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val screenPadding = pitakaScreenContentPadding(
        basePadding = contentPadding,
        topExtra = if (embedded) 4.dp else 8.dp,
        bottomExtra = 16.dp,
    )

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = screenPadding,
    ) {
        if (!embedded) {
            item(key = "savings_header", contentType = "header") {
                ScreenTitle(title = "Savings")
            }
        }

        if (isLoading) {
            item(key = "savings_loading", contentType = "loading") {
                PitakaLoadingState("Loading savings…")
            }
            return@LazyColumn
        }

        if (savingsOverview.walletBreakdowns.isEmpty()) {
            item(key = "savings_no_wallets_empty", contentType = "empty") {
                Spacer(modifier = Modifier.height(12.dp))
                EmptyState(
                    title = "No savings wallets yet",
                    body = "Create a Savings wallet in Wallets to organize your goals.",
                    icon = Icons.Rounded.Savings,
                    actionLabel = "Open Wallets",
                    onAction = onOpenWallets,
                )
            }
            item(key = "savings_challenge_entry_empty", contentType = "challenge_entry") {
                Spacer(modifier = Modifier.height(14.dp))
                AlkansyaChallengeJarEntryCard(
                    activeChallenge = activeChallenge,
                    onOpenChallenge = onOpenChallenge,
                )
            }
        } else {
            item(key = "total_savings_hero", contentType = "hero") {
                val flow = savingsOverview.thisMonthFlow
                val firstWallet = savingsOverview.walletBreakdowns.first()
                val hero = extended.alkansyaHero
                val mintOnVault = hero.positiveAccent
                val subtleRule = hero.onSurface.copy(alpha = 0.16f)
                val allocRatio = if (savingsOverview.totalSavingsCentavos > 0L) {
                    (savingsOverview.totalAllocatedCentavos.toFloat() / savingsOverview.totalSavingsCentavos.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val allocPercent = (allocRatio * 100f).roundToInt()
                val animatedAlloc by animateFloatAsState(
                    targetValue = allocRatio,
                    animationSpec = if (reducedMotion) snap() else PitakaMotion.LiquidSettleSpring,
                    label = "savingsAllocBar",
                )

                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = hero.surface,
                    border = BorderStroke(1.dp, hero.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().walletMaterialCraft(WalletKind.SAVINGS, topOffset = 38.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val hasFlowBadge = flow.addedCentavos > 0L || flow.withdrawnCentavos > 0L
                            val netFlow = flow.addedCentavos - flow.withdrawnCentavos
                            val badgeText = when {
                                flow.addedCentavos == 0L -> "$monthLabel: ${Money.formatPhp(-flow.withdrawnCentavos)}"
                                flow.withdrawnCentavos == 0L -> "$monthLabel: +${Money.formatPhp(flow.addedCentavos)}"
                                else -> "$monthLabel: ${Money.formatPhp(netFlow, showSign = true)}"
                            }
                            val badgeColor = if (netFlow < 0L) hero.warningAccent else mintOnVault

                            if (largeFont) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Total savings",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = hero.onSurfaceMuted,
                                    )
                                    if (hasFlowBadge) {
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColor,
                                            modifier = Modifier
                                                .clip(MaterialTheme.shapes.extraSmall)
                                                .background(hero.badgeSurface)
                                                .padding(horizontal = 9.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Total savings",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = hero.onSurfaceMuted,
                                    )
                                    if (hasFlowBadge) {
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColor,
                                            modifier = Modifier
                                                .clip(MaterialTheme.shapes.extraSmall)
                                                .background(hero.badgeSurface)
                                                .padding(horizontal = 9.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                            RollingPesoText(
                                text = Money.formatPhp(savingsOverview.totalSavingsCentavos),
                                style = PitakaAmountStyles.hero,
                                color = hero.onSurface,
                                reducedMotion = reducedMotion,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(hero.track)
                                    .semantics {
                                        progressBarRangeInfo = ProgressBarRangeInfo(allocRatio, 0f..1f)
                                        contentDescription = "$allocPercent percent allocated to savings goals"
                                    }
                                    .drawBehind {
                                        val fillWidth = size.width * animatedAlloc
                                        if (fillWidth > 0.5f) {
                                            val radius = CornerRadius(size.height / 2f, size.height / 2f)
                                            drawRoundRect(
                                                color = mintOnVault,
                                                topLeft = Offset.Zero,
                                                size = Size(fillWidth, size.height),
                                                cornerRadius = radius,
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
                                    label = "In goals",
                                    value = Money.formatPhp(savingsOverview.totalAllocatedCentavos),
                                    labelColor = hero.onSurfaceMuted,
                                    valueColor = mintOnVault,
                                )
                                LabelValueRow(
                                    label = "Unallocated",
                                    value = Money.formatPhp(savingsOverview.totalUnallocatedCentavos),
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
                                        text = "In goals",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = hero.onSurfaceMuted,
                                    )
                                    Text(
                                        text = Money.formatPhp(savingsOverview.totalAllocatedCentavos),
                                        style = PitakaAmountStyles.row,
                                        color = mintOnVault,
                                        maxLines = 1,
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
                                        text = "Unallocated",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = hero.onSurfaceMuted,
                                    )
                                    Text(
                                        text = Money.formatPhp(savingsOverview.totalUnallocatedCentavos),
                                        style = PitakaAmountStyles.row,
                                        color = hero.onSurface,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (largeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton(
                            text = "Add goal",
                            onClick = { openCreateGoal(firstWallet.wallet.id) },
                        )
                        SecondaryButton(
                            text = "Deposit",
                            onClick = {
                                openTransfer(
                                    walletId = firstWallet.wallet.id,
                                    goalId = null,
                                    isDeposit = true,
                                    allowPickSavingsWallet = savingsOverview.walletBreakdowns.size > 1,
                                )
                            },
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PrimaryButton(
                            text = "Add goal",
                            onClick = { openCreateGoal(firstWallet.wallet.id) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        SecondaryButton(
                            text = "Deposit",
                            onClick = {
                                openTransfer(
                                    walletId = firstWallet.wallet.id,
                                    goalId = null,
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

            item(key = "savings_challenge_entry", contentType = "challenge_entry") {
                Spacer(modifier = Modifier.height(14.dp))
                AlkansyaChallengeJarEntryCard(
                    activeChallenge = activeChallenge,
                    onOpenChallenge = onOpenChallenge,
                )
            }

            val isSingleWallet = savingsOverview.walletBreakdowns.size == 1
            savingsOverview.walletBreakdowns.forEach { breakdown ->
                item(key = "wallet_header_${breakdown.wallet.id}", contentType = "wallet_header") {
                    if (isSingleWallet) {
                        Spacer(modifier = Modifier.height(14.dp))
                        SectionHeader(
                            title = breakdown.wallet.name,
                            actionLabel = "Withdraw",
                            onActionClick = { openTransfer(breakdown.wallet.id, null, isDeposit = false) },
                        )
                    } else {
                        Spacer(modifier = Modifier.height(16.dp))
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = extended.fill,
                            border = BorderStroke(1.dp, extended.divider),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PitakaListRow(
                                    title = breakdown.wallet.name,
                                    leading = { WalletIcon(WalletKind.SAVINGS) },
                                    trailing = {
                                        Text(
                                            text = Money.formatPhp(breakdown.walletBalanceCentavos),
                                            style = PitakaAmountStyles.section,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    contentPadding = PaddingValues(vertical = 4.dp),
                                )
                                LabelValueRow(
                                    label = "Unallocated savings",
                                    value = Money.formatPhp(breakdown.unallocatedCentavos),
                                    modifier = Modifier.padding(vertical = 2.dp),
                                )
                                PitakaDivider()
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    TextButton(
                                        onClick = { openTransfer(breakdown.wallet.id, null, isDeposit = true) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Deposit", color = MaterialTheme.colorScheme.primary)
                                    }
                                    TextButton(
                                        onClick = { openTransfer(breakdown.wallet.id, null, isDeposit = false) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Withdraw", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(
                                        onClick = { openCreateGoal(breakdown.wallet.id) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("New goal", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }

                if (breakdown.goals.isEmpty()) {
                    item(key = "wallet_empty_goals_${breakdown.wallet.id}", contentType = "wallet_empty") {
                        Spacer(modifier = Modifier.height(6.dp))
                        EmptyState(
                            title = "No goals in ${breakdown.wallet.name}",
                            body = "Set a target to fill your alkansya step by step.",
                            icon = Icons.Rounded.Savings,
                            actionLabel = "Create first goal",
                            onAction = { openCreateGoal(breakdown.wallet.id) },
                        )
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
                            onAllocate = { openAllocateGoal(breakdown.wallet.id, goalProgress.goal.id) },
                            onAddMoney = { openTransfer(breakdown.wallet.id, goalProgress.goal.id, isDeposit = true) },
                            onEdit = { openEditGoal(breakdown.wallet.id, goalProgress.goal.id) },
                        )
                        if (index < breakdown.goals.lastIndex) {
                            PitakaDivider()
                        }
                    }
                }
            }

            if (savingsOverview.growthHistory.isNotEmpty()) {
                item(key = "savings_growth_chart", contentType = "chart") {
                    Spacer(modifier = Modifier.height(20.dp))
                    PitakaDivider()
                    Spacer(modifier = Modifier.height(14.dp))
                    SavingsGrowthChart(
                        points = savingsOverview.growthHistory,
                        reducedMotion = reducedMotion,
                    )
                }
            }
        }
    }

    val activeKind = sheetKindName?.let { runCatching { SavingsSheetKind.valueOf(it) }.getOrNull() }
    val activeWallet = sheetWalletId?.let { id ->
        savingsOverview.walletBreakdowns.firstOrNull { it.wallet.id == id }
    }
    val activeGoal = if (activeWallet != null && sheetGoalId != null) {
        activeWallet.goals.firstOrNull { it.goal.id == sheetGoalId }
    } else null

    when (activeKind) {
        SavingsSheetKind.CREATE_GOAL -> {
            GoalEditorSheet(
                savingsWallets = savingsOverview.walletBreakdowns,
                initialWalletId = sheetWalletId,
                existingGoal = null,
                onDismiss = ::closeSheet,
                onCreate = { walletId, name, targetCentavos, deadlineEpochDay ->
                    val result = onCreateGoal(walletId, name, targetCentavos, deadlineEpochDay)
                    if (result.isSuccess && deadlineEpochDay != null) {
                        requestNotificationPermissionIfNeeded()
                    }
                    result
                },
                onUpdate = onUpdateGoal,
                onDelete = onDeleteGoal,
            )
        }

        SavingsSheetKind.EDIT_GOAL -> {
            if (activeWallet != null && activeGoal != null) {
                GoalEditorSheet(
                    savingsWallets = savingsOverview.walletBreakdowns,
                    initialWalletId = activeWallet.wallet.id,
                    existingGoal = activeGoal,
                    onDismiss = ::closeSheet,
                    onCreate = onCreateGoal,
                    onUpdate = { goalId, name, targetCentavos, deadlineEpochDay ->
                        val result = onUpdateGoal(goalId, name, targetCentavos, deadlineEpochDay)
                        if (result.isSuccess && deadlineEpochDay != null) {
                            requestNotificationPermissionIfNeeded()
                        }
                        result
                    },
                    onDelete = onDeleteGoal,
                )
            }
        }

        SavingsSheetKind.ALLOCATE_GOAL -> {
            if (activeWallet != null && activeGoal != null) {
                AllocateWithinSavingsSheet(
                    wallet = activeWallet,
                    goal = activeGoal,
                    onDismiss = ::closeSheet,
                    onSave = onAllocateWithinSavings,
                )
            }
        }

        SavingsSheetKind.TRANSFER_MONEY -> {
            if (activeWallet != null) {
                SavingsTransferSheet(
                    savingsWallet = activeWallet,
                    allSavingsWallets = if (sheetAllowPickSavingsWallet) savingsOverview.walletBreakdowns else listOf(activeWallet),
                    goal = activeGoal,
                    isDeposit = sheetIsDeposit,
                    everydayWallets = everydayWallets,
                    onDismiss = ::closeSheet,
                    onSaveTransfer = onTransferForSavings,
                )
            }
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
    val scrollState = rememberScrollState()

    val growthHeadline = remember(points) {
        if (points.size >= 2) {
            val delta = points.last().balanceCentavos - points.first().balanceCentavos
            val monthsCount = points.size
            when {
                delta > 0L -> "Grew +${Money.formatPhp(delta)} over $monthsCount months"
                delta < 0L -> "Down ${Money.formatPhp(delta)} over $monthsCount months"
                else -> "Steady at ${Money.formatPhp(points.last().balanceCentavos)}"
            }
        } else if (points.size == 1) {
            "Steady at ${Money.formatPhp(points.first().balanceCentavos)}"
        } else {
            "Monthly balance"
        }
    }

    LaunchedEffect(points.size) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Monthly balance",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SectionHeader(title = growthHeadline)
        }

        val activePoint = points.getOrNull(selectedIdx)
        if (activePoint != null) {
            val activeMonth = activePoint.yearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)
            LabelValueRow(
                label = "$activeMonth ${activePoint.yearMonth.year}",
                value = Money.formatPhp(activePoint.balanceCentavos),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .selectableGroup(),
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
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedIdx = idx
                            },
                        )
                        .semantics(mergeDescendants = true) {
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
                    val barRadiusPx = with(LocalDensity.current) { 6.dp.toPx() }
                    Box(
                        modifier = Modifier
                            .size(width = 28.dp, height = 64.dp)
                            .drawBehind {
                                val barHeight = size.height * animatedHeight
                                if (barHeight > 0.5f) {
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(0f, size.height - barHeight),
                                        size = Size(size.width, barHeight),
                                        cornerRadius = CornerRadius(barRadiusPx, barRadiusPx),
                                    )
                                }
                            },
                    )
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
    onEdit: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val goal = goalProgress.goal
    val target = goal.targetCentavos
    val deadlineText = remember(goal.deadlineEpochDay) {
        goal.deadlineEpochDay?.let { epochDay ->
            LocalDate.ofEpochDay(epochDay).format(GoalDeadlineFormatter)
        }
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
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Edit ${goal.name}",
                    onClick = onEdit,
                )
                .semantics(mergeDescendants = true) {
                    if (hasTarget) {
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            current = fillTargetFraction,
                            range = 0f..1f,
                        )
                    }
                }
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlkansyaVessel(
                fillFraction = fillTargetFraction,
                hasTarget = hasTarget,
                isReached = isReached,
                reducedMotion = reducedMotion,
                includeSemantics = false,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = goal.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = Money.formatPhp(goalProgress.allocatedCentavos),
                    style = PitakaAmountStyles.section,
                    color = if (isReached) extended.positive else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hasTarget) {
                    val rawPercent = ((goalProgress.allocatedCentavos.toDouble() / target!!.toDouble()) * 100.0).roundToInt()
                    val statusText = if (isReached) {
                        "Goal reached ($rawPercent%), ${Money.formatPhp(goalProgress.allocatedCentavos)} of ${Money.formatPhp(target)}"
                    } else {
                        "${Money.formatPhp(goalProgress.allocatedCentavos)} of ${Money.formatPhp(target)} ($rawPercent%)"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isReached) extended.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "No target set",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (deadlineText != null) {
                    Text(
                        text = "Target date: $deadlineText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = onAddMoney,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Add money", style = MaterialTheme.typography.labelLarge)
            }
            TextButton(
                onClick = onAllocate,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Set aside", color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

internal const val ALKANSYA_LIQUID_FILL_ALPHA = 0.44f

internal fun shouldDrawAlkansyaMeniscus(clampedFill: Float): Boolean =
    clampedFill in 0.02f..0.98f

/**
 * Sculpted fillable Alkansya coin-bank vessel with spring-animated liquid level,
 * gentle meniscus curve, coin slot on top, and 25% / 50% / 75% milestone notches.
 * Collapses smoothly under reduced motion and preserves TalkBack semantics.
 */
@Composable
internal fun AlkansyaVessel(
    fillFraction: Float,
    hasTarget: Boolean,
    isReached: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    includeSemantics: Boolean = true,
) {
    val extended = PitakaThemeDefaults.colors
    val primaryColor = MaterialTheme.colorScheme.primary
    val animatedFill by animateFloatAsState(
        targetValue = fillFraction.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) snap() else PitakaMotion.LiquidSettleSpring,
        label = "alkansyaFill",
    )

    val percentText = "${(fillFraction.coerceIn(0f, 1f) * 100f).roundToInt()}%"
    val a11yLabel = when {
        isReached -> "Alkansya goal reached"
        hasTarget -> "Alkansya $percentText full"
        fillFraction > 0f -> "Open-ended alkansya with savings"
        else -> "Empty alkansya"
    }
    val liquidColor = if (isReached) extended.positive else primaryColor
    val vesselBg = extended.control
    val shellBorder = if (isReached) extended.positive else extended.alkansyaClay.copy(alpha = 0.90f)
    val slotColor = extended.alkansyaClay
    val vesselPath = remember { Path() }
    val liquidPath = remember { Path() }
    val meniscusPath = remember { Path() }
    val checkPath = remember { Path() }

    Canvas(
        modifier = modifier
            .size(width = 68.dp, height = 72.dp)
            .then(
                if (includeSemantics) {
                    Modifier.semantics { contentDescription = a11yLabel }
                } else {
                    Modifier.clearAndSetSemantics {}
                },
            ),
    ) {
        val strokeW = 2.2.dp.toPx()
        val capH = 6.dp.toPx()
        val bodyTop = capH + 2.5.dp.toPx()
        val bodyBottom = size.height - strokeW
        val bodyLeft = strokeW
        val bodyRight = size.width - strokeW
        val bodyW = bodyRight - bodyLeft
        val bodyH = (bodyBottom - bodyTop).coerceAtLeast(1f)
        val bodyCorner = CornerRadius(18.dp.toPx(), 18.dp.toPx())

        val lidW = bodyW * 0.54f
        val lidLeft = (size.width - lidW) * 0.5f
        drawRoundRect(
            color = slotColor.copy(alpha = 0.28f),
            topLeft = Offset(lidLeft, 1.dp.toPx()),
            size = Size(lidW, capH),
            cornerRadius = CornerRadius(capH / 2f, capH / 2f),
        )
        drawLine(
            color = slotColor,
            start = Offset(lidLeft + lidW * 0.24f, capH * 0.58f),
            end = Offset(lidLeft + lidW * 0.76f, capH * 0.58f),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round,
        )

        vesselPath.rewind()
        vesselPath.addRoundRect(
            RoundRect(
                rect = Rect(bodyLeft, bodyTop, bodyRight, bodyBottom),
                cornerRadius = bodyCorner,
            ),
        )

        drawPath(path = vesselPath, color = vesselBg)

        val clampedFill = if (isReached) 1f else animatedFill.coerceIn(0f, 1f)
        if (clampedFill > 0.01f) {
            clipPath(vesselPath) {
                val fillTop = bodyBottom - bodyH * clampedFill
                val waveAmp = if (clampedFill in 0.06f..0.94f) 3.dp.toPx() else 0f
                liquidPath.rewind()
                liquidPath.moveTo(bodyLeft, bodyBottom)
                liquidPath.lineTo(bodyLeft, fillTop)
                liquidPath.quadraticTo(
                    bodyLeft + bodyW * 0.25f,
                    fillTop - waveAmp,
                    bodyLeft + bodyW * 0.5f,
                    fillTop,
                )
                liquidPath.quadraticTo(
                    bodyLeft + bodyW * 0.75f,
                    fillTop + waveAmp,
                    bodyRight,
                    fillTop,
                )
                liquidPath.lineTo(bodyRight, bodyBottom)
                liquidPath.close()
                drawPath(path = liquidPath, color = liquidColor.copy(alpha = ALKANSYA_LIQUID_FILL_ALPHA))
                if (shouldDrawAlkansyaMeniscus(clampedFill)) {
                    meniscusPath.rewind()
                    meniscusPath.moveTo(bodyLeft, fillTop)
                    meniscusPath.quadraticTo(bodyLeft + bodyW * 0.25f, fillTop - waveAmp, bodyLeft + bodyW * 0.5f, fillTop)
                    meniscusPath.quadraticTo(bodyLeft + bodyW * 0.75f, fillTop + waveAmp, bodyRight, fillTop)
                    drawPath(
                        path = meniscusPath,
                        color = liquidColor,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
        }

        for (i in 1..3) {
            val y = bodyBottom - bodyH * (i * 0.25f)
            val notchLen = if (i == 2) 9.dp.toPx() else 6.dp.toPx()
            drawLine(
                color = shellBorder.copy(alpha = 0.72f),
                start = Offset(bodyRight - notchLen - 2.dp.toPx(), y),
                end = Offset(bodyRight - 2.dp.toPx(), y),
                strokeWidth = 1.25.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        drawPath(
            path = vesselPath,
            color = shellBorder,
            style = Stroke(width = strokeW),
        )

        if (isReached) {
            checkPath.rewind()
            checkPath.moveTo(bodyLeft + bodyW * 0.28f, bodyTop + bodyH * 0.54f)
            checkPath.lineTo(bodyLeft + bodyW * 0.44f, bodyTop + bodyH * 0.69f)
            checkPath.lineTo(bodyLeft + bodyW * 0.73f, bodyTop + bodyH * 0.36f)
            drawPath(
                path = checkPath,
                color = liquidColor,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}


internal fun formatCompactPesos(centavos: Long): String {
    val sign = if (centavos < 0L) "-" else ""
    val pesos = abs(centavos) / 100.0
    return when {
        pesos >= 1_000_000.0 -> String.format(Locale.US, "%s₱%.1fM", sign, pesos / 1_000_000.0)
        pesos >= 1_000.0 -> {
            val k = pesos / 1_000.0
            if (k % 1.0 == 0.0) String.format(Locale.US, "%s₱%.0fk", sign, k)
            else String.format(Locale.US, "%s₱%.1fk", sign, k)
        }
        else -> String.format(Locale.US, "%s₱%.0f", sign, pesos)
    }
}
