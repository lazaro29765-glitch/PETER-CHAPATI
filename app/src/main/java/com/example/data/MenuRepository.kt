package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.R
import com.example.data.firebase.FirebaseClient
import com.example.data.firebase.FirebaseStorageRepository
import com.example.data.firebase.FirestoreMenuRepository
import com.example.ui.components.MenuImagePrefetcher
import com.example.ui.components.MenuImageProcessor
import com.example.ui.home.CategoryItem
import com.example.ui.home.MenuItem
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Repository for PETER CHAPATI menu items and options.
 * Synchronizes menu items in real time from Cloud Firestore (menu_items collection)
 * so Admin Product Settings updates immediately reflect in the Customer app.
 */
object MenuRepository {
  private const val TAG = "MenuRepository"
  private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  val DEFAULT_APPROVED_MENU: List<MenuItem> = listOf(
    MenuItem(
      id = "chapati",
      name = "Chapati",
      subtitle = "Fresh handmade flaky chapati",
      priceTzs = 600,
      imageRes = R.drawable.food_chapati,
      displayOrder = 1,
      servingUnit = "piece"
    ),
    MenuItem(
      id = "beans",
      name = "Beans",
      subtitle = "Slow-cooked spiced yellow beans",
      priceTzs = 500,
      imageRes = R.drawable.food_beans,
      displayOrder = 2,
      servingUnit = "bowl"
    ),
    MenuItem(
      id = "milk",
      name = "Hot Milk",
      subtitle = "Steaming hot fresh whole milk",
      priceTzs = 1000,
      imageRes = R.drawable.cat_milk,
      displayOrder = 3,
      servingUnit = "mug"
    ),
    MenuItem(
      id = "juice",
      name = "Fresh Juice",
      subtitle = "100% pure cold-pressed fruit juice",
      priceTzs = 1000,
      imageRes = R.drawable.cat_juice,
      displayOrder = 4,
      servingUnit = "glass"
    ),
    MenuItem(
      id = "maini",
      name = "Maini Roast",
      subtitle = "Pan-roasted tender spiced liver",
      priceTzs = 1500,
      imageRes = R.drawable.cat_maini,
      displayOrder = 5,
      servingUnit = "bowl"
    )
  )

  private val DEFAULT_IDS: Set<String> = DEFAULT_APPROVED_MENU.map { it.id.lowercase() }.toSet()

  private val _menuItemsFlow = MutableStateFlow<List<MenuItem>>(DEFAULT_APPROVED_MENU)
  val menuItemsFlow: StateFlow<List<MenuItem>> = _menuItemsFlow.asStateFlow()

  private val _menuSyncError = MutableStateFlow<String?>(null)
  val menuSyncError: StateFlow<String?> = _menuSyncError.asStateFlow()

  @Volatile
  private var cachedMenuItems: List<MenuItem> = DEFAULT_APPROVED_MENU

  @Volatile
  private var realtimeSyncJob: Job? = null

  @Volatile
  private var lastRefreshMillis: Long = 0L
  @Volatile
  private var skipRemoteSyncForTest: Boolean = false
  private const val REFRESH_COOLDOWN_MS = 60_000L

  fun getCategories(): List<CategoryItem> = buildBeltCategories(_menuItemsFlow.value)

  fun buildBeltCategories(
    menuItems: List<MenuItem>,
    maxItems: Int = 5
  ): List<CategoryItem> {
    val activeItems = menuItems.filter { it.isAvailable }
    if (activeItems.isEmpty() || maxItems <= 0) return emptyList()

    val selectedItems = if (activeItems.size <= maxItems) {
      activeItems
    } else {
      val prioritized = activeItems.filter {
        !isBuiltInMenuItem(it.id) || !it.imageUrl.isNullOrBlank()
      }
      val chosenIds = LinkedHashSet<String>()
      prioritized.takeLast(maxItems).forEach { chosenIds.add(it.id.lowercase()) }
      for (item in activeItems) {
        if (chosenIds.size >= maxItems) break
        chosenIds.add(item.id.lowercase())
      }
      activeItems.filter { chosenIds.contains(it.id.lowercase()) }.take(maxItems)
    }

    return selectedItems.map(::mapMenuItemToCategoryItem)
  }

  private fun mapMenuItemToCategoryItem(item: MenuItem): CategoryItem {
    val lowerId = item.id.lowercase()
    val beltLabel = when (lowerId) {
      "milk" -> if (item.name.equals("Hot Milk", ignoreCase = true)) "Milk" else item.name
      "juice" -> if (item.name.equals("Fresh Juice", ignoreCase = true)) "Juice" else item.name
      "maini" -> if (item.name.equals("Maini Roast", ignoreCase = true)) "Livers" else item.name
      else -> item.name
    }
    val beltDrawable = when (lowerId) {
      "chapati" -> R.drawable.cat_chapati
      "beans" -> R.drawable.cat_beans
      "juice" -> R.drawable.cat_juice
      "milk" -> R.drawable.cat_milk
      "maini" -> R.drawable.cat_maini
      else -> item.imageRes
    }
    return CategoryItem(
      id = item.id,
      name = beltLabel,
      imageRes = beltDrawable,
      imageUrl = item.imageUrl,
      isBold = lowerId == "chapati"
    )
  }

  fun getSignatureKitchenMenu(): List<MenuItem> {
    return if (cachedMenuItems.isEmpty()) DEFAULT_APPROVED_MENU else cachedMenuItems
  }

  fun findMenuItemById(id: String): MenuItem? {
    return _menuItemsFlow.value.find { it.id.equals(id, ignoreCase = true) }
      ?: DEFAULT_APPROVED_MENU.find { it.id.equals(id, ignoreCase = true) }
  }

  fun isBuiltInMenuItem(id: String): Boolean {
    return DEFAULT_IDS.contains(id.lowercase())
  }

  fun getImageUrlForCode(code: String): String? {
    return _menuItemsFlow.value.find { it.id.equals(code, ignoreCase = true) }?.imageUrl
  }

  fun startRealtimeSync(context: Context) {
    if (skipRemoteSyncForTest) return
    if (realtimeSyncJob?.isActive == true) return
    val appContext = context.applicationContext
    if (!isFirebaseInitialized(appContext)) return

    realtimeSyncJob = repoScope.launch {
      try {
        FirestoreMenuRepository(appContext)
          .observeMenuItems()
          .catch { error ->
            Log.d(TAG, "Realtime menu listener error: ${error.message}")
            _menuSyncError.value = error.message
          }
          .collect { remoteItems ->
            _menuSyncError.value = null
            val merged = mergeRemoteWithDefaults(remoteItems)
            setCachedMenuItems(merged)
            MenuImagePrefetcher.prefetch(appContext, merged.map { it.imageUrl })
          }
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.d(TAG, "Unable to attach realtime menu sync: ${e.message}")
      }
    }
  }

  suspend fun refreshMenuFromFirestore(
    context: Context,
    force: Boolean = false
  ): Result<List<MenuItem>> {
    if (skipRemoteSyncForTest) {
      return Result.success(getSignatureKitchenMenu())
    }
    startRealtimeSync(context)
    if (!isFirebaseInitialized(context)) {
      return Result.success(getSignatureKitchenMenu())
    }
    val now = System.currentTimeMillis()
    if (!force &&
      realtimeSyncJob?.isActive == true &&
      cachedMenuItems.isNotEmpty() &&
      now - lastRefreshMillis < REFRESH_COOLDOWN_MS
    ) {
      return Result.success(cachedMenuItems)
    }
    return try {
      val result = FirestoreMenuRepository(context).getMenuItems()
      if (result.isSuccess) {
        lastRefreshMillis = System.currentTimeMillis()
        val remoteItems = result.getOrNull().orEmpty()
        val merged = mergeRemoteWithDefaults(remoteItems)
        setCachedMenuItems(merged)
        MenuImagePrefetcher.prefetch(context, merged.map { it.imageUrl })
        Result.success(merged)
      } else {
        Result.failure(
          result.exceptionOrNull() ?: IllegalStateException("Unable to load menu from Cloud Firestore.")
        )
      }
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  /**
   * Saves a new menu product or updates an existing product's image, title, subtitle, and price.
   * Immediately updates local reactive state AND persists to Cloud Firestore for live customer sync.
   */
  suspend fun saveAdminMenuProduct(
    context: Context,
    existingId: String? = null,
    name: String,
    subtitle: String,
    priceTzs: Int,
    pickedImageUri: Uri? = null,
    existingImageUrl: String? = null,
    servingUnit: String = ""
  ): Result<MenuItem> {
    val cleanName = name.trim()
    val cleanSubtitle = subtitle.trim().ifBlank { "Freshly prepared at PETER CHAPATI" }
    val cleanServingUnit = com.example.domain.ProductServingUnit.fromExplicitOrNull(servingUnit)?.id.orEmpty()
    if (cleanName.isBlank()) {
      return Result.failure(IllegalArgumentException("Please enter a product name."))
    }
    if (priceTzs <= 0) {
      return Result.failure(IllegalArgumentException("Please enter a valid price in TZS."))
    }

    val currentList = _menuItemsFlow.value
    val existingItem = existingId?.let { id -> currentList.find { it.id.equals(id, ignoreCase = true) } }
    val resolvedId = existingItem?.id ?: generateUniqueProductCode(cleanName, currentList)
    val resolvedOrder = existingItem?.displayOrder ?: ((currentList.maxOfOrNull { it.displayOrder } ?: 0) + 1)

    // Process picked image (upload to Storage if available, else store compact compressed JPEG data URI)
    var resolvedImageUrl: String? = existingImageUrl?.takeIf { it.isNotBlank() }
    if (pickedImageUri != null) {
      val compressedBytes = MenuImageProcessor.compressUriToJpegBytes(context, pickedImageUri)
        ?: return Result.failure(IllegalStateException("We couldn't read the selected image. Please choose another photo."))
      val uploadedUrl = if (isFirebaseSignedIn(context)) {
        withTimeoutOrNull(10_000L) {
          try {
            FirebaseStorageRepository()
              .uploadMenuImageBytes(
                itemCode = resolvedId,
                fileName = "product_${System.currentTimeMillis()}.jpg",
                bytes = compressedBytes
              )
              .getOrNull()
          } catch (_: Exception) {
            null
          }
        }
      } else {
        null
      }
      resolvedImageUrl = uploadedUrl ?: MenuImageProcessor.toDataUri(compressedBytes)
    }

    val newItem = MenuItem(
      id = resolvedId,
      name = cleanName,
      subtitle = cleanSubtitle,
      priceTzs = priceTzs,
      imageRes = getImageResForCode(resolvedId),
      imageUrl = resolvedImageUrl,
      displayOrder = resolvedOrder,
      isAvailable = true,
      servingUnit = cleanServingUnit
    )

    if (isFirebaseSignedIn(context)) {
      val remoteResult = FirestoreMenuRepository(context).upsertMenuItem(newItem)
      if (remoteResult.isFailure) {
        return Result.failure(
          remoteResult.exceptionOrNull() ?: IllegalStateException("Could not sync product to menu.")
        )
      }
    }

    val updatedList = if (existingItem != null) {
      currentList.map { if (it.id.equals(resolvedId, ignoreCase = true)) newItem else it }
    } else {
      currentList + newItem
    }
    setCachedMenuItems(updatedList)
    MenuImagePrefetcher.prefetch(context, listOf(newItem.imageUrl))
    return Result.success(newItem)
  }

  suspend fun removeAdminMenuProduct(context: Context, itemId: String): Result<Unit> {
    val currentList = _menuItemsFlow.value
    if (currentList.size <= 1) {
      return Result.failure(IllegalStateException("At least one product must remain on the menu."))
    }

    val targetItem = currentList.find { it.id.equals(itemId, ignoreCase = true) }
      ?: DEFAULT_APPROVED_MENU.find { it.id.equals(itemId, ignoreCase = true) }

    if (isFirebaseSignedIn(context)) {
      val remoteResult = if (isBuiltInMenuItem(itemId)) {
        val unavailableItem = (targetItem ?: MenuItem(
          id = itemId,
          name = itemId,
          subtitle = "",
          priceTzs = 0,
          imageRes = getImageResForCode(itemId)
        )).copy(isAvailable = false)
        FirestoreMenuRepository(context).upsertMenuItem(unavailableItem).map { }
      } else {
        FirestoreMenuRepository(context).deleteMenuItem(itemId)
      }
      if (remoteResult.isFailure) {
        return Result.failure(
          remoteResult.exceptionOrNull() ?: IllegalStateException("Could not remove product from menu.")
        )
      }
    }
    setCachedMenuItems(currentList.filterNot { it.id.equals(itemId, ignoreCase = true) })
    return Result.success(Unit)
  }

  fun mergeRemoteWithDefaults(remoteItems: List<MenuItem>): List<MenuItem> {
    if (remoteItems.isEmpty()) return DEFAULT_APPROVED_MENU
    val remoteById = remoteItems.associateBy { it.id.lowercase() }

    val mergedDefaults = DEFAULT_APPROVED_MENU.mapNotNull { def ->
      val remote = remoteById[def.id.lowercase()]
      when {
        remote == null -> def
        !remote.isAvailable -> null
        remote.servingUnit.isBlank() -> remote.copy(servingUnit = def.servingUnit)
        else -> remote
      }
    }

    val customRemoteItems = remoteItems
      .filter { !DEFAULT_IDS.contains(it.id.lowercase()) && it.isAvailable }
      .sortedWith(compareBy<MenuItem> { it.displayOrder }.thenBy { it.name.lowercase() })

    return mergedDefaults + customRemoteItems
  }

  private fun generateUniqueProductCode(name: String, existing: List<MenuItem>): String {
    val baseSlug = name.lowercase()
      .replace(Regex("[^a-z0-9]+"), "_")
      .trim('_')
      .take(28)
      .ifBlank { "menu_item" }
    val existingIds = existing.map { it.id.lowercase() }.toSet()
    if (!existingIds.contains(baseSlug)) return baseSlug
    var suffix = 2
    while (existingIds.contains("${baseSlug}_$suffix")) {
      suffix++
    }
    return "${baseSlug}_$suffix"
  }

  private fun isFirebaseInitialized(context: Context): Boolean = FirebaseClient.isInitialized(context)

  private fun isFirebaseSignedIn(context: Context): Boolean = FirebaseClient.isSignedIn(context)

  fun stopRealtimeSync() {
    realtimeSyncJob?.cancel()
    realtimeSyncJob = null
  }

  fun setCachedMenuItems(items: List<MenuItem>) {
    cachedMenuItems = items
    _menuItemsFlow.value = items
  }

  internal fun setSkipRemoteSyncForTest(skip: Boolean) {
    skipRemoteSyncForTest = skip
    if (skip) stopRealtimeSync()
  }

  fun resetForTest() {
    skipRemoteSyncForTest = false
    stopRealtimeSync()
    lastRefreshMillis = 0L
    _menuSyncError.value = null
    setCachedMenuItems(DEFAULT_APPROVED_MENU)
  }

  fun getImageResForCode(code: String): Int {
    return when (code.lowercase()) {
      "chapati" -> R.drawable.food_chapati
      "beans" -> R.drawable.food_beans
      "milk" -> R.drawable.cat_milk
      "juice" -> R.drawable.cat_juice
      "maini" -> R.drawable.cat_maini
      else -> R.drawable.food_chapati
    }
  }
}
