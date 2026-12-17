package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.Wallet
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class OfflineEntryParserTest {

    private val wallets = listOf(
        WalletWithBalance(Wallet("w_cash", "Cash", WalletKind.CASH, 0L, false, 0), 50_000L),
        WalletWithBalance(Wallet("w_gcash", "GCash", WalletKind.EWALLET, 0L, false, 1), 100_000L),
        WalletWithBalance(Wallet("w_bpi", "BPI", WalletKind.BANK, 0L, false, 2), 500_000L),
    )

    private val expenseCategories = listOf(
        Category("c_food", "Food", CategoryDirection.EXPENSE, "restaurant", false, 0),
        Category("c_fare", "Fare & transport", CategoryDirection.EXPENSE, "directions_bus", false, 1),
        Category("c_load", "Load & data", CategoryDirection.EXPENSE, "smartphone", false, 2),
        Category("c_bills", "Bills & utilities", CategoryDirection.EXPENSE, "receipt_long", false, 3),
    )

    private val incomeCategories = listOf(
        Category("c_salary", "Salary", CategoryDirection.INCOME, "payments", false, 0),
        Category("c_allowance", "Allowance", CategoryDirection.INCOME, "account_balance_wallet", false, 1),
    )

    private val today = LocalDate.of(2026, 12, 16)

    @Test
    fun parsesTaglishCoffeeExpenseWithWallet() {
        val result = OfflineEntryParser.parse(
            input = "kape 120 gcash",
            wallets = wallets,
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories,
            defaultWalletId = "w_cash",
            today = today,
        )
        assertEquals(12_000L, result.amountCentavos)
        assertEquals(CategoryDirection.EXPENSE, result.direction)
        assertEquals("w_gcash", result.walletId)
        assertEquals("c_food", result.categoryId)
        assertEquals(today, result.date)
        assertEquals("kape", result.note)
    }

    @Test
    fun parsesExpressionAmountAndYesterday() {
        val result = OfflineEntryParser.parse(
            input = "pamasahe 35+15 kahapon",
            wallets = wallets,
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories,
            defaultWalletId = "w_cash",
            today = today,
        )
        assertEquals(5_000L, result.amountCentavos)
        assertEquals("c_fare", result.categoryId)
        assertEquals("w_cash", result.walletId)
        assertEquals(today.minusDays(1), result.date)
        assertEquals("pamasahe", result.note)
    }

    @Test
    fun parsesShorthandThousandsIncome() {
        val result = OfflineEntryParser.parse(
            input = "sweldo 15k bpi",
            wallets = wallets,
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories,
            defaultWalletId = "w_cash",
            today = today,
        )
        assertEquals(1_500_000L, result.amountCentavos)
        assertEquals(CategoryDirection.INCOME, result.direction)
        assertEquals("c_salary", result.categoryId)
        assertEquals("w_bpi", result.walletId)
        assertEquals("sweldo", result.note)
    }

    @Test
    fun avoidsFalseSubstringIncomeMatchesOnCommonExpenseWords() {
        val withSideline = incomeCategories + Category(
            "c_sideline",
            "Sideline",
            CategoryDirection.INCOME,
            "work_outline",
            false,
            2,
        )

        val allDayCoffee = OfflineEntryParser.parse(
            input = "all day coffee 150",
            wallets = wallets,
            expenseCategories = expenseCategories,
            incomeCategories = withSideline,
            defaultWalletId = "w_cash",
            today = today,
        )
        assertEquals(CategoryDirection.EXPENSE, allDayCoffee.direction)
        assertEquals("c_food", allDayCoffee.categoryId)
        assertEquals(15_000L, allDayCoffee.amountCentavos)

        val sideDish = OfflineEntryParser.parse(
            input = "side dish 80",
            wallets = wallets,
            expenseCategories = expenseCategories,
            incomeCategories = withSideline,
            defaultWalletId = "w_cash",
            today = today,
        )
        assertEquals(CategoryDirection.EXPENSE, sideDish.direction)
        assertEquals(8_000L, sideDish.amountCentavos)
    }

    @Test
    fun parsesKiloShorthandInsideArithmeticExpressions() {
        val result = OfflineEntryParser.parse(
            input = "rent 1.5k+500 gcash",
            wallets = wallets,
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories,
            defaultWalletId = "w_cash",
            today = today,
        )
        assertEquals(200_000L, result.amountCentavos)
        assertEquals(CategoryDirection.EXPENSE, result.direction)
        assertEquals("c_bills", result.categoryId)
        assertEquals("w_gcash", result.walletId)
    }
}
