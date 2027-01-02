package com.pitaka.app.data.sync

import com.pitaka.app.domain.model.ChallengeDepositStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

class ChallengeRemoteException(
    message: String,
    val isRetryable: Boolean = true,
    cause: Throwable? = null,
) : Exception(message, cause)

data class RemoteChallengeDoc(
    val id: String,
    val title: String,
    val purposeNote: String,
    val targetCentavos: Long?,
    val creatorUid: String,
    val creatorName: String,
    val partnerUid: String?,
    val partnerName: String,
    val memberUids: List<String>,
    val inviteCode: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

data class RemoteChallengeRuleDoc(
    val id: String,
    val title: String,
    val penaltyCentavos: Long,
    val sortOrder: Int,
    val isDeleted: Boolean,
    val updatedAtMillis: Long,
    val updatedByUid: String,
)

data class RemoteChallengeSlipDoc(
    val id: String,
    val ruleId: String?,
    val ruleTitle: String,
    val amountCentavos: Long,
    val note: String,
    val offenderIsCreator: Boolean,
    val loggedByCreator: Boolean,
    val depositStatus: ChallengeDepositStatus,
    val depositedAtMillis: Long?,
    val proofSha256: String,
    val isDeleted: Boolean,
    val occurredAtMillis: Long,
    val updatedAtMillis: Long,
    val updatedByUid: String,
)

data class RemoteChallengeProofDoc(
    val slipId: String,
    val mimeType: String,
    val base64Data: String,
    val sha256: String,
    val uploadedByUid: String,
    val createdAtMillis: Long,
)

data class JoinedChallengeBundle(
    val challenge: RemoteChallengeDoc,
    val rules: List<RemoteChallengeRuleDoc>,
    val slips: List<RemoteChallengeSlipDoc>,
)

interface ChallengeRemoteDataSource {
    val isAvailable: Boolean

    suspend fun upsertChallenge(doc: RemoteChallengeDoc, actingUid: String): RemoteChallengeDoc

    suspend fun joinChallengeByCode(
        inviteCode: String,
        joiningUid: String,
        joiningDisplayName: String,
        nowMillis: Long,
    ): JoinedChallengeBundle

    suspend fun fetchChallengesForUser(uid: String): List<JoinedChallengeBundle>

    suspend fun pushRule(challengeId: String, rule: RemoteChallengeRuleDoc)

    suspend fun pushSlip(challengeId: String, slip: RemoteChallengeSlipDoc)

    suspend fun uploadProof(challengeId: String, proof: RemoteChallengeProofDoc)

    suspend fun downloadProof(challengeId: String, slipId: String): RemoteChallengeProofDoc?

    fun observeChallenge(challengeId: String): Flow<RemoteChallengeDoc?>

    fun observeRules(challengeId: String): Flow<List<RemoteChallengeRuleDoc>>

    fun observeSlips(challengeId: String): Flow<List<RemoteChallengeSlipDoc>>
}

class NoOpChallengeRemoteDataSource : ChallengeRemoteDataSource {
    override val isAvailable: Boolean = false

    override suspend fun upsertChallenge(doc: RemoteChallengeDoc, actingUid: String): RemoteChallengeDoc {
        throw ChallengeRemoteException("Cloud challenge sync is unavailable.", isRetryable = false)
    }

    override suspend fun joinChallengeByCode(
        inviteCode: String,
        joiningUid: String,
        joiningDisplayName: String,
        nowMillis: Long,
    ): JoinedChallengeBundle {
        throw ChallengeRemoteException("Cloud challenge sync is unavailable.", isRetryable = false)
    }

    override suspend fun fetchChallengesForUser(uid: String): List<JoinedChallengeBundle> = emptyList()

    override suspend fun pushRule(challengeId: String, rule: RemoteChallengeRuleDoc) = Unit

    override suspend fun pushSlip(challengeId: String, slip: RemoteChallengeSlipDoc) = Unit

    override suspend fun uploadProof(challengeId: String, proof: RemoteChallengeProofDoc) = Unit

    override suspend fun downloadProof(challengeId: String, slipId: String): RemoteChallengeProofDoc? = null

    override fun observeChallenge(challengeId: String): Flow<RemoteChallengeDoc?> = emptyFlow()

    override fun observeRules(challengeId: String): Flow<List<RemoteChallengeRuleDoc>> = emptyFlow()

    override fun observeSlips(challengeId: String): Flow<List<RemoteChallengeSlipDoc>> = emptyFlow()
}
