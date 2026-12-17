package com.pitaka.app.ui.app

import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.ui.dues.BillsUtangSection

data class NotificationNavTarget(
    val tab: PitakaTab? = null,
    val duesSection: BillsUtangSection? = null,
    val debtDirection: DebtDirection? = null,
    val openQuickAdd: Boolean = false,
    val openInsights: Boolean = false,
)
