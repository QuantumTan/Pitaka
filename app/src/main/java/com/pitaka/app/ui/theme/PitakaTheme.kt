package com.pitaka.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.ThemePalette
import com.pitaka.app.ui.components.LocalReducedMotion
import com.pitaka.app.ui.components.observeReducedMotionSetting

val PitakaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),  // stamps, inline tags
    small = RoundedCornerShape(12.dp),      // chips, keypad keys, fields, sliding thumb
    medium = RoundedCornerShape(16.dp),     // buttons, search bars, tiles
    large = RoundedCornerShape(22.dp),      // hero physical objects, dialogs
    extraLarge = RoundedCornerShape(28.dp), // bottom sheets
)

@Composable
fun PitakaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: ThemePalette = ThemePalette.COBALT,
    content: @Composable () -> Unit,
) {
    val reducedMotion = observeReducedMotionSetting()
    val colorScheme = pitakaColorScheme(palette = palette, darkTheme = darkTheme)
    val extendedColors = pitakaExtendedColors(palette = palette, darkTheme = darkTheme)

    CompositionLocalProvider(
        LocalPitakaColors provides extendedColors,
        LocalReducedMotion provides reducedMotion,
    ) {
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
