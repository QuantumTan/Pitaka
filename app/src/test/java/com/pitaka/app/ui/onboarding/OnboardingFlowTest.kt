package com.pitaka.app.ui.onboarding

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.auth.NoOpAuthDataSource
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.AuthRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.ui.app.UiFeedbackBus
import com.pitaka.app.ui.auth.AuthViewModel
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class OnboardingFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun walksThroughInteractiveSlidesToAccountWithGoogleAndContinuesOffline() {
        val viewModel = AuthViewModel(
            authRepository = AuthRepository(NoOpAuthDataSource(isAvailable = true), SettingsRepository(PitakaPreferences(context))),
            feedbackBus = UiFeedbackBus(),
        )
        var continuedOffline = false

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                OnboardingFlow(
                    authViewModel = viewModel,
                    onContinueOffline = { continuedOffline = true },
                    onAuthenticated = {},
                )
            }
        }

        // Slide 1: Interactive Wallet Deck + Resibo
        composeRule.onNodeWithText("Every peso, one glance.").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_stage_resibo").performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()

        // Slide 2: Interactive Kwaderno + BAYAD stamp
        composeRule.onNodeWithText("Bills & utang, settled.").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_stage_kwaderno").performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()

        // Slide 3: Interactive Alkansya coin drop
        composeRule.onNodeWithText("Fill your Alkansya.").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_stage_alkansya").performClick()
        composeRule.onNodeWithText("Get started").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Account stage displays Google Sign-In and Email Sign-In
        composeRule.onNodeWithText("Continue with Google").assertIsDisplayed()
        composeRule.onNodeWithText("Sign in to Pitaka").assertIsDisplayed()

        // Back from Account stage returns to Welcome slides (does not exit)
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Fill your Alkansya.").assertIsDisplayed()

        // Skip jumps to Account stage, then Continue without an account finishes onboarding
        composeRule.onNodeWithTag("onboarding_skip_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_continue_offline").performScrollTo().performClick()
        assertTrue(continuedOffline)
    }

    @Test
    fun onboardingRendersCleanlyAt200PercentFontScaleInDarkMode() {
        val viewModel = AuthViewModel(
            authRepository = AuthRepository(NoOpAuthDataSource(isAvailable = true), SettingsRepository(PitakaPreferences(context))),
            feedbackBus = UiFeedbackBus(),
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2.0f)) {
                PitakaTheme(darkTheme = true) {
                    OnboardingFlow(
                        authViewModel = viewModel,
                        onContinueOffline = {},
                        onAuthenticated = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Every peso, one glance.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_google_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("auth_continue_offline").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun onboardingWelcome_at200PercentFontScaleOn360dp_fitsHeaderAndStagesAndExposesTalkBack() {
        val viewModel = AuthViewModel(
            authRepository = AuthRepository(NoOpAuthDataSource(isAvailable = true), SettingsRepository(PitakaPreferences(context))),
            feedbackBus = UiFeedbackBus(),
        )
        val densityValue = 2f

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = densityValue, fontScale = 2.0f)) {
                PitakaTheme(darkTheme = true) {
                    Box(modifier = Modifier.width(360.dp).fillMaxHeight()) {
                        OnboardingFlow(
                            authViewModel = viewModel,
                            onContinueOffline = {},
                            onAuthenticated = {},
                        )
                    }
                }
            }
        }

        // Skip button stays completely inside the 360dp viewport (720px at 2x density)
        val skipBounds = composeRule.onNodeWithTag("onboarding_skip_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected Skip button right (${skipBounds.right}) <= 720f and width (${skipBounds.width}) >= 96f",
            skipBounds.right <= 360f * densityValue + 2f && skipBounds.width >= 48f * densityValue,
        )

        // Resibo stage fits inside the 250dp largeFont container (500px) and has TalkBack contentDescription
        val resiboNode = composeRule.onNodeWithTag("onboarding_stage_resibo").fetchSemanticsNode()
        assertTrue(
            "Expected resibo stage height (${resiboNode.boundsInRoot.height}) <= 500f",
            resiboNode.boundsInRoot.height <= 250f * densityValue + 1f,
        )
        val resiboDesc = resiboNode.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }
        assertTrue(
            "Expected non-empty contentDescription on WalletDeckResiboStage, got $resiboDesc",
            !resiboDesc.isNullOrEmpty() && resiboDesc.any { it.isNotBlank() },
        )

        // Advance to slide 3 (Alkansya) and verify stage height + liveRegion on fill badge
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()

        val alkansyaNode = composeRule.onNodeWithTag("onboarding_stage_alkansya").fetchSemanticsNode()
        assertTrue(
            "Expected alkansya stage height (${alkansyaNode.boundsInRoot.height}) <= 500f",
            alkansyaNode.boundsInRoot.height <= 250f * densityValue + 1f,
        )
        composeRule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite) and
                hasAnyAncestor(hasTestTag("onboarding_stage_alkansya")),
            useUnmergedTree = true,
        ).assertExists()
        composeRule.onNode(
            hasContentDescription("Step 3 of 3") and
                SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite),
            useUnmergedTree = true,
        ).assertExists()
    }

    @Test
    fun welcomePageIndicators_exposesPoliteLiveRegionOnPageChange() {
        val viewModel = AuthViewModel(
            authRepository = AuthRepository(NoOpAuthDataSource(isAvailable = true), SettingsRepository(PitakaPreferences(context))),
            feedbackBus = UiFeedbackBus(),
        )
        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                OnboardingFlow(
                    authViewModel = viewModel,
                    onContinueOffline = {},
                    onAuthenticated = {},
                )
            }
        }

        composeRule.onNode(
            hasContentDescription("Step 1 of 3") and
                SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite),
        ).assertExists()

        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(
            hasContentDescription("Step 2 of 3") and
                SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite),
        ).assertExists()
    }
}
