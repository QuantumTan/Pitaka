package com.pitaka.app.ui.onboarding

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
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
    fun walksThroughThreeWelcomeSlidesToAccountAndContinuesOffline() {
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

        // Slide 1: Resibo
        composeRule.onNodeWithText("Log every peso in seconds").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()

        // Slide 2: Kwaderno
        composeRule.onNodeWithText("Keep bills and utang clear").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()

        // Slide 3: Alkansya
        composeRule.onNodeWithText("Grow your Alkansya with purpose").assertIsDisplayed()
        composeRule.onNodeWithText("Get started").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Account stage
        composeRule.onNodeWithText("Sign in to Pitaka").assertIsDisplayed()

        // Back from Account stage returns to Welcome slides (does not exit)
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.onNodeWithText("Grow your Alkansya with purpose").assertIsDisplayed()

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

        composeRule.onNodeWithText("Log every peso in seconds").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_continue_offline").performScrollTo().assertIsDisplayed()
    }
}
