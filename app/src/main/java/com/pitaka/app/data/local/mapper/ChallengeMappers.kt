package com.pitaka.app.data.local.mapper

import com.pitaka.app.data.local.entity.ChallengeEntity
import com.pitaka.app.data.local.entity.ChallengeRuleEntity
import com.pitaka.app.data.local.entity.ChallengeSlipEntity
import com.pitaka.app.domain.model.ChallengeJar
import com.pitaka.app.domain.model.ChallengeRule
import com.pitaka.app.domain.model.ChallengeSlip

fun ChallengeEntity.toDomain(): ChallengeJar = ChallengeJar(
    id = id,
    title = title,
    purposeNote = purposeNote,
    targetCentavos = targetCentavos,
    selfDisplayName = selfDisplayName,
    partnerDisplayName = partnerDisplayName,
    localUserIsCreator = localUserIsCreator,
    creatorUid = creatorUid,
    partnerUid = partnerUid,
    inviteCode = inviteCode,
    isShared = isShared,
    linkedSavingsWalletId = linkedSavingsWalletId,
    linkedSavingsGoalId = linkedSavingsGoalId,
    isArchived = isArchived,
    syncState = syncState,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
)

fun ChallengeRuleEntity.toDomain(): ChallengeRule = ChallengeRule(
    id = id,
    challengeId = challengeId,
    title = title,
    penaltyCentavos = penaltyCentavos,
    sortOrder = sortOrder,
    isDeleted = isDeleted,
    updatedAtMillis = updatedAtMillis,
)

fun ChallengeSlipEntity.toDomain(): ChallengeSlip = ChallengeSlip(
    id = id,
    challengeId = challengeId,
    ruleId = ruleId,
    ruleTitle = ruleTitle,
    amountCentavos = amountCentavos,
    note = note,
    offenderIsCreator = offenderIsCreator,
    loggedByCreator = loggedByCreator,
    depositStatus = depositStatus,
    depositedAtMillis = depositedAtMillis,
    linkedTransferGroupId = linkedTransferGroupId,
    proofFileName = proofFileName,
    proofSha256 = proofSha256,
    proofSyncState = proofSyncState,
    syncState = syncState,
    isDeleted = isDeleted,
    occurredAtMillis = occurredAtMillis,
    updatedAtMillis = updatedAtMillis,
)
