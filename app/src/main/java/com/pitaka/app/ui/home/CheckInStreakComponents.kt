package com.pitaka.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitaka.app.domain.calculator.CheckInDaySlot
import com.pitaka.app.domain.calculator.CheckInDayStatus
import com.pitaka.app.domain.calculator.LoggingStreakSummary
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.SecondaryButton
import com.pitaka.app.ui.components.tactilePress
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaDisplayFamily
import com.pitaka.app.ui.theme.PitakaExtendedColors
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Tactile, event-driven topbar check-in badge.
 * Uses synchronized color transitions, rolling day-count animation, tactile press physics,
 * and a single-shot spring pop + expanding ring ripple when checking in or extending a streak.
 * Never runs infinite loops and collapses cleanly under reduced motion.
 */
@Composable
fun CheckInStreakBadge(
    streak: LoggingStreakSummary,
    extended: PitakaExtendedColors,
    reducedMotion: Boolean,
    haptics: HapticFeedback,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val stateTransition = updateTransition(
        targetState = streak.checkedInToday,
        label = "streakBadgeState",
    )
    val colorSpec = if (reducedMotion) snap<Color>() else tween<Color>(PitakaMotion.StateMs)

    val containerColor by stateTransition.animateColor(
        transitionSpec = { colorSpec },
        label = "streakBadgeBg",
    ) { checked ->
        if (checked) extended.positiveContainer else extended.control
    }
    val borderColor by stateTransition.animateColor(
        transitionSpec = { colorSpec },
        label = "streakBadgeBorder",
    ) { checked ->
        if (checked) extended.positive.copy(alpha = 0.38f) else extended.divider
    }
    val contentColor by stateTransition.animateColor(
        transitionSpec = { colorSpec },
        label = "streakBadgeContent",
    ) { checked ->
        if (checked) extended.positive else MaterialTheme.colorScheme.onSurfaceVariant
    }

    val celebrateScale = remember { Animatable(1f) }
    val ringProgress = remember { Animatable(0f) }
    var previousCheckedIn by remember { mutableStateOf(streak.checkedInToday) }
    var previousStreakDays by remember { mutableIntStateOf(streak.currentStreakDays) }

    LaunchedEffect(streak.checkedInToday, streak.currentStreakDays, reducedMotion) {
        val justCheckedIn = streak.checkedInToday && !previousCheckedIn
        val justIncremented = streak.currentStreakDays > previousStreakDays
        previousCheckedIn = streak.checkedInToday
        previousStreakDays = streak.currentStreakDays

        if (justCheckedIn || justIncremented) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (!reducedMotion) {
                coroutineScope {
                    launch {
                        celebrateScale.snapTo(1.14f)
                        celebrateScale.animateTo(1f, PitakaMotion.StampSlamSpring)
                    }
                    launch {
                        ringProgress.snapTo(0f)
                        ringProgress.animateTo(1f, tween(420, easing = PitakaMotion.EaseOutExpo))
                        ringProgress.snapTo(0f)
                    }
                }
            } else {
                celebrateScale.snapTo(1f)
                ringProgress.snapTo(0f)
            }
        } else {
            celebrateScale.snapTo(1f)
            ringProgress.snapTo(0f)
        }
    }

    val dayWord = if (streak.currentStreakDays == 1) "day" else "days"
    val statusPhrase = when {
        streak.loggedToday -> "logged today"
        streak.markedNoSpendToday -> "no gastos checked in today"
        else -> "open today"
    }
    val accessibilityLabel = "Logging streak: ${streak.currentStreakDays} $dayWord, $statusPhrase. Open check-in passbook"

    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = contentColor),
                role = Role.Button,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .clearAndSetSemantics {
                contentDescription = accessibilityLabel
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .drawBehind {
                    val progress = ringProgress.value
                    if (progress > 0.001f && progress < 0.999f) {
                        val expandPx = 10.dp.toPx() * progress
                        val strokePx = 1.5.dp.toPx()
                        val cornerPx = 12.dp.toPx() + expandPx * 0.5f
                        drawRoundRect(
                            color = extended.positive.copy(alpha = (1f - progress) * 0.45f),
                            topLeft = Offset(-expandPx, -expandPx),
                            size = Size(size.width + expandPx * 2f, size.height + expandPx * 2f),
                            cornerRadius = CornerRadius(cornerPx, cornerPx),
                            style = Stroke(width = strokePx),
                        )
                    }
                }
                .graphicsLayer {
                    scaleX = celebrateScale.value
                    scaleY = celebrateScale.value
                }
                .tactilePress(
                    interactionSource = interactionSource,
                    pressedScale = 0.94f,
                    reducedMotion = reducedMotion,
                )
                .heightIn(min = 34.dp)
                .clip(MaterialTheme.shapes.small)
                .background(containerColor)
                .border(1.dp, borderColor, MaterialTheme.shapes.small)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = streak.checkedInToday,
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (scaleIn(PitakaMotion.TactileSpring) + fadeIn(tween(140))) togetherWith
                            (scaleOut(tween(100)) + fadeOut(tween(100)))
                    }
                },
                label = "streakBadgeIcon",
            ) { checked ->
                Icon(
                    imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp),
                )
            }

            AnimatedContent(
                targetState = streak.currentStreakDays,
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val up = targetState > initialState
                        val enter = slideInVertically(
                            animationSpec = tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo),
                            initialOffsetY = { full ->
                                if (up) (full * 0.6f).roundToInt() else -(full * 0.6f).roundToInt()
                            },
                        ) + fadeIn(tween(140))
                        val exit = slideOutVertically(
                            animationSpec = tween(PitakaMotion.ExitMs, easing = PitakaMotion.EaseOutExpo),
                            targetOffsetY = { full ->
                                if (up) -(full * 0.6f).roundToInt() else (full * 0.6f).roundToInt()
                            },
                        ) + fadeOut(tween(100))
                        enter togetherWith exit
                    }
                },
                label = "streakBadgeCount",
            ) { days ->
                Text(
                    text = "${days}d",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * Tactile Check-in Passbook modal sheet opened from the topbar streak badge.
 * Displays real streak totals, a 7-day punchcard stamp strip, and direct check-in actions.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CheckInPassbookSheet(
    streak: LoggingStreakSummary,
    todayEpochDay: Long,
    reducedMotion: Boolean,
    extended: PitakaExtendedColors,
    haptics: HapticFeedback,
    onDismiss: () -> Unit,
    onOpenQuickAddExpense: () -> Unit,
    onToggleNoSpendToday: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val slots = remember(streak.last7Days, streak.loggedToday, streak.markedNoSpendToday, todayEpochDay) {
        if (streak.last7Days.size == 7) {
            streak.last7Days
        } else {
            ((todayEpochDay - 6L)..todayEpochDay).map { day ->
                val isToday = day == todayEpochDay
                val status = when {
                    isToday && streak.loggedToday -> CheckInDayStatus.LOGGED
                    isToday && streak.markedNoSpendToday -> CheckInDayStatus.NO_SPEND
                    else -> CheckInDayStatus.OPEN
                }
                CheckInDaySlot(
                    epochDay = day,
                    status = status,
                    isToday = isToday,
                )
            }
        }
    }

    var previousCheckedIn by remember { mutableStateOf(streak.checkedInToday) }
    var stampSlamNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(streak.checkedInToday) {
        if (streak.checkedInToday && !previousCheckedIn) {
            stampSlamNonce++
        }
        previousCheckedIn = streak.checkedInToday
    }

    val helperCopy = when {
        streak.loggedToday -> "Today's ledger entry kept your check-in rhythm going."
        streak.markedNoSpendToday -> "Marked as a no-gastos day. No fake ₱0 transaction needed."
        streak.currentStreakDays > 0 -> {
            val word = if (streak.currentStreakDays == 1) "day" else "days"
            "Log an entry or mark today as no gastos to extend your ${streak.currentStreakDays}-$word streak."
        }
        else -> "Log any transaction or mark a no-gastos day to start your daily check-in rhythm."
    }

    val largeFont = LocalDensity.current.fontScale >= 1.35f

    PitakaModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Passbook summary card with ink-stamped status seal
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = extended.resiboPaper,
                border = BorderStroke(1.dp, extended.resiboBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val headerTextBlock: @Composable (Modifier) -> Unit = { colModifier ->
                        Column(
                            modifier = colModifier,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Check-in passbook",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.semantics { heading() },
                            )
                            AnimatedContent(
                                targetState = streak.currentStreakDays,
                                transitionSpec = {
                                    if (reducedMotion) {
                                        EnterTransition.None togetherWith ExitTransition.None
                                    } else {
                                        val up = targetState > initialState
                                        val enter = slideInVertically(
                                            animationSpec = tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo),
                                            initialOffsetY = { full ->
                                                if (up) (full * 0.45f).roundToInt() else -(full * 0.45f).roundToInt()
                                            },
                                        ) + fadeIn(tween(150))
                                        val exit = slideOutVertically(
                                            animationSpec = tween(PitakaMotion.ExitMs, easing = PitakaMotion.EaseOutExpo),
                                            targetOffsetY = { full ->
                                                if (up) -(full * 0.45f).roundToInt() else (full * 0.45f).roundToInt()
                                            },
                                        ) + fadeOut(tween(110))
                                        enter togetherWith exit
                                    }
                                },
                                label = "passbookHeroStreak",
                            ) { days ->
                                val unit = if (days == 1) "day" else "days"
                                Text(
                                    text = "$days $unit",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                    color = extended.resiboInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    if (largeFont) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            headerTextBlock(Modifier.fillMaxWidth())
                            CheckInStatusStamp(
                                loggedToday = streak.loggedToday,
                                markedNoSpendToday = streak.markedNoSpendToday,
                                slamNonce = stampSlamNonce,
                                reducedMotion = reducedMotion,
                                extended = extended,
                                haptics = haptics,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            headerTextBlock(Modifier.weight(1f))
                            CheckInStatusStamp(
                                loggedToday = streak.loggedToday,
                                markedNoSpendToday = streak.markedNoSpendToday,
                                slamNonce = stampSlamNonce,
                                reducedMotion = reducedMotion,
                                extended = extended,
                                haptics = haptics,
                            )
                        }
                    }

                    PitakaDivider()

                    if (largeFont) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PassbookMetric(label = "Best streak", value = "${streak.bestStreakDays}d")
                            PassbookMetric(label = "Last 7 days", value = "${streak.activeDaysLast7} / 7")
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            PassbookMetric(
                                label = "Best streak",
                                value = "${streak.bestStreakDays}d",
                                modifier = Modifier.weight(1f),
                            )
                            PassbookMetric(
                                label = "Last 7 days",
                                value = "${streak.activeDaysLast7} / 7",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // 7-day punchcard strip
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "7-day stamp card",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    slots.forEachIndexed { index, slot ->
                        PunchcardDayCell(
                            slot = slot,
                            index = index,
                            reducedMotion = reducedMotion,
                            extended = extended,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PunchcardLegendItem(
                        label = "Logged",
                        marker = {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = extended.positive,
                                modifier = Modifier.size(13.dp),
                            )
                        },
                    )
                    PunchcardLegendItem(
                        label = "No gastos (₱0)",
                        marker = {
                            Text(
                                text = "₱0",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = extended.positive,
                            )
                        },
                    )
                    PunchcardLegendItem(
                        label = "Open",
                        marker = {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(extended.divider),
                            )
                        },
                    )
                }
            }

            Text(
                text = helperCopy,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )

            // Direct actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrimaryButton(
                    text = "Log today's gastos",
                    onClick = {
                        onDismiss()
                        onOpenQuickAddExpense()
                    },
                )

                if (!streak.loggedToday) {
                    SecondaryButton(
                        text = if (streak.markedNoSpendToday) {
                            "Undo no gastos check-in"
                        } else {
                            "Mark no gastos today"
                        },
                        onClick = onToggleNoSpendToday,
                    )
                }

                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenSettings()
                    },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "Streak settings in Profile",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckInStatusStamp(
    loggedToday: Boolean,
    markedNoSpendToday: Boolean,
    slamNonce: Int,
    reducedMotion: Boolean,
    extended: PitakaExtendedColors,
    haptics: HapticFeedback,
) {
    val isStamped = loggedToday || markedNoSpendToday
    val stampScale = remember { Animatable(1f) }
    val stampRotation = remember { Animatable(if (isStamped) -4.5f else 0f) }
    val stampAlpha = remember { Animatable(1f) }

    LaunchedEffect(slamNonce, isStamped, reducedMotion) {
        if (slamNonce > 0 && isStamped) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            if (!reducedMotion) {
                stampScale.snapTo(1.65f)
                stampRotation.snapTo(-14f)
                stampAlpha.snapTo(0.25f)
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
        } else {
            stampScale.snapTo(1f)
            stampRotation.snapTo(if (isStamped) -4.5f else 0f)
            stampAlpha.snapTo(1f)
        }
    }

    if (isStamped) {
        val label = if (loggedToday) "LOGGED" else "NO GASTOS"
        val inkColor = extended.positive
        val bgColor = extended.positiveContainer
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = stampScale.value
                    scaleY = stampScale.value
                    rotationZ = stampRotation.value
                    alpha = stampAlpha.value
                }
                .clip(MaterialTheme.shapes.extraSmall)
                .background(bgColor)
                .border(1.5.dp, inkColor.copy(alpha = 0.85f), MaterialTheme.shapes.extraSmall)
                .padding(2.dp)
                .border(0.75.dp, inkColor.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                .padding(horizontal = 9.dp, vertical = 4.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = PitakaDisplayFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.8.sp,
                ),
                color = inkColor,
                maxLines = 1,
            )
        }
    } else {
        Box(
            modifier = Modifier
                .clip(MaterialTheme.shapes.extraSmall)
                .background(extended.control)
                .border(1.dp, extended.divider, MaterialTheme.shapes.extraSmall)
                .padding(horizontal = 9.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "OPEN TODAY",
                style = TextStyle(
                    fontFamily = PitakaDisplayFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.6.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PassbookMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = PitakaAmountStyles.section,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PunchcardDayCell(
    slot: CheckInDaySlot,
    index: Int,
    reducedMotion: Boolean,
    extended: PitakaExtendedColors,
    modifier: Modifier = Modifier,
) {
    val date = remember(slot.epochDay) { LocalDate.ofEpochDay(slot.epochDay) }
    val weekdayLetter = remember(date) {
        date.dayOfWeek.getDisplayName(DateTextStyle.NARROW, Locale.US)
    }
    val weekdayFull = remember(date) {
        date.dayOfWeek.getDisplayName(DateTextStyle.SHORT, Locale.US)
    }

    val cellScale = remember { Animatable(if (reducedMotion) 1f else 0.82f) }
    var previousStatus by remember { mutableStateOf(slot.status) }

    LaunchedEffect(Unit) {
        if (reducedMotion) {
            cellScale.snapTo(1f)
        } else {
            delay(index * 24L)
            cellScale.animateTo(1f, PitakaMotion.TactileSpring)
        }
    }

    LaunchedEffect(slot.status, reducedMotion) {
        val justStamped = previousStatus == CheckInDayStatus.OPEN && slot.status != CheckInDayStatus.OPEN
        previousStatus = slot.status
        if (justStamped && !reducedMotion) {
            cellScale.snapTo(1.22f)
            cellScale.animateTo(1f, PitakaMotion.StampSlamSpring)
        }
    }

    val targetBg = when (slot.status) {
        CheckInDayStatus.LOGGED -> extended.positiveContainer
        CheckInDayStatus.NO_SPEND -> extended.positiveContainer
        CheckInDayStatus.OPEN -> extended.control
    }
    val targetBorder = when {
        slot.status == CheckInDayStatus.LOGGED -> extended.positive.copy(alpha = 0.55f)
        slot.status == CheckInDayStatus.NO_SPEND -> extended.positive.copy(alpha = 0.55f)
        slot.isToday -> MaterialTheme.colorScheme.primary
        else -> extended.divider
    }
    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.StateMs),
        label = "punchCellBg_$index",
    )
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.StateMs),
        label = "punchCellBorder_$index",
    )

    val statusText = when (slot.status) {
        CheckInDayStatus.LOGGED -> "logged"
        CheckInDayStatus.NO_SPEND -> "no gastos"
        CheckInDayStatus.OPEN -> "open"
    }
    val cellDescription = buildString {
        append("$weekdayFull ${date.dayOfMonth}")
        if (slot.isToday) append(", today")
        append(", $statusText")
    }

    Column(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = cellDescription
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = weekdayLetter,
            style = MaterialTheme.typography.labelSmall,
            color = if (slot.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 42.dp)
                .graphicsLayer {
                    scaleX = cellScale.value
                    scaleY = cellScale.value
                }
                .clip(RoundedCornerShape(10.dp))
                .background(bgColor)
                .border(
                    width = if (slot.isToday && slot.status == CheckInDayStatus.OPEN) 1.5.dp else 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(10.dp),
                )
                .padding(vertical = 4.dp, horizontal = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = slot.status,
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (scaleIn(PitakaMotion.TactileSpring) + fadeIn(tween(130))) togetherWith
                            (scaleOut(tween(90)) + fadeOut(tween(90)))
                    }
                },
                label = "punchCellMark_$index",
            ) { status ->
                when (status) {
                    CheckInDayStatus.LOGGED -> Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = extended.positive,
                        modifier = Modifier.size(18.dp),
                    )
                    CheckInDayStatus.NO_SPEND -> Text(
                        text = "₱0",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = extended.positive,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    CheckInDayStatus.OPEN -> Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (slot.isToday) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                                },
                            ),
                    )
                }
            }
        }

        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = if (slot.isToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun PunchcardLegendItem(
    label: String,
    marker: @Composable () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        marker()
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
