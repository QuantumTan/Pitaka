package com.pitaka.app.ui.widget

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.R
import com.pitaka.app.domain.calculator.CheckInDaySlot
import com.pitaka.app.domain.calculator.CheckInDayStatus
import com.pitaka.app.domain.calculator.LoggingStreakSummary
import com.pitaka.app.domain.model.DailySpendPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class WidgetRenderTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun inflate(remoteViews: RemoteViews): View {
        val parent = FrameLayout(context)
        return remoteViews.apply(context, parent)
    }

    @Test
    fun pesoGlanceInflatesSmallAndMediumWithoutErrors() {
        val provider = PesoGlanceWidgetProvider()
        val model = PesoGlanceModel(everydayCentavos = 1_245_000L, todaySpentCentavos = 32_000L)

        val small = inflate(provider.render(context, model, WidgetSizeDp(120, 60)))
        assertEquals("₱12.5k", small.findViewById<TextView>(R.id.widget_peso_balance).text.toString())

        val medium = inflate(provider.render(context, model, WidgetSizeDp(220, 110)))
        assertEquals("₱12,450.00", medium.findViewById<TextView>(R.id.widget_peso_balance).text.toString())
        assertTrue(medium.findViewById<TextView>(R.id.widget_peso_today).text.toString().contains("320.00"))
    }

    @Test
    fun resiboInflatesEmptyAndPopulatedStates() {
        val provider = ResiboWidgetProvider()
        val date = LocalDate.of(2026, 12, 23)

        val emptyView = inflate(provider.render(context, ResiboModel(date, 0L, emptyList())))
        assertEquals(View.VISIBLE, emptyView.findViewById<View>(R.id.widget_resibo_empty).visibility)
        assertEquals(View.GONE, emptyView.findViewById<View>(R.id.widget_resibo_row_1).visibility)

        val populated = inflate(
            provider.render(
                context,
                ResiboModel(
                    date = date,
                    todaySpentCentavos = 48_600L,
                    entries = listOf(
                        ResiboEntryItem("Lunch", 18_900L),
                        ResiboEntryItem("Fare", 2_600L),
                    ),
                ),
            ),
        )
        assertEquals(View.GONE, populated.findViewById<View>(R.id.widget_resibo_empty).visibility)
        assertEquals(View.VISIBLE, populated.findViewById<View>(R.id.widget_resibo_row_1).visibility)
        assertEquals(View.VISIBLE, populated.findViewById<View>(R.id.widget_resibo_row_2).visibility)
        assertEquals(View.GONE, populated.findViewById<View>(R.id.widget_resibo_row_3).visibility)
    }

    @Test
    fun alkansyaInflatesEmptyAndGoalStates() {
        val provider = AlkansyaWidgetProvider()

        val emptyView = inflate(provider.render(context, AlkansyaModel(null, 0L, null, 0f)))
        assertEquals(
            context.getString(R.string.widget_alkansya_empty),
            emptyView.findViewById<TextView>(R.id.widget_alkansya_progress).text.toString(),
        )

        val goalView = inflate(provider.render(context, AlkansyaModel("Laptop fund", 1_860_000L, 3_000_000L, 0.62f)))
        assertEquals("Laptop fund", goalView.findViewById<TextView>(R.id.widget_alkansya_name).text.toString())
        assertTrue(goalView.findViewById<TextView>(R.id.widget_alkansya_progress).text.toString().startsWith("62%"))
    }

    @Test
    fun kwadernoDuesInflatesEmptyCompactAndTallStates() {
        val provider = KwadernoDuesWidgetProvider()

        val emptyView = inflate(provider.render(context, KwadernoModel(emptyList()), WidgetSizeDp(250, 110)))
        assertEquals(View.VISIBLE, emptyView.findViewById<View>(R.id.widget_dues_empty).visibility)

        val rows = listOf(
            KwadernoDueRow("Electric bill", 214_000L, DueTag("In 3 days", DueTagTone.SOON)),
            KwadernoDueRow("Internet", 150_000L, DueTag("Overdue", DueTagTone.OVERDUE)),
            KwadernoDueRow("Water", 45_000L, DueTag("In 7 days", DueTagTone.SOON)),
        )
        val compactView = inflate(provider.render(context, KwadernoModel(rows), WidgetSizeDp(250, 110)))
        assertEquals(View.VISIBLE, compactView.findViewById<View>(R.id.widget_dues_row_2).visibility)
        assertEquals(View.GONE, compactView.findViewById<View>(R.id.widget_dues_row_3).visibility)

        val tallView = inflate(provider.render(context, KwadernoModel(rows), WidgetSizeDp(250, 180)))
        assertEquals(View.VISIBLE, tallView.findViewById<View>(R.id.widget_dues_row_3).visibility)
    }

    @Test
    fun utangLedgerShowsBayadStampOnlyWhenSettled() {
        val provider = UtangLedgerWidgetProvider()

        val activeView = inflate(provider.render(context, UtangLedgerModel(owedToMeCentavos = 180_000L, iOweCentavos = 50_000L)))
        assertEquals(View.VISIBLE, activeView.findViewById<View>(R.id.widget_utang_active_group).visibility)
        assertEquals(View.GONE, activeView.findViewById<View>(R.id.widget_utang_settled_group).visibility)

        val settledView = inflate(provider.render(context, UtangLedgerModel(owedToMeCentavos = 0L, iOweCentavos = 0L)))
        assertEquals(View.GONE, settledView.findViewById<View>(R.id.widget_utang_active_group).visibility)
        assertEquals(View.VISIBLE, settledView.findViewById<View>(R.id.widget_utang_settled_group).visibility)
        assertEquals("BAYAD", settledView.findViewById<TextView>(R.id.widget_utang_bayad_stamp).text.toString())
    }

    @Test
    fun streakSweldoLinggoBudgetAndDockAllInflateCleanly() {
        val streakSummary = LoggingStreakSummary(
            currentStreakDays = 5,
            bestStreakDays = 10,
            activeDaysLast7 = 5,
            loggedToday = true,
            last7Days = (0L..6L).map { idx ->
                CheckInDaySlot(20_000L + idx, if (idx >= 2) CheckInDayStatus.LOGGED else CheckInDayStatus.OPEN, idx == 6L)
            },
        )
        val streakView = inflate(StreakWidgetProvider().render(context, StreakWidgetModel(streakSummary), WidgetSizeDp(160, 110)))
        assertEquals("5", streakView.findViewById<TextView>(R.id.widget_streak_count).text.toString())

        val sweldoView = inflate(SweldoWidgetProvider().render(context, SweldoModel(6L, 410_000L)))
        assertEquals("6 days", sweldoView.findViewById<TextView>(R.id.widget_sweldo_days).text.toString())
        assertTrue(sweldoView.findViewById<TextView>(R.id.widget_sweldo_left).text.toString().contains("₱4,100"))

        val weekPoints = (0L..6L).map { offset ->
            DailySpendPoint(LocalDate.of(2026, 12, 17).plusDays(offset), 10_000L * (offset + 1), 0L)
        }
        val linggoView = inflate(LinggoBarsWidgetProvider().render(context, LinggoBarsModel(weekPoints)))
        assertEquals(View.GONE, linggoView.findViewById<View>(R.id.widget_linggo_empty).visibility)

        val budgetView = inflate(BudgetRingWidgetProvider().render(context, BudgetRingModel(1_000_000L, 680_000L)))
        assertEquals("68%", budgetView.findViewById<TextView>(R.id.widget_budget_percent).text.toString())
        assertTrue(budgetView.findViewById<TextView>(R.id.widget_budget_subtitle).text.toString().contains("left"))

        val dockView = inflate(DockWidgetProvider().render(context))
        assertEquals(View.VISIBLE, dockView.findViewById<View>(R.id.widget_dock_add).visibility)
    }

    @Test
    fun lockedLayoutHidesAllAmounts() {
        val lockedViews = RemoteViews(context.packageName, R.layout.widget_locked)
        val view = inflate(lockedViews)
        val amountText = view.findViewById<TextView>(R.id.widget_locked_amount).text.toString()
        assertFalse(amountText.any { it.isDigit() })
        assertTrue(amountText.contains("•"))
    }
}
