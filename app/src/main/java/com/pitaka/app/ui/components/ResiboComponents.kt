package com.pitaka.app.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitaka.app.data.local.model.WalletKind
import com.pitaka.app.data.preferences.ThemeMode
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaLedgerMonoFamily
import com.pitaka.app.ui.theme.PitakaThemeDefaults

data class PrintedReceiptSlip(
    val id: Long,
    val title: String,
    val subtitle: String,
    val amountText: String,
    val isPositive: Boolean = false,
)

@Composable
fun rememberReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

@Composable
fun ResiboDashedDivider(
    modifier: Modifier = Modifier,
    color: Color = PitakaThemeDefaults.colors.hairlineRule,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp),
    ) {
        val dashLength = 7.dp.toPx()
        val gapLength = 5.dp.toPx()
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLength, gapLength), 0f),
        )
    }
}

/**
 * Subtle perforated bottom edge for the Home receipt slip.
 * Draws the receipt surface fill down into low-profile teeth plus a 1dp outline.
 */
@Composable
fun ResiboReceiptEdge(
    fillColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp),
    ) {
        val toothWidth = 12.dp.toPx()
        val toothHeight = size.height - 0.5.dp.toPx()
        val count = (size.width / toothWidth).toInt().coerceAtLeast(1)
        val step = size.width / count

        val fillPath = Path().apply {
            moveTo(0f, 0f)
            lineTo(0f, toothHeight * 0.25f)
            for (i in 0 until count) {
                val xStart = i * step
                lineTo(xStart + step / 2f, toothHeight)
                lineTo(xStart + step, toothHeight * 0.25f)
            }
            lineTo(size.width, 0f)
            close()
        }
        drawPath(path = fillPath, color = fillColor)

        val edgePath = Path().apply {
            moveTo(0f, toothHeight * 0.25f)
            for (i in 0 until count) {
                val xStart = i * step
                lineTo(xStart + step / 2f, toothHeight)
                lineTo(xStart + step, toothHeight * 0.25f)
            }
        }
        drawPath(
            path = edgePath,
            color = borderColor,
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

/**
 * Itemized receipt row with a subtle dotted leader between the label and tabular peso figure.
 */
@Composable
fun ResiboDottedLeaderRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val dotColor = PitakaThemeDefaults.colors.dotLeader
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(1.dp),
        ) {
            if (size.width >= 12.dp.toPx()) {
                drawLine(
                    color = dotColor,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(1.5.dp.toPx(), 4.dp.toPx()),
                        0f,
                    ),
                )
            }
        }
        Text(
            text = value,
            style = PitakaAmountStyles.row,
            color = valueColor,
            maxLines = 1,
        )
    }
}

/**
 * Brief, non-blocking printed receipt confirmation shown right after saving an entry.
 * Respects reduced-motion settings and never blocks tapping "+ Add" again.
 */
@Composable
fun ReceiptPrintToast(
    slip: PrintedReceiptSlip?,
    reducedMotion: Boolean,
    hasUndo: Boolean,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val enter = if (reducedMotion) {
        EnterTransition.None
    } else {
        expandVertically(
            expandFrom = Alignment.Top,
            animationSpec = tween(durationMillis = 230, easing = FastOutSlowInEasing),
        ) + fadeIn(animationSpec = tween(durationMillis = 160))
    }
    val exit = if (reducedMotion) {
        ExitTransition.None
    } else {
        shrinkVertically(
            shrinkTowards = Alignment.Top,
            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        ) + fadeOut(animationSpec = tween(durationMillis = 130))
    }

    AnimatedVisibility(
        visible = slip != null,
        enter = enter,
        exit = exit,
        modifier = modifier,
    ) {
        if (slip != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.hairlineRule),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "PRINTED · ${slip.title.uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = PitakaLedgerMonoFamily,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = slip.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = slip.amountText,
                            style = PitakaAmountStyles.row,
                            color = if (slip.isPositive) {
                                extended.savingsAccent
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                        )
                        if (hasUndo) {
                            TextButton(
                                onClick = onUndo,
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Text("Undo")
                            }
                        }
                    }
                }
                ResiboReceiptEdge(
                    fillColor = MaterialTheme.colorScheme.surface,
                    borderColor = extended.hairlineRule,
                )
            }
        }
    }
}

/**
 * Crisp double-bordered angled rubber stamp ("BAYAD") for settled Utang rows in the Kwaderno ledger.
 * Carries accessible TalkBack text ("Paid in full") so status never relies on visual style alone.
 */
@Composable
fun BayadStamp(
    modifier: Modifier = Modifier,
) {
    val stampColor = PitakaThemeDefaults.colors.savingsAccent
    Box(
        modifier = modifier
            .rotate(-8f)
            .semantics(mergeDescendants = true) {
                contentDescription = "Paid in full"
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = stampColor.copy(alpha = 0.08f),
            border = BorderStroke(1.5.dp, stampColor),
        ) {
            Surface(
                modifier = Modifier.padding(2.dp),
                shape = RoundedCornerShape(2.dp),
                color = Color.Transparent,
                border = BorderStroke(0.75.dp, stampColor.copy(alpha = 0.7f)),
            ) {
                Text(
                    text = "BAYAD",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = PitakaLedgerMonoFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    ),
                    color = stampColor,
                )
            }
        }
    }
}

/**
 * Two-column Kwaderno ruled ledger row prepared for Milestone 5's Utang screens.
 */
@Composable
fun KwadernoLedgerRow(
    leftTitle: String,
    leftSubtitle: String,
    rightAmount: String,
    isSettled: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val extended = PitakaThemeDefaults.colors
    val rowModifier = modifier
        .fillMaxWidth()
        .drawBehind {
            // Subtle Kwaderno vertical margin rule on the leading edge
            val marginX = 6.dp.toPx()
            drawLine(
                color = extended.kwadernoRule,
                start = Offset(marginX, 0f),
                end = Offset(marginX, size.height),
                strokeWidth = 1.dp.toPx(),
            )
        }
        .let { base ->
            if (onClick != null) base.clickable(role = Role.Button, onClick = onClick) else base
        }

    Column(modifier = rowModifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 56.dp)
                .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = leftTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = leftSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isSettled) {
                BayadStamp()
            } else {
                Text(
                    text = rightAmount,
                    style = PitakaAmountStyles.row,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                )
            }
        }
        HorizontalDivider(color = extended.kwadernoRule)
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null && onActionClick != null) {
            TextButton(
                onClick = onActionClick,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

fun WalletKind.displayLabel(): String = when (this) {
    WalletKind.CASH -> "Cash"
    WalletKind.EWALLET -> "E-wallet"
    WalletKind.BANK -> "Bank"
    WalletKind.SAVINGS -> "Savings"
}

@Composable
fun ThemeModeDialog(
    currentMode: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = listOf(
        ThemeMode.SYSTEM to "Follow system",
        ThemeMode.LIGHT to "Light (Paper Slip)",
        ThemeMode.DARK to "Dark (Night Ledger)",
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Appearance") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { (mode, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 48.dp)
                            .clickable(role = Role.RadioButton) {
                                onSelect(mode)
                                onDismiss()
                            }
                            .semantics(mergeDescendants = true) {}
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(
                            selected = mode == currentMode,
                            onClick = null,
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}
