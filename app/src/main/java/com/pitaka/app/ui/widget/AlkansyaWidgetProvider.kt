package com.pitaka.app.ui.widget

import android.content.Context
import android.widget.RemoteViews
import com.pitaka.app.R
import com.pitaka.app.domain.calculator.Money

data class AlkansyaModel(
    val goalName: String?,
    val allocatedCentavos: Long,
    val targetCentavos: Long?,
    val progressFraction: Float,
)

class AlkansyaWidgetProvider : BasePitakaWidgetProvider<AlkansyaModel>() {

    override val lockedRequestCode: Int = 2301

    override suspend fun loadData(context: Context, loader: WidgetDataLoader): AlkansyaModel {
        val savings = loader.loadSavingsOverview()
        val topGoal = WidgetFormat.topSavingsGoal(savings)
        if (topGoal == null) {
            return AlkansyaModel(
                goalName = null,
                allocatedCentavos = savings.totalSavingsCentavos,
                targetCentavos = null,
                progressFraction = 0f,
            )
        }
        return AlkansyaModel(
            goalName = topGoal.goal.name,
            allocatedCentavos = topGoal.allocatedCentavos,
            targetCentavos = topGoal.goal.targetCentavos,
            progressFraction = topGoal.progressFraction ?: if (topGoal.allocatedCentavos > 0L) 0.35f else 0f,
        )
    }

    override fun buildViews(
        context: Context,
        data: AlkansyaModel,
        size: WidgetSizeDp,
    ): RemoteViews = render(context, data)

    internal fun render(context: Context, data: AlkansyaModel): RemoteViews {
        val vesselBitmap = WidgetBitmaps.renderAlkansyaVessel(
            context = context,
            fillFraction = data.progressFraction,
        )
        val title = data.goalName ?: context.getString(R.string.widget_alkansya_label)
        val progressText = when {
            data.goalName == null -> context.getString(R.string.widget_alkansya_empty)
            data.targetCentavos != null && data.targetCentavos > 0L -> {
                val pct = WidgetFormat.percentText(data.progressFraction)
                "$pct of ${WidgetFormat.compactPeso(data.targetCentavos)}"
            }
            else -> "${Money.formatPhp(data.allocatedCentavos)} saved"
        }
        val a11y = if (data.goalName != null) {
            "Alkansya: ${data.goalName}, $progressText"
        } else {
            context.getString(R.string.widget_alkansya_empty)
        }

        return RemoteViews(context.packageName, R.layout.widget_alkansya).apply {
            setImageViewBitmap(R.id.widget_alkansya_vessel, vesselBitmap)
            setContentDescription(R.id.widget_alkansya_vessel, a11y)
            setTextViewText(R.id.widget_alkansya_name, title)
            setTextViewText(R.id.widget_alkansya_progress, progressText)
            setOnClickPendingIntent(R.id.widget_root, WidgetIntents.openAlkansya(context, 2302))
        }
    }
}
