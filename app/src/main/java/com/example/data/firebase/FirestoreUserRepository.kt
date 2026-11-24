package com.example.data.firebase

import android.content.Context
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
 * Cloud Firestore repository for /users/{userId} profiles.
 * Never self-assigns ADMIN privileges during client profile provisioning.
 */
class FirestoreUserRepository(
  private val db: FirebaseFirestore
) {
  constructor(context: Context) : this(FirebaseClient.getFirestore(context))

  companion object {
    const val COLLECTION_USERS = "users"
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
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, COLLECTION_USERS)
      Result.failure(e)
    }
  }

  /**
   * Retrieves the existing /users/{uid} profile without overwriting customized fields or roles,
   * syncing the latest Google profile photoUrl when available, or creates a new profile
   * with default CUSTOMER role if none exists yet.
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
          val safeRole = existingProfile.role.takeIf { it == "CUSTOMER" || it == "ADMIN" } ?: "CUSTOMER"
          var resolvedExistingPhoto = existingProfile.photoUrl?.trim()?.takeIf { it.isNotBlank() }
          if (incomingPhotoUrl != null && incomingPhotoUrl != resolvedExistingPhoto) {
            try {
              docRef.update(
                mapOf(
                  "photoUrl" to incomingPhotoUrl,
                  "updatedAt" to FieldValue.serverTimestamp()
                )
              ).awaitResult()
              resolvedExistingPhoto = incomingPhotoUrl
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

      val payload = buildMap<String, Any> {
        put("uid", user.uid)
        put("email", resolvedEmail)
        put("fullName", resolvedName)
        put("phone", resolvedPhone)
        put("role", "CUSTOMER")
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
          role = "CUSTOMER",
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
      val existingRole = existing.getString("role")?.takeIf { it == "CUSTOMER" || it == "ADMIN" } ?: "CUSTOMER"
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
          put("role", "CUSTOMER")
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
          role = if (existing.exists()) existingRole else "CUSTOMER",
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
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, docRef.path)
      Result.failure(e)
    }
  }
}
