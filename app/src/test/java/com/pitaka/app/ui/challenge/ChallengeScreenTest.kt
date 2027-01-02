package com.pitaka.app.ui.challenge

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.window.DialogProperties
import com.pitaka.app.data.media.ChallengeProofStorageManager
import com.pitaka.app.data.sync.ChallengeSyncStateSummary
import com.pitaka.app.data.sync.ChallengeSyncStatus
import com.pitaka.app.domain.calculator.ChallengeCalculator
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.AuthUser
import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.ChallengeDetail
import com.pitaka.app.domain.model.ChallengeFilter
import com.pitaka.app.domain.model.ChallengeJar
import com.pitaka.app.domain.model.ChallengeProofSyncState
import com.pitaka.app.domain.model.ChallengeRule
import com.pitaka.app.domain.model.ChallengeSlip
import com.pitaka.app.domain.model.ChallengeSyncState
import com.pitaka.app.domain.model.SavingsWalletBreakdown
import com.pitaka.app.domain.model.StarterPenaltyRule
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ChallengeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleState(): ChallengeUiState {
        val jar = ChallengeJar(
            id = "ch1",
            title = "Bad-for-Good Jar",
            purposeNote = "Shelter Fund",
            targetCentavos = 100_000L,
            selfDisplayName = "You",
            partnerDisplayName = "Alex",
            localUserIsCreator = true,
            creatorUid = "u1",
            partnerUid = "u2",
            inviteCode = "A7K2P9",
            isShared = true,
            linkedSavingsWalletId = "w_save",
            linkedSavingsGoalId = null,
            syncState = ChallengeSyncState.SYNCED,
            createdAtMillis = 1_700_000_000_000L,
            updatedAtMillis = 1_700_000_000_000L,
        )
        val rules = listOf(
            ChallengeRule("r1", "ch1", "Cursed", 2_000L, 0, false, 1L),
            ChallengeRule("r2", "ch1", "Slept past 1 AM", 5_000L, 1, false, 1L),
        )
        val slips = listOf(
            ChallengeSlip(
                id = "s1",
                challengeId = "ch1",
                ruleId = "r2",
                ruleTitle = "Slept past 1 AM",
                amountCentavos = 5_000L,
                note = "Caught scrolling at 1:42 AM",
                offenderIsCreator = true,
                loggedByCreator = true,
                depositStatus = ChallengeDepositStatus.PENDING,
                depositedAtMillis = null,
                linkedTransferGroupId = null,
                proofFileName = null,
                proofSha256 = "a".repeat(64),
                proofSyncState = ChallengeProofSyncState.SYNCED,
                syncState = ChallengeSyncState.SYNCED,
                occurredAtMillis = 1_700_000_100_000L,
                updatedAtMillis = 1_700_000_100_000L,
            ),
        )
        val cashWallet = Wallet("w_cash", "Cash", WalletKind.CASH, 50_000L)
        val saveWallet = Wallet("w_save", "Alkansya", WalletKind.SAVINGS, 10_000L)
        return ChallengeUiState(
            challenges = listOf(ChallengeCalculator.computeProgress(jar, slips)),
            selectedChallengeId = jar.id,
            activeDetail = ChallengeDetail(
                summary = ChallengeCalculator.computeProgress(jar, slips),
                rules = rules,
                slips = slips,
            ),
            allWallets = listOf(
                WalletWithBalance(cashWallet, 50_000L),
                WalletWithBalance(saveWallet, 10_000L),
            ),
            savingsBreakdowns = listOf(
                SavingsWalletBreakdown(saveWallet, 10_000L, emptyList()),
            ),
            defaultEverydayWalletId = "w_cash",
            isLoading = false,
        )
    }

    @Test
    fun option3Screen_rendersScoreboardPendingStripAndPenaltyPad_andEnforcesProofAndNote() {
        var loggedNote: String? = null
        var loggedProofSha: String? = null

        composeRule.setContent {
            CompositionLocalProvider(
                LocalChallengeDialogProperties provides DialogProperties(usePlatformDefaultWidth = false),
                LocalChallengeTestProofPicker provides { ctx ->
                    val bmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).apply {
                        eraseColor(Color.BLUE)
                    }
                    val imported = ChallengeProofStorageManager.importFromBitmap(ctx, bmp, "ui_test_proof")
                    bmp.recycle()
                    imported
                },
            ) {
                PitakaTheme(darkTheme = false) {
                    ChallengeScreen(
                        state = sampleState(),
                        onBack = {},
                        onOpenAuth = {},
                        onSelectChallenge = {},
                        onSelectFilter = {},
                        onSyncNow = {},
                        onRetryProofDownload = { _, _ -> },
                        onCreateChallenge = { _, _, _, _, _, _, _, _, _ -> Result.success("ch") },
                        onJoinChallengeByCode = { _, _ -> Result.success("ch") },
                        onEnableSharing = { Result.success("A7K2P9") },
                        onLogSlip = { _, _, _, _, note, _, _, proofSha, _, _, _, _, _ ->
                            loggedNote = note
                            loggedProofSha = proofSha
                            Result.success(Unit)
                        },
                        onSettlePendingSlips = { _, _, _, _, _, _ -> Result.success(Unit) },
                        onDeleteSlip = { _, _ -> Result.success(Unit) },
                        onUpsertRule = { _, _, _, _ -> Result.success(Unit) },
                        onDeleteRule = { _, _ -> Result.success(Unit) },
                        onUpdateChallengeSettings = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onArchiveChallenge = { Result.success(Unit) },
                        onNotify = {},
                    )
                }
            }
        }

        // Verify Option 3 layout regions + responsive action row
        composeRule.onNodeWithText("Bad-for-Good Jar").assertIsDisplayed()
        composeRule.onNodeWithText("Shelter Fund").assertIsDisplayed()
        composeRule.onNodeWithText("Code: A7K2P9").assertIsDisplayed()
        composeRule.onNodeWithText("Log my slip").assertIsDisplayed()
        composeRule.onNodeWithText("Call out Alex").assertIsDisplayed()
        composeRule.onNodeWithText("Pending deposit to Alkansya").assertIsDisplayed()
        composeRule.onNodeWithText("Cursed").assertIsDisplayed()

        // Tap invite code opens dedicated InviteCodeDialog
        composeRule.onNodeWithText("Code: A7K2P9").performClick()
        composeRule.onNodeWithText("Invite your best friend").assertIsDisplayed()
        composeRule.onNodeWithText("A 7 K 2 P 9").assertIsDisplayed()
        composeRule.onNodeWithText("Done").performClick()

        // Tap 1-tap rule tile -> opens LogSlipSheet prefilled
        composeRule.onNodeWithText("Cursed").performClick()
        composeRule.onNodeWithText("Proof photo and note are required").assertIsDisplayed()

        // Attempt to save without proof -> blocked with error
        composeRule.onNodeWithText("Save & Deposit to Jar").performScrollTo().performClick()
        composeRule.onNodeWithText("Attach a proof photo (Take photo or Gallery) before saving.")
            .performScrollTo()
            .assertIsDisplayed()

        // Attach proof photo via test hook, still missing note -> blocked
        composeRule.onNodeWithText("Take photo").performScrollTo().performClick()
        composeRule.waitUntil(5_000L) {
            runCatching {
                composeRule.onNodeWithText("Attached").assertExists()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithText("Save & Deposit to Jar").performScrollTo().performClick()
        composeRule.onNodeWithText("Add a note explaining what happened.")
            .performScrollTo()
            .assertIsDisplayed()

        // Enter note -> saves cleanly
        composeRule.onNodeWithText("Note / confession (required)")
            .performScrollTo()
            .performTextInput("Stubbed my toe")
        composeRule.onNodeWithText("Save & Deposit to Jar").performScrollTo().performClick()
        composeRule.waitUntil(5_000L) { loggedNote != null }

        assertEquals("Stubbed my toe", loggedNote)
        assertTrue((loggedProofSha?.length ?: 0) == 64)
    }

    @Test
    fun emptyState_displaysCreateAndJoinActionsInDarkMode() {
        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                ChallengeScreen(
                    state = ChallengeUiState(isLoading = false),
                    onBack = {},
                    onOpenAuth = {},
                    onSelectChallenge = {},
                    onSelectFilter = {},
                    onSyncNow = {},
                    onRetryProofDownload = { _, _ -> },
                    onCreateChallenge = { _, _, _, _, _, _, _, _, _ -> Result.success("ch") },
                    onJoinChallengeByCode = { _, _ -> Result.success("ch") },
                    onEnableSharing = { Result.success("A7K2P9") },
                    onLogSlip = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onSettlePendingSlips = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteSlip = { _, _ -> Result.success(Unit) },
                    onUpsertRule = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteRule = { _, _ -> Result.success(Unit) },
                    onUpdateChallengeSettings = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onArchiveChallenge = { Result.success(Unit) },
                    onNotify = {},
                )
            }
        }

        composeRule.onNodeWithText("Turn bad habits into savings").assertIsDisplayed()
        composeRule.onNodeWithText("Create Challenge Jar").assertIsDisplayed()
        composeRule.onNodeWithText("Join with Invite Code").assertIsDisplayed()
    }

    @Test
    fun createSheet_hasNoForcedDefaults_andSubmitsOnlyUserEnteredRules() {
        var createdTitle: String? = null
        var createdRules: List<StarterPenaltyRule>? = null

        composeRule.setContent {
            CompositionLocalProvider(
                LocalChallengeDialogProperties provides DialogProperties(usePlatformDefaultWidth = false),
            ) {
                PitakaTheme(darkTheme = false) {
                    ChallengeScreen(
                        state = ChallengeUiState(
                            isLoading = false,
                            authSessionState = AuthSessionState.SignedIn(AuthUser("u1", "a@b.com", "")),
                        ),
                        onBack = {},
                        onOpenAuth = {},
                        onSelectChallenge = {},
                        onSelectFilter = {},
                        onSyncNow = {},
                        onRetryProofDownload = { _, _ -> },
                        onCreateChallenge = { title, _, _, _, _, _, _, rules, _ ->
                            createdTitle = title
                            createdRules = rules
                            Result.success("ch_new")
                        },
                        onJoinChallengeByCode = { _, _ -> Result.success("ch") },
                        onEnableSharing = { Result.success("A7K2P9") },
                        onLogSlip = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onSettlePendingSlips = { _, _, _, _, _, _ -> Result.success(Unit) },
                        onDeleteSlip = { _, _ -> Result.success(Unit) },
                        onUpsertRule = { _, _, _, _ -> Result.success(Unit) },
                        onDeleteRule = { _, _ -> Result.success(Unit) },
                        onUpdateChallengeSettings = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                        onArchiveChallenge = { Result.success(Unit) },
                        onNotify = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Create Challenge Jar").performClick()

        // Trying to create immediately is blocked because fields start blank (no default values)
        composeRule.onNodeWithText("Create & Generate Code").performScrollTo().performClick()
        composeRule.onNodeWithText("Enter a challenge name.").performScrollTo().assertIsDisplayed()

        // Fill user-defined values + one custom rule
        composeRule.onNodeWithText("Challenge name").performScrollTo().performTextInput("No Junk Food")
        composeRule.onNodeWithText("Your name").performScrollTo().performTextInput("Sam")
        composeRule.onNodeWithText("Best friend").performScrollTo().performTextInput("Kai")
        composeRule.onNodeWithText("Rule").performScrollTo().performTextInput("Bought soda")
        composeRule.onNodeWithText("Amount (₱)").performScrollTo().performTextInput("35")
        composeRule.onNodeWithText("Add rule to jar").performScrollTo().performClick()
        composeRule.onNodeWithText("Create & Generate Code").performScrollTo().performClick()
        composeRule.waitUntil(5_000L) { createdTitle != null }

        assertEquals("No Junk Food", createdTitle)
        assertEquals(1, createdRules?.size)
        assertEquals("Bought soda", createdRules?.first()?.title)
        assertEquals(3_500L, createdRules?.first()?.penaltyCentavos)
    }

    @Test
    fun syncErrorBanner_isVisibleAndTriggersRetry() {
        var retried = false
        val errorState = sampleState().copy(
            authSessionState = AuthSessionState.SignedIn(AuthUser("u1", "a@b.com", "You")),
            syncStatus = ChallengeSyncStatus(
                state = ChallengeSyncStateSummary.ERROR,
                lastErrorMessage = "Could not reach Pitaka cloud right now.",
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                ChallengeScreen(
                    state = errorState,
                    onBack = {},
                    onOpenAuth = {},
                    onSelectChallenge = {},
                    onSelectFilter = {},
                    onSyncNow = { retried = true },
                    onRetryProofDownload = { _, _ -> },
                    onCreateChallenge = { _, _, _, _, _, _, _, _, _ -> Result.success("ch") },
                    onJoinChallengeByCode = { _, _ -> Result.success("ch") },
                    onEnableSharing = { Result.success("A7K2P9") },
                    onLogSlip = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onSettlePendingSlips = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteSlip = { _, _ -> Result.success(Unit) },
                    onUpsertRule = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteRule = { _, _ -> Result.success(Unit) },
                    onUpdateChallengeSettings = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onArchiveChallenge = { Result.success(Unit) },
                    onNotify = {},
                )
            }
        }

        composeRule.onNodeWithText("Could not reach Pitaka cloud right now.").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        assertTrue(retried)
    }

    @Test
    fun membersSheet_showsWhoJoinedRolesAndFiltersOnMemberTap() {
        var selectedFilter: ChallengeFilter? = null
        val base = sampleState()
        val updatedJar = base.activeDetail!!.jar.copy(
            selfDisplayName = "Jonard",
            partnerDisplayName = "Melchor Dimco",
        )
        val detail = base.activeDetail!!.copy(
            summary = ChallengeCalculator.computeProgress(updatedJar, base.activeDetail!!.slips),
        )
        val state = base.copy(
            challenges = listOf(detail.summary),
            activeDetail = detail,
            authSessionState = AuthSessionState.SignedIn(AuthUser("u1", "j@example.com", "Jonard")),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                ChallengeScreen(
                    state = state,
                    onBack = {},
                    onOpenAuth = {},
                    onSelectChallenge = {},
                    onSelectFilter = { selectedFilter = it },
                    onSyncNow = {},
                    onRetryProofDownload = { _, _ -> },
                    onCreateChallenge = { _, _, _, _, _, _, _, _, _ -> Result.success("ch") },
                    onJoinChallengeByCode = { _, _ -> Result.success("ch") },
                    onEnableSharing = { Result.success("A7K2P9") },
                    onLogSlip = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onSettlePendingSlips = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteSlip = { _, _ -> Result.success(Unit) },
                    onUpsertRule = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteRule = { _, _ -> Result.success(Unit) },
                    onUpdateChallengeSettings = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onArchiveChallenge = { Result.success(Unit) },
                    onNotify = {},
                )
            }
        }

        // Compact single-line Call out uses first name for balanced equal-height buttons
        composeRule.onNodeWithText("Call out Melchor").assertIsDisplayed()
        composeRule.onNodeWithText("2 of 2 joined").assertIsDisplayed()

        // Open Members sheet from Hero roster bar
        composeRule.onNodeWithText("2 of 2 joined").performClick()
        composeRule.onNodeWithText("Challenge members").assertIsDisplayed()
        composeRule.onNodeWithText("Jonard (You)").assertIsDisplayed()
        composeRule.onAllNodesWithText("Melchor Dimco").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("2 of 2 members joined and syncing live").assertIsDisplayed()

        // Tap partner row filters timeline to PARTNER
        composeRule.onNodeWithText("Invited friend, 0 slips").performClick()
        assertEquals(ChallengeFilter.PARTNER, selectedFilter)
    }

    @Test
    fun membersSheet_showsInvitePendingWhenPartnerHasNotJoinedYet() {
        val base = sampleState()
        val waitingJar = base.activeDetail!!.jar.copy(
            partnerUid = null,
            selfDisplayName = "Jonard",
            partnerDisplayName = "Melchor Dimco",
        )
        val detail = base.activeDetail!!.copy(
            summary = ChallengeCalculator.computeProgress(waitingJar, emptyList()),
            slips = emptyList(),
        )
        val state = base.copy(
            challenges = listOf(detail.summary),
            activeDetail = detail,
            authSessionState = AuthSessionState.SignedIn(AuthUser("u1", "j@example.com", "Jonard")),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                ChallengeScreen(
                    state = state,
                    onBack = {},
                    onOpenAuth = {},
                    onSelectChallenge = {},
                    onSelectFilter = {},
                    onSyncNow = {},
                    onRetryProofDownload = { _, _ -> },
                    onCreateChallenge = { _, _, _, _, _, _, _, _, _ -> Result.success("ch") },
                    onJoinChallengeByCode = { _, _ -> Result.success("ch") },
                    onEnableSharing = { Result.success("A7K2P9") },
                    onLogSlip = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onSettlePendingSlips = { _, _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteSlip = { _, _ -> Result.success(Unit) },
                    onUpsertRule = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteRule = { _, _ -> Result.success(Unit) },
                    onUpdateChallengeSettings = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onArchiveChallenge = { Result.success(Unit) },
                    onNotify = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Challenge members").performClick()
        composeRule.onNodeWithText("Invite pending").assertIsDisplayed()
        composeRule.onNodeWithText("Share invite").assertIsDisplayed()
    }
}
