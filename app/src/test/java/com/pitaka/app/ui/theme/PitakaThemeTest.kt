package com.pitaka.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.pitaka.app.domain.model.ThemePalette
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.ui.components.DAILY_SCRUB_GUIDE_ALPHA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
                    ext.fill,
                    "$modeTag onSurfaceVariant/fill",
                )
                assertContrastAtLeast(
                    4.5,
                    scheme.onSurfaceVariant,
                    ext.control,
                    "$modeTag onSurfaceVariant/control",
                )
                assertContrastAtLeast(
                    4.5,
                    scheme.onSurfaceVariant,
                    scheme.surfaceContainerHigh,
                    "$modeTag onSurfaceVariant/dialog",
                )
                assertContrastAtLeast(3.0, scheme.outline, scheme.background, "$modeTag outline/background")
                assertContrastAtLeast(3.0, scheme.outline, scheme.surfaceContainerHigh, "$modeTag outline/dialog")

                // Chart muted ink stays >= 4.5:1 on canvas, card, control, and footer surfaces.
                assertContrastAtLeast(4.5, ext.chartMutedInk, scheme.background, "$modeTag chartMutedInk/background")
                assertContrastAtLeast(4.5, ext.chartMutedInk, ext.fill, "$modeTag chartMutedInk/fill")
                assertContrastAtLeast(4.5, ext.chartMutedInk, ext.control, "$modeTag chartMutedInk/control")
                assertContrastAtLeast(
                    4.5,
                    ext.chartMutedInk,
                    ext.overviewCard.footerSurface,
                    "$modeTag chartMutedInk/overviewCard.footerSurface",
                )

                // Semantic peso colors and Alkansya clay remain legible against every palette's tinted surfaces.
                assertContrastAtLeast(4.5, ext.positive, scheme.background, "$modeTag positive/background")
                assertContrastAtLeast(4.5, ext.negative, scheme.background, "$modeTag negative/background")
                assertContrastAtLeast(4.5, ext.warning, scheme.background, "$modeTag warning/background")
                assertContrastAtLeast(4.5, ext.positive, scheme.surfaceContainerHigh, "$modeTag positive/dialog")
                assertContrastAtLeast(4.5, ext.negative, scheme.surfaceContainerHigh, "$modeTag negative/dialog")
                assertContrastAtLeast(4.5, ext.warning, scheme.surfaceContainerHigh, "$modeTag warning/dialog")
                assertContrastAtLeast(4.5, ext.negative, ext.negativeContainer, "$modeTag negative/negativeContainer")
                assertContrastAtLeast(4.5, ext.alkansyaClay, scheme.background, "$modeTag alkansyaClay/background")
                assertContrastAtLeast(4.5, ext.alkansyaClay, ext.fill, "$modeTag alkansyaClay/fill")
                assertContrastAtLeast(
                    4.5,
                    ext.alkansyaClay,
                    ext.alkansyaClayContainer,
                    "$modeTag alkansyaClay/alkansyaClayContainer",
                )
                assertContrastAtLeast(4.5, ext.resiboInk, ext.resiboPaper, "$modeTag resiboInk/resiboPaper")

                ext.categoryTones.forEachIndexed { idx, tone ->
                    assertContrastAtLeast(4.5, tone.content, tone.container, "$modeTag categoryTone[$idx]")
                }

                // Hero cards and their solid badgeSurface backdrops meet WCAG AA for text and status accents.
                listOf(
                    "brandHero" to ext.brandHero,
                    "vaultHero" to ext.vaultHero,
                    "alkansyaHero" to ext.alkansyaHero,
                    "cashHero" to ext.walletCardColors(WalletKind.CASH),
                ).forEach { (heroName, hero) ->
                    assertContrastAtLeast(4.5, hero.onSurface, hero.surface, "$modeTag $heroName onSurface/surface")
                    assertContrastAtLeast(4.5, hero.onSurfaceMuted, hero.surface, "$modeTag $heroName muted/surface")
                    assertContrastAtLeast(4.5, hero.positiveAccent, hero.surface, "$modeTag $heroName positive/surface")
                    assertContrastAtLeast(4.5, hero.negativeAccent, hero.surface, "$modeTag $heroName negative/surface")
                    assertContrastAtLeast(4.5, hero.warningAccent, hero.surface, "$modeTag $heroName warning/surface")
                    assertContrastAtLeast(4.5, hero.onSurface, hero.badgeSurface, "$modeTag $heroName onSurface/badgeSurface")
                    assertContrastAtLeast(
                        4.5,
                        hero.onSurfaceMuted,
                        hero.badgeSurface,
                        "$modeTag $heroName muted/badgeSurface",
                    )
                    assertContrastAtLeast(
                        4.5,
                        hero.positiveAccent,
                        hero.badgeSurface,
                        "$modeTag $heroName positive/badgeSurface",
                    )
                    assertContrastAtLeast(
                        4.5,
                        hero.negativeAccent,
                        hero.badgeSurface,
                        "$modeTag $heroName negative/badgeSurface",
                    )
                    assertContrastAtLeast(
                        4.5,
                        hero.warningAccent,
                        hero.badgeSurface,
                        "$modeTag $heroName warning/badgeSurface",
                    )
                }
            }
        }
    }

    @Test
    fun allPalettes_outlineMeetsNonTextContrastOnSheetAndChartSurfaces() {
        ThemePalette.entries.forEach { palette ->
            listOf(false, true).forEach { dark ->
                val scheme = pitakaColorScheme(palette, darkTheme = dark)
                val ext = pitakaExtendedColors(palette, darkTheme = dark)
                val modeTag = "$palette/${if (dark) "dark" else "light"}"

                assertContrastAtLeast(3.0, scheme.outline, scheme.surfaceContainer, "$modeTag outline/surfaceContainer")
                assertContrastAtLeast(3.0, scheme.outline, scheme.surfaceContainerLow, "$modeTag outline/surfaceContainerLow")
                assertContrastAtLeast(3.0, scheme.outline, ext.fill, "$modeTag outline/fill")
            }
        }
    }

    @Test
    fun allPalettes_dailyScrubGuideLineMeetsNonTextContrast() {
        ThemePalette.entries.forEach { palette ->
            listOf(false, true).forEach { dark ->
                val scheme = pitakaColorScheme(palette, darkTheme = dark)
                val ext = pitakaExtendedColors(palette, darkTheme = dark)
                val modeTag = "$palette/${if (dark) "dark" else "light"}"

                val overBackground = scheme.primary.copy(alpha = DAILY_SCRUB_GUIDE_ALPHA).compositeOver(scheme.background)
                val overFill = scheme.primary.copy(alpha = DAILY_SCRUB_GUIDE_ALPHA).compositeOver(ext.fill)
                assertContrastAtLeast(3.0, overBackground, scheme.background, "$modeTag dailyGuide/background")
                assertContrastAtLeast(3.0, overFill, ext.fill, "$modeTag dailyGuide/fill")
            }
        }
    }

    @Test
    fun chartMutedInk_meetsContrastTargetsOnControlAndFooterSurfaces() {
        assertEquals(Color(0xFF5D6472), LightPitakaExtendedColors.chartMutedInk)
        assertEquals(Color(0xFF949FB3), DarkPitakaExtendedColors.chartMutedInk)

        assertContrastAtLeast(
            4.8,
            LightPitakaExtendedColors.chartMutedInk,
            LightPitakaExtendedColors.control,
            "Light chartMutedInk/control",
        )
        assertContrastAtLeast(
            4.8,
            LightPitakaExtendedColors.chartMutedInk,
            LightPitakaExtendedColors.overviewCard.footerSurface,
            "Light chartMutedInk/footerSurface",
        )
        assertContrastAtLeast(
            5.1,
            DarkPitakaExtendedColors.chartMutedInk,
            DarkPitakaExtendedColors.control,
            "Dark chartMutedInk/control",
        )
    }

    @Test
    fun allPalettes_haveCleanDisplayNamesAndTaglinesWithoutMiddleDots() {
        ThemePalette.entries.forEach { palette ->
            val name = palette.displayName()
            val tagline = palette.tagline()
            assertTrue("Expected non-blank displayName for $palette", name.isNotBlank())
            assertTrue("Expected non-blank tagline for $palette", tagline.isNotBlank())
            assertFalse("Unexpected middle dot in $palette tagline: $tagline", tagline.contains('·'))
            assertFalse("Unexpected em dash in $palette tagline: $tagline", tagline.contains('—'))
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
