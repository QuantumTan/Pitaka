package com.pitaka.app.ui.app

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AvailableUpdate
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.ui.plan.PlanSection
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.security.AppLockAvailability
import com.pitaka.app.data.security.AppLockHelper
import com.pitaka.app.di.AppContainer
import com.pitaka.app.ui.theme.PitakaTheme
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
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
        runCatching {
            composeRule.runOnUiThread {
                composeRule.activity.viewModelStore.clear()
            }
        }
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

        // Ledger -> Back -> Home
        composeRule.onNodeWithContentDescription("Ledger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Search notes or categories").assertIsDisplayed()
        pressSystemBack()
        assertFalse("Back from Ledger must not close the app", composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()

        // Plan -> Back -> Home
        composeRule.onNodeWithContentDescription("Plan").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Plan").onFirst().assertIsDisplayed()
        pressSystemBack()
        assertFalse("Back from Plan must not close the app", composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()

        // Stats -> Back -> Home
        composeRule.onNodeWithContentDescription("Stats").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Stats").onFirst().assertIsDisplayed()
        pressSystemBack()
        assertFalse("Back from Stats must not close the app", composeRule.activity.isFinishing)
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
    fun backFromProfileToAlkansyaViaGoalPillReturnsToHome() {
        launchPitakaApp()

        // Home -> Profile -> Alkansya via goals pill
        composeRule.onNodeWithContentDescription("Profile").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("goal", substring = true, ignoreCase = true).performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Alkansya").onFirst().assertIsDisplayed()

        // Back: Plan -> Home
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
    fun backFromStatsOpenedFromLedgerReturnsToHome() {
        launchPitakaApp()

        // Home -> Ledger -> Stats
        composeRule.onNodeWithContentDescription("Ledger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Open stats").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Stats").onFirst().assertIsDisplayed()

        // Back: Stats -> Home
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

        // Home -> Ledger -> Plan -> Stats -> Home
        composeRule.onNodeWithContentDescription("Ledger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Search notes or categories").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Pitaka").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithContentDescription("Plan").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Budgets").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Search notes or categories").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithContentDescription("Stats").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Cash Flow").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Alkansya").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithContentDescription("Home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun keptAliveTabsPreserveSelectionAndSyncUpdatesMadeWhileInactive() {
        launchPitakaApp()

        // 1. Visit Ledger so it mounts and stays alive in KeepAliveTabHost.
        composeRule.onNodeWithContentDescription("Ledger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Search notes or categories").assertIsDisplayed()

        // 2. Visit Plan, switch to the Bills sub-tab, then return to Home.
        composeRule.onNodeWithContentDescription("Plan").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bills").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No bills yet").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()

        // 3. Record a new transaction while Ledger is inactive.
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

        // 4. Switching back to Ledger must immediately show the new transaction with no stale cache.
        composeRule.onNodeWithContentDescription("Ledger").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Taho snack", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Taho snack", substring = true).assertIsDisplayed()

        // 5. Switching back to Plan must preserve the Bills sub-tab state.
        composeRule.onNodeWithContentDescription("Plan").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No bills yet").assertIsDisplayed()
    }

    @Test
    fun pitakaAppSuppressesQuickAddOverlayWhileLockedAndRestoresAfterUnlock() {
        val container = AppContainer(composeRule.activity.applicationContext)
        activeContainer = container
        var isLocked by mutableStateOf(false)

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                val appViewModel: AppViewModel = viewModel(factory = container.viewModelFactory)
                PitakaApp(
                    container = container,
                    appViewModel = appViewModel,
                    isLocked = isLocked,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Everyday wallets").fetchSemanticsNodes().isNotEmpty()
        }

        // Open Quick Add modal sheet while unlocked.
        composeRule.onNodeWithContentDescription("Add entry").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Expense").assertIsDisplayed()

        // Locking must suppress QuickAddSheet modal overlay so it cannot render over AppLockGate.
        isLocked = true
        composeRule.waitForIdle()
        assertTrue(
            "QuickAddSheet must be suppressed while PitakaApp is locked",
            composeRule.onAllNodesWithText("Expense").fetchSemanticsNodes().isEmpty(),
        )

        // Unlocking must restore QuickAddSheet cleanly.
        isLocked = false
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Expense").assertIsDisplayed()
    }

    @Test
    fun pitakaAppSuppressesOpeningBalancesSheetWhileLockedAndRestoresAfterUnlock() {
        val container = AppContainer(composeRule.activity.applicationContext)
        activeContainer = container
        runBlocking {
            StarterDataSeeder.seedIfNeeded(container.database)
        }
        var isLocked by mutableStateOf(false)

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                val appViewModel: AppViewModel = viewModel(factory = container.viewModelFactory)
                PitakaApp(
                    container = container,
                    appViewModel = appViewModel,
                    isLocked = isLocked,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Everyday wallets").fetchSemanticsNodes().isNotEmpty()
        }

        // Open Wallets -> Opening balances sheet.
        composeRule.onNodeWithText("Everyday wallets").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Set starting balances").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Set starting balances").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Starting balances").assertIsDisplayed()

        // Lock -> OpeningBalancesSheet modal overlay must be suppressed.
        isLocked = true
        composeRule.waitForIdle()
        assertTrue(
            "OpeningBalancesSheet must be suppressed while PitakaApp is locked",
            composeRule.onAllNodesWithText("Starting balances").fetchSemanticsNodes().isEmpty(),
        )

        // Unlock -> OpeningBalancesSheet resumes cleanly.
        isLocked = false
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Starting balances").assertIsDisplayed()
    }

    @Test
    fun walletDetailManageReturnsToExistingWalletsWithoutDuplicatingBackStack() {
        val container = AppContainer(composeRule.activity.applicationContext)
        activeContainer = container
        runBlocking {
            StarterDataSeeder.seedIfNeeded(container.database)
        }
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

        // Home -> Wallets
        composeRule.onNodeWithText("Everyday wallets").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Total balance").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Total balance").assertIsDisplayed()

        // Wallets -> Cash wallet detail (via wallet card semantics -> action sheet -> View wallet ledger)
        composeRule.onNode(hasScrollAction()).performScrollToNode(
            hasContentDescription("Cash, Cash,", substring = true),
        )
        composeRule.onNodeWithContentDescription("Cash, Cash,", substring = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("View wallet ledger").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Manage").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Manage").assertIsDisplayed()

        // WalletDetail -> Manage (must pop back to existing Wallets, not push a duplicate)
        composeRule.onNodeWithText("Manage").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Total balance").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Total balance").assertIsDisplayed()

        // Single Back from Wallets must return directly to Home, not back to WalletDetail!
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun walletDetailOpenInLedger_syncsSelectedMonthAndResetsStaleFilters() {
        val container = AppContainer(composeRule.activity.applicationContext)
        activeContainer = container
        val previousMonth = YearMonth.now().minusMonths(1)
        val prevMonthMillis = previousMonth.atDay(10)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val prevMonthTitle = "${previousMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${previousMonth.year}"

        runBlocking {
            StarterDataSeeder.seedIfNeeded(container.database)
            container.transactionRepository.recordExpense(
                walletId = StarterDataSeeder.WALLET_CASH_ID,
                categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                amountCentavos = 25_000L,
                note = "PrevMonthSinigang",
                occurredAtMillis = prevMonthMillis,
            )
        }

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

        // Seed a stale search query on Ledger before navigating from WalletDetail.
        composeRule.onNodeWithContentDescription("Ledger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Search notes or categories").performTextInput("zzzz_stale")
        composeRule.waitForIdle()

        // Home -> Wallets -> Cash -> Previous month -> Filter in Ledger
        composeRule.onNodeWithContentDescription("Home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Everyday wallets").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Total balance").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasScrollAction()).performScrollToNode(
            hasContentDescription("Cash, Cash,", substring = true),
        )
        composeRule.onNodeWithContentDescription("Cash, Cash,", substring = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("View wallet ledger").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Manage").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Previous month").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Filter in Ledger").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Filter in Ledger").performClick()
        composeRule.waitForIdle()

        // Ledger must show previous month, Cash wallet filter, cleared stale query, and the seeded entry.
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("PrevMonthSinigang", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(prevMonthTitle).assertIsDisplayed()
        composeRule.onNodeWithText("Wallet: Cash").assertIsDisplayed()
        composeRule.onNodeWithText("PrevMonthSinigang", substring = true).assertIsDisplayed()
        assertTrue(
            "Stale search query must be reset when opening Ledger from WalletDetail",
            composeRule.onAllNodesWithText("\"zzzz_stale\"").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun collectAsStateWhenActive_pausesCollectionBelowStartedAndResumesOnStart() {
        val flow = MutableStateFlow("v1")
        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry(this)
            override val lifecycle: Lifecycle get() = registry
        }
        composeRule.runOnUiThread {
            owner.registry.currentState = Lifecycle.State.RESUMED
        }

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                val value = flow.collectAsStateWhenActive(isActive = true)
                Text(value)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("v1").assertIsDisplayed()
        assertEquals(1, flow.subscriptionCount.value)

        // Backgrounding (CREATED < STARTED) must cancel collection so upstream flows stop.
        composeRule.runOnUiThread {
            owner.registry.currentState = Lifecycle.State.CREATED
        }
        composeRule.waitForIdle()
        assertEquals(0, flow.subscriptionCount.value)

        // Emissions while backgrounded must not be collected until STARTED again.
        flow.value = "v2"
        composeRule.waitForIdle()
        assertEquals(0, flow.subscriptionCount.value)

        // Foregrounding (STARTED) must resume collection and immediately reflect latest value.
        composeRule.runOnUiThread {
            owner.registry.currentState = Lifecycle.State.STARTED
        }
        composeRule.waitForIdle()
        assertEquals(1, flow.subscriptionCount.value)
        composeRule.onNodeWithText("v2").assertIsDisplayed()
    }

    @Test
    fun deepLinkToUtangWithDebtDirection_preservesDebtDirectionWithoutRace() {
        val container = AppContainer(composeRule.activity.applicationContext)
        activeContainer = container
        var navTarget by mutableStateOf<NotificationNavTarget?>(
            NotificationNavTarget(
                planSection = PlanSection.UTANG,
                debtDirection = DebtDirection.OWED_TO_ME,
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                val appViewModel: AppViewModel = viewModel(factory = container.viewModelFactory)
                PitakaApp(
                    container = container,
                    appViewModel = appViewModel,
                    requestedNavTarget = navTarget,
                    onNavTargetConsumed = { navTarget = null },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Owed to me", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        // Empty-state copy specific to OWED_TO_ME confirms requestedDebtDirection survived PlanScreen nav consumption.
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Nothing to collect").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Nothing to collect").assertIsDisplayed()
    }

    @Test
    fun autoLaunchReadyUpdateEffect_doesNotRelaunchInstallerAfterSavedStateRestore() {
        val restorationTester = StateRestorationTester(composeRule)
        var launchCount = 0
        val readyState = AppUpdateState.ReadyToInstall(
            update = AvailableUpdate(
                versionName = "9.9.9",
                tagName = "v9.9.9",
                releaseNotes = "Bug fixes",
                apkDownloadUrl = "https://example.com/pitaka.apk",
                apkSizeBytes = 1024L,
                assetName = "pitaka-9.9.9.apk",
            ),
            apkFilePath = "/cache/updates/pitaka-9.9.9.apk",
        )
        var currentState by mutableStateOf<AppUpdateState>(readyState)

        restorationTester.setContent {
            AutoLaunchReadyUpdateEffect(
                updateState = currentState,
                onAutoLaunchInstall = { launchCount++ },
            )
        }
        composeRule.waitForIdle()
        assertEquals(1, launchCount)

        // Simulating configuration change / saved state restoration must NOT auto-relaunch installer
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        assertEquals(1, launchCount)

        // Transitioning back through Idle resets tracking and allows launching a new ready update
        currentState = AppUpdateState.Idle
        composeRule.waitForIdle()
        currentState = readyState
        composeRule.waitForIdle()
        assertEquals(2, launchCount)
    }

    @Test
    fun planBudgetsMonthSwitch_doesNotMutateStatsSelectedMonth() {
        launchPitakaApp()
        val currentMonth = YearMonth.now()
        val prevMonth = currentMonth.minusMonths(1)
        val currentMonthTitle = "${currentMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${currentMonth.year}"
        val prevMonthTitle = "${prevMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${prevMonth.year}"

        // Plan -> Budgets -> Previous month
        composeRule.onNodeWithContentDescription("Plan").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Budgets").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText(currentMonthTitle).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Previous month").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText(prevMonthTitle).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(prevMonthTitle).assertIsDisplayed()

        // Switch to Stats -> Spending: selected month must remain currentMonth (not prevMonth)!
        composeRule.onNodeWithContentDescription("Stats").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Spending").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText(currentMonthTitle, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText(currentMonthTitle, substring = true).onFirst().assertIsDisplayed()
        assertTrue(
            "Stats > Spending month must not switch to Budgets month ($prevMonthTitle)",
            composeRule.onAllNodesWithText(prevMonthTitle, substring = true).fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun planTabRetap_scrollsActivePlanSubpageToTop() {
        val container = AppContainer(composeRule.activity.applicationContext)
        activeContainer = container
        runBlocking {
            StarterDataSeeder.seedIfNeeded(container.database)
            for (i in 1..16) {
                container.savingsRepository.createSavingsGoal(
                    walletId = StarterDataSeeder.WALLET_SAVINGS_ID,
                    name = "Goal Item $i",
                    targetCentavos = 100_000L * i,
                    deadlineEpochDay = null,
                )
            }
        }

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

        // Open Plan -> Alkansya sub-page (which has its own savingsListState, not planListState)
        composeRule.onNodeWithContentDescription("Plan").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Alkansya").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Goal Item 1").fetchSemanticsNodes().isNotEmpty()
        }

        // Scroll far down to Goal Item 16 so Goal Item 1 scrolls off-screen
        composeRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Goal Item 16"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Goal Item 16").assertIsDisplayed()

        // Re-tapping the active Plan bottom tab must increment planScrollToTopSignal and scroll Alkansya back to top
        composeRule.onNodeWithContentDescription("Plan").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Goal Item 1").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Goal Item 1").assertIsDisplayed()
    }

    @Test
    fun canUseLock_refreshesOnLifecycleResumeWhenDeviceLockEnrolled() {
        val container = AppContainer(composeRule.activity.applicationContext)
        activeContainer = container
        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry(this)
            override val lifecycle: Lifecycle get() = registry
        }
        composeRule.runOnUiThread {
            owner.registry.currentState = Lifecycle.State.RESUMED
        }

        AppLockHelper.availabilityOverrideForTesting = { AppLockAvailability.NOT_ENROLLED_OR_UNSUPPORTED }
        try {
            composeRule.setContent {
                CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                    PitakaTheme(darkTheme = false) {
                        val appViewModel: AppViewModel = viewModel(factory = container.viewModelFactory)
                        PitakaApp(
                            container = container,
                            appViewModel = appViewModel,
                        )
                    }
                }
            }
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithText("Everyday wallets").fetchSemanticsNodes().isNotEmpty()
            }

            composeRule.onNodeWithContentDescription("Profile").performClick()
            composeRule.waitForIdle()
            composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Biometric / PIN lock"))
            composeRule.onNodeWithText("Set a phone PIN or fingerprint in device settings first").assertIsDisplayed()

            // Simulate user enrolling a PIN in Android Settings and returning to Pitaka
            AppLockHelper.availabilityOverrideForTesting = { AppLockAvailability.AVAILABLE }
            composeRule.runOnUiThread {
                owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            }
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithText("Require unlock when opening Pitaka").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Require unlock when opening Pitaka").assertIsDisplayed()
        } finally {
            AppLockHelper.availabilityOverrideForTesting = null
        }
    }

    @Test
    fun backOnLedger_clearsActiveFiltersFirstThenReturnsToHomeWithoutHijackingOtherTabs() {
        launchPitakaApp()

        // Ledger -> enter search query -> active filter chip appears
        composeRule.onNodeWithContentDescription("Ledger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Search notes or categories").performTextInput("kape")
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("\"kape\"").fetchSemanticsNodes().isNotEmpty()
        }

        // First Back on Ledger clears active filter and stays on Ledger
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Search notes or categories").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("\"kape\"").fetchSemanticsNodes().isEmpty()
        }

        // Second Back on Ledger returns to Home
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()

        // Leaving Ledger with an active filter to Plan must NOT hijack Back on Plan
        composeRule.onNodeWithContentDescription("Ledger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Search notes or categories").performTextInput("lunch")
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("\"lunch\"").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithContentDescription("Plan").performClick()
        composeRule.waitForIdle()
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }

    @Test
    fun backFromArchivedEntriesOpenedFromLedgerReturnsToLedgerWithoutExiting() {
        launchPitakaApp()

        // Home -> Ledger -> Archived entries
        composeRule.onNodeWithContentDescription("Ledger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Archived entries").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Archived entries").assertIsDisplayed()
        composeRule.onNodeWithText("No archived entries").assertIsDisplayed()

        // Back #1: Archived entries -> Ledger
        pressSystemBack()
        assertFalse("Back from Archived entries must not finish app", composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Search notes or categories").assertIsDisplayed()

        // Back #2: Ledger -> Home
        pressSystemBack()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
    }
}
