package com.pitaka.app.ui.widget

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.pitaka.app.R
import com.pitaka.app.domain.calculator.CheckInDayStatus
import com.pitaka.app.domain.calculator.LoggingStreakSummary

data class StreakWidgetModel(
    val summary: LoggingStreakSummary,
)

class StreakWidgetProvider : BasePitakaWidgetProvider<StreakWidgetModel>() {

    override val lockedRequestCode: Int = 2601

    override suspend fun loadData(context: Context, loader: WidgetDataLoader): StreakWidgetModel {
        val home = loader.loadHomeOverview(recentLimit = 1)
        return StreakWidgetModel(summary = home.loggingStreak)
    }

    override fun buildViews(
        context: Context,
        data: StreakWidgetModel,
        size: WidgetSizeDp,
    ): RemoteViews = render(context, data, size)

    internal fun render(
        context: Context,
        data: StreakWidgetModel,
        size: WidgetSizeDp,
    ): RemoteViews {
        val summary = data.summary
        val dotIds = listOf(
            R.id.widget_streak_dot_0,
            R.id.widget_streak_dot_1,
            R.id.widget_streak_dot_2,
            R.id.widget_streak_dot_3,
            R.id.widget_streak_dot_4,
            R.id.widget_streak_dot_5,
            R.id.widget_streak_dot_6,
        )
        val showSubtitle = size.minHeightDp >= 95 || summary.currentStreakDays == 0
        val subtitle = when {
            summary.currentStreakDays == 0 -> context.getString(R.string.widget_streak_empty)
            summary.checkedInToday -> "Checked in today"
            else -> "Tap to log today"
        }

        return RemoteViews(context.packageName, R.layout.widget_streak).apply {
            setTextViewText(R.id.widget_streak_count, summary.currentStreakDays.toString())
            setTextViewText(
                R.id.widget_streak_label,
                if (summary.currentStreakDays == 1) "day streak" else context.getString(R.string.widget_streak_label),
            )
            setContentDescription(
                R.id.widget_streak_dots,
                "${summary.activeDaysLast7} of 7 days checked in",
            )

            dotIds.forEachIndexed { index, viewId ->
                val slot = summary.last7Days.getOrNull(index)
                val drawableRes = when {
                    slot == null -> R.drawable.widget_dot_empty
                    slot.status == CheckInDayStatus.LOGGED -> R.drawable.widget_dot_filled
                    slot.status == CheckInDayStatus.NO_SPEND -> R.drawable.widget_dot_nospend
                    slot.isToday -> R.drawable.widget_dot_today
                    else -> R.drawable.widget_dot_empty
                }
                setImageViewResource(viewId, drawableRes)
            }

            setViewVisibility(R.id.widget_streak_subtitle, if (showSubtitle) View.VISIBLE else View.GONE)
            setTextViewText(R.id.widget_streak_subtitle, subtitle)

            val tapIntent = if (summary.checkedInToday) {
                WidgetIntents.openHome(context, 2602)
            } else {
                WidgetIntents.openQuickAdd(context, 2603)
            }
            setOnClickPendingIntent(R.id.widget_root, tapIntent)
        }
    }
}
