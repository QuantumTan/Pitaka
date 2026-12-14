package com.pitaka.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Subtle Resibo Light ("Paper Slip" over warm desk) + Kwaderno Utang hairline tokens (all text pairs >= 5.9:1)
private val LightDeskCanvas = Color(0xFFECE8DF)
private val LightReceiptSurface = Color(0xFFFFFFFF)
private val LightSurfaceSubtle = Color(0xFFE3DEC8).copy(alpha = 0.45f)
private val LightInkPrimary = Color(0xFF17191C)
private val LightInkSecondary = Color(0xFF525860)
private val LightHairlineRule = Color(0xFFD6D0C4)
private val LightDotLeader = Color(0xFFBDB6A8)
private val LightKwadernoRule = Color(0xFFD5DEE9)
private val LightPesoGreen = Color(0xFF14532D)
private val LightPesoGreenContainer = Color(0xFFD8EFE0)
private val LightOverdueCrimson = Color(0xFFB42318)
private val LightOverdueContainer = Color(0xFFFEE4E2)
private val LightDueSoonAmber = Color(0xFF8A4B00)

// Subtle Resibo Dark ("Night Ledger" slip over matte graphite desk) + Kwaderno hairline tokens (all text pairs >= 6.1:1)
private val DarkDeskCanvas = Color(0xFF0D1012)
private val DarkReceiptSurface = Color(0xFF181C21)
private val DarkSurfaceElevated = Color(0xFF21262D)
private val DarkInkPrimary = Color(0xFFF2F4F7)
private val DarkInkSecondary = Color(0xFF9BA3AE)
private val DarkHairlineRule = Color(0xFF2D333B)
private val DarkDotLeader = Color(0xFF454E59)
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
    secondaryContainer = Color(0xFFE4E0D6),
    onSecondaryContainer = LightInkPrimary,
    background = LightDeskCanvas,
    onBackground = LightInkPrimary,
    surface = LightReceiptSurface,
    onSurface = LightInkPrimary,
    surfaceVariant = Color(0xFFE6E2D8),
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
    onSecondary = DarkDeskCanvas,
    secondaryContainer = DarkSurfaceElevated,
    onSecondaryContainer = DarkInkPrimary,
    background = DarkDeskCanvas,
    onBackground = DarkInkPrimary,
    surface = DarkReceiptSurface,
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
    val dotLeader: Color,
    val kwadernoRule: Color,
    val savingsAccent: Color,
    val overdueAlert: Color,
    val dueSoonWarning: Color,
    val neutralTransfer: Color,
    val receiptBand: Color,
)

val LightPitakaExtendedColors = PitakaExtendedColors(
    hairlineRule = LightHairlineRule,
    dotLeader = LightDotLeader,
    kwadernoRule = LightKwadernoRule,
    savingsAccent = LightPesoGreen,
    overdueAlert = LightOverdueCrimson,
    dueSoonWarning = LightDueSoonAmber,
    neutralTransfer = LightInkSecondary,
    receiptBand = Color(0xFFF6F4EE),
)

val DarkPitakaExtendedColors = PitakaExtendedColors(
    hairlineRule = DarkHairlineRule,
    dotLeader = DarkDotLeader,
    kwadernoRule = DarkKwadernoRule,
    savingsAccent = DarkPesoMint,
    overdueAlert = DarkOverdueCoral,
    dueSoonWarning = DarkDueSoonAmber,
    neutralTransfer = DarkInkSecondary,
    receiptBand = Color(0xFF1F242B),
)

val LocalPitakaColors = staticCompositionLocalOf { LightPitakaExtendedColors }
