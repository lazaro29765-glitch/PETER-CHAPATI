package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MenuRepository
import com.example.data.OrderRepository
import com.example.data.StorefrontConfigRepository
import com.example.data.firebase.AppError
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.ErrorContext
import com.example.data.firebase.OrderQrEligibility
import com.example.data.firebase.QrVerificationRepository
import com.example.data.firebase.UiState
import com.example.model.ActiveOrder
import com.example.model.PastOrder
import com.example.util.NetworkConnectivityObserver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AdminDashboardViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext

  val liveOrders: StateFlow<List<ActiveOrder>> = OrderRepository.activeOrdersFlow
  val pastOrders: StateFlow<List<PastOrder>> = OrderRepository.pastOrdersFlow
  val ordersUiState: StateFlow<UiState<List<ActiveOrder>>> = OrderRepository.ordersUiState
  val ordersAppError: StateFlow<AppError?> = OrderRepository.ordersAppError

  private val _actionError = MutableStateFlow<AppError?>(null)
  val actionError: StateFlow<AppError?> = _actionError.asStateFlow()

  private val ensuredOrderTokenSignatures = mutableMapOf<String, String>()
  private val inFlightOrderTokens = mutableSetOf<String>()

  fun initializeAdminSync(skipRepositoryInitForTest: Boolean) {
    if (!skipRepositoryInitForTest) {
      OrderRepository.initIfNeeded(appContext)
      MenuRepository.startRealtimeSync(appContext)
      StorefrontConfigRepository.startRealtimeSync(appContext)
    }
  }

  fun clearNetworkErrorIfConnected(isInternetAvailable: Boolean) {
    if (isInternetAvailable && _actionError.value?.category == ErrorCategory.NETWORK) {
      _actionError.value = null
    }
  }

  fun dismissActionError() {
    _actionError.value = null
  }

  /**
   * Ensures QR tokens only once per (orderId, status, paymentStatus) signature and skips
   * orders currently in-flight, avoiding redundant Firestore queries/writes on snapshot emissions.
   */
  fun ensureQrTokensForEligibleOrders(orders: List<ActiveOrder>) {
    val approvedOrders = orders.filter {
      OrderQrEligibility.isEligibleForAdminVerification(it.status, it.paymentStatus) &&
        it.userId.isNotBlank()
    }
    if (approvedOrders.isEmpty()) return

    val toEnsure = approvedOrders.filter { order ->
      val key = order.orderId.ifBlank { order.orderNumber }
      val signature = "${order.status}|${order.paymentStatus}"
      ensuredOrderTokenSignatures[key] != signature && !inFlightOrderTokens.contains(key)
    }
    if (toEnsure.isEmpty()) return

    viewModelScope.launch {
      val qrRepo = QrVerificationRepository(appContext)
      for (order in toEnsure) {
        val key = order.orderId.ifBlank { order.orderNumber }
        val signature = "${order.status}|${order.paymentStatus}"
        inFlightOrderTokens.add(key)
        try {
          val result = qrRepo.ensureOrderQrTokenAsAdmin(order)
          if (result.isSuccess) {
            ensuredOrderTokenSignatures[key] = signature
          }
        } finally {
          inFlightOrderTokens.remove(key)
        }
      }
    }
  }

  fun performOrderUpdate(
    order: ActiveOrder,
    newStatus: String,
    newPaymentStatus: String? = null,
    rejectionReason: String? = null,
    onSuccessFeedback: () -> Unit
  ) {
    _actionError.value = null
    if (!NetworkConnectivityObserver.isNetworkAvailable(appContext)) {
      _actionError.value = AppError(
        title = "No Internet Connection",
        message = "Connect to the internet to confirm or update customer orders.",
        category = ErrorCategory.NETWORK,
        actionLabel = "Dismiss",
        canRetry = false
      )
      return
    }
    viewModelScope.launch {
      val result = OrderRepository.updateOrderStatusWithResult(
        context = appContext,
        orderNumber = order.orderId.ifBlank { order.orderNumber },
        newStatus = newStatus,
        newPaymentStatus = newPaymentStatus,
        rejectionReason = rejectionReason
      )
      result.onSuccess {
        onSuccessFeedback()
      }.onFailure { throwable ->
        _actionError.value = AppErrorMapper.fromThrowable(throwable, ErrorContext.ADMIN_ORDERS)
      }
    }
  }

  fun retryOrdersSync() {
    OrderRepository.retrySync(appContext)
  }
}
