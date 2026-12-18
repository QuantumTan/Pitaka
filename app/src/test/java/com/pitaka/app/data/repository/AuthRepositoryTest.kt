package com.pitaka.app.data.repository

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.auth.AuthDataSource
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.AuthUser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AuthRepositoryTest {

    private lateinit var context: Context
    private lateinit var settingsRepository: SettingsRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        settingsRepository = SettingsRepository(PitakaPreferences(context))
    }

    @Test
    fun signUp_marksOnboardingCompleteAndSeedsBlankLocalProfile() = runTest {
        val fakeSource = FakeAuthDataSource()
        val repo = AuthRepository(
            dataSource = fakeSource,
            settingsRepository = settingsRepository,
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
        )

        assertFalse(settingsRepository.onboardingCompleted.value)
        assertEquals(AuthSessionState.SignedOut, repo.sessionState.value)

        val result = repo.signUpWithEmail(
            email = "  ana@pitaka.ph ",
            password = "password123",
            displayName = "  Ana Santos  ",
        )

        assertTrue(result.isSuccess)
        assertTrue(settingsRepository.onboardingCompleted.value)
        assertEquals("Ana Santos", settingsRepository.profileDisplayName.value)
        val session = repo.sessionState.value as AuthSessionState.SignedIn
        assertEquals("ana@pitaka.ph", session.user.email)
    }

    @Test
    fun signIn_preservesExistingLocalProfileName() = runTest {
        settingsRepository.setProfile(displayName = "Custom Name", tagline = "My tagline", avatarToneIndex = 3)
        val fakeSource = FakeAuthDataSource(
            signInUser = AuthUser(uid = "u1", email = "user@pitaka.ph", displayName = "Remote Name"),
        )
        val repo = AuthRepository(
            dataSource = fakeSource,
            settingsRepository = settingsRepository,
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
        )

        val result = repo.signInWithEmail("user@pitaka.ph", "password123")
        assertTrue(result.isSuccess)
        assertEquals("Custom Name", settingsRepository.profileDisplayName.value)
        assertEquals("My tagline", settingsRepository.profileTagline.value)
        assertEquals(3, settingsRepository.profileAvatarToneIndex.value)
    }

    @Test
    fun signOut_switchesToSignedOutWhileKeepingOnboardingComplete() = runTest {
        val fakeSource = FakeAuthDataSource(
            initialUser = AuthUser(uid = "u1", email = "user@pitaka.ph", displayName = "Juan"),
        )
        settingsRepository.markOnboardingCompleted()
        val repo = AuthRepository(
            dataSource = fakeSource,
            settingsRepository = settingsRepository,
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
        )

        assertTrue(repo.sessionState.value is AuthSessionState.SignedIn)
        val result = repo.signOut()

        assertTrue(result.isSuccess)
        assertEquals(AuthSessionState.SignedOut, repo.sessionState.value)
        assertTrue(settingsRepository.onboardingCompleted.value)
    }

    @Test
    fun signInWithGoogle_marksOnboardingCompleteAndSeedsLocalProfile() = runTest {
        val fakeSource = FakeAuthDataSource(
            signInUser = AuthUser(uid = "g-1", email = "clara@gmail.com", displayName = "Clara Reyes"),
        )
        val repo = AuthRepository(
            dataSource = fakeSource,
            settingsRepository = settingsRepository,
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
        )

        val result = repo.signInWithGoogleIdToken("fake-id-token")
        assertTrue(result.isSuccess)
        assertTrue(settingsRepository.onboardingCompleted.value)
        assertEquals("Clara Reyes", settingsRepository.profileDisplayName.value)
        val session = repo.sessionState.value as AuthSessionState.SignedIn
        assertEquals("clara@gmail.com", session.user.email)
    }

    @Test
    fun signInFailure_doesNotCompleteOnboarding() = runTest {
        val fakeSource = FakeAuthDataSource(shouldFail = true)
        val repo = AuthRepository(
            dataSource = fakeSource,
            settingsRepository = settingsRepository,
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
        )

        val result = repo.signInWithEmail("user@pitaka.ph", "wrongpass")
        assertTrue(result.isFailure)
        assertFalse(settingsRepository.onboardingCompleted.value)
        assertEquals(AuthSessionState.SignedOut, repo.sessionState.value)
    }

    private class FakeAuthDataSource(
        initialUser: AuthUser? = null,
        private val signInUser: AuthUser? = null,
        private val shouldFail: Boolean = false,
    ) : AuthDataSource {
        override val isAvailable: Boolean = true
        private val _currentUser = MutableStateFlow(initialUser)
        override val currentUser: StateFlow<AuthUser?> = _currentUser.asStateFlow()

        override suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> {
            if (shouldFail) return Result.failure(IllegalStateException("Incorrect email or password."))
            val user = signInUser ?: AuthUser(uid = "uid-1", email = email, displayName = null)
            _currentUser.value = user
            return Result.success(user)
        }

        override suspend fun signUpWithEmail(
            email: String,
            password: String,
            displayName: String?,
        ): Result<AuthUser> {
            if (shouldFail) return Result.failure(IllegalStateException("Email already in use."))
            val user = AuthUser(uid = "uid-new", email = email, displayName = displayName)
            _currentUser.value = user
            return Result.success(user)
        }

        override suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUser> {
            if (shouldFail) return Result.failure(IllegalStateException("Google sign-in failed."))
            val user = signInUser ?: AuthUser(uid = "uid-google", email = "google@pitaka.ph", displayName = "Google User")
            _currentUser.value = user
            return Result.success(user)
        }

        override suspend fun sendPasswordResetEmail(email: String): Result<Unit> =
            if (shouldFail) Result.failure(IllegalStateException("Reset failed")) else Result.success(Unit)

        override suspend fun signOut(): Result<Unit> {
            _currentUser.value = null
            return Result.success(Unit)
        }
    }
}
