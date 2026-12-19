package com.pitaka.app.ui.wallets

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.backup.PitakaBackupManager
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.model.MonthlySummary
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.domain.usecase.ObserveHomeOverviewUseCase
import com.pitaka.app.ui.theme.PitakaTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Phase2WalletUpgradesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun ledgerOverview_isolatesCreditCardsAndRespectsExcludeFromTotal() {
        val wallets = listOf(
            WalletWithBalance(
                wallet = Wallet("w_cash", "Cash", WalletKind.CASH, 100_000L),
                balanceCentavos = 100_000L,
            ),
            WalletWithBalance(
                wallet = Wallet("w_petty", "Office Petty", WalletKind.CASH, 50_000L, excludeFromTotal = true),
                balanceCentavos = 50_000L,
            ),
            WalletWithBalance(
                wallet = Wallet("w_sav", "Alkansya", WalletKind.SAVINGS, 200_000L),
                balanceCentavos = 200_000L,
            ),
            WalletWithBalance(
                wallet = Wallet(
                    id = "w_cc",
                    name = "BPI Credit",
                    kind = WalletKind.CREDIT_CARD,
                    openingBalanceCentavos = -40_000L,
                    creditLimitCentavos = 500_000L,
                    statementDayOfMonth = 15,
                    dueDayOfMonth = 5,
                ),
                balanceCentavos = -40_000L,
            ),
        )

        val overview = ObserveHomeOverviewUseCase.computeLedgerOverview(
            wallets = wallets,
            monthly = MonthlySummary(0L, 0L, emptyList()),
        )

        assertEquals(100_000L, overview.everydayTotalCentavos)
        assertEquals(200_000L, overview.totalSavingsCentavos)
        assertEquals(40_000L, overview.totalCreditOwedCentavos)
        assertEquals(300_000L, overview.totalMoneyCentavos)
        assertEquals(260_000L, overview.netWorthCentavos)

        val cc = wallets.last()
        assertTrue(cc.isCreditCard)
        assertEquals(40_000L, cc.creditOwedCentavos)
        assertEquals(460_000L, cc.availableCreditCentavos)
        assertEquals(0.08f, cc.creditUtilizationFraction ?: 0f, 0.001f)
    }

    @Test
    fun backupRoundTrip_preservesCreditCardMetadataAndExcludeFromTotal() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            StarterDataSeeder.seedIfNeeded(db)
            val walletRepo = WalletRepository(db)
            val ccId = walletRepo.createWallet(
                name = "BPI Amore",
                kind = WalletKind.CREDIT_CARD,
                openingBalanceCentavos = -120_000L,
                excludeFromTotal = true,
                creditLimitCentavos = 1_000_000L,
                statementDayOfMonth = 18,
                dueDayOfMonth = 8,
            )

            val backupManager = PitakaBackupManager(db)
            val exportedJson = backupManager.exportJson()

            // Restore into a fresh DB to verify full serialization + validation fidelity
            val db2 = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                PitakaBackupManager(db2).restoreFromJson(exportedJson)
                val restored = db2.walletDao().getById(ccId)
                assertEquals("BPI Amore", restored?.name)
                assertEquals(WalletKind.CREDIT_CARD, restored?.kind)
                assertEquals(true, restored?.excludeFromTotal)
                assertEquals(1_000_000L, restored?.creditLimitCentavos)
                assertEquals(18, restored?.statementDayOfMonth)
                assertEquals(8, restored?.dueDayOfMonth)
            } finally {
                db2.close()
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun walletDetailScreen_rendersCreditCardUtilizationAndQuickActions() {
        var addedWalletId: String? = null
        var transferClicked = 0
        val ccWallet = WalletWithBalance(
            wallet = Wallet(
                id = "w_cc",
                name = "BPI Amore",
                kind = WalletKind.CREDIT_CARD,
                openingBalanceCentavos = -250_000L,
                excludeFromTotal = false,
                creditLimitCentavos = 1_000_000L,
                statementDayOfMonth = 15,
                dueDayOfMonth = 5,
            ),
            balanceCentavos = -250_000L,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                WalletDetailScreen(
                    state = WalletDetailUiState(
                        walletItem = ccWallet,
                        selectedMonth = YearMonth.of(2026, 12),
                        entries = emptyList(),
                        isLoading = false,
                    ),
                    onBack = {},
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onAddEntry = { addedWalletId = it },
                    onOpenTransfer = { transferClicked++ },
                    onManageWallets = {},
                    onOpenInLedger = {},
                )
            }
        }

        composeRule.onNodeWithText("BPI Amore").assertIsDisplayed()
        composeRule.onNodeWithText("Current owed").assertIsDisplayed()
        composeRule.onNodeWithText("Statement: Day 15 · Due: Day 5").assertIsDisplayed()
        composeRule.onNodeWithText("Add").performClick()
        assertEquals("w_cc", addedWalletId)
        composeRule.onNodeWithText("Pay card").performClick()
        assertEquals(1, transferClicked)
    }

    @Test
    fun openingBalancesSheet_preservesAndNegatesCreditCardOwedBalances() {
        var savedBalances: Map<String, Long>? = null
        val cash = WalletWithBalance(
            wallet = Wallet("w_cash", "Cash", WalletKind.CASH, 100_000L),
            balanceCentavos = 100_000L,
        )
        val cc = WalletWithBalance(
            wallet = Wallet(
                id = "w_cc",
                name = "BPI Amore",
                kind = WalletKind.CREDIT_CARD,
                openingBalanceCentavos = -40_000L,
                creditLimitCentavos = 500_000L,
            ),
            balanceCentavos = -40_000L,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                OpeningBalancesSheet(
                    wallets = listOf(cash, cc),
                    onDismiss = {},
                    onSaveAll = { map ->
                        savedBalances = map
                        Result.success(Unit)
                    },
                )
            }
        }

        composeRule.onNodeWithText("BPI Amore (Starting balance owed)").assertTextContains("400")
        composeRule.onNodeWithText("Cash (Cash)").performTextReplacement("1500")
        composeRule.onNodeWithText("Save starting balances").performClick()
        composeRule.waitForIdle()

        assertEquals(150_000L, savedBalances?.get("w_cash"))
        assertEquals(-40_000L, savedBalances?.get("w_cc"))
    }

    @Test
    fun singleOpeningBalanceDialog_creditCardPreFillsOwedAndSavesNegative() {
        var savedWalletId: String? = null
        var savedCentavos: Long? = null
        val cc = WalletWithBalance(
            wallet = Wallet(
                id = "w_cc",
                name = "BPI Amore",
                kind = WalletKind.CREDIT_CARD,
                openingBalanceCentavos = -40_000L,
                creditLimitCentavos = 500_000L,
            ),
            balanceCentavos = -40_000L,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SingleOpeningBalanceDialog(
                    item = cc,
                    onDismiss = {},
                    onSave = { id, centavos ->
                        savedWalletId = id
                        savedCentavos = centavos
                        Result.success(Unit)
                    },
                    dialogHost = { _, title, text, dismissButton, confirmButton ->
                        Column {
                            title()
                            text()
                            Row {
                                dismissButton()
                                confirmButton()
                            }
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithText("Starting balance owed").assertTextContains("400")
        composeRule.onNodeWithText("Starting balance owed").performTextReplacement("5000")
        composeRule.onNodeWithText("Save balance").performClick()
        composeRule.waitForIdle()

        assertEquals("w_cc", savedWalletId)
        assertEquals(-500_000L, savedCentavos)
    }

    @Test
    fun adjustBalanceDialog_creditCardPreFillsOwedAndSavesNegativeTarget() {
        var adjustedWalletId: String? = null
        var adjustedTargetCentavos: Long? = null
        val cc = WalletWithBalance(
            wallet = Wallet(
                id = "w_cc",
                name = "BPI Amore",
                kind = WalletKind.CREDIT_CARD,
                openingBalanceCentavos = -250_000L,
                creditLimitCentavos = 1_000_000L,
            ),
            balanceCentavos = -250_000L,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                AdjustBalanceDialog(
                    item = cc,
                    onDismiss = {},
                    onSave = { id, actual, _, _ ->
                        adjustedWalletId = id
                        adjustedTargetCentavos = actual
                        Result.success(Unit)
                    },
                    dialogHost = { _, title, text, dismissButton, confirmButton ->
                        Column {
                            title()
                            text()
                            Row {
                                dismissButton()
                                confirmButton()
                            }
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithText("Current balance owed").assertIsDisplayed()
        composeRule.onNodeWithText("Actual balance owed").assertTextContains("2500")
        composeRule.onNodeWithText("Actual balance owed").performTextReplacement("5000")
        composeRule.onNodeWithText("+₱2,500.00").assertIsDisplayed()
        composeRule.onNodeWithText("Apply adjustment").performClick()
        composeRule.waitForIdle()

        assertEquals("w_cc", adjustedWalletId)
        assertEquals(-500_000L, adjustedTargetCentavos)
    }

    @Test
    fun walletDetailScreen_openInLedgerPassesWalletIdAndSelectedMonth() {
        val nov2026 = YearMonth.of(2026, 11)
        val cashWallet = WalletWithBalance(
            wallet = Wallet("w_cash", "Cash", WalletKind.CASH, 100_000L),
            balanceCentavos = 100_000L,
        )
        val entry = com.pitaka.app.domain.model.HistoryEntry.Single(
            id = "tx_1",
            type = com.pitaka.app.domain.model.TransactionType.EXPENSE,
            amountCentavos = 15_000L,
            walletId = "w_cash",
            walletName = "Cash",
            categoryId = "cat_food",
            categoryName = "Food",
            transferGroupId = null,
            billOccurrenceId = null,
            debtPaymentId = null,
            note = "Lomi",
            occurredAtMillis = java.time.LocalDate.of(2026, 11, 5)
                .atStartOfDay(java.time.ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
        )
        val calls = mutableListOf<Pair<String, YearMonth>>()

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                WalletDetailScreen(
                    state = WalletDetailUiState(
                        walletItem = cashWallet,
                        selectedMonth = nov2026,
                        entries = listOf(entry),
                        isLoading = false,
                    ),
                    onBack = {},
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onAddEntry = {},
                    onOpenTransfer = {},
                    onManageWallets = {},
                    onOpenInLedger = { walletId, month -> calls += walletId to month },
                )
            }
        }

        composeRule.onNodeWithText("Filter in Ledger").performClick()
        composeRule.onNodeWithText("Food").performClick()
        assertEquals(listOf("w_cash" to nov2026, "w_cash" to nov2026), calls)
    }

    @Test
    fun walletsScreen_heroDisplaysCreditOwedAndNetWorthAndCreditSlipHasDefaultBadgeAndOwedActions() {
        val cash = WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 1_000_000L), 1_000_000L)
        val savings = WalletWithBalance(Wallet("w_sav", "Alkansya", WalletKind.SAVINGS, 2_000_000L), 2_000_000L)
        val cc = WalletWithBalance(
            wallet = Wallet(
                id = "w_cc",
                name = "BPI Amore",
                kind = WalletKind.CREDIT_CARD,
                openingBalanceCentavos = -400_000L,
                creditLimitCentavos = 2_000_000L,
                dueDayOfMonth = 5,
            ),
            balanceCentavos = -400_000L,
        )
        val state = WalletsUiState(
            wallets = listOf(cash, savings, cc),
            defaultWalletId = "w_cc",
            isLoading = false,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                WalletsScreen(
                    state = state,
                    onBack = {},
                    onOpenTransfer = {},
                    onOpenBatchOpeningBalances = {},
                    onCreateWallet = { _, _, _ -> Result.success(Unit) },
                    onUpdateOpeningBalance = { _, _ -> Result.success(Unit) },
                    onAdjustBalance = { _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        // Hero displays Total balance, Credit owed, and Net worth
        composeRule.onNodeWithText("Total balance", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Credit owed", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Net worth", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("₱26,000.00", useUnmergedTree = true).assertIsDisplayed()

        // Scroll to Credit Card slip and check Default badge + onClickLabel + owed formatting in WalletActionsSheet
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("BPI Amore"))
        val ccSlipNode = composeRule.onNodeWithText("BPI Amore").fetchSemanticsNode()
        val clickLabel = ccSlipNode.config.getOrElseNullable(SemanticsActions.OnClick) { null }?.label
        assertEquals("Manage BPI Amore", clickLabel)
        composeRule.onNodeWithText("Default", useUnmergedTree = true).assertIsDisplayed()

        // Open WalletActionsSheet for the credit card
        composeRule.onNodeWithText("BPI Amore").performClick()
        composeRule.onNodeWithText("₱4,000.00 owed").assertIsDisplayed()
        composeRule.onNodeWithText("-₱4,000.00").assertDoesNotExist()
    }

    @Test
    fun walletsScreen_addWalletSheet_toggleableExcludeRowAndValidatesBillingDays() {
        var createdCount = 0
        val state = WalletsUiState(
            wallets = listOf(WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 100_000L), 100_000L)),
            isLoading = false,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                WalletsScreen(
                    state = state,
                    onBack = {},
                    onOpenTransfer = {},
                    onOpenBatchOpeningBalances = {},
                    onCreateWallet = { _, _, _ -> Result.success(Unit) },
                    onCreateWalletExtended = { _, _, _, _, _, _, _ ->
                        createdCount++
                        Result.success(Unit)
                    },
                    onUpdateOpeningBalance = { _, _ -> Result.success(Unit) },
                    onAdjustBalance = { _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Add wallet").performClick()
        composeRule.onNodeWithText("Name").performTextInput("BPI Gold")
        composeRule.onNodeWithText("Credit card").performClick()

        // Toggleable Exclude from total row has Switch role and toggles when clicking the row text
        val excludeRow = composeRule.onNode(
            hasText("Exclude from total") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch),
        )
        excludeRow.assertIsOff()
        excludeRow.performClick()
        excludeRow.assertIsOn()

        // Invalid billing days (0 and 99) must show validation error instead of silently coercing
        composeRule.onNodeWithText("Statement day").performScrollTo().performTextInput("0")
        composeRule.onNodeWithText("Due day").performScrollTo().performTextInput("99")
        composeRule.onNodeWithText("Save wallet").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(0, createdCount)
        composeRule.onAllNodesWithText("Enter a day between 1 and 31.").onFirst().assertIsDisplayed()
    }

    @Test
    fun walletDetailScreen_archivedHidesMutationActionsAndActiveShowsDescriptiveTitlesAndLiveRegion() {
        val archivedWallet = WalletWithBalance(
            wallet = Wallet("w_arch", "Old GCash", WalletKind.EWALLET, 0L, isArchived = true),
            balanceCentavos = 0L,
        )
        val dec14 = java.time.LocalDate.of(2026, 12, 14)
            .atStartOfDay(java.time.ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                WalletDetailScreen(
                    state = WalletDetailUiState(
                        walletItem = archivedWallet,
                        selectedMonth = YearMonth.of(2026, 12),
                        entries = emptyList(),
                        isLoading = false,
                    ),
                    onBack = {},
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onAddEntry = {},
                    onOpenTransfer = {},
                    onManageWallets = {},
                    onOpenInLedger = { _, _ -> },
                )
            }
        }

        composeRule.onNodeWithText("Add").assertDoesNotExist()
        composeRule.onNodeWithText("Transfer").assertDoesNotExist()
        composeRule.onNodeWithText("Log entry").assertDoesNotExist()
        composeRule.onNodeWithText("Manage").assertIsDisplayed()
        composeRule.onNode(
            hasText("December 2026") and SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite),
        ).assertIsDisplayed()
    }

    @Test
    fun walletDetailScreen_descriptiveUtangTransferTitlesAndStacksQuickActionsAtLargeFont() {
        val ccWallet = WalletWithBalance(
            wallet = Wallet(
                id = "w_cc",
                name = "BPI Amore",
                kind = WalletKind.CREDIT_CARD,
                openingBalanceCentavos = -250_000L,
                excludeFromTotal = true,
                creditLimitCentavos = 1_000_000L,
            ),
            balanceCentavos = -250_000L,
        )
        val dec14 = java.time.LocalDate.of(2026, 12, 14)
            .atStartOfDay(java.time.ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val entries = listOf(
            com.pitaka.app.domain.model.HistoryEntry.Single(
                id = "tx_b",
                type = com.pitaka.app.domain.model.TransactionType.DEBT_BORROWED,
                amountCentavos = 50_000L,
                walletId = "w_cc",
                walletName = "BPI Amore",
                categoryId = null,
                categoryName = null,
                note = "Ana",
                occurredAtMillis = dec14,
                billOccurrenceId = null,
                debtPaymentId = null,
                transferGroupId = null,
            ),
            com.pitaka.app.domain.model.HistoryEntry.Single(
                id = "tx_l",
                type = com.pitaka.app.domain.model.TransactionType.DEBT_LENT,
                amountCentavos = 30_000L,
                walletId = "w_cc",
                walletName = "BPI Amore",
                categoryId = null,
                categoryName = null,
                note = "Marco",
                occurredAtMillis = dec14 - 1000L,
                billOccurrenceId = null,
                debtPaymentId = null,
                transferGroupId = null,
            ),
            com.pitaka.app.domain.model.HistoryEntry.Single(
                id = "tx_ti",
                type = com.pitaka.app.domain.model.TransactionType.TRANSFER_IN,
                amountCentavos = 20_000L,
                walletId = "w_cc",
                walletName = "BPI Amore",
                categoryId = null,
                categoryName = null,
                note = "",
                occurredAtMillis = dec14 - 2000L,
                billOccurrenceId = null,
                debtPaymentId = null,
                transferGroupId = "tg_1",
            ),
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2.0f)) {
                PitakaTheme(darkTheme = false) {
                    Box(modifier = Modifier.width(360.dp).fillMaxHeight()) {
                        WalletDetailScreen(
                            state = WalletDetailUiState(
                                walletItem = ccWallet,
                                selectedMonth = YearMonth.of(2026, 12),
                                entries = entries,
                                isLoading = false,
                            ),
                            onBack = {},
                            onPreviousMonth = {},
                            onNextMonth = {},
                            onAddEntry = {},
                            onOpenTransfer = {},
                            onManageWallets = {},
                            onOpenInLedger = { _, _ -> },
                        )
                    }
                }
            }
        }

        // Quick action buttons stack vertically at largeFont
        val list = composeRule.onNode(hasScrollAction())
        list.performScrollToNode(hasText("Add"))
        val addBounds = composeRule.onNodeWithText("Add").fetchSemanticsNode().boundsInRoot
        val payBounds = composeRule.onNodeWithText("Pay card").fetchSemanticsNode().boundsInRoot
        val manageBounds = composeRule.onNodeWithText("Manage").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected quick action bar to stack vertically at largeFont (payTop=${payBounds.top} >= addBottom=${addBounds.bottom})",
            payBounds.top >= addBounds.bottom - 2f && manageBounds.top >= payBounds.bottom - 2f,
        )

        // Descriptive titles instead of generic "Entry"
        list.performScrollToNode(hasText("Borrowed utang"))
        composeRule.onNodeWithText("Borrowed utang").assertIsDisplayed()
        list.performScrollToNode(hasText("Lent utang"))
        composeRule.onNodeWithText("Lent utang").assertIsDisplayed()
        list.performScrollToNode(hasText("Transfer in"))
        composeRule.onNodeWithText("Transfer in").assertIsDisplayed()
        composeRule.onNodeWithText("Entry").assertDoesNotExist()
    }

    @Test
    fun openingBalancesSheet_showsLoadingInsteadOfEmptyStateWhileLoading() {
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                OpeningBalancesSheet(
                    wallets = emptyList(),
                    isLoading = true,
                    onDismiss = {},
                    onSaveAll = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Loading wallets…").assertIsDisplayed()
        composeRule.onNodeWithText("No wallets yet").assertDoesNotExist()
    }
}
