package com.pitaka.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.pitaka.app.domain.model.WalletKind

// Contrast ratios below were verified against every surface each token sits on.
// Normal text pairs are all >= 4.5:1; icons, switches, and control edges >= 3:1.

// --- Light ---
private val LightPaper = Color(0xFFFFFFFF)
private val LightInk = Color(0xFF11141A)            // 18.4:1 on paper
private val LightInkMuted = Color(0xFF5B6270)       // 6.1:1 on paper, 5.2:1 on control
private val LightDivider = Color(0xFFE6E8EC)
private val LightOutline = Color(0xFF7A818F)        // >= 3.4:1 on paper, fill, and control
private val LightFill = Color(0xFFF3F4F7)
private val LightControl = Color(0xFFEDEFF3)
private val LightBlue = Color(0xFF1F56F5)           // 5.7:1 on paper, white text on it 5.7:1
private val LightBlueContainer = Color(0xFFE4ECFF)
private val LightOnBlueContainer = Color(0xFF0A2A85)
private val LightGreen = Color(0xFF09763E)          // 5.6:1 on paper, 4.9:1 on positiveContainer
private val LightGreenContainer = Color(0xFFE1F3E7)
private val LightRed = Color(0xFFC8261C)            // 5.6:1 on paper, 4.7:1 on negativeContainer
private val LightRedContainer = Color(0xFFFCE7E8)
private val LightAmber = Color(0xFFA35200)          // 5.6:1 on paper, 4.9:1 on warningContainer
private val LightAmberContainer = Color(0xFFFDF0DF)

// --- Dark: neutral greys, sheets and dialogs step up in lightness ---
private val DarkBackground = Color(0xFF111318)
private val DarkSheet = Color(0xFF1B1E24)
private val DarkMenu = Color(0xFF1F2229)
private val DarkDialog = Color(0xFF22262D)
private val DarkRaised = Color(0xFF2B3038)
private val DarkInk = Color(0xFFECEEF2)             // 16:1 on background, 11.4:1 on raised
private val DarkInkMuted = Color(0xFFA4AAB6)        // 8:1 on background, 5.7:1 on raised
private val DarkDivider = Color(0xFF323842)
private val DarkOutline = Color(0xFF767E8C)         // >= 3.2:1 on background, sheet, dialog, raised
private val DarkBlue = Color(0xFF86A8FF)            // softer blue, 8:1 on background
private val DarkOnBlue = Color(0xFF0B1A3D)          // 7.4:1 on DarkBlue
private val DarkBlueContainer = Color(0xFF1F2D50)
private val DarkOnBlueContainer = Color(0xFFD6E1FF)
private val DarkGreen = Color(0xFF5CCB8E)
private val DarkGreenContainer = Color(0xFF1A392C)
private val DarkRed = Color(0xFFFF8A80)
private val DarkRedContainer = Color(0xFF43262C)
private val DarkAmber = Color(0xFFF2B35B)
private val DarkAmberContainer = Color(0xFF43381E)

val PitakaLightColorScheme = lightColorScheme(
    primary = LightBlue,
    onPrimary = Color.White,
    primaryContainer = LightBlueContainer,
    onPrimaryContainer = LightOnBlueContainer,
    inversePrimary = DarkBlue,
    secondary = LightInkMuted,
    onSecondary = Color.White,
    secondaryContainer = LightBlueContainer,
    onSecondaryContainer = LightOnBlueContainer,
    tertiary = LightGreen,
    onTertiary = Color.White,
    tertiaryContainer = LightGreenContainer,
    onTertiaryContainer = Color(0xFF053D20),
    background = LightPaper,
    onBackground = LightInk,
    surface = LightPaper,
    onSurface = LightInk,
    surfaceVariant = LightFill,
    onSurfaceVariant = LightInkMuted,
    surfaceTint = Color.Transparent,
    surfaceBright = LightPaper,
    surfaceDim = LightFill,
    surfaceContainerLowest = LightPaper,
    surfaceContainerLow = LightPaper,
    surfaceContainer = LightPaper,
    surfaceContainerHigh = LightPaper,
    surfaceContainerHighest = LightControl,
    inverseSurface = Color(0xFF22262D),
    inverseOnSurface = Color(0xFFF1F2F5),
    outline = LightOutline,
    outlineVariant = LightDivider,
    error = LightRed,
    onError = Color.White,
    errorContainer = LightRedContainer,
    onErrorContainer = Color(0xFF7A140E),
    scrim = Color.Black,
)

val PitakaDarkColorScheme = darkColorScheme(
    primary = DarkBlue,
    onPrimary = DarkOnBlue,
    primaryContainer = DarkBlueContainer,
    onPrimaryContainer = DarkOnBlueContainer,
    inversePrimary = LightBlue,
    secondary = DarkInkMuted,
    onSecondary = DarkBackground,
    secondaryContainer = DarkBlueContainer,
    onSecondaryContainer = DarkOnBlueContainer,
    tertiary = DarkGreen,
    onTertiary = Color(0xFF06291A),
    tertiaryContainer = DarkGreenContainer,
    onTertiaryContainer = Color(0xFFC7F0D8),
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkBackground,
    onSurface = DarkInk,
    surfaceVariant = DarkSheet,
    onSurfaceVariant = DarkInkMuted,
    surfaceTint = Color.Transparent,
    surfaceBright = DarkRaised,
    surfaceDim = DarkBackground,
    surfaceContainerLowest = Color(0xFF0C0E12),
    surfaceContainerLow = DarkSheet,
    surfaceContainer = DarkMenu,
    surfaceContainerHigh = DarkDialog,
    surfaceContainerHighest = DarkRaised,
    inverseSurface = Color(0xFFE6E8EC),
    inverseOnSurface = Color(0xFF1B1E24),
    outline = DarkOutline,
    outlineVariant = DarkDivider,
    error = DarkRed,
    onError = Color(0xFF3D0B07),
    errorContainer = DarkRedContainer,
    onErrorContainer = Color(0xFFFFDAD5),
    scrim = Color.Black,
)

/** Icon colour plus the soft circle behind it. */
@Immutable
data class CategoryTone(
    val content: Color,
    val container: Color,
)

/**
 * Tonal surface tokens for the Home Overview Card. Foreground text and accents reuse
 * standard MaterialTheme / PitakaExtendedColors roles so the card sits natively in both themes.
 */
@Immutable
data class OverviewCardColors(
    val surface: Color,
    val footerSurface: Color,
    val border: Color,
    val track: Color,
)

@Immutable
data class PitakaExtendedColors(
    val isDark: Boolean,
    /** Thin 1dp row and section dividers. */
    val divider: Color,
    /** Quiet well on the screen background: tiles, search field. */
    val fill: Color,
    /** Controls that must read on both the screen and a sheet: chips, keypad keys, segmented tracks. */
    val control: Color,
    /** Money in, goals reached, paid. */
    val positive: Color,
    val positiveContainer: Color,
    /** Due soon, low balance. */
    val warning: Color,
    val warningContainer: Color,
    /** Overdue, failed, destructive. */
    val negative: Color,
    val negativeContainer: Color,
    val categoryTones: List<CategoryTone>,
    val overviewCard: OverviewCardColors,
) {
    fun categoryTone(index: Int): CategoryTone = categoryTones[index.mod(categoryTones.size)]

    /** Stable tone for a category name, so "Food" is always the same colour. */
    fun categoryToneFor(name: String): CategoryTone {
        val hash = name.trim().lowercase().hashCode()
        return categoryTone(if (hash < 0) -hash else hash)
    }

    fun walletTone(kind: WalletKind): CategoryTone = when (kind) {
        WalletKind.CASH -> categoryTones[ToneGreen]
        WalletKind.EWALLET -> categoryTones[ToneBlue]
        WalletKind.BANK -> categoryTones[ToneViolet]
        WalletKind.SAVINGS -> categoryTones[ToneAmber]
    }

    /** Chart and goal colours, same order as the category tones. */
    fun chartColorAt(index: Int): Color = categoryTone(index).content
}

private const val ToneBlue = 0
private const val ToneGreen = 2
private const val ToneViolet = 4
private const val ToneAmber = 6

// Icon tint vs. container: >= 4.3:1 in light, >= 5.8:1 in dark.
private val LightCategoryTones = listOf(
    CategoryTone(Color(0xFF1F56F5), Color(0xFFE4ECFF)), // blue
    CategoryTone(Color(0xFFB55200), Color(0xFFFDEEE0)), // orange
    CategoryTone(Color(0xFF09763E), Color(0xFFE1F3E7)), // green
    CategoryTone(Color(0xFFC02662), Color(0xFFFCE7EE)), // pink
    CategoryTone(Color(0xFF6440E8), Color(0xFFEEEAFE)), // violet
    CategoryTone(Color(0xFF0A7C8A), Color(0xFFE0F3F6)), // teal
    CategoryTone(Color(0xFF8F6200), Color(0xFFFBF3DF)), // amber
    CategoryTone(Color(0xFFC8261C), Color(0xFFFCE7E8)), // red
)

// Desaturated, lighter tints on solid muted containers so they do not glare.
private val DarkCategoryTones = listOf(
    CategoryTone(Color(0xFF86A8FF), Color(0xFF1F2D50)),
    CategoryTone(Color(0xFFFFB27A), Color(0xFF463020)),
    CategoryTone(Color(0xFF6DD69A), Color(0xFF1A392C)),
    CategoryTone(Color(0xFFFF8FB5), Color(0xFF442636)),
    CategoryTone(Color(0xFFB9A5FF), Color(0xFF2E2A4F)),
    CategoryTone(Color(0xFF5FD3E0), Color(0xFF183941)),
    CategoryTone(Color(0xFFF5C95C), Color(0xFF43381E)),
    CategoryTone(Color(0xFFFF8A80), Color(0xFF43262C)),
)

private val LightOverviewCard = OverviewCardColors(
    surface = Color(0xFFF6F8FC),
    footerSurface = Color(0xFFEDF2FA),
    border = Color(0xFFDCE2EE),
    track = Color(0xFFDCE2EE),
)

private val DarkOverviewCard = OverviewCardColors(
    surface = DarkSheet,
    footerSurface = DarkDialog,
    border = DarkDivider,
    track = DarkRaised,
)

val LightPitakaExtendedColors = PitakaExtendedColors(
    isDark = false,
    divider = LightDivider,
    fill = LightFill,
    control = LightControl,
    positive = LightGreen,
    positiveContainer = LightGreenContainer,
    warning = LightAmber,
    warningContainer = LightAmberContainer,
    negative = LightRed,
    negativeContainer = LightRedContainer,
    categoryTones = LightCategoryTones,
    overviewCard = LightOverviewCard,
)

val DarkPitakaExtendedColors = PitakaExtendedColors(
    isDark = true,
    divider = DarkDivider,
    fill = DarkSheet,
    control = DarkRaised,
    positive = DarkGreen,
    positiveContainer = DarkGreenContainer,
    warning = DarkAmber,
    warningContainer = DarkAmberContainer,
    negative = DarkRed,
    negativeContainer = DarkRedContainer,
    categoryTones = DarkCategoryTones,
    overviewCard = DarkOverviewCard,
)

val LocalPitakaColors = staticCompositionLocalOf { LightPitakaExtendedColors }
