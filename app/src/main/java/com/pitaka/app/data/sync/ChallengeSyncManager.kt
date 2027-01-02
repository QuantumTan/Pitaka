package com.pitaka.app.data.sync

import android.content.Context
import androidx.room.withTransaction
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.ChallengeEntity
import com.pitaka.app.data.local.entity.ChallengeRuleEntity
import com.pitaka.app.data.local.entity.ChallengeSlipEntity
import com.pitaka.app.data.media.ChallengeProofStorageManager
import com.pitaka.app.data.reminders.ChallengeActivityAlert
import com.pitaka.app.data.repository.AuthRepository
import com.pitaka.app.domain.calculator.ChallengeCalculator
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.AuthUser
import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.ChallengeProofSyncState
import com.pitaka.app.domain.model.ChallengeSyncState
import com.pitaka.app.domain.model.WalletKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean

enum class ChallengeSyncStateSummary {
    IDLE,
    SYNCING,
    SYNCED,
    OFFLINE,
    SIGNED_OUT,
    ERROR,
}

data class ChallengeSyncStatus(
    val state: ChallengeSyncStateSummary = ChallengeSyncStateSummary.IDLE,
    val lastErrorMessage: String? = null,
    val lastSyncedAtMillis: Long? = null,
)

class ChallengeSyncManager(
    private val database: PitakaDatabase,
    private val authRepository: AuthRepository,
    private val remoteDataSource: ChallengeRemoteDataSource,
    private val connectivityMonitor: ConnectivityMonitor,
    private val encodeProofBase64: (String) -> String?,
    private val saveDownloadedProof: (slipId: String, base64Data: String, expectedSha256: String) -> String?,
    private val hasLocalProofFile: (String?) -> Boolean,
    private val onPartnerActivity: (ChallengeActivityAlert) -> Unit = {},
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    constructor(
        context: Context,
        database: PitakaDatabase,
        authRepository: AuthRepository,
        remoteDataSource: ChallengeRemoteDataSource,
        connectivityMonitor: ConnectivityMonitor,
        onPartnerActivity: (ChallengeActivityAlert) -> Unit = {},
    ) : this(
        database = database,
        authRepository = authRepository,
        remoteDataSource = remoteDataSource,
        connectivityMonitor = connectivityMonitor,
        encodeProofBase64 = { fileName -> ChallengeProofStorageManager.encodeFileToBase64(context, fileName) },
        saveDownloadedProof = { slipId, b64, sha ->
            ChallengeProofStorageManager.writeBase64ToFile(
                context = context,
                targetId = slipId,
                base64Data = b64,
                expectedSha256 = sha,
            )
        },
        hasLocalProofFile = { fileName -> ChallengeProofStorageManager.resolveFile(context, fileName) != null },
        onPartnerActivity = onPartnerActivity,
    )

    private val challengeDao = database.challengeDao()
    private val walletDao = database.walletDao()
    private val syncMutex = Mutex()
    private val started = AtomicBoolean(false)
    private val isForeground = AtomicBoolean(false)

    private val _status = MutableStateFlow(ChallengeSyncStatus())
    val status: StateFlow<ChallengeSyncStatus> = _status.asStateFlow()

    private val listenerJobs = mutableMapOf<String, Job>()
    private var authJob: Job? = null
    private var connectivityJob: Job? = null
    private var sharedChallengesJob: Job? = null

    fun start() {
        if (!started.compareAndSet(false, true)) return

        authJob = scope.launch {
            authRepository.sessionState.collect { session ->
                when (session) {
                    is AuthSessionState.SignedIn -> {
                        if (connectivityMonitor.refresh()) {
                            attachAllActiveListeners(session.user.uid)
                            syncAllNow()
                        } else {
                            _status.value = _status.value.copy(state = ChallengeSyncStateSummary.OFFLINE)
                        }
                    }
                    AuthSessionState.SignedOut -> {
                        detachAllListeners()
                        _status.value = ChallengeSyncStatus(state = ChallengeSyncStateSummary.SIGNED_OUT)
                    }
                }
            }
        }

        connectivityJob = scope.launch {
            connectivityMonitor.isOnline.collect { online ->
                val user = currentUser()
                if (online && user != null) {
                    attachAllActiveListeners(user.uid)
                    syncAllNow()
                } else if (!online && user != null) {
                    _status.value = _status.value.copy(state = ChallengeSyncStateSummary.OFFLINE)
                }
            }
        }

        sharedChallengesJob = scope.launch {
            challengeDao.observeActiveSharedChallenges().collect { shared ->
                val user = currentUser()
                if (user != null && connectivityMonitor.isOnline.value && isForeground.get()) {
                    reconcileListeners(shared.mapTo(hashSetOf()) { it.id }, user.uid)
                }
            }
        }
    }

    fun onForeground() {
        isForeground.set(true)
        connectivityMonitor.refresh()
        val user = currentUser() ?: return
        scope.launch {
            attachAllActiveListeners(user.uid)
            syncAllNow(forceNetworkAttempt = false)
        }
    }

    fun onBackground() {
        isForeground.set(false)
        detachAllListeners()
    }

    fun requestSyncAsync(forceNetworkAttempt: Boolean = false) {
        scope.launch { syncAllNow(forceNetworkAttempt = forceNetworkAttempt) }
    }

    suspend fun joinChallengeByCode(
        rawCode: String,
        joiningDisplayName: String,
    ): String {
        val user = currentUser()
            ?: throw ChallengeRemoteException("Sign in first to join a friend's challenge.", isRetryable = false)
        if (!remoteDataSource.isAvailable) {
            throw ChallengeRemoteException("Cloud sync is unavailable on this build.", isRetryable = false)
        }
        connectivityMonitor.refresh()
        val code = ChallengeCalculator.normalizeInviteCode(rawCode)
        val now = nowProvider()
        val bundle = remoteDataSource.joinChallengeByCode(
            inviteCode = code,
            joiningUid = user.uid,
            joiningDisplayName = joiningDisplayName.trim().ifBlank { user.displayName ?: "Friend" },
            nowMillis = now,
        )
        applyRemoteBundle(bundle, currentUid = user.uid, notifyOnChanges = false)
        downloadPendingProofsForChallenge(bundle.challenge.id)
        if (isForeground.get()) {
            attachListenerForChallenge(bundle.challenge.id, user.uid)
        }
        return bundle.challenge.id
    }

    suspend fun retryProofDownload(challengeId: String, slipId: String): Boolean {
        if (!remoteDataSource.isAvailable || currentUser() == null) return false
        val slip = challengeDao.getSlipById(slipId) ?: return false
        if (slip.challengeId != challengeId) return false
        return downloadProofForSlip(challengeId, slip)
    }

    suspend fun syncAllNow(forceNetworkAttempt: Boolean = false): Boolean = syncMutex.withLock {
        val user = currentUser()
        if (user == null) {
            _status.value = ChallengeSyncStatus(state = ChallengeSyncStateSummary.SIGNED_OUT)
            return@withLock false
        }
        if (!remoteDataSource.isAvailable) {
            _status.value = ChallengeSyncStatus(
                state = ChallengeSyncStateSummary.ERROR,
                lastErrorMessage = "Cloud sync is not configured in this build.",
            )
            return@withLock false
        }
        val isOnlineNow = connectivityMonitor.refresh()
        if (!isOnlineNow && !forceNetworkAttempt) {
            _status.value = _status.value.copy(state = ChallengeSyncStateSummary.OFFLINE)
            return@withLock false
        }

        _status.value = _status.value.copy(state = ChallengeSyncStateSummary.SYNCING, lastErrorMessage = null)
        return@withLock try {
            // 1. Push any local shared challenges, rules, proofs, and slips queued offline.
            val allShared = challengeDao.getAllChallenges().filter { it.isShared && !it.isArchived }
            for (challenge in allShared) {
                syncSingleChallengeUp(challenge, user.uid)
            }

            // 2. Pull challenges where this user is a member (handles new device recovery & missed updates).
            val remoteBundles = remoteDataSource.fetchChallengesForUser(user.uid)
            for (bundle in remoteBundles) {
                applyRemoteBundle(bundle, currentUid = user.uid, notifyOnChanges = true)
                downloadPendingProofsForChallenge(bundle.challenge.id)
            }

            // 3. Also download any proofs still pending for locally tracked shared challenges.
            for (challenge in challengeDao.getAllChallenges().filter { it.isShared && !it.isArchived }) {
                downloadPendingProofsForChallenge(challenge.id)
            }

            if (isForeground.get()) {
                attachAllActiveListeners(user.uid)
            }

            _status.value = ChallengeSyncStatus(
                state = ChallengeSyncStateSummary.SYNCED,
                lastErrorMessage = null,
                lastSyncedAtMillis = nowProvider(),
            )
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val onlineAfterError = connectivityMonitor.refresh()
            _status.value = _status.value.copy(
                state = if (onlineAfterError) {
                    ChallengeSyncStateSummary.ERROR
                } else {
                    ChallengeSyncStateSummary.OFFLINE
                },
                lastErrorMessage = e.message ?: "Challenge sync failed.",
            )
            false
        }
    }

    private suspend fun syncSingleChallengeUp(challenge: ChallengeEntity, uid: String) {
        val inviteCode = challenge.inviteCode ?: return
        val creatorUid = challenge.creatorUid ?: uid
        val creatorName = if (challenge.localUserIsCreator) challenge.selfDisplayName else challenge.partnerDisplayName
        val partnerName = if (challenge.localUserIsCreator) challenge.partnerDisplayName else challenge.selfDisplayName

        if (challenge.syncState == ChallengeSyncState.PENDING_UPLOAD || challenge.syncState == ChallengeSyncState.ERROR) {
            val remoteDoc = remoteDataSource.upsertChallenge(
                doc = RemoteChallengeDoc(
                    id = challenge.id,
                    title = challenge.title,
                    purposeNote = challenge.purposeNote,
                    targetCentavos = challenge.targetCentavos,
                    creatorUid = creatorUid,
                    creatorName = creatorName,
                    partnerUid = challenge.partnerUid,
                    partnerName = partnerName,
                    memberUids = listOfNotNull(creatorUid, challenge.partnerUid).distinct(),
                    inviteCode = inviteCode,
                    createdAtMillis = challenge.createdAtMillis,
                    updatedAtMillis = challenge.updatedAtMillis,
                ),
                actingUid = uid,
            )
            mergeRemoteChallengeDoc(remoteDoc, currentUid = uid)

            val rules = challengeDao.getRulesForChallenge(challenge.id)
            for (rule in rules) {
                remoteDataSource.pushRule(
                    challengeId = challenge.id,
                    rule = RemoteChallengeRuleDoc(
                        id = rule.id,
                        title = rule.title,
                        penaltyCentavos = rule.penaltyCentavos,
                        sortOrder = rule.sortOrder,
                        isDeleted = rule.isDeleted,
                        updatedAtMillis = rule.updatedAtMillis,
                        updatedByUid = uid,
                    ),
                )
            }
            challengeDao.updateChallengeSyncState(challenge.id, ChallengeSyncState.SYNCED)
        }

        val pendingSlips = challengeDao.getSlipsNeedingSync(challenge.id)
        for (slip in pendingSlips) {
            // Upload proof photo first so friend sees the image as soon as slip arrives.
            if (!slip.isDeleted && slip.proofSyncState == ChallengeProofSyncState.PENDING_UPLOAD && slip.proofFileName != null) {
                val b64 = encodeProofBase64(slip.proofFileName)
                if (b64 != null) {
                    remoteDataSource.uploadProof(
                        challengeId = challenge.id,
                        proof = RemoteChallengeProofDoc(
                            slipId = slip.id,
                            mimeType = "image/webp",
                            base64Data = b64,
                            sha256 = slip.proofSha256,
                            uploadedByUid = uid,
                            createdAtMillis = slip.occurredAtMillis,
                        ),
                    )
                    challengeDao.updateSlipProofState(
                        slipId = slip.id,
                        proofFileName = slip.proofFileName,
                        proofSyncState = ChallengeProofSyncState.SYNCED,
                    )
                } else {
                    challengeDao.updateSlipProofState(
                        slipId = slip.id,
                        proofFileName = slip.proofFileName,
                        proofSyncState = ChallengeProofSyncState.FAILED,
                    )
                }
            }
            remoteDataSource.pushSlip(
                challengeId = challenge.id,
                slip = RemoteChallengeSlipDoc(
                    id = slip.id,
                    ruleId = slip.ruleId,
                    ruleTitle = slip.ruleTitle,
                    amountCentavos = slip.amountCentavos,
                    note = slip.note,
                    offenderIsCreator = slip.offenderIsCreator,
                    loggedByCreator = slip.loggedByCreator,
                    depositStatus = slip.depositStatus,
                    depositedAtMillis = slip.depositedAtMillis,
                    proofSha256 = slip.proofSha256,
                    isDeleted = slip.isDeleted,
                    occurredAtMillis = slip.occurredAtMillis,
                    updatedAtMillis = slip.updatedAtMillis,
                    updatedByUid = uid,
                ),
            )
            challengeDao.updateSlipSyncState(slip.id, ChallengeSyncState.SYNCED)
        }
    }

    private suspend fun applyRemoteBundle(
        bundle: JoinedChallengeBundle,
        currentUid: String,
        notifyOnChanges: Boolean = false,
    ) {
        val existedBefore = challengeDao.getChallengeById(bundle.challenge.id) != null
        mergeRemoteChallengeDoc(
            remote = bundle.challenge,
            currentUid = currentUid,
            notifyOnChanges = notifyOnChanges && existedBefore,
        )
        mergeRemoteRules(bundle.challenge.id, bundle.rules)
        mergeRemoteSlips(
            challengeId = bundle.challenge.id,
            remoteSlips = bundle.slips,
            currentUid = currentUid,
            notifyOnChanges = notifyOnChanges && existedBefore,
        )
    }

    private suspend fun mergeRemoteChallengeDoc(
        remote: RemoteChallengeDoc,
        currentUid: String,
        notifyOnChanges: Boolean = false,
    ) {
        val localIsCreator = remote.creatorUid == currentUid
        val selfName = if (localIsCreator) remote.creatorName else remote.partnerName
        val partnerName = if (localIsCreator) remote.partnerName else remote.creatorName
        var partnerJoinedAlert: ChallengeActivityAlert.PartnerJoined? = null

        database.withTransaction {
            val existing = challengeDao.getChallengeById(remote.id)
            if (existing == null) {
                val defaultSavingsWalletId = walletDao.getAll()
                    .firstOrNull { !it.isArchived && it.kind == WalletKind.SAVINGS }
                    ?.id
                challengeDao.upsertChallenge(
                    ChallengeEntity(
                        id = remote.id,
                        title = remote.title,
                        purposeNote = remote.purposeNote,
                        targetCentavos = remote.targetCentavos,
                        selfDisplayName = selfName.ifBlank { "You" },
                        partnerDisplayName = partnerName.ifBlank { "Best Friend" },
                        localUserIsCreator = localIsCreator,
                        creatorUid = remote.creatorUid,
                        partnerUid = remote.partnerUid,
                        inviteCode = remote.inviteCode,
                        isShared = true,
                        linkedSavingsWalletId = defaultSavingsWalletId,
                        linkedSavingsGoalId = null,
                        isArchived = false,
                        syncState = ChallengeSyncState.SYNCED,
                        createdAtMillis = remote.createdAtMillis,
                        updatedAtMillis = remote.updatedAtMillis,
                    ),
                )
            } else if (
                existing.syncState != ChallengeSyncState.PENDING_UPLOAD ||
                remote.updatedAtMillis >= existing.updatedAtMillis
            ) {
                val partnerJustJoined = notifyOnChanges &&
                    !existing.isArchived &&
                    existing.partnerUid.isNullOrBlank() &&
                    !remote.partnerUid.isNullOrBlank() &&
                    remote.partnerUid != currentUid
                val resolvedTitle = if (remote.updatedAtMillis >= existing.updatedAtMillis) remote.title else existing.title
                val resolvedPartnerName = partnerName.ifBlank { existing.partnerDisplayName }
                if (partnerJustJoined) {
                    partnerJoinedAlert = ChallengeActivityAlert.PartnerJoined(
                        challengeId = existing.id,
                        challengeTitle = resolvedTitle,
                        partnerName = resolvedPartnerName,
                    )
                }
                // Preserve local-only Alkansya linkage and local archive state!
                challengeDao.upsertChallenge(
                    existing.copy(
                        title = resolvedTitle,
                        purposeNote = if (remote.updatedAtMillis >= existing.updatedAtMillis) remote.purposeNote else existing.purposeNote,
                        targetCentavos = if (remote.updatedAtMillis >= existing.updatedAtMillis) remote.targetCentavos else existing.targetCentavos,
                        selfDisplayName = selfName.ifBlank { existing.selfDisplayName },
                        partnerDisplayName = resolvedPartnerName,
                        localUserIsCreator = localIsCreator,
                        creatorUid = remote.creatorUid,
                        partnerUid = remote.partnerUid ?: existing.partnerUid,
                        inviteCode = remote.inviteCode.ifBlank { existing.inviteCode },
                        isShared = true,
                        syncState = if (existing.syncState == ChallengeSyncState.PENDING_UPLOAD && existing.updatedAtMillis > remote.updatedAtMillis) {
                            ChallengeSyncState.PENDING_UPLOAD
                        } else {
                            ChallengeSyncState.SYNCED
                        },
                        updatedAtMillis = maxOf(existing.updatedAtMillis, remote.updatedAtMillis),
                    ),
                )
            }
        }
        partnerJoinedAlert?.let { alert -> runCatching { onPartnerActivity(alert) } }
    }

    private suspend fun mergeRemoteRules(
        challengeId: String,
        remoteRules: List<RemoteChallengeRuleDoc>,
    ) {
        if (remoteRules.isEmpty()) return
        database.withTransaction {
            for (remote in remoteRules) {
                val local = challengeDao.getRuleById(remote.id)
                if (local == null || remote.updatedAtMillis >= local.updatedAtMillis) {
                    challengeDao.upsertRule(
                        ChallengeRuleEntity(
                            id = remote.id,
                            challengeId = challengeId,
                            title = remote.title,
                            penaltyCentavos = remote.penaltyCentavos,
                            sortOrder = remote.sortOrder,
                            isDeleted = remote.isDeleted,
                            updatedAtMillis = remote.updatedAtMillis,
                        ),
                    )
                }
            }
        }
    }

    private suspend fun mergeRemoteSlips(
        challengeId: String,
        remoteSlips: List<RemoteChallengeSlipDoc>,
        currentUid: String = "",
        notifyOnChanges: Boolean = false,
    ) {
        if (remoteSlips.isEmpty()) return
        val alerts = mutableListOf<ChallengeActivityAlert>()
        database.withTransaction {
            val challenge = challengeDao.getChallengeById(challengeId)
            val canNotify = notifyOnChanges && challenge != null && !challenge.isArchived
            for (remote in remoteSlips) {
                val local = challengeDao.getSlipById(remote.id)
                if (local == null) {
                    challengeDao.upsertSlip(
                        ChallengeSlipEntity(
                            id = remote.id,
                            challengeId = challengeId,
                            ruleId = remote.ruleId,
                            ruleTitle = remote.ruleTitle,
                            amountCentavos = remote.amountCentavos,
                            note = remote.note,
                            offenderIsCreator = remote.offenderIsCreator,
                            loggedByCreator = remote.loggedByCreator,
                            depositStatus = remote.depositStatus,
                            depositedAtMillis = remote.depositedAtMillis,
                            linkedTransferGroupId = null,
                            proofFileName = null,
                            proofSha256 = remote.proofSha256,
                            proofSyncState = if (remote.isDeleted) {
                                ChallengeProofSyncState.SYNCED
                            } else {
                                ChallengeProofSyncState.PENDING_DOWNLOAD
                            },
                            syncState = ChallengeSyncState.SYNCED,
                            isDeleted = remote.isDeleted,
                            occurredAtMillis = remote.occurredAtMillis,
                            updatedAtMillis = remote.updatedAtMillis,
                        ),
                    )
                    if (
                        canNotify &&
                        !remote.isDeleted &&
                        remote.updatedByUid != currentUid &&
                        remote.loggedByCreator != challenge!!.localUserIsCreator
                    ) {
                        val offenderIsMe = remote.offenderIsCreator == challenge.localUserIsCreator
                        if (offenderIsMe) {
                            alerts.add(
                                ChallengeActivityAlert.PartnerCalledYouOut(
                                    challengeId = challenge.id,
                                    challengeTitle = challenge.title,
                                    partnerName = challenge.partnerDisplayName,
                                    ruleTitle = remote.ruleTitle,
                                    amountCentavos = remote.amountCentavos,
                                    note = remote.note,
                                ),
                            )
                        } else {
                            alerts.add(
                                ChallengeActivityAlert.PartnerLoggedSlip(
                                    challengeId = challenge.id,
                                    challengeTitle = challenge.title,
                                    partnerName = challenge.partnerDisplayName,
                                    ruleTitle = remote.ruleTitle,
                                    amountCentavos = remote.amountCentavos,
                                    isDeposited = remote.depositStatus == ChallengeDepositStatus.DEPOSITED,
                                ),
                            )
                        }
                    }
                } else if (
                    local.syncState != ChallengeSyncState.PENDING_UPLOAD ||
                    remote.updatedAtMillis > local.updatedAtMillis
                ) {
                    val partnerJustDeposited = canNotify &&
                        !remote.isDeleted &&
                        local.depositStatus == ChallengeDepositStatus.PENDING &&
                        remote.depositStatus == ChallengeDepositStatus.DEPOSITED &&
                        remote.updatedByUid != currentUid &&
                        remote.offenderIsCreator != challenge!!.localUserIsCreator
                    val keepLocalProof = local.proofSha256.equals(remote.proofSha256, ignoreCase = true) &&
                        hasLocalProofFile(local.proofFileName)
                    challengeDao.upsertSlip(
                        local.copy(
                            ruleId = remote.ruleId,
                            ruleTitle = remote.ruleTitle,
                            amountCentavos = remote.amountCentavos,
                            note = remote.note,
                            depositStatus = remote.depositStatus,
                            depositedAtMillis = remote.depositedAtMillis,
                            // Never overwrite localTransferGroupId with null on own phone!
                            linkedTransferGroupId = local.linkedTransferGroupId,
                            proofFileName = if (keepLocalProof) local.proofFileName else null,
                            proofSha256 = remote.proofSha256,
                            proofSyncState = when {
                                remote.isDeleted -> ChallengeProofSyncState.SYNCED
                                keepLocalProof -> ChallengeProofSyncState.SYNCED
                                else -> ChallengeProofSyncState.PENDING_DOWNLOAD
                            },
                            syncState = ChallengeSyncState.SYNCED,
                            isDeleted = remote.isDeleted,
                            updatedAtMillis = maxOf(local.updatedAtMillis, remote.updatedAtMillis),
                        ),
                    )
                    if (partnerJustDeposited) {
                        alerts.add(
                            ChallengeActivityAlert.PartnerDepositedSlip(
                                challengeId = challenge!!.id,
                                challengeTitle = challenge.title,
                                partnerName = challenge.partnerDisplayName,
                                ruleTitle = remote.ruleTitle,
                                amountCentavos = remote.amountCentavos,
                            ),
                        )
                    }
                }
            }
        }
        val prioritized = alerts.firstOrNull { it is ChallengeActivityAlert.PartnerCalledYouOut }
            ?: alerts.lastOrNull()
        prioritized?.let { alert -> runCatching { onPartnerActivity(alert) } }
    }

    private suspend fun downloadPendingProofsForChallenge(challengeId: String) {
        val slips = challengeDao.getSlipsNeedingProofSync(challengeId)
            .filter { it.proofSyncState == ChallengeProofSyncState.PENDING_DOWNLOAD && !it.isDeleted }
        for (slip in slips) {
            downloadProofForSlip(challengeId, slip)
        }
    }

    private suspend fun downloadProofForSlip(
        challengeId: String,
        slip: ChallengeSlipEntity,
    ): Boolean {
        return try {
            val proofDoc = remoteDataSource.downloadProof(challengeId, slip.id)
            if (proofDoc == null) {
                challengeDao.updateSlipProofState(slip.id, slip.proofFileName, ChallengeProofSyncState.FAILED)
                return false
            }
            val savedFile = saveDownloadedProof(slip.id, proofDoc.base64Data, slip.proofSha256)
            if (savedFile != null) {
                challengeDao.updateSlipProofState(slip.id, savedFile, ChallengeProofSyncState.SYNCED)
                true
            } else {
                challengeDao.updateSlipProofState(slip.id, null, ChallengeProofSyncState.FAILED)
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            challengeDao.updateSlipProofState(slip.id, slip.proofFileName, ChallengeProofSyncState.FAILED)
            false
        }
    }

    private suspend fun attachAllActiveListeners(uid: String) {
        if (!remoteDataSource.isAvailable) return
        val ids = challengeDao.getAllChallenges()
            .filter { it.isShared && !it.isArchived }
            .mapTo(hashSetOf()) { it.id }
        reconcileListeners(ids, uid)
    }

    private fun reconcileListeners(activeIds: Set<String>, uid: String) {
        synchronized(listenerJobs) {
            val toRemove = listenerJobs.keys.filter { it !in activeIds }
            for (id in toRemove) {
                listenerJobs.remove(id)?.cancel()
            }
            for (id in activeIds) {
                if (!listenerJobs.containsKey(id)) {
                    attachListenerForChallenge(id, uid)
                }
            }
        }
    }

    private fun attachListenerForChallenge(challengeId: String, uid: String) {
        synchronized(listenerJobs) {
            if (listenerJobs.containsKey(challengeId)) return
            listenerJobs[challengeId] = scope.launch {
                launch {
                    remoteDataSource.observeChallenge(challengeId).collect { doc ->
                        if (doc != null) {
                            runCatching { mergeRemoteChallengeDoc(doc, uid, notifyOnChanges = true) }
                        }
                    }
                }
                launch {
                    remoteDataSource.observeRules(challengeId).collect { rules ->
                        runCatching { mergeRemoteRules(challengeId, rules) }
                    }
                }
                launch {
                    remoteDataSource.observeSlips(challengeId).collect { slips ->
                        runCatching {
                            mergeRemoteSlips(challengeId, slips, currentUid = uid, notifyOnChanges = true)
                            downloadPendingProofsForChallenge(challengeId)
                        }
                    }
                }
            }
        }
    }

    private fun detachAllListeners() {
        synchronized(listenerJobs) {
            listenerJobs.values.forEach { it.cancel() }
            listenerJobs.clear()
        }
    }

    private fun currentUser(): AuthUser? =
        (authRepository.sessionState.value as? AuthSessionState.SignedIn)?.user
}
