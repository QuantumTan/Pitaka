package com.pitaka.app.ui.auth

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.auth.AuthDataSource
import com.pitaka.app.data.auth.GoogleSignInOutcome
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.AuthRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.domain.model.AuthUser
import com.pitaka.app.ui.app.UiFeedbackBus
import com.pitaka.app.ui.theme.PitakaTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class AuthScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun signUpValidation_togglesModeAndShowsErrorsBeforeCallingAuth() {
        val fakeSource = FakeUiAuthDataSource()
        val viewModel = AuthViewModel(
            authRepository = AuthRepository(fakeSource, SettingsRepository(PitakaPreferences(context))),
            feedbackBus = UiFeedbackBus(),
        )
        var authenticated = false

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                AuthScreen(
                    viewModel = viewModel,
                    showContinueOffline = true,
                    onBack = {},
                    onAuthSuccess = { authenticated = true },
                    onContinueOffline = {},
                )
            }
        }

        // Switch to Sign up mode
        composeRule.onNodeWithText("Sign up").performClick()
        composeRule.onNodeWithTag("auth_name_field").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_confirm_password_field").assertIsDisplayed()

        // Submit empty form -> shows inline errors
        composeRule.onNodeWithTag("auth_submit_button").performScrollTo().performClick()
        composeRule.onNodeWithText("Enter your email address").assertIsDisplayed()
        composeRule.onNodeWithText("Enter your password").assertIsDisplayed()
        composeRule.onNodeWithText("Confirm your password").assertIsDisplayed()
        assertEquals(0, fakeSource.signUpCalls)

        // Fill valid details -> succeeds
        composeRule.onNodeWithTag("auth_name_field").performScrollTo().performTextInput("Juan")
        composeRule.onNodeWithTag("auth_email_field").performScrollTo().performTextInput("juan@pitaka.ph")
        composeRule.onNodeWithTag("auth_password_field").performScrollTo().performTextInput("secret123")
        composeRule.onNodeWithTag("auth_confirm_password_field").performScrollTo().performTextInput("secret123")
        composeRule.onNodeWithTag("auth_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(1, fakeSource.signUpCalls)
        assertTrue(authenticated)
    }

    @Test
    fun settingsMode_hidesContinueOfflineAndSupportsForgotPasswordDialog() {
        val fakeSource = FakeUiAuthDataSource()
        val viewModel = AuthViewModel(
            authRepository = AuthRepository(fakeSource, SettingsRepository(PitakaPreferences(context))),
            feedbackBus = UiFeedbackBus(),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                AuthScreen(
                    viewModel = viewModel,
                    showContinueOffline = false,
                    onBack = {},
                    onAuthSuccess = {},
                )
            }
        }

        composeRule.onNodeWithTag("auth_continue_offline").assertDoesNotExist()

        // Password toggle
        composeRule.onNodeWithContentDescription("Show password").performClick()
        composeRule.onNodeWithContentDescription("Hide password").assertIsDisplayed()

        // Forgot password dialog
        composeRule.onNodeWithTag("auth_forgot_password").performScrollTo().performClick()
        composeRule.onNodeWithText("Reset password").assertIsDisplayed()
        composeRule.onNodeWithTag("reset_email_field").performTextInput("reset@pitaka.ph")
        composeRule.onNodeWithText("Send link").performClick()
        composeRule.waitForIdle()

        assertEquals("reset@pitaka.ph", fakeSource.lastResetEmail)
        composeRule.onNodeWithText("Password reset link sent to reset@pitaka.ph.").assertIsDisplayed()
    }

    @Test
    fun googleSignInButton_authenticatesWithIdTokenAndCompletes() {
        val fakeSource = FakeUiAuthDataSource()
        val viewModel = AuthViewModel(
            authRepository = AuthRepository(fakeSource, SettingsRepository(PitakaPreferences(context))),
            feedbackBus = UiFeedbackBus(),
        )
        var authenticated = false

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                AuthScreen(
                    viewModel = viewModel,
                    showContinueOffline = true,
                    onBack = {},
                    onAuthSuccess = { authenticated = true },
                    googleIdTokenProvider = { GoogleSignInOutcome.Success("google-test-token") },
                )
            }
        }

        val submitBounds = composeRule.onNodeWithTag("auth_submit_button").getUnclippedBoundsInRoot()
        val googleBounds = composeRule.onNodeWithTag("auth_google_button").getUnclippedBoundsInRoot()
        assertTrue(
            "Continue with Google must appear below the primary email submit button",
            googleBounds.top >= submitBounds.bottom,
        )

        composeRule.onNodeWithTag("auth_google_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals("google-test-token", fakeSource.lastGoogleToken)
        assertTrue(authenticated)
    }

    private class FakeUiAuthDataSource : AuthDataSource {
        override val isAvailable: Boolean = true
        private val _currentUser = MutableStateFlow<AuthUser?>(null)
        override val currentUser: StateFlow<AuthUser?> = _currentUser.asStateFlow()

        var signUpCalls = 0
        var lastResetEmail: String? = null
        var lastGoogleToken: String? = null

        override suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> {
            val user = AuthUser(uid = "uid-1", email = email)
            _currentUser.value = user
            return Result.success(user)
        }

        override suspend fun signUpWithEmail(
            email: String,
            password: String,
            displayName: String?,
        ): Result<AuthUser> {
            signUpCalls++
            val user = AuthUser(uid = "uid-2", email = email, displayName = displayName)
            _currentUser.value = user
            return Result.success(user)
        }

        override suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUser> {
            lastGoogleToken = idToken
            val user = AuthUser(uid = "uid-google", email = "google@pitaka.ph", displayName = "Google User")
            _currentUser.value = user
            return Result.success(user)
        }

        override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
            lastResetEmail = email
            return Result.success(Unit)
        }

        override suspend fun signOut(): Result<Unit> {
            _currentUser.value = null
            return Result.success(Unit)
        }
    }
}
