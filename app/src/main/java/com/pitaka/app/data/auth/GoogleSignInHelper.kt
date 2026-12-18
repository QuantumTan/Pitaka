package com.pitaka.app.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.CancellationException

sealed interface GoogleSignInOutcome {
    data class Success(val idToken: String) : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data class Error(val message: String) : GoogleSignInOutcome
}

object GoogleSignInHelper {
    fun resolveWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName,
        )
        if (resId == 0) return null
        return runCatching { context.getString(resId) }
            .getOrNull()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    suspend fun requestGoogleIdToken(context: Context): GoogleSignInOutcome {
        val webClientId = resolveWebClientId(context)
            ?: return GoogleSignInOutcome.Error(
                "Google sign-in is not configured in this build. Use email or continue offline.",
            )

        val hostContext = context.findActivity() ?: context
        val credentialManager = CredentialManager.create(hostContext)

        // For an explicit "Continue with Google" button tap, Google recommends
        // GetSignInWithGoogleOption first so the full account picker always appears.
        val signInWithGoogleRequest = GetCredentialRequest.Builder()
            .addCredentialOption(
                GetSignInWithGoogleOption.Builder(serverClientId = webClientId).build(),
            )
            .build()

        return try {
            val response = credentialManager.getCredential(
                context = hostContext,
                request = signInWithGoogleRequest,
            )
            extractGoogleIdToken(response)
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInOutcome.Cancelled
        } catch (_: NoCredentialException) {
            // Fallback to GetGoogleIdOption (unfiltered) in case the device prefers One Tap.
            requestWithGoogleIdOptionFallback(
                credentialManager = credentialManager,
                hostContext = hostContext,
                webClientId = webClientId,
            )
        } catch (_: GoogleIdTokenParsingException) {
            GoogleSignInOutcome.Error("Could not verify your Google account. Please try again.")
        } catch (e: GetCredentialException) {
            GoogleSignInOutcome.Error(mapCredentialError(e))
        } catch (_: Throwable) {
            GoogleSignInOutcome.Error("Google sign-in could not be completed. Please try again.")
        }
    }

    private suspend fun requestWithGoogleIdOptionFallback(
        credentialManager: CredentialManager,
        hostContext: Context,
        webClientId: String,
    ): GoogleSignInOutcome {
        val fallbackRequest = GetCredentialRequest.Builder()
            .addCredentialOption(
                GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(false)
                    .build(),
            )
            .build()

        return try {
            val response = credentialManager.getCredential(
                context = hostContext,
                request = fallbackRequest,
            )
            extractGoogleIdToken(response)
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInOutcome.Cancelled
        } catch (_: NoCredentialException) {
            GoogleSignInOutcome.Error(
                "Google sign-in isn't available for this app build yet. Make sure your Google account is signed in and try email sign-in instead.",
            )
        } catch (_: GoogleIdTokenParsingException) {
            GoogleSignInOutcome.Error("Could not verify your Google account. Please try again.")
        } catch (e: GetCredentialException) {
            GoogleSignInOutcome.Error(mapCredentialError(e))
        } catch (_: Throwable) {
            GoogleSignInOutcome.Error("Google sign-in could not be completed. Please try again.")
        }
    }

    private fun extractGoogleIdToken(response: GetCredentialResponse): GoogleSignInOutcome {
        val credential = response.credential
        return if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
            GoogleSignInOutcome.Success(googleCredential.idToken)
        } else {
            GoogleSignInOutcome.Error("Unexpected Google sign-in response. Please try again.")
        }
    }

    private fun mapCredentialError(error: GetCredentialException): String {
        val msg = error.message.orEmpty()
        return when {
            msg.contains("28436", ignoreCase = true) ||
                msg.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                msg.contains("SHA", ignoreCase = true) ->
                "Google sign-in configuration needs an updated app fingerprint in Firebase. You can sign in with email in the meantime."

            msg.contains("network", ignoreCase = true) ->
                "Check your internet connection and try Google sign-in again."

            else -> "Google sign-in could not be completed. Try email sign-in or try again."
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
