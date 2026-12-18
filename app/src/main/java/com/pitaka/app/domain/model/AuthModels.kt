package com.pitaka.app.domain.model

data class AuthUser(
    val uid: String,
    val email: String,
    val displayName: String? = null,
)

sealed interface AuthSessionState {
    data object SignedOut : AuthSessionState
    data class SignedIn(val user: AuthUser) : AuthSessionState
}

enum class AuthMode {
    SIGN_IN,
    SIGN_UP,
}
