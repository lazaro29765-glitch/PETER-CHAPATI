package com.example.model

/**
 * Cart Item Model for PETER CHAPATI.
 * Preserves product options (Beans packaging, Juice flavor) and item code.
 */
data class CartItem(
  val id: String,
  val menuItemCode: String = "item",
  val name: String,
  val description: String,
  val unitPrice: Int,
  val quantity: Int,
  val imageRes: Int,
  val selectedOption: String? = null, // e.g. "Served", "Packaged", "Mango", "Passion", "Avocado"
  val imageUrl: String? = null
) {
  val totalPrice: Int get() = unitPrice * quantity
}

/**
 * Active Customer Order with real backend lifecycle telemetry.
 */
data class ActiveOrder(
  val orderId: String = "",
  val orderNumber: String,
  val refNumber: String,
  val orderedTime: String,
  val status: String = "PENDING_PAYMENT", // PENDING_PAYMENT, PAYMENT_SUBMITTED, ACCEPTED, PREPARING, READY, OUT_FOR_DELIVERY, COMPLETED, CANCELLED
  val items: List<CartItem>,
  val itemsSubtotal: Int = 0,
  val deliveryFee: Int = 0,
  val serviceFee: Int = 0,
  val totalSpent: Int,
  val fulfillmentType: String = "DELIVERY", // "DELIVERY" or "DINE_IN"
  val deliveryAddress: String? = null,
  val deliveryDirections: String? = null,
  val reservationDate: String? = null,
  val reservationTime: String? = null,
  val partySize: Int? = null,
  val specialInstructions: String? = null,
  val paymentProvider: String? = null,
  val senderName: String? = null,
  val senderPhone: String? = null,
  val paymentStatus: String = "PENDING_VERIFICATION", // PENDING, PENDING_VERIFICATION, PROCESSING, PAID, VERIFIED, FAILED, EXPIRED, REJECTED, REFUNDED
  val paymentMethod: String? = null, // "MANUAL_MOBILE_MONEY" or "AZAMPAY_STK"
  val paymentTransactionId: String? = null,
  val gatewayReference: String? = null,
  val paidAmountTzs: Int? = null,
  val paidAtMillis: Long? = null,
  val paymentInitiatedAtMillis: Long? = null,
  val paymentExpiresAtMillis: Long? = null,
  val paymentFailureReason: String? = null,
  val estimatedPrepMinutes: Int = 20,
  val rejectionReason: String? = null,
  val readyTimestamp: Long? = null, // Timestamp (epoch millis) when status became READY
  val createdAtMillis: Long? = null, // Timestamp (epoch millis) when the order was created
  val userId: String = ""
) {
  // Backward compatibility helpers for UI
  val isDineIn: Boolean get() = fulfillmentType == "DINE_IN"
  val isReserveEarly: Boolean get() = isDineIn
  val customTime: String? get() = reservationTime
  val statusStep: Int get() = when {
    status in listOf("READY", "OUT_FOR_DELIVERY", "COMPLETED") -> 3
    paymentStatus in listOf("PAID", "VERIFIED") || status in listOf("PAYMENT_VERIFIED", "ACCEPTED", "PREPARING") -> 2
    else -> 1
  }
}

data class PastOrder(
  val id: String,
  val orderNumber: String,
  val status: String,
  val isDelivered: Boolean,
  val timeText: String,
  val priceTzs: String,
  val paymentInfo: String = "Manual Mobile Money",
  val fulfillmentSummary: String = "Delivery",
  val itemsSummary: String = "",
  val dateCompletedMillis: Long = System.currentTimeMillis(),
  val totalAmountTzs: Int = 0,
  val items: List<CartItem> = emptyList(),
  val customerName: String = ""
) {
  val resolvedTotalAmountTzs: Int
    get() = if (totalAmountTzs > 0) totalAmountTzs else priceTzs.filter { it.isDigit() }.toIntOrNull() ?: 0
}
