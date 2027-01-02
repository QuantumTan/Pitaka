package com.pitaka.app.data.sync

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.auth.AuthDataSource
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.reminders.ChallengeActivityAlert
import com.pitaka.app.data.repository.AuthRepository
import com.pitaka.app.data.repository.ChallengeRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.AuthUser
import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.ChallengeProofSyncState
import com.pitaka.app.domain.model.ChallengeSyncState
import com.pitaka.app.domain.model.WalletKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ChallengeSyncManagerTest {

    private lateinit var creatorDb: PitakaDatabase
    private lateinit var partnerDb: PitakaDatabase
    private lateinit var sharedRemote: FakeChallengeRemoteDataSource
    private lateinit var creatorConnectivity: MutableConnectivityMonitor
    private lateinit var partnerConnectivity: MutableConnectivityMonitor

    private val creatorProofs = mutableMapOf<String, String>()
    private val partnerProofs = mutableMapOf<String, String>()

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        creatorDb = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        partnerDb = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        val starterWallets = listOf(
            WalletEntity("w_cash", "Cash", WalletKind.CASH, 50_000L, false, 0),
            WalletEntity("w_save", "Alkansya", WalletKind.SAVINGS, 10_000L, false, 1),
        )
        creatorDb.walletDao().insertAll(starterWallets)
        partnerDb.walletDao().insertAll(starterWallets)

        sharedRemote = FakeChallengeRemoteDataSource()
        creatorConnectivity = MutableConnectivityMonitor(initialOnline = false)
        partnerConnectivity = MutableConnectivityMonitor(initialOnline = true)
    }

    @After
    fun tearDown() {
        creatorDb.close()
        partnerDb.close()
    }

    @Test
    fun offlineLog_thenSync_thenPartnerJoinsReceivesProofAndSettlesCallOut() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PitakaPreferences(context)
        val settingsRepo = SettingsRepository(prefs)

        val creatorAuth = AuthRepository(
            dataSource = StaticAuthDataSource(AuthUser("uid_creator", "c@example.com", "Creator")),
            settingsRepository = settingsRepo,
        )
        val partnerAuth = AuthRepository(
            dataSource = StaticAuthDataSource(AuthUser("uid_partner", "p@example.com", "Bestie")),
            settingsRepository = settingsRepo,
        )

        val creatorRepo = ChallengeRepository(creatorDb, TransactionRepository(creatorDb))
        val partnerRepo = ChallengeRepository(partnerDb, TransactionRepository(partnerDb))

        val fakeBytes = "webp-proof-payload".toByteArray()
        val fakeB64 = Base64.getEncoder().encodeToString(fakeBytes)
        val fakeSha = com.pitaka.app.data.media.ChallengeProofStorageManager.sha256Hex(fakeBytes)

        val creatorSync = ChallengeSyncManager(
            database = creatorDb,
            authRepository = creatorAuth,
            remoteDataSource = sharedRemote,
            connectivityMonitor = creatorConnectivity,
            encodeProofBase64 = { creatorProofs[it] },
            saveDownloadedProof = { slipId, b64, _ ->
                creatorProofs["$slipId.webp"] = b64
                "$slipId.webp"
            },
            hasLocalProofFile = { it != null && creatorProofs.containsKey(it) },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )
        val partnerSync = ChallengeSyncManager(
            database = partnerDb,
            authRepository = partnerAuth,
            remoteDataSource = sharedRemote,
            connectivityMonitor = partnerConnectivity,
            encodeProofBase64 = { partnerProofs[it] },
            saveDownloadedProof = { slipId, b64, sha ->
                if (sha == fakeSha) {
                    partnerProofs["$slipId.webp"] = b64
                    "$slipId.webp"
                } else null
            },
            hasLocalProofFile = { it != null && partnerProofs.containsKey(it) },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )

        // 1. Creator creates shared challenge and logs a call-out while OFFLINE
        val challengeId = creatorRepo.createChallenge(
            title = "Bad-for-Good Jar",
            purposeNote = "Charity",
            targetCentavos = 50_000L,
            selfDisplayName = "Creator",
            partnerDisplayName = "Bestie",
            linkedSavingsWalletId = "w_save",
            linkedSavingsGoalId = null,
            shareOnline = true,
            creatorUid = "uid_creator",
        )
        creatorProofs["proof_1.webp"] = fakeB64
        val slipRes = creatorRepo.logSlip(
            challengeId = challengeId,
            ruleId = null,
            ruleTitle = "Milk tea",
            amountCentavos = 10_000L,
            note = "Caught red handed",
            offenderIsMine = false,
            proofFileName = "proof_1.webp",
            proofSha256 = fakeSha,
            depositNow = false,
        )

        // Still offline -> sync returns false and keeps slip queued
        assertEquals(false, creatorSync.syncAllNow())
        assertEquals(ChallengeSyncState.PENDING_UPLOAD, creatorDb.challengeDao().getSlipById(slipRes.slipId)!!.syncState)

        // 2. Creator comes online -> sync pushes challenge, rules, proof photo, and slip
        creatorConnectivity.setOnline(true)
        assertTrue(creatorSync.syncAllNow())
        val inviteCode = creatorDb.challengeDao().getChallengeById(challengeId)!!.inviteCode!!
        assertEquals(ChallengeSyncState.SYNCED, creatorDb.challengeDao().getSlipById(slipRes.slipId)!!.syncState)
        assertNotNull(sharedRemote.downloadProof(challengeId, slipRes.slipId))

        // 3. Partner joins using invite code -> receives slip + downloads WebP proof
        val joinedId = partnerSync.joinChallengeByCode(inviteCode, "Bestie")
        assertEquals(challengeId, joinedId)

        val partnerDetail = partnerRepo.observeChallengeDetail(challengeId).first()!!
        assertEquals(1, partnerDetail.slips.size)
        assertEquals(10_000L, partnerDetail.summary.myPendingCentavos)
        assertEquals(ChallengeProofSyncState.SYNCED, partnerDetail.slips.first().proofSyncState)
        assertTrue(partnerProofs.containsKey("${slipRes.slipId}.webp"))

        // 4. Partner settles their call-out slip into Alkansya and syncs up
        partnerRepo.settlePendingSlips(
            challengeId = challengeId,
            slipIds = listOf(slipRes.slipId),
            fromWalletId = "w_cash",
            toSavingsWalletId = "w_save",
            targetGoalId = null,
        )
        assertTrue(partnerSync.syncAllNow())

        // 5. Creator syncs -> sees slip flipped to DEPOSITED and partner joined
        assertTrue(creatorSync.syncAllNow())
        val updatedCreatorDetail = creatorRepo.observeChallengeDetail(challengeId).first()!!
        assertTrue(updatedCreatorDetail.jar.hasJoinedPartner)
        assertEquals(10_000L, updatedCreatorDetail.summary.partnerDepositedCentavos)
        assertEquals(0L, updatedCreatorDetail.summary.partnerPendingCentavos)
        assertEquals(ChallengeDepositStatus.DEPOSITED, updatedCreatorDetail.slips.first().depositStatus)
    }

    @Test
    fun forceNetworkAttempt_publishesInviteCodeEvenWhenCachedConnectivityIsFalse() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepo = SettingsRepository(PitakaPreferences(context))
        val creatorAuth = AuthRepository(
            dataSource = StaticAuthDataSource(AuthUser("uid_creator", "c@example.com", "Creator")),
            settingsRepository = settingsRepo,
        )
        val creatorRepo = ChallengeRepository(creatorDb, TransactionRepository(creatorDb))
        val creatorSync = ChallengeSyncManager(
            database = creatorDb,
            authRepository = creatorAuth,
            remoteDataSource = sharedRemote,
            connectivityMonitor = creatorConnectivity, // starts false (stale offline flag)
            encodeProofBase64 = { creatorProofs[it] },
            saveDownloadedProof = { slipId, b64, _ ->
                creatorProofs["$slipId.webp"] = b64
                "$slipId.webp"
            },
            hasLocalProofFile = { it != null && creatorProofs.containsKey(it) },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )

        val challengeId = creatorRepo.createChallenge(
            title = "Study Accountability",
            purposeNote = "Coffee",
            targetCentavos = null,
            selfDisplayName = "Creator",
            partnerDisplayName = "Bestie",
            linkedSavingsWalletId = "w_save",
            linkedSavingsGoalId = null,
            shareOnline = true,
            creatorUid = "uid_creator",
        )

        // Explicit user action with forceNetworkAttempt = true bypasses stale offline flag and publishes code
        assertTrue(creatorSync.syncAllNow(forceNetworkAttempt = true))
        val stored = creatorDb.challengeDao().getChallengeById(challengeId)!!
        assertEquals(ChallengeSyncState.SYNCED, stored.syncState)
        assertNotNull(stored.inviteCode)
    }

    @Test
    fun partnerActivityAlerts_fireOnPartnerJoinCallOutSlipAndDeposit_andNeverSelfNotifyOrSpamInitialJoin() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepo = SettingsRepository(PitakaPreferences(context))
        val creatorAuth = AuthRepository(
            dataSource = StaticAuthDataSource(AuthUser("uid_creator", "c@example.com", "Jonard")),
            settingsRepository = settingsRepo,
        )
        val partnerAuth = AuthRepository(
            dataSource = StaticAuthDataSource(AuthUser("uid_partner", "p@example.com", "Melchor")),
            settingsRepository = settingsRepo,
        )
        val creatorRepo = ChallengeRepository(creatorDb, TransactionRepository(creatorDb))
        val partnerRepo = ChallengeRepository(partnerDb, TransactionRepository(partnerDb))
        val creatorAlerts = mutableListOf<ChallengeActivityAlert>()
        val partnerAlerts = mutableListOf<ChallengeActivityAlert>()

        val fakeBytes = "webp-proof-payload".toByteArray()
        val fakeB64 = Base64.getEncoder().encodeToString(fakeBytes)
        val fakeSha = com.pitaka.app.data.media.ChallengeProofStorageManager.sha256Hex(fakeBytes)

        creatorConnectivity.setOnline(true)
        val creatorSync = ChallengeSyncManager(
            database = creatorDb,
            authRepository = creatorAuth,
            remoteDataSource = sharedRemote,
            connectivityMonitor = creatorConnectivity,
            encodeProofBase64 = { creatorProofs[it] },
            saveDownloadedProof = { slipId, b64, _ ->
                creatorProofs["$slipId.webp"] = b64
                "$slipId.webp"
            },
            hasLocalProofFile = { it != null && creatorProofs.containsKey(it) },
            onPartnerActivity = { creatorAlerts.add(it) },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )
        val partnerSync = ChallengeSyncManager(
            database = partnerDb,
            authRepository = partnerAuth,
            remoteDataSource = sharedRemote,
            connectivityMonitor = partnerConnectivity,
            encodeProofBase64 = { partnerProofs[it] },
            saveDownloadedProof = { slipId, b64, _ ->
                partnerProofs["$slipId.webp"] = b64
                "$slipId.webp"
            },
            hasLocalProofFile = { it != null && partnerProofs.containsKey(it) },
            onPartnerActivity = { partnerAlerts.add(it) },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )

        // 1. Creator creates shared jar and logs an initial slip -> zero self-alerts
        val challengeId = creatorRepo.createChallenge(
            title = "Melchor and Jonathan",
            purposeNote = "Savings",
            targetCentavos = 200_000L,
            selfDisplayName = "Jonard",
            partnerDisplayName = "Melchor",
            linkedSavingsWalletId = "w_save",
            linkedSavingsGoalId = null,
            shareOnline = true,
            creatorUid = "uid_creator",
        )
        creatorProofs["c1.webp"] = fakeB64
        creatorRepo.logSlip(
            challengeId = challengeId,
            ruleId = null,
            ruleTitle = "Initial slip",
            amountCentavos = 500L,
            note = "History",
            offenderIsMine = true,
            proofFileName = "c1.webp",
            proofSha256 = fakeSha,
            depositNow = false,
        )
        assertTrue(creatorSync.syncAllNow())
        assertTrue("Creator must not self-notify", creatorAlerts.isEmpty())

        // 2. Partner joins -> zero historical spam alerts on initial join
        val inviteCode = creatorDb.challengeDao().getChallengeById(challengeId)!!.inviteCode!!
        partnerSync.joinChallengeByCode(inviteCode, "Melchor")
        assertTrue("Partner must not get historical slip alerts on initial join", partnerAlerts.isEmpty())

        // 3. Creator syncs -> receives PartnerJoined once (and syncing again produces no duplicate)
        assertTrue(creatorSync.syncAllNow())
        assertEquals(1, creatorAlerts.size)
        assertTrue(creatorAlerts.single() is ChallengeActivityAlert.PartnerJoined)
        creatorAlerts.clear()
        assertTrue(creatorSync.syncAllNow())
        assertTrue("Second sync with no changes must not re-fire PartnerJoined", creatorAlerts.isEmpty())

        // 4. Partner calls out creator -> creator gets PartnerCalledYouOut
        partnerProofs["p1.webp"] = fakeB64
        partnerRepo.logSlip(
            challengeId = challengeId,
            ruleId = null,
            ruleTitle = "Bad Words",
            amountCentavos = 500L,
            note = "Caught on call",
            offenderIsMine = false,
            proofFileName = "p1.webp",
            proofSha256 = fakeSha,
            depositNow = false,
        )
        assertTrue(partnerSync.syncAllNow())
        assertTrue("Partner must not self-notify on call-out", partnerAlerts.isEmpty())
        assertTrue(creatorSync.syncAllNow())
        assertEquals(1, creatorAlerts.size)
        assertTrue(creatorAlerts.single() is ChallengeActivityAlert.PartnerCalledYouOut)
        creatorAlerts.clear()

        // 5. Partner logs own pending slip -> creator gets PartnerLoggedSlip(isDeposited = false)
        partnerProofs["p2.webp"] = fakeB64
        val partnerOwnSlip = partnerRepo.logSlip(
            challengeId = challengeId,
            ruleId = null,
            ruleTitle = "Late sleep",
            amountCentavos = 2_500L,
            note = "2 AM",
            offenderIsMine = true,
            proofFileName = "p2.webp",
            proofSha256 = fakeSha,
            depositNow = false,
        )
        assertTrue(partnerSync.syncAllNow())
        assertTrue(creatorSync.syncAllNow())
        assertEquals(1, creatorAlerts.size)
        val loggedAlert = creatorAlerts.single() as ChallengeActivityAlert.PartnerLoggedSlip
        assertEquals(false, loggedAlert.isDeposited)
        creatorAlerts.clear()

        // 6. Partner settles own pending slip -> creator gets PartnerDepositedSlip
        partnerRepo.settlePendingSlips(
            challengeId = challengeId,
            slipIds = listOf(partnerOwnSlip.slipId),
            fromWalletId = "w_cash",
            toSavingsWalletId = "w_save",
            targetGoalId = null,
        )
        assertTrue(partnerSync.syncAllNow())
        assertTrue(creatorSync.syncAllNow())
        assertEquals(1, creatorAlerts.size)
        assertTrue(creatorAlerts.single() is ChallengeActivityAlert.PartnerDepositedSlip)
        assertTrue("Partner never self-notified across entire flow", partnerAlerts.isEmpty())
    }

    private class MutableConnectivityMonitor(initialOnline: Boolean) : ConnectivityMonitor {
        private val flow = MutableStateFlow(initialOnline)
        override val isOnline: StateFlow<Boolean> = flow
        override fun refresh(): Boolean = flow.value
        fun setOnline(online: Boolean) { flow.value = online }
    }

    private class StaticAuthDataSource(user: AuthUser) : AuthDataSource {
        override val isAvailable: Boolean = true
        override val currentUser: StateFlow<AuthUser?> = MutableStateFlow(user)
        override suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> =
            Result.failure(UnsupportedOperationException("unused"))
        override suspend fun signUpWithEmail(email: String, password: String, displayName: String?): Result<AuthUser> =
            Result.failure(UnsupportedOperationException("unused"))
        override suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUser> =
            Result.failure(UnsupportedOperationException("unused"))
        override suspend fun sendPasswordResetEmail(email: String): Result<Unit> = Result.success(Unit)
        override suspend fun signOut(): Result<Unit> = Result.success(Unit)
    }

    private class FakeChallengeRemoteDataSource : ChallengeRemoteDataSource {
        override val isAvailable: Boolean = true
        private val challenges = mutableMapOf<String, RemoteChallengeDoc>()
        private val invites = mutableMapOf<String, String>()
        private val rules = mutableMapOf<String, MutableMap<String, RemoteChallengeRuleDoc>>()
        private val slips = mutableMapOf<String, MutableMap<String, RemoteChallengeSlipDoc>>()
        private val proofs = mutableMapOf<String, MutableMap<String, RemoteChallengeProofDoc>>()

        override suspend fun upsertChallenge(doc: RemoteChallengeDoc, actingUid: String): RemoteChallengeDoc {
            val existing = challenges[doc.id]
            val stored = if (existing == null) {
                invites[doc.inviteCode] = doc.id
                doc.copy(creatorUid = actingUid, memberUids = listOf(actingUid))
            } else {
                existing.copy(
                    title = doc.title,
                    purposeNote = doc.purposeNote,
                    targetCentavos = doc.targetCentavos,
                    updatedAtMillis = maxOf(existing.updatedAtMillis, doc.updatedAtMillis),
                )
            }
            challenges[doc.id] = stored
            return stored
        }

        override suspend fun joinChallengeByCode(
            inviteCode: String,
            joiningUid: String,
            joiningDisplayName: String,
            nowMillis: Long,
        ): JoinedChallengeBundle {
            val id = invites[inviteCode] ?: throw ChallengeRemoteException("Not found", isRetryable = false)
            val existing = challenges[id]!!
            val updated = existing.copy(
                partnerUid = joiningUid,
                partnerName = joiningDisplayName,
                memberUids = listOf(existing.creatorUid, joiningUid),
                updatedAtMillis = nowMillis,
            )
            challenges[id] = updated
            return JoinedChallengeBundle(
                challenge = updated,
                rules = rules[id]?.values?.toList().orEmpty(),
                slips = slips[id]?.values?.toList().orEmpty(),
            )
        }

        override suspend fun fetchChallengesForUser(uid: String): List<JoinedChallengeBundle> {
            return challenges.values
                .filter { uid in it.memberUids }
                .map { ch ->
                    JoinedChallengeBundle(
                        challenge = ch,
                        rules = rules[ch.id]?.values?.toList().orEmpty(),
                        slips = slips[ch.id]?.values?.toList().orEmpty(),
                    )
                }
        }

        override suspend fun pushRule(challengeId: String, rule: RemoteChallengeRuleDoc) {
            rules.getOrPut(challengeId) { mutableMapOf() }[rule.id] = rule
        }

        override suspend fun pushSlip(challengeId: String, slip: RemoteChallengeSlipDoc) {
            slips.getOrPut(challengeId) { mutableMapOf() }[slip.id] = slip
        }

        override suspend fun uploadProof(challengeId: String, proof: RemoteChallengeProofDoc) {
            proofs.getOrPut(challengeId) { mutableMapOf() }[proof.slipId] = proof
        }

        override suspend fun downloadProof(challengeId: String, slipId: String): RemoteChallengeProofDoc? =
            proofs[challengeId]?.get(slipId)

        override fun observeChallenge(challengeId: String): Flow<RemoteChallengeDoc?> = emptyFlow()
        override fun observeRules(challengeId: String): Flow<List<RemoteChallengeRuleDoc>> = emptyFlow()
        override fun observeSlips(challengeId: String): Flow<List<RemoteChallengeSlipDoc>> = emptyFlow()
    }
}
