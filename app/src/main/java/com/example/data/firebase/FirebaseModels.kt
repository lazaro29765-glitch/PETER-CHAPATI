package com.example.data.firebase

import com.example.model.ActiveOrder
import com.example.model.CartItem
import com.example.model.PastOrder
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data object Empty : UiState<Nothing>
  data class Error(val message: String) : UiState<Nothing>
}

data class OrderSubmissionResult(
  val orderId: String,
  val orderNumber: String
)

data class BusinessDeliverySettings(
  val isConfigured: Boolean = false,
  val baseDeliveryFee: Long? = null,
  val freeDeliveryThreshold: Long? = null
)

data class PaymentInstructionDetails(
  val name: String = "",
  val accountNumber: String = "",
  val accountName: String = "",
  val type: String = ""
)

@IgnoreExtraProperties
data class PromoBannerConfig(
  val id: String = "",
  val title: String = "",
  val subtitle: String = "",
  val imageUrl: String? = null,
  val fallbackImageCode: String = "chapati",
  val targetItemId: String = "chapati",
  val displayOrder: Int = 0,
  val durationSeconds: Int = 3,
  val mediaType: String = "AUTO",
  val lottieJson: String? = null,
  val lottieFileName: String? = null,
  val mediaPosition: String = "RIGHT",
  val mediaShape: String = "CIRCLE",
  val mediaSizeDp: Int = 150,
  val isFullBlue: Boolean = true,
  val isFullScreenWidth: Boolean = false,
  val backgroundColorHex: String = "#141414",
  val badgeText: String = "",
  val ctaText: String = "Order now",
  val showCtaButton: Boolean = true,
  val bannerHeightDp: Int = 160
)

@IgnoreExtraProperties
data class CustomerAnnouncement(
  val id: String = "",
  val title: String = "",
  val message: String = "",
  val badgeText: String = "Announcement",
  val actionLabel: String = "",
  val targetItemId: String? = null,
  val isActive: Boolean = false,
  val publishedAtMillis: Long = 0L
)

@IgnoreExtraProperties
data class ContactInfo(
  val supportEmail: String = DEFAULT_SUPPORT_EMAIL,
  val supportPhone: String = DEFAULT_SUPPORT_PHONE
) {
  fun normalizedWhatsAppDigits(): String {
    val digits = supportPhone.filter { it.isDigit() }
    return when {
      digits.isEmpty() -> DEFAULT_WHATSAPP_DIGITS
      digits.startsWith("0") && digits.length >= 9 -> "255${digits.drop(1)}"
      else -> digits
    }
  }

  fun normalizedDialUri(): String {
    val clean = supportPhone.trim()
    if (clean.isEmpty()) return "tel:+$DEFAULT_WHATSAPP_DIGITS"
    val waDigits = normalizedWhatsAppDigits()
    return "tel:+$waDigits"
  }

  companion object {
    const val DEFAULT_SUPPORT_EMAIL = "support@peterchapati.co.tz"
    const val DEFAULT_SUPPORT_PHONE = "+255 754 000 111"
    const val DEFAULT_WHATSAPP_DIGITS = "255754000111"
  }
}

data class BusinessSettings(
  val deliveryPricing: BusinessDeliverySettings = BusinessDeliverySettings(),
  val isPaymentConfigured: Boolean = false,
  val paymentProviders: Map<String, PaymentInstructionDetails> = emptyMap(),
  val serviceFeeEnabled: Boolean = false,
  val serviceFeeAmount: Long = 0L,
  val profitMarginPercent: Int = 35,
  val promoBanners: List<PromoBannerConfig> = emptyList(),
  val customerAnnouncement: CustomerAnnouncement? = null,
  val contactInfo: ContactInfo = ContactInfo()
)

@IgnoreExtraProperties
data class FirestoreOrderItem(
  val id: String = "",
  val menuItemCode: String = "item",
  val name: String = "",
  val description: String = "",
  val unitPrice: Int = 0,
  val quantity: Int = 1,
  val selectedOption: String? = null
) {
  fun toMap(): Map<String, Any> = buildMap {
    put("id", id)
    put("menuItemCode", menuItemCode)
    put("name", name)
    put("description", description)
    put("unitPrice", unitPrice)
    put("quantity", quantity)
    selectedOption?.takeIf { it.isNotBlank() }?.let { put("selectedOption", it) }
  }

  companion object {
    fun fromCartItem(item: CartItem): FirestoreOrderItem = FirestoreOrderItem(
      id = item.id,
      menuItemCode = item.menuItemCode,
      name = item.name,
      description = item.description,
      unitPrice = item.unitPrice,
      quantity = item.quantity,
      selectedOption = item.selectedOption
    )

    fun fromMap(map: Map<*, *>, imageResolver: (String) -> Int): CartItem {
      val code = map["menuItemCode"] as? String ?: "item"
      return CartItem(
        id = map["id"] as? String ?: code,
        menuItemCode = code,
        name = map["name"] as? String ?: "",
        description = map["description"] as? String ?: "",
        unitPrice = (map["unitPrice"] as? Number)?.toInt() ?: 0,
        quantity = (map["quantity"] as? Number)?.toInt() ?: 1,
        imageRes = imageResolver(code),
        selectedOption = (map["selectedOption"] as? String)?.takeIf { it.isNotBlank() },
        imageUrl = com.example.data.MenuRepository.getImageUrlForCode(code)
      )
    }
  }
}

@IgnoreExtraProperties
data class FirestoreOrder(
  @DocumentId val id: String = "",
  val orderId: String = "",
  val orderNumber: String = "",
  val refNumber: String = "",
  val orderedTime: String = "",
  val status: String = "PENDING_PAYMENT",
  val userId: String = "",
  val items: List<Map<String, Any>> = emptyList(),
  val itemsSubtotal: Int = 0,
  val deliveryFee: Int = 0,
  val serviceFee: Int = 0,
  val totalSpent: Int = 0,
  val fulfillmentType: String = "DELIVERY",
  val deliveryAddress: String? = null,
  val deliveryDirections: String? = null,
  val reservationDate: String? = null,
  val reservationTime: String? = null,
  val partySize: Int? = null,
  val specialInstructions: String? = null,
  val paymentProvider: String? = null,
  val senderName: String? = null,
  val senderPhone: String? = null,
  val paymentStatus: String = "PENDING_VERIFICATION",
  val paymentMethod: String? = null,
  val paymentTransactionId: String? = null,
  val gatewayReference: String? = null,
  val paidAmountTzs: Int? = null,
  val paidAtMillis: Long? = null,
  val paymentInitiatedAtMillis: Long? = null,
  val paymentExpiresAtMillis: Long? = null,
  val paymentFailureReason: String? = null,
  val estimatedPrepMinutes: Int = 20,
  val rejectionReason: String? = null,
  val readyTimestamp: Long? = null,
  val dateCompletedMillis: Long? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  fun toActiveOrder(imageResolver: (String) -> Int): ActiveOrder {
    val parsedItems = items.map { FirestoreOrderItem.fromMap(it, imageResolver) }
    val resolvedOrderNum = orderNumber.ifBlank { id }
    return ActiveOrder(
      orderId = orderId.ifBlank { id.ifBlank { resolvedOrderNum } },
      orderNumber = resolvedOrderNum,
      refNumber = refNumber.ifBlank { resolvedOrderNum },
      orderedTime = orderedTime.ifBlank { "Just now" },
      status = status,
      items = parsedItems,
      itemsSubtotal = itemsSubtotal,
      deliveryFee = deliveryFee,
      serviceFee = serviceFee,
      totalSpent = totalSpent,
      fulfillmentType = fulfillmentType,
      deliveryAddress = deliveryAddress?.takeIf { it.isNotBlank() },
      deliveryDirections = deliveryDirections?.takeIf { it.isNotBlank() },
      reservationDate = reservationDate?.takeIf { it.isNotBlank() },
      reservationTime = reservationTime?.takeIf { it.isNotBlank() },
      partySize = partySize?.takeIf { it > 0 },
      specialInstructions = specialInstructions?.takeIf { it.isNotBlank() },
      paymentProvider = paymentProvider?.takeIf { it.isNotBlank() },
      senderName = senderName?.takeIf { it.isNotBlank() },
      senderPhone = senderPhone?.takeIf { it.isNotBlank() },
      paymentStatus = paymentStatus,
      paymentMethod = paymentMethod?.takeIf { it.isNotBlank() },
      paymentTransactionId = paymentTransactionId?.takeIf { it.isNotBlank() },
      gatewayReference = gatewayReference?.takeIf { it.isNotBlank() },
      paidAmountTzs = paidAmountTzs?.takeIf { it > 0 },
      paidAtMillis = paidAtMillis?.takeIf { it > 0L },
      paymentInitiatedAtMillis = paymentInitiatedAtMillis?.takeIf { it > 0L },
      paymentExpiresAtMillis = paymentExpiresAtMillis?.takeIf { it > 0L },
      paymentFailureReason = paymentFailureReason?.takeIf { it.isNotBlank() },
      estimatedPrepMinutes = estimatedPrepMinutes,
      rejectionReason = rejectionReason?.takeIf { it.isNotBlank() },
      readyTimestamp = readyTimestamp?.takeIf { it > 0L },
      createdAtMillis = createdAt?.toDate()?.time ?: readyTimestamp ?: updatedAt?.toDate()?.time,
      userId = userId
    )
  }

  fun toPastOrder(): PastOrder {
    val resolvedOrderNum = orderNumber.ifBlank { id }
    val parsedItems = items.map { FirestoreOrderItem.fromMap(it, com.example.data.MenuRepository::getImageResForCode) }
    val parsedItemsSummary = parsedItems.joinToString(", ") { "${it.name} x${it.quantity}" }
    return PastOrder(
      id = orderId.ifBlank { id.ifBlank { resolvedOrderNum } },
      orderNumber = resolvedOrderNum,
      status = if (fulfillmentType == "DINE_IN") "Seated / Completed" else "Delivered",
      isDelivered = true,
      timeText = orderedTime.ifBlank { "Completed" },
      priceTzs = "TZS ${com.example.util.FormatUtils.formatNumber(totalSpent)}",
      paymentInfo = "${paymentProvider ?: "Mobile Money"} (${senderName ?: "Manual"})",
      fulfillmentSummary = if (fulfillmentType == "DINE_IN") {
        partySize?.let { "Dine-in ($it guests)" } ?: "Dine-in Reservation"
      } else {
        "Delivery: ${deliveryAddress ?: "Current Location"}"
      },
      itemsSummary = parsedItemsSummary,
      dateCompletedMillis = dateCompletedMillis ?: updatedAt?.toDate()?.time ?: createdAt?.toDate()?.time ?: System.currentTimeMillis(),
      totalAmountTzs = totalSpent,
      items = parsedItems,
      customerName = senderName?.takeIf { it.isNotBlank() } ?: ""
    )
  }
}

@IgnoreExtraProperties
data class FirestoreMenuItem(
  @DocumentId val id: String = "",
  val code: String = "",
  val title: String = "",
  val subtitle: String = "",
  val basePrice: Long = 0L,
  val displayOrder: Int = 0,
  @get:PropertyName("isAvailable")
  @PropertyName("isAvailable")
  val isAvailable: Boolean = true,
  val imageUrl: String? = null,
  val servingUnit: String = ""
)

@IgnoreExtraProperties
data class FirestoreUserProfile(
  @DocumentId val id: String = "",
  val uid: String = "",
  val email: String = "",
  val fullName: String = "",
  val phone: String = "",
  val role: String = "CUSTOMER",
  val photoUrl: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class FirestoreRoleAssignment(
  @DocumentId val id: String = "",
  val email: String = "",
  val role: String = "ADMIN",
  val assignedByUid: String? = null,
  val assignedByEmail: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)
