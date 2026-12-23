package com.pitaka.app.ui.widget

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.pitaka.app.R

data class KwadernoDueRow(
    val title: String,
    val amountCentavos: Long,
    val tag: DueTag,
)

data class KwadernoModel(
    val items: List<KwadernoDueRow>,
)

class KwadernoDuesWidgetProvider : BasePitakaWidgetProvider<KwadernoModel>() {

    override val lockedRequestCode: Int = 2401

    override suspend fun loadData(context: Context, loader: WidgetDataLoader): KwadernoModel {
        val home = loader.loadHomeOverview(recentLimit = 1)
        val dues = home.upcomingItems
            .filter { !it.isIncome }
            .sortedBy { it.dueEpochDay }
            .take(3)
            .map { item ->
                KwadernoDueRow(
                    title = item.title,
                    amountCentavos = item.amountCentavos,
                    tag = WidgetFormat.dueTag(item.dueEpochDay, loader.todayEpochDay),
                )
            }
        return KwadernoModel(items = dues)
    }

    override fun buildViews(
        context: Context,
        data: KwadernoModel,
        size: WidgetSizeDp,
    ): RemoteViews = render(context, data, size)

    internal fun render(
        context: Context,
        data: KwadernoModel,
        size: WidgetSizeDp,
    ): RemoteViews {
        val maxRows = if (size.minHeightDp >= 165) 3 else 2
        val visibleItems = data.items.take(maxRows)
        val hasItems = visibleItems.isNotEmpty()

        val rowSpecs = listOf(
            RowIds(R.id.widget_dues_row_1, R.id.widget_dues_title_1, R.id.widget_dues_amount_1, R.id.widget_dues_tag_1, null),
            RowIds(R.id.widget_dues_row_2, R.id.widget_dues_title_2, R.id.widget_dues_amount_2, R.id.widget_dues_tag_2, R.id.widget_dues_rule_1),
            RowIds(R.id.widget_dues_row_3, R.id.widget_dues_title_3, R.id.widget_dues_amount_3, R.id.widget_dues_tag_3, R.id.widget_dues_rule_2),
        )

        val overdueColor = ContextCompat.getColor(context, R.color.widget_negative)
        val soonColor = ContextCompat.getColor(context, R.color.widget_warning)

        return RemoteViews(context.packageName, R.layout.widget_kwaderno).apply {
            setViewVisibility(R.id.widget_dues_empty, if (hasItems) View.GONE else View.VISIBLE)

            rowSpecs.forEachIndexed { index, ids ->
                val row = visibleItems.getOrNull(index)
                if (row != null) {
                    setViewVisibility(ids.rowId, View.VISIBLE)
                    ids.ruleBeforeId?.let { setViewVisibility(it, View.VISIBLE) }
                    setTextViewText(ids.titleId, row.title)
                    setTextViewText(ids.amountId, WidgetFormat.wholePeso(row.amountCentavos))
                    setTextViewText(ids.tagId, row.tag.label)
                    val isOverdue = row.tag.tone == DueTagTone.OVERDUE
                    setInt(
                        ids.tagId,
                        "setBackgroundResource",
                        if (isOverdue) R.drawable.widget_tag_overdue else R.drawable.widget_tag_soon,
                    )
                    setTextColor(ids.tagId, if (isOverdue) overdueColor else soonColor)
                } else {
                    setViewVisibility(ids.rowId, View.GONE)
                    ids.ruleBeforeId?.let { setViewVisibility(it, View.GONE) }
                }
            }

            setOnClickPendingIntent(R.id.widget_root, WidgetIntents.openTimeline(context, 2402))
        }
    }

    private data class RowIds(
        val rowId: Int,
        val titleId: Int,
        val amountId: Int,
        val tagId: Int,
        val ruleBeforeId: Int?,
    )
}
