package com.pitaka.app.ui.widget

import android.content.Context
import android.widget.RemoteViews
import com.pitaka.app.R
import com.pitaka.app.domain.calculator.Money

data class PesoGlanceModel(
    val everydayCentavos: Long,
    val todaySpentCentavos: Long,
)

class PesoGlanceWidgetProvider : BasePitakaWidgetProvider<PesoGlanceModel>() {

    override val lockedRequestCode: Int = 2101

    override suspend fun loadData(context: Context, loader: WidgetDataLoader): PesoGlanceModel {
        val home = loader.loadHomeOverview(recentLimit = 1)
        return PesoGlanceModel(
            everydayCentavos = home.overview.everydayTotalCentavos,
            todaySpentCentavos = home.todaySummary.expenseCentavos,
        )
    }

    override fun buildViews(
        context: Context,
        data: PesoGlanceModel,
        size: WidgetSizeDp,
    ): RemoteViews = render(context, data, size)

    internal fun render(
        context: Context,
        data: PesoGlanceModel,
        size: WidgetSizeDp,
    ): RemoteViews {
        val isMedium = size.minHeightDp >= 95 || size.minWidthDp >= 190
        val layoutRes = if (isMedium) {
            R.layout.widget_peso_glance_medium
        } else {
            R.layout.widget_peso_glance_small
        }
        val balanceText = if (size.minWidthDp < 150) {
            WidgetFormat.compactPeso(data.everydayCentavos)
        } else {
            Money.formatPhp(data.everydayCentavos)
        }
        val fullBalance = Money.formatPhp(data.everydayCentavos)

        return RemoteViews(context.packageName, layoutRes).apply {
            setTextViewText(R.id.widget_peso_balance, balanceText)
            setContentDescription(R.id.widget_peso_balance, "Everyday balance $fullBalance")
            if (isMedium) {
                val todayText = if (data.todaySpentCentavos > 0L) {
                    "${Money.formatPhp(data.todaySpentCentavos)} spent today"
                } else {
                    context.getString(R.string.widget_empty_today)
                }
                setTextViewText(R.id.widget_peso_today, todayText)
            }
            setOnClickPendingIntent(R.id.widget_root, WidgetIntents.openHome(context, 2102))
        }
    }
}
