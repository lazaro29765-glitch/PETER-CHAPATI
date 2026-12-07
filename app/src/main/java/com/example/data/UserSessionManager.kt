package com.example.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class MobilePaymentNetwork(
  val id: String,
  val displayName: String,
  val brandColorHex: Long
) {
  MIXX_BY_YAS("mixx_by_yas", "Mixx by Yas", 0xFF0057B8),
  HALOPESA("halopesa", "Halopesa", 0xFFFF6D00),
  MPESA("mpesa", "Mpesa", 0xFFE60000),
  AIRTEL_MONEY("airtel_money", "Airtel Money", 0xFFD90429);

  companion object {
    fun fromString(raw: String?): MobilePaymentNetwork {
      val clean = raw?.trim()?.lowercase().orEmpty()
      return when {
        clean.contains("halopesa") || clean.contains("halo") -> HALOPESA
        clean.contains("mpesa") || clean.contains("m-pesa") || clean.contains("vodacom") -> MPESA
        clean.contains("airtel") -> AIRTEL_MONEY
        else -> MIXX_BY_YAS
      }
    }
  }
}

data class SavedPaymentMethod(
  val id: String = UUID.randomUUID().toString(),
  val phoneNumber: String,
  val accountName: String,
  val network: MobilePaymentNetwork = MobilePaymentNetwork.MIXX_BY_YAS,
  val isDefault: Boolean = false
)

/**
 * Manages ordinary local session UI preferences and saved mobile money preferences.
 * Business data is stored exclusively in Cloud Firestore; authentication state is managed by Firebase Auth.
 */
object UserSessionManager {
  private const val PREF_NAME = "peter_chapati_session_prefs"
  private const val KEY_IS_LOGGED_IN = "is_logged_in"
  private const val KEY_CUSTOMER_NAME = "customer_name"
  private const val KEY_CUSTOMER_EMAIL = "customer_email"
  private const val KEY_CUSTOMER_PHONE = "customer_phone"
  private const val KEY_USER_ID = "customer_user_id"
  private const val KEY_USER_ROLE = "user_role"
  private const val KEY_USER_PHOTO_URL = "customer_photo_url"
  private const val KEY_FIXED_DELIVERY_FEE = "fixed_delivery_fee"
  private const val KEY_PROFIT_MARGIN_PERCENT = "profit_margin_percent"
  private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
  private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
  private const val KEY_DISMISSED_ANNOUNCEMENT_ID = "dismissed_announcement_id"
  private const val KEY_CACHED_PROMO_BANNERS_JSON = "cached_promo_banners_json"
  private const val KEY_CACHED_ANNOUNCEMENT_JSON = "cached_announcement_json"
  private const val KEY_VIEW_AS_CUSTOMER = "view_as_customer_mode"
  private const val KEY_ACTIVE_VIEW_MODE = "active_view_mode_override"

  private const val KEY_SAVED_PAYMENT_PHONE = "saved_payment_phone"
  private const val KEY_SAVED_PAYMENT_NAME = "saved_payment_name"
  private const val KEY_SAVED_PAYMENT_PROVIDER = "saved_payment_provider"
  private const val KEY_SAVED_PAYMENT_METHODS_JSON = "saved_payment_methods_json"

  const val ROLE_CUSTOMER = "CUSTOMER"
  const val ROLE_STAFF = "STAFF"
  const val ROLE_DEVELOPER = "DEVELOPER"

  private val BOOTSTRAP_DEVELOPER_EMAILS = setOf(
    "peterchapati.dev@gmail.com",
    "lazarobenitho.dev@gmail.com"
  )

  private fun getPrefs(context: Context): SharedPreferences {
    return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
  }

  fun normalizeRole(role: String?): String {
    return when (role?.trim()?.uppercase()) {
      ROLE_DEVELOPER, "ADMIN" -> ROLE_DEVELOPER
      ROLE_STAFF -> ROLE_STAFF
      else -> ROLE_CUSTOMER
    }
  }

  fun isWhitelistedDeveloperEmail(email: String?): Boolean {
    if (email.isNullOrBlank()) return false
    return BOOTSTRAP_DEVELOPER_EMAILS.contains(email.trim().lowercase())
  }

  fun isWhitelistedAdminEmail(email: String?): Boolean = isWhitelistedDeveloperEmail(email)

  fun getUserRole(context: Context): String {
    return normalizeRole(getPrefs(context).getString(KEY_USER_ROLE, ROLE_CUSTOMER))
  }

  fun setUserRole(context: Context, role: String) {
    getPrefs(context).edit().putString(KEY_USER_ROLE, normalizeRole(role)).apply()
  }

  fun isDeveloper(context: Context): Boolean {
    return getUserRole(context) == ROLE_DEVELOPER
  }

  fun isStaff(context: Context): Boolean {
    return getUserRole(context) == ROLE_STAFF
  }

  fun isOperationsOrDeveloper(context: Context): Boolean {
    val role = getUserRole(context)
    return role == ROLE_STAFF || role == ROLE_DEVELOPER
  }

  fun isAdmin(context: Context): Boolean {
    return isOperationsOrDeveloper(context)
  }

  /**
   * Customers ALWAYS remain customers.
   * Staff can switch between Staff and Customer modes.
   * Developers can switch between Developer, Staff, and Customer modes.
   */
  fun getActiveViewModeOverride(context: Context): String? {
    val prefs = getPrefs(context)
    val raw = prefs.getString(KEY_ACTIVE_VIEW_MODE, null)?.trim()?.uppercase()
    if (!raw.isNullOrBlank()) {
      return when (raw) {
        ROLE_CUSTOMER -> ROLE_CUSTOMER
        ROLE_STAFF -> ROLE_STAFF
        ROLE_DEVELOPER -> ROLE_DEVELOPER
        else -> null
      }
    }
    return if (prefs.getBoolean(KEY_VIEW_AS_CUSTOMER, false)) ROLE_CUSTOMER else null
  }

  fun setActiveViewModeOverride(context: Context, mode: String?) {
    val cleanMode = mode?.trim()?.uppercase()
    val validOverride = when (cleanMode) {
      ROLE_CUSTOMER, ROLE_STAFF -> cleanMode
      else -> null
    }
    getPrefs(context).edit().apply {
      if (validOverride == null) {
        remove(KEY_ACTIVE_VIEW_MODE)
        putBoolean(KEY_VIEW_AS_CUSTOMER, false)
      } else {
        putString(KEY_ACTIVE_VIEW_MODE, validOverride)
        putBoolean(KEY_VIEW_AS_CUSTOMER, validOverride == ROLE_CUSTOMER)
      }
      apply()
    }
  }

  fun resolveEffectivePortalRole(context: Context, authorizedRole: String?): String {
    val normalizedAuth = normalizeRole(authorizedRole)
    val override = getActiveViewModeOverride(context)
    return when (normalizedAuth) {
      ROLE_DEVELOPER -> when (override) {
        ROLE_CUSTOMER -> ROLE_CUSTOMER
        ROLE_STAFF -> ROLE_STAFF
        else -> ROLE_DEVELOPER
      }
      ROLE_STAFF -> if (override == ROLE_CUSTOMER) ROLE_CUSTOMER else ROLE_STAFF
      else -> ROLE_CUSTOMER
    }
  }

  fun isViewingAsCustomer(context: Context): Boolean {
    return getActiveViewModeOverride(context) == ROLE_CUSTOMER
  }

  fun setViewingAsCustomer(context: Context, enabled: Boolean) {
    if (enabled) {
      setActiveViewModeOverride(context, ROLE_CUSTOMER)
    } else if (getActiveViewModeOverride(context) == ROLE_CUSTOMER) {
      setActiveViewModeOverride(context, null)
    } else {
      getPrefs(context).edit().putBoolean(KEY_VIEW_AS_CUSTOMER, false).apply()
    }
  }

  fun hasCompletedOnboarding(context: Context): Boolean {
    return getPrefs(context).getBoolean(KEY_ONBOARDING_COMPLETED, false)
  }

  fun setOnboardingCompleted(context: Context, completed: Boolean = true) {
    getPrefs(context).edit().putBoolean(KEY_ONBOARDING_COMPLETED, completed).apply()
  }

  fun isNotificationsEnabled(context: Context): Boolean {
    return getPrefs(context).getBoolean(KEY_NOTIFICATIONS_ENABLED, true)
  }

  fun setNotificationsEnabled(context: Context, enabled: Boolean) {
    getPrefs(context).edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply()
  }

  fun getDismissedAnnouncementId(context: Context): String? {
    return getPrefs(context).getString(KEY_DISMISSED_ANNOUNCEMENT_ID, null)?.takeIf { it.isNotBlank() }
  }

  fun markAnnouncementDismissed(context: Context, announcementId: String) {
    val clean = announcementId.trim()
    if (clean.isEmpty()) return
    getPrefs(context).edit().putString(KEY_DISMISSED_ANNOUNCEMENT_ID, clean).apply()
  }

  fun clearDismissedAnnouncementId(context: Context) {
    getPrefs(context).edit().remove(KEY_DISMISSED_ANNOUNCEMENT_ID).apply()
  }

  fun getCachedPromoBannersJson(context: Context): String? {
    return getPrefs(context).getString(KEY_CACHED_PROMO_BANNERS_JSON, null)?.takeIf { it.isNotBlank() }
  }

  fun setCachedPromoBannersJson(context: Context, json: String?) {
    getPrefs(context).edit().apply {
      if (json.isNullOrBlank()) remove(KEY_CACHED_PROMO_BANNERS_JSON)
      else putString(KEY_CACHED_PROMO_BANNERS_JSON, json)
      apply()
    }
  }

  fun getCachedAnnouncementJson(context: Context): String? {
    return getPrefs(context).getString(KEY_CACHED_ANNOUNCEMENT_JSON, null)?.takeIf { it.isNotBlank() }
  }

  fun setCachedAnnouncementJson(context: Context, json: String?) {
    getPrefs(context).edit().apply {
      if (json.isNullOrBlank()) remove(KEY_CACHED_ANNOUNCEMENT_JSON)
      else putString(KEY_CACHED_ANNOUNCEMENT_JSON, json)
      apply()
    }
  }

  fun isLoggedIn(context: Context): Boolean {
    val loggedIn = getPrefs(context).getBoolean(KEY_IS_LOGGED_IN, false)
    val userId = getUserId(context)
    return loggedIn && !userId.isNullOrBlank()
  }

  fun saveSession(
    context: Context,
    email: String,
    fullName: String? = null,
    phone: String? = null,
    userId: String? = null,
    role: String? = null,
    photoUrl: String? = null,
    clearPhotoUrl: Boolean = false
  ) {
    val resolvedRole = role?.let { normalizeRole(it) }
      ?: if (isWhitelistedDeveloperEmail(email)) ROLE_DEVELOPER else ROLE_CUSTOMER
    val resolvedUid = userId?.takeIf { it.isNotBlank() } ?: getUserId(context)

    getPrefs(context).edit().apply {
      putBoolean(KEY_IS_LOGGED_IN, true)
      putString(KEY_CUSTOMER_EMAIL, email.trim())
      if (!fullName.isNullOrBlank()) {
        putString(KEY_CUSTOMER_NAME, fullName.trim())
      }
      if (!phone.isNullOrBlank()) {
        putString(KEY_CUSTOMER_PHONE, phone.trim())
      }
      if (!resolvedUid.isNullOrBlank()) {
        putString(KEY_USER_ID, resolvedUid.trim())
      }
      val cleanPhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() }
      if (cleanPhoto != null) {
        putString(KEY_USER_PHOTO_URL, cleanPhoto)
      } else if (clearPhotoUrl) {
        remove(KEY_USER_PHOTO_URL)
      }
      putString(KEY_USER_ROLE, resolvedRole)
      apply()
    }
  }

  fun getCustomerName(context: Context, fallback: String = "Valued Customer"): String {
    return getPrefs(context).getString(KEY_CUSTOMER_NAME, null) ?: fallback
  }

  fun getCustomerEmail(context: Context, fallback: String = ""): String {
    return getPrefs(context).getString(KEY_CUSTOMER_EMAIL, null) ?: fallback
  }

  fun getCustomerPhone(context: Context, fallback: String = ""): String {
    return getPrefs(context).getString(KEY_CUSTOMER_PHONE, null) ?: fallback
  }

  fun getUserId(context: Context): String? {
    return getPrefs(context).getString(KEY_USER_ID, null)
  }

  fun getUserPhotoUrl(context: Context): String? {
    return getPrefs(context).getString(KEY_USER_PHOTO_URL, null)?.takeIf { it.isNotBlank() }
  }

  fun setUserPhotoUrl(context: Context, photoUrl: String?) {
    val clean = photoUrl?.trim()?.takeIf { it.isNotBlank() }
    getPrefs(context).edit().apply {
      if (clean != null) {
        putString(KEY_USER_PHOTO_URL, clean)
      } else {
        remove(KEY_USER_PHOTO_URL)
      }
      apply()
    }
  }

  fun getSavedPaymentMethods(context: Context): List<SavedPaymentMethod> {
    val prefs = getPrefs(context)
    val rawJson = prefs.getString(KEY_SAVED_PAYMENT_METHODS_JSON, null)
    if (!rawJson.isNullOrBlank()) {
      try {
        val arr = JSONArray(rawJson)
        val list = mutableListOf<SavedPaymentMethod>()
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val phone = obj.optString("phoneNumber", "").trim()
          if (phone.isBlank()) continue
          list.add(
            SavedPaymentMethod(
              id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() },
              phoneNumber = phone,
              accountName = obj.optString("accountName", "").trim(),
              network = MobilePaymentNetwork.fromString(obj.optString("network", "")),
              isDefault = obj.optBoolean("isDefault", i == 0)
            )
          )
        }
        if (list.isNotEmpty()) {
          return normalizeDefaultFlag(list)
        }
      } catch (_: Exception) {
      }
    }

    // Migrate legacy single saved payment entry if present
    val legacyPhone = prefs.getString(KEY_SAVED_PAYMENT_PHONE, null)?.trim().orEmpty()
    if (legacyPhone.isNotBlank()) {
      val legacyName = prefs.getString(KEY_SAVED_PAYMENT_NAME, null)?.trim().orEmpty()
      val legacyNetwork = MobilePaymentNetwork.fromString(
        prefs.getString(KEY_SAVED_PAYMENT_PROVIDER, null)
      )
      return listOf(
        SavedPaymentMethod(
          id = "legacy_default",
          phoneNumber = legacyPhone,
          accountName = legacyName,
          network = legacyNetwork,
          isDefault = true
        )
      )
    }

    return emptyList()
  }

  fun addOrUpdateSavedPaymentMethod(
    context: Context,
    method: SavedPaymentMethod
  ): List<SavedPaymentMethod> {
    val cleanPhone = method.phoneNumber.trim()
    val cleanName = method.accountName.trim()
    if (cleanPhone.isBlank()) return getSavedPaymentMethods(context)

    val current = getSavedPaymentMethods(context).toMutableList()
    val existingById = current.indexOfFirst { it.id == method.id }
    val existingByNumberAndNetwork = current.indexOfFirst {
      it.phoneNumber == cleanPhone && it.network == method.network
    }
    val targetIndex = when {
      existingById >= 0 -> existingById
      existingByNumberAndNetwork >= 0 -> existingByNumberAndNetwork
      else -> -1
    }

    val updatedItem = method.copy(
      id = if (targetIndex >= 0) current[targetIndex].id else method.id.ifBlank { UUID.randomUUID().toString() },
      phoneNumber = cleanPhone,
      accountName = cleanName,
      isDefault = method.isDefault || current.isEmpty() || (targetIndex >= 0 && current[targetIndex].isDefault)
    )

    if (updatedItem.isDefault) {
      for (i in current.indices) {
        current[i] = current[i].copy(isDefault = false)
      }
    }

    if (targetIndex >= 0) {
      current[targetIndex] = updatedItem
    } else {
      current.add(updatedItem)
    }

    val normalized = normalizeDefaultFlag(current)
    persistSavedPaymentMethods(context, normalized)
    return normalized
  }

  fun removeSavedPaymentMethod(context: Context, methodId: String): List<SavedPaymentMethod> {
    val filtered = getSavedPaymentMethods(context).filterNot { it.id == methodId }
    val normalized = normalizeDefaultFlag(filtered)
    persistSavedPaymentMethods(context, normalized)
    return normalized
  }

  fun setDefaultSavedPaymentMethod(context: Context, methodId: String): List<SavedPaymentMethod> {
    val current = getSavedPaymentMethods(context)
    if (current.none { it.id == methodId }) return current
    val updated = current.map { it.copy(isDefault = it.id == methodId) }
    persistSavedPaymentMethods(context, updated)
    return updated
  }

  private fun normalizeDefaultFlag(methods: List<SavedPaymentMethod>): List<SavedPaymentMethod> {
    if (methods.isEmpty()) return emptyList()
    val firstDefaultIdx = methods.indexOfFirst { it.isDefault }.let { if (it >= 0) it else 0 }
    return methods.mapIndexed { idx, item -> item.copy(isDefault = idx == firstDefaultIdx) }
  }

  private fun persistSavedPaymentMethods(context: Context, methods: List<SavedPaymentMethod>) {
    val arr = JSONArray()
    methods.forEach { item ->
      arr.put(
        JSONObject().apply {
          put("id", item.id)
          put("phoneNumber", item.phoneNumber)
          put("accountName", item.accountName)
          put("network", item.network.id)
          put("isDefault", item.isDefault)
        }
      )
    }

    val primary = methods.firstOrNull { it.isDefault } ?: methods.firstOrNull()
    getPrefs(context).edit().apply {
      putString(KEY_SAVED_PAYMENT_METHODS_JSON, arr.toString())
      if (primary != null) {
        putString(KEY_SAVED_PAYMENT_PHONE, primary.phoneNumber)
        putString(KEY_SAVED_PAYMENT_NAME, primary.accountName)
        putString(KEY_SAVED_PAYMENT_PROVIDER, primary.network.displayName)
      } else {
        remove(KEY_SAVED_PAYMENT_PHONE)
        remove(KEY_SAVED_PAYMENT_NAME)
        remove(KEY_SAVED_PAYMENT_PROVIDER)
      }
      apply()
    }
  }

  fun getSavedPaymentPhone(context: Context): String {
    val primary = getSavedPaymentMethods(context).firstOrNull { it.isDefault }
      ?: getSavedPaymentMethods(context).firstOrNull()
    if (primary != null) return primary.phoneNumber
    return getPrefs(context).getString(KEY_SAVED_PAYMENT_PHONE, null)
      ?: getPrefs(context).getString(KEY_CUSTOMER_PHONE, null)
      ?: ""
  }

  fun getSavedPaymentName(context: Context): String {
    val primary = getSavedPaymentMethods(context).firstOrNull { it.isDefault }
      ?: getSavedPaymentMethods(context).firstOrNull()
    if (primary != null) return primary.accountName
    return getPrefs(context).getString(KEY_SAVED_PAYMENT_NAME, null)
      ?: getPrefs(context).getString(KEY_CUSTOMER_NAME, null)
      ?: ""
  }

  fun getSavedPaymentProvider(context: Context): String {
    val primary = getSavedPaymentMethods(context).firstOrNull { it.isDefault }
      ?: getSavedPaymentMethods(context).firstOrNull()
    if (primary != null) return primary.network.displayName
    return getPrefs(context).getString(KEY_SAVED_PAYMENT_PROVIDER, MobilePaymentNetwork.MIXX_BY_YAS.displayName)
      ?: MobilePaymentNetwork.MIXX_BY_YAS.displayName
  }

  fun savePaymentMethod(context: Context, phone: String, name: String, provider: String = MobilePaymentNetwork.MIXX_BY_YAS.displayName) {
    val cleanPhone = phone.trim()
    val cleanName = name.trim()
    if (cleanPhone.isBlank()) return
    addOrUpdateSavedPaymentMethod(
      context = context,
      method = SavedPaymentMethod(
        phoneNumber = cleanPhone,
        accountName = cleanName,
        network = MobilePaymentNetwork.fromString(provider),
        isDefault = true
      )
    )
  }

  fun getDeliveryFeePref(context: Context): Int {
    return getPrefs(context).getInt(KEY_FIXED_DELIVERY_FEE, 0)
  }

  fun setDeliveryFeePref(context: Context, feeTzs: Int) {
    getPrefs(context).edit().putInt(KEY_FIXED_DELIVERY_FEE, if (feeTzs < 0) 0 else feeTzs).apply()
  }

  fun getProfitMarginPercentPref(context: Context): Int {
    return getPrefs(context).getInt(KEY_PROFIT_MARGIN_PERCENT, 35).coerceIn(1, 95)
  }

  fun setProfitMarginPercentPref(context: Context, marginPercent: Int) {
    getPrefs(context).edit().putInt(KEY_PROFIT_MARGIN_PERCENT, marginPercent.coerceIn(1, 95)).apply()
  }

  fun clearSession(context: Context) {
    getPrefs(context).edit().apply {
      putBoolean(KEY_IS_LOGGED_IN, false)
      remove(KEY_CUSTOMER_NAME)
      remove(KEY_CUSTOMER_EMAIL)
      remove(KEY_CUSTOMER_PHONE)
      remove(KEY_USER_ID)
      remove(KEY_USER_ROLE)
      remove(KEY_VIEW_AS_CUSTOMER)
      remove(KEY_ACTIVE_VIEW_MODE)
      remove(KEY_USER_PHOTO_URL)
      remove(KEY_SAVED_PAYMENT_PHONE)
      remove(KEY_SAVED_PAYMENT_NAME)
      remove(KEY_SAVED_PAYMENT_PROVIDER)
      remove(KEY_SAVED_PAYMENT_METHODS_JSON)
      apply()
    }
  }
}
