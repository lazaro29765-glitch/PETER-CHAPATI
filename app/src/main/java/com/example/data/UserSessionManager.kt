package com.example.data

import android.content.Context
import android.content.SharedPreferences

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

  private const val KEY_SAVED_PAYMENT_PHONE = "saved_payment_phone"
  private const val KEY_SAVED_PAYMENT_NAME = "saved_payment_name"
  private const val KEY_SAVED_PAYMENT_PROVIDER = "saved_payment_provider"

  private val ADMIN_EMAIL_ALLOWLIST = setOf(
    "peterchapati.dev@gmail.com",
    "lazarobenitho.dev@gmail.com"
  )

  private fun getPrefs(context: Context): SharedPreferences {
    return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
  }

  fun isWhitelistedAdminEmail(email: String?): Boolean {
    if (email.isNullOrBlank()) return false
    return ADMIN_EMAIL_ALLOWLIST.contains(email.trim().lowercase())
  }

  fun getUserRole(context: Context): String {
    return getPrefs(context).getString(KEY_USER_ROLE, "CUSTOMER") ?: "CUSTOMER"
  }

  fun setUserRole(context: Context, role: String) {
    getPrefs(context).edit().putString(KEY_USER_ROLE, role.uppercase()).apply()
  }

  fun isAdmin(context: Context): Boolean {
    val role = getUserRole(context)
    return role.equals("ADMIN", ignoreCase = true)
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
    val resolvedRole = role?.uppercase()
      ?: if (isWhitelistedAdminEmail(email)) "ADMIN" else "CUSTOMER"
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

  fun getSavedPaymentPhone(context: Context): String {
    return getPrefs(context).getString(KEY_SAVED_PAYMENT_PHONE, null)
      ?: getPrefs(context).getString(KEY_CUSTOMER_PHONE, null)
      ?: ""
  }

  fun getSavedPaymentName(context: Context): String {
    return getPrefs(context).getString(KEY_SAVED_PAYMENT_NAME, null)
      ?: getPrefs(context).getString(KEY_CUSTOMER_NAME, null)
      ?: ""
  }

  fun getSavedPaymentProvider(context: Context): String {
    return getPrefs(context).getString(KEY_SAVED_PAYMENT_PROVIDER, "Lipa Namba Mixx by Yas")
      ?: "Lipa Namba Mixx by Yas"
  }

  fun savePaymentMethod(context: Context, phone: String, name: String, provider: String = "Lipa Namba Mixx by Yas") {
    getPrefs(context).edit().apply {
      putString(KEY_SAVED_PAYMENT_PHONE, phone.trim())
      putString(KEY_SAVED_PAYMENT_NAME, name.trim())
      putString(KEY_SAVED_PAYMENT_PROVIDER, provider.trim())
      apply()
    }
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
      remove(KEY_USER_PHOTO_URL)
      remove(KEY_SAVED_PAYMENT_PHONE)
      remove(KEY_SAVED_PAYMENT_NAME)
      remove(KEY_SAVED_PAYMENT_PROVIDER)
      apply()
    }
  }
}
