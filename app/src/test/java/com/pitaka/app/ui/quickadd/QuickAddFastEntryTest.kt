package com.pitaka.app.ui.quickadd

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.data.local.model.CategoryDirection
import com.pitaka.app.data.local.model.WalletKind
import com.pitaka.app.domain.WalletWithBalance
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class QuickAddFastEntryTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleWallets = listOf(
        WalletWithBalance(
            wallet = WalletEntity(
                id = StarterDataSeeder.WALLET_CASH_ID,
                name = "Cash",
                kind = WalletKind.CASH,
                openingBalanceCentavos = 100_000L,
            ),
            balanceCentavos = 100_000L,
        ),
    )

    private val sampleCategories = listOf(
        CategoryEntity(StarterDataSeeder.CAT_EXPENSE_FOOD_ID, "Food", CategoryDirection.EXPENSE, "restaurant", false, 0),
        CategoryEntity(StarterDataSeeder.CAT_EXPENSE_FARE_ID, "Fare & transport", CategoryDirection.EXPENSE, "directions_bus", false, 1),
        CategoryEntity(StarterDataSeeder.CAT_EXPENSE_LOAD_ID, "Load & data", CategoryDirection.EXPENSE, "smartphone", false, 3),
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
                    defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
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
        composeRule.onNodeWithText("8").performClick()
        composeRule.onNodeWithText("5").performClick()
        composeRule.onNodeWithText("Save").performClick()

        // Save must be blocked with a clear message, and typed amount "₱85" must remain intact
        assertNull(savedAmountCentavos)
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Pick a category to save.").assertIsDisplayed()
        composeRule.onNodeWithText("₱85").assertIsDisplayed()

        // Now tap a category and tap Save -> succeeds with the preserved ₱85 amount
        composeRule.onNodeWithText("Fare & transport").performClick()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()

        assertEquals(StarterDataSeeder.CAT_EXPENSE_FARE_ID, savedCategoryId)
        assertEquals(8_500L, savedAmountCentavos)
        assertEquals(1, dismissCount)
    }

    @Test
    fun quickAdd_preservesExpressionAmountWhenCategoryMissing_andIncomeAlsoStartsUnselected() {
        var savedCount = 0
        val incomeCategories = listOf(
            CategoryEntity(StarterDataSeeder.CAT_INCOME_ALLOWANCE_ID, "Allowance", CategoryDirection.INCOME, "wallet", false, 0),
            CategoryEntity(StarterDataSeeder.CAT_INCOME_SALARY_ID, "Salary", CategoryDirection.INCOME, "payments", false, 1),
        )

        composeRule.setContent {
            PitakaTheme {
                FastEntryForm(
                    isExpense = false,
                    wallets = sampleWallets,
                    defaultWalletId = StarterDataSeeder.WALLET_CASH_ID,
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
        composeRule.onNodeWithText("4").performClick()
        composeRule.onNodeWithText("5").performClick()
        composeRule.onNodeWithText("+").performClick()
        composeRule.onNodeWithText("4").performClick()
        composeRule.onNodeWithText("0").performClick()
        composeRule.onNodeWithText("Save").performClick()

        assertEquals(0, savedCount)
        composeRule.onNodeWithText("Pick a category to save.").assertIsDisplayed()
        composeRule.onNodeWithText("₱45+40").assertIsDisplayed()
        composeRule.onNodeWithText("= ₱85.00").assertIsDisplayed()
    }
}
