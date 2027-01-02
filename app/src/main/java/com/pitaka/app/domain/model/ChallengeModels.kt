package com.pitaka.app.domain.model

enum class ChallengeDepositStatus {
    PENDING,
    DEPOSITED,
}

enum class ChallengeSyncState {
    LOCAL_ONLY,
    PENDING_UPLOAD,
    SYNCED,
    ERROR,
}

enum class ChallengeProofSyncState {
    PENDING_UPLOAD,
    SYNCED,
    PENDING_DOWNLOAD,
    FAILED,
}

enum class ChallengeFilter(val label: String) {
    ALL("All"),
    MINE("Mine"),
    PARTNER("Friend"),
    PENDING("Pending"),
}

data class ChallengeJar(
    val id: String,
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
) {
    val creatorName: String
        get() = if (localUserIsCreator) selfDisplayName else partnerDisplayName

    val partnerName: String
        get() = if (localUserIsCreator) partnerDisplayName else selfDisplayName

    val hasJoinedPartner: Boolean
        get() = !partnerUid.isNullOrBlank()
}

data class ChallengeRule(
    val id: String,
    val challengeId: String,
    val title: String,
    val penaltyCentavos: Long,
    val sortOrder: Int = 0,
    val isDeleted: Boolean = false,
    val updatedAtMillis: Long,
)

data class ChallengeSlip(
    val id: String,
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
) {
    fun isMine(jar: ChallengeJar): Boolean = offenderIsCreator == jar.localUserIsCreator

    fun loggedByMe(jar: ChallengeJar): Boolean = loggedByCreator == jar.localUserIsCreator

    val isCallOut: Boolean
        get() = offenderIsCreator != loggedByCreator
}

data class ChallengeProgressSummary(
    val jar: ChallengeJar,
    val myDepositedCentavos: Long = 0L,
    val myPendingCentavos: Long = 0L,
    val partnerDepositedCentavos: Long = 0L,
    val partnerPendingCentavos: Long = 0L,
    val mySlipCount: Int = 0,
    val partnerSlipCount: Int = 0,
    val pendingMineCount: Int = 0,
    val pendingPartnerCount: Int = 0,
    val pendingSyncCount: Int = 0,
) {
    val myTotalCentavos: Long
        get() = myDepositedCentavos + myPendingCentavos

    val partnerTotalCentavos: Long
        get() = partnerDepositedCentavos + partnerPendingCentavos

    val combinedDepositedCentavos: Long
        get() = myDepositedCentavos + partnerDepositedCentavos

    val combinedPendingCentavos: Long
        get() = myPendingCentavos + partnerPendingCentavos

    val combinedTotalCentavos: Long
        get() = combinedDepositedCentavos + combinedPendingCentavos

    val myShareFraction: Float
        get() = if (combinedTotalCentavos <= 0L) {
            0.5f
        } else {
            (myTotalCentavos.toFloat() / combinedTotalCentavos.toFloat()).coerceIn(0f, 1f)
        }

    val goalProgressFraction: Float?
        get() = jar.targetCentavos?.takeIf { it > 0L }?.let { target ->
            (combinedDepositedCentavos.toFloat() / target.toFloat()).coerceIn(0f, 1f)
        }
}

data class ChallengeDetail(
    val summary: ChallengeProgressSummary,
    val rules: List<ChallengeRule>,
    val slips: List<ChallengeSlip>,
) {
    val jar: ChallengeJar get() = summary.jar
}

data class ChallengeHomeSummary(
    val challengeId: String,
    val title: String,
    val partnerDisplayName: String,
    val combinedDepositedCentavos: Long,
    val targetCentavos: Long?,
    val myPendingCentavos: Long,
    val pendingMineCount: Int,
    val isShared: Boolean,
    val hasJoinedPartner: Boolean,
)

data class StarterPenaltyRule(
    val title: String,
    val penaltyCentavos: Long,
)
