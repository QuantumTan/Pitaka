package com.pitaka.app.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.ui.app.PrintedReceiptSlip
import com.pitaka.app.ui.theme.CategoryTone
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch

/** Horizontal padding every screen uses, so lists and headers line up. */
val ScreenPadding: Dp = 20.dp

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

// -----------------------------------------------------------------------------
// Structure
// -----------------------------------------------------------------------------

/** Thin 1dp divider between rows and sections. */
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

/**
 * Large bold screen title. Pass [onBack] for pushed screens (Wallets, Settings).
 */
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

/** Bold section title with an optional text action on the right. */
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

/** Label on the left, amount on the right. */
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) {},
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

/**
 * Standard list row: optional leading icon, title + subtitle, optional trailing content.
 * At least 64dp tall, grows with font size.
 */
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
) {
    val resolvedTitleColor = if (enabled) titleColor else titleColor.copy(alpha = 0.38f)
    val resolvedSubtitleColor = if (enabled) subtitleColor else subtitleColor.copy(alpha = 0.38f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .heightIn(min = 64.dp)
            .padding(contentPadding),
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
                    maxLines = 2,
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

/** Empty screen or section: says what is missing and offers the next step. */
@Composable
fun EmptyState(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (!body.isNullOrBlank()) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Buttons
// -----------------------------------------------------------------------------

/** The one main action on a screen or sheet. Full width, 52dp, electric blue. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = colors,
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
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
            .heightIn(min = 52.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

// -----------------------------------------------------------------------------
// Sheets
// -----------------------------------------------------------------------------

/**
 * Bottom sheet with Pitaka colours: one step lighter than the screen in dark mode,
 * and system bar icons that follow the in-app theme instead of the system one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PitakaModalSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val lightBars = !PitakaThemeDefaults.colors.isDark
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.extraLarge.copy(
            bottomStart = CornerSize(0.dp),
            bottomEnd = CornerSize(0.dp),
        ),
        properties = ModalBottomSheetProperties(
            isAppearanceLightStatusBars = lightBars,
            isAppearanceLightNavigationBars = lightBars,
        ),
        content = content,
    )
}

// -----------------------------------------------------------------------------
// Category and wallet icons
// -----------------------------------------------------------------------------

/** Coloured icon on a soft circle. */
@Composable
fun ToneIcon(
    icon: ImageVector,
    tone: CategoryTone,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    contentDescription: String? = null,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(tone.container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tone.content,
            modifier = Modifier.size(size * 0.5f),
        )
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
}

fun WalletKind.displayLabel(): String = when (this) {
    WalletKind.CASH -> "Cash"
    WalletKind.EWALLET -> "E-wallet"
    WalletKind.BANK -> "Bank"
    WalletKind.SAVINGS -> "Savings"
}

fun billIcon(): ImageVector = Icons.AutoMirrored.Rounded.ReceiptLong

fun categoryVectorFor(iconHint: String?, name: String): ImageVector {
    val key = "${iconHint.orEmpty()} $name".lowercase()
    return when {
        "restaurant" in key || "food" in key || "meal" in key || "lunch" in key || "dinner" in key -> Icons.Rounded.Restaurant
        "coffee" in key || "cafe" in key || "merienda" in key || "drink" in key -> Icons.Rounded.LocalCafe
        "bus" in key || "fare" in key || "transport" in key || "commute" in key || "grab" in key -> Icons.Rounded.DirectionsBus
        "grocery" in key || "grocer" in key || "market" in key || "palengke" in key -> Icons.Rounded.LocalGroceryStore
        "smart" in key || "load" in key || "data" in key || "internet" in key -> Icons.Rounded.Smartphone
        "bill" in key || "electric" in key || "water" in key || "meralco" in key || "receipt" in key -> Icons.Rounded.ElectricBolt
        "rent" in key || "home" in key || "house" in key -> Icons.Rounded.Home
        "shop" in key || "bag" in key || "online" in key -> Icons.Rounded.ShoppingBag
        "cloth" in key || "apparel" in key -> Icons.Rounded.Checkroom
        "health" in key || "med" in key || "drug" in key -> Icons.Rounded.MedicalServices
        "school" in key || "tuition" in key || "book" in key || "educ" in key -> Icons.Rounded.School
        "salary" in key || "payroll" in key || "work" in key -> Icons.Rounded.Work
        "allowance" in key || "baon" in key || "wallet" in key -> Icons.Rounded.AccountBalanceWallet
        "gift" in key || "bonus" in key || "raket" in key -> Icons.Rounded.CardGiftcard
        "save" in key || "alkansya" in key -> Icons.Rounded.Savings
        else -> Icons.Rounded.AttachMoney
    }
}

// -----------------------------------------------------------------------------
// Utang
// -----------------------------------------------------------------------------

/** Small "Paid" marker for settled utang. */
@Composable
fun PaidLabel(modifier: Modifier = Modifier) {
    val extended = PitakaThemeDefaults.colors
    Text(
        text = "Paid",
        style = MaterialTheme.typography.labelMedium,
        color = extended.positive,
        modifier = modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .background(extended.positiveContainer)
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .semantics { contentDescription = "Paid in full" },
    )
}

/** One person in the utang list: initial, name, status line, and open balance or "Paid". */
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
    PitakaListRow(
        title = leftTitle,
        subtitle = leftSubtitle,
        subtitleColor = subtitleColor,
        onClick = onClick,
        modifier = modifier,
        leading = {
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                    .clip(CircleShape)
                    .background(extended.control)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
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
                )
            }
        },
    )
}

// -----------------------------------------------------------------------------
// Save confirmation
// -----------------------------------------------------------------------------

/**
 * Confirmation shown after saving an entry, with Undo. Sits in the thumb zone above the
 * bottom bar. Swipe down to dismiss.
 */
@Composable
fun SavedEntryBar(
    slip: PrintedReceiptSlip?,
    reducedMotion: Boolean,
    hasUndo: Boolean,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 48.dp.toPx() }
    val fadeRangePx = with(density) { 160.dp.toPx() }
    val largeFont = density.fontScale >= 1.3f
    val dragOffsetY = remember(slip?.id) { Animatable(0f) }

    AnimatedVisibility(
        visible = slip != null,
        enter = if (reducedMotion) {
            EnterTransition.None
        } else {
            slideInVertically(tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo)) { it / 2 } +
                fadeIn(tween(160))
        },
        exit = if (reducedMotion) {
            ExitTransition.None
        } else {
            fadeOut(tween(PitakaMotion.ExitMs)) +
                slideOutVertically(tween(PitakaMotion.ExitMs)) { it / 3 }
        },
        modifier = modifier,
    ) {
        if (slip == null) return@AnimatedVisibility
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = dragOffsetY.value
                    alpha = 1f - (dragOffsetY.value / fadeRangePx).coerceIn(0f, 0.7f)
                }
                .pointerInput(slip.id, dismissThresholdPx) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (dragOffsetY.value > dismissThresholdPx) {
                                    onDismiss()
                                } else {
                                    dragOffsetY.animateTo(0f)
                                }
                            }
                        },
                        onDragCancel = { scope.launch { dragOffsetY.animateTo(0f) } },
                        onVerticalDrag = { _, dragAmount ->
                            scope.launch {
                                dragOffsetY.snapTo((dragOffsetY.value + dragAmount).coerceAtLeast(0f))
                            }
                        },
                    )
                },
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        ) {
            if (largeFont) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Saved",
                            tint = MaterialTheme.colorScheme.inversePrimary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = slip.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = slip.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f),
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
                            text = slip.amountText,
                            style = PitakaAmountStyles.row,
                            maxLines = 1,
                        )
                        if (hasUndo) {
                            TextButton(onClick = onUndo) {
                                Text(
                                    text = "Undo",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.inversePrimary,
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Saved",
                        tint = MaterialTheme.colorScheme.inversePrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = slip.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = slip.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = slip.amountText,
                        style = PitakaAmountStyles.row,
                        maxLines = 1,
                    )
                    if (hasUndo) {
                        TextButton(onClick = onUndo) {
                            Text(
                                text = "Undo",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.inversePrimary,
                            )
                        }
                    } else {
                        Box(Modifier.size(12.dp))
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Appearance
// -----------------------------------------------------------------------------

@Composable
fun ThemeModeDialog(
    currentMode: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = listOf(
        ThemeMode.SYSTEM to "System default",
        ThemeMode.LIGHT to "Light",
        ThemeMode.DARK to "Dark",
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Appearance", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                options.forEach { (mode, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 52.dp)
                            .clip(MaterialTheme.shapes.small)
                            .selectable(
                                selected = mode == currentMode,
                                role = Role.RadioButton,
                                onClick = {
                                    onSelect(mode)
                                    onDismiss()
                                },
                            )
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = mode == currentMode, onClick = null)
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
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
