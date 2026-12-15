package com.example.data.firebase

import android.content.Context
import com.example.data.MenuRepository
import com.example.ui.home.MenuItem
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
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
    const val COLLECTION_MENU_ITEMS = "menu_items"
    const val MAX_INLINE_IMAGE_DATA_URI_CHARS = 200_000
    const val MAX_REMOTE_IMAGE_URL_CHARS = 2_000
  }

  /**
   * Observes menu_items in real time without requiring composite Firestore indexes.
   * Returns all documents sorted by displayOrder so clients can merge or toggle availability.
   */
  fun observeMenuItems(): Flow<List<MenuItem>> = callbackFlow {
    val registration = db.collection(COLLECTION_MENU_ITEMS)
      .addSnapshotListener { snapshot, error ->
        if (error != null) {
          handleFirestoreError(error, OperationType.LIST, COLLECTION_MENU_ITEMS)
          close(error)
          return@addSnapshotListener
        }

        val items = snapshot?.documents?.mapNotNull { doc ->
          val item = doc.toObject(FirestoreMenuItem::class.java) ?: return@mapNotNull null
          val resolvedCode = item.code.ifBlank { doc.id }
          val resolvedAvailable = doc.getBoolean("isAvailable")
            ?: doc.getBoolean("available")
            ?: item.isAvailable
          MenuItem(
            id = resolvedCode,
            name = item.title,
            subtitle = item.subtitle,
            priceTzs = item.basePrice.toInt(),
            imageRes = MenuRepository.getImageResForCode(resolvedCode),
            imageUrl = item.imageUrl?.takeIf { it.isNotBlank() },
            displayOrder = item.displayOrder,
            isAvailable = resolvedAvailable,
            servingUnit = item.servingUnit.trim()
          )
        }.orEmpty()
          .sortedWith(compareBy<MenuItem> { it.displayOrder }.thenBy { it.name.lowercase() })

        trySend(items)
      }

    awaitClose { registration.remove() }
  }

  suspend fun getMenuItems(): Result<List<MenuItem>> {
    return try {
      val snapshot = db.collection(COLLECTION_MENU_ITEMS)
        .get()
        .awaitResult()

      val items = snapshot.documents.mapNotNull { doc ->
        val item = doc.toObject(FirestoreMenuItem::class.java) ?: return@mapNotNull null
        val resolvedCode = item.code.ifBlank { doc.id }
        val resolvedAvailable = doc.getBoolean("isAvailable")
          ?: doc.getBoolean("available")
          ?: item.isAvailable
        MenuItem(
          id = resolvedCode,
          name = item.title,
          subtitle = item.subtitle,
          priceTzs = item.basePrice.toInt(),
          imageRes = MenuRepository.getImageResForCode(resolvedCode),
          imageUrl = item.imageUrl?.takeIf { it.isNotBlank() },
          displayOrder = item.displayOrder,
          isAvailable = resolvedAvailable,
          servingUnit = item.servingUnit.trim()
        )
      }.sortedWith(compareBy<MenuItem> { it.displayOrder }.thenBy { it.name.lowercase() })
      Result.success(items)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, COLLECTION_MENU_ITEMS)
      Result.failure(e)
    }
  }

  suspend fun upsertMenuItem(item: MenuItem): Result<MenuItem> {
    val code = item.id.trim()
    if (!com.example.domain.InputValidator.isValidDocumentId(code)) {
      return Result.failure(IllegalArgumentException("Invalid menu item code."))
    }
    return try {
      val cleanTitle = com.example.domain.InputValidator.sanitizeSingleLine(item.name, 120)
      val cleanSubtitle = com.example.domain.InputValidator.sanitizeSingleLine(item.subtitle, 240)
      val rawImageUrl = item.imageUrl?.trim()?.takeIf { it.isNotBlank() }
      val cleanImageUrl = when {
        rawImageUrl == null -> null
        rawImageUrl.startsWith("data:image/", ignoreCase = true) -> {
          if (rawImageUrl.length > MAX_INLINE_IMAGE_DATA_URI_CHARS) {
            return Result.failure(
              IllegalArgumentException("Selected product image is too large to save. Please choose a smaller photo.")
            )
          }
          rawImageUrl
        }
        else -> {
          if (rawImageUrl.length > MAX_REMOTE_IMAGE_URL_CHARS) {
            return Result.failure(IllegalArgumentException("Product image URL exceeds allowed length."))
          }
          rawImageUrl
        }
      }
      val cleanServingUnit = item.servingUnit.trim().take(40)
      val payload = buildMap<String, Any> {
        put("code", code)
        put("title", cleanTitle)
        put("subtitle", cleanSubtitle)
        put("basePrice", item.priceTzs.coerceAtLeast(0).toLong())
        put("displayOrder", item.displayOrder.coerceAtLeast(0))
        put("isAvailable", item.isAvailable)
        cleanImageUrl?.let { put("imageUrl", it) }
        put("servingUnit", cleanServingUnit)
      }
      db.collection(COLLECTION_MENU_ITEMS)
        .document(code)
        .set(payload, SetOptions.merge())
        .awaitResult()
      Result.success(item)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_MENU_ITEMS/${item.id}")
      Result.failure(e)
    }
  }

  suspend fun deleteMenuItem(itemCode: String): Result<Unit> {
    return try {
      db.collection(COLLECTION_MENU_ITEMS)
        .document(itemCode.trim())
        .delete()
        .awaitResult()
      Result.success(Unit)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "$COLLECTION_MENU_ITEMS/$itemCode")
      Result.failure(e)
    }
  }
}
