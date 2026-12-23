package com.pitaka.app.ui.widget

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.pitaka.app.R
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.TransactionType
import java.time.Instant
import java.time.LocalDate

data class ResiboEntryItem(
    val title: String,
    val amountCentavos: Long,
)

data class ResiboModel(
    val date: LocalDate,
    val todaySpentCentavos: Long,
    val entries: List<ResiboEntryItem>,
)

class ResiboWidgetProvider : BasePitakaWidgetProvider<ResiboModel>() {

    override val lockedRequestCode: Int = 2201

    override suspend fun loadData(context: Context, loader: WidgetDataLoader): ResiboModel {
        val home = loader.loadHomeOverview(recentLimit = 12)
        val todayEntries = home.recentTransactions
            .filter { tx ->
                tx.type == TransactionType.EXPENSE &&
                    Instant.ofEpochMilli(tx.occurredAtMillis).atZone(loader.zoneId).toLocalDate() == loader.today
            }
            .take(3)
            .map { tx ->
                val label = tx.note.trim().ifEmpty { tx.categoryName ?: tx.walletName }
                ResiboEntryItem(title = label, amountCentavos = tx.amountCentavos)
            }
        return ResiboModel(
            date = loader.today,
            todaySpentCentavos = home.todaySummary.expenseCentavos,
            entries = todayEntries,
        )
    }

    override fun buildViews(
        context: Context,
        data: ResiboModel,
        size: WidgetSizeDp,
    ): RemoteViews = render(context, data)

    internal fun render(context: Context, data: ResiboModel): RemoteViews {
        val rowIds = listOf(
            Triple(R.id.widget_resibo_row_1, R.id.widget_resibo_item_1, R.id.widget_resibo_amount_1),
            Triple(R.id.widget_resibo_row_2, R.id.widget_resibo_item_2, R.id.widget_resibo_amount_2),
            Triple(R.id.widget_resibo_row_3, R.id.widget_resibo_item_3, R.id.widget_resibo_amount_3),
        )
        val totalFormatted = Money.formatPhp(data.todaySpentCentavos)
        val hasEntries = data.entries.isNotEmpty()

        return RemoteViews(context.packageName, R.layout.widget_resibo).apply {
            setTextViewText(R.id.widget_resibo_date, WidgetFormat.shortDate(data.date))
            setTextViewText(R.id.widget_resibo_total, totalFormatted)
            setContentDescription(R.id.widget_resibo_total, "Spent today $totalFormatted")
            setViewVisibility(R.id.widget_resibo_empty, if (hasEntries) View.GONE else View.VISIBLE)

            rowIds.forEachIndexed { index, (rowId, itemId, amountId) ->
                val entry = data.entries.getOrNull(index)
                if (entry != null) {
                    setViewVisibility(rowId, View.VISIBLE)
                    setTextViewText(itemId, entry.title)
                    setTextViewText(amountId, Money.formatPhp(entry.amountCentavos))
                } else {
                    setViewVisibility(rowId, View.GONE)
                }
            }

            val tapIntent = if (hasEntries) {
                WidgetIntents.openLedger(context, 2202)
            } else {
                WidgetIntents.openQuickAdd(context, 2203)
            }
            setOnClickPendingIntent(R.id.widget_root, tapIntent)
        }
    }
}
