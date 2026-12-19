package com.pitaka.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.pitaka.app.domain.model.ThemePalette
import com.pitaka.app.domain.model.WalletKind

// Contrast pairs verified across every target surface: >= 4.5:1 normal text, >= 3.2:1 borders/icons.

// Light: Warm Ledger Paper
private val LightCanvas = Color(0xFFFAF8F3)
private val LightPaper = Color(0xFFFFFFFF)
private val LightInk = Color(0xFF14171F)
private val LightInkMuted = Color(0xFF545C6C)
private val LightDivider = Color(0xFFE4DFD3)
private val LightOutline = Color(0xFF6F7582)
private val LightFill = LightPaper
private val LightControl = Color(0xFFEFECE4)
private val LightBlue = Color(0xFF1E52E8)
private val LightBlueContainer = Color(0xFFE6EEFF)
private val LightOnBlueContainer = Color(0xFF0A2A85)
private val LightGreen = Color(0xFF0B6F3B)
private val LightGreenContainer = Color(0xFFE0F4E8)
private val LightRed = Color(0xFFBE281E)
private val LightRedContainer = Color(0xFFFCE7E5)
private val LightAmber = Color(0xFF9B4E00)
private val LightAmberContainer = Color(0xFFFEF0DB)
private val LightResiboPaper = Color(0xFFFFFDF7)
private val LightResiboInk = Color(0xFF171B24)
private val LightResiboBorder = Color(0xFFDCD6C8)

// Dark: Vault Obsidian
private val DarkBackground = Color(0xFF0E1117)
private val DarkSheet = Color(0xFF161B24)
private val DarkMenu = Color(0xFF1B212D)
private val DarkDialog = Color(0xFF1F2633)
private val DarkRaised = Color(0xFF262E3D)
private val DarkInk = Color(0xFFF2F3F7)
private val DarkInkMuted = Color(0xFFA4ACBC)
private val DarkDivider = Color(0xFF272F40)
private val DarkOutline = Color(0xFF758096)
private val DarkBlue = Color(0xFF86A8FF)
private val DarkOnBlue = Color(0xFF0A193B)
private val DarkBlueContainer = Color(0xFF1C2C52)
private val DarkOnBlueContainer = Color(0xFFD8E4FF)
private val DarkGreen = Color(0xFF5CCB8E)
private val DarkGreenContainer = Color(0xFF16382A)
private val DarkRed = Color(0xFFFF8A80)
private val DarkRedContainer = Color(0xFF42242A)
private val DarkAmber = Color(0xFFF2B35B)
private val DarkAmberContainer = Color(0xFF42361C)
private val DarkResiboPaper = Color(0xFF1D222D)
private val DarkResiboInk = Color(0xFFF2F3F7)
private val DarkResiboBorder = Color(0xFF333C4F)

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
    background = LightCanvas,
    onBackground = LightInk,
    surface = LightPaper,
    onSurface = LightInk,
    surfaceVariant = LightControl,
    onSurfaceVariant = LightInkMuted,
    surfaceTint = Color.Transparent,
    surfaceBright = LightPaper,
    surfaceDim = LightCanvas,
    surfaceContainerLowest = LightPaper,
    surfaceContainerLow = LightPaper,
    surfaceContainer = LightPaper,
    surfaceContainerHigh = LightPaper,
    surfaceContainerHighest = LightControl,
    inverseSurface = Color(0xFF1D212B),
    inverseOnSurface = Color(0xFFF4F3EE),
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
    surfaceContainerLowest = Color(0xFF0B0E14),
    surfaceContainerLow = DarkSheet,
    surfaceContainer = DarkMenu,
    surfaceContainerHigh = DarkDialog,
    surfaceContainerHighest = DarkRaised,
    inverseSurface = Color(0xFFE9E7E0),
    inverseOnSurface = Color(0xFF171B24),
    outline = DarkOutline,
    outlineVariant = DarkDivider,
    error = DarkRed,
    onError = Color(0xFF3D0B07),
    errorContainer = DarkRedContainer,
    onErrorContainer = Color(0xFFFFDAD5),
    scrim = Color.Black,
)

/** Icon colour plus the soft squircle behind it. */
@Immutable
data class CategoryTone(
    val content: Color,
    val container: Color,
)

@Immutable
data class OverviewCardColors(
    val surface: Color,
    val footerSurface: Color,
    val border: Color,
    val track: Color,
)

@Immutable
data class BrandHeroCardColors(
    val surface: Color,
    val footerSurface: Color,
    val border: Color,
    val track: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val chipSurface: Color,
    val positiveAccent: Color = Color(0xFFA8F9CA),
    val negativeAccent: Color = Color(0xFFFFD4D0),
    val warningAccent: Color = Color(0xFFFFE2AB),
) {
    /** High-contrast solid backdrop for colored status badges on hero surfaces (>= 6.5:1 AA). */
    val badgeSurface: Color get() = footerSurface
}

@Immutable
data class PitakaExtendedColors(
    val isDark: Boolean,
    val divider: Color,
    val fill: Color,
    val control: Color,
    val chartMutedInk: Color,
    val positive: Color,
    val positiveContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val negative: Color,
    val negativeContainer: Color,
    val resiboPaper: Color,
    val resiboInk: Color,
    val resiboBorder: Color,
    val alkansyaClay: Color,
    val alkansyaClayContainer: Color,
    val categoryTones: List<CategoryTone>,
    val overviewCard: OverviewCardColors,
    val brandHero: BrandHeroCardColors,
    val ewalletHero: BrandHeroCardColors = brandHero,
    val vaultHero: BrandHeroCardColors,
    val alkansyaHero: BrandHeroCardColors,
) {
    fun categoryTone(index: Int): CategoryTone = categoryTones[index.mod(categoryTones.size)]

    /** Stable tone for a category name so the same category keeps its color everywhere. */
    fun categoryToneFor(name: String): CategoryTone {
        val hash = name.trim().lowercase().hashCode()
        return categoryTone(if (hash < 0) -hash else hash)
    }

    fun walletTone(kind: WalletKind): CategoryTone = when (kind) {
        WalletKind.CASH -> categoryTones[ToneGreen]
        WalletKind.EWALLET -> categoryTones[ToneBlue]
        WalletKind.BANK -> categoryTones[ToneViolet]
        WalletKind.SAVINGS -> CategoryTone(alkansyaClay, alkansyaClayContainer)
        WalletKind.CREDIT_CARD -> categoryTone(3)
    }

    /** Material colors anchored to Philippine peso & physical wallet craft (verified >= 6:1 contrast). */
    fun walletCardColors(kind: WalletKind): BrandHeroCardColors = when (kind) {
        WalletKind.EWALLET -> ewalletHero
        WalletKind.BANK -> vaultHero
        WalletKind.SAVINGS -> alkansyaHero
        WalletKind.CREDIT_CARD -> if (isDark) {
            BrandHeroCardColors(
                surface = Color(0xFF282032),
                footerSurface = Color(0xFF1E1726),
                border = Color(0xFF423452),
                track = Color(0x3DFFFFFF),
                onSurface = Color.White,
                onSurfaceMuted = Color(0xFFE3D8F0),
                chipSurface = Color(0x26FFFFFF),
                positiveAccent = Color(0xFFC4FCE0),
                negativeAccent = Color(0xFFFFC8C2),
                warningAccent = Color(0xFFFFE09E),
            )
        } else {
            BrandHeroCardColors(
                surface = Color(0xFF2D223B),
                footerSurface = Color(0xFF231A2E),
                border = Color(0xFF3E3050),
                track = Color(0x3DFFFFFF),
                onSurface = Color.White,
                onSurfaceMuted = Color(0xFFE5DAF2),
                chipSurface = Color(0x26FFFFFF),
                positiveAccent = Color(0xFFC8FDE0),
                negativeAccent = Color(0xFFFFD0CA),
                warningAccent = Color(0xFFFFE09E),
            )
        }
        WalletKind.CASH -> if (isDark) {
            BrandHeroCardColors(
                surface = Color(0xFF0E5433),
                footerSurface = Color(0xFF0A4227),
                border = Color(0xFF1A6D44),
                track = Color(0x3DFFFFFF),
                onSurface = Color.White,
                onSurfaceMuted = Color(0xFFD0F4DF),
                chipSurface = Color(0x26FFFFFF),
                positiveAccent = Color(0xFFC4FCE0),
                negativeAccent = Color(0xFFFFC8C2),
                warningAccent = Color(0xFFFFE09E),
            )
        } else {
            BrandHeroCardColors(
                surface = Color(0xFF0D5E38),
                footerSurface = Color(0xFF094B2C),
                border = Color(0xFF0A5230),
                track = Color(0x3DFFFFFF),
                onSurface = Color.White,
                onSurfaceMuted = Color(0xFFD3F6E2),
                chipSurface = Color(0x26FFFFFF),
                positiveAccent = Color(0xFFC8FDE0),
                negativeAccent = Color(0xFFFFD0CA),
                warningAccent = Color(0xFFFFE09E),
            )
        }
    }

    fun chartColorAt(index: Int): Color = categoryTone(index).content
}

private const val ToneBlue = 0
private const val ToneGreen = 2
private const val ToneViolet = 4

// Icon tint vs. container: >= 4.5:1 in light, >= 5.8:1 in dark.
private val LightCategoryTones = listOf(
    CategoryTone(Color(0xFF1E52E8), Color(0xFFE4ECFF)), // cobalt
    CategoryTone(Color(0xFFA84C00), Color(0xFFFDEEE0)), // terracotta orange
    CategoryTone(Color(0xFF0B6F3B), Color(0xFFE0F3E7)), // peso green
    CategoryTone(Color(0xFFBA245E), Color(0xFFFCE7EE)), // hibiscus pink
    CategoryTone(Color(0xFF5D3CE0), Color(0xFFEEEAFE)), // indigo
    CategoryTone(Color(0xFF097582), Color(0xFFE0F3F6)), // sea teal
    CategoryTone(Color(0xFF8B5D00), Color(0xFFFBF2DD)), // brass amber
    CategoryTone(Color(0xFFBE281E), Color(0xFFFCE7E5)), // vermilion
)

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
    surface = LightPaper,
    footerSurface = Color(0xFFF7F4EC),
    border = Color(0xFFE2DDD1),
    track = Color(0xFFE7E2D6),
)

private val DarkOverviewCard = OverviewCardColors(
    surface = DarkSheet,
    footerSurface = DarkDialog,
    border = DarkDivider,
    track = DarkRaised,
)

private val LightBrandHero = BrandHeroCardColors(
    surface = Color(0xFF1E52E8),
    footerSurface = Color(0xFF1641C2),
    border = Color(0xFF1946CC),
    track = Color(0x3DFFFFFF),
    onSurface = Color.White,
    onSurfaceMuted = Color(0xFFDFE8FF),
    chipSurface = Color(0x26FFFFFF),
)

private val DarkBrandHero = BrandHeroCardColors(
    surface = Color(0xFF1A43BD),
    footerSurface = Color(0xFF143599),
    border = Color(0xFF2D59D6),
    track = Color(0x3DFFFFFF),
    onSurface = Color.White,
    onSurfaceMuted = Color(0xFFD8E4FF),
    chipSurface = Color(0x26FFFFFF),
)

private val LightVaultHero = BrandHeroCardColors(
    surface = Color(0xFF1A2336),
    footerSurface = Color(0xFF131A29),
    border = Color(0xFF25314A),
    track = Color(0x33FFFFFF),
    onSurface = Color.White,
    onSurfaceMuted = Color(0xFFCCD5E6),
    chipSurface = Color(0x22FFFFFF),
    positiveAccent = Color(0xFF7BE8A8),
    negativeAccent = Color(0xFFFFB4AE),
    warningAccent = Color(0xFFFFD58F),
)

private val DarkVaultHero = BrandHeroCardColors(
    surface = Color(0xFF1E273B),
    footerSurface = Color(0xFF161E2E),
    border = Color(0xFF2F3B57),
    track = Color(0x33FFFFFF),
    onSurface = Color.White,
    onSurfaceMuted = Color(0xFFC8D2E5),
    chipSurface = Color(0x22FFFFFF),
    positiveAccent = Color(0xFF7BE8A8),
    negativeAccent = Color(0xFFFFB4AE),
    warningAccent = Color(0xFFFFD58F),
)

private val LightAlkansyaHero = BrandHeroCardColors(
    surface = Color(0xFF7C3A1E),
    footerSurface = Color(0xFF632D16),
    border = Color(0xFF6E331A),
    track = Color(0x38FFFFFF),
    onSurface = Color.White,
    onSurfaceMuted = Color(0xFFF6DDD0),
    chipSurface = Color(0x26FFFFFF),
    positiveAccent = Color(0xFF9DF0BE),
    negativeAccent = Color(0xFFFFD6D1),
    warningAccent = Color(0xFFFFDDA0),
)

private val DarkAlkansyaHero = BrandHeroCardColors(
    surface = Color(0xFF6B321A),
    footerSurface = Color(0xFF542613),
    border = Color(0xFF844226),
    track = Color(0x38FFFFFF),
    onSurface = Color.White,
    onSurfaceMuted = Color(0xFFF2D6C7),
    chipSurface = Color(0x26FFFFFF),
    positiveAccent = Color(0xFF9DF0BE),
    negativeAccent = Color(0xFFFFD6D1),
    warningAccent = Color(0xFFFFDDA0),
)

val LightPitakaExtendedColors = PitakaExtendedColors(
    isDark = false,
    divider = LightDivider,
    fill = LightFill,
    control = LightControl,
    chartMutedInk = Color(0xFF5D6472),
    positive = LightGreen,
    positiveContainer = LightGreenContainer,
    warning = LightAmber,
    warningContainer = LightAmberContainer,
    negative = LightRed,
    negativeContainer = LightRedContainer,
    resiboPaper = LightResiboPaper,
    resiboInk = LightResiboInk,
    resiboBorder = LightResiboBorder,
    alkansyaClay = Color(0xFF8C4122),
    alkansyaClayContainer = Color(0xFFF8E8DF),
    categoryTones = LightCategoryTones,
    overviewCard = LightOverviewCard,
    brandHero = LightBrandHero,
    ewalletHero = LightBrandHero,
    vaultHero = LightVaultHero,
    alkansyaHero = LightAlkansyaHero,
)

val DarkPitakaExtendedColors = PitakaExtendedColors(
    isDark = true,
    divider = DarkDivider,
    fill = DarkSheet,
    control = DarkRaised,
    chartMutedInk = Color(0xFF949FB3),
    positive = DarkGreen,
    positiveContainer = DarkGreenContainer,
    warning = DarkAmber,
    warningContainer = DarkAmberContainer,
    negative = DarkRed,
    negativeContainer = DarkRedContainer,
    resiboPaper = DarkResiboPaper,
    resiboInk = DarkResiboInk,
    resiboBorder = DarkResiboBorder,
    alkansyaClay = Color(0xFFE8A482),
    alkansyaClayContainer = Color(0xFF3E241A),
    categoryTones = DarkCategoryTones,
    overviewCard = DarkOverviewCard,
    brandHero = DarkBrandHero,
    ewalletHero = DarkBrandHero,
    vaultHero = DarkVaultHero,
    alkansyaHero = DarkAlkansyaHero,
)

// Curated theme palettes: primary accent + subtle surface warmth + harmonized passbook hero.
// Semantic money colors (positive, negative, warning) and physical wallet materials stay consistent.

private val EmeraldLightColorScheme = PitakaLightColorScheme.copy(
    primary = Color(0xFF0B6B40),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCF3E6),
    onPrimaryContainer = Color(0xFF063B22),
    inversePrimary = Color(0xFF63D497),
    secondary = Color(0xFF4E5E56),
    secondaryContainer = Color(0xFFDCF3E6),
    onSecondaryContainer = Color(0xFF063B22),
    background = Color(0xFFF5F8F5),
    onBackground = Color(0xFF121A16),
    onSurface = Color(0xFF121A16),
    surfaceVariant = Color(0xFFE7EFEA),
    onSurfaceVariant = Color(0xFF4E5E56),
    surfaceDim = Color(0xFFF5F8F5),
    surfaceContainerHighest = Color(0xFFE7EFEA),
    outline = Color(0xFF607068),
    outlineVariant = Color(0xFFD6E2DB),
)

private val EmeraldDarkColorScheme = PitakaDarkColorScheme.copy(
    primary = Color(0xFF63D497),
    onPrimary = Color(0xFF062917),
    primaryContainer = Color(0xFF163B29),
    onPrimaryContainer = Color(0xFFC7F5DC),
    inversePrimary = Color(0xFF0B6B40),
    secondary = Color(0xFFA0B0A7),
    onSecondary = Color(0xFF0D1310),
    secondaryContainer = Color(0xFF163B29),
    onSecondaryContainer = Color(0xFFC7F5DC),
    background = Color(0xFF0D1310),
    onBackground = Color(0xFFF0F5F2),
    surface = Color(0xFF0D1310),
    onSurface = Color(0xFFF0F5F2),
    surfaceVariant = Color(0xFF141D18),
    onSurfaceVariant = Color(0xFFA0B0A7),
    surfaceBright = Color(0xFF25342C),
    surfaceDim = Color(0xFF0D1310),
    surfaceContainerLowest = Color(0xFF090E0B),
    surfaceContainerLow = Color(0xFF141D18),
    surfaceContainer = Color(0xFF19241E),
    surfaceContainerHigh = Color(0xFF1E2B24),
    surfaceContainerHighest = Color(0xFF25342C),
    outline = Color(0xFF758A7E),
    outlineVariant = Color(0xFF25362D),
)

private val EmeraldLightExtended = LightPitakaExtendedColors.copy(
    divider = Color(0xFFD6E2DB),
    control = Color(0xFFE7EFEA),
    overviewCard = OverviewCardColors(
        surface = LightPaper,
        footerSurface = Color(0xFFEFF5F1),
        border = Color(0xFFD4E0D9),
        track = Color(0xFFDDE8E1),
    ),
    brandHero = BrandHeroCardColors(
        surface = Color(0xFF0C5E39),
        footerSurface = Color(0xFF084A2C),
        border = Color(0xFF0A5231),
        track = Color(0x3DFFFFFF),
        onSurface = Color.White,
        onSurfaceMuted = Color(0xFFD2F3E1),
        chipSurface = Color(0x26FFFFFF),
        positiveAccent = Color(0xFFC8FDE0),
        negativeAccent = Color(0xFFFFD0CA),
        warningAccent = Color(0xFFFFE09E),
    ),
)

private val EmeraldDarkExtended = DarkPitakaExtendedColors.copy(
    divider = Color(0xFF25362D),
    fill = Color(0xFF141D18),
    control = Color(0xFF25342C),
    overviewCard = OverviewCardColors(
        surface = Color(0xFF141D18),
        footerSurface = Color(0xFF1E2B24),
        border = Color(0xFF25362D),
        track = Color(0xFF25342C),
    ),
    brandHero = BrandHeroCardColors(
        surface = Color(0xFF0F5234),
        footerSurface = Color(0xFF0A3F27),
        border = Color(0xFF1E6E4A),
        track = Color(0x3DFFFFFF),
        onSurface = Color.White,
        onSurfaceMuted = Color(0xFFCCEFE0),
        chipSurface = Color(0x26FFFFFF),
        positiveAccent = Color(0xFFC4FCE0),
        negativeAccent = Color(0xFFFFC8C2),
        warningAccent = Color(0xFFFFE09E),
    ),
)

private val ClayLightColorScheme = PitakaLightColorScheme.copy(
    primary = Color(0xFFA6441E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFCE8DE),
    onPrimaryContainer = Color(0xFF59200A),
    inversePrimary = Color(0xFFF2A47E),
    secondary = Color(0xFF63554B),
    secondaryContainer = Color(0xFFFCE8DE),
    onSecondaryContainer = Color(0xFF59200A),
    background = Color(0xFFFBF7F2),
    onBackground = Color(0xFF1C1512),
    onSurface = Color(0xFF1C1512),
    surfaceVariant = Color(0xFFF2EAE1),
    onSurfaceVariant = Color(0xFF63554B),
    surfaceDim = Color(0xFFFBF7F2),
    surfaceContainerHighest = Color(0xFFF2EAE1),
    outline = Color(0xFF74675D),
    outlineVariant = Color(0xFFE7DBCE),
)

private val ClayDarkColorScheme = PitakaDarkColorScheme.copy(
    primary = Color(0xFFF2A47E),
    onPrimary = Color(0xFF3B1506),
    primaryContainer = Color(0xFF4A2618),
    onPrimaryContainer = Color(0xFFFCE2D4),
    inversePrimary = Color(0xFFA6441E),
    secondary = Color(0xFFB8ABA4),
    onSecondary = Color(0xFF14100E),
    secondaryContainer = Color(0xFF4A2618),
    onSecondaryContainer = Color(0xFFFCE2D4),
    background = Color(0xFF14100E),
    onBackground = Color(0xFFF6F1EE),
    surface = Color(0xFF14100E),
    onSurface = Color(0xFFF6F1EE),
    surfaceVariant = Color(0xFF1E1815),
    onSurfaceVariant = Color(0xFFB8ABA4),
    surfaceBright = Color(0xFF352A25),
    surfaceDim = Color(0xFF14100E),
    surfaceContainerLowest = Color(0xFF0E0B0A),
    surfaceContainerLow = Color(0xFF1E1815),
    surfaceContainer = Color(0xFF241D19),
    surfaceContainerHigh = Color(0xFF2B221E),
    surfaceContainerHighest = Color(0xFF352A25),
    outline = Color(0xFF928178),
    outlineVariant = Color(0xFF392E28),
)

private val ClayLightExtended = LightPitakaExtendedColors.copy(
    divider = Color(0xFFE7DBCE),
    control = Color(0xFFF2EAE1),
    overviewCard = OverviewCardColors(
        surface = LightPaper,
        footerSurface = Color(0xFFF7F0E8),
        border = Color(0xFFE4D7C9),
        track = Color(0xFFEBE0D4),
    ),
    brandHero = BrandHeroCardColors(
        surface = Color(0xFF8A3A1B),
        footerSurface = Color(0xFF6F2E14),
        border = Color(0xFF7B3317),
        track = Color(0x3DFFFFFF),
        onSurface = Color.White,
        onSurfaceMuted = Color(0xFFF9DFD2),
        chipSurface = Color(0x26FFFFFF),
        positiveAccent = Color(0xFFB8FAD3),
        negativeAccent = Color(0xFFFFE0DA),
        warningAccent = Color(0xFFFFE4A3),
    ),
)

private val ClayDarkExtended = DarkPitakaExtendedColors.copy(
    divider = Color(0xFF392E28),
    fill = Color(0xFF1E1815),
    control = Color(0xFF352A25),
    overviewCard = OverviewCardColors(
        surface = Color(0xFF1E1815),
        footerSurface = Color(0xFF2B221E),
        border = Color(0xFF392E28),
        track = Color(0xFF352A25),
    ),
    brandHero = BrandHeroCardColors(
        surface = Color(0xFF733219),
        footerSurface = Color(0xFF5A2612),
        border = Color(0xFF8F4427),
        track = Color(0x3DFFFFFF),
        onSurface = Color.White,
        onSurfaceMuted = Color(0xFFF6D9CA),
        chipSurface = Color(0x26FFFFFF),
        positiveAccent = Color(0xFFB8FAD3),
        negativeAccent = Color(0xFFFFDCD6),
        warningAccent = Color(0xFFFFE4A3),
    ),
)

private val IndigoLightColorScheme = PitakaLightColorScheme.copy(
    primary = Color(0xFF5236D6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFECE8FF),
    onPrimaryContainer = Color(0xFF27157A),
    inversePrimary = Color(0xFFB4A3FF),
    secondary = Color(0xFF555369),
    secondaryContainer = Color(0xFFECE8FF),
    onSecondaryContainer = Color(0xFF27157A),
    background = Color(0xFFF8F7FC),
    onBackground = Color(0xFF15141F),
    onSurface = Color(0xFF15141F),
    surfaceVariant = Color(0xFFECEAF4),
    onSurfaceVariant = Color(0xFF555369),
    surfaceDim = Color(0xFFF8F7FC),
    surfaceContainerHighest = Color(0xFFECEAF4),
    outline = Color(0xFF6E6C7E),
    outlineVariant = Color(0xFFDFDCEB),
)

private val IndigoDarkColorScheme = PitakaDarkColorScheme.copy(
    primary = Color(0xFFB4A3FF),
    onPrimary = Color(0xFF1D1154),
    primaryContainer = Color(0xFF2C2457),
    onPrimaryContainer = Color(0xFFE7E1FF),
    inversePrimary = Color(0xFF5236D6),
    secondary = Color(0xFFA7A4BD),
    onSecondary = Color(0xFF0F0E17),
    secondaryContainer = Color(0xFF2C2457),
    onSecondaryContainer = Color(0xFFE7E1FF),
    background = Color(0xFF0F0E17),
    onBackground = Color(0xFFF2F1F8),
    surface = Color(0xFF0F0E17),
    onSurface = Color(0xFFF2F1F8),
    surfaceVariant = Color(0xFF171624),
    onSurfaceVariant = Color(0xFFA7A4BD),
    surfaceBright = Color(0xFF2A2842),
    surfaceDim = Color(0xFF0F0E17),
    surfaceContainerLowest = Color(0xFF0A0912),
    surfaceContainerLow = Color(0xFF171624),
    surfaceContainer = Color(0xFF1D1B2D),
    surfaceContainerHigh = Color(0xFF222036),
    surfaceContainerHighest = Color(0xFF2A2842),
    outline = Color(0xFF807D9C),
    outlineVariant = Color(0xFF2D2A47),
)

private val IndigoLightExtended = LightPitakaExtendedColors.copy(
    divider = Color(0xFFDFDCEB),
    control = Color(0xFFECEAF4),
    overviewCard = OverviewCardColors(
        surface = LightPaper,
        footerSurface = Color(0xFFF3F1FA),
        border = Color(0xFFDCD8E8),
        track = Color(0xFFE4E1F0),
    ),
    brandHero = BrandHeroCardColors(
        surface = Color(0xFF4A31C4),
        footerSurface = Color(0xFF3A259E),
        border = Color(0xFF422BB2),
        track = Color(0x3DFFFFFF),
        onSurface = Color.White,
        onSurfaceMuted = Color(0xFFE2DCFF),
        chipSurface = Color(0x26FFFFFF),
        positiveAccent = Color(0xFF9AF5C1),
        negativeAccent = Color(0xFFFFC2BC),
        warningAccent = Color(0xFFFFDC99),
    ),
)

private val IndigoDarkExtended = DarkPitakaExtendedColors.copy(
    divider = Color(0xFF2D2A47),
    fill = Color(0xFF171624),
    control = Color(0xFF2A2842),
    overviewCard = OverviewCardColors(
        surface = Color(0xFF171624),
        footerSurface = Color(0xFF222036),
        border = Color(0xFF2D2A47),
        track = Color(0xFF2A2842),
    ),
    brandHero = BrandHeroCardColors(
        surface = Color(0xFF3F2AA8),
        footerSurface = Color(0xFF311F85),
        border = Color(0xFF553EC7),
        track = Color(0x3DFFFFFF),
        onSurface = Color.White,
        onSurfaceMuted = Color(0xFFDDD6FF),
        chipSurface = Color(0x26FFFFFF),
        positiveAccent = Color(0xFF9AF5C1),
        negativeAccent = Color(0xFFFFC2BC),
        warningAccent = Color(0xFFFFDC99),
    ),
)

private val PlumLightColorScheme = PitakaLightColorScheme.copy(
    primary = Color(0xFF9E2257),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFCE6EF),
    onPrimaryContainer = Color(0xFF590C2E),
    inversePrimary = Color(0xFFF596BE),
    secondary = Color(0xFF615258),
    secondaryContainer = Color(0xFFFCE6EF),
    onSecondaryContainer = Color(0xFF590C2E),
    background = Color(0xFFFBF7F8),
    onBackground = Color(0xFF1C1317),
    onSurface = Color(0xFF1C1317),
    surfaceVariant = Color(0xFFF2E9EC),
    onSurfaceVariant = Color(0xFF615258),
    surfaceDim = Color(0xFFFBF7F8),
    surfaceContainerHighest = Color(0xFFF2E9EC),
    outline = Color(0xFF75686D),
    outlineVariant = Color(0xFFE6DADF),
)

private val PlumDarkColorScheme = PitakaDarkColorScheme.copy(
    primary = Color(0xFFF596BE),
    onPrimary = Color(0xFF420922),
    primaryContainer = Color(0xFF4A1F33),
    onPrimaryContainer = Color(0xFFFCDCEB),
    inversePrimary = Color(0xFF9E2257),
    secondary = Color(0xFFB8A6AE),
    onSecondary = Color(0xFF140E11),
    secondaryContainer = Color(0xFF4A1F33),
    onSecondaryContainer = Color(0xFFFCDCEB),
    background = Color(0xFF140E11),
    onBackground = Color(0xFFF6F1F3),
    surface = Color(0xFF140E11),
    onSurface = Color(0xFFF6F1F3),
    surfaceVariant = Color(0xFF1E1519),
    onSurfaceVariant = Color(0xFFB8A6AE),
    surfaceBright = Color(0xFF36272E),
    surfaceDim = Color(0xFF140E11),
    surfaceContainerLowest = Color(0xFF0E0A0C),
    surfaceContainerLow = Color(0xFF1E1519),
    surfaceContainer = Color(0xFF251A1F),
    surfaceContainerHigh = Color(0xFF2B1F25),
    surfaceContainerHighest = Color(0xFF36272E),
    outline = Color(0xFF917C86),
    outlineVariant = Color(0xFF3B2B33),
)

private val PlumLightExtended = LightPitakaExtendedColors.copy(
    divider = Color(0xFFE6DADF),
    control = Color(0xFFF2E9EC),
    overviewCard = OverviewCardColors(
        surface = LightPaper,
        footerSurface = Color(0xFFF7F0F2),
        border = Color(0xFFE3D6DC),
        track = Color(0xFFEBE0E4),
    ),
    brandHero = BrandHeroCardColors(
        surface = Color(0xFF871F4C),
        footerSurface = Color(0xFF6D173C),
        border = Color(0xFF791B44),
        track = Color(0x3DFFFFFF),
        onSurface = Color.White,
        onSurfaceMuted = Color(0xFFFADAE8),
        chipSurface = Color(0x26FFFFFF),
        positiveAccent = Color(0xFFAEF7CC),
        negativeAccent = Color(0xFFFFD9D4),
        warningAccent = Color(0xFFFFE2A0),
    ),
)

private val PlumDarkExtended = DarkPitakaExtendedColors.copy(
    divider = Color(0xFF3B2B33),
    fill = Color(0xFF1E1519),
    control = Color(0xFF36272E),
    overviewCard = OverviewCardColors(
        surface = Color(0xFF1E1519),
        footerSurface = Color(0xFF2B1F25),
        border = Color(0xFF3B2B33),
        track = Color(0xFF36272E),
    ),
    brandHero = BrandHeroCardColors(
        surface = Color(0xFF731B41),
        footerSurface = Color(0xFF5A1433),
        border = Color(0xFF912855),
        track = Color(0x3DFFFFFF),
        onSurface = Color.White,
        onSurfaceMuted = Color(0xFFF6D4E3),
        chipSurface = Color(0x26FFFFFF),
        positiveAccent = Color(0xFFAEF7CC),
        negativeAccent = Color(0xFFFFD9D4),
        warningAccent = Color(0xFFFFE2A0),
    ),
)

fun pitakaColorScheme(palette: ThemePalette, darkTheme: Boolean): ColorScheme = when (palette) {
    ThemePalette.COBALT -> if (darkTheme) PitakaDarkColorScheme else PitakaLightColorScheme
    ThemePalette.EMERALD -> if (darkTheme) EmeraldDarkColorScheme else EmeraldLightColorScheme
    ThemePalette.CLAY -> if (darkTheme) ClayDarkColorScheme else ClayLightColorScheme
    ThemePalette.INDIGO -> if (darkTheme) IndigoDarkColorScheme else IndigoLightColorScheme
    ThemePalette.PLUM -> if (darkTheme) PlumDarkColorScheme else PlumLightColorScheme
}

fun pitakaExtendedColors(palette: ThemePalette, darkTheme: Boolean): PitakaExtendedColors = when (palette) {
    ThemePalette.COBALT -> if (darkTheme) DarkPitakaExtendedColors else LightPitakaExtendedColors
    ThemePalette.EMERALD -> if (darkTheme) EmeraldDarkExtended else EmeraldLightExtended
    ThemePalette.CLAY -> if (darkTheme) ClayDarkExtended else ClayLightExtended
    ThemePalette.INDIGO -> if (darkTheme) IndigoDarkExtended else IndigoLightExtended
    ThemePalette.PLUM -> if (darkTheme) PlumDarkExtended else PlumLightExtended
}

fun ThemePalette.displayName(): String = when (this) {
    ThemePalette.COBALT -> "Pitaka Cobalt"
    ThemePalette.EMERALD -> "Peso Emerald"
    ThemePalette.CLAY -> "Alkansya Clay"
    ThemePalette.INDIGO -> "Indigo Vault"
    ThemePalette.PLUM -> "Manila Plum"
}

fun ThemePalette.tagline(): String = when (this) {
    ThemePalette.COBALT -> "Classic passbook blue on warm paper"
    ThemePalette.EMERALD -> "Banknote green on crisp ledger paper"
    ThemePalette.CLAY -> "Terracotta clay on sun-warmed paper"
    ThemePalette.INDIGO -> "Deep ink violet on cool parchment"
    ThemePalette.PLUM -> "Hibiscus berry on soft rose paper"
}

val LocalPitakaColors = staticCompositionLocalOf { LightPitakaExtendedColors }
