package com.pitaka.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.CategorySpend
import com.pitaka.app.domain.model.DailySpendPoint
import com.pitaka.app.domain.model.MonthlyCashFlowPoint
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val DayShortFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)
internal const val DAILY_SCRUB_GUIDE_ALPHA = 0.78f

/**
 * Interactive grouped bar chart comparing monthly Income (green) and Expenses (neutral ink / cobalt).
 * Supports tap and horizontal scrub gestures with a spring-gliding selection column.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IncomeExpenseBarChart(
    points: List<MonthlyCashFlowPoint>,
    selectedMonth: YearMonth,
    onSelectMonth: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    averageExpenseCentavos: Long = 0L,
    compact: Boolean = false,
    reducedMotion: Boolean = rememberReducedMotionEnabled(),
) {
    if (points.isEmpty()) return

    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val currentSelectedMonth by rememberUpdatedState(selectedMonth)
    val currentOnSelectMonth by rememberUpdatedState(onSelectMonth)
    val incomeColor = extended.positive
    val expenseColor = MaterialTheme.colorScheme.onSurfaceVariant
    val selectedExpenseColor = MaterialTheme.colorScheme.onSurface
    val highlightBg = extended.control
    val gridColor = extended.divider
    val averageLineColor = MaterialTheme.colorScheme.outline

    val rawMax = remember(points, averageExpenseCentavos) {
        max(
            points.maxOfOrNull { max(it.incomeCentavos, it.expenseCentavos) } ?: 0L,
            averageExpenseCentavos,
        ).coerceAtLeast(100L)
    }

    val revealAnim = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(points.firstOrNull()?.yearMonth, points.size, reducedMotion) {
        if (reducedMotion) {
            revealAnim.snapTo(1f)
        } else {
            revealAnim.snapTo(0f)
            revealAnim.animateTo(1f, tween(220, easing = PitakaMotion.EaseOutExpo))
        }
    }

    val selectedIndex = points.indexOfFirst { it.yearMonth == selectedMonth }.let {
        if (it >= 0) it else points.lastIndex
    }
    val animatedSelectedIdx by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (reducedMotion) snap() else PitakaMotion.MorphSpring,
        label = "incomeExpenseSelectedSlot",
    )
    val selectedPoint = points[selectedIndex]

    val accessibilityActions = remember(points) {
        points.map { point ->
            val monthName = point.yearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)
            CustomAccessibilityAction(
                label = "Inspect $monthName ${point.yearMonth.year}: Income ${Money.formatPhp(point.incomeCentavos)}, Expenses ${Money.formatPhp(point.expenseCentavos)}",
            ) {
                currentOnSelectMonth(point.yearMonth)
                true
            }
        }
    }

    val chartHeight = if (compact) 112.dp else 168.dp
    val denseLabels = points.size > 7

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        val headerMetaText = if (!compact && averageExpenseCentavos > 0L) {
            "Avg out ${formatCompactPesoAxis(averageExpenseCentavos)}"
        } else {
            formatCompactPesoAxis(rawMax)
        }
        if (largeFont) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ChartLegendDot(color = incomeColor, label = "Income")
                    ChartLegendDot(color = selectedExpenseColor, label = "Expenses")
                }
                Text(
                    text = headerMetaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChartLegendDot(color = incomeColor, label = "Income")
                    ChartLegendDot(color = selectedExpenseColor, label = "Expenses")
                }
                Text(
                    text = headerMetaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val activeMonthLabel = "${selectedPoint.yearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${selectedPoint.yearMonth.year}"
        val chartDescription = "Income and expenses chart for ${points.size} months. Selected $activeMonthLabel: Income ${Money.formatPhp(selectedPoint.incomeCentavos)}, Expenses ${Money.formatPhp(selectedPoint.expenseCentavos)}."

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .semantics {
                    contentDescription = chartDescription
                    customActions = accessibilityActions
                }
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (size.width <= 0) return@detectTapGestures
                        val idx = ((offset.x / size.width.toFloat()) * points.size)
                            .toInt()
                            .coerceIn(0, points.lastIndex)
                        val target = points[idx].yearMonth
                        if (target != currentSelectedMonth) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnSelectMonth(target)
                        }
                    }
                }
                .pointerInput(points) {
                    var lastEmittedIdx = -1
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (size.width <= 0) return@detectHorizontalDragGestures
                            val idx = ((offset.x / size.width.toFloat()) * points.size)
                                .toInt()
                                .coerceIn(0, points.lastIndex)
                            lastEmittedIdx = idx
                            val target = points[idx].yearMonth
                            if (target != currentSelectedMonth) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnSelectMonth(target)
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            if (size.width <= 0) return@detectHorizontalDragGestures
                            val idx = ((change.position.x / size.width.toFloat()) * points.size)
                                .toInt()
                                .coerceIn(0, points.lastIndex)
                            if (idx != lastEmittedIdx) {
                                lastEmittedIdx = idx
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnSelectMonth(points[idx].yearMonth)
                            }
                        },
                    )
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val avgDash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                        onDrawBehind {
                            val count = points.size
                            val slotWidth = size.width / count.toFloat()
                            val topPad = 6.dp.toPx()
                            val bottomPad = 4.dp.toPx()
                            val usableHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                            val baselineY = topPad + usableHeight
                            val revealProgress = revealAnim.value

                            val pillPad = 3.dp.toPx()
                            val glidingLeft = animatedSelectedIdx * slotWidth + pillPad
                            drawRoundRect(
                                color = highlightBg,
                                topLeft = Offset(glidingLeft, 0f),
                                size = Size((slotWidth - pillPad * 2f).coerceAtLeast(1f), size.height),
                                cornerRadius = CornerRadius(10.dp.toPx()),
                            )

                            drawLine(gridColor, Offset(0f, topPad), Offset(size.width, topPad), 1.dp.toPx())
                            drawLine(gridColor, Offset(0f, topPad + usableHeight * 0.5f), Offset(size.width, topPad + usableHeight * 0.5f), 1.dp.toPx())
                            drawLine(gridColor, Offset(0f, baselineY), Offset(size.width, baselineY), 1.dp.toPx())

                            val barWidth = (slotWidth * (if (denseLabels) 0.28f else 0.24f)).coerceIn(5.dp.toPx(), 14.dp.toPx())
                            val barGap = (barWidth * 0.25f).coerceIn(2.dp.toPx(), 4.dp.toPx())
                            val pairWidth = barWidth * 2f + barGap
                            val radius = CornerRadius(barWidth / 2f)

                            points.forEachIndexed { idx, point ->
                                val isSelected = idx == selectedIndex
                                val slotLeft = idx * slotWidth
                                val slotCenter = slotLeft + slotWidth / 2f
                                val stagger = if (count > 1) (idx.toFloat() / (count - 1).toFloat()) * 0.22f else 0f
                                val localReveal = ((revealProgress - stagger) / (1f - stagger).coerceAtLeast(0.1f)).coerceIn(0f, 1f)

                                val incomeRatio = (point.incomeCentavos.toFloat() / rawMax.toFloat()).coerceIn(0f, 1f)
                                val expenseRatio = (point.expenseCentavos.toFloat() / rawMax.toFloat()).coerceIn(0f, 1f)

                                val minStub = 3.dp.toPx()
                                val incomeHeight = if (point.incomeCentavos > 0L) {
                                    (usableHeight * incomeRatio * localReveal).coerceAtLeast(minStub)
                                } else {
                                    minStub
                                }
                                val expenseHeight = if (point.expenseCentavos > 0L) {
                                    (usableHeight * expenseRatio * localReveal).coerceAtLeast(minStub)
                                } else {
                                    minStub
                                }

                                val pairLeft = slotCenter - pairWidth / 2f
                                val incomeAlpha = when {
                                    point.incomeCentavos == 0L -> 0.34f
                                    isSelected -> 1f
                                    else -> 0.80f
                                }
                                val expenseAlpha = when {
                                    point.expenseCentavos == 0L -> 0.34f
                                    isSelected -> 0.96f
                                    else -> 0.76f
                                }

                                drawRoundRect(
                                    color = incomeColor.copy(alpha = incomeAlpha),
                                    topLeft = Offset(pairLeft, baselineY - incomeHeight),
                                    size = Size(barWidth, incomeHeight),
                                    cornerRadius = radius,
                                )
                                drawRoundRect(
                                    color = (if (isSelected) selectedExpenseColor else expenseColor).copy(alpha = expenseAlpha),
                                    topLeft = Offset(pairLeft + barWidth + barGap, baselineY - expenseHeight),
                                    size = Size(barWidth, expenseHeight),
                                    cornerRadius = radius,
                                )
                            }

                            if (!compact && averageExpenseCentavos > 0L) {
                                val avgRatio = (averageExpenseCentavos.toFloat() / rawMax.toFloat()).coerceIn(0f, 1f)
                                val avgY = baselineY - usableHeight * avgRatio
                                drawLine(
                                    color = averageLineColor,
                                    start = Offset(0f, avgY),
                                    end = Offset(size.width, avgY),
                                    strokeWidth = 1.25.dp.toPx(),
                                    pathEffect = avgDash,
                                )
                            }
                        }
                    },
            )
        }

        val scrollableTabs = denseLabels || largeFont
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (scrollableTabs) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                .selectableGroup(),
            horizontalArrangement = if (scrollableTabs) Arrangement.spacedBy(2.dp) else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            points.forEachIndexed { idx, point ->
                val isSelected = idx == selectedIndex
                val fullMonthLabel = "${point.yearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${point.yearMonth.year}"
                val label = point.yearMonth.month.getDisplayName(TextStyle.SHORT, Locale.US)
                Box(
                    modifier = Modifier
                        .then(if (scrollableTabs) Modifier.widthIn(min = 48.dp) else Modifier.weight(1f))
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = {
                                if (point.yearMonth != selectedMonth) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectMonth(point.yearMonth)
                                }
                            },
                        )
                        .semantics {
                            if (scrollableTabs) {
                                contentDescription = fullMonthLabel
                            }
                        }
                        .padding(horizontal = if (scrollableTabs) 6.dp else 2.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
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

/** Synthetic slice id used when [CategoryPieChart] consolidates smaller tail categories. */
const val PIE_OTHER_CATEGORY_ID = "__pie_other__"

internal data class PieSliceData(
    val id: String,
    val label: String,
    val totalCentavos: Long,
    val percentage: Int,
    val startAngle: Float,
    val sweepAngle: Float,
    val color: Color,
    val isOtherBucket: Boolean = false,
)

internal fun buildPieSlices(
    categories: List<CategorySpend>,
    totalExpenseCentavos: Long,
    maxNamedSlices: Int,
    colorForCategory: (String) -> Color,
    otherColor: Color,
): List<PieSliceData> {
    val active = categories
        .filter { it.totalCentavos > 0L }
        .sortedByDescending { it.totalCentavos }
    if (active.isEmpty() || totalExpenseCentavos <= 0L) return emptyList()

    val safeMax = maxNamedSlices.coerceAtLeast(1)
    val buckets: List<Triple<String, String, Pair<Long, Boolean>>> = if (active.size <= safeMax) {
        active.map { Triple(it.categoryId, it.categoryName, it.totalCentavos to false) }
    } else {
        val head = active.take(safeMax).map { Triple(it.categoryId, it.categoryName, it.totalCentavos to false) }
        val tail = active.drop(safeMax)
        val tailSum = tail.sumOf { it.totalCentavos }
        head + Triple(PIE_OTHER_CATEGORY_ID, "Other (${tail.size})", tailSum to true)
    }

    val sumTotal = buckets.sumOf { it.third.first }.coerceAtLeast(1L)
    var cursor = -90f
    return buckets.mapIndexed { idx, (id, label, payload) ->
        val (amount, isOther) = payload
        val sweep = if (idx == buckets.lastIndex) {
            (270f - cursor).coerceAtLeast(0f)
        } else {
            (amount.toFloat() / sumTotal.toFloat()) * 360f
        }
        val pct = ((amount.toDouble() / totalExpenseCentavos.toDouble()) * 100.0).roundToInt()
        val slice = PieSliceData(
            id = id,
            label = label,
            totalCentavos = amount,
            percentage = pct,
            startAngle = cursor,
            sweepAngle = sweep,
            color = if (isOther) otherColor else colorForCategory(label),
            isOtherBucket = isOther,
        )
        cursor += sweep
        slice
    }
}

internal fun shouldDrawPieSliceLabel(
    sliceCount: Int,
    sweepAngleDeg: Float,
    labelDistPx: Float,
    labelWidthPx: Float,
    labelHeightPx: Float,
    radiusPx: Float,
    horizontalMarginPx: Float = 0f,
): Boolean {
    if (sliceCount <= 0 || radiusPx <= 0f) return false
    if (sliceCount == 1) {
        return labelWidthPx <= radiusPx * 1.6f && labelHeightPx <= radiusPx * 1.6f
    }
    val halfAngleDeg = (sweepAngleDeg / 2.0).coerceAtMost(90.0)
    val chordWidth = 2f * labelDistPx * sin(Math.toRadians(halfAngleDeg)).toFloat()
    return labelWidthPx + horizontalMarginPx <= chordWidth && labelHeightPx <= radiusPx * 0.65f
}

/**
 * Classic filled pie chart for monthly category spending with radial sweep reveal,
 * tap-to-inspect slice pop-out, on-slice percentage labels, and interactive legend.
 */
@Composable
fun CategoryPieChart(
    categories: List<CategorySpend>,
    totalExpenseCentavos: Long,
    selectedCategoryId: String?,
    onToggleCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
    maxNamedSlices: Int = 5,
    maskBalances: Boolean = false,
    reducedMotion: Boolean = rememberReducedMotionEnabled(),
) {
    val extended = PitakaThemeDefaults.colors
    val otherColor = MaterialTheme.colorScheme.outline
    val seamColor = MaterialTheme.colorScheme.background
    val slices = remember(categories, totalExpenseCentavos, maxNamedSlices, extended, otherColor) {
        buildPieSlices(
            categories = categories,
            totalExpenseCentavos = totalExpenseCentavos,
            maxNamedSlices = maxNamedSlices,
            colorForCategory = { name -> extended.categoryToneFor(name).content },
            otherColor = otherColor,
        )
    }
    if (slices.isEmpty()) return

    val haptics = LocalHapticFeedback.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val currentOnToggleCategory by rememberUpdatedState(onToggleCategory)
    val textMeasurer = rememberTextMeasurer()
    val sliceLabelStyle = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
    val sliceLabelColor = if (extended.isDark) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onPrimary

    val selectedSlice = slices.firstOrNull { it.id == selectedCategoryId }
    val hasSelection = selectedSlice != null

    val sweepAnim = remember { Animatable(if (reducedMotion) 1f else 0f) }
    var hasRevealed by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion || hasRevealed) {
            sweepAnim.snapTo(1f)
            hasRevealed = true
        } else {
            sweepAnim.snapTo(0f)
            sweepAnim.animateTo(1f, tween(220, easing = PitakaMotion.EaseOutExpo))
            hasRevealed = true
        }
    }

    val minAngleForOnSliceLabel = if (largeFont) 56f else 40f
    val cachedSliceLabels = remember(slices, sliceLabelStyle, textMeasurer, minAngleForOnSliceLabel) {
        slices.associate { slice ->
            slice.id to if (slice.sweepAngle >= minAngleForOnSliceLabel && slice.percentage > 0) {
                textMeasurer.measure(
                    text = "${slice.percentage}%",
                    style = sliceLabelStyle,
                )
            } else {
                null
            }
        }
    }

    val activePopAnim = remember { Animatable(if (hasSelection) 1f else 0f) }
    LaunchedEffect(selectedCategoryId, reducedMotion) {
        if (selectedCategoryId == null) {
            if (reducedMotion) activePopAnim.snapTo(0f) else activePopAnim.animateTo(0f, PitakaMotion.TactileSpring)
        } else if (reducedMotion) {
            activePopAnim.snapTo(1f)
        } else {
            activePopAnim.snapTo(0f)
            activePopAnim.animateTo(1f, PitakaMotion.TactileSpring)
        }
    }

    val accessibilityActions = remember(slices, maskBalances) {
        slices.map { slice ->
            val amtLabel = if (maskBalances) "hidden amount" else Money.formatPhp(slice.totalCentavos)
            CustomAccessibilityAction(
                label = "Inspect ${slice.label}: $amtLabel (${slice.percentage}%)",
            ) {
                currentOnToggleCategory(slice.id)
                true
            }
        }
    }
    val chartDesc = if (selectedSlice != null) {
        val amtLabel = if (maskBalances) "hidden amount" else Money.formatPhp(selectedSlice.totalCentavos)
        "Spending pie chart. Selected ${selectedSlice.label}, $amtLabel, ${selectedSlice.percentage} percent."
    } else {
        val totalLabel = if (maskBalances) "hidden amount" else Money.formatPhp(totalExpenseCentavos)
        "Spending pie chart. Total expenses $totalLabel across ${slices.size} slices."
    }

    val summaryLabel = if (selectedSlice != null) {
        "${selectedSlice.label} (${selectedSlice.percentage}%)"
    } else {
        "Total expenses"
    }
    val summaryAmount = when {
        maskBalances -> "••••"
        selectedSlice != null -> Money.formatPhp(selectedSlice.totalCentavos)
        else -> Money.formatPhp(totalExpenseCentavos)
    }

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
                        if (maskBalances) contentDescription = "$summaryLabel, amount hidden"
                    },
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = summaryLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selectedSlice != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = summaryAmount,
                    style = PitakaAmountStyles.row,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                        if (maskBalances) contentDescription = "$summaryLabel, amount hidden"
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = summaryLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selectedSlice != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
                Text(
                    text = summaryAmount,
                    style = PitakaAmountStyles.row,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val pieSizeDp = if (largeFont) 172.dp else 156.dp
        val pieCanvas: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .size(pieSizeDp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = chartDesc
                        customActions = accessibilityActions
                    }
                    .pointerInput(slices) {
                        detectTapGestures { offset ->
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            val outerR = min(size.width, size.height) / 2f
                            if (hypot(dx, dy) > outerR) return@detectTapGestures

                            val angleDeg = (atan2(dy, dx) * (180f / PI.toFloat()) + 360f) % 360f
                            val fromTopClockwise = (angleDeg + 90f) % 360f
                            var matched: PieSliceData? = null
                            for (slice in slices) {
                                val normalizedStart = (slice.startAngle + 90f + 360f) % 360f
                                val delta = (fromTopClockwise - normalizedStart + 360f) % 360f
                                if (delta <= slice.sweepAngle) {
                                    matched = slice
                                    break
                                }
                            }
                            if (matched != null) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnToggleCategory(matched.id)
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val popMaxPx = 7.dp.toPx()
                    val popPx = popMaxPx * activePopAnim.value
                    val inset = popMaxPx + 2.dp.toPx()
                    val diameter = (min(size.width, size.height) - inset * 2f).coerceAtLeast(1f)
                    val radius = diameter / 2f
                    val baseTopLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val baseCenter = Offset(size.width / 2f, size.height / 2f)
                    val pieSize = Size(diameter, diameter)
                    val sweepProgress = sweepAnim.value
                    val seamStrokePx = 2.dp.toPx()

                    slices.forEach { slice ->
                        val isSelected = slice.id == selectedCategoryId
                        val alpha = if (hasSelection && !isSelected) 0.72f else 1f
                        val animatedSweep = slice.sweepAngle * sweepProgress
                        if (animatedSweep > 0.2f) {
                            val midRad = (slice.startAngle + slice.sweepAngle * 0.5f) * (PI / 180.0)
                            val shift = if (isSelected && popPx > 0.2f && slices.size > 1) {
                                Offset((cos(midRad) * popPx).toFloat(), (sin(midRad) * popPx).toFloat())
                            } else {
                                Offset.Zero
                            }

                            drawArc(
                                color = slice.color.copy(alpha = alpha),
                                startAngle = slice.startAngle,
                                sweepAngle = animatedSweep,
                                useCenter = true,
                                topLeft = baseTopLeft + shift,
                                size = pieSize,
                            )

                            if (slices.size > 1) {
                                val sliceCenter = baseCenter + shift
                                val startRad = slice.startAngle * (PI / 180.0)
                                val endRad = (slice.startAngle + animatedSweep) * (PI / 180.0)
                                val seamRadius = radius + 1f
                                drawLine(
                                    color = seamColor,
                                    start = sliceCenter,
                                    end = Offset(
                                        sliceCenter.x + (cos(startRad) * seamRadius).toFloat(),
                                        sliceCenter.y + (sin(startRad) * seamRadius).toFloat(),
                                    ),
                                    strokeWidth = seamStrokePx,
                                )
                                drawLine(
                                    color = seamColor,
                                    start = sliceCenter,
                                    end = Offset(
                                        sliceCenter.x + (cos(endRad) * seamRadius).toFloat(),
                                        sliceCenter.y + (sin(endRad) * seamRadius).toFloat(),
                                    ),
                                    strokeWidth = seamStrokePx,
                                )
                            }

                            // Only draw on-slice % labels on full-contrast slices so dimmed slices never drop below AA contrast.
                            if (sweepProgress >= 0.92f && (!hasSelection || isSelected)) {
                                val labelLayout = cachedSliceLabels[slice.id]
                                if (labelLayout != null) {
                                    val labelDist = radius * 0.60f
                                    val fitsInSlice = shouldDrawPieSliceLabel(
                                        sliceCount = slices.size,
                                        sweepAngleDeg = slice.sweepAngle,
                                        labelDistPx = labelDist,
                                        labelWidthPx = labelLayout.size.width.toFloat(),
                                        labelHeightPx = labelLayout.size.height.toFloat(),
                                        radiusPx = radius,
                                        horizontalMarginPx = 6.dp.toPx(),
                                    )
                                    if (fitsInSlice) {
                                        val labelAnchor = if (slices.size == 1) {
                                            baseCenter
                                        } else {
                                            Offset(
                                                baseCenter.x + shift.x + (cos(midRad) * labelDist).toFloat(),
                                                baseCenter.y + shift.y + (sin(midRad) * labelDist).toFloat(),
                                            )
                                        }
                                        drawText(
                                            textLayoutResult = labelLayout,
                                            color = sliceLabelColor,
                                            topLeft = Offset(
                                                labelAnchor.x - labelLayout.size.width / 2f,
                                                labelAnchor.y - labelLayout.size.height / 2f,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val legendList: @Composable (Modifier) -> Unit = { listModifier ->
            Column(
                modifier = listModifier,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                slices.forEach { slice ->
                    val isSelected = slice.id == selectedCategoryId
                    val rowBg = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    val nameColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    val metaColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    val amountText = if (maskBalances) "••••" else formatCompactPesoAxis(slice.totalCentavos)
                    val a11yAmount = if (maskBalances) "hidden amount" else Money.formatPhp(slice.totalCentavos)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(rowBg)
                            .clickable(role = Role.Button) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleCategory(slice.id)
                            }
                            .semantics(mergeDescendants = true) {
                                selected = isSelected
                                contentDescription = "${slice.label}: $a11yAmount, ${slice.percentage} percent"
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(16.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(slice.color),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = slice.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = nameColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = amountText,
                                    style = PitakaAmountStyles.compact,
                                    color = metaColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${slice.percentage}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = metaColor,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (largeFont) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pieCanvas()
                legendList(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                pieCanvas()
                legendList(Modifier.weight(1f))
            }
        }
    }
}

internal data class DonutSlice(
    val category: CategorySpend,
    val startAngle: Float,
    val rawSweep: Float,
    val sweepAngle: Float,
    val color: Color,
)

internal fun buildDonutSlices(
    activeCategories: List<CategorySpend>,
    colorForCategory: (String) -> Color,
): List<DonutSlice> {
    if (activeCategories.isEmpty()) return emptyList()
    val sumTotal = activeCategories.sumOf { it.totalCentavos }.coerceAtLeast(1L)
    val gapDegrees = if (activeCategories.size > 1) 2.5f else 0f
    var cursor = -90f
    return activeCategories.mapIndexed { idx, cat ->
        val rawSweep = if (idx == activeCategories.lastIndex) {
            (270f - cursor).coerceAtLeast(0f)
        } else {
            (cat.totalCentavos.toFloat() / sumTotal.toFloat()) * 360f
        }
        val drawSweep = (rawSweep - gapDegrees)
            .coerceAtLeast(min(rawSweep, 1f))
            .coerceAtMost(rawSweep)
        val slice = DonutSlice(
            category = cat,
            startAngle = cursor,
            rawSweep = rawSweep,
            sweepAngle = drawSweep,
            color = colorForCategory(cat.categoryName),
        )
        cursor += rawSweep
        slice
    }
}

internal fun hitTestDonutSlice(
    slices: List<DonutSlice>,
    fromTopClockwise: Float,
): DonutSlice? {
    for (slice in slices) {
        val normalizedStart = (slice.startAngle + 90f + 360f) % 360f
        val delta = (fromTopClockwise - normalizedStart + 360f) % 360f
        if (delta <= slice.rawSweep) {
            return slice
        }
    }
    return null
}

/**
 * Interactive category spending donut ring with radial sweep reveal and morphing active slice
 * pop-out synced with [CategorySpendBarList].
 */
@Composable
fun CategoryDonutChart(
    categories: List<CategorySpend>,
    totalExpenseCentavos: Long,
    selectedCategoryId: String?,
    onToggleCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
    maskBalances: Boolean = false,
    reducedMotion: Boolean = rememberReducedMotionEnabled(),
) {
    val activeCategories = remember(categories) { categories.filter { it.totalCentavos > 0L } }
    if (activeCategories.isEmpty() || totalExpenseCentavos <= 0L) return

    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val currentOnToggleCategory by rememberUpdatedState(onToggleCategory)
    val trackColor = extended.control
    val hasSelection = selectedCategoryId != null

    val sweepAnim = remember { Animatable(if (reducedMotion) 1f else 0f) }
    var hasRevealed by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion || hasRevealed) {
            sweepAnim.snapTo(1f)
            hasRevealed = true
        } else {
            sweepAnim.snapTo(0f)
            sweepAnim.animateTo(1f, tween(220, easing = PitakaMotion.EaseOutExpo))
            hasRevealed = true
        }
    }

    val activeSliceExpandAnim = remember { Animatable(if (hasSelection) 1f else 0f) }
    LaunchedEffect(selectedCategoryId, reducedMotion) {
        if (selectedCategoryId == null) {
            if (reducedMotion) activeSliceExpandAnim.snapTo(0f) else activeSliceExpandAnim.animateTo(0f, PitakaMotion.TactileSpring)
        } else if (reducedMotion) {
            activeSliceExpandAnim.snapTo(1f)
        } else {
            activeSliceExpandAnim.snapTo(0f)
            activeSliceExpandAnim.animateTo(1f, PitakaMotion.TactileSpring)
        }
    }

    val slices = remember(activeCategories, extended) {
        buildDonutSlices(
            activeCategories = activeCategories,
            colorForCategory = { name -> extended.categoryToneFor(name).content },
        )
    }

    val selectedCategory = activeCategories.firstOrNull { it.categoryId == selectedCategoryId }
    val accessibilityActions = remember(activeCategories, totalExpenseCentavos, maskBalances) {
        activeCategories.map { cat ->
            val pct = ((cat.totalCentavos.toDouble() / totalExpenseCentavos.toDouble()) * 100.0).roundToInt()
            val amt = if (maskBalances) "hidden amount" else Money.formatPhp(cat.totalCentavos)
            CustomAccessibilityAction(
                label = "Filter ${cat.categoryName}: $amt ($pct%)",
            ) {
                currentOnToggleCategory(cat.categoryId)
                true
            }
        }
    }
    val chartDesc = if (selectedCategory != null) {
        val pct = ((selectedCategory.totalCentavos.toDouble() / totalExpenseCentavos.toDouble()) * 100.0).roundToInt()
        val amt = if (maskBalances) "hidden amount" else Money.formatPhp(selectedCategory.totalCentavos)
        "Category donut chart. Filtering ${selectedCategory.categoryName}, $amt, $pct percent."
    } else {
        val amt = if (maskBalances) "hidden amount" else Money.formatPhp(totalExpenseCentavos)
        "Category donut chart. Total spent $amt across ${activeCategories.size} categories."
    }

    val donutDiameter = if (largeFont) 216.dp else 188.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(donutDiameter)
                .semantics(mergeDescendants = true) {
                    contentDescription = chartDesc
                    customActions = accessibilityActions
                }
                .pointerInput(slices) {
                    detectTapGestures { offset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        val radius = hypot(dx, dy)
                        val outerR = size.width / 2f
                        val innerR = outerR * 0.40f
                        if (radius < innerR || radius > outerR) return@detectTapGestures

                        val angleDeg = (atan2(dy, dx) * (180f / PI.toFloat()) + 360f) % 360f
                        val fromTopClockwise = (angleDeg + 90f) % 360f
                        val matched = hitTestDonutSlice(slices, fromTopClockwise)
                        if (matched != null) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnToggleCategory(matched.category.categoryId)
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val expand = activeSliceExpandAnim.value
                val baseStroke = 18.dp.toPx()
                val activeStroke = baseStroke + 6.dp.toPx() * expand
                val popOffsetPx = 5.dp.toPx() * expand
                val inset = 24.dp.toPx() / 2f + 6.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val baseTopLeft = Offset(inset, inset)
                val sweepProgress = sweepAnim.value

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = baseTopLeft,
                    size = arcSize,
                    style = Stroke(width = baseStroke, cap = StrokeCap.Butt),
                )

                slices.forEach { slice ->
                    val isSelected = slice.category.categoryId == selectedCategoryId
                    val alpha = if (hasSelection && !isSelected) 0.72f else 1f
                    val strokeWidth = if (isSelected) activeStroke else baseStroke
                    val animatedSweep = slice.sweepAngle * sweepProgress
                    if (animatedSweep > 0.2f) {
                        val shift = if (isSelected && popOffsetPx > 0.2f) {
                            val midRad = (slice.startAngle + slice.sweepAngle * 0.5f) * (PI / 180.0)
                            Offset((cos(midRad) * popOffsetPx).toFloat(), (sin(midRad) * popOffsetPx).toFloat())
                        } else {
                            Offset.Zero
                        }
                        drawArc(
                            color = slice.color.copy(alpha = alpha),
                            startAngle = slice.startAngle,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            topLeft = baseTopLeft + shift,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                        )
                    }
                }
            }

            if (!largeFont) {
                AnimatedContent(
                    targetState = selectedCategory,
                    transitionSpec = {
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            fadeIn(tween(160)) togetherWith fadeOut(tween(110))
                        }
                    },
                    label = "donutCenterSummary",
                ) { focused ->
                    Column(
                        modifier = Modifier.padding(horizontal = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (focused != null) {
                            val pct = ((focused.totalCentavos.toDouble() / totalExpenseCentavos.toDouble()) * 100.0).roundToInt()
                            Text(
                                text = "$pct% of expenses",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            RollingPesoText(
                                text = if (maskBalances) "••••" else Money.formatPhp(focused.totalCentavos),
                                style = PitakaAmountStyles.section,
                                color = MaterialTheme.colorScheme.onSurface,
                                reducedMotion = reducedMotion,
                            )
                        } else {
                            Text(
                                text = "Total expenses",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                            RollingPesoText(
                                text = if (maskBalances) "••••" else Money.formatPhp(totalExpenseCentavos),
                                style = PitakaAmountStyles.section,
                                color = MaterialTheme.colorScheme.onSurface,
                                reducedMotion = reducedMotion,
                            )
                        }
                    }
                }
            }
        }

        if (largeFont) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (selectedCategory != null) {
                    val pct = ((selectedCategory.totalCentavos.toDouble() / totalExpenseCentavos.toDouble()) * 100.0).roundToInt()
                    Text(
                        text = "$pct% of expenses",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = if (maskBalances) "••••" else Money.formatPhp(selectedCategory.totalCentavos),
                        style = PitakaAmountStyles.section,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    Text(
                        text = "Total expenses",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (maskBalances) "••••" else Money.formatPhp(totalExpenseCentavos),
                        style = PitakaAmountStyles.section,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

internal fun buildDailyAxisTicks(points: List<DailySpendPoint>): List<Pair<Int, Int>> {
    if (points.isEmpty()) return emptyList()
    if (points.size == 1) return listOf(0 to points[0].date.dayOfMonth)
    val firstDay = points.first().date.dayOfMonth
    val lastDay = points.last().date.dayOfMonth
    if (firstDay == 1 && points.size >= 28) {
        val matched = listOf(1, 10, 20, lastDay)
            .distinct()
            .mapNotNull { day ->
                val idx = points.indexOfFirst { it.date.dayOfMonth == day }
                if (idx >= 0) idx to day else null
            }
        if (matched.size >= 2) return matched
    }
    val tickCount = min(4, points.size)
    return (0 until tickCount)
        .map { step ->
            ((step.toFloat() / (tickCount - 1).toFloat()) * points.lastIndex).roundToInt()
        }
        .distinct()
        .map { idx -> idx to points[idx].date.dayOfMonth }
}

/**
 * Interactive day-by-day spending bar chart for a calendar month with tap/drag scrubbing,
 * gliding vertical indicator guide, and TalkBack day-stepping actions.
 */
@Composable
fun DailySpendBarChart(
    points: List<DailySpendPoint>,
    modifier: Modifier = Modifier,
    selectedEpochDay: Long? = null,
    onToggleDay: ((Long) -> Unit)? = null,
    reducedMotion: Boolean = rememberReducedMotionEnabled(),
) {
    if (points.isEmpty()) return

    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val currentOnToggleDay by rememberUpdatedState(onToggleDay)
    val currentSelectedEpochDay by rememberUpdatedState(selectedEpochDay)
    val defaultIndex = remember(points) {
        val peakIdx = points.indices.maxByOrNull { points[it].expenseCentavos } ?: 0
        if (points[peakIdx].expenseCentavos > 0L) peakIdx else points.lastIndex
    }
    var inspectedIndex by remember(points.firstOrNull()?.date, points.size) {
        mutableIntStateOf(defaultIndex.coerceIn(0, points.lastIndex))
    }
    val externalIndex = remember(points, selectedEpochDay) {
        if (selectedEpochDay == null) -1 else points.indexOfFirst { it.date.toEpochDay() == selectedEpochDay }
    }
    LaunchedEffect(externalIndex) {
        if (externalIndex >= 0) {
            inspectedIndex = externalIndex
        }
    }
    val safeIndex = inspectedIndex.coerceIn(0, points.lastIndex)
    val activePoint = points[safeIndex]

    val maxExpense = remember(points) {
        (points.maxOfOrNull { it.expenseCentavos } ?: 0L).coerceAtLeast(100L)
    }
    val averageActiveExpense = remember(points) {
        val activeDays = points.filter { it.expenseCentavos > 0L }
        if (activeDays.isEmpty()) 0L else activeDays.sumOf { it.expenseCentavos } / activeDays.size
    }
    val revealAnim = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(points.firstOrNull()?.date, points.size, reducedMotion) {
        if (reducedMotion) {
            revealAnim.snapTo(1f)
        } else {
            revealAnim.snapTo(0f)
            revealAnim.animateTo(1f, tween(380, easing = PitakaMotion.EaseOutExpo))
        }
    }
    val animatedIdx by animateFloatAsState(
        targetValue = safeIndex.toFloat(),
        animationSpec = if (reducedMotion) snap() else PitakaMotion.MorphSpring,
        label = "dailyScrubIdx",
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val inactiveBarColor = extended.chartMutedInk
    val emptyTickColor = extended.divider
    val averageLineColor = MaterialTheme.colorScheme.outline
    val gridColor = extended.divider

    val activeDateLabel = activePoint.date.format(DayShortFormatter)
    val activeOutText = Money.formatPhp(activePoint.expenseCentavos)
    val activeDesc = buildString {
        append("Daily spending chart. ")
        append(activeDateLabel)
        append(": spent ")
        append(activeOutText)
        if (activePoint.incomeCentavos > 0L) {
            append(", received ")
            append(Money.formatPhp(activePoint.incomeCentavos))
        }
        append(".")
    }

    val dailyActions = remember(points, safeIndex) {
        buildList {
            if (safeIndex > 0) {
                val prev = points[safeIndex - 1]
                add(
                    CustomAccessibilityAction("Previous day, ${prev.date.format(DayShortFormatter)}") {
                        inspectedIndex = safeIndex - 1
                        if (currentSelectedEpochDay != null) {
                            currentOnToggleDay?.invoke(prev.date.toEpochDay())
                        }
                        true
                    },
                )
            }
            if (safeIndex < points.lastIndex) {
                val next = points[safeIndex + 1]
                add(
                    CustomAccessibilityAction("Next day, ${next.date.format(DayShortFormatter)}") {
                        inspectedIndex = safeIndex + 1
                        if (currentSelectedEpochDay != null) {
                            currentOnToggleDay?.invoke(next.date.toEpochDay())
                        }
                        true
                    },
                )
            }
            if (currentOnToggleDay != null) {
                add(
                    CustomAccessibilityAction("Filter $activeDateLabel") {
                        currentOnToggleDay?.invoke(points[safeIndex].date.toEpochDay())
                        true
                    },
                )
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (largeFont) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = activeDateLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (activePoint.incomeCentavos > 0L) {
                    Text(
                        text = Money.formatPhp(activePoint.incomeCentavos, showSign = true),
                        style = PitakaAmountStyles.compact,
                        color = extended.positive,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "Spent $activeOutText",
                    style = PitakaAmountStyles.row,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (averageActiveExpense > 0L) {
                    Text(
                        text = "Avg ${formatCompactPesoAxis(averageActiveExpense)}/day",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = activeDateLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (averageActiveExpense > 0L) {
                        Text(
                            text = "Avg ${formatCompactPesoAxis(averageActiveExpense)}/d",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (activePoint.incomeCentavos > 0L) {
                        Text(
                            text = Money.formatPhp(activePoint.incomeCentavos, showSign = true),
                            style = PitakaAmountStyles.compact,
                            color = extended.positive,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = "Spent $activeOutText",
                        style = PitakaAmountStyles.row,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .focusable()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (keyEvent.key) {
                        Key.DirectionLeft -> if (safeIndex > 0) {
                            val nextIdx = safeIndex - 1
                            inspectedIndex = nextIdx
                            if (currentSelectedEpochDay != null) {
                                currentOnToggleDay?.invoke(points[nextIdx].date.toEpochDay())
                            }
                            true
                        } else false
                        Key.DirectionRight -> if (safeIndex < points.lastIndex) {
                            val nextIdx = safeIndex + 1
                            inspectedIndex = nextIdx
                            if (currentSelectedEpochDay != null) {
                                currentOnToggleDay?.invoke(points[nextIdx].date.toEpochDay())
                            }
                            true
                        } else false
                        Key.Enter, Key.Spacebar -> {
                            currentOnToggleDay?.invoke(points[safeIndex].date.toEpochDay())
                            true
                        }
                        else -> false
                    }
                }
                .semantics {
                    contentDescription = activeDesc
                    customActions = dailyActions
                }
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (size.width <= 0) return@detectTapGestures
                        val idx = ((offset.x / size.width.toFloat()) * points.size)
                            .toInt()
                            .coerceIn(0, points.lastIndex)
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        inspectedIndex = idx
                        currentOnToggleDay?.invoke(points[idx].date.toEpochDay())
                    }
                }
                .pointerInput(points) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (size.width <= 0) return@detectHorizontalDragGestures
                            val idx = ((offset.x / size.width.toFloat()) * points.size)
                                .toInt()
                                .coerceIn(0, points.lastIndex)
                            if (idx != inspectedIndex) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                inspectedIndex = idx
                                if (currentSelectedEpochDay != null && currentSelectedEpochDay != points[idx].date.toEpochDay()) {
                                    currentOnToggleDay?.invoke(points[idx].date.toEpochDay())
                                }
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            if (size.width <= 0) return@detectHorizontalDragGestures
                            val idx = ((change.position.x / size.width.toFloat()) * points.size)
                                .toInt()
                                .coerceIn(0, points.lastIndex)
                            if (idx != inspectedIndex) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                inspectedIndex = idx
                                if (currentSelectedEpochDay != null && currentSelectedEpochDay != points[idx].date.toEpochDay()) {
                                    currentOnToggleDay?.invoke(points[idx].date.toEpochDay())
                                }
                            }
                        },
                    )
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val avgDash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                        onDrawBehind {
                            val count = points.size
                            val slotWidth = size.width / count.toFloat()
                            val topPad = 4.dp.toPx()
                            val bottomPad = 2.dp.toPx()
                            val usableHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                            val baselineY = topPad + usableHeight
                            val revealProgress = revealAnim.value

                            val guideX = animatedIdx * slotWidth + slotWidth * 0.5f
                            drawLine(
                                color = primaryColor.copy(alpha = DAILY_SCRUB_GUIDE_ALPHA),
                                start = Offset(guideX, topPad),
                                end = Offset(guideX, baselineY),
                                strokeWidth = 1.5.dp.toPx(),
                            )

                            if (averageActiveExpense > 0L) {
                                val avgRatio = (averageActiveExpense.toFloat() / maxExpense.toFloat()).coerceIn(0f, 1f)
                                val avgY = baselineY - usableHeight * avgRatio
                                drawLine(
                                    color = averageLineColor,
                                    start = Offset(0f, avgY),
                                    end = Offset(size.width, avgY),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = avgDash,
                                )
                            }

                            drawLine(
                                color = gridColor,
                                start = Offset(0f, baselineY),
                                end = Offset(size.width, baselineY),
                                strokeWidth = 1.dp.toPx(),
                            )

                            val barWidth = (slotWidth * 0.62f).coerceIn(2.dp.toPx(), 10.dp.toPx())
                            val corner = CornerRadius(barWidth / 2f)
                            val minStub = 3.dp.toPx()

                            points.forEachIndexed { idx, point ->
                                val isSelected = idx == safeIndex
                                val ratio = (point.expenseCentavos.toFloat() / maxExpense.toFloat()).coerceIn(0f, 1f)
                                val barHeight = if (point.expenseCentavos > 0L) {
                                    (usableHeight * ratio * revealProgress).coerceAtLeast(minStub)
                                } else {
                                    minStub
                                }
                                val color = when {
                                    isSelected -> primaryColor
                                    point.expenseCentavos > 0L -> inactiveBarColor
                                    else -> emptyTickColor
                                }
                                val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                                drawRoundRect(
                                    color = color,
                                    topLeft = Offset(left, baselineY - barHeight),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = corner,
                                )
                            }
                        }
                    },
            )
        }

        val axisTicks = remember(points) { buildDailyAxisTicks(points) }
        val pointCount = points.size
        // Position each tick directly beneath its exact bar center rather than uniform SpaceBetween.
        Layout(
            content = {
                axisTicks.forEach { (dayIdx, day) ->
                    Text(
                        text = day.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (safeIndex == dayIdx) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { measurables, constraints ->
            val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
            val height = placeables.maxOfOrNull { it.height } ?: 0
            val totalW = constraints.maxWidth
            layout(totalW, height) {
                placeables.forEachIndexed { idx, placeable ->
                    val (dayIdx, _) = axisTicks[idx]
                    val centerX = if (pointCount > 0) {
                        ((dayIdx + 0.5f) / pointCount.toFloat()) * totalW
                    } else {
                        0f
                    }
                    val x = (centerX - placeable.width / 2f)
                        .roundToInt()
                        .coerceIn(0, (totalW - placeable.width).coerceAtLeast(0))
                    placeable.placeRelative(x, 0)
                }
            }
        }
        }
    }
}

internal data class ProportionRibbonLayout(
    val segmentWidthsPx: List<Float>,
    val gapPx: Float,
)

internal fun computeProportionRibbonLayout(
    amounts: List<Long>,
    totalWidthPx: Float,
    gapPx: Float,
    minSegmentPx: Float,
): ProportionRibbonLayout {
    if (amounts.isEmpty() || totalWidthPx <= 0f) {
        return ProportionRibbonLayout(emptyList(), 0f)
    }
    val count = amounts.size
    val gapCount = (count - 1).coerceAtLeast(0)
    val effectiveGapPx = if (gapCount > 0 && gapPx * gapCount >= totalWidthPx) {
        0f
    } else {
        gapPx
    }
    val usableWidth = (totalWidthPx - effectiveGapPx * gapCount).coerceAtLeast(0f)
    val total = amounts.sum().coerceAtLeast(1L).toFloat()
    val rawWidths = amounts.map { amount ->
        val share = amount.toFloat() / total
        (usableWidth * share).coerceAtLeast(minSegmentPx)
    }
    val sumRaw = rawWidths.sum()
    val normalizedWidths = if (sumRaw > usableWidth && sumRaw > 0f) {
        val scale = usableWidth / sumRaw
        rawWidths.map { it * scale }
    } else {
        rawWidths
    }
    return ProportionRibbonLayout(
        segmentWidthsPx = normalizedWidths,
        gapPx = effectiveGapPx,
    )
}

/** Compact horizontal proportion ribbon showing relative category share without duplicating a donut chart. */
@Composable
fun CategoryProportionRibbon(
    categories: List<CategorySpend>,
    totalExpenseCentavos: Long,
    selectedCategoryId: String?,
    modifier: Modifier = Modifier,
) {
    val active = remember(categories) { categories.filter { it.totalCentavos > 0L } }
    if (active.isEmpty() || totalExpenseCentavos <= 0L) return
    val extended = PitakaThemeDefaults.colors
    val hasSelection = selectedCategoryId != null

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(MaterialTheme.shapes.extraSmall)
            .clearAndSetSemantics {},
    ) {
        val layout = computeProportionRibbonLayout(
            amounts = active.map { it.totalCentavos },
            totalWidthPx = size.width,
            gapPx = 2.dp.toPx(),
            minSegmentPx = 2.dp.toPx(),
        )
        var cursorX = 0f
        val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        active.forEachIndexed { index, item ->
            val segW = layout.segmentWidthsPx.getOrElse(index) { 0f }
            if (segW > 0f) {
                val color = extended.categoryToneFor(item.categoryName).content
                val alpha = if (hasSelection && item.categoryId != selectedCategoryId) 0.45f else 1f
                drawRoundRect(
                    color = color.copy(alpha = alpha),
                    topLeft = Offset(cursorX, 0f),
                    size = Size(segW.coerceAtMost((size.width - cursorX).coerceAtLeast(0f)), size.height),
                    cornerRadius = corner,
                )
            }
            cursorX += segW + layout.gapPx
        }
    }
}

/** Interactive category spend bar list shared across History and Insights. */
@Composable
fun CategorySpendBarList(
    categories: List<CategorySpend>,
    totalExpenseCentavos: Long,
    selectedCategoryId: String?,
    reducedMotion: Boolean,
    onToggleCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val maxCategory = remember(categories) {
        (categories.maxOfOrNull { it.totalCentavos } ?: 1L).coerceAtLeast(1L)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        categories.forEach { item ->
            key(item.categoryId) {
                val pctOfTotal = if (totalExpenseCentavos > 0L) {
                    ((item.totalCentavos.toDouble() / totalExpenseCentavos.toDouble()) * 100.0).roundToInt()
                } else {
                    0
                }
                val barTarget = (item.totalCentavos.toFloat() / maxCategory.toFloat()).coerceIn(0.05f, 1f)
                val animatedBarState = animateFloatAsState(
                    targetValue = barTarget,
                    animationSpec = if (reducedMotion) snap() else tween(320, easing = PitakaMotion.EaseOutExpo),
                    label = "catBar_${item.categoryId}",
                )
                val isSelected = selectedCategoryId == item.categoryId
                val barHue = extended.categoryToneFor(item.categoryName).content
                val rowBg = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                val textColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                val trackColor = if (isSelected) MaterialTheme.colorScheme.surface else extended.control

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(rowBg)
                        .clickable(role = Role.Button) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleCategory(item.categoryId)
                        }
                        .semantics(mergeDescendants = true) {
                            selected = isSelected
                            contentDescription = "${item.categoryName}: ${Money.formatPhp(item.totalCentavos)}, $pctOfTotal percent of monthly expenses"
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (largeFont) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(16.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(barHue),
                            )
                            Text(
                                text = item.categoryName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = Money.formatPhp(item.totalCentavos),
                                style = PitakaAmountStyles.row,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$pctOfTotal%",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) textColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(16.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(barHue),
                                )
                                Text(
                                    text = item.categoryName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = textColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = Money.formatPhp(item.totalCentavos),
                                    style = PitakaAmountStyles.row,
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$pctOfTotal%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) textColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    // Defer animated fill fraction to Draw phase to avoid per-frame relayout.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .drawBehind {
                                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                                drawRoundRect(color = trackColor, cornerRadius = corner)
                                val fillW = size.width * animatedBarState.value.coerceIn(0f, 1f)
                                if (fillW > 0.5f) {
                                    drawRoundRect(
                                        color = barHue,
                                        size = Size(fillW, size.height),
                                        cornerRadius = corner,
                                    )
                                }
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(
    color: Color,
    label: String,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(10.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

internal fun formatCompactPesoAxis(centavos: Long): String {
    val pesos = centavos / 100.0
    val absPesos = kotlin.math.abs(pesos)
    val sign = if (centavos < 0L) "-" else ""
    return when {
        absPesos >= 999_500_000.0 -> "${sign}₱${String.format(Locale.US, "%.1fB", absPesos / 1_000_000_000.0)}"
        absPesos >= 999_500.0 -> "${sign}₱${String.format(Locale.US, "%.1fM", absPesos / 1_000_000.0)}"
        absPesos >= 10_000.0 -> "${sign}₱${(absPesos / 1_000.0).roundToInt()}k"
        absPesos >= 1_000.0 -> {
            val formatted = String.format(Locale.US, "%.1fk", absPesos / 1_000.0)
            val clean = if (formatted.endsWith(".0k")) formatted.dropLast(3) + "k" else formatted
            "${sign}₱$clean"
        }
        else -> "${sign}₱${absPesos.roundToInt()}"
    }
}
