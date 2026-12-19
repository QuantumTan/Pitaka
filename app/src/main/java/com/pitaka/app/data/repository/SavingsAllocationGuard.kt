package com.pitaka.app.data.repository

import com.pitaka.app.data.local.dao.DebtDao
import com.pitaka.app.data.local.dao.SavingsGoalDao
import com.pitaka.app.data.local.dao.WalletDao
import com.pitaka.app.domain.model.DebtStatus
import com.pitaka.app.domain.model.SavingsGoalOverAllocatedException
import com.pitaka.app.domain.model.WalletKind

/**
 * Shared transactional invariants invoked inside a Room `withTransaction` block
 * so multi-table money mutations stay strictly atomic across repositories.
 */
internal class SavingsAllocationGuard(
    private val walletDao: WalletDao,
    private val savingsGoalDao: SavingsGoalDao,
) {
    suspend fun assertWithinBalance(walletId: String) {
        val wallet = walletDao.getById(walletId) ?: return
        if (wallet.kind != WalletKind.SAVINGS) return
        val balance = walletDao.getBalanceCentavos(walletId) ?: 0L
        val totalAllocated = savingsGoalDao.getTotalAllocatedInWalletCentavos(walletId)
        if (totalAllocated > 0L && totalAllocated > balance) {
            throw SavingsGoalOverAllocatedException(
                walletName = wallet.name,
                walletBalanceCentavos = balance,
                totalAllocatedCentavos = totalAllocated,
            )
        }
    }
}

internal suspend fun deleteDebtPaymentInTransaction(
    debtDao: DebtDao,
    paymentId: String,
) {
    val payment = debtDao.getPaymentById(paymentId) ?: return
    debtDao.deletePaymentById(paymentId)
    val debt = debtDao.getDebtById(payment.debtId) ?: return
    val remaining = debt.principalCentavos - debtDao.getTotalPaidCentavos(debt.id)
    val updatedStatus = if (remaining <= 0L) DebtStatus.SETTLED else DebtStatus.OPEN
    debtDao.updateDebtStatus(debt.id, updatedStatus)
}
