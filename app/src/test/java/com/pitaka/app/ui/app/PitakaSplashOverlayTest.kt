package com.pitaka.app.ui.app

import android.app.Application
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pitaka.app.ui.components.PitakaLogoMark
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun splashOverlay_displaysWordmarkAndFinishesAfterSingleBeat() {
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

        composeRule.mainClock.advanceTimeBy(280L)
        composeRule.onNodeWithTag("pitaka_splash_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("pitaka_splash_wordmark", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText("Every peso, made clear").fetchSemanticsNodes().isEmpty(),
        )
        assertEquals(0, finishCount)

        composeRule.mainClock.advanceTimeBy(600L)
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

        composeRule.mainClock.advanceTimeBy(280L)
        composeRule.onNodeWithTag("pitaka_splash_overlay").assertIsDisplayed()
        composeRule.onNodeWithText("Pitaka").assertIsDisplayed()

        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        assertEquals(1, finishCount)
    }

    @Test
    fun splashOverlay_exposesAccessibleClickToSkip() {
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

        composeRule.mainClock.advanceTimeBy(100L)
        val overlay = composeRule.onNodeWithTag("pitaka_splash_overlay")
        val clickAction = overlay.fetchSemanticsNode().config[SemanticsActions.OnClick]
        assertEquals("Skip launch screen", clickAction.label)

        overlay.performClick()
        assertEquals(1, finishCount)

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
