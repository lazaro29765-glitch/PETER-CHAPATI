package com.example.domain

import com.example.model.ActiveOrder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Pure business rules governing order lifecycle, cancellation/deletion windows,
 * expiration timers, and state transitions.
 */
object OrderPolicy {
  const val COOKING_TIME_HOUR_24 = 18
  const val DELETE_CUTOFF_HOUR_24 = 17
  const val READY_AUTO_COMPLETE_MS = 5 * 60 * 1000L

  private val isoDateParser = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat =
      SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
  }

  val ACTIVE_WAIT_STATUSES = setOf(
    "PENDING_PAYMENT",
    "PAYMENT_SUBMITTED",
    "PAYMENT_VERIFIED",
    "ACCEPTED",
    "PREPARING",
    "READY",
    "OUT_FOR_DELIVERY"
  )

  val ACCEPTED_OR_PREPARING_STATUSES = setOf(
    "ACCEPTED",
    "PREPARING",
    "PAYMENT_VERIFIED"
  )

  val READY_STATUSES = setOf("READY", "OUT_FOR_DELIVERY")

  val TERMINAL_CANCELLED_STATUSES = setOf("CANCELLED", "REJECTED")

  val PRE_COOKING_DELETABLE_STATUSES = setOf("PENDING_PAYMENT", "PAYMENT_SUBMITTED")

  val ALLOWED_CUSTOMER_CREATE_STATUSES = setOf("PENDING_PAYMENT", "PAYMENT_SUBMITTED")

  val ALLOWED_CUSTOMER_CREATE_PAYMENT_STATUSES = setOf("PENDING", "PENDING_VERIFICATION")

  val LOCKED_FOR_DELETION_PAYMENT_STATUSES = setOf("PROCESSING", "PAID")

  fun isTerminalCancelledOrRejected(status: String, paymentStatus: String): Boolean {
    val upperStatus = status.trim().uppercase(Locale.US)
    val upperPayment = paymentStatus.trim().uppercase(Locale.US)
    return upperStatus in TERMINAL_CANCELLED_STATUSES || upperPayment == "REJECTED"
  }

  fun isReadyOrderExpired(order: ActiveOrder, nowMillis: Long): Boolean {
    val upperStatus = order.status.trim().uppercase(Locale.US)
    val readyTs = order.readyTimestamp ?: return false
    return upperStatus in READY_STATUSES && (nowMillis - readyTs) >= READY_AUTO_COMPLETE_MS
  }

  /**
   * Orders can be deleted up until 1 hour before the 6:00 PM cooking time (i.e. before 17:00),
   * or any time if the reservation is scheduled for a future calendar date, provided the order
   * is not already READY, OUT_FOR_DELIVERY, COMPLETED, CANCELLED, REJECTED, or in a
   * PROCESSING/PAID payment state.
   */
  fun canDeletePlacedOrder(order: ActiveOrder, nowMillis: Long): Boolean {
    val upperStatus = order.status.trim().uppercase(Locale.US)
    val upperPayment = order.paymentStatus.trim().uppercase(Locale.US)
    if (upperStatus in setOf("READY", "OUT_FOR_DELIVERY", "COMPLETED", "CANCELLED", "REJECTED") ||
      upperPayment == "REJECTED" ||
      upperPayment in LOCKED_FOR_DELETION_PAYMENT_STATUSES
    ) {
      return false
    }

    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val scheduledDateStr = order.reservationDate?.trim().orEmpty()
    if (scheduledDateStr.isNotEmpty()) {
      val parser = isoDateParser.get() ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        isLenient = false
      }
      val parsedTarget = runCatching { parser.parse(scheduledDateStr) }.getOrNull()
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

  fun isAllowedCustomerCreationState(status: String, paymentStatus: String): Boolean {
    val upperStatus = status.trim().uppercase(Locale.US)
    val upperPayment = paymentStatus.trim().uppercase(Locale.US)
    return upperStatus in ALLOWED_CUSTOMER_CREATE_STATUSES &&
      upperPayment in ALLOWED_CUSTOMER_CREATE_PAYMENT_STATUSES
  }
}
