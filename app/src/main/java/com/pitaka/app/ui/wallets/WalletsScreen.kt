package com.pitaka.app.ui.wallets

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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.LabelValueRow
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaLoadingState
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.clearFocusOnDone
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SecondaryButton
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.WalletIcon
import com.pitaka.app.ui.components.displayLabel
import com.pitaka.app.ui.components.passbookSpineCraft
import com.pitaka.app.ui.components.pitakaScreenContentPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.tactilePress
import com.pitaka.app.ui.components.walletKindIcon
import com.pitaka.app.ui.components.walletMaterialCraft
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun WalletsScreen(
    state: WalletsUiState,
    onBack: () -> Unit,
    onOpenTransfer: () -> Unit,
    onOpenBatchOpeningBalances: () -> Unit,
    onCreateWallet: suspend (String, WalletKind, Long) -> Result<Unit>,
    onUpdateWalletDetails: (suspend (String, String, WalletKind) -> Result<Unit>)? = null,
    onSetWalletArchived: (suspend (String, String, Boolean) -> Result<Unit>)? = null,
    onSetDefaultWallet: (suspend (String, String) -> Unit)? = null,
    onUpdateOpeningBalance: suspend (String, Long) -> Result<Unit>,
    onAdjustBalance: suspend (String, Long, String, Long) -> Result<Unit>,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val scope = rememberCoroutineScope()

    var showAddWalletSheet by rememberSaveable { mutableStateOf(false) }
    var actionWalletId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingWalletId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingOpeningWalletId by rememberSaveable { mutableStateOf<String?>(null) }
    var adjustingWalletId by rememberSaveable { mutableStateOf<String?>(null) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var restoringWalletId by remember { mutableStateOf<String?>(null) }
    var restoreError by remember { mutableStateOf<String?>(null) }

    val actionWallet = state.wallets.firstOrNull { it.wallet.id == actionWalletId }
    val editingWallet = state.wallets.firstOrNull { it.wallet.id == editingWalletId }
    val editingOpeningWallet = state.wallets.firstOrNull { it.wallet.id == editingOpeningWalletId }
    val adjustingWallet = state.wallets.firstOrNull { it.wallet.id == adjustingWalletId }

    LaunchedEffect(actionWallet, actionWalletId) {
        if (actionWalletId != null && actionWallet == null) {
            actionWalletId = null
        }
    }

    val flagshipEveryday = remember(state.everydayWallets, state.defaultWalletId) {
        state.everydayWallets.firstOrNull { it.wallet.id == state.defaultWalletId }
    }
    val remainingEveryday = remember(state.everydayWallets, flagshipEveryday) {
        if (flagshipEveryday != null) {
            state.everydayWallets.filterNot { it.wallet.id == flagshipEveryday.wallet.id }
        } else {
            state.everydayWallets
        }
    }
    val remainingEverydayRows = remember(remainingEveryday, largeFont) {
        if (largeFont || remainingEveryday.size <= 1) {
            remainingEveryday.map { listOf(it) }
        } else {
            remainingEveryday.chunked(2)
        }
    }

    val screenPadding = pitakaScreenContentPadding(
        includeSystemBars = true,
        topExtra = 8.dp,
        bottomExtra = 32.dp,
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = screenPadding,
    ) {
        item(key = "wallets_title", contentType = "header") {
            ScreenTitle(
                title = "Wallets",
                onBack = onBack,
            )
        }

        if (state.isLoading) {
            item(key = "wallets_loading", contentType = "loading") {
                PitakaLoadingState("Loading wallets…")
            }
            return@LazyColumn
        }

        item(key = "wallets_hero", contentType = "hero") {
            val hero = extended.brandHero
            val mintOnBlue = hero.positiveAccent
            val subtleRule = hero.onSurface.copy(alpha = 0.16f)
            val activeCountLabel = "${state.wallets.size} active ${if (state.wallets.size == 1) "wallet" else "wallets"}"
            val heroSummaryDesc = "Total balance ${Money.formatPhp(state.totalMoneyCentavos)}, $activeCountLabel. Everyday ${Money.formatPhp(state.everydayTotalCentavos)}, Savings ${Money.formatPhp(state.totalSavingsCentavos)}."
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = MaterialTheme.shapes.large,
                color = hero.surface,
                border = BorderStroke(1.dp, hero.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription = heroSummaryDesc
                    },
            ) {
                Column(modifier = Modifier.fillMaxWidth().passbookSpineCraft()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 20.dp, top = 18.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (largeFont) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Total balance",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = hero.onSurfaceMuted,
                                )
                                Text(
                                    text = activeCountLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = hero.onSurfaceMuted,
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Total balance",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = hero.onSurfaceMuted,
                                )
                                Text(
                                    text = activeCountLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = hero.onSurfaceMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        RollingPesoText(
                            text = Money.formatPhp(state.totalMoneyCentavos),
                            style = PitakaAmountStyles.hero,
                            color = hero.onSurface,
                            reducedMotion = reducedMotion,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        EverydaySavingsSplitBar(
                            everydayCentavos = state.everydayTotalCentavos,
                            savingsCentavos = state.totalSavingsCentavos,
                            everydayColor = hero.onSurface,
                            savingsColor = mintOnBlue,
                            trackColor = hero.track,
                            reducedMotion = reducedMotion,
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
                                .padding(start = 24.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LabelValueRow(
                                label = "Everyday",
                                value = Money.formatPhp(state.everydayTotalCentavos),
                                labelColor = hero.onSurfaceMuted,
                                valueColor = hero.onSurface,
                            )
                            LabelValueRow(
                                label = "Savings",
                                value = Money.formatPhp(state.totalSavingsCentavos),
                                labelColor = hero.onSurfaceMuted,
                                valueColor = mintOnBlue,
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
                                    .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Everyday",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = hero.onSurfaceMuted,
                                )
                                Text(
                                    text = Money.formatPhp(state.everydayTotalCentavos),
                                    style = PitakaAmountStyles.row,
                                    color = hero.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
                                    .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Savings",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = hero.onSurfaceMuted,
                                )
                                Text(
                                    text = Money.formatPhp(state.totalSavingsCentavos),
                                    style = PitakaAmountStyles.row,
                                    color = mintOnBlue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val canTransfer = state.wallets.size >= 2
            if (largeFont) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        text = "Add wallet",
                        onClick = { showAddWalletSheet = true },
                    )
                    if (canTransfer) {
                        SecondaryButton(
                            text = "Transfer",
                            onClick = onOpenTransfer,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PrimaryButton(
                        text = "Add wallet",
                        onClick = { showAddWalletSheet = true },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    if (canTransfer) {
                        SecondaryButton(
                            text = "Transfer",
                            onClick = onOpenTransfer,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }

            if (state.wallets.isNotEmpty()) {
                TextButton(
                    onClick = onOpenBatchOpeningBalances,
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Set starting balances")
                }
            }
        }

        if (state.wallets.isEmpty()) {
            item(key = "wallets_empty", contentType = "empty") {
                EmptyState(
                    title = "No wallets yet",
                    body = "Add Cash, an e-wallet, a bank account, or a savings wallet.",
                    actionLabel = "Add wallet",
                    onAction = { showAddWalletSheet = true },
                    icon = Icons.Rounded.AccountBalanceWallet,
                )
            }
        } else {
            if (state.everydayWallets.isNotEmpty()) {
                item(key = "everyday_header", contentType = "section_header") {
                    Spacer(modifier = Modifier.height(14.dp))
                    SectionHeader(title = "Everyday")
                }
                if (flagshipEveryday != null) {
                    item(key = "everyday_flagship_${flagshipEveryday.wallet.id}", contentType = "wallet_flagship") {
                        FlagshipWalletSlip(
                            item = flagshipEveryday,
                            everydayTotalCentavos = state.everydayTotalCentavos,
                            largeFont = largeFont,
                            reducedMotion = reducedMotion,
                            extended = extended,
                            onClick = { actionWalletId = flagshipEveryday.wallet.id },
                        )
                        if (remainingEverydayRows.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }
                itemsIndexed(
                    items = remainingEverydayRows,
                    key = { _, row -> "everyday_row_${row.joinToString("_") { it.wallet.id }}" },
                    contentType = { _, _ -> "wallet_grid_row" },
                ) { index, rowItems ->
                    WalletGridRowItem(
                        rowItems = rowItems,
                        largeFont = largeFont,
                        reducedMotion = reducedMotion,
                        extended = extended,
                        onSelectWallet = { actionWalletId = it },
                    )
                    if (index < remainingEverydayRows.lastIndex) {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }

            if (state.savingsWallets.isNotEmpty()) {
                item(key = "savings_header", contentType = "section_header") {
                    Spacer(modifier = Modifier.height(18.dp))
                    SectionHeader(title = "Savings")
                }
                itemsIndexed(
                    items = state.savingsWallets,
                    key = { _, wallet -> "savings_slip_${wallet.wallet.id}" },
                    contentType = { _, _ -> "wallet_alkansya_slip" },
                ) { index, walletItem ->
                    AlkansyaWalletSlip(
                        item = walletItem,
                        totalSavingsCentavos = state.totalSavingsCentavos,
                        isDefault = walletItem.wallet.id == state.defaultWalletId,
                        largeFont = largeFont,
                        reducedMotion = reducedMotion,
                        extended = extended,
                        onClick = { actionWalletId = walletItem.wallet.id },
                    )
                    if (index < state.savingsWallets.lastIndex) {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }

            if (state.archivedWallets.isNotEmpty() && onSetWalletArchived != null) {
                item(key = "archived_wallets_section", contentType = "archived_section") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.height(22.dp))
                        SectionHeader(
                            title = "Archived (${state.archivedWallets.size})",
                            actionLabel = if (showArchived) "Hide" else "Show",
                            onActionClick = { showArchived = !showArchived },
                        )
                        restoreError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .padding(bottom = 6.dp)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                        AnimatedVisibility(
                            visible = showArchived,
                            enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(200, easing = PitakaMotion.EaseOutExpo)) + fadeIn(tween(150)),
                            exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(150)) + fadeOut(tween(110)),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                state.archivedWallets.forEachIndexed { idx, archived ->
                                    val isRestoring = restoringWalletId == archived.wallet.id
                                    PitakaListRow(
                                        title = archived.wallet.name,
                                        subtitle = "${archived.wallet.kind.displayLabel()}, ${Money.formatPhp(archived.balanceCentavos)}",
                                        leading = { WalletIcon(archived.wallet.kind) },
                                        trailing = {
                                            TextButton(
                                                enabled = restoringWalletId == null,
                                                onClick = {
                                                    restoreError = null
                                                    restoringWalletId = archived.wallet.id
                                                    scope.launch {
                                                        val res = onSetWalletArchived(archived.wallet.id, archived.wallet.name, false)
                                                        restoringWalletId = null
                                                        if (res.isFailure) {
                                                            restoreError = res.exceptionOrNull()?.message ?: "Could not restore wallet."
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp),
                                            ) {
                                                Text(if (isRestoring) "Restoring…" else "Restore")
                                            }
                                        },
                                    )
                                    if (idx < state.archivedWallets.lastIndex) {
                                        PitakaDivider(startIndent = 54.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (actionWallet != null) {
        WalletActionsSheet(
            item = actionWallet,
            isDefault = actionWallet.wallet.id == state.defaultWalletId,
            canEditDetails = onUpdateWalletDetails != null,
            canSetDefault = onSetDefaultWallet != null && actionWallet.wallet.id != state.defaultWalletId,
            canArchive = onSetWalletArchived != null && state.wallets.size > 1,
            onDismiss = { actionWalletId = null },
            onEditDetails = {
                val id = actionWallet.wallet.id
                actionWalletId = null
                editingWalletId = id
            },
            onSetDefault = {
                val target = actionWallet.wallet
                actionWalletId = null
                scope.launch { onSetDefaultWallet?.invoke(target.id, target.name) }
            },
            onAdjustBalance = {
                val id = actionWallet.wallet.id
                actionWalletId = null
                adjustingWalletId = id
            },
            onEditOpeningBalance = {
                val id = actionWallet.wallet.id
                actionWalletId = null
                editingOpeningWalletId = id
            },
            onArchive = {
                val target = actionWallet.wallet
                val result = onSetWalletArchived?.invoke(target.id, target.name, true) ?: Result.success(Unit)
                if (result.isSuccess) {
                    actionWalletId = null
                }
                result
            },
        )
    }

    if (editingWallet != null && onUpdateWalletDetails != null) {
        EditWalletDetailsSheet(
            item = editingWallet,
            onDismiss = { editingWalletId = null },
            onSave = { name, kind ->
                onUpdateWalletDetails(editingWallet.wallet.id, name, kind)
            },
        )
    }

    if (showAddWalletSheet) {
        AddWalletSheet(
            onDismiss = { showAddWalletSheet = false },
            onSave = onCreateWallet,
        )
    }

    if (editingOpeningWallet != null) {
        SingleOpeningBalanceDialog(
            item = editingOpeningWallet,
            onDismiss = { editingOpeningWalletId = null },
            onSave = onUpdateOpeningBalance,
        )
    }

    if (adjustingWallet != null) {
        AdjustBalanceDialog(
            item = adjustingWallet,
            onDismiss = { adjustingWalletId = null },
            onSave = onAdjustBalance,
        )
    }
}

@Composable
private fun EverydaySavingsSplitBar(
    everydayCentavos: Long,
    savingsCentavos: Long,
    everydayColor: androidx.compose.ui.graphics.Color,
    savingsColor: androidx.compose.ui.graphics.Color,
    trackColor: androidx.compose.ui.graphics.Color,
    reducedMotion: Boolean,
) {
    val safeEveryday = everydayCentavos.coerceAtLeast(0L)
    val safeSavings = savingsCentavos.coerceAtLeast(0L)
    val positiveTotal = safeEveryday + safeSavings
    val everydayRatio = if (positiveTotal > 0L) (safeEveryday.toFloat() / positiveTotal.toFloat()).coerceIn(0f, 1f) else 0f
    val savingsRatio = if (positiveTotal > 0L) (safeSavings.toFloat() / positiveTotal.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedEveryday by animateFloatAsState(
        targetValue = everydayRatio,
        animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo),
        label = "walletsEverydayRatio",
    )
    val animatedSavings by animateFloatAsState(
        targetValue = savingsRatio,
        animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo),
        label = "walletsSavingsRatio",
    )
    val everydayPct = (everydayRatio * 100f).roundToInt()
    val savingsPct = if (positiveTotal > 0L) (100 - everydayPct).coerceAtLeast(0) else 0

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .height(6.dp)
            .clip(CircleShape)
            .semantics {
                contentDescription = if (positiveTotal > 0L) {
                    "$everydayPct percent Everyday, $savingsPct percent Savings"
                } else {
                    "No positive balance split yet"
                }
            }
            .drawBehind {
                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(color = trackColor, cornerRadius = corner)
                val ev = animatedEveryday.coerceIn(0f, 1f)
                val sv = animatedSavings.coerceIn(0f, 1f)
                val hasBoth = ev > 0.005f && sv > 0.005f
                val gapPx = if (hasBoth) 3.dp.toPx() else 0f
                val usableW = (size.width - gapPx).coerceAtLeast(0f)
                val evW = usableW * ev
                val svW = usableW * sv
                if (evW > 0.5f) {
                    drawRoundRect(
                        color = everydayColor,
                        size = Size(evW, size.height),
                        cornerRadius = corner,
                    )
                }
                if (svW > 0.5f) {
                    val svLeft = if (evW > 0.5f) evW + gapPx else 0f
                    drawRoundRect(
                        color = savingsColor,
                        topLeft = Offset(svLeft, 0f),
                        size = Size(svW.coerceAtMost((size.width - svLeft).coerceAtLeast(0f)), size.height),
                        cornerRadius = corner,
                    )
                }
            },
    )
}

@Composable
private fun FlagshipWalletSlip(
    item: WalletWithBalance,
    everydayTotalCentavos: Long,
    largeFont: Boolean,
    reducedMotion: Boolean,
    extended: com.pitaka.app.ui.theme.PitakaExtendedColors,
    onClick: () -> Unit,
) {
    val cardColors = extended.walletCardColors(item.wallet.kind)
    val interactionSource = remember { MutableInteractionSource() }
    val sharePct = if (everydayTotalCentavos > 0L && item.balanceCentavos > 0L) {
        ((item.balanceCentavos.toDouble() / everydayTotalCentavos.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
    } else null
    val shareText = sharePct?.let { "$it% of Everyday" }
    val cardDesc = buildString {
        append(item.wallet.name)
        append(", ")
        append(item.wallet.kind.displayLabel())
        append(", default wallet, ")
        append(Money.formatPhp(item.balanceCentavos))
        if (shareText != null) {
            append(", ")
            append(shareText)
        }
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.large,
        color = cardColors.surface,
        border = BorderStroke(1.dp, cardColors.border),
        modifier = Modifier
            .fillMaxWidth()
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.97f,
                reducedMotion = reducedMotion,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = cardDesc
                onClick(label = "Manage ${item.wallet.name}", action = null)
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {}
                .walletMaterialCraft(kind = item.wallet.kind, topOffset = 0.dp)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardColors.chipSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = walletKindIcon(item.wallet.kind),
                        contentDescription = null,
                        tint = cardColors.onSurface,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.wallet.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = cardColors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text(
                            text = "Default",
                            style = MaterialTheme.typography.labelSmall,
                            color = cardColors.onSurface,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(cardColors.badgeSurface)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = item.wallet.kind.displayLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        color = cardColors.onSurfaceMuted,
                        maxLines = 1,
                    )
                }
            }

            if (largeFont) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RollingPesoText(
                        text = Money.formatPhp(item.balanceCentavos),
                        style = PitakaAmountStyles.hero,
                        color = cardColors.onSurface,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (shareText != null) {
                        Text(
                            text = shareText,
                            style = MaterialTheme.typography.labelSmall,
                            color = cardColors.onSurfaceMuted,
                            maxLines = 1,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    RollingPesoText(
                        text = Money.formatPhp(item.balanceCentavos),
                        style = PitakaAmountStyles.hero,
                        color = cardColors.onSurface,
                        reducedMotion = reducedMotion,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                    )
                    if (shareText != null) {
                        Text(
                            text = shareText,
                            style = MaterialTheme.typography.labelSmall,
                            color = cardColors.onSurfaceMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlkansyaWalletSlip(
    item: WalletWithBalance,
    totalSavingsCentavos: Long,
    isDefault: Boolean,
    largeFont: Boolean,
    reducedMotion: Boolean,
    extended: com.pitaka.app.ui.theme.PitakaExtendedColors,
    onClick: () -> Unit,
) {
    val cardColors = extended.walletCardColors(WalletKind.SAVINGS)
    val interactionSource = remember { MutableInteractionSource() }
    val sharePct = if (totalSavingsCentavos > 0L && item.balanceCentavos > 0L) {
        ((item.balanceCentavos.toDouble() / totalSavingsCentavos.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
    } else null
    val subtitle = when {
        sharePct != null -> "$sharePct% of Savings"
        else -> "Alkansya savings"
    }
    val cardDesc = buildString {
        append(item.wallet.name)
        append(", Savings")
        if (isDefault) append(", default wallet")
        append(", ")
        append(Money.formatPhp(item.balanceCentavos))
        if (sharePct != null) append(", $sharePct percent of Savings")
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        color = cardColors.surface,
        border = BorderStroke(1.dp, cardColors.border),
        modifier = Modifier
            .fillMaxWidth()
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.97f,
                reducedMotion = reducedMotion,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = cardDesc
                onClick(label = "Manage ${item.wallet.name}", action = null)
            },
    ) {
        if (largeFont) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics {}
                    .walletMaterialCraft(kind = WalletKind.SAVINGS, topOffset = 0.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(cardColors.chipSurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = walletKindIcon(WalletKind.SAVINGS),
                            contentDescription = null,
                            tint = cardColors.onSurface,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = item.wallet.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = cardColors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isDefault) "Default, $subtitle" else subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = cardColors.onSurfaceMuted,
                            maxLines = 2,
                        )
                    }
                }
                RollingPesoText(
                    text = Money.formatPhp(item.balanceCentavos),
                    style = PitakaAmountStyles.section,
                    color = cardColors.onSurface,
                    reducedMotion = reducedMotion,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics {}
                    .walletMaterialCraft(kind = WalletKind.SAVINGS, topOffset = 0.dp)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardColors.chipSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = walletKindIcon(WalletKind.SAVINGS),
                        contentDescription = null,
                        tint = cardColors.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.wallet.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = cardColors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isDefault) {
                            Text(
                                text = "Default",
                                style = MaterialTheme.typography.labelSmall,
                                color = cardColors.onSurface,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .background(cardColors.badgeSurface)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = cardColors.onSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                RollingPesoText(
                    text = Money.formatPhp(item.balanceCentavos),
                    style = PitakaAmountStyles.section,
                    color = cardColors.onSurface,
                    reducedMotion = reducedMotion,
                )
            }
        }
    }
}

@Composable
private fun WalletGridRowItem(
    rowItems: List<WalletWithBalance>,
    largeFont: Boolean,
    reducedMotion: Boolean,
    extended: com.pitaka.app.ui.theme.PitakaExtendedColors,
    onSelectWallet: (String) -> Unit,
) {
    if (largeFont || rowItems.size == 1) {
        val item = rowItems.first()
        WalletGridCard(
            item = item,
            reducedMotion = reducedMotion,
            extended = extended,
            onClick = { onSelectWallet(item.wallet.id) },
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            rowItems.forEach { item ->
                WalletGridCard(
                    item = item,
                    reducedMotion = reducedMotion,
                    extended = extended,
                    onClick = { onSelectWallet(item.wallet.id) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun WalletGridCard(
    item: WalletWithBalance,
    reducedMotion: Boolean,
    extended: com.pitaka.app.ui.theme.PitakaExtendedColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardColors = extended.walletCardColors(item.wallet.kind)
    val interactionSource = remember { MutableInteractionSource() }
    val cardDesc = "${item.wallet.name}, ${item.wallet.kind.displayLabel()}, ${Money.formatPhp(item.balanceCentavos)}"
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        color = cardColors.surface,
        border = BorderStroke(1.dp, cardColors.border),
        modifier = modifier
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.96f,
                reducedMotion = reducedMotion,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = cardDesc
                onClick(label = "Manage ${item.wallet.name}", action = null)
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clearAndSetSemantics {}
                .walletMaterialCraft(kind = item.wallet.kind, topOffset = 0.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(cardColors.chipSurface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = walletKindIcon(item.wallet.kind),
                    contentDescription = null,
                    tint = cardColors.onSurface,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.wallet.kind.displayLabel(),
                    style = MaterialTheme.typography.labelSmall,
                    color = cardColors.onSurfaceMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.wallet.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = cardColors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                RollingPesoText(
                    text = Money.formatPhp(item.balanceCentavos),
                    style = PitakaAmountStyles.section,
                    color = cardColors.onSurface,
                    reducedMotion = reducedMotion,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WalletActionsSheet(
    item: WalletWithBalance,
    isDefault: Boolean,
    canEditDetails: Boolean,
    canSetDefault: Boolean,
    canArchive: Boolean,
    onDismiss: () -> Unit,
    onEditDetails: () -> Unit,
    onSetDefault: () -> Unit,
    onAdjustBalance: () -> Unit,
    onEditOpeningBalance: () -> Unit,
    onArchive: suspend () -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    var archiveError by remember { mutableStateOf<String?>(null) }
    var showArchiveConfirm by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }

    PitakaModalSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        dismissOnBackPress = !isBusy,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 8.dp),
        ) {
            Text(
                text = item.wallet.name,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(4.dp))
            LabelValueRow(
                label = if (isDefault) "${item.wallet.kind.displayLabel()} (Default)" else item.wallet.kind.displayLabel(),
                value = Money.formatPhp(item.balanceCentavos),
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (canEditDetails) {
                PitakaDivider()
                PitakaListRow(
                    title = "Rename or change type",
                    subtitle = "Update wallet name or wallet type",
                    onClick = onEditDetails,
                )
            }
            if (canSetDefault) {
                PitakaDivider()
                PitakaListRow(
                    title = "Set as default wallet",
                    subtitle = "Pre-select ${item.wallet.name} in Quick Add",
                    onClick = onSetDefault,
                )
            }
            PitakaDivider()
            PitakaListRow(
                title = "Adjust balance",
                subtitle = "Match your actual balance without counting as income or expense",
                onClick = onAdjustBalance,
            )
            PitakaDivider()
            PitakaListRow(
                title = "Edit starting balance",
                subtitle = "Current starting balance: ${Money.formatPhp(item.wallet.openingBalanceCentavos)}",
                onClick = onEditOpeningBalance,
            )
            if (canArchive) {
                PitakaDivider()
                PitakaListRow(
                    title = if (isBusy) "Archiving…" else "Archive wallet",
                    subtitle = "Hide from active lists while keeping History intact",
                    titleColor = MaterialTheme.colorScheme.error,
                    enabled = !isBusy,
                    onClick = { showArchiveConfirm = true },
                )
            }
            archiveError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                enabled = !isBusy,
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showArchiveConfirm) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) showArchiveConfirm = false },
            shape = MaterialTheme.shapes.large,
            title = { Text("Archive ${item.wallet.name}?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = "Hides ${item.wallet.name} from active wallet pickers while keeping past History intact. You can restore it anytime.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isBusy,
                    onClick = { showArchiveConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isBusy,
                    onClick = {
                        showArchiveConfirm = false
                        scope.launch {
                            isBusy = true
                            archiveError = null
                            val res = onArchive()
                            isBusy = false
                            if (res.isSuccess) {
                                onDismiss()
                            } else {
                                archiveError = res.exceptionOrNull()?.message ?: "Could not archive wallet."
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Archive", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditWalletDetailsSheet(
    item: WalletWithBalance,
    onDismiss: () -> Unit,
    onSave: suspend (String, WalletKind) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()
    var name by rememberSaveable(item.wallet.id) { mutableStateOf(item.wallet.name) }
    var kind by rememberSaveable(item.wallet.id) { mutableStateOf(item.wallet.kind) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    PitakaModalSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        dismissOnBackPress = !isSaving,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Edit wallet",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = null
                    errorMessage = null
                },
                label = { Text("Name") },
                isError = nameError != null,
                supportingText = nameError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = clearFocusOnDone(),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Type",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WalletKind.entries.forEach { option ->
                    PitakaChip(
                        label = option.displayLabel(),
                        selected = kind == option,
                        leadingIcon = walletKindIcon(option),
                        onClick = {
                            kind = option
                            errorMessage = null
                        },
                        reducedMotion = reducedMotion,
                    )
                }
            }
            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            PrimaryButton(
                text = "Save changes",
                enabled = !isSaving,
                isLoading = isSaving,
                onClick = {
                    val cleaned = name.trim()
                    if (cleaned.isEmpty()) {
                        nameError = "Enter a wallet name."
                        return@PrimaryButton
                    }
                    isSaving = true
                    scope.launch {
                        onSave(cleaned, kind)
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not update wallet."
                                isSaving = false
                            }
                    }
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpeningBalancesSheet(
    wallets: List<WalletWithBalance>,
    onDismiss: () -> Unit,
    onSaveAll: suspend (Map<String, Long>) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val mapSaver = remember {
        listSaver<SnapshotStateMap<String, String>, String>(
            save = { map -> map.entries.flatMap { listOf(it.key, it.value) } },
            restore = { saved ->
                mutableStateMapOf<String, String>().apply {
                    var i = 0
                    while (i + 1 < saved.size) {
                        put(saved[i], saved[i + 1])
                        i += 2
                    }
                }
            },
        )
    }
    val inputs = rememberSaveable(saver = mapSaver) {
        mutableStateMapOf<String, String>().apply {
            wallets.forEach { item ->
                put(item.wallet.id, formatCentavosForInput(item.wallet.openingBalanceCentavos))
            }
        }
    }
    LaunchedEffect(wallets) {
        wallets.forEach { item ->
            if (!inputs.containsKey(item.wallet.id)) {
                inputs[item.wallet.id] = formatCentavosForInput(item.wallet.openingBalanceCentavos)
            }
        }
    }
    val fieldErrors = remember { mutableStateMapOf<String, String>() }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    PitakaModalSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        dismissOnBackPress = !isSaving,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Starting balances",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Not counted as income.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (wallets.isEmpty()) {
                EmptyState(
                    title = "No wallets yet",
                    body = "Add a wallet first to set its starting balance.",
                )
            } else {
                wallets.forEachIndexed { index, item ->
                    val err = fieldErrors[item.wallet.id]
                    OutlinedTextField(
                        value = inputs[item.wallet.id].orEmpty(),
                        onValueChange = {
                            inputs[item.wallet.id] = it
                            fieldErrors.remove(item.wallet.id)
                            errorMessage = null
                        },
                        label = { Text("${item.wallet.name} (${item.wallet.kind.displayLabel()})") },
                        prefix = { Text("₱ ") },
                        isError = err != null,
                        supportingText = err?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = if (index == wallets.lastIndex) ImeAction.Done else ImeAction.Next,
                        ),
                        keyboardActions = clearFocusOnDone(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }

                PrimaryButton(
                    text = "Save starting balances",
                    enabled = !isSaving,
                    isLoading = isSaving,
                    onClick = {
                        fieldErrors.clear()
                        val parsed = linkedMapOf<String, Long>()
                        var hasInvalid = false
                        for (item in wallets) {
                            val raw = inputs[item.wallet.id].orEmpty().trim()
                            val centavos = if (raw.isEmpty()) 0L else Money.parsePesosToCentavos(raw)
                            if (centavos == null) {
                                fieldErrors[item.wallet.id] = "Enter a valid amount."
                                hasInvalid = true
                            } else {
                                parsed[item.wallet.id] = centavos
                            }
                        }
                        if (hasInvalid) return@PrimaryButton
                        isSaving = true
                        scope.launch {
                            onSaveAll(parsed)
                                .onSuccess { onDismiss() }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not save."
                                    isSaving = false
                                }
                        }
                    },
                )
            }

            TextButton(
                enabled = !isSaving,
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddWalletSheet(
    onDismiss: () -> Unit,
    onSave: suspend (String, WalletKind, Long) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()
    var name by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(WalletKind.EWALLET) }
    var openingInput by rememberSaveable { mutableStateOf("0") }
    var nameError by remember { mutableStateOf<String?>(null) }
    var openingError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    PitakaModalSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        dismissOnBackPress = !isSaving,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "New wallet",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = null
                    errorMessage = null
                },
                label = { Text("Name") },
                placeholder = { Text("e.g. Maya, BPI, Alkansya") },
                isError = nameError != null,
                supportingText = nameError?.let { err -> { Text(err) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = "Type",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WalletKind.entries.forEach { option ->
                    PitakaChip(
                        label = option.displayLabel(),
                        selected = kind == option,
                        leadingIcon = walletKindIcon(option),
                        onClick = { kind = option },
                        reducedMotion = reducedMotion,
                    )
                }
            }

            OutlinedTextField(
                value = openingInput,
                onValueChange = {
                    openingInput = it
                    openingError = null
                    errorMessage = null
                },
                label = { Text("Starting balance") },
                prefix = { Text("₱ ") },
                isError = openingError != null,
                supportingText = { Text(openingError ?: "Not counted as income.") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = clearFocusOnDone(),
                modifier = Modifier.fillMaxWidth(),
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            PrimaryButton(
                text = "Save wallet",
                enabled = !isSaving,
                isLoading = isSaving,
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isEmpty()) {
                        nameError = "Enter a wallet name."
                        return@PrimaryButton
                    }
                    val opening = if (openingInput.trim().isEmpty()) {
                        0L
                    } else {
                        Money.parsePesosToCentavos(openingInput)
                    }
                    if (opening == null) {
                        openingError = "Enter a valid amount."
                        return@PrimaryButton
                    }
                    isSaving = true
                    scope.launch {
                        onSave(trimmedName, kind, opening)
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not add wallet."
                                isSaving = false
                            }
                    }
                },
            )

            TextButton(
                enabled = !isSaving,
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SingleOpeningBalanceDialog(
    item: WalletWithBalance,
    onDismiss: () -> Unit,
    onSave: suspend (String, Long) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    var input by rememberSaveable(item.wallet.id) {
        mutableStateOf(formatCentavosForInput(item.wallet.openingBalanceCentavos))
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = MaterialTheme.shapes.large,
        title = { Text(item.wallet.name, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Not counted as income.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        errorMessage = null
                    },
                    label = { Text("Starting balance") },
                    prefix = { Text("₱ ") },
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { err -> { Text(err) } },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = clearFocusOnDone(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSaving,
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    val centavos = if (input.trim().isEmpty()) 0L else Money.parsePesosToCentavos(input)
                    if (centavos == null) {
                        errorMessage = "Enter a valid amount."
                        return@TextButton
                    }
                    isSaving = true
                    scope.launch {
                        onSave(item.wallet.id, centavos)
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not update."
                                isSaving = false
                            }
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(if (isSaving) "Saving…" else "Save balance")
            }
        },
    )
}

@Composable
private fun AdjustBalanceDialog(
    item: WalletWithBalance,
    onDismiss: () -> Unit,
    onSave: suspend (String, Long, String, Long) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val extended = PitakaThemeDefaults.colors
    var actualInput by rememberSaveable(item.wallet.id) {
        mutableStateOf(formatCentavosForInput(item.balanceCentavos.coerceAtLeast(0L)))
    }
    var note by rememberSaveable(item.wallet.id) { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val parsedActual = if (actualInput.trim().isEmpty()) null else Money.parsePesosToCentavos(actualInput)
    val diff = parsedActual?.let { it - item.balanceCentavos }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = MaterialTheme.shapes.large,
        title = { Text("Adjust ${item.wallet.name}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LabelValueRow(
                    label = "Current balance",
                    value = Money.formatPhp(item.balanceCentavos),
                )
                if (diff != null && diff != 0L) {
                    LabelValueRow(
                        label = "Adjustment",
                        value = Money.formatPhp(diff, showSign = true),
                        valueColor = if (diff > 0L) extended.positive else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Text(
                    text = "Not counted as income or expense.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = actualInput,
                    onValueChange = {
                        actualInput = it
                        errorMessage = null
                    },
                    label = { Text("Actual balance") },
                    prefix = { Text("₱ ") },
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { err -> { Text(err) } },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = clearFocusOnDone(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSaving,
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    val actual = Money.parsePesosToCentavos(actualInput)
                    if (actual == null) {
                        errorMessage = "Enter a valid amount."
                        return@TextButton
                    }
                    isSaving = true
                    scope.launch {
                        onSave(item.wallet.id, actual, note, System.currentTimeMillis())
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not adjust."
                                isSaving = false
                            }
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(if (isSaving) "Saving…" else "Apply adjustment")
            }
        },
    )
}

private fun formatCentavosForInput(centavos: Long): String {
    val safe = centavos.coerceAtLeast(0L)
    if (safe == 0L) return "0"
    val pesos = safe / 100L
    val cents = safe % 100L
    return if (cents == 0L) {
        pesos.toString()
    } else {
        "$pesos.${cents.toString().padStart(2, '0')}"
    }
}
