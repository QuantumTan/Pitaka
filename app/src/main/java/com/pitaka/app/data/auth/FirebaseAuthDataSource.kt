package com.pitaka.app.data.auth

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.pitaka.app.domain.model.AuthUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

class FirebaseAuthDataSource(
    context: Context,
) : AuthDataSource {
    private val appContext = context.applicationContext

    private val firebaseAuth: FirebaseAuth? = runCatching {
        val hasApp = FirebaseApp.getApps(appContext).isNotEmpty() ||
            FirebaseApp.initializeApp(appContext) != null
        if (hasApp) FirebaseAuth.getInstance() else null
    }.getOrNull()

    override val isAvailable: Boolean
        get() = firebaseAuth != null

    private val _currentUser = MutableStateFlow(firebaseAuth?.currentUser?.toAuthUser())
    override val currentUser: StateFlow<AuthUser?> = _currentUser.asStateFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        _currentUser.value = auth.currentUser?.toAuthUser()
    }

    init {
        firebaseAuth?.addAuthStateListener(authStateListener)
    }

    override suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> {
        val auth = firebaseAuth
            ?: return Result.failure(IllegalStateException(NoOpAuthDataSource.UNAVAILABLE_MESSAGE))
        return try {
            val result = auth.signInWithEmailAndPassword(email, password).await()
            val user = result.user?.toAuthUser()
                ?: return Result.failure(IllegalStateException("Could not load your account. Please try again."))
            _currentUser.value = user
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(IllegalStateException(mapFirebaseAuthError(e), e))
        }
    }

    override suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String?,
    ): Result<AuthUser> {
        val auth = firebaseAuth
            ?: return Result.failure(IllegalStateException(NoOpAuthDataSource.UNAVAILABLE_MESSAGE))
        return try {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val firebaseUser = result.user
                ?: return Result.failure(IllegalStateException("Could not create your account. Please try again."))
            val cleanName = displayName?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanName != null) {
                runCatching {
                    val profileUpdates = UserProfileChangeRequest.Builder()
                        .setDisplayName(cleanName)
                        .build()
                    firebaseUser.updateProfile(profileUpdates).await()
                }
            }
            val user = firebaseUser.toAuthUser(fallbackDisplayName = cleanName)
            _currentUser.value = user
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(IllegalStateException(mapFirebaseAuthError(e), e))
        }
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUser> {
        val auth = firebaseAuth
            ?: return Result.failure(IllegalStateException(NoOpAuthDataSource.UNAVAILABLE_MESSAGE))
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            val user = result.user?.toAuthUser()
                ?: return Result.failure(IllegalStateException("Could not load your Google account. Please try again."))
            _currentUser.value = user
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(IllegalStateException(mapFirebaseAuthError(e), e))
        }
    }

    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        val auth = firebaseAuth
            ?: return Result.failure(IllegalStateException(NoOpAuthDataSource.UNAVAILABLE_MESSAGE))
        return try {
            auth.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(IllegalStateException(mapFirebaseAuthError(e), e))
        }
    }

    override suspend fun signOut(): Result<Unit> {
        val auth = firebaseAuth
        return runCatching {
            auth?.signOut()
            _currentUser.value = null
        }
    }

    private fun FirebaseUser.toAuthUser(fallbackDisplayName: String? = null): AuthUser = AuthUser(
        uid = uid,
        email = email.orEmpty(),
        displayName = displayName?.takeIf { it.isNotBlank() } ?: fallbackDisplayName,
    )

    internal companion object {
        fun mapFirebaseAuthError(error: Throwable): String {
            if (error is FirebaseNetworkException) {
                return "Check your internet connection and try again."
            }
            val code = (error as? FirebaseAuthException)?.errorCode
            return when (code) {
                "ERROR_INVALID_EMAIL" -> "Enter a valid email address."
                "ERROR_WRONG_PASSWORD",
                "ERROR_USER_NOT_FOUND",
                "ERROR_INVALID_CREDENTIAL" -> "Incorrect email or password."
                "ERROR_EMAIL_ALREADY_IN_USE" -> "An account with this email already exists. Try signing in instead."
                "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                    "An account already exists with this email using a different sign-in method."
                "ERROR_WEAK_PASSWORD" -> "Choose a stronger password (at least 6 characters)."
                "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please wait a moment and try again."
                "ERROR_USER_DISABLED" -> "This account has been disabled."
                "ERROR_OPERATION_NOT_ALLOWED" -> "Email sign-in is not enabled for this app yet."
                "ERROR_NETWORK_REQUEST_FAILED" -> "Check your internet connection and try again."
                else -> "Could not complete request. Please try again."
            }
        }
    }
}
