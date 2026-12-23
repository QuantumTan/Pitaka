package com.pitaka.app.ui.widget

import android.content.Context
import android.widget.RemoteViews
import com.pitaka.app.R

data class SweldoModel(
    val daysUntilPayday: Long?,
    val projectedLeftCentavos: Long?,
)

class SweldoWidgetProvider : BasePitakaWidgetProvider<SweldoModel>() {

    override val lockedRequestCode: Int = 2701

    override suspend fun loadData(context: Context, loader: WidgetDataLoader): SweldoModel {
        val home = loader.loadHomeOverview(recentLimit = 1)
        val forecast = home.paydayForecast ?: return SweldoModel(null, null)
        return SweldoModel(
            daysUntilPayday = (forecast.nextPaydayEpochDay - loader.todayEpochDay).coerceAtLeast(0L),
            projectedLeftCentavos = forecast.projectedLeftBeforePaydayCentavos,
        )
    }

    override fun buildViews(
        context: Context,
        data: SweldoModel,
        size: WidgetSizeDp,
    ): RemoteViews = render(context, data)

    internal fun render(context: Context, data: SweldoModel): RemoteViews {
        val daysText = data.daysUntilPayday?.let { WidgetFormat.paydayHeadline(it) } ?: "Plan"
        val leftText = data.projectedLeftCentavos?.let { left ->
            "${WidgetFormat.wholePeso(left)} left after bills"
        } ?: context.getString(R.string.widget_sweldo_empty)

        return RemoteViews(context.packageName, R.layout.widget_sweldo).apply {
            setTextViewText(R.id.widget_sweldo_days, daysText)
            setTextViewText(R.id.widget_sweldo_left, leftText)
            setContentDescription(R.id.widget_sweldo_days, "Sweldo in $daysText, $leftText")
            setOnClickPendingIntent(R.id.widget_root, WidgetIntents.openTimeline(context, 2702))
        }
    }
}
