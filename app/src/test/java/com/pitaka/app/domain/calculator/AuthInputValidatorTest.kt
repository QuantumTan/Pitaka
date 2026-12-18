package com.pitaka.app.domain.calculator

import com.pitaka.app.domain.model.AuthMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AuthInputValidatorTest {

    @Test
    fun validateEmail_rejectsBlankAndMalformed_acceptsStandardEmails() {
        assertNotNull(AuthInputValidator.validateEmail(""))
        assertNotNull(AuthInputValidator.validateEmail("   "))
        assertNotNull(AuthInputValidator.validateEmail("not-an-email"))
        assertNotNull(AuthInputValidator.validateEmail("user@domain"))
        assertNotNull(AuthInputValidator.validateEmail("user name@example.com"))

        assertNull(AuthInputValidator.validateEmail("juan@pitaka.ph"))
        assertNull(AuthInputValidator.validateEmail("  maria.clara+1@example.com  "))
    }

    @Test
    fun validatePassword_enforcesMinLengthOnlyOnSignUp() {
        assertNotNull(AuthInputValidator.validatePassword("", AuthMode.SIGN_IN))
        assertNull(AuthInputValidator.validatePassword("1234", AuthMode.SIGN_IN))

        assertNotNull(AuthInputValidator.validatePassword("", AuthMode.SIGN_UP))
        assertNotNull(AuthInputValidator.validatePassword("12345", AuthMode.SIGN_UP))
        assertNull(AuthInputValidator.validatePassword("123456", AuthMode.SIGN_UP))
    }

    @Test
    fun validateConfirmPassword_detectsBlankAndMismatch() {
        assertNotNull(AuthInputValidator.validateConfirmPassword("secret1", ""))
        assertNotNull(AuthInputValidator.validateConfirmPassword("secret1", "secret2"))
        assertNull(AuthInputValidator.validateConfirmPassword("secret1", "secret1"))
    }

    @Test
    fun normalizeDisplayName_trimsAndCapsAtMaxLength() {
        assertEquals("Juan", AuthInputValidator.normalizeDisplayName("  Juan  "))
        val longName = "A".repeat(50)
        assertEquals(
            AuthInputValidator.MAX_DISPLAY_NAME_LENGTH,
            AuthInputValidator.normalizeDisplayName(longName).length,
        )
    }
}
