package com.pitaka.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.ChallengeProofSyncState
import com.pitaka.app.domain.model.ChallengeSyncState

@Entity(
    tableName = "challenges",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedSavingsWalletId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = SavingsGoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedSavingsGoalId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["inviteCode"]),
        Index(value = ["linkedSavingsWalletId"]),
        Index(value = ["linkedSavingsGoalId"]),
        Index(value = ["isArchived"]),
    ],
)
data class ChallengeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val purposeNote: String,
    val targetCentavos: Long?,
    val selfDisplayName: String,
    val partnerDisplayName: String,
    val localUserIsCreator: Boolean,
    val creatorUid: String?,
    val partnerUid: String?,
    val inviteCode: String?,
    val isShared: Boolean,
    val linkedSavingsWalletId: String?,
    val linkedSavingsGoalId: String?,
    val isArchived: Boolean = false,
    val syncState: ChallengeSyncState = ChallengeSyncState.LOCAL_ONLY,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Entity(
    tableName = "challenge_rules",
    foreignKeys = [
        ForeignKey(
            entity = ChallengeEntity::class,
            parentColumns = ["id"],
            childColumns = ["challengeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["challengeId", "isDeleted", "sortOrder"]),
    ],
)
data class ChallengeRuleEntity(
    @PrimaryKey val id: String,
    val challengeId: String,
    val title: String,
    val penaltyCentavos: Long,
    val sortOrder: Int = 0,
    val isDeleted: Boolean = false,
    val updatedAtMillis: Long,
)

@Entity(
    tableName = "challenge_slips",
    foreignKeys = [
        ForeignKey(
            entity = ChallengeEntity::class,
            parentColumns = ["id"],
            childColumns = ["challengeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["challengeId", "isDeleted", "occurredAtMillis"]),
        Index(value = ["linkedTransferGroupId"]),
        Index(value = ["syncState"]),
    ],
)
data class ChallengeSlipEntity(
    @PrimaryKey val id: String,
    val challengeId: String,
    val ruleId: String?,
    val ruleTitle: String,
    val amountCentavos: Long,
    val note: String,
    val offenderIsCreator: Boolean,
    val loggedByCreator: Boolean,
    val depositStatus: ChallengeDepositStatus,
    val depositedAtMillis: Long?,
    val linkedTransferGroupId: String?,
    val proofFileName: String?,
    val proofSha256: String,
    val proofSyncState: ChallengeProofSyncState,
    val syncState: ChallengeSyncState,
    val isDeleted: Boolean = false,
    val occurredAtMillis: Long,
    val updatedAtMillis: Long,
)
