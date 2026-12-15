package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.OrderRepository
import com.example.data.firebase.AppError
import com.example.data.firebase.UiState
import com.example.model.ActiveOrder
import com.example.model.PastOrder
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class OrdersViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext

  val activeOrdersFlow: StateFlow<List<ActiveOrder>> = OrderRepository.activeOrdersFlow
  val pastOrdersFlow: StateFlow<List<PastOrder>> = OrderRepository.pastOrdersFlow
  val cancelledOrdersFlow: StateFlow<List<ActiveOrder>> = OrderRepository.cancelledOrdersFlow
  val ordersUiState: StateFlow<UiState<List<ActiveOrder>>> = OrderRepository.ordersUiState
  val ordersAppError: StateFlow<AppError?> = OrderRepository.ordersAppError

  fun initializeAndExpireReadyOrders() {
    OrderRepository.initIfNeeded(appContext)
    OrderRepository.checkAndExpireReadyOrders(appContext)
  }

  fun checkAndExpireReadyOrders() {
    OrderRepository.checkAndExpireReadyOrders(appContext)
  }

  fun retrySync() {
    OrderRepository.retrySync(appContext)
  }

  suspend fun refreshFromServer(): Result<Unit> {
    return OrderRepository.refreshFromServer(appContext)
  }

  suspend fun deletePlacedOrder(
    order: ActiveOrder,
    skipFirestoreForTest: Boolean
  ): Result<Unit> {
    return OrderRepository.deletePlacedOrder(
      context = appContext,
      order = order,
      skipFirestoreForTest = skipFirestoreForTest
    )
  }

  fun completeActiveOrder(order: ActiveOrder) {
    viewModelScope.launch {
      OrderRepository.completeOrder(appContext, order)
    }
  }
}
