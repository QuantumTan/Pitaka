package com.pitaka.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.pitaka.app.data.local.entity.ChallengeEntity
import com.pitaka.app.data.local.entity.ChallengeRuleEntity
import com.pitaka.app.data.local.entity.ChallengeSlipEntity
import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.ChallengeProofSyncState
import com.pitaka.app.domain.model.ChallengeSyncState
import kotlinx.coroutines.flow.Flow

@Dao
interface ChallengeDao {
    @Upsert
    suspend fun upsertChallenge(challenge: ChallengeEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertChallenges(challenges: List<ChallengeEntity>)

    @Upsert
    suspend fun upsertRule(rule: ChallengeRuleEntity)

    @Upsert
    suspend fun upsertRules(rules: List<ChallengeRuleEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRules(rules: List<ChallengeRuleEntity>)

    @Upsert
    suspend fun upsertSlip(slip: ChallengeSlipEntity)

    @Upsert
    suspend fun upsertSlips(slips: List<ChallengeSlipEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSlips(slips: List<ChallengeSlipEntity>)

    @Query("SELECT * FROM challenges WHERE isArchived = 0 ORDER BY updatedAtMillis DESC, createdAtMillis DESC")
    fun observeActiveChallenges(): Flow<List<ChallengeEntity>>

    @Query("SELECT * FROM challenges WHERE isArchived = 0 AND isShared = 1 ORDER BY updatedAtMillis DESC")
    fun observeActiveSharedChallenges(): Flow<List<ChallengeEntity>>

    @Query("SELECT * FROM challenges WHERE id = :challengeId")
    fun observeChallengeById(challengeId: String): Flow<ChallengeEntity?>

    @Query("SELECT * FROM challenges WHERE id = :challengeId")
    suspend fun getChallengeById(challengeId: String): ChallengeEntity?

    @Query("SELECT * FROM challenges ORDER BY createdAtMillis ASC")
    suspend fun getAllChallenges(): List<ChallengeEntity>

    @Query("SELECT * FROM challenge_rules WHERE challengeId = :challengeId AND isDeleted = 0 ORDER BY sortOrder ASC, updatedAtMillis ASC")
    fun observeActiveRulesForChallenge(challengeId: String): Flow<List<ChallengeRuleEntity>>

    @Query("SELECT * FROM challenge_rules WHERE challengeId = :challengeId ORDER BY sortOrder ASC")
    suspend fun getRulesForChallenge(challengeId: String): List<ChallengeRuleEntity>

    @Query("SELECT * FROM challenge_rules WHERE id = :ruleId")
    suspend fun getRuleById(ruleId: String): ChallengeRuleEntity?

    @Query("SELECT * FROM challenge_rules ORDER BY challengeId ASC, sortOrder ASC")
    suspend fun getAllRules(): List<ChallengeRuleEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM challenge_rules WHERE challengeId = :challengeId")
    suspend fun getMaxRuleSortOrder(challengeId: String): Int

    @Query("SELECT * FROM challenge_slips WHERE challengeId = :challengeId AND isDeleted = 0 ORDER BY occurredAtMillis DESC, updatedAtMillis DESC")
    fun observeActiveSlipsForChallenge(challengeId: String): Flow<List<ChallengeSlipEntity>>

    @Query("SELECT * FROM challenge_slips WHERE isDeleted = 0 ORDER BY occurredAtMillis DESC")
    fun observeAllActiveSlips(): Flow<List<ChallengeSlipEntity>>

    @Query("SELECT * FROM challenge_slips WHERE challengeId = :challengeId ORDER BY occurredAtMillis DESC")
    suspend fun getSlipsForChallenge(challengeId: String): List<ChallengeSlipEntity>

    @Query("SELECT * FROM challenge_slips WHERE id = :slipId")
    suspend fun getSlipById(slipId: String): ChallengeSlipEntity?

    @Query("SELECT * FROM challenge_slips WHERE id IN (:slipIds)")
    suspend fun getSlipsByIds(slipIds: List<String>): List<ChallengeSlipEntity>

    @Query("SELECT * FROM challenge_slips ORDER BY occurredAtMillis ASC")
    suspend fun getAllSlips(): List<ChallengeSlipEntity>

    @Query("SELECT proofFileName FROM challenge_slips WHERE proofFileName IS NOT NULL")
    suspend fun getAllReferencedProofFileNames(): List<String>

    @Query("SELECT * FROM challenges WHERE isShared = 1 AND (syncState = 'PENDING_UPLOAD' OR syncState = 'ERROR')")
    suspend fun getChallengesNeedingSync(): List<ChallengeEntity>

    @Query("SELECT * FROM challenge_slips WHERE challengeId = :challengeId AND (syncState = 'PENDING_UPLOAD' OR syncState = 'ERROR')")
    suspend fun getSlipsNeedingSync(challengeId: String): List<ChallengeSlipEntity>

    @Query("SELECT * FROM challenge_slips WHERE challengeId = :challengeId AND isDeleted = 0 AND (proofSyncState = 'PENDING_UPLOAD' OR proofSyncState = 'PENDING_DOWNLOAD')")
    suspend fun getSlipsNeedingProofSync(challengeId: String): List<ChallengeSlipEntity>

    @Query("UPDATE challenges SET syncState = :syncState WHERE id = :challengeId")
    suspend fun updateChallengeSyncState(challengeId: String, syncState: ChallengeSyncState)

    @Query("UPDATE challenge_slips SET syncState = :syncState WHERE id = :slipId")
    suspend fun updateSlipSyncState(slipId: String, syncState: ChallengeSyncState)

    @Query(
        """
        UPDATE challenge_slips
        SET proofFileName = :proofFileName,
            proofSyncState = :proofSyncState
        WHERE id = :slipId
        """,
    )
    suspend fun updateSlipProofState(
        slipId: String,
        proofFileName: String?,
        proofSyncState: ChallengeProofSyncState,
    )

    @Query(
        """
        UPDATE challenge_slips
        SET depositStatus = :depositStatus,
            depositedAtMillis = :depositedAtMillis,
            linkedTransferGroupId = :linkedTransferGroupId,
            syncState = :syncState,
            updatedAtMillis = :updatedAtMillis
        WHERE id IN (:slipIds)
        """,
    )
    suspend fun markSlipsDeposited(
        slipIds: List<String>,
        depositStatus: ChallengeDepositStatus,
        depositedAtMillis: Long,
        linkedTransferGroupId: String?,
        syncState: ChallengeSyncState,
        updatedAtMillis: Long,
    )

    @Query(
        """
        UPDATE challenge_slips
        SET isDeleted = 1,
            syncState = :syncState,
            updatedAtMillis = :updatedAtMillis
        WHERE id = :slipId
        """,
    )
    suspend fun softDeleteSlip(
        slipId: String,
        syncState: ChallengeSyncState,
        updatedAtMillis: Long,
    )

    @Query("DELETE FROM challenge_slips WHERE id = :slipId")
    suspend fun hardDeleteSlipById(slipId: String)

    @Query(
        """
        UPDATE challenge_rules
        SET isDeleted = 1,
            updatedAtMillis = :updatedAtMillis
        WHERE id = :ruleId
        """,
    )
    suspend fun softDeleteRule(
        ruleId: String,
        updatedAtMillis: Long,
    )

    @Query("UPDATE challenge_slips SET linkedTransferGroupId = NULL WHERE linkedTransferGroupId = :transferGroupId")
    suspend fun clearLinkedTransferGroup(transferGroupId: String)

    @Query("DELETE FROM challenge_slips")
    suspend fun deleteAllSlips()

    @Query("DELETE FROM challenge_rules")
    suspend fun deleteAllRules()

    @Query("DELETE FROM challenges")
    suspend fun deleteAllChallenges()
}
