package com.pitaka.app.ui.components

import androidx.compose.animation.animateColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitaka.app.ui.theme.PitakaDisplayFamily
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Shared motion timings and calibrated spring physics. Exits stay faster than entrances. */
object PitakaMotion {
    val EaseOutExpo = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    val TactileSpring = spring<Float>(
        dampingRatio = 0.68f,
        stiffness = Spring.StiffnessMedium,
    )

    val MorphSpring = spring<Float>(
        dampingRatio = 0.74f,
        stiffness = 440f,
    )

    val StampSlamSpring = spring<Float>(
        dampingRatio = 0.46f,
        stiffness = 520f,
    )

    val LiquidSettleSpring = spring<Float>(
        dampingRatio = 0.62f,
        stiffness = 220f,
    )

    const val PressMs = 110
    const val StateMs = 200
    const val EnterMs = 240
    const val ExitMs = 160
}

/** Press-down spring scale applied in the layer/draw phase via Modifier.Node (zero recomposition). */
fun Modifier.tactilePress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f,
    reducedMotion: Boolean = false,
): Modifier = if (reducedMotion) {
    this
} else {
    this then TactilePressElement(
        interactionSource = interactionSource,
        pressedScale = pressedScale,
    )
}

private data class TactilePressElement(
    val interactionSource: MutableInteractionSource,
    val pressedScale: Float,
) : ModifierNodeElement<TactilePressNode>() {
    override fun create(): TactilePressNode = TactilePressNode(
        interactionSource = interactionSource,
        pressedScale = pressedScale,
    )

    override fun update(node: TactilePressNode) {
        node.updateParams(
            newInteractionSource = interactionSource,
            newPressedScale = pressedScale,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "tactilePress"
        properties["pressedScale"] = pressedScale
    }
}

private class TactilePressNode(
    private var interactionSource: MutableInteractionSource,
    private var pressedScale: Float,
) : Modifier.Node(), LayoutModifierNode {
    private var scaleAnim = Animatable(1f)
    private var collectJob: Job? = null
    private var animJob: Job? = null

    override fun onAttach() {
        startCollecting()
    }

    override fun onDetach() {
        collectJob?.cancel()
        collectJob = null
        animJob?.cancel()
        animJob = null
        scaleAnim = Animatable(1f)
    }

    override fun onReset() {
        collectJob?.cancel()
        collectJob = null
        animJob?.cancel()
        animJob = null
        scaleAnim = Animatable(1f)
    }

    fun updateParams(
        newInteractionSource: MutableInteractionSource,
        newPressedScale: Float,
    ) {
        pressedScale = newPressedScale
        if (interactionSource !== newInteractionSource) {
            interactionSource = newInteractionSource
            animJob?.cancel()
            animJob = null
            if (isAttached) {
                animJob = coroutineScope.launch { scaleAnim.snapTo(1f) }
                startCollecting()
            } else {
                scaleAnim = Animatable(1f)
            }
        }
    }

    private fun startCollecting() {
        collectJob?.cancel()
        val source = interactionSource
        collectJob = coroutineScope.launch {
            var activePresses = 0
            source.interactions.collect { interaction ->
                val wasPressed = activePresses > 0
                when (interaction) {
                    is PressInteraction.Press -> activePresses++
                    is PressInteraction.Release,
                    is PressInteraction.Cancel -> activePresses = (activePresses - 1).coerceAtLeast(0)
                }
                val isPressed = activePresses > 0
                if (isPressed != wasPressed) {
                    animJob?.cancel()
                    animJob = coroutineScope.launch {
                        if (isPressed) {
                            scaleAnim.animateTo(
                                targetValue = pressedScale,
                                animationSpec = tween(
                                    durationMillis = PitakaMotion.PressMs,
                                    easing = PitakaMotion.EaseOutExpo,
                                ),
                            )
                        } else {
                            scaleAnim.animateTo(
                                targetValue = 1f,
                                animationSpec = PitakaMotion.TactileSpring,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val s = scaleAnim.value
                scaleX = s
                scaleY = s
            }
        }
    }
}

private class RollTextState(
    var lastText: String,
    var direction: Float = 1f,
)

private fun parsePesoNumericValue(text: String): Double? {
    val cleaned = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '-', '.' -> append(ch)
                in '0'..'9' -> append(ch)
            }
        }
    }
    return cleaned.toDoubleOrNull()
}

/**
 * Peso amount that auto-fits available width without subcomposition and performs a subtle
 * draw-phase vertical roll when the displayed value changes after initial composition.
 * TalkBack and tests read the full amount natively as one string.
 */
@Composable
fun RollingPesoText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = rememberReducedMotionEnabled(),
    digitDurationMs: Int = PitakaMotion.EnterMs,
) {
    val rollState = remember { RollTextState(lastText = text) }
    val rollProgress = remember { Animatable(1f) }
    val density = LocalDensity.current
    val maxShiftPx = remember(density) { with(density) { 10.dp.toPx() } }

    LaunchedEffect(text, reducedMotion) {
        if (text != rollState.lastText) {
            val prevNumeric = parsePesoNumericValue(rollState.lastText)
            val nextNumeric = parsePesoNumericValue(text)
            val isMaskToggle = prevNumeric == null || nextNumeric == null
            val goingUp = if (prevNumeric != null && nextNumeric != null) {
                nextNumeric >= prevNumeric
            } else {
                true
            }
            rollState.lastText = text
            if (reducedMotion || isMaskToggle || text.length > 22) {
                rollProgress.snapTo(1f)
            } else {
                rollState.direction = if (goingUp) 1f else -1f
                rollProgress.snapTo(0f)
                rollProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(digitDurationMs, easing = PitakaMotion.EaseOutExpo),
                )
            }
        }
    }

    val autoSize = remember(style.fontSize) {
        if (style.fontSize.isSp && style.fontSize.value > 12f) {
            TextAutoSize.StepBased(
                minFontSize = 12.sp,
                maxFontSize = style.fontSize,
                stepSize = 2.sp,
            )
        } else {
            null
        }
    }

    BasicText(
        text = text,
        style = style.copy(
            color = color,
            lineHeight = if (autoSize != null) TextUnit.Unspecified else style.lineHeight,
        ),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        autoSize = autoSize,
        modifier = modifier.graphicsLayer {
            val p = rollProgress.value
            if (p < 0.999f) {
                translationY = (1f - p) * maxShiftPx * rollState.direction
                alpha = 0.25f + 0.75f * p
            }
        },
    )
}

/**
 * Spring-sliding segmented control. The active thumb glides continuously across slots in the
 * draw phase with subtle velocity stretch, avoiding layout passes during animation.
 */
@Composable
fun <T> PitakaSlidingSegmentBar(
    options: List<T>,
    selectedOption: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = rememberReducedMotionEnabled(),
) {
    if (options.isEmpty()) return
    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val fontScale = LocalDensity.current.fontScale
    val selectedIndex = options.indexOf(selectedOption).coerceAtLeast(0)

    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (reducedMotion) snap() else PitakaMotion.MorphSpring,
        label = "slidingSegmentIndex",
    )

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val useScrollableStrip = options.size >= 3 && (
            fontScale >= 1.35f ||
                (options.size >= 4 && maxWidth <= 360.dp)
            )
        if (useScrollableStrip) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(extended.control)
                    .border(1.dp, extended.divider, MaterialTheme.shapes.medium)
                    .horizontalScroll(rememberScrollState())
                    .padding(4.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEach { option ->
                    val isSelected = option == selectedOption
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) primaryColor else Color.Transparent,
                        animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.StateMs),
                        label = "scrollableSegmentBg",
                    )
                    val content by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.StateMs),
                        label = "scrollableSegmentContent",
                    )
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(bgColor)
                            .selectable(
                                selected = isSelected,
                                role = Role.Tab,
                                onClick = {
                                    if (!isSelected) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelect(option)
                                    }
                                },
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = labelFor(option),
                            style = MaterialTheme.typography.labelLarge,
                            color = content,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clip(MaterialTheme.shapes.medium)
                    .background(extended.control)
                    .border(1.dp, extended.divider, MaterialTheme.shapes.medium)
                    .padding(4.dp)
                    .drawBehind {
                        val count = options.size
                        if (count <= 0) return@drawBehind
                        val gapPx = 4.dp.toPx()
                        val slotWidth = ((size.width - gapPx * (count - 1)) / count.toFloat()).coerceAtLeast(1f)
                        val travel = abs(animatedIndex - selectedIndex.toFloat()).coerceIn(0f, 1f)
                        val stretchPx = slotWidth * 0.08f * travel
                        val baseLeft = animatedIndex * (slotWidth + gapPx)
                        val ltrLeft = (baseLeft - stretchPx * 0.5f).coerceIn(0f, (size.width - slotWidth).coerceAtLeast(0f))
                        val width = (slotWidth + stretchPx).coerceAtMost(size.width - ltrLeft)
                        val left = if (layoutDirection == LayoutDirection.Rtl) {
                            (size.width - ltrLeft - width).coerceAtLeast(0f)
                        } else {
                            ltrLeft
                        }
                        val corner = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                        drawRoundRect(
                            color = primaryColor,
                            topLeft = Offset(left, 0f),
                            size = Size(width, size.height),
                            cornerRadius = corner,
                        )
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    options.forEach { option ->
                        val isSelected = option == selectedOption
                        val content by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.StateMs),
                            label = "segmentContent",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .clip(MaterialTheme.shapes.small)
                                .selectable(
                                    selected = isSelected,
                                    role = Role.Tab,
                                    onClick = {
                                        if (!isSelected) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelect(option)
                                        }
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = labelFor(option),
                                style = MaterialTheme.typography.labelLarge,
                                color = content,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tactile selectable chip with spring press physics.
 * 40dp visual height with 48dp minimum touch target handled by M3 Surface.
 */
@Composable
fun PitakaChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color? = null,
    enabled: Boolean = true,
    reducedMotion: Boolean = rememberReducedMotionEnabled(),
) {
    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val interactionSource = remember { MutableInteractionSource() }

    val chipVisualState = when {
        !enabled -> 0
        selected -> 1
        else -> 2
    }
    val transition = updateTransition(targetState = chipVisualState, label = "pitakaChipState")
    val colorSpec = if (reducedMotion) snap<Color>() else tween(140)
    val containerColor by transition.animateColor(
        transitionSpec = { colorSpec },
        label = "chipContainer",
    ) { state ->
        when (state) {
            0 -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            1 -> MaterialTheme.colorScheme.primary
            else -> extended.control
        }
    }
    val contentColor by transition.animateColor(
        transitionSpec = { colorSpec },
        label = "chipContent",
    ) { state ->
        when (state) {
            0 -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            1 -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurface
        }
    }
    val borderColor by transition.animateColor(
        transitionSpec = { colorSpec },
        label = "chipBorder",
    ) { state ->
        when (state) {
            0 -> Color.Transparent
            1 -> MaterialTheme.colorScheme.primary
            else -> extended.divider
        }
    }
    val iconColor = when {
        !enabled -> contentColor
        selected -> MaterialTheme.colorScheme.onPrimary
        leadingIconTint != null -> leadingIconTint
        else -> contentColor
    }

    Surface(
        selected = selected,
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        enabled = enabled,
        modifier = modifier.tactilePress(
            interactionSource = interactionSource,
            pressedScale = 0.95f,
            reducedMotion = reducedMotion,
        ),
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = if (largeFont) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Tactile Filipino "BAYAD" rubber-stamp seal for settled utang and paid bills.
 * Triggers a one-shot spring slam impact when [animateSlam] is true; settles instantly
 * under reduced motion.
 */
@Composable
fun BayadStamp(
    modifier: Modifier = Modifier,
    compact: Boolean = true,
    animateSlam: Boolean = false,
    reducedMotion: Boolean = rememberReducedMotionEnabled(),
) {
    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    var hasSlammed by remember { mutableStateOf(false) }
    val stampScale = remember { Animatable(if (animateSlam && !reducedMotion) 1.65f else 1f) }
    val stampRotation = remember { Animatable(if (animateSlam && !reducedMotion) -14f else -4.5f) }
    val stampAlpha = remember { Animatable(if (animateSlam && !reducedMotion) 0.25f else 1f) }

    LaunchedEffect(animateSlam, reducedMotion) {
        if (animateSlam && !reducedMotion && !hasSlammed) {
            hasSlammed = true
            stampScale.snapTo(1.65f)
            stampRotation.snapTo(-14f)
            stampAlpha.snapTo(0.25f)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            coroutineScope {
                launch { stampScale.animateTo(1f, PitakaMotion.StampSlamSpring) }
                launch { stampRotation.animateTo(-4.5f, PitakaMotion.StampSlamSpring) }
                launch { stampAlpha.animateTo(1f, tween(140)) }
            }
        } else {
            stampScale.snapTo(1f)
            stampRotation.snapTo(-4.5f)
            stampAlpha.snapTo(1f)
        }
    }

    val inkColor = extended.positive
    val bgColor = extended.positiveContainer
    val horizontalPad = if (compact) 8.dp else 12.dp
    val verticalPad = if (compact) 3.dp else 5.dp

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = stampScale.value
                scaleY = stampScale.value
                rotationZ = stampRotation.value
                alpha = stampAlpha.value
            }
            .clip(MaterialTheme.shapes.extraSmall)
            .background(bgColor)
            .border(
                width = 1.5.dp,
                color = inkColor.copy(alpha = 0.85f),
                shape = MaterialTheme.shapes.extraSmall,
            )
            .padding(2.dp)
            .border(
                width = 0.75.dp,
                color = inkColor.copy(alpha = 0.45f),
                shape = RoundedCornerShape(4.dp),
            )
            .padding(horizontal = horizontalPad, vertical = verticalPad)
            .clearAndSetSemantics { contentDescription = "Paid in full" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "BAYAD",
            style = TextStyle(
                fontFamily = PitakaDisplayFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 12.sp else 13.sp,
                lineHeight = if (compact) 14.sp else 16.sp,
                letterSpacing = 0.8.sp,
            ),
            color = inkColor,
            maxLines = 1,
        )
    }
}
