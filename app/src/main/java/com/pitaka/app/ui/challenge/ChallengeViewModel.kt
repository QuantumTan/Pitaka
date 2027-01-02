package com.pitaka.app.ui.challenge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.AuthRepository
import com.pitaka.app.data.repository.ChallengeRepository
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.data.sync.ChallengeSyncManager
import com.pitaka.app.data.sync.ChallengeSyncStatus
import com.pitaka.app.data.sync.ConnectivityMonitor
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.calculator.suspendRunCatching
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.ChallengeFilter
import com.pitaka.app.domain.model.StarterPenaltyRule
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.usecase.UndoAction
import com.pitaka.app.ui.app.PrintedReceiptSlip
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ChallengeViewModel(
    private val challengeRepository: ChallengeRepository,
    private val walletRepository: WalletRepository,
    private val savingsRepository: SavingsRepository,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val connectivityMonitor: ConnectivityMonitor,
    private val challengeSyncManager: ChallengeSyncManager,
    private val feedbackBus: UiFeedbackBus,
) : ViewModel() {

    private val selectedChallengeIdFlow = MutableStateFlow<String?>(null)
    private val selectedFilterFlow = MutableStateFlow(ChallengeFilter.ALL)

    private data class SyncAndAuthSnapshot(
        val authSessionState: AuthSessionState,
        val isOnline: Boolean,
        val syncStatus: ChallengeSyncStatus,
        val profileDisplayName: String,
        val lastUsedWalletId: String?,
    )

    private data class WalletAndSavingsSnapshot(
        val allWallets: List<com.pitaka.app.domain.model.WalletWithBalance>,
        val savingsBreakdowns: List<com.pitaka.app.domain.model.SavingsWalletBreakdown>,
    )

    private val activeChallengeIdFlow = combine(
        challengeRepository.observeActiveChallengesWithSummary(),
        selectedChallengeIdFlow,
    ) { list, requestedId ->
        val resolvedId = requestedId?.takeIf { id -> list.any { it.jar.id == id } }
            ?: list.firstOrNull()?.jar?.id
        list to resolvedId
    }

    private val syncAndAuthFlow = combine(
        authRepository.sessionState,
        connectivityMonitor.isOnline,
        challengeSyncManager.status,
        settingsRepository.profileDisplayName,
        settingsRepository.lastUsedWalletId,
    ) { auth, online, syncStatus, profileName, lastWalletId ->
        SyncAndAuthSnapshot(
            authSessionState = auth,
            isOnline = online,
            syncStatus = syncStatus,
            profileDisplayName = profileName,
            lastUsedWalletId = lastWalletId,
        )
    }

    private val walletAndSavingsFlow = combine(
        walletRepository.observeWalletBalances(),
        savingsRepository.observeSavingsBreakdown(),
    ) { wallets, breakdowns ->
        WalletAndSavingsSnapshot(
            allWallets = wallets,
            savingsBreakdowns = breakdowns,
        )
    }

    val uiState: StateFlow<ChallengeUiState> = activeChallengeIdFlow
        .flatMapLatest { (summaries, resolvedId) ->
            val detailFlow = if (resolvedId != null) {
                challengeRepository.observeChallengeDetail(resolvedId)
            } else {
                flowOf(null)
            }
            combine(
                detailFlow,
                selectedFilterFlow,
                walletAndSavingsFlow,
                syncAndAuthFlow,
            ) { detail, filter, walletSnap, syncSnap ->
                val everydayWallets = walletSnap.allWallets.filter {
                    !it.wallet.isArchived && it.wallet.kind != WalletKind.SAVINGS
                }
                val defaultWalletId = syncSnap.lastUsedWalletId
                    ?.takeIf { id -> everydayWallets.any { it.wallet.id == id } }
                    ?: everydayWallets.firstOrNull()?.wallet?.id

                ChallengeUiState(
                    challenges = summaries,
                    selectedChallengeId = resolvedId,
                    activeDetail = detail,
                    selectedFilter = filter,
                    allWallets = walletSnap.allWallets,
                    savingsBreakdowns = walletSnap.savingsBreakdowns,
                    defaultEverydayWalletId = defaultWalletId,
                    profileDisplayName = syncSnap.profileDisplayName,
                    authSessionState = syncSnap.authSessionState,
                    isOnline = syncSnap.isOnline,
                    syncStatus = syncSnap.syncStatus,
                    isLoading = false,
                )
            }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ChallengeUiState(isLoading = true),
        )

    fun onScreenVisible() {
        challengeSyncManager.onForeground()
    }

    fun selectChallenge(challengeId: String) {
        selectedChallengeIdFlow.value = challengeId
        selectedFilterFlow.value = ChallengeFilter.ALL
    }

    fun selectFilter(filter: ChallengeFilter) {
        selectedFilterFlow.value = filter
    }

    fun syncNow() {
        challengeSyncManager.requestSyncAsync(forceNetworkAttempt = true)
    }

    fun retryProofDownload(challengeId: String, slipId: String) {
        viewModelScope.launch {
            val ok = challengeSyncManager.retryProofDownload(challengeId, slipId)
            if (!ok) {
                feedbackBus.emit("Could not download proof photo yet. Try again when online.")
            }
        }
    }

    suspend fun createChallenge(
        title: String,
        purposeNote: String,
        targetCentavos: Long?,
        selfDisplayName: String,
        partnerDisplayName: String,
        linkedSavingsWalletId: String?,
        linkedSavingsGoalId: String?,
        starterRules: List<StarterPenaltyRule>,
        shareOnline: Boolean,
    ): Result<String> = suspendRunCatching {
        val signedInUid = (authRepository.sessionState.value as? AuthSessionState.SignedIn)?.user?.uid
        val id = challengeRepository.createChallenge(
            title = title,
            purposeNote = purposeNote,
            targetCentavos = targetCentavos,
            selfDisplayName = selfDisplayName,
            partnerDisplayName = partnerDisplayName,
            linkedSavingsWalletId = linkedSavingsWalletId,
            linkedSavingsGoalId = linkedSavingsGoalId,
            starterRules = starterRules,
            shareOnline = shareOnline,
            creatorUid = signedInUid,
        )
        selectedChallengeIdFlow.value = id
        if (shareOnline && signedInUid != null) {
            val synced = challengeSyncManager.syncAllNow(forceNetworkAttempt = true)
            if (synced) {
                feedbackBus.emit("Created ${title.trim()}. Your invite code is live!")
            } else {
                val err = challengeSyncManager.status.value.lastErrorMessage
                feedbackBus.emit(err ?: "Created ${title.trim()}. Code saved locally. Tap Retry to upload.")
            }
        } else {
            feedbackBus.emit("Created ${title.trim()}")
        }
        id
    }

    suspend fun joinChallengeByCode(
        rawCode: String,
        displayName: String,
    ): Result<String> = suspendRunCatching {
        val joinedId = challengeSyncManager.joinChallengeByCode(
            rawCode = rawCode,
            joiningDisplayName = displayName,
        )
        selectedChallengeIdFlow.value = joinedId
        feedbackBus.emit("Joined challenge jar!")
        joinedId
    }

    suspend fun enableSharing(challengeId: String): Result<String> = suspendRunCatching {
        val user = (authRepository.sessionState.value as? AuthSessionState.SignedIn)?.user
            ?: error("Sign in to your Pitaka account first to generate a live invite code.")
        val code = challengeRepository.enableSharing(
            challengeId = challengeId,
            creatorUid = user.uid,
            selfDisplayName = settingsRepository.profileDisplayName.value.ifBlank { user.displayName },
        )
        val synced = challengeSyncManager.syncAllNow(forceNetworkAttempt = true)
        if (synced) {
            feedbackBus.emit("Invite code $code is live and ready to share!")
        } else {
            val err = challengeSyncManager.status.value.lastErrorMessage
            feedbackBus.emit(err ?: "Code $code created locally. Tap Retry to publish.")
        }
        code
    }

    suspend fun logSlip(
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
    ): Result<Unit> = suspendRunCatching {
        val result = challengeRepository.logSlip(
            challengeId = challengeId,
            ruleId = ruleId,
            ruleTitle = ruleTitle,
            amountCentavos = amountCentavos,
            note = note,
            offenderIsMine = offenderIsMine,
            proofFileName = proofFileName,
            proofSha256 = proofSha256,
            depositNow = depositNow,
            fromWalletId = fromWalletId,
            toSavingsWalletId = toSavingsWalletId,
            targetGoalId = targetGoalId,
            usePhysicalCashJar = usePhysicalCashJar,
        )
        if (offenderIsMine && depositNow && fromWalletId != null) {
            settingsRepository.setLastUsedWalletId(fromWalletId)
        }
        challengeSyncManager.requestSyncAsync()

        val jar = uiState.value.activeDetail?.jar
        val partnerName = jar?.partnerDisplayName ?: "Friend"
        if (offenderIsMine && depositNow) {
            val fromName = uiState.value.allWallets.firstOrNull { it.wallet.id == fromWalletId }?.wallet?.name
            val toName = uiState.value.allWallets.firstOrNull { it.wallet.id == toSavingsWalletId }?.wallet?.name
            val subtitle = if (usePhysicalCashJar || fromName == null || toName == null) {
                "${ruleTitle.trim()} (Cash jar)"
            } else {
                "$fromName to $toName"
            }
            feedbackBus.emit(
                message = "Deposited ${Money.formatPhp(amountCentavos)} to jar",
                undoAction = UndoAction.RevertChallengeSlip(
                    slipId = result.slipId,
                    linkedTransferGroupId = result.linkedTransferGroupId,
                ),
                receiptSlip = PrintedReceiptSlip(
                    id = System.nanoTime(),
                    title = "Challenge deposit",
                    subtitle = subtitle,
                    amountText = Money.formatPhp(amountCentavos),
                    isPositive = true,
                ),
            )
        } else if (!offenderIsMine) {
            feedbackBus.emit(
                message = "Called out $partnerName for ${Money.formatPhp(amountCentavos)}",
                undoAction = UndoAction.RevertChallengeSlip(
                    slipId = result.slipId,
                    linkedTransferGroupId = null,
                ),
            )
        } else {
            feedbackBus.emit(
                message = "Logged ${Money.formatPhp(amountCentavos)} as pending deposit",
                undoAction = UndoAction.RevertChallengeSlip(
                    slipId = result.slipId,
                    linkedTransferGroupId = null,
                ),
            )
        }
    }

    suspend fun settlePendingSlips(
        challengeId: String,
        slipIds: List<String>,
        fromWalletId: String?,
        toSavingsWalletId: String?,
        targetGoalId: String?,
        usePhysicalCashJar: Boolean,
    ): Result<Unit> = suspendRunCatching {
        val settled = challengeRepository.settlePendingSlips(
            challengeId = challengeId,
            slipIds = slipIds,
            fromWalletId = fromWalletId,
            toSavingsWalletId = toSavingsWalletId,
            targetGoalId = targetGoalId,
            usePhysicalCashJar = usePhysicalCashJar,
        )
        if (!usePhysicalCashJar && fromWalletId != null) {
            settingsRepository.setLastUsedWalletId(fromWalletId)
        }
        challengeSyncManager.requestSyncAsync()
        val fromName = uiState.value.allWallets.firstOrNull { it.wallet.id == fromWalletId }?.wallet?.name
        val toName = uiState.value.allWallets.firstOrNull { it.wallet.id == toSavingsWalletId }?.wallet?.name
        val subtitle = if (usePhysicalCashJar || fromName == null || toName == null) {
            "Settled ${settled.settledCount} slip(s) in cash jar"
        } else {
            "$fromName to $toName"
        }
        feedbackBus.emit(
            message = "Deposited ${Money.formatPhp(settled.totalSettledCentavos)} into jar",
            receiptSlip = PrintedReceiptSlip(
                id = System.nanoTime(),
                title = "Jar deposit settled",
                subtitle = subtitle,
                amountText = Money.formatPhp(settled.totalSettledCentavos),
                isPositive = true,
            ),
        )
    }

    suspend fun deleteSlip(
        slipId: String,
        alsoDeleteLinkedTransfer: Boolean,
    ): Result<Unit> = suspendRunCatching {
        challengeRepository.deleteSlip(
            slipId = slipId,
            alsoDeleteLinkedTransfer = alsoDeleteLinkedTransfer,
        )
        challengeSyncManager.requestSyncAsync()
        feedbackBus.emit("Removed slip from challenge jar")
    }

    suspend fun upsertRule(
        challengeId: String,
        ruleId: String?,
        title: String,
        penaltyCentavos: Long,
    ): Result<Unit> = suspendRunCatching {
        challengeRepository.upsertRule(
            challengeId = challengeId,
            ruleId = ruleId,
            title = title,
            penaltyCentavos = penaltyCentavos,
        )
        challengeSyncManager.requestSyncAsync()
        feedbackBus.emit(if (ruleId == null) "Added penalty rule" else "Updated penalty rule")
    }

    suspend fun deleteRule(
        challengeId: String,
        ruleId: String,
    ): Result<Unit> = suspendRunCatching {
        challengeRepository.deleteRule(challengeId = challengeId, ruleId = ruleId)
        challengeSyncManager.requestSyncAsync()
        feedbackBus.emit("Removed penalty rule")
    }

    suspend fun updateChallengeSettings(
        challengeId: String,
        title: String,
        purposeNote: String,
        targetCentavos: Long?,
        selfDisplayName: String,
        partnerDisplayName: String,
        linkedSavingsWalletId: String?,
        linkedSavingsGoalId: String?,
    ): Result<Unit> = suspendRunCatching {
        challengeRepository.updateChallengeSettings(
            challengeId = challengeId,
            title = title,
            purposeNote = purposeNote,
            targetCentavos = targetCentavos,
            selfDisplayName = selfDisplayName,
            partnerDisplayName = partnerDisplayName,
            linkedSavingsWalletId = linkedSavingsWalletId,
            linkedSavingsGoalId = linkedSavingsGoalId,
        )
        challengeSyncManager.requestSyncAsync()
        feedbackBus.emit("Updated challenge settings")
    }

    suspend fun archiveChallenge(challengeId: String): Result<Unit> = suspendRunCatching {
        challengeRepository.archiveChallenge(challengeId)
        feedbackBus.emit("Archived challenge jar")
    }

    fun notifyMessage(message: String) {
        viewModelScope.launch {
            feedbackBus.emit(message)
        }
    }
}
