package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Google Sign-In helper using Jetpack Credential Manager.
 * Resolves the Firebase Web Client ID generated from google-services.json (default_web_client_id)
 * via resource lookup so builds remain resilient even in missing-passthrough configurations.
 */
object GoogleAuthHelper {
  private const val TAG = "GoogleAuthHelper"

  sealed class GoogleAuthResult {
    data class Success(
      val idToken: String,
      val email: String,
      val displayName: String?,
      val profilePictureUri: String?
    ) : GoogleAuthResult()

    data class Error(val message: String) : GoogleAuthResult()
    data object Cancelled : GoogleAuthResult()
    data class ConfigurationRequired(val message: String) : GoogleAuthResult()
  }

  internal fun resolveDefaultWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier(
      "default_web_client_id",
      "string",
      context.packageName
    )
    if (resId == 0) return null
    return try {
      context.getString(resId).takeIf { it.isNotBlank() && !it.startsWith("000000000000-") }
    } catch (_: Exception) {
      null
    }
  }

  private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

  suspend fun signInWithGoogle(
    context: Context,
    serverClientId: String? = null
  ): GoogleAuthResult = withContext(Dispatchers.Main.immediate) {
    val effectiveClientId = serverClientId?.takeIf { it.isNotBlank() }
      ?: resolveDefaultWebClientId(context)
      ?: return@withContext GoogleAuthResult.ConfigurationRequired(
        "Firebase has not been provisioned for this app yet. Please verify google-services.json is configured."
      )

    val hostContext: Context = context.findActivity() ?: context
    val credentialManager = CredentialManager.create(hostContext)

    // Use a single credential option per GetCredentialRequest (required for API 36 stability).
    val signInRequest = GetCredentialRequest.Builder()
      .addCredentialOption(GetSignInWithGoogleOption.Builder(effectiveClientId).build())
      .build()

    try {
      val response: GetCredentialResponse = try {
        credentialManager.getCredential(
          request = signInRequest,
          context = hostContext
        )
      } catch (noCred: NoCredentialException) {
        Log.w(TAG, "Primary SignInWithGoogle returned NoCredentialException; trying GetGoogleIdOption fallback: ${noCred.message}")
        val fallbackOption = GetGoogleIdOption.Builder()
          .setFilterByAuthorizedAccounts(false)
          .setServerClientId(effectiveClientId)
          .setAutoSelectEnabled(false)
          .build()
        val fallbackRequest = GetCredentialRequest.Builder()
          .addCredentialOption(fallbackOption)
          .build()
        credentialManager.getCredential(
          request = fallbackRequest,
          context = hostContext
        )
      }

      val credential = response.credential
      if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
      ) {
        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
        GoogleAuthResult.Success(
          idToken = googleIdTokenCredential.idToken,
          email = googleIdTokenCredential.id,
          displayName = googleIdTokenCredential.displayName,
          profilePictureUri = googleIdTokenCredential.profilePictureUri?.toString()
        )
      } else {
        Log.w(TAG, "Unsupported credential type: ${credential.type}")
        GoogleAuthResult.Error("Google sign-in couldn't be completed with the selected account. Please try again.")
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: GetCredentialCancellationException) {
      Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
      GoogleAuthResult.Cancelled
    } catch (e: NoCredentialException) {
      Log.w(TAG, "No Google credentials available: ${e.message}", e)
      GoogleAuthResult.Error("No Google account was found on this device. Please add a Google account or sign in with email.")
    } catch (e: GetCredentialProviderConfigurationException) {
      Log.e(TAG, "Credential provider configuration error: ${e.type} / ${e.message}", e)
      GoogleAuthResult.Error("Google Play Services Credential Manager is unavailable or needs updating on this device.")
    } catch (e: GetCredentialException) {
      Log.w(TAG, "Google sign-in error (${e.type}): ${e.message}", e)
      GoogleAuthResult.Error("Google sign-in couldn't be completed right now. Please try again or use email & password.")
    } catch (e: Exception) {
      Log.w(TAG, "Unexpected Google sign-in error: ${e.javaClass.simpleName}: ${e.message}", e)
      GoogleAuthResult.Error("We couldn't complete Google sign-in right now. Please try again.")
    }
  }
}
