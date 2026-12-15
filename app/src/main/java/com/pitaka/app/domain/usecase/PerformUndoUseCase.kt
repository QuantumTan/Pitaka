package com.pitaka.app.domain.usecase

import com.pitaka.app.data.repository.TransactionRepository

sealed interface UndoAction {
    data class DeleteTransaction(val transactionId: String) : UndoAction
    data class DeleteTransferGroup(val transferGroupId: String) : UndoAction
}

class PerformUndoUseCase(
    private val transactionRepository: TransactionRepository,
) {
    suspend operator fun invoke(action: UndoAction) {
        when (action) {
            is UndoAction.DeleteTransaction -> transactionRepository.deleteTransaction(action.transactionId)
            is UndoAction.DeleteTransferGroup -> transactionRepository.deleteTransferGroup(action.transferGroupId)
        }
    }
}
