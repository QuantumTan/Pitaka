package com.pitaka.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.pitaka.app.domain.model.ThemePalette
import com.pitaka.app.domain.model.WalletKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class PitakaThemeTest {

    @Test
    fun cobaltPalette_matchesDefaultSchemesExactly() {
        assertEquals(PitakaLightColorScheme, pitakaColorScheme(ThemePalette.COBALT, darkTheme = false))
        assertEquals(PitakaDarkColorScheme, pitakaColorScheme(ThemePalette.COBALT, darkTheme = true))
        assertEquals(LightPitakaExtendedColors, pitakaExtendedColors(ThemePalette.COBALT, darkTheme = false))
        assertEquals(DarkPitakaExtendedColors, pitakaExtendedColors(ThemePalette.COBALT, darkTheme = true))
    }

    @Test
    fun physicalWalletMaterials_stayDistinctFromBrandThemePalettes() {
        listOf(false, true).forEach { dark ->
            val cobaltEwallet = pitakaExtendedColors(ThemePalette.COBALT, dark).walletCardColors(WalletKind.EWALLET)
            ThemePalette.entries.forEach { palette ->
                val ext = pitakaExtendedColors(palette, dark)
                assertEquals(
                    "E-wallet physical material should stay cobalt under $palette (dark=$dark)",
                    cobaltEwallet,
                    ext.walletCardColors(WalletKind.EWALLET),
                )
            }
            assertNotEquals(
                pitakaExtendedColors(ThemePalette.EMERALD, dark).brandHero.surface,
                pitakaExtendedColors(ThemePalette.EMERALD, dark).walletCardColors(WalletKind.EWALLET).surface,
            )
            assertNotEquals(
                pitakaExtendedColors(ThemePalette.CLAY, dark).brandHero.surface,
                pitakaExtendedColors(ThemePalette.CLAY, dark).walletCardColors(WalletKind.EWALLET).surface,
            )
        }
    }

    @Test
    fun allPalettes_meetWcagAaContrastInLightAndDarkModes() {
        ThemePalette.entries.forEach { palette ->
            listOf(false, true).forEach { dark ->
                val scheme = pitakaColorScheme(palette, darkTheme = dark)
                val ext = pitakaExtendedColors(palette, darkTheme = dark)
                val modeTag = "$palette/${if (dark) "dark" else "light"}"

                assertContrastAtLeast(4.5, scheme.primary, scheme.onPrimary, "$modeTag primary/onPrimary")
                assertContrastAtLeast(4.5, scheme.primary, scheme.background, "$modeTag primary/background")
                assertContrastAtLeast(4.5, scheme.primary, scheme.surfaceContainerHigh, "$modeTag primary/dialog")
                assertContrastAtLeast(
                    4.5,
                    scheme.onPrimaryContainer,
                    scheme.primaryContainer,
                    "$modeTag onPrimaryContainer/primaryContainer",
                )
                assertContrastAtLeast(4.5, scheme.onSurface, scheme.background, "$modeTag onSurface/background")
                assertContrastAtLeast(4.5, scheme.onSurface, scheme.surfaceContainerHigh, "$modeTag onSurface/dialog")
                assertContrastAtLeast(
                    4.5,
                    scheme.onSurfaceVariant,
                    scheme.background,
                    "$modeTag onSurfaceVariant/background",
                )
                assertContrastAtLeast(
                    4.5,
                    scheme.onSurfaceVariant,
                    scheme.surfaceContainerHigh,
                    "$modeTag onSurfaceVariant/dialog",
                )
                assertContrastAtLeast(3.0, scheme.outline, scheme.background, "$modeTag outline/background")
                assertContrastAtLeast(3.0, scheme.outline, scheme.surfaceContainerHigh, "$modeTag outline/dialog")

                // Semantic peso colors remain legible against every palette's tinted surfaces.
                assertContrastAtLeast(4.5, ext.positive, scheme.background, "$modeTag positive/background")
                assertContrastAtLeast(4.5, ext.negative, scheme.background, "$modeTag negative/background")
                assertContrastAtLeast(4.5, ext.warning, scheme.background, "$modeTag warning/background")
                assertContrastAtLeast(4.5, ext.positive, scheme.surfaceContainerHigh, "$modeTag positive/dialog")
                assertContrastAtLeast(4.5, ext.negative, scheme.surfaceContainerHigh, "$modeTag negative/dialog")
                assertContrastAtLeast(4.5, ext.warning, scheme.surfaceContainerHigh, "$modeTag warning/dialog")

                // Brand hero card text and highlights remain legible.
                val hero = ext.brandHero
                assertContrastAtLeast(4.5, hero.onSurface, hero.surface, "$modeTag hero onSurface/surface")
                assertContrastAtLeast(4.5, hero.onSurfaceMuted, hero.surface, "$modeTag hero muted/surface")
                assertContrastAtLeast(4.5, hero.positiveAccent, hero.surface, "$modeTag hero positive/surface")
                assertContrastAtLeast(4.5, hero.negativeAccent, hero.surface, "$modeTag hero negative/surface")
                assertContrastAtLeast(4.5, hero.warningAccent, hero.surface, "$modeTag hero warning/surface")
            }
        }
    }

    private fun assertContrastAtLeast(minimum: Double, a: Color, b: Color, label: String) {
        val ratio = contrastRatio(a, b)
        assertTrue("Expected $label contrast >= $minimum:1, got ${"%.2f".format(ratio)}:1", ratio >= minimum)
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double =
            if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }
}
