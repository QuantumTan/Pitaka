package com.pitaka.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Subtle Resibo Light ("Paper Slip") + Kwaderno Utang hairline tokens (all text pairs >= 5.9:1)
private val LightCanvas = Color(0xFFF5F3EE)
private val LightSurface = Color(0xFFFFFFFF)
private val LightSurfaceSubtle = Color(0xFFECE9E1)
private val LightInkPrimary = Color(0xFF17191C)
private val LightInkSecondary = Color(0xFF525860)
private val LightHairlineRule = Color(0xFFDDD8CE)
private val LightKwadernoRule = Color(0xFFD5DEE9)
private val LightPesoGreen = Color(0xFF14532D)
private val LightPesoGreenContainer = Color(0xFFD8EFE0)
private val LightOverdueCrimson = Color(0xFFB42318)
private val LightOverdueContainer = Color(0xFFFEE4E2)
private val LightDueSoonAmber = Color(0xFF8A4B00)

// Subtle Resibo Dark ("Night Ledger") + Kwaderno Utang hairline tokens (all text pairs >= 6.1:1)
private val DarkCanvas = Color(0xFF111315)
private val DarkSurface = Color(0xFF1B1E22)
private val DarkSurfaceElevated = Color(0xFF22262C)
private val DarkInkPrimary = Color(0xFFF2F4F7)
private val DarkInkSecondary = Color(0xFF9BA3AE)
private val DarkHairlineRule = Color(0xFF2D3239)
private val DarkKwadernoRule = Color(0xFF253244)
private val DarkPesoMint = Color(0xFF34D399)
private val DarkOnPesoMint = Color(0xFF052E16)
private val DarkPesoMintContainer = Color(0xFF0E3A2A)
private val DarkOverdueCoral = Color(0xFFF87171)
private val DarkOverdueContainer = Color(0xFF45191A)
private val DarkDueSoonAmber = Color(0xFFFBBF24)

val PitakaLightColorScheme = lightColorScheme(
    primary = LightPesoGreen,
    onPrimary = Color.White,
    primaryContainer = LightPesoGreenContainer,
    onPrimaryContainer = LightInkPrimary,
    secondary = LightInkSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceSubtle,
    onSecondaryContainer = LightInkPrimary,
    background = LightCanvas,
    onBackground = LightInkPrimary,
    surface = LightSurface,
    onSurface = LightInkPrimary,
    surfaceVariant = LightSurfaceSubtle,
    onSurfaceVariant = LightInkSecondary,
    outline = LightHairlineRule,
    outlineVariant = LightHairlineRule,
    error = LightOverdueCrimson,
    onError = Color.White,
    errorContainer = LightOverdueContainer,
    onErrorContainer = LightOverdueCrimson,
)

val PitakaDarkColorScheme = darkColorScheme(
    primary = DarkPesoMint,
    onPrimary = DarkOnPesoMint,
    primaryContainer = DarkPesoMintContainer,
    onPrimaryContainer = DarkInkPrimary,
    secondary = DarkInkSecondary,
    onSecondary = DarkCanvas,
    secondaryContainer = DarkSurfaceElevated,
    onSecondaryContainer = DarkInkPrimary,
    background = DarkCanvas,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkHairlineRule,
    outlineVariant = DarkHairlineRule,
    error = DarkOverdueCoral,
    onError = Color(0xFF3B0909),
    errorContainer = DarkOverdueContainer,
    onErrorContainer = DarkOverdueCoral,
)

@Immutable
data class PitakaExtendedColors(
    val hairlineRule: Color,
    val kwadernoRule: Color,
    val savingsAccent: Color,
    val overdueAlert: Color,
    val dueSoonWarning: Color,
    val neutralTransfer: Color,
)

val LightPitakaExtendedColors = PitakaExtendedColors(
    hairlineRule = LightHairlineRule,
    kwadernoRule = LightKwadernoRule,
    savingsAccent = LightPesoGreen,
    overdueAlert = LightOverdueCrimson,
    dueSoonWarning = LightDueSoonAmber,
    neutralTransfer = LightInkSecondary,
)

val DarkPitakaExtendedColors = PitakaExtendedColors(
    hairlineRule = DarkHairlineRule,
    kwadernoRule = DarkKwadernoRule,
    savingsAccent = DarkPesoMint,
    overdueAlert = DarkOverdueCoral,
    dueSoonWarning = DarkDueSoonAmber,
    neutralTransfer = DarkInkSecondary,
)

val LocalPitakaColors = staticCompositionLocalOf { LightPitakaExtendedColors }
