package com.pitaka.app.ui.components

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.ui.app.PrintedReceiptSlip
import com.pitaka.app.ui.theme.CategoryTone
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Horizontal padding every screen uses so lists and headers align. */
val ScreenPadding: Dp = 20.dp

/** Max comfortable reading/ledger width on tablets and landscape screens. */
val AdaptiveMaxContentWidth: Dp = 680.dp

/**
 * Computes consistent edge-to-edge LazyColumn contentPadding that combines parent/system bars,
 * horizontal display cutouts, and adaptive centering on wide viewports (tablets / foldables).
 */
@Composable
fun pitakaScreenContentPadding(
    basePadding: PaddingValues = PaddingValues(0.dp),
    topExtra: Dp = 12.dp,
    bottomExtra: Dp = 28.dp,
    includeSystemBars: Boolean = false,
): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp
    val adaptiveSide = ((screenWidthDp - AdaptiveMaxContentWidth) / 2f).coerceAtLeast(0.dp)
    val horizontalInsets = WindowInsets.displayCutout
        .union(WindowInsets.systemBars)
        .only(WindowInsetsSides.Horizontal)
        .asPaddingValues()
    val systemBarsPadding = if (includeSystemBars) {
        WindowInsets.systemBars.asPaddingValues()
    } else {
        PaddingValues(0.dp)
    }

    val start = maxOf(
        basePadding.calculateStartPadding(layoutDirection),
        horizontalInsets.calculateStartPadding(layoutDirection),
    ) + ScreenPadding + adaptiveSide
    val end = maxOf(
        basePadding.calculateEndPadding(layoutDirection),
        horizontalInsets.calculateEndPadding(layoutDirection),
    ) + ScreenPadding + adaptiveSide
    val top = maxOf(
        basePadding.calculateTopPadding(),
        systemBarsPadding.calculateTopPadding(),
    ) + topExtra
    val bottom = maxOf(
        basePadding.calculateBottomPadding(),
        systemBarsPadding.calculateBottomPadding(),
    ) + bottomExtra

    return PaddingValues(start = start, top = top, end = end, bottom = bottom)
}

/**
 * Translucent vertical gradient scrim behind transparent status bar icons so scrolling
 * hero cards and typography never compromise system-bar legibility.
 */
@Composable
fun PitakaStatusBarProtection(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.background,
) {
    val density = LocalDensity.current
    val topPx = WindowInsets.statusBars.getTop(density)
    if (topPx <= 0) return
    val protectionHeight = with(density) { (topPx * 1.18f).toDp() }
    val brush = remember(color) {
        Brush.verticalGradient(
            colors = listOf(
                color.copy(alpha = 0.96f),
                color.copy(alpha = 0.72f),
                Color.Transparent,
            ),
        )
    }
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(protectionHeight)
            .background(brush),
    )
}

/** Calm, honest cold-start loading state that prevents empty-state flashes before Room emits. */
@Composable
fun PitakaLoadingState(
    label: String = "Loading ledger…",
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp)
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                contentDescription = label
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(26.dp),
            strokeWidth = 2.5.dp,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val EwalletArcRadiiDp = listOf(7.dp, 12.dp, 17.dp)

/**
 * Tactile physical wallet craft marks anchored to real money objects:
 * Cash = peso banknote corner registration notches,
 * Bank = EMV card chip geometry,
 * E-wallet = contactless NFC arcs,
 * Savings = Alkansya coin slot silhouette.
 * Optional [topOffset] lets compact cards keep craft marks clear of top-right badges.
 */
fun Modifier.walletMaterialCraft(
    kind: WalletKind,
    inkColor: Color = Color.White.copy(alpha = 0.14f),
    topOffset: Dp = 0.dp,
): Modifier = drawWithCache {
    val stroke = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round)
    val yShift = topOffset.toPx()
    val inset = 12.dp.toPx()
    val len = 14.dp.toPx()
    val chipW = 24.dp.toPx()
    val chipH = 18.dp.toPx()
    val chipInset = 16.dp.toPx()
    val chipCorner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
    val arcRadii = EwalletArcRadiiDp.map { it.toPx() }
    val slotW = 26.dp.toPx()
    val slotH = 5.dp.toPx()
    val slotInset = 18.dp.toPx()

    onDrawBehind {
        val isRtl = layoutDirection == LayoutDirection.Rtl
        when (kind) {
            WalletKind.CASH -> {
                val top = inset + yShift
                if (isRtl) {
                    drawLine(inkColor, Offset(inset, top), Offset(inset + len, top), stroke.width, StrokeCap.Round)
                    drawLine(inkColor, Offset(inset, top), Offset(inset, top + len), stroke.width, StrokeCap.Round)
                    drawLine(inkColor, Offset(inset + 5.dp.toPx(), top + 5.dp.toPx()), Offset(inset + len * 0.65f, top + 5.dp.toPx()), stroke.width * 0.8f, StrokeCap.Round)
                } else {
                    drawLine(inkColor, Offset(size.width - inset - len, top), Offset(size.width - inset, top), stroke.width, StrokeCap.Round)
                    drawLine(inkColor, Offset(size.width - inset, top), Offset(size.width - inset, top + len), stroke.width, StrokeCap.Round)
                    drawLine(inkColor, Offset(size.width - inset - len * 0.65f, top + 5.dp.toPx()), Offset(size.width - inset - 5.dp.toPx(), top + 5.dp.toPx()), stroke.width * 0.8f, StrokeCap.Round)
                }
            }

            WalletKind.BANK, WalletKind.CREDIT_CARD -> {
                val left = if (isRtl) chipInset else size.width - chipW - chipInset
                val top = chipInset + yShift
                drawRoundRect(
                    color = inkColor,
                    topLeft = Offset(left, top),
                    size = Size(chipW, chipH),
                    cornerRadius = chipCorner,
                    style = stroke,
                )
                drawLine(inkColor, Offset(left + chipW * 0.35f, top), Offset(left + chipW * 0.35f, top + chipH), stroke.width * 0.85f)
                drawLine(inkColor, Offset(left + chipW * 0.65f, top), Offset(left + chipW * 0.65f, top + chipH), stroke.width * 0.85f)
                drawLine(inkColor, Offset(left, top + chipH * 0.5f), Offset(left + chipW, top + chipH * 0.5f), stroke.width * 0.85f)
            }

            WalletKind.EWALLET -> {
                val originX = if (isRtl) 28.dp.toPx() else size.width - 28.dp.toPx()
                val origin = Offset(originX, 26.dp.toPx() + yShift)
                val startAngle = if (isRtl) 138f else -42f
                arcRadii.forEach { radius ->
                    drawArc(
                        color = inkColor,
                        startAngle = startAngle,
                        sweepAngle = 84f,
                        useCenter = false,
                        topLeft = Offset(origin.x - radius, origin.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = stroke,
                    )
                }
            }

            WalletKind.SAVINGS -> {
                val left = if (isRtl) slotInset else size.width - slotW - slotInset
                val top = slotInset + yShift
                drawRoundRect(
                    color = inkColor.copy(alpha = (inkColor.alpha * 1.4f).coerceAtMost(0.32f)),
                    topLeft = Offset(left, top),
                    size = Size(slotW, slotH),
                    cornerRadius = CornerRadius(slotH / 2f, slotH / 2f),
                )
                drawArc(
                    color = inkColor,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(left + 4.dp.toPx(), top - 9.dp.toPx()),
                    size = Size(slotW - 8.dp.toPx(), 16.dp.toPx()),
                    style = stroke,
                )
            }
        }
    }
}

/** Stitched vertical spine seam for the Home Passbook hero object. */
fun Modifier.passbookSpineCraft(
    stitchColor: Color = Color.White.copy(alpha = 0.16f),
): Modifier = drawWithCache {
    val spineInset = 9.dp.toPx()
    val verticalInset = 16.dp.toPx()
    val strokeW = 1.25.dp.toPx()
    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
    onDrawBehind {
        val spineX = if (layoutDirection == LayoutDirection.Rtl) size.width - spineInset else spineInset
        drawLine(
            color = stitchColor,
            start = Offset(spineX, verticalInset),
            end = Offset(spineX, (size.height - verticalInset).coerceAtLeast(verticalInset)),
            strokeWidth = strokeW,
            pathEffect = dashEffect,
            cap = StrokeCap.Round,
        )
    }
}

val LocalReducedMotion = staticCompositionLocalOf<Boolean?> { null }

internal fun readReducedMotionSetting(context: android.content.Context): Boolean = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) == 0f
}.getOrDefault(false)

/** Observes live changes to Android's "Remove animations" accessibility setting. */
@Composable
internal fun observeReducedMotionSetting(): Boolean {
    val context = LocalContext.current
    var reduced by remember(context) { mutableStateOf(readReducedMotionSetting(context)) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = readReducedMotionSetting(context)
            }
        }
        val registered = runCatching {
            val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
            if (uri != null) {
                context.contentResolver.registerContentObserver(uri, false, observer)
                true
            } else {
                false
            }
        }.getOrDefault(false)
        onDispose {
            if (registered) {
                runCatching { context.contentResolver.unregisterContentObserver(observer) }
            }
        }
    }
    return reduced
}

@Composable
fun rememberReducedMotionEnabled(): Boolean {
    LocalReducedMotion.current?.let { return it }
    return observeReducedMotionSetting()
}

@Composable
fun PitakaDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 0.dp,
) {
    HorizontalDivider(
        modifier = modifier.padding(start = startIndent),
        thickness = 1.dp,
        color = PitakaThemeDefaults.colors.divider,
    )
}

@Composable
fun ScreenTitle(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.padding(end = 4.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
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
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .weight(1f, fill = false)
                .semantics { heading() },
        )
        if (actionLabel != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** Label on the left, amount on the right. Stacks cleanly at large font scales. */
@Composable
fun LabelValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    valueStyle: TextStyle = PitakaAmountStyles.row,
    onClick: (() -> Unit)? = null,
) {
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val rowModifier = modifier
        .fillMaxWidth()
        .then(
            if (onClick != null) {
                Modifier
                    .clip(MaterialTheme.shapes.small)
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 8.dp)
            } else {
                Modifier
            },
        )
        .semantics(mergeDescendants = true) {}

    if (largeFont) {
        Column(
            modifier = rowModifier.padding(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = labelColor,
            )
            Text(
                text = value,
                style = valueStyle,
                color = valueColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = labelColor,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = value,
                style = valueStyle,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun PitakaListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    contentPadding: PaddingValues = PaddingValues(vertical = 10.dp),
    subtitleMaxLines: Int = 2,
    onClickLabel: String? = null,
) {
    val resolvedTitleColor = if (enabled) titleColor else titleColor.copy(alpha = 0.38f)
    val resolvedSubtitleColor = if (enabled) subtitleColor else subtitleColor.copy(alpha = 0.38f)
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val rowModifier = modifier
        .fillMaxWidth()
        .then(
            if (onClick != null) {
                Modifier.clickable(
                    enabled = enabled,
                    onClickLabel = onClickLabel,
                    role = Role.Button,
                    onClick = onClick,
                )
            } else {
                Modifier.semantics(mergeDescendants = true) {}
            },
        )
        .heightIn(min = 64.dp)
        .padding(contentPadding)

    if (largeFont && trailing != null) {
        Column(
            modifier = rowModifier,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                leading?.invoke()
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = resolvedTitleColor,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = resolvedSubtitleColor,
                            maxLines = subtitleMaxLines.coerceAtLeast(3),
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                content = trailing,
            )
        }
    } else {
        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            leading?.invoke()
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = resolvedTitleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = resolvedSubtitleColor,
                        maxLines = subtitleMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailing != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    content = trailing,
                )
            }
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    icon: ImageVector? = null,
) {
    val extended = PitakaThemeDefaults.colors
    val ruleColor = extended.divider.copy(alpha = 0.55f)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = extended.resiboPaper,
        border = BorderStroke(1.dp, extended.resiboBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val step = 28.dp.toPx()
                    var y = step
                    while (y < size.height - 12.dp.toPx()) {
                        drawLine(
                            color = ruleColor,
                            start = Offset(18.dp.toPx(), y),
                            end = Offset(size.width - 18.dp.toPx(), y),
                            strokeWidth = 0.75.dp.toPx(),
                        )
                        y += step
                    }
                }
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (!body.isNullOrBlank()) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (actionLabel != null && onAction != null) {
                FilledTonalButton(
                    onClick = onAction,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .heightIn(min = 48.dp),
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** Primary full-width action with tactile press compression and accessible loading morph. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
) {
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotionEnabled()
    val haptics = LocalHapticFeedback.current
    val isInteractive = enabled && !isLoading
    Button(
        onClick = {
            if (isInteractive) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        },
        enabled = enabled,
        interactionSource = interactionSource,
        colors = colors,
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.975f,
                reducedMotion = reducedMotion || isLoading,
            )
            .semantics {
                if (isLoading) {
                    disabled()
                    contentDescription = "Loading, $text"
                    stateDescription = "Loading"
                    liveRegion = LiveRegionMode.Polite
                }
            },
    ) {
        AnimatedContent(
            targetState = isLoading,
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(tween(140)) togetherWith fadeOut(tween(100))
                }
            },
            label = "primaryButtonContent",
        ) { loading ->
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.2.dp,
                    color = LocalContentColor.current,
                )
            } else {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotionEnabled()
    val haptics = LocalHapticFeedback.current
    OutlinedButton(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) {
                MaterialTheme.colorScheme.outline
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.38f)
            },
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.975f,
                reducedMotion = reducedMotion,
            ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }
}

internal fun pitakaModalSheetScrimColor(isDark: Boolean): Color =
    Color.Black.copy(alpha = if (isDark) 0.60f else 0.36f)

/** Bottom sheet with Pitaka surface hierarchy, unified IME/cutout insets, and synced system bar icons. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PitakaModalSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dismissOnBackPress: Boolean = true,
    sheetState: SheetState? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val isDark = extended.isDark
    val lightBars = !isDark
    val currentDismissAllowed by rememberUpdatedState(dismissOnBackPress)
    val resolvedSheetState = sheetState ?: rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target -> target != SheetValue.Hidden || currentDismissAllowed },
    )
    val horizontalSafeInsets = WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
    ModalBottomSheet(
        onDismissRequest = {
            if (currentDismissAllowed) onDismissRequest()
        },
        modifier = modifier,
        sheetState = resolvedSheetState,
        containerColor = if (isDark) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = pitakaModalSheetScrimColor(isDark),
        dragHandle = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (isDark) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = extended.divider,
                    )
                }
                BottomSheetDefaults.DragHandle(
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        },
        contentWindowInsets = { WindowInsets.navigationBars.union(WindowInsets.ime) },
        shape = MaterialTheme.shapes.extraLarge.copy(
            bottomStart = CornerSize(0.dp),
            bottomEnd = CornerSize(0.dp),
        ),
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = dismissOnBackPress,
            isAppearanceLightStatusBars = lightBars,
            isAppearanceLightNavigationBars = lightBars,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(horizontalSafeInsets),
            content = content,
        )
    }
}

@Composable
fun ToneIcon(
    icon: ImageVector,
    tone: CategoryTone,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    contentDescription: String? = null,
) {
    val shape = remember(size) { RoundedCornerShape((size.value * 0.32f).dp) }
    Surface(
        modifier = modifier.size(size),
        shape = shape,
        color = tone.container,
        border = BorderStroke(1.dp, tone.content.copy(alpha = 0.16f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tone.content,
                modifier = Modifier.size(size * 0.5f),
            )
        }
    }
}

@Composable
fun CategoryIcon(
    categoryName: String?,
    transactionType: TransactionType,
    modifier: Modifier = Modifier,
    iconHint: String? = null,
    size: Dp = 40.dp,
) {
    val extended = PitakaThemeDefaults.colors
    val name = categoryName.orEmpty()
    val (icon, tone) = when (transactionType) {
        TransactionType.TRANSFER_OUT, TransactionType.TRANSFER_IN ->
            Icons.AutoMirrored.Rounded.CompareArrows to extended.categoryTone(0)

        TransactionType.DEBT_BORROWED,
        TransactionType.DEBT_LENT,
        TransactionType.DEBT_REPAYMENT_OUT,
        TransactionType.DEBT_REPAYMENT_IN -> Icons.Rounded.Handshake to extended.categoryTone(6)

        TransactionType.ADJUSTMENT_IN, TransactionType.ADJUSTMENT_OUT ->
            Icons.Rounded.Tune to CategoryTone(
                content = MaterialTheme.colorScheme.onSurfaceVariant,
                container = extended.control,
            )

        TransactionType.INCOME -> categoryVectorFor(iconHint, name) to extended.categoryTone(2)
        TransactionType.EXPENSE -> categoryVectorFor(iconHint, name) to extended.categoryToneFor(name)
    }
    ToneIcon(icon = icon, tone = tone, modifier = modifier, size = size)
}

@Composable
fun WalletIcon(
    kind: WalletKind,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    ToneIcon(
        icon = walletKindIcon(kind),
        tone = PitakaThemeDefaults.colors.walletTone(kind),
        modifier = modifier,
        size = size,
    )
}

fun walletKindIcon(kind: WalletKind): ImageVector = when (kind) {
    WalletKind.CASH -> Icons.Rounded.Payments
    WalletKind.EWALLET -> Icons.Rounded.Smartphone
    WalletKind.BANK -> Icons.Rounded.AccountBalance
    WalletKind.SAVINGS -> Icons.Rounded.Savings
    WalletKind.CREDIT_CARD -> Icons.Rounded.CreditCard
}

fun WalletKind.displayLabel(): String = when (this) {
    WalletKind.CASH -> "Cash"
    WalletKind.EWALLET -> "E-wallet"
    WalletKind.BANK -> "Bank"
    WalletKind.SAVINGS -> "Savings"
    WalletKind.CREDIT_CARD -> "Credit card"
}

fun billIcon(): ImageVector = Icons.AutoMirrored.Rounded.ReceiptLong

data class CategoryIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

val PitakaPesoIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "PitakaPeso",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.1f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(7.5f, 19.5f)
            lineTo(7.5f, 4.5f)
            lineTo(13.2f, 4.5f)
            curveTo(16.1f, 4.5f, 17.8f, 6.1f, 17.8f, 8.6f)
            curveTo(17.8f, 11.1f, 16.1f, 12.7f, 13.2f, 12.7f)
            lineTo(7.5f, 12.7f)
        }
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
        ) {
            moveTo(5.2f, 7.6f)
            lineTo(19.2f, 7.6f)
            moveTo(5.2f, 10.2f)
            lineTo(19.2f, 10.2f)
        }
    }.build()
}

val CATEGORY_ICON_OPTIONS: List<CategoryIconOption> = listOf(
    CategoryIconOption("restaurant", "Food", Icons.Rounded.Restaurant),
    CategoryIconOption("coffee", "Coffee", Icons.Rounded.LocalCafe),
    CategoryIconOption("bus", "Commute", Icons.Rounded.DirectionsBus),
    CategoryIconOption("grocery", "Grocery", Icons.Rounded.LocalGroceryStore),
    CategoryIconOption("smart", "Load & Data", Icons.Rounded.Smartphone),
    CategoryIconOption("bill", "Utilities", Icons.AutoMirrored.Rounded.ReceiptLong),
    CategoryIconOption("home", "Home", Icons.Rounded.Home),
    CategoryIconOption("shopping", "Shopping", Icons.Rounded.ShoppingBag),
    CategoryIconOption("clothes", "Clothing", Icons.Rounded.Checkroom),
    CategoryIconOption("health", "Health", Icons.Rounded.MedicalServices),
    CategoryIconOption("school", "Education", Icons.Rounded.School),
    CategoryIconOption("pets", "Pets", Icons.Rounded.Pets),
    CategoryIconOption("fitness", "Fitness", Icons.Rounded.FitnessCenter),
    CategoryIconOption("movie", "Leisure", Icons.Rounded.Movie),
    CategoryIconOption("salary", "Work", Icons.Rounded.Work),
    CategoryIconOption("allowance", "Allowance", Icons.Rounded.AccountBalanceWallet),
    CategoryIconOption("gift", "Bonus / Gift", Icons.Rounded.CardGiftcard),
    CategoryIconOption("save", "Alkansya", Icons.Rounded.Savings),
)

private val WORD_TOKEN_REGEX = Regex("[a-z]+")

fun categoryVectorFor(iconHint: String?, name: String): ImageVector {
    val hint = iconHint.orEmpty().trim().lowercase()
    CATEGORY_ICON_OPTIONS.firstOrNull { it.key == hint }?.let { return it.icon }

    val nameLower = name.trim().lowercase()
    val nameWords = WORD_TOKEN_REGEX.findAll(nameLower).map { it.value }.toSet()
    val key = "$hint $nameLower"
    return when {
        "restaurant" in key || "food" in key || "meal" in key || "lunch" in key || "dinner" in key -> Icons.Rounded.Restaurant
        "coffee" in key || "cafe" in key || "merienda" in key || "drink" in key -> Icons.Rounded.LocalCafe
        "bus" in key || "fare" in key || "transport" in key || "commute" in key || "grab" in key -> Icons.Rounded.DirectionsBus
        "grocery" in key || "grocer" in key || "market" in key || "palengke" in key -> Icons.Rounded.LocalGroceryStore
        "smart" in key || "load" in key || "data" in key || "internet" in key -> Icons.Rounded.Smartphone
        "electric" in key || "meralco" in key || "kuryente" in key -> Icons.Rounded.ElectricBolt
        "water" in key || "tubig" in key || "maynilad" in key || "manila water" in key -> Icons.Rounded.WaterDrop
        "bill" in key || "receipt" in key || "util" in key -> Icons.AutoMirrored.Rounded.ReceiptLong
        "rent" in key || "home" in key || "house" in key -> Icons.Rounded.Home
        "shop" in key || "bag" in key || "online" in key -> Icons.Rounded.ShoppingBag
        "cloth" in key || "apparel" in key -> Icons.Rounded.Checkroom
        "health" in key || "med" in key || "drug" in key -> Icons.Rounded.MedicalServices
        "school" in key || "tuition" in key || "book" in key || "educ" in key -> Icons.Rounded.School
        hint == "pets" || hint == "pet" ||
            "pet" in nameWords || "pets" in nameWords ||
            "dog" in nameWords || "dogs" in nameWords ||
            "cat" in nameWords || "cats" in nameWords -> Icons.Rounded.Pets
        "fit" in key || "gym" in key || "sport" in key -> Icons.Rounded.FitnessCenter
        "movie" in key || "cinema" in key || "leisure" in key || "game" in key -> Icons.Rounded.Movie
        "salary" in key || "payroll" in key || "work" in key || "payments" in key -> Icons.Rounded.Work
        "allowance" in key || "baon" in key || "wallet" in key -> Icons.Rounded.AccountBalanceWallet
        "gift" in key || "bonus" in key || "raket" in key -> Icons.Rounded.CardGiftcard
        "save" in key || "alkansya" in key -> Icons.Rounded.Savings
        else -> PitakaPesoIcon
    }
}

/** Compact "BAYAD" stamp marker for settled utang and paid bills. */
@Composable
fun PaidLabel(
    modifier: Modifier = Modifier,
    animateSlam: Boolean = false,
) {
    BayadStamp(
        modifier = modifier,
        compact = true,
        animateSlam = animateSlam,
    )
}

/** One person in the utang list: initial, name, status line, and open balance or BAYAD stamp. */
@Composable
fun DebtPersonRow(
    leftTitle: String,
    leftSubtitle: String,
    rightAmount: String,
    isSettled: Boolean,
    modifier: Modifier = Modifier,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: (() -> Unit)? = null,
) {
    val extended = PitakaThemeDefaults.colors
    val initial = leftTitle.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val personTone = extended.categoryToneFor(leftTitle)
    PitakaListRow(
        title = leftTitle,
        subtitle = leftSubtitle,
        subtitleColor = subtitleColor,
        onClick = onClick,
        modifier = modifier,
        leading = {
            Surface(
                modifier = Modifier
                    .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                    .clearAndSetSemantics {},
                shape = CircleShape,
                color = personTone.container,
                border = BorderStroke(1.dp, personTone.content.copy(alpha = 0.24f)),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleSmall,
                        color = personTone.content,
                        maxLines = 1,
                    )
                }
            }
        },
        trailing = {
            if (isSettled) {
                PaidLabel()
            } else {
                Text(
                    text = rightAmount,
                    style = PitakaAmountStyles.row,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    )
}

/**
 * Printed Resibo confirmation slip shown after saving an entry, with Undo.
 * Prints upward with spring settle; swipe down to tear/dismiss or use accessible Dismiss action.
 */
@Composable
fun SavedEntryBar(
    slip: PrintedReceiptSlip?,
    reducedMotion: Boolean,
    hasUndo: Boolean,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = {},
    onDragStateChange: (Boolean) -> Unit = {},
) {
    val extended = PitakaThemeDefaults.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnDragStateChange by rememberUpdatedState(onDragStateChange)
    val dismissThresholdPx = with(density) { 48.dp.toPx() }
    val fadeRangePx = with(density) { 160.dp.toPx() }
    val largeFont = density.fontScale >= 1.3f

    // Retain last non-null slip so AnimatedVisibility exit transition plays smoothly.
    var lastSlip by remember { mutableStateOf(slip) }
    if (slip != null) {
        lastSlip = slip
    }
    val dragOffsetY = remember(lastSlip?.id) { Animatable(0f) }

    AnimatedVisibility(
        visible = slip != null,
        enter = if (reducedMotion) {
            EnterTransition.None
        } else {
            slideInVertically(
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                initialOffsetY = { (it * 0.75f).toInt() },
            ) + fadeIn(tween(140))
        },
        exit = if (reducedMotion) {
            ExitTransition.None
        } else {
            fadeOut(tween(PitakaMotion.ExitMs)) +
                slideOutVertically(tween(PitakaMotion.ExitMs)) { it / 2 }
        },
        modifier = modifier,
    ) {
        val displayed = lastSlip ?: return@AnimatedVisibility
        val paperColor = extended.resiboPaper
        val inkColor = extended.resiboInk
        val borderColor = extended.resiboBorder
        val amountColor = if (displayed.isPositive) extended.positive else inkColor
        val savedAnnouncement = remember(displayed.id, displayed.title, displayed.subtitle, displayed.amountText) {
            "Saved ${displayed.title}, ${displayed.subtitle}, ${displayed.amountText}"
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val drag = dragOffsetY.value
                    translationY = drag
                    rotationZ = if (reducedMotion) 0f else (drag / fadeRangePx).coerceIn(0f, 1f) * 2.5f
                    alpha = 1f - (drag / fadeRangePx).coerceIn(0f, 0.72f)
                }
                .shadow(
                    elevation = if (extended.isDark) 6.dp else 4.dp,
                    shape = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomStart = 14.dp, bottomEnd = 14.dp),
                    clip = false,
                )
                .pointerInput(displayed.id, dismissThresholdPx, reducedMotion) {
                    var crossedThreshold = false
                    var latestDragY = 0f
                    detectVerticalDragGestures(
                        onDragStart = {
                            crossedThreshold = false
                            latestDragY = dragOffsetY.value
                            currentOnDragStateChange(true)
                            scope.launch { dragOffsetY.stop() }
                        },
                        onDragEnd = {
                            val finalY = latestDragY
                            currentOnDragStateChange(false)
                            scope.launch {
                                if (finalY > dismissThresholdPx) {
                                    currentOnDismiss()
                                } else if (reducedMotion) {
                                    dragOffsetY.snapTo(0f)
                                } else {
                                    dragOffsetY.animateTo(0f, PitakaMotion.TactileSpring)
                                }
                            }
                        },
                        onDragCancel = {
                            currentOnDragStateChange(false)
                            scope.launch {
                                if (reducedMotion) {
                                    dragOffsetY.snapTo(0f)
                                } else {
                                    dragOffsetY.animateTo(0f, PitakaMotion.TactileSpring)
                                }
                            }
                        },
                        onVerticalDrag = { _, dragAmount ->
                            val next = (latestDragY + dragAmount).coerceAtLeast(0f)
                            latestDragY = next
                            if (!crossedThreshold && next > dismissThresholdPx) {
                                crossedThreshold = true
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            scope.launch { dragOffsetY.snapTo(next) }
                        },
                    )
                }
                .drawWithCache {
                    val halfStroke = 0.5.dp.toPx()
                    val targetToothW = 10.dp.toPx()
                    val usableWidth = (size.width - halfStroke * 2f).coerceAtLeast(1f)
                    val toothCount = (usableWidth / targetToothW).roundToInt().coerceAtLeast(1)
                    val toothW = usableWidth / toothCount.toFloat()
                    val toothH = 5.dp.toPx()
                    val corner = 14.dp.toPx()
                    val stroke = Stroke(width = 1.dp.toPx())
                    val left = halfStroke
                    val right = size.width - halfStroke
                    val bottom = size.height - halfStroke
                    val path = Path().apply {
                        moveTo(left, toothH + halfStroke)
                        for (i in 0 until toothCount) {
                            val startX = left + i * toothW
                            lineTo(startX + toothW * 0.5f, halfStroke)
                            lineTo(startX + toothW, toothH + halfStroke)
                        }
                        lineTo(right, bottom - corner)
                        quadraticTo(right, bottom, right - corner, bottom)
                        lineTo(left + corner, bottom)
                        quadraticTo(left, bottom, left, bottom - corner)
                        close()
                    }
                    onDrawBehind {
                        drawPath(path = path, color = paperColor)
                        drawPath(path = path, color = borderColor, style = stroke)
                    }
                }
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction("Dismiss receipt") {
                            currentOnDismiss()
                            true
                        },
                    )
                }
                .padding(top = 6.dp),
        ) {
            if (largeFont) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.semantics(mergeDescendants = true) {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = savedAnnouncement
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(extended.positiveContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Saved",
                                tint = extended.positive,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayed.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = inkColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = displayed.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = displayed.amountText,
                            style = PitakaAmountStyles.row,
                            color = amountColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (hasUndo) {
                                TextButton(
                                    onClick = onUndo,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = "Undo",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            IconButton(
                                onClick = currentOnDismiss,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss receipt",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {
                                liveRegion = LiveRegionMode.Polite
                                contentDescription = savedAnnouncement
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(extended.positiveContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Saved",
                                tint = extended.positive,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayed.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = inkColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = displayed.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = displayed.amountText,
                            style = PitakaAmountStyles.row,
                            color = amountColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (hasUndo) {
                        Spacer(
                            modifier = Modifier
                                .padding(horizontal = 2.dp)
                                .width(1.dp)
                                .height(30.dp)
                                .drawWithCache {
                                    val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
                                    val strokePx = 1.dp.toPx()
                                    onDrawBehind {
                                        drawLine(
                                            color = borderColor,
                                            start = Offset(size.width / 2f, 0f),
                                            end = Offset(size.width / 2f, size.height),
                                            strokeWidth = strokePx,
                                            pathEffect = dash,
                                        )
                                    }
                                },
                        )
                        TextButton(
                            onClick = onUndo,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "Undo",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    IconButton(
                        onClick = currentOnDismiss,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss receipt",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

private val SameYearDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)
private val OtherYearDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

/** Compact, human-readable label for a transaction date chip (Today, Yesterday, Dec 12, Dec 12, 2025). */
fun formatTransactionDateChipLabel(
    date: LocalDate,
    today: LocalDate = LocalDate.now(),
): String = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> if (date.year == today.year) {
        date.format(SameYearDateFormatter)
    } else {
        date.format(OtherYearDateFormatter)
    }
}

/** Converts a chosen calendar date into a timestamp: exact [nowMillis] for today, local noon for other dates. */
fun dateToOccurredAtMillis(
    date: LocalDate,
    today: LocalDate = LocalDate.now(),
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): Long = if (date == today) {
    nowMillis
} else {
    date.atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PitakaDatePickerDialog(
    initialSelectedMillis: Long,
    onConfirmDate: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    maxEpochDay: Long? = null,
) {
    val selectableDates = remember(maxEpochDay) {
        if (maxEpochDay == null) {
            DatePickerDefaults.AllDates
        } else {
            val maxYear = LocalDate.ofEpochDay(maxEpochDay).year
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val day = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    return day <= maxEpochDay
                }

                override fun isSelectableYear(year: Int): Boolean = year <= maxYear
            }
        }
    }
    val lightBars = !PitakaThemeDefaults.colors.isDark
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialSelectedMillis,
        selectableDates = selectableDates,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onConfirmDate(picked)
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Select")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
        },
    ) {
        val dialogView = LocalView.current
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
        DisposableEffect(dialogWindow, dialogView, lightBars) {
            dialogWindow?.let { win ->
                val insetsController = WindowCompat.getInsetsController(win, dialogView)
                insetsController.isAppearanceLightStatusBars = lightBars
                insetsController.isAppearanceLightNavigationBars = lightBars
            }
            onDispose {}
        }
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun clearFocusOnDone(): KeyboardActions {
    val focusManager = LocalFocusManager.current
    return remember(focusManager) {
        KeyboardActions(onDone = { focusManager.clearFocus() })
    }
}
