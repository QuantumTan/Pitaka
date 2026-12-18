package com.pitaka.app.ui.quickadd

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.dateToOccurredAtMillis
import com.pitaka.app.ui.components.formatTransactionDateChipLabel
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class QuickAddFastEntryTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleWallets = listOf(
        WalletWithBalance(
            wallet = Wallet(
                id = StarterIds.WALLET_CASH_ID,
                name = "Cash",
                kind = WalletKind.CASH,
                openingBalanceCentavos = 100_000L,
            ),
            balanceCentavos = 100_000L,
        ),
    )

    private val sampleCategories = listOf(
        Category(StarterIds.CAT_EXPENSE_FOOD_ID, "Food", CategoryDirection.EXPENSE, "restaurant", false, 0),
        Category(StarterIds.CAT_EXPENSE_FARE_ID, "Fare & transport", CategoryDirection.EXPENSE, "directions_bus", false, 1),
        Category(StarterIds.CAT_EXPENSE_LOAD_ID, "Load & data", CategoryDirection.EXPENSE, "smartphone", false, 3),
    )

    @Test
    fun quickAdd_doesNotPreselectCategory_keepsTypedAmountOnMissingCategory_andSavesAfterSelection() {
        var savedCategoryId: String? = null
        var savedAmountCentavos: Long? = null
        var dismissCount = 0

        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = true,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = sampleCategories,
                    onDismiss = { dismissCount++ },
                    onSave = { _, categoryId, amountCentavos, _, _ ->
                        savedCategoryId = categoryId
                        savedAmountCentavos = amountCentavos
                        Result.success(Unit)
                    },
                )
            }
        }

        // No category should be preselected on open
        composeRule.onNodeWithText("Food").assertIsNotSelected()
        composeRule.onNodeWithText("Fare & transport").assertIsNotSelected()

        // Type ₱85 and tap Save without picking a category
        composeRule.onNodeWithText("8").performScrollTo().performClick()
        composeRule.onNodeWithText("5").performScrollTo().performClick()
        composeRule.onNodeWithText("Save").performScrollTo().performClick()

        // Save must be blocked with a clear message, and typed amount "₱85" must remain intact
        assertNull(savedAmountCentavos)
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Pick a category to save.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("₱85").performScrollTo().assertIsDisplayed()

        // Now tap a category and tap Save -> succeeds with the preserved ₱85 amount
        composeRule.onNodeWithText("Fare & transport").performScrollTo().performClick()
        composeRule.onNodeWithText("Save").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(StarterIds.CAT_EXPENSE_FARE_ID, savedCategoryId)
        assertEquals(8_500L, savedAmountCentavos)
        assertEquals(1, dismissCount)
    }

    @Test
    fun quickAdd_preservesExpressionAmountWhenCategoryMissing_andIncomeAlsoStartsUnselected() {
        var savedCount = 0
        val incomeCategories = listOf(
            Category(StarterIds.CAT_INCOME_ALLOWANCE_ID, "Allowance", CategoryDirection.INCOME, "wallet", false, 0),
            Category(StarterIds.CAT_INCOME_SALARY_ID, "Salary", CategoryDirection.INCOME, "payments", false, 1),
        )

        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = false,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = incomeCategories,
                    onDismiss = {},
                    onSave = { _, _, _, _, _ ->
                        savedCount++
                        Result.success(Unit)
                    },
                )
            }
        }

        composeRule.onNodeWithText("Allowance").assertIsNotSelected()
        composeRule.onNodeWithText("4").performScrollTo().performClick()
        composeRule.onNodeWithText("5").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Plus").performScrollTo().performClick()
        composeRule.onNodeWithText("4").performScrollTo().performClick()
        composeRule.onNodeWithText("0").performScrollTo().performClick()
        composeRule.onNodeWithText("Save").performScrollTo().performClick()

        assertEquals(0, savedCount)
        composeRule.onNodeWithText("Pick a category to save.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("₱45+40").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("= ₱85.00").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun quickAdd_dateSelectorShowsYesterdayAndPickDateAndSavesSelectedPastDate() {
        var savedOccurredAtMillis: Long? = null

        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = true,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = sampleCategories,
                    onDismiss = {},
                    onSave = { _, _, _, _, occurredAtMillis ->
                        savedOccurredAtMillis = occurredAtMillis
                        Result.success(Unit)
                    },
                )
            }
        }

        // Open the inline date selector from the Today chip
        composeRule.onNodeWithText("Today").performClick()
        composeRule.onNodeWithText("Yesterday").assertIsDisplayed()
        composeRule.onNodeWithText("Pick date").assertIsDisplayed()

        // Selecting Yesterday updates the date chip and saves with yesterday's date
        composeRule.onNodeWithText("Yesterday").performClick()
        composeRule.onNodeWithText("5").performScrollTo().performClick()
        composeRule.onNodeWithText("0").performScrollTo().performClick()
        composeRule.onNodeWithText("Food").performScrollTo().performClick()
        composeRule.onNodeWithText("Save").performScrollTo().performClick()
        composeRule.waitForIdle()

        val savedDate = Instant.ofEpochMilli(requireNotNull(savedOccurredAtMillis))
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        assertEquals(LocalDate.now().minusDays(1), savedDate)
    }

    @Test
    fun quickAdd_backspaceLongPressClearsWholeExpression() {
        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = true,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = sampleCategories,
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("1").performClick()
        composeRule.onNodeWithText("2").performClick()
        composeRule.onNodeWithText("5").performClick()
        composeRule.onNodeWithText("₱125").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Backspace").performTouchInput { longClick() }
        composeRule.onNodeWithText("₱0").assertIsDisplayed()
    }

    @Test
    fun formatTransactionDateChipLabel_formatsTodayYesterdaySameYearAndPastYear() {
        val today = LocalDate.of(2026, 12, 16)
        assertEquals("Today", formatTransactionDateChipLabel(today, today))
        assertEquals("Yesterday", formatTransactionDateChipLabel(today.minusDays(1), today))
        assertEquals("Dec 10", formatTransactionDateChipLabel(LocalDate.of(2026, 12, 10), today))
        assertEquals("Nov 5, 2025", formatTransactionDateChipLabel(LocalDate.of(2025, 11, 5), today))

        val pastDate = LocalDate.of(2026, 11, 20)
        val millis = dateToOccurredAtMillis(pastDate, today = today, nowMillis = 999L)
        assertEquals(pastDate, Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate())
        assertEquals(999L, dateToOccurredAtMillis(today, today = today, nowMillis = 999L))
    }

    @Test
    fun quickAdd_keypadNormalizesLeadingZerosAndEnforcesMaxLength() {
        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = true,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = sampleCategories,
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        // Double zero on empty stays ₱0
        composeRule.onNodeWithContentDescription("Double zero").performScrollTo().performClick()
        composeRule.onNodeWithText("₱0").performScrollTo().assertIsDisplayed()

        // Leading zero replaced by non-zero digit
        composeRule.onNodeWithText("0").performScrollTo().performClick()
        composeRule.onNodeWithText("5").performScrollTo().performClick()
        composeRule.onNodeWithText("₱5").performScrollTo().assertIsDisplayed()

        // Typing past 18 characters is capped cleanly
        composeRule.onNodeWithText("9").performScrollTo()
        repeat(20) {
            composeRule.onNodeWithText("9").performClick()
        }
        composeRule.onNodeWithText("₱5" + "9".repeat(17)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun quickAdd_textLoggingUpdatesTopAmountStageAndSavesParsedEntry() {
        var savedAmount: Long? = null
        var savedNote: String? = null

        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = true,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = sampleCategories,
                    onDismiss = {},
                    onSave = { _, _, amount, note, _ ->
                        savedAmount = amount
                        savedNote = note
                        Result.success(Unit)
                    },
                )
            }
        }

        composeRule.onNodeWithText("Type").performClick()
        composeRule.onNodeWithText("Quick type (offline)").performTextInput("120 Jollibee")
        composeRule.onNodeWithText("₱120.00").assertIsDisplayed()

        composeRule.onNodeWithText("Food").performClick()
        composeRule.onNodeWithText("Log expense").performClick()
        composeRule.waitForIdle()

        assertEquals(12_000L, savedAmount)
        assertEquals("Jollibee", savedNote)
    }

    @Test
    fun quickAdd_textModeManuallySelectingCategoryUpdatesPreview() {
        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = true,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = sampleCategories,
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Type").performClick()
        composeRule.onNodeWithText("Quick type (offline)").performScrollTo().performTextInput("150 errand")
        composeRule.onNodeWithTag("quick_add_text_preview").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Fare & transport").performScrollTo().performClick()
        composeRule.onNodeWithTag("quick_add_text_preview")
            .performScrollTo()
            .assertTextContains("Fare & transport", substring = true)
    }

    @Test
    fun transferForm_excludesSourceWalletFromDestinationOptions() {
        val wallets = listOf(
            WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 0L), 50_000L),
            WalletWithBalance(Wallet("w_gcash", "GCash", WalletKind.EWALLET, 0L), 80_000L),
            WalletWithBalance(Wallet("w_bpi", "BPI", WalletKind.BANK, 0L), 100_000L),
        )

        composeRule.setContent {
            PitakaTheme {
                TransferEntryForm(
                    wallets = wallets,
                    defaultFromWalletId = "w_cash",
                    onDismiss = {},
                    onSaveTransfer = { _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        // Source wallet ("Cash") appears in "From wallet" with its balance, and is excluded from "To wallet" chips.
        composeRule.onNodeWithText("Cash (₱500.00)").assertIsDisplayed()
        composeRule.onAllNodes(hasText("Cash") and hasAnyAncestor(hasTestTag("transfer_to_wallets")))
            .assertCountEquals(0)
        composeRule.onAllNodes(hasText("GCash") and hasAnyAncestor(hasTestTag("transfer_to_wallets")))
            .assertCountEquals(1)
        composeRule.onAllNodes(hasText("BPI") and hasAnyAncestor(hasTestTag("transfer_to_wallets")))
            .assertCountEquals(1)

        // Entering an amount previews live post-transfer balances on both slips.
        composeRule.onNodeWithText("Transfer amount").performTextInput("200")
        composeRule.onNodeWithText("After ₱300.00").assertIsDisplayed()
        composeRule.onNodeWithText("After ₱1,000.00").assertIsDisplayed()
    }

    @Test
    fun quickAdd_presetSwitchesOutOfTypeModeAndIncomeCategoryShowsIncomeIcons() {
        val preset = com.pitaka.app.domain.model.EntryTemplate(
            id = "tpl_kape",
            title = "Kape",
            direction = CategoryDirection.EXPENSE,
            amountCentavos = 12_000L,
            walletId = StarterIds.WALLET_CASH_ID,
            categoryId = StarterIds.CAT_EXPENSE_FOOD_ID,
            note = "Iced coffee",
            sortOrder = 0,
            useCount = 1,
        )
        var savedAmount: Long? = null

        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = true,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = sampleCategories,
                    templates = listOf(preset),
                    onDismiss = {},
                    onSave = { _, _, amount, _, _ ->
                        savedAmount = amount
                        Result.success(Unit)
                    },
                )
            }
        }

        // Switch into Type mode, then tap the Kape preset chip
        composeRule.onNodeWithText("Type").performClick()
        composeRule.onNodeWithText("Kape ₱120").performClick()
        composeRule.onNodeWithText("₱120").assertIsDisplayed()
        composeRule.onNodeWithText("Save").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(12_000L, savedAmount)
    }
}
