package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.R
import com.example.data.firebase.CustomerAnnouncement
import com.example.data.firebase.FirebaseClient
import com.example.data.firebase.FirebaseStorageRepository
import com.example.data.firebase.OperationType
import com.example.data.firebase.PromoBannerConfig
import com.example.data.firebase.awaitResult
import com.example.data.firebase.handleFirestoreError
import com.example.ui.components.MenuImagePrefetcher
import com.example.ui.components.MenuImageProcessor
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Manages Admin-configurable Customer App Promo Banners and Customer Pop-Up Announcements.
 * Syncs live via Cloud Firestore (`business_settings/promo_banners` and
 * `business_settings/customer_announcement`) with local SharedPreferences caching.
 */
object StorefrontConfigRepository {
  private const val TAG = "StorefrontConfigRepo"
  private const val COLLECTION_SETTINGS = "business_settings"
  private const val DOC_PROMO_BANNERS = "promo_banners"
  private const val DOC_CUSTOMER_ANNOUNCEMENT = "customer_announcement"

  val DEFAULT_PROMO_BANNERS: List<PromoBannerConfig> = listOf(
    PromoBannerConfig(
      id = "banner_chapati",
      title = "Tired of long wait line ?",
      subtitle = "Order early at any time to have your meal prepared without delay.",
      imageUrl = null,
      fallbackImageCode = "chapati",
      targetItemId = "chapati",
      displayOrder = 0
    ),
    PromoBannerConfig(
      id = "banner_delivery",
      title = "Delivered to Your Doorstep",
      subtitle = "Hot & fresh meals delivered swiftly to your home or office in Dar es Salaam.",
      imageUrl = null,
      fallbackImageCode = "delivery",
      targetItemId = "chapati",
      displayOrder = 1
    ),
    PromoBannerConfig(
      id = "banner_maini",
      title = "New Menu: Maini Roast!",
      subtitle = "Tender pan-roasted spiced liver cooked with fresh onions & peppers.",
      imageUrl = null,
      fallbackImageCode = "maini",
      targetItemId = "maini",
      displayOrder = 2
    )
  )

  private val _promoBannersFlow = MutableStateFlow(DEFAULT_PROMO_BANNERS)
  val promoBannersFlow: StateFlow<List<PromoBannerConfig>> = _promoBannersFlow.asStateFlow()

  private val _activeAnnouncementFlow = MutableStateFlow<CustomerAnnouncement?>(null)
  val activeAnnouncementFlow: StateFlow<CustomerAnnouncement?> = _activeAnnouncementFlow.asStateFlow()

  @Volatile
  private var localCacheLoaded = false

  @Volatile
  private var bannerListener: ListenerRegistration? = null

  @Volatile
  private var announcementListener: ListenerRegistration? = null

  fun resolveBannerDrawable(fallbackCode: String): Int {
    return when (fallbackCode.lowercase()) {
      "delivery" -> R.drawable.banner_delivery
      "maini" -> R.drawable.banner_maini
      "beans" -> R.drawable.food_beans
      "milk" -> R.drawable.cat_milk
      "juice" -> R.drawable.cat_juice
      else -> R.drawable.food_chapati
    }
  }

  fun initLocalCacheIfNeeded(context: Context) {
    if (localCacheLoaded) return
    val appContext = context.applicationContext
    try {
      UserSessionManager.getCachedPromoBannersJson(appContext)?.let { rawJson ->
        val parsed = deserializeBanners(rawJson)
        if (parsed.isNotEmpty()) {
          _promoBannersFlow.value = parsed
          MenuImagePrefetcher.prefetch(appContext, parsed.map { it.imageUrl })
        }
      }
      UserSessionManager.getCachedAnnouncementJson(appContext)?.let { rawJson ->
        val parsed = deserializeAnnouncement(rawJson)
        if (parsed != null && parsed.isActive && parsed.title.isNotBlank()) {
          _activeAnnouncementFlow.value = parsed
        }
      }
      localCacheLoaded = true
    } catch (e: Exception) {
      Log.d(TAG, "Unable to load local storefront cache: ${e.message}")
    }
  }

  fun startRealtimeSync(context: Context) {
    val appContext = context.applicationContext
    initLocalCacheIfNeeded(appContext)
    if (!isFirebaseInitialized(appContext)) return

    val db = try {
      FirebaseClient.getFirestore(appContext)
    } catch (_: Exception) {
      return
    }

    if (bannerListener == null) {
      bannerListener = db.collection(COLLECTION_SETTINGS)
        .document(DOC_PROMO_BANNERS)
        .addSnapshotListener { snapshot, error ->
          if (error != null) {
            handleFirestoreError(error, OperationType.GET, "$COLLECTION_SETTINGS/$DOC_PROMO_BANNERS")
            return@addSnapshotListener
          }
          if (snapshot != null && snapshot.exists()) {
            val remoteBanners = parseBannersFromSnapshot(snapshot)
            if (remoteBanners.isNotEmpty()) {
              _promoBannersFlow.value = remoteBanners
              MenuImagePrefetcher.prefetch(appContext, remoteBanners.map { it.imageUrl })
              UserSessionManager.setCachedPromoBannersJson(appContext, serializeBanners(remoteBanners))
            }
          }
        }
    }

    if (announcementListener == null) {
      announcementListener = db.collection(COLLECTION_SETTINGS)
        .document(DOC_CUSTOMER_ANNOUNCEMENT)
        .addSnapshotListener { snapshot, error ->
          if (error != null) {
            handleFirestoreError(error, OperationType.GET, "$COLLECTION_SETTINGS/$DOC_CUSTOMER_ANNOUNCEMENT")
            return@addSnapshotListener
          }
          if (snapshot != null && snapshot.exists()) {
            val parsed = parseAnnouncementFromSnapshot(snapshot)
            if (parsed != null && parsed.isActive && parsed.title.isNotBlank()) {
              _activeAnnouncementFlow.value = parsed
              UserSessionManager.setCachedAnnouncementJson(appContext, serializeAnnouncement(parsed))
            } else {
              _activeAnnouncementFlow.value = null
              UserSessionManager.setCachedAnnouncementJson(appContext, null)
            }
          }
        }
    }
  }

  suspend fun refreshFromServer(context: Context) {
    val appContext = context.applicationContext
    startRealtimeSync(appContext)
    if (!isFirebaseInitialized(appContext)) return
    val db = try {
      FirebaseClient.getFirestore(appContext)
    } catch (_: Exception) {
      return
    }
    try {
      val bannersSnap = db.collection(COLLECTION_SETTINGS)
        .document(DOC_PROMO_BANNERS)
        .get()
        .awaitResult()
      if (bannersSnap.exists()) {
        val parsed = parseBannersFromSnapshot(bannersSnap)
        if (parsed.isNotEmpty()) {
          _promoBannersFlow.value = parsed
          MenuImagePrefetcher.prefetch(appContext, parsed.map { it.imageUrl })
          UserSessionManager.setCachedPromoBannersJson(appContext, serializeBanners(parsed))
        }
      }

      val announcementSnap = db.collection(COLLECTION_SETTINGS)
        .document(DOC_CUSTOMER_ANNOUNCEMENT)
        .get()
        .awaitResult()
      if (announcementSnap.exists()) {
        val parsed = parseAnnouncementFromSnapshot(announcementSnap)
        if (parsed != null && parsed.isActive && parsed.title.isNotBlank()) {
          _activeAnnouncementFlow.value = parsed
          UserSessionManager.setCachedAnnouncementJson(appContext, serializeAnnouncement(parsed))
        } else {
          _activeAnnouncementFlow.value = null
          UserSessionManager.setCachedAnnouncementJson(appContext, null)
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.d(TAG, "Storefront refresh error: ${e.message}")
    }
  }

  suspend fun savePromoBanner(
    context: Context,
    existingId: String? = null,
    title: String,
    subtitle: String,
    targetItemId: String = "chapati",
    pickedImageUri: Uri? = null,
    existingImageUrl: String? = null,
    fallbackImageCode: String? = null
  ): Result<PromoBannerConfig> {
    val appContext = context.applicationContext
    initLocalCacheIfNeeded(appContext)

    val cleanTitle = title.trim()
    val cleanSubtitle = subtitle.trim()
    val cleanTarget = targetItemId.trim().ifBlank { "chapati" }

    if (cleanTitle.isBlank()) {
      return Result.failure(IllegalArgumentException("Please enter a banner title."))
    }
    if (cleanSubtitle.isBlank()) {
      return Result.failure(IllegalArgumentException("Please enter a banner subtitle."))
    }

    val currentList = _promoBannersFlow.value
    val existing = existingId?.let { id -> currentList.find { it.id == id } }
    val resolvedId = existing?.id ?: generateBannerId(cleanTitle, currentList)
    val resolvedOrder = existing?.displayOrder ?: ((currentList.maxOfOrNull { it.displayOrder } ?: -1) + 1)
    val resolvedFallbackCode = fallbackImageCode?.takeIf { it.isNotBlank() }
      ?: existing?.fallbackImageCode
      ?: cleanTarget

    var resolvedImageUrl: String? = existingImageUrl?.takeIf { it.isNotBlank() }
    if (pickedImageUri != null) {
      val compressedBytes = MenuImageProcessor.compressUriToJpegBytes(appContext, pickedImageUri)
        ?: return Result.failure(IllegalStateException("We couldn't read the selected image. Please choose another photo."))
      val uploadedUrl = if (isFirebaseSignedIn(appContext)) {
        withTimeoutOrNull(4500L) {
          try {
            FirebaseStorageRepository()
              .uploadMenuImageBytes(
                itemCode = "banner_$resolvedId",
                fileName = "banner_${System.currentTimeMillis()}.jpg",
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

    val updatedBanner = PromoBannerConfig(
      id = resolvedId,
      title = cleanTitle,
      subtitle = cleanSubtitle,
      imageUrl = resolvedImageUrl,
      fallbackImageCode = resolvedFallbackCode,
      targetItemId = cleanTarget,
      displayOrder = resolvedOrder
    )

    val updatedList = if (existing != null) {
      currentList.map { if (it.id == resolvedId) updatedBanner else it }
    } else {
      currentList + updatedBanner
    }.sortedBy { it.displayOrder }

    if (isFirebaseSignedIn(appContext)) {
      val remoteResult = persistBannersToFirestore(appContext, updatedList)
      if (remoteResult.isFailure) {
        return Result.failure(
          remoteResult.exceptionOrNull() ?: IllegalStateException("Could not save banner changes.")
        )
      }
    }

    _promoBannersFlow.value = updatedList
    UserSessionManager.setCachedPromoBannersJson(appContext, serializeBanners(updatedList))
    localCacheLoaded = true
    return Result.success(updatedBanner)
  }

  suspend fun removePromoBanner(context: Context, bannerId: String): Result<Unit> {
    val appContext = context.applicationContext
    initLocalCacheIfNeeded(appContext)
    val currentList = _promoBannersFlow.value
    if (currentList.size <= 1) {
      return Result.failure(IllegalStateException("At least one banner must remain on the customer home screen."))
    }

    val updatedList = currentList.filterNot { it.id == bannerId }
      .mapIndexed { idx, item -> item.copy(displayOrder = idx) }

    if (isFirebaseSignedIn(appContext)) {
      val remoteResult = persistBannersToFirestore(appContext, updatedList)
      if (remoteResult.isFailure) {
        return Result.failure(
          remoteResult.exceptionOrNull() ?: IllegalStateException("Could not remove banner.")
        )
      }
    }

    _promoBannersFlow.value = updatedList
    UserSessionManager.setCachedPromoBannersJson(appContext, serializeBanners(updatedList))
    localCacheLoaded = true
    return Result.success(Unit)
  }

  suspend fun publishCustomerAnnouncement(
    context: Context,
    title: String,
    message: String,
    badgeText: String = "Announcement",
    actionLabel: String = "",
    targetItemId: String? = null
  ): Result<CustomerAnnouncement> {
    val appContext = context.applicationContext
    val cleanTitle = title.trim()
    val cleanMessage = message.trim()
    val cleanBadge = badgeText.trim().ifBlank { "Announcement" }
    val cleanTarget = targetItemId?.trim()?.takeIf { it.isNotBlank() }
    val cleanAction = if (cleanTarget != null) {
      actionLabel.trim().ifBlank { "Order Now" }
    } else {
      ""
    }

    if (cleanTitle.isBlank()) {
      return Result.failure(IllegalArgumentException("Please enter a notification title."))
    }
    if (cleanMessage.isBlank()) {
      return Result.failure(IllegalArgumentException("Please enter a notification message."))
    }

    val now = System.currentTimeMillis()
    val announcement = CustomerAnnouncement(
      id = "ann_${now}_${UUID.randomUUID().toString().take(6)}",
      title = cleanTitle,
      message = cleanMessage,
      badgeText = cleanBadge,
      actionLabel = cleanAction,
      targetItemId = cleanTarget,
      isActive = true,
      publishedAtMillis = now
    )

    if (isFirebaseSignedIn(appContext)) {
      val remoteResult = persistAnnouncementToFirestore(appContext, announcement)
      if (remoteResult.isFailure) {
        return Result.failure(
          remoteResult.exceptionOrNull() ?: IllegalStateException("Could not send pop-up notification.")
        )
      }
    }

    _activeAnnouncementFlow.value = announcement
    UserSessionManager.setCachedAnnouncementJson(appContext, serializeAnnouncement(announcement))
    localCacheLoaded = true
    return Result.success(announcement)
  }

  suspend fun clearCustomerAnnouncement(context: Context): Result<Unit> {
    val appContext = context.applicationContext
    val inactive = (_activeAnnouncementFlow.value ?: CustomerAnnouncement()).copy(isActive = false)

    if (isFirebaseSignedIn(appContext)) {
      val remoteResult = persistAnnouncementToFirestore(appContext, inactive)
      if (remoteResult.isFailure) {
        return Result.failure(
          remoteResult.exceptionOrNull() ?: IllegalStateException("Could not clear active pop-up notification.")
        )
      }
    }

    _activeAnnouncementFlow.value = null
    UserSessionManager.setCachedAnnouncementJson(appContext, null)
    localCacheLoaded = true
    return Result.success(Unit)
  }

  private suspend fun persistBannersToFirestore(
    context: Context,
    banners: List<PromoBannerConfig>
  ): Result<Unit> {
    return try {
      val bannerMaps = banners.mapIndexed { idx, b ->
        buildMap<String, Any> {
          put("id", b.id)
          put("title", b.title)
          put("subtitle", b.subtitle)
          b.imageUrl?.takeIf { it.isNotBlank() }?.let { put("imageUrl", it) }
          put("fallbackImageCode", b.fallbackImageCode)
          put("targetItemId", b.targetItemId)
          put("displayOrder", idx)
        }
      }
      val payload = mapOf(
        "banners" to bannerMaps,
        "updatedAt" to FieldValue.serverTimestamp()
      )
      FirebaseClient.getFirestore(context)
        .collection(COLLECTION_SETTINGS)
        .document(DOC_PROMO_BANNERS)
        .set(payload)
        .awaitResult()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_SETTINGS/$DOC_PROMO_BANNERS")
      Result.failure(e)
    }
  }

  private suspend fun persistAnnouncementToFirestore(
    context: Context,
    announcement: CustomerAnnouncement
  ): Result<Unit> {
    return try {
      val payload = buildMap<String, Any> {
        put("id", announcement.id)
        put("title", announcement.title)
        put("message", announcement.message)
        put("badgeText", announcement.badgeText)
        put("actionLabel", announcement.actionLabel)
        announcement.targetItemId?.takeIf { it.isNotBlank() }?.let { put("targetItemId", it) }
        put("isActive", announcement.isActive)
        put("publishedAtMillis", announcement.publishedAtMillis)
        put("updatedAt", FieldValue.serverTimestamp())
      }
      FirebaseClient.getFirestore(context)
        .collection(COLLECTION_SETTINGS)
        .document(DOC_CUSTOMER_ANNOUNCEMENT)
        .set(payload)
        .awaitResult()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_SETTINGS/$DOC_CUSTOMER_ANNOUNCEMENT")
      Result.failure(e)
    }
  }

  private fun parseBannersFromSnapshot(snapshot: DocumentSnapshot): List<PromoBannerConfig> {
    val rawList = snapshot.get("banners") as? List<*> ?: return emptyList()
    return rawList.mapIndexedNotNull { idx, entry ->
      val map = entry as? Map<*, *> ?: return@mapIndexedNotNull null
      val id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: "banner_$idx"
      val title = (map["title"] as? String).orEmpty().trim()
      val subtitle = (map["subtitle"] as? String).orEmpty().trim()
      if (title.isBlank()) return@mapIndexedNotNull null
      PromoBannerConfig(
        id = id,
        title = title,
        subtitle = subtitle,
        imageUrl = (map["imageUrl"] as? String)?.takeIf { it.isNotBlank() },
        fallbackImageCode = (map["fallbackImageCode"] as? String)?.takeIf { it.isNotBlank() } ?: "chapati",
        targetItemId = (map["targetItemId"] as? String)?.takeIf { it.isNotBlank() } ?: "chapati",
        displayOrder = (map["displayOrder"] as? Number)?.toInt() ?: idx
      )
    }.sortedBy { it.displayOrder }
  }

  private fun parseAnnouncementFromSnapshot(snapshot: DocumentSnapshot): CustomerAnnouncement? {
    val isActive = snapshot.getBoolean("isActive") ?: false
    val id = snapshot.getString("id").orEmpty()
    val title = snapshot.getString("title").orEmpty()
    val message = snapshot.getString("message").orEmpty()
    if (id.isBlank() || title.isBlank()) return null
    return CustomerAnnouncement(
      id = id,
      title = title,
      message = message,
      badgeText = snapshot.getString("badgeText")?.takeIf { it.isNotBlank() } ?: "Announcement",
      actionLabel = snapshot.getString("actionLabel").orEmpty(),
      targetItemId = snapshot.getString("targetItemId")?.takeIf { it.isNotBlank() },
      isActive = isActive,
      publishedAtMillis = (snapshot.get("publishedAtMillis") as? Number)?.toLong() ?: 0L
    )
  }

  private fun serializeBanners(banners: List<PromoBannerConfig>): String {
    val arr = JSONArray()
    banners.forEach { b ->
      arr.put(
        JSONObject().apply {
          put("id", b.id)
          put("title", b.title)
          put("subtitle", b.subtitle)
          if (!b.imageUrl.isNullOrBlank()) put("imageUrl", b.imageUrl)
          put("fallbackImageCode", b.fallbackImageCode)
          put("targetItemId", b.targetItemId)
          put("displayOrder", b.displayOrder)
        }
      )
    }
    return arr.toString()
  }

  private fun deserializeBanners(rawJson: String): List<PromoBannerConfig> {
    val arr = JSONArray(rawJson)
    val result = mutableListOf<PromoBannerConfig>()
    for (i in 0 until arr.length()) {
      val obj = arr.optJSONObject(i) ?: continue
      val title = obj.optString("title", "").trim()
      if (title.isBlank()) continue
      result.add(
        PromoBannerConfig(
          id = obj.optString("id", "banner_$i"),
          title = title,
          subtitle = obj.optString("subtitle", ""),
          imageUrl = obj.optString("imageUrl", "").takeIf { it.isNotBlank() },
          fallbackImageCode = obj.optString("fallbackImageCode", "chapati").ifBlank { "chapati" },
          targetItemId = obj.optString("targetItemId", "chapati").ifBlank { "chapati" },
          displayOrder = obj.optInt("displayOrder", i)
        )
      )
    }
    return result.sortedBy { it.displayOrder }
  }

  private fun serializeAnnouncement(announcement: CustomerAnnouncement): String {
    return JSONObject().apply {
      put("id", announcement.id)
      put("title", announcement.title)
      put("message", announcement.message)
      put("badgeText", announcement.badgeText)
      put("actionLabel", announcement.actionLabel)
      if (!announcement.targetItemId.isNullOrBlank()) {
        put("targetItemId", announcement.targetItemId)
      }
      put("isActive", announcement.isActive)
      put("publishedAtMillis", announcement.publishedAtMillis)
    }.toString()
  }

  private fun deserializeAnnouncement(rawJson: String): CustomerAnnouncement? {
    val obj = JSONObject(rawJson)
    val id = obj.optString("id", "")
    val title = obj.optString("title", "")
    if (id.isBlank() || title.isBlank()) return null
    return CustomerAnnouncement(
      id = id,
      title = title,
      message = obj.optString("message", ""),
      badgeText = obj.optString("badgeText", "Announcement").ifBlank { "Announcement" },
      actionLabel = obj.optString("actionLabel", ""),
      targetItemId = obj.optString("targetItemId", "").takeIf { it.isNotBlank() },
      isActive = obj.optBoolean("isActive", false),
      publishedAtMillis = obj.optLong("publishedAtMillis", 0L)
    )
  }

  private fun generateBannerId(title: String, existing: List<PromoBannerConfig>): String {
    val slug = title.lowercase()
      .replace(Regex("[^a-z0-9]+"), "_")
      .trim('_')
      .take(20)
      .ifBlank { "promo" }
    val candidate = "banner_$slug"
    val usedIds = existing.map { it.id.lowercase() }.toSet()
    if (!usedIds.contains(candidate.lowercase())) return candidate
    var suffix = 2
    while (usedIds.contains("${candidate}_$suffix".lowercase())) {
      suffix++
    }
    return "${candidate}_$suffix"
  }

  private fun isFirebaseInitialized(context: Context): Boolean {
    return try {
      FirebaseApp.getApps(context).isNotEmpty()
    } catch (_: Exception) {
      false
    }
  }

  private fun isFirebaseSignedIn(context: Context): Boolean {
    return try {
      if (FirebaseApp.getApps(context).isNotEmpty()) {
        FirebaseClient.getAuth().currentUser != null
      } else {
        false
      }
    } catch (_: Exception) {
      false
    }
  }

  fun setInMemoryBannersForTest(banners: List<PromoBannerConfig>) {
    localCacheLoaded = true
    _promoBannersFlow.value = banners
  }

  fun setInMemoryAnnouncementForTest(announcement: CustomerAnnouncement?) {
    localCacheLoaded = true
    _activeAnnouncementFlow.value = announcement
  }

  fun resetForTest() {
    bannerListener?.remove()
    bannerListener = null
    announcementListener?.remove()
    announcementListener = null
    localCacheLoaded = false
    _promoBannersFlow.value = DEFAULT_PROMO_BANNERS
    _activeAnnouncementFlow.value = null
  }
}
