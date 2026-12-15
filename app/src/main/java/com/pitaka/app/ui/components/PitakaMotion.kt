package com.pitaka.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlin.math.roundToInt

/**
 * Shared motion values. Exits are faster than entrances.
 */
object PitakaMotion {
    val EaseOutExpo = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    const val PressMs = 120
    const val StateMs = 200
    const val EnterMs = 250
    const val ExitMs = 165
}

/**
 * Small press-down scale, applied in the draw phase so layout never moves.
 */
fun Modifier.tactilePress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f,
    reducedMotion: Boolean = false,
): Modifier = composed {
    if (reducedMotion) return@composed this
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = if (isPressed) {
            tween(durationMillis = PitakaMotion.PressMs, easing = PitakaMotion.EaseOutExpo)
        } else {
            spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium)
        },
        label = "tactilePressScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Peso amount whose digits roll when the value changes. Scales font size down smoothly
 * when a large font scale or long figure would overflow available width, so digits never clip.
 * TalkBack and tests read the whole amount as one string.
 */
@Composable
fun RollingPesoText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = rememberReducedMotionEnabled(),
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier) {
        val fittedStyle = remember(text, style, density, constraints.maxWidth, constraints.hasBoundedWidth) {
            if (!constraints.hasBoundedWidth || constraints.maxWidth <= 0 || !style.fontSize.isSp) {
                style
            } else {
                var sizeSp = style.fontSize.value
                var candidate = style
                while (sizeSp > 12f) {
                    val measured = textMeasurer.measure(
                        text = AnnotatedString(text),
                        style = candidate,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (measured.size.width <= constraints.maxWidth) break
                    sizeSp = (sizeSp - 2f).coerceAtLeast(12f)
                    val ratio = sizeSp / style.fontSize.value
                    candidate = style.copy(
                        fontSize = sizeSp.sp,
                        lineHeight = if (style.lineHeight.isSp) (style.lineHeight.value * ratio).sp else style.lineHeight,
                    )
                }
                candidate
            }
        }

        if (reducedMotion || text.length > 22) {
            Text(
                text = text,
                style = fittedStyle,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Row(
                modifier = Modifier.clearAndSetSemantics {
                    this.text = AnnotatedString(text)
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                text.forEachIndexed { index, ch ->
                    val slotKey = text.length - index
                    key(slotKey) {
                        if (ch.isDigit()) {
                            AnimatedContent(
                                targetState = ch,
                                transitionSpec = {
                                    val up = targetState > initialState
                                    val enter = slideInVertically(
                                        animationSpec = tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo),
                                        initialOffsetY = { full ->
                                            if (up) (full * 0.55f).roundToInt() else -(full * 0.55f).roundToInt()
                                        },
                                    ) + fadeIn(tween(150))
                                    val exit = slideOutVertically(
                                        animationSpec = tween(PitakaMotion.ExitMs, easing = PitakaMotion.EaseOutExpo),
                                        targetOffsetY = { full ->
                                            if (up) -(full * 0.55f).roundToInt() else (full * 0.55f).roundToInt()
                                        },
                                    ) + fadeOut(tween(120))
                                    enter togetherWith exit
                                },
                                label = "pesoDigit_$slotKey",
                            ) { digit ->
                                Text(
                                    text = digit.toString(),
                                    style = fittedStyle,
                                    color = color,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        } else {
                            Text(
                                text = ch.toString(),
                                style = fittedStyle,
                                color = color,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Segmented control. Selected segment is solid blue; the track is a quiet grey.
 * Each segment is at least 48dp tall and grows with the font size.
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(MaterialTheme.shapes.medium)
            .background(extended.control)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selectedOption
            val container by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.StateMs),
                label = "segmentContainer",
            )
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
                    .background(container)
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

/**
 * Selectable chip. Unselected: quiet grey. Selected: solid blue with white (light) or
 * dark (dark mode) text. 40dp visual height, 48dp touch target via M3 Surface.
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

    val targetContainer = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
        selected -> MaterialTheme.colorScheme.primary
        else -> extended.control
    }
    val targetContent = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        selected -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = if (reducedMotion) snap() else tween(160),
        label = "chipContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = targetContent,
        animationSpec = if (reducedMotion) snap() else tween(160),
        label = "chipContent",
    )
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
        enabled = enabled,
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor,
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
