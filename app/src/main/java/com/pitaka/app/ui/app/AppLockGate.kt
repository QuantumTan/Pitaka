package com.pitaka.app.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pitaka.app.ui.components.PitakaLogoMark
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.passbookSpineCraft
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.tactilePress
import com.pitaka.app.ui.theme.PitakaThemeDefaults

@Composable
fun AppLockGate(
    errorMessage: String?,
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier,
    errorAttemptId: Int = 0,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val shakeOffset = remember { Animatable(0f) }
    val claspInteraction = remember { MutableInteractionSource() }

    LaunchedEffect(errorMessage, errorAttemptId, reducedMotion) {
        if (errorMessage != null) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            if (!reducedMotion) {
                try {
                    val amp = with(density) { 10.dp.toPx() }
                    shakeOffset.snapTo(0f)
                    shakeOffset.animateTo(-amp, tween(45))
                    shakeOffset.animateTo(amp * 0.8f, tween(55))
                    shakeOffset.animateTo(-amp * 0.45f, tween(55))
                    shakeOffset.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
                } finally {
                    shakeOffset.snapTo(0f)
                }
            } else {
                shakeOffset.snapTo(0f)
            }
        } else {
            shakeOffset.snapTo(0f)
        }
    }

    // Consume background touches passively without exposing a dead clickable TalkBack node.
    Surface(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            },
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(horizontal = ScreenPadding, vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp),
                shape = MaterialTheme.shapes.large,
                color = extended.fill,
                border = BorderStroke(1.dp, extended.divider),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .passbookSpineCraft(
                            stitchColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        )
                        .padding(start = 28.dp, end = 24.dp, top = 28.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.large)
                            .tactilePress(
                                interactionSource = claspInteraction,
                                pressedScale = 0.94f,
                                reducedMotion = reducedMotion,
                            )
                            .clickable(
                                interactionSource = claspInteraction,
                                indication = null,
                                role = Role.Button,
                                onClickLabel = "Unlock Pitaka",
                                onClick = onUnlockClick,
                            )
                            .graphicsLayer {
                                translationX = shakeOffset.value
                            },
                    ) {
                        PitakaLogoMark(
                            size = 72.dp,
                            flapProgress = 0.25f,
                            dotScale = 1f,
                            contentDescription = "Pitaka wallet locked",
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Pitaka is locked",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = "Use biometrics or your screen lock to open Pitaka.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    AnimatedVisibility(
                        visible = errorMessage != null,
                        enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(150)) + expandVertically(),
                        exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(120)) + shrinkVertically(),
                    ) {
                        errorMessage?.let { message ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { liveRegion = LiveRegionMode.Assertive },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .semantics(mergeDescendants = true) {}
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        textAlign = TextAlign.Start,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    PrimaryButton(
                        text = "Unlock",
                        onClick = onUnlockClick,
                    )
                }
            }
        }
    }
}
