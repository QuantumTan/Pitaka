package com.pitaka.app.ui.widget

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.pitaka.app.R
import com.pitaka.app.domain.model.DebtDirection

data class UtangLedgerModel(
    val owedToMeCentavos: Long,
    val iOweCentavos: Long,
) {
    val allSettled: Boolean
        get() = owedToMeCentavos <= 0L && iOweCentavos <= 0L
}

class UtangLedgerWidgetProvider : BasePitakaWidgetProvider<UtangLedgerModel>() {

    override val lockedRequestCode: Int = 2501

    override suspend fun loadData(context: Context, loader: WidgetDataLoader): UtangLedgerModel {
        val debts = loader.loadDebts()
        val owedToMe = debts
            .filter { it.debt.direction == DebtDirection.OWED_TO_ME }
            .sumOf { it.remainingCentavos }
        val iOwe = debts
            .filter { it.debt.direction == DebtDirection.I_OWE }
            .sumOf { it.remainingCentavos }
        return UtangLedgerModel(
            owedToMeCentavos = owedToMe,
            iOweCentavos = iOwe,
        )
    }

    override fun buildViews(
        context: Context,
        data: UtangLedgerModel,
        size: WidgetSizeDp,
    ): RemoteViews = render(context, data)

    internal fun render(context: Context, data: UtangLedgerModel): RemoteViews {
        val settled = data.allSettled
        return RemoteViews(context.packageName, R.layout.widget_utang).apply {
            setViewVisibility(R.id.widget_utang_active_group, if (settled) View.GONE else View.VISIBLE)
            setViewVisibility(R.id.widget_utang_settled_group, if (settled) View.VISIBLE else View.GONE)
            if (!settled) {
                val owedText = WidgetFormat.wholePeso(data.owedToMeCentavos)
                val iOweText = WidgetFormat.wholePeso(data.iOweCentavos)
                setTextViewText(R.id.widget_utang_owed_to_me, owedText)
                setTextViewText(R.id.widget_utang_i_owe, iOweText)
                setContentDescription(R.id.widget_utang_owed_to_me, "Owed to you $owedText")
                setContentDescription(R.id.widget_utang_i_owe, "You owe $iOweText")
            }
            setOnClickPendingIntent(R.id.widget_root, WidgetIntents.openUtang(context, 2502))
        }
    }
}
