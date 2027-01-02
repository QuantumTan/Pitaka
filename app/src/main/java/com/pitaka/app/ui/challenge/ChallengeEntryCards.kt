package com.pitaka.app.ui.challenge

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.ChallengeHomeSummary
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.ToneIcon
import com.pitaka.app.ui.theme.CategoryTone
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaExtendedColors
import com.pitaka.app.ui.theme.PitakaThemeDefaults

@Composable
internal fun HomeChallengeJarShortcutCard(
    summary: ChallengeHomeSummary,
    maskBalances: Boolean,
    extended: PitakaExtendedColors,
    onOpenChallenge: () -> Unit,
    onQuickLogMine: () -> Unit,
    onQuickCallOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SectionHeader(
            title = "Challenge Jar",
            actionLabel = "Open",
            onActionClick = onOpenChallenge,
        )
        Surface(
            onClick = onOpenChallenge,
            shape = MaterialTheme.shapes.large,
            color = extended.fill,
            border = BorderStroke(1.dp, extended.divider),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val statusSubtitle = when {
                    summary.pendingMineCount > 0 ->
                        "With ${summary.partnerDisplayName}, ${summary.pendingMineCount} pending deposit"
                    summary.hasJoinedPartner ->
                        "Live with ${summary.partnerDisplayName}"
                    else ->
                        "With ${summary.partnerDisplayName}"
                }
                if (largeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = summary.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = statusSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (summary.pendingMineCount > 0) {
                                extended.warning
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Text(
                            text = if (maskBalances) "₱ ••••" else Money.formatPhp(summary.combinedDepositedCentavos),
                            style = PitakaAmountStyles.section,
                            color = extended.alkansyaClay,
                            modifier = Modifier.semantics {
                                if (maskBalances) contentDescription = "Amount hidden"
                            },
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ToneIcon(
                            icon = Icons.Rounded.Savings,
                            tone = CategoryTone(
                                content = extended.alkansyaClay,
                                container = extended.alkansyaClayContainer,
                            ),
                            size = 44.dp,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = summary.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = statusSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (summary.pendingMineCount > 0) {
                                    extended.warning
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (maskBalances) "₱ ••••" else Money.formatPhp(summary.combinedDepositedCentavos),
                                style = PitakaAmountStyles.section,
                                color = extended.alkansyaClay,
                                maxLines = 1,
                                modifier = Modifier.semantics {
                                    if (maskBalances) contentDescription = "Amount hidden"
                                },
                            )
                            summary.targetCentavos?.let { target ->
                                Text(
                                    text = "of ${if (maskBalances) "₱ ••••" else Money.formatPhp(target)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                if (largeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = onQuickLogMine,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Text("Log slip", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = onQuickCallOut,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = extended.control,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = "Call out ${summary.partnerDisplayName}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val partnerShort = challengeShortFirstName(summary.partnerDisplayName)
                        FilledTonalButton(
                            onClick = onQuickLogMine,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Text("Log slip", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = onQuickCallOut,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = extended.control,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = "Call out $partnerShort",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeChallengeDiscoverCard(
    extended: PitakaExtendedColors,
    onOpenChallenge: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onOpenChallenge,
        shape = MaterialTheme.shapes.medium,
        color = extended.fill,
        border = BorderStroke(1.dp, extended.divider),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToneIcon(
                icon = Icons.Rounded.Savings,
                tone = CategoryTone(
                    content = extended.alkansyaClay,
                    container = extended.alkansyaClayContainer,
                ),
                size = 38.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "Challenge Jar",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Save with a friend whenever either of you slips up",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "Start",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
internal fun AlkansyaChallengeJarEntryCard(
    activeChallenge: ChallengeHomeSummary?,
    onOpenChallenge: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    Surface(
        onClick = onOpenChallenge,
        shape = MaterialTheme.shapes.large,
        color = extended.fill,
        border = BorderStroke(1.dp, extended.alkansyaClay.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (activeChallenge != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "SHARED CHALLENGE JAR",
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.alkansyaClay,
                        )
                        Text(
                            text = "${activeChallenge.title} with ${activeChallenge.partnerDisplayName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = Money.formatPhp(activeChallenge.combinedDepositedCentavos),
                        style = PitakaAmountStyles.section,
                        color = extended.positive,
                        maxLines = 1,
                    )
                }

                activeChallenge.targetCentavos?.takeIf { it > 0L }?.let { target ->
                    val fraction = (activeChallenge.combinedDepositedCentavos.toFloat() / target.toFloat())
                        .coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(extended.control),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(extended.alkansyaClay),
                        )
                    }
                }

                if (largeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (activeChallenge.pendingMineCount > 0) {
                                "${Money.formatPhp(activeChallenge.myPendingCentavos)} pending deposit"
                            } else {
                                "Log slips with proof & sync live"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (activeChallenge.pendingMineCount > 0) {
                                extended.warning
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        FilledTonalButton(
                            onClick = onOpenChallenge,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Text("Open Challenge", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (activeChallenge.pendingMineCount > 0) {
                                "${Money.formatPhp(activeChallenge.myPendingCentavos)} pending deposit"
                            } else {
                                "Log slips with proof & sync live"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (activeChallenge.pendingMineCount > 0) {
                                extended.warning
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        FilledTonalButton(
                            onClick = onOpenChallenge,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Open Challenge", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ToneIcon(
                        icon = Icons.Rounded.Savings,
                        tone = CategoryTone(
                            content = extended.alkansyaClay,
                            container = extended.alkansyaClayContainer,
                        ),
                        size = 44.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Start a Bad-for-Good Challenge",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Save into Alkansya with your best friend every time you slip up.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    FilledTonalButton(
                        onClick = onOpenChallenge,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Open Challenge Jar")
                    }
                }
            }
        }
    }
}
