package com.example.data.firebase

import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageReference
import com.google.firebase.storage.storage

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
  }

  fun menuAssetReference(itemCode: String, fileName: String): StorageReference {
    return storage.reference.child("$PATH_MENU_ASSETS/$itemCode/$fileName")
  }

  fun userAvatarReference(uid: String): StorageReference {
    return storage.reference.child("$PATH_USER_AVATARS/$uid/avatar.jpg")
  }

  suspend fun uploadMenuImageBytes(
    itemCode: String,
    fileName: String,
    bytes: ByteArray
  ): Result<String> {
    return try {
      val ref = menuAssetReference(itemCode, fileName)
      ref.putBytes(bytes).awaitResult()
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
    return try {
      storage.reference.child(storagePath).delete().awaitResult()
      Result.success(Unit)
    } catch (e: Exception) {
      Log.e(TAG, "Failed to delete storage asset $storagePath", e)
      Result.failure(e)
    }
  }
}
