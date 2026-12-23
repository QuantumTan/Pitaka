package com.pitaka.app.ui.widget

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.pitaka.app.R
import com.pitaka.app.domain.model.DailySpendPoint

data class LinggoBarsModel(
    val points: List<DailySpendPoint>,
) {
    val totalCentavos: Long
        get() = points.sumOf { it.expenseCentavos }
}

class LinggoBarsWidgetProvider : BasePitakaWidgetProvider<LinggoBarsModel>() {

    override val lockedRequestCode: Int = 2801

    override suspend fun loadData(context: Context, loader: WidgetDataLoader): LinggoBarsModel {
        val home = loader.loadHomeOverview(recentLimit = 1)
        return LinggoBarsModel(points = home.last7DaysSpend)
    }

    override fun buildViews(
        context: Context,
        data: LinggoBarsModel,
        size: WidgetSizeDp,
    ): RemoteViews = render(context, data)

    internal fun render(context: Context, data: LinggoBarsModel): RemoteViews {
        val total = data.totalCentavos
        val totalText = WidgetFormat.wholePeso(total)
        val hasSpend = total > 0L
        val barsBitmap = WidgetBitmaps.renderWeekBars(context = context, points = data.points)

        return RemoteViews(context.packageName, R.layout.widget_linggo_bars).apply {
            setTextViewText(R.id.widget_linggo_total, totalText)
            setImageViewBitmap(R.id.widget_linggo_bars_image, barsBitmap)
            setContentDescription(R.id.widget_linggo_bars_image, "This week $totalText spent")
            setViewVisibility(R.id.widget_linggo_empty, if (hasSpend) View.GONE else View.VISIBLE)
            setOnClickPendingIntent(R.id.widget_root, WidgetIntents.openStats(context, 2802))
        }
    }
}
