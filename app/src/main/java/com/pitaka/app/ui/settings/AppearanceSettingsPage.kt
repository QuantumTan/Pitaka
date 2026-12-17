package com.pitaka.app.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.ThemePalette
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.passbookSpineCraft
import com.pitaka.app.ui.components.tactilePress
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaTheme
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import com.pitaka.app.ui.theme.displayName
import com.pitaka.app.ui.theme.pitakaColorScheme
import com.pitaka.app.ui.theme.pitakaExtendedColors
import com.pitaka.app.ui.theme.tagline

@Composable
internal fun AppearanceSettingsPage(
    themeMode: ThemeMode,
    themePalette: ThemePalette,
    reducedMotion: Boolean,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectThemePalette: (ThemePalette) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = contentPadding,
    ) {
        item(key = "appearance_title", contentType = "header") {
            ScreenTitle(
                title = "Appearance",
                onBack = onBack,
            )
            Spacer(modifier = Modifier.height(12.dp))
            AppearanceLivePreview(themePalette = themePalette)
        }

        item(key = "appearance_mode_section", contentType = "mode") {
            Spacer(modifier = Modifier.height(22.dp))
            SectionHeader(title = "Mode")
            PitakaSlidingSegmentBar(
                options = ThemeMode.entries,
                selectedOption = themeMode,
                labelFor = { mode ->
                    when (mode) {
                        ThemeMode.SYSTEM -> "System"
                        ThemeMode.LIGHT -> "Light"
                        ThemeMode.DARK -> "Dark"
                    }
                },
                onSelect = onSelectThemeMode,
                reducedMotion = reducedMotion,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "System follows your phone's light or dark setting.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item(key = "appearance_palette_header", contentType = "section_header") {
            Spacer(modifier = Modifier.height(22.dp))
            SectionHeader(title = "Color theme")
        }

        item(key = "appearance_palette_group", contentType = "palette_options") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ThemePalette.entries.forEach { palette ->
                    PaletteOptionCard(
                        palette = palette,
                        isDark = extended.isDark,
                        selected = palette == themePalette,
                        reducedMotion = reducedMotion,
                        onSelect = { onSelectThemePalette(palette) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        item(key = "appearance_footer", contentType = "footer") {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Semantic colors for income, expenses, and physical wallet materials stay consistent across themes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AppearanceLivePreview(
    themePalette: ThemePalette,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val hero = extended.brandHero
    val subtleRule = hero.onSurface.copy(alpha = 0.16f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = hero.surface,
            border = BorderStroke(1.dp, hero.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth().passbookSpineCraft()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = themePalette.displayName(),
                            style = MaterialTheme.typography.bodySmall,
                            color = hero.onSurfaceMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(hero.chipSurface)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "Preview",
                                style = MaterialTheme.typography.labelSmall,
                                color = hero.onSurface,
                            )
                        }
                    }

                    Text(
                        text = "₱24,850.00",
                        style = PitakaAmountStyles.section,
                        color = hero.onSurface,
                        modifier = Modifier.clearAndSetSemantics {
                            contentDescription = "Theme preview for ${themePalette.displayName()}. Sample balance colors only."
                        },
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(subtleRule),
                )

                if (largeFont) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(hero.footerSurface)
                            .clearAndSetSemantics {}
                            .padding(start = 22.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "In",
                                style = MaterialTheme.typography.labelSmall,
                                color = hero.onSurfaceMuted,
                            )
                            Text(
                                text = "+₱32,000",
                                style = PitakaAmountStyles.compact,
                                color = hero.positiveAccent,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Out",
                                style = MaterialTheme.typography.labelSmall,
                                color = hero.onSurfaceMuted,
                            )
                            Text(
                                text = "-₱7,150",
                                style = PitakaAmountStyles.compact,
                                color = hero.negativeAccent,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(hero.footerSurface)
                            .clearAndSetSemantics {}
                            .padding(start = 22.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "In",
                                style = MaterialTheme.typography.labelSmall,
                                color = hero.onSurfaceMuted,
                            )
                            Text(
                                text = "+₱32,000",
                                style = PitakaAmountStyles.compact,
                                color = hero.positiveAccent,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Out",
                                style = MaterialTheme.typography.labelSmall,
                                color = hero.onSurfaceMuted,
                            )
                            Text(
                                text = "-₱7,150",
                                style = PitakaAmountStyles.compact,
                                color = hero.negativeAccent,
                            )
                        }
                    }
                }
            }
        }

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = extended.fill,
            border = BorderStroke(1.dp, extended.divider),
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {},
        ) {
            if (largeFont) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Sample ledger entry",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Groceries · Everyday",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "Active",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Sample ledger entry",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Groceries · Everyday",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "Active",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaletteOptionCard(
    palette: ThemePalette,
    isDark: Boolean,
    selected: Boolean,
    reducedMotion: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val previewScheme = pitakaColorScheme(palette = palette, darkTheme = isDark)
    val previewExtended = pitakaExtendedColors(palette = palette, darkTheme = isDark)

    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else extended.divider,
        animationSpec = if (reducedMotion) snap() else tween(PitakaMotion.StateMs),
        label = "paletteBorderColor",
    )

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = extended.fill,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.98f,
                reducedMotion = reducedMotion,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .clip(MaterialTheme.shapes.medium)
                .selectable(
                    selected = selected,
                    role = Role.RadioButton,
                    interactionSource = interactionSource,
                    indication = ripple(),
                    onClick = {
                        if (!selected) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect()
                        }
                    },
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PalettePassbookSwatch(
                heroSurface = previewExtended.brandHero.surface,
                heroFooter = previewExtended.brandHero.footerSurface,
                paperColor = previewScheme.background,
                accentColor = previewScheme.primary,
                borderColor = previewExtended.divider,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = palette.displayName(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = palette.tagline(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (selected) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun PalettePassbookSwatch(
    heroSurface: Color,
    heroFooter: Color,
    paperColor: Color,
    accentColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
) {
    val swatchShape = remember { RoundedCornerShape(12.dp) }
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(swatchShape)
            .border(1.dp, borderColor, swatchShape)
            .drawWithCache {
                val spineX = 6.dp.toPx()
                val spineInsetY = 7.dp.toPx()
                val spineStroke = 1.dp.toPx()
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx()))
                val chipCorner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                val chipPad = 4.dp.toPx()
                val dotRadius = 3.2.dp.toPx()
                onDrawBehind {
                    // Hero passbook cover
                    drawRect(color = heroSurface)

                    // Bottom passbook band
                    val bandTop = size.height * 0.68f
                    drawRect(
                        color = heroFooter,
                        topLeft = Offset(0f, bandTop),
                        size = Size(size.width, size.height - bandTop),
                    )

                    // Stitched spine along left edge
                    drawLine(
                        color = Color.White.copy(alpha = 0.28f),
                        start = Offset(spineX, spineInsetY),
                        end = Offset(spineX, size.height - spineInsetY),
                        strokeWidth = spineStroke,
                        pathEffect = dashEffect,
                        cap = StrokeCap.Round,
                    )

                    // Tinted paper corner chip + primary clasp dot
                    val chipW = size.width * 0.42f
                    val chipH = size.height * 0.36f
                    val chipLeft = size.width - chipW - chipPad
                    val chipTop = chipPad
                    drawRoundRect(
                        color = paperColor,
                        topLeft = Offset(chipLeft, chipTop),
                        size = Size(chipW, chipH),
                        cornerRadius = chipCorner,
                    )
                    drawCircle(
                        color = accentColor,
                        radius = dotRadius,
                        center = Offset(chipLeft + chipW * 0.5f, chipTop + chipH * 0.5f),
                    )
                }
            },
    )
}

@Preview(name = "Appearance Light", showBackground = true)
@Composable
private fun AppearanceSettingsPageLightPreview() {
    PitakaTheme(darkTheme = false, palette = ThemePalette.EMERALD) {
        AppearanceSettingsPage(
            themeMode = ThemeMode.LIGHT,
            themePalette = ThemePalette.EMERALD,
            reducedMotion = false,
            contentPadding = PaddingValues(20.dp),
            onBack = {},
            onSelectThemeMode = {},
            onSelectThemePalette = {},
        )
    }
}

@Preview(name = "Appearance Dark", showBackground = true)
@Composable
private fun AppearanceSettingsPageDarkPreview() {
    PitakaTheme(darkTheme = true, palette = ThemePalette.CLAY) {
        AppearanceSettingsPage(
            themeMode = ThemeMode.DARK,
            themePalette = ThemePalette.CLAY,
            reducedMotion = false,
            contentPadding = PaddingValues(20.dp),
            onBack = {},
            onSelectThemeMode = {},
            onSelectThemePalette = {},
        )
    }
}
