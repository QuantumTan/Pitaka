package com.pitaka.app.ui.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.pitaka.app.MainActivity

object WidgetIntents {
    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    private fun baseIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

    fun openHome(context: Context, requestCode: Int = 2001): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            baseIntent(context).putExtra(MainActivity.EXTRA_START_TAB, "HOME"),
            FLAGS,
        )

    fun openQuickAdd(context: Context, requestCode: Int = 2002): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            baseIntent(context)
                .putExtra(MainActivity.EXTRA_START_TAB, "HOME")
                .putExtra(MainActivity.EXTRA_OPEN_QUICK_ADD, true),
            FLAGS,
        )

    fun openLedger(context: Context, requestCode: Int = 2003): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            baseIntent(context).putExtra(MainActivity.EXTRA_START_TAB, "LEDGER"),
            FLAGS,
        )

    fun openAlkansya(context: Context, requestCode: Int = 2004): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            baseIntent(context).putExtra(MainActivity.EXTRA_START_TAB, "SAVINGS"),
            FLAGS,
        )

    fun openTimeline(context: Context, requestCode: Int = 2005): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            baseIntent(context)
                .putExtra(MainActivity.EXTRA_START_TAB, "PLAN")
                .putExtra(MainActivity.EXTRA_DUES_SECTION, "TIMELINE"),
            FLAGS,
        )

    fun openBills(context: Context, requestCode: Int = 2006): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            baseIntent(context)
                .putExtra(MainActivity.EXTRA_START_TAB, "PLAN")
                .putExtra(MainActivity.EXTRA_DUES_SECTION, "BILLS"),
            FLAGS,
        )

    fun openUtang(context: Context, requestCode: Int = 2007): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            baseIntent(context)
                .putExtra(MainActivity.EXTRA_START_TAB, "PLAN")
                .putExtra(MainActivity.EXTRA_DUES_SECTION, "UTANG"),
            FLAGS,
        )

    fun openBudgets(context: Context, requestCode: Int = 2008): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            baseIntent(context)
                .putExtra(MainActivity.EXTRA_START_TAB, "PLAN")
                .putExtra(MainActivity.EXTRA_PLAN_SECTION, "BUDGETS"),
            FLAGS,
        )

    fun openStats(context: Context, requestCode: Int = 2009): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            baseIntent(context).putExtra(MainActivity.EXTRA_START_TAB, "STATS"),
            FLAGS,
        )
}
