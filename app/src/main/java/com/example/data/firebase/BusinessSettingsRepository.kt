package com.example.data.firebase

import android.content.Context
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

/**
 * Cloud Firestore repository for business_settings documents (delivery_pricing, payment_instructions, service_fee).
 */
class BusinessSettingsRepository(
  private val db: FirebaseFirestore
) {
  constructor(context: Context) : this(FirebaseClient.getFirestore(context))

  companion object {
    private const val COLLECTION_SETTINGS = "business_settings"
    private const val DOC_DELIVERY_PRICING = "delivery_pricing"
    private const val DOC_PAYMENT_INSTRUCTIONS = "payment_instructions"
    private const val DOC_SERVICE_FEE = "service_fee"
    private const val DOC_PROFIT_SETTINGS = "profit_settings"
    private const val SETTINGS_CACHE_TTL_MS = 60_000L

    @Volatile
    private var cachedSettings: BusinessSettings? = null

    @Volatile
    private var cacheTimestampMillis: Long = 0L

    fun invalidateCache() {
      cachedSettings = null
      cacheTimestampMillis = 0L
    }
  }

  suspend fun getBusinessSettings(forceRefresh: Boolean = false): Result<BusinessSettings> {
    val now = System.currentTimeMillis()
    val existing = cachedSettings
    if (!forceRefresh && existing != null && (now - cacheTimestampMillis) < SETTINGS_CACHE_TTL_MS) {
      return Result.success(existing)
    }
    return try {
      val snapshot = db.collection(COLLECTION_SETTINGS).get().awaitResult()
      var deliveryPricing = BusinessDeliverySettings()
      var isPaymentConfigured = false
      val providers = mutableMapOf<String, PaymentInstructionDetails>()
      var serviceFeeEnabled = false
      var serviceFeeAmount = 0L
      var profitMarginPercent = 35

      for (doc in snapshot.documents) {
        when (doc.id) {
          DOC_DELIVERY_PRICING -> {
            val isConf = doc.getBoolean("isConfigured") ?: false
            val baseFee = (doc.get("baseDeliveryFee") as? Number)?.toLong()
            val freeThresh = (doc.get("freeDeliveryThreshold") as? Number)?.toLong()
            deliveryPricing = BusinessDeliverySettings(
              isConfigured = isConf,
              baseDeliveryFee = baseFee,
              freeDeliveryThreshold = freeThresh
            )
          }
          DOC_PAYMENT_INSTRUCTIONS -> {
            isPaymentConfigured = doc.getBoolean("isConfigured") ?: false
            val rawProviders = doc.get("providers") as? Map<*, *>
            rawProviders?.forEach { (k, v) ->
              val key = k as? String ?: return@forEach
              val pMap = v as? Map<*, *> ?: return@forEach
              providers[key] = PaymentInstructionDetails(
                name = pMap["name"] as? String ?: key,
                accountNumber = pMap["accountNumber"] as? String ?: "",
                accountName = pMap["accountName"] as? String ?: "",
                type = pMap["type"] as? String ?: ""
              )
            }
          }
          DOC_SERVICE_FEE -> {
            serviceFeeEnabled = doc.getBoolean("enabled") ?: false
            serviceFeeAmount = (doc.get("fee") as? Number)?.toLong() ?: 0L
          }
          DOC_PROFIT_SETTINGS -> {
            val rawMargin = (doc.get("profitMarginPercent") as? Number)?.toInt()
            if (rawMargin != null) {
              profitMarginPercent = rawMargin.coerceIn(1, 95)
            }
          }
        }
      }

      val resolved = BusinessSettings(
        deliveryPricing = deliveryPricing,
        isPaymentConfigured = isPaymentConfigured,
        paymentProviders = providers,
        serviceFeeEnabled = serviceFeeEnabled,
        serviceFeeAmount = serviceFeeAmount,
        profitMarginPercent = profitMarginPercent
      )
      cachedSettings = resolved
      cacheTimestampMillis = System.currentTimeMillis()
      Result.success(resolved)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, COLLECTION_SETTINGS)
      Result.failure(e)
    }
  }

  suspend fun updateFixedDeliveryFee(feeTzs: Int): Result<Unit> {
    val sanitized = if (feeTzs < 0) 0L else feeTzs.toLong()
    return try {
      val payload = mapOf(
        "isConfigured" to true,
        "baseDeliveryFee" to sanitized,
        "updatedAt" to FieldValue.serverTimestamp()
      )
      db.collection(COLLECTION_SETTINGS)
        .document(DOC_DELIVERY_PRICING)
        .set(payload, SetOptions.merge())
        .awaitResult()
      invalidateCache()
      Result.success(Unit)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_SETTINGS/$DOC_DELIVERY_PRICING")
      Result.failure(e)
    }
  }

  suspend fun updateProfitMarginPercent(marginPercent: Int): Result<Unit> {
    val sanitized = marginPercent.coerceIn(1, 95)
    return try {
      val payload = mapOf(
        "profitMarginPercent" to sanitized,
        "updatedAt" to FieldValue.serverTimestamp()
      )
      db.collection(COLLECTION_SETTINGS)
        .document(DOC_PROFIT_SETTINGS)
        .set(payload, SetOptions.merge())
        .awaitResult()
      invalidateCache()
      Result.success(Unit)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_SETTINGS/$DOC_PROFIT_SETTINGS")
      Result.failure(e)
    }
  }
}
