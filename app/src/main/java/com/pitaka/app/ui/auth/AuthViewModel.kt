package com.pitaka.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.repository.AuthRepository
import com.pitaka.app.domain.calculator.AuthInputValidator
import com.pitaka.app.domain.model.AuthMode
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val feedbackBus: UiFeedbackBus,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(isAuthAvailable = authRepository.isAvailable),
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun selectMode(mode: AuthMode) {
        _uiState.update { current ->
            if (current.mode == mode) {
                current
            } else {
                current.copy(
                    mode = mode,
                    passwordError = null,
                    confirmPasswordError = null,
                    formError = null,
                    resetNotice = null,
                )
            }
        }
    }

    fun onDisplayNameChanged(value: String) {
        _uiState.update {
            it.copy(
                displayName = value.take(AuthInputValidator.MAX_DISPLAY_NAME_LENGTH),
                formError = null,
            )
        }
    }

    fun onEmailChanged(value: String) {
        _uiState.update {
            it.copy(
                email = value,
                emailError = null,
                formError = null,
                resetNotice = null,
            )
        }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update {
            it.copy(
                password = value,
                passwordError = null,
                confirmPasswordError = null,
                formError = null,
            )
        }
    }

    fun onConfirmPasswordChanged(value: String) {
        _uiState.update {
            it.copy(
                confirmPassword = value,
                confirmPasswordError = null,
                formError = null,
            )
        }
    }

    fun submit(onAuthenticated: () -> Unit) {
        val snapshot = _uiState.value
        if (snapshot.isBusy) return

        val emailError = AuthInputValidator.validateEmail(snapshot.email)
        val passwordError = AuthInputValidator.validatePassword(snapshot.password, snapshot.mode)
        val confirmError = if (snapshot.mode == AuthMode.SIGN_UP) {
            AuthInputValidator.validateConfirmPassword(snapshot.password, snapshot.confirmPassword)
        } else {
            null
        }

        if (emailError != null || passwordError != null || confirmError != null) {
            _uiState.update {
                it.copy(
                    emailError = emailError,
                    passwordError = passwordError,
                    confirmPasswordError = confirmError,
                    formError = null,
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isSubmitting = true,
                emailError = null,
                passwordError = null,
                confirmPasswordError = null,
                formError = null,
                resetNotice = null,
            )
        }

        viewModelScope.launch {
            val result = when (snapshot.mode) {
                AuthMode.SIGN_IN -> authRepository.signInWithEmail(
                    email = snapshot.email,
                    password = snapshot.password,
                )

                AuthMode.SIGN_UP -> authRepository.signUpWithEmail(
                    email = snapshot.email,
                    password = snapshot.password,
                    displayName = snapshot.displayName.takeIf { it.isNotBlank() },
                )
            }

            result.onSuccess { user ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        password = "",
                        confirmPassword = "",
                        formError = null,
                    )
                }
                val label = user.email.ifBlank { "your account" }
                val message = if (snapshot.mode == AuthMode.SIGN_UP) {
                    "Account created for $label"
                } else {
                    "Signed in as $label"
                }
                feedbackBus.emit(message)
                onAuthenticated()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        formError = error.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Could not complete request. Please try again.",
                    )
                }
            }
        }
    }

    fun onGoogleSignInStarted() {
        _uiState.update {
            it.copy(
                isGoogleSubmitting = true,
                formError = null,
                resetNotice = null,
            )
        }
    }

    fun onGoogleSignInCancelled() {
        _uiState.update { it.copy(isGoogleSubmitting = false) }
    }

    fun onGoogleSignInFailed(message: String) {
        _uiState.update {
            it.copy(
                isGoogleSubmitting = false,
                formError = message.takeIf { msg -> msg.isNotBlank() }
                    ?: "Google sign-in could not be completed. Please try again.",
            )
        }
    }

    fun signInWithGoogleIdToken(
        idToken: String,
        onAuthenticated: () -> Unit,
    ) {
        _uiState.update {
            it.copy(
                isGoogleSubmitting = true,
                formError = null,
                resetNotice = null,
            )
        }
        viewModelScope.launch {
            authRepository.signInWithGoogleIdToken(idToken)
                .onSuccess { user ->
                    _uiState.update {
                        it.copy(
                            isGoogleSubmitting = false,
                            password = "",
                            confirmPassword = "",
                            formError = null,
                        )
                    }
                    val label = user.email.ifBlank { user.displayName ?: "your Google account" }
                    feedbackBus.emit("Signed in as $label")
                    onAuthenticated()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isGoogleSubmitting = false,
                            formError = error.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "Google sign-in could not be completed. Please try again.",
                        )
                    }
                }
        }
    }

    fun sendPasswordReset(
        rawEmail: String,
        onResult: (Result<Unit>) -> Unit,
    ) {
        val snapshot = _uiState.value
        if (snapshot.isSendingReset) return

        val emailError = AuthInputValidator.validateEmail(rawEmail)
        if (emailError != null) {
            onResult(Result.failure(IllegalArgumentException(emailError)))
            return
        }

        _uiState.update { it.copy(isSendingReset = true, formError = null, resetNotice = null) }
        viewModelScope.launch {
            val result = authRepository.sendPasswordResetEmail(rawEmail)
            result.onSuccess {
                val cleanEmail = AuthInputValidator.normalizeEmail(rawEmail)
                _uiState.update {
                    it.copy(
                        isSendingReset = false,
                        email = if (it.email.isBlank()) cleanEmail else it.email,
                        resetNotice = "Password reset link sent to $cleanEmail.",
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isSendingReset = false) }
            }
            onResult(result)
        }
    }
}
