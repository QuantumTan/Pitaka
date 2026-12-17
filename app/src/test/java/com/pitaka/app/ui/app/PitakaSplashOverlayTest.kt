package com.pitaka.app.ui.app

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.pitaka.app.ui.components.PitakaLogoMark
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class PitakaSplashOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun splashOverlay_completesImmediatelyUnderReducedMotion() {
        var finishCount = 0

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PitakaSplashOverlay(
                    onFinished = { finishCount++ },
                    reducedMotion = true,
                )
            }
        }

        composeRule.waitForIdle()
        assertEquals(1, finishCount)
    }

    @Test
    fun splashOverlay_displaysWordmarkAndFinishesAfterAnimation() {
        var finishCount = 0
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PitakaSplashOverlay(
                    onFinished = { finishCount++ },
                    reducedMotion = false,
                )
            }
        }

        // Advance into the hold window after the coin catch, wordmark wave, and tagline have settled.
        composeRule.mainClock.advanceTimeBy(950L)
        composeRule.onNodeWithTag("pitaka_splash_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("pitaka_splash_wordmark").assertIsDisplayed()
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
        composeRule.onNodeWithText("Every peso, made clear").assertIsDisplayed()
        assertEquals(0, finishCount)

        // Advance past the radial iris reveal to confirm completion.
        composeRule.mainClock.advanceTimeBy(900L)
        composeRule.waitForIdle()
        assertEquals(1, finishCount)
    }

    @Test
    fun splashOverlay_rendersCleanlyInDarkTheme() {
        var finishCount = 0
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                PitakaSplashOverlay(
                    onFinished = { finishCount++ },
                    reducedMotion = false,
                )
            }
        }

        composeRule.mainClock.advanceTimeBy(950L)
        composeRule.onNodeWithTag("pitaka_splash_overlay").assertIsDisplayed()
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
        composeRule.onNodeWithText("Every peso, made clear").assertIsDisplayed()

        composeRule.mainClock.advanceTimeBy(900L)
        composeRule.waitForIdle()
        assertEquals(1, finishCount)
    }

    @Test
    fun logoMark_rendersWithContentDescription() {
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                PitakaLogoMark(contentDescription = "Pitaka logo")
            }
        }

        composeRule.onNodeWithContentDescription("Pitaka logo").assertIsDisplayed()
    }
}
