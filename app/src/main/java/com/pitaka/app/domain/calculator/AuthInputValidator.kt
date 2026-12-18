package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.AuthMode

object AuthInputValidator {
    const val MIN_PASSWORD_LENGTH = 6
    const val MAX_DISPLAY_NAME_LENGTH = 32

    private val EMAIL_REGEX = Regex(
        pattern = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$",
    )

    fun normalizeEmail(raw: String): String = raw.trim()

    fun normalizeDisplayName(raw: String): String =
        raw.trim().take(MAX_DISPLAY_NAME_LENGTH)

    fun validateEmail(raw: String): String? {
        val clean = normalizeEmail(raw)
        if (clean.isEmpty()) return "Enter your email address"
        if (clean.contains(' ') || !EMAIL_REGEX.matches(clean)) {
            return "Enter a valid email address"
        }
        return null
    }

    fun validatePassword(raw: String, mode: AuthMode): String? {
        if (raw.isEmpty()) return "Enter your password"
        if (mode == AuthMode.SIGN_UP && raw.length < MIN_PASSWORD_LENGTH) {
            return "Use at least $MIN_PASSWORD_LENGTH characters"
        }
        return null
    }

    fun validateConfirmPassword(password: String, confirm: String): String? {
        if (confirm.isEmpty()) return "Confirm your password"
        if (password != confirm) return "Passwords do not match"
        return null
    }
}
