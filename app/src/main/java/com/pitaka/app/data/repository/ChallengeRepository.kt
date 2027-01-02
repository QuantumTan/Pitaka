package com.pitaka.app.data.repository

import androidx.room.withTransaction
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.ChallengeEntity
import com.pitaka.app.data.local.entity.ChallengeRuleEntity
import com.pitaka.app.data.local.entity.ChallengeSlipEntity
import com.pitaka.app.data.local.mapper.toDomain
import com.pitaka.app.domain.calculator.ChallengeCalculator
import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.ChallengeDetail
import com.pitaka.app.domain.model.ChallengeHomeSummary
import com.pitaka.app.domain.model.ChallengeProofSyncState
import com.pitaka.app.domain.model.ChallengeProgressSummary
import com.pitaka.app.domain.model.ChallengeSyncState
import com.pitaka.app.domain.model.StarterPenaltyRule
import com.pitaka.app.domain.model.WalletKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

data class LoggedChallengeSlipResult(
    val slipId: String,
    val linkedTransferGroupId: String?,
)

data class SettledChallengeSlipsResult(
    val settledCount: Int,
    val totalSettledCentavos: Long,
    val linkedTransferGroupId: String?,
)

class ChallengeRepository(
    private val database: PitakaDatabase,
    private val transactionRepository: TransactionRepository,
    private val onDeleteProofFile: (String) -> Unit = {},
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val challengeDao = database.challengeDao()
    private val walletDao = database.walletDao()
    private val savingsGoalDao = database.savingsGoalDao()

    fun observeActiveChallengesWithSummary(): Flow<List<ChallengeProgressSummary>> {
        return combine(
            challengeDao.observeActiveChallenges(),
            challengeDao.observeAllActiveSlips(),
        ) { challenges, allSlips ->
            val slipsByChallenge = allSlips.groupBy { it.challengeId }
            challenges.map { entity ->
                val jar = entity.toDomain()
                val slips = slipsByChallenge[entity.id].orEmpty().map { it.toDomain() }
                ChallengeCalculator.computeProgress(jar, slips)
            }
        }
    }

    fun observePrimaryChallengeHomeSummary(): Flow<ChallengeHomeSummary?> {
        return observeActiveChallengesWithSummary().map { list ->
            list.firstOrNull()?.let { ChallengeCalculator.toHomeSummary(it) }
        }
    }

    fun observeChallengeDetail(challengeId: String): Flow<ChallengeDetail?> {
        return combine(
            challengeDao.observeChallengeById(challengeId),
            challengeDao.observeActiveRulesForChallenge(challengeId),
            challengeDao.observeActiveSlipsForChallenge(challengeId),
        ) { entity, ruleEntities, slipEntities ->
            if (entity == null || entity.isArchived) {
                null
            } else {
                val jar = entity.toDomain()
                val rules = ruleEntities.map { it.toDomain() }
                val slips = slipEntities.map { it.toDomain() }
                val summary = ChallengeCalculator.computeProgress(jar, slips)
                ChallengeDetail(
                    summary = summary,
                    rules = rules,
                    slips = slips,
                )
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
        starterRules: List<StarterPenaltyRule> = emptyList(),
        shareOnline: Boolean = false,
        creatorUid: String? = null,
    ): String {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Challenge name is required" }
        require(cleanTitle.length <= 100) { "Challenge name is too long" }
        val cleanSelf = selfDisplayName.trim()
        require(cleanSelf.isNotEmpty()) { "Enter your name" }
        require(cleanSelf.length <= 80) { "Your name is too long" }
        val cleanPartner = partnerDisplayName.trim()
        require(cleanPartner.isNotEmpty()) { "Enter your best friend's name" }
        require(cleanPartner.length <= 80) { "Best friend's name is too long" }
        val cleanPurpose = purposeNote.trim().take(240)
        if (targetCentavos != null) {
            require(targetCentavos > 0L) { "Goal target must be greater than zero" }
        }
        val effectiveShared = shareOnline && !creatorUid.isNullOrBlank()
        val now = nowProvider()
        val challengeId = UUID.randomUUID().toString()
        val inviteCode = if (effectiveShared) ChallengeCalculator.generateInviteCode() else null

        database.withTransaction {
            val validatedWalletId = linkedSavingsWalletId?.takeIf { walletId ->
                walletDao.getById(walletId)?.let { !it.isArchived && it.kind == WalletKind.SAVINGS } == true
            }
            val validatedGoalId = if (validatedWalletId != null && linkedSavingsGoalId != null) {
                savingsGoalDao.getGoalById(linkedSavingsGoalId)
                    ?.takeIf { !it.isArchived && it.walletId == validatedWalletId }
                    ?.id
            } else {
                null
            }

            challengeDao.upsertChallenge(
                ChallengeEntity(
                    id = challengeId,
                    title = cleanTitle,
                    purposeNote = cleanPurpose,
                    targetCentavos = targetCentavos,
                    selfDisplayName = cleanSelf,
                    partnerDisplayName = cleanPartner,
                    localUserIsCreator = true,
                    creatorUid = if (effectiveShared) creatorUid else null,
                    partnerUid = null,
                    inviteCode = inviteCode,
                    isShared = effectiveShared,
                    linkedSavingsWalletId = validatedWalletId,
                    linkedSavingsGoalId = validatedGoalId,
                    isArchived = false,
                    syncState = if (effectiveShared) ChallengeSyncState.PENDING_UPLOAD else ChallengeSyncState.LOCAL_ONLY,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                ),
            )

            val ruleEntities = starterRules
                .mapNotNull { rule ->
                    val ruleTitle = rule.title.trim().take(80)
                    if (ruleTitle.isEmpty() || rule.penaltyCentavos <= 0L) null
                    else ruleTitle to rule.penaltyCentavos
                }
                .mapIndexed { index, (ruleTitle, penalty) ->
                    ChallengeRuleEntity(
                        id = UUID.randomUUID().toString(),
                        challengeId = challengeId,
                        title = ruleTitle,
                        penaltyCentavos = penalty,
                        sortOrder = index,
                        isDeleted = false,
                        updatedAtMillis = now,
                    )
                }
            if (ruleEntities.isNotEmpty()) {
                challengeDao.upsertRules(ruleEntities)
            }
        }
        return challengeId
    }

    suspend fun enableSharing(
        challengeId: String,
        creatorUid: String,
        selfDisplayName: String? = null,
    ): String {
        require(creatorUid.isNotBlank()) { "Sign in to share your challenge jar" }
        val now = nowProvider()
        return database.withTransaction {
            val existing = requireNotNull(challengeDao.getChallengeById(challengeId)) {
                "Challenge jar not found"
            }
            if (existing.isShared && !existing.inviteCode.isNullOrBlank()) {
                return@withTransaction existing.inviteCode
            }
            val code = existing.inviteCode ?: ChallengeCalculator.generateInviteCode()
            val updatedSelf = selfDisplayName?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
                ?: existing.selfDisplayName
            challengeDao.upsertChallenge(
                existing.copy(
                    selfDisplayName = updatedSelf,
                    creatorUid = existing.creatorUid ?: creatorUid,
                    inviteCode = code,
                    isShared = true,
                    syncState = ChallengeSyncState.PENDING_UPLOAD,
                    updatedAtMillis = now,
                ),
            )
            // Queue all existing local slips for cloud upload as well.
            val slips = challengeDao.getSlipsForChallenge(challengeId)
            for (slip in slips) {
                if (slip.syncState == ChallengeSyncState.LOCAL_ONLY) {
                    challengeDao.upsertSlip(
                        slip.copy(
                            syncState = ChallengeSyncState.PENDING_UPLOAD,
                            proofSyncState = if (slip.proofFileName != null) {
                                ChallengeProofSyncState.PENDING_UPLOAD
                            } else {
                                slip.proofSyncState
                            },
                            updatedAtMillis = now,
                        ),
                    )
                }
            }
            code
        }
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
    ) {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Challenge name is required" }
        require(cleanTitle.length <= 100) { "Challenge name is too long" }
        if (targetCentavos != null) {
            require(targetCentavos > 0L) { "Goal target must be greater than zero" }
        }
        val now = nowProvider()
        database.withTransaction {
            val existing = requireNotNull(challengeDao.getChallengeById(challengeId)) {
                "Challenge jar not found"
            }
            val validatedWalletId = linkedSavingsWalletId?.takeIf { walletId ->
                walletDao.getById(walletId)?.let { !it.isArchived && it.kind == WalletKind.SAVINGS } == true
            }
            val validatedGoalId = if (validatedWalletId != null && linkedSavingsGoalId != null) {
                savingsGoalDao.getGoalById(linkedSavingsGoalId)
                    ?.takeIf { !it.isArchived && it.walletId == validatedWalletId }
                    ?.id
            } else {
                null
            }
            challengeDao.upsertChallenge(
                existing.copy(
                    title = cleanTitle,
                    purposeNote = purposeNote.trim().take(240),
                    targetCentavos = targetCentavos,
                    selfDisplayName = selfDisplayName.trim().ifBlank { existing.selfDisplayName }.take(80),
                    partnerDisplayName = partnerDisplayName.trim().ifBlank { existing.partnerDisplayName }.take(80),
                    linkedSavingsWalletId = validatedWalletId,
                    linkedSavingsGoalId = validatedGoalId,
                    syncState = if (existing.isShared) ChallengeSyncState.PENDING_UPLOAD else ChallengeSyncState.LOCAL_ONLY,
                    updatedAtMillis = now,
                ),
            )
        }
    }

    suspend fun archiveChallenge(challengeId: String) {
        val now = nowProvider()
        database.withTransaction {
            val existing = requireNotNull(challengeDao.getChallengeById(challengeId)) {
                "Challenge jar not found"
            }
            challengeDao.upsertChallenge(
                existing.copy(
                    isArchived = true,
                    updatedAtMillis = now,
                ),
            )
        }
    }

    suspend fun upsertRule(
        challengeId: String,
        ruleId: String? = null,
        title: String,
        penaltyCentavos: Long,
    ): String {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Rule name is required" }
        require(cleanTitle.length <= 80) { "Rule name is too long" }
        require(penaltyCentavos > 0L) { "Penalty amount must be greater than zero" }
        val now = nowProvider()
        val id = ruleId ?: UUID.randomUUID().toString()
        database.withTransaction {
            val challenge = requireNotNull(challengeDao.getChallengeById(challengeId)) {
                "Challenge jar not found"
            }
            val existingRule = ruleId?.let { challengeDao.getRuleById(it) }
            val sortOrder = existingRule?.sortOrder ?: (challengeDao.getMaxRuleSortOrder(challengeId) + 1)
            challengeDao.upsertRule(
                ChallengeRuleEntity(
                    id = id,
                    challengeId = challengeId,
                    title = cleanTitle,
                    penaltyCentavos = penaltyCentavos,
                    sortOrder = sortOrder,
                    isDeleted = false,
                    updatedAtMillis = now,
                ),
            )
            challengeDao.upsertChallenge(
                challenge.copy(
                    syncState = if (challenge.isShared) ChallengeSyncState.PENDING_UPLOAD else challenge.syncState,
                    updatedAtMillis = now,
                ),
            )
        }
        return id
    }

    suspend fun deleteRule(challengeId: String, ruleId: String) {
        val now = nowProvider()
        database.withTransaction {
            val challenge = requireNotNull(challengeDao.getChallengeById(challengeId)) {
                "Challenge jar not found"
            }
            challengeDao.softDeleteRule(ruleId = ruleId, updatedAtMillis = now)
            challengeDao.upsertChallenge(
                challenge.copy(
                    syncState = if (challenge.isShared) ChallengeSyncState.PENDING_UPLOAD else challenge.syncState,
                    updatedAtMillis = now,
                ),
            )
        }
    }

    /**
     * Logs a penalty slip (either for yourself or calling out your best friend).
     * Both proof photo (`proofFileName` + `proofSha256`) and `note` are strictly required.
     * Calling out a friend never touches your Pitaka wallet balances.
     */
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
        fromWalletId: String? = null,
        toSavingsWalletId: String? = null,
        targetGoalId: String? = null,
        usePhysicalCashJar: Boolean = false,
        occurredAtMillis: Long = nowProvider(),
    ): LoggedChallengeSlipResult {
        val cleanRuleTitle = ruleTitle.trim()
        val cleanNote = note.trim()
        require(cleanRuleTitle.isNotEmpty()) { "Enter a rule or reason title" }
        require(cleanRuleTitle.length <= 100) { "Rule title is too long" }
        require(amountCentavos > 0L) { "Penalty amount must be greater than zero" }
        require(cleanNote.isNotEmpty()) { "Add a note explaining what happened" }
        require(cleanNote.length <= 500) { "Note must be 500 characters or less" }
        require(proofFileName.isNotBlank() && proofSha256.length == 64) {
            "Attach a proof photo to log a slip"
        }

        val now = nowProvider()
        val slipId = UUID.randomUUID().toString()

        return database.withTransaction {
            val challenge = requireNotNull(challengeDao.getChallengeById(challengeId)) {
                "Challenge jar not found"
            }
            val offenderIsCreator = if (offenderIsMine) challenge.localUserIsCreator else !challenge.localUserIsCreator
            val loggedByCreator = challenge.localUserIsCreator

            var linkedTransferGroupId: String? = null
            var depositStatus = ChallengeDepositStatus.PENDING
            var depositedAtMillis: Long? = null

            if (offenderIsMine && depositNow) {
                if (!usePhysicalCashJar) {
                    val srcWallet = requireNotNull(fromWalletId) {
                        "Pick a wallet to transfer your penalty from"
                    }
                    val dstWallet = requireNotNull(toSavingsWalletId ?: challenge.linkedSavingsWalletId) {
                        "Select a Savings wallet or choose Physical cash jar"
                    }
                    val effectiveGoalId = targetGoalId ?: challenge.linkedSavingsGoalId
                    val transferNote = buildTransferNote(challenge.title, cleanRuleTitle, cleanNote)
                    linkedTransferGroupId = transactionRepository.recordTransfer(
                        fromWalletId = srcWallet,
                        toWalletId = dstWallet,
                        amountCentavos = amountCentavos,
                        feeCentavos = 0L,
                        note = transferNote,
                        occurredAtMillis = occurredAtMillis,
                        targetGoalId = effectiveGoalId,
                        nowMillis = now,
                    )
                }
                depositStatus = ChallengeDepositStatus.DEPOSITED
                depositedAtMillis = now
            }

            val syncState = if (challenge.isShared) ChallengeSyncState.PENDING_UPLOAD else ChallengeSyncState.LOCAL_ONLY
            val proofSyncState = if (challenge.isShared) {
                ChallengeProofSyncState.PENDING_UPLOAD
            } else {
                ChallengeProofSyncState.SYNCED
            }

            challengeDao.upsertSlip(
                ChallengeSlipEntity(
                    id = slipId,
                    challengeId = challengeId,
                    ruleId = ruleId,
                    ruleTitle = cleanRuleTitle,
                    amountCentavos = amountCentavos,
                    note = cleanNote,
                    offenderIsCreator = offenderIsCreator,
                    loggedByCreator = loggedByCreator,
                    depositStatus = depositStatus,
                    depositedAtMillis = depositedAtMillis,
                    linkedTransferGroupId = linkedTransferGroupId,
                    proofFileName = proofFileName,
                    proofSha256 = proofSha256,
                    proofSyncState = proofSyncState,
                    syncState = syncState,
                    isDeleted = false,
                    occurredAtMillis = occurredAtMillis,
                    updatedAtMillis = now,
                ),
            )
            challengeDao.upsertChallenge(
                challenge.copy(updatedAtMillis = now),
            )
            LoggedChallengeSlipResult(
                slipId = slipId,
                linkedTransferGroupId = linkedTransferGroupId,
            )
        }
    }

    /**
     * Reverses a freshly logged slip (used by Resibo Undo).
     */
    suspend fun revertLoggedSlip(
        slipId: String,
        linkedTransferGroupId: String?,
    ) {
        var proofToDelete: String? = null
        val now = nowProvider()
        database.withTransaction {
            val slip = challengeDao.getSlipById(slipId)
            val challenge = slip?.let { challengeDao.getChallengeById(it.challengeId) }
            if (linkedTransferGroupId != null) {
                transactionRepository.deleteTransferGroup(linkedTransferGroupId)
            }
            if (slip != null) {
                proofToDelete = slip.proofFileName
                if (challenge?.isShared == true && slip.syncState == ChallengeSyncState.SYNCED) {
                    challengeDao.softDeleteSlip(
                        slipId = slipId,
                        syncState = ChallengeSyncState.PENDING_UPLOAD,
                        updatedAtMillis = now,
                    )
                } else {
                    challengeDao.hardDeleteSlipById(slipId)
                }
            }
        }
        proofToDelete?.let { onDeleteProofFile(it) }
    }

    /**
     * Settles one or more of your pending slips into Alkansya via a single Pitaka transfer
     * (or marks them settled into a physical cash jar without touching wallet balances).
     */
    suspend fun settlePendingSlips(
        challengeId: String,
        slipIds: List<String>,
        fromWalletId: String?,
        toSavingsWalletId: String?,
        targetGoalId: String?,
        usePhysicalCashJar: Boolean = false,
        occurredAtMillis: Long = nowProvider(),
    ): SettledChallengeSlipsResult {
        require(slipIds.isNotEmpty()) { "Select at least one pending slip to deposit" }
        val now = nowProvider()
        return database.withTransaction {
            val challenge = requireNotNull(challengeDao.getChallengeById(challengeId)) {
                "Challenge jar not found"
            }
            val pendingSlips = challengeDao.getSlipsByIds(slipIds)
                .filter {
                    it.challengeId == challengeId &&
                        !it.isDeleted &&
                        it.depositStatus == ChallengeDepositStatus.PENDING &&
                        it.offenderIsCreator == challenge.localUserIsCreator
                }
            require(pendingSlips.isNotEmpty()) { "No pending slips left to deposit" }

            val totalCentavos = pendingSlips.sumOf { it.amountCentavos }
            val linkedTransferGroupId = if (!usePhysicalCashJar) {
                val srcWallet = requireNotNull(fromWalletId) {
                    "Pick a wallet to transfer your deposit from"
                }
                val dstWallet = requireNotNull(toSavingsWalletId ?: challenge.linkedSavingsWalletId) {
                    "Select a Savings wallet or choose Physical cash jar"
                }
                val effectiveGoalId = targetGoalId ?: challenge.linkedSavingsGoalId
                val label = if (pendingSlips.size == 1) {
                    buildTransferNote(challenge.title, pendingSlips.first().ruleTitle, pendingSlips.first().note)
                } else {
                    "${challenge.title}: settled ${pendingSlips.size} penalty slips"
                }
                transactionRepository.recordTransfer(
                    fromWalletId = srcWallet,
                    toWalletId = dstWallet,
                    amountCentavos = totalCentavos,
                    feeCentavos = 0L,
                    note = label,
                    occurredAtMillis = occurredAtMillis,
                    targetGoalId = effectiveGoalId,
                    nowMillis = now,
                )
            } else {
                null
            }

            challengeDao.markSlipsDeposited(
                slipIds = pendingSlips.map { it.id },
                depositStatus = ChallengeDepositStatus.DEPOSITED,
                depositedAtMillis = now,
                linkedTransferGroupId = linkedTransferGroupId,
                syncState = if (challenge.isShared) ChallengeSyncState.PENDING_UPLOAD else ChallengeSyncState.LOCAL_ONLY,
                updatedAtMillis = now,
            )
            challengeDao.upsertChallenge(challenge.copy(updatedAtMillis = now))
            SettledChallengeSlipsResult(
                settledCount = pendingSlips.size,
                totalSettledCentavos = totalCentavos,
                linkedTransferGroupId = linkedTransferGroupId,
            )
        }
    }

    suspend fun deleteSlip(
        slipId: String,
        alsoDeleteLinkedTransfer: Boolean = false,
    ) {
        val now = nowProvider()
        var proofToDelete: String? = null
        database.withTransaction {
            val slip = requireNotNull(challengeDao.getSlipById(slipId)) { "Slip not found" }
            val challenge = challengeDao.getChallengeById(slip.challengeId)
            if (alsoDeleteLinkedTransfer && slip.linkedTransferGroupId != null) {
                transactionRepository.deleteTransferGroup(slip.linkedTransferGroupId)
                challengeDao.clearLinkedTransferGroup(slip.linkedTransferGroupId)
            }
            proofToDelete = slip.proofFileName
            if (challenge?.isShared == true) {
                challengeDao.softDeleteSlip(
                    slipId = slipId,
                    syncState = ChallengeSyncState.PENDING_UPLOAD,
                    updatedAtMillis = now,
                )
            } else {
                challengeDao.hardDeleteSlipById(slipId)
            }
            if (challenge != null) {
                challengeDao.upsertChallenge(challenge.copy(updatedAtMillis = now))
            }
        }
        proofToDelete?.let { onDeleteProofFile(it) }
    }

    private fun buildTransferNote(
        challengeTitle: String,
        ruleTitle: String,
        slipNote: String,
    ): String {
        val compactSlipNote = slipNote.trim().take(60)
        return "$challengeTitle ($ruleTitle): $compactSlipNote".take(160)
    }
}
