package com.pitaka.app.ui.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.content.ContextCompat
import com.pitaka.app.R
import com.pitaka.app.domain.model.DailySpendPoint
import kotlin.math.max
import kotlin.math.roundToInt

object WidgetBitmaps {

    fun renderAlkansyaVessel(
        context: Context,
        fillFraction: Float,
        sizePx: Int = 180,
    ): Bitmap {
        val clampedSize = sizePx.coerceIn(96, 260)
        val bitmap = Bitmap.createBitmap(clampedSize, clampedSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = clampedSize.toFloat()
        val h = clampedSize.toFloat()
        val strokeW = w * 0.045f

        val clayStroke = ContextCompat.getColor(context, R.color.widget_clay)
        val clayFill = ContextCompat.getColor(context, R.color.widget_clay_fill)
        val clayTrack = ContextCompat.getColor(context, R.color.widget_clay_track)

        val bodyRect = RectF(w * 0.16f, h * 0.28f, w * 0.84f, h * 0.90f)
        val bodyPath = Path().apply {
            addOval(bodyRect, Path.Direction.CW)
        }

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = clayTrack
        }
        canvas.drawPath(bodyPath, trackPaint)

        val clampedFill = fillFraction.coerceIn(0f, 1f)
        if (clampedFill > 0f) {
            canvas.save()
            canvas.clipPath(bodyPath)
            val fillTop = bodyRect.bottom - bodyRect.height() * clampedFill
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = clayFill
            }
            canvas.drawRect(bodyRect.left, fillTop, bodyRect.right, bodyRect.bottom, fillPaint)
            canvas.restore()
        }

        // Vessel neck & rim
        val neckRect = RectF(w * 0.34f, h * 0.13f, w * 0.66f, h * 0.31f)
        val rimRect = RectF(w * 0.29f, h * 0.11f, w * 0.71f, h * 0.20f)
        canvas.drawRoundRect(neckRect, w * 0.04f, w * 0.04f, trackPaint)
        canvas.drawRoundRect(rimRect, w * 0.05f, w * 0.05f, trackPaint)

        val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = clayStroke
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(bodyPath, outlinePaint)
        canvas.drawRoundRect(rimRect, w * 0.05f, w * 0.05f, outlinePaint)

        // Coin slot on the rim
        val slotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = clayStroke
            strokeWidth = strokeW * 0.85f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(w * 0.41f, h * 0.155f, w * 0.59f, h * 0.155f, slotPaint)

        return bitmap
    }

    fun renderBudgetRing(
        context: Context,
        fraction: Float,
        tone: BudgetTone,
        sizePx: Int = 180,
    ): Bitmap {
        val clampedSize = sizePx.coerceIn(96, 260)
        val bitmap = Bitmap.createBitmap(clampedSize, clampedSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val strokeW = clampedSize * 0.12f
        val inset = strokeW / 2f + 2f
        val rect = RectF(inset, inset, clampedSize - inset, clampedSize - inset)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            color = ContextCompat.getColor(context, R.color.widget_track)
        }
        canvas.drawOval(rect, trackPaint)

        val sweep = (fraction.coerceIn(0f, 1f) * 360f)
        if (sweep > 0f) {
            val arcColor = when (tone) {
                BudgetTone.CALM -> ContextCompat.getColor(context, R.color.widget_button_bg)
                BudgetTone.WARNING -> ContextCompat.getColor(context, R.color.widget_warning)
                BudgetTone.OVER -> ContextCompat.getColor(context, R.color.widget_negative)
            }
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                strokeCap = Paint.Cap.ROUND
                color = arcColor
            }
            canvas.drawArc(rect, -90f, sweep, false, arcPaint)
        }
        return bitmap
    }

    fun renderWeekBars(
        context: Context,
        points: List<DailySpendPoint>,
        widthPx: Int = 420,
        heightPx: Int = 150,
    ): Bitmap {
        val w = widthPx.coerceIn(220, 480)
        val h = heightPx.coerceIn(90, 200)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val items = points.takeLast(7)
        if (items.isEmpty()) return bitmap

        val maxExpense = max(1L, items.maxOf { it.expenseCentavos })
        val labelHeight = h * 0.24f
        val barAreaBottom = h - labelHeight
        val barAreaTop = h * 0.08f
        val maxBarHeight = (barAreaBottom - barAreaTop).coerceAtLeast(12f)
        val minBarHeight = h * 0.08f

        val slotWidth = w.toFloat() / items.size
        val barWidth = (slotWidth * 0.44f).coerceAtLeast(10f)
        val cornerRadius = barWidth * 0.35f

        val mutedColor = ContextCompat.getColor(context, R.color.widget_muted_bar)
        val accentColor = ContextCompat.getColor(context, R.color.widget_button_bg)
        val labelColor = ContextCompat.getColor(context, R.color.widget_text_secondary)
        val primaryColor = ContextCompat.getColor(context, R.color.widget_text_primary)

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = (labelHeight * 0.62f).roundToInt().toFloat()
        }

        items.forEachIndexed { index, point ->
            val isToday = index == items.lastIndex
            val centerX = slotWidth * index + slotWidth / 2f
            val ratio = if (point.expenseCentavos <= 0L) 0f else point.expenseCentavos.toFloat() / maxExpense.toFloat()
            val barHeight = if (point.expenseCentavos <= 0L) {
                minBarHeight * 0.6f
            } else {
                (minBarHeight + (maxBarHeight - minBarHeight) * ratio)
            }

            barPaint.color = if (isToday) accentColor else mutedColor
            val left = centerX - barWidth / 2f
            val top = barAreaBottom - barHeight
            canvas.drawRoundRect(
                RectF(left, top, left + barWidth, barAreaBottom),
                cornerRadius,
                cornerRadius,
                barPaint,
            )

            textPaint.color = if (isToday) primaryColor else labelColor
            textPaint.isFakeBoldText = isToday
            canvas.drawText(
                WidgetFormat.dayInitial(point.date),
                centerX,
                h - labelHeight * 0.22f,
                textPaint,
            )
        }

        return bitmap
    }
}
