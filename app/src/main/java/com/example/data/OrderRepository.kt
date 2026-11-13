package com.example.data

import android.content.Context
import android.util.Log
import com.example.data.firebase.BusinessSettingsRepository
import com.example.data.firebase.FirebaseClient
import com.example.data.firebase.FirestoreOrder
import com.example.data.firebase.FirestoreOrderRepository
import com.example.data.firebase.OperationType
import com.example.data.firebase.OrderSubmissionResult
import com.example.data.firebase.UiState
import com.example.data.firebase.handleFirestoreError
import com.example.model.ActiveOrder
import com.example.model.PastOrder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Exclusive Cloud Firestore Order Repository Coordinator for PETER CHAPATI.
 * Removes all local JSON / SQLite / Supabase order databases.
 * Attaches real-time Firestore listeners only when Firebase Authentication is active
 * to prevent unauthenticated cold-start PERMISSION_DENIED failures.
 */
object OrderRepository {
  private const val TAG = "OrderRepository"
  private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val _activeOrdersFlow = MutableStateFlow<List<ActiveOrder>>(emptyList())
  val activeOrdersFlow: StateFlow<List<ActiveOrder>> = _activeOrdersFlow.asStateFlow()

  private val _pastOrdersFlow = MutableStateFlow<List<PastOrder>>(emptyList())
  val pastOrdersFlow: StateFlow<List<PastOrder>> = _pastOrdersFlow.asStateFlow()

  private val _ordersUiState = MutableStateFlow<UiState<List<ActiveOrder>>>(UiState.Empty)
  val ordersUiState: StateFlow<UiState<List<ActiveOrder>>> = _ordersUiState.asStateFlow()

  private var isInitialized = false
  private var firestoreListener: ListenerRegistration? = null
  private var authListener: FirebaseAuth.AuthStateListener? = null
  private var listeningUid: String? = null

  fun initIfNeeded(context: Context) {
    if (isInitialized) return
    isInitialized = true

    val auth = try {
      FirebaseClient.getAuth()
    } catch (e: Exception) {
      Log.d(TAG, "FirebaseAuth unavailable in current environment: ${e.message}")
      return
    }

    val appContext = context.applicationContext
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
      val user = firebaseAuth.currentUser
      if (user != null) {
        val isAdminUser = UserSessionManager.isWhitelistedAdminEmail(user.email)
        startFirestoreSync(appContext, user.uid, isAdminUser)
      } else {
        stopFirestoreSync()
      }
    }
    authListener = listener
    auth.addAuthStateListener(listener)

    auth.currentUser?.let { user ->
      startFirestoreSync(appContext, user.uid, UserSessionManager.isWhitelistedAdminEmail(user.email))
    }
  }

  private var listeningAsAdmin: Boolean = false

  private fun startFirestoreSync(context: Context, uid: String, asAdmin: Boolean = false) {
    if (listeningUid == uid && listeningAsAdmin == asAdmin && firestoreListener != null) return
    stopFirestoreSync()
    listeningUid = uid
    listeningAsAdmin = asAdmin
    _ordersUiState.value = UiState.Loading

    val db = try {
      FirebaseClient.getFirestore(context)
    } catch (e: Exception) {
      Log.e(TAG, "Unable to initialize Cloud Firestore: ${e.message}", e)
      _ordersUiState.value = UiState.Error(e.localizedMessage ?: "Firestore initialization failed")
      return
    }

    val query = if (asAdmin) {
      db.collection(FirestoreOrderRepository.COLLECTION_ORDERS)
    } else {
      db.collection(FirestoreOrderRepository.COLLECTION_ORDERS)
        .whereEqualTo("userId", uid)
    }

    firestoreListener = query
      .addSnapshotListener { snapshot, error ->
        if (error != null) {
          handleFirestoreError(error, OperationType.LIST, FirestoreOrderRepository.COLLECTION_ORDERS)
          _ordersUiState.value = UiState.Error(error.localizedMessage ?: "Failed to sync orders")
          return@addSnapshotListener
        }

        val activeList = mutableListOf<ActiveOrder>()
        val pastList = mutableListOf<PastOrder>()

        snapshot?.documents?.forEach { doc ->
          val firestoreOrder = doc.toObject(FirestoreOrder::class.java) ?: return@forEach
          if (firestoreOrder.status == "COMPLETED") {
            pastList.add(firestoreOrder.toPastOrder())
          } else {
            activeList.add(firestoreOrder.toActiveOrder(MenuRepository::getImageResForCode))
          }
        }

        _activeOrdersFlow.value = activeList
        _pastOrdersFlow.value = pastList.sortedByDescending { it.dateCompletedMillis }
        _ordersUiState.value = if (activeList.isEmpty()) UiState.Empty else UiState.Success(activeList)
      }
  }

  fun stopFirestoreSync() {
    firestoreListener?.remove()
    firestoreListener = null
    listeningUid = null
    listeningAsAdmin = false
    _activeOrdersFlow.value = emptyList()
    _pastOrdersFlow.value = emptyList()
    _ordersUiState.value = UiState.Empty
  }

  fun syncFromStorage(context: Context): List<ActiveOrder> {
    initIfNeeded(context)
    return _activeOrdersFlow.value
  }

  fun getActiveOrders(context: Context): List<ActiveOrder> {
    return _activeOrdersFlow.value
  }

  fun getPastOrders(context: Context): List<PastOrder> {
    return _pastOrdersFlow.value
  }

  suspend fun createAndSubmitOrder(
    context: Context,
    order: ActiveOrder
  ): Result<OrderSubmissionResult> {
    val result = FirestoreOrderRepository(context).createOrder(order)
    if (result.isSuccess) {
      val current = _activeOrdersFlow.value.toMutableList()
      current.removeAll { it.orderNumber == order.orderNumber }
      current.add(0, order)
      _activeOrdersFlow.value = current
      _ordersUiState.value = UiState.Success(current)
    }
    return result
  }

  fun addActiveOrder(context: Context, order: ActiveOrder) {
    val current = _activeOrdersFlow.value.toMutableList()
    current.removeAll { it.orderNumber == order.orderNumber || (it.orderId.isNotBlank() && it.orderId == order.orderId) }
    current.add(0, order)
    _activeOrdersFlow.value = current
    _ordersUiState.value = UiState.Success(current)

    repoScope.launch {
      try {
        FirestoreOrderRepository(context).createOrder(order)
      } catch (e: Exception) {
        Log.e(TAG, "Firestore order write failed: ${e.message}", e)
      }
    }
  }

  fun updateOrderPayment(
    context: Context,
    orderNumber: String,
    provider: String,
    senderPhone: String,
    senderName: String
  ) {
    val current = _activeOrdersFlow.value.toMutableList()
    val index = current.indexOfFirst { it.orderNumber == orderNumber }
    if (index >= 0) {
      current[index] = current[index].copy(
        paymentProvider = provider,
        senderPhone = senderPhone,
        senderName = senderName,
        status = "PAYMENT_SUBMITTED",
        paymentStatus = "PENDING_VERIFICATION"
      )
      _activeOrdersFlow.value = current
    }

    repoScope.launch {
      try {
        FirestoreOrderRepository(context).submitOrderPayment(
          orderNumber = orderNumber,
          provider = provider,
          senderPhone = senderPhone,
          senderName = senderName
        )
      } catch (e: Exception) {
        Log.e(TAG, "Firestore payment update failed: ${e.message}", e)
      }
    }
  }

  fun updateOrderStatus(
    context: Context,
    orderNumber: String,
    newStatus: String,
    newPaymentStatus: String? = null,
    rejectionReason: String? = null
  ) {
    val current = _activeOrdersFlow.value.toMutableList()
    val index = current.indexOfFirst { it.orderNumber == orderNumber }
    var resolvedReadyTs: Long? = null

    if (index >= 0) {
      val existing = current[index]
      val isNowReady = newStatus == "READY"
      resolvedReadyTs = if (isNowReady) System.currentTimeMillis() else existing.readyTimestamp
      val updated = existing.copy(
        status = newStatus,
        paymentStatus = newPaymentStatus ?: existing.paymentStatus,
        rejectionReason = rejectionReason ?: existing.rejectionReason,
        readyTimestamp = resolvedReadyTs
      )
      if (newStatus == "COMPLETED") {
        completeOrder(context, updated)
        return
      } else {
        current[index] = updated
        _activeOrdersFlow.value = current
      }
    }

    repoScope.launch {
      try {
        FirestoreOrderRepository(context).updateOrderStatus(
          orderNumber = orderNumber,
          newStatus = newStatus,
          newPaymentStatus = newPaymentStatus,
          rejectionReason = rejectionReason,
          readyTimestamp = resolvedReadyTs
        )
      } catch (e: Exception) {
        Log.e(TAG, "Firestore status update failed: ${e.message}", e)
      }
    }
  }

  /**
   * Checks if any orders in READY/OUT_FOR_DELIVERY status have exceeded 5 minutes (300,000 ms).
   * Transitions expired orders to COMPLETED in Cloud Firestore and moves them to pastOrdersFlow.
   */
  fun checkAndExpireReadyOrders(context: Context) {
    val current = _activeOrdersFlow.value
    val now = System.currentTimeMillis()
    val fiveMinutesMs = 5 * 60 * 1000L

    val expired = current.filter { order ->
      order.status in listOf("READY", "OUT_FOR_DELIVERY") &&
        order.readyTimestamp != null &&
        (now - order.readyTimestamp) >= fiveMinutesMs
    }

    if (expired.isNotEmpty()) {
      for (order in expired) {
        completeOrder(context, order)
      }
    }
  }

  fun searchOrders(context: Context, query: String): List<ActiveOrder> {
    val clean = query.trim().lowercase()
    val all = _activeOrdersFlow.value
    if (clean.isBlank()) return all
    return all.filter { order ->
      order.orderNumber.lowercase().contains(clean) ||
        order.refNumber.lowercase().contains(clean) ||
        (order.senderPhone != null && order.senderPhone.contains(clean)) ||
        (order.senderName != null && order.senderName.lowercase().contains(clean)) ||
        (order.deliveryAddress != null && order.deliveryAddress.lowercase().contains(clean))
    }
  }

  fun getPendingVerificationOrders(context: Context): List<ActiveOrder> {
    return _activeOrdersFlow.value.filter {
      it.paymentStatus == "PENDING_VERIFICATION" || it.status == "PAYMENT_SUBMITTED"
    }
  }

  fun getKitchenQueueOrders(context: Context): List<ActiveOrder> {
    return _activeOrdersFlow.value.filter {
      it.status == "ACCEPTED" || it.status == "PREPARING" || it.status == "PAYMENT_VERIFIED"
    }
  }

  fun getReadyOrders(context: Context): List<ActiveOrder> {
    return _activeOrdersFlow.value.filter {
      it.status == "READY" || it.status == "OUT_FOR_DELIVERY"
    }
  }

  fun purgeMockSampleOrders(context: Context) {
    val current = _activeOrdersFlow.value
    val realOrders = current.filterNot { it.orderId.startsWith("pc_ord_sample_") }
    if (realOrders.size != current.size) {
      _activeOrdersFlow.value = realOrders
    }
  }

  fun completeOrder(context: Context, order: ActiveOrder) {
    val current = _activeOrdersFlow.value.toMutableList()
    current.removeAll { it.orderNumber == order.orderNumber }
    _activeOrdersFlow.value = current

    val paymentInfoStr = "${order.paymentProvider ?: "Mobile Money"} (${order.senderName ?: "Manual"})"
    val pastOrder = PastOrder(
      id = order.orderId.ifBlank { order.orderNumber },
      orderNumber = order.orderNumber,
      status = if (order.isDineIn) "Seated / Completed" else "Delivered",
      isDelivered = true,
      timeText = order.orderedTime,
      priceTzs = "TZS ${order.totalSpent}",
      paymentInfo = paymentInfoStr,
      fulfillmentSummary = if (order.isDineIn) "Dine-in (${order.partySize ?: 1} guests)" else "Delivery: ${order.deliveryAddress ?: "Current Location"}",
      itemsSummary = order.items.joinToString(", ") { "${it.name} x${it.quantity}" },
      dateCompletedMillis = System.currentTimeMillis()
    )
    val pastList = _pastOrdersFlow.value.toMutableList()
    pastList.removeAll { it.orderNumber == order.orderNumber }
    pastList.add(0, pastOrder)
    _pastOrdersFlow.value = pastList

    repoScope.launch {
      try {
        FirestoreOrderRepository(context).updateOrderStatus(
          orderNumber = order.orderNumber,
          newStatus = "COMPLETED"
        )
      } catch (e: Exception) {
        Log.e(TAG, "Firestore completeOrder update failed: ${e.message}", e)
      }
    }
  }

  fun getFixedDeliveryFee(context: Context): Int {
    return UserSessionManager.getDeliveryFeePref(context)
  }

  fun setFixedDeliveryFee(context: Context, feeTzs: Int) {
    val sanitizedFee = if (feeTzs < 0) 0 else feeTzs
    UserSessionManager.setDeliveryFeePref(context, sanitizedFee)
    repoScope.launch {
      try {
        BusinessSettingsRepository(context).updateFixedDeliveryFee(sanitizedFee)
      } catch (e: Exception) {
        Log.d(TAG, "Firestore delivery fee sync notice: ${e.message}")
      }
    }
  }

  fun clearInMemoryOrdersForTest() {
    _activeOrdersFlow.value = emptyList()
    _pastOrdersFlow.value = emptyList()
    _ordersUiState.value = UiState.Empty
  }
}
