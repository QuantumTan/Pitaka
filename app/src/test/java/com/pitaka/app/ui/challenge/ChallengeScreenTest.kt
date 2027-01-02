package com.pitaka.app.ui.challenge

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.window.DialogProperties
import com.pitaka.app.data.media.ChallengeProofStorageManager
import com.pitaka.app.domain.calculator.ChallengeCalculator
import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.ChallengeDetail
import com.pitaka.app.domain.model.ChallengeJar
import com.pitaka.app.domain.model.ChallengeProofSyncState
import com.pitaka.app.domain.model.ChallengeRule
import com.pitaka.app.domain.model.ChallengeSlip
import com.pitaka.app.domain.model.ChallengeSyncState
import com.pitaka.app.domain.model.SavingsWalletBreakdown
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

        // Verify Option 3 layout regions
        composeRule.onNodeWithText("Bad-for-Good Jar").assertIsDisplayed()
        composeRule.onNodeWithText("Shelter Fund").assertIsDisplayed()
        composeRule.onNodeWithText("Code: A7K2P9").assertIsDisplayed()
        composeRule.onNodeWithText("Pending deposit to Alkansya").assertIsDisplayed()
        composeRule.onNodeWithText("Cursed").assertIsDisplayed()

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
}
