package com.example.data.firebase

import android.content.Context
import com.example.data.UserSessionManager
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Cloud Firestore repository for /users/{userId} profiles and /role_assignments/{emailId}.
 * Enforces verified-email resolution across CUSTOMER, STAFF, and DEVELOPER roles.
 */
class FirestoreUserRepository(
  private val db: FirebaseFirestore
) {
  constructor(context: Context) : this(FirebaseClient.getFirestore(context))

  companion object {
    const val COLLECTION_USERS = "users"
    const val COLLECTION_ROLE_ASSIGNMENTS = "role_assignments"
    private val EMAIL_DOC_REGEX = Regex("^[a-z0-9_.+-]+@[a-z0-9.-]+\\.[a-z]{2,}$")
  }

  fun observeAllUsers(): Flow<List<FirestoreUserProfile>> {
    return db.collection(COLLECTION_USERS)
      .snapshots()
      .map { snapshot ->
        snapshot.documents
          .mapNotNull { it.toObject(FirestoreUserProfile::class.java) }
          .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
      }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .firstOrNull { it is com.google.firebase.firestore.FirebaseFirestoreException }
          as? com.google.firebase.firestore.FirebaseFirestoreException
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null) {
          handleFirestoreError(toLog, OperationType.LIST, COLLECTION_USERS)
        }
        throw error
      }
  }

  suspend fun getAllUsers(): Result<List<FirestoreUserProfile>> {
    return try {
      val snapshot = db.collection(COLLECTION_USERS).get().awaitResult()
      val users = snapshot.documents
        .mapNotNull { it.toObject(FirestoreUserProfile::class.java) }
        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
      Result.success(users)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, COLLECTION_USERS)
      Result.failure(e)
    }
  }

  fun observeRoleAssignments(): Flow<List<FirestoreRoleAssignment>> {
    return db.collection(COLLECTION_ROLE_ASSIGNMENTS)
      .snapshots()
      .map { snapshot ->
        snapshot.documents
          .mapNotNull { doc ->
            doc.toObject(FirestoreRoleAssignment::class.java)?.let { item ->
              item.copy(
                id = doc.id,
                email = item.email.ifBlank { doc.id },
                role = UserSessionManager.normalizeRole(item.role)
              )
            }
          }
          .sortedBy { it.email.lowercase() }
      }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .firstOrNull { it is com.google.firebase.firestore.FirebaseFirestoreException }
          as? com.google.firebase.firestore.FirebaseFirestoreException
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null) {
          handleFirestoreError(toLog, OperationType.LIST, COLLECTION_ROLE_ASSIGNMENTS)
        }
        throw error
      }
  }

  /**
   * Assigns CUSTOMER or ADMIN role to a verified email in /role_assignments/{emailLower}
   * and synchronizes any matching registered user profile in /users/{uid}.
   */
  suspend fun assignUserRoleByEmail(
    email: String,
    role: String,
    actorUid: String,
    actorEmail: String
  ): Result<Unit> {
    val cleanEmail = email.trim().lowercase()
    if (!EMAIL_DOC_REGEX.matches(cleanEmail)) {
      return Result.failure(IllegalArgumentException("Please enter a valid email address."))
    }
    val normalizedRole = UserSessionManager.normalizeRole(role)
    if (UserSessionManager.isWhitelistedAdminEmail(cleanEmail) && normalizedRole != UserSessionManager.ROLE_ADMIN) {
      return Result.failure(IllegalArgumentException("Owner Admin accounts cannot be downgraded."))
    }

    val assignmentRef = db.collection(COLLECTION_ROLE_ASSIGNMENTS).document(cleanEmail)
    return try {
      val existingAssignment = assignmentRef.get().awaitResult()
      val payload = buildMap<String, Any> {
        put("email", cleanEmail)
        put("role", normalizedRole)
        if (actorUid.isNotBlank()) put("assignedByUid", actorUid)
        if (actorEmail.isNotBlank()) put("assignedByEmail", actorEmail.trim().lowercase())
        if (!existingAssignment.exists()) {
          put("createdAt", FieldValue.serverTimestamp())
        }
        put("updatedAt", FieldValue.serverTimestamp())
      }
      assignmentRef.set(payload, SetOptions.merge()).awaitResult()

      // Best-effort sync to existing registered user profile(s) matching this email without full collection scan
      try {
        val usersSnap = db.collection(COLLECTION_USERS)
          .whereEqualTo("email", cleanEmail)
          .get()
          .awaitResult()
        usersSnap.documents.forEach { userDoc ->
          userDoc.reference.update(
            mapOf(
              "role" to normalizedRole,
              "updatedAt" to FieldValue.serverTimestamp()
            )
          ).awaitResult()
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, COLLECTION_USERS)
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, assignmentRef.path)
      Result.failure(e)
    }
  }

  /**
   * Removes an explicit team role assignment so the user returns to CUSTOMER access.
   */
  suspend fun removeRoleAssignment(email: String): Result<Unit> {
    val cleanEmail = email.trim().lowercase()
    if (!EMAIL_DOC_REGEX.matches(cleanEmail)) {
      return Result.failure(IllegalArgumentException("Invalid email address."))
    }
    if (UserSessionManager.isWhitelistedAdminEmail(cleanEmail)) {
      return Result.failure(IllegalArgumentException("Owner Admin accounts cannot be removed."))
    }

    val assignmentRef = db.collection(COLLECTION_ROLE_ASSIGNMENTS).document(cleanEmail)
    return try {
      assignmentRef.delete().awaitResult()
      try {
        val usersSnap = db.collection(COLLECTION_USERS)
          .whereEqualTo("email", cleanEmail)
          .get()
          .awaitResult()
        usersSnap.documents.forEach { userDoc ->
          userDoc.reference.update(
            mapOf(
              "role" to UserSessionManager.ROLE_CUSTOMER,
              "updatedAt" to FieldValue.serverTimestamp()
            )
          ).awaitResult()
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, COLLECTION_USERS)
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, assignmentRef.path)
      Result.failure(e)
    }
  }

  private suspend fun fetchRoleAssignmentForEmail(emailLower: String): String? {
    if (emailLower.isBlank() || !EMAIL_DOC_REGEX.matches(emailLower)) return null
    return try {
      val snap = db.collection(COLLECTION_ROLE_ASSIGNMENTS).document(emailLower).get().awaitResult()
      if (snap.exists()) {
        UserSessionManager.normalizeRole(snap.getString("role"))
      } else {
        null
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }
  }

  private suspend fun resolveEffectiveRole(
    user: FirebaseUser,
    existingProfileRole: String?
  ): Pair<String, Boolean> {
    if (!user.isEmailVerified) {
      return UserSessionManager.ROLE_CUSTOMER to false
    }
    val emailLower = (user.email ?: "").trim().lowercase()
    if (UserSessionManager.isWhitelistedAdminEmail(emailLower)) {
      return UserSessionManager.ROLE_ADMIN to true
    }
    val assignedRole = fetchRoleAssignmentForEmail(emailLower)
    if (assignedRole != null) {
      return assignedRole to true
    }
    val normalizedExisting = UserSessionManager.normalizeRole(existingProfileRole)
    return normalizedExisting to false
  }

  suspend fun getAssignedRoleForUser(user: FirebaseUser): String {
    if (!user.isEmailVerified) return UserSessionManager.ROLE_CUSTOMER
    val profile = getUserProfile(user.uid).getOrNull()
    return resolveEffectiveRole(user, profile?.role).first
  }

  /**
   * Retrieves the existing /users/{uid} profile without overwriting customized fields or unauthorized roles,
   * resolves authoritative role from bootstrap allowlist or /role_assignments/{email},
   * syncs the latest Google profile photoUrl when available, or creates a new profile if none exists yet.
   */
  suspend fun getOrCreateCustomerProfile(
    user: FirebaseUser,
    fallbackFullName: String? = null,
    fallbackPhone: String? = null,
    fallbackPhotoUrl: String? = null
  ): Result<FirestoreUserProfile> {
    val docRef = db.collection(COLLECTION_USERS).document(user.uid)
    return try {
      val incomingPhotoUrl = (fallbackPhotoUrl?.trim()?.takeIf { it.isNotBlank() }
        ?: user.photoUrl?.toString()?.trim()?.takeIf { it.isNotBlank() })?.take(1000)

      val existing = docRef.get().awaitResult()
      if (existing.exists()) {
        val existingProfile = existing.toObject(FirestoreUserProfile::class.java)
        if (existingProfile != null && existingProfile.uid.isNotBlank()) {
          val (safeRole, canSyncRoleUpdate) = resolveEffectiveRole(user, existingProfile.role)
          var resolvedExistingPhoto = existingProfile.photoUrl?.trim()?.takeIf { it.isNotBlank() }

          val updates = mutableMapOf<String, Any>()
          if (incomingPhotoUrl != null && incomingPhotoUrl != resolvedExistingPhoto) {
            updates["photoUrl"] = incomingPhotoUrl
          }
          val shouldWriteRole = safeRole != existingProfile.role &&
            (canSyncRoleUpdate || safeRole == UserSessionManager.ROLE_CUSTOMER)
          if (shouldWriteRole) {
            updates["role"] = safeRole
          }
          if (updates.isNotEmpty()) {
            updates["updatedAt"] = FieldValue.serverTimestamp()
            try {
              docRef.update(updates).awaitResult()
              if (updates.containsKey("photoUrl")) {
                resolvedExistingPhoto = incomingPhotoUrl
              }
            } catch (e: CancellationException) {
              throw e
            } catch (e: Exception) {
              handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            }
          }
          return Result.success(
            existingProfile.copy(
              id = user.uid,
              role = safeRole,
              photoUrl = resolvedExistingPhoto
            )
          )
        }
      }

      val resolvedEmail = (user.email ?: existing.getString("email") ?: "").trim()
      val emailPrefixName = resolvedEmail.substringBefore("@").takeIf { it.isNotBlank() }
      val resolvedName = (fallbackFullName?.takeIf { it.isNotBlank() }
        ?: user.displayName?.takeIf { it.isNotBlank() }
        ?: existing.getString("fullName")?.takeIf { it.isNotBlank() }
        ?: emailPrefixName
        ?: "Valued Customer").trim().take(120)
      val resolvedPhone = (fallbackPhone?.takeIf { it.isNotBlank() }
        ?: user.phoneNumber?.takeIf { it.isNotBlank() }
        ?: existing.getString("phone")
        ?: "").trim().take(40)
      val resolvedPhotoUrl = incomingPhotoUrl
        ?: existing.getString("photoUrl")?.trim()?.takeIf { it.isNotBlank() }?.take(1000)

      val (initialRole, _) = resolveEffectiveRole(user, UserSessionManager.ROLE_CUSTOMER)

      val payload = buildMap<String, Any> {
        put("uid", user.uid)
        put("email", resolvedEmail)
        put("fullName", resolvedName)
        put("phone", resolvedPhone)
        put("role", initialRole)
        resolvedPhotoUrl?.let { put("photoUrl", it) }
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
      }

      docRef.set(payload).awaitResult()
      Result.success(
        FirestoreUserProfile(
          id = user.uid,
          uid = user.uid,
          email = resolvedEmail,
          fullName = resolvedName,
          phone = resolvedPhone,
          role = initialRole,
          photoUrl = resolvedPhotoUrl
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun upsertCustomerProfile(
    user: FirebaseUser,
    fallbackFullName: String? = null,
    fallbackPhone: String? = null,
    fallbackPhotoUrl: String? = null
  ): Result<FirestoreUserProfile> {
    val docRef = db.collection(COLLECTION_USERS).document(user.uid)
    return try {
      val existing = docRef.get().awaitResult()
      val (resolvedRole, _) = resolveEffectiveRole(user, existing.getString("role"))
      val resolvedEmail = (user.email ?: existing.getString("email") ?: "").trim()
      val emailPrefixName = resolvedEmail.substringBefore("@").takeIf { it.isNotBlank() }
      val resolvedName = (fallbackFullName?.takeIf { it.isNotBlank() }
        ?: existing.getString("fullName")?.takeIf { it.isNotBlank() }
        ?: user.displayName?.takeIf { it.isNotBlank() }
        ?: emailPrefixName
        ?: "Valued Customer").trim().take(120)
      val resolvedPhone = (fallbackPhone?.takeIf { it.isNotBlank() }
        ?: existing.getString("phone")?.takeIf { it.isNotBlank() }
        ?: user.phoneNumber?.takeIf { it.isNotBlank() }
        ?: "").trim().take(40)
      val resolvedPhotoUrl = (fallbackPhotoUrl?.trim()?.takeIf { it.isNotBlank() }
        ?: user.photoUrl?.toString()?.trim()?.takeIf { it.isNotBlank() }
        ?: existing.getString("photoUrl")?.trim()?.takeIf { it.isNotBlank() })?.take(1000)

      val payload = buildMap<String, Any> {
        put("uid", user.uid)
        put("email", resolvedEmail)
        put("fullName", resolvedName)
        put("phone", resolvedPhone)
        resolvedPhotoUrl?.let { put("photoUrl", it) }
        put("updatedAt", FieldValue.serverTimestamp())
        if (!existing.exists()) {
          put("role", resolvedRole)
          put("createdAt", FieldValue.serverTimestamp())
        }
      }

      docRef.set(payload, SetOptions.merge()).awaitResult()
      Result.success(
        FirestoreUserProfile(
          id = user.uid,
          uid = user.uid,
          email = resolvedEmail,
          fullName = resolvedName,
          phone = resolvedPhone,
          role = resolvedRole,
          photoUrl = resolvedPhotoUrl
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun getUserProfile(uid: String): Result<FirestoreUserProfile?> {
    val docRef = db.collection(COLLECTION_USERS).document(uid)
    return try {
      val snapshot = docRef.get().awaitResult()
      if (!snapshot.exists()) {
        Result.success(null)
      } else {
        Result.success(snapshot.toObject(FirestoreUserProfile::class.java))
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun deleteUserProfile(uid: String): Result<Unit> {
    val docRef = db.collection(COLLECTION_USERS).document(uid)
    return try {
      docRef.delete().awaitResult()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      Result.failure(e)
    }
  }
}
