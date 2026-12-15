package com.example.data.firebase

import android.net.Uri
import android.util.Log
import com.example.domain.InputValidator
import com.google.firebase.Firebase
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageReference
import com.google.firebase.storage.storage
import com.google.firebase.storage.storageMetadata

/**
 * Cloud Storage for Firebase repository.
 * Prepared for authentic menu item imagery, user profile photos, and receipt/attachment uploads.
 * Bucket is configured automatically from google-services.json.
 */
class FirebaseStorageRepository(
  private val storage: FirebaseStorage = Firebase.storage
) {
  companion object {
    private const val TAG = "FirebaseStorageRepo"
    private const val PATH_MENU_ASSETS = "menu-assets"
    private const val PATH_USER_AVATARS = "user-avatars"
    private const val MAX_IMAGE_BYTES = 5 * 1024 * 1024
  }

  fun menuAssetReference(itemCode: String, fileName: String): StorageReference {
    val cleanCode = itemCode.trim()
    val cleanFile = fileName.trim()
    require(InputValidator.isValidDocumentId(cleanCode)) { "Invalid menu item code." }
    require(InputValidator.isValidDocumentId(cleanFile)) { "Invalid storage file name." }
    return storage.reference.child("$PATH_MENU_ASSETS/$cleanCode/$cleanFile")
  }

  fun userAvatarReference(uid: String): StorageReference {
    val cleanUid = uid.trim()
    require(InputValidator.isValidDocumentId(cleanUid)) { "Invalid user identifier." }
    return storage.reference.child("$PATH_USER_AVATARS/$cleanUid/avatar.jpg")
  }

  suspend fun uploadMenuImageBytes(
    itemCode: String,
    fileName: String,
    bytes: ByteArray
  ): Result<String> {
    if (bytes.isEmpty() || bytes.size > MAX_IMAGE_BYTES) {
      return Result.failure(IllegalArgumentException("Image must be non-empty and under 5 MB."))
    }
    return try {
      val ref = menuAssetReference(itemCode, fileName)
      val metadata = storageMetadata {
        contentType = "image/jpeg"
      }
      ref.putBytes(bytes, metadata).awaitResult()
      val downloadUrl = ref.downloadUrl.awaitResult().toString()
      Result.success(downloadUrl)
    } catch (e: Exception) {
      Log.e(TAG, "Failed to upload menu image for $itemCode", e)
      Result.failure(e)
    }
  }

  suspend fun uploadUserAvatarUri(uid: String, imageUri: Uri): Result<String> {
    return try {
      val ref = userAvatarReference(uid)
      ref.putFile(imageUri).awaitResult()
      val downloadUrl = ref.downloadUrl.awaitResult().toString()
      Result.success(downloadUrl)
    } catch (e: Exception) {
      Log.e(TAG, "Failed to upload avatar for $uid", e)
      Result.failure(e)
    }
  }

  suspend fun deleteAsset(storagePath: String): Result<Unit> {
    val cleanPath = storagePath.trim().trimStart('/')
    if (cleanPath.isBlank() || cleanPath.contains("..")) {
      return Result.failure(IllegalArgumentException("Invalid storage path."))
    }
    return try {
      storage.reference.child(cleanPath).delete().awaitResult()
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Failed to delete storage asset $cleanPath", e)
      Result.failure(e)
    }
  }
}
