package com.pitaka.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.RecentTransaction
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.UpcomingDueItem
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.ToneIcon
import com.pitaka.app.ui.components.WalletIcon
import com.pitaka.app.ui.components.billIcon
import com.pitaka.app.ui.components.displayLabel
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.tactilePress
import com.pitaka.app.ui.theme.CategoryTone
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaExtendedColors
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private const val HOME_RECENT_LIMIT = 5
private val OverviewCardShape = RoundedCornerShape(20.dp)
private val HeaderActionShape = RoundedCornerShape(12.dp)
private val ShortDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

@Composable
fun HomeScreen(
    state: HomeUiState,
    contentPadding: PaddingValues,
    onOpenWallets: () -> Unit,
    onOpenSavingsTab: () -> Unit,
    onOpenBillsUtangTab: () -> Unit,
    onOpenHistoryTab: () -> Unit,
    onOpenSetupBalances: () -> Unit,
    onOpenQuickAddExpense: () -> Unit,
    onOpenThemeDialog: () -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
    onDismissBackupReminder: () -> Unit = {},
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val haptics = LocalHapticFeedback.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val monthLabel = remember(state.currentMonth) {
        state.currentMonth.month.getDisplayName(TextStyle.FULL, Locale.US)
    }

    var maskBalances by rememberSaveable { mutableStateOf(false) }
    var inspectingRow by remember { mutableStateOf<RecentTransaction?>(null) }

    val topUpcoming = remember(state.upcomingItems) { state.upcomingItems.take(3) }
    val recentPreview = remember(state.recentTransactions) {
        state.recentTransactions.take(HOME_RECENT_LIMIT)
    }
    // Show everyday wallets in the strip so Savings (already featured in the Overview Card) is not duplicated.
    val stripWallets = remember(state.wallets) {
        state.everydayWallets.ifEmpty { state.wallets }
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
        item(key = "home_header", contentType = "header") {
            HomeTopBar(
                themeMode = state.themeMode,
                reducedMotion = reducedMotion,
                extended = extended,
                onOpenThemeDialog = onOpenThemeDialog,
                onOpenSettings = onOpenSettings,
            )
        }

        if (state.showBackupReminder) {
            item(key = "backup_reminder_banner", contentType = "banner") {
                Spacer(modifier = Modifier.height(10.dp))
                BackupReminderBanner(
                    largeFont = largeFont,
                    extended = extended,
                    onOpenSettings = onOpenSettings,
                    onDismiss = onDismissBackupReminder,
                )
            }
        }

        item(key = "home_overview_card", contentType = "overview_card") {
            Spacer(modifier = Modifier.height(14.dp))
            PitakaOverviewCard(
                monthLabel = monthLabel,
                year = state.currentMonth.year,
                everydayCentavos = state.overview.everydayTotalCentavos,
                savingsCentavos = state.overview.totalSavingsCentavos,
                totalMoneyCentavos = state.overview.totalMoneyCentavos,
                monthIncomeCentavos = state.overview.monthlySummary.incomeCentavos,
                monthExpenseCentavos = state.overview.monthlySummary.expenseCentavos,
                monthNetCentavos = state.overview.monthlySummary.netCentavos,
                maskBalances = maskBalances,
                reducedMotion = reducedMotion,
                largeFont = largeFont,
                extended = extended,
                haptics = haptics,
                onToggleMask = { maskBalances = !maskBalances },
                onOpenWallets = onOpenWallets,
                onOpenSavingsTab = onOpenSavingsTab,
                onOpenHistoryTab = onOpenHistoryTab,
            )
        }

        if (state.isFirstTimeEmpty) {
            item(key = "first_time_setup", contentType = "setup") {
                Spacer(modifier = Modifier.height(20.dp))
                FirstTimeSetupCard(
                    extended = extended,
                    onOpenSetupBalances = onOpenSetupBalances,
                )
            }
        } else if (stripWallets.isNotEmpty()) {
            item(key = "home_wallets_strip", contentType = "wallet_deck") {
                Spacer(modifier = Modifier.height(24.dp))
                SectionHeader(
                    title = "Wallets",
                    actionLabel = "Manage",
                    onActionClick = onOpenWallets,
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = stripWallets,
                        key = { it.wallet.id },
                        contentType = { it.wallet.kind },
                    ) { walletItem ->
                        HomeWalletSlip(
                            item = walletItem,
                            maskBalances = maskBalances,
                            reducedMotion = reducedMotion,
                            extended = extended,
                            onClick = onOpenWallets,
                        )
                    }
                }
            }
        }

        if (topUpcoming.isEmpty()) {
            item(key = "upcoming_clear_strip", contentType = "upcoming_clear") {
                Spacer(modifier = Modifier.height(20.dp))
                UpcomingClearStrip(
                    extended = extended,
                    largeFont = largeFont,
                    onOpenBillsUtangTab = onOpenBillsUtangTab,
                )
            }
        } else {
            item(key = "upcoming_header", contentType = "section_header") {
                Spacer(modifier = Modifier.height(24.dp))
                SectionHeader(
                    title = "Upcoming (${state.upcomingItems.size})",
                    actionLabel = "See all",
                    onActionClick = onOpenBillsUtangTab,
                )
            }
            itemsIndexed(
                items = topUpcoming,
                key = { _, item -> "upcoming_${item.id}" },
                contentType = { _, _ -> "upcoming_row" },
            ) { index, item ->
                UpcomingRow(
                    item = item,
                    todayEpochDay = todayEpochDay,
                    maskBalances = maskBalances,
                    extended = extended,
                    onClick = onOpenBillsUtangTab,
                )
                if (index < topUpcoming.lastIndex) {
                    PitakaDivider(startIndent = 54.dp)
                }
            }
        }

        item(key = "recent_header", contentType = "section_header") {
            Spacer(modifier = Modifier.height(24.dp))
            SectionHeader(
                title = "Recent",
                actionLabel = if (state.recentTransactions.isNotEmpty()) "See all" else null,
                onActionClick = onOpenHistoryTab,
            )
        }

        if (recentPreview.isEmpty()) {
            item(key = "recent_empty", contentType = "recent_empty") {
                EmptyState(
                    title = "No entries yet",
                    body = "Tap Add below to record your first expense or income.",
                    actionLabel = if (!state.isFirstTimeEmpty) "Log expense" else null,
                    onAction = if (!state.isFirstTimeEmpty) onOpenQuickAddExpense else null,
                )
            }
        } else {
            itemsIndexed(
                items = recentPreview,
                key = { _, row -> "recent_${row.id}" },
                contentType = { _, _ -> "recent_row" },
            ) { index, row ->
                SwipeableRecentActivityRow(
                    row = row,
                    maskBalances = maskBalances,
                    extended = extended,
                    haptics = haptics,
                    onInspect = { inspectingRow = row },
                    onDelete = { onDeleteTransaction(row.id) },
                )
                if (index < recentPreview.lastIndex) {
                    PitakaDivider(startIndent = 54.dp)
                }
            }
        }
    }

    val selectedRow = inspectingRow
    if (selectedRow != null) {
        RecentEntryActionSheet(
            row = selectedRow,
            maskBalances = maskBalances,
            extended = extended,
            onDismiss = { inspectingRow = null },
            onOpenHistory = {
                inspectingRow = null
                onOpenHistoryTab()
            },
            onDelete = {
                inspectingRow = null
                onDeleteTransaction(selectedRow.id)
            },
        )
    }
}

@Composable
private fun HomeTopBar(
    themeMode: ThemeMode,
    reducedMotion: Boolean,
    extended: PitakaExtendedColors,
    onOpenThemeDialog: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Pitaka",
            style = PitakaAmountStyles.brandWordmark,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(HeaderActionShape)
                    .background(extended.fill)
                    .clickable(role = Role.Button, onClick = onOpenThemeDialog),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = themeMode,
                    transitionSpec = {
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                        }
                    },
                    label = "themeIconSwap",
                ) { mode ->
                    val icon = when (mode) {
                        ThemeMode.DARK -> Icons.Outlined.DarkMode
                        ThemeMode.LIGHT -> Icons.Outlined.LightMode
                        ThemeMode.SYSTEM -> Icons.Outlined.Tune
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = "Change appearance theme",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(HeaderActionShape)
                    .background(extended.fill)
                    .clickable(role = Role.Button, onClick = onOpenSettings),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Open settings",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun PitakaOverviewCard(
    monthLabel: String,
    year: Int,
    everydayCentavos: Long,
    savingsCentavos: Long,
    totalMoneyCentavos: Long,
    monthIncomeCentavos: Long,
    monthExpenseCentavos: Long,
    monthNetCentavos: Long,
    maskBalances: Boolean,
    reducedMotion: Boolean,
    largeFont: Boolean,
    extended: PitakaExtendedColors,
    haptics: HapticFeedback,
    onToggleMask: () -> Unit,
    onOpenWallets: () -> Unit,
    onOpenSavingsTab: () -> Unit,
    onOpenHistoryTab: () -> Unit,
) {
    val cardColors = extended.overviewCard
    val balanceInteraction = remember { MutableInteractionSource() }
    val incomeText = if (maskBalances) "••••" else Money.formatPhp(monthIncomeCentavos, showSign = true)
    val expenseText = if (maskBalances) {
        "••••"
    } else if (monthExpenseCentavos > 0L) {
        Money.formatPhp(-monthExpenseCentavos)
    } else {
        Money.formatPhp(0L)
    }
    val netText = if (maskBalances) "••••" else Money.formatPhp(monthNetCentavos, showSign = true)
    val netColor = when {
        monthNetCentavos > 0L -> extended.positive
        monthNetCentavos < 0L -> extended.negative
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = OverviewCardShape,
        color = cardColors.surface,
        border = BorderStroke(1.dp, cardColors.border),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top chamber: period label, privacy toggle, hero balance, and proportional split bar.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = "Total balance",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "$monthLabel $year",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleMask()
                        },
                    ) {
                        Icon(
                            imageVector = if (maskBalances) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (maskBalances) "Show balances" else "Hide balances",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp, top = 6.dp, bottom = 14.dp)
                        .tactilePress(
                            interactionSource = balanceInteraction,
                            pressedScale = 0.985f,
                            reducedMotion = reducedMotion,
                        )
                        .clickable(
                            interactionSource = balanceInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onOpenWallets,
                        ),
                ) {
                    RollingPesoText(
                        text = if (maskBalances) "₱ ••••••" else Money.formatPhp(totalMoneyCentavos),
                        style = PitakaAmountStyles.heroDisplay,
                        color = MaterialTheme.colorScheme.onSurface,
                        reducedMotion = reducedMotion || maskBalances,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Box(modifier = Modifier.padding(end = 8.dp)) {
                    EverydaySavingsSplitBar(
                        everydayCentavos = everydayCentavos,
                        savingsCentavos = savingsCentavos,
                        maskBalances = maskBalances,
                        reducedMotion = reducedMotion,
                        trackColor = cardColors.track,
                        everydayColor = MaterialTheme.colorScheme.primary,
                        savingsColor = extended.positive,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(cardColors.border),
            )

            // Middle ledger split: Everyday wallets | Savings (Alkansya).
            if (largeFont) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OverviewSplitCell(
                        label = "Everyday wallets",
                        value = if (maskBalances) "₱ ••••" else Money.formatPhp(everydayCentavos),
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        onClick = onOpenWallets,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(cardColors.border),
                    )
                    OverviewSplitCell(
                        label = "Savings (Alkansya)",
                        value = if (maskBalances) "₱ ••••" else Money.formatPhp(savingsCentavos),
                        valueColor = extended.positive,
                        onClick = onOpenSavingsTab,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                ) {
                    OverviewSplitCell(
                        label = "Everyday wallets",
                        value = if (maskBalances) "₱ ••••" else Money.formatPhp(everydayCentavos),
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        onClick = onOpenWallets,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(cardColors.border),
                    )
                    OverviewSplitCell(
                        label = "Savings (Alkansya)",
                        value = if (maskBalances) "₱ ••••" else Money.formatPhp(savingsCentavos),
                        valueColor = extended.positive,
                        onClick = onOpenSavingsTab,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(cardColors.border),
            )

            // Stepped tonal monthly cash-flow footer band (taps into History).
            if (largeFont) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardColors.footerSurface)
                        .clickable(role = Role.Button, onClick = onOpenHistoryTab)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HeroFlowRow("In", incomeText, extended.positive)
                    HeroFlowRow("Out", expenseText, MaterialTheme.colorScheme.onSurface)
                    HeroFlowRow("Month net", netText, netColor)
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardColors.footerSurface)
                        .clickable(role = Role.Button, onClick = onOpenHistoryTab)
                        .heightIn(min = 58.dp)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeroFlowColumn(
                        label = "In",
                        value = incomeText,
                        valueColor = extended.positive,
                        alignment = Alignment.Start,
                        modifier = Modifier.weight(1f),
                    )
                    HeroFlowColumn(
                        label = "Out",
                        value = expenseText,
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        alignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    )
                    HeroFlowColumn(
                        label = "Month net",
                        value = netText,
                        valueColor = netColor,
                        alignment = Alignment.End,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun EverydaySavingsSplitBar(
    everydayCentavos: Long,
    savingsCentavos: Long,
    maskBalances: Boolean,
    reducedMotion: Boolean,
    trackColor: Color,
    everydayColor: Color,
    savingsColor: Color,
) {
    val safeEveryday = everydayCentavos.coerceAtLeast(0L)
    val safeSavings = savingsCentavos.coerceAtLeast(0L)
    val combined = safeEveryday + safeSavings
    val targetEverydayRatio = if (combined > 0L && !maskBalances) {
        (safeEveryday.toFloat() / combined.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val targetSavingsRatio = if (combined > 0L && !maskBalances) {
        (safeSavings.toFloat() / combined.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val animatedEveryday by animateFloatAsState(
        targetValue = targetEverydayRatio,
        animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo),
        label = "everydaySplitRatio",
    )
    val animatedSavings by animateFloatAsState(
        targetValue = targetSavingsRatio,
        animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo),
        label = "savingsSplitRatio",
    )

    val everydayPct = (targetEverydayRatio * 100f).roundToInt()
    val savingsPct = (targetSavingsRatio * 100f).roundToInt()
    val description = when {
        maskBalances -> "Balance allocation hidden"
        combined <= 0L -> "No balance allocated yet"
        else -> "Balance split: $everydayPct% everyday wallets, $savingsPct% savings"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(trackColor)
            .semantics { contentDescription = description }
            .drawWithCache {
                val gapPx = 3.dp.toPx()
                val radius = CornerRadius(size.height / 2f)
                onDrawBehind {
                    val hasBoth = animatedEveryday > 0.01f && animatedSavings > 0.01f
                    val availableWidth = if (hasBoth) (size.width - gapPx).coerceAtLeast(0f) else size.width
                    val everydayWidth = availableWidth * animatedEveryday
                    val savingsWidth = availableWidth * animatedSavings

                    if (everydayWidth > 0.5f) {
                        drawRoundRect(
                            color = everydayColor,
                            topLeft = Offset.Zero,
                            size = Size(everydayWidth, size.height),
                            cornerRadius = radius,
                        )
                    }
                    if (savingsWidth > 0.5f) {
                        val startX = if (hasBoth) everydayWidth + gapPx else 0f
                        drawRoundRect(
                            color = savingsColor,
                            topLeft = Offset(startX, 0f),
                            size = Size(savingsWidth, size.height),
                            cornerRadius = radius,
                        )
                    }
                }
            },
    )
}

@Composable
private fun OverviewSplitCell(
    label: String,
    value: String,
    valueColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .heightIn(min = 60.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
private fun HeroFlowColumn(
    label: String,
    value: String,
    valueColor: Color,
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
private fun HeroFlowRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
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
private fun FirstTimeSetupCard(
    extended: PitakaExtendedColors,
    onOpenSetupBalances: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = extended.fill,
        border = BorderStroke(1.dp, extended.divider),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Starting balances",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Enter what is in your cash and e-wallets now. Not counted as income.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PrimaryButton(
                text = "Set balances",
                onClick = onOpenSetupBalances,
            )
        }
    }
}

@Composable
private fun HomeWalletSlip(
    item: WalletWithBalance,
    maskBalances: Boolean,
    reducedMotion: Boolean,
    extended: PitakaExtendedColors,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        color = extended.fill,
        border = BorderStroke(1.dp, extended.divider),
        modifier = Modifier
            .widthIn(min = 152.dp, max = 208.dp)
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.97f,
                reducedMotion = reducedMotion,
            )
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WalletIcon(kind = item.wallet.kind, size = 32.dp)
                Text(
                    text = item.wallet.kind.displayLabel(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.wallet.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (maskBalances) "₱ ••••" else Money.formatPhp(item.balanceCentavos),
                    style = PitakaAmountStyles.row,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun UpcomingClearStrip(
    extended: PitakaExtendedColors,
    largeFont: Boolean,
    onOpenBillsUtangTab: () -> Unit,
) {
    val contentModifier = Modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .background(extended.fill)
        .clickable(role = Role.Button, onClick = onOpenBillsUtangTab)
        .padding(horizontal = 14.dp, vertical = 10.dp)

    if (largeFont) {
        Column(
            modifier = contentModifier.semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.EventAvailable,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "No bills or utang due soon",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "Open Bills & Utang",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    } else {
        Row(
            modifier = contentModifier
                .heightIn(min = 52.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.EventAvailable,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "No bills or utang due soon",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Bills & Utang",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BackupReminderBanner(
    largeFont: Boolean,
    extended: PitakaExtendedColors,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (largeFont) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(extended.warningContainer)
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Backup due. Save a copy off this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.sizeIn(minHeight = 48.dp),
                ) {
                    Text("Backup")
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss backup reminder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(extended.warningContainer)
                .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Backup due. Save a copy off this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.sizeIn(minHeight = 48.dp),
            ) {
                Text("Backup")
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Dismiss backup reminder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun UpcomingRow(
    item: UpcomingDueItem,
    todayEpochDay: Long,
    maskBalances: Boolean,
    extended: PitakaExtendedColors,
    onClick: () -> Unit,
) {
    val diff = item.dueEpochDay - todayEpochDay
    val isOverdue = diff < 0L
    val isSoon = diff in 0L..1L
    val dueLabel = when {
        diff < 0L -> "Overdue ${-diff}d"
        diff == 0L -> "Today"
        diff == 1L -> "Tomorrow"
        else -> "In ${diff}d"
    }
    val icon = if (item.isBill) billIcon() else Icons.Rounded.Handshake
    val tone = when {
        isOverdue -> CategoryTone(extended.negative, extended.negativeContainer)
        isSoon -> CategoryTone(extended.warning, extended.warningContainer)
        !item.isBill -> extended.categoryTone(6)
        else -> extended.categoryTone(0)
    }
    val subtitleColor = when {
        isOverdue -> extended.negative
        isSoon -> extended.warning
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    PitakaListRow(
        title = item.title,
        subtitle = "$dueLabel, ${item.subtitle}",
        subtitleColor = subtitleColor,
        onClick = onClick,
        leading = { ToneIcon(icon = icon, tone = tone) },
        trailing = {
            Text(
                text = if (maskBalances) "••••" else Money.formatPhp(item.amountCentavos),
                style = PitakaAmountStyles.row,
                color = if (isOverdue) extended.negative else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableRecentActivityRow(
    row: RecentTransaction,
    maskBalances: Boolean,
    extended: PitakaExtendedColors,
    haptics: HapticFeedback,
    onInspect: () -> Unit,
    onDelete: () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState()

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        onDismiss = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onDelete()
            }
        },
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(extended.negativeContainer)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = extended.negative,
                    modifier = Modifier.size(22.dp),
                )
            }
        },
    ) {
        RecentActivityRow(
            row = row,
            maskBalances = maskBalances,
            extended = extended,
            onInspect = onInspect,
            onDelete = onDelete,
        )
    }
}

@Composable
private fun RecentActivityRow(
    row: RecentTransaction,
    maskBalances: Boolean,
    extended: PitakaExtendedColors,
    onInspect: () -> Unit,
    onDelete: () -> Unit,
) {
    val title = recentEntryTitle(row)
    val signedAmount = recentEntrySignedAmount(row)
    val amountColor = when (row.type) {
        TransactionType.INCOME -> extended.positive
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val subtitle = remember(row.walletName, row.occurredAtMillis, row.note) {
        buildString {
            append(row.walletName)
            append(", ")
            append(formatShortDate(row.occurredAtMillis))
            if (row.note.isNotBlank()) {
                append(", ")
                append(row.note)
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .clickable(role = Role.Button, onClick = onInspect)
            .semantics(mergeDescendants = true) {
                customActions = listOf(
                    CustomAccessibilityAction("Delete $title entry") {
                        onDelete()
                        true
                    },
                )
            }
            .heightIn(min = 64.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryIcon(
            categoryName = row.categoryName ?: title,
            transactionType = row.type,
            size = 40.dp,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Text(
            text = if (maskBalances) "••••" else Money.formatPhp(signedAmount, showSign = row.type == TransactionType.INCOME),
            style = PitakaAmountStyles.row,
            color = amountColor,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecentEntryActionSheet(
    row: RecentTransaction,
    maskBalances: Boolean,
    extended: PitakaExtendedColors,
    onDismiss: () -> Unit,
    onOpenHistory: () -> Unit,
    onDelete: () -> Unit,
) {
    val title = recentEntryTitle(row)
    val signedAmount = recentEntrySignedAmount(row)
    val amountText = if (maskBalances) {
        "₱ ••••"
    } else {
        Money.formatPhp(signedAmount, showSign = row.type == TransactionType.INCOME)
    }
    val dateLabel = formatShortDate(row.occurredAtMillis)

    PitakaModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = ScreenPadding)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CategoryIcon(
                    categoryName = row.categoryName ?: title,
                    transactionType = row.type,
                    size = 44.dp,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${row.walletName}, $dateLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = amountText,
                    style = PitakaAmountStyles.section,
                    color = if (row.type == TransactionType.INCOME) {
                        extended.positive
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                )
            }

            if (row.note.isNotBlank()) {
                Text(
                    text = row.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = "View in History",
                    onClick = onOpenHistory,
                )
                OutlinedButton(
                    onClick = onDelete,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, extended.negative),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.negative),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                ) {
                    Text(
                        text = "Delete entry",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

private fun recentEntryTitle(row: RecentTransaction): String = when (row.type) {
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

private fun recentEntrySignedAmount(row: RecentTransaction): Long = when (row.type) {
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

private fun formatShortDate(epochMillis: Long): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(ShortDateFormatter)
    }
}
