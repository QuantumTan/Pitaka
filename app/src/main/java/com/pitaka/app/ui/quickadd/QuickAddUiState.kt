package com.pitaka.app.ui.quickadd

import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryBudgetProgress
import com.pitaka.app.domain.model.EntryTemplate
import com.pitaka.app.domain.model.StarterIds
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance

data class QuickAddUiState(
    val wallets: List<WalletWithBalance> = emptyList(),
    val lastUsedWalletId: String? = null,
    val expenseCategories: List<Category> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val expenseTemplates: List<EntryTemplate> = emptyList(),
    val incomeTemplates: List<EntryTemplate> = emptyList(),
    val budgetsByCategoryId: Map<String, CategoryBudgetProgress> = emptyMap(),
) {
    val defaultWalletId: String?
        get() = resolveDefaultWalletId(wallets, lastUsedWalletId)
}

internal fun resolveDefaultWalletId(
    wallets: List<WalletWithBalance>,
    lastUsedWalletId: String?,
): String? {
    val everydayWallets = wallets.filter { it.wallet.kind != WalletKind.SAVINGS }
    return lastUsedWalletId?.takeIf { id -> wallets.any { it.wallet.id == id } }
        ?: wallets.firstOrNull { it.wallet.id == StarterIds.WALLET_CASH_ID }?.wallet?.id
        ?: everydayWallets.firstOrNull()?.wallet?.id
        ?: wallets.firstOrNull()?.wallet?.id
}
