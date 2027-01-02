package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.ChallengeHomeSummary
import com.pitaka.app.domain.model.ChallengeJar
import com.pitaka.app.domain.model.ChallengeProofSyncState
import com.pitaka.app.domain.model.ChallengeProgressSummary
import com.pitaka.app.domain.model.ChallengeSlip
import com.pitaka.app.domain.model.ChallengeSyncState
import com.pitaka.app.domain.model.StarterPenaltyRule
import java.security.SecureRandom
import java.util.Locale
import kotlin.random.Random

object ChallengeCalculator {

    const val INVITE_CODE_LENGTH: Int = 6
    private const val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val INVITE_CODE_REGEX = Regex("^[A-HJ-NP-Z2-9]{6}$")

    val DEFAULT_STARTER_RULES: List<StarterPenaltyRule> = listOf(
        StarterPenaltyRule(title = "Cursed", penaltyCentavos = 2_000L),
        StarterPenaltyRule(title = "Slept past 1 AM", penaltyCentavos = 5_000L),
        StarterPenaltyRule(title = "Impulse buy", penaltyCentavos = 10_000L),
        StarterPenaltyRule(title = "Skipped habit", penaltyCentavos = 5_000L),
    )

    fun generateInviteCode(random: Random? = null): String {
        val sb = StringBuilder(INVITE_CODE_LENGTH)
        if (random != null) {
            repeat(INVITE_CODE_LENGTH) {
                sb.append(INVITE_ALPHABET[random.nextInt(INVITE_ALPHABET.length)])
            }
        } else {
            val secure = SecureRandom()
            repeat(INVITE_CODE_LENGTH) {
                sb.append(INVITE_ALPHABET[secure.nextInt(INVITE_ALPHABET.length)])
            }
        }
        return sb.toString()
    }

    fun normalizeInviteCode(raw: String): String {
        val cleaned = raw.trim()
            .replace("#", "")
            .replace("-", "")
            .replace(" ", "")
            .uppercase(Locale.US)
        require(INVITE_CODE_REGEX.matches(cleaned)) {
            "Enter a valid 6-character invite code"
        }
        return cleaned
    }

    fun isValidInviteCode(raw: String): Boolean {
        val cleaned = raw.trim()
            .replace("#", "")
            .replace("-", "")
            .replace(" ", "")
            .uppercase(Locale.US)
        return INVITE_CODE_REGEX.matches(cleaned)
    }

    fun computeProgress(
        jar: ChallengeJar,
        slips: List<ChallengeSlip>,
    ): ChallengeProgressSummary {
        var myDeposited = 0L
        var myPending = 0L
        var partnerDeposited = 0L
        var partnerPending = 0L
        var myCount = 0
        var partnerCount = 0
        var pendingMineCount = 0
        var pendingPartnerCount = 0
        var pendingSyncCount = if (jar.isShared && jar.syncState != ChallengeSyncState.SYNCED) 1 else 0

        for (slip in slips) {
            if (slip.isDeleted) continue
            val isMine = slip.isMine(jar)
            val isDeposited = slip.depositStatus == ChallengeDepositStatus.DEPOSITED
            if (isMine) {
                myCount++
                if (isDeposited) {
                    myDeposited += slip.amountCentavos
                } else {
                    myPending += slip.amountCentavos
                    pendingMineCount++
                }
            } else {
                partnerCount++
                if (isDeposited) {
                    partnerDeposited += slip.amountCentavos
                } else {
                    partnerPending += slip.amountCentavos
                    pendingPartnerCount++
                }
            }
            if (
                jar.isShared &&
                (slip.syncState == ChallengeSyncState.PENDING_UPLOAD ||
                    slip.syncState == ChallengeSyncState.ERROR ||
                    slip.proofSyncState == ChallengeProofSyncState.PENDING_UPLOAD)
            ) {
                pendingSyncCount++
            }
        }

        return ChallengeProgressSummary(
            jar = jar,
            myDepositedCentavos = myDeposited,
            myPendingCentavos = myPending,
            partnerDepositedCentavos = partnerDeposited,
            partnerPendingCentavos = partnerPending,
            mySlipCount = myCount,
            partnerSlipCount = partnerCount,
            pendingMineCount = pendingMineCount,
            pendingPartnerCount = pendingPartnerCount,
            pendingSyncCount = pendingSyncCount,
        )
    }

    fun toHomeSummary(summary: ChallengeProgressSummary): ChallengeHomeSummary =
        ChallengeHomeSummary(
            challengeId = summary.jar.id,
            title = summary.jar.title,
            partnerDisplayName = summary.jar.partnerDisplayName,
            combinedDepositedCentavos = summary.combinedDepositedCentavos,
            targetCentavos = summary.jar.targetCentavos,
            myPendingCentavos = summary.myPendingCentavos,
            pendingMineCount = summary.pendingMineCount,
            isShared = summary.jar.isShared,
            hasJoinedPartner = summary.jar.hasJoinedPartner,
        )
}
