package com.example.data

import android.content.Context
import com.example.data.firebase.FirebaseClient
import com.example.data.firebase.FirestoreUserRepository
import com.example.data.firebase.awaitResult
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider

sealed class FirebaseAuthResult {
  data class Success(
    val userId: String,
    val email: String,
    val fullName: String?,
    val phone: String?,
    val role: String = "CUSTOMER"
  ) : FirebaseAuthResult()

  data class Error(val message: String) : FirebaseAuthResult()
}

/**
 * Authentication Repository for PETER CHAPATI.
 * Initializes Firebase Authentication exclusively and prepares Google Sign-In credential exchange.
 * Zero simulated authentication, zero Supabase dependencies, and zero anonymous/email-password bypasses.
 */
object AuthRepository {

  fun getCurrentUser(): FirebaseUser? {
    return try {
      FirebaseClient.getAuth().currentUser
    } catch (_: Exception) {
      null
    }
  }

  fun isFirebaseSignedIn(): Boolean = getCurrentUser() != null

  /**
   * Exchanges a real Google ID Token with Firebase Authentication (`GoogleAuthProvider.getCredential`)
   * and synchronizes the authenticated profile in Cloud Firestore (`/users/{uid}`).
   */
  suspend fun signInWithGoogleIdToken(
    context: Context,
    idToken: String,
    fallbackEmail: String,
    fallbackName: String?
  ): FirebaseAuthResult {
    return try {
      val auth = FirebaseClient.getAuth()
      val credential = GoogleAuthProvider.getCredential(idToken, null)
      val authResult = auth.signInWithCredential(credential).awaitResult()
      val firebaseUser = authResult.user
        ?: return FirebaseAuthResult.Error("Firebase authentication returned no user.")

      val userRepo = FirestoreUserRepository(context)
      val profile = userRepo.upsertCustomerProfile(
        user = firebaseUser,
        fallbackFullName = fallbackName
      ).getOrNull()

      val finalEmail = (firebaseUser.email ?: profile?.email ?: fallbackEmail).trim()
      val finalName = profile?.fullName ?: firebaseUser.displayName ?: fallbackName
      val finalPhone = profile?.phone ?: firebaseUser.phoneNumber
      val finalRole = profile?.role ?: "CUSTOMER"

      UserSessionManager.saveSession(
        context = context,
        email = finalEmail,
        fullName = finalName,
        phone = finalPhone,
        userId = firebaseUser.uid,
        role = finalRole
      )

      FirebaseAuthResult.Success(
        userId = firebaseUser.uid,
        email = finalEmail,
        fullName = finalName,
        phone = finalPhone,
        role = finalRole
      )
    } catch (e: Exception) {
      FirebaseAuthResult.Error(e.localizedMessage ?: "Firebase Google sign-in failed.")
    }
  }

  /**
   * Sends a Firebase Authentication password recovery email.
   */
  suspend fun requestPasswordReset(email: String): Result<String> {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank()) {
      return Result.failure(IllegalArgumentException("Please enter a valid email address."))
    }
    return try {
      FirebaseClient.getAuth().sendPasswordResetEmail(cleanEmail).awaitResult()
      Result.success("Password recovery instructions sent to $cleanEmail.")
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun signOut(context: Context) {
    try {
      FirebaseClient.getAuth().signOut()
    } catch (_: Exception) {
    }
    UserSessionManager.clearSession(context)
  }
}
