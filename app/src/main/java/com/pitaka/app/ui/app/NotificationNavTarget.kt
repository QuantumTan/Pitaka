package com.pitaka.app.ui.app

import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.ui.dues.BillsUtangSection
import com.pitaka.app.ui.plan.PlanSection
import com.pitaka.app.ui.plan.PlannedSubTab

data class NotificationNavTarget(
    val tab: PitakaTab? = null,
    val duesSection: BillsUtangSection? = null,
    val planSection: PlanSection? = null,
    val plannedSubTab: PlannedSubTab? = null,
    val debtDirection: DebtDirection? = null,
    val openQuickAdd: Boolean = false,
    val openInsights: Boolean = false,
    val openChallengeJar: Boolean = false,
    val challengeId: String? = null,
)
