package com.pitaka.app.data.local

import androidx.room.withTransaction
import com.pitaka.app.data.local.entity.CategoryEntity
import com.pitaka.app.data.local.entity.WalletEntity
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.WalletKind

object StarterDataSeeder {
    const val WALLET_CASH_ID = StarterIds.WALLET_CASH_ID
    const val WALLET_GCASH_ID = StarterIds.WALLET_GCASH_ID
    const val WALLET_SAVINGS_ID = StarterIds.WALLET_SAVINGS_ID

    const val CAT_EXPENSE_FOOD_ID = StarterIds.CAT_EXPENSE_FOOD_ID
    const val CAT_EXPENSE_FARE_ID = StarterIds.CAT_EXPENSE_FARE_ID
    const val CAT_EXPENSE_SCHOOL_ID = StarterIds.CAT_EXPENSE_SCHOOL_ID
    const val CAT_EXPENSE_LOAD_ID = StarterIds.CAT_EXPENSE_LOAD_ID
    const val CAT_EXPENSE_BILLS_ID = StarterIds.CAT_EXPENSE_BILLS_ID
    const val CAT_EXPENSE_PERSONAL_ID = StarterIds.CAT_EXPENSE_PERSONAL_ID
    const val CAT_EXPENSE_OTHER_ID = StarterIds.CAT_EXPENSE_OTHER_ID
    const val CAT_EXPENSE_TRANSFER_FEES_ID = StarterIds.CAT_EXPENSE_TRANSFER_FEES_ID

    const val CAT_INCOME_ALLOWANCE_ID = StarterIds.CAT_INCOME_ALLOWANCE_ID
    const val CAT_INCOME_SALARY_ID = StarterIds.CAT_INCOME_SALARY_ID
    const val CAT_INCOME_SIDELINE_ID = StarterIds.CAT_INCOME_SIDELINE_ID
    const val CAT_INCOME_GIFT_ID = StarterIds.CAT_INCOME_GIFT_ID
    const val CAT_INCOME_OTHER_ID = StarterIds.CAT_INCOME_OTHER_ID

    private val starterWallets = listOf(
        WalletEntity(
            id = WALLET_CASH_ID,
            name = "Cash",
            kind = WalletKind.CASH,
            openingBalanceCentavos = 0L,
            isArchived = false,
            sortOrder = 0,
        ),
        WalletEntity(
            id = WALLET_GCASH_ID,
            name = "GCash",
            kind = WalletKind.EWALLET,
            openingBalanceCentavos = 0L,
            isArchived = false,
            sortOrder = 1,
        ),
        WalletEntity(
            id = WALLET_SAVINGS_ID,
            name = "Savings",
            kind = WalletKind.SAVINGS,
            openingBalanceCentavos = 0L,
            isArchived = false,
            sortOrder = 2,
        ),
    )

    private val starterCategories = listOf(
        CategoryEntity(CAT_EXPENSE_FOOD_ID, "Food", CategoryDirection.EXPENSE, "restaurant", false, 0),
        CategoryEntity(CAT_EXPENSE_FARE_ID, "Fare & transport", CategoryDirection.EXPENSE, "directions_bus", false, 1),
        CategoryEntity(CAT_EXPENSE_SCHOOL_ID, "School & supplies", CategoryDirection.EXPENSE, "school", false, 2),
        CategoryEntity(CAT_EXPENSE_LOAD_ID, "Load & data", CategoryDirection.EXPENSE, "smartphone", false, 3),
        CategoryEntity(CAT_EXPENSE_BILLS_ID, "Bills & utilities", CategoryDirection.EXPENSE, "receipt_long", false, 4),
        CategoryEntity(CAT_EXPENSE_PERSONAL_ID, "Personal", CategoryDirection.EXPENSE, "shopping_bag", false, 5),
        CategoryEntity(CAT_EXPENSE_OTHER_ID, "Other expense", CategoryDirection.EXPENSE, "more_horiz", false, 6),
        CategoryEntity(CAT_EXPENSE_TRANSFER_FEES_ID, "Transfer fees", CategoryDirection.EXPENSE, "swap_horiz", true, 99),
        CategoryEntity(CAT_INCOME_ALLOWANCE_ID, "Allowance", CategoryDirection.INCOME, "account_balance_wallet", false, 0),
        CategoryEntity(CAT_INCOME_SALARY_ID, "Salary", CategoryDirection.INCOME, "payments", false, 1),
        CategoryEntity(CAT_INCOME_SIDELINE_ID, "Sideline", CategoryDirection.INCOME, "work_outline", false, 2),
        CategoryEntity(CAT_INCOME_GIFT_ID, "Gift", CategoryDirection.INCOME, "card_giftcard", false, 3),
        CategoryEntity(CAT_INCOME_OTHER_ID, "Other income", CategoryDirection.INCOME, "add_circle_outline", false, 4),
    )

    suspend fun seedIfNeeded(
        database: PitakaDatabase,
        preferences: PitakaPreferences? = null,
    ) {
        if (preferences != null) {
            if (preferences.isStarterDataSeeded()) {
                database.withTransaction {
                    database.categoryDao().insertIgnore(starterCategories.filter { it.isSystem })
                }
                return
            }
            database.withTransaction {
                database.walletDao().insertIgnore(starterWallets)
                database.categoryDao().insertIgnore(starterCategories)
            }
            preferences.markStarterDataSeeded()
            return
        }

        database.withTransaction {
            val isFreshDatabase = database.walletDao().getAll().isEmpty() &&
                database.categoryDao().getAll().isEmpty()
            if (isFreshDatabase) {
                database.walletDao().insertIgnore(starterWallets)
                database.categoryDao().insertIgnore(starterCategories)
            } else {
                database.categoryDao().insertIgnore(starterCategories.filter { it.isSystem })
            }
        }
    }
}
