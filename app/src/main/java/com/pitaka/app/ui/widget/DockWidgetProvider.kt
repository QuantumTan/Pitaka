package com.pitaka.app.ui.widget

import android.content.Context
import android.widget.RemoteViews
import com.pitaka.app.R

class DockWidgetProvider : BasePitakaWidgetProvider<Unit>() {

    override val requiresUnlock: Boolean = false
    override val lockedRequestCode: Int = 3000

    override suspend fun loadData(context: Context, loader: WidgetDataLoader) = Unit

    override fun buildViews(
        context: Context,
        data: Unit,
        size: WidgetSizeDp,
    ): RemoteViews = render(context)

    internal fun render(context: Context): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_dock).apply {
            setOnClickPendingIntent(R.id.widget_dock_add, WidgetIntents.openQuickAdd(context, 3001))
            setOnClickPendingIntent(R.id.widget_dock_ledger, WidgetIntents.openLedger(context, 3002))
            setOnClickPendingIntent(R.id.widget_dock_bills, WidgetIntents.openBills(context, 3003))
            setOnClickPendingIntent(R.id.widget_dock_alkansya, WidgetIntents.openAlkansya(context, 3004))
        }
}
