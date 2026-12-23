package com.pitaka.app.ui.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.widget.RemoteViews
import com.pitaka.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class WidgetSizeDp(
    val minWidthDp: Int,
    val minHeightDp: Int,
)

abstract class BasePitakaWidgetProvider<T> : AppWidgetProvider() {

    protected open val requiresUnlock: Boolean = true
    protected open val lockedRequestCode: Int = 2099

    protected abstract suspend fun loadData(context: Context, loader: WidgetDataLoader): T

    protected abstract fun buildViews(context: Context, data: T, size: WidgetSizeDp): RemoteViews

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        updateWidgets(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    private fun updateWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val loader = WidgetDataLoader.from(context)
                val locked = requiresUnlock && (loader?.isLocked() == true)
                val data = if (!locked && loader != null) loadData(context, loader) else null
                for (widgetId in appWidgetIds) {
                    val options = appWidgetManager.getAppWidgetOptions(widgetId)
                    val size = WidgetSizeDp(
                        minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180),
                        minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110),
                    )
                    val views = when {
                        locked -> buildLockedViews(context)
                        data != null -> buildViews(context, data, size)
                        else -> continue
                    }
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } catch (_: Throwable) {
                // Keep last good widget state on transient background errors.
            } finally {
                pendingResult.finish()
            }
        }
    }

    protected fun buildLockedViews(context: Context): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_locked).apply {
            setContentDescription(R.id.widget_locked_amount, "Amount hidden")
            setOnClickPendingIntent(
                R.id.widget_root,
                WidgetIntents.openHome(context, lockedRequestCode),
            )
        }
}
