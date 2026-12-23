package com.pitaka.app.ui.widget

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.domain.model.DailySpendPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class WidgetBitmapsTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun alkansyaVesselRendersWithinBoundsForAllFillFractions() {
        listOf(0f, 0.5f, 1f, 1.4f).forEach { fill ->
            val bmp = WidgetBitmaps.renderAlkansyaVessel(context, fillFraction = fill, sizePx = 180)
            assertEquals(180, bmp.width)
            assertEquals(180, bmp.height)
            bmp.recycle()
        }
    }

    @Test
    fun budgetRingRendersForAllTonesAndOverflow() {
        listOf(
            0f to BudgetTone.CALM,
            0.68f to BudgetTone.CALM,
            0.90f to BudgetTone.WARNING,
            1.25f to BudgetTone.OVER,
        ).forEach { (fraction, tone) ->
            val bmp = WidgetBitmaps.renderBudgetRing(context, fraction = fraction, tone = tone, sizePx = 160)
            assertEquals(160, bmp.width)
            assertEquals(160, bmp.height)
            bmp.recycle()
        }
    }

    @Test
    fun weekBarsRendersEmptyAndPopulatedSeries() {
        val start = LocalDate.of(2026, 12, 17)
        val points = (0L..6L).map { offset ->
            DailySpendPoint(
                date = start.plusDays(offset),
                expenseCentavos = offset * 15_000L,
                incomeCentavos = 0L,
            )
        }
        val bmp = WidgetBitmaps.renderWeekBars(context, points = points, widthPx = 400, heightPx = 140)
        assertEquals(400, bmp.width)
        assertEquals(140, bmp.height)
        assertTrue(bmp.byteCount > 0)
        bmp.recycle()

        val emptyBmp = WidgetBitmaps.renderWeekBars(context, points = emptyList())
        assertTrue(emptyBmp.width > 0 && emptyBmp.height > 0)
        emptyBmp.recycle()
    }
}
