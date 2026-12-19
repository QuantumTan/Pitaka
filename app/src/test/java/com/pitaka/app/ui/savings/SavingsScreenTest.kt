package com.pitaka.app.ui.savings

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.SavingsGoal
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.SavingsGoalProgress
import com.pitaka.app.domain.model.SavingsMonthPoint
import com.pitaka.app.domain.model.SavingsMonthlyFlow
import com.pitaka.app.domain.model.SavingsOverview
import com.pitaka.app.domain.model.SavingsWalletBreakdown
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class SavingsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val dec2026 = YearMonth.of(2026, 12)

    @Test
    fun savingsScreen_showsEmptyStateWhenNoSavingsWalletsExist() {
        var openedWallets = false
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SavingsScreen(
                    currentMonth = dec2026,
                    savingsOverview = SavingsOverview(),
                    everydayWallets = emptyList(),
                    contentPadding = PaddingValues(),
                    onOpenWallets = { openedWallets = true },
                    onCreateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteGoal = { _, _ -> Result.success(Unit) },
                    onAllocateWithinSavings = { _, _, _, _ -> Result.success(Unit) },
                    onTransferForSavings = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("No savings wallets yet").assertIsDisplayed()
        composeRule.onNodeWithText("Open Wallets").performClick()
        assertEquals(true, openedWallets)
    }

    @Test
    fun savingsScreen_displaysMultipleGoalsInOneWalletAndUnallocatedSavingsInDarkMode() {
        val mayaSavings = Wallet(
            id = "w_maya",
            name = "Maya Savings",
            kind = WalletKind.SAVINGS,
            openingBalanceCentavos = 1_000_000L,
        )
        val breakdown = SavingsWalletBreakdown(
            wallet = mayaSavings,
            walletBalanceCentavos = 1_000_000L,
            goals = listOf(
                SavingsGoalProgress(
                    goal = SavingsGoal("g1", "w_maya", "New Laptop", 2_000_000L, null),
                    allocatedCentavos = 400_000L,
                ),
                SavingsGoalProgress(
                    goal = SavingsGoal("g2", "w_maya", "Emergency Fund", null, null),
                    allocatedCentavos = 300_000L,
                ),
            ),
        )
        val overview = SavingsOverview(
            totalSavingsCentavos = 1_000_000L,
            totalAllocatedCentavos = 700_000L,
            totalUnallocatedCentavos = 300_000L,
            thisMonthFlow = SavingsMonthlyFlow(150_000L, 0L),
            growthHistory = listOf(SavingsMonthPoint(dec2026, 1_000_000L)),
            walletBreakdowns = listOf(breakdown),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                SavingsScreen(
                    currentMonth = dec2026,
                    savingsOverview = overview,
                    everydayWallets = emptyList(),
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onCreateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteGoal = { _, _ -> Result.success(Unit) },
                    onAllocateWithinSavings = { _, _, _, _ -> Result.success(Unit) },
                    onTransferForSavings = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Maya Savings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Unallocated").assertIsDisplayed()
        composeRule.onNodeWithText("New Laptop").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Emergency Fund").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("No target set").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Edit").assertDoesNotExist()
    }

    @Test
    fun allocateDialog_blocksExceedingUnallocatedWithClearError() {
        var saveCalled = false
        val wallet = Wallet(
            id = StarterIds.WALLET_SAVINGS_ID,
            name = "Maya Savings",
            kind = WalletKind.SAVINGS,
            openingBalanceCentavos = 1_000_000L,
        )
        val goal = SavingsGoalProgress(
            goal = SavingsGoal("g1", wallet.id, "New Laptop", 2_000_000L, null),
            allocatedCentavos = 700_000L,
        )
        val breakdown = SavingsWalletBreakdown(
            wallet = wallet,
            walletBalanceCentavos = 1_000_000L,
            goals = listOf(goal),
        )

        composeRule.setContent {
            PitakaTheme {
                AllocateWithinSavingsContent(
                    wallet = breakdown,
                    goal = goal,
                    onDismiss = {},
                    onSave = { _, _, _, _ ->
                        saveCalled = true
                        Result.success(Unit)
                    },
                )
            }
        }

        composeRule.onNodeWithText("Amount").performTextInput("3500")
        composeRule.onNodeWithText("Unallocated available: ₱3,000.00").assertIsDisplayed()
        composeRule.onNode(
            hasText("Set aside") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button),
        ).performClick()

        composeRule.onNodeWithText("Only ₱3,000.00 unallocated in Maya Savings.").performScrollTo().assertIsDisplayed()
        assertEquals(false, saveCalled)
    }

    @Test
    fun savingsScreen_showsUnallocatedAndCreateFirstGoalWhenWalletHasNoGoals() {
        val wallet = Wallet(
            id = StarterIds.WALLET_SAVINGS_ID,
            name = "Savings",
            kind = WalletKind.SAVINGS,
            openingBalanceCentavos = 500_000L,
        )
        val breakdown = SavingsWalletBreakdown(
            wallet = wallet,
            walletBalanceCentavos = 500_000L,
            goals = emptyList(),
        )
        val overview = SavingsOverview(
            totalSavingsCentavos = 500_000L,
            totalAllocatedCentavos = 0L,
            totalUnallocatedCentavos = 500_000L,
            thisMonthFlow = SavingsMonthlyFlow(0L, 0L),
            growthHistory = listOf(SavingsMonthPoint(dec2026, 500_000L)),
            walletBreakdowns = listOf(breakdown),
        )

        composeRule.setContent {
            PitakaTheme {
                SavingsScreen(
                    currentMonth = dec2026,
                    savingsOverview = overview,
                    everydayWallets = emptyList(),
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onCreateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteGoal = { _, _ -> Result.success(Unit) },
                    onAllocateWithinSavings = { _, _, _, _ -> Result.success(Unit) },
                    onTransferForSavings = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Unallocated").assertIsDisplayed()
        composeRule.onNodeWithText("No goals in Savings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Create first goal").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun alkansyaVessel_exposesFillSemanticsForTargetedAndOpenEndedGoals() {
        composeRule.setContent {
            PitakaTheme {
                Row {
                    AlkansyaVessel(fillFraction = 0.5f, hasTarget = true, isReached = false, reducedMotion = true)
                    AlkansyaVessel(fillFraction = 1f, hasTarget = true, isReached = true, reducedMotion = true)
                    AlkansyaVessel(fillFraction = 0.4f, hasTarget = false, isReached = false, reducedMotion = true)
                }
            }
        }

        composeRule.onNodeWithContentDescription("Alkansya 50% full").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Alkansya goal reached").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Open-ended alkansya with savings").assertIsDisplayed()
    }

    @Test
    fun savingsScreen_withdrawalOnlyMonthShowsNegativeFlowAndReachedGoalOmitsOverlappingPercent() {
        val wallet = Wallet(
            id = "w_sav",
            name = "Alkansya",
            kind = WalletKind.SAVINGS,
            openingBalanceCentavos = 500_000L,
        )
        val reachedGoal = SavingsGoalProgress(
            goal = SavingsGoal("g_done", "w_sav", "Phone Fund", 500_000L, null),
            allocatedCentavos = 500_000L,
        )
        val overview = SavingsOverview(
            totalSavingsCentavos = 500_000L,
            totalAllocatedCentavos = 500_000L,
            totalUnallocatedCentavos = 0L,
            thisMonthFlow = SavingsMonthlyFlow(addedCentavos = 0L, withdrawnCentavos = 100_000L),
            walletBreakdowns = listOf(
                SavingsWalletBreakdown(
                    wallet = wallet,
                    walletBalanceCentavos = 500_000L,
                    goals = listOf(reachedGoal),
                ),
            ),
        )

        composeRule.setContent {
            PitakaTheme {
                SavingsScreen(
                    currentMonth = dec2026,
                    savingsOverview = overview,
                    everydayWallets = emptyList(),
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onCreateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteGoal = { _, _ -> Result.success(Unit) },
                    onAllocateWithinSavings = { _, _, _, _ -> Result.success(Unit) },
                    onTransferForSavings = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("December: -₱1,000.00").assertIsDisplayed()
        composeRule.onNodeWithText("100%").assertDoesNotExist()
        composeRule.onNodeWithText("Add goal").performClick()
        composeRule.onNodeWithText("No target date").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Pick target date").assertDoesNotExist()
        composeRule.onNode(
            SemanticsMatcher("has onClickLabel Pick target date") { node ->
                node.config.getOrNull(SemanticsActions.OnClick)?.label == "Pick target date"
            },
        ).assertIsDisplayed()
    }

    @Test
    fun savingsGrowthChart_displaysComputedGrowthHeadline() {
        val wallet = Wallet(
            id = "w_sav",
            name = "Alkansya",
            kind = WalletKind.SAVINGS,
            openingBalanceCentavos = 1_000_000L,
        )
        val overview = SavingsOverview(
            totalSavingsCentavos = 1_000_000L,
            totalAllocatedCentavos = 0L,
            totalUnallocatedCentavos = 1_000_000L,
            thisMonthFlow = SavingsMonthlyFlow(addedCentavos = 500_000L, withdrawnCentavos = 0L),
            growthHistory = listOf(
                SavingsMonthPoint(YearMonth.of(2026, 11), 500_000L),
                SavingsMonthPoint(dec2026, 1_000_000L),
            ),
            walletBreakdowns = listOf(
                SavingsWalletBreakdown(
                    wallet = wallet,
                    walletBalanceCentavos = 1_000_000L,
                    goals = emptyList(),
                ),
            ),
        )

        composeRule.setContent {
            PitakaTheme {
                SavingsScreen(
                    currentMonth = dec2026,
                    savingsOverview = overview,
                    everydayWallets = emptyList(),
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onCreateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteGoal = { _, _ -> Result.success(Unit) },
                    onAllocateWithinSavings = { _, _, _, _ -> Result.success(Unit) },
                    onTransferForSavings = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Grew +₱5,000.00 over 2 months").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun alkansyaVessel_usesStrongerLiquidAlphaAndDrawsMeniscusForNearEmptyAndNearFullFills() {
        assertEquals(0.44f, ALKANSYA_LIQUID_FILL_ALPHA, 0.001f)
        assertFalse(shouldDrawAlkansyaMeniscus(0.01f))
        assertTrue(shouldDrawAlkansyaMeniscus(0.02f))
        assertTrue(shouldDrawAlkansyaMeniscus(0.04f)) // near-empty where waveAmp == 0f
        assertTrue(shouldDrawAlkansyaMeniscus(0.50f))
        assertTrue(shouldDrawAlkansyaMeniscus(0.96f)) // near-full where waveAmp == 0f
        assertTrue(shouldDrawAlkansyaMeniscus(0.98f))
        assertFalse(shouldDrawAlkansyaMeniscus(0.99f))
        assertFalse(shouldDrawAlkansyaMeniscus(1.00f))

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                Row {
                    AlkansyaVessel(fillFraction = 0.04f, hasTarget = true, isReached = false, reducedMotion = true)
                    AlkansyaVessel(fillFraction = 0.96f, hasTarget = true, isReached = false, reducedMotion = true)
                }
            }
        }

        composeRule.onNodeWithContentDescription("Alkansya 4% full").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Alkansya 96% full").assertIsDisplayed()
    }

    @Test
    fun goalItemRow_exposesProgressBarRangeInfoOnlyWhenTargetIsSet() {
        val wallet = Wallet(
            id = "w_sav",
            name = "Maya Savings",
            kind = WalletKind.SAVINGS,
            openingBalanceCentavos = 1_000_000L,
        )
        val targeted = SavingsGoalProgress(
            goal = SavingsGoal("g_target", "w_sav", "New Laptop", 1_000_000L, null),
            allocatedCentavos = 250_000L,
        )
        val openEnded = SavingsGoalProgress(
            goal = SavingsGoal("g_open", "w_sav", "Rainy Day", null, null),
            allocatedCentavos = 300_000L,
        )
        val overview = SavingsOverview(
            totalSavingsCentavos = 1_000_000L,
            totalAllocatedCentavos = 550_000L,
            totalUnallocatedCentavos = 450_000L,
            walletBreakdowns = listOf(
                SavingsWalletBreakdown(
                    wallet = wallet,
                    walletBalanceCentavos = 1_000_000L,
                    goals = listOf(targeted, openEnded),
                ),
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SavingsScreen(
                    currentMonth = dec2026,
                    savingsOverview = overview,
                    everydayWallets = emptyList(),
                    contentPadding = PaddingValues(),
                    onOpenWallets = {},
                    onCreateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onUpdateGoal = { _, _, _, _ -> Result.success(Unit) },
                    onDeleteGoal = { _, _ -> Result.success(Unit) },
                    onAllocateWithinSavings = { _, _, _, _ -> Result.success(Unit) },
                    onTransferForSavings = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        val targetedNode = composeRule.onNodeWithText("New Laptop").performScrollTo().fetchSemanticsNode()
        assertEquals(
            ProgressBarRangeInfo(current = 0.25f, range = 0f..1f),
            targetedNode.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo),
        )

        val openNode = composeRule.onNodeWithText("Rainy Day").performScrollTo().fetchSemanticsNode()
        assertNull(openNode.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo))
    }

    @Test
    fun savingsSheets_persistDeleteConfirmAndLowBalanceWarningAcrossStateRestoration() {
        val savingsWallet = Wallet(
            id = "w_sav",
            name = "Maya Savings",
            kind = WalletKind.SAVINGS,
            openingBalanceCentavos = 500_000L,
        )
        val cashWallet = WalletWithBalance(
            wallet = Wallet("w_cash", "Cash", WalletKind.CASH, 10_000L),
            balanceCentavos = 10_000L,
        )
        val goal = SavingsGoalProgress(
            goal = SavingsGoal("g_1", "w_sav", "Japan Trip", 500_000L, null),
            allocatedCentavos = 100_000L,
        )
        val breakdown = SavingsWalletBreakdown(
            wallet = savingsWallet,
            walletBalanceCentavos = 500_000L,
            goals = listOf(goal),
        )

        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            PitakaTheme(darkTheme = false) {
                SavingsTransferSheet(
                    savingsWallet = breakdown,
                    allSavingsWallets = listOf(breakdown),
                    goal = goal,
                    isDeposit = true,
                    everydayWallets = listOf(cashWallet),
                    onDismiss = {},
                    onSaveTransfer = { _, _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Amount").performTextInput("500")
        composeRule.onNodeWithText("Deposit").performScrollTo().performClick()
        composeRule.onNodeWithText("Low balance").performScrollTo().assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Low balance").performScrollTo().assertIsDisplayed()
    }
}
