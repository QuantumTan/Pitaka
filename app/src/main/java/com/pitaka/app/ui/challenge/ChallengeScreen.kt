package com.pitaka.app.ui.challenge

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import com.pitaka.app.domain.model.ChallengeSyncState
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
    MEMBERS,
    SETTINGS,
}

internal fun challengeShortFirstName(fullName: String): String {
    val clean = fullName.trim()
    if (clean.isEmpty()) return "Friend"
    return clean.substringBefore(" ").ifBlank { clean }
}

internal fun challengeInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2).uppercase(Locale.US)
        else -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
    }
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
    onScreenVisible: () -> Unit = {},
    initialQuickAction: ChallengeQuickLaunchAction? = null,
    onQuickActionConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeSheetName by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetOpenNonce by rememberSaveable { mutableIntStateOf(0) }
    var logSlipOffenderIsMine by rememberSaveable { mutableStateOf(true) }
    var logSlipRuleId by rememberSaveable { mutableStateOf<String?>(null) }
    var logSlipRuleTitle by rememberSaveable { mutableStateOf("") }
    var logSlipAmountCentavos by rememberSaveable { mutableStateOf<Long?>(null) }
    var settleTargetSlipIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var createOrJoinStartJoinTab by rememberSaveable { mutableStateOf(false) }
    var inspectingSlipId by rememberSaveable { mutableStateOf<String?>(null) }
    var showInviteDialog by rememberSaveable { mutableStateOf(false) }
    var isEnablingShare by remember { mutableStateOf(false) }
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

    LaunchedEffect(Unit) {
        onScreenVisible()
    }

    fun openLogSheet(
        offenderIsMine: Boolean,
        rule: ChallengeRule? = null,
    ) {
        logSlipOffenderIsMine = offenderIsMine
        logSlipRuleId = rule?.id
        logSlipRuleTitle = rule?.title.orEmpty()
        logSlipAmountCentavos = rule?.penaltyCentavos
        sheetOpenNonce++
        activeSheetName = ChallengeSheetKind.LOG_SLIP.name
    }

    fun openSettleSheet(slipIds: List<String>) {
        if (slipIds.isEmpty()) return
        settleTargetSlipIds = slipIds
        sheetOpenNonce++
        activeSheetName = ChallengeSheetKind.SETTLE_PENDING.name
    }

    fun openCreateOrJoin(startOnJoinTab: Boolean) {
        createOrJoinStartJoinTab = startOnJoinTab
        sheetOpenNonce++
        activeSheetName = ChallengeSheetKind.CREATE_OR_JOIN.name
    }

    fun openManageRules() {
        sheetOpenNonce++
        activeSheetName = ChallengeSheetKind.MANAGE_RULES.name
    }

    fun openMembers() {
        sheetOpenNonce++
        activeSheetName = ChallengeSheetKind.MEMBERS.name
    }

    fun openSettings() {
        sheetOpenNonce++
        activeSheetName = ChallengeSheetKind.SETTINGS.name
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
    val isSignedIn = state.authSessionState is AuthSessionState.SignedIn

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = screenPadding,
    ) {
        item(key = "challenge_top_bar", contentType = "top_bar") {
            if (activeJar == null) {
                ScreenTitle(
                    title = "Challenge Jar",
                    onBack = onBack,
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.padding(end = 2.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Text(
                        text = activeJar.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = if (largeFont) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() },
                    )
                    IconButton(onClick = ::openMembers) {
                        Icon(
                            imageVector = Icons.Rounded.Group,
                            contentDescription = "Challenge members",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    IconButton(onClick = ::openSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Challenge settings",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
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
                    body = "Create your own challenge with your best friend, set your own rules and amounts, attach photo proof + notes for every slip, and deposit into Alkansya.",
                    icon = Icons.Rounded.Savings,
                )
                if (!isSignedIn) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = extended.fill,
                        border = BorderStroke(1.dp, extended.divider),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Sync live across two phones",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Sign in first to generate or join with a 6-character invite code.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(
                                onClick = onOpenAuth,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Sign in")
                            }
                        }
                    }
                }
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

        // 1. COBALT PASSBOOK SCOREBOARD HERO
        item(key = "scoreboard_hero", contentType = "hero") {
            Spacer(modifier = Modifier.height(10.dp))
            ScoreboardHeroCard(
                summary = activeSummary,
                isSignedIn = isSignedIn,
                isOnline = state.isOnline,
                isEnablingShare = isEnablingShare,
                syncStateSummary = state.syncStatus.state,
                reducedMotion = reducedMotion,
                onOpenMembers = ::openMembers,
                onOpenInviteCode = { showInviteDialog = true },
                onGenerateInviteCode = {
                    if (!isSignedIn) {
                        onOpenAuth()
                    } else if (!isEnablingShare) {
                        scope.launch {
                            isEnablingShare = true
                            val result = onEnableSharing(activeJar.id)
                            isEnablingShare = false
                            if (result.isSuccess) {
                                requestNotificationPermissionIfNeeded()
                                showInviteDialog = true
                            } else {
                                onNotify(result.exceptionOrNull()?.message ?: "Could not generate invite code")
                            }
                        }
                    }
                },
                onOpenAuth = onOpenAuth,
                onSyncNow = onSyncNow,
            )
        }

        // 1b. VISIBLE SYNC ERROR BANNER (never hide real cloud errors)
        if (
            activeJar.isShared &&
            isSignedIn &&
            state.syncStatus.state == ChallengeSyncStateSummary.ERROR &&
            !state.syncStatus.lastErrorMessage.isNullOrBlank()
        ) {
            item(key = "sync_error_banner", contentType = "error_banner") {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = extended.negativeContainer,
                    border = BorderStroke(1.dp, extended.negative.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = extended.negative,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = state.syncStatus.lastErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onSyncNow,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Retry", color = extended.negative)
                        }
                    }
                }
            }
        }

        // 2. BALANCED EQUAL-HEIGHT PRIMARY ACTION ROW (Log slip + Call out friend)
        item(key = "primary_actions", contentType = "actions") {
            Spacer(modifier = Modifier.height(14.dp))
            val partnerShortName = remember(activeJar.partnerDisplayName) {
                challengeShortFirstName(activeJar.partnerDisplayName)
            }
            if (largeFont) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        text = "Log my slip",
                        onClick = { openLogSheet(offenderIsMine = true, rule = null) },
                    )
                    SecondaryButton(
                        text = "Call out ${activeJar.partnerDisplayName}",
                        onClick = { openLogSheet(offenderIsMine = false, rule = null) },
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val logInteraction = remember { MutableInteractionSource() }
                    val callOutInteraction = remember { MutableInteractionSource() }
                    val haptics = LocalHapticFeedback.current
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            openLogSheet(offenderIsMine = true, rule = null)
                        },
                        interactionSource = logInteraction,
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .tactilePress(
                                interactionSource = logInteraction,
                                pressedScale = 0.975f,
                                reducedMotion = reducedMotion,
                            ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Log my slip",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            openLogSheet(offenderIsMine = false, rule = null)
                        },
                        interactionSource = callOutInteraction,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .tactilePress(
                                interactionSource = callOutInteraction,
                                pressedScale = 0.975f,
                                reducedMotion = reducedMotion,
                            ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Call out $partnerShortName",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // 3. PENDING DEPOSIT SETTLE STRIP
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

        // 4. USER-DEFINED 1-TAP PENALTY PAD
        item(key = "penalty_pad_header", contentType = "section_header") {
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Your penalty rules",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = ::openManageRules,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = if (activeDetail.rules.isEmpty()) "+ Add rules" else "Edit rules",
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        if (activeDetail.rules.isEmpty()) {
            item(key = "penalty_pad_empty", contentType = "pad_empty") {
                Surface(
                    onClick = ::openManageRules,
                    shape = MaterialTheme.shapes.medium,
                    color = extended.fill,
                    border = BorderStroke(1.dp, extended.divider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "No 1-tap penalty rules yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Add your own rules & peso fines for 1-tap logging.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add rule",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { rule ->
                        PenaltyPadTile(
                            rule = rule,
                            reducedMotion = reducedMotion,
                            onClick = { openLogSheet(offenderIsMine = true, rule = rule) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // 5. FILTERABLE SLIP TIMELINE
        item(key = "timeline_filters", contentType = "filters") {
            Spacer(modifier = Modifier.height(20.dp))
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
                val partnerShortName = remember(activeJar.partnerDisplayName) {
                    challengeShortFirstName(activeJar.partnerDisplayName)
                }
                EmptyState(
                    title = when (state.selectedFilter) {
                        ChallengeFilter.ALL -> "No slips logged yet"
                        ChallengeFilter.MINE -> "Clean record so far"
                        ChallengeFilter.PARTNER -> "No slips for ${activeJar.partnerDisplayName}"
                        ChallengeFilter.PENDING -> "No pending deposits"
                    },
                    body = when (state.selectedFilter) {
                        ChallengeFilter.PENDING -> "Every logged penalty is already deposited into Alkansya."
                        ChallengeFilter.ALL -> "Tap Log my slip, Call out $partnerShortName, or a penalty rule above to log with photo proof."
                        else -> "Nothing matches this filter yet."
                    },
                    actionLabel = if (state.selectedFilter != ChallengeFilter.ALL) "Show all slips" else null,
                    onAction = if (state.selectedFilter != ChallengeFilter.ALL) {
                        { onSelectFilter(ChallengeFilter.ALL) }
                    } else null,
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

    // Active Sheets keyed by sheetOpenNonce so reopened sheets always start fresh and responsive
    val activeSheet = activeSheetName?.let { runCatching { ChallengeSheetKind.valueOf(it) }.getOrNull() }
    when (activeSheet) {
        ChallengeSheetKind.LOG_SLIP -> {
            if (activeDetail != null && activeJar != null) {
                key("log_slip_$sheetOpenNonce") {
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
        }

        ChallengeSheetKind.SETTLE_PENDING -> {
            if (activeDetail != null && activeJar != null) {
                val targetSlips = activeDetail.slips.filter { it.id in settleTargetSlipIds }
                if (targetSlips.isNotEmpty()) {
                    key("settle_$sheetOpenNonce") {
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
        }

        ChallengeSheetKind.CREATE_OR_JOIN -> {
            key("create_join_$sheetOpenNonce") {
                CreateOrJoinChallengeSheet(
                    startOnJoinTab = createOrJoinStartJoinTab,
                    defaultSelfName = state.profileDisplayName.ifBlank {
                        (state.authSessionState as? AuthSessionState.SignedIn)?.user?.displayName.orEmpty()
                    },
                    isSignedIn = isSignedIn,
                    savingsBreakdowns = state.savingsBreakdowns,
                    onOpenAuth = {
                        closeSheet()
                        onOpenAuth()
                    },
                    onDismiss = ::closeSheet,
                    onCreate = { title, purpose, target, selfName, partnerName, walletId, goalId, rules, shareOnline ->
                        val res = onCreateChallenge(
                            title, purpose, target, selfName, partnerName, walletId, goalId, rules, shareOnline,
                        )
                        if (res.isSuccess && shareOnline && isSignedIn) {
                            requestNotificationPermissionIfNeeded()
                            showInviteDialog = true
                        }
                        res
                    },
                    onJoin = { rawCode, displayName ->
                        val res = onJoinChallengeByCode(rawCode, displayName)
                        if (res.isSuccess) {
                            requestNotificationPermissionIfNeeded()
                        }
                        res
                    },
                )
            }
        }

        ChallengeSheetKind.MANAGE_RULES -> {
            if (activeDetail != null && activeJar != null) {
                key("manage_rules_$sheetOpenNonce") {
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
        }

        ChallengeSheetKind.MEMBERS -> {
            if (activeDetail != null && activeJar != null && activeSummary != null) {
                key("members_$sheetOpenNonce") {
                    ChallengeMembersSheet(
                        detail = activeDetail,
                        isSignedIn = isSignedIn,
                        isEnablingShare = isEnablingShare,
                        syncStatus = state.syncStatus,
                        onDismiss = ::closeSheet,
                        onFilterByMember = { filter ->
                            onSelectFilter(filter)
                            closeSheet()
                        },
                        onOpenInviteCode = {
                            closeSheet()
                            showInviteDialog = true
                        },
                        onCopyInviteCode = { code ->
                            copyInviteCodeOnly(context, code, onNotify)
                        },
                        onShareInviteCode = { code ->
                            shareInviteCodeText(context, activeJar.title, code)
                        },
                        onGenerateInviteCode = {
                            if (!isSignedIn) {
                                closeSheet()
                                onOpenAuth()
                            } else if (!isEnablingShare) {
                                scope.launch {
                                    isEnablingShare = true
                                    val res = onEnableSharing(activeJar.id)
                                    isEnablingShare = false
                                    if (res.isSuccess) {
                                        requestNotificationPermissionIfNeeded()
                                        closeSheet()
                                        showInviteDialog = true
                                    } else {
                                        onNotify(res.exceptionOrNull()?.message ?: "Could not generate invite code")
                                    }
                                }
                            }
                        },
                        onSyncNow = onSyncNow,
                    )
                }
            }
        }

        ChallengeSheetKind.SETTINGS -> {
            if (activeJar != null) {
                key("settings_$sheetOpenNonce") {
                    ChallengeSettingsSheet(
                        jar = activeJar,
                        isSignedIn = isSignedIn,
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
                        onEnableSharing = {
                            val res = onEnableSharing(activeJar.id)
                            if (res.isSuccess) {
                                requestNotificationPermissionIfNeeded()
                                closeSheet()
                                showInviteDialog = true
                            }
                            res
                        },
                        onOpenMembers = {
                            openMembers()
                        },
                        onOpenInviteDialog = {
                            closeSheet()
                            showInviteDialog = true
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
        }

        null -> Unit
    }

    if (showInviteDialog && activeJar != null && !activeJar.inviteCode.isNullOrBlank()) {
        InviteCodeDialog(
            challengeTitle = activeJar.title,
            inviteCode = activeJar.inviteCode,
            hasJoinedPartner = activeJar.hasJoinedPartner,
            isPublished = activeJar.syncState == ChallengeSyncState.SYNCED,
            syncStatus = state.syncStatus,
            onDismiss = { showInviteDialog = false },
            onCopyCode = { code ->
                copyInviteCodeOnly(context, code, onNotify)
            },
            onShareCode = { code ->
                shareInviteCodeText(context, activeJar.title, code)
            },
            onRetrySync = onSyncNow,
        )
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
    isEnablingShare: Boolean,
    syncStateSummary: ChallengeSyncStateSummary,
    reducedMotion: Boolean,
    onOpenMembers: () -> Unit,
    onOpenInviteCode: () -> Unit,
    onGenerateInviteCode: () -> Unit,
    onOpenAuth: () -> Unit,
    onSyncNow: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val hero = extended.brandHero
    val jar = summary.jar
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val subtleRule = hero.onSurface.copy(alpha = 0.16f)
    val selfInitials = remember(jar.selfDisplayName) { challengeInitials(jar.selfDisplayName) }
    val partnerInitials = remember(jar.partnerDisplayName) { challengeInitials(jar.partnerDisplayName) }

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
                        val goalPct = summary.goalProgressFraction?.let { (it * 100f).toInt() } ?: 0
                        val goalLabel = if (summary.combinedDepositedCentavos > 0L) {
                            "$goalPct% of ${Money.formatPhp(target)}"
                        } else {
                            "Goal ${Money.formatPhp(target)}"
                        }
                        Text(
                            text = goalLabel,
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

                val myPct = (summary.myShareFraction * 100f).toInt()
                val hasAnyActivity = summary.combinedTotalCentavos > 0L
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (hasAnyActivity) 8.dp else 4.dp)
                        .clip(CircleShape)
                        .background(hero.track)
                        .semantics {
                            progressBarRangeInfo = ProgressBarRangeInfo(summary.myShareFraction, 0f..1f)
                            contentDescription = if (!hasAnyActivity) {
                                "No slips logged yet"
                            } else {
                                "Your share $myPct percent, ${jar.partnerDisplayName} ${100 - myPct} percent"
                            }
                        }
                        .drawBehind {
                            if (!hasAnyActivity) return@drawBehind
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
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${jar.partnerDisplayName}: ${Money.formatPhp(summary.partnerTotalCentavos)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = hero.warningAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }

                // Tappable Member Roster Summary Pill inside Hero
                val memberStatusText = when {
                    jar.hasJoinedPartner -> "2 of 2 joined"
                    jar.isShared -> "1 of 2 joined, invite pending"
                    else -> "1 member (private jar)"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(hero.badgeSurface)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "View challenge members",
                            onClick = onOpenMembers,
                        )
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(modifier = Modifier.width(44.dp).height(26.dp)) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(hero.positiveAccent.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = selfInitials,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = hero.onSurface,
                                maxLines = 1,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .offset(x = 18.dp)
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(
                                    if (jar.hasJoinedPartner) {
                                        hero.warningAccent.copy(alpha = 0.30f)
                                    } else {
                                        hero.surface.copy(alpha = 0.65f)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = partnerInitials,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (jar.hasJoinedPartner) hero.onSurface else hero.onSurfaceMuted,
                                maxLines = 1,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (jar.hasJoinedPartner) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = hero.positiveAccent,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = memberStatusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = hero.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Members",
                            style = MaterialTheme.typography.labelSmall,
                            color = hero.onSurfaceMuted,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = hero.onSurfaceMuted,
                            modifier = Modifier.size(16.dp),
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

            // Footer: Invite code action & Live Sync status
            val inviteCode = jar.inviteCode
            val leftFooter: @Composable () -> Unit = {
                if (jar.isShared && !inviteCode.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Open invite code $inviteCode",
                                onClick = onOpenInviteCode,
                            )
                            .heightIn(min = 44.dp)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Code: $inviteCode",
                            style = MaterialTheme.typography.labelMedium,
                            color = hero.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "View or copy invite code",
                            tint = hero.onSurfaceMuted,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .clickable(
                                enabled = !isEnablingShare,
                                role = Role.Button,
                                onClick = onGenerateInviteCode,
                            )
                            .heightIn(min = 44.dp)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isEnablingShare) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = hero.onSurface,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = hero.onSurface,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        Text(
                            text = when {
                                isEnablingShare -> "Generating..."
                                isSignedIn -> "Generate code"
                                else -> "Sign in to share"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = hero.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            val (syncIcon, syncLabel, syncAction) = when {
                !jar.isShared -> Triple(Icons.Rounded.Lock, "Private jar", onGenerateInviteCode)
                !isSignedIn -> Triple(Icons.Rounded.CloudOff, "Sign in to sync", onOpenAuth)
                syncStateSummary == ChallengeSyncStateSummary.SYNCING ->
                    Triple(Icons.Rounded.CloudSync, "Syncing...", onSyncNow)
                syncStateSummary == ChallengeSyncStateSummary.ERROR ->
                    Triple(Icons.Rounded.Refresh, "Retry sync", onSyncNow)
                syncStateSummary == ChallengeSyncStateSummary.SYNCED && summary.pendingSyncCount == 0 ->
                    Triple(
                        Icons.Rounded.CloudDone,
                        if (jar.hasJoinedPartner) "Live synced" else "Waiting for friend",
                        onSyncNow,
                    )
                !isOnline && summary.pendingSyncCount > 0 ->
                    Triple(Icons.Rounded.CloudOff, "Pending (${summary.pendingSyncCount})", onSyncNow)
                !isOnline ->
                    Triple(Icons.Rounded.CloudOff, "Tap to sync", onSyncNow)
                summary.pendingSyncCount > 0 ->
                    Triple(Icons.Rounded.CloudSync, "${summary.pendingSyncCount} pending", onSyncNow)
                else -> Triple(
                    Icons.Rounded.CloudDone,
                    if (jar.hasJoinedPartner) "Live synced" else "Waiting for friend",
                    onSyncNow,
                )
            }

            val rightFooter: @Composable () -> Unit = {
                Row(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .clickable(
                            role = Role.Button,
                            onClick = syncAction,
                        )
                        .heightIn(min = 44.dp)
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
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (largeFont) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(hero.footerSurface)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    leftFooter()
                    rightFooter()
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(hero.footerSurface)
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f, fill = false)) { leftFooter() }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f, fill = false)) { rightFooter() }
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
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = extended.warningContainer,
        border = BorderStroke(1.dp, extended.divider),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (largeFont) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                FilledTonalButton(
                    onClick = onSettleAll,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = extended.warning,
                        contentColor = MaterialTheme.colorScheme.surface,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text("Deposit", style = MaterialTheme.typography.labelLarge)
                }
            }
        } else {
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
            .heightIn(min = 96.dp)
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.965f,
                reducedMotion = reducedMotion,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = rule.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = Money.formatPhp(rule.penaltyCentavos),
                    style = PitakaAmountStyles.section,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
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
                        TextButton(
                            onClick = onSettleSingle,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Settle", style = MaterialTheme.typography.labelMedium)
                        }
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

private fun copyInviteCodeOnly(
    context: Context,
    code: String,
    onNotify: (String) -> Unit,
) {
    runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Pitaka Challenge Invite Code", code))
    }
    onNotify("Copied invite code $code")
}

private fun shareInviteCodeText(
    context: Context,
    challengeTitle: String,
    code: String,
) {
    runCatching {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Join my Pitaka Challenge Jar \"$challengeTitle\" with invite code: $code",
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, "Share invite code").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }
}
