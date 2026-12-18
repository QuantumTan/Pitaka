package com.pitaka.app.ui.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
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
    val wordmarkProgress = remember { Animatable(0f) }

    val contentExitAlpha = remember { Animatable(1f) }
    val contentExitScale = remember { Animatable(1f) }
    val irisProgress = remember { Animatable(0f) }
    var skipped by remember { mutableStateOf(false) }
    var overlayOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var logoCenterInRoot by remember { mutableStateOf<Offset?>(null) }
    val reusableCoinPath = remember { Path() }
    val skipInteractionSource = remember { MutableInteractionSource() }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch {
                coinDrop.animateTo(1f, tween(durationMillis = 150, easing = FastOutLinearInEasing))
            }
            launch {
                coinSpin.animateTo(1.25f, tween(durationMillis = 150, easing = LinearEasing))
            }
            launch {
                delay(120L)
                coroutineScope {
                    launch {
                        tileScaleX.animateTo(1.10f, tween(50, easing = PitakaMotion.EaseOutExpo))
                        tileScaleX.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 700f))
                    }
                    launch {
                        tileScaleY.animateTo(0.90f, tween(50, easing = PitakaMotion.EaseOutExpo))
                        tileScaleY.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 700f))
                    }
                    launch {
                        tileTiltDeg.animateTo(-3.2f, tween(50, easing = PitakaMotion.EaseOutExpo))
                        tileTiltDeg.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = 700f))
                    }
                    launch {
                        tileOffsetDp.animateTo(4f, tween(50, easing = PitakaMotion.EaseOutExpo))
                        tileOffsetDp.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 650f))
                    }
                    launch {
                        billPeek.animateTo(1f, tween(105, easing = OvershootOutEasing))
                        billPeek.animateTo(0f, tween(115, easing = PitakaMotion.EaseOutExpo))
                    }
                    launch {
                        delay(25L)
                        flapProgress.animateTo(1f, tween(140, easing = PitakaMotion.EaseOutExpo))
                    }
                }
            }
            launch {
                delay(190L)
                dotScale.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 750f))
            }
            launch {
                delay(145L)
                wordmarkProgress.animateTo(1f, tween(175, easing = PitakaMotion.EaseOutExpo))
            }
        }

        coroutineScope {
            launch {
                contentExitAlpha.animateTo(0f, tween(durationMillis = 120, easing = PitakaMotion.EaseOutExpo))
            }
            launch {
                contentExitScale.animateTo(1.04f, tween(durationMillis = 130, easing = PitakaMotion.EaseOutExpo))
            }
            launch {
                delay(20L)
                irisProgress.animateTo(1f, tween(durationMillis = 190, easing = PitakaMotion.EaseOutExpo))
            }
        }

        if (!skipped) {
            skipped = true
            currentOnFinished()
        }
    }

    val density = LocalDensity.current
    val appName = stringResource(R.string.app_name)
    val colorScheme = MaterialTheme.colorScheme
    val extended = PitakaThemeDefaults.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                overlayOriginInRoot = coords.positionInRoot()
            }
            .testTag("pitaka_splash_overlay")
            .semantics {
                isTraversalGroup = true
                contentDescription = "$appName launch screen"
            }
            .clickable(
                interactionSource = skipInteractionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = "Skip launch screen",
            ) {
                if (!skipped) {
                    skipped = true
                    currentOnFinished()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Allocate an offscreen compositing buffer only while the BlendMode.Clear iris portal is active.
                    compositingStrategy = if (irisProgress.value > 0.001f) {
                        CompositingStrategy.Offscreen
                    } else {
                        CompositingStrategy.Auto
                    }
                },
        ) {
            val measuredCenter = logoCenterInRoot?.let { it - overlayOriginInRoot }
            val walletCenter = measuredCenter ?: center

            drawRect(color = colorScheme.background)

            val iris = irisProgress.value
            if (iris > 0.001f) {
                val maxRadius = hypot(size.width.toDouble(), size.height.toDouble()).toFloat() * 0.72f
                val portalRadius = iris * maxRadius
                drawCircle(
                    color = Color.Transparent,
                    radius = portalRadius,
                    center = walletCenter,
                    blendMode = BlendMode.Clear,
                )
                val ringAlpha = (1f - iris).coerceIn(0f, 1f) * 0.44f
                if (ringAlpha > 0.01f) {
                    drawCircle(
                        color = colorScheme.primary.copy(alpha = ringAlpha),
                        radius = portalRadius,
                        center = walletCenter,
                        style = Stroke(width = (3.dp.toPx() * (1f - iris * 0.7f)).coerceAtLeast(1f)),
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
                    billAccentPrimary = extended.brandHero.positiveAccent,
                    billAccentSecondary = extended.brandHero.warningAccent,
                    sheenProgressProvider = { 0f },
                    modifier = Modifier
                        .onGloballyPositioned { coords ->
                            logoCenterInRoot = coords.boundsInRoot().center
                        }
                        .graphicsLayer {
                            scaleX = tileScaleX.value
                            scaleY = tileScaleY.value
                            rotationZ = tileTiltDeg.value
                            translationY = with(density) { tileOffsetDp.value.dp.toPx() }
                        },
                )
            }

            Text(
                text = appName,
                style = PitakaAmountStyles.brandWordmark,
                color = colorScheme.onBackground,
                modifier = Modifier
                    .testTag("pitaka_splash_wordmark")
                    .graphicsLayer {
                        val t = wordmarkProgress.value
                        alpha = t
                        translationY = with(density) { ((1f - t) * 10f).dp.toPx() }
                    },
            )
        }
    }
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
