package com.pitaka.app.ui.app

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.di.AppContainer
import com.pitaka.app.ui.theme.PitakaTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class PitakaBackNavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var activeContainer: AppContainer? = null

    @After
    fun tearDown() {
        activeContainer?.database?.close()
        activeContainer = null
    }

    private fun launchPitakaApp() {
        val container = AppContainer(composeRule.activity.applicationContext)
        activeContainer = container
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                val appViewModel: AppViewModel = viewModel(factory = container.viewModelFactory)
                PitakaApp(
                    container = container,
                    appViewModel = appViewModel,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Everyday wallets").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun pressSystemBack() {
        composeRule.runOnUiThread {
            val topDialog = ShadowDialog.getShownDialogs().lastOrNull { it.isShowing }
            when (topDialog) {
                is ComponentDialog -> topDialog.onBackPressedDispatcher.onBackPressed()
                null -> composeRule.activity.onBackPressedDispatcher.onBackPressed()
                else -> @Suppress("DEPRECATION") topDialog.onBackPressed()
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun backFromNonHomeTabsReturnsToHomeWithoutExitingApp() {
        launchPitakaApp()

        // History -> Back -> Home
        composeRule.onNodeWithContentDescription("History").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Search notes or categories").assertIsDisplayed()
        pressSystemBack()
        assertFalse("Back from History must not close the app", composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()

        // Bills & Utang (Dues) -> Back -> Home
        composeRule.onNodeWithContentDescription("Bills & Utang").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bills & Utang").assertIsDisplayed()
        pressSystemBack()
        assertFalse("Back from Dues must not close the app", composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()

        // Savings -> Back -> Home
        composeRule.onNodeWithContentDescription("Savings").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Savings").onFirst().assertIsDisplayed()
        pressSystemBack()
        assertFalse("Back from Savings must not close the app", composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun backFromHomeExitsApp() {
        launchPitakaApp()

        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
        pressSystemBack()
        assertTrue("Back from Home with no open layers must exit the app", composeRule.activity.isFinishing)
    }

    @Test
    fun backFromWalletsOpenedFromHomeReturnsToHome() {
        launchPitakaApp()

        composeRule.onNodeWithText("Everyday wallets").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Wallets").assertIsDisplayed()
        composeRule.onNodeWithText("Total balance").assertIsDisplayed()

        pressSystemBack()
        assertFalse("Back from Wallets must return to Home, not exit", composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun backPreservesFullPushedStack_ProfileToWalletsToBackReturnsToProfileThenHome() {
        launchPitakaApp()

        // Home -> Profile
        composeRule.onNodeWithContentDescription("Profile").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Profile").assertIsDisplayed()

        // Profile -> Wallets (via Passbook summary pill)
        composeRule.onNodeWithText("wallet", substring = true, ignoreCase = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Wallets").assertIsDisplayed()

        // Back #1: Wallets -> Profile (must NOT skip Profile!)
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Profile").assertIsDisplayed()

        // Back #2: Profile -> Home
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun backPreservesFullPushedStack_ProfileToBudgetsToBackReturnsToProfileThenHome() {
        launchPitakaApp()

        // Home -> Profile -> Budgets (Insights)
        composeRule.onNodeWithContentDescription("Profile").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Monthly limits").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Insights").assertIsDisplayed()

        // Back #1: Insights -> Profile (must NOT skip Profile!)
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Profile").assertIsDisplayed()

        // Back #2: Profile -> Home
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun backFromProfileNotificationsReturnsToProfileThenHome() {
        launchPitakaApp()

        composeRule.onNodeWithContentDescription("Profile").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Notifications & reminders"))
        composeRule.onNodeWithText("Notifications & reminders").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Notifications & reminders").assertIsDisplayed()

        // Back #1: Notifications -> Profile
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Profile").assertIsDisplayed()

        // Back #2: Profile -> Home
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun quickAddWithTypedInputAsksBeforeDiscardingOnBack() {
        launchPitakaApp()

        // Open Quick Add from center + button
        composeRule.onNodeWithContentDescription("Add entry").performClick()
        composeRule.waitForIdle()

        // Type an amount ("5", "0")
        composeRule.onNodeWithText("5").performClick()
        composeRule.onNodeWithText("0").performClick()
        composeRule.waitForIdle()

        // Back should prompt before discarding draft
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Discard entry?").assertIsDisplayed()

        // Keep editing keeps Quick Add open with draft intact
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("₱50").assertIsDisplayed()

        // Back again -> Discard closes Quick Add back to Home
        pressSystemBack()
        composeRule.onNodeWithText("Discard entry?").assertIsDisplayed()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertFalse(composeRule.activity.isFinishing)
        assertTrue(composeRule.onAllNodesWithText("Discard entry?").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun quickAddWithoutInputDismissesImmediatelyOnBack() {
        launchPitakaApp()

        composeRule.onNodeWithContentDescription("Add entry").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Expense").assertIsDisplayed()

        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        assertTrue(composeRule.onAllNodesWithText("Discard entry?").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun nestedSheetAndDialogCloseInStrictOrderBeforeParentScreen() {
        launchPitakaApp()

        // Home -> Wallets -> Add wallet sheet
        composeRule.onNodeWithText("Everyday wallets").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Add wallet").onFirst().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("New wallet").assertIsDisplayed()

        // Back #1: closes Add wallet sheet only, stays on Wallets
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        assertTrue(composeRule.onAllNodesWithText("New wallet").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Total balance").assertIsDisplayed()

        // Back #2: closes Wallets, returns to Home
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun dialogOverProfileClosesOnlyDialogBeforeProfile() {
        launchPitakaApp()

        // Home -> Profile -> Appearance dialog
        composeRule.onNodeWithContentDescription("Profile").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Appearance"))
        composeRule.onNodeWithText("Appearance").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Dark").assertIsDisplayed()

        // Back #1: closes Appearance dialog only, stays on Profile
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        assertTrue(composeRule.onAllNodesWithText("Dark").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Profile").assertIsDisplayed()

        // Back #2: closes Profile, returns to Home
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun dateDialogOverQuickAddClosesOnlyDialogBeforeQuickAdd() {
        launchPitakaApp()

        // Home -> Quick Add -> Date picker dialog
        composeRule.onNodeWithContentDescription("Add entry").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Today").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pick date").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Select").assertIsDisplayed()

        // Back #1: closes DatePickerDialog only, Quick Add remains open
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        assertTrue(composeRule.onAllNodesWithText("Select").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Expense").assertIsDisplayed()

        // Back #2: closes empty Quick Add, returns to Home
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun backFromInsightsOpenedFromHistoryReturnsToHistoryThenHome() {
        launchPitakaApp()

        // Home -> History -> Insights
        composeRule.onNodeWithContentDescription("History").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Open insights").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Insights").assertIsDisplayed()

        // Back #1: Insights -> History
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Search notes or categories").assertIsDisplayed()

        // Back #2: History -> Home
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun appLockGateCannotBeBypassedWithBack() {
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                AppLockGate(
                    errorMessage = null,
                    onUnlockClick = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pitaka is locked").assertIsDisplayed()
        assertEquals(
            "AppLockGate background must not expose a dead clickable node",
            2,
            composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes().size,
        )

        pressSystemBack()
        assertTrue("Back on AppLockGate must exit app and never bypass lock", composeRule.activity.isFinishing)
    }

    @Test
    fun rapidTabSwitchingAcrossAllTabsDoesNotLeakInactiveTabSemantics() {
        launchPitakaApp()

        // Home -> History -> Bills & Utang -> Savings -> Home
        composeRule.onNodeWithContentDescription("History").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Search notes or categories").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Pitaka").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithContentDescription("Bills & Utang").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bills & Utang").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Search notes or categories").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithContentDescription("Savings").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Savings").onFirst().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Bills & Utang").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithContentDescription("Home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun keptAliveTabsPreserveSelectionAndSyncUpdatesMadeWhileInactive() {
        launchPitakaApp()

        // 1. Visit History so it mounts and stays alive in KeepAliveTabHost.
        composeRule.onNodeWithContentDescription("History").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Search notes or categories").assertIsDisplayed()

        // 2. Visit Bills & Utang, switch to the Bills segment, then return to Home.
        composeRule.onNodeWithContentDescription("Bills & Utang").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            hasText("Bills") and hasContentDescription("Bills & Utang", substring = true).not(),
        ).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No bills yet").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()

        // 3. Record a new transaction while History is inactive.
        val container = requireNotNull(activeContainer)
        runBlocking {
            StarterDataSeeder.seedIfNeeded(container.database)
            container.transactionRepository.recordExpense(
                walletId = StarterDataSeeder.WALLET_CASH_ID,
                categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                amountCentavos = 12_500L,
                note = "Taho snack",
                occurredAtMillis = System.currentTimeMillis(),
            )
        }

        // 4. Switching back to History must immediately show the new transaction with no stale cache.
        composeRule.onNodeWithContentDescription("History").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Taho snack", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Taho snack", substring = true).assertIsDisplayed()

        // 5. Switching back to Bills & Utang must preserve the Bills segment state.
        composeRule.onNodeWithContentDescription("Bills & Utang").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No bills yet").assertIsDisplayed()
    }
}
