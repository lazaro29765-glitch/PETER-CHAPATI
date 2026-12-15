package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.UserSessionManager
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.ErrorContext
import com.example.data.firebase.FirestoreOrder
import com.example.data.firebase.FirestoreOrderRepository
import com.example.data.firebase.FirestoreUserProfile
import com.example.data.firebase.FirestoreUserRepository
import com.example.data.firebase.UiState
import com.example.ui.admin.RegisteredCustomerSummary
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class AdminCustomersViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext

  private val _customersState = MutableStateFlow<UiState<List<RegisteredCustomerSummary>>>(UiState.Loading)
  val customersState: StateFlow<UiState<List<RegisteredCustomerSummary>>> = _customersState.asStateFlow()

  private var observeJob: Job? = null

  fun startObserving(isAuthorized: Boolean) {
    if (!isAuthorized) {
      observeJob?.cancel()
      observeJob = null
      return
    }
    observeJob?.cancel()
    _customersState.value = UiState.Loading
    val userRepo = FirestoreUserRepository(appContext)
    val orderRepo = FirestoreOrderRepository(appContext)

    observeJob = viewModelScope.launch {
      combine(
        userRepo.observeAllUsers(),
        orderRepo.observeAllOrders()
      ) { users: List<FirestoreUserProfile>, orders: List<FirestoreOrder> ->
        val countsByUid = orders
          .filter { it.userId.isNotBlank() }
          .groupingBy { it.userId }
          .eachCount()

        users.map { user ->
          val key = user.uid.ifBlank { user.id }
          val resolvedRole = if (UserSessionManager.isWhitelistedAdminEmail(user.email)) {
            UserSessionManager.ROLE_ADMIN
          } else {
            UserSessionManager.normalizeRole(user.role)
          }
          RegisteredCustomerSummary(
            profile = user.copy(role = resolvedRole),
            totalOrders = countsByUid[key] ?: 0
          )
        }
      }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val rootError = firestoreError ?: error
          val appError = AppErrorMapper.fromThrowable(rootError, ErrorContext.ADMIN_CUSTOMERS)
          _customersState.value = UiState.Error(appError.message)
        }
        .collect { list ->
          _customersState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
        }
    }
  }
}
