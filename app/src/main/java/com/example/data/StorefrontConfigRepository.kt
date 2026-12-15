package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.R
import com.example.data.firebase.ContactInfo
import com.example.data.firebase.CustomerAnnouncement
import com.example.data.firebase.FirebaseClient
import com.example.data.firebase.FirebaseStorageRepository
import com.example.data.firebase.OperationType
import com.example.data.firebase.PromoBannerConfig
import com.example.data.firebase.awaitResult
import com.example.data.firebase.handleFirestoreError
import com.example.domain.InputValidator
import com.example.ui.components.MenuImagePrefetcher
import com.example.ui.components.MenuImageProcessor
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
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
  private const val DOC_CONTACT_INFO = "contact_info"
  const val MAX_LOTTIE_JSON_BYTES = 260_000
  private const val MAX_TOTAL_BANNERS_DOC_BYTES = 900_000
  const val BRAND_FULL_BLUE_HEX = "#141414"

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

  private val _contactInfoFlow = MutableStateFlow(ContactInfo())
  val contactInfoFlow: StateFlow<ContactInfo> = _contactInfoFlow.asStateFlow()

  @Volatile
  private var localCacheLoaded = false

  @Volatile
  private var bannerListener: ListenerRegistration? = null

  @Volatile
  private var announcementListener: ListenerRegistration? = null

  @Volatile
  private var contactInfoListener: ListenerRegistration? = null

  fun getContactInfo(context: Context): ContactInfo {
    initLocalCacheIfNeeded(context.applicationContext)
    return _contactInfoFlow.value
  }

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
      UserSessionManager.getCachedContactInfoJson(appContext)?.let { rawJson ->
        val parsed = deserializeContactInfo(rawJson)
        if (parsed != null) {
          _contactInfoFlow.value = parsed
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

    if (contactInfoListener == null) {
      contactInfoListener = db.collection(COLLECTION_SETTINGS)
        .document(DOC_CONTACT_INFO)
        .addSnapshotListener { snapshot, error ->
          if (error != null) {
            handleFirestoreError(error, OperationType.GET, "$COLLECTION_SETTINGS/$DOC_CONTACT_INFO")
            return@addSnapshotListener
          }
          if (snapshot != null && snapshot.exists()) {
            val parsed = parseContactInfoFromSnapshot(snapshot)
            if (parsed != null) {
              _contactInfoFlow.value = parsed
              UserSessionManager.setCachedContactInfoJson(appContext, serializeContactInfo(parsed))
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

      val contactSnap = db.collection(COLLECTION_SETTINGS)
        .document(DOC_CONTACT_INFO)
        .get()
        .awaitResult()
      if (contactSnap.exists()) {
        val parsed = parseContactInfoFromSnapshot(contactSnap)
        if (parsed != null) {
          _contactInfoFlow.value = parsed
          UserSessionManager.setCachedContactInfoJson(appContext, serializeContactInfo(parsed))
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.d(TAG, "Storefront refresh error: ${e.message}")
    }
  }

  fun validateAndMinifyLottieJson(rawJson: String): Result<String> {
    val trimmed = rawJson.trim()
    if (trimmed.isBlank()) {
      return Result.failure(IllegalArgumentException("The selected Lottie JSON file is empty."))
    }
    return try {
      val jsonObj = JSONObject(trimmed)
      val hasLayers = jsonObj.optJSONArray("layers")?.let { it.length() > 0 } ?: false
      val hasAssets = jsonObj.optJSONArray("assets")?.let { it.length() > 0 } ?: false
      val hasVersionOrFrameRate = jsonObj.has("v") || jsonObj.has("fr") || (jsonObj.has("w") && jsonObj.has("h"))
      if (!hasLayers && !hasAssets) {
        return Result.failure(IllegalArgumentException("This JSON file does not contain Lottie animation layers."))
      }
      if (!hasVersionOrFrameRate) {
        return Result.failure(IllegalArgumentException("This JSON file is missing standard Lottie animation fields."))
      }
      val minified = jsonObj.toString()
      val sizeBytes = minified.toByteArray(Charsets.UTF_8).size
      if (sizeBytes > MAX_LOTTIE_JSON_BYTES) {
        val kb = sizeBytes / 1024
        return Result.failure(
          IllegalArgumentException("Lottie JSON is too large (${kb} KB). Please use a Lottie file under 250 KB.")
        )
      }
      Result.success(minified)
    } catch (_: Exception) {
      Result.failure(IllegalArgumentException("Invalid JSON format. Please choose a valid Lottie .json file."))
    }
  }

  suspend fun readLottieJsonFromUri(context: Context, uri: Uri): Result<Pair<String, String>> =
    withContext(Dispatchers.IO) {
      try {
        val resolver = context.contentResolver
        var fileName = "animation.json"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) {
              cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { fileName = it }
            }
          }
        }

        val maxReadBytes = 1_500_000
        val rawBytes = resolver.openInputStream(uri)?.use { stream ->
          val buffer = ByteArray(8192)
          val output = ByteArrayOutputStream()
          var total = 0
          while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxReadBytes) {
              return@withContext Result.failure(
                IllegalArgumentException("File exceeds 1.5 MB. Please select a lighter Lottie .json animation.")
              )
            }
            output.write(buffer, 0, read)
          }
          output.toByteArray()
        } ?: return@withContext Result.failure(
          IllegalStateException("Could not open the selected file. Please try again.")
        )

        val rawText = rawBytes.toString(Charsets.UTF_8)
        val validated = validateAndMinifyLottieJson(rawText)
        validated.map { minified -> fileName to minified }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(IllegalStateException(e.message ?: "Failed to read Lottie JSON file."))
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
    fallbackImageCode: String? = null,
    durationSeconds: Int = 3,
    mediaType: String = "AUTO",
    lottieJson: String? = null,
    lottieFileName: String? = null,
    mediaPosition: String = "RIGHT",
    mediaShape: String = "CIRCLE",
    mediaSizeDp: Int = 150,
    isFullBlue: Boolean = true,
    isFullScreenWidth: Boolean = false,
    backgroundColorHex: String = BRAND_FULL_BLUE_HEX,
    badgeText: String = "",
    ctaText: String = "Order now",
    showCtaButton: Boolean = true,
    bannerHeightDp: Int = 160
  ): Result<PromoBannerConfig> {
    val appContext = context.applicationContext
    initLocalCacheIfNeeded(appContext)

    val cleanTitle = title.trim()
    val cleanSubtitle = subtitle.trim()
    val cleanTarget = targetItemId.trim().ifBlank { "chapati" }
    val normalizedMediaType = normalizeMediaType(mediaType)
    val normalizedPosition = normalizeMediaPosition(mediaPosition)
    val normalizedShape = normalizeMediaShape(mediaShape)
    val clampedDuration = durationSeconds.coerceIn(1, 60)
    val clampedMediaSize = mediaSizeDp.coerceIn(92, 180)
    val clampedHeight = bannerHeightDp.coerceIn(136, 240)
    val normalizedBgHex = normalizeColorHex(backgroundColorHex, BRAND_FULL_BLUE_HEX)
    val cleanBadge = badgeText.trim().take(28)
    val cleanCta = ctaText.trim().ifBlank { "Order now" }.take(24)

    if (cleanTitle.isBlank()) {
      return Result.failure(IllegalArgumentException("Please enter a banner title."))
    }
    if (cleanSubtitle.isBlank()) {
      return Result.failure(IllegalArgumentException("Please enter a banner subtitle."))
    }

    var validatedLottieJson: String? = null
    var resolvedLottieFileName: String? = null
    if (normalizedMediaType == "LOTTIE_CUSTOM") {
      val rawLottie = lottieJson?.takeIf { it.isNotBlank() }
        ?: return Result.failure(IllegalArgumentException("Please upload a Lottie .json file or pick another media mode."))
      val validation = validateAndMinifyLottieJson(rawLottie)
      if (validation.isFailure) {
        return Result.failure(validation.exceptionOrNull() ?: IllegalArgumentException("Invalid Lottie JSON."))
      }
      validatedLottieJson = validation.getOrNull()
      resolvedLottieFileName = lottieFileName?.trim()?.takeIf { it.isNotBlank() } ?: "custom_animation.json"
    }

    val currentList = _promoBannersFlow.value
    val existing = existingId?.let { id -> currentList.find { it.id == id } }
    val resolvedId = existing?.id ?: generateBannerId(cleanTitle, currentList)
    val resolvedOrder = existing?.displayOrder ?: ((currentList.maxOfOrNull { it.displayOrder } ?: -1) + 1)
    val resolvedFallbackCode = fallbackImageCode?.takeIf { it.isNotBlank() }
      ?: existing?.fallbackImageCode
      ?: cleanTarget

    var resolvedImageUrl: String? = if (normalizedMediaType == "IMAGE" || normalizedMediaType == "AUTO") {
      existingImageUrl?.takeIf { it.isNotBlank() }
    } else {
      null
    }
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
      displayOrder = resolvedOrder,
      durationSeconds = clampedDuration,
      mediaType = normalizedMediaType,
      lottieJson = validatedLottieJson,
      lottieFileName = resolvedLottieFileName,
      mediaPosition = normalizedPosition,
      mediaShape = normalizedShape,
      mediaSizeDp = clampedMediaSize,
      isFullBlue = isFullBlue,
      isFullScreenWidth = isFullScreenWidth,
      backgroundColorHex = if (isFullBlue) BRAND_FULL_BLUE_HEX else normalizedBgHex,
      badgeText = cleanBadge,
      ctaText = cleanCta,
      showCtaButton = showCtaButton,
      bannerHeightDp = clampedHeight
    )

    val updatedList = if (existing != null) {
      currentList.map { if (it.id == resolvedId) updatedBanner else it }
    } else {
      currentList + updatedBanner
    }.sortedBy { it.displayOrder }

    val serializedBytes = serializeBanners(updatedList).toByteArray(Charsets.UTF_8).size
    if (serializedBytes > MAX_TOTAL_BANNERS_DOC_BYTES) {
      return Result.failure(
        IllegalArgumentException("Combined banners exceed cloud sync storage limit. Use smaller Lottie files or fewer heavy media uploads.")
      )
    }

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

  suspend fun movePromoBanner(context: Context, bannerId: String, moveUp: Boolean): Result<Unit> {
    val appContext = context.applicationContext
    initLocalCacheIfNeeded(appContext)
    val currentList = _promoBannersFlow.value.toMutableList()
    val index = currentList.indexOfFirst { it.id == bannerId }
    if (index < 0) return Result.failure(IllegalArgumentException("Banner not found."))
    val targetIndex = if (moveUp) index - 1 else index + 1
    if (targetIndex !in currentList.indices) return Result.success(Unit)

    val item = currentList.removeAt(index)
    currentList.add(targetIndex, item)
    val reindexed = currentList.mapIndexed { idx, banner -> banner.copy(displayOrder = idx) }

    if (isFirebaseSignedIn(appContext)) {
      val remoteResult = persistBannersToFirestore(appContext, reindexed)
      if (remoteResult.isFailure) {
        return Result.failure(
          remoteResult.exceptionOrNull() ?: IllegalStateException("Could not reorder banners.")
        )
      }
    }

    _promoBannersFlow.value = reindexed
    UserSessionManager.setCachedPromoBannersJson(appContext, serializeBanners(reindexed))
    localCacheLoaded = true
    return Result.success(Unit)
  }

  suspend fun duplicatePromoBanner(context: Context, bannerId: String): Result<PromoBannerConfig> {
    val appContext = context.applicationContext
    initLocalCacheIfNeeded(appContext)
    val currentList = _promoBannersFlow.value
    val sourceIndex = currentList.indexOfFirst { it.id == bannerId }
    if (sourceIndex < 0) return Result.failure(IllegalArgumentException("Banner not found."))
    val source = currentList[sourceIndex]
    val copyTitle = if (source.title.endsWith("Copy")) source.title else "${source.title} Copy"
    val newId = generateBannerId(copyTitle, currentList)
    val copy = source.copy(
      id = newId,
      title = copyTitle
    )
    val mutable = currentList.toMutableList()
    mutable.add(sourceIndex + 1, copy)
    val reindexed = mutable.mapIndexed { idx, b -> b.copy(displayOrder = idx) }

    val serializedBytes = serializeBanners(reindexed).toByteArray(Charsets.UTF_8).size
    if (serializedBytes > MAX_TOTAL_BANNERS_DOC_BYTES) {
      return Result.failure(
        IllegalArgumentException("Cannot duplicate banner: combined banner size exceeds cloud sync limit.")
      )
    }

    if (isFirebaseSignedIn(appContext)) {
      val remoteResult = persistBannersToFirestore(appContext, reindexed)
      if (remoteResult.isFailure) {
        return Result.failure(
          remoteResult.exceptionOrNull() ?: IllegalStateException("Could not duplicate banner.")
        )
      }
    }

    _promoBannersFlow.value = reindexed
    UserSessionManager.setCachedPromoBannersJson(appContext, serializeBanners(reindexed))
    localCacheLoaded = true
    return Result.success(reindexed[sourceIndex + 1])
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

  suspend fun saveContactInfo(
    context: Context,
    supportEmail: String,
    supportPhone: String
  ): Result<ContactInfo> {
    val appContext = context.applicationContext
    initLocalCacheIfNeeded(appContext)

    val cleanEmail = InputValidator.sanitizeSingleLine(supportEmail, 200)
    val cleanPhone = InputValidator.sanitizePhone(supportPhone, 40)
    if (!InputValidator.isValidEmail(cleanEmail)) {
      return Result.failure(IllegalArgumentException("Please enter a valid contact email address."))
    }
    if (!InputValidator.isValidPhoneDigits(cleanPhone)) {
      return Result.failure(IllegalArgumentException("Please enter a valid help desk phone number (7 to 15 digits)."))
    }

    val updated = ContactInfo(
      supportEmail = cleanEmail,
      supportPhone = cleanPhone
    )

    if (isFirebaseSignedIn(appContext)) {
      val remoteResult = persistContactInfoToFirestore(appContext, updated)
      if (remoteResult.isFailure) {
        return Result.failure(
          remoteResult.exceptionOrNull() ?: IllegalStateException("Could not save contact details.")
        )
      }
    }

    _contactInfoFlow.value = updated
    UserSessionManager.setCachedContactInfoJson(appContext, serializeContactInfo(updated))
    localCacheLoaded = true
    return Result.success(updated)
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
          put("durationSeconds", b.durationSeconds.coerceIn(1, 60))
          put("mediaType", normalizeMediaType(b.mediaType))
          b.lottieJson?.takeIf { it.isNotBlank() }?.let { put("lottieJson", it) }
          b.lottieFileName?.takeIf { it.isNotBlank() }?.let { put("lottieFileName", it) }
          put("mediaPosition", normalizeMediaPosition(b.mediaPosition))
          put("mediaShape", normalizeMediaShape(b.mediaShape))
          put("mediaSizeDp", b.mediaSizeDp.coerceIn(92, 180))
          put("isFullBlue", b.isFullBlue)
          put("isFullScreenWidth", b.isFullScreenWidth)
          put("backgroundColorHex", normalizeColorHex(b.backgroundColorHex, BRAND_FULL_BLUE_HEX))
          put("badgeText", b.badgeText)
          put("ctaText", b.ctaText)
          put("showCtaButton", b.showCtaButton)
          put("bannerHeightDp", b.bannerHeightDp.coerceIn(136, 240))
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

  private suspend fun persistContactInfoToFirestore(
    context: Context,
    contactInfo: ContactInfo
  ): Result<Unit> {
    return try {
      val payload = mapOf(
        "supportEmail" to contactInfo.supportEmail,
        "supportPhone" to contactInfo.supportPhone,
        "updatedAt" to FieldValue.serverTimestamp()
      )
      FirebaseClient.getFirestore(context)
        .collection(COLLECTION_SETTINGS)
        .document(DOC_CONTACT_INFO)
        .set(payload)
        .awaitResult()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_SETTINGS/$DOC_CONTACT_INFO")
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
        displayOrder = (map["displayOrder"] as? Number)?.toInt() ?: idx,
        durationSeconds = ((map["durationSeconds"] as? Number)?.toInt() ?: 3).coerceIn(1, 60),
        mediaType = normalizeMediaType(map["mediaType"] as? String),
        lottieJson = (map["lottieJson"] as? String)?.takeIf { it.isNotBlank() },
        lottieFileName = (map["lottieFileName"] as? String)?.takeIf { it.isNotBlank() },
        mediaPosition = normalizeMediaPosition(map["mediaPosition"] as? String),
        mediaShape = normalizeMediaShape(map["mediaShape"] as? String),
        mediaSizeDp = ((map["mediaSizeDp"] as? Number)?.toInt() ?: 150).coerceIn(92, 180),
        isFullBlue = (map["isFullBlue"] as? Boolean) ?: true,
        isFullScreenWidth = (map["isFullScreenWidth"] as? Boolean) ?: false,
        backgroundColorHex = normalizeColorHex(map["backgroundColorHex"] as? String, BRAND_FULL_BLUE_HEX),
        badgeText = (map["badgeText"] as? String).orEmpty(),
        ctaText = (map["ctaText"] as? String)?.takeIf { it.isNotBlank() } ?: "Order now",
        showCtaButton = (map["showCtaButton"] as? Boolean) ?: true,
        bannerHeightDp = ((map["bannerHeightDp"] as? Number)?.toInt() ?: 160).coerceIn(136, 240)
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

  private fun parseContactInfoFromSnapshot(snapshot: DocumentSnapshot): ContactInfo? {
    val email = InputValidator.sanitizeSingleLine(snapshot.getString("supportEmail"), 200)
    val phone = InputValidator.sanitizePhone(snapshot.getString("supportPhone"), 40)
    if (email.isBlank() && phone.isBlank()) return null
    return ContactInfo(
      supportEmail = email.ifBlank { ContactInfo.DEFAULT_SUPPORT_EMAIL },
      supportPhone = phone.ifBlank { ContactInfo.DEFAULT_SUPPORT_PHONE }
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
          put("durationSeconds", b.durationSeconds.coerceIn(1, 60))
          put("mediaType", normalizeMediaType(b.mediaType))
          if (!b.lottieJson.isNullOrBlank()) put("lottieJson", b.lottieJson)
          if (!b.lottieFileName.isNullOrBlank()) put("lottieFileName", b.lottieFileName)
          put("mediaPosition", normalizeMediaPosition(b.mediaPosition))
          put("mediaShape", normalizeMediaShape(b.mediaShape))
          put("mediaSizeDp", b.mediaSizeDp.coerceIn(92, 180))
          put("isFullBlue", b.isFullBlue)
          put("isFullScreenWidth", b.isFullScreenWidth)
          put("backgroundColorHex", normalizeColorHex(b.backgroundColorHex, BRAND_FULL_BLUE_HEX))
          put("badgeText", b.badgeText)
          put("ctaText", b.ctaText)
          put("showCtaButton", b.showCtaButton)
          put("bannerHeightDp", b.bannerHeightDp.coerceIn(136, 240))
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
          displayOrder = obj.optInt("displayOrder", i),
          durationSeconds = obj.optInt("durationSeconds", 3).coerceIn(1, 60),
          mediaType = normalizeMediaType(obj.optString("mediaType", "AUTO")),
          lottieJson = obj.optString("lottieJson", "").takeIf { it.isNotBlank() },
          lottieFileName = obj.optString("lottieFileName", "").takeIf { it.isNotBlank() },
          mediaPosition = normalizeMediaPosition(obj.optString("mediaPosition", "RIGHT")),
          mediaShape = normalizeMediaShape(obj.optString("mediaShape", "CIRCLE")),
          mediaSizeDp = obj.optInt("mediaSizeDp", 150).coerceIn(92, 180),
          isFullBlue = obj.optBoolean("isFullBlue", true),
          isFullScreenWidth = obj.optBoolean("isFullScreenWidth", false),
          backgroundColorHex = normalizeColorHex(obj.optString("backgroundColorHex", BRAND_FULL_BLUE_HEX), BRAND_FULL_BLUE_HEX),
          badgeText = obj.optString("badgeText", ""),
          ctaText = obj.optString("ctaText", "Order now").ifBlank { "Order now" },
          showCtaButton = obj.optBoolean("showCtaButton", true),
          bannerHeightDp = obj.optInt("bannerHeightDp", 160).coerceIn(136, 240)
        )
      )
    }
    return result.sortedBy { it.displayOrder }
  }

  fun normalizeMediaType(raw: String?): String {
    return when (raw?.uppercase()?.trim()) {
      "LOTTIE_CUSTOM", "LOTTIE_DELIVERY", "IMAGE", "NONE" -> raw.uppercase().trim()
      else -> "AUTO"
    }
  }

  fun normalizeMediaPosition(raw: String?): String {
    return when (raw?.uppercase()?.trim()) {
      "LEFT", "BACKGROUND", "TOP_CENTER" -> raw.uppercase().trim()
      else -> "RIGHT"
    }
  }

  fun normalizeMediaShape(raw: String?): String {
    return when (raw?.uppercase()?.trim()) {
      "FRAMELESS", "ROUNDED_CARD" -> raw.uppercase().trim()
      else -> "CIRCLE"
    }
  }

  fun normalizeColorHex(raw: String?, fallback: String = BRAND_FULL_BLUE_HEX): String {
    val clean = raw?.trim().orEmpty()
    val withHash = if (clean.startsWith("#")) clean else "#$clean"
    if (!Regex("^#[0-9A-Fa-f]{6}$").matches(withHash)) {
      return fallback
    }
    val upper = withHash.uppercase()
    return try {
      val parsed = android.graphics.Color.parseColor(upper)
      val red = android.graphics.Color.red(parsed)
      val green = android.graphics.Color.green(parsed)
      val blue = android.graphics.Color.blue(parsed)
      if (blue > red + 14 && blue > green) BRAND_FULL_BLUE_HEX else upper
    } catch (_: Exception) {
      fallback
    }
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

  private fun serializeContactInfo(contactInfo: ContactInfo): String {
    return JSONObject().apply {
      put("supportEmail", contactInfo.supportEmail)
      put("supportPhone", contactInfo.supportPhone)
    }.toString()
  }

  private fun deserializeContactInfo(rawJson: String): ContactInfo? {
    val obj = JSONObject(rawJson)
    val email = obj.optString("supportEmail", "").trim()
    val phone = obj.optString("supportPhone", "").trim()
    if (email.isBlank() && phone.isBlank()) return null
    return ContactInfo(
      supportEmail = email.ifBlank { ContactInfo.DEFAULT_SUPPORT_EMAIL },
      supportPhone = phone.ifBlank { ContactInfo.DEFAULT_SUPPORT_PHONE }
    )
  }

  private fun isFirebaseInitialized(context: Context): Boolean = FirebaseClient.isInitialized(context)

  private fun isFirebaseSignedIn(context: Context): Boolean = FirebaseClient.isSignedIn(context)

  fun stopRealtimeSync() {
    bannerListener?.remove()
    bannerListener = null
    announcementListener?.remove()
    announcementListener = null
    contactInfoListener?.remove()
    contactInfoListener = null
  }

  fun setInMemoryBannersForTest(banners: List<PromoBannerConfig>) {
    localCacheLoaded = true
    _promoBannersFlow.value = banners
  }

  fun setInMemoryAnnouncementForTest(announcement: CustomerAnnouncement?) {
    localCacheLoaded = true
    _activeAnnouncementFlow.value = announcement
  }

  fun setInMemoryContactInfoForTest(contactInfo: ContactInfo) {
    localCacheLoaded = true
    _contactInfoFlow.value = contactInfo
  }

  fun resetForTest() {
    stopRealtimeSync()
    localCacheLoaded = false
    _promoBannersFlow.value = DEFAULT_PROMO_BANNERS
    _activeAnnouncementFlow.value = null
    _contactInfoFlow.value = ContactInfo()
  }
}
