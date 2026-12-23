package com.pitaka.app.ui.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent

object PitakaWidgets {
    val allProviders: List<Class<out AppWidgetProvider>> = listOf(
        PitakaQuickWidgetProvider::class.java,
        PesoGlanceWidgetProvider::class.java,
        ResiboWidgetProvider::class.java,
        AlkansyaWidgetProvider::class.java,
        KwadernoDuesWidgetProvider::class.java,
        UtangLedgerWidgetProvider::class.java,
        StreakWidgetProvider::class.java,
        SweldoWidgetProvider::class.java,
        LinggoBarsWidgetProvider::class.java,
        BudgetRingWidgetProvider::class.java,
        DockWidgetProvider::class.java,
    )

    fun requestUpdateAll(context: Context) {
        runCatching {
            val manager = AppWidgetManager.getInstance(context)
            for (providerClass in allProviders) {
                val component = ComponentName(context, providerClass)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    val intent = Intent(context, providerClass).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    context.sendBroadcast(intent)
                }
            }
        }
    }
}
