package com.pitaka.app.data.security

import android.app.KeyguardManager
import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

enum class AppLockAvailability {
    AVAILABLE,
    TRANSIENT_UNAVAILABLE,
    NOT_ENROLLED_OR_UNSUPPORTED,
}

object AppLockHelper {
    // BIOMETRIC_WEAK | DEVICE_CREDENTIAL is supported across API 26–36 in androidx.biometric 1.1.0
    // (BIOMETRIC_STRONG | DEVICE_CREDENTIAL throws IllegalArgumentException on API 28–29).
    private const val ALLOWED_AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    @VisibleForTesting
    @Volatile
    internal var availabilityOverrideForTesting: ((Context) -> AppLockAvailability)? = null

    @VisibleForTesting
    @Volatile
    internal var biometricStatusOverrideForTesting: ((Context) -> Int)? = null

    @VisibleForTesting
    @Volatile
    internal var promptUnlockOverrideForTesting: ((FragmentActivity, () -> Unit, (String) -> Unit) -> Unit)? = null

    fun checkAvailability(context: Context): AppLockAvailability {
        availabilityOverrideForTesting?.let { return it(context) }
        val biometricStatus = biometricStatusOverrideForTesting?.invoke(context)
            ?: BiometricManager.from(context).canAuthenticate(ALLOWED_AUTHENTICATORS)
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isDeviceSecure = keyguardManager?.isDeviceSecure == true
        return classifyAvailability(
            biometricStatus = biometricStatus,
            isDeviceSecure = isDeviceSecure,
        )
    }

    @VisibleForTesting
    internal fun classifyAvailability(
        biometricStatus: Int,
        isDeviceSecure: Boolean,
    ): AppLockAvailability = when (biometricStatus) {
        BiometricManager.BIOMETRIC_SUCCESS -> AppLockAvailability.AVAILABLE
        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
        BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED,
        BiometricManager.BIOMETRIC_STATUS_UNKNOWN -> AppLockAvailability.TRANSIENT_UNAVAILABLE
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
        BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> {
            if (isDeviceSecure) {
                AppLockAvailability.AVAILABLE
            } else {
                AppLockAvailability.NOT_ENROLLED_OR_UNSUPPORTED
            }
        }
        else -> AppLockAvailability.TRANSIENT_UNAVAILABLE
    }

    fun canAuthenticate(context: Context): Boolean =
        checkAvailability(context) == AppLockAvailability.AVAILABLE

    fun promptUnlock(
        activity: FragmentActivity,
        title: String = "Unlock Pitaka",
        subtitle: String = "Use your fingerprint, face, or device PIN",
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        promptUnlockOverrideForTesting?.let { override ->
            override(activity, onSuccess, onError)
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onError(errString.toString())
                }
            },
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()
        prompt.authenticate(promptInfo)
    }
}
