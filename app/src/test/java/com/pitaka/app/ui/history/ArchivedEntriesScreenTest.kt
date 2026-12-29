package com.pitaka.app.ui.history

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pitaka.app.domain.model.HistoryEntry
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ArchivedEntriesScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val dec14Millis = LocalDate.of(2026, 12, 14)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    @Test
    fun archivedEntriesScreen_showsLoadingAndEmptyStates() {
        var loading = true
        composeRule.setContent {
            PitakaTheme {
                ArchivedEntriesScreen(
                    state = ArchivedEntriesUiState(isLoading = loading),
                    onBack = {},
                    onRestoreTransaction = { Result.success(Unit) },
                    onRestoreTransferGroup = { Result.success(Unit) },
                    onPermanentlyDeleteTransaction = { Result.success(Unit) },
                    onPermanentlyDeleteTransferGroup = { Result.success(Unit) },
                    onPermanentlyDeleteAll = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Loading archived entries…").assertIsDisplayed()
        composeRule.onNodeWithText("Delete all").assertDoesNotExist()
    }

    @Test
    fun archivedEntriesScreen_emptyStateHidesDeleteAll() {
        var backClicks = 0
        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                ArchivedEntriesScreen(
                    state = ArchivedEntriesUiState(entries = emptyList(), isLoading = false),
                    onBack = { backClicks++ },
                    onRestoreTransaction = { Result.success(Unit) },
                    onRestoreTransferGroup = { Result.success(Unit) },
                    onPermanentlyDeleteTransaction = { Result.success(Unit) },
                    onPermanentlyDeleteTransferGroup = { Result.success(Unit) },
                    onPermanentlyDeleteAll = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("No archived entries").assertIsDisplayed()
        composeRule.onNodeWithText("Delete all").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backClicks)
    }

    @Test
    fun archivedEntriesScreen_restoresAndConfirmsPermanentDeleteSingleTransferAndAll() {
        val restoredSingles = mutableListOf<String>()
        val deletedSingles = mutableListOf<String>()
        val deletedTransfers = mutableListOf<String>()
        var deleteAllCalls = 0

        val single = HistoryEntry.Single(
            id = "tx_arc_1",
            type = TransactionType.EXPENSE,
            amountCentavos = 18_500L,
            walletId = StarterIds.WALLET_CASH_ID,
            walletName = "Cash",
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            categoryName = "Food",
            note = "Ramen",
            occurredAtMillis = dec14Millis,
            billOccurrenceId = null,
            debtPaymentId = null,
            transferGroupId = null,
        )
        val transfer = HistoryEntry.Transfer(
            transferGroupId = "tg_arc_1",
            fromWalletId = StarterIds.WALLET_GCASH_ID,
            fromWalletName = "GCash",
            toWalletId = StarterIds.WALLET_CASH_ID,
            toWalletName = "Cash",
            amountCentavos = 50_000L,
            feeCentavos = 1_500L,
            note = "Cash out",
            occurredAtMillis = dec14Millis - 60_000L,
        )
        val entries = listOf(single, transfer)

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                ArchivedEntriesScreen(
                    state = ArchivedEntriesUiState(
                        entries = entries,
                        dateGroups = buildHistoryDateGroups(entries, ZoneOffset.UTC),
                        isLoading = false,
                    ),
                    onBack = {},
                    onRestoreTransaction = { id ->
                        restoredSingles += id
                        Result.success(Unit)
                    },
                    onRestoreTransferGroup = { Result.success(Unit) },
                    onPermanentlyDeleteTransaction = { id ->
                        deletedSingles += id
                        Result.success(Unit)
                    },
                    onPermanentlyDeleteTransferGroup = { groupId ->
                        deletedTransfers += groupId
                        Result.success(Unit)
                    },
                    onPermanentlyDeleteAll = {
                        deleteAllCalls++
                        Result.success(Unit)
                    },
                    todayEpochDay = LocalDate.of(2026, 12, 14).toEpochDay(),
                )
            }
        }

        composeRule.onNodeWithText("Archived entries").assertIsDisplayed()
        composeRule.onNodeWithText(
            "2 archived entries. Excluded from wallet balances and totals until restored.",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Food").assertIsDisplayed()
        composeRule.onNodeWithText("From GCash to Cash").assertIsDisplayed()

        // Restore first entry (single)
        composeRule.onAllNodesWithText("Restore").onFirst().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("tx_arc_1"), restoredSingles)

        // Delete permanently opens confirmation dialog first
        composeRule.onAllNodesWithText("Delete permanently").onFirst().performClick()
        composeRule.waitForIdle()
        assertTrue(deletedSingles.isEmpty())
        composeRule.onNodeWithText("Delete entry permanently?").assertIsDisplayed()
        composeRule.onNode(hasText("Delete permanently") and hasAnyAncestor(isDialog())).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("tx_arc_1"), deletedSingles)

        // Delete all opens confirmation dialog first
        composeRule.onNodeWithText("Delete all").performClick()
        composeRule.waitForIdle()
        assertEquals(0, deleteAllCalls)
        composeRule.onNodeWithText("Delete all archived entries?").assertIsDisplayed()
        composeRule.onNode(hasText("Delete all permanently") and hasAnyAncestor(isDialog())).performClick()
        composeRule.waitForIdle()
        assertEquals(1, deleteAllCalls)
    }

    @Test
    fun archivedEntriesScreen_surfacesRestoreErrorBanner() {
        val single = HistoryEntry.Single(
            id = "tx_arc_err",
            type = TransactionType.EXPENSE,
            amountCentavos = 20_000L,
            walletId = StarterIds.WALLET_SAVINGS_ID,
            walletName = "Savings",
            categoryId = StarterIds.CAT_EXPENSE_OTHER_ID,
            categoryName = "Other",
            note = "Test",
            occurredAtMillis = dec14Millis,
            billOccurrenceId = null,
            debtPaymentId = null,
            transferGroupId = null,
        )

        composeRule.setContent {
            PitakaTheme {
                ArchivedEntriesScreen(
                    state = ArchivedEntriesUiState(
                        entries = listOf(single),
                        dateGroups = buildHistoryDateGroups(listOf(single), ZoneOffset.UTC),
                        isLoading = false,
                    ),
                    onBack = {},
                    onRestoreTransaction = { Result.failure(IllegalStateException("Savings goal over-allocated")) },
                    onRestoreTransferGroup = { Result.success(Unit) },
                    onPermanentlyDeleteTransaction = { Result.success(Unit) },
                    onPermanentlyDeleteTransferGroup = { Result.success(Unit) },
                    onPermanentlyDeleteAll = { Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Restore").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Savings goal over-allocated").assertIsDisplayed()
    }
}
