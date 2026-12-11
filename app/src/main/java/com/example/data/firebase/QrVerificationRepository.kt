package com.example.data.firebase

import android.content.Context
import com.example.data.AuthRepository
import com.example.model.ActiveOrder
import com.example.util.QrCodeGenerator
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@IgnoreExtraProperties
data class OrderQrTokenDoc(
  @DocumentId val id: String = "",
  val token: String = "",
  val orderId: String = "",
  val orderNumber: String = "",
  val userId: String = "",
  val status: String = "ACTIVE",
  val expiresAtMillis: Long = 0L,
  val createdByAdminUid: String = "",
  val scanCount: Int = 0,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class OrderVerificationDoc(
  @DocumentId val id: String = "",
  val orderId: String = "",
  val orderNumber: String = "",
  val tokenId: String = "",
  val verifiedByAdminUid: String = "",
  val verificationResult: String = "VERIFIED",
  val paymentStatusAtVerification: String = "",
  val orderStatusAtVerification: String = "",
  val scanCount: Int = 1,
  @ServerTimestamp val verifiedAt: Timestamp? = null,
  @ServerTimestamp val lastVerifiedAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class OrderPaymentDisplayStatus(val label: String) {
  PAID_VERIFIED("Verified (Paid)"),
  PENDING_VERIFICATION("Pending Verification"),
  REJECTED("Rejected / Failed"),
  REFUNDED("Refunded");

  companion object {
    fun fromRaw(raw: String?): OrderPaymentDisplayStatus {
      return when (raw?.trim()?.uppercase(Locale.US)) {
        "VERIFIED", "PAID" -> PAID_VERIFIED
        "REJECTED", "FAILED" -> REJECTED
        "REFUNDED" -> REFUNDED
        else -> PENDING_VERIFICATION
      }
    }
  }
}

data class VerifiedOrderResult(
  val orderId: String,
  val orderNumber: String,
  val customerFullName: String = "",
  val amountTzs: Int = 0,
  val dateOrderedFormatted: String = "",
  val usedAtFormatted: String = "",
  val paymentStatus: OrderPaymentDisplayStatus = OrderPaymentDisplayStatus.PAID_VERIFIED,
  val rawPaymentStatus: String = "VERIFIED",
  val fulfillmentType: String = "DELIVERY",
  val isRepeatedScan: Boolean = false,
  val scanCount: Int = 1
)

sealed interface QrVerificationOutcome {
  data class Verified(val result: VerifiedOrderResult) : QrVerificationOutcome
  data class Failed(val error: AppError) : QrVerificationOutcome
}

object OrderQrEligibility {
  private val APPROVED_STATUSES = setOf(
    "PAYMENT_VERIFIED",
    "ACCEPTED",
    "PREPARING",
    "READY",
    "OUT_FOR_DELIVERY",
    "COMPLETED"
  )

  private val READY_STAGE_STATUSES = setOf(
    "READY",
    "OUT_FOR_DELIVERY"
  )

  private val TERMINAL_DENIED_STATUSES = setOf("REJECTED", "CANCELLED")

  fun isEligibleForCustomerQr(order: ActiveOrder): Boolean {
    val upperStatus = order.status.trim().uppercase(Locale.US)
    val upperPayment = order.paymentStatus.trim().uppercase(Locale.US)
    if (upperStatus in TERMINAL_DENIED_STATUSES || upperPayment == "REJECTED") {
      return false
    }
    return upperStatus in READY_STAGE_STATUSES
  }

  fun isEligibleForAdminVerification(
    orderStatus: String,
    paymentStatus: String = ""
  ): Boolean {
    val upperStatus = orderStatus.trim().uppercase(Locale.US)
    val upperPayment = paymentStatus.trim().uppercase(Locale.US)
    if (upperStatus in TERMINAL_DENIED_STATUSES) {
      return false
    }
    return upperPayment == "VERIFIED" || upperStatus in APPROVED_STATUSES
  }

  fun formatOrderStatusLabel(status: String): String {
    return when (status.uppercase(Locale.US)) {
      "PENDING_PAYMENT" -> "Awaiting Payment"
      "PAYMENT_SUBMITTED" -> "Payment Submitted"
      "PAYMENT_VERIFIED" -> "Payment Verified"
      "ACCEPTED" -> "Cooking"
      "PREPARING" -> "Cooking"
      "READY" -> "Ready"
      "OUT_FOR_DELIVERY" -> "Out for Delivery"
      "COMPLETED" -> "Completed"
      "REJECTED" -> "Rejected"
      "CANCELLED" -> "Cancelled"
      else -> "In Progress"
    }
  }
}

class QrVerificationRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
  private val appContext: Context? = null
) {
  constructor(context: Context) : this(
    db = FirebaseClient.getFirestore(context),
    auth = FirebaseClient.getAuth(),
    appContext = context.applicationContext
  )

  companion object {
    const val COLLECTION_QR_TOKENS = "order_qr_tokens"
    const val COLLECTION_VERIFICATIONS = "order_verifications"
    private const val TOKEN_LIFETIME_MS = 30L * 24L * 60L * 60L * 1000L
    private val OPAQUE_TOKEN_REGEX = Regex("^[A-Za-z0-9_-]{32,128}$")

    fun isValidTokenFormat(raw: String?): Boolean {
      val trimmed = raw?.trim().orEmpty()
      return OPAQUE_TOKEN_REGEX.matches(trimmed)
    }

    fun formatDateOrdered(createdAt: Timestamp?, fallbackTimeText: String): String {
      val date: Date? = createdAt?.toDate()
      return if (date != null) {
        SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.US).format(date)
      } else {
        fallbackTimeText.ifBlank { "Recently ordered" }
      }
    }
  }

  /**
   * Mints or returns an existing active opaque QR token for an eligible approved/payment-verified order.
   * Strict backend rules require the caller to be a verified allowlisted administrator.
   */
  suspend fun ensureOrderQrTokenAsAdmin(
    order: ActiveOrder,
    nowMillis: Long = System.currentTimeMillis()
  ): Result<OrderQrTokenDoc> {
    val currentUser = auth.currentUser
    val authorized = if (appContext != null) {
      AuthRepository.isAuthorizedAdmin(appContext, currentUser)
    } else {
      AuthRepository.isAuthorizedAdmin(currentUser)
    }
    if (!authorized || currentUser == null) {
      return Result.failure(
        IllegalStateException("Admin authorization required to issue order QR tokens.")
      )
    }
    if (!OrderQrEligibility.isEligibleForAdminVerification(order.status, order.paymentStatus)) {
      return Result.failure(
        IllegalStateException("Order payment must be verified before issuing an order QR token.")
      )
    }

    val resolvedOrderId = order.orderId.ifBlank { order.orderNumber }
    if (resolvedOrderId.isBlank() || order.userId.isBlank()) {
      return Result.failure(IllegalArgumentException("Order owner or identifier is missing."))
    }

    return try {
      val existingSnapshot = db.collection(COLLECTION_QR_TOKENS)
        .whereEqualTo("orderId", resolvedOrderId)
        .whereEqualTo("status", "ACTIVE")
        .get()
        .awaitResult()

      val validExisting = existingSnapshot.documents
        .mapNotNull { it.toObject(OrderQrTokenDoc::class.java) }
        .firstOrNull { it.expiresAtMillis > nowMillis }

      if (validExisting != null) {
        return Result.success(validExisting)
      }

      val opaqueToken = QrCodeGenerator.generateOpaqueToken()
      val expiresAt = nowMillis + TOKEN_LIFETIME_MS
      val payload = mapOf(
        "token" to opaqueToken,
        "orderId" to resolvedOrderId,
        "orderNumber" to order.orderNumber.ifBlank { resolvedOrderId },
        "userId" to order.userId,
        "status" to "ACTIVE",
        "expiresAtMillis" to expiresAt,
        "createdByAdminUid" to currentUser.uid,
        "scanCount" to 0,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
      )

      db.collection(COLLECTION_QR_TOKENS)
        .document(opaqueToken)
        .set(payload)
        .awaitResult()

      Result.success(
        OrderQrTokenDoc(
          id = opaqueToken,
          token = opaqueToken,
          orderId = resolvedOrderId,
          orderNumber = order.orderNumber.ifBlank { resolvedOrderId },
          userId = order.userId,
          status = "ACTIVE",
          expiresAtMillis = expiresAt,
          createdByAdminUid = currentUser.uid,
          scanCount = 0
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, COLLECTION_QR_TOKENS)
      Result.failure(e)
    }
  }

  /**
   * Customer read-only observation of an active QR token for their own cooking order.
   * Customers can never write or fabricate tokens.
   */
  fun observeCustomerOrderQrToken(orderId: String): Flow<Result<OrderQrTokenDoc?>> = callbackFlow {
    val currentUid = auth.currentUser?.uid
    if (currentUid.isNullOrBlank()) {
      trySend(Result.failure(IllegalStateException("Please sign in to view your order QR code.")))
      close()
      return@callbackFlow
    }
    if (orderId.isBlank()) {
      trySend(Result.failure(IllegalArgumentException("Order identifier missing.")))
      close()
      return@callbackFlow
    }

    val query = db.collection(COLLECTION_QR_TOKENS)
      .whereEqualTo("userId", currentUid)
      .whereEqualTo("orderId", orderId)
      .whereEqualTo("status", "ACTIVE")

    val registration = query.addSnapshotListener { snapshot, error ->
      if (error != null) {
        handleFirestoreError(error, OperationType.LIST, COLLECTION_QR_TOKENS)
        trySend(Result.failure(error))
        return@addSnapshotListener
      }

      val now = System.currentTimeMillis()
      val activeToken = snapshot?.documents
        ?.mapNotNull { it.toObject(OrderQrTokenDoc::class.java) }
        ?.firstOrNull { it.status == "ACTIVE" && it.expiresAtMillis > now }

      trySend(Result.success(activeToken))
    }

    awaitClose { registration.remove() }
  }

  /**
   * Authoritative administrator QR verification:
   * - Requires verified allowlisted Admin session (client + Firestore rules enforced)
   * - Rejects malformed, unknown, revoked, or expired tokens
   * - Fetches authoritative order document from Firestore
   * - Rejects orders not in accepted/cooking (PREPARING) status
   * - Logs verification idempotently in order_verifications/{orderId} without duplicates
   * - Never alters orders/{orderId} status or paymentStatus
   */
  suspend fun verifyOrderQrTokenAsAdmin(
    rawScannedValue: String,
    nowMillis: Long = System.currentTimeMillis()
  ): QrVerificationOutcome {
    val currentUser = auth.currentUser
    val authorized = if (appContext != null) {
      AuthRepository.isAuthorizedAdmin(appContext, currentUser)
    } else {
      AuthRepository.isAuthorizedAdmin(currentUser)
    }
    if (!authorized || currentUser == null) {
      return QrVerificationOutcome.Failed(
        AppError(
          title = "Access Denied",
          message = "Only authorized Peter Chapati admins can verify customer order QR codes.",
          category = ErrorCategory.PERMISSION,
          actionLabel = "Go Back",
          canRetry = false
        )
      )
    }

    val cleanToken = rawScannedValue.trim()
    if (!isValidTokenFormat(cleanToken)) {
      return QrVerificationOutcome.Failed(
        AppError(
          title = "Invalid QR Code",
          message = "This QR code is not a valid Peter Chapati order verification code.",
          category = ErrorCategory.QR_VERIFICATION,
          actionLabel = "Scan Again",
          canRetry = true
        )
      )
    }

    return try {
      val tokenSnapshot = db.collection(COLLECTION_QR_TOKENS)
        .document(cleanToken)
        .get()
        .awaitResult()

      if (!tokenSnapshot.exists()) {
        return QrVerificationOutcome.Failed(
          AppError(
            title = "Unrecognized QR Code",
            message = "This QR code could not be matched to an active order. Please ask the customer to reopen their order QR.",
            category = ErrorCategory.QR_VERIFICATION,
            actionLabel = "Scan Again",
            canRetry = true
          )
        )
      }

      val tokenDoc = tokenSnapshot.toObject(OrderQrTokenDoc::class.java)
      if (tokenDoc == null || tokenDoc.orderId.isBlank()) {
        return QrVerificationOutcome.Failed(
          AppError(
            title = "Invalid QR Code",
            message = "This verification code is incomplete. Please ask the customer to refresh their order.",
            category = ErrorCategory.QR_VERIFICATION,
            actionLabel = "Scan Again",
            canRetry = true
          )
        )
      }

      if (!tokenDoc.status.equals("ACTIVE", ignoreCase = true) || tokenDoc.expiresAtMillis <= nowMillis) {
        return QrVerificationOutcome.Failed(
          AppError(
            title = "QR Code Expired",
            message = "This order QR code is expired or no longer active.",
            category = ErrorCategory.QR_VERIFICATION,
            actionLabel = "Scan Again",
            canRetry = true
          )
        )
      }

      val orderRef = db.collection(FirestoreOrderRepository.COLLECTION_ORDERS).document(tokenDoc.orderId)
      val orderSnap = orderRef.get().awaitResult()
      val authoritativeOrder = if (orderSnap.exists()) {
        orderSnap.toObject(FirestoreOrder::class.java)
      } else {
        null
      }

      if (authoritativeOrder == null) {
        return QrVerificationOutcome.Failed(
          AppError(
            title = "Order Not Found",
            message = "We could not find the order linked to this QR code.",
            category = ErrorCategory.NOT_FOUND,
            actionLabel = "Scan Again",
            canRetry = true
          )
        )
      }

      if (!OrderQrEligibility.isEligibleForAdminVerification(authoritativeOrder.status, authoritativeOrder.paymentStatus)) {
        val statusMsg = when (authoritativeOrder.status.uppercase(Locale.US)) {
          "REJECTED", "CANCELLED" ->
            "This order was ${OrderQrEligibility.formatOrderStatusLabel(authoritativeOrder.status).lowercase(Locale.US)} and cannot be verified."
          "PENDING_PAYMENT", "PAYMENT_SUBMITTED" ->
            "Order ${authoritativeOrder.orderNumber} payment has not been verified yet."
          else ->
            "Order ${authoritativeOrder.orderNumber} is currently ${OrderQrEligibility.formatOrderStatusLabel(authoritativeOrder.status)} and cannot be verified."
        }
        return QrVerificationOutcome.Failed(
          AppError(
            title = "Order Not Eligible",
            message = statusMsg,
            category = ErrorCategory.QR_VERIFICATION,
            actionLabel = "Scan Again",
            canRetry = true
          )
        )
      }

      val resolvedOrderId = authoritativeOrder.orderId.ifBlank { authoritativeOrder.id.ifBlank { tokenDoc.orderId } }
      val resolvedOrderNumber = authoritativeOrder.orderNumber.ifBlank { resolvedOrderId }
      val resolvedCustomerFullName = try {
        if (authoritativeOrder.userId.isNotBlank()) {
          db.collection(FirestoreUserRepository.COLLECTION_USERS)
            .document(authoritativeOrder.userId)
            .get()
            .awaitResult()
            .toObject(FirestoreUserProfile::class.java)
            ?.fullName
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        } else {
          null
        }
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        null
      }
        ?: authoritativeOrder.senderName?.trim()?.takeIf { it.isNotBlank() }
        ?: "Customer"

      val verificationRef = db.collection(COLLECTION_VERIFICATIONS).document(resolvedOrderId)
      val existingVerificationSnap = verificationRef.get().awaitResult()

      val newScanCount: Int
      val isRepeatedScan: Boolean
      val resolvedUsedAtFormatted: String
      if (existingVerificationSnap.exists()) {
        val existingDoc = existingVerificationSnap.toObject(OrderVerificationDoc::class.java)
        newScanCount = (existingDoc?.scanCount ?: 1) + 1
        isRepeatedScan = true
        val priorUsedTimestamp = existingDoc?.verifiedAt
          ?: existingDoc?.lastVerifiedAt
          ?: existingDoc?.createdAt
        resolvedUsedAtFormatted = formatDateOrdered(priorUsedTimestamp, "Previously scanned")
        verificationRef.update(
          mapOf(
            "tokenId" to cleanToken,
            "verifiedByAdminUid" to currentUser.uid,
            "paymentStatusAtVerification" to authoritativeOrder.paymentStatus,
            "orderStatusAtVerification" to authoritativeOrder.status,
            "scanCount" to newScanCount,
            "lastVerifiedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitResult()
      } else {
        newScanCount = 1
        isRepeatedScan = false
        resolvedUsedAtFormatted = ""
        verificationRef.set(
          mapOf(
            "orderId" to resolvedOrderId,
            "orderNumber" to resolvedOrderNumber,
            "tokenId" to cleanToken,
            "verifiedByAdminUid" to currentUser.uid,
            "verificationResult" to "VERIFIED",
            "paymentStatusAtVerification" to authoritativeOrder.paymentStatus,
            "orderStatusAtVerification" to authoritativeOrder.status,
            "scanCount" to 1,
            "verifiedAt" to FieldValue.serverTimestamp(),
            "lastVerifiedAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitResult()
      }

      try {
        db.collection(COLLECTION_QR_TOKENS)
          .document(cleanToken)
          .update(
            mapOf(
              "scanCount" to newScanCount,
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
          .awaitResult()
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Non-fatal: authoritative scanCount is already persisted on order_verifications/{orderId}
      }

      val displayPayment = OrderPaymentDisplayStatus.fromRaw(authoritativeOrder.paymentStatus)
      QrVerificationOutcome.Verified(
        VerifiedOrderResult(
          orderId = resolvedOrderId,
          orderNumber = resolvedOrderNumber,
          customerFullName = resolvedCustomerFullName,
          amountTzs = authoritativeOrder.totalSpent,
          dateOrderedFormatted = formatDateOrdered(authoritativeOrder.createdAt, authoritativeOrder.orderedTime),
          usedAtFormatted = resolvedUsedAtFormatted,
          paymentStatus = displayPayment,
          rawPaymentStatus = authoritativeOrder.paymentStatus,
          fulfillmentType = authoritativeOrder.fulfillmentType,
          isRepeatedScan = isRepeatedScan,
          scanCount = newScanCount
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, COLLECTION_QR_TOKENS)
      QrVerificationOutcome.Failed(AppErrorMapper.fromThrowable(e, ErrorContext.QR_SCANNER))
    }
  }
}
