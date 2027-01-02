package com.pitaka.app.domain.usecase

import com.pitaka.app.data.repository.ChallengeRepository
import com.pitaka.app.data.repository.TransactionRepository

sealed interface UndoAction {
    data class DeleteTransaction(val transactionId: String) : UndoAction
    data class DeleteKkbExpense(val transactionId: String, val debtId: String) : UndoAction
    data class DeleteTransferGroup(val transferGroupId: String) : UndoAction
    data class RestoreDeletedEntry(val snapshotId: String) : UndoAction
    data class RestoreArchivedTransaction(val transactionId: String) : UndoAction
    data class RestoreArchivedTransferGroup(val transferGroupId: String) : UndoAction
    data class RevertChallengeSlip(
        val slipId: String,
        val linkedTransferGroupId: String?,
    ) : UndoAction
}

class PerformUndoUseCase(
    private val transactionRepository: TransactionRepository,
    private val challengeRepository: ChallengeRepository? = null,
    private val onChallengeSlipReverted: () -> Unit = {},
) {
    suspend operator fun invoke(action: UndoAction) {
        when (action) {
            is UndoAction.DeleteTransaction -> transactionRepository.deleteTransaction(action.transactionId)
            is UndoAction.DeleteKkbExpense -> transactionRepository.deleteKkbExpense(
                transactionId = action.transactionId,
                debtId = action.debtId,
            )
            is UndoAction.DeleteTransferGroup -> transactionRepository.deleteTransferGroup(action.transferGroupId)
            is UndoAction.RestoreDeletedEntry -> transactionRepository.restoreDeletedEntry(action.snapshotId)
            is UndoAction.RestoreArchivedTransaction -> transactionRepository.restoreArchivedTransaction(action.transactionId)
            is UndoAction.RestoreArchivedTransferGroup -> transactionRepository.restoreArchivedTransferGroup(action.transferGroupId)
            is UndoAction.RevertChallengeSlip -> {
                challengeRepository?.revertLoggedSlip(
                    slipId = action.slipId,
                    linkedTransferGroupId = action.linkedTransferGroupId,
                )
                onChallengeSlipReverted()
            }
        }
    }
}
