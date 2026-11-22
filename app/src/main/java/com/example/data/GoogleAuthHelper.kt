package com.example.data

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Google Sign-In helper using Jetpack Credential Manager.
 * Resolves the Firebase Web Client ID generated from google-services.json (default_web_client_id)
 * via resource lookup so builds remain resilient even in missing-passthrough configurations.
 */
object GoogleAuthHelper {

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

  suspend fun signInWithGoogle(
    context: Context,
    serverClientId: String? = null
  ): GoogleAuthResult = withContext(Dispatchers.IO) {
    val effectiveClientId = serverClientId?.takeIf { it.isNotBlank() }
      ?: resolveDefaultWebClientId(context)
      ?: return@withContext GoogleAuthResult.ConfigurationRequired(
        "Firebase has not been provisioned for this app yet. Please connect Firebase first."
      )

    val credentialManager = CredentialManager.create(context)
    val googleIdOption = GetSignInWithGoogleOption.Builder(effectiveClientId)
      .build()

    val request = GetCredentialRequest.Builder()
      .addCredentialOption(googleIdOption)
      .build()

    try {
      val response: GetCredentialResponse = credentialManager.getCredential(
        request = request,
        context = context
      )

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
        android.util.Log.w("GoogleAuthHelper", "Unsupported credential type: ${credential.type}")
        GoogleAuthResult.Error("Google sign-in couldn't be completed with the selected account. Please try again.")
      }
    } catch (_: GetCredentialCancellationException) {
      GoogleAuthResult.Cancelled
    } catch (e: NoCredentialException) {
      android.util.Log.w("GoogleAuthHelper", "No Google credentials available: ${e.javaClass.simpleName}")
      GoogleAuthResult.Error("No Google account was found on this device. Please add a Google account or sign in with email.")
    } catch (e: GetCredentialException) {
      android.util.Log.w("GoogleAuthHelper", "Google sign-in error: ${e.javaClass.simpleName}")
      GoogleAuthResult.Error("Google sign-in couldn't be completed right now. Please try again.")
    } catch (e: Exception) {
      android.util.Log.w("GoogleAuthHelper", "Unexpected Google sign-in error: ${e.javaClass.simpleName}")
      GoogleAuthResult.Error("We couldn't complete Google sign-in right now. Please try again.")
    }
  }
}
