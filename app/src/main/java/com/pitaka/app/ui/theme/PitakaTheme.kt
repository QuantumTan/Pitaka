package com.pitaka.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

val PitakaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),   // chips, keypad keys, fields
    medium = RoundedCornerShape(14.dp),  // buttons, tiles
    large = RoundedCornerShape(20.dp),   // dialogs
    extraLarge = RoundedCornerShape(28.dp), // bottom sheets
)

@Composable
fun PitakaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) PitakaDarkColorScheme else PitakaLightColorScheme
    val extendedColors = if (darkTheme) DarkPitakaExtendedColors else LightPitakaExtendedColors

    CompositionLocalProvider(LocalPitakaColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PitakaTypography,
            shapes = PitakaShapes,
            content = content,
        )
    }
}

object PitakaThemeDefaults {
    val colors: PitakaExtendedColors
        @Composable get() = LocalPitakaColors.current
}
