package com.pitaka.app.ui.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pitaka.app.R
import com.pitaka.app.ui.components.PitakaLogoMark
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaTheme
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot

private val OvershootOutEasing = CubicBezierEasing(0.18f, 1.25f, 0.32f, 1f)

/**
 * Cold-launch choreography continuing from ic_splash_icon.xml:
 * 1. A spinning Peso coin drops into the bifold wallet slot; the wallet catches it with
 *    squash-and-stretch recoil while banknotes peek out and the upper flap unfolds.
 * 2. The clasp snaps shut with a single clean shockwave ring and diagonal sheen.
 * 3. Each character of "Pitaka" rises in a staggered kinetic wave above an expanding accent rule.
 * 4. A radial iris portal opens from the wallet center to reveal the live app underneath.
 */
@Composable
fun PitakaSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = rememberReducedMotionEnabled(),
) {
    val currentOnFinished by rememberUpdatedState(onFinished)

    if (reducedMotion) {
        LaunchedEffect(Unit) {
            currentOnFinished()
        }
        return
    }

    val coinDrop = remember { Animatable(0f) }
    val coinSpin = remember { Animatable(0f) }
    val tileScaleX = remember { Animatable(1f) }
    val tileScaleY = remember { Animatable(1f) }
    val tileTiltDeg = remember { Animatable(0f) }
    val tileOffsetDp = remember { Animatable(0f) }
    val billPeek = remember { Animatable(0f) }
    val flapProgress = remember { Animatable(0f) }

    val dotScale = remember { Animatable(0f) }
    val ripplePrimary = remember { Animatable(0f) }
    val sheenProgress = remember { Animatable(0f) }

    val wordmarkWave = remember { Animatable(0f) }
    val accentRule = remember { Animatable(0f) }
    val taglineProgress = remember { Animatable(0f) }

    val contentExitAlpha = remember { Animatable(1f) }
    val contentExitScale = remember { Animatable(1f) }
    val irisProgress = remember { Animatable(0f) }
    var skipped by remember { mutableStateOf(false) }
    val reusableCoinPath = remember { Path() }

    LaunchedEffect(Unit) {
        coroutineScope {
            // Peso coin drops into wallet slot.
            launch {
                coinDrop.animateTo(1f, tween(durationMillis = 200, easing = FastOutLinearInEasing))
            }
            launch {
                coinSpin.animateTo(1.5f, tween(durationMillis = 200, easing = LinearEasing))
            }

            // Wallet catches coin with squash-and-stretch and banknote peek.
            launch {
                delay(170L)
                coroutineScope {
                    launch {
                        tileScaleX.animateTo(1.12f, tween(70, easing = PitakaMotion.EaseOutExpo))
                        tileScaleX.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium))
                    }
                    launch {
                        tileScaleY.animateTo(0.88f, tween(70, easing = PitakaMotion.EaseOutExpo))
                        tileScaleY.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium))
                    }
                    launch {
                        tileTiltDeg.animateTo(-3.8f, tween(75, easing = PitakaMotion.EaseOutExpo))
                        tileTiltDeg.animateTo(0f, spring(dampingRatio = 0.54f, stiffness = Spring.StiffnessMedium))
                    }
                    launch {
                        tileOffsetDp.animateTo(6f, tween(70, easing = PitakaMotion.EaseOutExpo))
                        tileOffsetDp.animateTo(-12f, spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow))
                    }
                    launch {
                        billPeek.animateTo(1f, tween(135, easing = OvershootOutEasing))
                        billPeek.animateTo(0f, tween(160, easing = PitakaMotion.EaseOutExpo))
                    }
                    launch {
                        delay(40L)
                        flapProgress.animateTo(1f, spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessMedium))
                    }
                }
            }

            // Magnetic clasp snap + single crisp ripple + sheen sweep.
            launch {
                delay(280L)
                dotScale.animateTo(1f, spring(dampingRatio = 0.44f, stiffness = 440f))
            }
            launch {
                delay(285L)
                ripplePrimary.animateTo(1f, tween(420, easing = PitakaMotion.EaseOutExpo))
            }
            launch {
                delay(320L)
                sheenProgress.animateTo(1f, tween(340, easing = PitakaMotion.EaseOutExpo))
            }

            // Staggered kinetic wordmark wave + accent rule + tagline.
            launch {
                delay(380L)
                wordmarkWave.animateTo(1f, tween(360, easing = LinearEasing))
            }
            launch {
                delay(540L)
                accentRule.animateTo(1f, tween(240, easing = PitakaMotion.EaseOutExpo))
            }
            launch {
                delay(590L)
                taglineProgress.animateTo(1f, tween(240, easing = PitakaMotion.EaseOutExpo))
            }
        }

        delay(150L)

        // Radial iris portal unveils the live app underneath.
        coroutineScope {
            launch {
                contentExitAlpha.animateTo(0f, tween(durationMillis = 180, easing = PitakaMotion.EaseOutExpo))
            }
            launch {
                contentExitScale.animateTo(1.06f, tween(durationMillis = 200, easing = PitakaMotion.EaseOutExpo))
            }
            launch {
                delay(35L)
                irisProgress.animateTo(1f, tween(durationMillis = 320, easing = PitakaMotion.EaseOutExpo))
            }
        }

        if (!skipped) {
            skipped = true
            currentOnFinished()
        }
    }

    val density = LocalDensity.current
    val appName = stringResource(R.string.app_name)
    val tagline = stringResource(R.string.splash_tagline)
    val colorScheme = MaterialTheme.colorScheme
    val extended = PitakaThemeDefaults.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("pitaka_splash_overlay")
            .semantics {
                isTraversalGroup = true
                contentDescription = "$appName launch screen"
            }
            .pointerInput(Unit) {
                detectTapGestures {
                    if (!skipped) {
                        skipped = true
                        currentOnFinished()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Only allocate an offscreen compositing buffer when the BlendMode.Clear iris portal is active.
                    compositingStrategy = if (irisProgress.value > 0.001f) {
                        CompositingStrategy.Offscreen
                    } else {
                        CompositingStrategy.Auto
                    }
                },
        ) {
            val walletCenterY = center.y - 30.dp.toPx() + tileOffsetDp.value.dp.toPx()
            val walletCenter = Offset(center.x, walletCenterY)

            drawRect(color = colorScheme.background)

            drawRippleRing(
                progress = ripplePrimary.value,
                center = walletCenter,
                startRadius = 38.dp.toPx(),
                endRadius = 136.dp.toPx(),
                maxStroke = 2.4.dp.toPx(),
                color = colorScheme.primary,
                peakAlpha = if (extended.isDark) 0.42f else 0.30f,
            )

            val iris = irisProgress.value
            if (iris > 0.001f) {
                val maxRadius = hypot(size.width.toDouble(), size.height.toDouble()).toFloat() * 0.65f
                val portalRadius = iris * maxRadius
                drawCircle(
                    color = Color.Transparent,
                    radius = portalRadius,
                    center = walletCenter,
                    blendMode = BlendMode.Clear,
                )
                val ringAlpha = (1f - iris).coerceIn(0f, 1f) * 0.48f
                if (ringAlpha > 0.01f) {
                    drawCircle(
                        color = colorScheme.primary.copy(alpha = ringAlpha),
                        radius = portalRadius,
                        center = walletCenter,
                        style = Stroke(width = (3.5.dp.toPx() * (1f - iris * 0.7f)).coerceAtLeast(1f)),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = ScreenPadding)
                .graphicsLayer {
                    alpha = contentExitAlpha.value
                    scaleX = contentExitScale.value
                    scaleY = contentExitScale.value
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.size(160.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val drop = coinDrop.value
                    if (drop < 0.995f) {
                        val walletCenterY = center.y + tileOffsetDp.value.dp.toPx()
                        val slotLineY = walletCenterY - 12.dp.toPx()
                        val startY = center.y - 76.dp.toPx()
                        val endY = slotLineY + 14.dp.toPx()
                        val coinY = startY + (endY - startY) * drop
                        val coinAlpha = (drop * 5f).coerceIn(0f, 1f)
                        val spinCos = cos(coinSpin.value * PI * 2.0).toFloat()
                        val horizontalSquash = abs(spinCos).coerceAtLeast(0.18f)
                        val coinRadius = 15.dp.toPx()

                        clipRect(left = 0f, top = 0f, right = size.width, bottom = slotLineY) {
                            val coinCenter = Offset(center.x, coinY)
                            scale(scaleX = horizontalSquash, scaleY = 1f, pivot = coinCenter) {
                                drawPesoCoin(
                                    center = coinCenter,
                                    radius = coinRadius,
                                    rimColor = extended.warning.copy(alpha = coinAlpha),
                                    faceColor = extended.warningContainer.copy(alpha = coinAlpha),
                                    glyphColor = extended.warning.copy(alpha = coinAlpha),
                                    reusablePath = reusableCoinPath,
                                )
                            }
                        }
                    }
                }

                PitakaLogoMark(
                    size = 80.dp,
                    flapProgressProvider = { flapProgress.value },
                    dotScaleProvider = { dotScale.value },
                    billPeekProgressProvider = { billPeek.value },
                    billAccentPrimary = extended.positive,
                    billAccentSecondary = extended.warning,
                    sheenProgressProvider = { sheenProgress.value },
                    modifier = Modifier.graphicsLayer {
                        scaleX = tileScaleX.value
                        scaleY = tileScaleY.value
                        rotationZ = tileTiltDeg.value
                        translationY = with(density) { tileOffsetDp.value.dp.toPx() }
                    },
                )
            }

            Row(
                modifier = Modifier
                    .testTag("pitaka_splash_wordmark")
                    .clearAndSetSemantics { text = AnnotatedString(appName) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val charCount = appName.length.coerceAtLeast(1)
                val stagger = 0.085f
                val charSpan = (1f - stagger * (charCount - 1)).coerceAtLeast(0.35f)
                val risePx = with(density) { 18.dp.toPx() }

                appName.forEachIndexed { index, ch ->
                    Text(
                        text = ch.toString(),
                        style = PitakaAmountStyles.brandWordmark,
                        color = colorScheme.onBackground,
                        modifier = Modifier.graphicsLayer {
                            val rawT = ((wordmarkWave.value - index * stagger) / charSpan).coerceIn(0f, 1f)
                            val eased = OvershootOutEasing.transform(rawT)
                            alpha = rawT.coerceIn(0f, 1f)
                            translationY = (1f - eased) * risePx
                            rotationZ = (1f - eased) * 6f
                            val s = 0.86f + 0.14f * eased
                            scaleX = s
                            scaleY = s
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Canvas(
                modifier = Modifier
                    .size(width = 40.dp, height = 3.dp)
                    .graphicsLayer {
                        val t = accentRule.value
                        scaleX = t
                        alpha = t
                    },
            ) {
                drawRoundRect(
                    color = colorScheme.primary,
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = tagline,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    val t = taglineProgress.value
                    alpha = t
                    translationY = with(density) { ((1f - t) * 8f).dp.toPx() }
                },
            )
        }
    }
}

private fun DrawScope.drawRippleRing(
    progress: Float,
    center: Offset,
    startRadius: Float,
    endRadius: Float,
    maxStroke: Float,
    color: Color,
    peakAlpha: Float,
) {
    if (progress !in 0.005f..0.995f) return
    val radius = startRadius + (endRadius - startRadius) * progress
    val alpha = (1f - progress) * (1f - progress) * peakAlpha
    val stroke = (maxStroke * (1f - progress * 0.72f)).coerceAtLeast(1f)
    drawCircle(
        color = color.copy(alpha = alpha),
        radius = radius,
        center = center,
        style = Stroke(width = stroke),
    )
}

private fun DrawScope.drawPesoCoin(
    center: Offset,
    radius: Float,
    rimColor: Color,
    faceColor: Color,
    glyphColor: Color,
    reusablePath: Path,
) {
    drawCircle(color = faceColor, radius = radius, center = center)
    drawCircle(
        color = rimColor,
        radius = radius,
        center = center,
        style = Stroke(width = radius * 0.16f),
    )
    drawCircle(
        color = rimColor.copy(alpha = rimColor.alpha * 0.35f),
        radius = radius * 0.76f,
        center = center,
        style = Stroke(width = radius * 0.07f),
    )

    val strokeW = radius * 0.14f
    val stemX = center.x - radius * 0.18f
    val topY = center.y - radius * 0.40f
    val bottomY = center.y + radius * 0.42f
    val bowlMidY = center.y + radius * 0.04f

    reusablePath.rewind()
    reusablePath.apply {
        moveTo(stemX, bottomY)
        lineTo(stemX, topY)
        lineTo(center.x + radius * 0.10f, topY)
        cubicTo(
            center.x + radius * 0.38f, topY,
            center.x + radius * 0.38f, bowlMidY,
            center.x + radius * 0.10f, bowlMidY,
        )
        lineTo(stemX, bowlMidY)
    }
    drawPath(
        path = reusablePath,
        color = glyphColor,
        style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )

    val barLeft = center.x - radius * 0.34f
    val barRight = center.x + radius * 0.34f
    val barStroke = radius * 0.10f
    drawLine(
        color = glyphColor,
        start = Offset(barLeft, center.y - radius * 0.24f),
        end = Offset(barRight, center.y - radius * 0.24f),
        strokeWidth = barStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = glyphColor,
        start = Offset(barLeft, center.y - radius * 0.08f),
        end = Offset(barRight, center.y - radius * 0.08f),
        strokeWidth = barStroke,
        cap = StrokeCap.Round,
    )
}

@Preview(name = "Splash Light", showBackground = true)
@Composable
private fun PitakaSplashOverlayLightPreview() {
    PitakaTheme(darkTheme = false) {
        PitakaSplashOverlay(onFinished = {})
    }
}

@Preview(name = "Splash Dark", showBackground = true)
@Composable
private fun PitakaSplashOverlayDarkPreview() {
    PitakaTheme(darkTheme = true) {
        PitakaSplashOverlay(onFinished = {})
    }
}
