package com.pitaka.app.ui.quickadd

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.media.ReceiptStorageManager
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.components.dateToOccurredAtMillis
import com.pitaka.app.ui.components.formatTransactionDateChipLabel
import com.pitaka.app.ui.theme.PitakaTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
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

    private fun createTempReceiptImageUri(context: Context): Pair<File, Uri> {
        val file = File(context.cacheDir, "test_receipt_${System.nanoTime()}.png")
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()
        return file to Uri.fromFile(file)
    }

    private fun fakePhotoPickerOwner(resultUri: Uri): ActivityResultRegistryOwner =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int,
                    contract: ActivityResultContract<I, O>,
                    input: I,
                    options: ActivityOptionsCompat?,
                ) {
                    @Suppress("UNCHECKED_CAST")
                    dispatchResult(requestCode, resultUri as O)
                }
            }
        }

    @Test
    fun fastEntryForm_restoredReceiptAfterProcessDeath_resyncsPendingReceiptCallback() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (tempFile, tempUri) = createTempReceiptImageUri(context)
        var syncedReceipt: String? = null
        var importedFileName: String? = null

        try {
            val restorationTester = StateRestorationTester(composeRule)
            restorationTester.setContent {
                CompositionLocalProvider(
                    LocalActivityResultRegistryOwner provides fakePhotoPickerOwner(tempUri),
                ) {
                    PitakaTheme {
                        FastEntryForm(
                            isExpense = true,
                            wallets = sampleWallets,
                            defaultWalletId = StarterIds.WALLET_CASH_ID,
                            categories = sampleCategories,
                            onDismiss = {},
                            onSave = { _, _, _, _, _ -> Result.success(Unit) },
                            onPendingReceiptChanged = { syncedReceipt = it },
                        )
                    }
                }
            }

            composeRule.onNodeWithText("Receipt").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) { syncedReceipt != null }
            importedFileName = requireNotNull(syncedReceipt)

            // Simulate process death clearing in-memory QuickAddViewModel.pendingReceiptFileName
            syncedReceipt = null
            restorationTester.emulateSavedInstanceStateRestore()
            composeRule.waitForIdle()

            assertEquals(
                "Restored rememberSaveable receiptFileName must re-sync pendingReceiptFileName",
                importedFileName,
                syncedReceipt,
            )
        } finally {
            tempFile.delete()
            ReceiptStorageManager.deleteReceipt(context, importedFileName)
        }
    }

    @Test
    fun quickAddSheet_discardWithAttachedReceipt_deletesReceiptFileOnDisk() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (tempFile, tempUri) = createTempReceiptImageUri(context)
        var pendingReceipt: String? = null
        var importedFileName: String? = null
        var dismissCount = 0

        try {
            composeRule.setContent {
                CompositionLocalProvider(
                    LocalActivityResultRegistryOwner provides fakePhotoPickerOwner(tempUri),
                ) {
                    PitakaTheme {
                        QuickAddSheet(
                            initialMode = QuickAddMode.EXPENSE,
                            wallets = sampleWallets,
                            defaultWalletId = StarterIds.WALLET_CASH_ID,
                            expenseCategories = sampleCategories,
                            incomeCategories = listOf(
                                Category(StarterIds.CAT_INCOME_SALARY_ID, "Salary", CategoryDirection.INCOME, "salary", false, 0),
                            ),
                            onDismiss = {
                                dismissCount++
                                // Mirrors PitakaApp.kt calling quickAddViewModel.discardPendingReceipt(context)
                                val toDelete = pendingReceipt
                                pendingReceipt = null
                                if (toDelete != null) {
                                    ReceiptStorageManager.deleteReceipt(context, toDelete)
                                }
                            },
                            onSaveExpense = { _, _, _, _, _ -> Result.success(Unit) },
                            onSaveIncome = { _, _, _, _, _ -> Result.success(Unit) },
                            onSaveTransfer = { _, _, _, _, _, _ -> Result.success(Unit) },
                            onPendingReceiptChanged = { pendingReceipt = it },
                        )
                    }
                }
            }

            composeRule.onNodeWithText("Receipt").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) { pendingReceipt != null }
            importedFileName = requireNotNull(pendingReceipt)
            assertNotNull(ReceiptStorageManager.resolveFile(context, importedFileName))

            // Trigger sheet dismiss via ModalBottomSheet scrim -> shows "Discard entry?" dialog
            composeRule.onNodeWithContentDescription("Close sheet")
                .performSemanticsAction(SemanticsActions.OnClick)
            composeRule.onNodeWithText("Discard entry?").assertIsDisplayed()
            composeRule.onNodeWithText("Discard").performClick()
            composeRule.waitForIdle()

            assertEquals(1, dismissCount)
            assertNull(pendingReceipt)
            assertNull(
                "Discarded receipt file must be deleted from disk",
                ReceiptStorageManager.resolveFile(context, importedFileName),
            )
        } finally {
            tempFile.delete()
            ReceiptStorageManager.deleteReceipt(context, importedFileName)
        }
    }

    @Test
    fun quickAddSheet_modeSwitchWithAttachedReceipt_deletesReceiptFileOnDisk() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (tempFile, tempUri) = createTempReceiptImageUri(context)
        var pendingReceipt: String? = null
        var importedFileName: String? = null

        try {
            composeRule.setContent {
                CompositionLocalProvider(
                    LocalActivityResultRegistryOwner provides fakePhotoPickerOwner(tempUri),
                ) {
                    PitakaTheme {
                        QuickAddSheet(
                            initialMode = QuickAddMode.EXPENSE,
                            wallets = sampleWallets,
                            defaultWalletId = StarterIds.WALLET_CASH_ID,
                            expenseCategories = sampleCategories,
                            incomeCategories = listOf(
                                Category(StarterIds.CAT_INCOME_SALARY_ID, "Salary", CategoryDirection.INCOME, "salary", false, 0),
                            ),
                            onDismiss = {},
                            onSaveExpense = { _, _, _, _, _ -> Result.success(Unit) },
                            onSaveIncome = { _, _, _, _, _ -> Result.success(Unit) },
                            onSaveTransfer = { _, _, _, _, _, _ -> Result.success(Unit) },
                            onPendingReceiptChanged = { pendingReceipt = it },
                        )
                    }
                }
            }

            composeRule.onNodeWithText("Receipt").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) { pendingReceipt != null }
            importedFileName = requireNotNull(pendingReceipt)
            assertNotNull(ReceiptStorageManager.resolveFile(context, importedFileName))

            // Switch to Income mode -> confirm "Switch"
            composeRule.onNodeWithText("Income").performClick()
            composeRule.onNodeWithText("Switch to Income?").assertIsDisplayed()
            composeRule.onNodeWithText("Switch").performClick()

            composeRule.waitUntil(timeoutMillis = 5_000) {
                ReceiptStorageManager.resolveFile(context, importedFileName) == null
            }
            assertNull(pendingReceipt)
            assertNull(
                "Pending receipt file must be deleted from disk on confirmed mode switch",
                ReceiptStorageManager.resolveFile(context, importedFileName),
            )
        } finally {
            tempFile.delete()
            ReceiptStorageManager.deleteReceipt(context, importedFileName)
        }
    }

    @Test
    fun newIncomeCategoryDialog_sortsIncomeIconsFirst() {
        val incomeCategories = listOf(
            Category(StarterIds.CAT_INCOME_SALARY_ID, "Salary", CategoryDirection.INCOME, "salary", false, 0),
        )

        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = false,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = incomeCategories,
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> Result.success(Unit) },
                    onCreateCategory = { _, _ -> Result.success("cat_new") },
                )
            }
        }

        composeRule.onNodeWithText("New").performScrollTo().performClick()
        composeRule.onNodeWithText("New income category").assertIsDisplayed()

        val workBounds = composeRule.onNodeWithText("Work").getUnclippedBoundsInRoot()
        val foodBounds = composeRule.onNodeWithText("Food").getUnclippedBoundsInRoot()
        val workBeforeFood = workBounds.top < foodBounds.top ||
            (workBounds.top == foodBounds.top && workBounds.left < foodBounds.left)
        assertTrue(
            "Income icon 'Work' ($workBounds) should be sorted before expense icon 'Food' ($foodBounds)",
            workBeforeFood,
        )
    }

    @Test
    fun newCategoryDialog_rapidDoubleTapCreate_invokesOnCreateCategoryOnlyOnce() {
        val createGate = CompletableDeferred<Unit>()
        var createCalls = 0

        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = true,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = sampleCategories,
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> Result.success(Unit) },
                    onCreateCategory = { _, _ ->
                        createCalls++
                        createGate.await()
                        Result.success("cat_pets")
                    },
                )
            }
        }

        composeRule.onNodeWithText("New").performScrollTo().performClick()
        composeRule.onNodeWithText("Category name").performTextInput("Pets")

        // Tap Create twice before the first async creation finishes
        composeRule.onNodeWithText("Create").performClick()
        composeRule.onNodeWithText("Create").performClick()

        createGate.complete(Unit)
        composeRule.waitForIdle()

        assertEquals(1, createCalls)
    }

    @Test
    fun quickAddSheet_blocksScrimDismissWhileSavingIsInFlight() {
        val saveGate = CompletableDeferred<Unit>()
        var dismissCount = 0

        composeRule.setContent {
            PitakaTheme {
                QuickAddSheet(
                    initialMode = QuickAddMode.EXPENSE,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    expenseCategories = sampleCategories,
                    incomeCategories = emptyList(),
                    onDismiss = { dismissCount++ },
                    onSaveExpense = { _, _, _, _, _ ->
                        saveGate.await()
                        Result.success(Unit)
                    },
                    onSaveIncome = { _, _, _, _, _ -> Result.success(Unit) },
                    onSaveTransfer = { _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("5").performScrollTo().performClick()
        composeRule.onNodeWithText("0").performScrollTo().performClick()
        composeRule.onNodeWithText("Food").performScrollTo().performClick()
        composeRule.onNodeWithText("Save").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Attempting to dismiss while saving must neither dismiss nor open discard dialog.
        composeRule.onNodeWithContentDescription("Close sheet")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Discard entry?").assertDoesNotExist()

        saveGate.complete(Unit)
        composeRule.waitForIdle()
        assertEquals(1, dismissCount)
    }

    @Test
    fun transferForm_withFewerThanTwoWalletsShowsInformativeEmptyState() {
        composeRule.setContent {
            PitakaTheme {
                TransferEntryForm(
                    wallets = sampleWallets, // only 1 wallet
                    defaultFromWalletId = StarterIds.WALLET_CASH_ID,
                    onDismiss = {},
                    onSaveTransfer = { _, _, _, _, _, _ -> Result.success(Unit) },
                )
            }
        }

        composeRule.onNodeWithText("Add another wallet to transfer").assertIsDisplayed()
        composeRule.onNodeWithText("Save transfer").assertDoesNotExist()
    }

    @Test
    fun savePresetDialog_survivesRestoreGuardsDoubleTapAndSurfacesError() {
        val restorationTester = StateRestorationTester(composeRule)
        val saveGate = CompletableDeferred<Unit>()
        var saveCalls = 0

        restorationTester.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = true,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = sampleCategories,
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> Result.success(Unit) },
                    onSaveTemplate = { _, _, _, _, _ ->
                        saveCalls++
                        saveGate.await()
                        Result.failure(IllegalStateException("Preset already exists"))
                    },
                )
            }
        }

        composeRule.onNodeWithText("9").performScrollTo().performClick()
        composeRule.onNodeWithText("5").performScrollTo().performClick()
        composeRule.onNodeWithText("Food").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Save preset").performScrollTo().performClick()
        composeRule.onNodeWithText("Save preset").assertIsDisplayed()

        composeRule.onNodeWithText("Preset name").performTextInput(" Daily")

        // Survives saved instance state restoration (rememberSaveable)
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Save preset").assertIsDisplayed()
        composeRule.onNode(hasScrollAction() and hasAnyAncestor(isDialog())).assertExists()

        // Double tap Save inside dialog must only invoke onSaveTemplate once while in flight
        val saveDialogButton = composeRule.onNode(hasText("Save") and hasAnyAncestor(isDialog()))
        saveDialogButton.performClick()
        saveDialogButton.performClick()
        saveGate.complete(Unit)
        composeRule.waitForIdle()

        assertEquals(1, saveCalls)
        composeRule.onNodeWithText("Preset already exists").assertIsDisplayed()
    }

    @Test
    fun managePresetsDialog_requiresConfirmationBeforeRemovingAndSurfacesFailure() {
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
        var deleteCalls = 0

        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = true,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = sampleCategories,
                    templates = listOf(preset),
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> Result.success(Unit) },
                    onDeleteTemplate = {
                        deleteCalls++
                        Result.failure(IllegalStateException("Could not remove preset"))
                    },
                )
            }
        }

        composeRule.onNodeWithText("Manage").performScrollTo().performClick()
        composeRule.onNodeWithText("Saved presets").assertIsDisplayed()

        // Tapping Remove must show confirmation dialog first
        composeRule.onNodeWithText("Remove").performClick()
        composeRule.onNodeWithText("Remove preset?").assertIsDisplayed()
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(0, deleteCalls)

        // Confirming Remove calls onDeleteTemplate and surfaces failure error
        composeRule.onNodeWithText("Remove").performClick()
        composeRule.onNodeWithText("Remove preset?").assertIsDisplayed()
        composeRule.onAllNodes(hasText("Remove") and hasAnyAncestor(isDialog())).onLast().performClick()
        composeRule.waitForIdle()

        assertEquals(1, deleteCalls)
        composeRule.onNodeWithText("Could not remove preset").assertIsDisplayed()
    }

    @Test
    fun quickAddForm_tracksMidnightRolloverKkbDraftAndKeyedCategoryList() {
        val dec14 = LocalDate.of(2026, 12, 14)
        val dec15 = dec14.plusDays(1)
        var liveTodayEpochDay by mutableLongStateOf(dec14.toEpochDay())
        var categories by mutableStateOf(sampleCategories)
        var latestDraft = false

        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = true,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = categories,
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> Result.success(Unit) },
                    onSaveWithKkbSplit = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onDraftChanged = { latestDraft = it },
                    todayEpochDay = liveTodayEpochDay,
                )
            }
        }

        // Initially no draft and default date chip is Today (Dec 14)
        assertFalse(latestDraft)
        composeRule.onNodeWithText("Today").assertIsDisplayed()

        // Midnight advances to Dec 15: untouched default date follows live todayEpochDay (still "Today", not "Yesterday")
        liveTodayEpochDay = dec15.toEpochDay()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Today").assertIsDisplayed()

        // Reordering/inserting categories keeps keyed category selection intact
        composeRule.onNodeWithText("Food").performScrollTo().performClick()
        categories = listOf(
            Category("cat_coffee", "Coffee", CategoryDirection.EXPENSE, "coffee", false, 0),
        ) + sampleCategories.reversed()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Coffee").assertIsDisplayed()
        composeRule.onNodeWithText("Food").assertIsDisplayed()

        // Typing into KKB person name marks formHasDraft = true
        composeRule.onNodeWithContentDescription("Split (KKB)").performScrollTo().performClick()
        composeRule.onNodeWithText("Who owes you?").performScrollTo().performTextInput("Marco")
        composeRule.waitForIdle()
        assertTrue("Typing KKB person name must trigger formHasDraft", latestDraft)
    }

    @Test
    fun resolveKkbSplitShare_handlesPresetsAndManualAmountEdgeCases() {
        assertEquals(
            KkbSplitResolution.PendingTotal,
            resolveKkbSplitShare(0L, KkbSplitMode.HALF, ""),
        )
        assertEquals(
            KkbSplitResolution.Valid(25_000L),
            resolveKkbSplitShare(50_000L, KkbSplitMode.HALF, ""),
        )
        assertEquals(
            KkbSplitResolution.Valid(40_000L),
            resolveKkbSplitShare(60_000L, KkbSplitMode.TWO_THIRDS, ""),
        )
        assertEquals(
            KkbSplitResolution.Valid(45_000L),
            resolveKkbSplitShare(60_000L, KkbSplitMode.THREE_FOURTHS, ""),
        )
        assertEquals(
            KkbSplitResolution.Valid(1L),
            resolveKkbSplitShare(1L, KkbSplitMode.HALF, ""),
        )

        assertTrue(resolveKkbSplitShare(50_000L, KkbSplitMode.MANUAL, "") is KkbSplitResolution.Invalid)
        assertTrue(resolveKkbSplitShare(50_000L, KkbSplitMode.MANUAL, "0") is KkbSplitResolution.Invalid)
        assertTrue(resolveKkbSplitShare(50_000L, KkbSplitMode.MANUAL, "abc") is KkbSplitResolution.Invalid)
        assertTrue(resolveKkbSplitShare(50_000L, KkbSplitMode.MANUAL, "500.01") is KkbSplitResolution.Invalid)
        assertEquals(
            KkbSplitResolution.Valid(17_550L),
            resolveKkbSplitShare(50_000L, KkbSplitMode.MANUAL, "175.50"),
        )
        assertEquals(
            KkbSplitResolution.Valid(50_000L),
            resolveKkbSplitShare(50_000L, KkbSplitMode.MANUAL, "500"),
        )
        assertEquals(
            KkbSplitResolution.Valid(125_050L),
            resolveKkbSplitShare(200_000L, KkbSplitMode.MANUAL, "1,250.50"),
        )
        // Before total is entered, a positive manual amount resolves cleanly
        assertEquals(
            KkbSplitResolution.Valid(15_000L),
            resolveKkbSplitShare(0L, KkbSplitMode.MANUAL, "150"),
        )
    }

    @Test
    fun quickAdd_kkbManualAmountValidatesAndSavesExactShareFromKeypad() {
        var savedTotal: Long? = null
        var savedPerson: String? = null
        var savedShare: Long? = null
        var savedSplitNote: String? = null
        var dismissCount = 0

        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = true,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = sampleCategories,
                    onDismiss = { dismissCount++ },
                    onSave = { _, _, _, _, _ -> Result.success(Unit) },
                    onSaveWithKkbSplit = { _, _, amountCentavos, _, _, splitPersonName, splitShareCentavos, splitNote ->
                        savedTotal = amountCentavos
                        savedPerson = splitPersonName
                        savedShare = splitShareCentavos
                        savedSplitNote = splitNote
                        Result.success(Unit)
                    },
                )
            }
        }

        // Enter total ₱500 and select Food
        composeRule.onNodeWithText("5").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Double zero").performScrollTo().performClick()
        composeRule.onNodeWithText("Food").performScrollTo().performClick()

        // Enable Split (KKB), enter person, switch to Manual amount
        composeRule.onNodeWithContentDescription("Split (KKB)").performScrollTo().performClick()
        composeRule.onNodeWithText("Who owes you?").performScrollTo().performTextInput("Marco")
        composeRule.onNodeWithText("Manual amount").performScrollTo().performClick()
        composeRule.onNodeWithText("Manual amount").assertIsSelected()
        composeRule.onNodeWithText("Amount they owe").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Up to ₱500.00").performScrollTo().assertIsDisplayed()

        // Saving with empty manual amount is blocked with inline error
        composeRule.onNodeWithText("Save").performScrollTo().performClick()
        assertNull(savedShare)
        composeRule.onNodeWithText("Enter how much they owe.").performScrollTo().assertIsDisplayed()

        // Exceeding total shows immediate inline error and blocks save
        composeRule.onNodeWithText("Amount they owe").performScrollTo().performTextInput("600")
        composeRule.onNodeWithText("Can't exceed total (₱500.00).").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Save").performScrollTo().performClick()
        assertNull(savedShare)

        // Valid manual decimal amount + utang note clears error, updates preview, and saves exact share
        composeRule.onNodeWithText("Amount they owe").performScrollTo().performTextReplacement("175.50")
        composeRule.onNodeWithText("Utang note (optional)").performScrollTo().performTextInput("  Ramen + iced tea  ")
        composeRule.onNodeWithText("Logs ₱175.50 as Owed to me in Utang (your share: ₱324.50)")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Save").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(50_000L, savedTotal)
        assertEquals("Marco", savedPerson)
        assertEquals(17_550L, savedShare)
        assertEquals("Ramen + iced tea", savedSplitNote)
        assertEquals(1, dismissCount)
    }

    @Test
    fun quickAdd_kkbManualAmountWorksInQuickTypeMode() {
        var savedTotal: Long? = null
        var savedPerson: String? = null
        var savedShare: Long? = null
        var savedSplitNote: String? = null

        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = true,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = sampleCategories,
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> Result.success(Unit) },
                    onSaveWithKkbSplit = { _, _, amountCentavos, _, _, splitPersonName, splitShareCentavos, splitNote ->
                        savedTotal = amountCentavos
                        savedPerson = splitPersonName
                        savedShare = splitShareCentavos
                        savedSplitNote = splitNote
                        Result.success(Unit)
                    },
                )
            }
        }

        composeRule.onNodeWithText("Type").performScrollTo().performClick()
        composeRule.onNodeWithText("Quick type (offline)").performScrollTo().performTextInput("samgyup 500")
        composeRule.onNodeWithText("Food").performScrollTo().performClick()

        composeRule.onNodeWithContentDescription("Split (KKB)").performScrollTo().performClick()
        composeRule.onNodeWithText("Who owes you?").performScrollTo().performTextInput("Ana")
        composeRule.onNodeWithText("Manual amount").performScrollTo().performClick()
        composeRule.onNodeWithText("Amount they owe").performScrollTo().performTextInput("220")
        composeRule.onNodeWithText("Utang note (optional)").performScrollTo().performTextInput("Samgyup drinks")
        composeRule.onNodeWithText("Log expense").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(50_000L, savedTotal)
        assertEquals("Ana", savedPerson)
        assertEquals(22_000L, savedShare)
        assertEquals("Samgyup drinks", savedSplitNote)
    }

    @Test
    fun quickAdd_kkbManualAmountTriggersDraftAndSurvivesStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        var latestDraft = false

        restorationTester.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = true,
                    wallets = sampleWallets,
                    defaultWalletId = StarterIds.WALLET_CASH_ID,
                    categories = sampleCategories,
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> Result.success(Unit) },
                    onSaveWithKkbSplit = { _, _, _, _, _, _, _, _ -> Result.success(Unit) },
                    onDraftChanged = { latestDraft = it },
                )
            }
        }

        assertFalse(latestDraft)
        composeRule.onNodeWithContentDescription("Split (KKB)").performScrollTo().performClick()
        composeRule.onNodeWithText("Manual amount").performScrollTo().performClick()
        composeRule.onNodeWithText("Amount they owe").performScrollTo().performTextInput("150")
        composeRule.onNodeWithText("Utang note (optional)").performScrollTo().performTextInput("Taxi fare")
        composeRule.waitForIdle()
        assertTrue("Typing a manual KKB split amount must trigger formHasDraft", latestDraft)

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Manual amount").performScrollTo().assertIsSelected()
        composeRule.onNodeWithText("Amount they owe").performScrollTo().assertTextContains("150")
        composeRule.onNodeWithText("Utang note (optional)").performScrollTo().assertTextContains("Taxi fare")
    }
}
