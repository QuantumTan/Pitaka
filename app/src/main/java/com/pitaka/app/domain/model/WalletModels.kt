package com.pitaka.app.domain.model

object StarterIds {
    const val WALLET_CASH_ID = "wallet_cash"
    const val WALLET_GCASH_ID = "wallet_gcash"
    const val WALLET_SAVINGS_ID = "wallet_savings"

    const val CAT_EXPENSE_FOOD_ID = "cat_exp_food"
    const val CAT_EXPENSE_FARE_ID = "cat_exp_fare"
    const val CAT_EXPENSE_SCHOOL_ID = "cat_exp_school"
    const val CAT_EXPENSE_LOAD_ID = "cat_exp_load"
    const val CAT_EXPENSE_BILLS_ID = "cat_exp_bills"
    const val CAT_EXPENSE_PERSONAL_ID = "cat_exp_personal"
    const val CAT_EXPENSE_OTHER_ID = "cat_exp_other"
    const val CAT_EXPENSE_TRANSFER_FEES_ID = "cat_exp_transfer_fees"

    const val CAT_INCOME_ALLOWANCE_ID = "cat_inc_allowance"
    const val CAT_INCOME_SALARY_ID = "cat_inc_salary"
    const val CAT_INCOME_SIDELINE_ID = "cat_inc_sideline"
    const val CAT_INCOME_GIFT_ID = "cat_inc_gift"
    const val CAT_INCOME_OTHER_ID = "cat_inc_other"
}

data class Wallet(
    val id: String,
    val name: String,
    val kind: WalletKind,
    val openingBalanceCentavos: Long,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val excludeFromTotal: Boolean = false,
    val creditLimitCentavos: Long? = null,
    val statementDayOfMonth: Int? = null,
    val dueDayOfMonth: Int? = null,
)

data class WalletWithBalance(
    val wallet: Wallet,
    val balanceCentavos: Long,
) {
    val isCreditCard: Boolean
        get() = wallet.kind == WalletKind.CREDIT_CARD

    /** Amount currently owed on a credit card wallet (>= 0). */
    val creditOwedCentavos: Long
        get() = if (isCreditCard) (-balanceCentavos).coerceAtLeast(0L) else 0L

    /** Remaining credit limit available on a credit card wallet when a limit is configured. */
    val availableCreditCentavos: Long?
        get() = if (isCreditCard) {
            wallet.creditLimitCentavos?.let { limit -> (limit - creditOwedCentavos).coerceAtLeast(0L) }
        } else {
            null
        }

    /** Utilization ratio in [0f, 1.5f] when a positive credit limit is configured. */
    val creditUtilizationFraction: Float?
        get() = if (isCreditCard) {
            val limit = wallet.creditLimitCentavos
            if (limit != null && limit > 0L) {
                (creditOwedCentavos.toFloat() / limit.toFloat()).coerceIn(0f, 1.5f)
            } else {
                null
            }
        } else {
            null
        }
}

data class Category(
    val id: String,
    val name: String,
    val direction: CategoryDirection,
    val iconKey: String,
    val isSystem: Boolean = false,
    val sortOrder: Int = 0,
)
