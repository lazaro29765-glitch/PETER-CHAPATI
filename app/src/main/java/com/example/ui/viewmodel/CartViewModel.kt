package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.OrderRepository
import com.example.data.UserSessionManager
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.BusinessSettingsRepository
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.ErrorContext
import com.example.data.firebase.PaymentInstructionDetails
import com.example.data.payment.AwaitingGatewayPaymentState
import com.example.data.payment.PaymentGatewayRepository
import com.example.data.payment.PaymentInitiationRequest
import com.example.data.payment.PaymentInitiationResult
import com.example.domain.InputValidator
import com.example.domain.PricingCalculator
import com.example.model.ActiveOrder
import com.example.model.CartItem
import com.example.ui.cart.MobilePaymentProvider
import com.example.ui.cart.OrderFulfillmentType
import com.example.ui.cart.isValidEveningReservationTime
import com.example.util.FormatUtils
import com.example.util.NetworkConnectivityObserver
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

data class CartPricingUiState(
  val isDeliveryConfigured: Boolean = true,
  val configuredDeliveryFee: Long? = null,
  val freeThreshold: Long? = null,
  val serviceFee: Long = 0L,
  val isPaymentConfigured: Boolean = true,
  val providerInstructions: Map<String, PaymentInstructionDetails> = emptyMap(),
  val isSubmitting: Boolean = false,
  val submissionError: String? = null,
  val submissionErrorIsNetwork: Boolean = false,
  val awaitingPayment: AwaitingGatewayPaymentState? = null
)

class CartViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext
  private var activeIdempotencyKey: String? = null
  private var paymentWatchJob: Job? = null
  private var latestPendingOnSuccess: ((ActiveOrder) -> Unit)? = null

  private val _uiState = MutableStateFlow(
    CartPricingUiState(
      configuredDeliveryFee = OrderRepository.getFixedDeliveryFee(appContext).toLong()
    )
  )
  val uiState: StateFlow<CartPricingUiState> = _uiState.asStateFlow()

  fun loadBusinessSettings(forceRefresh: Boolean = false) {
    viewModelScope.launch {
      val settingsResult = BusinessSettingsRepository(appContext).getBusinessSettings(
        forceRefresh = forceRefresh
      )
      if (settingsResult.isSuccess) {
        val settings = settingsResult.getOrNull()
        _uiState.update { prev ->
          var updatedFee = prev.configuredDeliveryFee
          var updatedThreshold = prev.freeThreshold
          var updatedServiceFee = prev.serviceFee
          var updatedProviders = prev.providerInstructions

          if (settings != null && settings.deliveryPricing.isConfigured) {
            if (settings.deliveryPricing.baseDeliveryFee != null) {
              updatedFee = settings.deliveryPricing.baseDeliveryFee
            }
            if (settings.deliveryPricing.freeDeliveryThreshold != null) {
              updatedThreshold = settings.deliveryPricing.freeDeliveryThreshold
            }
          } else {
            updatedFee = OrderRepository.getFixedDeliveryFee(appContext).toLong()
          }

          if (settings != null && settings.isPaymentConfigured) {
            updatedProviders = settings.paymentProviders
          }

          if (settings != null && settings.serviceFeeEnabled) {
            updatedServiceFee = settings.serviceFeeAmount
          }

          prev.copy(
            isDeliveryConfigured = true,
            configuredDeliveryFee = updatedFee,
            freeThreshold = updatedThreshold,
            serviceFee = updatedServiceFee,
            isPaymentConfigured = true,
            providerInstructions = updatedProviders
          )
        }
      } else {
        _uiState.update { prev ->
          prev.copy(
            isDeliveryConfigured = true,
            configuredDeliveryFee = OrderRepository.getFixedDeliveryFee(appContext).toLong(),
            isPaymentConfigured = true
          )
        }
      }
    }
  }

  fun clearError(onlyIfNetworkError: Boolean = false) {
    _uiState.update { prev ->
      if (onlyIfNetworkError && !prev.submissionErrorIsNetwork) {
        prev
      } else {
        prev.copy(submissionError = null, submissionErrorIsNetwork = false)
      }
    }
  }

  fun setValidationError(message: String?) {
    _uiState.update { it.copy(submissionError = message, submissionErrorIsNetwork = false) }
  }

  fun dismissAwaitingPayment() {
    paymentWatchJob?.cancel()
    paymentWatchJob = null
    activeIdempotencyKey = null
    latestPendingOnSuccess = null
    _uiState.update { it.copy(awaitingPayment = null, isSubmitting = false) }
  }

  fun refreshAwaitingPaymentStatus() {
    val current = _uiState.value.awaitingPayment ?: return
    val onSuccess = latestPendingOnSuccess ?: return
    if (current.isCheckingStatus) return

    viewModelScope.launch {
      _uiState.update { state ->
        state.copy(
          awaitingPayment = state.awaitingPayment?.copy(isCheckingStatus = true, statusMessage = null)
        )
      }
      val checkResult = PaymentGatewayRepository.checkPaymentStatus(
        transactionId = current.transactionId,
        orderId = current.orderId
      )
      if (checkResult.isSuccess) {
        val snap = checkResult.getOrThrow()
        when (snap.paymentStatus.uppercase(Locale.US)) {
          "PAID" -> {
            val matchedOrder = OrderRepository.activeOrdersFlow.value.firstOrNull {
              it.orderId == current.orderId
            } ?: ActiveOrder(
              orderId = snap.orderId,
              orderNumber = snap.orderNumber.ifBlank { current.orderNumber },
              refNumber = snap.orderNumber.ifBlank { current.orderNumber },
              orderedTime = FormatUtils.formatTimePaddedAmPm(),
              status = "PAYMENT_VERIFIED",
              items = emptyList(),
              totalSpent = snap.amountTzs.takeIf { it > 0 } ?: current.amountTzs,
              paymentProvider = current.providerDisplay,
              senderPhone = current.phone,
              paymentStatus = "PAID",
              paymentMethod = "AZAMPAY_STK",
              paymentTransactionId = current.transactionId
            )
            dismissAwaitingPayment()
            onSuccess(matchedOrder)
          }
          "FAILED", "EXPIRED", "REJECTED" -> {
            val msg = snap.failureReason ?: if (snap.paymentStatus.uppercase(Locale.US) == "EXPIRED") {
              "Payment confirmation timed out. Please try again."
            } else {
              "Payment was not completed. Please try again."
            }
            dismissAwaitingPayment()
            _uiState.update {
              it.copy(submissionError = msg, submissionErrorIsNetwork = false)
            }
          }
          else -> {
            _uiState.update { state ->
              state.copy(
                awaitingPayment = state.awaitingPayment?.copy(
                  isCheckingStatus = false,
                  statusMessage = "Still waiting for PIN confirmation on ${current.phone}."
                )
              )
            }
          }
        }
      } else {
        _uiState.update { state ->
          state.copy(
            awaitingPayment = state.awaitingPayment?.copy(
              isCheckingStatus = false,
              statusMessage = "Could not reach payment server yet. Please retry."
            )
          )
        }
      }
    }
  }

  private fun startObservingGatewayPayment(
    orderId: String,
    transactionId: String,
    providerDisplay: String,
    phone: String,
    onSuccess: (ActiveOrder) -> Unit
  ) {
    latestPendingOnSuccess = onSuccess
    paymentWatchJob?.cancel()
    paymentWatchJob = viewModelScope.launch {
      // Observe real-time Firestore order updates for immediate PAID transition
      launch {
        OrderRepository.activeOrdersFlow.collect { orders ->
          val matched = orders.firstOrNull { it.orderId == orderId } ?: return@collect
          val upperPay = matched.paymentStatus.uppercase(Locale.US)
          if (upperPay == "PAID") {
            dismissAwaitingPayment()
            onSuccess(matched)
          } else if (upperPay in setOf("FAILED", "EXPIRED", "REJECTED")) {
            val reason = matched.paymentFailureReason ?: "Payment could not be completed. Please try again."
            dismissAwaitingPayment()
            _uiState.update {
              it.copy(submissionError = reason, submissionErrorIsNetwork = false)
            }
          }
        }
      }

      // Gentle background poll every 5s in case callback webhook is still settling
      while (isActive && _uiState.value.awaitingPayment != null) {
        delay(5_000L)
        if (_uiState.value.awaitingPayment != null) {
          refreshAwaitingPaymentStatus()
        }
      }
    }
  }

  fun submitOrder(
    cartItems: List<CartItem>,
    fulfillmentType: OrderFulfillmentType,
    reservationDate: String,
    reservationTime: String,
    specialInstructions: String,
    selectedProvider: MobilePaymentProvider?,
    senderPhoneInput: String,
    senderNameInput: String,
    subtotal: Int,
    effectiveDeliveryFee: Long,
    serviceFee: Long,
    total: Long,
    onSuccess: (ActiveOrder) -> Unit
  ) {
    if (fulfillmentType == OrderFulfillmentType.DINE_IN && !isValidEveningReservationTime(reservationTime)) {
      setValidationError(
        "Reserve time starts from 6:00 PM in the evening. Please select 6:00 PM or later to proceed."
      )
      return
    }

    if (selectedProvider == null) {
      setValidationError("Please select a payment option above")
      return
    }

    if (selectedProvider != MobilePaymentProvider.MIXX_BY_YAS &&
      selectedProvider != MobilePaymentProvider.MPESA
    ) {
      setValidationError("Only Mixx by Yas and M-Pesa are supported.")
      return
    }

    if (!_uiState.value.isPaymentConfigured) {
      setValidationError(
        "Official payment accounts are currently awaiting owner verification. Please try again once verified."
      )
      return
    }

    val trimmedPhone = InputValidator.sanitizePhone(senderPhoneInput, 40)
    if (trimmedPhone.length < 7) {
      setValidationError("Please enter the mobile number used to send the payment (e.g. 07XXXXXXXX)")
      return
    }

    val trimmedSender = InputValidator.sanitizeSingleLine(senderNameInput, 120)
    if (trimmedSender.length < 3) {
      setValidationError("Please enter your full name as registered on your mobile money account")
      return
    }

    if (!NetworkConnectivityObserver.isNetworkAvailable(appContext)) {
      _uiState.update {
        it.copy(
          submissionErrorIsNetwork = true,
          submissionError = "You appear to be offline. Connect to the internet to complete payment and place your order."
        )
      }
      return
    }

    val computedTotal = PricingCalculator.computeTotal(
      itemsSubtotal = subtotal,
      deliveryFee = effectiveDeliveryFee.toInt(),
      serviceFee = serviceFee.toInt()
    )

    UserSessionManager.savePaymentMethod(appContext, trimmedPhone, trimmedSender)

    _uiState.update {
      it.copy(
        isSubmitting = true,
        submissionError = null,
        submissionErrorIsNetwork = false
      )
    }

    viewModelScope.launch {
      val cleanNotes = InputValidator.sanitizeMultiLine(specialInstructions, 500)
        .takeIf { it.isNotBlank() }
      val fulfillmentCode = if (fulfillmentType == OrderFulfillmentType.DELIVERY) "DELIVERY" else "DINE_IN"

      // Path A: Cloudflare Worker + AzamPay STK gateway (when PAYMENT_API_BASE_URL is configured)
      if (PaymentGatewayRepository.isConfigured()) {
        val idemKey = activeIdempotencyKey ?: UUID.randomUUID().toString().also {
          activeIdempotencyKey = it
        }
        val canonicalProvider = if (selectedProvider == MobilePaymentProvider.MPESA) "MPESA" else "MIXX_BY_YAS"
        when (
          val gatewayResult = PaymentGatewayRepository.initiatePayment(
            PaymentInitiationRequest(
              idempotencyKey = idemKey,
              provider = canonicalProvider,
              phone = trimmedPhone,
              senderName = trimmedSender,
              fulfillmentType = fulfillmentCode,
              reservationDate = reservationDate.takeIf { fulfillmentType == OrderFulfillmentType.DINE_IN },
              reservationTime = reservationTime.takeIf { fulfillmentType == OrderFulfillmentType.DINE_IN },
              specialInstructions = cleanNotes,
              items = cartItems.toList()
            )
          )
        ) {
          is PaymentInitiationResult.PendingConfirmation -> {
            // Never mark PAID or clear cart yet — wait for verified backend callback & Firestore PAID update.
            _uiState.update {
              it.copy(
                isSubmitting = false,
                awaitingPayment = AwaitingGatewayPaymentState(
                  orderId = gatewayResult.orderId,
                  orderNumber = gatewayResult.orderNumber,
                  transactionId = gatewayResult.transactionId,
                  providerDisplay = selectedProvider.displayName,
                  phone = trimmedPhone,
                  amountTzs = gatewayResult.amountTzs.takeIf { amt -> amt > 0 } ?: computedTotal,
                  expiresAtMillis = gatewayResult.expiresAtMillis
                )
              )
            }
            startObservingGatewayPayment(
              orderId = gatewayResult.orderId,
              transactionId = gatewayResult.transactionId,
              providerDisplay = selectedProvider.displayName,
              phone = trimmedPhone,
              onSuccess = onSuccess
            )
          }
          is PaymentInitiationResult.NotConfigured -> {
            activeIdempotencyKey = null
            _uiState.update {
              it.copy(
                isSubmitting = false,
                submissionErrorIsNetwork = false,
                submissionError = gatewayResult.message
              )
            }
          }
          is PaymentInitiationResult.Failure -> {
            activeIdempotencyKey = null
            _uiState.update {
              it.copy(
                isSubmitting = false,
                submissionErrorIsNetwork = gatewayResult.isNetworkError,
                submissionError = gatewayResult.message
              )
            }
          }
        }
        return@launch
      }

      // Path B: Legacy manual mobile money verification submission (when gateway URL is not configured)
      val newActiveOrder = ActiveOrder(
        orderId = "",
        orderNumber = "",
        refNumber = "",
        orderedTime = FormatUtils.formatTimePaddedAmPm(),
        status = "PAYMENT_SUBMITTED",
        items = cartItems.toList(),
        itemsSubtotal = subtotal,
        deliveryFee = effectiveDeliveryFee.toInt(),
        serviceFee = serviceFee.toInt(),
        totalSpent = computedTotal,
        fulfillmentType = fulfillmentCode,
        deliveryAddress = null,
        deliveryDirections = null,
        reservationDate = reservationDate.takeIf { fulfillmentType == OrderFulfillmentType.DINE_IN },
        reservationTime = reservationTime.takeIf { fulfillmentType == OrderFulfillmentType.DINE_IN },
        partySize = null,
        specialInstructions = cleanNotes,
        paymentProvider = selectedProvider.lipaTitle,
        senderPhone = trimmedPhone,
        senderName = trimmedSender,
        paymentStatus = "PENDING_VERIFICATION",
        paymentMethod = "MANUAL_MOBILE_MONEY"
      )

      val orderResult = OrderRepository.createAndSubmitOrder(appContext, newActiveOrder)
      _uiState.update { it.copy(isSubmitting = false) }

      if (orderResult.isSuccess) {
        val submission = orderResult.getOrThrow()
        val persistedOrder = newActiveOrder.copy(
          orderId = submission.orderId,
          orderNumber = submission.orderNumber,
          refNumber = submission.orderNumber
        )
        onSuccess(persistedOrder)
      } else {
        val error = AppErrorMapper.fromThrowable(
          orderResult.exceptionOrNull() ?: IllegalStateException("Order submission failed"),
          ErrorContext.CHECKOUT
        )
        _uiState.update {
          it.copy(
            submissionErrorIsNetwork = error.category == ErrorCategory.NETWORK,
            submissionError = error.message
          )
        }
      }
    }
  }
}
