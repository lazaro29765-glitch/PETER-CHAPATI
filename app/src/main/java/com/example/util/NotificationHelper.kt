package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AuthRepository
import com.example.data.UserSessionManager

enum class NotificationAudience {
  CUSTOMER,
  STAFF,
  DEVELOPER
}

/**
 * Global Notification System for PETER CHAPATI.
 * Enforces strict role isolation across Customer, Staff, and Developer modes:
 * - Customers receive only customer order progress alerts.
 * - Staff receive incoming customer order alerts (never customer progress notifications).
 * - Developers are isolated from customer order alerts.
 */
object NotificationHelper {
  private const val CHANNEL_ID_CUSTOMER = "peter_chapati_orders"
  private const val CHANNEL_NAME_CUSTOMER = "Order Updates"
  private const val CHANNEL_ID_STAFF = "peter_chapati_staff_orders"
  private const val CHANNEL_NAME_STAFF = "Incoming Kitchen Orders"
  private const val BRAND_ACCENT_COLOR = 0xFFE87A00.toInt()

  fun createNotificationChannel(
    context: Context,
    audience: NotificationAudience = NotificationAudience.CUSTOMER
  ) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val isStaffChannel = audience == NotificationAudience.STAFF || audience == NotificationAudience.DEVELOPER
      val channelId = if (isStaffChannel) CHANNEL_ID_STAFF else CHANNEL_ID_CUSTOMER
      val channelName = if (isStaffChannel) CHANNEL_NAME_STAFF else CHANNEL_NAME_CUSTOMER
      val channelDesc = if (isStaffChannel) {
        "Alerts for incoming customer orders awaiting staff review"
      } else {
        "Live status updates and alerts for your orders"
      }
      val channel = NotificationChannel(
        channelId,
        channelName,
        NotificationManager.IMPORTANCE_HIGH
      ).apply {
        description = channelDesc
        enableLights(true)
        lightColor = BRAND_ACCENT_COLOR
        enableVibration(true)
        setShowBadge(true)
      }
      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      notificationManager?.createNotificationChannel(channel)
    }
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context, Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  /**
   * Resolves the currently authenticated role using Firebase Auth as primary source of truth,
   * falling back to active local session state when FirebaseAuth has not initialized/emulated.
   * Returns null when signed out.
   */
  fun resolveActiveAudience(context: Context): NotificationAudience? {
    val currentUser = AuthRepository.getCurrentUser()
    if (currentUser != null) {
      val authorizedRole = AuthRepository.resolveRoleForUser(context, currentUser)
      val effectiveRole = if (AuthRepository.isAuthorizedOperationsUser(context, currentUser)) {
        UserSessionManager.resolveEffectivePortalRole(context, authorizedRole)
      } else {
        UserSessionManager.ROLE_CUSTOMER
      }
      return when (effectiveRole) {
        UserSessionManager.ROLE_DEVELOPER -> NotificationAudience.DEVELOPER
        UserSessionManager.ROLE_STAFF -> NotificationAudience.STAFF
        else -> NotificationAudience.CUSTOMER
      }
    }

    if (UserSessionManager.isLoggedIn(context)) {
      val cachedEmail = UserSessionManager.getCustomerEmail(context)
      val authorizedRole = when {
        UserSessionManager.isWhitelistedDeveloperEmail(cachedEmail) ||
          UserSessionManager.isDeveloper(context) -> UserSessionManager.ROLE_DEVELOPER
        UserSessionManager.isStaff(context) -> UserSessionManager.ROLE_STAFF
        else -> UserSessionManager.ROLE_CUSTOMER
      }
      val effectiveRole = UserSessionManager.resolveEffectivePortalRole(context, authorizedRole)
      return when (effectiveRole) {
        UserSessionManager.ROLE_DEVELOPER -> NotificationAudience.DEVELOPER
        UserSessionManager.ROLE_STAFF -> NotificationAudience.STAFF
        else -> NotificationAudience.CUSTOMER
      }
    }
    return null
  }

  fun cancelAllNotifications(context: Context) {
    try {
      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      notificationManager?.cancelAll()
    } catch (_: Exception) {
    }
  }

  private fun orderNotificationId(orderNumber: String): Int {
    val clean = orderNumber.trim()
    return if (clean.isEmpty()) 1001 else clean.hashCode()
  }

  fun buildOrderNotification(
    context: Context,
    title: String,
    message: String,
    audience: NotificationAudience = NotificationAudience.CUSTOMER
  ): android.app.Notification {
    createNotificationChannel(context, audience)
    val channelId = if (audience == NotificationAudience.STAFF || audience == NotificationAudience.DEVELOPER) {
      CHANNEL_ID_STAFF
    } else {
      CHANNEL_ID_CUSTOMER
    }
    return NotificationCompat.Builder(context, channelId)
      .setSmallIcon(R.drawable.ic_notification_logo)
      .setColor(BRAND_ACCENT_COLOR)
      .setContentTitle(title)
      .setContentText(message)
      .setStyle(NotificationCompat.BigTextStyle().bigText(message))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setDefaults(NotificationCompat.DEFAULT_ALL)
      .setAutoCancel(true)
      .build()
  }

  fun showNotification(
    context: Context,
    title: String,
    message: String,
    notificationId: Int = (System.currentTimeMillis() % 10000).toInt(),
    audience: NotificationAudience = NotificationAudience.CUSTOMER
  ) {
    // Hard role-isolation guard: never deliver notifications belonging to another role or while signed out
    val activeAudience = resolveActiveAudience(context) ?: return
    if (activeAudience != audience) return
    if (audience == NotificationAudience.CUSTOMER && !UserSessionManager.isNotificationsEnabled(context)) return

    try {
      val notification = buildOrderNotification(context, title, message, audience)
      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      notificationManager?.notify(notificationId, notification)
    } catch (_: Exception) {
      // Ignored if permissions not granted or background restriction
    }
  }

  // ==========================================
  // STAFF-ONLY NOTIFICATIONS
  // ==========================================

  fun notifyStaffNewOrder(context: Context, orderNumber: String) {
    showNotification(
      context = context,
      title = "New Customer Order",
      message = "Order $orderNumber has been received and is awaiting staff review.",
      notificationId = orderNotificationId("staff_$orderNumber"),
      audience = NotificationAudience.STAFF
    )
  }

  fun notifyAdminNewOrder(context: Context, orderNumber: String) {
    notifyStaffNewOrder(context, orderNumber)
  }

  @Suppress("UNUSED_PARAMETER")
  fun notifyNewOrder(context: Context, orderNumber: String, customerName: String = "") {
    notifyStaffNewOrder(context = context, orderNumber = orderNumber)
  }

  // ==========================================
  // CUSTOMER-ONLY NOTIFICATIONS
  // ==========================================

  fun notifyCustomerOrderSubmitted(context: Context, orderNumber: String) {
    showNotification(
      context = context,
      title = "Order Submitted",
      message = "Order $orderNumber has been received and is awaiting review.",
      notificationId = orderNotificationId(orderNumber),
      audience = NotificationAudience.CUSTOMER
    )
  }

  @Suppress("UNUSED_PARAMETER")
  fun notifyOrderAccepted(context: Context, orderNumber: String, customerName: String = "") {
    showNotification(
      context = context,
      title = "Order Accepted",
      message = "Order $orderNumber has been accepted.",
      notificationId = orderNotificationId(orderNumber),
      audience = NotificationAudience.CUSTOMER
    )
  }

  fun notifyOrderCooking(context: Context, orderNumber: String) {
    showNotification(
      context = context,
      title = "Order in Kitchen",
      message = "Order $orderNumber is being prepared.",
      notificationId = orderNotificationId(orderNumber),
      audience = NotificationAudience.CUSTOMER
    )
  }

  @Suppress("UNUSED_PARAMETER")
  fun notifyOrderReady(context: Context, orderNumber: String, customerName: String? = null) {
    showNotification(
      context = context,
      title = "Order Ready",
      message = "Order $orderNumber is ready for collection.",
      notificationId = orderNotificationId(orderNumber),
      audience = NotificationAudience.CUSTOMER
    )
  }

  fun notifyOrderCompleted(context: Context, orderNumber: String) {
    showNotification(
      context = context,
      title = "Order Completed",
      message = "Order $orderNumber has been completed.",
      notificationId = orderNotificationId(orderNumber),
      audience = NotificationAudience.CUSTOMER
    )
  }

  fun notifyOrderRejected(context: Context, orderNumber: String) {
    showNotification(
      context = context,
      title = "Order Update",
      message = "Order $orderNumber could not be confirmed.",
      notificationId = orderNotificationId(orderNumber),
      audience = NotificationAudience.CUSTOMER
    )
  }
}
