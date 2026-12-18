package com.pitaka.app.ui.auth

import com.pitaka.app.domain.model.AuthMode

data class AuthUiState(
    val mode: AuthMode = AuthMode.SIGN_IN,
    val displayName: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val formError: String? = null,
    val resetNotice: String? = null,
    val isSubmitting: Boolean = false,
    val isGoogleSubmitting: Boolean = false,
    val isSendingReset: Boolean = false,
    val isAuthAvailable: Boolean = true,
) {
    val isBusy: Boolean get() = isSubmitting || isGoogleSubmitting
}
