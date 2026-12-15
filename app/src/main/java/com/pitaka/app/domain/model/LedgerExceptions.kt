package com.pitaka.app.domain.model

import com.pitaka.app.domain.calculator.Money

class SavingsGoalOverAllocatedException(
    val walletName: String,
    val walletBalanceCentavos: Long,
    val totalAllocatedCentavos: Long,
) : IllegalStateException(
    "This change would leave $walletName (${Money.formatPhp(walletBalanceCentavos)}) below its allocated goals " +
        "(${Money.formatPhp(totalAllocatedCentavos)}) by " +
        "${Money.formatPhp(totalAllocatedCentavos - walletBalanceCentavos)}. " +
        "Reduce a goal first or choose a goal to withdraw from.",
) {
    val shortfallCentavos: Long = totalAllocatedCentavos - walletBalanceCentavos
}
