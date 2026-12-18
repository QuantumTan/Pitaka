package com.pitaka.app.data.repository

import com.pitaka.app.data.auth.AuthDataSource
import com.pitaka.app.domain.calculator.AuthInputValidator
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.AuthUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class AuthRepository(
    private val dataSource: AuthDataSource,
    private val settingsRepository: SettingsRepository,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    val isAvailable: Boolean
        get() = dataSource.isAvailable

    val sessionState: StateFlow<AuthSessionState> = dataSource.currentUser
        .map { user -> user.toSessionState() }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = dataSource.currentUser.value.toSessionState(),
        )

    suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> {
        val cleanEmail = AuthInputValidator.normalizeEmail(email)
        return dataSource.signInWithEmail(cleanEmail, password).onSuccess { user ->
            onAuthenticated(user = user, fallbackDisplayName = null)
        }
    }

    suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String? = null,
    ): Result<AuthUser> {
        val cleanEmail = AuthInputValidator.normalizeEmail(email)
        val cleanName = displayName?.let(AuthInputValidator::normalizeDisplayName)?.takeIf { it.isNotEmpty() }
        return dataSource.signUpWithEmail(cleanEmail, password, cleanName).onSuccess { user ->
            onAuthenticated(user = user, fallbackDisplayName = cleanName)
        }
    }

    suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUser> {
        return dataSource.signInWithGoogleIdToken(idToken).onSuccess { user ->
            onAuthenticated(user = user, fallbackDisplayName = null)
        }
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        val cleanEmail = AuthInputValidator.normalizeEmail(email)
        return dataSource.sendPasswordResetEmail(cleanEmail)
    }

    suspend fun signOut(): Result<Unit> = dataSource.signOut()

    private fun onAuthenticated(user: AuthUser, fallbackDisplayName: String?) {
        settingsRepository.markOnboardingCompleted()
        val existingLocalName = settingsRepository.profileDisplayName.value.trim()
        val candidateName = user.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: fallbackDisplayName?.trim()?.takeIf { it.isNotEmpty() }
        if (existingLocalName.isEmpty() && candidateName != null) {
            settingsRepository.setProfile(
                displayName = candidateName,
                tagline = settingsRepository.profileTagline.value,
                avatarToneIndex = settingsRepository.profileAvatarToneIndex.value,
            )
        }
    }

    private fun AuthUser?.toSessionState(): AuthSessionState =
        if (this != null) AuthSessionState.SignedIn(this) else AuthSessionState.SignedOut
}
