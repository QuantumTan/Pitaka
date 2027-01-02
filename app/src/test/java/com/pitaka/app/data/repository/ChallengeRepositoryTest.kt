package com.pitaka.app.data.repository

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.entity.SavingsGoalEntity
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.WalletKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ChallengeRepositoryTest {

    private lateinit var database: PitakaDatabase
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var challengeRepository: ChallengeRepository

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        transactionRepository = TransactionRepository(database)
        challengeRepository = ChallengeRepository(
            database = database,
            transactionRepository = transactionRepository,
        )

        database.walletDao().insertAll(
            listOf(
                WalletEntity("w_cash", "Cash", WalletKind.CASH, 100_000L, false, 0),
                WalletEntity("w_save", "Alkansya", WalletKind.SAVINGS, 20_000L, false, 1),
            ),
        )
        database.categoryDao().insertAll(
            listOf(
                CategoryEntity("c_fee", "Transfer fees", CategoryDirection.EXPENSE, "bill", true, 0),
            ),
        )
        database.savingsGoalDao().insert(
            SavingsGoalEntity("g_good", "w_save", "For Good Fund", 50_000L, null, false, 0),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun logSlip_requiresProofPhotoAndNote() = runTest {
        val chId = challengeRepository.createChallenge(
            title = "Bad-for-Good Jar",
            purposeNote = "Shelter",
            targetCentavos = 50_000L,
            selfDisplayName = "Me",
            partnerDisplayName = "Alex",
            linkedSavingsWalletId = "w_save",
            linkedSavingsGoalId = "g_good",
        )

        val missingProof = runCatching {
            challengeRepository.logSlip(
                challengeId = chId,
                ruleId = null,
                ruleTitle = "Cursed",
                amountCentavos = 2_000L,
                note = "Stubbed toe",
                offenderIsMine = true,
                proofFileName = "",
                proofSha256 = "",
                depositNow = false,
            )
        }
        assertTrue(missingProof.isFailure)

        val missingNote = runCatching {
            challengeRepository.logSlip(
                challengeId = chId,
                ruleId = null,
                ruleTitle = "Cursed",
                amountCentavos = 2_000L,
                note = "   ",
                offenderIsMine = true,
                proofFileName = "p1.webp",
                proofSha256 = "a".repeat(64),
                depositNow = false,
            )
        }
        assertTrue(missingNote.isFailure)
    }

    @Test
    fun logSlip_depositNowMovesRealMoneyAndPendingSettlesLaterAndCallOutLeavesWalletsUntouched() = runTest {
        val chId = challengeRepository.createChallenge(
            title = "Bad-for-Good Jar",
            purposeNote = "Shelter",
            targetCentavos = 50_000L,
            selfDisplayName = "Me",
            partnerDisplayName = "Alex",
            linkedSavingsWalletId = "w_save",
            linkedSavingsGoalId = "g_good",
        )

        // 1. My slip deposited now -> transfers 5,000 centavos from Cash to Alkansya + goal
        val depositedResult = challengeRepository.logSlip(
            challengeId = chId,
            ruleId = null,
            ruleTitle = "Slept late",
            amountCentavos = 5_000L,
            note = "1:45 AM scrolling",
            offenderIsMine = true,
            proofFileName = "p1.webp",
            proofSha256 = "a".repeat(64),
            depositNow = true,
            fromWalletId = "w_cash",
            toSavingsWalletId = "w_save",
            targetGoalId = "g_good",
        )
        assertNotNull(depositedResult.linkedTransferGroupId)
        assertEquals(95_000L, database.walletDao().getBalanceCentavos("w_cash"))
        assertEquals(25_000L, database.walletDao().getBalanceCentavos("w_save"))
        assertEquals(5_000L, database.savingsGoalDao().getGoalAllocatedCentavos("g_good"))

        // 2. Call out Alex -> pending on Alex's side, zero wallet movement
        val callOutResult = challengeRepository.logSlip(
            challengeId = chId,
            ruleId = null,
            ruleTitle = "Impulse milk tea",
            amountCentavos = 10_000L,
            note = "Caught at mall",
            offenderIsMine = false,
            proofFileName = "p2.webp",
            proofSha256 = "b".repeat(64),
            depositNow = true,
            fromWalletId = "w_cash",
            toSavingsWalletId = "w_save",
        )
        assertNull(callOutResult.linkedTransferGroupId)
        assertEquals(95_000L, database.walletDao().getBalanceCentavos("w_cash"))
        assertEquals(25_000L, database.walletDao().getBalanceCentavos("w_save"))

        // 3. My slip logged as pending deposit -> zero wallet movement until settled
        val pendingResult = challengeRepository.logSlip(
            challengeId = chId,
            ruleId = null,
            ruleTitle = "Cursed",
            amountCentavos = 2_000L,
            note = "Traffic",
            offenderIsMine = true,
            proofFileName = "p3.webp",
            proofSha256 = "c".repeat(64),
            depositNow = false,
        )
        assertNull(pendingResult.linkedTransferGroupId)
        assertEquals(95_000L, database.walletDao().getBalanceCentavos("w_cash"))

        // 4. Settle pending slip -> transfers 2,000 centavos & marks DEPOSITED
        val settled = challengeRepository.settlePendingSlips(
            challengeId = chId,
            slipIds = listOf(pendingResult.slipId),
            fromWalletId = "w_cash",
            toSavingsWalletId = "w_save",
            targetGoalId = "g_good",
        )
        assertEquals(1, settled.settledCount)
        assertEquals(2_000L, settled.totalSettledCentavos)
        assertEquals(93_000L, database.walletDao().getBalanceCentavos("w_cash"))
        assertEquals(27_000L, database.walletDao().getBalanceCentavos("w_save"))
        assertEquals(7_000L, database.savingsGoalDao().getGoalAllocatedCentavos("g_good"))

        val detail = challengeRepository.observeChallengeDetail(chId).first()!!
        assertEquals(7_000L, detail.summary.myDepositedCentavos)
        assertEquals(0L, detail.summary.myPendingCentavos)
        assertEquals(10_000L, detail.summary.partnerPendingCentavos)
        assertEquals(
            ChallengeDepositStatus.DEPOSITED,
            detail.slips.first { it.id == pendingResult.slipId }.depositStatus,
        )

        // 5. Undo freshly logged deposited slip reverts wallet transfer cleanly
        challengeRepository.revertLoggedSlip(depositedResult.slipId, depositedResult.linkedTransferGroupId)
        assertEquals(98_000L, database.walletDao().getBalanceCentavos("w_cash"))
        assertEquals(22_000L, database.walletDao().getBalanceCentavos("w_save"))
        assertEquals(2_000L, database.savingsGoalDao().getGoalAllocatedCentavos("g_good"))
    }

    @Test
    fun createChallenge_doesNotInjectDefaultRulesAndRequiresExplicitNames() = runTest {
        val blankSelf = runCatching {
            challengeRepository.createChallenge(
                title = "Our Jar",
                purposeNote = "",
                targetCentavos = null,
                selfDisplayName = "   ",
                partnerDisplayName = "Sam",
                linkedSavingsWalletId = "w_save",
                linkedSavingsGoalId = null,
            )
        }
        assertTrue(blankSelf.isFailure)

        val blankPartner = runCatching {
            challengeRepository.createChallenge(
                title = "Our Jar",
                purposeNote = "",
                targetCentavos = null,
                selfDisplayName = "Mia",
                partnerDisplayName = "",
                linkedSavingsWalletId = "w_save",
                linkedSavingsGoalId = null,
            )
        }
        assertTrue(blankPartner.isFailure)

        val chId = challengeRepository.createChallenge(
            title = "Our Jar",
            purposeNote = "",
            targetCentavos = null,
            selfDisplayName = "Mia",
            partnerDisplayName = "Sam",
            linkedSavingsWalletId = "w_save",
            linkedSavingsGoalId = null,
        )
        val detail = challengeRepository.observeChallengeDetail(chId).first()!!
        assertEquals(0, detail.rules.size)
        assertEquals("Mia", detail.jar.selfDisplayName)
        assertEquals("Sam", detail.jar.partnerDisplayName)
    }
}
