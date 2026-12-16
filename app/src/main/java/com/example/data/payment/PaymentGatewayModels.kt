package com.example.data.payment

import com.example.model.CartItem

data class PaymentInitiationRequest(
  val idempotencyKey: String,
  val provider: String, // "MIXX_BY_YAS" or "MPESA"
  val phone: String,
  val senderName: String,
  val fulfillmentType: String, // "DELIVERY" or "DINE_IN"
  val reservationDate: String? = null,
  val reservationTime: String? = null,
  val specialInstructions: String? = null,
  val items: List<CartItem>
)

sealed interface PaymentInitiationResult {
  data class PendingConfirmation(
    val orderId: String,
    val orderNumber: String,
    val transactionId: String,
    val amountTzs: Int,
    val expiresAtMillis: Long,
    val gatewayReference: String? = null
  ) : PaymentInitiationResult

  data class NotConfigured(val message: String) : PaymentInitiationResult
  data class Failure(val message: String, val isNetworkError: Boolean = false) : PaymentInitiationResult
}

data class PaymentStatusSnapshot(
  val orderId: String,
  val orderNumber: String,
  val transactionId: String,
  val paymentStatus: String,
  val amountTzs: Int,
  val expiresAtMillis: Long = 0L,
  val failureReason: String? = null
)

data class AwaitingGatewayPaymentState(
  val orderId: String,
  val orderNumber: String,
  val transactionId: String,
  val providerDisplay: String,
  val phone: String,
  val amountTzs: Int,
  val expiresAtMillis: Long,
  val paymentStatus: String = "PROCESSING",
  val isCheckingStatus: Boolean = false,
  val statusMessage: String? = null
)
