package com.example.data.firebase

import android.content.Context
import com.example.data.MenuRepository
import com.example.ui.home.MenuItem
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Cloud Firestore repository for restaurant menu catalog (menu_items collection).
 */
class FirestoreMenuRepository(
  private val db: FirebaseFirestore
) {
  constructor(context: Context) : this(FirebaseClient.getFirestore(context))

  companion object {
    private const val COLLECTION_MENU_ITEMS = "menu_items"
  }

  fun observeMenuItems(): Flow<List<MenuItem>> = callbackFlow {
    val query = db.collection(COLLECTION_MENU_ITEMS)
      .whereEqualTo("isAvailable", true)
      .orderBy("displayOrder", Query.Direction.ASCENDING)

    val registration = query.addSnapshotListener { snapshot, error ->
      if (error != null) {
        handleFirestoreError(error, OperationType.LIST, COLLECTION_MENU_ITEMS)
        close(error)
        return@addSnapshotListener
      }

      val items = snapshot?.documents?.mapNotNull { doc ->
        val item = doc.toObject(FirestoreMenuItem::class.java) ?: return@mapNotNull null
        val resolvedCode = item.code.ifBlank { doc.id }
        MenuItem(
          id = resolvedCode,
          name = item.title,
          subtitle = item.subtitle,
          priceTzs = item.basePrice.toInt(),
          imageRes = MenuRepository.getImageResForCode(resolvedCode)
        )
      }.orEmpty()

      trySend(items)
    }

    awaitClose { registration.remove() }
  }

  suspend fun getMenuItems(): Result<List<MenuItem>> {
    return try {
      val snapshot = db.collection(COLLECTION_MENU_ITEMS)
        .whereEqualTo("isAvailable", true)
        .orderBy("displayOrder", Query.Direction.ASCENDING)
        .get()
        .awaitResult()

      val items = snapshot.documents.mapNotNull { doc ->
        val item = doc.toObject(FirestoreMenuItem::class.java) ?: return@mapNotNull null
        val resolvedCode = item.code.ifBlank { doc.id }
        MenuItem(
          id = resolvedCode,
          name = item.title,
          subtitle = item.subtitle,
          priceTzs = item.basePrice.toInt(),
          imageRes = MenuRepository.getImageResForCode(resolvedCode)
        )
      }
      Result.success(items)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, COLLECTION_MENU_ITEMS)
      Result.failure(e)
    }
  }
}
