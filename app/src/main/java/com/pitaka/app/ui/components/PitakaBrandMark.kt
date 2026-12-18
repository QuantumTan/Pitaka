package com.pitaka.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pitaka.app.ui.theme.PitakaTheme

/**
 * Minimal geometric bifold wallet brand mark matching ic_launcher_foreground.xml
 * and ic_splash_icon.xml on a shared 108-unit coordinate grid.
 */
@Composable
fun PitakaLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
    tileColor: Color = MaterialTheme.colorScheme.primary,
    markColor: Color = MaterialTheme.colorScheme.onPrimary,
    flapProgress: Float = 1f,
    dotScale: Float = 1f,
    billPeekProgress: Float = 0f,
    billAccentPrimary: Color = Color.Transparent,
    billAccentSecondary: Color = Color.Transparent,
    sheenProgress: Float = 0f,
    contentDescription: String? = null,
) {
    PitakaLogoMark(
        flapProgressProvider = { flapProgress },
        dotScaleProvider = { dotScale },
        billPeekProgressProvider = { billPeekProgress },
        sheenProgressProvider = { sheenProgress },
        modifier = modifier,
        size = size,
        tileColor = tileColor,
        markColor = markColor,
        billAccentPrimary = billAccentPrimary,
        billAccentSecondary = billAccentSecondary,
        contentDescription = contentDescription,
    )
}

/**
 * Lambda-driven overload of [PitakaLogoMark] so frame-rate animations read state exclusively
 * inside [onDrawBehind] without invalidating [drawWithCache] path allocations or recomposing.
 */
@Composable
fun PitakaLogoMark(
    flapProgressProvider: () -> Float,
    dotScaleProvider: () -> Float,
    billPeekProgressProvider: () -> Float,
    sheenProgressProvider: () -> Float,
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
    tileColor: Color = MaterialTheme.colorScheme.primary,
    markColor: Color = MaterialTheme.colorScheme.onPrimary,
    billAccentPrimary: Color = Color.Transparent,
    billAccentSecondary: Color = Color.Transparent,
    contentDescription: String? = null,
) {
    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            this.role = Role.Image
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(semanticsModifier)
            .size(size)
            .drawWithCache {
                val tileSize = this.size.minDimension
                val tileCorner = CornerRadius(tileSize * 0.25f, tileSize * 0.25f)
                val s = tileSize / 72f
                val origin = -0.25f * tileSize
                fun px(x: Float): Float = origin + x * s
                fun py(y: Float): Float = origin + y * s

                val flapPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = px(35f),
                            top = py(34f),
                            right = px(71f),
                            bottom = py(39.5f),
                            topLeftCornerRadius = CornerRadius(3.5f * s, 3.5f * s),
                            topRightCornerRadius = CornerRadius(3.5f * s, 3.5f * s),
                            bottomRightCornerRadius = CornerRadius(1.5f * s, 1.5f * s),
                            bottomLeftCornerRadius = CornerRadius(1.5f * s, 1.5f * s),
                        ),
                    )
                }

                val bodyPath = Path().apply {
                    moveTo(px(38.5f), py(43f))
                    lineTo(px(69.5f), py(43f))
                    arcTo(
                        rect = Rect(px(62f), py(43f), px(77f), py(58f)),
                        startAngleDegrees = -90f,
                        sweepAngleDegrees = 90f,
                        forceMoveTo = false,
                    )
                    lineTo(px(77f), py(52.5f))
                    lineTo(px(65f), py(52.5f))
                    arcTo(
                        rect = Rect(px(59f), py(52.5f), px(71f), py(64.5f)),
                        startAngleDegrees = -90f,
                        sweepAngleDegrees = -180f,
                        forceMoveTo = false,
                    )
                    lineTo(px(77f), py(64.5f))
                    lineTo(px(77f), py(66.5f))
                    arcTo(
                        rect = Rect(px(62f), py(59f), px(77f), py(74f)),
                        startAngleDegrees = 0f,
                        sweepAngleDegrees = 90f,
                        forceMoveTo = false,
                    )
                    lineTo(px(38.5f), py(74f))
                    arcTo(
                        rect = Rect(px(31f), py(59f), px(46f), py(74f)),
                        startAngleDegrees = 90f,
                        sweepAngleDegrees = 90f,
                        forceMoveTo = false,
                    )
                    lineTo(px(31f), py(50.5f))
                    arcTo(
                        rect = Rect(px(31f), py(43f), px(46f), py(58f)),
                        startAngleDegrees = 180f,
                        sweepAngleDegrees = 90f,
                        forceMoveTo = false,
                    )
                    close()
                }

                val tilePath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = 0f,
                            top = 0f,
                            right = this@drawWithCache.size.width,
                            bottom = this@drawWithCache.size.height,
                            cornerRadius = tileCorner,
                        ),
                    )
                }

                val flapClipBottom = py(43f)
                val maxFlapShift = 9.5f * s
                val dotCenter = Offset(px(65f), py(58.5f))
                val dotRadius = 3f * s
                val billWidth = 22f * s
                val billHeight = 14f * s
                val billCorner = CornerRadius(3f * s, 3f * s)

                onDrawBehind {
                    drawRoundRect(
                        color = tileColor,
                        cornerRadius = tileCorner,
                    )

                    val clampedBillPeek = billPeekProgressProvider().coerceIn(0f, 1.25f)
                    if (clampedBillPeek > 0.01f && (billAccentPrimary.alpha > 0f || billAccentSecondary.alpha > 0f)) {
                        clipPath(tilePath) {
                            clipRect(left = 0f, top = 0f, right = this.size.width, bottom = flapClipBottom + 2f * s) {
                                val lift = clampedBillPeek * 11f * s
                                val billEdge = Stroke(width = 1.2f * s)
                                val billEdgeColor = markColor.copy(alpha = 0.38f)
                                if (billAccentSecondary.alpha > 0f) {
                                    rotate(
                                        degrees = -11f * clampedBillPeek,
                                        pivot = Offset(px(46f), py(43f)),
                                    ) {
                                        val topLeft = Offset(px(36f), py(42f) - lift * 0.85f)
                                        drawRoundRect(
                                            color = billAccentSecondary,
                                            topLeft = topLeft,
                                            size = Size(billWidth, billHeight),
                                            cornerRadius = billCorner,
                                        )
                                        drawRoundRect(
                                            color = billEdgeColor,
                                            topLeft = topLeft,
                                            size = Size(billWidth, billHeight),
                                            cornerRadius = billCorner,
                                            style = billEdge,
                                        )
                                    }
                                }
                                if (billAccentPrimary.alpha > 0f) {
                                    rotate(
                                        degrees = 9f * clampedBillPeek,
                                        pivot = Offset(px(60f), py(43f)),
                                    ) {
                                        val topLeft = Offset(px(48f), py(42f) - lift)
                                        drawRoundRect(
                                            color = billAccentPrimary,
                                            topLeft = topLeft,
                                            size = Size(billWidth, billHeight),
                                            cornerRadius = billCorner,
                                        )
                                        drawRoundRect(
                                            color = billEdgeColor,
                                            topLeft = topLeft,
                                            size = Size(billWidth, billHeight),
                                            cornerRadius = billCorner,
                                            style = billEdge,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val clampedFlap = flapProgressProvider().coerceIn(0f, 1.15f)
                    if (clampedFlap > 0f) {
                        clipRect(left = 0f, top = 0f, right = this.size.width, bottom = flapClipBottom) {
                            translate(top = (1f - clampedFlap) * maxFlapShift) {
                                drawPath(path = flapPath, color = markColor)
                            }
                        }
                    }

                    drawPath(path = bodyPath, color = markColor)

                    val clampedDot = dotScaleProvider().coerceIn(0f, 1.4f)
                    if (clampedDot > 0f) {
                        drawCircle(
                            color = markColor,
                            radius = dotRadius * clampedDot,
                            center = dotCenter,
                        )
                    }
                    // Preserve sheenProgressProvider call for callers without washing out pastel dark tiles.
                    sheenProgressProvider()
                }
            },
    )
}

@Preview(name = "Pitaka Logo Light", showBackground = true)
@Composable
private fun PitakaLogoMarkLightPreview() {
    PitakaTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PitakaLogoMark(modifier = Modifier.padding(24.dp))
        }
    }
}

@Preview(name = "Pitaka Logo Dark", showBackground = true)
@Composable
private fun PitakaLogoMarkDarkPreview() {
    PitakaTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PitakaLogoMark(modifier = Modifier.padding(24.dp))
        }
    }
}
