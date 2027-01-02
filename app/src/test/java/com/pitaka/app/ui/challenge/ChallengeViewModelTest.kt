package com.pitaka.app.ui.challenge

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.auth.NoOpAuthDataSource
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.AuthRepository
import com.pitaka.app.data.repository.ChallengeRepository
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.data.sync.ChallengeSyncManager
import com.pitaka.app.data.sync.NoOpChallengeRemoteDataSource
import com.pitaka.app.data.sync.StaticConnectivityMonitor
import com.pitaka.app.domain.calculator.ChallengeCalculator
import com.pitaka.app.domain.model.ChallengeFilter
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.ui.app.FeedbackEvent
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ChallengeViewModelTest {

    private lateinit var database: PitakaDatabase
    private lateinit var viewModel: ChallengeViewModel
    private lateinit var feedbackBus: UiFeedbackBus
    private val viewModelStore = ViewModelStore()

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        database.walletDao().insertAll(
            listOf(
                WalletEntity("w_cash", "Cash", WalletKind.CASH, 80_000L, false, 0),
                WalletEntity("w_save", "Alkansya", WalletKind.SAVINGS, 10_000L, false, 1),
            ),
        )
        val prefs = PitakaPreferences(context)
        val settingsRepo = SettingsRepository(prefs)
        val authRepo = AuthRepository(NoOpAuthDataSource(), settingsRepo)
        val txRepo = TransactionRepository(database)
        val challengeRepo = ChallengeRepository(database, txRepo)
        val syncManager = ChallengeSyncManager(
            context = context,
            database = database,
            authRepository = authRepo,
            remoteDataSource = NoOpChallengeRemoteDataSource(),
            connectivityMonitor = StaticConnectivityMonitor(initialOnline = true),
        )
        feedbackBus = UiFeedbackBus()
        viewModel = ChallengeViewModel(
            challengeRepository = challengeRepo,
            walletRepository = WalletRepository(database),
            savingsRepository = SavingsRepository(database),
            settingsRepository = settingsRepo,
            authRepository = authRepo,
            connectivityMonitor = StaticConnectivityMonitor(initialOnline = true),
            challengeSyncManager = syncManager,
            feedbackBus = feedbackBus,
        )
    }

    @After
    fun tearDown() {
        val scopeJob = viewModel.viewModelScope.coroutineContext[Job]
        viewModelStore.clear()
        scopeJob?.cancel()
        runBlocking { scopeJob?.join() }
        database.close()
    }

    @Test
    fun createLogSettleAndFilterFlow_updatesUiStateAndEmitsResiboSlip() = runTest {
        val events = mutableListOf<FeedbackEvent>()
        val collectJob = launch { feedbackBus.events.collect { events.add(it) } }

        val createRes = viewModel.createChallenge(
            title = "Bad-for-Good Jar",
            purposeNote = "Donation",
            targetCentavos = 50_000L,
            selfDisplayName = "Me",
            partnerDisplayName = "Alex",
            linkedSavingsWalletId = "w_save",
            linkedSavingsGoalId = null,
            starterRules = ChallengeCalculator.DEFAULT_STARTER_RULES,
            shareOnline = false,
        )
        assertTrue(createRes.isSuccess)
        val challengeId = createRes.getOrThrow()

        val logRes = viewModel.logSlip(
            challengeId = challengeId,
            ruleId = null,
            ruleTitle = "Cursed",
            amountCentavos = 2_000L,
            note = "Traffic jam",
            offenderIsMine = true,
            proofFileName = "p1.webp",
            proofSha256 = "a".repeat(64),
            depositNow = true,
            fromWalletId = "w_cash",
            toSavingsWalletId = "w_save",
            targetGoalId = null,
            usePhysicalCashJar = false,
        )
        assertTrue(logRes.isSuccess)

        val state = viewModel.uiState.first { !it.isLoading && it.activeDetail?.slips?.size == 1 }
        assertEquals(2_000L, state.activeDetail!!.summary.combinedDepositedCentavos)
        assertEquals(1, state.filteredSlips.size)

        viewModel.selectFilter(ChallengeFilter.PARTNER)
        val partnerState = viewModel.uiState.first { it.selectedFilter == ChallengeFilter.PARTNER }
        assertEquals(0, partnerState.filteredSlips.size)

        val slipFeedback = events.filterIsInstance<FeedbackEvent.ShowMessage>().lastOrNull { it.receiptSlip != null }
        assertNotNull(slipFeedback)
        assertEquals("Challenge deposit", slipFeedback!!.receiptSlip!!.title)
        collectJob.cancel()
    }
}
