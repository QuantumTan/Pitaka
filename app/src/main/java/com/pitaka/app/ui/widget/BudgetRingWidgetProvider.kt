package com.pitaka.app.ui.widget

import android.content.Context
import android.widget.RemoteViews
import com.pitaka.app.R
import kotlin.math.abs

data class BudgetRingModel(
    val totalPlannedCentavos: Long,
    val totalSpentCentavos: Long,
) {
    val hasBudget: Boolean
        get() = totalPlannedCentavos > 0L

    val fraction: Float
        get() = if (totalPlannedCentavos > 0L) {
            totalSpentCentavos.toFloat() / totalPlannedCentavos.toFloat()
        } else {
            0f
        }

    val remainingCentavos: Long
        get() = totalPlannedCentavos - totalSpentCentavos
}

class BudgetRingWidgetProvider : BasePitakaWidgetProvider<BudgetRingModel>() {

    override val lockedRequestCode: Int = 2901

    override suspend fun loadData(context: Context, loader: WidgetDataLoader): BudgetRingModel {
        val budget = loader.loadBudgetOverview()
        val planned = budget.overallCapCentavos ?: budget.totalPlannedCentavos
        val spent = if (budget.overallCapCentavos != null) {
            budget.totalPeriodExpenseCentavos
        } else {
            budget.totalBudgetedSpentCentavos
        }
        return BudgetRingModel(
            totalPlannedCentavos = planned,
            totalSpentCentavos = spent,
        )
    }

    override fun buildViews(
        context: Context,
        data: BudgetRingModel,
        size: WidgetSizeDp,
    ): RemoteViews = render(context, data)

    internal fun render(context: Context, data: BudgetRingModel): RemoteViews {
        val tone = WidgetFormat.budgetTone(data.fraction)
        val ringBitmap = WidgetBitmaps.renderBudgetRing(
            context = context,
            fraction = if (data.hasBudget) data.fraction else 0f,
            tone = tone,
        )
        val percentLabel = if (data.hasBudget) WidgetFormat.percentText(data.fraction) else "0%"
        val subtitle = when {
            !data.hasBudget -> context.getString(R.string.widget_budget_empty)
            data.remainingCentavos >= 0L -> "${WidgetFormat.wholePeso(data.remainingCentavos)} left"
            else -> "${WidgetFormat.wholePeso(abs(data.remainingCentavos))} over plan"
        }

        return RemoteViews(context.packageName, R.layout.widget_budget_ring).apply {
            setImageViewBitmap(R.id.widget_budget_ring_image, ringBitmap)
            setTextViewText(R.id.widget_budget_percent, percentLabel)
            setTextViewText(R.id.widget_budget_subtitle, subtitle)
            setContentDescription(R.id.widget_budget_ring_image, "Monthly budget $percentLabel, $subtitle")
            setOnClickPendingIntent(R.id.widget_root, WidgetIntents.openBudgets(context, 2902))
        }
    }
}
