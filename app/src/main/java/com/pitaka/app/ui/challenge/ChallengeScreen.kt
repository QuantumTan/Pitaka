package com.pitaka.app.ui.challenge

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.data.media.ChallengeProofStorageManager
import com.pitaka.app.data.sync.ChallengeSyncStateSummary
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.ChallengeFilter
import com.pitaka.app.domain.model.ChallengeJar
import com.pitaka.app.domain.model.ChallengeProgressSummary
import com.pitaka.app.domain.model.ChallengeProofSyncState
import com.pitaka.app.domain.model.ChallengeRule
import com.pitaka.app.domain.model.ChallengeSlip
import com.pitaka.app.domain.model.StarterPenaltyRule
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaLoadingState
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SecondaryButton
import com.pitaka.app.ui.components.passbookSpineCraft
import com.pitaka.app.ui.components.pitakaScreenContentPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.tactilePress
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SlipDateTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US)

enum class ChallengeQuickLaunchAction {
    LOG_MINE,
    CALL_OUT_PARTNER,
}

private enum class ChallengeSheetKind {
    LOG_SLIP,
    SETTLE_PENDING,
    CREATE_OR_JOIN,
    MANAGE_RULES,
    SETTINGS,
}

@Composable
fun ChallengeScreen(
    state: ChallengeUiState,
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onSelectChallenge: (String) -> Unit,
    onSelectFilter: (ChallengeFilter) -> Unit,
    onSyncNow: () -> Unit,
    onRetryProofDownload: (challengeId: String, slipId: String) -> Unit,
    onCreateChallenge: suspend (
        title: String,
        purposeNote: String,
        targetCentavos: Long?,
        selfDisplayName: String,
        partnerDisplayName: String,
        linkedSavingsWalletId: String?,
        linkedSavingsGoalId: String?,
        starterRules: List<StarterPenaltyRule>,
        shareOnline: Boolean,
    ) -> Result<String>,
    onJoinChallengeByCode: suspend (rawCode: String, displayName: String) -> Result<String>,
    onEnableSharing: suspend (challengeId: String) -> Result<String>,
    onLogSlip: suspend (
        challengeId: String,
        ruleId: String?,
        ruleTitle: String,
        amountCentavos: Long,
        note: String,
        offenderIsMine: Boolean,
        proofFileName: String,
        proofSha256: String,
        depositNow: Boolean,
        fromWalletId: String?,
        toSavingsWalletId: String?,
        targetGoalId: String?,
        usePhysicalCashJar: Boolean,
    ) -> Result<Unit>,
    onSettlePendingSlips: suspend (
        challengeId: String,
        slipIds: List<String>,
        fromWalletId: String?,
        toSavingsWalletId: String?,
        targetGoalId: String?,
        usePhysicalCashJar: Boolean,
    ) -> Result<Unit>,
    onDeleteSlip: suspend (slipId: String, alsoDeleteLinkedTransfer: Boolean) -> Result<Unit>,
    onUpsertRule: suspend (challengeId: String, ruleId: String?, title: String, penaltyCentavos: Long) -> Result<Unit>,
    onDeleteRule: suspend (challengeId: String, ruleId: String) -> Result<Unit>,
    onUpdateChallengeSettings: suspend (
        challengeId: String,
        title: String,
        purposeNote: String,
        targetCentavos: Long?,
        selfDisplayName: String,
        partnerDisplayName: String,
        linkedSavingsWalletId: String?,
        linkedSavingsGoalId: String?,
    ) -> Result<Unit>,
    onArchiveChallenge: suspend (challengeId: String) -> Result<Unit>,
    onNotify: (String) -> Unit,
    initialQuickAction: ChallengeQuickLaunchAction? = null,
    onQuickActionConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeSheetName by rememberSaveable { mutableStateOf<String?>(null) }
    var logSlipOffenderIsMine by rememberSaveable { mutableStateOf(true) }
    var logSlipRuleId by rememberSaveable { mutableStateOf<String?>(null) }
    var logSlipRuleTitle by rememberSaveable { mutableStateOf("") }
    var logSlipAmountCentavos by rememberSaveable { mutableStateOf(5_000L) }
    var settleTargetSlipIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var createOrJoinStartJoinTab by rememberSaveable { mutableStateOf(false) }
    var inspectingSlipId by rememberSaveable { mutableStateOf<String?>(null) }

    fun openLogSheet(
        offenderIsMine: Boolean,
        rule: ChallengeRule? = null,
    ) {
        logSlipOffenderIsMine = offenderIsMine
        logSlipRuleId = rule?.id
        logSlipRuleTitle = rule?.title.orEmpty()
        logSlipAmountCentavos = rule?.penaltyCentavos ?: 5_000L
        activeSheetName = ChallengeSheetKind.LOG_SLIP.name
    }

    fun openSettleSheet(slipIds: List<String>) {
        if (slipIds.isEmpty()) return
        settleTargetSlipIds = slipIds
        activeSheetName = ChallengeSheetKind.SETTLE_PENDING.name
    }

    fun openCreateOrJoin(startOnJoinTab: Boolean) {
        createOrJoinStartJoinTab = startOnJoinTab
        activeSheetName = ChallengeSheetKind.CREATE_OR_JOIN.name
    }

    fun closeSheet() {
        activeSheetName = null
    }

    LaunchedEffect(initialQuickAction, state.activeDetail?.jar?.id) {
        val action = initialQuickAction ?: return@LaunchedEffect
        if (state.activeDetail != null) {
            openLogSheet(offenderIsMine = action == ChallengeQuickLaunchAction.LOG_MINE)
            onQuickActionConsumed()
        } else if (!state.isLoading) {
            onQuickActionConsumed()
        }
    }

    val screenPadding = pitakaScreenContentPadding(
        basePadding = PaddingValues(0.dp),
        topExtra = 8.dp,
        bottomExtra = 28.dp,
        includeSystemBars = true,
    )

    val activeDetail = state.activeDetail
    val activeJar = activeDetail?.jar
    val activeSummary = activeDetail?.summary

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = screenPadding,
    ) {
        item(key = "challenge_top_bar", contentType = "top_bar") {
            ScreenTitle(
                title = activeJar?.title ?: "Challenge Jar",
                onBack = onBack,
                actions = {
                    if (activeJar != null) {
                        FilledTonalButton(
                            onClick = { openLogSheet(offenderIsMine = false) },
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = "Call out ${activeJar.partnerDisplayName}",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { activeSheetName = ChallengeSheetKind.SETTINGS.name },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Challenge settings",
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                },
            )
        }

        if (state.isLoading) {
            item(key = "challenge_loading", contentType = "loading") {
                PitakaLoadingState("Loading challenge jar…")
            }
            return@LazyColumn
        }

        if (activeDetail == null || activeJar == null || activeSummary == null) {
            item(key = "challenge_empty", contentType = "empty") {
                Spacer(modifier = Modifier.height(12.dp))
                EmptyState(
                    title = "Turn bad habits into savings",
                    body = "Start a Bad-for-Good Jar with your best friend. Log slips with photo proof and a note, move fines into Alkansya, and keep each other accountable offline or live across two phones.",
                    icon = Icons.Rounded.Savings,
                )
                Spacer(modifier = Modifier.height(16.dp))
                PrimaryButton(
                    text = "Create Challenge Jar",
                    onClick = { openCreateOrJoin(startOnJoinTab = false) },
                )
                Spacer(modifier = Modifier.height(10.dp))
                SecondaryButton(
                    text = "Join with Invite Code",
                    onClick = { openCreateOrJoin(startOnJoinTab = true) },
                )
            }
            return@LazyColumn
        }

        // Challenge Switcher row if user has multiple challenges
        if (state.challenges.size > 1) {
            item(key = "challenge_switcher", contentType = "switcher") {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    state.challenges.forEach { itemSummary ->
                        PitakaChip(
                            label = itemSummary.jar.title,
                            selected = itemSummary.jar.id == activeJar.id,
                            onClick = { onSelectChallenge(itemSummary.jar.id) },
                            reducedMotion = reducedMotion,
                        )
                    }
                    PitakaChip(
                        label = "New jar",
                        selected = false,
                        leadingIcon = Icons.Rounded.Add,
                        onClick = { openCreateOrJoin(startOnJoinTab = false) },
                        reducedMotion = reducedMotion,
                    )
                }
            }
        }

        // 1. COBALT PASSBOOK SCOREBOARD HERO (Option 3)
        item(key = "scoreboard_hero", contentType = "hero") {
            Spacer(modifier = Modifier.height(12.dp))
            ScoreboardHeroCard(
                summary = activeSummary,
                isSignedIn = state.authSessionState is AuthSessionState.SignedIn,
                isOnline = state.isOnline,
                syncStateSummary = state.syncStatus.state,
                reducedMotion = reducedMotion,
                onCopyOrShareCode = { code ->
                    copyInviteCodeAndShare(context, activeJar.title, code, onNotify)
                },
                onShareLocalJar = {
                    if (state.authSessionState is AuthSessionState.SignedIn) {
                        scope.launch {
                            onEnableSharing(activeJar.id).onFailure { err ->
                                onNotify(err.message ?: "Could not share challenge jar")
                            }
                        }
                    } else {
                        onOpenAuth()
                    }
                },
                onSyncNow = onSyncNow,
            )
        }

        // 2. PENDING DEPOSIT SETTLE STRIP (shown when user has unsettled pending slips)
        if (activeSummary.myPendingCentavos > 0L) {
            item(key = "pending_settle_strip", contentType = "pending_strip") {
                Spacer(modifier = Modifier.height(12.dp))
                PendingDepositStrip(
                    pendingCentavos = activeSummary.myPendingCentavos,
                    pendingCount = activeSummary.pendingMineCount,
                    onSettleAll = {
                        openSettleSheet(state.myPendingSlips.map { it.id })
                    },
                )
            }
        }

        // 3. TACTILE 2-COLUMN 1-TAP PENALTY PAD
        item(key = "penalty_pad_header", contentType = "section_header") {
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Tap a rule to log with proof",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { activeSheetName = ChallengeSheetKind.MANAGE_RULES.name },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Rules", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(
                    onClick = { openLogSheet(offenderIsMine = true, rule = null) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("+ Custom", color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (activeDetail.rules.isEmpty()) {
            item(key = "penalty_pad_empty", contentType = "pad_empty") {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PrimaryButton(
                        text = "Log a slip",
                        onClick = { openLogSheet(offenderIsMine = true, rule = null) },
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryButton(
                        text = "Add rules",
                        onClick = { activeSheetName = ChallengeSheetKind.MANAGE_RULES.name },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            val rows = activeDetail.rules.chunked(2)
            itemsIndexed(
                items = rows,
                key = { idx, pair -> "pad_row_${idx}_${pair.first().id}" },
                contentType = { _, _ -> "pad_row" },
            ) { rowIdx, pair ->
                if (rowIdx > 0) Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { rule ->
                        PenaltyPadTile(
                            rule = rule,
                            reducedMotion = reducedMotion,
                            onClick = { openLogSheet(offenderIsMine = true, rule = rule) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // 4. FILTERABLE SLIP TIMELINE
        item(key = "timeline_filters", contentType = "filters") {
            Spacer(modifier = Modifier.height(22.dp))
            PitakaDivider()
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChallengeFilter.entries.forEach { filter ->
                    val label = when (filter) {
                        ChallengeFilter.PARTNER -> activeJar.partnerDisplayName
                        ChallengeFilter.PENDING -> {
                            val pendingTotal = activeSummary.pendingMineCount + activeSummary.pendingPartnerCount
                            if (pendingTotal > 0) "Pending ($pendingTotal)" else "Pending"
                        }
                        else -> filter.label
                    }
                    PitakaChip(
                        label = label,
                        selected = state.selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        reducedMotion = reducedMotion,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        val slips = state.filteredSlips
        if (slips.isEmpty()) {
            item(key = "timeline_empty", contentType = "timeline_empty") {
                Spacer(modifier = Modifier.height(8.dp))
                EmptyState(
                    title = when (state.selectedFilter) {
                        ChallengeFilter.ALL -> "No slips logged yet"
                        ChallengeFilter.MINE -> "Clean record so far"
                        ChallengeFilter.PARTNER -> "No slips for ${activeJar.partnerDisplayName}"
                        ChallengeFilter.PENDING -> "No pending deposits"
                    },
                    body = when (state.selectedFilter) {
                        ChallengeFilter.PENDING -> "Every logged penalty is already deposited into Alkansya."
                        else -> "Tap any rule tile above or Call out ${activeJar.partnerDisplayName} to log a slip with photo proof."
                    },
                    icon = Icons.Rounded.PhotoCamera,
                )
            }
        } else {
            itemsIndexed(
                items = slips,
                key = { _, slip -> "slip_${slip.id}" },
                contentType = { _, _ -> "slip_row" },
            ) { index, slip ->
                ChallengeSlipRow(
                    slip = slip,
                    jar = activeJar,
                    onInspect = { inspectingSlipId = slip.id },
                    onSettleSingle = { openSettleSheet(listOf(slip.id)) },
                    onRetryProof = { onRetryProofDownload(activeJar.id, slip.id) },
                )
                if (index < slips.lastIndex) {
                    PitakaDivider(startIndent = 68.dp)
                }
            }
        }
    }

    // Active Sheets & Proof Lightbox
    val activeSheet = activeSheetName?.let { runCatching { ChallengeSheetKind.valueOf(it) }.getOrNull() }
    when (activeSheet) {
        ChallengeSheetKind.LOG_SLIP -> {
            if (activeDetail != null && activeJar != null) {
                LogSlipSheet(
                    jar = activeJar,
                    rules = activeDetail.rules,
                    initialOffenderIsMine = logSlipOffenderIsMine,
                    initialRuleId = logSlipRuleId,
                    initialRuleTitle = logSlipRuleTitle,
                    initialAmountCentavos = logSlipAmountCentavos,
                    everydayWallets = state.everydayWallets,
                    savingsBreakdowns = state.savingsBreakdowns,
                    defaultEverydayWalletId = state.defaultEverydayWalletId,
                    onDismiss = ::closeSheet,
                    onSave = { ruleId, ruleTitle, amountCentavos, note, offenderIsMine, proofFileName, proofSha256, depositNow, fromWalletId, toSavingsWalletId, targetGoalId, useCashJar ->
                        onLogSlip(
                            activeJar.id,
                            ruleId,
                            ruleTitle,
                            amountCentavos,
                            note,
                            offenderIsMine,
                            proofFileName,
                            proofSha256,
                            depositNow,
                            fromWalletId,
                            toSavingsWalletId,
                            targetGoalId,
                            useCashJar,
                        )
                    },
                )
            }
        }

        ChallengeSheetKind.SETTLE_PENDING -> {
            if (activeDetail != null && activeJar != null) {
                val targetSlips = activeDetail.slips.filter { it.id in settleTargetSlipIds }
                if (targetSlips.isNotEmpty()) {
                    SettleDepositSheet(
                        jar = activeJar,
                        slipsToSettle = targetSlips,
                        everydayWallets = state.everydayWallets,
                        savingsBreakdowns = state.savingsBreakdowns,
                        defaultEverydayWalletId = state.defaultEverydayWalletId,
                        onDismiss = ::closeSheet,
                        onConfirmSettle = { fromWalletId, toSavingsWalletId, targetGoalId, useCashJar ->
                            onSettlePendingSlips(
                                activeJar.id,
                                targetSlips.map { it.id },
                                fromWalletId,
                                toSavingsWalletId,
                                targetGoalId,
                                useCashJar,
                            )
                        },
                    )
                }
            }
        }

        ChallengeSheetKind.CREATE_OR_JOIN -> {
            CreateOrJoinChallengeSheet(
                startOnJoinTab = createOrJoinStartJoinTab,
                defaultSelfName = state.profileDisplayName.ifBlank {
                    (state.authSessionState as? AuthSessionState.SignedIn)?.user?.displayName.orEmpty()
                },
                isSignedIn = state.authSessionState is AuthSessionState.SignedIn,
                savingsBreakdowns = state.savingsBreakdowns,
                onOpenAuth = {
                    closeSheet()
                    onOpenAuth()
                },
                onDismiss = ::closeSheet,
                onCreate = onCreateChallenge,
                onJoin = onJoinChallengeByCode,
            )
        }

        ChallengeSheetKind.MANAGE_RULES -> {
            if (activeDetail != null && activeJar != null) {
                ManageRulesSheet(
                    rules = activeDetail.rules,
                    onDismiss = ::closeSheet,
                    onSaveRule = { ruleId, title, penaltyCentavos ->
                        onUpsertRule(activeJar.id, ruleId, title, penaltyCentavos)
                    },
                    onDeleteRule = { ruleId ->
                        onDeleteRule(activeJar.id, ruleId)
                    },
                )
            }
        }

        ChallengeSheetKind.SETTINGS -> {
            if (activeJar != null) {
                ChallengeSettingsSheet(
                    jar = activeJar,
                    isSignedIn = state.authSessionState is AuthSessionState.SignedIn,
                    savingsBreakdowns = state.savingsBreakdowns,
                    onDismiss = ::closeSheet,
                    onSave = { title, purpose, target, selfName, partnerName, walletId, goalId ->
                        onUpdateChallengeSettings(
                            activeJar.id,
                            title,
                            purpose,
                            target,
                            selfName,
                            partnerName,
                            walletId,
                            goalId,
                        )
                    },
                    onEnableSharing = { onEnableSharing(activeJar.id) },
                    onCopyCode = { code ->
                        copyInviteCodeAndShare(context, activeJar.title, code, onNotify)
                    },
                    onOpenAuth = {
                        closeSheet()
                        onOpenAuth()
                    },
                    onCreateAnother = {
                        openCreateOrJoin(startOnJoinTab = false)
                    },
                    onJoinAnother = {
                        openCreateOrJoin(startOnJoinTab = true)
                    },
                    onArchive = {
                        onArchiveChallenge(activeJar.id)
                    },
                )
            }
        }

        null -> Unit
    }

    val inspectingSlip = inspectingSlipId?.let { id ->
        activeDetail?.slips?.firstOrNull { it.id == id }
    }
    if (inspectingSlip != null && activeJar != null) {
        ProofViewerDialog(
            slip = inspectingSlip,
            jar = activeJar,
            onDismiss = { inspectingSlipId = null },
            onRetryDownload = { onRetryProofDownload(activeJar.id, inspectingSlip.id) },
            onSettleNow = {
                inspectingSlipId = null
                openSettleSheet(listOf(inspectingSlip.id))
            },
            onDelete = { alsoDeleteTransfer ->
                val result = onDeleteSlip(inspectingSlip.id, alsoDeleteTransfer)
                if (result.isSuccess) {
                    inspectingSlipId = null
                }
                result
            },
        )
    }
}

@Composable
private fun ScoreboardHeroCard(
    summary: ChallengeProgressSummary,
    isSignedIn: Boolean,
    isOnline: Boolean,
    syncStateSummary: ChallengeSyncStateSummary,
    reducedMotion: Boolean,
    onCopyOrShareCode: (String) -> Unit,
    onShareLocalJar: () -> Unit,
    onSyncNow: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val hero = extended.brandHero
    val jar = summary.jar
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val subtleRule = hero.onSurface.copy(alpha = 0.16f)

    val animatedMyShare by animateFloatAsState(
        targetValue = summary.myShareFraction,
        animationSpec = if (reducedMotion) snap() else PitakaMotion.LiquidSettleSpring,
        label = "challengeShareBar",
    )

    Surface(
        shape = MaterialTheme.shapes.large,
        color = hero.surface,
        border = BorderStroke(1.dp, hero.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .passbookSpineCraft(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = jar.purposeNote.ifBlank { "Combined Jar Pot" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = hero.onSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    jar.targetCentavos?.let { target ->
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Goal ${Money.formatPhp(target)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = hero.onSurface,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(hero.badgeSurface)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }

                RollingPesoText(
                    text = Money.formatPhp(summary.combinedDepositedCentavos),
                    style = PitakaAmountStyles.hero,
                    color = hero.onSurface,
                    reducedMotion = reducedMotion,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (summary.combinedPendingCentavos > 0L) {
                    Text(
                        text = "+${Money.formatPhp(summary.combinedPendingCentavos)} pending deposit",
                        style = MaterialTheme.typography.labelMedium,
                        color = hero.warningAccent,
                    )
                }

                // Dual-tone head-to-head share bar
                val myPct = (summary.myShareFraction * 100f).toInt()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(hero.track)
                        .semantics {
                            progressBarRangeInfo = ProgressBarRangeInfo(summary.myShareFraction, 0f..1f)
                            contentDescription = "Your share $myPct percent, ${jar.partnerDisplayName} ${100 - myPct} percent"
                        }
                        .drawBehind {
                            if (summary.combinedTotalCentavos <= 0L) return@drawBehind
                            val myW = size.width * animatedMyShare
                            val radius = CornerRadius(size.height / 2f, size.height / 2f)
                            drawRoundRect(
                                color = hero.warningAccent,
                                topLeft = Offset.Zero,
                                size = size,
                                cornerRadius = radius,
                            )
                            if (myW > 0.5f) {
                                drawRoundRect(
                                    color = hero.positiveAccent,
                                    topLeft = Offset.Zero,
                                    size = Size(myW, size.height),
                                    cornerRadius = radius,
                                )
                            }
                        },
                )

                if (largeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${jar.selfDisplayName}: ${Money.formatPhp(summary.myTotalCentavos)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = hero.positiveAccent,
                        )
                        Text(
                            text = "${jar.partnerDisplayName}: ${Money.formatPhp(summary.partnerTotalCentavos)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = hero.warningAccent,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${jar.selfDisplayName}: ${Money.formatPhp(summary.myTotalCentavos)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = hero.positiveAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${jar.partnerDisplayName}: ${Money.formatPhp(summary.partnerTotalCentavos)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = hero.warningAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(subtleRule),
            )

            // Footer: Invite code & Live Sync status
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(hero.footerSurface)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val inviteCode = jar.inviteCode
                if (jar.isShared && !inviteCode.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Share invite code $inviteCode",
                                onClick = { onCopyOrShareCode(inviteCode) },
                            )
                            .heightIn(min = 40.dp)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Code: $inviteCode",
                            style = MaterialTheme.typography.labelMedium,
                            color = hero.onSurface,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy invite code",
                            tint = hero.onSurfaceMuted,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .clickable(
                                role = Role.Button,
                                onClick = onShareLocalJar,
                            )
                            .heightIn(min = 40.dp)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = hero.onSurface,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (isSignedIn) "Share with friend" else "Sign in to share",
                            style = MaterialTheme.typography.labelMedium,
                            color = hero.onSurface,
                        )
                    }
                }

                val (syncIcon, syncLabel) = when {
                    !jar.isShared -> Icons.Rounded.CloudOff to "Offline local"
                    !isSignedIn -> Icons.Rounded.CloudOff to "Sign in to sync"
                    !isOnline -> Icons.Rounded.CloudOff to if (summary.pendingSyncCount > 0) {
                        "Offline (${summary.pendingSyncCount} queued)"
                    } else {
                        "Offline-ready"
                    }
                    syncStateSummary == ChallengeSyncStateSummary.SYNCING ->
                        Icons.Rounded.CloudSync to "Syncing..."
                    summary.pendingSyncCount > 0 ->
                        Icons.Rounded.CloudSync to "${summary.pendingSyncCount} pending sync"
                    syncStateSummary == ChallengeSyncStateSummary.ERROR ->
                        Icons.Rounded.Refresh to "Retry sync"
                    else -> Icons.Rounded.CloudDone to if (jar.hasJoinedPartner) "Live synced" else "Waiting for friend"
                }

                Row(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .clickable(
                            enabled = jar.isShared && isSignedIn,
                            role = Role.Button,
                            onClick = onSyncNow,
                        )
                        .heightIn(min = 40.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = syncIcon,
                        contentDescription = null,
                        tint = hero.onSurfaceMuted,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = syncLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = hero.onSurfaceMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun PendingDepositStrip(
    pendingCentavos: Long,
    pendingCount: Int,
    onSettleAll: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = extended.warningContainer,
        border = BorderStroke(1.dp, extended.divider),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Pending deposit to Alkansya",
                    style = MaterialTheme.typography.labelLarge,
                    color = extended.warning,
                )
                Text(
                    text = "${Money.formatPhp(pendingCentavos)} across $pendingCount slip${if (pendingCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            FilledTonalButton(
                onClick = onSettleAll,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = extended.warning,
                    contentColor = MaterialTheme.colorScheme.surface,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Deposit", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun PenaltyPadTile(
    rule: ChallengeRule,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current

    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        color = extended.fill,
        border = BorderStroke(1.dp, extended.divider),
        modifier = modifier
            .heightIn(min = 68.dp)
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.965f,
                reducedMotion = reducedMotion,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = rule.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = Money.formatPhp(rule.penaltyCentavos),
                style = PitakaAmountStyles.section,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ChallengeSlipRow(
    slip: ChallengeSlip,
    jar: ChallengeJar,
    onInspect: () -> Unit,
    onSettleSingle: () -> Unit,
    onRetryProof: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val isMine = slip.isMine(jar)
    val offenderName = if (isMine) jar.selfDisplayName else jar.partnerDisplayName
    val timestampText = remember(slip.occurredAtMillis) {
        Instant.ofEpochMilli(slip.occurredAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(SlipDateTimeFormatter)
    }
    val isDeposited = slip.depositStatus == ChallengeDepositStatus.DEPOSITED

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onInspect)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        ProofThumbnail(
            fileName = slip.proofFileName,
            proofSyncState = slip.proofSyncState,
            onClick = {
                if (slip.proofFileName == null && slip.proofSyncState == ChallengeProofSyncState.FAILED) {
                    onRetryProof()
                } else {
                    onInspect()
                }
            },
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = slip.ruleTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = Money.formatPhp(slip.amountCentavos),
                    style = PitakaAmountStyles.row,
                    color = if (isDeposited) extended.positive else extended.warning,
                    maxLines = 1,
                )
            }

            Text(
                text = slip.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val roleSuffix = if (slip.isCallOut) " (called out)" else ""
                Text(
                    text = "$offenderName$roleSuffix, $timestampText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                when {
                    isDeposited -> {
                        Text(
                            text = "Deposited",
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.positive,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(extended.positiveContainer)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    isMine -> {
                        Text(
                            text = "Settle",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.extraSmall)
                                .clickable(role = Role.Button, onClick = onSettleSingle)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    else -> {
                        Text(
                            text = "Pending",
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.warning,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(extended.warningContainer)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProofThumbnail(
    fileName: String?,
    proofSyncState: ChallengeProofSyncState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val extended = PitakaThemeDefaults.colors
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = fileName) {
        value = withContext(Dispatchers.IO) {
            val file = ChallengeProofStorageManager.resolveFile(context, fileName) ?: return@withContext null
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                var sample = 1
                while (maxDim / sample > 240) sample *= 2
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sample },
                )?.asImageBitmap()
            }.getOrNull()
        }
    }

    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = extended.control,
        border = BorderStroke(1.dp, extended.divider),
        modifier = modifier.size(56.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            when {
                bitmap != null -> {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = "Proof photo thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                proofSyncState == ChallengeProofSyncState.PENDING_DOWNLOAD -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                proofSyncState == ChallengeProofSyncState.FAILED -> {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Retry proof photo download",
                        tint = extended.warning,
                        modifier = Modifier.size(20.dp),
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = "Proof photo",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

private fun copyInviteCodeAndShare(
    context: Context,
    challengeTitle: String,
    code: String,
    onNotify: (String) -> Unit,
) {
    runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Pitaka Challenge Invite Code", code))
    }
    onNotify("Copied invite code $code")
    runCatching {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Join my Pitaka Challenge Jar \"$challengeTitle\" with invite code: $code",
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share invite code").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
