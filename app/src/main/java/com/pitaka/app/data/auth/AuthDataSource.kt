package com.pitaka.app.data.auth

import com.pitaka.app.domain.model.AuthUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface AuthDataSource {
    val currentUser: StateFlow<AuthUser?>
    val isAvailable: Boolean

    suspend fun signInWithEmail(email: String, password: String): Result<AuthUser>

    suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String? = null,
    ): Result<AuthUser>

    suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUser>

    suspend fun sendPasswordResetEmail(email: String): Result<Unit>

    suspend fun signOut(): Result<Unit>
}

class NoOpAuthDataSource(
    override val isAvailable: Boolean = false,
) : AuthDataSource {
    private val _currentUser = MutableStateFlow<AuthUser?>(null)
    override val currentUser: StateFlow<AuthUser?> = _currentUser.asStateFlow()

    override suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> =
        Result.failure(IllegalStateException(UNAVAILABLE_MESSAGE))

    override suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String?,
    ): Result<AuthUser> = Result.failure(IllegalStateException(UNAVAILABLE_MESSAGE))

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUser> =
        Result.failure(IllegalStateException(UNAVAILABLE_MESSAGE))

    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> =
        Result.failure(IllegalStateException(UNAVAILABLE_MESSAGE))

    override suspend fun signOut(): Result<Unit> {
        _currentUser.value = null
        return Result.success(Unit)
    }

    companion object {
        const val UNAVAILABLE_MESSAGE =
            "Account sign-in is not configured in this build. You can continue offline."
    }
}
