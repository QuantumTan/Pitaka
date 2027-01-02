package com.pitaka.app.data.backup

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.data.repository.ChallengeRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.StarterPenaltyRule
import com.pitaka.app.domain.model.WalletKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ChallengeBackupRoundTripTest {

    private lateinit var sourceDb: PitakaDatabase
    private lateinit var restoredDb: PitakaDatabase

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        sourceDb = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        restoredDb = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        sourceDb.walletDao().insertAll(
            listOf(
                WalletEntity("w_cash", "Cash", WalletKind.CASH, 50_000L, false, 0),
                WalletEntity("w_save", "Alkansya", WalletKind.SAVINGS, 10_000L, false, 1),
            ),
        )
        sourceDb.categoryDao().insertAll(
            listOf(
                CategoryEntity("c_food", "Food", CategoryDirection.EXPENSE, "restaurant", false, 0),
            ),
        )
    }

    @After
    fun tearDown() {
        sourceDb.close()
        restoredDb.close()
    }

    @Test
    fun exportAndRestoreJson_preservesChallengeJarRulesAndSlips() = runTest {
        val repo = ChallengeRepository(sourceDb, TransactionRepository(sourceDb))
        val chId = repo.createChallenge(
            title = "Bad-for-Good Jar",
            purposeNote = "Coffee treat",
            targetCentavos = 100_000L,
            selfDisplayName = "Me",
            partnerDisplayName = "Bestie",
            linkedSavingsWalletId = "w_save",
            linkedSavingsGoalId = null,
            starterRules = listOf(
                StarterPenaltyRule(title = "Cursed", penaltyCentavos = 2_000L),
                StarterPenaltyRule(title = "Late sleep", penaltyCentavos = 5_000L),
            ),
        )
        repo.logSlip(
            challengeId = chId,
            ruleId = null,
            ruleTitle = "Cursed",
            amountCentavos = 2_000L,
            note = "Traffic",
            offenderIsMine = true,
            proofFileName = "p1.webp",
            proofSha256 = "a".repeat(64),
            depositNow = false,
        )

        val json = PitakaBackupManager(sourceDb).exportJson(exportedAtMillis = 1_700_000_000_000L)
        PitakaBackupManager(restoredDb).restoreFromJson(json)

        val restoredRepo = ChallengeRepository(restoredDb, TransactionRepository(restoredDb))
        val detail = restoredRepo.observeChallengeDetail(chId).first()!!
        assertEquals("Bad-for-Good Jar", detail.jar.title)
        assertEquals(2, detail.rules.size)
        assertEquals(1, detail.slips.size)
        assertEquals(2_000L, detail.summary.myPendingCentavos)
    }
}
