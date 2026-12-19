package com.pitaka.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.calculator.BalanceTrendPoint
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

internal fun computeBalanceTrendNormalizedY(
    valueCentavos: Long,
    minVal: Long,
    maxVal: Long,
): Float = if (maxVal == minVal) {
    0.5f
} else {
    ((valueCentavos.toDouble() - minVal.toDouble()) / (maxVal.toDouble() - minVal.toDouble()))
        .toFloat()
        .coerceIn(0f, 1f)
}

@Composable
fun BalanceTrendLineChart(
    points: List<BalanceTrendPoint>,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return

    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val lineColor = MaterialTheme.colorScheme.primary
    val fillTop = lineColor.copy(alpha = 0.22f)
    val fillBottom = lineColor.copy(alpha = 0.0f)
    val gridColor = extended.divider
    val zeroLineColor = MaterialTheme.colorScheme.outline
    val dotHalo = MaterialTheme.colorScheme.background

    val selectedIndexState = rememberSaveable(points.size) {
        mutableIntStateOf(points.lastIndex)
    }
    val safeIndex = selectedIndexState.intValue.coerceIn(0, points.lastIndex)
    val currentSafeIndex by rememberUpdatedState(safeIndex)
    val selected = points[safeIndex]

    val minVal = remember(points) { points.minOf { it.netWorthCentavos } }
    val maxVal = remember(points) { points.maxOf { it.netWorthCentavos } }

    val monthLabel = remember(selected.yearMonth) {
        "${selected.yearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${selected.yearMonth.year}"
    }
    val chartDesc = remember(points, selected) {
        val start = points.first()
        val end = points.last()
        "Net worth trend from ${Money.formatPhp(start.netWorthCentavos)} to ${Money.formatPhp(end.netWorthCentavos)}. Selected $monthLabel: ${Money.formatPhp(selected.netWorthCentavos)}."
    }
    val accessibilityActions = remember(points) {
        points.mapIndexed { idx, pt ->
            val label = "${pt.yearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${pt.yearMonth.year}"
            CustomAccessibilityAction(
                label = "Inspect $label: ${Money.formatPhp(pt.netWorthCentavos)}",
            ) {
                selectedIndexState.intValue = idx
                true
            }
        }
    }

    val delta = if (points.size >= 2) {
        points.last().netWorthCentavos - points.first().netWorthCentavos
    } else {
        null
    }
    val deltaColor = when {
        delta == null -> MaterialTheme.colorScheme.onSurfaceVariant
        delta > 0L -> extended.positive
        delta < 0L -> extended.negative
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val deltaText = delta?.let { "${Money.formatPhp(it, showSign = true)} period" }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (largeFont) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                    },
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = monthLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = Money.formatPhp(selected.netWorthCentavos),
                    style = PitakaAmountStyles.section,
                    color = if (selected.netWorthCentavos < 0L) extended.negative else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (deltaText != null) {
                    Text(
                        text = deltaText,
                        style = MaterialTheme.typography.labelMedium,
                        color = deltaColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Money.formatPhp(selected.netWorthCentavos),
                        style = PitakaAmountStyles.section,
                        color = if (selected.netWorthCentavos < 0L) extended.negative else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (deltaText != null) {
                    Text(
                        text = deltaText,
                        style = MaterialTheme.typography.labelMedium,
                        color = deltaColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .semantics {
                    contentDescription = chartDesc
                    customActions = accessibilityActions
                }
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (size.width <= 0) return@detectTapGestures
                        val padH = 14.dp.toPx()
                        val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                        val idx = if (points.size == 1) {
                            0
                        } else {
                            (((offset.x - padH) / usableW).coerceIn(0f, 1f) * (points.size - 1))
                                .roundToInt()
                                .coerceIn(0, points.lastIndex)
                        }
                        if (idx != currentSafeIndex) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedIndexState.intValue = idx
                        }
                    }
                }
                .pointerInput(points) {
                    var lastEmittedIdx = -1
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (size.width <= 0) return@detectHorizontalDragGestures
                            val padH = 14.dp.toPx()
                            val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                            val idx = if (points.size == 1) {
                                0
                            } else {
                                (((offset.x - padH) / usableW).coerceIn(0f, 1f) * (points.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, points.lastIndex)
                            }
                            lastEmittedIdx = idx
                            if (idx != currentSafeIndex) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedIndexState.intValue = idx
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            if (size.width <= 0) return@detectHorizontalDragGestures
                            val padH = 14.dp.toPx()
                            val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                            val idx = if (points.size == 1) {
                                0
                            } else {
                                (((change.position.x - padH) / usableW).coerceIn(0f, 1f) * (points.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, points.lastIndex)
                            }
                            if (idx != lastEmittedIdx) {
                                lastEmittedIdx = idx
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedIndexState.intValue = idx
                            }
                        },
                    )
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val padH = 14.dp.toPx()
                        val padTop = 14.dp.toPx()
                        val padBottom = 14.dp.toPx()
                        val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                        val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                        val guideStroke = 1.dp.toPx()
                        val lineStroke = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        )
                        val zeroDash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                        val showZeroLine = minVal < 0L && maxVal > 0L
                        val zeroY = if (showZeroLine) {
                            padTop + usableH * (1f - computeBalanceTrendNormalizedY(0L, minVal, maxVal))
                        } else {
                            null
                        }

                        val coords = points.mapIndexed { idx, pt ->
                            val x = if (points.size == 1) {
                                padH + usableW / 2f
                            } else {
                                padH + usableW * (idx.toFloat() / (points.size - 1).toFloat())
                            }
                            val norm = computeBalanceTrendNormalizedY(pt.netWorthCentavos, minVal, maxVal)
                            val y = padTop + usableH * (1f - norm)
                            Offset(x, y)
                        }

                        val linePath = if (coords.size >= 2) {
                            Path().apply {
                                moveTo(coords.first().x, coords.first().y)
                                for (i in 1 until coords.size) {
                                    lineTo(coords[i].x, coords[i].y)
                                }
                            }
                        } else {
                            null
                        }
                        val fillPath = if (linePath != null) {
                            Path().apply {
                                addPath(linePath)
                                lineTo(coords.last().x, padTop + usableH)
                                lineTo(coords.first().x, padTop + usableH)
                                close()
                            }
                        } else {
                            null
                        }
                        val fillBrush = Brush.verticalGradient(
                            colors = listOf(fillTop, fillBottom),
                            startY = padTop,
                            endY = padTop + usableH,
                        )
                        val selectedDotRadius = 5.5.dp.toPx()
                        val regularDotRadius = 3.5.dp.toPx()
                        val haloExtra = 2.dp.toPx()

                        onDrawBehind {
                            for (step in 0..2) {
                                val y = padTop + usableH * (step / 2f)
                                drawLine(
                                    color = gridColor,
                                    start = Offset(padH, y),
                                    end = Offset(size.width - padH, y),
                                    strokeWidth = guideStroke,
                                )
                            }

                            if (zeroY != null) {
                                drawLine(
                                    color = zeroLineColor,
                                    start = Offset(padH, zeroY),
                                    end = Offset(size.width - padH, zeroY),
                                    strokeWidth = guideStroke,
                                    pathEffect = zeroDash,
                                )
                            }

                            if (fillPath != null && linePath != null) {
                                drawPath(path = fillPath, brush = fillBrush)
                                drawPath(path = linePath, color = lineColor, style = lineStroke)
                            }

                            val activeIdx = selectedIndexState.intValue.coerceIn(0, coords.lastIndex)
                            coords.forEachIndexed { idx, pt ->
                                val radius = if (idx == activeIdx) selectedDotRadius else regularDotRadius
                                drawCircle(color = dotHalo, radius = radius + haloExtra, center = pt)
                                drawCircle(color = lineColor, radius = radius, center = pt)
                            }
                        }
                    },
            )
        }

        val scrollableTabs = points.size > 6 || largeFont
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (scrollableTabs) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                .selectableGroup(),
            horizontalArrangement = if (scrollableTabs) Arrangement.spacedBy(4.dp) else Arrangement.SpaceBetween,
        ) {
            points.forEachIndexed { idx, pt ->
                val isSelected = idx == safeIndex
                val shortLabel = pt.yearMonth.month.getDisplayName(TextStyle.SHORT, Locale.US)
                val fullLabel = "${pt.yearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${pt.yearMonth.year}"
                Box(
                    modifier = Modifier
                        .then(if (scrollableTabs) Modifier.widthIn(min = 48.dp) else Modifier.weight(1f))
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            else Color.Transparent,
                        )
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = {
                                if (idx != safeIndex) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedIndexState.intValue = idx
                                }
                            },
                        )
                        .semantics {
                            contentDescription = fullLabel
                        }
                        .padding(vertical = 12.dp, horizontal = if (scrollableTabs) 10.dp else 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else extended.chartMutedInk,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        }
    }
}
