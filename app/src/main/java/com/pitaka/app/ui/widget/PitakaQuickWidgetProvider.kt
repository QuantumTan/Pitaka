package com.pitaka.app.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.pitaka.app.MainActivity
import com.pitaka.app.PitakaApplication
import com.pitaka.app.R
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/**
 * Lightweight, offline-only Android home-screen widget showing Everyday balance,
 * Today's spending, and a 1-tap "+ Add" shortcut directly into Quick Add.
 * Automatically masks balances when App Lock is enabled.
 */
class PitakaQuickWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val snapshot = loadWidgetSnapshot(context)
                for (widgetId in appWidgetIds) {
                    val views = buildRemoteViews(context, snapshot)
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } catch (_: Throwable) {
                // Keep previous widget state on transient background errors.
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun loadWidgetSnapshot(context: Context): WidgetSnapshot {
        val app = context.applicationContext as? PitakaApplication
            ?: return WidgetSnapshot("₱0.00", "Today: ₱0.00", false)
        val container = app.container
        val appLockOn = container.settingsRepository.appLockEnabled.value
        if (appLockOn) {
            return WidgetSnapshot(
                everydayText = "₱ ••••••",
                todayText = "Locked, tap to open",
                masked = true,
            )
        }
        val wallets = container.walletRepository.observeWalletBalances().first()
        val everydayCentavos = wallets
            .filter { !it.wallet.excludeFromTotal && it.wallet.kind != WalletKind.SAVINGS && it.wallet.kind != WalletKind.CREDIT_CARD }
            .sumOf { it.balanceCentavos }

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val startMillis = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val todayRecords = container.transactionRepository
            .observeTransactionsInRange(startMillis, endMillis)
            .first()
        val todaySpent = todayRecords
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { it.amountCentavos }

        val todayLabel = if (todaySpent > 0L) {
            "Today: ${Money.formatPhp(todaySpent)} spent"
        } else {
            "No gastos yet today"
        }
        return WidgetSnapshot(
            everydayText = Money.formatPhp(everydayCentavos),
            todayText = todayLabel,
            masked = false,
        )
    }

    private fun buildRemoteViews(
        context: Context,
        snapshot: WidgetSnapshot,
    ): RemoteViews {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            context,
            1001,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val quickAddIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_START_TAB, "HOME")
            putExtra(MainActivity.EXTRA_OPEN_QUICK_ADD, true)
        }
        val quickAddPending = PendingIntent.getActivity(
            context,
            1002,
            quickAddIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return RemoteViews(context.packageName, R.layout.widget_pitaka_quick).apply {
            setTextViewText(R.id.widget_everyday_balance, snapshot.everydayText)
            setContentDescription(
                R.id.widget_everyday_balance,
                if (snapshot.masked) "Amount hidden" else snapshot.everydayText,
            )
            setTextViewText(R.id.widget_today_summary, snapshot.todayText)
            setOnClickPendingIntent(R.id.widget_root, openAppPending)
            setOnClickPendingIntent(R.id.widget_add_button, quickAddPending)
        }
    }

    private data class WidgetSnapshot(
        val everydayText: String,
        val todayText: String,
        val masked: Boolean,
    )

    companion object {
        fun requestUpdate(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, PitakaQuickWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    val intent = Intent(context, PitakaQuickWidgetProvider::class.java).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    context.sendBroadcast(intent)
                }
            }
        }
    }
}
