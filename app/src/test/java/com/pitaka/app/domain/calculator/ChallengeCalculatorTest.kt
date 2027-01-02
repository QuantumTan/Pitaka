package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.ChallengeJar
import com.pitaka.app.domain.model.ChallengeProofSyncState
import com.pitaka.app.domain.model.ChallengeSlip
import com.pitaka.app.domain.model.ChallengeSyncState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ChallengeCalculatorTest {

    @Test
    fun inviteCode_generationAndNormalization_enforcesUnambiguousSixChars() {
        val code = ChallengeCalculator.generateInviteCode(Random(42))
        assertEquals(6, code.length)
        assertTrue(ChallengeCalculator.isValidInviteCode(code))
        assertEquals(code, ChallengeCalculator.normalizeInviteCode("  #${code.lowercase()} "))
        assertFalse(ChallengeCalculator.isValidInviteCode("O0I1L2"))
        assertFalse(ChallengeCalculator.isValidInviteCode("ABC"))
    }

    @Test
    fun computeProgress_splitsCreatorAndPartnerTotalsCorrectlyFromBothPerspectives() {
        val creatorJar = ChallengeJar(
            id = "ch1",
            title = "Bad-for-Good",
            purposeNote = "Coffee",
            targetCentavos = 20_000L,
            selfDisplayName = "Creator",
            partnerDisplayName = "Bestie",
            localUserIsCreator = true,
            creatorUid = "u1",
            partnerUid = "u2",
            inviteCode = "A7K2P9",
            isShared = true,
            linkedSavingsWalletId = null,
            linkedSavingsGoalId = null,
            createdAtMillis = 1L,
            updatedAtMillis = 1L,
        )
        val partnerJar = creatorJar.copy(
            localUserIsCreator = false,
            selfDisplayName = "Bestie",
            partnerDisplayName = "Creator",
        )

        val slips = listOf(
            ChallengeSlip(
                id = "s1",
                challengeId = "ch1",
                ruleId = null,
                ruleTitle = "Late sleep",
                amountCentavos = 5_000L,
                note = "1:40 AM",
                offenderIsCreator = true,
                loggedByCreator = true,
                depositStatus = ChallengeDepositStatus.DEPOSITED,
                depositedAtMillis = 10L,
                linkedTransferGroupId = "tg1",
                proofFileName = "s1.webp",
                proofSha256 = "a".repeat(64),
                proofSyncState = ChallengeProofSyncState.SYNCED,
                syncState = ChallengeSyncState.SYNCED,
                occurredAtMillis = 10L,
                updatedAtMillis = 10L,
            ),
            ChallengeSlip(
                id = "s2",
                challengeId = "ch1",
                ruleId = null,
                ruleTitle = "Milk tea",
                amountCentavos = 10_000L,
                note = "Caught at mall",
                offenderIsCreator = false,
                loggedByCreator = true,
                depositStatus = ChallengeDepositStatus.PENDING,
                depositedAtMillis = null,
                linkedTransferGroupId = null,
                proofFileName = "s2.webp",
                proofSha256 = "b".repeat(64),
                proofSyncState = ChallengeProofSyncState.SYNCED,
                syncState = ChallengeSyncState.SYNCED,
                occurredAtMillis = 20L,
                updatedAtMillis = 20L,
            ),
        )

        val creatorSummary = ChallengeCalculator.computeProgress(creatorJar, slips)
        assertEquals(5_000L, creatorSummary.myDepositedCentavos)
        assertEquals(0L, creatorSummary.myPendingCentavos)
        assertEquals(0L, creatorSummary.partnerDepositedCentavos)
        assertEquals(10_000L, creatorSummary.partnerPendingCentavos)
        assertEquals(5_000L, creatorSummary.combinedDepositedCentavos)
        assertEquals(10_000L, creatorSummary.combinedPendingCentavos)
        assertEquals(0.25f, creatorSummary.goalProgressFraction!!, 0.001f)
        assertTrue(slips[1].isCallOut)

        val partnerSummary = ChallengeCalculator.computeProgress(partnerJar, slips)
        assertEquals(0L, partnerSummary.myDepositedCentavos)
        assertEquals(10_000L, partnerSummary.myPendingCentavos)
        assertEquals(1, partnerSummary.pendingMineCount)
        assertEquals(5_000L, partnerSummary.partnerDepositedCentavos)
    }
}
