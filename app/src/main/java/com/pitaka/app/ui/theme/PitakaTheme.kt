package com.pitaka.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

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
            content = content,
        )
    }
}

object PitakaThemeDefaults {
    val colors: PitakaExtendedColors
        @Composable get() = LocalPitakaColors.current
}
