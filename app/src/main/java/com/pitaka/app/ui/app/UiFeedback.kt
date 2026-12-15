package com.pitaka.app.ui.app

import com.pitaka.app.domain.usecase.UndoAction
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

data class PrintedReceiptSlip(
    val id: Long,
    val title: String,
    val subtitle: String,
    val amountText: String,
    val isPositive: Boolean = false,
)

sealed interface FeedbackEvent {
    data class ShowMessage(
        val message: String,
        val undoAction: UndoAction? = null,
        val receiptSlip: PrintedReceiptSlip? = null,
    ) : FeedbackEvent
}

/**
 * Process-scoped event channel allowing any feature ViewModel to post a confirmation message,
 * printed receipt slip, or undoable action to the root shell without coupling screens together.
 */
class UiFeedbackBus {
    private val _events = Channel<FeedbackEvent>(Channel.BUFFERED)
    val events: Flow<FeedbackEvent> = _events.receiveAsFlow()

    suspend fun emit(
        message: String,
        undoAction: UndoAction? = null,
        receiptSlip: PrintedReceiptSlip? = null,
    ) {
        _events.send(
            FeedbackEvent.ShowMessage(
                message = message,
                undoAction = undoAction,
                receiptSlip = receiptSlip,
            ),
        )
    }

    fun tryEmit(
        message: String,
        undoAction: UndoAction? = null,
        receiptSlip: PrintedReceiptSlip? = null,
    ) {
        _events.trySend(
            FeedbackEvent.ShowMessage(
                message = message,
                undoAction = undoAction,
                receiptSlip = receiptSlip,
            ),
        )
    }
}
