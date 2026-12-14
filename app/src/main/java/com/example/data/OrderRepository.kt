package com.example.data

import android.content.Context
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.example.data.firebase.AppError
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.BusinessSettingsRepository
import com.example.data.firebase.ErrorContext
import com.example.data.firebase.FirebaseClient
import com.example.data.firebase.FirestoreOrder
import com.example.data.firebase.FirestoreOrderRepository
import com.example.data.firebase.OperationType
import com.example.data.firebase.OrderSubmissionResult
import com.example.data.firebase.QrVerificationRepository
import com.example.data.firebase.UiState
import com.example.data.firebase.awaitResult
import com.example.data.firebase.handleFirestoreError
import com.example.model.ActiveOrder
import com.example.model.PastOrder
import com.example.util.NetworkConnectivityObserver
import com.example.util.NotificationHelper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.CancellationException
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
  const val COOKING_TIME_HOUR_24 = 18
  const val DELETE_CUTOFF_HOUR_24 = 17
  private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  @Volatile
  private var currentTimeMillisProvider: () -> Long = { System.currentTimeMillis() }

  fun currentTimeMillis(): Long = currentTimeMillisProvider()

  @VisibleForTesting
  fun setCurrentTimeMillisProviderForTest(provider: (() -> Long)?) {
    currentTimeMillisProvider = provider ?: { System.currentTimeMillis() }
  }

  private val _activeOrdersFlow = MutableStateFlow<List<ActiveOrder>>(emptyList())
  val activeOrdersFlow: StateFlow<List<ActiveOrder>> = _activeOrdersFlow.asStateFlow()

  private val _pastOrdersFlow = MutableStateFlow<List<PastOrder>>(emptyList())
  val pastOrdersFlow: StateFlow<List<PastOrder>> = _pastOrdersFlow.asStateFlow()

  private val _cancelledOrdersFlow = MutableStateFlow<List<ActiveOrder>>(emptyList())
  val cancelledOrdersFlow: StateFlow<List<ActiveOrder>> = _cancelledOrdersFlow.asStateFlow()

  private val _ordersUiState = MutableStateFlow<UiState<List<ActiveOrder>>>(UiState.Empty)
  val ordersUiState: StateFlow<UiState<List<ActiveOrder>>> = _ordersUiState.asStateFlow()

  private val _ordersAppError = MutableStateFlow<AppError?>(null)
  val ordersAppError: StateFlow<AppError?> = _ordersAppError.asStateFlow()

  private var isInitialized = false
  private var firestoreListener: ListenerRegistration? = null
  private var authListener: FirebaseAuth.AuthStateListener? = null
  private var listeningUid: String? = null

  fun initIfNeeded(context: Context) {
    if (isInitialized) return

    val auth = try {
      FirebaseClient.getAuth(context)
    } catch (e: Exception) {
      Log.d(TAG, "FirebaseAuth unavailable in current environment: ${e.message}")
      return
    }

    val appContext = context.applicationContext
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
      val user = firebaseAuth.currentUser
      if (user != null) {
        val isAdminMode = AuthRepository.isOperatingInAdminMode(appContext, user)
        startFirestoreSync(appContext, user.uid, isAdminMode)
        if (user.isEmailVerified) {
          repoScope.launch {
            val remoteRole = AuthRepository.refreshUserRole(appContext)
            val remoteAdminMode = remoteRole == UserSessionManager.ROLE_ADMIN &&
              !UserSessionManager.isViewingAsCustomer(appContext)
            val stillUser = AuthRepository.getCurrentUser()
            if (stillUser?.uid == user.uid && remoteAdminMode != listeningAsAdmin) {
              startFirestoreSync(appContext, user.uid, remoteAdminMode)
            }
          }
        }
      } else if (listeningUid != null || firestoreListener != null) {
        stopFirestoreSync()
      }
    }
    authListener = listener
    auth.addAuthStateListener(listener)
    isInitialized = true

    auth.currentUser?.let { user ->
      startFirestoreSync(appContext, user.uid, AuthRepository.isOperatingInAdminMode(appContext, user))
    }
    StorefrontConfigRepository.startRealtimeSync(appContext)
  }

  fun refreshSyncMode(context: Context) {
    val appContext = context.applicationContext
    val user = AuthRepository.getCurrentUser() ?: return
    val opsMode = AuthRepository.isOperatingInAdminMode(appContext, user)
    startFirestoreSync(appContext, user.uid, opsMode)
  }

  private var listeningAsAdmin: Boolean = false
  private var hasBaselineSnapshot: Boolean = false
  private val knownOrderStatuses = mutableMapOf<String, String>()
  @Volatile
  private var suppressAdminDeleteNotifications: Boolean = false

  private fun startFirestoreSync(context: Context, uid: String, asAdmin: Boolean = false) {
    if (listeningUid == uid && listeningAsAdmin == asAdmin && firestoreListener != null) return
    stopFirestoreSync()
    listeningUid = uid
    listeningAsAdmin = asAdmin
    hasBaselineSnapshot = false
    knownOrderStatuses.clear()
    _ordersUiState.value = UiState.Loading
    _ordersAppError.value = null

    val appContext = context.applicationContext
    val db = try {
      FirebaseClient.getFirestore(appContext)
    } catch (e: Exception) {
      Log.e(TAG, "Unable to initialize orders database: ${e.javaClass.simpleName}", e)
      val appError = AppErrorMapper.fromThrowable(e, ErrorContext.ORDERS)
      _ordersAppError.value = appError
      _ordersUiState.value = UiState.Error(appError.message)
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
          val appError = AppErrorMapper.fromThrowable(
            error,
            if (asAdmin) ErrorContext.ADMIN_ORDERS else ErrorContext.ORDERS
          )
          _ordersAppError.value = appError
          _ordersUiState.value = UiState.Error(appError.message)
          return@addSnapshotListener
        }

        val activeList = mutableListOf<ActiveOrder>()
        val pastList = mutableListOf<PastOrder>()
        val cancelledList = mutableListOf<ActiveOrder>()

        snapshot?.documents?.forEach { doc ->
          val firestoreOrder = doc.toObject(FirestoreOrder::class.java) ?: return@forEach
          val upperStatus = firestoreOrder.status.trim().uppercase(java.util.Locale.US)
          val upperPayment = firestoreOrder.paymentStatus.trim().uppercase(java.util.Locale.US)
          when {
            upperStatus == "COMPLETED" -> pastList.add(firestoreOrder.toPastOrder())
            upperStatus in listOf("CANCELLED", "REJECTED") || upperPayment == "REJECTED" ->
              cancelledList.add(firestoreOrder.toActiveOrder(MenuRepository::getImageResForCode))
            else -> activeList.add(firestoreOrder.toActiveOrder(MenuRepository::getImageResForCode))
          }
        }

        val sortedActive = activeList.sortedWith(
          compareByDescending<ActiveOrder> { it.createdAtMillis ?: 0L }
            .thenByDescending { it.orderNumber }
        )
        val sortedCancelled = cancelledList.sortedWith(
          compareByDescending<ActiveOrder> { it.createdAtMillis ?: 0L }
            .thenByDescending { it.orderNumber }
        )
        val sortedPast = pastList.sortedByDescending { it.dateCompletedMillis }

        dispatchRoleScopedOrderNotifications(
          context = appContext,
          listenerUid = uid,
          listenerAsAdmin = asAdmin,
          activeList = sortedActive,
          pastList = sortedPast,
          cancelledList = sortedCancelled
        )

        _ordersAppError.value = null
        _activeOrdersFlow.value = sortedActive
        _pastOrdersFlow.value = sortedPast
        _cancelledOrdersFlow.value = sortedCancelled
        _ordersUiState.value = if (sortedActive.isEmpty()) UiState.Empty else UiState.Success(sortedActive)
      }
  }

  @VisibleForTesting
  internal fun dispatchRoleScopedOrderNotifications(
    context: Context,
    listenerUid: String,
    listenerAsAdmin: Boolean,
    activeList: List<ActiveOrder>,
    pastList: List<PastOrder>,
    cancelledList: List<ActiveOrder> = emptyList(),
    bypassAuthGuardForTest: Boolean = false
  ) {
    val effectiveRole = if (bypassAuthGuardForTest) {
      if (listenerAsAdmin) UserSessionManager.ROLE_ADMIN else UserSessionManager.ROLE_CUSTOMER
    } else {
      val currentUser = AuthRepository.getCurrentUser() ?: return
      if (currentUser.uid != listenerUid) return
      val isCurrentlyOps = AuthRepository.isOperatingInAdminMode(context, currentUser)
      if (isCurrentlyOps != listenerAsAdmin) return
      val currentRole = AuthRepository.resolveRoleForUser(context, currentUser)
      UserSessionManager.resolveEffectivePortalRole(context, currentRole)
    }

    val currentStatuses = LinkedHashMap<String, String>(activeList.size + pastList.size + cancelledList.size)
    for (order in activeList) {
      currentStatuses[order.orderNumber] = order.status
    }
    for (cancelled in cancelledList) {
      currentStatuses[cancelled.orderNumber] = cancelled.status
    }
    for (past in pastList) {
      currentStatuses[past.orderNumber] = "COMPLETED"
    }

    if (!hasBaselineSnapshot) {
      knownOrderStatuses.clear()
      knownOrderStatuses.putAll(currentStatuses)
      hasBaselineSnapshot = true
      return
    }

    if (listenerAsAdmin) {
      // Admin mode receives incoming new-order and customer-deletion notifications
      if (effectiveRole == UserSessionManager.ROLE_ADMIN) {
        for (order in activeList) {
          if (!knownOrderStatuses.containsKey(order.orderNumber) &&
            order.status in listOf("PENDING_PAYMENT", "PAYMENT_SUBMITTED")
          ) {
            NotificationHelper.notifyAdminNewOrder(context, order.orderNumber)
          }
        }
        if (!suppressAdminDeleteNotifications) {
          for ((prevOrderNumber, prevStatus) in knownOrderStatuses) {
            val upperPrev = prevStatus.trim().uppercase(Locale.US)
            if (!currentStatuses.containsKey(prevOrderNumber) &&
              upperPrev !in listOf("COMPLETED", "CANCELLED", "REJECTED")
            ) {
              NotificationHelper.notifyAdminOrderDeleted(context, prevOrderNumber)
            }
          }
        }
      }
    } else {
      // Customer receives notifications ONLY when an order is Accepted or Ready (not on placement)
      val acceptedStatuses = setOf("ACCEPTED", "PREPARING", "PAYMENT_VERIFIED")
      val readyStatuses = setOf("READY", "OUT_FOR_DELIVERY")
      for (order in activeList) {
        if (order.userId.isNotBlank() && order.userId != listenerUid) continue
        val upperStatus = order.status.trim().uppercase(Locale.US)
        val upperPrev = knownOrderStatuses[order.orderNumber]?.trim()?.uppercase(Locale.US)
        if (upperPrev != upperStatus) {
          when {
            upperStatus in acceptedStatuses && upperPrev !in acceptedStatuses ->
              NotificationHelper.notifyOrderAccepted(context, order.orderNumber)
            upperStatus in readyStatuses && upperPrev !in readyStatuses ->
              NotificationHelper.notifyOrderReady(context, order.orderNumber)
          }
        }
      }
    }

    knownOrderStatuses.clear()
    knownOrderStatuses.putAll(currentStatuses)
  }

  fun stopFirestoreSync() {
    firestoreListener?.remove()
    firestoreListener = null
    listeningUid = null
    listeningAsAdmin = false
    hasBaselineSnapshot = false
    knownOrderStatuses.clear()
    _activeOrdersFlow.value = emptyList()
    _pastOrdersFlow.value = emptyList()
    _cancelledOrdersFlow.value = emptyList()
    _ordersAppError.value = null
    _ordersUiState.value = UiState.Empty
  }

  fun retrySync(context: Context) {
    val user = try {
      FirebaseClient.getAuth().currentUser
    } catch (_: Exception) {
      null
    }
    if (user == null) {
      _ordersAppError.value = AppError(
        title = "Sign-In Required",
        message = "Please sign in to load your orders.",
        category = com.example.data.firebase.ErrorCategory.AUTHENTICATION,
        actionLabel = "Try Again",
        canRetry = false
      )
      _ordersUiState.value = UiState.Error(_ordersAppError.value!!.message)
      return
    }
    firestoreListener?.remove()
    firestoreListener = null
    startFirestoreSync(
      context = context.applicationContext,
      uid = user.uid,
      asAdmin = AuthRepository.isOperatingInAdminMode(context.applicationContext, user)
    )
  }

  suspend fun refreshFromServer(context: Context): Result<Unit> {
    initIfNeeded(context)
    val user = try {
      FirebaseClient.getAuth().currentUser
    } catch (_: Exception) {
      null
    } ?: return Result.success(Unit)

    val appContext = context.applicationContext
    val asAdmin = AuthRepository.isOperatingInAdminMode(appContext, user)
    return try {
      val db = FirebaseClient.getFirestore(appContext)
      val query = if (asAdmin) {
        db.collection(FirestoreOrderRepository.COLLECTION_ORDERS)
      } else {
        db.collection(FirestoreOrderRepository.COLLECTION_ORDERS)
          .whereEqualTo("userId", user.uid)
      }
      val snapshot = query.get().awaitResult()
      val activeList = mutableListOf<ActiveOrder>()
      val pastList = mutableListOf<PastOrder>()
      val cancelledList = mutableListOf<ActiveOrder>()

      snapshot.documents.forEach { doc ->
        val firestoreOrder = doc.toObject(FirestoreOrder::class.java) ?: return@forEach
        val upperStatus = firestoreOrder.status.trim().uppercase(java.util.Locale.US)
        val upperPayment = firestoreOrder.paymentStatus.trim().uppercase(java.util.Locale.US)
        when {
          upperStatus == "COMPLETED" -> pastList.add(firestoreOrder.toPastOrder())
          upperStatus in listOf("CANCELLED", "REJECTED") || upperPayment == "REJECTED" ->
            cancelledList.add(firestoreOrder.toActiveOrder(MenuRepository::getImageResForCode))
          else -> activeList.add(firestoreOrder.toActiveOrder(MenuRepository::getImageResForCode))
        }
      }

      val sortedActive = activeList.sortedWith(
        compareByDescending<ActiveOrder> { it.createdAtMillis ?: 0L }
          .thenByDescending { it.orderNumber }
      )
      val sortedCancelled = cancelledList.sortedWith(
        compareByDescending<ActiveOrder> { it.createdAtMillis ?: 0L }
          .thenByDescending { it.orderNumber }
      )

      _ordersAppError.value = null
      _activeOrdersFlow.value = sortedActive
      _pastOrdersFlow.value = pastList.sortedByDescending { it.dateCompletedMillis }
      _cancelledOrdersFlow.value = sortedCancelled
      _ordersUiState.value = if (sortedActive.isEmpty()) UiState.Empty else UiState.Success(sortedActive)
      StorefrontConfigRepository.refreshFromServer(appContext)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, FirestoreOrderRepository.COLLECTION_ORDERS)
      Result.failure(e)
    }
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

  fun getCancelledOrders(context: Context): List<ActiveOrder> {
    return _cancelledOrdersFlow.value
  }

  suspend fun createAndSubmitOrder(
    context: Context,
    order: ActiveOrder
  ): Result<OrderSubmissionResult> {
    val timestampedOrder = if (order.createdAtMillis != null) {
      order
    } else {
      order.copy(createdAtMillis = System.currentTimeMillis())
    }
    val result = FirestoreOrderRepository(context).createOrder(timestampedOrder)
    if (result.isSuccess) {
      val submission = result.getOrThrow()
      val finalizedOrder = timestampedOrder.copy(
        orderId = submission.orderId,
        orderNumber = submission.orderNumber,
        refNumber = submission.orderNumber
      )
      val current = _activeOrdersFlow.value.toMutableList()
      current.removeAll {
        (finalizedOrder.orderId.isNotBlank() && it.orderId == finalizedOrder.orderId) ||
          it.orderNumber == finalizedOrder.orderNumber
      }
      current.add(0, finalizedOrder)
      _activeOrdersFlow.value = current
      _ordersUiState.value = UiState.Success(current)
    }
    return result
  }

  fun addActiveOrder(context: Context, order: ActiveOrder) {
    val timestampedOrder = if (order.createdAtMillis != null) {
      order
    } else {
      order.copy(createdAtMillis = System.currentTimeMillis())
    }
    val current = _activeOrdersFlow.value.toMutableList()
    current.removeAll {
      (timestampedOrder.orderId.isNotBlank() && it.orderId == timestampedOrder.orderId) ||
        (timestampedOrder.orderNumber.isNotBlank() && it.orderNumber == timestampedOrder.orderNumber)
    }
    current.add(0, timestampedOrder)
    _activeOrdersFlow.value = current
    _ordersUiState.value = UiState.Success(current)

    repoScope.launch {
      try {
        val result = FirestoreOrderRepository(context).createOrder(timestampedOrder)
        result.onSuccess { submission ->
          val list = _activeOrdersFlow.value.toMutableList()
          val idx = list.indexOfFirst {
            it === timestampedOrder ||
              (timestampedOrder.orderId.isNotBlank() && it.orderId == timestampedOrder.orderId)
          }
          if (idx >= 0) {
            list[idx] = list[idx].copy(
              orderId = submission.orderId,
              orderNumber = submission.orderNumber,
              refNumber = submission.orderNumber
            )
            _activeOrdersFlow.value = list
          }
        }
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
    val index = current.indexOfFirst { it.orderId == orderNumber || it.orderNumber == orderNumber }
    val resolvedDocId = if (index >= 0) {
      current[index].orderId.ifBlank { current[index].orderNumber }
    } else {
      orderNumber
    }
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
          orderNumber = resolvedDocId,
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
    repoScope.launch {
      updateOrderStatusWithResult(
        context = context,
        orderNumber = orderNumber,
        newStatus = newStatus,
        newPaymentStatus = newPaymentStatus,
        rejectionReason = rejectionReason
      )
    }
  }

  suspend fun updateOrderStatusWithResult(
    context: Context,
    orderNumber: String,
    newStatus: String,
    newPaymentStatus: String? = null,
    rejectionReason: String? = null
  ): Result<Unit> {
    val current = _activeOrdersFlow.value.toMutableList()
    val index = current.indexOfFirst { it.orderId == orderNumber || it.orderNumber == orderNumber }
    var resolvedReadyTs: Long? = null
    var matchedOrder: ActiveOrder? = null
    var resolvedDocId = orderNumber

    if (index >= 0) {
      val existing = current[index]
      resolvedDocId = existing.orderId.ifBlank { existing.orderNumber }
      val isNowReady = newStatus == "READY"
      resolvedReadyTs = if (isNowReady) System.currentTimeMillis() else existing.readyTimestamp
      val updated = existing.copy(
        status = newStatus,
        paymentStatus = newPaymentStatus ?: existing.paymentStatus,
        rejectionReason = rejectionReason ?: existing.rejectionReason,
        readyTimestamp = resolvedReadyTs
      )
      matchedOrder = updated
      if (newStatus == "COMPLETED") {
        completeOrder(context, updated)
        return Result.success(Unit)
      } else if (newStatus in listOf("CANCELLED", "REJECTED") || updated.paymentStatus == "REJECTED") {
        current.removeAt(index)
        _activeOrdersFlow.value = current
        val cancelledList = _cancelledOrdersFlow.value.toMutableList()
        cancelledList.removeAll { it.orderId == resolvedDocId || it.orderNumber == updated.orderNumber }
        cancelledList.add(0, updated)
        _cancelledOrdersFlow.value = cancelledList
      } else {
        current[index] = updated
        _activeOrdersFlow.value = current
      }
    }

    return try {
      val result = FirestoreOrderRepository(context).updateOrderStatus(
        orderNumber = resolvedDocId,
        newStatus = newStatus,
        newPaymentStatus = newPaymentStatus,
        rejectionReason = rejectionReason,
        readyTimestamp = resolvedReadyTs
      )
      if (result.isSuccess &&
        matchedOrder != null &&
        com.example.data.firebase.OrderQrEligibility.isEligibleForAdminVerification(
          newStatus,
          matchedOrder.paymentStatus
        )
      ) {
        val tokenResult = QrVerificationRepository(context).ensureOrderQrTokenAsAdmin(matchedOrder)
        if (tokenResult.isFailure) {
          Log.w(TAG, "QR token preparation warning: ${tokenResult.exceptionOrNull()?.javaClass?.simpleName}")
        }
      }
      result
    } catch (e: Exception) {
      Log.e(TAG, "Order status update failed: ${e.javaClass.simpleName}", e)
      Result.failure(e)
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
    val cleanNoHash = clean.removePrefix("#")
    val all = _activeOrdersFlow.value
    if (clean.isBlank()) return all
    return all.filter { order ->
      order.orderNumber.lowercase().contains(clean) ||
        (cleanNoHash.isNotBlank() && order.orderNumber.lowercase().removePrefix("#").contains(cleanNoHash)) ||
        order.orderId.lowercase().contains(clean) ||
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

  fun completeOrder(context: Context, order: ActiveOrder) {
    val resolvedDocId = order.orderId.ifBlank { order.orderNumber }
    val current = _activeOrdersFlow.value.toMutableList()
    current.removeAll { it.orderId == resolvedDocId || it.orderNumber == order.orderNumber }
    _activeOrdersFlow.value = current

    val paymentInfoStr = listOfNotNull(
      order.paymentProvider?.takeIf { it.isNotBlank() },
      order.senderName?.takeIf { it.isNotBlank() }
    ).joinToString(" • ")
    val pastOrder = PastOrder(
      id = resolvedDocId,
      orderNumber = order.orderNumber,
      status = if (order.isDineIn) "Seated / Completed" else "Delivered",
      isDelivered = true,
      timeText = order.orderedTime,
      priceTzs = "TZS ${com.example.util.FormatUtils.formatNumber(order.totalSpent)}",
      paymentInfo = paymentInfoStr,
      fulfillmentSummary = if (order.isDineIn) {
        order.partySize?.let { "Dine-in ($it guests)" } ?: "Dine-in Reservation"
      } else {
        "Delivery: ${order.deliveryAddress ?: "Current Location"}"
      },
      itemsSummary = order.items.joinToString(", ") { "${it.name} x${it.quantity}" },
      dateCompletedMillis = System.currentTimeMillis(),
      totalAmountTzs = order.totalSpent,
      items = order.items,
      customerName = order.senderName?.takeIf { it.isNotBlank() }
        ?: com.example.data.UserSessionManager.getCustomerName(context, "").takeIf { it != "Valued Customer" }
        ?: ""
    )
    val pastList = _pastOrdersFlow.value.toMutableList()
    pastList.removeAll { it.id == resolvedDocId || it.orderNumber == order.orderNumber }
    pastList.add(0, pastOrder)
    _pastOrdersFlow.value = pastList

    repoScope.launch {
      try {
        FirestoreOrderRepository(context).updateOrderStatus(
          orderNumber = resolvedDocId,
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

  fun getProfitMarginPercent(context: Context): Int {
    return UserSessionManager.getProfitMarginPercentPref(context)
  }

  fun setProfitMarginPercent(context: Context, marginPercent: Int) {
    val sanitized = marginPercent.coerceIn(1, 95)
    UserSessionManager.setProfitMarginPercentPref(context, sanitized)
    repoScope.launch {
      try {
        BusinessSettingsRepository(context).updateProfitMarginPercent(sanitized)
      } catch (e: Exception) {
        Log.d(TAG, "Firestore profit margin sync notice: ${e.message}")
      }
    }
  }

  suspend fun clearAllOrdersAsAdmin(
    context: Context,
    skipFirestoreForTest: Boolean = false
  ): Result<Int> {
    suppressAdminDeleteNotifications = true
    return try {
      val deletedCount = if (skipFirestoreForTest) {
        _activeOrdersFlow.value.size + _pastOrdersFlow.value.size + _cancelledOrdersFlow.value.size
      } else {
        FirestoreOrderRepository(context).clearAllOrdersAsAdmin().getOrThrow()
      }
      knownOrderStatuses.clear()
      _activeOrdersFlow.value = emptyList()
      _pastOrdersFlow.value = emptyList()
      _cancelledOrdersFlow.value = emptyList()
      _ordersAppError.value = null
      _ordersUiState.value = UiState.Empty
      Result.success(deletedCount)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Failed to clear orders in database: ${e.javaClass.simpleName}", e)
      Result.failure(e)
    } finally {
      suppressAdminDeleteNotifications = false
    }
  }

  fun canDeletePlacedOrder(
    order: ActiveOrder,
    nowMillis: Long = currentTimeMillisProvider()
  ): Boolean {
    val upperStatus = order.status.trim().uppercase(Locale.US)
    val upperPayment = order.paymentStatus.trim().uppercase(Locale.US)
    if (upperStatus in listOf("READY", "OUT_FOR_DELIVERY", "COMPLETED", "CANCELLED", "REJECTED") ||
      upperPayment == "REJECTED"
    ) {
      return false
    }

    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val scheduledDateStr = order.reservationDate?.trim().orEmpty()
    if (scheduledDateStr.isNotEmpty()) {
      val parsedTarget = runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(scheduledDateStr)
      }.getOrNull()
      if (parsedTarget != null) {
        val todayStart = (nowCal.clone() as Calendar).apply {
          set(Calendar.HOUR_OF_DAY, 0)
          set(Calendar.MINUTE, 0)
          set(Calendar.SECOND, 0)
          set(Calendar.MILLISECOND, 0)
        }
        val targetStart = Calendar.getInstance().apply {
          time = parsedTarget
          set(Calendar.HOUR_OF_DAY, 0)
          set(Calendar.MINUTE, 0)
          set(Calendar.SECOND, 0)
          set(Calendar.MILLISECOND, 0)
        }
        if (targetStart.after(todayStart)) {
          return true
        }
      }
    }

    return nowCal.get(Calendar.HOUR_OF_DAY) < DELETE_CUTOFF_HOUR_24
  }

  suspend fun deletePlacedOrder(
    context: Context,
    order: ActiveOrder,
    skipFirestoreForTest: Boolean = false,
    nowMillis: Long = currentTimeMillisProvider()
  ): Result<Unit> {
    if (!canDeletePlacedOrder(order, nowMillis)) {
      return Result.failure(
        IllegalStateException("Orders cannot be deleted within 1 hour of the 6:00 PM cooking time.")
      )
    }
    if (!skipFirestoreForTest && !NetworkConnectivityObserver.isNetworkAvailable(context)) {
      return Result.failure(
        IllegalStateException("Connect to the internet to delete this order.")
      )
    }

    val resolvedDocId = order.orderId.ifBlank { order.orderNumber }
    if (!skipFirestoreForTest) {
      val remoteResult = FirestoreOrderRepository(context).deleteOrder(resolvedDocId)
      if (remoteResult.isFailure) {
        return Result.failure(
          remoteResult.exceptionOrNull() ?: IllegalStateException("Unable to delete order.")
        )
      }
    }

    knownOrderStatuses.remove(order.orderNumber)
    val updated = _activeOrdersFlow.value.toMutableList().apply {
      removeAll {
        (resolvedDocId.isNotBlank() && it.orderId == resolvedDocId) ||
          it.orderNumber == order.orderNumber
      }
    }
    _activeOrdersFlow.value = updated
    _ordersUiState.value = if (updated.isEmpty()) UiState.Empty else UiState.Success(updated)
    return Result.success(Unit)
  }

  fun clearInMemoryOrdersForTest() {
    currentTimeMillisProvider = { System.currentTimeMillis() }
    authListener?.let { listener ->
      try {
        FirebaseClient.getAuth().removeAuthStateListener(listener)
      } catch (_: Exception) { }
    }
    authListener = null
    isInitialized = false
    stopFirestoreSync()
  }

  fun setInMemoryOrdersForTest(orders: List<ActiveOrder>) {
    _ordersAppError.value = null
    val active = mutableListOf<ActiveOrder>()
    val cancelled = mutableListOf<ActiveOrder>()
    orders.forEach { order ->
      val upperStatus = order.status.trim().uppercase(java.util.Locale.US)
      val upperPayment = order.paymentStatus.trim().uppercase(java.util.Locale.US)
      if (upperStatus in listOf("CANCELLED", "REJECTED") || upperPayment == "REJECTED") {
        cancelled.add(order)
      } else {
        active.add(order)
      }
    }
    _activeOrdersFlow.value = active
    _cancelledOrdersFlow.value = cancelled
    _ordersUiState.value = if (active.isEmpty()) UiState.Empty else UiState.Success(active)
  }

  fun setInMemoryPastOrdersForTest(orders: List<PastOrder>) {
    _pastOrdersFlow.value = orders.sortedByDescending { it.dateCompletedMillis }
  }

  fun setInMemoryCancelledOrdersForTest(orders: List<ActiveOrder>) {
    _cancelledOrdersFlow.value = orders.sortedByDescending { it.createdAtMillis ?: 0L }
  }
}
