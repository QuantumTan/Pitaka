package com.pitaka.app.ui.dues

import com.pitaka.app.domain.model.BillOccurrenceItem
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.DebtPayment
import com.pitaka.app.domain.model.DebtWithBalance
import com.pitaka.app.domain.model.Person
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.quickadd.resolveDefaultWalletId

data class DuesUiState(
    val billOccurrences: List<BillOccurrenceItem> = emptyList(),
    val debts: List<DebtWithBalance> = emptyList(),
    val people: List<Person> = emptyList(),
    val wallets: List<WalletWithBalance> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val lastUsedWalletId: String? = null,
    val paymentsByDebtId: Map<String, List<DebtPayment>> = emptyMap(),
) {
    val defaultWalletId: String?
        get() = resolveDefaultWalletId(wallets, lastUsedWalletId)
}
