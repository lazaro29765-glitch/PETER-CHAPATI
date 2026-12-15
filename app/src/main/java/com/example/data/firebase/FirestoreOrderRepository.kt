package com.example.data.firebase

import android.content.Context
import com.example.data.AuthRepository
import com.example.data.MenuRepository
import com.example.domain.InputValidator
import com.example.domain.PricingCalculator
import com.example.model.ActiveOrder
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Cloud Firestore repository for customer and kitchen orders (orders collection).
 */
class FirestoreOrderRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth
) {
  constructor(context: Context) : this(FirebaseClient.getFirestore(context), FirebaseClient.getAuth())

  companion object {
    const val COLLECTION_ORDERS = "orders"
    const val COLLECTION_COUNTERS = "counters"
    const val DOC_ORDER_COUNTER = "orders"
    private val VALID_DOC_ID_REGEX = Regex("^[a-zA-Z0-9_.-]+$")

    fun formatSequentialOrderNumber(sequence: Long): String {
      val safeSeq = sequence.coerceAtLeast(1L)
      return "#" + safeSeq.toString().padStart(4, '0')
    }
  }

  fun observeUserOrders(userId: String): Flow<List<ActiveOrder>> = callbackFlow {
    val query = db.collection(COLLECTION_ORDERS)
      .whereEqualTo("userId", userId)

    val registration = query.addSnapshotListener { snapshot, error ->
      if (error != null) {
        handleFirestoreError(error, OperationType.LIST, COLLECTION_ORDERS)
        close(error)
        return@addSnapshotListener
      }

      val orders = snapshot?.documents?.mapNotNull { doc ->
        doc.toObject(FirestoreOrder::class.java)
          ?.toActiveOrder(MenuRepository::getImageResForCode)
      }.orEmpty()

      trySend(orders)
    }

    awaitClose { registration.remove() }
  }

  /**
   * Observes all orders across all customers (active and completed).
   * Enforced by Firestore security rules to succeed only for authenticated Admin callers.
   */
  fun observeAllOrders(): Flow<List<FirestoreOrder>> {
    return db.collection(COLLECTION_ORDERS)
      .snapshots()
      .map { snapshot ->
        snapshot.documents.mapNotNull { doc ->
          doc.toObject(FirestoreOrder::class.java)
        }
      }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null) {
          handleFirestoreError(toLog, OperationType.LIST, COLLECTION_ORDERS)
        }
        throw error
      }
  }

  suspend fun createOrder(order: ActiveOrder): Result<OrderSubmissionResult> {
    val uid = auth.currentUser?.uid
      ?: return Result.failure(IllegalStateException("Authentication required to save order in Cloud Firestore."))

    if (!PricingCalculator.hasConsistentTotals(order)) {
      return Result.failure(IllegalArgumentException("Order totals do not match line items and fees."))
    }

    val candidateId = order.orderId.trim()
    val orderRef = if (InputValidator.isValidDocumentId(candidateId)) {
      db.collection(COLLECTION_ORDERS).document(candidateId)
    } else {
      db.collection(COLLECTION_ORDERS).document()
    }
    val docId = orderRef.id
    val counterRef = db.collection(COLLECTION_COUNTERS).document(DOC_ORDER_COUNTER)

    return try {
      val sequentialRef = db.runTransaction { transaction ->
        val counterSnap = transaction.get(counterRef)
        val currentNumber = counterSnap.getLong("currentNumber") ?: 0L
        val nextNumber = currentNumber + 1L
        val formattedNumber = formatSequentialOrderNumber(nextNumber)

        val payload = buildMap<String, Any> {
          put("orderId", docId)
          put("orderNumber", formattedNumber)
          put("refNumber", formattedNumber)
          put("orderedTime", order.orderedTime)
          put("status", order.status)
          put("userId", uid)
          put("items", order.items.map { FirestoreOrderItem.fromCartItem(it).toMap() })
          put("itemsSubtotal", order.itemsSubtotal)
          put("deliveryFee", order.deliveryFee)
          put("serviceFee", order.serviceFee)
          put("totalSpent", order.totalSpent)
          put("fulfillmentType", order.fulfillmentType)
          put("paymentStatus", order.paymentStatus)
          put("estimatedPrepMinutes", order.estimatedPrepMinutes)
          put("createdAt", FieldValue.serverTimestamp())
          put("updatedAt", FieldValue.serverTimestamp())

          order.deliveryAddress?.takeIf { it.isNotBlank() }?.let { put("deliveryAddress", it) }
          order.deliveryDirections?.takeIf { it.isNotBlank() }?.let { put("deliveryDirections", it) }
          order.reservationDate?.takeIf { it.isNotBlank() }?.let { put("reservationDate", it) }
          order.reservationTime?.takeIf { it.isNotBlank() }?.let { put("reservationTime", it) }
          order.partySize?.takeIf { it > 0 }?.let { put("partySize", it) }
          order.specialInstructions?.takeIf { it.isNotBlank() }?.let { put("specialInstructions", it) }
          order.paymentProvider?.takeIf { it.isNotBlank() }?.let { put("paymentProvider", it) }
          order.senderName?.takeIf { it.isNotBlank() }?.let { put("senderName", it) }
          order.senderPhone?.takeIf { it.isNotBlank() }?.let { put("senderPhone", it) }
          order.rejectionReason?.takeIf { it.isNotBlank() }?.let { put("rejectionReason", it) }
          order.readyTimestamp?.takeIf { it > 0L }?.let { put("readyTimestamp", it) }
        }

        transaction.set(
          counterRef,
          mapOf(
            "currentNumber" to nextNumber,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
        transaction.set(orderRef, payload)
        formattedNumber
      }.awaitResult()

      Result.success(OrderSubmissionResult(orderId = docId, orderNumber = sequentialRef))
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "$COLLECTION_ORDERS/$docId")
      Result.failure(e)
    }
  }

  private suspend fun resolveOrderDocId(orderIdentifier: String): String {
    val trimmed = orderIdentifier.trim()
    if (!trimmed.startsWith("#") && VALID_DOC_ID_REGEX.matches(trimmed)) {
      return trimmed
    }
    val currentUser = auth.currentUser
      ?: throw IllegalStateException("Authentication required to locate order $trimmed.")
    val uid = currentUser.uid
    val isAdminCaller = AuthRepository.isAuthorizedAdmin(currentUser)
    val snap = if (isAdminCaller) {
      db.collection(COLLECTION_ORDERS)
        .whereEqualTo("orderNumber", trimmed)
        .limit(1)
        .get()
        .awaitResult()
    } else {
      db.collection(COLLECTION_ORDERS)
        .whereEqualTo("userId", uid)
        .whereEqualTo("orderNumber", trimmed)
        .limit(1)
        .get()
        .awaitResult()
    }
    return snap.documents.firstOrNull()?.id ?: trimmed
  }

  suspend fun submitOrderPayment(
    orderNumber: String,
    provider: String,
    senderPhone: String,
    senderName: String
  ): Result<Unit> {
    if (auth.currentUser == null) {
      return Result.failure(IllegalStateException("Authentication required to update order payment."))
    }

    val cleanProvider = InputValidator.sanitizeSingleLine(provider, 80)
    val cleanPhone = InputValidator.sanitizePhone(senderPhone, 40)
    val cleanName = InputValidator.sanitizeSingleLine(senderName, 120)
    val updates = mapOf<String, Any>(
      "paymentProvider" to cleanProvider,
      "senderPhone" to cleanPhone,
      "senderName" to cleanName,
      "status" to "PAYMENT_SUBMITTED",
      "paymentStatus" to "PENDING_VERIFICATION",
      "updatedAt" to FieldValue.serverTimestamp()
    )

    return try {
      val docId = resolveOrderDocId(orderNumber)
      db.collection(COLLECTION_ORDERS).document(docId)
        .update(updates)
        .awaitResult()
      Result.success(Unit)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ORDERS/$orderNumber")
      Result.failure(e)
    }
  }

  suspend fun updateOrderStatus(
    orderNumber: String,
    newStatus: String,
    newPaymentStatus: String? = null,
    rejectionReason: String? = null,
    readyTimestamp: Long? = null
  ): Result<Unit> {
    if (auth.currentUser == null) {
      return Result.failure(IllegalStateException("Authentication required to update order status."))
    }

    val updates = buildMap<String, Any> {
      put("status", newStatus)
      put("updatedAt", FieldValue.serverTimestamp())
      newPaymentStatus?.let { put("paymentStatus", it) }
      rejectionReason?.let { put("rejectionReason", it) }
      readyTimestamp?.let { put("readyTimestamp", it) }
      if (newStatus == "COMPLETED") {
        put("dateCompletedMillis", System.currentTimeMillis())
      }
    }

    return try {
      val docId = resolveOrderDocId(orderNumber)
      db.collection(COLLECTION_ORDERS).document(docId)
        .update(updates)
        .awaitResult()
      Result.success(Unit)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ORDERS/$orderNumber")
      Result.failure(e)
    }
  }

  suspend fun deleteOrder(orderIdentifier: String): Result<Unit> {
    if (auth.currentUser == null) {
      return Result.failure(IllegalStateException("Authentication required to delete order."))
    }
    return try {
      val docId = resolveOrderDocId(orderIdentifier)
      db.collection(COLLECTION_ORDERS)
        .document(docId)
        .delete()
        .awaitResult()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "$COLLECTION_ORDERS/$orderIdentifier")
      Result.failure(e)
    }
  }

  /**
   * Deletes every existing order document (and associated QR/verification records) from Firestore
   * in safe transaction batches. Preserves counters/orders so sequential numbering never resets
   * or reuses previously assigned order numbers.
   */
  suspend fun clearAllOrdersAsAdmin(): Result<Int> {
    if (auth.currentUser == null) {
      return Result.failure(IllegalStateException("Admin authentication required to clear orders."))
    }
    return try {
      val deletedOrders = deleteCollectionInBatches(COLLECTION_ORDERS)
      try {
        deleteCollectionInBatches(QrVerificationRepository.COLLECTION_QR_TOKENS)
      } catch (_: Exception) {
        // Best-effort cleanup of auxiliary QR token records
      }
      try {
        deleteCollectionInBatches(QrVerificationRepository.COLLECTION_VERIFICATIONS)
      } catch (_: Exception) {
        // Best-effort cleanup of auxiliary verification records
      }
      Result.success(deletedOrders)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, COLLECTION_ORDERS)
      Result.failure(e)
    }
  }

  private suspend fun deleteCollectionInBatches(collectionName: String): Int {
    var totalDeleted = 0
    while (true) {
      val snapshot = db.collection(collectionName)
        .limit(400)
        .get()
        .awaitResult()
      if (snapshot.isEmpty) break

      val batch = db.batch()
      snapshot.documents.forEach { doc ->
        batch.delete(doc.reference)
      }
      batch.commit().awaitResult()
      totalDeleted += snapshot.size()
    }
    return totalDeleted
  }
}
