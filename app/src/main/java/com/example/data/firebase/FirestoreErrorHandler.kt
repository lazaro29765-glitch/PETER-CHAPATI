package com.example.data.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ExecutionException

enum class OperationType {
  CREATE, UPDATE, DELETE, LIST, GET, WRITE
}

enum class ErrorCategory {
  NETWORK,
  AUTHENTICATION,
  PERMISSION,
  NOT_FOUND,
  QR_VERIFICATION,
  CAMERA,
  VALIDATION,
  SERVER
}

enum class ErrorContext {
  GENERAL,
  MENU,
  ORDERS,
  CHECKOUT,
  AUTH,
  ADMIN_CUSTOMERS,
  ADMIN_ORDERS,
  ADMIN_SETTINGS,
  QR_DISPLAY,
  QR_SCANNER
}

data class AppError(
  val title: String,
  val message: String,
  val category: ErrorCategory,
  val actionLabel: String = "Try Again",
  val canRetry: Boolean = true
)

private val TECHNICAL_LEAK_MARKERS = listOf(
  "firebase",
  "firestore",
  "exception",
  "permission_denied",
  "unavailable",
  "deadline_exceeded",
  "unauthenticated",
  "status{",
  "grpc",
  "com.google.",
  "com.example.",
  "java.",
  "kotlin.",
  "android.",
  "http://",
  "https://",
  ".kt:",
  "stacktrace",
  "at com.",
  "at java.",
  "error_",
  "cloud "
)

object AppErrorMapper {
  fun fromThrowable(
    throwable: Throwable?,
    context: ErrorContext = ErrorContext.GENERAL
  ): AppError {
    val root = unwrapCause(throwable)
    return when (root) {
      is FirebaseFirestoreException -> mapFirestoreException(root, context)
      is FirebaseNetworkException,
      is UnknownHostException,
      is ConnectException,
      is SocketTimeoutException -> networkError(context)
      is IOException -> networkError(context)
      is FirebaseTooManyRequestsException -> AppError(
        title = "Too Many Requests",
        message = "Please wait a moment before trying again.",
        category = ErrorCategory.SERVER,
        actionLabel = "Try Again",
        canRetry = true
      )
      is FirebaseAuthException -> AppError(
        title = "Sign-In Problem",
        message = sanitizeMessage(
          com.example.data.AuthRepository.mapAuthException(root),
          fallback = "We couldn't verify your account right now. Please sign in and try again."
        ),
        category = ErrorCategory.AUTHENTICATION,
        actionLabel = "Try Again",
        canRetry = true
      )
      is SecurityException -> AppError(
        title = if (context == ErrorContext.QR_SCANNER) "Camera Permission Required" else "Permission Required",
        message = if (context == ErrorContext.QR_SCANNER) {
          "Camera permission is required to scan customer order QR codes."
        } else {
          "This feature needs additional device permission to continue."
        },
        category = if (context == ErrorContext.QR_SCANNER) ErrorCategory.CAMERA else ErrorCategory.PERMISSION,
        actionLabel = "Try Again",
        canRetry = true
      )
      is IllegalStateException, is IllegalArgumentException -> {
        val safeMsg = sanitizeMessage(
          root.message,
          fallback = defaultMessageForContext(context)
        )
        AppError(
          title = defaultTitleForContext(context),
          message = safeMsg,
          category = ErrorCategory.VALIDATION,
          actionLabel = "Try Again",
          canRetry = true
        )
      }
      else -> AppError(
        title = defaultTitleForContext(context),
        message = defaultMessageForContext(context),
        category = ErrorCategory.SERVER,
        actionLabel = "Try Again",
        canRetry = true
      )
    }
  }

  fun sanitizeMessage(raw: String?, fallback: String = "Something went wrong. Please try again."): String {
    val cleaned = raw?.trim().orEmpty()
    if (cleaned.isBlank()) return fallback
    val lower = cleaned.lowercase()
    if (TECHNICAL_LEAK_MARKERS.any { marker -> lower.contains(marker) }) {
      return fallback
    }
    return cleaned
  }

  private fun mapFirestoreException(
    exception: FirebaseFirestoreException,
    context: ErrorContext
  ): AppError {
    return when (exception.code) {
      FirebaseFirestoreException.Code.UNAVAILABLE,
      FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> networkError(context)

      FirebaseFirestoreException.Code.PERMISSION_DENIED -> AppError(
        title = "Access Restricted",
        message = when (context) {
          ErrorContext.QR_SCANNER -> "Only authorized administrators can scan and verify customer orders."
          ErrorContext.ADMIN_CUSTOMERS, ErrorContext.ADMIN_ORDERS, ErrorContext.ADMIN_SETTINGS ->
            "You do not have permission to perform this admin action. Please sign in with an authorized account."
          else -> "You don't have permission to access this information right now."
        },
        category = ErrorCategory.PERMISSION,
        actionLabel = "Refresh",
        canRetry = true
      )

      FirebaseFirestoreException.Code.UNAUTHENTICATED -> AppError(
        title = "Session Expired",
        message = "Your session has expired. Please sign in again to continue.",
        category = ErrorCategory.AUTHENTICATION,
        actionLabel = "Try Again",
        canRetry = false
      )

      FirebaseFirestoreException.Code.NOT_FOUND -> AppError(
        title = if (context == ErrorContext.QR_SCANNER || context == ErrorContext.QR_DISPLAY) {
          "Order Not Found"
        } else {
          "Information Unavailable"
        },
        message = when (context) {
          ErrorContext.QR_SCANNER -> "We could not find a matching order for this QR code."
          ErrorContext.QR_DISPLAY -> "This order's verification code is not available right now."
          else -> "The requested item could not be found. Please refresh and try again."
        },
        category = ErrorCategory.NOT_FOUND,
        actionLabel = "Refresh",
        canRetry = true
      )

      else -> AppError(
        title = defaultTitleForContext(context),
        message = defaultMessageForContext(context),
        category = ErrorCategory.SERVER,
        actionLabel = "Try Again",
        canRetry = true
      )
    }
  }

  private fun networkError(context: ErrorContext): AppError {
    val message = when (context) {
      ErrorContext.CHECKOUT -> "We couldn't submit your order due to a connection issue. Your details are saved—please check your internet and try again."
      ErrorContext.QR_SCANNER -> "We couldn't verify this QR code because there is no internet connection. Please reconnect and scan again."
      ErrorContext.QR_DISPLAY -> "We couldn't load your order QR code right now. Please check your connection and try again."
      ErrorContext.ORDERS -> "We couldn't refresh your orders right now. Please check your internet connection and try again."
      ErrorContext.MENU -> "We couldn't load the menu right now. Please check your internet connection and try again."
      else -> "We couldn't connect right now. Please check your internet connection and try again."
    }
    return AppError(
      title = "Connection Issue",
      message = message,
      category = ErrorCategory.NETWORK,
      actionLabel = "Try Again",
      canRetry = true
    )
  }

  private fun defaultTitleForContext(context: ErrorContext): String = when (context) {
    ErrorContext.MENU -> "Menu Unavailable"
    ErrorContext.ORDERS -> "Couldn't Load Orders"
    ErrorContext.CHECKOUT -> "Order Not Submitted"
    ErrorContext.AUTH -> "Sign-In Problem"
    ErrorContext.ADMIN_CUSTOMERS -> "Couldn't Load Customers"
    ErrorContext.ADMIN_ORDERS -> "Couldn't Load Orders"
    ErrorContext.ADMIN_SETTINGS -> "Settings Update Failed"
    ErrorContext.QR_DISPLAY -> "QR Code Unavailable"
    ErrorContext.QR_SCANNER -> "Verification Failed"
    ErrorContext.GENERAL -> "Something Went Wrong"
  }

  private fun defaultMessageForContext(context: ErrorContext): String = when (context) {
    ErrorContext.MENU -> "We're having trouble loading the menu right now. Please try again."
    ErrorContext.ORDERS -> "We couldn't load your orders right now. Please try again."
    ErrorContext.CHECKOUT -> "We couldn't complete your order right now. Please review your details and try again."
    ErrorContext.AUTH -> "We couldn't complete your request right now. Please try again."
    ErrorContext.ADMIN_CUSTOMERS -> "We couldn't load the customer directory right now. Please try again."
    ErrorContext.ADMIN_ORDERS -> "We couldn't update order information right now. Please try again."
    ErrorContext.ADMIN_SETTINGS -> "We couldn't save your store settings right now. Please try again."
    ErrorContext.QR_DISPLAY -> "We couldn't prepare your order verification code right now. Please try again."
    ErrorContext.QR_SCANNER -> "We couldn't verify this QR code right now. Please scan again."
    ErrorContext.GENERAL -> "Something went wrong. Please try again."
  }

  private fun unwrapCause(throwable: Throwable?): Throwable? {
    var current = throwable
    var depth = 0
    while (current != null && depth < 8) {
      val next = when (current) {
        is CancellationException -> current.cause
        is ExecutionException -> current.cause
        else -> {
          if (current is FirebaseFirestoreException ||
            current is FirebaseAuthException ||
            current is FirebaseNetworkException ||
            current is UnknownHostException ||
            current is SocketTimeoutException ||
            current is ConnectException ||
            current is SecurityException
          ) {
            return current
          }
          current.cause
        }
      }
      if (next == null || next === current) break
      current = next
      depth++
    }
    return current ?: throwable
  }
}

fun handleFirestoreError(
  exception: Throwable,
  operationType: OperationType,
  path: String?
) {
  val currentUser = try {
    Firebase.auth.currentUser
  } catch (_: Exception) {
    null
  }

  val redactedPath = path?.substringBefore('/') ?: "unknown"
  val errorCode = (exception as? FirebaseFirestoreException)?.code?.name ?: exception.javaClass.simpleName
  val payload = JSONObject().apply {
    put("errorType", errorCode)
    put("operationType", operationType.name.lowercase())
    put("collection", redactedPath)
    put("signedIn", currentUser != null)
    put("uidPresent", !currentUser?.uid.isNullOrBlank())
  }

  Log.e("FirestoreError", payload.toString())
}

fun unwrapFirestoreErrorMessage(throwable: Throwable): String {
  return AppErrorMapper.fromThrowable(throwable, ErrorContext.GENERAL).message
}
