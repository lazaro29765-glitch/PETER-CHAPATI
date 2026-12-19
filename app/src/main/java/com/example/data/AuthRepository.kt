package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.example.data.firebase.FirebaseClient
import com.example.data.firebase.FirebaseStorageRepository
import com.example.data.firebase.FirestoreUserRepository
import com.example.data.firebase.awaitResult
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class FirebaseAuthResult {
  data class Success(
    val userId: String,
    val email: String,
    val fullName: String?,
    val phone: String?,
    val role: String = "CUSTOMER",
    val profileSynced: Boolean = true,
    val isAuthorizedAdmin: Boolean = false,
    val photoUrl: String? = null
  ) : FirebaseAuthResult()

  data class Error(val message: String) : FirebaseAuthResult()
}

sealed class SessionRestoreResult {
  data class Authenticated(
    val userId: String,
    val email: String,
    val fullName: String,
    val phone: String,
    val role: String,
    val isAuthorizedAdmin: Boolean = false,
    val photoUrl: String? = null
  ) : SessionRestoreResult()

  data object Unauthenticated : SessionRestoreResult()

  data class SessionExpired(val message: String) : SessionRestoreResult()
}

enum class AppPortal {
  AUTH,
  CUSTOMER,
  ADMIN
}

/**
 * Exclusive Firebase Authentication Repository for PETER CHAPATI.
 * Supports Email/Password registration & login, Google Sign-In via Credential Manager,
 * password reset, session restoration (FirebaseAuth as source of truth), and complete sign-out.
 * Resolves verified 2-mode RBAC across CUSTOMER and ADMIN portals.
 */
object AuthRepository {
  private const val TAG = "AuthRepository"
  private val signOutScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  fun isValidEmail(email: String): Boolean {
    return com.example.domain.InputValidator.isValidEmail(email)
  }

  /**
   * Validates password strength: minimum 8 characters, at least one letter and one digit.
   * Returns null if valid, or a clear validation error message otherwise.
   */
  fun validatePasswordStrength(password: String): String? {
    return com.example.domain.InputValidator.validatePasswordStrength(password)
  }

  fun getCurrentUser(): FirebaseUser? {
    return try {
      FirebaseClient.getAuth().currentUser
    } catch (_: Exception) {
      null
    }
  }

  fun isFirebaseSignedIn(): Boolean = getCurrentUser() != null

  private fun cachedRoleIfBoundToUser(context: Context?, user: FirebaseUser): String? {
    if (context == null || !user.isEmailVerified) return null
    val cachedUid = UserSessionManager.getUserId(context)
    val cachedEmail = UserSessionManager.getCustomerEmail(context, "")
    val userEmail = user.email.orEmpty()
    val uidMatches = !cachedUid.isNullOrBlank() && cachedUid == user.uid
    val emailMatches = cachedEmail.isNotBlank() && cachedEmail.equals(userEmail, ignoreCase = true)
    return if (uidMatches && emailMatches) {
      UserSessionManager.getUserRole(context)
    } else {
      null
    }
  }

  fun resolveRoleForUser(user: FirebaseUser?, cachedRole: String? = null): String {
    if (user == null || !user.isEmailVerified) return UserSessionManager.ROLE_CUSTOMER
    if (UserSessionManager.isWhitelistedAdminEmail(user.email)) {
      return UserSessionManager.ROLE_ADMIN
    }
    return if (cachedRole != null) {
      UserSessionManager.normalizeRole(cachedRole)
    } else {
      UserSessionManager.ROLE_CUSTOMER
    }
  }

  fun resolveRoleForUser(context: Context, user: FirebaseUser?): String {
    if (user == null) return UserSessionManager.ROLE_CUSTOMER
    return resolveRoleForUser(user, cachedRoleIfBoundToUser(context, user))
  }

  /**
   * Returns true if the signed-in, email-verified user holds ADMIN privileges.
   */
  fun isAuthorizedAdmin(user: FirebaseUser?, cachedRole: String? = null): Boolean {
    return user != null &&
      user.isEmailVerified &&
      resolveRoleForUser(user, cachedRole) == UserSessionManager.ROLE_ADMIN
  }

  fun isAuthorizedAdmin(context: Context, user: FirebaseUser?): Boolean {
    return user != null &&
      user.isEmailVerified &&
      resolveRoleForUser(context, user) == UserSessionManager.ROLE_ADMIN
  }

  fun isAuthorizedAdminSignedIn(): Boolean = isAuthorizedAdmin(getCurrentUser())

  fun isAuthorizedAdminSignedIn(context: Context): Boolean = isAuthorizedAdmin(context, getCurrentUser())

  /**
   * True when the signed-in, email-verified user holds ADMIN privileges
   * AND is currently operating in Admin Mode (not viewing Customer Mode).
   */
  fun isOperatingInAdminMode(context: Context, user: FirebaseUser?): Boolean {
    if (user == null || !user.isEmailVerified) return false
    val effectiveRole = UserSessionManager.resolveEffectivePortalRole(
      context = context,
      authorizedRole = resolveRoleForUser(context, user)
    )
    return effectiveRole == UserSessionManager.ROLE_ADMIN
  }

  fun resolvePortal(isSignedIn: Boolean, role: String?): AppPortal {
    if (!isSignedIn) return AppPortal.AUTH
    return when (UserSessionManager.normalizeRole(role)) {
      UserSessionManager.ROLE_ADMIN -> AppPortal.ADMIN
      else -> AppPortal.CUSTOMER
    }
  }

  fun resolvePortal(isSignedIn: Boolean, isAuthorizedAdmin: Boolean): AppPortal {
    return when {
      !isSignedIn -> AppPortal.AUTH
      isAuthorizedAdmin -> AppPortal.ADMIN
      else -> AppPortal.CUSTOMER
    }
  }

  fun resolvePortal(user: FirebaseUser?, cachedRole: String? = null): AppPortal {
    if (user == null) return AppPortal.AUTH
    return resolvePortal(isSignedIn = true, role = resolveRoleForUser(user, cachedRole))
  }

  fun resolvePortal(context: Context, user: FirebaseUser?): AppPortal {
    if (user == null) return AppPortal.AUTH
    return resolvePortal(isSignedIn = true, role = resolveRoleForUser(context, user))
  }

  suspend fun refreshUserRole(context: Context): String {
    val user = getCurrentUser() ?: return UserSessionManager.ROLE_CUSTOMER
    if (!user.isEmailVerified) return UserSessionManager.ROLE_CUSTOMER
    val resolved = try {
      FirestoreUserRepository(context).getAssignedRoleForUser(user)
    } catch (_: Exception) {
      resolveRoleForUser(context, user)
    }
    UserSessionManager.setUserRole(context, resolved)
    return resolved
  }

  suspend fun registerWithEmailAndPassword(
    context: Context,
    fullName: String,
    email: String,
    password: String
  ): FirebaseAuthResult {
    val result = registerWithEmailAndPassword(
      auth = FirebaseClient.getAuth(),
      userRepository = FirestoreUserRepository(context),
      fullName = fullName,
      email = email,
      password = password
    )
    if (result is FirebaseAuthResult.Success) {
      UserSessionManager.saveSession(
        context = context,
        email = result.email,
        fullName = result.fullName,
        phone = result.phone,
        userId = result.userId,
        role = result.role,
        photoUrl = result.photoUrl,
        clearPhotoUrl = result.photoUrl.isNullOrBlank()
      )
    }
    return result
  }

  suspend fun registerWithEmailAndPassword(
    auth: FirebaseAuth,
    userRepository: FirestoreUserRepository,
    fullName: String,
    email: String,
    password: String
  ): FirebaseAuthResult {
    val cleanName = fullName.trim()
    val cleanEmail = email.trim()

    if (cleanName.isBlank()) {
      return FirebaseAuthResult.Error("Please enter your full name.")
    }
    if (!isValidEmail(cleanEmail)) {
      return FirebaseAuthResult.Error("Please enter a valid email address.")
    }
    validatePasswordStrength(password)?.let { return FirebaseAuthResult.Error(it) }

    return try {
      val authResult = auth.createUserWithEmailAndPassword(cleanEmail, password).awaitResult()
      val firebaseUser = authResult.user
        ?: return FirebaseAuthResult.Error("Registration completed without a valid user session.")

      // Best-effort Firebase displayName update; Firestore remains profile source of truth.
      try {
        val profileUpdates = UserProfileChangeRequest.Builder()
          .setDisplayName(cleanName)
          .build()
        firebaseUser.updateProfile(profileUpdates).awaitResult()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Display name update failed after registration: ${e.message}")
      }

      val profileResult = userRepository.getOrCreateCustomerProfile(
        user = firebaseUser,
        fallbackFullName = cleanName
      )
      val profile = profileResult.getOrNull()
      if (profileResult.isFailure) {
        Log.e(TAG, "Firestore profile creation failed during registration", profileResult.exceptionOrNull())
      }

      val resolvedEmail = (firebaseUser.email ?: profile?.email ?: cleanEmail).trim()
      val resolvedName = profile?.fullName?.takeIf { it.isNotBlank() } ?: cleanName
      val resolvedPhone = profile?.phone ?: firebaseUser.phoneNumber
      val resolvedRole = if (!firebaseUser.isEmailVerified) {
        UserSessionManager.ROLE_CUSTOMER
      } else {
        resolveRoleForUser(firebaseUser, profile?.role)
      }

      FirebaseAuthResult.Success(
        userId = firebaseUser.uid,
        email = resolvedEmail,
        fullName = resolvedName,
        phone = resolvedPhone,
        role = resolvedRole,
        profileSynced = profileResult.isSuccess,
        isAuthorizedAdmin = isAuthorizedAdmin(firebaseUser, resolvedRole),
        photoUrl = firebaseUser.photoUrl?.toString()?.takeIf { it.isNotBlank() }
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirebaseAuthResult.Error(mapAuthException(e))
    }
  }

  suspend fun signInWithEmailAndPassword(
    context: Context,
    email: String,
    password: String
  ): FirebaseAuthResult {
    val result = signInWithEmailAndPassword(
      auth = FirebaseClient.getAuth(),
      userRepository = FirestoreUserRepository(context),
      email = email,
      password = password
    )
    if (result is FirebaseAuthResult.Success) {
      UserSessionManager.saveSession(
        context = context,
        email = result.email,
        fullName = result.fullName,
        phone = result.phone,
        userId = result.userId,
        role = result.role,
        photoUrl = result.photoUrl,
        clearPhotoUrl = result.photoUrl.isNullOrBlank()
      )
    }
    return result
  }

  suspend fun signInWithEmailAndPassword(
    auth: FirebaseAuth,
    userRepository: FirestoreUserRepository,
    email: String,
    password: String
  ): FirebaseAuthResult {
    val cleanEmail = email.trim()
    if (!isValidEmail(cleanEmail)) {
      return FirebaseAuthResult.Error("Please enter a valid email address.")
    }
    if (password.isBlank()) {
      return FirebaseAuthResult.Error("Please enter your password.")
    }

    return try {
      val authResult = auth.signInWithEmailAndPassword(cleanEmail, password).awaitResult()
      val firebaseUser = authResult.user
        ?: return FirebaseAuthResult.Error("Sign-in succeeded without an active user session.")

      val profileResult = userRepository.getOrCreateCustomerProfile(user = firebaseUser)
      val profile = profileResult.getOrNull()
      if (profileResult.isFailure) {
        Log.e(TAG, "Firestore profile retrieval failed during email sign-in", profileResult.exceptionOrNull())
      }

      val resolvedEmail = (firebaseUser.email ?: profile?.email ?: cleanEmail).trim()
      val resolvedName = profile?.fullName?.takeIf { it.isNotBlank() }
        ?: firebaseUser.displayName
        ?: resolvedEmail.substringBefore("@").ifBlank { "Valued Customer" }
      val resolvedPhone = profile?.phone ?: firebaseUser.phoneNumber
      val resolvedRole = if (!firebaseUser.isEmailVerified) {
        UserSessionManager.ROLE_CUSTOMER
      } else {
        resolveRoleForUser(firebaseUser, profile?.role)
      }

      FirebaseAuthResult.Success(
        userId = firebaseUser.uid,
        email = resolvedEmail,
        fullName = resolvedName,
        phone = resolvedPhone,
        role = resolvedRole,
        profileSynced = profileResult.isSuccess,
        isAuthorizedAdmin = isAuthorizedAdmin(firebaseUser, resolvedRole),
        photoUrl = firebaseUser.photoUrl?.toString()?.takeIf { it.isNotBlank() }
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirebaseAuthResult.Error(mapAuthException(e))
    }
  }

  /**
   * Exchanges a real Google ID Token with Firebase Authentication (`GoogleAuthProvider.getCredential`)
   * and retrieves or creates the authenticated profile in Cloud Firestore (`/users/{uid}`).
   */
  suspend fun signInWithGoogleIdToken(
    context: Context,
    idToken: String,
    fallbackEmail: String,
    fallbackName: String?,
    fallbackPhotoUrl: String? = null
  ): FirebaseAuthResult {
    val result = signInWithGoogleIdToken(
      auth = FirebaseClient.getAuth(),
      userRepository = FirestoreUserRepository(context),
      idToken = idToken,
      fallbackEmail = fallbackEmail,
      fallbackName = fallbackName,
      fallbackPhotoUrl = fallbackPhotoUrl
    )
    if (result is FirebaseAuthResult.Success) {
      UserSessionManager.saveSession(
        context = context,
        email = result.email,
        fullName = result.fullName,
        phone = result.phone,
        userId = result.userId,
        role = result.role,
        photoUrl = result.photoUrl,
        clearPhotoUrl = result.photoUrl.isNullOrBlank()
      )
    }
    return result
  }

  suspend fun signInWithGoogleIdToken(
    auth: FirebaseAuth,
    userRepository: FirestoreUserRepository,
    idToken: String,
    fallbackEmail: String,
    fallbackName: String?,
    fallbackPhotoUrl: String? = null
  ): FirebaseAuthResult {
    if (idToken.isBlank()) {
      return FirebaseAuthResult.Error("Google sign-in returned an empty ID token.")
    }
    return try {
      val credential = GoogleAuthProvider.getCredential(idToken, null)
      val authResult = auth.signInWithCredential(credential).awaitResult()
      val firebaseUser = authResult.user
        ?: return FirebaseAuthResult.Error("Firebase authentication returned no user.")

      val resolvedPhotoUrl = firebaseUser.photoUrl?.toString()?.takeIf { it.isNotBlank() }
        ?: fallbackPhotoUrl?.trim()?.takeIf { it.isNotBlank() }

      if (firebaseUser.photoUrl == null && resolvedPhotoUrl != null) {
        try {
          val profileUpdates = UserProfileChangeRequest.Builder()
            .setPhotoUri(Uri.parse(resolvedPhotoUrl))
            .build()
          firebaseUser.updateProfile(profileUpdates).awaitResult()
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.w(TAG, "Best-effort photoUri sync skipped: ${e.message}")
        }
      }

      val profileResult = userRepository.getOrCreateCustomerProfile(
        user = firebaseUser,
        fallbackFullName = fallbackName,
        fallbackPhotoUrl = resolvedPhotoUrl
      )
      val profile = profileResult.getOrNull()
      if (profileResult.isFailure) {
        Log.e(TAG, "Firestore profile sync failed during Google sign-in", profileResult.exceptionOrNull())
      }

      val finalEmail = (firebaseUser.email ?: profile?.email ?: fallbackEmail).trim()
      val finalName = profile?.fullName?.takeIf { it.isNotBlank() }
        ?: firebaseUser.displayName
        ?: fallbackName
      val finalPhone = profile?.phone ?: firebaseUser.phoneNumber
      val finalRole = if (!firebaseUser.isEmailVerified) {
        UserSessionManager.ROLE_CUSTOMER
      } else {
        resolveRoleForUser(firebaseUser, profile?.role)
      }

      FirebaseAuthResult.Success(
        userId = firebaseUser.uid,
        email = finalEmail,
        fullName = finalName,
        phone = finalPhone,
        role = finalRole,
        profileSynced = profileResult.isSuccess,
        isAuthorizedAdmin = isAuthorizedAdmin(firebaseUser, finalRole),
        photoUrl = resolvedPhotoUrl
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Google Firebase sign-in failed: ${e.javaClass.simpleName}: ${e.message}", e)
      FirebaseAuthResult.Error(mapAuthException(e))
    }
  }

  /**
   * Sends a Firebase Authentication password recovery email.
   */
  suspend fun requestPasswordReset(
    email: String,
    auth: FirebaseAuth = FirebaseClient.getAuth()
  ): Result<String> {
    val cleanEmail = email.trim()
    if (!isValidEmail(cleanEmail)) {
      return Result.failure(IllegalArgumentException("Please enter a valid email address."))
    }
    return try {
      auth.sendPasswordResetEmail(cleanEmail).awaitResult()
      Result.success("Password recovery instructions sent to $cleanEmail.")
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(IllegalStateException(mapAuthException(e), e))
    }
  }

  /**
   * Restores the active session using Firebase Authentication as the exclusive source of truth.
   * Validates the cached session with Firebase Auth when online and clears stale/revoked sessions.
   */
  suspend fun restoreSession(
    context: Context,
    auth: FirebaseAuth? = null,
    userRepository: FirestoreUserRepository? = null
  ): SessionRestoreResult {
    val resolvedAuth = auth ?: try {
      FirebaseClient.getAuth(context)
    } catch (e: Exception) {
      Log.w(TAG, "FirebaseAuth unavailable during session restore: ${e.message}")
      null
    }

    val currentUser = try {
      resolvedAuth?.currentUser
    } catch (_: Exception) {
      null
    }

    if (resolvedAuth == null || currentUser == null) {
      UserSessionManager.clearSession(context)
      OrderRepository.stopFirestoreSync()
      return SessionRestoreResult.Unauthenticated
    }

    val isGooglePre = try {
      currentUser.providerData.any { it.providerId == "google.com" }
    } catch (_: Exception) {
      false
    }
    val initialPhotoUrl = try {
      currentUser.photoUrl?.toString()?.takeIf { it.isNotBlank() }
        ?: if (isGooglePre) UserSessionManager.getUserPhotoUrl(context) else null
    } catch (_: Exception) {
      null
    }

    val resolvedUserRepo = userRepository ?: try {
      FirestoreUserRepository(context)
    } catch (e: Exception) {
      Log.w(TAG, "FirestoreUserRepository unavailable during session restore: ${e.message}")
      null
    }

    var reloadError: Exception? = null
    val prefetchedProfile = coroutineScope {
      val reloadDeferred = async {
        try {
          currentUser.reload().awaitResult()
          null
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          e
        }
      }
      val profileDeferred = async {
        try {
          resolvedUserRepo?.getOrCreateCustomerProfile(
            user = currentUser,
            fallbackPhotoUrl = initialPhotoUrl
          )?.getOrNull()
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.w(TAG, "Profile lookup failed during session restore: ${e.message}")
          null
        }
      }

      reloadError = reloadDeferred.await()
      val isInvalidAuth = reloadError?.let { e ->
        val code = (e as? FirebaseAuthException)?.errorCode
        e is FirebaseAuthInvalidUserException ||
          e is FirebaseAuthInvalidCredentialsException ||
          code == "ERROR_USER_DISABLED" ||
          code == "ERROR_USER_NOT_FOUND" ||
          code == "ERROR_USER_TOKEN_EXPIRED" ||
          code == "ERROR_INVALID_USER_TOKEN"
      } ?: false

      if (isInvalidAuth || resolvedAuth.currentUser == null) {
        profileDeferred.cancelAndJoin()
        null
      } else {
        profileDeferred.await()
      }
    }

    reloadError?.let { e ->
      if (e is FirebaseNetworkException) {
        Log.w(TAG, "Offline during session reload; retaining cached Firebase session: ${e.message}")
      } else {
        val code = (e as? FirebaseAuthException)?.errorCode
        if (e is FirebaseAuthInvalidUserException ||
          e is FirebaseAuthInvalidCredentialsException ||
          code == "ERROR_USER_DISABLED" ||
          code == "ERROR_USER_NOT_FOUND" ||
          code == "ERROR_USER_TOKEN_EXPIRED" ||
          code == "ERROR_INVALID_USER_TOKEN"
        ) {
          Log.w(TAG, "Stored Firebase session is expired or invalid ($code); signing out.")
          signOutSuspend(context, resolvedAuth)
          return SessionRestoreResult.SessionExpired(
            "Your session has expired or is no longer active. Please sign in again."
          )
        }
        Log.w(TAG, "Session reload warning: ${e.message}")
      }
    }

    val refreshedUser = try {
      resolvedAuth.currentUser
    } catch (_: Exception) {
      null
    }
    if (refreshedUser == null) {
      UserSessionManager.clearSession(context)
      OrderRepository.stopFirestoreSync()
      return SessionRestoreResult.SessionExpired("Your session expired. Please sign in again.")
    }

    val isGoogleAccount = refreshedUser.providerData.any { it.providerId == "google.com" }
    val preResolvedPhotoUrl = refreshedUser.photoUrl?.toString()?.takeIf { it.isNotBlank() }
      ?: initialPhotoUrl
      ?: if (isGoogleAccount) UserSessionManager.getUserPhotoUrl(context) else null

    val profile = prefetchedProfile
    val email = (refreshedUser.email ?: profile?.email ?: "").trim()
    val fullName = profile?.fullName?.takeIf { it.isNotBlank() }
      ?: refreshedUser.displayName?.takeIf { it.isNotBlank() }
      ?: UserSessionManager.getCustomerName(context, "Valued Customer")
    val phone = profile?.phone?.takeIf { it.isNotBlank() }
      ?: refreshedUser.phoneNumber
      ?: UserSessionManager.getCustomerPhone(context, "")
    val role = if (!refreshedUser.isEmailVerified) {
      UserSessionManager.ROLE_CUSTOMER
    } else {
      resolveRoleForUser(refreshedUser, profile?.role ?: cachedRoleIfBoundToUser(context, refreshedUser))
    }

    val photoUrl = preResolvedPhotoUrl
      ?: profile?.photoUrl?.takeIf { it.isNotBlank() }

    UserSessionManager.saveSession(
      context = context,
      email = email,
      fullName = fullName,
      phone = phone,
      userId = refreshedUser.uid,
      role = role,
      photoUrl = photoUrl,
      clearPhotoUrl = photoUrl.isNullOrBlank()
    )

    return SessionRestoreResult.Authenticated(
      userId = refreshedUser.uid,
      email = email,
      fullName = fullName,
      phone = phone,
      role = role,
      isAuthorizedAdmin = isAuthorizedAdmin(refreshedUser, role),
      photoUrl = photoUrl
    )
  }

  suspend fun signOutSuspend(
    context: Context,
    auth: FirebaseAuth = FirebaseClient.getAuth()
  ) {
    withContext(NonCancellable) {
      try {
        OrderRepository.stopFirestoreSync()
        MenuRepository.stopRealtimeSync()
        StorefrontConfigRepository.stopRealtimeSync()
      } catch (_: Exception) {
      }
      try {
        auth.signOut()
      } catch (_: Exception) {
      }
      UserSessionManager.clearSession(context)
      com.example.util.NotificationHelper.cancelAllNotifications(context)
      try {
        kotlinx.coroutines.withTimeoutOrNull(1500L) {
          CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
      } catch (e: Exception) {
        Log.w(TAG, "CredentialManager clearCredentialState skipped/failed: ${e.message}")
      }
    }
  }

  fun signOut(context: Context) {
    val appContext = context.applicationContext
    try {
      OrderRepository.stopFirestoreSync()
      MenuRepository.stopRealtimeSync()
      StorefrontConfigRepository.stopRealtimeSync()
    } catch (_: Exception) {
    }
    try {
      FirebaseClient.getAuth().signOut()
    } catch (_: Exception) {
    }
    UserSessionManager.clearSession(appContext)
    com.example.util.NotificationHelper.cancelAllNotifications(appContext)
    signOutScope.launch {
      try {
        kotlinx.coroutines.withTimeoutOrNull(1500L) {
          CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest())
        }
      } catch (e: Exception) {
        Log.w(TAG, "Async credential state cleanup skipped: ${e.message}")
      }
    }
  }

  suspend fun deleteCurrentAccount(
    context: Context,
    auth: FirebaseAuth = FirebaseClient.getAuth(context)
  ): Result<Unit> {
    val appContext = context.applicationContext
    val user = auth.currentUser
      ?: return Result.failure(IllegalStateException("No signed-in account found. Please sign in again."))

    val uid = user.uid
    return try {
      val tokenResult = user.getIdToken(false).awaitResult()
      val authAgeMs = System.currentTimeMillis() - (tokenResult.authTimestamp * 1000L)
      if (tokenResult.authTimestamp > 0L && authAgeMs > 4L * 60_000L) {
        return Result.failure(
          IllegalStateException(
            "For your security, please sign out, sign back in, and then try deleting your account again."
          )
        )
      }

      // Remove user profile document and avatar before deleting the auth identity
      // so security rules still verify request.auth.uid == uid.
      runCatching { FirestoreUserRepository(appContext).deleteUserProfile(uid) }
      runCatching { FirebaseStorageRepository().deleteAsset("user-avatars/$uid/avatar.jpg") }

      user.delete().awaitResult()
      signOutSuspend(appContext, auth)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (_: FirebaseAuthRecentLoginRequiredException) {
      Result.failure(
        IllegalStateException(
          "For your security, please sign out, sign back in, and then try deleting your account again."
        )
      )
    } catch (e: FirebaseNetworkException) {
      Result.failure(
        IllegalStateException("Network connection unavailable. Please check your internet and try again.", e)
      )
    } catch (e: Exception) {
      Log.w(TAG, "Account deletion failed: ${e.javaClass.simpleName}")
      Result.failure(
        IllegalStateException("We couldn't delete your account right now. Please try again.", e)
      )
    }
  }

  fun mapAuthException(error: Throwable): String {
    return when (error) {
      is FirebaseAuthUserCollisionException ->
        "An account with this email already exists. Please sign in instead."
      is FirebaseAuthWeakPasswordException ->
        error.reason?.takeIf { it.isNotBlank() }
          ?: "Password is too weak. Use at least 8 characters with letters and numbers."
      is FirebaseAuthInvalidUserException -> when (error.errorCode) {
        "ERROR_USER_DISABLED" -> "This account has been disabled. Please contact support."
        else -> "No account found with this email address."
      }
      is FirebaseAuthInvalidCredentialsException -> when (error.errorCode) {
        "ERROR_INVALID_EMAIL" -> "Please enter a valid email address."
        else -> "Incorrect email or password. Please try again."
      }
      is FirebaseNetworkException ->
        "Network connection unavailable. Please check your internet and try again."
      is FirebaseTooManyRequestsException ->
        "Too many authentication attempts. Please wait a moment and try again."
      is FirebaseAuthException -> when (error.errorCode) {
        "ERROR_OPERATION_NOT_ALLOWED", "OPERATION_NOT_ALLOWED" ->
          "This sign-in method is currently unavailable. Please try another sign-in option."
        "ERROR_USER_DISABLED" ->
          "This account has been disabled. Please contact support."
        "ERROR_EMAIL_ALREADY_IN_USE" ->
          "An account with this email already exists. Please sign in instead."
        "ERROR_INVALID_EMAIL" ->
          "Please enter a valid email address."
        "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
          "Incorrect email or password. Please try again."
        "ERROR_TOO_MANY_REQUESTS" ->
          "Too many authentication attempts. Please wait a moment and try again."
        else -> {
          Log.w(TAG, "Auth error code: ${error.errorCode}")
          "We couldn't verify your sign-in details. Please try again."
        }
      }
      else -> {
        Log.w(TAG, "Unexpected auth failure: ${error.javaClass.simpleName}")
        "We couldn't complete sign-in right now. Please try again."
      }
    }
  }
}
