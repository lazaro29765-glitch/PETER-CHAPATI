package com.example.data.firebase

import android.content.Context
import com.example.data.MenuRepository
import com.example.model.ActiveOrder
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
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

    val docId = order.orderNumber.ifBlank { order.orderId }.ifBlank {
      "ORD-PC-${System.currentTimeMillis()}"
    }

    val payload = buildMap<String, Any> {
      put("orderId", docId)
      put("orderNumber", order.orderNumber.ifBlank { docId })
      put("refNumber", order.refNumber.ifBlank { docId })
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

    return try {
      db.collection(COLLECTION_ORDERS).document(docId)
        .set(payload)
        .awaitResult()
      Result.success(OrderSubmissionResult(orderId = docId, orderNumber = docId))
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "$COLLECTION_ORDERS/$docId")
      Result.failure(e)
    }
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

    val updates = mapOf<String, Any>(
      "paymentProvider" to provider,
      "senderPhone" to senderPhone,
      "senderName" to senderName,
      "status" to "PAYMENT_SUBMITTED",
      "paymentStatus" to "PENDING_VERIFICATION",
      "updatedAt" to FieldValue.serverTimestamp()
    )

    return try {
      db.collection(COLLECTION_ORDERS).document(orderNumber)
        .set(updates, SetOptions.merge())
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
      db.collection(COLLECTION_ORDERS).document(orderNumber)
        .update(updates)
        .awaitResult()
      Result.success(Unit)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ORDERS/$orderNumber")
      Result.failure(e)
    }
  }
}
